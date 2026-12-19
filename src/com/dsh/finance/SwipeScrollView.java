package com.dsh.finance;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.widget.ScrollView;

/**
 * ScrollView, который умеет отдавать горизонтальный свайп наружу.
 *
 * <p>Обычный ScrollView перехватывает ACTION_MOVE первым, поэтому OnTouchListener
 * на дочернем контейнере горизонтальный жест уже не получает. Здесь жест
 * распознаётся на уровне самого ScrollView: вертикаль уходит в скролл как обычно,
 * а выраженная горизонталь вызывает {@link Listener}.
 */
public class SwipeScrollView extends ScrollView {

    public interface Listener {
        /** {@code left} — свайп справа налево. */
        void onSwipe(boolean left);
    }

    private Listener listener;
    private float downX;
    private float downY;
    private boolean horizontal;

    public SwipeScrollView(Context c) {
        super(c);
    }

    public SwipeScrollView(Context c, AttributeSet a) {
        super(c, a);
    }

    public SwipeScrollView(Context c, AttributeSet a, int defStyle) {
        super(c, a, defStyle);
    }

    public void setSwipeListener(Listener l) {
        this.listener = l;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (listener != null) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    horizontal = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx = Math.abs(e.getX() - downX);
                    float dy = Math.abs(e.getY() - downY);
                    if (dx > 28 && dx > dy * 1.3f) horizontal = true;
                    break;
                default:
                    break;
            }
        }
        return super.onInterceptTouchEvent(e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (listener != null && horizontal) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_UP:
                    listener.onSwipe(e.getX() < downX);
                    horizontal = false;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    horizontal = false;
                    break;
                default:
                    return true;
            }
        }
        return super.onTouchEvent(e);
    }
}
