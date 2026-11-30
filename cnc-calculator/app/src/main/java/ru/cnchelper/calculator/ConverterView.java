package ru.cnchelper.calculator;

import static ru.cnchelper.calculator.Design.*;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.regex.Pattern;

@SuppressLint("ViewConstructor") // The activity constructs this view with its dependencies.
final class ConverterView extends LinearLayout {
    private static final String[][] KEYS = {
            {"7", "8", "9", "C"}, {"4", "5", "6", "⌫"},
            {"1", "2", "3", "↑"}, {"±", "0", ",", "↓"}
    };
    private static final Units.Category[] CATEGORIES = Units.Category.values();
    private static final Pattern DECIMAL_INPUT = Pattern.compile("−?[0-9]*(?:,[0-9]*)?(?:E[+−]?[0-9]{0,3})?");
    private static final Pattern UNSIGNED_INPUT = Pattern.compile("[0-9]*(?:,[0-9]*)?");
    private static final Pattern INTEGER_INPUT = Pattern.compile("[0-9]*");
    private static final int TIP_TAB = Units.Category.TIPS.ordinal();
    private static final int BASIC_TAB_COUNT = TIP_TAB + 1;

    private final Context context;
    private final Design design;
    private final SharedPreferences preferences;
    private final int[] from = new int[CATEGORIES.length];
    private final int[] to = new int[CATEGORIES.length];
    private final String[] value = new String[CATEGORIES.length];
    private final boolean[] edited = new boolean[CATEGORIES.length];
    private final int[] side = new int[CATEGORIES.length];
    private final String[] tip = {"0", "15", "1"};
    private final boolean[] tipEdited = new boolean[3];
    private final TextView[] tabLabels = new TextView[BASIC_TAB_COUNT];
    private final TextView[] unitNames = new TextView[2];
    private final InputField[] unitNumbers = new InputField[2];
    private final TextView[] unitSymbols = new TextView[2];
    private final InputField[] tipNumbers = new InputField[3];
    private HorizontalScrollView tabs;
    private final FrameLayout stage;
    private final LinearLayout controls;
    private final TextView title;
    private final Design.Icon back;
    private final Design.Icon catalogIcon;
    private ConverterCatalog catalog;
    private CatalogEntry catalogItem;
    private LinearLayout panels;
    private LinearLayout standard;
    private LinearLayout tipping;
    private TextView tipTotal;
    private TextView tipShare;
    private Design.Key upKey;
    private Design.Key downKey;
    private Design.Key signKey;
    private Design.Key commaKey;
    private ValueAnimator tabAnimation;
    private int category;
    private int lastBasicCategory;
    private int tipField;
    private final boolean landscape;

    ConverterView(Context context, Design design, SharedPreferences preferences, Runnable close) {
        super(context);
        this.context = context;
        this.design = design;
        this.preferences = preferences;
        landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        setOrientation(VERTICAL);
        setBackgroundColor(design.background);
        setClickable(true);
        stage = new FrameLayout(context);
        addView(stage, new LayoutParams(-1, -1));
        controls = design.column();
        controls.setClipChildren(false);
        controls.setClipToPadding(false);
        controls.setPadding(design.dp(12), 0, design.dp(12), design.dp(10));
        stage.addView(controls, new FrameLayout.LayoutParams(-1, -1));

        Arrays.fill(value, "1");
        int previous = preferences.getInt("category", 0);
        int fallback = previous >= 0 && previous <= TIP_TAB ? previous : 0;
        lastBasicCategory = Math.max(0, Math.min(TIP_TAB, preferences.getInt("basicCategory", fallback)));
        category = lastBasicCategory;
        for (Units.Category item : CATEGORIES) {
            if (item == Units.Category.TIPS) continue;
            int index = item.ordinal();
            from[index] = validUnit(item, preferences.getInt("from_" + item.name(), item.from), item.from);
            to[index] = validUnit(item, preferences.getInt("to_" + item.name(), item.to), item.to);
        }

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        controls.addView(header, new LayoutParams(-1, design.dp(landscape ? 48 : 60)));
        back = design.new Icon(Symbol.BACK, "Вернуться к калькулятору");
        header.addView(back, new LayoutParams(design.dp(50), -1));
        back.setOnClickListener(v -> {
            MainActivity.tick(v);
            if (!navigateBack()) close.run();
        });
        title = design.text("Конвертация единиц", 25, design.ink);
        design.medium(title);
        design.autosize(title, 13, 25);
        title.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title, new LayoutParams(0, -1, 1));
        catalogIcon = design.new Icon(Symbol.CATALOG, "Каталог конвертеров");
        header.addView(catalogIcon, new LayoutParams(design.dp(48), -1));
        catalogIcon.setOnClickListener(v -> {
            MainActivity.tick(v);
            ConverterCatalog view = catalog();
            view.showRoot();
            revealCatalog(true, true);
        });

