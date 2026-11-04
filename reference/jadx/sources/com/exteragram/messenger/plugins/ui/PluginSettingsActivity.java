package com.exteragram.messenger.plugins.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.text.TextUtils;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.chaquo.python.PyObject;
import com.exteragram.messenger.plugins.Plugin;
import com.exteragram.messenger.plugins.PluginsConstants;
import com.exteragram.messenger.plugins.PluginsController;
import com.exteragram.messenger.plugins.models.DividerSetting;
import com.exteragram.messenger.plugins.models.HeaderSetting;
import com.exteragram.messenger.plugins.models.InputSetting;
import com.exteragram.messenger.plugins.models.SelectorSetting;
import com.exteragram.messenger.plugins.models.SettingItem;
import com.exteragram.messenger.plugins.models.SwitchSetting;
import com.exteragram.messenger.plugins.models.TextSetting;
import com.exteragram.messenger.utils.LocaleUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.NotificationsCheckCell;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

/* JADX INFO: loaded from: classes.dex */
public class PluginSettingsActivity extends BaseFragment implements NotificationCenter.NotificationCenterDelegate {
    private final String customTitle;
    private UniversalRecyclerView listView;
    private final Plugin plugin;
    private ActionBarMenuItem resetItem;
    private final List<SettingItem> settingItems;

    public PluginSettingsActivity(Plugin plugin) {
        this.plugin = plugin;
        this.customTitle = null;
        this.settingItems = null;
    }

    public PluginSettingsActivity(Plugin plugin, String str, List<SettingItem> list) {
        this.plugin = plugin;
        this.customTitle = str;
        this.settingItems = list;
    }

