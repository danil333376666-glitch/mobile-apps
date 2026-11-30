package ru.cnchelper.calculator;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

@SuppressLint("ViewConstructor")
final class ConverterCatalog extends LinearLayout {
    private static final String FAVORITES = "converterCatalogFavorites";
    private static final String DEFAULT_FAVORITES = "PERCENT,SHAPES,SOLIDS,LINEAR,MASS_EXT,CAPACITY,CURRENCY,TEMPERATURE_EXT,SPEED_EXT";
    private final Design design;
    private final SharedPreferences preferences;
    private final Consumer<CatalogEntry> choose;
    private final int ink;
    private final int accent;
    private final int muted;
    private final int plate;
    private final TextView title;
    private final View header;
    private final EditText search;
    private final ScrollView scroll;
    private final LinearLayout body;
    private final List<String> favorites = new ArrayList<>();
    private CatalogEntry active;
    private EditText[] fields;
    private CatalogTool.Answer lastAnswer;
    private int mode;
    private int homeScroll;
    private boolean changePage;
    private boolean reorder;

    ConverterCatalog(Context context, Design design, SharedPreferences preferences, Runnable back,
                     Consumer<CatalogEntry> choose) {
        super(context);
        this.design = design;
        this.preferences = preferences;
        this.choose = choose;
        ink = design.ink;
        muted = design.dark ? design.muted : 0xFF52615E;
        accent = design.dark ? 0xFF9DE3CE : 0xFF18594E;
        plate = design.dark ? design.surface : 0xFFEAF3F0;
        setOrientation(VERTICAL);
        setFocusableInTouchMode(true);
        setClickable(true);
        setBackgroundColor(design.dark ? design.background : 0xFFFAFCFB);
        for (String id : preferences.getString(FAVORITES, DEFAULT_FAVORITES).split(",")) {
            if (CatalogEntry.find(id) != null && !favorites.contains(id)) favorites.add(id);
        }

        LinearLayout bar = new LinearLayout(context);
        header = bar;
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(2), dp(16), dp(2));
        addView(bar, new LayoutParams(-1, -2));
        View arrow = iconButton(R.drawable.catalog_ic_arrow_left, "Назад", ink, back);
        bar.addView(arrow, new LayoutParams(dp(46), dp(52)));
        title = label("Каталог конвертеров", 23, ink, 720);
        title.setPadding(dp(6), 0, 0, 0);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        bar.addView(title, new LayoutParams(0, -2, 1));

