# Контракт Python SDK и Java-хоста

Этот файл дополняет оригинальные [`.pyi` в sdk](sdk/). Они извлечены из APK и местами **неполны**: например, `base_plugin.pyi` не содержит menu API и классы MethodHook/MethodReplacement. Для спорного случая приоритет имеют оригинальный `.pyc`, его дизассемблирование и [реальные сигнатуры](reference/runtime-signatures.json).

## 1. Модули

| Импорт | Назначение |
|---|---|
| `base_plugin` | Базовый класс, lifecycle, стратегии, меню, Xposed callbacks |
| `plugins_manager` | Менеджер класса; используется Java-контроллером |
| `android_utils` | UI thread, Runnable, click listeners, логирование |
| `client_utils` | Контроллеры аккаунта, RPC, отправка сообщения, очереди, notifications |
| `hook_utils` | Поиск Java-классов и доступ к приватным полям |
| `markdown_utils` | Markdown → текст и TL entities |
| `ui.settings` | Dataclass-описания настроек |
| `ui.alert` | `AlertDialogBuilder` |
| `ui.bulletin` | `BulletinHelper` |
| `dev_server` | TCP server и debugger integration |

Дополнительно плагины могут импортировать классы через Chaquopy: `java.jclass`, `dynamic_proxy`, `static_proxy`, `Override`, `cast`, `jarray`, Java primitive types; пакеты `android.*`, `org.telegram.*`, `com.exteragram.*`, `de.robv.android.xposed.*`. Это открытая поверхность совместимости, не фиксированный список из десяти Python-модулей.

## 2. BasePlugin и типы

```python
class AppEvent(Enum):
    START = "app_start"
    STOP = "app_stop"
    PAUSE = "app_pause"
    RESUME = "app_resume"

class HookStrategy(Enum):
    CANCEL = "CANCEL"
    MODIFY = "MODIFY"
    DEFAULT = "DEFAULT"
    MODIFY_FINAL = "MODIFY_FINAL"

@dataclass
class HookResult:
    strategy: HookStrategy = HookStrategy.DEFAULT
    request: Any = None
    response: Any = None
    update: Any = None
    updates: Any = None
    error: Any = None
    params: Any = None

@dataclass
class PluginMetadata:
    id: str
    name: str
    description: str
    author: str
    version: str
    icon: str
    min_version: str

class PluginError(Exception):
    def __init__(self, message: str, plugin_id: Optional[str] = None): ...
```

`PluginMetadata` имеет семь обязательных аргументов конструктора; аннотации str не означают runtime-запрет None для необязательных метаданных. `HookResult` — dataclass, не словарь; сравнения стратегий выполняются с enum-значениями, а не с входными строками.

Callbacks, доступные для переопределения:

```python
on_plugin_load(self)                      # default: pass
on_plugin_unload(self)                    # default: pass
create_settings(self) -> List[Any]        # default: []
on_app_event(self, event_type: AppEvent)   # default: pass
pre_request_hook(self, request_name: str, account: int, request: Any) -> HookResult
post_request_hook(self, request_name: str, account: int, response: Any, error: Any) -> HookResult
on_update_hook(self, update_name: str, account: int, update: Any) -> HookResult
on_updates_hook(self, container_name: str, account: int, updates: Any) -> HookResult
on_send_message_hook(self, account: int, params: Any) -> HookResult
```

Все default hook callbacks возвращают новый `HookResult()`. Для получения RPC/update/send callbacks необходимо зарегистрировать интерес через add_hook; app_event рассылается включённым исправным плагинам без такой регистрации.

Методы движка:

```python
add_hook(self, name: str, match_substring: bool = False, priority: int = 0)
add_on_send_message_hook(self, priority: int = 0)
remove_hook(self, name: str)
get_setting(self, key: str, default: Any = None) -> Any
set_setting(self, key: str, value: Any)
hook_method(self, method_or_constructor: Member, xposed_hook, priority: Optional[int] = None)
unhook_method(self, unhook)
log(self, message: str)
add_menu_item(self, menu_item_data: MenuItemData) -> Optional[str]
remove_menu_item(self, item_id: str) -> bool
```

`@final` в Python — аннотация для инструментов типизации, не техническая защита от monkey patching. Лог экземпляра форматируется как `"[<id>] <message>"`.

### Настройки и типизация значений

`get_setting` выбирает Java getter **по типу default**:

