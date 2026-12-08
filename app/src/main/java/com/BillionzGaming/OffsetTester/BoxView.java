package com.BillionzGaming.OffsetTester;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

//Floating box: library status + box settings
public class BoxView extends FrameLayout {
    public interface LibState {
        boolean isLoaded();
        String values(); //Values of Value Display Hooking, empty when nothing is shown
    }

    private static final int COLOR = Color.parseColor("#8CFFBD");
    private static final int DEFAULT_WIDTH = 220;  //dp
    private static final int DEFAULT_HEIGHT = 140; //dp
    private static final int DEFAULT_FPS = 1;
    private static final int DEFAULT_OPACITY = 100; //%
    private static final int MIN_WIDTH = 150;
    private static final int MIN_HEIGHT = 100;
    private static final int MIN_OPACITY = 20; //Box must stay visible

    private final SharedPreferences prefs;
    private final LibState libState;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final GradientDrawable background = new GradientDrawable();
    private final TextView status, values;
    private final ScrollView display;
    private final ScrollView settings;

    private WindowManager windowManager;
    private WindowManager.LayoutParams params;

    private int fps, boxHeight, boxWidth, opacity; //0 = DEFAULT
    private boolean libLoaded;
    private long lastCheck;

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            update();
            int rate = fps == 0 ? DEFAULT_FPS : fps;
            //Shown values are updated at least 5 times per second
            if (values.getVisibility() == VISIBLE) rate = Math.max(rate, 5);
            handler.postDelayed(this, 1000 / rate);
        }
    };
    public BoxView(Context context, LibState libState) {
        super(context);
        this.libState = libState;

        //Own file, so clearing the menu preferences does not reset the box
        prefs = context.getSharedPreferences("box_view", Context.MODE_PRIVATE);
        fps = prefs.getInt("fps", 0);
        boxHeight = prefs.getInt("height", 0);
        boxWidth = prefs.getInt("width", 0);
        opacity = prefs.getInt("opacity", 0);

        background.setColor(Color.parseColor("#99000000"));
        background.setCornerRadius(dp(20));
        background.setStroke(dp(2), COLOR);
        setBackgroundDrawable(background);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(4), dp(14), dp(12));
        addView(root, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        //********** Header: drag bar + settings button **********
        FrameLayout header = new FrameLayout(context);
        header.setOnTouchListener(dragListener());
        root.addView(header, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(34)));

        View handle = new View(context);
        GradientDrawable handleShape = new GradientDrawable();
        handleShape.setColor(COLOR);
        handleShape.setCornerRadius(dp(2));
        handle.setBackgroundDrawable(handleShape);
        LayoutParams handleParams = new LayoutParams(dp(100), dp(3), Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        handleParams.topMargin = dp(6);
        header.addView(handle, handleParams);

        final SettingsIcon icon = new SettingsIcon(context);
        header.addView(icon, new LayoutParams(dp(34), dp(34), Gravity.RIGHT));

        //********** Content **********
        FrameLayout content = new FrameLayout(context);
        root.addView(content, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        display = new ScrollView(context);
        content.addView(display);
        LinearLayout lines = new LinearLayout(context);
        lines.setOrientation(LinearLayout.VERTICAL);
        display.addView(lines);
        status = text("Lib Not Loaded", 22);
        lines.addView(status);
        values = text("", 13);
        values.setVisibility(GONE);
        lines.addView(values);

        settings = new ScrollView(context);
        settings.setVisibility(GONE);
        content.addView(settings);

        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        settings.addView(list);

        TextView title = text("Box Settings", 15);
        title.setTextColor(Color.BLACK);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(4), 0, dp(4));
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(COLOR);
        pill.setCornerRadius(dp(20));
        title.setBackgroundDrawable(pill);
        list.addView(title);

        addSlider(list, "Box FPS", "fps", fps, 60, 1);
        addSlider(list, "Box Height", "height", boxHeight, 500, MIN_HEIGHT);
        addSlider(list, "Box Width", "width", boxWidth, 500, MIN_WIDTH);
        addSlider(list, "Box Opacity", "opacity", opacity, 100, MIN_OPACITY);

        icon.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean open = settings.getVisibility() != VISIBLE;
                settings.setVisibility(open ? VISIBLE : GONE);
                display.setVisibility(open ? GONE : VISIBLE);
            }
        });

        applyOpacity();
    }

    //Add the box to the screen. type and flags must match the window of the menu
    public void show(WindowManager manager, int type, int flags, int x, int y) {
        if (getParent() != null) {
            return;
        }
        windowManager = manager;
        params = new WindowManager.LayoutParams(
                width(),
                height(),
                type,
                flags,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = x;
        params.y = y;
        try {
            windowManager.addView(this, params);
            handler.removeCallbacks(refresh);
            handler.post(refresh);
        } catch (WindowManager.BadTokenException |
                 IllegalStateException e) {
            windowManager = null;
            params = null;
            e.printStackTrace();
        }
    }
    public void destroy() {
        handler.removeCallbacks(refresh);

        WindowManager manager = windowManager;
        windowManager = null;

        if (manager != null && getParent() != null) {
            try {
                manager.removeViewImmediate(this);
            } catch (IllegalArgumentException |
                     IllegalStateException e) {
                e.printStackTrace();
            }
        }

        params = null;
    }
    private void update() {
        //Checking the library is not free, so do it once per second at most and stop after it is loaded
        long now = System.currentTimeMillis();
        if (!libLoaded && now - lastCheck >= 1000) {
            lastCheck = now;
            libLoaded = libState.isLoaded();
        }
        status.setText(libLoaded ? "Lib Loaded" : "Lib Not Loaded");
        String text = libState.values();
        boolean shown = text.length() > 0;
        values.setText(text);
        values.setVisibility(shown ? VISIBLE : GONE);
        status.setVisibility(shown ? GONE : VISIBLE);
        invalidate();
    }
    private void addSlider(LinearLayout list, final String name, final String key, int value,
                           int max, final int min) {
        final TextView label = text(label(name, value), 16);
        label.setPadding(0, dp(6), 0, 0);
        list.addView(label);

        SeekBar bar = new SeekBar(getContext());
        bar.setMax(max);
        bar.setProgress(value);
        bar.setPadding(dp(10), dp(8), dp(10), dp(8));
        styleSeek(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            private int current;

            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                current = progress == 0 ? 0 : Math.max(progress, min);
                label.setText(label(name, current));
                if (key.equals("fps")) {
                    fps = current;
                } else if (key.equals("opacity")) {
                    opacity = current;
                    applyOpacity();
                }
                prefs.edit().putInt(key, current).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                current = seekBar.getProgress();
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                //Resize after release, otherwise the slider moves under the finger
                if (key.equals("height")) {
                    boxHeight = current;
                    applySize();
                } else if (key.equals("width")) {
                    boxWidth = current;
                    applySize();
                } else if (key.equals("fps")) {
                    handler.removeCallbacks(refresh);
                    handler.post(refresh);
                }
            }
        });
        list.addView(bar);
    }

    private static String label(String name, int value) {
        return name + " -> " + (value == 0 ? "DEFAULT" : String.valueOf(value));
    }

    private TextView text(String value, int size) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(COLOR);
        return view;
    }

    private int width() {
        return dp(boxWidth == 0 ? DEFAULT_WIDTH : boxWidth);
    }

    private int height() {
        return dp(boxHeight == 0 ? DEFAULT_HEIGHT : boxHeight);
    }

    private void applySize() {
        if (windowManager != null && getParent() != null && params != null) {
            try {
                params.width = width();
                params.height = height();

                windowManager.updateViewLayout(this, params);
            } catch (IllegalArgumentException e) {
                e.printStackTrace();
            }
        }
    }

    private void applyOpacity() {
        setAlpha((opacity == 0 ? DEFAULT_OPACITY : opacity) / 100f);
    }

    private OnTouchListener dragListener() {
        return new OnTouchListener() {
            private float touchX, touchY;
            private int startX, startY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (params == null) return false;
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        touchX = event.getRawX();
                        touchY = event.getRawY();
                        startX = params.x;
                        startY = params.y;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        params.x = startX + (int) (event.getRawX() - touchX);
                        params.y = startY + (int) (event.getRawY() - touchY);
                        if (windowManager != null) {
                            windowManager.updateViewLayout(BoxView.this, params);
                        }
                        return true;
                    default:
                        return false;
                }
            }
        };
    }

    //Own track and thumb, so the host theme does not change the look
    private void styleSeek(SeekBar bar) {
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(Color.parseColor("#6A8F7A"));
        GradientDrawable trackFill = new GradientDrawable();
        trackFill.setColor(COLOR);
        android.graphics.drawable.LayerDrawable layers = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{trackBg,
                        new android.graphics.drawable.ClipDrawable(trackFill, Gravity.LEFT,
                                android.graphics.drawable.ClipDrawable.HORIZONTAL)});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        for (int i = 0; i < 2; i++) {
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                layers.setLayerHeight(i, dp(2));
                layers.setLayerGravity(i, Gravity.CENTER_VERTICAL | Gravity.FILL_HORIZONTAL);
            } else {
                layers.setLayerInset(i, 0, dp(9), 0, dp(9));
            }
        }
        int value = bar.getProgress();
        bar.setProgressDrawable(layers);
        //Force the new drawable to take the current value
        bar.setProgress(0);
        bar.setProgress(value);

        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(COLOR);
        thumb.setSize(dp(12), dp(12));
        bar.setThumb(thumb);
        bar.setThumbOffset(dp(6));
        bar.setPadding(dp(10), dp(8), dp(10), dp(8));
        bar.setMinimumHeight(dp(36));
        bar.setBackground(null);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            bar.setSplitTrack(false);
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    //Gear + document with a line across, drawn in code so no image resource is needed
    private class SettingsIcon extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        SettingsIcon(Context context) {
            super(context);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            paint.setColor(COLOR);

            //Gear, top left
            float gx = w * 0.36f, gy = h * 0.38f;
            path.reset();
            for (int i = 0; i < 32; i++) {
                double a = Math.PI * 2 * (i - 0.5) / 32;
                float r = w * (i % 4 < 2 ? 0.25f : 0.18f);
                float x = gx + (float) Math.cos(a) * r, y = gy + (float) Math.sin(a) * r;
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            path.close();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(w * 0.055f);
            canvas.drawPath(path, paint);
            canvas.drawCircle(gx, gy, w * 0.07f, paint);

            //Document with a folded corner, bottom right
            paint.setStyle(Paint.Style.FILL);
            path.reset();
            path.moveTo(w * 0.45f, h * 0.46f);
            path.lineTo(w * 0.72f, h * 0.46f);
            path.lineTo(w * 0.86f, h * 0.60f);
            path.lineTo(w * 0.86f, h * 0.90f);
            path.lineTo(w * 0.45f, h * 0.90f);
            path.close();
            canvas.drawPath(path, paint);
            paint.setColor(Color.BLACK);
            for (int i = 0; i < 3; i++) {
                float y = h * (0.65f + i * 0.08f);
                canvas.drawRect(w * 0.52f, y, w * (i == 2 ? 0.70f : 0.79f), y + h * 0.035f, paint);
            }

            //Line across, with a black edge so it stays visible over the icons
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(w * 0.13f);
            canvas.drawLine(w * 0.16f, h * 0.86f, w * 0.80f, h * 0.20f, paint);
            paint.setColor(COLOR);
            paint.setStrokeWidth(w * 0.06f);
            canvas.drawLine(w * 0.16f, h * 0.86f, w * 0.80f, h * 0.20f, paint);
        }
    }
}