        LinearLayout searchRow = new LinearLayout(context);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(dp(13), 0, dp(10), 0);
        searchRow.setBackground(design.background(plate, 17));
        LayoutParams searchParams = new LayoutParams(-1, dp(53));
        searchParams.setMargins(dp(19), dp(5), dp(19), dp(11));
        addView(searchRow, searchParams);
        ImageView glyph = picture(R.drawable.icon_50_search);
        glyph.setColorFilter(accent);
        searchRow.addView(glyph, new LayoutParams(dp(25), dp(25)));
        search = new EditText(context);
        search.setTextSize(17);
        search.setSingleLine(true);
        search.setTextColor(ink);
        search.setHintTextColor(muted);
        search.setHint("Поиск по каталогу");
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setBackgroundColor(Color.TRANSPARENT);
        search.setPadding(dp(10), 0, dp(4), 0);
        searchRow.addView(search, new LayoutParams(0, -1, 1));
        search.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) return false;
            stopEditing();
            return true;
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!changePage && active == null) { renderHome(); scroll.scrollTo(0, 0); }
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        FrameLayout viewport = new FrameLayout(context);
        addView(viewport, new LayoutParams(-1, 0, 1));
        scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        viewport.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        body = design.column();
        body.setPadding(dp(19), dp(4), dp(19), dp(16));
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));

        showRoot();
    }

    private void renderHome() {
        body.removeAllViews();
        String query = normalize(search.getText().toString());
        if (query.isEmpty()) renderFavorites();
        String group = "";
        int count = 0;
        for (CatalogEntry entry : CatalogEntry.ALL) {
            if (!matches(entry, query)) continue;
            if (!entry.group().equals(group)) {
                group = entry.group();
                TextView heading = label(group, 15, accent, 700);
                if (android.os.Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
                heading.setPadding(dp(3), dp(16), 0, dp(5));
                body.addView(heading);
            }
            body.addView(row(entry), new LayoutParams(-1, dp(60)));
            count++;
        }
        if (count == 0) body.addView(label("Ничего не найдено", 16, muted, 500));
    }

    private void renderFavorites() {
        LinearLayout card = card(body);
        card.setPadding(dp(12), dp(8), dp(12), dp(12));
        LinearLayout heading = new LinearLayout(getContext());
        heading.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(heading, new LayoutParams(-1, dp(48)));
        TextView name = label("Избранное", 20, accent, 740);
        heading.addView(name, new LayoutParams(0, -2, 1));
        TextView edit = label(reorder ? "Готово" : "Править", 14, accent, 660);
        edit.setGravity(Gravity.CENTER);
        edit.setPadding(dp(7), 0, dp(7), 0);
        edit.setBackground(design.ripple(Color.TRANSPARENT, 12));
        edit.setOnClickListener(v -> {
            if (reorder) { reorder = false; rerender(); } else editFavorites();
        });
        heading.addView(edit, new LayoutParams(-2, dp(44)));
        if (favorites.isEmpty()) {
            card.addView(label("Удерживайте пункт каталога, чтобы добавить его сюда.", 14, muted, 420));
            return;
        }
        int columns = getResources().getConfiguration().screenWidthDp >= 650 ? 6 : 3;
        for (int start = 0; start < favorites.size(); start += columns) {
            LinearLayout line = new LinearLayout(getContext());
            card.addView(line, new LayoutParams(-1, -2));
            for (int i = start; i < start + columns; i++) {
                CatalogEntry entry = i < favorites.size() ? CatalogEntry.find(favorites.get(i)) : null;
                View cell = entry == null ? new View(getContext()) : favoriteTile(entry);
                line.addView(cell, new LayoutParams(0, dp(105), 1));
            }
        }
        if (reorder) card.addView(label("Перетащите значок или коснитесь его для перестановки.", 13, muted, 440));
    }

    private View favoriteTile(CatalogEntry entry) {
        LinearLayout tile = design.column();
        tile.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(2), dp(7), dp(2), dp(4));
        tile.setBackground(design.ripple(Color.TRANSPARENT, 13));
        tile.addView(picture(entry.icon()), new LayoutParams(dp(57), dp(57)));
        TextView text = label(entry.title(), 13, ink, 660);
        text.setGravity(Gravity.CENTER);
        text.setMaxLines(2);
        tile.addView(text, new LayoutParams(-1, -2));
        tile.setContentDescription(entry.title() + ", " + entry.group());
        tile.setFocusable(true);
        tile.setOnClickListener(v -> { if (reorder) orderMenu(tile, entry); else open(entry); });
        tile.setOnLongClickListener(v -> {
            if (reorder) {
                return v.startDragAndDrop(ClipData.newPlainText("Пункт каталога", entry.id()),
                        new View.DragShadowBuilder(v), entry.id(), 0);
            }
            pinMenu(v, entry);
            return true;
        });
        tile.setOnDragListener((v, event) -> {
            if (!reorder || !(event.getLocalState() instanceof String id)) return false;
            if (event.getAction() == DragEvent.ACTION_DROP) {
                int target = favorites.indexOf(entry.id());
                if (!entry.id().equals(id) && target >= 0 && favorites.remove(id)) {
                    favorites.add(target, id);
                    persist();
                    post(this::rerender);
                }
            }
            return true;
        });
        return tile;
    }

    private void orderMenu(View anchor, CatalogEntry entry) {
        PopupMenu menu = new PopupMenu(getContext(), anchor);
        int index = favorites.indexOf(entry.id());
        if (index > 0) menu.getMenu().add(0, 1, 0, "Переместить раньше");
        if (index < favorites.size() - 1) menu.getMenu().add(0, 2, 1, "Переместить позже");
        menu.getMenu().add(0, 3, 2, "Убрать из избранного");
        menu.setOnMenuItemClickListener(item -> {
            favorites.remove(index);
            if (item.getItemId() != 3) favorites.add(index + (item.getItemId() == 1 ? -1 : 1), entry.id());
            persist();
            rerender();
            return true;
        });
        menu.show();
    }

    private void editFavorites() {
        List<CatalogEntry> entries = CatalogEntry.ALL;
        String[] labels = new String[entries.size()];
        boolean[] enabled = new boolean[entries.size()];
        List<String> draft = new ArrayList<>(favorites);
        for (int i = 0; i < entries.size(); i++) {
            labels[i] = entries.get(i).title() + " · " + entries.get(i).group();
            enabled[i] = draft.contains(entries.get(i).id());
        }
        new AlertDialog.Builder(getContext()).setTitle("Избранное")
                .setMultiChoiceItems(labels, enabled, (d, index, checked) -> {
                    String id = entries.get(index).id();
                    if (checked) draft.add(id); else draft.remove(id);
                }).setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, which) -> {
                    favorites.clear();
                    favorites.addAll(draft);
                    reorder = true;
                    persist();
                    rerender();
                }).show();
    }

    private View row(CatalogEntry entry) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(7), 0, dp(5), 0);
        row.setBackground(design.ripple(Color.TRANSPARENT, 13));
        ImageView icon = picture(entry.icon());
        if (entry.group().startsWith("Дополнительные")) icon.setColorFilter(accent);
        row.addView(icon, new LayoutParams(dp(40), dp(40)));
        LinearLayout words = design.column();
        words.setPadding(dp(12), 0, dp(6), 0);
        words.setGravity(Gravity.CENTER_VERTICAL);
        words.addView(label(entry.title(), 16, ink, 670));
        if (!entry.group().startsWith("Дополнительные")) words.addView(label(entry.group(), 12, muted, 440));
        row.addView(words, new LayoutParams(0, -2, 1));
        TextView chevron = label(favorites.contains(entry.id()) ? "★  ›" : "›", 16, accent, 620);
        chevron.setPadding(dp(2), 0, dp(3), 0);
        row.addView(chevron);
        row.setContentDescription(entry.title() + ", " + entry.group());
        row.setFocusable(true);
        row.setOnClickListener(v -> open(entry));
        row.setOnLongClickListener(v -> { pinMenu(v, entry); return true; });
        return row;
    }

    private void pinMenu(View anchor, CatalogEntry entry) {
        boolean pinned = favorites.contains(entry.id());
        PopupMenu menu = new PopupMenu(getContext(), anchor);
        menu.getMenu().add(pinned ? "Убрать из избранного" : "Добавить в избранное");
        menu.setOnMenuItemClickListener(item -> {
            if (pinned) favorites.remove(entry.id()); else favorites.add(entry.id());
            persist();
            rerender();
            return true;
        });
        menu.show();
    }

    private void persist() { preferences.edit().putString(FAVORITES, String.join(",", favorites)).apply(); }

    private void rerender() {
        int y = scroll.getScrollY();
        renderHome();
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private void open(CatalogEntry entry) {
        MainActivity.tick(this);
        homeScroll = scroll.getScrollY();
        stopEditing();
        if (entry.units() != null) {
            choose.accept(entry);
        } else {
            active = entry;
            mode = 0;
            lastAnswer = null;
            renderTool(null);
            scroll.scrollTo(0, 0);
            animateIn(body, design, true);
        }
    }

    private void renderTool(String[] previous) {
        CatalogTool tool = active.tool();
        CatalogTool.Form form = tool.forms[mode];
        body.removeAllViews();
        title.setText(active.title());
        ((View) search.getParent()).setVisibility(GONE);
        LinearLayout input = card(body);
        TextView pick = label(form.label() + (tool.forms.length > 1 ? "   ▾" : ""), 17, accent, 680);
        pick.setPadding(0, dp(10), 0, dp(10));
        input.addView(pick);
        if (tool.forms.length > 1) {
            pick.setBackground(design.ripple(Color.TRANSPARENT, 12));
            pick.setOnClickListener(v -> {
                stopEditing();
                CharSequence[] options = Arrays.stream(tool.forms).map(CatalogTool.Form::label).toArray(CharSequence[]::new);
                new AlertDialog.Builder(getContext()).setTitle(active.title())
                        .setSingleChoiceItems(options, mode, (d, which) -> {
                            d.dismiss();
                            if (mode != which) {
                                mode = which;
                                lastAnswer = null;
                                renderTool(null);
                            }
                        }).setNegativeButton("Отмена", null).show();
            });
        }
        fields = new EditText[form.fields().length];
        for (int i = 0; i < fields.length; i++) {
            String prompt = form.fields()[i];
            TextView fieldLabel = label(prompt, 14, muted, 550);
            fieldLabel.setPadding(0, dp(9), 0, dp(4));
            input.addView(fieldLabel);
            EditText edit = new EditText(getContext());
            edit.setId(View.generateViewId());
            fieldLabel.setLabelFor(edit.getId());
            edit.setSingleLine(true);
            edit.setTextColor(ink);
            edit.setHintTextColor(muted);
            edit.setTextSize(17);
            edit.setPadding(dp(10), 0, dp(10), 0);
            edit.setBackground(design.background(design.dark ? design.background : 0xFFFAFCFB, 10));
            edit.setInputType(tool.textField(mode, i) ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    : InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            if (!tool.textField(mode, i)) {
                edit.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789+-−,."));
                edit.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            }
            edit.setHint(tool.hint(mode, i));
            edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(tool == CatalogTool.MEAN ? 2000 : 130)});
            if (previous != null && i < previous.length) edit.setText(previous[i]);
            input.addView(edit, new LayoutParams(-1, dp(47)));
            fields[i] = edit;
        }
        TextView calculate = label(tool == CatalogTool.RANDOM ? "Сгенерировать" : "Рассчитать", 16, Color.WHITE, 700);
        calculate.setGravity(Gravity.CENTER);
        calculate.setBackground(design.ripple(0xFF18594E, 13));
        LayoutParams action = new LayoutParams(-1, dp(48));
        action.topMargin = dp(14);
        input.addView(calculate, action);

        LinearLayout result = card(body);
        TextView answer = label("", 25, accent, 720);
        answer.setTextIsSelectable(true);
        TextView detail = label("", 14, muted, 470);
        detail.setTextIsSelectable(true);
        detail.setPadding(0, dp(4), 0, 0);
        result.addView(answer);
        result.addView(detail);
        result.setVisibility(lastAnswer == null ? GONE : VISIBLE);
        if (lastAnswer != null) {
            answer.setText(lastAnswer.value());
            detail.setText(lastAnswer.detail());
        }
        calculate.setOnClickListener(v -> {
            MainActivity.tick(v);
            stopEditing();
            result.setVisibility(VISIBLE);
            try {
                lastAnswer = tool.evaluate(mode, readFields(), LocalDate.now());
                answer.setText(lastAnswer.value());
                detail.setText(lastAnswer.detail());
            } catch (IllegalArgumentException | java.time.DateTimeException invalid) {
                lastAnswer = null;
                answer.setText("Проверьте данные");
                detail.setText(invalid.getMessage());
            }
            scroll.post(() -> scroll.smoothScrollTo(0, Math.max(0, result.getBottom() - scroll.getHeight() + dp(16))));
        });
        fields[fields.length - 1].setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        fields[fields.length - 1].setOnEditorActionListener((v, actionId, event) ->
                actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE && calculate.performClick());
    }

    private String[] readFields() {
        String[] values = new String[fields.length];
        for (int i = 0; i < fields.length; i++) values[i] = fields[i].getText().toString();
        return values;
    }

    void showRoot() {
        stopEditing();
        changePage = true;
        search.setText("");
        changePage = false;
        homeScroll = 0;
        goHome();
    }

    private void goHome() {
        active = null;
        fields = null;
        lastAnswer = null;
        title.setText("Каталог конвертеров");
        ((View) search.getParent()).setVisibility(VISIBLE);
        renderHome();
        scroll.post(() -> scroll.scrollTo(0, homeScroll));
    }

    boolean goBack() {
        if (active != null) {
            stopEditing();
            goHome();
            return true;
        }
        if (reorder) { reorder = false; rerender(); return true; }
        if (search.length() > 0) { showRoot(); return true; }
        return false;
    }

    boolean acceptsCloseSwipeAt(float x, float y) {
        return active == null && MainActivity.contains(header, x, y);
    }

    void stopEditing() {
        View focused = findFocus();
        if (focused instanceof EditText) {
            InputMethodManager manager = getContext().getSystemService(InputMethodManager.class);
            if (manager != null) manager.hideSoftInputFromWindow(focused.getWindowToken(), 0);
            focused.clearFocus();
            requestFocus();
        }
    }

    Bundle save() {
        Bundle bundle = new Bundle();
        bundle.putString("query", search.getText().toString());
        bundle.putInt("home", active == null && isShown() ? scroll.getScrollY() : homeScroll);
        if (active != null) {
            bundle.putString("tool", active.id());
            bundle.putInt("mode", mode);
            bundle.putStringArray("fields", readFields());
            if (lastAnswer != null) {
                bundle.putString("answer", lastAnswer.value());
                bundle.putString("detail", lastAnswer.detail());
            }
        }
        return bundle;
    }

    void restore(Bundle bundle) {
        changePage = true;
        search.setText(bundle.getString("query", ""));
        changePage = false;
        homeScroll = bundle.getInt("home");
        active = CatalogEntry.find(bundle.getString("tool", ""));
        if (active != null && active.tool() != null) {
            mode = Math.max(0, Math.min(active.tool().forms.length - 1, bundle.getInt("mode")));
            String answer = bundle.getString("answer");
            lastAnswer = answer == null ? null : new CatalogTool.Answer(answer, bundle.getString("detail", ""));
            renderTool(bundle.getStringArray("fields"));
        } else {
            goHome();
        }
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout panel = design.column();
        panel.setBackground(design.background(plate, 18));
        panel.setPadding(dp(14), dp(10), dp(14), dp(12));
        LayoutParams margins = new LayoutParams(-1, -2);
        margins.bottomMargin = dp(10);
        parent.addView(panel, margins);
        return panel;
    }

    private TextView label(String value, int size, int color, int weight) {
        TextView label = design.text(value, size, color);
        label.setTypeface(Design.weight(weight));
        return label;
    }

    private ImageView picture(int drawable) {
        ImageView image = new ImageView(getContext());
        image.setImageResource(drawable);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    private View iconButton(int drawable, String description, int color, Runnable onClick) {
        ImageView icon = picture(drawable);
        icon.setPadding(dp(11), dp(11), dp(11), dp(11));
        icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        icon.setColorFilter(color);
        icon.setBackground(design.ripple(Color.TRANSPARENT, 15));
        icon.setContentDescription(description);
        icon.setFocusable(true);
        icon.setOnClickListener(v -> { MainActivity.tick(v); onClick.run(); });
        return icon;
    }

    private int dp(int value) { return design.dp(value); }

    private static boolean matches(CatalogEntry entry, String query) {
        if (query.isEmpty() || normalize(entry.title() + " " + entry.group()).contains(query)) return true;
        if (entry.units() != null) {
            for (Units.Unit unit : entry.units().units) {
                if (normalize(unit.name()).contains(query) || normalize(unit.symbol()).contains(query)) return true;
            }
        }
        return false;
    }

    private static String normalize(String text) {
        return text.toLowerCase(Locale.ROOT).trim().replace('ё', 'е').replace('μ', 'u').replace('µ', 'u')
                .replace('²', '2').replace('³', '3');
    }
    static void animateIn(View view, Design design, boolean forward) {
        view.animate().cancel();
        view.setAlpha(1);
        view.setTranslationX(0);
        if (!AppSettings.animate(view.getContext())) return;
        view.setAlpha(.58f);
        view.setTranslationX(design.dp(forward ? 19 : -19));
        Design.preferSmoothMotion(view);
        // Keep the slide inside its viewport without sampling pixels beyond the list.
        view.animate().alpha(1).translationX(0).setDuration(290).setInterpolator(Design.EASE).start();
    }

    static int additionalIcon(Units.Category category) {
        return switch (category) {
            case ILLUMINANCE -> R.drawable.unit_illuminance;
            case LUMINANCE -> R.drawable.unit_luminance;
            case DENSITY -> R.drawable.unit_density;
            case DYNAMIC_VISCOSITY -> R.drawable.unit_dynamic_viscosity;
            case KINEMATIC_VISCOSITY -> R.drawable.unit_kinematic_viscosity;
            case AMOUNT_OF_SUBSTANCE -> R.drawable.unit_amount_of_substance;
            case HEAT_CAPACITY -> R.drawable.unit_heat_capacity;
            case THERMAL_CONDUCTIVITY -> R.drawable.unit_thermal_conductivity;
            case VOLTAGE -> R.drawable.unit_voltage;
            case CURRENT -> R.drawable.unit_current;
            case RESISTANCE -> R.drawable.unit_resistance;
            case CAPACITANCE -> R.drawable.unit_capacitance;
            case INDUCTANCE -> R.drawable.unit_inductance;
            case CHARGE -> R.drawable.unit_charge;
            case MAGNETIC_INDUCTION -> R.drawable.unit_magnetic_induction;
            case FREQUENCY -> R.drawable.unit_frequency;
            case ASTRONOMY -> R.drawable.unit_astronomy;
            default -> throw new IllegalArgumentException("No additional catalog icon for " + category);
        };
    }
}
