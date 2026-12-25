<p align="center"><img src="assets/banner.svg" alt="exteragram-plugin-manual banner" width="100%"></p>

<p align="center">🌐 <a href="README.en.md">English</a> · <a href="README.md">Русский</a></p>

<h1 align="center">Как работают плагины exteraGram</h1>

<p align="center">Независимое руководство по разработке плагинов exteraGram 11.12.1: Python API, хуки, dev server и нативный мост.</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-Telegram%20client-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android">
  <img src="https://img.shields.io/badge/Python-plugin%20API-3776AB?style=flat-square&logo=python&logoColor=white" alt="Python plugin API">
  <img src="https://img.shields.io/badge/exteraGram-11.12.1-26A5E4?style=flat-square" alt="exteraGram 11.12.1">
  <img src="https://img.shields.io/badge/documentation-manual-blue?style=flat-square" alt="Documentation">
  <img src="https://img.shields.io/github/stars/FoxCoderGit/exteragram-plugin-manual?style=flat-square" alt="GitHub stars">
</p>

Технический мануал для разработчиков, которые хотят написать плагин или
воспроизвести совместимый движок в своём Android-клиенте Telegram.

Описаны Python API, жизненный цикл, RPC и message hooks, перехват Java-методов,
настройки, меню, dev server и нативный мост. Материал основан на анализе
**одной конкретной сборки exteraGram 11.12.1**. Это независимая документация;
совместимость других сборок требует отдельной проверки.

> Это спецификация для реализации, а не готовый клон. Работа нативных
> перехватов, UI и сети в новой реализации должна быть проверена на Android по
> матрице приёмки. Обещание полной совместимости «1 к 1» до этих испытаний
> отсутствует.

## Содержание

| Задача | Документ |
| --- | --- |
| Написать первый плагин | [Быстрый старт](БЫСТРЫЙ-СТАРТ.md) |
| Воспроизвести движок | [Пошаговая инструкция](ИНСТРУКЦИЯ.md) |
| Реализовать совместимый SDK | [Справочник API](API.md) и [SDK stubs](sdk/) |
| Подключить Java/ART hooks | [Нативный мост: AliuHook, LSPlant, Dobby](НАТИВНЫЙ-МОСТ.md) |
| Поддержать средства разработки | [Dev server и отладчики](ПРОТОКОЛ.md) |
| Проверить совместимость реализации | [Матрица приёмки](ПРОВЕРКА.md) |
| Повторить исследование по своему APK | [Воспроизведение анализа](ВОСПРОИЗВЕДЕНИЕ.md) |
| Найти подтверждение утверждения | [Карта источников](ИСТОЧНИКИ.md) и [инвентарь Python-кода](ИНВЕНТАРЬ.md) |

## Архитектура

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

Плагин поставляется как Python-файл `.plugin`. Менеджер читает метаданные,
устанавливает его как `<id>.py`, создаёт экземпляр `BasePlugin` и подключает
зарегистрированные callbacks к клиенту. Плагины также могут обращаться к
настоящим Java-классам через Chaquopy; для совместимости важен API самого
клиента.

## Детали, от которых зависит совместимость

- Проверочная установка действительно вызывает `on_plugin_load` и
  `on_plugin_unload` под временным ID. Новая установка выключенного плагина
  вызывает две такие пары.
- Выключение и повторное включение сохраняют Python-экземпляр и его
  пользовательские поля.
- Event hooks выполняются по убыванию priority, при равенстве — по ID плагина.
- `MODIFY_FINAL` с `None` продолжает обычные цепочки, но останавливает
  post-request.
- Условия меню — выражения MVEL; settings storage — типизированные Android
  preferences.
- Native hook backend включает `libaliuhook.so`, `liblsplant.so` и
  `libc++_shared.so` соответствующей ABI.

## Что подтверждено

| Проверка | Результат |
| --- | --- |
| APK и интерфейсы | Зафиксированы SHA-256 APK, Python/Java-интерфейсы и нативные зависимости |
| Оригинальный Python-байткод | Прошёл **31 проверку** с тестовой заменой Java-хоста |
| Эталонные векторы | Сохранены **26 Markdown-векторов** и **6 dev-протокольных векторов** в [reference/](reference/) |

## Проверка репозитория

Для проверки ссылок, примеров, эталонных результатов и состава файлов
достаточно Python 3.8 или новее; дополнительные пакеты и APK не нужны:

```bash
python -m unittest discover -s tests -v
```

Исполнение оригинального runtime требует локального APK с соответствующим
хешем и CPython 3.8. Команды — в [ВОСПРОИЗВЕДЕНИЕ.md](ВОСПРОИЗВЕДЕНИЕ.md).

APK, `.pyc`, `.so`, `.imy`, скачанные инструменты и пользовательские данные в
репозиторий не входят. Папка `.local/` для результатов повторного анализа
исключена через `.gitignore`.

Исправления и дополнения: [CONTRIBUTING.md](CONTRIBUTING.md).
Подготовка публикации: [PUBLISHING.md](PUBLISHING.md).

## Другие проекты FoxCoderGit

- [AstraGram](https://github.com/FoxCoderGit/AstraGram) — неофициальный клиент Telegram для Android с Python-плагинами и загрузкой видео через yt-dlp.
- [muse-telegram-assistant](https://github.com/FoxCoderGit/muse-telegram-assistant) — экспериментальный персональный Telegram-клиент для Muse.
- [waveform-lab](https://github.com/FoxCoderGit/waveform-lab) — офлайн-редактор волн голосовых сообщений в стиле Telegram.
- [apk-inspector](https://github.com/FoxCoderGit/apk-inspector) — локальный анализ APK/XAPK/APKM/ZIP в браузере, без загрузки файлов.
