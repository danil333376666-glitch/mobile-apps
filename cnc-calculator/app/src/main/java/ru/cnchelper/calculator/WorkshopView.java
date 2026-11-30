package ru.cnchelper.calculator;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.Consumer;

@SuppressLint("ViewConstructor")
final class WorkshopView extends FrameLayout {
    private static final int DARK_BACKGROUND = 0xFF0B0C0E;
    private static final int WHITE = 0xFFF7F7F8;
    private static final int MUTED = 0xFFDBDDDF;
    private static final int AMBER = 0xFFFF9D24;
    private static final int BORDER = 0xFF535457;
    private static final String[] TAB_LABELS = {"Мастерская", "Справочник", "Избранное"};
    private static final int[] TAB_ICONS = {
            R.drawable.workshop_ic_home,
            R.drawable.workshop_ic_book, R.drawable.workshop_ic_star
    };
    private static final Tile[] TILES = {
            new Tile("Обороты G50", "Режимы, скорость, подача", R.drawable.workshop_photo_speed, R.drawable.workshop_tile_speed),
            new Tile("Резьба", "Геометрия метрической\nрезьбы", R.drawable.workshop_photo_threads, R.drawable.workshop_tile_threads),
            new Tile("Накатка", "Прямая и сетчатая\nПодбор диаметра", R.drawable.workshop_photo_knurl, R.drawable.workshop_tile_knurl),
            new Tile("Масса", "Расчёт веса\nзаготовок", R.drawable.workshop_photo_mass, R.drawable.workshop_tile_mass),
            new Tile("Допуски", "Посадки, поля,\nотклонения", R.drawable.workshop_photo_tolerance, R.drawable.workshop_tile_tolerance),
            new Tile("Материалы", "Марки, свойства\nи обработка", R.drawable.workshop_photo_material, R.drawable.workshop_tile_material),
            new Tile("Быстрые\nрасчёты", "Основные формулы\nдля токаря", R.drawable.workshop_photo_quick, R.drawable.workshop_tile_quick),
            new Tile("Haas ST10", "Справка, коды,\nнастройки, фишки", R.drawable.workshop_photo_haas, R.drawable.workshop_tile_haas)
    };

    private enum Sheet { NOTIFICATIONS, TILE }

    private record Tile(String title, String subtitle, int photo, int icon) {}

    private final Design design;
    private final boolean dark;
    private final int backgroundColor;
    private final int panelInk;
    private final int panelMuted;
    private final int panelAccent;
    private final int panelBorder;
    private final int actionFill;
    private final View settingsButton;
    private final Bundle[] toolInputs = new Bundle[7];
    private WorkshopToolsView toolView;
    private int activeTool = -1;
    private final int layoutWidth;
    private final boolean landscape;
    private final FrameLayout contentFrame;
    private final LinearLayout column;
    private final TextView title;
    private final TextView subtitle;
    private final ScrollView scroll;
    private final LinearLayout grid;
    private final LinearLayout placeholder;
    private final LinearLayout savedRows;
    private final WorkshopFavorites favorites;
    private final ImageView placeholderIcon;
    private final TextView placeholderText;
    private final LinearLayout tabs;
    private final View indicator;
    private final ImageView[] tabIcons = new ImageView[TAB_LABELS.length];
    private final TextView[] tabLabels = new TextView[TAB_LABELS.length];
    private final FrameLayout overlay;
    private int selectedTab;
    private Sheet currentSheet;
    private int currentTile = -1;
    private View sheetTrigger;

