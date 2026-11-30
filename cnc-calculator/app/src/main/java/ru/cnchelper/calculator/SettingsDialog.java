package ru.cnchelper.calculator;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.EnumMap;
import java.util.Map;
import java.text.NumberFormat;
import java.util.function.Consumer;

final class SettingsDialog {
    private SettingsDialog() {}

    static AlertDialog create(Context owner, Design design, AppSettings settings, boolean dark,
                              Runnable appearanceChanged, Runnable fullscreenChanged, Runnable previewSound) {
        Context context = new ContextThemeWrapper(owner, dark ? R.style.AppThemeDark : R.style.AppTheme);
        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout options = new LinearLayout(context);
        options.setOrientation(LinearLayout.VERTICAL);
        options.setPadding(design.dp(22), design.dp(12), design.dp(22), design.dp(8));
        scroll.addView(options);

        TextView themeTitle = new TextView(context);
        themeTitle.setText("Тема оформления");
        themeTitle.setTextSize(16);
        themeTitle.setTypeface(Design.weight(650));
        options.addView(themeTitle);
        RadioGroup themes = new RadioGroup(context);
        themes.setOrientation(RadioGroup.VERTICAL);
        Map<AppSettings.Appearance, Integer> ids = new EnumMap<>(AppSettings.Appearance.class);
        for (AppSettings.Appearance appearance : new AppSettings.Appearance[]{
                AppSettings.Appearance.LIGHT, AppSettings.Appearance.DARK, AppSettings.Appearance.MIX}) {
            RadioButton choice = new RadioButton(context);
            choice.setId(View.generateViewId());
            choice.setText(appearance.label);
            choice.setMinHeight(design.dp(43));
            themes.addView(choice);
            ids.put(appearance, choice.getId());
        }
        themes.check(ids.get(settings.appearance()));
        options.addView(themes);
        themes.setOnCheckedChangeListener((group, checked) -> {
            for (Map.Entry<AppSettings.Appearance, Integer> entry : ids.entrySet()) {
                if (entry.getValue() == checked && entry.getKey() != settings.appearance()) {
                    settings.setAppearance(entry.getKey());
                    appearanceChanged.run();
                    break;
                }
            }
        });

        section(options, context, design, "Экран и жесты");
        addToggle(options, context, design, "На весь экран", settings.fullscreen(), value -> {
            settings.setFullscreen(value);
            fullscreenChanged.run();
        });
        addToggle(options, context, design, "Анимации", settings.animations(), settings::setAnimations);
        addToggle(options, context, design, "Жесты панелей", settings.gestures(), settings::setGestures);
        section(options, context, design, "Звук и вибрация");
        addToggle(options, context, design, "Виброотклик", settings.haptics(), settings::setHaptics);
        SeekBar volume = new SeekBar(context);
        addToggle(options, context, design, "Звук клавиш", settings.keySound(), enabled -> {
            settings.setKeySound(enabled);
            volume.setEnabled(enabled);
        });
        addKeyVolume(options, context, design, settings, volume, previewSound);
        section(options, context, design, "Мастерская");
        addToggle(options, context, design, "Запускать «Мастерскую»", settings.startInWorkshop(), settings::setStartInWorkshop);
        addToggle(options, context, design, "Начинать с внутренней резьбы", settings.internalThreadDefault(), settings::setInternalThreadDefault);
        section(options, context, design, "Расчёты");
        addToggle(options, context, design, "Запоминать поля при возврате", settings.workshopKeepInput(), settings::setWorkshopKeepInput);
        addToggle(options, context, design, "До пяти знаков после запятой", settings.workshopMoreDecimals(), settings::setWorkshopMoreDecimals);
        addToggle(options, context, design, "Источники быстрых расчётов", settings.workshopSources(), settings::setWorkshopSources);
        return new AlertDialog.Builder(context)
                .setTitle("Настройки")
                .setView(scroll)
                .setPositiveButton("Готово", null)
                .create();
    }

    private static void section(LinearLayout parent, Context context, Design design, String label) {
        View divider = new View(context);
        divider.setBackgroundColor(0x38888888);
        LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, design.dp(1));
        line.topMargin = design.dp(12);
        parent.addView(divider, line);
        TextView title = new TextView(context);
        title.setText(label);
        title.setTypeface(Design.weight(700));
        title.setTextSize(16);
        title.setPadding(0, design.dp(12), 0, design.dp(5));
        parent.addView(title);
    }

    private static void addKeyVolume(LinearLayout parent, Context context, Design design, AppSettings settings,
                                     SeekBar volume, Runnable previewSound) {
        NumberFormat percent = NumberFormat.getPercentInstance();
        TextView label = new TextView(context);
        label.setText("Громкость клавиш");
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        label.setTextSize(14);
        TextView value = new TextView(context);
        value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        value.setTextSize(14);
        value.setText(percent.format(settings.keyVolume() / 100.0));
        LinearLayout heading = new LinearLayout(context);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        heading.addView(value);
        parent.addView(heading, new LinearLayout.LayoutParams(-1, -2));

        volume.setContentDescription("Громкость клавиш");
        volume.setMax(100);
        volume.setKeyProgressIncrement(5);
        volume.setProgress(settings.keyVolume());
        volume.setEnabled(settings.keySound());
        parent.addView(volume, new LinearLayout.LayoutParams(-1, design.dp(44)));
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            private boolean dragging;

            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                value.setText(percent.format(progress / 100.0));
                if (fromUser && !dragging) {
                    settings.setKeyVolume(progress);
                    previewSound.run();
                }
            }

            @Override public void onStartTrackingTouch(SeekBar bar) {
                dragging = true;
            }

            @Override public void onStopTrackingTouch(SeekBar bar) {
                dragging = false;
                settings.setKeyVolume(bar.getProgress());
                previewSound.run();
            }
        });
    }

    @SuppressLint("UseSwitchCompatOrMaterialCode") // The app uses native Android controls.
    private static void addToggle(LinearLayout parent, Context context, Design design, String label,
                                  boolean checked, Consumer<Boolean> change) {
        Switch setting = new Switch(context);
        setting.setText(label);
        setting.setTextSize(15);
        setting.setMinHeight(design.dp(49));
        setting.setChecked(checked);
        parent.addView(setting, new LinearLayout.LayoutParams(-1, -2));
        setting.setOnCheckedChangeListener((view, enabled) -> change.accept(enabled));
    }
}