| Default | Java getter |
|---|---|
| bool | `getPluginSettingBoolean` |
| int, после проверки bool | `getPluginSettingInt` |
| str | `getPluginSettingString` |
| None | string getter с default null |
| другой тип | string getter с `str(default)` |

`set_setting`: bool → Boolean; int → Int; str → String; None → String null; остальные → `str(value)`. Это **не JSON-хранилище** и не автоматическое восстановление dict/list/float. Python bool надо проверять раньше int. Несовпадение сохранённого типа и getter в Android может вызвать ошибку; BasePlugin.get_setting перехватывает её и возвращает default. BasePlugin.set_setting проглатывает ошибки сохранения.

Java String null при `putString(key,null)` соответствует Android-семантике удаления строкового значения. Интеграцию None ↔ null нужно проверить через настоящий Chaquopy-мост.

### MethodHook / MethodReplacement

```python
class XposedHook(ABC): pass

class MethodHook(XposedHook):
    def before_hooked_method(self, param): pass
    def after_hooked_method(self, param): pass

class MethodReplacement(XposedHook):
    @abstractmethod
    def replace_hooked_method(self, param) -> Any: ...
```

`MethodReplacement` — абстрактный класс. Обычный пользовательский объект с нужными snake_case-методами также поддерживается через duck typing. Точный порядок выбора и обработка исключений — раздел 9 основной инструкции. `XC_MethodHook` наследует приоритеты Xposed-совместимого `XCallback`; см. извлечённый Java-класс, не смешивать эти приоритеты с event-реестром.

## 3. Меню

```python
class MenuItemType(Enum):
    MESSAGE_CONTEXT_MENU = "message_context_menu"
    DRAWER_MENU = "drawer_menu"
    CHAT_ACTION_MENU = "chat_action_menu"
    PROFILE_ACTION_MENU = "profile_action_menu"

@dataclass
class MenuItemData:
    menu_type: MenuItemType
    text: str
    on_click: Callable[[Dict[str, Any]], None]
    item_id: Optional[str] = None
    icon: Optional[str] = None
    subtext: Optional[str] = None
    condition: Optional[str] = None
    priority: int = 0
```

Одна и та же Map передаётся в MVEL condition и click callback. Java `MenuContextBuilder` записывает только имеющиеся объекты; отсутствующее поле часто отсутствует в Map, а не содержит null.

| Ключ | Источник и тип |
|---|---|
| `account` | int currentAccount |
| `context` | Android Context / Activity |
| `fragment` | BaseFragment, если builder создан через `from(fragment)` |
| `dialog_id` | long, если вызывающая локация добавила dialogId |
| `chat`, `chatId` | TLRPC.Chat и его long id |
| `user`, `userId` | TLRPC.User и его long id |
| `chatFull`, `userFull` | Полные профильные объекты |
| `encryptedChat` | TLRPC.EncryptedChat |
| `botInfo` | TL_bots.BotInfo |
| `message` | MessageObject |
| `groupedMessages` | MessageObject.GroupedMessages |
| Дополнительные ключи | `withCustom(key,value)`; только непустые ссылки key/value |

Drawer создаёт context/account/current user; профиль добавляет chat/user/full/bot/encryptedChat; чатовые локации добавляют свои объекты сообщения/диалога. Не обещать все ключи во всех меню. Точные вызовы построения находятся в `reference/host/*.excerpts.txt`.

## 4. ui.settings

Реальные сигнатуры конструкторов, включая default:

```python
Switch(key: str, text: str, default: bool,
       subtext: str = None, icon: str = None, on_change = None)
Selector(key: str, text: str, default: int, items: List[str],
         icon: str = None, on_change = None)
Input(key: str, text: str, default: str = "",
      subtext: str = None, icon: str = None, on_change = None)
Text(text: str, icon: str = None, accent: bool = False, red: bool = False,
     on_click = None, create_sub_fragment = None)
Header(text: str)
Divider(text: str = None)
```

Все dataclass. `type` — поле с `init=False` и строкой `switch/selector/input/text/header/divider`. Callback-поля помечены `compare=False,repr=False`. `Text` в этой версии **не принимает subtext в конструкторе**, хотя Java TextSetting умеет его прочитать из Python-объекта.

Switch callback(bool), Selector callback(int индекса с нуля), Input callback(str), Text.on_click(View), Text.create_sub_fragment() → list. Selector требует непустой `items`, `key`, `text`, `default`; Switch — key/text/default; Input — key/text, default `""`; Header/Text — text; Divider — text необязателен.

