package com.dsh.finance;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.ScrollView;

/**
 * ScrollView, который умеет отдавать горизонтальный свайп наружу.
 *
 * <p>Обычный ScrollView перехватывает ACTION_MOVE первым, поэтому OnTouchListener
 * на дочернем контейнере горизонтальный жест уже не получает. Здесь жест
 * распознаётся на уровне самого ScrollView в двух точках: в
 * {@link #onInterceptTouchEvent} (когда жест начинается на кликабельном ребёнке —
 * тогда ScrollView забирает его себе) и в {@link #onTouchEvent} (когда ребёнок DOWN
 * не забирает и ScrollView сам является адресатом — в этом случае ACTION_MOVE
 * в onInterceptTouchEvent уже не приходят). Вертикаль в обоих случаях уходит в скролл.
 */
public class SwipeScrollView extends ScrollView {

    public interface Listener {
        /** {@code left} — свайп справа налево. */
        void onSwipe(boolean left);
    }

    /** Насколько далеко (dp) нужно уйти по горизонтали, чтобы признать свайп. */
    private static final float SLOP_DP = 24f;
    /** Горизонталь считается выраженной, если она в столько раз больше вертикали. */
    private static final float HORIZONTAL_FACTOR = 1.4f;

    private Listener listener;
    private final float slop;
    private float downX;
    private float downY;
    private boolean horizontal;

    public SwipeScrollView(Context c) {
        this(c, null);
    }

    public SwipeScrollView(Context c, AttributeSet a) {
        super(c, a);
        slop = slop(c);
    }

    public SwipeScrollView(Context c, AttributeSet a, int defStyle) {
        super(c, a, defStyle);
        slop = slop(c);
    }

    private static float slop(Context c) {
        float dp = SLOP_DP * c.getResources().getDisplayMetrics().density;
        return Math.max(dp, ViewConfiguration.get(c).getScaledTouchSlop() * 2f);
    }

    public void setSwipeListener(Listener l) {
        this.listener = l;
    }

    /**
     * Отслеживает жест. Вызывается и из intercept, и из onTouchEvent — повторный вызов
     * для того же события безопасен: DOWN лишь сбрасывает состояние, UP срабатывает один раз.
     *
     * @return true, если событие относится к горизонтальному свайпу и его нужно потребить
     */
    private boolean track(MotionEvent e) {
        if (listener == null) {
            return false;
        }
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                horizontal = false;
                return false;
            case MotionEvent.ACTION_MOVE:
                if (!horizontal) {
                    float dx = Math.abs(e.getX() - downX);
                    float dy = Math.abs(e.getY() - downY);
                    if (dx > slop && dx > dy * HORIZONTAL_FACTOR) {
                        horizontal = true;
                    }
                }
                return horizontal;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                boolean was = horizontal;
                horizontal = false;
                if (e.getActionMasked() == MotionEvent.ACTION_UP && was) {
                    listener.onSwipe(e.getX() < downX);
                }
                return was;
            default:
                return horizontal;
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (track(e)) {
            // Забираем жест у ребёнка (он получит ACTION_CANCEL).
            return true;
        }
        return super.onInterceptTouchEvent(e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (track(e)) {
            return true;
        }
        return super.onTouchEvent(e);
    }
}
