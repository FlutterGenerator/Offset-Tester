package com.BillionzGaming.OffsetTester;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    // Change these to your own links (the original ones are encrypted in the smali)
    private static final String YOUTUBE_URL = "https://www.youtube.com/@billionzgaming1";
    private static final String WEBSITE_URL = "https://www.billionzgaming.xyz/";
    private static final String TELEGRAM_URL = "https://t.me/+710R9dqJ3XUxNTI0";

    // Main theme color (borders, icons, texts)
    public int WHITE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        setContentView(R.layout.activity_main);
        View content = findViewById(android.R.id.content);
        if (content != null) content.setBackground(null);

        // start the mod menu
        Main.Start(this);

        WHITE = Color.parseColor("#99FFCC");
        Change(WHITE);

        // the 4 included blocks from main_layout.xml
        LinearLayout[] blocks = new LinearLayout[4];
        blocks[0] = (LinearLayout) findViewById(R.id.layout1);
        blocks[1] = (LinearLayout) findViewById(R.id.layout2);
        blocks[2] = (LinearLayout) findViewById(R.id.layout3);
        blocks[3] = (LinearLayout) findViewById(R.id.layout4);

        for (int i = 0; i < blocks.length; i++) {
            TextView subtitle = (TextView) blocks[i].findViewById(R.id.subtitle);
            TextView heading = (TextView) blocks[i].findViewById(R.id.textheading);
            final TextView textcode = (TextView) blocks[i].findViewById(R.id.textcode);
            final TextView btncopy = (TextView) blocks[i].findViewById(R.id.btncopy);
            LinearLayout codeBox = (LinearLayout) blocks[i].findViewById(R.id.main_layoutLinearLayout1);
            LinearLayout headerPill = (LinearLayout) blocks[i].findViewById(R.id.main_layoutLinearLayout2);
            View divider = blocks[i].findViewById(R.id.Viewid);

            RoundCorners(codeBox, WHITE);
            RoundTopCorners(headerPill, WHITE);

            subtitle.setTextColor(WHITE);
            heading.setTextColor(WHITE);
            textcode.setTextColor(WHITE);
            btncopy.setTextColor(WHITE);
            divider.setBackgroundColor(WHITE);

            switch (i) {
                case 0:
                    subtitle.setText("1. System Floating Window Permission (Add the below code in AndroidManifest.xml)\n\n"
                            + "[Note: You do not need to add this permission if you use the \"Without Overlay Permission\" code in the MainActivity of the game.]");
                    heading.setText("Floating Window");
                    textcode.setText("<uses-permission android:name=\"android.permission.SYSTEM_ALERT_WINDOW\"/>");
                    break;
                case 1:
                    subtitle.setText("2. Service of Mod Menu (Add the below code above the end of </application> tag in AndroidManifest.xml)");
                    heading.setText("Service");
                    textcode.setText("<service android:name=\"com.BillionzGaming.OffsetTester.Launcher\"\n"
                            + "android:enabled=\"true\"\n"
                            + "android:exported=\"false\"\n"
                            + "android:stopWithTask=\"true\" />");
                    break;
                case 2:
                    subtitle.setText("3. Mainactivity of Game (Search \"onCreate\" methods (Don't use quotes \" \") then paste the below code inside the onCreate method)\n\n"
                            + "• With Overlay Permission");
                    heading.setText("MainActivity");
                    textcode.setText("invoke-static {p0}, Lcom/BillionzGaming/OffsetTester/Main;->Start(Landroid/content/Context;)V");
                    break;
                case 3:
                    subtitle.setText("• Without Overlay Permission");
                    heading.setText("MainActivity");
                    textcode.setText("invoke-static {p0}, Lcom/BillionzGaming/OffsetTester/Main;->StartWithoutPermission(Landroid/content/Context;)V");
                    break;
            }

            // "Copy Code" button
            btncopy.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText(null, textcode.getText().toString()));

                    btncopy.setText("✓ Copied!");
                    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            btncopy.setText("❏ Copy Code");
                        }
                    }, 2000);

                    showToast("Text Copied To ClipBoard");
                }
            });
        }
    }

    // Applies one color to the title, icons and footer
    public void Change(int color) {
        RoundTopCorners((LinearLayout) findViewById(R.id.activity_mainLinearLayout1), color);
        ((TextView) findViewById(R.id.activity_mainTextView1)).setTextColor(color);

        RoundTopCorners((LinearLayout) findViewById(R.id.activity_mainLinearLayout2), color);
        ((ImageView) findViewById(R.id.YoutubeID)).setColorFilter(color, PorterDuff.Mode.SRC_IN);

        RoundTopCorners((LinearLayout) findViewById(R.id.activity_mainLinearLayout3), color);
        ((ImageView) findViewById(R.id.WebID)).setColorFilter(color, PorterDuff.Mode.SRC_IN);

        RoundTopCorners((LinearLayout) findViewById(R.id.activity_mainLinearLayout4), color);
        ((ImageView) findViewById(R.id.TelegramID)).setColorFilter(color, PorterDuff.Mode.SRC_IN);

        ((TextView) findViewById(R.id.activity_mainTextView2)).setTextColor(color);
    }

    // Code box: black fill, 2dp border, top corners 25dp, bottom corners 1dp
    public void RoundCorners(View view, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        float density = getResources().getDisplayMetrics().density;
        float top = 25 * density;
        float bottom = 1 * density;
        d.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
        d.setColor(0xFF000000);
        d.setStroke((int) (2 * density), strokeColor);
        view.setBackground(d);
    }

    // Pill: black fill, 2dp border, all corners 30dp
    public void RoundTopCorners(View view, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        float density = getResources().getDisplayMetrics().density;
        d.setCornerRadius(30 * density);
        d.setColor(0xFF000000);
        d.setStroke((int) (2 * density), strokeColor);
        view.setBackground(d);
    }

    // Toast: black background, dotted border and text in the theme color, like the original tool
    private void showToast(String msg) {
        Toast toast = Toast.makeText(this, msg, Toast.LENGTH_SHORT);
        try {
            float density = getResources().getDisplayMetrics().density;
            TextView tv = new TextView(this);
            tv.setText(msg);
            tv.setTextSize(16);
            tv.setTextColor(WHITE);
            int h = (int) (12 * density);
            int w = (int) (8 * density);
            tv.setPadding(h, w, h, w);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.RECTANGLE);
            d.setCornerRadius(6 * density);
            d.setColor(0xFF000000);
            d.setStroke((int) (2 * density), WHITE, 2 * density, 2 * density);
            tv.setBackground(d);
            toast.setView(tv);
            toast.setGravity(android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL, 0, (int) (65 * density));
        } catch (Throwable ignored) {
        }
        toast.show();
    }

    private void open(String url) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.setData(Uri.parse(url));
        startActivity(intent);
    }

    // android:onClick handlers from activity_main.xml
    public void Youtube(View view) {
        open(YOUTUBE_URL);
    }

    public void Website(View view) {
        open(WEBSITE_URL);
    }

    public void Telegram(View view) {
        open(TELEGRAM_URL);
    }
}