Возвращать именно список объектов с атрибутами, не JSON definitions: Java reader в этой ветке обращается к свойствам объекта. Если поддерживать дополнительно словари, это расширение нового движка и требует отдельного режима/проверки.

## 5. android_utils

```python
OnClickListener(fn)         # dynamic_proxy(View.OnClickListener)
OnLongClickListener(fn)     # dynamic_proxy(View.OnLongClickListener)
R(fn)                      # static_proxy(None, Runnable), run()
run_on_ui_thread(func, delay=0)
log(data: Any)
```

OnClick и OnLongClick вызывают `fn()` без аргумента View. Ошибки логируются; LongClick возвращает true при успешном callback **независимо от его возвращённого значения**, false при исключении. `R.run` ловит Exception и логирует traceback.

`run_on_ui_thread` → `AndroidUtilities.runOnUIThread(R(func),delay)`, delay в миллисекундах. Alert builder сам не заменяет этот вызов; автор обязан корректно выбрать поток.

`log`: str/int/float/bool/None → `AppUtils.log(str(data))`; другие объекты → `AppUtils.printObjectDetails(data)`. Не превращать любой Java-объект в обычный repr, если нужна совместимость диагностического поведения.

## 6. client_utils

Имена очередей:

| Константа | Строка |
|---|---|
| STAGE_QUEUE | `stageQueue` |
| GLOBAL_QUEUE | `globalQueue` |
| CACHE_CLEAR_QUEUE | `cacheClearQueue` |
| SEARCH_QUEUE | `searchQueue` |
| PHONE_BOOK_QUEUE | `phoneBookQueue` |
| THEME_QUEUE | `themeQueue` |
| EXTERNAL_NETWORK_QUEUE | `externalNetworkQueue` |
| PLUGINS_QUEUE | `pluginsQueue` |

`get_queue_by_name(queue_name)` получает public field через reflection на Utilities, `setAccessible(True)`, `get(None)`, принимает только DispatchQueue; иначе/при ошибке None. `run_on_queue(fn,queue_name=PLUGINS_QUEUE,delay=0)` → `queue.postRunnable(Runnable(fn),delay)`; при отсутствии очереди не исполняет fn, ошибки логирует.

`get_account_instance()` каждый раз использует `AccountInstance.getInstance(UserConfig.selectedAccount)`. Это текущий выбранный аккаунт, который может отличаться от account, переданного event callback. `get_media_controller` возвращает глобальный `MediaController.getInstance()`. `get_last_fragment` → `LaunchActivity.getSafeLastFragment()`.

Остальные helpers получают соответствующие Java-сервисы у текущего AccountInstance:

```text
get_messages_controller       get_contacts_controller
get_media_data_controller     get_connections_manager
get_location_controller       get_notifications_controller
get_messages_storage          get_send_messages_helper
get_file_loader               get_secret_chat_helper
get_download_controller       get_notifications_settings
get_notification_center       get_user_config
```

`RequestCallback(fn)` — dynamic proxy RequestDelegate; `run(response,error)` вызывает fn(response,error), ловит Exception и логирует. `send_request(request,fn)` вызывает `get_connections_manager().sendRequest(request,RequestCallback(fn))` и возвращает int token.

`NotificationCenterDelegate` — static proxy интерфейса `NotificationCenter.NotificationCenterDelegate`. Метод `didReceivedNotification(id:int,account:int,args:Object[])` по умолчанию pass. Подписки, снятие подписок и callback lifecycle при прямом использовании NotificationCenter не ведутся менеджером автоматически.

### send_message(params: dict)

Создаёт настоящий `SendMessagesHelper.SendMessageParams` через перегрузку `of`, затем планирует `send_messages_helper.sendMessage(message_params)` на UI thread; сам не возвращает request token. Все нижеперечисленные имена чувствительны к регистру.

Аргументы `of` в точном порядке:

```text
message, caption, location, photo, videoEditedInfo, user, document,
game, poll, invoice, peer, path, replyToMsg, replyToTopMsg, webPage,
searchLinks=True, retryMessageObject, entities, replyMarkup, params,
notify=True, scheduleDate=0, ttl=0, parentObject, sendAnimationData,
updateStickersOrder=False, hasMediaSpoilers=False
```

Остальные по умолчанию None. `entities`: false/пустое значение → None, иначе новый Java ArrayList с элементами в исходном порядке. **RawEntity автоматически не преобразуется**: передать результат `to_tlrpc_object()`.

После `of`:

