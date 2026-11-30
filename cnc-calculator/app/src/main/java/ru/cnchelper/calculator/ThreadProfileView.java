package ru.cnchelper.calculator;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

@SuppressLint("ViewConstructor")
final class ThreadProfileView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path externalProfile = new Path();
    private final Path basicProfile = new Path();
    private final int accent;
    private final String[] measurements;
    private final String roundingSummary;
    private final ScaleGestureDetector pinch;
    private final GestureDetector drag;
    private final int ink;
    private final int upperFill;
    private final int lowerFill;
    private final boolean internal;
    private final String dimensions;
    private final String specification;
    private float zoom = 1;
    private float offsetX;
    private float offsetY;

    ThreadProfileView(Context context, boolean dark, boolean internal, double diameter,
                      double pitch, WorkshopMath.ThreadSize size,
                      MetricThreadLimits.RootGeometry rounding) {
        super(context);
        this.internal = internal;
        if (Double.isFinite(pitch)) {
            specification = "M" + formatted(diameter) + " × " + formatted(pitch) + " · мм";
            measurements = new String[]{(internal ? "D  " : "d  ") + formatted(diameter),
                    (internal ? "D₂  " : "d₂  ") + formatted(size.middle()),
                    (internal ? "D₁  " : "d₁  ") + formatted(size.minor()),
                    internal ? "P  " + formatted(pitch) : "d₃  " + formatted(size.root())};
            dimensions = String.join(" · ", measurements);
            roundingSummary = "Cmin " + formatted(rounding.cMin()) + "   Cmax "
                    + formatted(rounding.cMax()) + "   Rmax " + formatted(rounding.rMaxReference())
                    + "   Rmin " + formatted(rounding.rMin());
        } else {
            specification = "Введите шаг P";
            dimensions = "";
            measurements = new String[0];
            roundingSummary = "";
        }
        ink = dark ? 0xFFF2F3F4 : 0xFF233140;
        accent = dark ? 0xFFFFBE74 : 0xFF822E12;
        upperFill = dark ? 0xFF41402B : 0xFFF8F0CD;
        lowerFill = dark ? 0xFF294456 : 0xFFDBEDF9;
        setContentDescription((internal ? "Схема профиля внутренней резьбы" : "Схема профиля наружной резьбы")
                + ". " + specification + ". " + dimensions);
        setFocusable(true);
        pinch = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector detector) {
                zoomAt(zoom * detector.getScaleFactor(), detector.getFocusX(), detector.getFocusY());
                return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
        drag = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent event) { return true; }
            @Override public boolean onDoubleTap(MotionEvent event) {
                zoomAt(zoom > 1 ? 1 : 2, event.getX(), event.getY());
                return true;
            }
            @Override public boolean onScroll(MotionEvent from, MotionEvent to, float dx, float dy) {
                if (!pinch.isInProgress() && to.getPointerCount() == 1) {
                    offsetX -= dx;
                    offsetY -= dy;
                    clampOffsets();
                    invalidate();
                }
                return true;
            }
        });
    }

    void zoomBy(float factor) { zoomAt(zoom * factor, getWidth() / 2f, getHeight() / 2f); }

    private void zoomAt(float target, float x, float y) {
        float next = Math.max(1, Math.min(target, 5));
        float ratio = next / zoom;
        offsetX = x - getWidth() / 2f - (x - getWidth() / 2f - offsetX) * ratio;
        offsetY = y - getHeight() / 2f - (y - getHeight() / 2f - offsetY) * ratio;
        zoom = next;
        clampOffsets();
        invalidate();
    }

    private void clampOffsets() {
        float maxX = getWidth() * (zoom - 1) / 2;
        float maxY = getHeight() * (zoom - 1) / 2;
        offsetX = Math.max(-maxX, Math.min(offsetX, maxX));
        offsetY = Math.max(-maxY, Math.min(offsetY, maxY));
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        if (oldWidth > 0) offsetX *= (float) width / oldWidth;
        if (oldHeight > 0) offsetY *= (float) height / oldHeight;
        clampOffsets();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        pinch.onTouchEvent(event);
        drag.onTouchEvent(event);
        if (event.getActionMasked() == MotionEvent.ACTION_UP) performClick();
        return true;
    }

    @Override public boolean performClick() { return super.performClick(); }

    private static String formatted(double value) {
        if (!Double.isFinite(value)) return "—";
        return new java.text.DecimalFormat("0.###",
                java.text.DecimalFormatSymbols.getInstance(java.util.Locale.forLanguageTag("ru-RU"))).format(value);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float unit = Math.min(getWidth() / 372f, getHeight() / 321f);
        canvas.save();
        canvas.translate(getWidth() / 2f + offsetX, getHeight() / 2f + offsetY);
        canvas.scale(unit * zoom, unit * zoom);
        canvas.translate(-186, -160.5f);

        float pitch = 120, h = (float) (pitch * Math.sqrt(3) / 2);
        float peak = 78, major = peak + h / 8, mid = peak + h / 2;
        float sharp = peak + h, minor = sharp - h / 4, root = sharp - h / 6;
        float base = 226;

        buildProfile(basicProfile, false, major, minor, sharp, h);
        buildProfile(externalProfile, true, major, minor, sharp, h);
        region(canvas, basicProfile, 70, upperFill);
        region(canvas, externalProfile, base, lowerFill);

        label(canvas, specification, 13, 18, 14);
        label(canvas, "Внутренняя резьба", 13, 53, 10);
        label(canvas, "Наружная резьба", 13, 217, 10);
        project(canvas, 132, 40, 132, 89);
        project(canvas, 252, 40, 252, 89);
        project(canvas, 192, 54, 192, 157);
        dimension(canvas, 132, 41, 252, 41);
        label(canvas, "P", 190, 36, 10);
        dimension(canvas, 132, 56, 192, 56);
        label(canvas, "P/2", 150, 52, 9);
        dimension(canvas, 124.5f, 69, 139.5f, 69);
        project(canvas, 124.5f, 68, 124.5f, major);
        project(canvas, 139.5f, 68, 139.5f, major);
        label(canvas, "P/8", 103, 67, 9);

        project(canvas, 139, major, 350, major);
        project(canvas, 24, mid, 330, mid);
        project(canvas, 207, minor, 308, minor);
        if (!internal) project(canvas, 192, root, 285, root);
        project(canvas, 16, base, 352, base);
        label(canvas, "Ось детали показана условно", 13, 239, 9);
        dimension(canvas, 347, major, 347, base);
        dimension(canvas, 326, mid, 326, base);
        dimension(canvas, 305, minor, 305, base);
        label(canvas, internal ? "D/2" : "d/2", 350, 158, 9);
        label(canvas, internal ? "D₂/2" : "d₂/2", 328, 176, 8.5f);
        label(canvas, internal ? "D₁/2" : "d₁/2", 307, 193, 8.5f);
        if (!internal) {
            dimension(canvas, 281, root, 281, base);
            label(canvas, "d₃/2", 283, 207, 8.5f);
        }

        paint.setColor(ink);
        paint.setStrokeWidth(1.6f);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawPath(internal ? basicProfile : externalProfile, paint);
        if (!internal) {
            paint.setColor(accent);
            paint.setStrokeWidth(2);
            canvas.drawArc(192 - h / 6, root - h / 3, 192 + h / 6, root, 30, 120, false, paint);
        }

        project(canvas, 132, peak, 104, peak);
        project(canvas, 72, sharp, 104, sharp);
        project(canvas, 72, sharp, 89, minor);
        dimension(canvas, 104, peak, 104, sharp);
        label(canvas, "H", 93, 127, 10);
        dimension(canvas, 227, major, 227, mid);
        label(canvas, "3H/8", 230, 111, 9);
        dimension(canvas, 263, major, 263, minor);
        label(canvas, "5H/8", 265, 120, 9);
        dimension(canvas, 177, 191, 207, 191);
        label(canvas, "P/4", 183, 204, 9);
        project(canvas, 177, minor, 177, 196);
        project(canvas, 207, minor, 207, 196);
        label(canvas, "60°", 62, 145, 11);
        label(canvas, "H/4", 46, 180, 9);
        label(canvas, "H/8", 111, 86, 8);
        if (!internal) {
            label(canvas, "R", 201, root - 6, 10);
            dimension(canvas, 215, root, 215, sharp);
            label(canvas, "C", 219, sharp - 2, 10);
        }

        for (int i = 0; i < measurements.length; i++) {
            float x = 13 + 175 * (i % 2);
            float y = 258 + 21 * (i / 2);
            paint.setColor(i % 2 == 0 ? lowerFill : upperFill);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(x - 3, y - 12, x + 165, y + 3, 4, 4, paint);
            label(canvas, measurements[i], x + 3, y, 11);
        }
        label(canvas, roundingSummary, 13, 299, 10);
        label(canvas, "Номинальная геометрия · размеры в мм · схема без масштаба", 13, 316, 9);
        canvas.restore();
    }

    private void buildProfile(Path target, boolean rounded, float major, float minor, float sharp, float h) {
        float radius = h / 6;
        float tangent = (float) (radius * Math.sqrt(3) / 2);
        target.reset();
        target.moveTo(14, major);
        appendRoot(target, 72, rounded, minor, sharp, radius, tangent);
        target.lineTo(124.5f, major);
        target.lineTo(139.5f, major);
        appendRoot(target, 192, rounded, minor, sharp, radius, tangent);
        target.lineTo(244.5f, major);
        target.lineTo(259.5f, major);
        target.lineTo(287, major + 47.6f);
    }

    private void appendRoot(Path target, float center, boolean rounded, float minor, float sharp,
                            float radius, float tangent) {
        if (rounded) {
            float y = sharp - radius * 2;
            target.lineTo(center - tangent, sharp - radius * 1.5f);
            target.arcTo(center - radius, y - radius, center + radius, y + radius, 150, -120, false);
        } else {
            target.lineTo(center - 15, minor);
            target.lineTo(center + 15, minor);
        }
    }

    private void region(Canvas canvas, Path outline, float edge, int color) {
        path.set(outline);
        path.lineTo(287, edge);
        path.lineTo(14, edge);
        path.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        canvas.drawPath(path, paint);
    }

    private void project(Canvas canvas, float x, float y, float endX, float endY) {
        paint.setColor(ink);
        paint.setAlpha(115);
        paint.setStrokeWidth(.6f);
        canvas.drawLine(x, y, endX, endY, paint);
        paint.setAlpha(255);
    }

    private void dimension(Canvas c, float x, float y, float ex, float ey) {
        paint.setColor(ink);
        paint.setStrokeWidth(.8f);
        c.drawLine(x, y, ex, ey, paint);
        if (x == ex) {
            c.drawLine(x, y, x-2, y+5, paint);
            c.drawLine(x, y, x+2, y+5, paint);
            c.drawLine(x, ey, x-2, ey-5, paint);
            c.drawLine(x, ey, x+2, ey-5, paint);
        } else {
            c.drawLine(x, y, x+5, y-2, paint);
            c.drawLine(x, y, x+5, y+2, paint);
            c.drawLine(ex, ey, ex-5, ey-2, paint);
            c.drawLine(ex, ey, ex-5, ey+2, paint);
        }
    }

    private void label(Canvas canvas, String text, float x, float y, float size) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ink);
        paint.setTypeface(Design.weight(540));
        paint.setTextSize(size);
        canvas.drawText(text, x, y, paint);
    }
}
