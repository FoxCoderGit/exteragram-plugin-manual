package com.exteragram.messenger.plugins;

import android.content.SharedPreferences;
import android.text.TextUtils;
import android.util.Log;
import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
import com.exteragram.messenger.ExteraConfig;
import com.exteragram.messenger.plugins.hooks.EventHookRecord;
import com.exteragram.messenger.plugins.hooks.HookRecord;
import com.exteragram.messenger.plugins.hooks.MenuItemRecord;
import com.exteragram.messenger.plugins.hooks.PluginsHooks;
import com.exteragram.messenger.plugins.hooks.XposedHookRecord;
import com.exteragram.messenger.plugins.models.DividerSetting;
import com.exteragram.messenger.plugins.models.HeaderSetting;
import com.exteragram.messenger.plugins.models.InputSetting;
import com.exteragram.messenger.plugins.models.SelectorSetting;
import com.exteragram.messenger.plugins.models.SettingItem;
import com.exteragram.messenger.plugins.models.SwitchSetting;
import com.exteragram.messenger.plugins.models.TextSetting;
import com.exteragram.messenger.plugins.ui.PluginsActivity;
import com.exteragram.messenger.plugins.ui.components.InstallPluginBottomSheet;
import com.exteragram.messenger.plugins.ui.components.SafeModeBottomSheet;
import com.exteragram.messenger.plugins.utils.MenuContextBuilder;
import com.exteragram.messenger.plugins.utils.PyObjectUtils;
import com.exteragram.messenger.utils.ChatUtils;
import de.robv.android.xposed.XC_MethodHook;
import j$.util.Collection;
import j$.util.Comparator;
import j$.util.Objects;
import j$.util.concurrent.ConcurrentHashMap;
import j$.util.concurrent.ConcurrentMap$EL;
import j$.util.function.BiFunction$CC;
import j$.util.function.Consumer$CC;
import j$.util.function.Function$CC;
import j$.util.function.Predicate$CC;
import j$.util.stream.Collectors;
import j$.util.stream.Stream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.LaunchActivity;

/* JADX INFO: loaded from: classes.dex */
public class PluginsController implements PluginsHooks {
    private static final String PREF_PLUGIN_ENABLED_KEY_PREFIX = "plugin_enabled_";
    private static final String PREF_SETTING_PREFIX = "plugin_setting_";
    private PyObject devServerClass;
    private PyObject pluginManagerClass;
    public File pluginsDir;
    private Python python;
    public final ConcurrentHashMap<String, Plugin> plugins = new ConcurrentHashMap<>();
    public final ConcurrentHashMap<String, List<SettingItem>> settings = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<HookRecord>> hooks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<String>> interestedPluginsCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, MenuItemRecord> menuItemsById = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<MenuItemRecord>> menuItemsByMenuType = new ConcurrentHashMap<>();
    private boolean isInitialized = false;
    public SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("plugin_settings", 0);

    /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
    public static /* synthetic */ List $r8$lambda$SSQftzL0UOlGZZw3MH7bW4nzMA0(List list, String str) {
        return list;
    }

    public static PluginsController getInstance() {
        return SingletonHolder.INSTANCE;
    }

    public static boolean isPlugin(MessageObject messageObject) {
        String pathToMessage = ChatUtils.getInstance().getPathToMessage(messageObject);
        return (messageObject == null || messageObject.getDocumentName() == null || TextUtils.isEmpty(pathToMessage) || !isPlugin(new File(pathToMessage))) ? false : true;
    }

    public static boolean isPlugin(File file) {
        return file != null && file.getName().toLowerCase().endsWith(PluginsConstants.PLUGINS_EXT);
    }

    public static String fetchParameterValue(String str, String str2) {
        Matcher matcher;
        if (str != null && str2 != null) {
            File file = new File(str);
            if (file.exists() && file.isFile()) {
                Pattern patternCompile = Pattern.compile("^" + Pattern.quote(str2) + "\\s*=\\s*\"([^\"]*)\"$");
                try {
                    FileInputStream fileInputStream = new FileInputStream(file);
                    try {
                        InputStreamReader inputStreamReader = new InputStreamReader(fileInputStream, StandardCharsets.UTF_8);
                        try {
                            BufferedReader bufferedReader = new BufferedReader(inputStreamReader);
                            do {
                                try {
                                    String line = bufferedReader.readLine();
                                    if (line == null) {
                                        bufferedReader.close();
                                        inputStreamReader.close();
                                        fileInputStream.close();
                                        return null;
                                    }
                                    matcher = patternCompile.matcher(line.trim());
                                } catch (Throwable th) {
                                    try {
                                        bufferedReader.close();
                                    } catch (Throwable th2) {
                                        th.addSuppressed(th2);
                                    }
                                    throw th;
                                }
                                try {
                                    inputStreamReader.close();
                                } catch (Throwable th3) {
                                    th.addSuppressed(th3);
                                }
                                throw th;
                            } while (!matcher.matches());
                            String strGroup = matcher.group(1);
                            bufferedReader.close();
                            inputStreamReader.close();
                            fileInputStream.close();
                            return strGroup;
                        } catch (Throwable th4) {
                            inputStreamReader.close();
                            throw th4;
                        }
                    } catch (Throwable th5) {
                        try {
                            fileInputStream.close();
                        } catch (Throwable th6) {
                            th5.addSuppressed(th6);
                        }
                        throw th5;
                    }
                } catch (Exception unused) {
                }
            }
        }
        return null;
    }

    public static boolean isPluginPinned(String str) {
        if (TextUtils.isEmpty(str)) {
            return false;
        }
        return ExteraConfig.pinnedPlugins.contains(str);
    }

    public static void setPluginPinned(String str, boolean z) {
        if (TextUtils.isEmpty(str)) {
            return;
        }
        HashSet hashSet = new HashSet(ExteraConfig.pinnedPlugins);
        if (!z) {
            hashSet.remove(str);
        } else {
            hashSet.add(str);
        }
        ExteraConfig.pinnedPlugins = hashSet;
        ExteraConfig.editor.putStringSet("pinnedPlugins", hashSet).apply();
        getInstance().notifyPluginsChanged(str);
    }

    private String getSettingPrefKey(String str, String str2) {
        return PREF_SETTING_PREFIX + str + "_" + str2;
    }

