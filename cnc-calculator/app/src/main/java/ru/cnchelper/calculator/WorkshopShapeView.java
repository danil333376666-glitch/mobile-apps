package ru.cnchelper.calculator;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

@android.annotation.SuppressLint("ViewConstructor")
final class WorkshopShapeView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int kind;
    private final int ink;
    private final int face;
    private final int side;
    private final int deep;
    private final Shader body;

    WorkshopShapeView(Context context, int kind, boolean dark) {
        super(context);
        this.kind = kind;
        ink = dark ? 0xFFE6D5C5 : 0xFF49392B;
        face = dark ? 0xFF786C62 : 0xFFF0E1D0;
        side = dark ? 0xFF564C43 : 0xFFCAB69F;
        deep = dark ? 0xFF292622 : 0xFF827365;
        body = new LinearGradient(0, -23, 0, 22,
                new int[]{side, face, side, deep}, new float[]{0, .3f, .68f, 1}, Shader.TileMode.CLAMP);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas canvas) {
        float scale = Math.min(getWidth() / 136f, getHeight() / 90f);
        canvas.save();
        canvas.translate((getWidth() - 136 * scale) / 2, (getHeight() - 90 * scale) / 2);
        canvas.scale(scale, scale);
        if (kind == 2) {
            polygon(canvas, face, 10, 38, 97, 9, 125, 27, 38, 59);
            polygon(canvas, side, 10, 38, 38, 59, 38, 82, 10, 61);
            polygon(canvas, deep, 38, 59, 125, 27, 125, 50, 38, 82);
        } else {
            cylinder(canvas, kind == 1);
        }
        canvas.restore();
    }

    private void cylinder(Canvas canvas, boolean hole) {
        canvas.save();
        canvas.translate(28, 58);
        canvas.rotate(-19);
        path.reset();
        path.moveTo(0, -23);
        path.lineTo(89, -23);
        path.cubicTo(105, -23, 105, 23, 89, 23);
        path.lineTo(0, 23);
        path.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(body);
        canvas.drawPath(path, paint);
        paint.setShader(null);
        stroke(canvas);
        oval(canvas, -13, -23, 13, 23, face);
        if (hole) {
            oval(canvas, -8, -16, 8, 16, deep);
            paint.setColor(side);
            paint.setStrokeWidth(2);
            canvas.drawArc(-6, -14, 7, 14, 78, 142, false, paint);
        }
        canvas.restore();
    }

    private void polygon(Canvas canvas, int fill, float... xy) {
        path.reset();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.close();
        paint.setColor(fill);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawPath(path, paint);
        stroke(canvas);
    }

    private void stroke(Canvas canvas) {
        paint.setColor(ink);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.75f);
        paint.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(path, paint);
    }

    private void oval(Canvas canvas, float left, float top, float right, float bottom, int fill) {
        paint.setColor(fill);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawOval(left, top, right, bottom, paint);
        paint.setColor(ink);
        paint.setStrokeWidth(1.75f);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawOval(left, top, right, bottom, paint);
    }
}
