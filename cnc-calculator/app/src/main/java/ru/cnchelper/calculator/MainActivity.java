package ru.cnchelper.calculator;

import static ru.cnchelper.calculator.Design.*;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Display;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import org.json.JSONArray;
import org.json.JSONException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;

public final class MainActivity extends Activity {
    private static final int MAX_HISTORY = 120;
    private static final ArgbEvaluator BACKDROP = new ArgbEvaluator();
    private static final DateTimeFormatter HISTORY_DATE =
            DateTimeFormatter.ofPattern("dd.MM.uuuu\nHH:mm", Locale.ROOT);
    private static final long MOTION_DURATION = 350;
    private static final String[][] NORMAL_KEYS = {
            {"C", "⌫", "%", "÷"}, {"7", "8", "9", "×"}, {"4", "5", "6", "−"},
            {"1", "2", "3", "+"}, {"( )", "0", ",", "="}
    };

    private final List<HistoryEntry> history = new ArrayList<>();
    private Design design;
    private AppSettings settings;
    private AlertDialog settingsDialog;
    private KeySound keySound;
    private SharedPreferences preferences;
    private FrameLayout root;
    private LinearLayout main;
    private FrameLayout deck;
    private LinearLayout keypad;
    private LinearLayout scientificPanel;
    private LinearLayout displayPanel;
    private FrameLayout historySlot;
    private LinearLayout historyPanel;
    private ScrollView historyScroll;
    private LinearLayout entries;
    private TextView clearHistory;
    private InputField display;
    private TextView caption;
    private TextView preview;
    private Design.Icon historyIcon;
    private Design.Icon scienceIcon;
    private Design.Key equalsKey;
    private Design.Key degreesKey;
    private Design.Key secondKey;
    private Design.Key[] variantKeys;
    private ConverterView converter;
    private WorkshopView workshop;
    private ValueAnimator scienceAnimation;
    private ValueAnimator historyAnimation;
    private ValueAnimator converterAnimation;
    private ValueAnimator workshopAnimation;
    private float scienceProgress;
    private float historyProgress;
    private float converterProgress;
    private float workshopProgress;
    private boolean scienceOpen;
    private boolean historyOpen;
    private boolean historyDirty;
    private boolean converterOpen;
    private boolean workshopOpen;
    private boolean degrees;
    private boolean second;
    private boolean solved;
    private boolean showError;
    private String expression = "";
    private String previous = "";

    private float downX;
    private float downY;
    private boolean tracking;
    private boolean consumedByDrag;
    private Panel draggedPanel;
    private float lastDragPosition;
    private float dragRange;
    private float workshopCommitDistance;
    private boolean dragAlsoHidesHistory;
    private boolean gestureStartedInHistory;
    private boolean gestureStartedInInput;
    private boolean catalogDragFromOpen;
    private float catalogDragProgress;
    private ValueAnimator catalogDragAnimation;
    private boolean gestureStartedNearVerticalEdge;
    private OnBackInvokedCallback backCallback;

    private enum Panel {
        HISTORY(1, true), SCIENCE(-1, false), CONVERTER(1, false), CATALOG(1, false), WORKSHOP(-1, true);

        final int openingDirection;
        final boolean horizontal;

        Panel(int openingDirection, boolean horizontal) {
            this.openingDirection = openingDirection;
            this.horizontal = horizontal;
        }

        float position(MotionEvent event) {
            return horizontal ? event.getRawX() : event.getRawY();
        }
    }

    private record HistoryEntry(String expression, String result, long timestamp) {}

