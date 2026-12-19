package com.dsh.finance;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.List;

/** Круговой график расходов по категориям (donut) с анимацией раскрытия. */
public class DonutChart extends View {

    public static final class Slice {
        public final String label;
        public final long value;
        public final int color;

        public Slice(String label, long value, int color) {
            this.label = label;
            this.value = value;
            this.color = color;
        }
    }

    private final List<Slice> slices = new ArrayList<>();
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerBig = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerSmall = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    private float progress = 0f;
    private String centerTitle = "";
    private String centerValue = "";
    private float stroke;
    private float gap;

    public DonutChart(Context c) { this(c, null); }

    public DonutChart(Context c, AttributeSet a) {
        super(c, a);
        float d = getResources().getDisplayMetrics().density;
        stroke = 26f * d;
        gap = 2.2f * d;

        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeCap(Paint.Cap.BUTT);

        track.setStyle(Paint.Style.STROKE);
        track.setColor(c.getColor(R.color.chart_track));

        centerBig.setTextAlign(Paint.Align.CENTER);
        centerBig.setColor(c.getColor(R.color.text_primary));
        centerBig.setFakeBoldText(true);
        centerBig.setTextSize(22f * d);

        centerSmall.setTextAlign(Paint.Align.CENTER);
        centerSmall.setColor(c.getColor(R.color.text_secondary));
        centerSmall.setTextSize(12f * d);
    }

    public void setData(List<Slice> data, String title, String value) {
        slices.clear();
        if (data != null) slices.addAll(data);
        centerTitle = title == null ? "" : title;
        centerValue = value == null ? "" : value;
        animateIn();
    }

    private void animateIn() {
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(650);
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(an -> {
            progress = (float) an.getAnimatedValue();
            invalidate();
        });
        a.start();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        int h = MeasureSpec.getSize(hSpec);
        int size = Math.min(w, h);
        if (size == 0) size = (int) (220 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        float pad = stroke / 2f + gap;

        box.set(pad + Math.max(0, (w - Math.min(w, h)) / 2f), pad,
                w - pad - Math.max(0, (w - Math.min(w, h)) / 2f), h - pad);

        long total = 0;
        for (Slice s : slices) total += Math.max(0, s.value);

        track.setStrokeWidth(stroke);
        if (total <= 0) {
            canvas.drawArc(box, 0f, 360f, false, track);
            drawCenter(canvas, w, h, true);
            return;
        }

        float start = -90f;
        for (Slice s : slices) {
            if (s.value <= 0) continue;
            float sweep = 360f * ((float) s.value / (float) total);
            arc.setColor(s.color);
            arc.setStrokeWidth(stroke);
            float drawSweep = sweep * progress;
            float g = Math.min(gap, sweep * 0.25f);
            if (drawSweep > g) {
                canvas.drawArc(box, start + g / 2f, drawSweep - g, false, arc);
            }
            start += sweep;
        }
        drawCenter(canvas, w, h, false);
    }

    private void drawCenter(Canvas c, int w, int h, boolean empty) {
        float cx = w / 2f;
        float cy = h / 2f;
        float d = getResources().getDisplayMetrics().density;
        if (empty) {
            c.drawText(getContext().getString(R.string.no_data), cx, cy + 4 * d, centerSmall);
            return;
        }
        c.drawText(centerTitle, cx, cy - 4 * d, centerSmall);
        c.drawText(centerValue, cx, cy + 20 * d, centerBig);
    }
}
