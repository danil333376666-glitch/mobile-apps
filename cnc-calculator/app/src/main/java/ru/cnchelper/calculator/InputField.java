package ru.cnchelper.calculator;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RenderNode;
import android.os.Build;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ReplacementSpan;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.animation.PathInterpolator;
import android.widget.EditText;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

@SuppressLint("ViewConstructor")
final class InputField extends EditText {
    private static final float INITIAL_SCALE = 0.70f;
    private static final long GROW_DURATION_MS = 200;
    private static final PathInterpolator GROW_EASING = new PathInterpolator(0.20f, 0.45f, 0.32f, 1f);

    private final float preferredSp;
    private final List<GrowingText> activeGrowth = new ArrayList<>();
    private boolean updating;
    private Consumer<String> onEdit;

    InputField(Context context, float sizeSp, Design design) {
        super(new ContextThemeWrapper(context, R.style.InputFieldTheme));
        preferredSp = sizeSp;
        Design.preferSmoothMotion(this);
        if (Build.VERSION.SDK_INT < 29) setLayerType(LAYER_TYPE_SOFTWARE, null);
        setSingleLine(true);
        setRawInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        setShowSoftInputOnFocus(false);
        setSelectAllOnFocus(false);
        setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        setBackground(null);
        setPadding(0, 0, 0, 0);
        setIncludeFontPadding(false);
        setTextColor(design.ink);
        setHintTextColor(design.ink);
        setHighlightColor(0x503D81EB);
        setTypeface(Design.weight(270));
        setTextSize(sizeSp);
        addTextChangedListener(new TextWatcher() {
            private String previous;
            private int insertStart;
            private int insertEnd;

            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {
                previous = updating ? null : text.toString();
            }

            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                insertStart = start;
                insertEnd = start + count;
            }

            @Override public void afterTextChanged(Editable text) {
                String value = text.toString();
                fitText(value);
                if (!updating && onEdit != null && !value.equals(previous)) {
                    int start = insertStart;
                    int end = insertEnd;
                    onEdit.accept(value);
                    if (start < end && value.contentEquals(getText())) animateGrowth(start, end);
                    else stopGrowth();
                }
            }
        });
    }

    @Override
    public boolean onCheckIsTextEditor() {
        // The app keypad edits this field. Android's editor still provides selection and clipboard actions.
        return false;
    }

    void onEdit(Consumer<String> listener) {
        onEdit = listener;
    }

    void filter(UnaryOperator<String> normalize, EditValidator validator) {
        setFilters(new InputFilter[]{(source, start, end, dest, first, last) -> {
            if (updating) return null;
            String inserted = source.subSequence(start, end).toString();
            String clean = normalize.apply(inserted);
            String whole = dest.subSequence(0, first).toString() + clean + dest.subSequence(last, dest.length());
            if ((!inserted.isEmpty() && clean.isEmpty()) || !validator.accept(whole, dest.length())) {
                return dest.subSequence(first, last);
            }
            return inserted.equals(clean) ? null : clean;
        }});
    }

    interface EditValidator {
        boolean accept(String value, int previousLength);
    }

    void showValue(String value) {
        if (!getText().toString().equals(value)) showValue(value, value.length(), false);
    }

    void showValue(String value, int caret, boolean animate) {
        Editable current = getText();
        String previous = current.toString();
        if (!previous.equals(value)) {
            if (!animate) stopGrowth();
            EditRange edit = editRange(previous, value, caret);
            updating = true;
            try {
                current.replace(edit.start(), edit.oldEnd(), value, edit.start(), edit.newEnd());
            } finally {
                updating = false;
            }
            if (animate) animateGrowth(edit.start(), edit.newEnd());
        }
        setSelection(Math.max(0, Math.min(caret, length())));
    }

    int selectionFirst() {
        if (getSelectionStart() < 0 || getSelectionEnd() < 0) return length();
        return Math.min(getSelectionStart(), getSelectionEnd());
    }

    int selectionLast() {
        if (getSelectionStart() < 0 || getSelectionEnd() < 0) return length();
        return Math.max(getSelectionStart(), getSelectionEnd());
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        fitText(getText().toString());
    }

    private void fitText(String text) {
        float available = getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight();
        float preferred = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, preferredSp,
                getResources().getDisplayMetrics());
        Paint measuring = new Paint(getPaint());
        measuring.setTextSize(preferred);
        float width = measuring.measureText(text);
        float minimum = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12, getResources().getDisplayMetrics());
        float size = available > 0 && width > available ? Math.max(minimum, preferred * available / width) : preferred;
        if (Math.abs(getTextSize() - size) > 0.25f) setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
    }

    private record EditRange(int start, int oldEnd, int newEnd) {}

    private static EditRange editRange(String previous, String next, int caret) {
        int start = 0;
        int oldEnd = previous.length();
        int newEnd = next.length();
        // Prefer the suffix after the caret so repeated digits animate at the insertion point.
        while (oldEnd > 0 && newEnd > caret && previous.charAt(oldEnd - 1) == next.charAt(newEnd - 1)) {
            oldEnd--;
            newEnd--;
        }
        while (start < oldEnd && start < newEnd && previous.charAt(start) == next.charAt(start)) {
            start++;
        }
        while (oldEnd > start && newEnd > start && previous.charAt(oldEnd - 1) == next.charAt(newEnd - 1)) {
            oldEnd--;
            newEnd--;
        }
        return new EditRange(start, oldEnd, newEnd);
    }

    private void animateGrowth(int start, int end) {
        if (start >= end || !AppSettings.animate(getContext())) return;
        Editable text = getText();
        for (GrowingText current : text.getSpans(start, end, GrowingText.class)) {
            if (text.getSpanStart(current) < end && text.getSpanEnd(current) > start) {
                current.animation.cancel();
            }
        }

        GrowingText run = new GrowingText();
        activeGrowth.add(run);
        text.setSpan(run, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        run.animation.setDuration(GROW_DURATION_MS);
        run.animation.setInterpolator(GROW_EASING);
        run.animation.addUpdateListener(frame -> {
            run.setScale((float) frame.getAnimatedValue());
            invalidate();
        });
        run.animation.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                text.removeSpan(run);
                activeGrowth.remove(run);
            }
        });
        run.animation.start();
    }

    private void stopGrowth() {
        if (activeGrowth.isEmpty()) return;
        for (GrowingText run : new ArrayList<>(activeGrowth)) run.animation.cancel();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) stopGrowth();
        return super.dispatchTouchEvent(event);
    }

    @Override
    protected void onDetachedFromWindow() {
        stopGrowth();
        super.onDetachedFromWindow();
    }

    private static final class GrowingText extends ReplacementSpan {
        private final ValueAnimator animation = ValueAnimator.ofFloat(INITIAL_SCALE, 1);
        private float scale = INITIAL_SCALE;
        private HardwareGlyph hardware;

        void setScale(float scale) {
            this.scale = scale;
            if (Build.VERSION.SDK_INT >= 29 && hardware != null) hardware.setScale(scale);
        }

        @Override
        public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt metrics) {
            return Math.round(paint.measureText(text, start, end));
        }

        @Override
        public void draw(Canvas canvas, CharSequence text, int start, int end, float x,
                         int top, int baseline, int bottom, Paint paint) {
            float centerX = x + paint.measureText(text, start, end) / 2;
            float centerY = baseline + (paint.ascent() + paint.descent()) / 2;
            if (Build.VERSION.SDK_INT >= 29 && canvas.isHardwareAccelerated()) {
                if (hardware == null) hardware = new HardwareGlyph();
                hardware.draw(canvas, text, start, end, x, baseline, centerX, centerY, paint, scale);
                return;
            }
            int saved = canvas.save();
            canvas.scale(scale, scale, centerX, centerY);
            canvas.drawText(text, start, end, x, baseline, paint);
            canvas.restoreToCount(saved);
        }
    }

    @SuppressLint("NewApi")
    private static final class HardwareGlyph {
        // TextView may cache the line. An independent render node keeps its glyph scale live.
        private final RenderNode node = new RenderNode("Calculator input");

        void setScale(float scale) {
            node.setScaleX(scale);
            node.setScaleY(scale);
        }

        void draw(Canvas canvas, CharSequence text, int start, int end, float x, int baseline,
                  float centerX, float centerY, Paint paint, float scale) {
            int width = Math.max(1, (int) Math.ceil(paint.measureText(text, start, end)));
            Paint.FontMetricsInt metrics = paint.getFontMetricsInt();
            int height = Math.max(1, metrics.bottom - metrics.top);
            node.setPosition(0, 0, width, height);
            node.setClipToBounds(false);
            Canvas recording = node.beginRecording();
            try {
                recording.drawText(text, start, end, 0, -metrics.top, paint);
            } finally {
                node.endRecording();
            }
            node.setPivotX(centerX - x);
            node.setPivotY(centerY - baseline - metrics.top);
            node.setTranslationX(x);
            node.setTranslationY(baseline + metrics.top);
            setScale(scale);
            canvas.drawRenderNode(node);
        }
    }
}
