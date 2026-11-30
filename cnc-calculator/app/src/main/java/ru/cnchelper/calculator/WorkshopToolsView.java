package ru.cnchelper.calculator;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

@SuppressLint("ViewConstructor")
final class WorkshopToolsView extends LinearLayout {
    private static final Locale RUSSIAN = Locale.forLanguageTag("ru-RU");
    private static final String[] NAMES = {
            "Обороты G50", "Резьба", "Накатка", "Масса", "Допуски", "Материалы", "Быстрые расчёты"
    };
    private final Design design;
    private final boolean dark;
    private final int ink;
    private final int muted;
    private final int accent;
    private final int surface;
    private final int border;
    private final int selectedFill;
    private final int canvasColor;
    private final Runnable close;
    private final AppSettings settings;
    private final WorkshopFavorites favorites;
    private final int tool;
    private final Bundle state;
    private final ScrollView scroll;
    private final LinearLayout body;
    private final TextView title;
    private final ImageButton graphic;
    private Runnable calculate = () -> {};
    private int materialIndex = -1;
    private AlertDialog dialog;
    private ThreadProfileView threadDrawing;
    private EditText threadDiameterSearch;

    WorkshopToolsView(Context context, Design design, boolean dark, int tool, Bundle previous,
                      Runnable close) {
        super(context);
        this.design = design;
        this.dark = dark;
        this.tool = tool;
        this.close = close;
        settings = AppSettings.forView(context);
        favorites = new WorkshopFavorites(context);
        state = previous == null ? new Bundle() : new Bundle(previous);
        materialIndex = state.getInt("materialPage", -1);
        ink = dark ? 0xFFF6F4F1 : 0xFF242327;
        muted = dark ? 0xFFBEBABE : 0xFF59575A;
        accent = dark ? 0xFFFFB55F : 0xFF904100;
        surface = dark ? 0xFF1B1C20 : Color.WHITE;
        border = dark ? 0xFF414044 : 0xFFDDD8D4;
        selectedFill = dark ? 0xFF3F2C1E : 0xFFFFEBD7;
        canvasColor = dark ? 0xFF111216 : 0xFFF7F5F2;
        setOrientation(VERTICAL);
        setBackgroundColor(canvasColor);
        setFocusableInTouchMode(true);
        setClickable(true);

        LinearLayout header = new LinearLayout(context);
        header.setPadding(dp(8), dp(5), dp(8), dp(5));
        header.setGravity(Gravity.CENTER_VERTICAL);
        addView(header, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        TextView back = button("‹", () -> { if (!back()) close.run(); });
        back.setContentDescription("Назад");
        back.setTextSize(30);
        header.addView(back, new LayoutParams(dp(48), dp(48)));
        title = text("", 22, ink, 700);
        title.setPadding(dp(10), 0, dp(6), 0);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        header.addView(title, new LayoutParams(0, WRAP_CONTENT, 1));
        graphic = icon(R.drawable.workshop_ic_profile, "Чертёж профиля", () -> { if (threadDrawing != null) showProfile(false, threadDrawing); });
        graphic.setVisibility(GONE);
        header.addView(graphic, new LayoutParams(dp(47), dp(48)));
        scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        addView(scroll, new LayoutParams(MATCH_PARENT, 0, 1));
        FrameLayout frame = new FrameLayout(context);
        scroll.addView(frame, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        body = column();
        body.setPadding(dp(15), dp(12), dp(15), dp(26));
        int width = getResources().getConfiguration().screenWidthDp;
        frame.addView(body, new FrameLayout.LayoutParams(width > 620 ? dp(620) : MATCH_PARENT,
                WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        render();
        int scrollY = state.getInt("scroll");
        if (scrollY > 0) scroll.post(() -> scroll.scrollTo(0, scrollY));
    }

    Bundle snapshot() {
        Bundle result = new Bundle(state);
        result.putInt("scroll", scroll.getScrollY());
        result.putInt("materialPage", materialIndex);
        return result;
    }

    void refreshSettings() {
        int offset = scroll.getScrollY();
        render();
        scroll.post(() -> scroll.scrollTo(0, offset));
    }

    Bundle rememberedInputs() {
        Bundle values = new Bundle(state);
        values.remove("threadStage");
        values.remove("threadSearch");
        values.remove("materialPage");
        return values;
    }

    boolean back() {
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
            return true;
        }
        if (tool == 1 && state.getInt("threadStage") > 0) {
            change("threadStage", state.getInt("threadStage") - 1);
            return true;
        }
        if (tool == 5 && materialIndex >= 0) {
            materialIndex = -1;
            rebuild();
            return true;
        }
        if (tool == 5 && state.getInt("materialGroup", -1) >= 0) {
            change("materialGroup", -1);
            return true;
        }
        return false;
    }

    void hideKeyboard() {
        View focused = findFocus();
        if (focused != null) focused.clearFocus();
        InputMethodManager manager = getContext().getSystemService(InputMethodManager.class);
        if (manager != null) manager.hideSoftInputFromWindow(getWindowToken(), 0);
    }

    private void rebuild() {
        hideKeyboard();
        render();
        scroll.scrollTo(0, 0);
    }

    private void render() {
        calculate = () -> {};
        threadDrawing = null;
        if (threadDiameterSearch != null) {
            removeView(threadDiameterSearch);
            threadDiameterSearch = null;
        }
        body.setOnLongClickListener(null);
        body.setLongClickable(false);
        body.removeAllViews();
        title.setText(NAMES[tool]);
        favoriteMenu(title, tool == 5 && materialIndex >= 0
                ? "material:" + WorkshopMaterials.ALL.get(materialIndex).name() : "tool:" + tool);
        switch (tool) {
            case 0 -> speed();
            case 1 -> thread();
            case 2 -> knurl();
            case 3 -> mass();
            case 4 -> tolerance();
            case 5 -> materials();
            case 6 -> quick();
            default -> throw new IllegalArgumentException("Unknown tool");
        }
        calculate.run();
    }

    private void speed() {
        LinearLayout inputs = card("Параметры шпинделя");
        EditText capField = field(inputs, "cap", "Лимит G50, об/мин", "");
        EditText sField = field(inputs, "css", "Скорость резания S, м/мин", "");
        EditText diameterField = field(inputs, "diameter", "Диаметр резания, мм", "");
        Result result = result("Обороты шпинделя");
        calculate = () -> {
            double cap = positive(capField);
            double s = positive(sField);
            double diameter = positive(diameterField);
            if (!valid(cap, s)) {
                result.show("—", "Введите лимит G50 и скорость S.");
                return;
            }
            WorkshopMath.Speed speed = WorkshopMath.speed(true, cap, s, diameter);
            String detail = "Пороговый диаметр  " + fmt(speed.crossover(), 3) + " мм";
            if (valid(diameter) && speed.limited()) detail += "\nДействует ограничение G50.";
            result.show(valid(diameter) ? fmt(speed.rpm(), 0) + " об/мин" : "—", detail);
        };
    }

    private void thread() {
        int stage = state.getInt("threadStage");
        boolean internal = internalThread();
        graphic.setVisibility(stage == 3 ? VISIBLE : GONE);
        int index = state.getInt("threadDiameter", 10);
        double diameter = threadDiameter(index);
        String designation = "M" + fmt(diameter, 1);
        double[] pitches = MetricPitch.forDiameter(diameter);
        if (stage == 0) {
            title.setText("Тип резьбы");
            LinearLayout head = card("Метрическая резьба");
            head.addView(text("ГОСТ 24705-2004  ·  Профиль 60°", 14, muted, 450));
            String[] labels = {"Внутренняя резьба", "Наружная резьба"};
            for (int i = 0; i < labels.length; i++) {
                final int mode = 1 - i;
                LinearLayout tile = shapeChoice(labels[i], 3 + i, mode == (internal ? 1 : 0), () -> {
                    state.putInt("threadMode", mode);
                    change("threadStage", 1);
                });
                favoriteMenu(tile, "thread:" + mode);
                LayoutParams params = new LayoutParams(dp(Math.max(210,
                        Math.min(310, getResources().getConfiguration().screenWidthDp - 44))), WRAP_CONTENT);
                params.gravity = Gravity.CENTER_HORIZONTAL;
                params.topMargin = dp(9);
                params.bottomMargin = dp(10);
                body.addView(tile, params);
            }
        } else if (stage == 1) {
            title.setText("Выберите диаметр");
            EditText search = new EditText(getContext());
            search.setSingleLine();
            search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            search.setHint("Поиск диаметра, например М6");
            styleInput(search);
            search.setText(state.getString("threadSearch", ""));
            LayoutParams searchSize = new LayoutParams(MATCH_PARENT, dp(49));
            searchSize.setMargins(dp(15), dp(4), dp(15), dp(4));
            threadDiameterSearch = search;
            addView(search, 1, searchSize);
            TextView[] options = new TextView[154];
            String[] diameters = new String[options.length];
            for (int n = 0; n < options.length; n++) {
                final int choice = n;
                diameters[n] = fmt(threadDiameter(n), 1).replace(',', '.');
                options[n] = listChoice("M" + fmt(threadDiameter(n), 1), () -> {
                    state.putInt("threadDiameter", choice);
                    state.putInt("threadPitch", 0);
                    change("threadStage", 2);
                });
            }
            TextView empty = text("Диаметр не найден", 16, muted, 520);
            body.addView(empty);
            Runnable filter = () -> {
                String input = search.getText().toString();
                state.putString("threadSearch", input);
                String query = input.toLowerCase(Locale.ROOT)
                        .replace("м", "").replace("m", "").replace(",", ".").strip();
                boolean found = false;
                for (int n = 0; n < options.length; n++) {
                    boolean matches = diameters[n].startsWith(query)
                            || !diameters[n].contains(".") && (diameters[n] + ".0").equals(query);
                    options[n].setVisibility(matches ? VISIBLE : GONE);
                    found |= matches;
                }
                empty.setVisibility(found ? GONE : VISIBLE);
            };
            watch(search, filter);
            filter.run();
        } else if (stage == 2) {
            title.setText("Выберите шаг");
            if (pitches.length > 0 && pitches[0] > 0) {
                threadHeading("Основной шаг (крупный)");
                pitchChoice(designation, pitches[0], 0);
            }
            if (pitches.length > 1) {
                threadHeading("Мелкий шаг");
                for (int i = 1; i < pitches.length; i++) pitchChoice(designation, pitches[i], i);
            }
            listChoice("Ввести свой шаг", () -> selectPitch(-1));
        } else {
            title.setText("Информация о резьбе");
            int selection = state.getInt("threadPitch");
            boolean custom = selection == -1;
            LinearLayout parameters = card(null);
            parameters.setPadding(dp(17), dp(19), dp(17), dp(14));
            TextView label = text(designation, 37, ink, 750);
            label.setGravity(Gravity.CENTER);
            parameters.addView(label);
            String kind = internal ? "Внутренняя резьба" : "Наружная резьба";
            TextView description = text("Метрическая цилиндрическая резьба · 60°", 15, muted, 520);
            description.setGravity(Gravity.CENTER);
            parameters.addView(description);
            TextView units = text("Единицы измерения · мм", 14, muted, 550);
            units.setGravity(Gravity.CENTER);
            units.setPadding(0, dp(7), 0, dp(10));
            parameters.addView(units);
            dataRow(parameters, "Тип резьбы").setText(kind);
            dataRow(parameters, "Номинальный диаметр").setText(precise(diameter) + " мм");
            EditText customField = custom ? field(parameters, "threadCustomPitch", "Шаг P, мм", "") : null;
            TextView pitchText = dataRow(parameters, "Шаг P");
            TextView depthText = dataRow(parameters, "Глубина по радиусу");
            TextView tolerance = dataRow(parameters, "Класс допуска");
            dataRow(parameters, "Тип шага").setText(custom ? "Ручной" : selection == 0 ? "Основной (крупный)" : "Мелкий");

            Result bottom = result((internal ? "D" : "d₃") + " · Номинальный диаметр впадин");
            LinearLayout dimensions = card("Диаметры и предельные размеры");
            ThreadDimension major, middle, minor, root = null;
            TextView drill = null;
            if (internal) {
                minor = threadDimension(dimensions, "D₁ · Внутренний диаметр");
                drill = dataRow(dimensions, "Сверло под режущий метчик · D − P");
                middle = threadDimension(dimensions, "D₂ · Средний диаметр");
                major = threadDimension(dimensions, "D · Наружный диаметр");
            } else {
                major = threadDimension(dimensions, "d · Наружный диаметр");
                middle = threadDimension(dimensions, "d₂ · Средний диаметр");
                minor = threadDimension(dimensions, "d₁ · Внутренний диаметр");
                root = threadDimension(dimensions, "d₃ · Диаметр по впадинам");
            }
            ThreadDimension rootRow = root;
            TextView drillRow = drill;

            LinearLayout geometryCard = card("Геометрия профиля");
            String[] symbols = {"H · Высота исходного треугольника", "5H/8 · Рабочая высота",
                    "H/8 · Усечение вершины", "H/4 · Усечение впадины", "3H/8 · Суммарное усечение",
                    "P/2 · Половина шага", "P/4 · Четверть шага", "P/8 · Восьмая часть шага"};
            List<TextView> metrics = new ArrayList<>();
            for (String symbol : symbols) metrics.add(dataRow(geometryCard, symbol));

            TextView cMin = dataRow(geometryCard, "Cmin · Минимальный срез по впадине");
            TextView cMax = dataRow(geometryCard, "Cmax · Максимальный срез по впадине");
            TextView radius = dataRow(geometryCard, "Rmax · Справочный радиус при срезе H/6");
            TextView rMin = dataRow(geometryCard, "Rmin · Минимальный радиус впадины");
            geometryCard.addView(text(internal
                            ? "C и R — справочная геометрия скругления. Cmax рассчитан по ширине допуска D₂."
                            : "Пределы скруглённой впадины по п. 9.2 ГОСТ 16093 относятся к крепежу класса прочности 8.8 и выше.",
                    13, muted, 500));
            dimensions.addView(text(internal
                            ? "Для D указан номинал и нижняя граница. Верхний предел D не нормирован."
                            : "Строка d₁ показывает размер основного профиля. Повтор номинала в трёх колонках носит справочный характер.",
                    13, muted, 500));

            calculate = () -> {
                double pitch = custom ? positive(customField) : selection >= 0 && selection < pitches.length
                        ? pitches[selection] : Double.NaN;
                WorkshopMath.ThreadSize geometry = WorkshopMath.thread(internal, diameter, pitch);
                boolean validPitch = valid(pitch, geometry.minor(), geometry.root());
                double shownPitch = validPitch ? pitch : Double.NaN;
                MetricThreadLimits.Limits limits = validPitch && !custom
                        ? MetricThreadLimits.forSize(internal, diameter, pitch, geometry) : null;
                String grade = limits == null ? "" : internal ? "6H" : "6h";
                label.setText(validPitch ? designation + " × " + fmt(pitch, 4)
                        + (grade.isEmpty() ? "" : " − " + grade) : designation);
                tolerance.setText(grade.isEmpty() ? "Профиль без поля допуска" : grade);
                pitchText.setText(threadValue(shownPitch));
                depthText.setText(threadValue(validPitch ? geometry.depth() : Double.NaN));
                major.show(diameter, limits == null ? null : limits.major());
                middle.show(validPitch ? geometry.middle() : Double.NaN, limits == null ? null : limits.pitchDiameter());
                double minorValue = validPitch ? geometry.minor() : Double.NaN;
                if (validPitch && !internal) minor.showBasic(minorValue);
                else minor.show(minorValue, limits == null ? null : limits.minor());
                if (rootRow != null) rootRow.show(validPitch ? geometry.root() : Double.NaN,
                        limits == null ? null : limits.root());
                if (drillRow != null) drillRow.setText(validPitch ? "≈ " + threadValue(diameter - pitch) : "—");
                bottom.show(threadValue(validPitch ? geometry.root() : Double.NaN), "");
                double h = validPitch ? geometry.triangle() : Double.NaN;
                double[] values = {h, 5 * h / 8, h / 8, h / 4, 3 * h / 8,
                        shownPitch / 2, shownPitch / 4, shownPitch / 8};
                for (int i = 0; i < values.length; i++) metrics.get(i).setText(threadValue(values[i]));
                MetricThreadLimits.RootGeometry rounding = MetricThreadLimits.RootGeometry.from(shownPitch, h, limits);
                cMin.setText(threadValue(rounding.cMin()));
                cMax.setText(threadValue(rounding.cMax()));
                radius.setText(threadValue(rounding.rMaxReference()));
                rMin.setText(threadValue(rounding.rMin()));
                threadDrawing = new ThreadProfileView(getContext(), dark, internal, diameter, shownPitch, geometry, rounding);
            };
        }
    }

    private String threadValue(double value) {
        return Double.isFinite(value) ? fmt(value, Math.max(3, settings.workshopPrecision())) + " мм" : "—";
    }

    private ThreadDimension threadDimension(LinearLayout parent, String title) {
        TextView nominal = dataRow(parent, title);
        LinearLayout header = (LinearLayout) nominal.getParent();
        TextView deviations = text("", 13, muted, 500);
        deviations.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        deviations.setPadding(dp(9), 0, 0, 0);
        header.addView(deviations, new LayoutParams(WRAP_CONTENT, MATCH_PARENT));
        LinearLayout bounds = new LinearLayout(getContext());
        parent.addView(bounds, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        String[] labels = {"Мин.", "Среднее", "Макс."};
        TextView[] values = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            LinearLayout column = column();
            column.setPadding(dp(4), dp(3), dp(4), dp(8));
            bounds.addView(column, new LayoutParams(0, WRAP_CONTENT, 1));
            column.addView(text(labels[i], 12, muted, 500));
            values[i] = text("—", 14, ink, 600);
            values[i].setTextIsSelectable(true);
            column.addView(values[i]);
        }
        return new ThreadDimension(nominal, deviations, values, bounds);
    }

    private final class ThreadDimension {
        private final TextView nominal;
        private final TextView deviations;
        private final TextView[] values;
        private final View bounds;

        ThreadDimension(TextView nominal, TextView deviations, TextView[] values, View bounds) {
            this.nominal = nominal;
            this.deviations = deviations;
            this.values = values;
            this.bounds = bounds;
        }

        void show(double number, MetricThreadLimits.Range range) {
            nominal.setText(threadValue(number));
            bounds.setVisibility(range == null ? View.GONE : View.VISIBLE);
            deviations.setVisibility(GONE);
            if (range == null) return;
            String upper = signedOffset(range.high() - number);
            String lower = signedOffset(range.low() - number);
            if (!upper.isEmpty() || !lower.isEmpty()) {
                deviations.setVisibility(VISIBLE);
                deviations.setText(upper.isEmpty() ? lower : lower.isEmpty() ? upper : upper + "\n" + lower);
            }
            values[0].setText(threadValue(range.low()));
            values[1].setText(threadValue(range.mean()));
            values[2].setText(threadValue(range.high()));
        }

        void showBasic(double number) {
            nominal.setText(threadValue(number));
            deviations.setVisibility(GONE);
            bounds.setVisibility(VISIBLE);
            for (TextView value : values) value.setText(threadValue(number));
        }

        private String signedOffset(double offset) {
            if (!Double.isFinite(offset) || Math.abs(offset) < 1e-9) return "";
            return (offset >= 0 ? "+" : "−") + fmt(Math.abs(offset), Math.max(3, settings.workshopPrecision()));
        }
    }


    private void pitchChoice(String designation, double pitch, int index) {
        listChoice(designation + " × " + fmt(pitch, 4), () -> selectPitch(index));
    }

    private void selectPitch(int index) {
        state.putInt("threadPitch", index);
        change("threadStage", 3);
    }

    private void threadHeading(String label) {
        TextView heading = text(label, 21, ink, 650);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(dp(6), dp(9), dp(6), dp(11));
        body.addView(heading, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    private TextView listChoice(String title, Runnable action) {
        TextView row = button(title, action);
        row.setBackground(ripple(surface, 12));
        row.setTextSize(23);
        row.setTypeface(Design.weight(720));
        row.setMinHeight(dp(68));
        row.setPadding(dp(12), dp(8), dp(12), dp(8));
        LayoutParams params = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.bottomMargin = dp(10);
        body.addView(row, params);
        return row;
    }

    private TextView dataRow(LinearLayout parent, String name) {
        View line = new View(getContext());
        line.setBackgroundColor(border);
        LayoutParams lineParams = new LayoutParams(MATCH_PARENT, dp(1));
        lineParams.topMargin = dp(5);
        parent.addView(line, lineParams);
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(tool == 1 ? 45 : 37));
        row.addView(text(name, tool == 1 ? 16 : 14, muted, 520), new LayoutParams(0, WRAP_CONTENT, 1));
        TextView value = text("—", tool == 1 ? 17 : 15, ink, 650);
        value.setGravity(Gravity.END);
        value.setPadding(dp(6), 0, 0, 0);
        value.setTextIsSelectable(true);
        row.addView(value);
        parent.addView(row);
        return value;
    }

    private LinearLayout shapeChoice(String label, int shape, boolean selected, Runnable action) {
        LinearLayout tile = column();
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(4), dp(8), dp(4), dp(8));
        tile.setBackground(ripple(selected ? selectedFill : surface, 14));
        if (shape >= 3) {
            ImageView image = new ImageView(getContext());
            image.setImageResource(shape == 3 ? R.drawable.thread_reference_nut : R.drawable.thread_reference_bolt);
            if (dark) image.setColorFilter(0xFFDCE2E3);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            LayoutParams drawing = new LayoutParams(MATCH_PARENT, dp(170));
            drawing.topMargin = dp(3);
            drawing.bottomMargin = dp(9);
            tile.addView(image, drawing);
        } else {
            tile.addView(new WorkshopShapeView(getContext(), shape, dark), new LayoutParams(MATCH_PARENT, dp(82)));
        }
        TextView name = text(label, shape >= 3 ? 19 : 13, selected ? accent : ink, 650);
        name.setGravity(Gravity.CENTER);
        tile.addView(name);
        tile.setContentDescription(label);
        tile.setSelected(selected);
        tile.setFocusable(true);
        tile.setOnClickListener(v -> { MainActivity.tick(v); action.run(); });
        return tile;
    }

    private static double threadDiameter(int index) {
        return index <= 107 ? 1 + index * .5 : 55 + index - 108;
    }

    private boolean internalThread() {
        return state.getInt("threadMode", settings.internalThreadDefault() ? 1 : 0) == 1;
    }

    private void showProfile(boolean full, ThreadProfileView drawing) {
        hideKeyboard();
        Context context = themed();
        LinearLayout layout = column();
        layout.setPadding(dp(12), dp(8), dp(12), dp(12));
        layout.setBackgroundColor(canvasColor);
        LinearLayout toolbar = new LinearLayout(getContext());
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        layout.addView(toolbar, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        TextView toggle = button(full ? "‹ Свернуть" : "⛶ На весь экран", () -> {
            dialog.dismiss();
            ((LinearLayout) drawing.getParent()).removeView(drawing);
            showProfile(!full, drawing);
        });
        toolbar.addView(toggle, new LayoutParams(0, dp(48), 1));
        TextView zoomOut = button("−", () -> drawing.zoomBy(1f / 1.35f));
        zoomOut.setContentDescription("Уменьшить");
        toolbar.addView(zoomOut, new LayoutParams(dp(48), dp(48)));
        TextView zoomIn = button("+", () -> drawing.zoomBy(1.35f));
        zoomIn.setContentDescription("Увеличить");
        toolbar.addView(zoomIn, new LayoutParams(dp(48), dp(48)));
        TextView dismiss = button("×", () -> dialog.dismiss());
        dismiss.setContentDescription("Закрыть чертёж");
        toolbar.addView(dismiss, new LayoutParams(dp(48), dp(48)));
        if (drawing.getParent() instanceof LinearLayout previous) previous.removeView(drawing);
        layout.addView(drawing, new LayoutParams(MATCH_PARENT, full ? 0 : dp(getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE ? 218 : 325), full ? 1 : 0));
        dialog = new AlertDialog.Builder(context).setView(layout).create();
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setGravity(full ? Gravity.CENTER : Gravity.BOTTOM);
            dialog.getWindow().setLayout(MATCH_PARENT, full ? MATCH_PARENT : WRAP_CONTENT);
        }
    }

    private void knurl() {
        int mode = state.getInt("knurlMode");
        boolean diamond = mode == 1;
        segments(new String[]{"Прямая", "Сетчатая"}, mode, i -> change("knurlMode", i));
        LinearLayout input = card("Заготовка и ролик");
        EditText diameter = field(input, "knurlDiameter", "Диаметр до накатки, мм", "");
        if (diamond) choose(input, "Как измерен шаг", new String[]{"По окружности детали", "Поперёк зуба"},
                state.getInt("knurlBasis"), i -> change("knurlBasis", i));
        EditText pitch = field(input, "knurlPitch", "Шаг ролика, мм", "");
        EditText angle = diamond && state.getInt("knurlBasis") == 1
                ? field(input, "knurlAngle", "Угол линии зуба к оси детали, °", "") : null;
        Result result = result("Ближайший диаметр под накатку");
        calculate = () -> {
            double d = positive(diameter);
            double p = positive(pitch);
            double beta = angle == null ? 0 : positive(angle);
            if (!valid(d, p) || !Double.isFinite(beta) || beta >= 90) {
                result.show("—", "Введите диаметр и шаг" + (angle == null ? "." : ". Угол должен быть больше 0° и меньше 90°."));
                return;
            }
            WorkshopMath.Knurl geometry = WorkshopMath.knurl(d, p, beta);
            long teeth = geometry.nearest();
            if (teeth > 1_000_000_000L) {
                result.show("—", "Слишком большое отношение диаметра к шагу.");
                return;
            }
            StringBuilder details = new StringBuilder("Зубьев по окружности  ").append(fmt(teeth, 0))
                    .append("\nШаг по окружности  ").append(fmt(geometry.circularPitch(), 4)).append(" мм");
            if (teeth > 1) {
                details.append("\n\nМеньшие диаметры");
                for (long n = teeth - 1; n >= Math.max(1, teeth - 5); n--) {
                    details.append("\n").append(precise(geometry.diameter(n))).append(" мм");
                }
            }
            details.append("\n\nБольшие диаметры");
            for (long n = teeth + 1; n <= teeth + 2; n++) {
                details.append("\n").append(precise(geometry.diameter(n))).append(" мм");
            }
            result.show(precise(geometry.diameter(teeth)) + " мм", details.toString());
        };
    }

    private void mass() {
        int shape = state.getInt("massShape");
        LinearLayout shapes = new LinearLayout(getContext());
        LayoutParams shapeRow = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        shapeRow.bottomMargin = dp(10);
        body.addView(shapes, shapeRow);
        for (int i = 0; i < SHAPES.length; i++) {
            final int choice = i;
            LinearLayout tile = shapeChoice(SHAPES[i], i, i == shape, () -> change("massShape", choice));
            favoriteMenu(tile, "shape:" + i);
            LayoutParams params = new LayoutParams(0, WRAP_CONTENT, 1);
            if (i > 0) params.leftMargin = dp(5);
            shapes.addView(tile, params);
        }
        LinearLayout input = card("Материал и размеры");
        int selected = state.getInt("massMaterial");
        WorkshopMaterials.Material material = WorkshopMaterials.ALL.get(selected);
        TextView picker = button(material.name() + "   ▾", () -> openMassPicker(null));
        picker.setContentDescription("Материал. " + material.name());
        picker.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        picker.setBackground(ripple(canvasColor, 11));
        input.addView(picker, new LayoutParams(MATCH_PARENT, dp(48)));
        input.addView(text("Плотность  " + fmt(material.density(), 0) + " кг/м³", 13, muted, 400));
        EditText diameter = field(input, shape < 2 ? "massDiameter" : "massWidth",
                shape < 2 ? "Наружный диаметр, мм" : "Ширина, мм", "");
        EditText other = shape == 0 ? null : field(input, shape == 1 ? "massWall" : "massHeight",
                shape == 1 ? "Толщина стенки, мм" : "Высота, мм", "");
        EditText length = field(input, "massLength", "Длина одной заготовки, мм", "");
        EditText amount = field(input, "massCount", "Количество, шт.", "1", true);
        Result result = result("Масса партии");
        LinearLayout comparisons = new LinearLayout(getContext());
        comparisons.setPadding(0, dp(5), 0, 0);
        LinearLayout resultCard = (LinearLayout) result.value().getParent();
        resultCard.addView(comparisons, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        calculate = () -> {
            comparisons.removeAllViews();
            double d = positive(diameter);
            double b = other == null ? 1 : positive(other);
            double l = positive(length);
            double n = positive(amount);
            if (!valid(d, b, l, n) || n != Math.rint(n) || (shape == 1 && b >= d / 2)) {
                result.show("—", "Введите размеры и целое количество."
                        + (shape == 1 ? " Стенка трубы должна быть меньше её радиуса." : ""));
                return;
            }
            double area = switch (shape) {
                case 0 -> WorkshopMath.roundArea(d);
                case 1 -> WorkshopMath.tubeArea(d, b);
                default -> d * b;
            };
            double piece = WorkshopMath.mass(material.density(), area, l);
            if (!valid(piece, piece * n)) {
                result.show("—", "Значение выходит за пределы расчёта.");
                return;
            }
            result.show(precise(piece * n) + " кг", "Одна заготовка  " + precise(piece) + " кг\n"
                    + "Одна заготовка, объём  " + precise(area * l / 1000) + " см³");
            massComparison(comparisons, "Одна заготовка", piece);
            if (n > 1) massComparison(comparisons, "Партия", piece * n);
        };
        note("Масса теоретическая. Используются номинальные размеры и справочная плотность из раздела «Материалы».");
    }

    private void massComparison(LinearLayout parent, String title, double kilograms) {
        MassComparison comparison = MassComparison.nearest(kilograms);
        LinearLayout tile = column();
        tile.setPadding(dp(8), dp(6), dp(8), dp(6));
        LayoutParams space = new LayoutParams(0, WRAP_CONTENT, 1);
        space.rightMargin = dp(3);
        parent.addView(tile, space);
        tile.setBackground(panel(surface, border, 11));
        tile.addView(text(title, 13, muted, 550));
        ImageView image = new ImageView(getContext());
        image.setImageResource(comparison.drawable);
        image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(image, new LayoutParams(dp(48), dp(48)));
        double ratio = kilograms / comparison.kilograms;
        String mark = ratio >= .8 && ratio <= 1.25 ? "≈ " : "";
        tile.addView(text(mark + comparison.label, 14, ink, 600));
        String reference = comparison.kilograms >= 1 ? fmt(comparison.kilograms, 2) + " кг"
                : fmt(comparison.kilograms * 1000, 1) + " г";
        tile.addView(text("Ориентир · " + reference, 12, muted, 450));
    }

    private void tolerance() {
        int mode = state.getInt("toleranceMode");
        segments(new String[]{"Поле допуска", "Общие допуски"}, mode, i -> change("toleranceMode", i));
        LinearLayout input = card(mode == 0 ? "Обозначение на чертеже" : "Запись в техтребованиях");
        String[] standards = {"ГОСТ 30893.1-2002", "ОСТ 4 Г0.070.014", "ОСТ 1 02578-86"};
        int standard = state.getInt("toleranceStandard");
        if (mode == 1) choose(input, "Документ", standards, standard, i -> change("toleranceStandard", i));
        String[] kinds = mode == 0 ? new String[]{"Вал", "Отверстие"}
                : standard == 2 ? new String[]{"Диаметр вала d₂", "Диаметр отверстия d", "Размер вала b₁, d₃, l₁",
                    "Размер отверстия b, d₁, l"}
                : new String[]{"Вал", "Отверстие", "Прочий линейный размер"};
        String kindKey = mode == 0 ? "explicitKind" : "generalKind" + standard;
        // Preserve the numerical IDs in stored state and in the tolerance tables.
        int kind = state.getInt(kindKey, 1);
        int kindOption = kind < 2 || (mode == 1 && standard == 2) ? kind ^ 1 : kind;
        IntConsumer changeKind = i -> change(kindKey, i < 2 || (mode == 1 && standard == 2) ? i ^ 1 : i);
        int field = state.getInt("toleranceField");
        int grade = state.getInt("toleranceGrade", 15);
        int precision = state.getInt("generalPrecision", 1);
        int variant = state.getInt("generalVariant");
        if (mode == 0) {
            choose(input, "Тип размера", kinds, kindOption, changeKind);
            String[] fields = WorkshopTolerances.FIELDS.clone();
            if (kind == 1) for (int i = 0; i < fields.length; i++) fields[i] = fields[i].toLowerCase(Locale.ROOT);
            choose(input, "Основное отклонение", fields, field, i -> change("toleranceField", i));
            choose(input, "Квалитет IT", WorkshopTolerances.GRADES, grade, i -> change("toleranceGrade", i));
        } else if (standard == 0) {
            choose(input, "Как задан общий допуск", new String[]{"Таблица 1 · ± класс",
                    "Приложение А · вариант 1 по IT", "Приложение А · вариант 2 по t"},
                    variant, i -> change("generalVariant", i));
            choose(input, "Класс точности", new String[]{"f · точный", "m · средний", "c · грубый", "v · очень грубый"},
                    precision, i -> change("generalPrecision", i));
            if (variant != 0) choose(input, "Тип размера", kinds, kindOption, changeKind);
        } else if (standard == 1) {
            choose(input, "Тип размера", kinds, kindOption, changeKind);
        } else {
            choose(input, "Тип размера по рисунку 1", kinds, kindOption, changeKind);
        }
        EditText nominal = field(input, "nominal", "Номинальный размер, мм", "");
        Result result = result("Предельные размеры");
        calculate = () -> {
            double d = positive(nominal);
            if (!valid(d)) {
                result.show("—", "Введите номинальный размер и сверьте выбранное правило с чертежом.");
                return;
            }
            WorkshopMath.Limits limits;
            if (mode == 0) limits = WorkshopTolerances.field(d, kind, field, grade);
            else if (standard == 0) limits = WorkshopTolerances.general(d, kind, precision, variant);
            else if (standard == 1) limits = d >= .1 ? WorkshopTolerances.fromIt(d, kind, d <= 1 ? 13 : 14) : null;
            else limits = WorkshopTolerances.ost1(d, kind);
            if (limits == null) {
                result.show("—", "Для этого размера или сочетания в выбранной таблице значения нет.");
                return;
            }
            String symbol = mode == 0 ? (kind == 0 ? WorkshopTolerances.FIELDS[field]
                    : WorkshopTolerances.FIELDS[field].toLowerCase(Locale.ROOT)) + WorkshopTolerances.GRADES[grade]
                    : standards[standard];
            double min = d + limits.lowerDeviation();
            double max = d + limits.upperDeviation();
            double middle = min + (max - min) / 2;
            result.show(fmt(min, 6) + " – " + fmt(max, 6) + " мм",
                    symbol + "\nСреднее значение  " + fmt(middle, 7) + " мм\nНижнее отклонение  " + signed(limits.lowerDeviation()) + " мм"
                            + "\nВерхнее отклонение  " + signed(limits.upperDeviation()) + " мм");
        };

    }

    private void openMassPicker(WorkshopMaterials.Group group) {
        hideKeyboard();
        LinearLayout listing = column();
        listing.setPadding(dp(12), dp(6), dp(12), dp(12));
        ScrollView area = new ScrollView(getContext());
        area.addView(listing);
        if (group == null) {
            for (WorkshopMaterials.Group item : WorkshopMaterials.Group.values()) {
                materialGroupCard(listing, item, () -> {
                    dialog.dismiss();
                    openMassPicker(item);
                });
            }
        } else {
            for (int index : WorkshopMaterials.inGroup(group)) {
                WorkshopMaterials.Material material = WorkshopMaterials.ALL.get(index);
                materialOption(listing, material, () -> {
                    dialog.dismiss();
                    change("massMaterial", index);
                });
            }
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(themed())
                .setTitle(group == null ? "Группы материалов" : group.title)
                .setView(area).setNegativeButton("Закрыть", null);
        if (group != null) builder.setNeutralButton("Все группы", (window, which) -> openMassPicker(null));
        dialog = builder.create();
        dialog.show();
    }

    private void materials() {
        if (materialIndex >= 0) {
            materialDetails(WorkshopMaterials.ALL.get(materialIndex));
            return;
        }
        int groupNumber = state.getInt("materialGroup", -1);
        WorkshopMaterials.Group group = groupNumber < 0 ? null : WorkshopMaterials.Group.values()[groupNumber];
        title.setText(group == null ? "Материалы" : group.title);
        LinearLayout search = card(null);
        EditText query = new EditText(getContext());
        query.setSingleLine();
        query.setHint("Поиск марки или группы");
        query.setContentDescription("Поиск материалов");
        styleInput(query);
        search.addView(query, new LayoutParams(MATCH_PARENT, dp(48)));
        String searchKey = group == null ? "materialQuery" : "materialGroupQuery";
        query.setText(state.getString(searchKey, ""));
        LinearLayout listing = column();
        body.addView(listing);
        Runnable filter = () -> renderMaterials(listing, group, query.getText().toString());
        watch(query, () -> {
            state.putString(searchKey, query.getText().toString());
            filter.run();
        });
        filter.run();
    }

    private void renderMaterials(LinearLayout listing, WorkshopMaterials.Group inside, String query) {
        listing.removeAllViews();
        String key = query.trim().toLowerCase(RUSSIAN);
        boolean groupsOnly = key.isEmpty() && inside == null;
        int found = 0;
        for (WorkshopMaterials.Group group : WorkshopMaterials.Group.values()) {
            if (inside != null && group != inside) continue;
            if (groupsOnly) {
                materialGroupCard(listing, group, () -> {
                    state.remove("materialGroupQuery");
                    change("materialGroup", group.ordinal());
                });
                continue;
            }
            LinearLayout groupCard = null;
            for (int i : WorkshopMaterials.inGroup(group)) {
                WorkshopMaterials.Material material = WorkshopMaterials.ALL.get(i);
                if (!(material.name() + " " + group.title + " " + WorkshopMaterials.details(material).composition())
                        .toLowerCase(RUSSIAN).contains(key)) continue;
                if (groupCard == null) groupCard = cardInto(listing, inside == null ? group.title : "Марки");
                materialRow(groupCard, i);
                found++;
            }
        }
        if (found == 0 && !groupsOnly) cardInto(listing, "Материалы не найдены");
    }

    private void materialGroupCard(LinearLayout parent, WorkshopMaterials.Group group, Runnable open) {
        FrameLayout frame = new FrameLayout(getContext());
        frame.setBackground(panel(surface, border, 14));
        frame.setClipToOutline(true);
        LayoutParams params = new LayoutParams(MATCH_PARENT, dp(110));
        params.bottomMargin = dp(9);
        parent.addView(frame, params);
        ImageView image = new ImageView(getContext());
        image.setImageResource(group.image());
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(image, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        View shade = new View(getContext());
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xED101218, 0x99101218, 0x1D101218}));
        frame.addView(shade, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        TextView name = text(group.title, 18, Color.WHITE, 700);
        name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        name.setPadding(dp(15), dp(6), dp(50), dp(6));
        frame.addView(name, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        frame.setForeground(ripple(Color.TRANSPARENT, 14));
        frame.setContentDescription(group.title);
        frame.setFocusable(true);
        frame.setOnClickListener(v -> { MainActivity.tick(v); open.run(); });
        favoriteMenu(frame, "group:" + group.name());
    }

    private void materialRow(LinearLayout card, int index) {
        WorkshopMaterials.Material material = WorkshopMaterials.ALL.get(index);
        materialOption(card, material, () -> {
            materialIndex = index;
            state.putInt("materialSection", 0);
            rebuild();
        });
    }

    private void materialOption(LinearLayout parent, WorkshopMaterials.Material material, Runnable open) {
        TextView row = button(material.name() + "   ›\n" + fmt(material.density(), 0) + " кг/м³", open);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinHeight(dp(58));
        parent.addView(row, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        favoriteMenu(row, "material:" + material.name());
    }

    private void materialDetails(WorkshopMaterials.Material material) {
        title.setText(material.name());
        int section = state.getInt("materialSection");
        segments(new String[]{"Свойства", "В работе", "О материале"}, section, i -> change("materialSection", i));
        WorkshopMaterials.Details details = WorkshopMaterials.details(material);
        if (section == 0) {
            LinearLayout chemistry = card("Основной состав · массовая доля");
            for (String element : details.composition().split(";")) {
                String[] pair = element.trim().split("=", 2);
                dataRow(chemistry, pair[0] + " · " + WorkshopMaterials.elementName(pair[0])).setText(pair[1]);
            }
            LinearLayout information = card(material.group().title);
            item(information, "Плотность справочная", fmt(material.density(), 0) + " кг/м³");
            item(information, "Плавление", details.melting());
            item(information, "Свариваемость", material.welding());
            item(information, "Магнитные свойства", material.magnetism());
            item(information, "Особенности", material.properties());
        } else if (section == 1) {
            LinearLayout information = card(material.group().title);
            item(information, "Особенность марки", details.work());
            item(information, "Перед первым проходом", material.group().preparation());
            item(information, "Резание", material.group().machining);
            item(information, "Чистовая обработка", material.group().finishing());
            item(information, "Как проверить результат", material.group().inspection());
        } else {
            LinearLayout information = card(material.group().title);
            item(information, "Чем отличается марка", details.about());
            item(information, "Типичное применение", material.applications());
            item(information, "Семейство сплава", material.group().background);
            item(information, "Что учитывают при выборе", material.group().choice());
            item(information, "Состояние поставки", "Свойства конкретной заготовки зависят от вида проката, "
                    + "термообработки и партии. Состав и состояние материала сверяют с сертификатом.");
        }
        favoriteMenu(body, "material:" + material.name());
    }

    enum Quick {
        RPM(Group.SPEED, "Обороты резания", "об/мин", "n = 1 000 × Vc / (π × D)",
                "Скорость Vc, м/мин", "Диаметр D, мм"),
        CUTTING(Group.SPEED, "Скорость резания", "м/мин", "Vc = π × D × n / 1 000",
                "Обороты n, об/мин", "Диаметр D, мм"),
        TURN_FEED(Group.SPEED, "Подача при точении", "мм/мин", "Vf = n × f",
                "Обороты n, об/мин", "Подача f, мм/об"),
        MILL_FEED(Group.SPEED, "Подача при фрезеровании", "мм/мин", "Vf = n × z × fz",
                "Обороты n, об/мин", "Число эффективных зубьев z", "Подача на зуб fz, мм"),
        TIME(Group.TIMING, "Время прохода", "мин", "T = L / Vf",
                "Длина хода L, мм", "Минутная подача Vf, мм/мин"),
        DEPTH(Group.GEOMETRY, "Радиальная глубина резания", "мм", "ap = |D₁ − D₂| / 2",
                "Начальный диаметр, мм", "Конечный диаметр, мм"),
        TAPER(Group.GEOMETRY, "Конус · угол и конусность", "°", "α = arctan((D − d) / (2 × L))",
                "Большой диаметр D, мм", "Малый диаметр d, мм", "Длина конуса L, мм"),
        CHAMFER(Group.GEOMETRY, "Фаска · осевой вылет", "мм", "L = b / tan(α)",
                "Радиальный размер фаски b, мм", "Угол фаски к оси α, °"),
        PER_REV(Group.SPEED, "Подача на оборот", "мм/об", "f = Vf / n",
                "Минутная подача Vf, мм/мин", "Обороты n, об/мин"),
        PER_TOOTH(Group.SPEED, "Подача на зуб", "мм/зуб", "fz = Vf / (n × z)",
                "Минутная подача Vf, мм/мин", "Обороты n, об/мин", "Число эффективных зубьев z"),
        THREAD_FEED(Group.SPEED, "Подача при нарезании резьбы", "мм/мин", "Vf = P × k × n",
                "Шаг P, мм", "Число заходов k", "Обороты n, об/мин"),
        DRILL_POINT(Group.GEOMETRY, "Высота вершины сверла", "мм", "h = D / (2 × tan(α / 2))",
                "Диаметр сверла D, мм", "Полный угол вершины α, °"),
        TURN_REMOVAL(Group.TIMING, "Съём металла при точении", "см³/мин", "Q = Vc × ap × f",
                "Скорость Vc, м/мин", "Радиальная глубина ap, мм", "Подача f, мм/об"),
        MILL_REMOVAL(Group.TIMING, "Съём металла при фрезеровании", "см³/мин", "Q = ap × ae × Vf / 1 000",
                "Осевая глубина ap, мм", "Радиальная ширина ae, мм", "Минутная подача Vf, мм/мин"),
        DRILL_REMOVAL(Group.TIMING, "Съём металла при сверлении", "см³/мин", "Q = π × D² × Vf / 4 000",
                "Диаметр сверла D, мм", "Минутная подача Vf, мм/мин"),
        DRILL_TIME(Group.TIMING, "Время сверления", "мин", "T = k × L / (f × n)",
                "Длина рабочего хода L, мм", "Подача f, мм/об", "Обороты n, об/мин", "Количество отверстий k");

        enum Group {
            SPEED("Обороты и подачи"), GEOMETRY("Геометрия"), TIMING("Время и производительность");
            final String label;
            Group(String label) { this.label = label; }
        }

        final Group group;
        final String title;
        final String unit;
        final String formula;
        final String[] fields;

        Quick(Group group, String title, String unit, String formula, String... fields) {
            this.group = group;
            this.title = title;
            this.unit = unit;
            this.formula = formula;
            this.fields = fields;
        }

        boolean integerAt(int index) {
            return (this == MILL_FEED && index == 1) || (this == PER_TOOTH && index == 2)
                    || (this == THREAD_FEED && index == 1) || (this == DRILL_TIME && index == 3);
        }

        double evaluate(double[] values) {
            if (values.length != fields.length || !valid(values)) return Double.NaN;
            for (int i = 0; i < values.length; i++) {
                if (integerAt(i) && values[i] != Math.rint(values[i])) return Double.NaN;
            }
            double a = values[0], b = values[1], c = values.length >= 3 ? values[2] : 1;
            return switch (this) {
                case RPM -> WorkshopMath.rpm(a, b);
                case CUTTING -> WorkshopMath.cuttingSpeed(a, b);
                case TURN_FEED -> a * b;
                case MILL_FEED, THREAD_FEED, TURN_REMOVAL -> a * b * c;
                case TIME, PER_REV -> a / b;
                case PER_TOOTH -> a / (b * c);
                case DEPTH -> Math.abs(a - b) / 2;
                case TAPER -> b < a ? Math.toDegrees(Math.atan((a - b) / (2 * c))) : Double.NaN;
                case CHAMFER -> b < 90 ? a / Math.tan(Math.toRadians(b)) : Double.NaN;
                case DRILL_POINT -> b < 180 ? a / (2 * Math.tan(Math.toRadians(b / 2))) : Double.NaN;
                case MILL_REMOVAL -> a * b * c / 1000;
                case DRILL_REMOVAL -> WorkshopMath.roundArea(a) * b / 1000;
                case DRILL_TIME -> a * values[3] / (b * c);
            };
        }
    }

    private void quick() {
        Quick operation = Quick.values()[state.getInt("quickMode")];
        LinearLayout picker = card(operation.group.label);
        TextView selected = button(operation.title + "  ▾", () -> selectQuick(operation));
        selected.setContentDescription("Расчёт. " + operation.title);
        selected.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        selected.setBackground(ripple(canvasColor, 12));
        picker.addView(selected, new LayoutParams(MATCH_PARENT, dp(51)));
        LinearLayout input = card("Исходные данные");
        EditText[] fields = new EditText[operation.fields.length];
        for (int i = 0; i < fields.length; i++) {
            fields[i] = field(input, operation.name() + i, operation.fields[i], "", operation.integerAt(i));
        }
        Result result = result(operation.title);
        favoriteMenu(result.value(), "quick:" + operation.name());
        calculate = () -> {
            double[] values = new double[fields.length];
            for (int i = 0; i < values.length; i++) values[i] = positive(fields[i]);
            double value = operation.evaluate(values);
            String details = operation.formula;
            if (!Double.isFinite(value)) {
                result.show("—", (valid(values) ? "Проверьте диапазон исходных значений." : "Заполните исходные данные.") + "\n" + details);
                return;
            }
            if (operation == Quick.TAPER) details += "\nПолный угол  " + precise(2 * value) + "°"
                    + "\nКонусность (D − d) / L  " + fmt((values[0] - values[1]) / values[2], 6);
            if (operation == Quick.TIME || operation == Quick.DRILL_TIME) {
                details += "\nВремя в секундах  " + precise(value * 60) + " с";
            }
            if (operation == Quick.THREAD_FEED) details += "\nХод резьбы  " + precise(values[0] * values[1]) + " мм/об";
            result.show(precise(value) + " " + operation.unit, details);
        };
        source(body, "Sandvik Coromant · формулы обработки",
                "https://www.sandvik.coromant.com/en-gb/knowledge/machining-formulas-definitions");
    }

    private void selectQuick(Quick current) {
        hideKeyboard();
        ScrollView area = new ScrollView(getContext());
        LinearLayout options = column();
        options.setPadding(dp(12), dp(7), dp(12), dp(12));
        area.addView(options);
        for (Quick.Group group : Quick.Group.values()) {
            LinearLayout category = cardInto(options, group.label);
            for (Quick operation : Quick.values()) {
                if (operation.group != group) continue;
                TextView option = button(operation.title, () -> {
                    dialog.dismiss();
                    if (operation != current) change("quickMode", operation.ordinal());
                });
                option.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                option.setMinHeight(dp(48));
                option.setSelected(operation == current);
                if (operation == current) option.setBackground(ripple(selectedFill, 10));
                category.addView(option, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
                favoriteMenu(option, "quick:" + operation.name());
            }
        }
        dialog = new AlertDialog.Builder(themed()).setTitle("Быстрые расчёты")
                .setView(area).setNegativeButton("Закрыть", null).create();
        dialog.show();
    }

    private void favoriteMenu(View view, String id) {
        favorites.attach(view, id, null);
    }

    static int favoriteTool(String id) {
        try {
            if (id.startsWith("tool:")) {
                int index = Integer.parseInt(id.substring(5));
                return index >= 0 && index <= 7 ? index : -1;
            }
        } catch (NumberFormatException invalid) { return -1; }
        if (id.startsWith("material:") || id.startsWith("group:")) return 5;
        if (id.startsWith("thread:")) return 1;
        if (id.startsWith("shape:")) return 3;
        if (id.startsWith("quick:")) return 6;
        if (id.startsWith("knurl:")) return 2;
        if (id.startsWith("tolerance:")) return 4;
        return -1;
    }

    private static final String[] SHAPES = {"Пруток", "Труба", "Прямоугольник"};

    static String favoriteLabel(String id) {
        int tool = favoriteTool(id);
        if (tool < 0 || tool >= NAMES.length) return null;
        if (id.startsWith("tool:")) return NAMES[tool];
        Bundle view = favoriteState(id);
        if (id.startsWith("material:")) {
            int material = view.getInt("materialPage", -1);
            return material < 0 ? null : WorkshopMaterials.ALL.get(material).name();
        }
        if (id.startsWith("group:")) {
            int group = view.getInt("materialGroup", -1);
            return group < 0 ? null : WorkshopMaterials.Group.values()[group].title;
        }
        if (id.startsWith("quick:")) {
            int index = view.getInt("quickMode", -1);
            return index < 0 ? null : Quick.values()[index].title;
        }
        if (id.startsWith("shape:")) {
            int index = view.getInt("massShape", -1);
            return index < 0 ? null : "Масса · " + SHAPES[index];
        }
        if (id.startsWith("knurl:")) return view.getInt("knurlMode") == 0 ? "Прямая накатка" : "Сетчатая накатка";
        if (id.startsWith("tolerance:")) return view.getInt("toleranceMode") == 0 ? "Поле допуска" : "Общие допуски";
        return view.getInt("threadMode") == 0 ? "Наружная резьба" : "Внутренняя резьба";
    }

    static Bundle favoriteState(String id) {
        Bundle target = new Bundle();
        String token = id.substring(id.indexOf(':') + 1);
        int tool = favoriteTool(id);
        if (id.startsWith("material:")) {
            for (int i = 0; i < WorkshopMaterials.ALL.size(); i++) {
                WorkshopMaterials.Material material = WorkshopMaterials.ALL.get(i);
                if (material.name().equals(token)) {
                    target.putInt("materialPage", i);
                    target.putInt("materialSection", 0);
                    target.putInt("materialGroup", material.group().ordinal());
                    target.putString("materialGroupQuery", "");
                    break;
                }
            }
        } else if (id.startsWith("group:")) {
            for (WorkshopMaterials.Group group : WorkshopMaterials.Group.values()) {
                if (group.name().equals(token)) {
                    target.putInt("materialGroup", group.ordinal());
                    target.putString("materialGroupQuery", "");
                    break;
                }
            }
        } else if (id.startsWith("quick:")) {
            for (Quick quick : Quick.values()) {
                if (quick.name().equals(token)) target.putInt("quickMode", quick.ordinal());
            }
        } else if (!id.startsWith("tool:") && tool >= 0) {
            int index;
            try { index = Integer.parseInt(token); }
            catch (NumberFormatException invalid) { return target; }
            if (index < 0 || index > (tool == 3 ? 2 : 1)) return target;
            switch (tool) {
                case 1 -> { target.putInt("threadMode", index); target.putInt("threadStage", 1); }
                case 2 -> target.putInt("knurlMode", index);
                case 3 -> target.putInt("massShape", index);
                case 4 -> target.putInt("toleranceMode", index);
                default -> { }
            }
        }
        return target;
    }

    private void change(String key, int value) {
        state.putInt(key, value);
        rebuild();
    }

    private void segments(String[] labels, int selected, IntConsumer change) {
        LinearLayout row = new LinearLayout(getContext());
        row.setPadding(dp(4), dp(4), dp(4), dp(4));
        row.setBackground(panel(surface, border, 16));
        LinearLayout.LayoutParams params = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.bottomMargin = dp(12);
        body.addView(row, params);
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            TextView segment = button(labels[i], () -> {
                if (index != selected) change.accept(index);
            });
            segment.setGravity(Gravity.CENTER);
            segment.setTextSize(13);
            segment.setPadding(dp(4), dp(4), dp(4), dp(4));
            segment.setMinHeight(dp(44));
            segment.setSelected(i == selected);
            segment.setBackground(ripple(i == selected ? selectedFill : Color.TRANSPARENT, 12));
            if (i == selected) segment.setTextColor(accent);
            row.addView(segment, new LayoutParams(0, WRAP_CONTENT, 1));
            if (tool == 2) favoriteMenu(segment, "knurl:" + i);
            if (tool == 4) favoriteMenu(segment, "tolerance:" + i);
        }
    }

    private LinearLayout card(String heading) { return cardInto(body, heading); }

    private LinearLayout cardInto(LinearLayout parent, String heading) {
        LinearLayout card = column();
        card.setPadding(dp(15), dp(13), dp(15), dp(13));
        card.setBackground(panel(surface, border, 17));
        LayoutParams params = new LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.bottomMargin = dp(12);
        parent.addView(card, params);
        if (heading != null) {
            TextView title = text(heading, 16, ink, 700);
            title.setPadding(0, 0, 0, dp(6));
            card.addView(title);
        }
        return card;
    }

    private void note(String description) {
        TextView note = text(description, 14, muted, 400);
        note.setPadding(dp(5), dp(3), dp(5), dp(10));
        body.addView(note);
    }

    private void item(LinearLayout parent, String name, String value) {
        TextView label = text(name, 13, muted, 550);
        label.setPadding(0, dp(9), 0, dp(3));
        parent.addView(label);
        TextView details = text(value, 15, ink, 440);
        details.setTextIsSelectable(true);
        parent.addView(details);
    }

    private void source(LinearLayout parent, String title, String url) {
        if (!settings.workshopSources()) return;
        TextView link = button(title + " ↗", () -> {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            try {
                getContext().startActivity(intent);
            } catch (android.content.ActivityNotFoundException unavailable) {
                android.widget.Toast.makeText(getContext(), "Приложение для открытия ссылок недоступно",
                        android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        link.setTextColor(accent);
        link.setTextSize(13);
        link.setGravity(Gravity.CENTER_VERTICAL);
        link.setMinHeight(dp(46));
        parent.addView(link, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    private void choose(LinearLayout parent, String label, String[] options, int selected, IntConsumer change) {
        TextView caption = text(label, 13, muted, 550);
        caption.setPadding(0, dp(8), 0, dp(4));
        parent.addView(caption);
        TextView picker = button(options[selected] + "  ▾", () -> {
            hideKeyboard();
            dialog = new AlertDialog.Builder(themed())
                    .setTitle(label)
                    .setSingleChoiceItems(options, selected, (window, which) -> {
                        window.dismiss();
                        if (which != selected) change.accept(which);
                    })
                    .setNegativeButton("Закрыть", null)
                    .create();
            dialog.show();
            View list = dialog.getListView();
            if (list != null && options.length > 20) dialog.getListView().setSelection(Math.max(0, selected - 2));
        });
        picker.setContentDescription(label + ". " + options[selected]);
        picker.setGravity(Gravity.CENTER_VERTICAL);
        picker.setMinHeight(dp(48));
        picker.setBackground(ripple(canvasColor, 11));
        parent.addView(picker, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    private EditText field(LinearLayout parent, String key, String label, String defaultValue) {
        return field(parent, key, label, defaultValue, false);
    }

    private EditText field(LinearLayout parent, String key, String label, String defaultValue, boolean integer) {
        TextView caption = text(label, 13, muted, 550);
        caption.setPadding(0, dp(8), 0, dp(4));
        parent.addView(caption);
        EditText field = new EditText(getContext());
        field.setId(View.generateViewId());
        caption.setLabelFor(field.getId());
        field.setSingleLine();
        field.setInputType(InputType.TYPE_CLASS_NUMBER | (integer ? 0 : InputType.TYPE_NUMBER_FLAG_DECIMAL));
        // Allow either separator with hardware input and paste, independently of keyboard locale.
        field.setKeyListener(android.text.method.DigitsKeyListener.getInstance(integer ? "0123456789" : "0123456789,."));
        field.setRawInputType(InputType.TYPE_CLASS_NUMBER | (integer ? 0 : InputType.TYPE_NUMBER_FLAG_DECIMAL));
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(16)});
        styleInput(field);
        field.setText(state.getString(key, defaultValue));
        field.setHint("0");
        parent.addView(field, new LayoutParams(MATCH_PARENT, dp(48)));
        watch(field, () -> {
            state.putString(key, field.getText().toString());
            calculate.run();
        });
        return field;
    }

    private void styleInput(EditText field) {
        field.setBackground(panel(canvasColor, border, 11));
        field.setPadding(dp(12), dp(3), dp(12), dp(3));
        field.setTextColor(ink);
        field.setHintTextColor(muted);
        field.setTextSize(17);
        field.setTypeface(Design.weight(530));
    }

    private void watch(EditText edit, Runnable changed) {
        edit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { changed.run(); }
        });
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(getContext());
        view.setOrientation(VERTICAL);
        return view;
    }

    private Result result(String label) {
        LinearLayout area = card(null);
        area.setBackground(panel(selectedFill, border, 17));
        TextView heading = text(label, 14, ink, 650);
        area.addView(heading);
        TextView value = text("—", 29, accent, 650);
        value.setTextIsSelectable(true);
        value.setPadding(0, dp(4), 0, dp(4));
        area.addView(value);
        TextView details = text("", 14, muted, 480);
        details.setLineSpacing(dp(3), 1);
        details.setTextIsSelectable(true);
        area.addView(details);
        return new Result(value, details);
    }

    private record Result(TextView value, TextView details) {
        void show(String number, String explanation) {
            value.setText(number);
            details.setText(explanation);
        }
    }

    private TextView text(String value, int size, int color, int weight) {
        TextView text = new TextView(getContext());
        text.setText(value);
        text.setTextColor(color);
        text.setTextSize(size);
        text.setTypeface(Design.weight(weight));
        return text;
    }

    private TextView button(String label, Runnable action) {
        TextView button = text(label, 15, ink, 600);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(9), 0, dp(9), 0);
        button.setBackground(ripple(Color.TRANSPARENT, 11));
        button.setFocusable(true);
        button.setOnClickListener(v -> {
            MainActivity.tick(v);
            action.run();
        });
        return button;
    }

    private ImageButton icon(int asset, String label, Runnable action) {
        ImageButton button = new ImageButton(getContext());
        button.setImageResource(asset);
        button.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
        button.setColorFilter(ink);
        button.setContentDescription(label);
        button.setBackground(ripple(Color.TRANSPARENT, 11));
        button.setOnClickListener(v -> {
            MainActivity.tick(v);
            action.run();
        });
        return button;
    }

    private Context themed() {
        return new ContextThemeWrapper(getContext(), dark ? R.style.AppThemeDark : R.style.AppTheme);
    }

    private GradientDrawable panel(int fill, int line, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        if (line != Color.TRANSPARENT) drawable.setStroke(dp(1), line);
        return drawable;
    }

    private RippleDrawable ripple(int fill, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(dark ? 0x38FFB55F : 0x28B56523),
                panel(fill, Color.TRANSPARENT, radius), panel(Color.WHITE, Color.TRANSPARENT, radius));
    }

    private int dp(int amount) { return design.dp(amount); }

    private static boolean valid(double... values) {
        for (double value : values) {
            if (!Double.isFinite(value) || value <= 0) return false;
        }
        return true;
    }

    private static double positive(EditText field) {
        try {
            double value = Double.parseDouble(field.getText().toString().replace(',', '.'));
            return valid(value) ? value : Double.NaN;
        } catch (NumberFormatException invalid) {
            return Double.NaN;
        }
    }

    private String precise(double value) { return fmt(value, settings.workshopPrecision()); }

    private static String signed(double value) {
        if (value == 0) return "0";
        return (value > 0 ? "+" : "−") + fmt(Math.abs(value), 6);
    }

    private static String fmt(double value, int decimals) {
        if (!Double.isFinite(value)) return "—";
        NumberFormat formatter = NumberFormat.getNumberInstance(RUSSIAN);
        formatter.setMaximumFractionDigits(decimals);
        if (value != 0 && Math.abs(value) < .5 * Math.pow(10, -decimals)) {
            return String.format(RUSSIAN, "%.3g", value);
        }
        return formatter.format(value);
    }
}
