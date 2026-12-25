<p align="center"><img src="assets/banner.svg" alt="exteragram-plugin-manual banner" width="100%"></p>

<p align="center">🌐 <a href="README.en.md">English</a> · <a href="README.md">Русский</a></p>

<h1 align="center">How exteraGram Plugins Work</h1>

<p align="center">An independent guide to developing exteraGram 11.12.1 plugins: the Python API, hooks, the dev server, and the native bridge.</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-Telegram%20client-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android">
  <img src="https://img.shields.io/badge/Python-plugin%20API-3776AB?style=flat-square&logo=python&logoColor=white" alt="Python plugin API">
  <img src="https://img.shields.io/badge/exteraGram-11.12.1-26A5E4?style=flat-square" alt="exteraGram 11.12.1">
  <img src="https://img.shields.io/badge/documentation-manual-blue?style=flat-square" alt="Documentation">
  <img src="https://img.shields.io/github/stars/FoxCoderGit/exteragram-plugin-manual?style=flat-square" alt="GitHub stars">
</p>

A technical manual for developers who want to write a plugin or reproduce a
compatible engine in their own Android Telegram client.

It describes the Python API, lifecycle, RPC and message hooks, Java method
interception, settings, menus, the dev server, and the native bridge. The
material is based on analysis of **one specific exteraGram 11.12.1 build**.
This is independent documentation; compatibility of other builds requires
separate verification.

> This is a specification for implementation, not a ready-made clone. The
> operation of native hooks, UI, and networking in a new implementation must
> be verified on Android against the acceptance matrix. There is no promise
> of full "1-to-1" compatibility before those tests.

## Contents

| Task | Document |
| --- | --- |
| Write your first plugin | [Quick start](БЫСТРЫЙ-СТАРТ.md) |
| Reproduce the engine | [Step-by-step instructions](ИНСТРУКЦИЯ.md) |
| Implement a compatible SDK | [API reference](API.md) and [SDK stubs](sdk/) |
| Connect Java/ART hooks | [Native bridge: AliuHook, LSPlant, Dobby](НАТИВНЫЙ-МОСТ.md) |
| Support development tools | [Dev server and debuggers](ПРОТОКОЛ.md) |
| Verify implementation compatibility | [Acceptance matrix](ПРОВЕРКА.md) |
| Repeat the research on your own APK | [Reproducing the analysis](ВОСПРОИЗВЕДЕНИЕ.md) |
| Find evidence for a claim | [Source map](ИСТОЧНИКИ.md) and [Python code inventory](ИНВЕНТАРЬ.md) |

## Architecture

```mermaid
flowchart LR
    Host[Telegram Android client] --> Controller[Java PluginsController]
    Controller --> Bridge[Chaquopy]
    Bridge --> Manager[Python PluginsManager]
    Manager --> Plugin[BasePlugin subclasses]
    Plugin --> SDK[Client and UI SDK]
    Plugin --> Xposed[Xposed-compatible bridge]
    Xposed --> Aliu[AliuHook]
    Aliu --> LSPlant[LSPlant and ART]
    Aliu --> Dobby[Dobby inline hooks]
```

A plugin is delivered as a Python file `.plugin`. The manager reads the
metadata, installs it as `<id>.py`, creates a `BasePlugin` instance, and
connects the registered callbacks to the client. Plugins can also access
real Java classes through Chaquopy; the client's own API matters for
compatibility.

## Compatibility-critical details

- A verification install really calls `on_plugin_load` and
  `on_plugin_unload` under a temporary ID. A fresh install of a disabled
  plugin calls two such pairs.
- Disabling and re-enabling preserve the Python instance and its user fields.
- Event hooks run in descending priority order, with ties broken by plugin ID.
- `MODIFY_FINAL` with `None` continues the normal chains but stops the
  post-request.
- Menu conditions are MVEL expressions; settings storage is typed Android
  preferences.
- The native hook backend includes `libaliuhook.so`, `liblsplant.so`, and
  `libc++_shared.so` for the corresponding ABI.

## What has been verified

| Check | Result |
| --- | --- |
| APK and interfaces | The APK SHA-256, Python/Java interfaces, and native dependencies are recorded |
| Original Python bytecode | Passed **31 checks** with a test replacement for the Java host |
| Reference vectors | **26 Markdown vectors** and **6 dev-protocol vectors** are preserved in [reference/](reference/) |

## Checking the repository

Python 3.8 or newer is enough to check links, examples, reference results,
and file composition; no additional packages or APK are needed:

```bash
python -m unittest discover -s tests -v
```

Running the original runtime requires a local APK with the corresponding
hash and CPython 3.8. The commands are in
[ВОСПРОИЗВЕДЕНИЕ.md](ВОСПРОИЗВЕДЕНИЕ.md).

The APK, `.pyc`, `.so`, `.imy`, downloaded tools, and user data are not
included in the repository. The `.local/` folder for re-analysis results is
excluded via `.gitignore`.

Corrections and additions: [CONTRIBUTING.md](CONTRIBUTING.md).
Preparing a publication: [PUBLISHING.md](PUBLISHING.md).

## More projects by FoxCoderGit

- [AstraGram](https://github.com/FoxCoderGit/AstraGram) — an unofficial Telegram client for Android with Python plugins and video downloading via yt-dlp.
- [muse-telegram-assistant](https://github.com/FoxCoderGit/muse-telegram-assistant) — an experimental personal Telegram client for Muse.
- [waveform-lab](https://github.com/FoxCoderGit/waveform-lab) — an offline editor for Telegram-style voice message waveforms.
- [apk-inspector](https://github.com/FoxCoderGit/apk-inspector) — local analysis of APK/XAPK/APKM/ZIP in the browser, without uploading files.
