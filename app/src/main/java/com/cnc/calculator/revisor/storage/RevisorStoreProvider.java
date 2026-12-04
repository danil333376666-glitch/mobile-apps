package com.cnc.calculator.revisor.storage;

import android.content.Context;

/**
 * Ленивый синглтон хранилища Ревизора ЧПУ.
 * Не требует отдельного класса Application — безопасно работает внутри любого приложения.
 */
public final class RevisorStoreProvider {

    private static volatile AppStateStore instance;

    private RevisorStoreProvider() {}

    public static AppStateStore get(Context context) {
        if (instance == null) {
            synchronized (RevisorStoreProvider.class) {
                if (instance == null) {
                    instance = new AppStateStore(context.getApplicationContext());
                }
            }
        }
        return instance;
    }
}
