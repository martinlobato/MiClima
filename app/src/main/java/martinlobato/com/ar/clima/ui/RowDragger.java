package martinlobato.com.ar.clima.ui;

import android.annotation.SuppressLint;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.widget.NestedScrollView;

/**
 * Reordena las filas de una lista vertical arrastrando su asa. Mientras se arrastra las filas solo
 * se trasladan; recién al soltar se avisa el cambio (mover la vista de lugar cortaría el toque).
 */
final class RowDragger {

    interface Listener {
        /** @param from posición original y {@code to} posición final en la lista; pueden ser iguales */
        void onDropped(int from, int to);
    }

    private static final long SHIFT_MS = 150;

    private final NestedScrollView scroll;
    private final ViewGroup list;
    /** Primera posición que se puede mover (las anteriores quedan fijas). */
    private final int first;
    private final Listener listener;

    private View row;
    private int from;
    private int to;
    private float lastRawY;
    private float startRawY;
    private int startScroll;

    private final Runnable autoScroll = new Runnable() {
        @Override
        public void run() {
            if (row == null) return;
            int[] at = new int[2];
            scroll.getLocationOnScreen(at);
            float edge = 72 * scroll.getResources().getDisplayMetrics().density;
            float above = at[1] + edge - lastRawY;
            float below = lastRawY - (at[1] + scroll.getHeight() - edge);
            int step = Math.round((above > 0 ? -above : below > 0 ? below : 0) / 6);
            if (step != 0) {
                scroll.scrollBy(0, step);
                update();
            }
            scroll.postOnAnimation(this);
        }
    };

    RowDragger(NestedScrollView scroll, ViewGroup list, int first, Listener listener) {
        this.scroll = scroll;
        this.list = list;
        this.first = first;
        this.listener = listener;
    }

    boolean isDragging() {
        return row != null;
    }

    @SuppressLint("ClickableViewAccessibility") // con TalkBack se mueve con las acciones de la fila
    void attach(View handle, final View target) {
        handle.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (row != null) return false;
                    start(target, event.getRawY());
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (row != target) return false;
                    lastRawY = event.getRawY();
                    update();
                    return true;
                case MotionEvent.ACTION_UP:
                    if (row == target) finish(true);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (row == target) finish(false);
                    return true;
                default:
                    return false;
            }
        });
    }

    private void start(View target, float rawY) {
        row = target;
        from = list.indexOfChild(target);
        to = from;
        startRawY = rawY;
        lastRawY = rawY;
        startScroll = scroll.getScrollY();
        row.setTranslationZ(8 * row.getResources().getDisplayMetrics().density);
        row.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        scroll.postOnAnimation(autoScroll);
    }

    private void update() {
        float move = lastRawY - startRawY + scroll.getScrollY() - startScroll;
        // No sale del tramo que se puede reordenar.
        View top = list.getChildAt(first);
        View bottom = list.getChildAt(list.getChildCount() - 1);
        move = Math.max(top.getTop() - row.getTop(), Math.min(bottom.getBottom() - row.getBottom(), move));
        row.setTranslationY(move);

        // Cambia de puesto al pasar la mitad de la fila vecina con el borde que va adelante.
        int target = from;
        for (int i = first; i < list.getChildCount(); i++) {
            View other = list.getChildAt(i);
            float middle = (other.getTop() + other.getBottom()) / 2f;
            if (i < from && row.getTop() + move < middle) {
                target = Math.min(target, i);
            } else if (i > from && row.getBottom() + move > middle) {
                target = i;
            }
        }
        if (target == to) return;
        to = target;
        row.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) row.getLayoutParams();
        int space = row.getHeight() + lp.topMargin + lp.bottomMargin;
        for (int i = first; i < list.getChildCount(); i++) {
            if (i == from) continue;
            int shift = i > from && i <= to ? -space : i < from && i >= to ? space : 0;
            list.getChildAt(i).animate().translationY(shift).setDuration(SHIFT_MS).start();
        }
    }

    private void finish(boolean keep) {
        scroll.removeCallbacks(autoScroll);
        row.setTranslationZ(0);
        for (int i = 0; i < list.getChildCount(); i++) {
            list.getChildAt(i).animate().cancel();
            list.getChildAt(i).setTranslationY(0);
        }
        row = null;
        listener.onDropped(from, keep ? to : from);
    }
}