    @Override // org.telegram.ui.ActionBar.BaseFragment
    public boolean onFragmentCreate() {
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.pluginSettingsRegistered);
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.pluginSettingsUnregistered);
        return super.onFragmentCreate();
    }

    @Override // org.telegram.ui.ActionBar.BaseFragment
    public void onFragmentDestroy() {
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.pluginSettingsRegistered);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.pluginSettingsUnregistered);
        super.onFragmentDestroy();
    }

    /* JADX WARN: Code duplicated, block: B:9:0x0011  */
    @Override // org.telegram.messenger.NotificationCenter.NotificationCenterDelegate
    public void didReceivedNotification(int i, int i2, Object... objArr) {
        String str;
        UniversalRecyclerView universalRecyclerView;
        UniversalAdapter universalAdapter;
        if (i == NotificationCenter.pluginSettingsRegistered) {
            if (objArr.length > 0) {
                Object obj = objArr[0];
                if (obj instanceof String) {
                    str = (String) obj;
                } else {
                    str = null;
                }
            } else {
                str = null;
            }
            Plugin plugin = this.plugin;
            if (plugin != null) {
                if ((str != null && !plugin.getId().equals(str)) || (universalRecyclerView = this.listView) == null || (universalAdapter = universalRecyclerView.adapter) == null) {
                    return;
                }
                universalAdapter.update(true);
                ActionBarMenuItem actionBarMenuItem = this.resetItem;
                if (actionBarMenuItem != null) {
                    AndroidUtilities.updateViewVisibilityAnimated(actionBarMenuItem, PluginsController.getInstance().hasPluginSettingsPreferences(this.plugin.getId()), 0.5f, true);
                    return;
                }
                return;
            }
            return;
        }
        if (i != NotificationCenter.pluginSettingsUnregistered || objArr.length <= 0) {
            return;
        }
        Object obj2 = objArr[0];
        if (obj2 instanceof String) {
            String str2 = (String) obj2;
            Plugin plugin2 = this.plugin;
            if (plugin2 == null || !plugin2.getId().equals(str2) || this.settingItems != null || PluginsController.getInstance().hasPluginSettings(this.plugin.getId())) {
                return;
            }
            lambda$onBackPressed$369();
        }
    }

    @Override // org.telegram.ui.ActionBar.BaseFragment
    public View createView(Context context) {
        this.actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        this.actionBar.setAllowOverlayTitle(true);
        ActionBar actionBar = this.actionBar;
        String name = this.customTitle;
        if (name == null) {
            name = this.plugin.getName();
        }
        actionBar.setTitle(name);
        this.actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity.1
            @Override // org.telegram.ui.ActionBar.ActionBar.ActionBarMenuOnItemClick
            public void onItemClick(int i) {
                if (i == -1) {
                    PluginSettingsActivity.this.lambda$onBackPressed$369();
                }
            }
        });
        if (this.settingItems == null && this.plugin != null) {
            ActionBarMenuItem actionBarMenuItemAddItem = this.actionBar.createMenu().addItem(0, R.drawable.msg_reset);
            this.resetItem = actionBarMenuItemAddItem;
            actionBarMenuItemAddItem.setContentDescription(LocaleController.getString(R.string.Reset));
            AndroidUtilities.updateViewVisibilityAnimated(this.resetItem, PluginsController.getInstance().hasPluginSettingsPreferences(this.plugin.getId()), 0.5f, false);
            this.resetItem.setTag(null);
            this.resetItem.setOnClickListener(new View.OnClickListener() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda8
                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    this.f$0.lambda$createView$2(view);
                }
            });
        }
        FrameLayout frameLayout = new FrameLayout(context);
        frameLayout.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        UniversalRecyclerView universalRecyclerView = new UniversalRecyclerView(this, new Utilities.Callback2() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda9
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // org.telegram.messenger.Utilities.Callback2
            public final void run(Object obj, Object obj2) {
                this.f$0.fillItems((ArrayList) obj, (UniversalAdapter) obj2);
            }
        }, new Utilities.Callback5() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda10
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // org.telegram.messenger.Utilities.Callback5
            public final void run(Object obj, Object obj2, Object obj3, Object obj4, Object obj5) {
                this.f$0.onClick((UItem) obj, (View) obj2, ((Integer) obj3).intValue(), ((Float) obj4).floatValue(), ((Float) obj5).floatValue());
            }
        }, null);
        this.listView = universalRecyclerView;
        frameLayout.addView(universalRecyclerView, LayoutHelper.createFrame(-1, -1.0f));
        this.fragmentView = frameLayout;
        return frameLayout;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$createView$2(View view) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext(), getResourceProvider());
        builder.setTitle(LocaleController.getString(R.string.ResetSettings));
        builder.setMessage(AndroidUtilities.replaceTags(LocaleController.formatString(R.string.ResetPluginSettingsInfo, this.plugin.getName())));
        builder.setPositiveButton(LocaleController.getString(R.string.Reset), new AlertDialog.OnButtonClickListener() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda2
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // org.telegram.ui.ActionBar.AlertDialog.OnButtonClickListener
            public final void onClick(AlertDialog alertDialog, int i) {
                this.f$0.lambda$createView$1(alertDialog, i);
            }
        });
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        AlertDialog alertDialogCreate = builder.create();
        showDialog(alertDialogCreate);
        TextView textView = (TextView) alertDialogCreate.getButton(-1);
        if (textView != null) {
            textView.setTextColor(Theme.getColor(Theme.key_text_RedBold));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$createView$1(AlertDialog alertDialog, int i) {
        AndroidUtilities.updateViewVisibilityAnimated(this.resetItem, false, 0.5f, true);
        PluginsController.getInstance().clearPluginSettingsPreferences(this.plugin.getId());
        PluginsController.getInstance().loadPluginSettings(this.plugin.getId());
        AndroidUtilities.runOnUIThread(new Runnable() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda0
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.lambda$createView$0();
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$createView$0() {
        BulletinFactory.of(this).createSimpleBulletin(R.raw.info, LocaleController.formatString(R.string.ResetPluginSettings, this.plugin.getName())).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Code duplicated, block: B:46:0x00a2  */
    /* JADX WARN: Failed to restore switch over string. Please report as a decompilation issue */
    public void fillItems(ArrayList<UItem> arrayList, UniversalAdapter universalAdapter) {
        int identifier;
        byte b;
        UItem uItemAsButton;
        String[] strArr;
        if (this.plugin == null) {
            return;
        }
        List<SettingItem> pluginSettingsList = this.settingItems;
        if (pluginSettingsList == null) {
            pluginSettingsList = PluginsController.getInstance().getPluginSettingsList(this.plugin.getId());
        }
        if (pluginSettingsList == null || pluginSettingsList.isEmpty()) {
            return;
        }
        for (SettingItem settingItem : pluginSettingsList) {
            if (settingItem != null) {
                if (TextUtils.isEmpty(settingItem.icon)) {
                    identifier = 0;
                } else {
                    Context context = ApplicationLoader.applicationContext;
                    identifier = context.getResources().getIdentifier(settingItem.icon, "drawable", context.getPackageName());
                }
                UItem uItemAsHeader = null;
                try {
                    String str = settingItem.type;
                    switch (str.hashCode()) {
                        case -1221270899:
                            if (str.equals(PluginsConstants.Settings.TYPE_HEADER)) {
                                b = 0;
                            } else {
                                b = -1;
                            }
                            break;
                        case -889473228:
                            if (str.equals(PluginsConstants.Settings.TYPE_SWITCH)) {
                                b = 1;
                            } else {
                                b = -1;
                            }
                            break;
                        case 3556653:
                            if (str.equals("text")) {
                                b = 4;
                            } else {
                                b = -1;
                            }
                            break;
                        case 100358090:
                            if (str.equals(PluginsConstants.Settings.TYPE_INPUT)) {
                                b = 2;
                            } else {
                                b = -1;
                            }
                            break;
                        case 1191572447:
                            if (str.equals(PluginsConstants.Settings.TYPE_SELECTOR)) {
                                b = 3;
                            } else {
                                b = -1;
                            }
                            break;
                        case 1674318617:
                            if (str.equals(PluginsConstants.Settings.TYPE_DIVIDER)) {
                                b = 5;
                            } else {
                                b = -1;
                            }
                            break;
                        default:
                            b = -1;
                            break;
                    }
                    if (b == 0) {
                        String str2 = ((HeaderSetting) settingItem).text;
                        if (str2 != null) {
                            uItemAsHeader = UItem.asHeader(str2);
                        }
                    } else if (b == 1) {
                        SwitchSetting switchSetting = (SwitchSetting) settingItem;
                        if (switchSetting.key != null && switchSetting.text != null) {
                            boolean pluginSettingBoolean = PluginsController.getInstance().getPluginSettingBoolean(this.plugin.getId(), switchSetting.key, switchSetting.defaultValue);
                            String str3 = switchSetting.subtext;
                            UItem uItemAsButtonCheck = str3 != null ? identifier != 0 ? UItem.asButtonCheck(0, switchSetting.text, str3, identifier) : UItem.asButtonCheck(0, switchSetting.text, str3) : UItem.asCheck(0, switchSetting.text, identifier);
                            uItemAsButtonCheck.setChecked(pluginSettingBoolean);
                            uItemAsButtonCheck.drawLine = false;
                            if (identifier != 0) {
                                uItemAsButtonCheck.iconResId = identifier;
                            }
                            uItemAsButtonCheck.object2 = switchSetting.key;
                            uItemAsButtonCheck.settingItem = switchSetting;
                            uItemAsHeader = uItemAsButtonCheck;
                        }
                    } else if (b == 2) {
                        InputSetting inputSetting = (InputSetting) settingItem;
                        if (inputSetting.key != null && inputSetting.text != null) {
                            uItemAsButton = UItem.asButton(0, inputSetting.text, PluginsController.getInstance().getPluginSettingString(this.plugin.getId(), inputSetting.key, inputSetting.defaultValue));
                            if (identifier != 0) {
                                uItemAsButton.iconResId = identifier;
                            }
                            uItemAsButton.object2 = inputSetting.key;
                            uItemAsButton.settingItem = inputSetting;
                            String str4 = inputSetting.subtext;
                            if (str4 != null) {
                                uItemAsButton.subtext = str4;
                            }
                            uItemAsHeader = uItemAsButton;
                        }
                    } else if (b == 3) {
                        SelectorSetting selectorSetting = (SelectorSetting) settingItem;
                        if (selectorSetting.key != null && selectorSetting.text != null && (strArr = selectorSetting.items) != null && strArr.length != 0) {
                            int pluginSettingInt = PluginsController.getInstance().getPluginSettingInt(this.plugin.getId(), selectorSetting.key, selectorSetting.defaultValue);
                            if (pluginSettingInt < 0 || pluginSettingInt >= selectorSetting.items.length) {
                                pluginSettingInt = Math.max(0, Math.min(selectorSetting.defaultValue, selectorSetting.items.length - 1));
                                PluginsController.getInstance().setPluginSettingInt(this.plugin.getId(), selectorSetting.key, pluginSettingInt);
                            }
                            uItemAsButton = UItem.asButton(0, selectorSetting.text, selectorSetting.items[pluginSettingInt]);
                            uItemAsButton.texts = selectorSetting.items;
                            uItemAsButton.intValue = pluginSettingInt;
                            if (identifier != 0) {
                                uItemAsButton.iconResId = identifier;
                            }
                            uItemAsButton.object2 = selectorSetting.key;
                            uItemAsButton.settingItem = selectorSetting;
                            uItemAsHeader = uItemAsButton;
                        }
                    } else if (b == 4) {
                        TextSetting textSetting = (TextSetting) settingItem;
                        uItemAsButton = UItem.asButton(0, textSetting.text);
                        uItemAsButton.settingItem = textSetting;
                        if (identifier != 0) {
                            uItemAsButton.iconResId = identifier;
                        }
                        String str5 = textSetting.subtext;
                        if (str5 != null) {
                            uItemAsButton.subtext = str5;
                        }
                        uItemAsButton.accent = textSetting.accent;
                        uItemAsButton.red = textSetting.red;
                        uItemAsHeader = uItemAsButton;
                    } else if (b == 5) {
                        String str6 = ((DividerSetting) settingItem).text;
                        uItemAsHeader = UItem.asShadow(str6 != null ? LocaleUtils.formatWithURLs(LocaleUtils.formatWithUsernames(str6)) : "");
                    }
                } catch (Exception unused) {
                }
                if (uItemAsHeader != null) {
                    arrayList.add(uItemAsHeader);
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void onClick(final UItem uItem, View view, int i, float f, float f2) {
        if (uItem == null || this.plugin == null) {
            return;
        }
        SettingItem settingItem = uItem.settingItem;
        if (settingItem instanceof TextSetting) {
            final TextSetting textSetting = (TextSetting) settingItem;
            if (textSetting.createSubFragmentCallback != null) {
                Utilities.pluginsQueue.postRunnable(new Runnable() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda13
                    /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                    @Override // java.lang.Runnable
                    public final void run() {
                        this.f$0.lambda$onClick$4(textSetting, uItem);
                    }
                });
                return;
            }
            PyObject pyObject = textSetting.onClickCallback;
            if (pyObject != null) {
                try {
                    pyObject.call(view);
                    return;
                } catch (Exception unused) {
                    return;
                }
            }
        }
        Object obj = uItem.object2;
        if (obj instanceof String) {
            String str = (String) obj;
            if (view instanceof TextCheckCell) {
                TextCheckCell textCheckCell = (TextCheckCell) view;
                boolean zIsChecked = true ^ textCheckCell.isChecked();
                PluginsController.getInstance().setPluginSettingBoolean(this.plugin.getId(), str, zIsChecked);
                textCheckCell.setChecked(zIsChecked);
                uItem.setChecked(zIsChecked);
                SettingItem settingItem2 = uItem.settingItem;
                if (settingItem2 instanceof SwitchSetting) {
                    triggerOnChange(((SwitchSetting) settingItem2).onChangeCallback, str, Boolean.valueOf(zIsChecked));
                    return;
                }
                return;
            }
            if (view instanceof NotificationsCheckCell) {
                NotificationsCheckCell notificationsCheckCell = (NotificationsCheckCell) view;
                boolean zIsChecked2 = true ^ notificationsCheckCell.isChecked();
                PluginsController.getInstance().setPluginSettingBoolean(this.plugin.getId(), str, zIsChecked2);
                notificationsCheckCell.setChecked(zIsChecked2);
                uItem.setChecked(zIsChecked2);
                SettingItem settingItem3 = uItem.settingItem;
                if (settingItem3 instanceof SwitchSetting) {
                    triggerOnChange(((SwitchSetting) settingItem3).onChangeCallback, str, Boolean.valueOf(zIsChecked2));
                    return;
                }
                return;
            }
            if (view instanceof TextCell) {
                if (settingItem instanceof SelectorSetting) {
                    showSelectorDialog(uItem, view, str);
                } else if (settingItem instanceof InputSetting) {
                    showStringInputDialog(uItem, view, str);
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onClick$4(TextSetting textSetting, final UItem uItem) {
        final List<SettingItem> arrayList = new ArrayList<>();
        try {
            PyObject pyObjectCall = textSetting.createSubFragmentCallback.call(new Object[0]);
            if (pyObjectCall != null) {
                arrayList = PluginsController.getInstance().parsePySettingDefinitions(pyObjectCall.asList());
            }
            AndroidUtilities.runOnUIThread(new Runnable() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda11
                /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                @Override // java.lang.Runnable
                public final void run() {
                    this.f$0.lambda$onClick$3(arrayList, uItem);
                }
            });
        } catch (Exception unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onClick$3(List list, UItem uItem) {
        if (list.isEmpty()) {
            return;
        }
        presentFragment(new PluginSettingsActivity(this.plugin, uItem.text.toString(), list));
    }

    private void showStringInputDialog(UItem uItem, final View view, final String str) {
        if (getParentActivity() != null) {
            SettingItem settingItem = uItem.settingItem;
            if (settingItem instanceof InputSetting) {
                final InputSetting inputSetting = (InputSetting) settingItem;
                final AlertDialog[] alertDialogArr = new AlertDialog[1];
                AlertDialog.Builder builder = new AlertDialog.Builder(getContext(), getResourceProvider());
                builder.setTitle(uItem.text);
                LinearLayout linearLayout = new LinearLayout(getContext());
                linearLayout.setOrientation(1);
                if (inputSetting.subtext != null) {
                    TextView textView = new TextView(getContext());
                    textView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, getResourceProvider()));
                    textView.setTextSize(1, 16.0f);
                    textView.setText(inputSetting.subtext);
                    linearLayout.addView(textView, LayoutHelper.createLinear(-1, -2, 24.0f, 5.0f, 24.0f, 12.0f));
                }
                final EditTextBoldCursor editTextBoldCursor = new EditTextBoldCursor(getContext());
                editTextBoldCursor.lineYFix = true;
                final Runnable runnable = new Runnable() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda3
                    /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                    @Override // java.lang.Runnable
                    public final void run() {
                        this.f$0.lambda$showStringInputDialog$5(editTextBoldCursor, alertDialogArr, view, str, inputSetting);
                    }
                };
                editTextBoldCursor.setTextSize(1, 18.0f);
                editTextBoldCursor.setText(PluginsController.getInstance().getPluginSettingString(this.plugin.getId(), str, inputSetting.defaultValue));
                editTextBoldCursor.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, getResourceProvider()));
                editTextBoldCursor.setHintColor(Theme.getColor(Theme.key_groupcreate_hintText, getResourceProvider()));
                editTextBoldCursor.setHintText(LocaleController.getString(R.string.EnterValue));
                editTextBoldCursor.setFocusable(true);
                editTextBoldCursor.setInputType(147457);
                int i = Theme.key_windowBackgroundWhiteInputFieldActivated;
                editTextBoldCursor.setCursorColor(Theme.getColor(i, getResourceProvider()));
                editTextBoldCursor.setLineColors(Theme.getColor(Theme.key_windowBackgroundWhiteInputField, getResourceProvider()), Theme.getColor(i, getResourceProvider()), Theme.getColor(Theme.key_text_RedRegular, getResourceProvider()));
                editTextBoldCursor.setBackgroundDrawable(null);
                editTextBoldCursor.setPadding(0, AndroidUtilities.dp(6.0f), 0, AndroidUtilities.dp(6.0f));
                linearLayout.addView(editTextBoldCursor, LayoutHelper.createLinear(-1, -2, 24.0f, 0.0f, 24.0f, 10.0f));
                builder.makeCustomMaxHeight();
                builder.setView(linearLayout);
                builder.setWidth(AndroidUtilities.dp(292.0f));
                builder.setPositiveButton(LocaleController.getString(R.string.Done), new AlertDialog.OnButtonClickListener() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda4
                    /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                    @Override // org.telegram.ui.ActionBar.AlertDialog.OnButtonClickListener
                    public final void onClick(AlertDialog alertDialog, int i2) {
                        runnable.run();
                    }
                });
                builder.setNegativeButton(LocaleController.getString(R.string.Cancel), new AlertDialog.OnButtonClickListener() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda5
                    /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                    @Override // org.telegram.ui.ActionBar.AlertDialog.OnButtonClickListener
                    public final void onClick(AlertDialog alertDialog, int i2) {
                        alertDialog.dismiss();
                    }
                });
                AlertDialog alertDialogCreate = builder.create();
                alertDialogArr[0] = alertDialogCreate;
                alertDialogCreate.setOnDismissListener(new DialogInterface.OnDismissListener() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda6
                    /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                    @Override // android.content.DialogInterface.OnDismissListener
                    public final void onDismiss(DialogInterface dialogInterface) {
                        AndroidUtilities.hideKeyboard(editTextBoldCursor);
                    }
                });
                alertDialogArr[0].setOnShowListener(new DialogInterface.OnShowListener() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda7
                    /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                    @Override // android.content.DialogInterface.OnShowListener
                    public final void onShow(DialogInterface dialogInterface) {
                        PluginSettingsActivity.$r8$lambda$nwqPO5bQGOZ0Wu0vPhkSWMtGxDI(editTextBoldCursor, dialogInterface);
                    }
                });
                alertDialogArr[0].setDismissDialogByButtons(false);
                showDialog(alertDialogArr[0]);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$showStringInputDialog$5(EditTextBoldCursor editTextBoldCursor, AlertDialog[] alertDialogArr, View view, String str, InputSetting inputSetting) {
        String string = editTextBoldCursor.getText().toString();
        AlertDialog alertDialog = alertDialogArr[0];
        if (alertDialog != null) {
            alertDialog.dismiss();
        }
        ((TextCell) view).setValue(string, true);
        PluginsController.getInstance().setPluginSettingString(this.plugin.getId(), str, string);
        triggerOnChange(inputSetting.onChangeCallback, str, string);
    }

    public static /* synthetic */ void $r8$lambda$nwqPO5bQGOZ0Wu0vPhkSWMtGxDI(EditTextBoldCursor editTextBoldCursor, DialogInterface dialogInterface) {
        editTextBoldCursor.requestFocus();
        editTextBoldCursor.setSelection(editTextBoldCursor.length());
        AndroidUtilities.showKeyboard(editTextBoldCursor);
    }

    private void showSelectorDialog(UItem uItem, final View view, final String str) {
        if (getParentActivity() != null) {
            SettingItem settingItem = uItem.settingItem;
            if (settingItem instanceof SelectorSetting) {
                final SelectorSetting selectorSetting = (SelectorSetting) settingItem;
                final AtomicReference atomicReference = new AtomicReference();
                LinearLayout linearLayout = new LinearLayout(getContext());
                linearLayout.setOrientation(1);
                final String[] strArr = selectorSetting.items;
                final int i = 0;
                while (i < strArr.length) {
                    RadioColorCell radioColorCell = new RadioColorCell(getParentActivity());
                    radioColorCell.setPadding(AndroidUtilities.dp(4.0f), 0, AndroidUtilities.dp(4.0f), 0);
                    radioColorCell.setCheckColor(Theme.getColor(Theme.key_radioBackground), Theme.getColor(Theme.key_dialogRadioBackgroundChecked));
                    radioColorCell.setTextAndValue(strArr[i], PluginsController.getInstance().getPluginSettingInt(this.plugin.getId(), str, selectorSetting.defaultValue) == i);
                    radioColorCell.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector), 2));
                    linearLayout.addView(radioColorCell);
                    radioColorCell.setOnClickListener(new View.OnClickListener() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda12
                        /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
                        @Override // android.view.View.OnClickListener
                        public final void onClick(View view2) {
                            this.f$0.lambda$showSelectorDialog$10(atomicReference, view, strArr, i, str, selectorSetting, view2);
                        }
                    });
                    i++;
                }
                AlertDialog alertDialogCreate = new AlertDialog.Builder(getParentActivity()).setTitle(uItem.text).setView(linearLayout).setNegativeButton(LocaleController.getString(R.string.Cancel), null).create();
                atomicReference.set(alertDialogCreate);
                showDialog(alertDialogCreate);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$showSelectorDialog$10(AtomicReference atomicReference, View view, String[] strArr, int i, String str, SelectorSetting selectorSetting, View view2) {
        if (atomicReference.get() != null) {
            ((Dialog) atomicReference.get()).dismiss();
        }
        ((TextCell) view).setValue(strArr[i], true);
        PluginsController.getInstance().setPluginSettingInt(this.plugin.getId(), str, i);
        triggerOnChange(selectorSetting.onChangeCallback, str, Integer.valueOf(i));
    }

    private void triggerOnChange(final PyObject pyObject, final String str, final Object obj) {
        Utilities.pluginsQueue.postRunnable(new Runnable() { // from class: com.exteragram.messenger.plugins.ui.PluginSettingsActivity$$ExternalSyntheticLambda1
            /* JADX DEBUG: Don't trust debug lines info. Lines numbers was adjusted: min line is 0 */
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.lambda$triggerOnChange$11(pyObject, obj, str);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$triggerOnChange$11(PyObject pyObject, Object obj, String str) {
        if (pyObject != null) {
            try {
                pyObject.call(obj);
            } catch (Exception e) {
                FileLog.e("Error executing on_change callback for " + this.plugin.getId() + "/" + str, e);
            }
        }
    }
}