    public void init() {
        if (this.isInitialized || !ExteraConfig.pluginsEngine) {
            return;
        }
        if (this.preferences == null) {
            this.preferences = ApplicationLoader.applicationContext.getSharedPreferences("plugin_settings", 0);
        }
        initPython();
        if (this.isInitialized) {
            try {
                boolean z = this.preferences.getBoolean("had_crash", false);
                String string = this.preferences.getString("crashed_plugin_id", null);
                this.preferences.edit().remove("had_crash").remove("crashed_plugin_id").apply();
                if (z) {
                    if (string != null) {
                        this.preferences.edit().putBoolean(PREF_PLUGIN_ENABLED_KEY_PREFIX + string, false).apply();
                    } else {
                        SharedPreferences.Editor editor = ExteraConfig.editor;
                        ExteraConfig.pluginsSafeMode = true;
                        editor.putBoolean("pluginsSafeMode", true).apply();
                    }
                    AndroidUtilities.runOnUIThread(new Runnable() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda2
                        /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                        @Override // java.lang.Runnable
                        public final void run() {
                            PluginsController.$r8$lambda$ON5WDbMz6llq6m0iQo8SBcvx1aU();
                        }
                    }, 800L);
                } else {
                    SharedPreferences.Editor editor2 = ExteraConfig.editor;
                    ExteraConfig.pluginsSafeMode = false;
                    editor2.putBoolean("pluginsSafeMode", false).apply();
                }
            } catch (Exception unused) {
            }
            File file = new File(ApplicationLoader.getFilesDirFixed(), PluginsConstants.PLUGINS);
            this.pluginsDir = file;
            if (!file.exists()) {
                this.pluginsDir.mkdirs();
            }
            initPluginManager();
            if (this.pluginManagerClass != null) {
                loadPluginSettings(null);
            }
            checkDevServer();
        }
    }

    public static /* synthetic */ void $r8$lambda$ON5WDbMz6llq6m0iQo8SBcvx1aU() {
        BaseFragment lastFragment = LaunchActivity.getLastFragment();
        if (lastFragment != null) {
            new SafeModeBottomSheet(lastFragment).show();
        }
    }

    public void shutdown() {
        if (this.isInitialized) {
            try {
                stopDevServer();
                PyObject pyObject = this.pluginManagerClass;
                if (pyObject != null) {
                    pyObject.callAttrThrows(PluginsConstants.SHUTDOWN, new Object[0]);
                    this.pluginManagerClass = null;
                }
                this.plugins.clear();
                this.settings.clear();
                this.python = null;
                this.isInitialized = false;
            } catch (Throwable th) {
                FileLog.e("Failed to shutdown Python", th);
            }
        }
    }

    public void restart() {
        Utilities.pluginsQueue.postRunnable(new Runnable() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda4
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.lambda$restart$1();
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$restart$1() {
        FileLog.d("Restarting plugins system...");
        shutdown();
        init();
        FileLog.d("Plugins system restarted.");
    }

    private void initPython() {
        try {
            if (!Python.isStarted()) {
                Python.start(new AndroidPlatform(ApplicationLoader.applicationContext));
            }
            this.python = Python.getInstance();
            this.isInitialized = true;
        } catch (Exception e) {
            FileLog.e("Failed to initialize Python", e);
            this.isInitialized = false;
        }
    }

    private Plugin extractPluginData(String str) {
        PyObject pyObjectCallAttr;
        PyObject pyObject = this.pluginManagerClass;
        if (pyObject == null) {
            return null;
        }
        try {
            PyObject pyObject2 = pyObject.get((Object) "_plugins");
            if (pyObject2 == null || (pyObjectCallAttr = pyObject2.callAttr("get", str)) == null) {
                return null;
            }
            String string = PyObjectUtils.getString(pyObjectCallAttr, PluginsConstants.PLUGIN_NAME, null);
            if (TextUtils.isEmpty(string)) {
                return null;
            }
            Plugin plugin = new Plugin(str, string);
            plugin.setAuthor(PyObjectUtils.getString(pyObjectCallAttr, PluginsConstants.PLUGIN_AUTHOR, LocaleController.getString(R.string.PluginNoAuthor)));
            plugin.setDescription(PyObjectUtils.getString(pyObjectCallAttr, PluginsConstants.PLUGIN_DESCRIPTION, LocaleController.getString(R.string.PluginNoDescription)));
            plugin.setIcon(PyObjectUtils.getString(pyObjectCallAttr, "icon", null));
            plugin.setErrorMessage(PyObjectUtils.getString(pyObjectCallAttr, PluginsConstants.PLUGIN_ERROR_MESSAGE, null));
            plugin.setEnabled(PyObjectUtils.getBoolean(pyObjectCallAttr, PluginsConstants.PLUGIN_ENABLED, false));
            plugin.setVersion(PyObjectUtils.getString(pyObjectCallAttr, PluginsConstants.PLUGIN_VERSION, "1.0"));
            return plugin;
        } catch (Throwable th) {
            FileLog.e("Failed to extract plugin data for " + str, th);
            return null;
        }
    }

    private void initPluginManager() {
        Plugin pluginExtractPluginData;
        if (!this.isInitialized || this.python == null) {
            return;
        }
        try {
            PyObject pyObject = getPython().getModule(PluginsConstants.PLUGINS_MANAGER).get(PluginsConstants.PLUGINS_MANAGER_CLASS);
            this.pluginManagerClass = pyObject;
            if (pyObject == null) {
                return;
            }
            pyObject.callAttrThrows(PluginsConstants.INIT, this.pluginsDir.getAbsolutePath());
            PyObject pyObject2 = this.pluginManagerClass.get((Object) "_plugins");
            if (pyObject2 == null) {
                this.plugins.clear();
                return;
            }
            Map<PyObject, PyObject> mapAsMap = pyObject2.asMap();
            this.plugins.clear();
            Iterator<PyObject> it = mapAsMap.keySet().iterator();
            while (it.hasNext()) {
                String string = it.next().toString();
                if (!TextUtils.isEmpty(string) && (pluginExtractPluginData = extractPluginData(string)) != null) {
                    this.plugins.put(string, pluginExtractPluginData);
                }
            }
            FileLog.d("Total plugins loaded: " + this.plugins.size());
        } catch (Throwable th) {
            FileLog.e("Failed to initialize plugin manager", th);
            this.pluginManagerClass = null;
        }
    }

    public void checkDevServer() {
        if (ExteraConfig.pluginsDevMode) {
            runDevServer();
        } else {
            stopDevServer();
        }
    }

    private void runDevServer() {
        if (!this.isInitialized || this.python == null) {
            return;
        }
        if (this.devServerClass != null) {
            stopDevServer();
        }
        try {
            PyObject pyObject = getPython().getModule(PluginsConstants.DevServer.MODULE).get(PluginsConstants.DevServer.CLASS);
            this.devServerClass = pyObject;
            if (pyObject == null) {
                return;
            }
            pyObject.callAttrThrows(PluginsConstants.DevServer.START_SERVER, new Object[0]);
            FileLog.d("Dev server started successfully.");
        } catch (Throwable th) {
            Log.e("exteraGram", "Failed to initialize dev server", th);
            this.devServerClass = null;
        }
    }

    private void stopDevServer() {
        PyObject pyObject = this.devServerClass;
        if (pyObject == null) {
            return;
        }
        try {
            pyObject.callAttrThrows(PluginsConstants.DevServer.STOP_SERVER, new Object[0]);
            FileLog.d("Dev server stopped successfully.");
            this.devServerClass = null;
        } catch (Throwable th) {
            try {
                FileLog.e("Failed to stop dev server", th);
            } finally {
                this.devServerClass = null;
            }
        }
    }

    public Python getPython() {
        if (!this.isInitialized) {
            initPython();
        }
        return this.python;
    }

    public void executeScriptsOnAppEvent(String str) {
        PyObject pyObject = this.pluginManagerClass;
        if (pyObject == null || ExteraConfig.pluginsSafeMode) {
            return;
        }
        try {
            pyObject.callAttrThrows(PluginsConstants.EXECUTE_EVENT, str);
        } catch (Throwable th) {
            FileLog.e("Failed to execute app " + str + " callbacks", th);
        }
    }

    public List<SettingItem> getPluginSettingsList(String str) {
        if (this.pluginManagerClass == null || TextUtils.isEmpty(str)) {
            return null;
        }
        return this.settings.get(str);
    }

    public void setPluginEnabled(final String str, final boolean z, final Utilities.Callback<String> callback) {
        if (this.pluginManagerClass != null) {
            Utilities.pluginsQueue.postRunnable(new Runnable() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda9
                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                @Override // java.lang.Runnable
                public final void run() {
                    this.f$0.lambda$setPluginEnabled$2(str, z, callback);
                }
            });
        } else if (callback != null) {
            callback.run("Plugin manager not initialized.");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$setPluginEnabled$2(String str, boolean z, Utilities.Callback callback) {
        try {
            PyObject pyObjectCallAttr = this.pluginManagerClass.callAttr(PluginsConstants.SET_PLUGIN_ENABLED, str, Boolean.valueOf(z));
            if (pyObjectCallAttr == null || !pyObjectCallAttr.toBoolean()) {
                return;
            }
            Plugin plugin = this.plugins.get(str);
            if (plugin != null) {
                plugin.setEnabled(z);
                if (z) {
                    loadPluginSettings(str);
                }
            }
            notifyPluginsChanged(str);
            if (callback != null) {
                callback.run(null);
            }
        } catch (Throwable th) {
            FileLog.e("Unexpected error setting enabled state for " + str, th);
            if (callback != null) {
                callback.run(th.getMessage());
            }
        }
    }

    public void deletePlugin(String str, Utilities.Callback<String> callback) {
        PyObject pyObject = this.pluginManagerClass;
        if (pyObject == null) {
            if (callback != null) {
                callback.run("Plugin manager not initialized.");
                return;
            }
            return;
        }
        try {
            PyObject pyObjectCallAttr = pyObject.callAttr(PluginsConstants.DELETE_PLUGIN, str);
            this.plugins.remove(str);
            if (isPluginPinned(str)) {
                setPluginPinned(str, false);
            }
            if (callback != null) {
                callback.run((pyObjectCallAttr == null || !pyObjectCallAttr.toBoolean()) ? "Failed to delete plugin" : null);
            }
        } catch (Throwable th) {
            FileLog.e("Unexpected error deleting plugin " + str, th);
            this.plugins.remove(str);
            removeHooksByPluginId(str);
            invalidatePluginSettings(str);
            clearPluginSettingsPreferences(str);
            removeMenuItemsByPluginId(str);
            NotificationCenter.getGlobalInstance().lambda$postNotificationNameOnUIThread$1(NotificationCenter.pluginsUpdated, new Object[0]);
            if (callback != null) {
                callback.run("Error during plugin deletion: " + th.getMessage());
            }
        }
    }

    public void loadPluginFromFile(String str, Utilities.Callback<String> callback) {
        PyObject pyObject = this.pluginManagerClass;
        if (pyObject == null) {
            if (callback != null) {
                callback.run("Plugin manager not initialized");
                return;
            }
            return;
        }
        String str2 = null;
        try {
            PyObject pyObjectCallAttr = pyObject.callAttr(PluginsConstants.LOAD_PLUGIN_FROM_FILE, str);
            if (pyObjectCallAttr == null) {
                FileLog.e("Python call to load_plugin_from_file for " + str + " returned null.");
                if (callback != null) {
                    callback.run("Failed to load plugin (Python returned null).");
                    return;
                }
                return;
            }
            String string = pyObjectCallAttr.toString();
            try {
                Plugin pluginExtractPluginData = extractPluginData(string);
                if (pluginExtractPluginData != null) {
                    this.plugins.put(string, pluginExtractPluginData);
                    loadPluginSettings(string);
                }
                notifyPluginsChanged(string);
                if (callback != null) {
                    callback.run(null);
                }
            } catch (Throwable th) {
                str2 = string;
                th = th;
                FileLog.e("Unexpected error loading plugin from file: " + str, th);
                if (str2 != null) {
                    removeHooksByPluginId(str2);
                    invalidatePluginSettings(str2);
                    removeMenuItemsByPluginId(str2);
                    this.plugins.remove(str2);
                }
                notifyPluginsChanged(str2);
                if (callback != null) {
                    callback.run(th.getMessage());
                }
            }
        } catch (Throwable th2) {
            th = th2;
        }
    }

    public String getPluginPath(String str) {
        if (TextUtils.isEmpty(str)) {
            return null;
        }
        return String.format("%s/%s.py", this.pluginsDir.getAbsolutePath(), str);
    }

    public PluginValidationResult validatePluginFromFile(String str) {
        if (this.pluginManagerClass == null) {
            return new PluginValidationResult(null, "Plugin manager not initialized.");
        }
        File file = new File(str);
        if (!file.exists()) {
            return new PluginValidationResult(null, "Plugin file not found.");
        }
        try {
            PyObject pyObjectCallAttr = this.pluginManagerClass.callAttr(PluginsConstants.VALIDATE_PLUGIN_FROM_FILE, file.getAbsolutePath());
            if (pyObjectCallAttr == null) {
                return new PluginValidationResult(null, "Plugin file is invalid, metadata not found.");
            }
            Plugin plugin = new Plugin(PyObjectUtils.getString(pyObjectCallAttr, PluginsConstants.PLUGIN_ID, null, true), PyObjectUtils.getString(pyObjectCallAttr, PluginsConstants.PLUGIN_NAME, null, true));
            plugin.setAuthor(PyObjectUtils.getString(pyObjectCallAttr, PluginsConstants.PLUGIN_AUTHOR, LocaleController.getString(R.string.PluginNoAuthor), true));
            plugin.setDescription(PyObjectUtils.getString(pyObjectCallAttr, PluginsConstants.PLUGIN_DESCRIPTION, LocaleController.getString(R.string.PluginNoDescription), true));
            plugin.setIcon(PyObjectUtils.getString(pyObjectCallAttr, "icon", null, true));
            plugin.setVersion(PyObjectUtils.getString(pyObjectCallAttr, PluginsConstants.PLUGIN_VERSION, "1.0", true));
            return new PluginValidationResult(plugin, null);
        } catch (Throwable th) {
            FileLog.e("Unexpected error validating plugin " + str, th);
            return new PluginValidationResult(null, th.getMessage());
        }
    }

    public void showInstallDialog(BaseFragment baseFragment, MessageObject messageObject) {
        if (baseFragment == null || !AndroidUtilities.isActivityRunning(baseFragment.getParentActivity()) || messageObject == null) {
            return;
        }
        showInstallDialog(baseFragment, InstallPluginBottomSheet.PluginInstallParams.of(messageObject));
    }

    public void showInstallDialog(BaseFragment baseFragment, String str, boolean z) {
        if (baseFragment == null || !AndroidUtilities.isActivityRunning(baseFragment.getParentActivity()) || TextUtils.isEmpty(str)) {
            return;
        }
        showInstallDialog(baseFragment, new InstallPluginBottomSheet.PluginInstallParams(str, z));
    }

    public void showInstallDialog(final BaseFragment baseFragment, InstallPluginBottomSheet.PluginInstallParams pluginInstallParams) {
        if (baseFragment == null || !AndroidUtilities.isActivityRunning(baseFragment.getParentActivity()) || TextUtils.isEmpty(pluginInstallParams.filePath)) {
            return;
        }
        File file = new File(pluginInstallParams.filePath);
        final String strFetchParameterValue = fetchParameterValue(pluginInstallParams.filePath, "__name__");
        if (TextUtils.isEmpty(strFetchParameterValue) && file.exists()) {
            strFetchParameterValue = file.getName();
        }
        if (!ExteraConfig.pluginsEngine) {
            BulletinFactory.of(baseFragment).createSimpleBulletin(R.raw.error, LocaleController.formatString(R.string.PluginNotEnabled, strFetchParameterValue), LocaleController.getString(R.string.Enable), 2750, new Runnable() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda6
                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                @Override // java.lang.Runnable
                public final void run() {
                    baseFragment.presentFragment(new PluginsActivity());
                }
            }).show();
            return;
        }
        final PluginValidationResult pluginValidationResultValidatePluginFromFile = validatePluginFromFile(pluginInstallParams.filePath);
        if (pluginValidationResultValidatePluginFromFile.plugin != null) {
            new InstallPluginBottomSheet(baseFragment, pluginValidationResultValidatePluginFromFile, pluginInstallParams).show();
        } else {
            AndroidUtilities.runOnUIThread(new Runnable() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda7
                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                @Override // java.lang.Runnable
                public final void run() {
                    BaseFragment baseFragment2 = baseFragment;
                    BulletinFactory.of(baseFragment2).createSimpleBulletin(R.raw.error, LocaleController.formatString(R.string.PluginInstallError, strFetchParameterValue), LocaleController.getString(R.string.Copy), new Runnable() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda10
                        /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                        @Override // java.lang.Runnable
                        public final void run() {
                            PluginsController.$r8$lambda$PYpRN1ZVeeVoYZZ6uaEv3hOsa6Q(pluginValidationResult, baseFragment2);
                        }
                    }).show();
                }
            });
        }
    }

    public static /* synthetic */ void $r8$lambda$PYpRN1ZVeeVoYZZ6uaEv3hOsa6Q(PluginValidationResult pluginValidationResult, BaseFragment baseFragment) {
        if (AndroidUtilities.addToClipboard(pluginValidationResult.error)) {
            BulletinFactory.of(baseFragment).createCopyBulletin(LocaleController.getString(R.string.TextCopied)).show();
        }
    }

    public List<SettingItem> parsePySettingDefinitions(List<PyObject> list) {
        Object inputSetting;
        ArrayList arrayList = new ArrayList(list.size());
        for (PyObject pyObject : list) {
            if (pyObject != null) {
                Object dividerSetting = null;
                String string = PyObjectUtils.getString(pyObject, PluginsConstants.Settings.TYPE, null);
                if (string != null) {
                    String string2 = PyObjectUtils.getString(pyObject, PluginsConstants.Settings.KEY, null);
                    String string3 = PyObjectUtils.getString(pyObject, "text", null);
                    String string4 = PyObjectUtils.getString(pyObject, "subtext", null);
                    String string5 = PyObjectUtils.getString(pyObject, "icon", null);
                    PyObject pyObject2 = pyObject.get((Object) PluginsConstants.Settings.ON_CHANGE);
                    PyObject pyObject3 = pyObject.get((Object) PluginsConstants.Settings.DEFAULT);
                    switch (string) {
                        case "header":
                            if (string3 != null) {
                                dividerSetting = new HeaderSetting(string3);
                                break;
                            }
                        case "switch":
                            if (string2 != null && string3 != null && pyObject3 != null) {
                                inputSetting = new SwitchSetting(string2, string3, pyObject3.toBoolean(), string4, string5, pyObject2);
                            }
                            dividerSetting = inputSetting;
                        case "selector":
                            String[] stringArray = PyObjectUtils.getStringArray(pyObject, PluginsConstants.Settings.ITEMS, null);
                            if (string2 != null && string3 != null && stringArray != null && stringArray.length != 0 && pyObject3 != null) {
                                inputSetting = new SelectorSetting(string2, string3, pyObject3.toInt(), stringArray, string5, pyObject2);
                            }
                            dividerSetting = inputSetting;
                        case "input":
                            if (string2 != null && string3 != null) {
                                inputSetting = new InputSetting(string2, string3, pyObject3 != null ? pyObject3.toString() : "", string4, string5, pyObject2);
                                dividerSetting = inputSetting;
                                break;
                            }
                        case "text":
                            boolean z = PyObjectUtils.getBoolean(pyObject, PluginsConstants.Settings.ACCENT, false);
                            boolean z2 = PyObjectUtils.getBoolean(pyObject, PluginsConstants.Settings.RED, false);
                            PyObject pyObject4 = pyObject.get((Object) "on_click");
                            PyObject pyObject5 = pyObject.get((Object) PluginsConstants.Settings.CREATE_SUB_FRAGMENT);
                            if (string3 != null) {
                                dividerSetting = new TextSetting(string3, string4, string5, z, z2, pyObject4, pyObject5);
                                break;
                            }
                        case "divider":
                            dividerSetting = new DividerSetting(string3);
                            break;
                    }
                    if (dividerSetting != null) {
                        arrayList.add(dividerSetting);
                    }
                }
            }
        }
        return arrayList;
    }

    public void loadPluginSettings() {
        loadPluginSettings(null);
    }

    public void loadPluginSettings(final String str) {
        if (this.pluginManagerClass == null) {
            return;
        }
        if (TextUtils.isEmpty(str)) {
            for (String str2 : this.plugins.keySet()) {
                Plugin plugin = this.plugins.get(str2);
                if (plugin != null && plugin.isEnabled() && plugin.getErrorMessage() == null) {
                    loadPluginSettings(str2);
                } else if (plugin != null) {
                    invalidatePluginSettings(str2);
                }
            }
            return;
        }
        Utilities.pluginsQueue.postRunnable(new Runnable() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda11
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.lambda$loadPluginSettings$7(str);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$loadPluginSettings$7(final String str) {
        try {
            Plugin plugin = this.plugins.get(str);
            if (plugin != null && plugin.isEnabled() && !plugin.hasError()) {
                PyObject pyObjectCallAttr = this.pluginManagerClass.callAttr(PluginsConstants.LOAD_SETTINGS, str);
                if (pyObjectCallAttr == null) {
                    invalidatePluginSettings(str);
                    return;
                }
                List<PyObject> listAsList = pyObjectCallAttr.asList();
                if (listAsList.isEmpty()) {
                    invalidatePluginSettings(str);
                    return;
                }
                this.settings.put(str, parsePySettingDefinitions(listAsList));
                FileLog.d("Registered settings for plugin " + str);
                AndroidUtilities.runOnUIThread(new Runnable() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda3
                    /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                    @Override // java.lang.Runnable
                    public final void run() {
                        NotificationCenter.getGlobalInstance().lambda$postNotificationNameOnUIThread$1(NotificationCenter.pluginSettingsRegistered, str);
                    }
                });
                return;
            }
            invalidatePluginSettings(str);
        } catch (Throwable th) {
            FileLog.e(th);
            invalidatePluginSettings(str);
        }
    }

    public boolean hasPluginSettings(String str) {
        if (TextUtils.isEmpty(str)) {
            return false;
        }
        return this.settings.containsKey(str);
    }

    public void invalidatePluginSettings(final String str) {
        if (TextUtils.isEmpty(str)) {
            return;
        }
        this.settings.remove(str);
        AndroidUtilities.runOnUIThread(new Runnable() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda12
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.lang.Runnable
            public final void run() {
                NotificationCenter.getGlobalInstance().lambda$postNotificationNameOnUIThread$1(NotificationCenter.pluginSettingsUnregistered, str);
            }
        });
    }

    public void clearPluginSettingsPreferences(final String str) {
        SharedPreferences sharedPreferences;
        if (TextUtils.isEmpty(str) || (sharedPreferences = this.preferences) == null) {
            return;
        }
        final SharedPreferences.Editor editorEdit = sharedPreferences.edit();
        Stream streamFilter = Collection.EL.stream(this.preferences.getAll().keySet()).filter(new Predicate() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda17
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Predicate and(Predicate predicate) {
                return Predicate$CC.$default$and(this, predicate);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Predicate negate() {
                return Predicate$CC.$default$negate(this);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Predicate or(Predicate predicate) {
                return Predicate$CC.$default$or(this, predicate);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.util.function.Predicate
            public final boolean test(Object obj) {
                return ((String) obj).startsWith(PluginsController.PREF_SETTING_PREFIX + str + "_");
            }
        });
        Objects.requireNonNull(editorEdit);
        streamFilter.forEach(new Consumer() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda18
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.util.function.Consumer
            /* JADX INFO: renamed from: accept */
            public final void z(Object obj) {
                editorEdit.remove((String) obj);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Consumer andThen(Consumer consumer) {
                return Consumer$CC.$default$andThen(this, consumer);
            }
        });
        editorEdit.apply();
        String str2 = PREF_PLUGIN_ENABLED_KEY_PREFIX + str;
        if (ExteraConfig.preferences.contains(str2)) {
            ExteraConfig.editor.remove(str2).apply();
        }
    }

    public boolean hasPluginSettingsPreferences(final String str) {
        SharedPreferences sharedPreferences;
        if (TextUtils.isEmpty(str) || (sharedPreferences = this.preferences) == null) {
            return false;
        }
        return Collection.EL.stream(sharedPreferences.getAll().keySet()).anyMatch(new Predicate() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda23
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Predicate and(Predicate predicate) {
                return Predicate$CC.$default$and(this, predicate);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Predicate negate() {
                return Predicate$CC.$default$negate(this);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Predicate or(Predicate predicate) {
                return Predicate$CC.$default$or(this, predicate);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.util.function.Predicate
            public final boolean test(Object obj) {
                return ((String) obj).startsWith(PluginsController.PREF_SETTING_PREFIX + str + "_");
            }
        });
    }

    public boolean getPluginSettingBoolean(String str, String str2, boolean z) {
        return (this.preferences == null || TextUtils.isEmpty(str) || TextUtils.isEmpty(str2)) ? z : this.preferences.getBoolean(getSettingPrefKey(str, str2), z);
    }

    public String getPluginSettingString(String str, String str2, String str3) {
        return (this.preferences == null || TextUtils.isEmpty(str) || TextUtils.isEmpty(str2)) ? str3 : this.preferences.getString(getSettingPrefKey(str, str2), str3);
    }

    public int getPluginSettingInt(String str, String str2, int i) {
        return (this.preferences == null || TextUtils.isEmpty(str) || TextUtils.isEmpty(str2)) ? i : this.preferences.getInt(getSettingPrefKey(str, str2), i);
    }

    public void setPluginSettingBoolean(String str, String str2, boolean z) {
        if (this.preferences == null || TextUtils.isEmpty(str) || TextUtils.isEmpty(str2)) {
            return;
        }
        this.preferences.edit().putBoolean(getSettingPrefKey(str, str2), z).apply();
        loadPluginSettings(str);
    }

    public void setPluginSettingString(String str, String str2, String str3) {
        if (this.preferences == null || TextUtils.isEmpty(str) || TextUtils.isEmpty(str2)) {
            return;
        }
        this.preferences.edit().putString(getSettingPrefKey(str, str2), str3).apply();
        loadPluginSettings(str);
    }

    public void setPluginSettingInt(String str, String str2, int i) {
        if (this.preferences == null || TextUtils.isEmpty(str) || TextUtils.isEmpty(str2)) {
            return;
        }
        this.preferences.edit().putInt(getSettingPrefKey(str, str2), i).apply();
        loadPluginSettings(str);
    }

    public void addEventHook(String str, String str2, boolean z, int i) {
        if (TextUtils.isEmpty(str) || TextUtils.isEmpty(str2)) {
            return;
        }
        List list = (List) ConcurrentMap$EL.computeIfAbsent(this.hooks, str, new Function() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda13
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Function andThen(Function function) {
                return Function$CC.$default$andThen(this, function);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.util.function.Function
            public final Object apply(Object obj) {
                return PluginsController.m272$r8$lambda$vDgeSojHvZlZu9XtFrnR1Q3lAk((String) obj);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Function compose(Function function) {
                return Function$CC.$default$compose(this, function);
            }
        });
        EventHookRecord eventHookRecord = new EventHookRecord(str2, z, i);
        if (list.contains(eventHookRecord)) {
            return;
        }
        list.add(eventHookRecord);
        FileLog.d("Added event hook '" + str2 + "' for plugin " + str);
        this.interestedPluginsCache.clear();
    }

    /* JADX DEBUG: Can't inline method, not implemented redirect type for insn: 0x0002: CONSTRUCTOR  A[MD:():void (c)] (LINE:783) call: java.util.concurrent.CopyOnWriteArrayList.<init>():void type: CONSTRUCTOR */
    /* JADX INFO: renamed from: $r8$lambda$vDg-eSojHvZlZu9XtFrnR1Q3lAk, reason: not valid java name */
    public static /* synthetic */ List m272$r8$lambda$vDgeSojHvZlZu9XtFrnR1Q3lAk(String str) {
        return new CopyOnWriteArrayList();
    }

    public void removeEventHook(String str, final String str2) {
        List<HookRecord> list;
        if (TextUtils.isEmpty(str) || TextUtils.isEmpty(str2) || (list = this.hooks.get(str)) == null || !Collection.EL.removeIf(list, new Predicate() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda16
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Predicate and(Predicate predicate) {
                return Predicate$CC.$default$and(this, predicate);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Predicate negate() {
                return Predicate$CC.$default$negate(this);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Predicate or(Predicate predicate) {
                return Predicate$CC.$default$or(this, predicate);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.util.function.Predicate
            public final boolean test(Object obj) {
                return PluginsController.m269$r8$lambda$d8S2I0mqZ4RQ7lkdAue7VkCZdM(str2, (HookRecord) obj);
            }
        })) {
            return;
        }
        FileLog.d("Removed event hook(s) matching name '" + str2 + "' for plugin " + str);
        if (list.isEmpty()) {
            this.hooks.remove(str);
        }
        this.interestedPluginsCache.clear();
    }

    /* JADX INFO: renamed from: $r8$lambda$d8S2I0mqZ4RQ7lkdA-ue7VkCZdM, reason: not valid java name */
    public static /* synthetic */ boolean m269$r8$lambda$d8S2I0mqZ4RQ7lkdAue7VkCZdM(String str, HookRecord hookRecord) {
        return (hookRecord instanceof EventHookRecord) && Objects.equals(((EventHookRecord) hookRecord).getHookName(), str);
    }

    public void addXposedHook(String str, XC_MethodHook.Unhook unhook) {
        if (TextUtils.isEmpty(str) || unhook == null) {
            return;
        }
        List list = (List) ConcurrentMap$EL.computeIfAbsent(this.hooks, str, new Function() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda8
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Function andThen(Function function) {
                return Function$CC.$default$andThen(this, function);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.util.function.Function
            public final Object apply(Object obj) {
                return PluginsController.$r8$lambda$4_UFNqBgRMLbGV83zVRkvCFfrmY((String) obj);
            }

            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            public /* synthetic */ Function compose(Function function) {
                return Function$CC.$default$compose(this, function);
            }
        });
        XposedHookRecord xposedHookRecord = new XposedHookRecord(unhook);
        if (list.contains(xposedHookRecord)) {
            return;
        }
        list.add(xposedHookRecord);
        FileLog.d("Added Xposed hook for plugin " + str);
        this.interestedPluginsCache.clear();
    }

    /* JADX DEBUG: Can't inline method, not implemented redirect type for insn: 0x0002: CONSTRUCTOR  A[MD:():void (c)] (LINE:814) call: java.util.concurrent.CopyOnWriteArrayList.<init>():void type: CONSTRUCTOR */
    public static /* synthetic */ List $r8$lambda$4_UFNqBgRMLbGV83zVRkvCFfrmY(String str) {
        return new CopyOnWriteArrayList();
    }

    public void removeXposedHook(String str, XC_MethodHook.Unhook unhook) {
        List<HookRecord> list;
        XposedHookRecord xposedHookRecord;
        boolean z;
        if (TextUtils.isEmpty(str) || unhook == null || (list = this.hooks.get(str)) == null) {
            return;
        }
        Iterator<HookRecord> it = list.iterator();
        while (true) {
            if (!it.hasNext()) {
                xposedHookRecord = null;
                z = false;
                break;
            }
            HookRecord next = it.next();
            if (next instanceof XposedHookRecord) {
                xposedHookRecord = (XposedHookRecord) next;
                if (next.matches(unhook)) {
                    next.cleanup();
                    z = true;
                    break;
                }
            }
        }
        if (xposedHookRecord != null) {
            list.remove(xposedHookRecord);
            this.interestedPluginsCache.clear();
        }
        if (z && list.isEmpty()) {
            this.hooks.remove(str);
        }
    }

    public void removeHooksByPluginId(String str) {
        List<HookRecord> listRemove;
        if (TextUtils.isEmpty(str) || (listRemove = this.hooks.remove(str)) == null) {
            return;
        }
        Iterator<HookRecord> it = listRemove.iterator();
        while (it.hasNext()) {
            it.next().cleanup();
        }
        FileLog.d("Removed all (" + listRemove.size() + ") hooks for plugin " + str);
        this.interestedPluginsCache.clear();
    }

    public String addMenuItem(String str, PyObject pyObject) {
        if (!ExteraConfig.pluginsSafeMode && pyObject != null) {
            try {
                final MenuItemRecord menuItemRecord = new MenuItemRecord(str, pyObject);
                if (menuItemRecord.menuType == null) {
                    return null;
                }
                this.menuItemsById.put(menuItemRecord.itemId, menuItemRecord);
                ConcurrentMap$EL.compute(this.menuItemsByMenuType, menuItemRecord.menuType, new BiFunction() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda0
                    /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                    public /* synthetic */ BiFunction andThen(Function function) {
                        return BiFunction$CC.$default$andThen(this, function);
                    }

                    /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                    @Override // java.util.function.BiFunction
                    public final Object apply(Object obj, Object obj2) {
                        return PluginsController.$r8$lambda$I3MPRydMdhcNZuE41Bh8k_k8b2o(menuItemRecord, (String) obj, (CopyOnWriteArrayList) obj2);
                    }
                });
                FileLog.d("Added menu item: " + menuItemRecord.itemId + " for plugin " + str + " in type " + menuItemRecord.menuType);
                AndroidUtilities.runOnUIThread(new Runnable() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda1
                    /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                    @Override // java.lang.Runnable
                    public final void run() {
                        NotificationCenter.getInstance(UserConfig.selectedAccount).lambda$postNotificationNameOnUIThread$1(NotificationCenter.pluginMenuItemsUpdated, new Object[0]);
                    }
                });
                return menuItemRecord.itemId;
            } catch (Exception unused) {
            }
        }
        return null;
    }

    public static /* synthetic */ CopyOnWriteArrayList $r8$lambda$I3MPRydMdhcNZuE41Bh8k_k8b2o(final MenuItemRecord menuItemRecord, String str, CopyOnWriteArrayList copyOnWriteArrayList) {
        ArrayList arrayList;
        if (copyOnWriteArrayList == null) {
            arrayList = new ArrayList();
        } else {
            arrayList = new ArrayList(copyOnWriteArrayList);
            Collection.EL.removeIf(arrayList, new Predicate() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda14
                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                public /* synthetic */ Predicate and(Predicate predicate) {
                    return Predicate$CC.$default$and(this, predicate);
                }

                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                public /* synthetic */ Predicate negate() {
                    return Predicate$CC.$default$negate(this);
                }

                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                public /* synthetic */ Predicate or(Predicate predicate) {
                    return Predicate$CC.$default$or(this, predicate);
                }

                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                @Override // java.util.function.Predicate
                public final boolean test(Object obj) {
                    return ((MenuItemRecord) obj).itemId.equals(menuItemRecord.itemId);
                }
            });
        }
        arrayList.add(menuItemRecord);
        j$.util.List.EL.sort(arrayList, Comparator.EL.reversed(Comparator.CC.comparingInt(new ToIntFunction() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda15
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.util.function.ToIntFunction
            public final int applyAsInt(Object obj) {
                return ((MenuItemRecord) obj).priority;
            }
        })));
        return new CopyOnWriteArrayList(arrayList);
    }

    public boolean removeMenuItem(String str, String str2) {
        MenuItemRecord menuItemRecordRemove;
        if (TextUtils.isEmpty(str2) || (menuItemRecordRemove = this.menuItemsById.remove(str2)) == null || menuItemRecordRemove.menuType == null) {
            return false;
        }
        if (!menuItemRecordRemove.pluginId.equals(str)) {
            this.menuItemsById.put(str2, menuItemRecordRemove);
            return false;
        }
        CopyOnWriteArrayList<MenuItemRecord> copyOnWriteArrayList = this.menuItemsByMenuType.get(menuItemRecordRemove.menuType);
        if (copyOnWriteArrayList != null) {
            copyOnWriteArrayList.remove(menuItemRecordRemove);
        }
        FileLog.d("Removed menu item: " + str2 + " for plugin " + str);
        AndroidUtilities.runOnUIThread(new Runnable() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda19
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.lang.Runnable
            public final void run() {
                NotificationCenter.getInstance(UserConfig.selectedAccount).lambda$postNotificationNameOnUIThread$1(NotificationCenter.pluginMenuItemsUpdated, new Object[0]);
            }
        });
        return true;
    }

    public void removeMenuItemsByPluginId(String str) {
        if (TextUtils.isEmpty(str)) {
            return;
        }
        ArrayList arrayList = new ArrayList();
        for (MenuItemRecord menuItemRecord : this.menuItemsById.values()) {
            if (menuItemRecord.pluginId.equals(str)) {
                arrayList.add(menuItemRecord.itemId);
            }
        }
        int size = arrayList.size();
        int i = 0;
        while (i < size) {
            Object obj = arrayList.get(i);
            i++;
            removeMenuItem(str, (String) obj);
        }
        FileLog.d("Removed all menu items for plugin: " + str);
    }

    public List<MenuItemRecord> getMenuItemsForLocation(String str, MenuContextBuilder menuContextBuilder) {
        if (menuContextBuilder == null) {
            return getMenuItemsForLocation(str, new HashMap());
        }
        return getMenuItemsForLocation(str, menuContextBuilder.build());
    }

    public List<MenuItemRecord> getMenuItemsForLocation(String str, Map<String, Object> map) {
        if (ExteraConfig.pluginsSafeMode || TextUtils.isEmpty(str)) {
            return Collections.EMPTY_LIST;
        }
        CopyOnWriteArrayList<MenuItemRecord> copyOnWriteArrayList = this.menuItemsByMenuType.get(str);
        if (copyOnWriteArrayList == null || copyOnWriteArrayList.isEmpty()) {
            return Collections.EMPTY_LIST;
        }
        ArrayList arrayList = new ArrayList();
        for (MenuItemRecord menuItemRecord : copyOnWriteArrayList) {
            Plugin plugin = this.plugins.get(menuItemRecord.pluginId);
            if (plugin != null && plugin.isEnabled() && !plugin.hasError() && menuItemRecord.checkCondition(map)) {
                arrayList.add(menuItemRecord);
            }
        }
        return arrayList;
    }

    private void notifyPluginsChanged(final String str) {
        AndroidUtilities.runOnUIThread(new Runnable() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda5
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.lang.Runnable
            public final void run() {
                PluginsController.$r8$lambda$TLY_56QFtC5k0lwWgtPp72pwiAE(str);
            }
        });
    }

    public static /* synthetic */ void $r8$lambda$TLY_56QFtC5k0lwWgtPp72pwiAE(String str) {
        NotificationCenter.getGlobalInstance().lambda$postNotificationNameOnUIThread$1(NotificationCenter.pluginsUpdated, str);
        NotificationCenter.getInstance(UserConfig.selectedAccount).lambda$postNotificationNameOnUIThread$1(NotificationCenter.pluginMenuItemsUpdated, str);
    }

    private List<String> getInterestedPluginIds(String str) {
        if (TextUtils.isEmpty(str)) {
            return Collections.EMPTY_LIST;
        }
        List<String> list = this.interestedPluginsCache.get(str);
        if (list == null) {
            FileLog.d("Cache miss for event: " + str);
            HashMap map = new HashMap();
            for (Map.Entry<String, List<HookRecord>> entry : this.hooks.entrySet()) {
                String key = entry.getKey();
                int priority = Integer.MIN_VALUE;
                boolean z = false;
                for (HookRecord hookRecord : entry.getValue()) {
                    if (hookRecord instanceof EventHookRecord) {
                        EventHookRecord eventHookRecord = (EventHookRecord) hookRecord;
                        if (hookRecord.matches(str)) {
                            if (eventHookRecord.getPriority() > priority) {
                                priority = eventHookRecord.getPriority();
                            }
                            z = true;
                        }
                    }
                }
                if (z) {
                    map.put(key, Integer.valueOf(priority));
                }
            }
            ArrayList arrayList = new ArrayList(map.entrySet());
            j$.util.List.EL.sort(arrayList, new java.util.Comparator() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda20
                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                @Override // java.util.Comparator
                public final int compare(Object obj, Object obj2) {
                    return PluginsController.m265$r8$lambda$DvtdrZo_QkcspgJuBlRLRYLCY((Map.Entry) obj, (Map.Entry) obj2);
                }
            });
            final List list2 = (List) Collection.EL.stream(arrayList).map(new Function() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda21
                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                public /* synthetic */ Function andThen(Function function) {
                    return Function$CC.$default$andThen(this, function);
                }

                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                @Override // java.util.function.Function
                public final Object apply(Object obj) {
                    return (String) ((Map.Entry) obj).getKey();
                }

                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                public /* synthetic */ Function compose(Function function) {
                    return Function$CC.$default$compose(this, function);
                }
            }).collect(Collectors.toList());
            list = (List) ConcurrentMap$EL.computeIfAbsent(this.interestedPluginsCache, str, new Function() { // from class: com.exteragram.messenger.plugins.PluginsController$$ExternalSyntheticLambda22
                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                public /* synthetic */ Function andThen(Function function) {
                    return Function$CC.$default$andThen(this, function);
                }

                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                @Override // java.util.function.Function
                public final Object apply(Object obj) {
                    return PluginsController.$r8$lambda$SSQftzL0UOlGZZw3MH7bW4nzMA0(list2, (String) obj);
                }

                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                public /* synthetic */ Function compose(Function function) {
                    return Function$CC.$default$compose(this, function);
                }
            });
            if (!list.isEmpty()) {
                FileLog.d("Calculated and cached potential plugins for '" + str + "': " + list);
            }
        }
        if (list.isEmpty()) {
            return Collections.EMPTY_LIST;
        }
        ArrayList arrayList2 = new ArrayList();
        for (String str2 : list) {
            Plugin plugin = this.plugins.get(str2);
            if (plugin != null && plugin.isEnabled() && plugin.getErrorMessage() == null) {
                arrayList2.add(str2);
            }
        }
        return arrayList2;
    }

    /* JADX INFO: renamed from: $r8$lambda$D-vtdrZo_QkcspgJu-BlRLRYLCY, reason: not valid java name */
    public static /* synthetic */ int m265$r8$lambda$DvtdrZo_QkcspgJuBlRLRYLCY(Map.Entry entry, Map.Entry entry2) {
        int iCompare = Integer.compare(((Integer) entry2.getValue()).intValue(), ((Integer) entry.getValue()).intValue());
        return iCompare == 0 ? ((String) entry.getKey()).compareTo((String) entry2.getKey()) : iCompare;
    }

    @Override // com.exteragram.messenger.plugins.hooks.PluginsHooks
    public TLObject executePreRequestHook(String str, int i, TLObject tLObject) {
        PyObject pyObject;
        PyObject pyObject2;
        if (this.pluginManagerClass != null && !ExteraConfig.pluginsSafeMode) {
            List<String> interestedPluginIds = getInterestedPluginIds(str);
            if (!interestedPluginIds.isEmpty()) {
                try {
                    PyObject pyObjectCallAttrThrows = this.pluginManagerClass.callAttrThrows(PluginsConstants.PRE_REQUEST_HOOK, interestedPluginIds.toArray(), str, Integer.valueOf(i), tLObject);
                    if (pyObjectCallAttrThrows != null && (pyObject = pyObjectCallAttrThrows.get((Object) PluginsConstants.STRATEGY)) != null) {
                        String string = pyObject.toString();
                        if (string.endsWith(PluginsConstants.Strategy.CANCEL)) {
                            return null;
                        }
                        if (string.endsWith(PluginsConstants.Strategy.MODIFY) && (pyObject2 = pyObjectCallAttrThrows.get((Object) PluginsConstants.REQUEST)) != null) {
                            return (TLObject) pyObject2.toJava(TLObject.class);
                        }
                    }
                } catch (Throwable th) {
                    FileLog.e("Failed to execute pre_request_hook for " + str, th);
                }
            }
        }
        return tLObject;
    }

    @Override // com.exteragram.messenger.plugins.hooks.PluginsHooks
    public PluginsHooks.PostRequestResult executePostRequestHook(String str, int i, TLObject tLObject, TLRPC.TL_error tL_error) {
        PluginsHooks.PostRequestResult postRequestResult = new PluginsHooks.PostRequestResult(tLObject, tL_error);
        if (this.pluginManagerClass != null && !ExteraConfig.pluginsSafeMode) {
            List<String> interestedPluginIds = getInterestedPluginIds(str);
            if (!interestedPluginIds.isEmpty()) {
                try {
                    PyObject pyObjectCallAttrThrows = this.pluginManagerClass.callAttrThrows(PluginsConstants.POST_REQUEST_HOOK, interestedPluginIds.toArray(), str, Integer.valueOf(i), tLObject, tL_error);
                    if (pyObjectCallAttrThrows != null) {
                        PyObject pyObject = pyObjectCallAttrThrows.get((Object) PluginsConstants.RESPONSE);
                        PyObject pyObject2 = pyObjectCallAttrThrows.get((Object) PluginsConstants.ERROR);
                        if (pyObject != null) {
                            tLObject = (TLObject) pyObject.toJava(TLObject.class);
                        }
                        if (pyObject2 != null) {
                            tL_error = (TLRPC.TL_error) pyObject2.toJava(TLRPC.TL_error.class);
                        }
                        return new PluginsHooks.PostRequestResult(tLObject, tL_error);
                    }
                } catch (Throwable th) {
                    FileLog.e("Failed to execute post_request_hook for " + str, th);
                }
            }
        }
        return postRequestResult;
    }

    @Override // com.exteragram.messenger.plugins.hooks.PluginsHooks
    public TLRPC.Update executeUpdateHook(String str, int i, TLRPC.Update update) {
        PyObject pyObject;
        if (this.pluginManagerClass != null && !ExteraConfig.pluginsSafeMode) {
            List<String> interestedPluginIds = getInterestedPluginIds(str);
            if (!interestedPluginIds.isEmpty()) {
                try {
                    PyObject pyObjectCallAttrThrows = this.pluginManagerClass.callAttrThrows(PluginsConstants.ON_UPDATE_HOOK, interestedPluginIds.toArray(), str, Integer.valueOf(i), update);
                    if (pyObjectCallAttrThrows != null) {
                        String string = PyObjectUtils.getString(pyObjectCallAttrThrows, PluginsConstants.STRATEGY, null);
                        if (!TextUtils.isEmpty(string)) {
                            if (string.endsWith(PluginsConstants.Strategy.CANCEL)) {
                                return null;
                            }
                            if (string.endsWith(PluginsConstants.Strategy.MODIFY) && (pyObject = pyObjectCallAttrThrows.get((Object) PluginsConstants.UPDATE)) != null) {
                                return (TLRPC.Update) pyObject.toJava(TLRPC.Update.class);
                            }
                        }
                    }
                } catch (Throwable th) {
                    FileLog.e("Failed to execute on_update_hook for " + str, th);
                }
            }
        }
        return update;
    }

    @Override // com.exteragram.messenger.plugins.hooks.PluginsHooks
    public TLRPC.Updates executeUpdatesHook(String str, int i, TLRPC.Updates updates) {
        PyObject pyObject;
        if (this.pluginManagerClass != null && !ExteraConfig.pluginsSafeMode) {
            List<String> interestedPluginIds = getInterestedPluginIds(str);
            if (!interestedPluginIds.isEmpty()) {
                try {
                    PyObject pyObjectCallAttrThrows = this.pluginManagerClass.callAttrThrows(PluginsConstants.ON_UPDATES_HOOK, interestedPluginIds.toArray(), str, Integer.valueOf(i), updates);
                    if (pyObjectCallAttrThrows != null) {
                        String string = PyObjectUtils.getString(pyObjectCallAttrThrows, PluginsConstants.STRATEGY, null);
                        if (!TextUtils.isEmpty(string)) {
                            if (string.endsWith(PluginsConstants.Strategy.CANCEL)) {
                                return null;
                            }
                            if (string.endsWith(PluginsConstants.Strategy.MODIFY) && (pyObject = pyObjectCallAttrThrows.get((Object) PluginsConstants.UPDATES)) != null) {
                                return (TLRPC.Updates) pyObject.toJava(TLRPC.Updates.class);
                            }
                        }
                    }
                } catch (Throwable th) {
                    FileLog.e("Failed to execute execute_on_updates_hook for " + str, th);
                }
            }
        }
        return updates;
    }

    @Override // com.exteragram.messenger.plugins.hooks.PluginsHooks
    public SendMessagesHelper.SendMessageParams executeSendMessageHook(int i, SendMessagesHelper.SendMessageParams sendMessageParams) {
        PyObject pyObject;
        if (this.pluginManagerClass != null && !ExteraConfig.pluginsSafeMode) {
            List<String> interestedPluginIds = getInterestedPluginIds(PluginsConstants.SEND_MESSAGE_HOOK);
            if (!interestedPluginIds.isEmpty()) {
                try {
                    PyObject pyObjectCallAttrThrows = this.pluginManagerClass.callAttrThrows(PluginsConstants.ON_SEND_MESSAGE_HOOK, interestedPluginIds.toArray(), Integer.valueOf(i), sendMessageParams);
                    if (pyObjectCallAttrThrows != null) {
                        String string = PyObjectUtils.getString(pyObjectCallAttrThrows, PluginsConstants.STRATEGY, null);
                        if (!TextUtils.isEmpty(string)) {
                            if (string.endsWith(PluginsConstants.Strategy.CANCEL)) {
                                return null;
                            }
                            if (string.endsWith(PluginsConstants.Strategy.MODIFY) && (pyObject = pyObjectCallAttrThrows.get((Object) PluginsConstants.PARAMS)) != null) {
                                return (SendMessagesHelper.SendMessageParams) pyObject.toJava(SendMessagesHelper.SendMessageParams.class);
                            }
                        }
                    }
                } catch (Throwable th) {
                    FileLog.e("Failed to execute on_send_message_hook", th);
                }
            }
        }
        return sendMessageParams;
    }

    private static class SingletonHolder {
        private static final PluginsController INSTANCE = new PluginsController();

        private SingletonHolder() {
        }
    }

    public static class PluginValidationResult {
        public String error;
        public Plugin plugin;

        public PluginValidationResult(Plugin plugin, String str) {
            this.plugin = plugin;
            this.error = str;
        }
    }
}
