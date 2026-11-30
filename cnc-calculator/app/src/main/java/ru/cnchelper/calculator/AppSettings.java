package ru.cnchelper.calculator;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;

final class AppSettings {
    enum Appearance {
        MIX("Микс"), LIGHT("Светлая"), DARK("Тёмная");

        final String label;

        Appearance(String label) {
            this.label = label;
        }
    }

    private static final String APPEARANCE = "appearance";
    private static final String FULLSCREEN = "fullscreen";
    private static final String ANIMATIONS = "workshopAnimations"; // Retain the setting from 3.0.
    private static final String HAPTICS = "haptics";
    private static final String KEY_SOUND = "keySound";
    private static final String KEY_VOLUME = "keyVolume";
    private static final int DEFAULT_KEY_VOLUME = 36;
    private static final String GESTURES = "panelGestures";
    private static final String START_IN_WORKSHOP = "startInWorkshop";
    private static final String WORKSHOP_KEEP_INPUT = "workshopKeepInput";
    private static final String WORKSHOP_PRECISE = "workshopPrecise";
    private static final String WORKSHOP_SOURCES = "workshopSources";
    private static final String THREAD_INTERNAL = "threadInternal";
    private final SharedPreferences preferences;

    AppSettings(Context context) {
        preferences = context.getSharedPreferences("calculator", Context.MODE_PRIVATE);
    }

    Appearance appearance() {
        String value = preferences.getString(APPEARANCE, Appearance.MIX.name());
        for (Appearance appearance : Appearance.values()) {
            if (appearance.name().equals(value)) return appearance;
        }
        return Appearance.MIX;
    }

    void setAppearance(Appearance appearance) {
        preferences.edit().putString(APPEARANCE, appearance.name()).apply();
    }

    boolean fullscreen() { return preferences.getBoolean(FULLSCREEN, true); }
    void setFullscreen(boolean value) { set(FULLSCREEN, value); }

    boolean animations() { return preferences.getBoolean(ANIMATIONS, true); }
    void setAnimations(boolean value) { set(ANIMATIONS, value); }

    boolean haptics() { return preferences.getBoolean(HAPTICS, true); }
    void setHaptics(boolean value) { set(HAPTICS, value); }

    boolean keySound() { return preferences.getBoolean(KEY_SOUND, true); }
    void setKeySound(boolean value) { set(KEY_SOUND, value); }

    int keyVolume() {
        return preferences.getInt(KEY_VOLUME, DEFAULT_KEY_VOLUME);
    }

    void setKeyVolume(int value) {
        preferences.edit().putInt(KEY_VOLUME, Math.max(0, Math.min(value, 100))).apply();
    }

    boolean gestures() { return preferences.getBoolean(GESTURES, true); }
    void setGestures(boolean value) { set(GESTURES, value); }

    boolean startInWorkshop() { return preferences.getBoolean(START_IN_WORKSHOP, false); }
    void setStartInWorkshop(boolean value) { set(START_IN_WORKSHOP, value); }

    boolean workshopKeepInput() { return preferences.getBoolean(WORKSHOP_KEEP_INPUT, true); }
    void setWorkshopKeepInput(boolean value) { set(WORKSHOP_KEEP_INPUT, value); }

    boolean workshopMoreDecimals() { return preferences.getBoolean(WORKSHOP_PRECISE, false); }
    void setWorkshopMoreDecimals(boolean value) { set(WORKSHOP_PRECISE, value); }
    int workshopPrecision() { return workshopMoreDecimals() ? 5 : 3; }

    boolean workshopSources() { return preferences.getBoolean(WORKSHOP_SOURCES, true); }
    void setWorkshopSources(boolean value) { set(WORKSHOP_SOURCES, value); }

    boolean internalThreadDefault() { return preferences.getBoolean(THREAD_INTERNAL, false); }
    void setInternalThreadDefault(boolean value) { set(THREAD_INTERNAL, value); }

    private void set(String key, boolean value) {
        preferences.edit().putBoolean(key, value).apply();
    }

    static AppSettings forView(Context context) {
        // Programmatic views normally use the activity directly.
        return context instanceof MainActivity activity ? activity.settings() : new AppSettings(context);
    }

    static boolean animate(Context context) {
        return ValueAnimator.areAnimatorsEnabled() && forView(context).animations();
    }
}
