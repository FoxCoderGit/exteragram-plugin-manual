package de.robv.android.xposed.callbacks;

/* JADX INFO: loaded from: classes3.dex */
public interface IXUnhook<T> {
    T getCallback();

    void unhook();
}