| Поле | Правило |
|---|---|
| replyToStoryItem, sendingStory, replyQuote | Назначить при truthy-значении |
| quick_reply_shortcut, quick_reply_shortcut_id, effect_id, stars | Назначить, если не None; 0 не отбрасывается |
| invert_media | Назначить всегда, default false |
| mediaWebPage | Назначить всегда, default None |

Набор Java-полей шире helper: включает `cover`, `payStars`, `monoForumPeer`, `sendingHighQuality` и другие. Полный извлечённый класс и factory-перегрузки: [SendMessageParams.java.txt](reference/host/SendMessageParams.java.txt). Event `on_send_message_hook` получает именно этот Java-объект, а не словарь входных параметров helper.

## 7. hook_utils

```python
find_class(class_name: str) -> Optional[Any]
get_private_field(obj, field_name: str) -> Optional[Any]
set_private_field(obj, field_name: str, new_value) -> bool
get_static_private_field(clazz, field_name: str) -> Optional[Any]
set_static_private_field(clazz, field_name: str, new_value) -> bool
```

`JavaClass=type(jclass("java.lang.Object"))`, `JavaObject=jclass("java.lang.Object")`. find_class принимает str, вызывает jclass; при ошибке лог и None. Instance helpers требуют JavaObject и str; static helpers проверяют **`type(clazz) is JavaClass`**, а не произвольный Python type.

Поиск поля: текущий класс → `getDeclaredField` → при исключении перейти к superclass, пока не None. Затем `setAccessible(True)` и `get(obj)/set(obj,value)`; для static — `get(None)/set(None,value)`. Get возвращает None при неудаче, Set false; успех Set true. Унаследованное приватное поле должно находиться.

## 8. markdown_utils

Сигнатуры и dataclass: [markdown_utils.pyi](sdk/markdown_utils.pyi). `__all__` оригинала содержит только `parse_markdown`, что влияет на `from markdown_utils import *`.

`parse_markdown(markdown)` возвращает `ParsedMessage(text,entities:tuple[RawEntity,...])`; RawEntity содержит `type,offset,length,language=None,url=None,document_id=None`. Offset и length итоговых entities — **UTF-16 code units**, как у Telegram; символ вне BMP занимает две единицы. Начальные `\r\n` заменяются на `\n`, затем применяется `.strip()` ко всему входу.

| Конструкция | Тип |
|---|---|
| `*text*` | bold |
| `_text_` | italic |
| `__text__` | underline |
| `~text~` | strikethrough |
| `\|\|text\|\|` | spoiler |
| Inline backticks | code |
| Тройные backticks, язык и newline | pre с language |
| `[text](url)` | text_link |
| `[text](числовой_id)` | custom_emoji с document_id |

Не подставлять стандартный CommonMark/MarkdownV2 parser без сверки: здесь собственный алгоритм, стек маркеров, обработка escape и username, удаление маркеров и конкретные SyntaxError. Например `**bold**` даёт текст `bold` **без entities**. `![emoji](12345)` сохраняет `!` в тексте и обрабатывает ссылку отдельно. Точные результаты для этих примеров — [26 vectors](reference/markdown-vectors.json).

`count_chars_until(string,stop_chars,start_index=0)` возвращает расстояние до первого stop_char либо до конца. `get_utf16_code_unit_offset(text,python_char_index)` считает префикс: ord>65535 → +2, иначе +1.

`RawEntity.to_tlrpc_object()` создаёт объект следующего класса, устанавливает offset/length и каждое дополнительное поле, если оно не None:

| Entity enum | Java TLRPC class |
|---|---|
| CODE | TL_messageEntityCode |
| PRE | TL_messageEntityPre |
| STRIKETHROUGH | TL_messageEntityStrike |
| TEXT_LINK | TL_messageEntityTextUrl |
| BOLD | TL_messageEntityBold |
| ITALIC | TL_messageEntityItalic |
| UNDERLINE | TL_messageEntityUnderline |
| SPOILER | TL_messageEntitySpoiler |
| CUSTOM_EMOJI | TL_messageEntityCustomEmoji |

Для полного воспроизведения неиспытанных сочетаний использовать сохранённую `parse_markdown` disassembly и оригинальный `.pyc` как oracle; 26 примеров не доказывают эквивалентность на всём множестве входов.

## 9. ui.alert

