package ru.cnchelper.calculator;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Design {
    static final PathInterpolator EASE = new PathInterpolator(0.22f, 0.73f, 0.22f, 1f);
    private static final ArgbEvaluator COLORS = new ArgbEvaluator();

    final Context context;
    final boolean dark;
    final int scienceActive;
    final int background;
    final int ink;
    final int muted;
    final int previewInk;
    final int line;
    final int surface;
    final int soft;
    final int field;
    final int green;
    final int equals;
    final int science;
    final int blue;
    final int orange;
    final int red;
    private FrameLayout hintHost;
    private Key hintAnchor;
    private TextView hint;
    private final Runnable hideHint = this::dismissHint;

    Design(Context context, boolean dark) {
        this.context = context;
        this.dark = dark;
        scienceActive = dark ? 0xFFA45109 : 0xFF3974DE;
        background = dark ? 0xFF0B0C0E : 0xFFF8F8F8;
        ink = dark ? 0xFFF7F7F8 : 0xFF242629;
        muted = dark ? 0xFFBFC2C7 : 0xFF626469;
        previewInk = dark ? 0xFFA9ADB4 : 0xFF737377;
        line = dark ? 0xFF373A3F : 0xFFE5E5E8;
        surface = dark ? 0xFF1C1E21 : 0xFFFFFFFF;
        soft = dark ? 0xFF292C30 : 0xFFE3E4E6;
        field = dark ? 0xFF222529 : 0xFFECEEF3;
        green = dark ? 0xFFFFAD4E : 0xFF15714B;
        equals = dark ? 0xFFA84C05 : 0xFF15955D;
        science = dark ? 0xFF25292E : 0xFFE6EAF4;
        blue = dark ? 0xFFFFB365 : 0xFF3974DE;
        orange = dark ? 0xFFA84C05 : 0xFFE96D31;
        red = dark ? 0xFFFF8185 : 0xFFBB4048;
    }

    int dp(float size) {
        return Math.round(size * context.getResources().getDisplayMetrics().density);
    }

    static void preferSmoothMotion(View view) {
        if (Build.VERSION.SDK_INT >= 35) {
            view.setRequestedFrameRate(View.REQUESTED_FRAME_RATE_CATEGORY_HIGH);
        }
    }

    static Typeface weight(int weight) {
        if (Build.VERSION.SDK_INT >= 28) return Typeface.create(Typeface.DEFAULT, weight, false);
        return Typeface.create(weight <= 300 ? "sans-serif-light" : "sans-serif", Typeface.NORMAL);
    }

    void setHintHost(FrameLayout host) {
        hintHost = host;
    }

    void dismissHint() {
        if (hintHost == null) return;
        hintHost.removeCallbacks(hideHint);
        if (hint != null) hintHost.removeView(hint);
        hint = null;
        hintAnchor = null;
    }

    private boolean showHint(Key key) {
        if (hintHost == null || !key.isShown()) return false;
        dismissHint();
        hintAnchor = key;
        hint = text(key.getContentDescription().toString(), 15, ink);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(15), dp(9), dp(15), dp(9));
        hint.setBackground(background(surface, 20));
        hint.setElevation(dp(8));
        int room = hintHost.getWidth() - hintHost.getPaddingLeft() - hintHost.getPaddingRight();
        hint.measure(View.MeasureSpec.makeMeasureSpec(Math.max(0, room - dp(16)), View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int[] position = new int[2];
        int[] hostPosition = new int[2];
        key.getLocationInWindow(position);
        hintHost.getLocationInWindow(hostPosition);
        int left = position[0] - hostPosition[0] - hintHost.getPaddingLeft()
                + (key.getWidth() - hint.getMeasuredWidth()) / 2;
        int keyTop = position[1] - hostPosition[1] - hintHost.getPaddingTop();
        int top = keyTop + key.getHeight() + dp(5);
        int bottomLimit = hintHost.getHeight() - hintHost.getPaddingTop() - hintHost.getPaddingBottom();
        if (top + hint.getMeasuredHeight() > bottomLimit) top = keyTop - hint.getMeasuredHeight() - dp(5);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        params.setMarginStart(Math.max(dp(8), Math.min(left, room - hint.getMeasuredWidth() - dp(8))));
        params.topMargin = Math.max(0, top);
        hintHost.addView(hint, params);
        if (!key.isPressed()) hintHost.postDelayed(hideHint, 3000);
        return true;
    }

    private void releaseHint(Key key, boolean cancelled) {
        if (hintAnchor != key) return;
        if (cancelled) dismissHint();
        else {
            hintHost.removeCallbacks(hideHint);
            hintHost.postDelayed(hideHint, 3000);
        }
    }

    GradientDrawable background(int color, int radius) {
        GradientDrawable result = new GradientDrawable();
        result.setColor(color);
        result.setCornerRadius(dp(radius));
        return result;
    }

    RippleDrawable ripple(int color, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(dark ? 0x2CFFFFFF : 0x263E4148),
                background(color, radius), background(Color.WHITE, radius));
    }

    TextView text(String label, int size, int color) {
        TextView text = new TextView(context);
        text.setText(label);
        text.setTextSize(size * 0.95f);
        text.setTypeface(weight(360));
        text.setTextColor(color);
        text.setIncludeFontPadding(false);
        return text;
    }

    void autosize(TextView text, int min, int max) {
        text.setMaxLines(1);
        android.util.DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int minimum = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, min * 0.95f, metrics));
        int maximum = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, max * 0.95f, metrics));
        text.setAutoSizeTextTypeUniformWithConfiguration(Math.max(1, minimum),
                Math.max(minimum + 1, maximum), 1, TypedValue.COMPLEX_UNIT_PX);
    }

    void medium(TextView view) {
        view.setTypeface(weight(450));
    }

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    View divider() {
        View view = new View(context);
        view.setBackgroundColor(line);
        return view;
    }

    private static final class KeyFace extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Rect shape = new Rect();
        private float circularity = 1;
        private int alpha = 255;
        private int glowColor;
        private int glowWidth;
        private float glow;

        void setGlow(int color, float amount, int width) {
            glowColor = color;
            glow = amount;
            glowWidth = width;
            invalidateSelf();
        }

        void setColor(int color) {
            if (paint.getColor() == color) return;
            paint.setColor(color);
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        boolean setCircularity(float amount) {
            if (circularity == amount) return false;
            circularity = amount;
            updateShape(getBounds());
            invalidateSelf();
            return true;
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            updateShape(bounds);
        }

        private void updateShape(Rect bounds) {
            int width = bounds.width();
            int height = bounds.height();
            int diameter = Math.min(width, height);
            int faceWidth = Math.round(width + (diameter - width) * circularity);
            int faceHeight = Math.round(height + (diameter - height) * circularity);
            int left = bounds.left + (width - faceWidth) / 2;
            int top = bounds.top + (height - faceHeight) / 2;
            shape.set(left, top, left + faceWidth, top + faceHeight);
        }

        private float radius() {
            return Math.min(shape.width(), shape.height()) / 2f;
        }

        @Override
        public void draw(Canvas canvas) {
            if (glow > 0) {
                halo.setColor(glowColor);
                for (int step = 7; step >= 1; step--) {
                    float spread = glowWidth * step / 7f;
                    halo.setAlpha(Math.round((9 - step) * 4 * glow));
                    float radius = radius() + spread;
                    canvas.drawRoundRect(shape.left - spread, shape.top - spread,
                            shape.right + spread, shape.bottom + spread, radius, radius, halo);
                }
            }
            canvas.drawRoundRect(shape.left, shape.top, shape.right, shape.bottom, radius(), radius(), paint);
        }

        @Override
        public void getOutline(Outline outline) {
            outline.setRoundRect(shape, radius());
            outline.setAlpha(alpha / 255f);
        }

        @Override
        public void setAlpha(int alpha) {
            this.alpha = alpha;
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    final class Key extends TextView {
        private static final long PRESS_DURATION = 75;
        private static final long MIN_VISIBLE_DURATION = 78;
        private static final long RELEASE_DURATION = 195;
        private static final LinearInterpolator FADE = new LinearInterpolator();

        private final KeyFace fill;
        private final Paint glyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path glyphPath = new Path();
        private final Runnable release = () -> animatePress(0, RELEASE_DURATION);
        private int restingColor;
        private boolean available = true;
        private int restingInk;
        private int glowColor;
        private int activeInk;
        private float pressAmount;
        private long pressedAt;
        private ValueAnimator pressAnimation;

        Key(String label, String description, int color, int ink, int maxSize) {
            super(context);
            preferSmoothMotion(this);
            setSoundEffectsEnabled(false);
            setText(label);
            setContentDescription(description);
            setGravity(Gravity.CENTER);
            setIncludeFontPadding(false);
            setTypeface(weight(360));
            autosize(this, 11, maxSize);
            fill = new KeyFace();
            setBackground(fill);
            setFocusable(true);
            colors(color, ink);
            if (!label.matches("[0-9]")) setOnLongClickListener(v -> showHint(this));
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            boolean handled = super.dispatchTouchEvent(event);
            if (event.getActionMasked() == MotionEvent.ACTION_UP) releaseHint(this, false);
            else if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) releaseHint(this, true);
            return handled;
        }

        void setAvailable(boolean available) {
            this.available = available;
        }

        boolean isAvailable() {
            return available;
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setEnabled(available);
        }

        void colors(int color, int ink) {
            if (restingColor == color && restingInk == ink) return;
            restingColor = color;
            restingInk = ink;
            glowColor = ink == red ? 0xFFE45259 : dark ? 0xFFFF9D24 : 0xFF46BE82;
            activeInk = ink == red ? (dark ? 0xFFFFB3B5 : 0xFFDB424D)
                    : dark ? 0xFFFFC17E : ink == Color.WHITE ? 0xFFCFFFE1 : 0xFF147B50;
            setElevation(color == surface ? dp(2) : 0);
            applyPress(pressAmount);
        }

        void setCircularity(float amount) {
            if (fill.setCircularity(amount)) invalidateOutline();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            String label = getText().toString();
            if (!label.equals("⌫") && !label.equals("↑") && !label.equals("↓")) {
                super.onDraw(canvas);
                return;
            }

            float size = Math.min(dp(label.equals("⌫") ? 30.4f : 29.45f),
                    Math.min(getWidth(), getHeight()) * 0.68f);
            canvas.save();
            canvas.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
            canvas.scale(size / 24, size / 24);
            glyphPaint.setColor(getCurrentTextColor());
            glyphPaint.setStyle(Paint.Style.STROKE);
            glyphPaint.setStrokeCap(Paint.Cap.ROUND);
            glyphPaint.setStrokeJoin(Paint.Join.ROUND);
            glyphPaint.setStrokeWidth(1.67f);
            glyphPath.reset();
            if (label.equals("⌫")) {
                glyphPath.moveTo(2, 12);
                glyphPath.lineTo(8, 5.5f);
                glyphPath.lineTo(21, 5.5f);
                glyphPath.lineTo(21, 18.5f);
                glyphPath.lineTo(8, 18.5f);
                glyphPath.close();
                canvas.drawPath(glyphPath, glyphPaint);
                canvas.drawLine(11, 9, 17, 15, glyphPaint);
                canvas.drawLine(17, 9, 11, 15, glyphPaint);
            } else {
                if (label.equals("↓")) canvas.rotate(180, 12, 12);
                canvas.drawLine(12, 4, 12, 20, glyphPaint);
                glyphPath.moveTo(5, 11);
                glyphPath.lineTo(12, 4);
                glyphPath.lineTo(19, 11);
                canvas.drawPath(glyphPath, glyphPaint);
            }
            canvas.restore();
        }

        @Override
        public CharSequence getAccessibilityClassName() {
            return "android.widget.Button";
        }

        @Override
        public void setPressed(boolean pressed) {
            boolean changed = pressed != isPressed();
            super.setPressed(pressed);
            if (!changed || fill == null || !available) return;
            removeCallbacks(release);
            if (!AppSettings.animate(context)) {
                if (pressAnimation != null) pressAnimation.cancel();
                applyPress(0);
                return;
            }
            if (pressed) {
                beginPress();
            } else {
                long remaining = MIN_VISIBLE_DURATION - (SystemClock.uptimeMillis() - pressedAt);
                postDelayed(release, Math.max(0, remaining));
            }
        }

        @Override
        public boolean performClick() {
            if (!available) return false;
            if (isEnabled() && AppSettings.animate(context) && !isPressed() && pressAmount == 0
                    && (pressAnimation == null || !pressAnimation.isRunning())) {
                removeCallbacks(release);
                beginPress();
                postDelayed(release, MIN_VISIBLE_DURATION);
            }
            return super.performClick();
        }

        private void beginPress() {
            pressedAt = SystemClock.uptimeMillis();
            applyPress(Math.max(pressAmount, 0.46f));
            animatePress(1, PRESS_DURATION);
        }

        private void animatePress(float target, long duration) {
            if (pressAnimation != null) pressAnimation.cancel();
            pressAnimation = ValueAnimator.ofFloat(pressAmount, target);
            pressAnimation.setDuration(duration);
            pressAnimation.setInterpolator(target == 0 ? FADE : EASE);
            pressAnimation.addUpdateListener(animation -> applyPress((float) animation.getAnimatedValue()));
            pressAnimation.start();
        }

        private void applyPress(float amount) {
            pressAmount = amount;
            fill.setColor((int) COLORS.evaluate(amount * 0.075f, restingColor, glowColor));
            fill.setGlow(glowColor, amount, dp(9));
            setTextColor((int) COLORS.evaluate(Math.min(1, amount * 2.2f), restingInk, activeInk));
            float scale = 1 + 0.08f * amount * amount;
            setScaleX(scale);
            setScaleY(scale);
        }

        @Override
        protected void onDetachedFromWindow() {
            removeCallbacks(release);
            if (pressAnimation != null) pressAnimation.cancel();
            applyPress(0);
            super.onDetachedFromWindow();
        }
    }

    enum Symbol { HISTORY, CALCULATOR, RULER, SCIENTIFIC, ARITHMETIC, CATALOG, BACK, WORKSHOP }

    final class Icon extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Symbol symbol;

        Icon(Symbol symbol, String description) {
            super(context);
            setBackground(ripple(Color.TRANSPARENT, 18));
            setFocusable(true);
            update(symbol, description, false);
        }

        void update(Symbol symbol, String description, boolean selected) {
            this.symbol = symbol;
            setContentDescription(description);
            setSelected(selected);
            setBackground(ripple(selected ? soft : Color.TRANSPARENT, 18));
            invalidate();
        }

        @Override
        public CharSequence getAccessibilityClassName() {
            return "android.widget.ImageButton";
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float size = Math.min(dp(25.65f), Math.min(getWidth(), getHeight()));
            canvas.save();
            canvas.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
            canvas.scale(size / 24, size / 24);
            paint.setColor(ink);
            paint.setStrokeWidth(1.49f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStyle(Paint.Style.STROKE);
            switch (symbol) {
                case HISTORY -> {
                    canvas.drawArc(3, 4, 21, 22, -99, 307, false, paint);
                    line(canvas, 8, 2, 10, 4, 7, 6);
                    line(canvas, 12, 8, 12, 13, 16, 13);
                }
                case CALCULATOR -> {
                    canvas.drawRoundRect(5, 2.5f, 19, 21.5f, 3, 3, paint);
                    canvas.drawLine(8, 7, 16, 7, paint);
                    paint.setStyle(Paint.Style.FILL);
                    for (int x = 8; x <= 16; x += 4) {
                        for (int y = 12; y <= 17; y += 5) canvas.drawCircle(x, y, 0.9f, paint);
                    }
                }
                case RULER -> {
                    canvas.rotate(-39, 12, 12);
                    canvas.drawRoundRect(2, 7, 22, 17, 2, 2, paint);
                    for (int x = 6; x <= 18; x += 4) {
                        canvas.drawLine(x, 7, x, x == 14 ? 13 : 11, paint);
                    }
                }
                case SCIENTIFIC -> {
                    canvas.drawRoundRect(2.5f, 3, 21.5f, 21, 3, 3, paint);
                    line(canvas, 6, 12, 8.5f, 12, 10.7f, 16, 13.5f, 8, 18, 8);
                }
                case ARITHMETIC -> {
                    canvas.drawRoundRect(2.5f, 3, 21.5f, 21, 3, 3, paint);
                    canvas.drawLine(6, 9, 12, 9, paint);
                    canvas.drawLine(9, 6, 9, 12, paint);
                    canvas.drawLine(12.5f, 15, 18.5f, 15, paint);
                    canvas.drawLine(12.5f, 17.5f, 18.5f, 17.5f, paint);
                }
                case CATALOG -> {
                    canvas.drawRoundRect(3, 3, 10, 10, 1.5f, 1.5f, paint);
                    canvas.drawRoundRect(14, 3, 21, 10, 1.5f, 1.5f, paint);
                    canvas.drawRoundRect(3, 14, 10, 21, 1.5f, 1.5f, paint);
                    canvas.drawLine(14.5f, 17.5f, 20.5f, 17.5f, paint);
                    canvas.drawLine(17.5f, 14.5f, 17.5f, 20.5f, paint);
                }
                case BACK -> line(canvas, 15, 5, 8, 12, 15, 19);
                case WORKSHOP -> {
                    paint.setColor(dark ? 0xFFFFAD4E : 0xFFB35A0A);
                    paint.setStrokeWidth(2.3f);
                    for (int x = 4; x <= 16; x += 6) {
                        canvas.drawLine(x, 19, x + 5, 5, paint);
                    }
                }
            }
            canvas.restore();
        }

        private void line(Canvas canvas, float... coordinates) {
            Path path = new Path();
            path.moveTo(coordinates[0], coordinates[1]);
            for (int i = 2; i < coordinates.length; i += 2) {
                path.lineTo(coordinates[i], coordinates[i + 1]);
            }
            canvas.drawPath(path, paint);
        }
    }
}