        buildTabs();
        controls.addView(design.divider(), new LayoutParams(-1, design.dp(1)));

        LinearLayout body = new LinearLayout(context);
        body.setClipChildren(false);
        body.setOrientation(landscape ? HORIZONTAL : VERTICAL);
        controls.addView(body, new LayoutParams(-1, 0, 1));
        panels = design.column();
        body.addView(panels, landscape ? new LayoutParams(0, -1, 0.52f) : new LayoutParams(-1, 0, 0.43f));
        buildUnitFields();
        buildTipFields();

        LinearLayout keypad = design.column();
        keypad.setClipChildren(false);
        keypad.setClipToPadding(false);
        keypad.setPadding(0, design.dp(landscape ? 2 : 6), 0, 0);
        body.addView(keypad, landscape ? new LayoutParams(0, -1, 0.48f) : new LayoutParams(-1, 0, 0.57f));
        buildKeypad(keypad);
        showCategory(category, false);
    }

    private void buildTabs() {
        tabs = new HorizontalScrollView(context);
        tabs.setHorizontalScrollBarEnabled(false);
        tabs.setClipToPadding(false);
        controls.addView(tabs, new LayoutParams(-1, design.dp(landscape ? 43 : 53)));
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(design.dp(4), 0, design.dp(4), 0);
        tabs.addView(row, new HorizontalScrollView.LayoutParams(-2, -1));
        for (int index = 0; index < BASIC_TAB_COUNT; index++) {
            Units.Category item = CATEGORIES[index];
            TextView tab = design.text(item.label, 15, design.muted);
            design.medium(tab);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(design.dp(15), 0, design.dp(15), 0);
            tab.setFocusable(true);
            LayoutParams params = new LayoutParams(-2, design.dp(landscape ? 37 : 43));
            params.rightMargin = design.dp(4);
            row.addView(tab, params);
            tabLabels[index] = tab;
            tab.setOnClickListener(v -> {
                MainActivity.tick(v);
                if (category != item.ordinal()) showCategory(item.ordinal(), true);
            });
        }
    }

    private ConverterCatalog catalog() {
        if (catalog == null) {
            catalog = new ConverterCatalog(context, design, preferences, this::navigateBack, chosen -> {
                catalogItem = chosen;
                showCategory(chosen.units().ordinal(), false);
                catalog.setVisibility(GONE);
                controls.setVisibility(VISIBLE);
                ConverterCatalog.animateIn(controls, design, true);
            });
            catalog.setVisibility(GONE);
            stage.addView(catalog, new FrameLayout.LayoutParams(-1, -1));
        }
        return catalog;
    }

    boolean isCatalogVisible() {
        return catalog != null && catalog.getVisibility() == VISIBLE;
    }

    boolean acceptsCatalogCloseSwipeAt(float x, float y) {
        return isCatalogVisible() && catalog.acceptsCloseSwipeAt(x, y);
    }

    boolean canSwipeOpenCatalog() {
        return !isCatalogVisible() && catalogItem == null && currentCategory().group == null;
    }

    void prepareCatalogDrag(boolean wasOpen) {
        ConverterCatalog view = catalog();
        clearNumberFocus();
        view.animate().cancel();
        view.stopEditing();
        view.setTranslationX(0);
        controls.animate().cancel();
        if (!wasOpen) view.showRoot();
        controls.setAlpha(1);
        controls.setTranslationX(0);
        controls.setVisibility(VISIBLE);
        view.setVisibility(VISIBLE);
    }

    void applyCatalogDrag(float fraction) {
        catalog.setTranslationY(-design.dp(114) * (1 - fraction));
        catalog.setAlpha(Math.min(1, fraction * 1.45f));
    }

    void finishCatalogDrag(boolean open) {
        catalog.setAlpha(1);
        catalog.setTranslationY(0);
        catalog.setVisibility(open ? VISIBLE : GONE);
        controls.setVisibility(open ? GONE : VISIBLE);
        if (open) catalog.requestFocus();
    }

    private void revealCatalog(boolean animate, boolean forward) {
        ConverterCatalog view = catalog();
        clearNumberFocus();
        controls.setVisibility(GONE);
        view.setVisibility(VISIBLE);
        view.requestFocus();
        if (animate) ConverterCatalog.animateIn(view, design, forward);
    }

    boolean navigateBack() {
        if (isCatalogVisible()) {
            if (!catalog.goBack()) {
                catalog.stopEditing();
                catalog.setVisibility(GONE);
                catalogItem = null;
                showCategory(lastBasicCategory, false);
                controls.setVisibility(VISIBLE);
                ConverterCatalog.animateIn(controls, design, false);
            }
            return true;
        }
        if (catalogItem == null && currentCategory().group == null) return false;
        revealCatalog(true, false);
        return true;
    }

    void dismissSearchKeyboard() {
        if (catalog != null) catalog.stopEditing();
    }

    void resetNavigation() {
        if (catalog != null) {
            catalog.stopEditing();
            stage.removeView(catalog);
            catalog = null;
        }
        controls.animate().cancel();
        controls.setAlpha(1);
        controls.setTranslationX(0);
        controls.setVisibility(VISIBLE);
        boolean hadCatalogItem = catalogItem != null;
        catalogItem = null;
        if (hadCatalogItem || category != lastBasicCategory) showCategory(lastBasicCategory, false);
    }

    private void clearNumberFocus() {
        for (InputField field : unitNumbers) field.clearFocus();
        for (InputField field : tipNumbers) field.clearFocus();
    }

    private void buildUnitFields() {
        standard = design.column();
        panels.addView(standard, new LayoutParams(-1, -1));
        for (int i = 0; i < 2; i++) {
            int fieldIndex = i;
            LinearLayout field = design.column();
            field.setPadding(design.dp(12), design.dp(4), design.dp(12), design.dp(5));
            standard.addView(field, new LayoutParams(-1, 0, 1));
            TextView unit = design.text("", 17, design.ink);
            unit.setPadding(design.dp(8), 0, design.dp(8), 0);
            unit.setGravity(Gravity.CENTER_VERTICAL);
            design.autosize(unit, 11, 17);
            unit.setBackground(design.ripple(android.graphics.Color.TRANSPARENT, 14));
            unit.setFocusable(true);
            field.addView(unit, new LayoutParams(-2, design.dp(landscape ? 35 : 43)));
            unitNames[i] = unit;
            unit.setOnClickListener(v -> {
                MainActivity.tick(v);
                chooseUnit(fieldIndex);
            });

            LinearLayout amount = new LinearLayout(context);
            amount.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
            field.addView(amount, new LayoutParams(-1, 0, 1));
            InputField number = numberField(39, DECIMAL_INPUT, 24);
            number.setPadding(design.dp(6), 0, design.dp(5), 0);
            amount.addView(number, new LayoutParams(0, -1, 1));
            unitNumbers[i] = number;
            TextView symbol = design.text("", 22, design.muted);
            symbol.setGravity(Gravity.CENTER_VERTICAL);
            symbol.setPadding(0, 0, design.dp(9), 0);
            amount.addView(symbol, new LayoutParams(-2, -1));
            unitSymbols[i] = symbol;
            number.onEdit(input -> {
                side[category] = fieldIndex;
                value[category] = input;
                edited[category] = true;
                updateFields();
            });
            standard.addView(design.divider(), new LayoutParams(-1, design.dp(1)));
        }
    }

    private void buildTipFields() {
        tipping = design.column();
        tipping.setPadding(design.dp(8), design.dp(2), design.dp(8), design.dp(4));
        panels.addView(tipping, new LayoutParams(-1, -1));
        String[] labels = {"Сумма счёта", "Чаевые, %", "Гостей"};
        for (int i = 0; i < labels.length; i++) {
            int fieldIndex = i;
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LayoutParams rowParams = new LayoutParams(-1, 0, 1);
            rowParams.bottomMargin = design.dp(2);
            tipping.addView(row, rowParams);
            TextView label = design.text(labels[i], 15, design.ink);
            label.setGravity(Gravity.CENTER_VERTICAL);
            design.autosize(label, 11, 15);
            label.setPadding(design.dp(8), 0, design.dp(4), 0);
            row.addView(label, new LayoutParams(0, -1, 0.54f));
            InputField number = numberField(23, i == 2 ? INTEGER_INPUT : UNSIGNED_INPUT, i == 2 ? 6 : 18);
            number.setPadding(design.dp(4), 0, design.dp(9), 0);
            row.addView(number, new LayoutParams(0, -1, 0.46f));
            tipNumbers[i] = number;
            row.setOnClickListener(v -> {
                MainActivity.tick(v);
                selectTip(fieldIndex, false);
            });
            number.setOnFocusChangeListener((v, focused) -> {
                if (focused) selectTip(fieldIndex, true);
            });
            number.onEdit(input -> {
                tipField = fieldIndex;
                tip[fieldIndex] = input;
                tipEdited[fieldIndex] = true;
                updateFields();
            });
        }
        tipping.addView(design.divider(), new LayoutParams(-1, design.dp(1)));
        tipTotal = addTipResult();
        tipShare = addTipResult();
    }

    private InputField numberField(int size, Pattern pattern, int maxLength) {
        InputField number = new InputField(context, size * 0.95f, design);
        number.setTypeface(Design.weight(360));
        number.setHint("0");
        number.filter(input -> Expression.normalizeInput(input).replace('e', 'E'),
                (input, previousLength) -> input.length() <= Math.max(maxLength, previousLength)
                        && pattern.matcher(input).matches());
        return number;
    }

    boolean isEditingAt(float x, float y) {
        InputField[] fields = category == TIP_TAB ? tipNumbers : unitNumbers;
        for (InputField field : fields) {
            if (MainActivity.contains(field, x, y)) return true;
        }
        return false;
    }

    private TextView addTipResult() {
        TextView result = design.text("", 15, design.green);
        result.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        result.setPadding(0, 0, design.dp(9), 0);
        design.autosize(result, 10, 15);
        tipping.addView(result, new LayoutParams(-1, 0, 0.92f));
        return result;
    }

    private void buildKeypad(LinearLayout keypad) {
        for (String[] labels : KEYS) {
            LinearLayout row = new LinearLayout(context);
            row.setClipChildren(false);
            keypad.addView(row, new LayoutParams(-1, 0, 1));
            for (String label : labels) {
                boolean arrow = label.equals("↑") || label.equals("↓");
                int ink = arrow ? android.graphics.Color.WHITE : label.equals("C") || label.equals("⌫") ? design.red : design.ink;
                String description = switch (label) {
                    case "↑" -> "Выбрать поле выше";
                    case "↓" -> "Выбрать поле ниже";
                    default -> MainActivity.keyDescription(label);
                };
                int labelSize = label.equals("±") || label.equals(",") ? 32 : 36;
                Design.Key key = design.new Key(label, description, arrow ? design.orange : design.surface, ink, labelSize);
                LayoutParams params = new LayoutParams(0, -1, 1);
                int vertical = design.dp(landscape ? 3 : 8);
                params.setMargins(design.dp(5), vertical, design.dp(5), vertical);
                row.addView(key, params);
                key.setOnClickListener(v -> {
                    if (!key.isAvailable()) return;
                    MainActivity.tick(v);
                    MainActivity.playEntrySound(v, label);
                    keyAction(label);
                });
                switch (label) {
                    case "↑" -> upKey = key;
                    case "↓" -> downKey = key;
                    case "±" -> signKey = key;
                    case "," -> commaKey = key;
                    default -> { }
                }
            }
        }
    }

    private int validUnit(Units.Category item, int unit, int fallback) {
        return unit >= 0 && unit < item.units.size() ? unit : fallback;
    }

    private void showCategory(int index, boolean animate) {
        int direction = Integer.compare(index, category);
        if (direction != 0) clearNumberFocus();
        category = index;
        boolean extra = catalogItem != null || currentCategory().group != null;
        if (!extra && lastBasicCategory != category) {
            lastBasicCategory = category;
            preferences.edit().putInt("basicCategory", category).apply();
        }
        tabs.setVisibility(extra ? GONE : VISIBLE);
        catalogIcon.setVisibility(extra ? GONE : VISIBLE);
        title.setText(catalogItem != null ? catalogItem.title() : extra ? currentCategory().label : "Конвертация единиц");
        back.setContentDescription(extra ? "Назад к каталогу" : "Вернуться к калькулятору");
        boolean tips = category == TIP_TAB;
        standard.setVisibility(tips ? GONE : VISIBLE);
        tipping.setVisibility(tips ? VISIBLE : GONE);
        for (int i = 0; i < tabLabels.length; i++) {
            boolean selected = i == index;
            tabLabels[i].setSelected(selected);
            tabLabels[i].setTextColor(selected ? design.ink : design.muted);
            tabLabels[i].setBackground(design.ripple(selected ? design.soft : android.graphics.Color.TRANSPARENT, 24));
        }
        if (!extra) tabs.post(() -> {
            if (category >= BASIC_TAB_COUNT) return;
            View selected = tabLabels[category];
            int offset = selected.getLeft() - (tabs.getWidth() - selected.getWidth()) / 2;
            if (animate && AppSettings.animate(context)) tabs.smoothScrollTo(offset, 0);
            else tabs.scrollTo(offset, 0);
        });
        updateFields();
        if (tabAnimation != null) tabAnimation.cancel();
        if (!animate || !AppSettings.animate(context)) {
            tabFrame(1, direction);
            return;
        }
        tabAnimation = ValueAnimator.ofFloat(0, 1);
        tabAnimation.setDuration(270);
        tabAnimation.setInterpolator(EASE);
        tabAnimation.addUpdateListener(a -> tabFrame((float) a.getAnimatedValue(), direction));
        tabAnimation.start();
    }

    private void tabFrame(float progress, int direction) {
        panels.setAlpha(0.5f + 0.5f * progress);
        panels.setTranslationX(design.dp(20) * direction * (1 - progress));
        MainActivity.blur(panels, 7 * (1 - progress));
    }

    private Units.Category currentCategory() {
        return CATEGORIES[category];
    }

    private void chooseUnit(int field) {
        Units.Category item = currentCategory();
        int index = category;
        CharSequence[] choices = new CharSequence[item.units.size()];
        for (int i = 0; i < choices.length; i++) {
            Units.Unit unit = item.units.get(i);
            choices[i] = unit.name() + "  ·  " + unit.symbol();
        }
        new AlertDialog.Builder(context)
                .setTitle(field == 0 ? "Верхняя единица" : "Нижняя единица")
                .setSingleChoiceItems(choices, field == 0 ? from[index] : to[index], (dialog, which) -> {
                    if (field == 0) from[index] = which;
                    else to[index] = which;
                    preferences.edit().putInt("from_" + item.name(), from[index])
                            .putInt("to_" + item.name(), to[index]).apply();
                    updateFields();
                    dialog.dismiss();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void selectSide(int newSide) {
        if (category == TIP_TAB) return;
        for (InputField field : unitNumbers) field.clearFocus();
        if (side[category] == newSide) return;
        value[category] = Calculator.input(converted());
        side[category] = newSide;
        edited[category] = false;
        updateFields();
    }

    private BigDecimal converted() {
        boolean reverse = side[category] == 1;
        return Units.convert(currentCategory(), reverse ? to[category] : from[category],
                reverse ? from[category] : to[category], decimal(value[category]));
    }

    private void selectTip(int field, boolean editing) {
        if (field < 0 || field >= tip.length) return;
        if (field != tipField) {
            tipNumbers[tipField].clearFocus();
            tipField = field;
            tipEdited[field] = editing;
            updateFields();
        } else if (editing) {
            tipEdited[field] = true;
        }
    }

    private void keyAction(String key) {
        boolean tips = category == TIP_TAB;
        if (key.equals("↑") || key.equals("↓")) {
            if (tips) selectTip(tipField + (key.equals("↑") ? -1 : 1), false);
            else selectSide(key.equals("↑") ? 0 : 1);
            return;
        }
        if (tips) {
            InputField field = tipNumbers[tipField];
            tip[tipField] = editNumber(field, key, tipEdited[tipField],
                    tipField == 2 ? INTEGER_INPUT : UNSIGNED_INPUT, tipField == 2 ? 6 : 18);
            tipEdited[tipField] = true;
        } else {
            int active = side[category];
            if (unitNumbers[1 - active].hasFocus()) active = 1 - active;
            InputField field = unitNumbers[active];
            String before = field.getText().toString();
            String after = editNumber(field, key, field.hasFocus() || edited[category], DECIMAL_INPUT, 24);
            if (!before.equals(after) || active == side[category]) {
                side[category] = active;
                value[category] = after;
                edited[category] = true;
            }
        }
        updateFields();
    }

    private String editNumber(InputField field, String key, boolean edited, Pattern allowed, int limit) {
        String text = field.getText().toString();
        int start = field.selectionFirst();
        int end = field.selectionLast();
        String next;
        int cursor;
        boolean animate = false;
        switch (key) {
            case "C" -> {
                next = "0";
                cursor = 1;
            }
            case "⌫" -> {
                if (start == end) start = Math.max(0, start - 1);
                next = text.substring(0, start) + text.substring(end);
                cursor = start;
            }
            case "±" -> {
                boolean negative = text.startsWith("−");
                next = negative ? text.substring(1) : "−" + text;
                cursor = start + (negative ? -1 : 1);
            }
            default -> {
                if (!edited && start == end && end == text.length()) start = 0;
                String before = text.substring(0, start);
                String after = text.substring(end);
                if (after.isEmpty() && !key.equals(",")) {
                    if (before.equals("0")) before = "";
                    else if (before.equals("−0")) before = "−";
                }
                if (key.equals(",") && (before.isEmpty() || before.equals("−"))) before += "0";
                next = before + key + after;
                cursor = before.length() + key.length();
                animate = true;
            }
        }
        if (next.length() > Math.max(limit, text.length()) || !allowed.matcher(next).matches()) return text;
        field.showValue(next, cursor, animate);
        return next;
    }

    private void updateFields() {
        boolean tips = category == TIP_TAB;
        if (tips) updateTipFields();
        else updateUnitFields();
        setKeyEnabled(upKey, (tips ? tipField : side[category]) > 0, design.orange);
        setKeyEnabled(downKey, tips ? tipField < 2 : side[category] == 0, design.orange);
        setKeyEnabled(signKey, !tips, design.surface);
        setKeyEnabled(commaKey, !tips || tipField != 2, design.surface);
    }

    private void setKeyEnabled(Design.Key key, boolean enabled, int color) {
        key.setAvailable(enabled);
        boolean arrow = color == design.orange;
        int ink = arrow
                ? (enabled ? android.graphics.Color.WHITE : 0xFFFFD4BE)
                : (enabled ? design.ink : 0xFF999BA0);
        key.colors(color, ink);
    }

    private void updateUnitFields() {
        Units.Unit upper = currentCategory().units.get(from[category]);
        Units.Unit lower = currentCategory().units.get(to[category]);
        updateUnitField(0, upper);
        updateUnitField(1, lower);
    }

    private void updateUnitField(int index, Units.Unit unit) {
        boolean selected = side[category] == index;
        unitNames[index].setText(context.getString(R.string.unit_dropdown, unit.name()));
        unitNames[index].setContentDescription((index == 0 ? "Верхняя единица: " : "Нижняя единица: ") + unit.name());
        String amount = selected ? value[category] : Calculator.display(converted());
        InputField number = unitNumbers[index];
        number.showValue(amount);
        number.setContentDescription((selected ? "Поле ввода: " : "Результат: ") + unit.name());
        styleNumber(number, selected);
        unitSymbols[index].setText(unit.symbol());
    }

    private void updateTipFields() {
        String[] names = {"Сумма счёта", "Чаевые, проценты", "Количество гостей"};
        for (int i = 0; i < tip.length; i++) {
            boolean selected = tipField == i;
            InputField number = tipNumbers[i];
            number.showValue(tip[i]);
            number.setContentDescription(names[i]);
            styleNumber(number, selected);
        }
        BigDecimal bill = decimal(tip[0]);
        BigDecimal extra = bill.multiply(decimal(tip[1])).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = bill.add(extra);
        BigDecimal guests = decimal(tip[2]);
        tipTotal.setText(context.getString(R.string.tip_total, money(extra), money(total)));
        tipShare.setText(guests.signum() > 0
                ? context.getString(R.string.tip_share, money(total.divide(guests, 2, RoundingMode.HALF_UP)))
                : "Введите число гостей");
    }

    private void styleNumber(InputField number, boolean selected) {
        if (number.isSelected() != selected || number.getBackground() == null) {
            number.setSelected(selected);
            number.setTextColor(selected ? design.ink : design.muted);
            number.setBackground(design.background(selected ? design.field : design.background, 14));
        }
    }

    private String money(BigDecimal value) {
        return group(value.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ','));
    }

    private BigDecimal decimal(String input) {
        try {
            return new BigDecimal(input.replace('−', '-').replace(',', '.'));
        } catch (NumberFormatException incomplete) {
            return BigDecimal.ZERO;
        }
    }

    private String group(String number) {
        if (number.contains("E")) return number;
        int decimalPoint = number.indexOf(',');
        int end = decimalPoint < 0 ? number.length() : decimalPoint;
        int start = number.startsWith("−") ? 1 : 0;
        StringBuilder grouped = new StringBuilder(number);
        for (int i = end - 3; i > start; i -= 3) grouped.insert(i, '\u202F');
        return grouped.toString();
    }


    Bundle save() {
        Bundle state = new Bundle();
        state.putStringArray("values", value.clone());
        state.putIntArray("sides", side.clone());
        state.putBooleanArray("edited", edited.clone());
        state.putStringArray("tips", tip.clone());
        state.putBooleanArray("tipsEdited", tipEdited.clone());
        state.putInt("tipField", tipField);
        state.putInt("category", category);
        if (catalogItem != null) state.putString("catalogItem", catalogItem.id());
        if (catalog != null) {
            state.putBundle("catalog", catalog.save());
            state.putBoolean("catalogVisible", isCatalogVisible());
        }
        return state;
    }

    void restore(Bundle state) {
        if (state == null) return;
        String[] savedValues = state.getStringArray("values");
        int[] savedSides = state.getIntArray("sides");
        boolean[] savedEdited = state.getBooleanArray("edited");
        String[] savedTips = state.getStringArray("tips");
        boolean[] savedTipsEdited = state.getBooleanArray("tipsEdited");
        if (savedValues != null) System.arraycopy(savedValues, 0, value, 0, Math.min(value.length, savedValues.length));
        if (savedSides != null) System.arraycopy(savedSides, 0, side, 0, Math.min(side.length, savedSides.length));
        if (savedEdited != null) System.arraycopy(savedEdited, 0, edited, 0, Math.min(edited.length, savedEdited.length));
        if (savedTips != null) System.arraycopy(savedTips, 0, tip, 0, Math.min(tip.length, savedTips.length));
        if (savedTipsEdited != null) System.arraycopy(savedTipsEdited, 0, tipEdited, 0, Math.min(tipEdited.length, savedTipsEdited.length));
        tipField = state.getInt("tipField");
        int savedCategory = state.getInt("category", lastBasicCategory);
        Bundle catalogState = state.getBundle("catalog");
        catalogItem = CatalogEntry.find(state.getString("catalogItem", ""));
        if (savedCategory >= 0 && savedCategory < CATEGORIES.length
                && (savedCategory < BASIC_TAB_COUNT || catalogState != null)) {
            showCategory(savedCategory, false);
        } else {
            updateFields();
        }
        if (catalogState != null) {
            catalog().restore(catalogState);
            if (state.getBoolean("catalogVisible")) revealCatalog(false, true);
        }
    }
}