    WorkshopView(Context context, Design design, boolean dark, Runnable openSettings) {
        super(context);
        this.design = design;
        this.dark = dark;
        backgroundColor = backgroundColor(dark);
        panelInk = dark ? WHITE : 0xFF242629;
        panelMuted = dark ? MUTED : 0xFF54565B;
        panelAccent = dark ? AMBER : 0xFF924900;
        panelBorder = dark ? BORDER : 0xFFC8C9CD;
        actionFill = dark ? 0xFF27292C : 0xFFF0F0F2;
        favorites = new WorkshopFavorites(context);
        Configuration config = getResources().getConfiguration();
        layoutWidth = Math.min(config.screenWidthDp, 520);
        landscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE;
        setBackgroundColor(backgroundColor);
        setFocusableInTouchMode(true);
        setClickable(true);
        Design.preferSmoothMotion(this);

        contentFrame = new FrameLayout(context);
        addView(contentFrame, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        column = design.column();
        contentFrame.addView(column, new LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL));

        FrameLayout hero = new FrameLayout(context);
        int heroHeight = landscape ? 102 : Math.max(108, Math.round(layoutWidth * .33f));
        column.addView(hero, new LinearLayout.LayoutParams(MATCH_PARENT, dp(heroHeight)));
        hero.addView(photo(R.drawable.workshop_photo_hero), new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        View shade = new View(context);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                dark ? new int[]{0xA3060709, 0x26090A0D, 0xAD08090B}
                        : new int[]{0xFEFFFFFF, 0x70FFFFFF, 0x20FFFFFF}));
        hero.addView(shade, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        View accent = new View(context);
        accent.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.TRANSPARENT, AMBER, 0x44FF9D24, Color.TRANSPARENT}));
        hero.addView(accent, new LayoutParams(MATCH_PARENT, dp(1), Gravity.BOTTOM));

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.TOP);
        header.setPadding(dp(8), dp(10), dp(8), 0);
        hero.addView(header, new LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        LinearLayout heading = design.column();
        heading.setPadding(dp(6), 0, dp(4), 0);
        header.addView(heading, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        LinearLayout titleRow = new LinearLayout(context);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(titleRow, new LinearLayout.LayoutParams(MATCH_PARENT, dp(29)));
        ImageView mark = icon(R.drawable.workshop_ic_mark);
        LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(dp(25), dp(21));
        markParams.rightMargin = dp(5);
        titleRow.addView(mark, markParams);
        title = label("", layoutWidth < 360 ? 20 : 23, panelInk, true);
        design.autosize(title, 14, layoutWidth < 360 ? 20 : 23);
        title.setGravity(Gravity.CENTER_VERTICAL);
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        subtitle = label("Калькулятор · Расчёты · ЧПУ · Справочник", 11, panelMuted, false);
        subtitle.setMaxLines(2);
        subtitle.setShadowLayer(dp(3), 0, dp(1), dark ? Color.BLACK : Color.WHITE);
        heading.addView(subtitle);
        headerAction(header, R.drawable.workshop_ic_bell, "Уведомления", true,
                view -> openSheet(Sheet.NOTIFICATIONS, -1, view, true));
        settingsButton = headerAction(header, R.drawable.workshop_ic_settings, "Настройки", false,
                view -> openSettings.run());

        FrameLayout section = new FrameLayout(context);
        column.addView(section, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(false);
        scroll.setPadding(dp(6), dp(7), dp(6), dp(10));
        section.addView(scroll, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        grid = design.column();
        scroll.addView(grid, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        for (int first = 0; first < TILES.length; first += 2) {
            LinearLayout row = new LinearLayout(context);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            if (first > 0) rowParams.topMargin = dp(6);
            grid.addView(row, rowParams);
            for (int offset = 0; offset < 2; offset++) {
                LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1);
                if (offset != 0) cell.setMarginStart(dp(7));
                row.addView(makeTile(first + offset), cell);
            }
        }

        if (!landscape) {
            scroll.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
                if (b - t != oldB - oldT) sizeTiles(b - t);
            });
        }

        placeholder = design.column();
        placeholder.setPadding(dp(15), dp(19), dp(15), 0);
        section.addView(placeholder, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        placeholderIcon = icon(TAB_ICONS[0]);
        placeholderIcon.setColorFilter(panelAccent);
        placeholder.addView(placeholderIcon, new LinearLayout.LayoutParams(dp(31), dp(31)));
        placeholderText = label("", 14, panelMuted, false);
        placeholderText.setPadding(0, dp(10), 0, 0);
        placeholder.addView(placeholderText);
        ScrollView savedScroll = new ScrollView(context);
        placeholder.addView(savedScroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        savedRows = design.column();
        savedScroll.addView(savedRows, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        FrameLayout navigation = new FrameLayout(context);
        navigation.setBackground(outline(GradientDrawable.Orientation.TL_BR,
                dark ? new int[]{0xFF202225, 0xFF131517, 0xFF1A1C1F}
                        : new int[]{0xFFFFFFFF, 0xFFF0F0F2}, panelBorder, 12));
        navigation.setClipToOutline(true);
        LinearLayout.LayoutParams navParams = new LinearLayout.LayoutParams(MATCH_PARENT, dp(landscape ? 52 : 59));
        navParams.setMargins(dp(6), dp(6), dp(6), dp(8));
        column.addView(navigation, navParams);
        indicator = new View(context);
        indicator.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        indicator.setBackground(outline(GradientDrawable.Orientation.TOP_BOTTOM,
                dark ? new int[]{0xFF493018, 0xFF1C1B1A, 0xFF382718}
                        : new int[]{0xFFFFF5E7, 0xFFFFE6C5}, 0xFFC9782B, 11));
        navigation.addView(indicator, new LayoutParams(0, MATCH_PARENT));
        tabs = new LinearLayout(context);
        navigation.addView(tabs, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        for (int i = 0; i < TAB_LABELS.length; i++) addTab(i);
        tabs.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> positionIndicator(false));

        overlay = new FrameLayout(context);
        overlay.setBackgroundColor(0xA0000000);
        overlay.setVisibility(GONE);
        overlay.setOnClickListener(v -> closeSheet());
        overlay.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(overlay, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        selectTab(0, false);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        LayoutParams params = (LayoutParams) column.getLayoutParams();
        int desired = width > dp(520) ? dp(520) : MATCH_PARENT;
        if (params.width != desired) {
            params.width = desired;
            column.setLayoutParams(params);
        }
    }

    static int backgroundColor(boolean dark) {
        return dark ? DARK_BACKGROUND : 0xFFF8F8F8;
    }

    private View headerAction(LinearLayout header, int image, String text, boolean dot, Consumer<View> click) {
        FrameLayout cell = new FrameLayout(getContext());
        header.addView(cell, new LinearLayout.LayoutParams(dp(41), dp(43)));
        ImageButton button = action(image, text, dark ? 0xDD111315 : 0xECFFFFFF);
        cell.addView(button, new LayoutParams(dp(40), dp(40), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        button.setOnClickListener(v -> {
            MainActivity.tick(v);
            click.accept(v);
        });
        if (dot) {
            View badge = new View(getContext());
            badge.setBackground(design.background(AMBER, 5));
            LayoutParams params = new LayoutParams(dp(5), dp(5), Gravity.END | Gravity.TOP);
            params.setMargins(0, dp(8), dp(8), 0);
            cell.addView(badge, params);
        }
        return cell;
    }

    private int tileMinimum(int index) {
        return dp(Math.max(82, Math.round(layoutWidth * (index >= 6 ? .236f : .219f))));
    }

    private void sizeTiles(int viewportHeight) {
        int rowCount = grid.getChildCount();
        int available = viewportHeight - scroll.getPaddingTop() - scroll.getPaddingBottom()
                - dp(6) * (rowCount - 1);
        int stretch = Math.min(dp(160), available / rowCount);
        for (int i = 0; i < rowCount; i++) {
            LinearLayout row = (LinearLayout) grid.getChildAt(i);
            int height = Math.max(tileMinimum(i * 2), stretch);
            for (int j = 0; j < row.getChildCount(); j++) {
                View tile = row.getChildAt(j);
                if (tile.getMinimumHeight() != height) tile.setMinimumHeight(height);
            }
        }
    }

    private View makeTile(int index) {
        Tile tile = TILES[index];
        FrameLayout card = new FrameLayout(getContext()) {
            @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
        };
        card.setFocusable(true);
        card.setContentDescription(tile.title().replace('\n', ' ') + ". " + tile.subtitle().replace('\n', ' '));
        card.setMinimumHeight(tileMinimum(index));
        card.setBackground(outline(GradientDrawable.Orientation.TL_BR,
                dark ? new int[]{0xFF222427, 0xFF101113}
                        : new int[]{Color.WHITE, 0xFFF2F2F4}, panelBorder, 11));
        card.setClipToOutline(true);
        FrameLayout paint = new FrameLayout(getContext());
        LayoutParams inset = new LayoutParams(MATCH_PARENT, MATCH_PARENT);
        inset.setMargins(dp(1), dp(1), dp(1), dp(1));
        card.addView(paint, inset);
        paint.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        paint.addView(photo(tile.photo(), true), new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        if (dark) {
            View shade = new View(getContext());
            shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xEA090A0C, 0xB40B0C0E, 0x380B0C0E, 0x0908090A}));
            paint.addView(shade, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        }
        View edge = new View(getContext());
        edge.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xAFFFA236, 0x12FFA236, Color.TRANSPARENT}));
        paint.addView(edge, new LayoutParams(MATCH_PARENT, dp(1), Gravity.BOTTOM));

        LinearLayout text = design.column();
        text.setPadding(dp(10), dp(6), dp(16), dp(6));
        text.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        card.addView(text, new LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER_VERTICAL));
        int badgeSize = layoutWidth < 360 ? 25 : 29;
        text.addView(icon(tile.icon()), new LinearLayout.LayoutParams(dp(badgeSize), dp(badgeSize)));
        LinearLayout captions = text;
        if (!dark) {
            captions = design.column();
            captions.setBackground(design.background(0xD917191C, 7));
            captions.setPadding(dp(5), dp(1), dp(5), dp(3));
            LinearLayout.LayoutParams captionsParams = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            captionsParams.topMargin = dp(3);
            text.addView(captions, captionsParams);
        }
        TextView name = label(tile.title(), layoutWidth < 360 ? 14 : 16, WHITE, true);
        if (dark) name.setShadowLayer(dp(3), 0, dp(1), Color.BLACK);
        name.setPadding(0, dp(2), 0, dp(2));
        captions.addView(name);
        TextView desc = label(tile.subtitle(), layoutWidth < 360 ? 10 : 11, MUTED, false);
        if (dark) desc.setShadowLayer(dp(3), 0, dp(1), Color.BLACK);
        captions.addView(desc);

        ImageView arrow = icon(R.drawable.workshop_ic_arrow);
        if (!dark) arrow.setBackground(design.background(0xB917191C, 9));
        LayoutParams arrowParams = new LayoutParams(dp(15), dp(15), Gravity.BOTTOM | Gravity.END);
        arrowParams.setMargins(0, 0, dp(5), dp(6));
        card.addView(arrow, arrowParams);
        card.setForeground(new RippleDrawable(ColorStateList.valueOf(0x49FF9D24), null,
                design.background(Color.WHITE, 11)));
        card.setOnClickListener(v -> {
            MainActivity.tick(v);
            if (index < toolInputs.length) openTool(index, null, true);
            else openSheet(Sheet.TILE, index, v, true);
        });
        favorites.attach(card, "tool:" + index, null);
        setPressEffect(card);
        return card;
    }

    private void addTab(int index) {
        LinearLayout button = design.column();
        button.setGravity(Gravity.CENTER);
        button.setContentDescription(TAB_LABELS[index]);
        button.setFocusable(true);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24FF9D24), null,
                design.background(Color.WHITE, 10)));
        tabs.addView(button, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        tabIcons[index] = icon(TAB_ICONS[index]);
        button.addView(tabIcons[index], new LinearLayout.LayoutParams(dp(25), dp(25)));
        tabLabels[index] = label(TAB_LABELS[index], layoutWidth < 360 ? 10 : 12, panelInk, false);
        tabLabels[index].setGravity(Gravity.CENTER);
        tabLabels[index].setSingleLine(true);
        tabLabels[index].setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        textParams.topMargin = dp(4);
        button.addView(tabLabels[index], textParams);
        button.setOnClickListener(v -> {
            if (selectedTab == index) return;
            MainActivity.tick(v);
            selectTab(index, true);
        });
    }

    private void selectTab(int index, boolean animate) {
        selectedTab = index;
        title.setText(TAB_LABELS[index]);
        settingsButton.setVisibility(index == 0 ? VISIBLE : GONE);
        subtitle.setVisibility(index == 0 ? VISIBLE : GONE);
        scroll.setVisibility(index == 0 ? VISIBLE : GONE);
        placeholder.setVisibility(index == 0 ? GONE : VISIBLE);
        placeholderText.setVisibility(VISIBLE);
        if (index != 0) {
            placeholderIcon.setImageResource(TAB_ICONS[index]);
            if (index == 2) showFavorites();
            else {
                savedRows.removeAllViews();
                placeholderText.setText("Справочник материалов");
                savedRow("Материалы", null, () -> openTool(5, null, true));
            }
        }
        for (int i = 0; i < tabIcons.length; i++) {
            boolean selected = i == index;
            tabIcons[i].setColorFilter(selected ? panelAccent : panelInk);
            tabLabels[i].setTextColor(selected ? panelAccent : panelInk);
            tabLabels[i].setTypeface(Design.weight(selected ? 680 : 400));
            tabs.getChildAt(i).setSelected(selected);
        }
        positionIndicator(animate);
        if (animate) {
            enter(index == 0 ? scroll : placeholder, dp(6), 240);
            title.announceForAccessibility(TAB_LABELS[index]);
        }
    }

    private void positionIndicator(boolean animate) {
        View tab = tabs.getChildAt(selectedTab);
        if (tab.getWidth() <= 0) return;
        LayoutParams params = (LayoutParams) indicator.getLayoutParams();
        if (params.width != tab.getWidth() - dp(2)) {
            params.width = tab.getWidth() - dp(2);
            params.setMargins(dp(1), dp(1), 0, dp(1));
            indicator.setLayoutParams(params);
        }
        indicator.animate().cancel();
        if (animate && animationsEnabled()) {
            indicator.animate().translationX(tab.getLeft()).setInterpolator(Design.EASE).setDuration(300).start();
        } else {
            indicator.setTranslationX(tab.getLeft());
        }
    }

    private void showFavorites() {
        savedRows.removeAllViews();
        java.util.ArrayList<String> ids = new java.util.ArrayList<>(favorites.entries());
        java.util.Collections.sort(ids);
        int count = 0;
        for (String id : ids) {
            String label = WorkshopToolsView.favoriteLabel(id);
            int tool = WorkshopToolsView.favoriteTool(id);
            if (tool == 7) label = "Haas ST10";
            if (label == null || tool < 0) continue;
            final int selected = tool;
            savedRow(label, id, () -> {
                if (selected == 7) openSheet(Sheet.TILE, selected, null, true);
                else {
                    Bundle target = toolInputs[selected] == null ? new Bundle() : new Bundle(toolInputs[selected]);
                    target.putAll(WorkshopToolsView.favoriteState(id));
                    openTool(selected, target, true);
                }
            });
            count++;
        }
        placeholderText.setText(count == 0 ? "Удерживайте инструмент или материал, чтобы добавить его сюда." : "");
        placeholderText.setVisibility(count > 0 ? GONE : VISIBLE);
    }

    private void savedRow(String name, String id, Runnable open) {
        TextView row = label(name + "   ›", 16, panelInk, true);
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.setBackground(design.ripple(actionFill, 12));
        row.setFocusable(true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = dp(7);
        savedRows.addView(row, params);
        row.setOnClickListener(v -> { MainActivity.tick(v); open.run(); });
        if (id != null) favorites.attach(row, id, this::showFavorites);
    }

    private void openTool(int index, Bundle restored, boolean animate) {
        activeTool = index;
        if (!AppSettings.forView(getContext()).workshopKeepInput()) java.util.Arrays.fill(toolInputs, null);
        toolView = new WorkshopToolsView(getContext(), design, dark, index,
                restored == null ? toolInputs[index] : restored, this::closeTool);
        contentFrame.setVisibility(INVISIBLE);
        addView(toolView, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        toolView.requestFocus();
        if (animate) enter(toolView, dp(18), 225);
    }

    private void closeTool() {
        if (AppSettings.forView(getContext()).workshopKeepInput()) toolInputs[activeTool] = toolView.rememberedInputs();
        toolView.hideKeyboard();
        removeView(toolView);
        toolView = null;
        activeTool = -1;
        contentFrame.setVisibility(VISIBLE);
        if (selectedTab == 2) showFavorites();
        requestFocus();
    }

    private void openSheet(Sheet sheet, int index, View trigger, boolean animate) {
        currentSheet = sheet;
        currentTile = index;
        sheetTrigger = trigger;
        overlay.removeAllViews();
        overlay.setVisibility(VISIBLE);
        contentFrame.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        contentFrame.setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        if (trigger != null) trigger.clearFocus();

        LinearLayout body = design.column();
        body.setPadding(dp(15), dp(12), dp(15), dp(17));
        body.setBackground(outline(GradientDrawable.Orientation.TOP_BOTTOM,
                dark ? new int[]{0xFF202225, 0xFF17191B}
                        : new int[]{Color.WHITE, 0xFFF6F6F8}, panelBorder, 15));
        body.setClickable(true);
        LayoutParams width = new LayoutParams(getWidth() > dp(520) ? dp(520) : MATCH_PARENT,
                WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        overlay.addView(body, width);

        LinearLayout heading = new LinearLayout(getContext());
        heading.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(heading, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        String label = switch (sheet) {
            case NOTIFICATIONS -> "Уведомления";
            case TILE -> TILES[index].title().replace('\n', ' ');
        };
        TextView sheetTitle = label(label, 20, panelInk, true);
        heading.addView(sheetTitle, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        ImageButton dismiss = action(R.drawable.workshop_ic_close, "Закрыть", actionFill);
        heading.addView(dismiss, new LinearLayout.LayoutParams(dp(42), dp(42)));
        dismiss.setOnClickListener(v -> closeSheet());

        switch (sheet) {
            case NOTIFICATIONS -> addSheetText(body, "Новых уведомлений нет");
            case TILE -> {
                Tile tile = TILES[index];
                ImageView preview = photo(tile.photo());
                preview.setBackground(design.background(backgroundColor, 10));
                preview.setClipToOutline(true);
                LinearLayout.LayoutParams picture = new LinearLayout.LayoutParams(MATCH_PARENT,
                        dp(landscape ? 80 : Math.min(180, Math.round(layoutWidth * .42f))));
                picture.topMargin = dp(6);
                body.addView(preview, picture);
                addSheetText(body, tile.subtitle().replace('\n', ' '));
            }
        }
        dismiss.requestFocus();
        if (animate) enter(body, dp(38), 280);
    }

    private void addSheetText(LinearLayout body, String message) {
        TextView text = label(message, 14, panelMuted, false);
        text.setPadding(0, dp(9), 0, 0);
        body.addView(text);
    }

    private void closeSheet() {
        overlay.setVisibility(GONE);
        overlay.removeAllViews();
        contentFrame.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        contentFrame.setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);
        if (sheetTrigger != null) sheetTrigger.requestFocus();
        sheetTrigger = null;
        currentSheet = null;
        currentTile = -1;
    }

    void dismissToolKeyboard() {
        if (toolView != null) toolView.hideKeyboard();
    }

    void refreshToolSettings() {
        if (toolView != null) toolView.refreshSettings();
    }

    boolean hasSheet() {
        return currentSheet != null || toolView != null;
    }

    boolean navigateBack() {
        if (toolView != null) {
            if (!toolView.back()) closeTool();
            return true;
        }
        if (hasSheet()) {
            closeSheet();
            return true;
        }
        if (selectedTab != 0) {
            selectTab(0, true);
            return true;
        }
        return false;
    }

    void resetNavigation() {
        if (toolView != null) closeTool();
        if (currentSheet != null) closeSheet();
        selectTab(0, false);
        scroll.scrollTo(0, 0);
    }

    Bundle save() {
        Bundle state = new Bundle();
        state.putInt("tab", selectedTab);
        state.putInt("scroll", scroll.getScrollY());
        if (currentSheet != null) state.putString("sheetName", currentSheet.name());
        state.putInt("tile", currentTile);
        state.putInt("activeTool", activeTool);
        if (toolView != null) state.putBundle("toolState", toolView.snapshot());
        if (AppSettings.forView(getContext()).workshopKeepInput()) {
            for (int i = 0; i < toolInputs.length; i++) state.putBundle("input" + i, toolInputs[i]);
        }
        return state;
    }

    void restore(Bundle state) {
        if (state == null) return;
        int tab = state.getInt("tab");
        selectTab(Math.max(0, Math.min(tab, TAB_LABELS.length - 1)), false);
        int scrollY = state.getInt("scroll");
        if (scrollY > 0) scroll.post(() -> scroll.scrollTo(0, scrollY));
        if (AppSettings.forView(getContext()).workshopKeepInput()) {
            for (int i = 0; i < toolInputs.length; i++) toolInputs[i] = state.getBundle("input" + i);
        }
        int tool = state.getInt("activeTool", -1);
        if (tool >= 0 && tool < toolInputs.length) {
            openTool(tool, state.getBundle("toolState"), false);
            return;
        }
        String sheetName = state.getString("sheetName");
        int tile = state.getInt("tile", -1);
        for (Sheet sheet : Sheet.values()) {
            if (sheet.name().equals(sheetName) && (sheet != Sheet.TILE || (tile >= 0 && tile < TILES.length))) {
                if (sheet == Sheet.TILE && tile < toolInputs.length) openTool(tile, null, false);
                else openSheet(sheet, tile, null, false);
                break;
            }
        }
    }

    boolean animationsEnabled() {
        return AppSettings.animate(getContext());
    }

    private void enter(View view, float offset, int duration) {
        view.animate().cancel();
        view.setAlpha(1);
        view.setTranslationY(0);
        if (!animationsEnabled()) return;
        view.setAlpha(.55f);
        view.setTranslationY(offset);
        view.animate().alpha(1).translationY(0).setDuration(duration).setInterpolator(Design.EASE).start();
    }

    @SuppressLint("ClickableViewAccessibility") // Touch adjusts the scale only. The click listener owns activation.
    private void setPressEffect(View view) {
        view.setOnTouchListener((v, event) -> {
            if (!animationsEnabled()) return false;
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                float scale = action == MotionEvent.ACTION_DOWN ? .975f : 1;
                v.animate().scaleX(scale).scaleY(scale).setDuration(150).start();
            }
            return false;
        });
    }

    private ImageView photo(int resource) {
        return photo(resource, false);
    }

    private ImageView photo(int resource, boolean alignRight) {
        ImageView photo = new ImageView(getContext()) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                // A background photo should fill the tile without contributing its intrinsic size.
                int width = MeasureSpec.getMode(widthSpec) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(widthSpec) : 0;
                int height = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(heightSpec) : 0;
                setMeasuredDimension(width, height);
            }

            @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
                super.onSizeChanged(width, height, oldWidth, oldHeight);
                if (!alignRight || width <= 0 || height <= 0) return;
                float sourceWidth = getDrawable().getIntrinsicWidth();
                float sourceHeight = getDrawable().getIntrinsicHeight();
                float scale = Math.max(width / sourceWidth, height / sourceHeight);
                Matrix crop = new Matrix();
                crop.setScale(scale, scale);
                crop.postTranslate(width - sourceWidth * scale, (height - sourceHeight * scale) / 2);
                setImageMatrix(crop);
            }
        };
        photo.setImageResource(resource);
        photo.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        photo.setScaleType(alignRight ? ImageView.ScaleType.MATRIX : ImageView.ScaleType.CENTER_CROP);
        return photo;
    }

    private ImageView icon(int resource) {
        ImageView image = new ImageView(getContext());
        image.setImageResource(resource);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return image;
    }

    private ImageButton action(int resource, String description, int fill) {
        ImageButton button = new ImageButton(getContext());
        button.setImageResource(resource);
        button.setColorFilter(panelInk);
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(10), dp(10), dp(10), dp(10));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x35FF9D24),
                design.background(fill, 11), null));
        button.setContentDescription(description);
        return button;
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView label = design.text(text, size, color);
        label.setTextSize(size);
        if (bold) label.setTypeface(Design.weight(740));
        return label;
    }

    private GradientDrawable outline(GradientDrawable.Orientation orientation, int[] colors, int stroke, int radius) {
        GradientDrawable gradient = new GradientDrawable(orientation, colors);
        gradient.setCornerRadius(dp(radius));
        gradient.setStroke(dp(1), stroke);
        return gradient;
    }

    private int dp(float units) {
        return design.dp(units);
    }
}