Полный интерфейс: [alert.pyi](sdk/ui/alert.pyi). Константы: MESSAGE=0, LOADING=2, SPINNER=3; BUTTON_POSITIVE=-1, NEGATIVE=-2, NEUTRAL=-3. Конструктор `(context,progress_style=0,resources_provider=None)` создаёт Telegram `AlertDialog.Builder`. Хранит `_alert_dialog=None`, список `_red_buttons`, progress style.

Fluent setters возвращают **self**:

```text
set_title, set_message, set_message_text_view_clickable,
set_positive_button, set_negative_button, set_neutral_button,
make_button_red, set_on_back_button_listener, set_view(height=-2),
set_items(items,listener=None,icons=None),
set_on_dismiss_listener, set_on_cancel_listener,
set_top_image, set_top_drawable,
set_top_animation(res_id,size,auto_repeat,background_color,layer_colors=None),
set_top_animation_is_new, set_dim_enabled,
set_dialog_button_color_key,
set_blurred_background(blur,blur_behind_if_possible=True), create, show
```

Они делегируют соответствующим Telegram Java-methods, сохраняя callbacks через proxies. Button/item callback получает `(builder_instance,which:int)`, dismiss/cancel — `(builder_instance)`. Прокси ловят Exception и логируют. `get_context` возвращает context.

`create()` один раз создаёт диалог без показа, применяет красные кнопки, возвращает builder. `show()` при первом вызове использует `_java_builder.show()`, затем сохраняет объект; если ранее создан и скрыт — `_alert_dialog.show()`, если уже виден — повторно не показывает. Возвращает builder. `get_dialog()` возвращает Java-диалог или None; `get_button(type)` — Java View кнопки после create/show, иначе None. `dismiss` закрывает существующий показываемый диалог.

`set_progress`, `set_cancelable`, `set_canceled_on_touch_outside` работают по созданному диалогу, а до создания логируют соответствующее предупреждение; они не эквивалентны сохранению отложенной настройки. Параметры размытия зависят от ExteraConfig и Java-темы; внешний вид допустимо менять, но return types, callbacks и порядок create/show сохранить.

## 10. ui.bulletin

Полные аргументы: [bulletin.pyi](sdk/ui/bulletin.pyi). Класс `BulletinHelper` содержит длительности `DURATION_SHORT=1500`, `DURATION_LONG=2750`, `DURATION_PROLONG=5000` мс и classmethods:

```text
show_info(message,fragment=None)
show_error(message,fragment=None)
show_success(message,fragment=None)
show_simple(text,icon_res_id,fragment=None)
show_two_line(title,subtitle,icon_res_id,fragment=None)
show_with_button(text,icon_res_id,button_text,on_click,fragment=None,duration=...)
show_undo(text,on_undo,on_action=None,subtitle=None,fragment=None)
show_copied_to_clipboard(message=None,fragment=None)
show_link_copied(is_private_link_info=False,fragment=None)
show_file_saved_to_gallery(is_video=False,amount=1,fragment=None)
show_file_saved_to_downloads(file_type_enum_name="UNKNOWN",amount=1,fragment=None)
```

Каждый публичный show планирует `_task` через `run_on_ui_thread`; не возвращает создаваемый Bulletin. `_get_factory_and_provider`: явный fragment → factory.of(fragment) и его resources provider; иначе safe last fragment; если у него visibleDialog является Bulletin.BottomSheet — factory.of(dialog.container,provider); иначе factory.of(fragment). При отсутствии fragment → `BulletinFactory.global_(),None`.

Для каждого show сохранять выбор соответствующей Java-factory-функции, callback-ов и ресурсов из [disassembly/bulletin](reference/disassembly/bulletin/). Подмена всех show обычным Android Toast изменит функциональность undo/button, задержанного on_action и привязки к fragment.

## 11. Зависимости

Точные версии, извлечённые из METADATA: [dependencies.json](reference/dependencies.json). Основные: packaging 25.0, requests 2.32.4, urllib3 2.2.3, certifi 2025.6.15, charset-normalizer 3.4.2, idna 3.10, beautifulsoup4 4.13.4, soupsieve 2.7, typing_extensions 4.13.2, Pillow 9.2.0, lxml 4.6.3, debugpy 1.8.14. Есть платформенные Chaquopy-библиотеки freetype/jpeg/xml/xslt.

`requirements-common.imy` не содержит всех нативных модулей: платформенные части лежат в `requirements-<abi>.imy` APK. Для реально работающей Android-сборки нужны обе части, bootstrap, stdlib и libpython/Chaquopy Java bridge, а не только скопированный common ZIP.
