"""Static ELF/JNI analysis; never loads or executes Android libraries."""
import argparse
import hashlib
import io
import json
import re
from pathlib import Path
from zipfile import ZipFile

import capstone
from elftools.elf.elffile import ELFFile

parser = argparse.ArgumentParser()
parser.add_argument('--apk', type=Path, required=True)
parser.add_argument('--output', type=Path, required=True)
options = parser.parse_args()
options.output.mkdir(parents=True, exist_ok=True)
all_results = []
with ZipFile(options.apk) as apk:
    for abi in ['arm64-v8a', 'armeabi-v7a']:
        for filename in ['libaliuhook.so', 'liblsplant.so', 'libc++_shared.so']:
            name = 'lib/{}/{}'.format(abi, filename)
            data = apk.read(name)
            target = options.output.parent / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(data)
            elf = ELFFile(io.BytesIO(data))
            dynamic = elf.get_section_by_name('.dynamic')
            symbols = list(elf.get_section_by_name('.dynsym').iter_symbols())
            needed = [t.needed for t in dynamic.iter_tags() if t.entry.d_tag == 'DT_NEEDED']
            soname = [t.soname for t in dynamic.iter_tags() if t.entry.d_tag == 'DT_SONAME']
            exports = [dict(name=s.name, address=hex(s['st_value']), size=s['st_size'], type=s['st_info']['type'])
                       for s in symbols if s.name and s['st_shndx'] != 'SHN_UNDEF']
            imports = [s.name for s in symbols if s.name and s['st_shndx'] == 'SHN_UNDEF']
            notes = []
            for section in elf.iter_sections():
                if section['sh_type'] == 'SHT_NOTE':
                    for n in section.iter_notes():
                        desc = n['n_desc']
                        notes.append(dict(name=n['n_name'], type=n['n_type'],
                                          desc=desc.hex() if isinstance(desc, bytes) else str(desc)))
            record = dict(path=name, bytes=len(data), sha256=hashlib.sha256(data).hexdigest(),
                          elf_class=elf.elfclass, machine=elf['e_machine'], little_endian=elf.little_endian,
                          soname=soname, needed=needed, imports=imports, exports=exports, notes=notes)
            all_results.append(record)
            if filename == 'libc++_shared.so': continue

            # Identify AArch64 PLT destinations directly from ADRP/LDR stubs and
            # relocation offsets. ARM output retains raw targets when unresolved.
            labels = {s['st_value'] & ~1: s.name for s in symbols if s.name and s['st_shndx'] != 'SHN_UNDEF'}
            if elf.elfclass == 64:
                reloc = elf.get_section_by_name('.rela.plt')
                plt = elf.get_section_by_name('.plt')
                if reloc and plt:
                    by_got = {r['r_offset']: symbols[r['r_info_sym']].name for r in reloc.iter_relocations()}
                    cs = capstone.Cs(capstone.CS_ARCH_ARM64, capstone.CS_MODE_ARM)
                    cs.detail = True
                    insns = list(cs.disasm(plt.data(), plt['sh_addr']))
                    for i, insn in enumerate(insns[:-1]):
                        following = insns[i+1]
                        if insn.mnemonic == 'adrp' and following.mnemonic == 'ldr':
                            got = insn.operands[1].imm + following.operands[1].mem.disp
                            if got in by_got:
                                labels[insn.address] = by_got[got] + '@plt'
            lines = ['# Static disassembly of ' + name,
                     '# File SHA-256: ' + record['sha256'],
                     '# Branch labels come from ELF symbols/PLT relocations, not runtime execution.', '']
            for sym in symbols:
                wanted = (sym.name.startswith('Java_') or sym.name in ['JNI_OnLoad', 'JNI_OnUnload'] or
                          any(part in sym.name for part in ['InlineHooker', 'InlineUnhooker', 'disable_hidden_api',
                              'disable_profile_saver', 'InvokeConstructor', 'unboxArgs', '_ZN8AliuHook4init',
                              '_ZN7lsplant2v2']))
                if (not wanted or sym['st_info']['type'] != 'STT_FUNC' or
                        sym['st_shndx'] == 'SHN_UNDEF' or sym['st_size'] == 0): continue
                address = sym['st_value'] & ~1
                segment = next(seg for seg in elf.iter_segments()
                               if seg['p_type'] == 'PT_LOAD' and seg['p_vaddr'] <= address < seg['p_vaddr'] + seg['p_filesz'])
                offset = address - segment['p_vaddr'] + segment['p_offset']
                code = data[offset:offset+sym['st_size']]
                if elf.elfclass == 64:
                    cs = capstone.Cs(capstone.CS_ARCH_ARM64, capstone.CS_MODE_ARM)
                else:
                    cs = capstone.Cs(capstone.CS_ARCH_ARM, capstone.CS_MODE_THUMB if sym['st_value'] & 1 else capstone.CS_MODE_ARM)
                cs.detail = True
                cs.skipdata = True
                lines += ['## {} @ {} ({} bytes)'.format(sym.name, hex(address), sym['st_size'])]
                decoded_bytes = 0
                skipped_bytes = 0
                for instruction in cs.disasm(code, address):
                    decoded_bytes += instruction.size
                    if instruction.id == 0:
                        skipped_bytes += instruction.size
                    note = ''
                    if instruction.mnemonic in ['b', 'bl', 'blx', 'b.w'] and instruction.operands:
                        try: destination = instruction.operands[0].imm
                        except Exception: destination = None
                        if destination in labels: note = ' ; ' + labels[destination]
                    lines.append('0x{:x}: {:<14} {:<9} {}{}'.format(
                        instruction.address, instruction.bytes.hex(), instruction.mnemonic, instruction.op_str, note))
                coverage = dict(symbol=sym.name, symbol_bytes=sym['st_size'],
                                decoded_bytes=decoded_bytes, data_or_unknown_bytes=skipped_bytes)
                record.setdefault('disassembly_coverage', []).append(coverage)
                if skipped_bytes or decoded_bytes != len(code):
                    lines.append('# Coverage: {} / {} bytes; {} bytes rendered as data/unknown'.format(
                        decoded_bytes, len(code), skipped_bytes))
                lines.append('')
            suffix = '-aliuhook-jni.txt' if filename == 'libaliuhook.so' else '-lsplant-api.txt'
            (options.output / (abi + suffix)).write_text('\n'.join(lines), encoding='utf-8')
            strings = sorted(set(m.group().decode('ascii') for m in re.finditer(rb'[\x20-\x7e]{5,}', data)))
            selected = [s for s in strings if any(x in s.lower() for x in
                        ['lsplant', 'art::', 'libart', 'hook', 'profile', 'hiddenapi', 'inline', 'linker', 'android'])]
            suffix = '-strings.txt' if filename == 'libaliuhook.so' else '-lsplant-strings.txt'
            (options.output / (abi + suffix)).write_text('\n'.join(selected), encoding='utf-8')

(options.output / 'elf-inventory.json').write_text(json.dumps(all_results, indent=2), encoding='utf-8')
print(json.dumps([{'path': r['path'], 'bytes': r['bytes'], 'needed': r['needed']} for r in all_results], indent=2))
