package cc.inoki.bluetoothprofiletester;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * On-screen relative pointer pad: one-finger move, tap to left-click, two-finger vertical scroll.
 */
public class TouchpadView extends View {
    public interface Listener {
        void onMove(short dx, short dy);

        void onScroll(byte vertical);

        void onLeftClick();
    }

    private static final float MOVE_SCALE = 1.4f;
    private static final float SCROLL_THRESHOLD_PX = 24f;
    private static final float TAP_SLOP_PX = 18f;
    private static final long TAP_TIMEOUT_MS = 280L;

    @Nullable
    private Listener listener;
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();

    private float lastX;
    private float lastY;
    private float downX;
    private float downY;
    private float scrollRemainder;
    private long downTime;
    private boolean scrolling;
    private boolean moved;

    public TouchpadView(Context context) {
        super(context);
        init();
    }

    public TouchpadView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public TouchpadView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        fillPaint.setColor(0xFF263238);
        fillPaint.setStyle(Paint.Style.FILL);
        strokePaint.setColor(0xFF80CBC4);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(getResources().getDisplayMetrics().density * 2f);
        textPaint.setColor(0xB0FFFFFF);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(getResources().getDisplayMetrics().scaledDensity * 14f);
        setClickable(true);
    }

    public void setListener(@Nullable Listener listener) {
        this.listener = listener;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float inset = strokePaint.getStrokeWidth();
        bounds.set(inset, inset, getWidth() - inset, getHeight() - inset);
        canvas.drawRoundRect(bounds, 24f, 24f, fillPaint);
        canvas.drawRoundRect(bounds, 24f, 24f, strokePaint);
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        canvas.drawText("Swipe to move · Tap to click", cx, cy - 8f, textPaint);
        canvas.drawText("Two fingers to scroll", cx, cy + 20f, textPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (listener == null) {
            return super.onTouchEvent(event);
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = downX = event.getX();
                lastY = downY = event.getY();
                downTime = event.getEventTime();
                scrolling = false;
                moved = false;
                scrollRemainder = 0f;
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                scrolling = event.getPointerCount() >= 2;
                lastY = event.getY(0);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (scrolling || event.getPointerCount() >= 2) {
                    scrolling = true;
                    float y = event.getY(0);
                    float dy = lastY - y;
                    lastY = y;
                    scrollRemainder += dy / SCROLL_THRESHOLD_PX;
                    int ticks = (int) scrollRemainder;
                    if (ticks != 0) {
                        scrollRemainder -= ticks;
                        listener.onScroll((byte) MouseReport.clamp(ticks, MouseReport.WHEEL_MAX));
                    }
                } else {
                    float x = event.getX();
                    float y = event.getY();
                    float dxPx = x - lastX;
                    float dyPx = y - lastY;
                    lastX = x;
                    lastY = y;
                    if (Math.hypot(x - downX, y - downY) > TAP_SLOP_PX) {
                        moved = true;
                    }
                    if (moved) {
                        short dx = MouseReport.clamp(Math.round(dxPx * MOVE_SCALE), MouseReport.AXIS_MAX);
                        short dy = MouseReport.clamp(Math.round(dyPx * MOVE_SCALE), MouseReport.AXIS_MAX);
                        listener.onMove(dx, dy);
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                boolean tap = !scrolling && !moved
                        && event.getEventTime() - downTime <= TAP_TIMEOUT_MS
                        && Math.hypot(event.getX() - downX, event.getY() - downY) <= TAP_SLOP_PX;
                if (tap) {
                    listener.onLeftClick();
                }
                scrolling = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                scrolling = false;
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }
}