    @Override
    public void onCreate(Bundle state) {
        settings = new AppSettings(this);
        if (settings.appearance() == AppSettings.Appearance.DARK) setTheme(R.style.AppThemeDark);
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        preferences = getSharedPreferences("calculator", MODE_PRIVATE);
        design = new Design(this, settings.appearance() == AppSettings.Appearance.DARK);
        keySound = new KeySound(this);
        workshopOpen = state == null && settings.startInWorkshop();
        readHistory();
        degrees = preferences.getBoolean("degrees", false);
        if (state != null) {
            expression = state.getString("expression", "");
            previous = state.getString("previous", "");
            solved = state.getBoolean("solved");
            scienceOpen = state.getBoolean("science");
            historyOpen = state.getBoolean("history");
            converterOpen = state.getBoolean("converter");
            workshopOpen = state.getBoolean("workshop");
            second = state.getBoolean("second");
        }

        root = new FrameLayout(this);
        root.setBackgroundColor(design.background);
        root.setFocusableInTouchMode(true);
        root.setClickable(true);
        root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        design.setHintHost(root);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                int ime = insets.getInsets(WindowInsets.Type.ime()).bottom;
                view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime));
            }
            return insets;
        });
        setContentView(root);
        buildCalculator();
        converter = new ConverterView(this, design, preferences, this::closeConverterFromButton);
        if (state != null) {
            converter.restore(state.getBundle("convertState"));
            if (!converterOpen) converter.resetNavigation();
        }
        root.addView(converter, new FrameLayout.LayoutParams(-1, -1));
        if (workshopOpen) {
            WorkshopView initial = workshop();
            if (state != null) initial.restore(state.getBundle("workshopState"));
        }
        root.requestApplyInsets();

        scienceProgress = scienceOpen ? 1 : 0;
        historyProgress = historyOpen ? 1 : 0;
        converterProgress = converterOpen ? 1 : 0;
        applyScience(scienceProgress);
        applyHistory(historyProgress);
        updateKeyAccessibility();
        applyConverter(converterProgress);
        if (workshopOpen) applyWorkshop(1);
        updateModeIcons();
        syncBackCallback();
        updateScienceKeys();
        updateDisplay();
        if (state != null) {
            int start = Math.min(display.length(), state.getInt("selectionStart", display.length()));
            int end = Math.min(display.length(), state.getInt("selectionEnd", start));
            display.setSelection(start, end);
        }
        root.requestFocus();
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            applyConverter(converterProgress);
            if (workshop != null) applyWorkshop(workshopProgress);
        });
        applySystemUi(getWindow(), darkSystemBars());
        if (state != null && state.getBoolean("settingsOpen")) root.post(this::showSettings);
    }

    AppSettings settings() {
        return settings;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && settings != null) applySystemUi(getWindow(), darkSystemBars());
    }

    @Override
    protected void onPause() {
        converter.dismissSearchKeyboard();
        if (workshop != null) workshop.dismissToolKeyboard();
        super.onPause();
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (Build.VERSION.SDK_INT >= 35) return;
        Display screen = getWindow().getDecorView().getDisplay();
        if (screen == null) return;
        Display.Mode current = screen.getMode();
        float fastest = current.getRefreshRate();
        for (Display.Mode mode : screen.getSupportedModes()) {
            if (mode.getPhysicalWidth() == current.getPhysicalWidth()
                    && mode.getPhysicalHeight() == current.getPhysicalHeight()) {
                fastest = Math.max(fastest, mode.getRefreshRate());
            }
        }
        if (fastest > current.getRefreshRate()) {
            WindowManager.LayoutParams attributes = getWindow().getAttributes();
            attributes.preferredRefreshRate = fastest;
            getWindow().setAttributes(attributes);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("expression", expression);
        out.putInt("selectionStart", display.selectionFirst());
        out.putInt("selectionEnd", display.selectionLast());
        out.putString("previous", previous);
        out.putBoolean("solved", solved);
        out.putBoolean("science", scienceOpen);
        out.putBoolean("history", historyOpen);
        out.putBoolean("converter", converterOpen);
        out.putBoolean("second", second);
        out.putBundle("convertState", converter.save());
        out.putBoolean("workshop", workshopOpen);
        out.putBoolean("settingsOpen", settingsDialog != null && settingsDialog.isShowing());
        if (workshopOpen && workshop != null) out.putBundle("workshopState", workshop.save());
    }

    private boolean landscape() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    private void buildCalculator() {
        main = design.column();
        main.setClipChildren(false);
        main.setBackgroundColor(design.background);
        root.addView(main, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(design.dp(12), 0, design.dp(12), 0);
        main.addView(toolbar, new LinearLayout.LayoutParams(-1, design.dp(landscape() ? 50 : 62)));

        historyIcon = design.new Icon(Symbol.HISTORY, "История вычислений");
        addIcon(toolbar, historyIcon, () -> setHistory(!historyOpen));

        toolbar.addView(new View(this), new LinearLayout.LayoutParams(0, -1, 1));
        addIcon(toolbar, design.new Icon(Symbol.RULER, "Конвертация единиц"), () -> setConverter(true));
        scienceIcon = design.new Icon(Symbol.SCIENTIFIC, "Инженерное меню");
        addIcon(toolbar, scienceIcon, () -> setScience(!scienceOpen));
        addIcon(toolbar, design.new Icon(Symbol.WORKSHOP, "Открыть мастерскую"), () -> setWorkshop(true));

        LinearLayout body = new LinearLayout(this);
        body.setClipChildren(false);
        body.setClipToPadding(false);
        body.setOrientation(landscape() ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        body.setPadding(design.dp(12), 0, design.dp(12), design.dp(10));
        main.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        displayPanel = design.column();
        displayPanel.setPadding(design.dp(12), 0, design.dp(12), 0);
        body.addView(displayPanel, landscape()
                ? new LinearLayout.LayoutParams(0, -1, 0.38f)
                : new LinearLayout.LayoutParams(-1, 0, 0.43f));
        displayPanel.addView(new Space(this), new LinearLayout.LayoutParams(-1, 0, 0.28f));
        caption = design.text("", 16, design.muted);
        caption.setGravity(Gravity.BOTTOM | Gravity.END);
        design.autosize(caption, 10, 16);
        displayPanel.addView(caption, new LinearLayout.LayoutParams(-1, design.dp(24)));
        display = new InputField(this, 43.2f, design);
        display.setHint("0");
        display.filter(Expression::normalizeInput, (text, length) -> Expression.isInput(text));
        display.onEdit(input -> {
            if (!input.equals(expression) || solved) {
                expression = input;
                previous = "";
                solved = false;
                showError = false;
                updateDisplay();
            }
        });
        display.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        displayPanel.addView(display, new LinearLayout.LayoutParams(-1, design.dp(landscape() ? 62 : 76)));
        displayPanel.addView(new Space(this), new LinearLayout.LayoutParams(-1, 0, 0.36f));
        preview = design.text("", 25, design.previewInk);
        preview.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        design.autosize(preview, 12, 25);
        displayPanel.addView(preview, new LinearLayout.LayoutParams(-1, design.dp(34)));
        displayPanel.addView(new Space(this), new LinearLayout.LayoutParams(-1, 0, 0.36f));

        deck = new FrameLayout(this);
        deck.setClipChildren(false);
        body.addView(deck, landscape()
                ? new LinearLayout.LayoutParams(0, -1, 0.62f)
                : new LinearLayout.LayoutParams(-1, 0, 0.57f));
        keypad = design.column();
        keypad.setClipChildren(false);
        deck.addView(keypad, new FrameLayout.LayoutParams(-1, -1, Gravity.BOTTOM));
        for (String[] labels : NORMAL_KEYS) {
            LinearLayout row = row(keypad);
            for (String label : labels) {
                boolean operator = "÷×−+".contains(label);
                boolean equals = label.equals("=");
                int color = equals ? design.equals : operator ? design.soft : design.surface;
                int ink = equals ? Color.WHITE : label.equals("C") || label.equals("⌫") ? design.red : design.ink;
                int size = label.equals(",") ? 32 : label.equals("⌫") || operator || equals ? 35 : 37;
                Design.Key key = addKey(row, label, keyDescription(label), color, ink, size,
                        () -> onCalculatorKey(label));
                if (label.equals("=")) equalsKey = key;
            }
        }

        scientificPanel = design.column();
        scientificPanel.setClipChildren(false);
        deck.addView(scientificPanel, new FrameLayout.LayoutParams(-1, 0, Gravity.TOP));
        buildScienceKeys();
        buildHistory();
        deck.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) {
                applyScience(scienceProgress);
                applyHistory(historyProgress);
            }
        });
    }

    private void addIcon(LinearLayout toolbar, Design.Icon icon, Runnable action) {
        toolbar.addView(icon, new LinearLayout.LayoutParams(design.dp(49), -1));
        icon.setOnClickListener(v -> {
            tick(v);
            action.run();
        });
    }

    private LinearLayout row(LinearLayout parent) {
        LinearLayout layout = new LinearLayout(this);
        layout.setClipChildren(false);
        parent.addView(layout, new LinearLayout.LayoutParams(-1, 0, 1));
        return layout;
    }

    private Design.Key addKey(LinearLayout row, String label, String description, int color,
                              int ink, int size, Runnable action) {
        Design.Key key = design.new Key(label, description, color, ink, size);
        if (row.getParent() == scientificPanel) key.setCircularity(0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1);
        int vertical = design.dp(landscape() ? 2 : 5);
        params.setMargins(design.dp(5), vertical, design.dp(5), vertical);
        row.addView(key, params);
        key.setOnClickListener(v -> {
            tick(v);
            playEntrySound(v, label);
            action.run();
        });
        return key;
    }

    static String keyDescription(String key) {
        return switch (key) {
            case "C" -> "Очистить";
            case "⌫" -> "Удалить последний символ";
            case "( )" -> "Скобки";
            case "," -> "Десятичная запятая";
            case "÷" -> "Разделить";
            case "×" -> "Умножить";
            case "−" -> "Вычесть";
            case "+" -> "Прибавить";
            case "=" -> "Посчитать";
            case "%" -> "Процент";
            case "±" -> "Сменить знак";
            default -> key;
        };
    }

    private void buildScienceKeys() {
        LinearLayout row = row(scientificPanel);
        secondKey = addKey(row, "2nd", "Дополнительные функции", design.science, design.ink, 17, () -> {
            second = !second;
            updateScienceKeys();
        });
        degreesKey = addKey(row, "Rad", "Радианы или градусы", design.science, design.ink, 17, () -> {
            degrees = !degrees;
            preferences.edit().putBoolean("degrees", degrees).apply();
            updateScienceKeys();
            updateDisplay();
        });
        variantKeys = new Design.Key[7];
        variantKeys[0] = addKey(row, "√", "Квадратный корень", design.science, design.ink, 21,
                () -> applyFunction(second ? "cbrt" : "√"));
        addKey(row, "|x|", "Абсолютное значение", design.science, design.ink, 17, () -> applyFunction("abs"));
        row = row(scientificPanel);
        variantKeys[1] = addKey(row, "sin", "Синус", design.science, design.ink, 17, () -> applyFunction(second ? "asin" : "sin"));
        variantKeys[2] = addKey(row, "cos", "Косинус", design.science, design.ink, 17, () -> applyFunction(second ? "acos" : "cos"));
        variantKeys[3] = addKey(row, "tan", "Тангенс", design.science, design.ink, 17, () -> applyFunction(second ? "atan" : "tan"));
        addKey(row, "π", "Число Пи", design.science, design.ink, 20, () -> appendConstant("π"));
        row = row(scientificPanel);
        variantKeys[4] = addKey(row, "ln", "Натуральный логарифм", design.science, design.ink, 17,
                () -> applyFunction(second ? "exp" : "ln"));
        variantKeys[5] = addKey(row, "log", "Десятичный логарифм", design.science, design.ink, 17,
                () -> applyFunction(second ? "powten" : "log"));
        addKey(row, "1/x", "Обратная величина", design.science, design.ink, 17, () -> applyFunction("inv"));
        addKey(row, "e", "Число Эйлера", design.science, design.ink, 18, () -> appendConstant("e"));
        row = row(scientificPanel);
        variantKeys[6] = addKey(row, "eˣ", "Экспонента", design.science, design.ink, 19,
                () -> applyFunction(second ? "ln" : "exp"));
        addKey(row, "x²", "Возвести в квадрат", design.science, design.ink, 19, () -> applyOperand(Expression::square));
        addKey(row, "xʸ", "Возвести в степень", design.science, design.ink, 19, () -> insertOperator("^"));
        addKey(row, "±", "Сменить знак", design.science, design.ink, 21, () -> applyOperand(Expression::changeSign));
    }

    private void updateScienceKeys() {
        degreesKey.setText(degrees ? "Deg" : "Rad");
        degreesKey.setContentDescription(degrees ? "Градусы. Переключить на радианы" : "Радианы. Переключить на градусы");
        secondKey.setSelected(second);
        secondKey.colors(second ? design.scienceActive : design.science, second ? Color.WHITE : design.ink);
        String[] labels = second ? new String[]{"∛", "asin", "acos", "atan", "eˣ", "10ˣ", "ln"}
                : new String[]{"√", "sin", "cos", "tan", "ln", "log", "eˣ"};
        String[] descriptions = second ? new String[]{"Кубический корень", "Арксинус", "Арккосинус", "Арктангенс",
                "Экспонента", "Десять в степени x", "Натуральный логарифм"}
                : new String[]{"Квадратный корень", "Синус", "Косинус", "Тангенс", "Натуральный логарифм",
                "Десятичный логарифм", "Экспонента"};
        for (int i = 0; i < variantKeys.length; i++) {
            variantKeys[i].setText(labels[i]);
            variantKeys[i].setContentDescription(descriptions[i]);
        }
    }

    private record Edit(String before, String selected, String after) {
        boolean atEnd() {
            return selected.isEmpty() && after.isEmpty();
        }
    }

    private Edit selection(boolean restartResult) {
        int first = display.selectionFirst();
        int last = display.selectionLast();
        String visible = display.getText().toString();
        if (solved && first == visible.length()) {
            return new Edit(restartResult ? "" : expression, "", "");
        }
        return new Edit(visible.substring(0, first), visible.substring(first, last), visible.substring(last));
    }

    private void onCalculatorKey(String key) {
        switch (key) {
            case "C" -> change("", 0, false);
            case "⌫" -> {
                Edit edit = selection(false);
                String before = edit.selected().isEmpty() ? Expression.delete(edit.before()) : edit.before();
                replace(edit, before, false);
            }
            case "=" -> calculate();
            case "( )" -> {
                Edit edit = selection(true);
                replace(edit, Expression.bracket(edit.before()), true);
            }
            case "%" -> {
                Edit edit = selection(false);
                if (Expression.endsWithValue(edit.before()) && !edit.before().endsWith("%")) {
                    replace(edit, edit.before() + "%", true);
                }
            }
            case "+", "−", "×", "÷" -> insertOperator(key);
            default -> {
                Edit edit = selection(true);
                String before = edit.atEnd() ? Expression.appendNumber(edit.before(), key) : edit.before() + key;
                replace(edit, before, true);
            }
        }
    }

    private void insertOperator(String operator) {
        Edit edit = selection(false);
        String before = edit.atEnd() ? Expression.operator(edit.before(), operator) : edit.before() + operator;
        replace(edit, before, true);
    }

    private void applyFunction(String function) {
        applyOperand(value -> Expression.function(value, function));
    }

    private void applyOperand(UnaryOperator<String> operation) {
        Edit edit = selection(false);
        String before = edit.selected().isEmpty() ? operation.apply(edit.before())
                : edit.before() + operation.apply(edit.selected());
        replace(edit, before, true);
    }

    private void appendConstant(String constant) {
        Edit edit = selection(true);
        String before = edit.before();
        replace(edit, before + (Expression.endsWithValue(before) ? "×" : "") + constant, true);
    }

    private void replace(Edit edit, String before, boolean animate) {
        change(before + edit.after(), before.length(), animate);
    }

    private void change(String input, int caret, boolean animate) {
        if (!Expression.isInput(input)) return;
        expression = input;
        previous = "";
        solved = false;
        showError = false;
        display.showValue(expression, caret, animate);
        updateDisplay();
    }

    private void calculate() {
        if (solved || expression.isEmpty()) return;
        String complete = Expression.closeBrackets(expression);
        try {
            BigDecimal value = Calculator.evaluate(complete, degrees);
            previous = Expression.pretty(complete) + " =";
            saveCalculation(complete, Calculator.input(value));
            expression = Calculator.input(value);
            solved = true;
            showError = false;
        } catch (IllegalArgumentException | ArithmeticException error) {
            showError = true;
        }
        updateDisplay();
    }

    private void updateDisplay() {
        String visible = solved
                ? Calculator.display(new BigDecimal(expression.replace(',', '.').replace('−', '-')))
                : expression;
        display.showValue(visible);
        highlightOperators(display.getText());
        caption.setText(previous);
        preview.setText("");
        preview.setTextColor(showError ? design.red : design.previewInk);
        if (showError) {
            preview.setText("Проверьте выражение");
        } else if (!solved && expression.length() > 1 && Expression.endsWithValue(expression)) {
            try {
                String value = Calculator.display(Calculator.evaluate(Expression.closeBrackets(expression), degrees));
                if (!value.equals(expression)) preview.setText(value);
            } catch (IllegalArgumentException | ArithmeticException ignored) {
                // Выражение может быть ещё не завершено.
            }
        }
    }

    private void highlightOperators(Editable text) {
        for (ForegroundColorSpan span : text.getSpans(0, text.length(), ForegroundColorSpan.class)) {
            text.removeSpan(span);
        }
        if (solved) return;
        int color = scienceOpen ? design.blue : design.green;
        for (int i = 0; i < text.length(); i++) {
            char symbol = text.charAt(i);
            if ("×÷+−/%^".indexOf(symbol) < 0) continue;
            if ((symbol == '−' || symbol == '+') && (i == 0 || text.charAt(i - 1) == 'E')) continue;
            text.setSpan(new ForegroundColorSpan(color), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private void buildHistory() {
        historySlot = new FrameLayout(this);
        historySlot.setClipChildren(true);
        deck.addView(historySlot, new FrameLayout.LayoutParams(0, -1, Gravity.START));
        historyPanel = design.column();
        historyPanel.setPadding(design.dp(6), 0, design.dp(9), design.dp(4));
        historyPanel.setBackgroundColor(design.background);
        historyPanel.setClickable(true);
        historySlot.addView(historyPanel, new FrameLayout.LayoutParams(-1, -1));

        historyScroll = new ScrollView(this);
        historyScroll.setFillViewport(true);
        historyScroll.setVerticalScrollBarEnabled(false);
        historyPanel.addView(historyScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        entries = design.column();
        entries.setGravity(Gravity.BOTTOM);
        historyScroll.addView(entries, new ScrollView.LayoutParams(-1, -2));
        clearHistory = design.text("Очистить журнал", 14, design.ink);
        design.medium(clearHistory);
        clearHistory.setGravity(Gravity.CENTER);
        clearHistory.setBackground(design.ripple(design.soft, 28));
        clearHistory.setFocusable(true);
        LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(-1, design.dp(48));
        clearParams.topMargin = design.dp(7);
        historyPanel.addView(clearHistory, clearParams);
        clearHistory.setOnClickListener(v -> {
            tick(v);
            new android.app.AlertDialog.Builder(this)
                    .setMessage("Удалить все записи из истории?")
                    .setNegativeButton("Отмена", null)
                    .setPositiveButton("Удалить", (dialog, button) -> {
                        history.clear();
                        writeHistory();
                        renderHistory(true);
                    })
                    .show();
        });
        renderHistory(true);
    }

    private void readHistory() {
        try {
            JSONArray stored = new JSONArray(preferences.getString("history", "[]"));
            for (int i = 0; i < stored.length(); i++) {
                JSONArray tuple = stored.getJSONArray(i);
                history.add(new HistoryEntry(tuple.getString(0), tuple.getString(1), tuple.optLong(2)));
            }
        } catch (JSONException invalidHistory) {
            history.clear();
        }
    }

    private void writeHistory() {
        JSONArray stored = new JSONArray();
        for (HistoryEntry entry : history) {
            stored.put(new JSONArray().put(entry.expression()).put(entry.result()).put(entry.timestamp()));
        }
        preferences.edit().putString("history", stored.toString()).apply();
    }

    private void saveCalculation(String calculation, String result) {
        history.add(new HistoryEntry(calculation, result, System.currentTimeMillis()));
        if (history.size() > MAX_HISTORY) history.remove(0);
        writeHistory();
        historyDirty = true;
        if (historyOpen) renderHistory(true);
    }

    private void renderHistory(boolean scrollToNewest) {
        historyDirty = false;
        entries.removeAllViews();
        clearHistory.setVisibility(history.isEmpty() ? View.GONE : View.VISIBLE);
        if (history.isEmpty()) {
            TextView empty = design.text("В журнале пока нет вычислений", 15, design.muted);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(design.dp(14), design.dp(20), design.dp(14), design.dp(20));
            entries.addView(empty, new LinearLayout.LayoutParams(-1, -2, 1));
            return;
        }
        DateTimeFormatter date = HISTORY_DATE.withZone(ZoneId.systemDefault());
        for (HistoryEntry entry : history) {
            LinearLayout item = new LinearLayout(this);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(design.dp(10), design.dp(9), design.dp(10), design.dp(10));
            item.setBackground(design.ripple(design.surface, 14));
            item.setFocusable(true);

            String timestamp = entry.timestamp() > 0 ? date.format(Instant.ofEpochMilli(entry.timestamp())) : "Без даты";
            TextView time = design.text(timestamp, 12, design.muted);
            time.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            time.setLineSpacing(design.dp(3), 1);
            time.setPadding(0, 0, design.dp(8), 0);
            LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(-2, -2);
            item.addView(time, timeParams);

            LinearLayout calculation = design.column();
            item.addView(calculation, new LinearLayout.LayoutParams(0, -2, 1));
            TextView formula = design.text(Expression.pretty(entry.expression()), 16, design.muted);
            formula.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            design.autosize(formula, 11, 16);
            calculation.addView(formula, new LinearLayout.LayoutParams(-1, design.dp(22)));
            String value = Calculator.display(new BigDecimal(entry.result().replace(',', '.').replace('−', '-')));
            TextView answer = design.text("= " + value, 25, design.green);
            answer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            design.autosize(answer, 11, 25);
            calculation.addView(answer, new LinearLayout.LayoutParams(-1, design.dp(32)));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.bottomMargin = design.dp(5);
            entries.addView(item, params);
            item.setOnClickListener(v -> {
                tick(v);
                expression = entry.result();
                previous = Expression.pretty(entry.expression()) + " =";
                solved = true;
                showError = false;
                updateDisplay();
            });
        }
        if (scrollToNewest) historyScroll.post(() -> historyScroll.scrollTo(0, entries.getHeight()));
    }

    private void updateModeIcons() {
        boolean historyVisible = historyProgress >= 0.5f;
        boolean scienceVisible = scienceProgress >= 0.5f;
        if (historyIcon.isSelected() != historyVisible) {
            historyIcon.update(historyVisible ? Symbol.CALCULATOR : Symbol.HISTORY,
                    historyVisible ? "Закрыть историю" : "История вычислений", historyVisible);
        }
        if (scienceIcon.isSelected() != scienceVisible) {
            scienceIcon.update(scienceVisible ? Symbol.ARITHMETIC : Symbol.SCIENTIFIC,
                    scienceVisible ? "Закрыть инженерное меню" : "Инженерное меню", scienceVisible);
        }
        equalsKey.colors(scienceVisible ? design.scienceActive : design.equals, Color.WHITE);
    }

    private void setScience(boolean open) {
        if (scienceOpen != open) {
            scienceOpen = open;
            syncBackCallback();
            updateDisplay();
        }
        if (scienceAnimation != null) scienceAnimation.cancel();
        scienceAnimation = animateProgress(scienceProgress, open, this::applyScience);
    }

    private void applyScience(float progress) {
        boolean modeChanged = (scienceProgress >= 0.5f) != (progress >= 0.5f);
        scienceProgress = progress;
        if (modeChanged) updateModeIcons();
        int totalHeight = deck.getHeight();
        int scienceHeight = Math.round(totalHeight * 0.44f * progress);
        resizeHeight(scientificPanel, scienceHeight);
        resizeHeight(keypad, totalHeight > 0 ? totalHeight - scienceHeight : -1);
        for (int rowIndex = 0; rowIndex < keypad.getChildCount(); rowIndex++) {
            LinearLayout row = (LinearLayout) keypad.getChildAt(rowIndex);
            for (int column = 0; column < row.getChildCount(); column++) {
                ((Design.Key) row.getChildAt(column)).setCircularity(1 - progress);
            }
        }
        scientificPanel.setVisibility(progress > 0 ? View.VISIBLE : View.INVISIBLE);
        scientificPanel.setAlpha(Math.min(1, progress * 1.6f));
        scientificPanel.setTranslationY(-design.dp(10) * (1 - progress));
        blur(scientificPanel, Math.sin(Math.PI * progress) * 6);
    }

    private void resizeHeight(View view, int height) {
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) view.getLayoutParams();
        if (params.height != height) {
            params.height = height;
            view.setLayoutParams(params);
        }
    }

    private void setHistory(boolean open) {
        if (historyOpen != open) {
            historyOpen = open;
            if (open && historyDirty) renderHistory(true);
            syncBackCallback();
        }
        if (historyAnimation != null) historyAnimation.cancel();
        historyAnimation = animateProgress(historyProgress, open, this::applyHistory);
    }

    private void applyHistory(float progress) {
        boolean coverageChanged = (historyProgress >= 0.5f) != (progress >= 0.5f);
        historyProgress = progress;
        if (coverageChanged) updateModeIcons();
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) historySlot.getLayoutParams();
        int width = deck.getWidth() * 3 / 4;
        if (params.width != width) {
            params.width = width;
            historySlot.setLayoutParams(params);
        }
        historySlot.setVisibility(progress > 0 ? View.VISIBLE : View.INVISIBLE);
        historyPanel.setTranslationX(-width * (1 - progress));
        blur(historyPanel, Math.sin(Math.PI * progress) * 7);
        if (coverageChanged) updateKeyAccessibility();
    }

    private void updateKeyAccessibility() {
        for (LinearLayout panel : new LinearLayout[]{keypad, scientificPanel}) {
            for (int index = 0; index < panel.getChildCount(); index++) {
                LinearLayout row = (LinearLayout) panel.getChildAt(index);
                for (int column = 0; column < 3; column++) {
                    row.getChildAt(column).setImportantForAccessibility(historyProgress >= 0.5f
                            ? View.IMPORTANT_FOR_ACCESSIBILITY_NO : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                }
            }
        }
    }

    private void closeConverterFromButton() {
        setConverter(false);
    }

    private void setConverter(boolean open) {
        if (converterOpen != open) {
            converterOpen = open;
            syncBackCallback();
        }
        if (converterAnimation != null) converterAnimation.cancel();
        converterAnimation = animateProgress(converterProgress, open, this::applyConverter);
        if (!open && converterProgress == 0) converter.resetNavigation();
    }

    private void applyConverter(float progress) {
        if (converterProgress > 0 && progress == 0 && !converterOpen && draggedPanel != Panel.CONVERTER) {
            converter.resetNavigation();
        }
        converterProgress = progress;
        converter.setVisibility(progress > 0 ? View.VISIBLE : View.INVISIBLE);
        converter.setAlpha(Math.min(1, progress * 1.62f));
        converter.setTranslationY(-Math.min(design.dp(110), root.getHeight() * 0.2f) * (1 - progress));
        updateCalculatorVisibility();
        main.setAlpha(1 - 0.28f * progress);
        blur(main, Math.sin(Math.PI * progress) * 12);
        blur(converter, converter.isCatalogVisible() ? 0 : Math.sin(Math.PI * progress) * 10);
    }

    private WorkshopView workshop() {
        if (workshop == null) {
            workshop = new WorkshopView(this, design, workshopDark(), this::showSettings);
            workshop.setVisibility(View.INVISIBLE);
            root.addView(workshop, new FrameLayout.LayoutParams(-1, -1));
        }
        return workshop;
    }

    private void setWorkshop(boolean open) {
        if (open) {
            workshop();
            display.clearFocus();
        } else if (workshop == null) {
            return;
        }
        if (!open && workshopOpen && workshopProgress == 0) {
            workshop.resetNavigation();
            root.requestFocus();
        }
        workshopOpen = open;
        syncBackCallback();
        if (workshopAnimation != null) workshopAnimation.cancel();
        if (workshop.animationsEnabled() && workshopProgress != (open ? 1 : 0)) {
            workshopAnimation = animateProgress(workshopProgress, open, this::applyWorkshop);
        } else {
            workshopAnimation = null;
            applyWorkshop(open ? 1 : 0);
        }
    }

    private void applyWorkshop(float progress) {
        int previousBackdrop = workshopBackdrop(workshopProgress);
        boolean closed = progress == 0 && !workshopOpen && draggedPanel != Panel.WORKSHOP;
        if (closed && workshopProgress > 0) {
            workshop.resetNavigation();
            root.requestFocus();
        }
        workshopProgress = progress;
        workshop.setVisibility(progress > 0 ? View.VISIBLE : View.INVISIBLE);
        // Keep the calculator under the moving panel. The system-bar area fades independently.
        workshop.setTranslationX(workshopTravel() * (1 - progress));
        blur(workshop, workshopBlurRadius(progress));
        workshop.setImportantForAccessibility(progress < .5f ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        updateCalculatorVisibility();
        int backdrop = workshopBackdrop(progress);
        if (previousBackdrop != backdrop) {
            root.setBackgroundColor(backdrop);
            boolean darkBars = darkBackdrop(backdrop);
            if (darkBars != darkBackdrop(previousBackdrop)) applySystemUi(getWindow(), darkBars);
        }
    }

    static double workshopBlurRadius(float progress) {
        if (progress <= 0 || progress >= 1) return 0;
        double remaining = 1 - progress;
        return 22 * remaining * remaining;
    }

    private int workshopTravel() {
        return Math.max(1, root.getWidth() - root.getPaddingLeft() - root.getPaddingRight());
    }

    private void updateCalculatorVisibility() {
        main.setVisibility(converterProgress == 1 || workshopProgress == 1 ? View.INVISIBLE : View.VISIBLE);
        main.setImportantForAccessibility(Math.max(converterProgress, workshopProgress) > .5f
                ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    private boolean workshopDark() {
        return settings.appearance() != AppSettings.Appearance.LIGHT;
    }

    private boolean currentScreenDark() {
        return workshopProgress >= .5f ? workshopDark() : design != null && design.dark;
    }

    private int workshopBackdrop(float progress) {
        int end = WorkshopView.backgroundColor(workshopDark());
        return design.background == end ? end : (int) BACKDROP.evaluate(progress, design.background, end);
    }

    private static boolean darkBackdrop(int color) {
        return Color.luminance(color) < .26f;
    }

    private boolean darkSystemBars() {
        return darkBackdrop(workshopBackdrop(workshopProgress));
    }

    private void showSettings() {
        if (isFinishing() || settingsDialog != null) return;
        boolean dark = currentScreenDark();
        AlertDialog dialog = SettingsDialog.create(this, design, settings, dark, this::recreate, () -> {
            applySystemUi(getWindow(), dark);
            if (settingsDialog != null && settingsDialog.getWindow() != null) {
                applySystemUi(settingsDialog.getWindow(), dark);
            }
        }, this::playKeySound);
        settingsDialog = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (settingsDialog == dialog) settingsDialog = null;
            if (workshop != null) workshop.refreshToolSettings();
            applySystemUi(getWindow(), darkSystemBars());
        });
        dialog.setOnShowListener(ignored -> {
            if (dialog.getWindow() != null) applySystemUi(dialog.getWindow(), dark);
        });
        dialog.show();
    }

    private void applySystemUi(Window window, boolean dark) {
        boolean fullscreen = settings.fullscreen();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(dark ? 0 : mask, mask);
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                if (fullscreen) controller.hide(WindowInsets.Type.systemBars());
                else controller.show(WindowInsets.Type.systemBars());
                return;
            }
        }
        int flags = dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        if (fullscreen) flags |= View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
        window.getDecorView().setSystemUiVisibility(flags);
    }

    private interface Progress {
        void apply(float progress);
    }

    private ValueAnimator animateProgress(float start, boolean open, Progress target) {
        float end = open ? 1 : 0;
        if (start == end) return null;
        if (!AppSettings.animate(this)) {
            target.apply(end);
            return null;
        }
        ValueAnimator animator = ValueAnimator.ofFloat(start, end);
        animator.setDuration(Math.max(100, Math.round(MOTION_DURATION * Math.abs(end - start))));
        animator.setInterpolator(EASE);
        animator.addUpdateListener(value -> target.apply((float) value.getAnimatedValue()));
        animator.start();
        return animator;
    }

    static void blur(View view, double radius) {
        if (Build.VERSION.SDK_INT >= 31) {
            float pixels = radius >= 0.1 && AppSettings.animate(view.getContext())
                    ? (float) (radius * view.getResources().getDisplayMetrics().density) : 0;
            view.setRenderEffect(pixels < 0.5f ? null :
                    RenderEffect.createBlurEffect(pixels, pixels, Shader.TileMode.CLAMP));
        }
    }

    static void playEntrySound(View source, String key) {
        switch (key) {
            case "C", "⌫", "=", "↑", "↓", "Rad", "2nd" -> { return; }
            default -> {
                if (source.getContext() instanceof MainActivity activity) activity.playKeySound();
            }
        }
    }

    private void playKeySound() {
        if (settings.keySound()) keySound.play(settings.keyVolume());
    }

    static void tick(View source) {
        if (AppSettings.forView(source.getContext()).haptics()) {
            source.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> beginTouch(event);
            case MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                boolean released = event.getActionMasked() == MotionEvent.ACTION_UP;
                if (tracking && draggedPanel == null) captureDrag(event);
                if (draggedPanel != null) {
                    moveDrag(event);
                    if (released) finishDrag(true);
                    return true;
                }
                if (released) tracking = false;
            }
            case MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                tracking = false;
                if (draggedPanel != null) finishDrag(false);
            }
            default -> { }
        }
        return consumedByDrag || super.dispatchTouchEvent(event);
    }

    private void beginTouch(MotionEvent event) {
        design.dismissHint();
        settleCatalogDrag();
        if (draggedPanel != null) finishDrag(false);
        downX = event.getRawX();
        downY = event.getRawY();
        consumedByDrag = false;
        int[] location = new int[2];
        root.getLocationOnScreen(location);
        float localY = downY - location[1];
        tracking = settings.gestures() && localY >= root.getPaddingTop()
                && localY < root.getHeight() - root.getPaddingBottom();
        gestureStartedNearVerticalEdge = localY < root.getPaddingTop() + design.dp(12)
                || localY > root.getHeight() - root.getPaddingBottom() - design.dp(4);
        gestureStartedInHistory = !converterOpen && historyOpen && contains(historyScroll, downX, downY)
                && (historyScroll.canScrollVertically(-1) || historyScroll.canScrollVertically(1));
        gestureStartedInInput = converterOpen ? converter.isEditingAt(downX, downY) : contains(display, downX, downY);
        if (converterOpen && converter.isCatalogVisible()
                && !converter.acceptsCatalogCloseSwipeAt(downX, downY)) tracking = false;
        if (workshopOpen && workshop.hasSheet()) tracking = false;
    }

    private void captureDrag(MotionEvent event) {
        // A hold in an input belongs to Android's text selection. Quick swipes can start there too.
        if (gestureStartedInInput && event.getEventTime() - event.getDownTime() >= ViewConfiguration.getLongPressTimeout()) {
            tracking = false;
            return;
        }
        float x = event.getRawX() - downX;
        float y = event.getRawY() - downY;
        float slop = Math.min(design.dp(10), ViewConfiguration.get(this).getScaledTouchSlop());
        Panel panel = identifyPanel(x, y, slop);
        if (panel == null || (panel != Panel.WORKSHOP && gestureStartedNearVerticalEdge)) return;

        MotionEvent cancel = MotionEvent.obtain(event);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();

        consumedByDrag = true;
        draggedPanel = panel;
        float axisOffset = panel.horizontal ? x : y;
        float origin = panel.horizontal ? downX : downY;
        lastDragPosition = origin + Math.copySign(slop, axisOffset);
        float preferredRange = switch (panel) {
            case HISTORY -> Math.max(design.dp(96), Math.min(design.dp(137), deck.getWidth() * 0.36f));
            case SCIENCE -> design.dp(108);
            case CONVERTER, CATALOG -> design.dp(112);
            case WORKSHOP -> workshopTravel();
        };
        int[] location = new int[2];
        root.getLocationOnScreen(location);
        int leadingEdge = panel.horizontal ? location[0] : location[1] + root.getPaddingTop();
        int trailingEdge = panel.horizontal ? location[0] + root.getWidth()
                : location[1] + root.getHeight() - root.getPaddingBottom();
        // A swipe from an outer key still has enough room to reach the next state.
        float room = axisOffset > 0 ? trailingEdge - origin : origin - leadingEdge;
        dragRange = panel == Panel.WORKSHOP ? preferredRange
                : Math.min(preferredRange, Math.max(design.dp(42), (room - slop) * 1.45f));
        if (panel == Panel.WORKSHOP) {
            workshopCommitDistance = Math.min(design.dp(29), Math.max(design.dp(4), (room - slop) / 2));
        }
        dragAlsoHidesHistory = panel == Panel.SCIENCE && !scienceOpen && historyOpen;
        switch (panel) {
            case HISTORY -> {
                if (historyAnimation != null) historyAnimation.cancel();
                if (!historyOpen && historyDirty) renderHistory(true);
            }
            case SCIENCE -> {
                if (scienceAnimation != null) scienceAnimation.cancel();
                if (dragAlsoHidesHistory && historyAnimation != null) historyAnimation.cancel();
            }
            case CONVERTER -> {
                if (converterAnimation != null) converterAnimation.cancel();
            }
            case CATALOG -> {
                if (catalogDragAnimation != null) catalogDragAnimation.cancel();
                catalogDragFromOpen = converter.isCatalogVisible();
                catalogDragProgress = catalogDragFromOpen ? 1 : 0;
                converter.prepareCatalogDrag(catalogDragFromOpen);
                converter.applyCatalogDrag(catalogDragProgress);
            }
            case WORKSHOP -> {
                if (workshopAnimation != null) workshopAnimation.cancel();
                workshop();
            }
        }
    }

    private Panel identifyPanel(float x, float y, float slop) {
        float absX = Math.abs(x);
        float absY = Math.abs(y);
        boolean horizontal = absX > slop && absX > absY * 1.25f;
        if (workshopOpen) return horizontal && x > 0 ? Panel.WORKSHOP : null;
        if (workshopProgress > 0) return null;
        if (!converterOpen && converterProgress == 0 && horizontal) {
            if (historyOpen) return x < 0 ? Panel.HISTORY : null;
            return x > 0 ? Panel.HISTORY : Panel.WORKSHOP;
        }
        if (absY <= slop || absY <= absX * 1.25f || gestureStartedInHistory) return null;
        if (converterOpen) {
            if (converter.isCatalogVisible()) return y < 0 ? Panel.CATALOG : null;
            if (y < 0) return Panel.CONVERTER;
            return converter.canSwipeOpenCatalog() ? Panel.CATALOG : null;
        }
        if (y < 0) return scienceOpen ? null : Panel.SCIENCE;
        return scienceOpen ? Panel.SCIENCE : Panel.CONVERTER;
    }

    private void moveDrag(MotionEvent event) {
        float position = draggedPanel.position(event);
        float delta = (position - lastDragPosition) * draggedPanel.openingDirection / dragRange;
        lastDragPosition = position;
        if (delta == 0) return;
        float progress = Math.max(0, Math.min(1, panelProgress(draggedPanel) + delta));
        switch (draggedPanel) {
            case HISTORY -> applyHistory(progress);
            case SCIENCE -> {
                if (dragAlsoHidesHistory) applyHistory(1 - progress);
                applyScience(progress);
            }
            case CONVERTER -> applyConverter(progress);
            case CATALOG -> { catalogDragProgress = progress; converter.applyCatalogDrag(progress); }
            case WORKSHOP -> applyWorkshop(progress);
        }
    }

    private float panelProgress(Panel panel) {
        return switch (panel) {
            case HISTORY -> historyProgress;
            case SCIENCE -> scienceProgress;
            case CONVERTER -> converterProgress;
            case CATALOG -> catalogDragProgress;
            case WORKSHOP -> workshopProgress;
        };
    }

    private void finishDrag(boolean released) {
        Panel panel = draggedPanel;
        draggedPanel = null;
        tracking = false;
        boolean wasOpen = switch (panel) {
            case HISTORY -> historyOpen;
            case SCIENCE -> scienceOpen;
            case CONVERTER -> converterOpen;
            case CATALOG -> catalogDragFromOpen;
            case WORKSHOP -> workshopOpen;
        };
        float progress = panelProgress(panel);
        boolean open = wasOpen;
        if (released) {
            if (panel == Panel.WORKSHOP) {
                float travel = (wasOpen ? 1 - progress : progress) * workshopTravel();
                open = travel >= workshopCommitDistance ? !wasOpen : wasOpen;
            } else {
                open = progress >= .5f;
            }
        }
        switch (panel) {
            case HISTORY -> setHistory(open);
            case SCIENCE -> {
                if (dragAlsoHidesHistory) setHistory(!open);
                setScience(open);
            }
            case CONVERTER -> setConverter(open);
            case CATALOG -> {
                boolean show = open;
                catalogDragAnimation = animateProgress(progress, show, fraction -> {
                    converter.applyCatalogDrag(fraction);
                    if (fraction == (show ? 1 : 0)) converter.finishCatalogDrag(show);
                });
                if (progress == (show ? 1 : 0)) converter.finishCatalogDrag(show);
            }
            case WORKSHOP -> setWorkshop(open);
        }
        dragAlsoHidesHistory = false;
        if (open != wasOpen && settings.haptics()) {
            root.performHapticFeedback(Build.VERSION.SDK_INT >= 30
                    ? HapticFeedbackConstants.GESTURE_END : HapticFeedbackConstants.KEYBOARD_TAP);
        }
    }

    static boolean contains(View view, float x, float y) {
        if (!view.isShown()) return false;
        int[] position = new int[2];
        view.getLocationOnScreen(position);
        return x >= position[0] && x < position[0] + view.getWidth()
                && y >= position[1] && y < position[1] + view.getHeight();
    }

    private void syncBackCallback() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (workshopOpen || converterOpen || historyOpen || scienceOpen) {
            if (backCallback == null) {
                backCallback = this::closeTopPanel;
                getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                        OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback);
            }
        } else if (backCallback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCallback);
            backCallback = null;
        }
    }

    private void settleCatalogDrag() {
        if (catalogDragAnimation != null && catalogDragAnimation.isStarted()) catalogDragAnimation.end();
    }

    private boolean closeTopPanel() {
        settleCatalogDrag();
        if (workshopOpen) {
            if (!workshop.navigateBack()) setWorkshop(false);
        } else if (converterOpen) {
            if (!converter.navigateBack()) setConverter(false);
        } else if (historyOpen) setHistory(false);
        else if (scienceOpen) setScience(false);
        else return false;
        return true;
    }

    @Override
    @SuppressLint("GestureBackNavigation") // Android 8–12L use the legacy callback.
    public void onBackPressed() {
        if (!closeTopPanel()) super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (Build.VERSION.SDK_INT >= 33 && backCallback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCallback);
        }
        if (scienceAnimation != null) scienceAnimation.cancel();
        if (historyAnimation != null) historyAnimation.cancel();
        if (converterAnimation != null) converterAnimation.cancel();
        if (workshopAnimation != null) workshopAnimation.cancel();
        if (settingsDialog != null) settingsDialog.dismiss();
        keySound.release();
        super.onDestroy();
    }
}
