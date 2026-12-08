//Please don't replace listeners with lambda!

package com.BillionzGaming.OffsetTester;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Window;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.method.PasswordTransformationMethod;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.text.Html;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.URLSpan;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.DigitsKeyListener;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.WebView;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.LinkedList;
import java.util.List;

import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.widget.RelativeLayout.ALIGN_PARENT_LEFT;
import static android.widget.RelativeLayout.ALIGN_PARENT_RIGHT;

public class Menu {
    public static Menu activeMenu;
    private TextView menuTitleView;
    private TextView deviceInfoView;
    private final Handler infoHandler = new Handler();
    //********** Here you can easly change the menu appearance **********//

    //region Variable
    public static final String TAG = "Mod_Menu"; //Tag for logcat

    int TEXT_COLOR = Color.parseColor("#8CFFBD");
    int TEXT_COLOR_2 = Color.parseColor("#8CFFBD");
    int BTN_COLOR = Color.parseColor("#000000");
    int MENU_BG_ALPHA = 140; //0-255, default menu opacity (about 55%)
    int MENU_BG_COLOR = Color.argb(MENU_BG_ALPHA, 0, 0, 0); //#AARRGGBB
    int MENU_FEATURE_BG_COLOR = Color.TRANSPARENT; //#AARRGGBB
    int MENU_WIDTH = 240;
    int MENU_HEIGHT = 210;
    int POS_X = 0;
    int POS_Y = 100;

    float MENU_CORNER = 22f;
    int ICON_SIZE = 70; //Change both width and height of image
    float ICON_ALPHA = 0.7f; //Transparent
    int ToggleON = Color.parseColor("#8CFFBD");
    int ToggleOFF = Color.parseColor("#4F7F63");
    int BtnON = Color.parseColor("#174D36");
    int BtnOFF = Color.parseColor("#30120F");
    int CategoryBG = Color.parseColor("#153326");
    int SeekBarColor = Color.parseColor("#8CFFBD");
    int SeekBarProgressColor = Color.parseColor("#8CFFBD");
    int CheckBoxColor = Color.parseColor("#8CFFBD");
    int RadioColor = Color.parseColor("#FFFFFF");
    String NumberTxtColor = "#8CFFBD";
    //********************************************************************//

    RelativeLayout mCollapsed, mRootContainer;
    LinearLayout mExpanded, mSettings;
    LinearLayout.LayoutParams scrlLLExpanded, scrlLL;
    WindowManager mWindowManager;
    WindowManager.LayoutParams vmParams;
    ImageView startimage;
    FrameLayout rootFrame;
    ScrollView scrollView;
    boolean overlayRequired;
    Context getContext;

    //Settings screen state (kept so the screen can be rebuilt when the theme changes)
    private static final int[] THEMES = new int[]{0xFF8CFFBD, 0xFF8CEBFF, 0xFFFFC58C};
    private final int[] seekProgress = new int[5]; //index = setting type, 0 = DEFAULT
    private boolean boxTouchDisabled = false, inputFocusDisabled = true;
    private int themeIndex = 0;
    private int menuAlpha = MENU_BG_ALPHA;
    private boolean infoLoopRunning = false;
    private TextView subTitleView, closeView, minimizeView;
    private View starView;
    private SeekBar menuOpacityBar, topScaleBar;

    private static final int DEFAULT_THEME = 0xFF8CFFBD;
    private static final String DEFAULT_LIB = "libil2cpp.so";

    //Pages of the settings screen: 0 = settings, 1 = Define Lib, 2 = Connect
    private LinearLayout pages, libPage, connectPage;
    private TextView pageHeading, libInfoView;
    private SeekBar pageBar;
    private int currentPage = 0;
    private String libName = DEFAULT_LIB;
    private String settingsTitle = "", libTitle = "", connectTitle = "";

    //initialize methods from the native library
    native void Init(Context context, TextView title, TextView subTitle);

    native String Icon();

    native String IconWebViewData();

    native String[] SettingsList(); //The three lists are in jni/Menu/Menu.h

    native String[] DefineLibList();

    native String[] ConnectList();

    native String[] ManualList();

    native String[] PatchList();

    native String[] HexList();

    //Hex for the ABI. The code is in Main.cpp
    native String HexCode(String type, String hexArm, String hexArm64, String abi);

    native String PatchOffset(String lib, String offset, String hex);

    native String RestoreOffset(String lib, String offset);

    //type: 0 Bool, 1 Int, 2 Float, 3 Long, 4 Double, 5 Short. kind: 0 Normal, 1 Static
    native String VoidHook(String lib, String offset, int type, int mode, String value, boolean enable);

    native String VoidCall(String lib, String offset, int action);

    native String VoidSet(int type, String lib, String offset, String value, boolean enable);

    native String VoidUpdateCall(int slot, String lib, String offset, int action);

    native String DisplayHook(String lib, String offset, int type, int row, boolean enable);

    native String DisplayEntry(int which, int type, int source, String lib, String offset, boolean enable);

    native String CallCounter(String lib, String offset, int action);

    native String ListClearHook(int slot, String lib, String offset, int action);

    native void ListClearAll();

    native void DisplayOption(int option, int value);

    native String DisplayText();

    native String HookOffset(String lib, String offset, int type, int kind, String value, boolean enable);

    //Field Hooking tab. mode = position of the Update Type slider, see FIELD_MODES. type: 0 Bool ... 11 Quaternion
    native String FieldHook(int engine, String lib, String offset, int mode, String arrayField, String arrayItem,
                            String classOffset, String classField, boolean enable);

    native String FieldSet(int type, String fieldOffset, String value, boolean enable);

    //kinds: letters of LINK_KINDS. a, b, c, d: the rows of the Link Classes page
    native String FieldLink(int engine, String lib, String kinds, String a, String b, String c, String d, boolean use);

    native void FieldLoop(int engine, boolean on);

    //Main screen: tab strip + one page per tab
    private LinearLayout mainPage, patchPage, tabStrip;
    private HorizontalScrollView tabScroll;
    private TextView tabHeading;
    private final List<String> tabNames = new LinkedList<String>();
    private int currentTab = 0, easyIndex = 0;
    private static final String ARCH_ARM = "armeabi-v7a", ARCH_ARM64 = "arm64-v8a",
            ARCH_X86 = "x86", ARCH_X64 = "x86_64";
    //Thumb is the second instruction set of armeabi-v7a
    private static final String ARCH_THUMB = "armeabi-v7a Thumb";
    private boolean thumbMode = false; //Easy Patcher. ARM after every start
    private boolean hexFromMenu = false; //The hex came from a table or preset, not typed by the user
    private Switch thumbSwitch;
    private String offsetValue = "", hexValue = "";
    private TextView hexRowValue, easyView;
    private boolean settingsOpen = false;

    //Offset Hooking tab. Type numbers are the same as in HookOffset() of Main.cpp
    private static final String[] HOOK_TYPES = {"Bool", "Int", "Float", "Long", "Double", "Short", "String",
            "Vector2", "Vector3", "Vector4", "Color", "Quaternion", "Void"};
    private final String[][] hookOffsets = new String[13][2], hookValues = new String[13][2];
    private final boolean[][] hookOn = new boolean[13][2];
    private int hookType = 0, hookTab = -1;
    private LinearLayout hookPage, hookBody, hookTabStrip;

    //Settings of a tab that hooks an Update method. engine is the number used by Main.cpp
    private final class Upd {
        final int engine;
        int mode = 0, linkType = 0;
        String update = "", arrayField = "", arrayItem = "", classOffset = "", classField = "";
        final String[][] links = new String[18][4];
        boolean hookOn = false, loopOn = false, linkOn = false;
        Runnable refresh;

        Upd(int engine) {
            this.engine = engine;
            for (String[] row : links) Arrays.fill(row, "");
        }
    }

    private final Upd fieldUpd = new Upd(0), voidUpd = new Upd(1), showUpd = new Upd(2), listUpd = new Upd(3);

    //Void Hooking tab. Types 0..11 as in Offset Hooking, 12 = Set Resolution, 13 = Call Static Void
    private static final int VOID_RESOLUTION = 12, VOID_CALL = 13;
    private static final String[] VOID_MODES = {"Void without Update", "Static Void", "Void with Update"};
    private final String[][] voidOffsets = new String[13][3], voidValues = new String[13][3];
    private final boolean[][] voidOn = new boolean[13][3];
    private String voidCallOffset = "", resolutionSize = "0,0";
    private boolean resolutionFull = false, voidCallOn = false;
    private final String[] updateCallOffsets = {"", ""};
    private final boolean[] updateCallOn = new boolean[2];
    private int voidMode = 0, voidType = 0, voidSub = 0, voidTab = -1;
    private LinearLayout voidView, voidBody;

    //Value Display Hooking tab. Types 0..11, 12 = Array, 13 = List
    private static final String[] SHOW_MODES = {"Display Values Without Update", "Display Static Values",
            "Display Values Using Update", "Display Values in List"};
    private static final String[] COUNTER_MODES = {"Normal Method", "One Param Method", "Multiple Params Method"};
    private final String[][] showHooks = new String[14][5];
    private final boolean[][] showHookOn = new boolean[14][5];
    private final String[][][] showReads = new String[2][14][2];
    private final boolean[][][] showReadOn = new boolean[2][14][2];
    private final String[] clearOffsets = {"", "", ""};
    private final int[] clearChoice = new int[3];
    private final boolean[] showOptions = new boolean[7];
    private int clearSlot = 0, manageChoice = 1, maxInstances = 0, counterMode = 0;
    private String counterOffset = "";
    private boolean counterOn = false, floatingBox = true;
    private int menuVisibility = View.VISIBLE;
    private int showMode = 0, showSub = 0, showTabIndex = -1;
    private LinearLayout showView, showBody;

    //Field Hooking tab
    private int fieldSub = 0, fieldTab = -1;
    private final String[] fieldOffsets = new String[12], fieldValues = new String[12];
    private final boolean[] fieldOn = new boolean[12];
    private LinearLayout fieldView, fieldBody, fieldTabStrip;

    {
        for (int t = 0; t < HOOK_TYPES.length; t++) {
            for (int k = 0; k < 2; k++) {
                hookOffsets[t][k] = "";
                hookValues[t][k] = hookDefault(t);
            }
        }
        for (int t = 0; t < voidOffsets.length; t++) {
            Arrays.fill(voidOffsets[t], "");
            Arrays.fill(voidValues[t], hookDefault(t));
        }
        for (String[] row : showHooks) Arrays.fill(row, "");
        for (String[][] which : showReads) for (String[] row : which) Arrays.fill(row, "");
        for (int t = 0; t < 12; t++) {
            fieldOffsets[t] = "";
            fieldValues[t] = hookDefault(t);
        }
    }


    //Here we write the code for our Menu
    // Reference: https://www.androidhive.info/2016/11/android-floating-widget-like-facebook-chat-head/
    private BoxView boxView;

    public Menu(Context context) {

        getContext = context;
        activeMenu = this;
        Preferences.context = context;
        applyColors(themePrefs().getInt("color", DEFAULT_THEME)); //Must run before any view is created
        libName = themePrefs().getString("lib", DEFAULT_LIB);
        floatingBox = themePrefs().getBoolean("floatingBox", true);
        Preferences.isExpanded = true; //Auto size vertically is on by default, like the original menu
        rootFrame = new FrameLayout(context); // Global markup
        rootFrame.setOnTouchListener(onTouchListener());
        mRootContainer = new RelativeLayout(context); // Markup on which two markups of the icon and the menu itself will be placed
        mCollapsed = new RelativeLayout(context); // Markup of the icon (when the menu is minimized)
        mCollapsed.setVisibility(View.VISIBLE);
        mCollapsed.setAlpha(ICON_ALPHA);

        //********** The box of the mod menu **********
        mExpanded = new LinearLayout(context); // Menu markup (when the menu is expanded)
        mExpanded.setVisibility(View.GONE);
        mExpanded.setOrientation(LinearLayout.VERTICAL);
        // mExpanded.setPadding(1, 1, 1, 1); //So borders would be visible
        mExpanded.setLayoutParams(new LinearLayout.LayoutParams(dp(MENU_WIDTH), WRAP_CONTENT));
        mExpanded.setBackground(menuBody(MENU_BG_ALPHA)); //Rounded mint border

        //********** The icon to open mod menu **********
        startimage = new ImageView(context);
        startimage.setLayoutParams(new RelativeLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
        int applyDimension = (int) TypedValue.applyDimension(1, ICON_SIZE, context.getResources().getDisplayMetrics()); //Icon size
        startimage.getLayoutParams().height = applyDimension;
        startimage.getLayoutParams().width = applyDimension;
        //startimage.requestLayout();
        startimage.setScaleType(ImageView.ScaleType.FIT_XY);
        byte[] decode = Base64.decode(Icon(), 0);
        startimage.setImageBitmap(BitmapFactory.decodeByteArray(decode, 0, decode.length));
        ((ViewGroup.MarginLayoutParams) startimage.getLayoutParams()).topMargin = convertDipToPixels(10);
        //Initialize event handlers for buttons, etc.
        startimage.setOnTouchListener(onTouchListener());
        startimage.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                mCollapsed.setVisibility(View.GONE);
                mExpanded.setVisibility(View.VISIBLE);
            }
        });

        //********** The icon in Webview to open mod menu **********
        WebView wView = new WebView(context); //Icon size width=\"50\" height=\"50\"
        wView.setLayoutParams(new RelativeLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
        int applyDimension2 = (int) TypedValue.applyDimension(1, ICON_SIZE, context.getResources().getDisplayMetrics()); //Icon size
        wView.getLayoutParams().height = applyDimension2;
        wView.getLayoutParams().width = applyDimension2;
        wView.loadData("<html>" +
                "<head></head>" +
                "<body style=\"margin: 0; padding: 0\">" +
                "<img src=\"" + IconWebViewData() + "\" width=\"" + ICON_SIZE + "\" height=\"" + ICON_SIZE + "\" >" +
                "</body>" +
                "</html>", "text/html", "utf-8");
        wView.setBackgroundColor(0x00000000); //Transparent
        wView.setAlpha(ICON_ALPHA);
        wView.setOnTouchListener(onTouchListener());

        //********** Settings icon **********
        StarView settings = new StarView(context);
        starView = settings;
        RelativeLayout.LayoutParams rlsettings = new RelativeLayout.LayoutParams(dp(28), dp(28));
        rlsettings.addRule(ALIGN_PARENT_RIGHT);
        rlsettings.rightMargin = dp(2);
        settings.setLayoutParams(rlsettings);
        settings.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showManualDialog();
            }
        });

        //********** Settings **********
        // Settings screen styled to match the supplied Billionz Gaming screenshot.
        mSettings = new LinearLayout(context);
        mSettings.setOrientation(LinearLayout.VERTICAL);
        mSettings.setPadding(dp(9), dp(2), dp(9), dp(8));
        buildScreenshotSettings(context);

        //********** Title **********
        RelativeLayout titleText = new RelativeLayout(context);
        titleText.setPadding(dp(8), dp(6), dp(10), dp(2));
        titleText.setVerticalGravity(16);

        TextView title = new TextView(context);
        menuTitleView = title;
        title.setTextColor(TEXT_COLOR);
        title.setTextSize(18.0f);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        RelativeLayout.LayoutParams rl = new RelativeLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        rl.addRule(RelativeLayout.CENTER_HORIZONTAL);
        title.setLayoutParams(rl);

        //********** Sub title **********
        TextView subTitle = new TextView(context);
        subTitle.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        subTitle.setMarqueeRepeatLimit(-1);
        subTitle.setSingleLine(true);
        subTitle.setSelected(true);
        subTitle.setTextColor(TEXT_COLOR);
        subTitle.setTextSize(9.0f);
        subTitle.setTypeface(Typeface.DEFAULT_BOLD);
        subTitle.setGravity(Gravity.CENTER);
        subTitle.setPadding(dp(8), 0, dp(8), dp(4));
        subTitleView = subTitle;

        //********** Main screen **********
        scrollView = new ScrollView(context);
        //Auto size. To set size manually, change the width and height example 500, 500
        scrlLL = new LinearLayout.LayoutParams(MATCH_PARENT, dp(MENU_HEIGHT));
        scrlLLExpanded = new LinearLayout.LayoutParams(mExpanded.getLayoutParams());
        scrlLLExpanded.weight = 1.0f;
        scrollView.setLayoutParams(Preferences.isExpanded ? scrlLLExpanded : scrlLL);
        scrollView.setBackgroundColor(MENU_FEATURE_BG_COLOR);
        buildPages();
        buildMainPage();

        //********** RelativeLayout for buttons **********
        RelativeLayout relativeLayout = new RelativeLayout(context);
        relativeLayout.setPadding(0, dp(2), 0, 0);

        //**********  Hide/Kill button **********
        RelativeLayout.LayoutParams lParamsHideBtn = new RelativeLayout.LayoutParams(dp(88), dp(46));
        lParamsHideBtn.addRule(ALIGN_PARENT_LEFT);

        TextView hideBtn = new TextView(context);
        hideBtn.setLayoutParams(lParamsHideBtn);
        hideBtn.setText("SETTING");
        hideBtn.setTextSize(13);
        hideBtn.setTypeface(Typeface.DEFAULT_BOLD);
        hideBtn.setGravity(Gravity.CENTER);
        hideBtn.setClickable(true);
        closeView = hideBtn;
        hideBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                setSettingsOpen(!settingsOpen);
            }
        });

        //********** Close button **********
        RelativeLayout.LayoutParams lParamsCloseBtn = new RelativeLayout.LayoutParams(dp(88), dp(46));
        lParamsCloseBtn.addRule(ALIGN_PARENT_RIGHT);

        TextView closeBtn = new TextView(context);
        closeBtn.setLayoutParams(lParamsCloseBtn);
        closeBtn.setText("MINIMIZE");
        closeBtn.setTextSize(13);
        closeBtn.setTypeface(Typeface.DEFAULT_BOLD);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setClickable(true);
        minimizeView = closeBtn;
        closeBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                mCollapsed.setVisibility(View.VISIBLE);
                mCollapsed.setAlpha(ICON_ALPHA);
                mExpanded.setVisibility(View.GONE);
            }
        });
        styleBottomButtons();

        //********** Adding view components **********
        mRootContainer.addView(mCollapsed);
        mRootContainer.addView(mExpanded);
        if (IconWebViewData() != null) {
            mCollapsed.addView(wView);
        } else {
            mCollapsed.addView(startimage);
        }
        titleText.addView(title);
        titleText.addView(settings);
        mExpanded.addView(titleText);
        mExpanded.addView(subTitle);
        scrollView.addView(mainPage);
        mExpanded.addView(tabScroll);
        mExpanded.addView(scrollView);
        relativeLayout.addView(hideBtn);
        relativeLayout.addView(closeBtn);
        mExpanded.addView(relativeLayout);

        Init(context, title, subTitle);
        menuToast("Modded by Billionz Gaming", Toast.LENGTH_LONG);
    }

    // ===================== Design helpers (Billionz Gaming look) =====================
    //Black toast with a dotted border in the theme color
    private void menuToast(CharSequence text, int length) {
        TextView view = new TextView(getContext);
        view.setText(text);
        view.setTextColor(TEXT_COLOR);
        view.setTextSize(15);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(7), dp(4), dp(7), dp(4));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.BLACK);
        shape.setCornerRadius(dp(8));
        shape.setStroke(dp(2), TEXT_COLOR, dp(2), dp(2));
        view.setBackground(shape);
        view.setLayerType(View.LAYER_TYPE_SOFTWARE, null); //Dotted lines on every device
        Toast toast = new Toast(getContext);
        toast.setView(view);
        toast.setDuration(length);
        toast.show();
    }

    private float dpf(float v) {
        return v * getContext.getResources().getDisplayMetrics().density;
    }

    //Border thickness, about 1.5dp
    private int strokePx() {
        return Math.max(2, (int) (dpf(1.5f) + 0.5f));
    }

    //Corner radii in dp: top-left, top-right, bottom-right, bottom-left
    private GradientDrawable shape(int fill, int stroke, float tl, float tr, float br, float bl) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadii(new float[]{dpf(tl), dpf(tl), dpf(tr), dpf(tr), dpf(br), dpf(br), dpf(bl), dpf(bl)});
        if (stroke != Color.TRANSPARENT) d.setStroke(strokePx(), stroke);
        return d;
    }

    private GradientDrawable roundShape(int fill, int stroke, float r) {
        return shape(fill, stroke, r, r, r, r);
    }

    //"Leaf" corners (two big, two small) used by the buttons and boxes of the original menu
    private GradientDrawable leafShape(int fill, int stroke) {
        return shape(fill, stroke, 16, 5, 16, 5);
    }

    private GradientDrawable menuBody(int alpha) {
        return roundShape(Color.argb(alpha, 0, 0, 0), TEXT_COLOR, 12);
    }

    private void styleBottomButtons() {
        if (closeView != null) {
            closeView.setTextColor(TEXT_COLOR);
            closeView.setBackground(shape(Color.BLACK, TEXT_COLOR, 5, 16, 5, 12));
        }
        if (minimizeView != null) {
            minimizeView.setTextColor(TEXT_COLOR);
            minimizeView.setBackground(shape(Color.BLACK, TEXT_COLOR, 16, 5, 12, 5));
        }
    }

    private TextView settingsText(String value, int size, boolean bold) {
        TextView t = new TextView(getContext);
        t.setText(value);
        t.setTextColor(TEXT_COLOR);
        t.setTextSize(size);
        t.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    //Black button with a mint border and leaf corners (ENTER, CHANGE THEME, Hide Menu)
    private TextView leafButton(String value, int size) {
        TextView t = new TextView(getContext);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(TEXT_COLOR);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        t.setBackground(leafShape(Color.BLACK, TEXT_COLOR));
        return t;
    }

    //Thin filled mint pill with black bold text ("Settings", "Menu")
    private void addSettingsHeading(String text) {
        TextView heading = new TextView(getContext);
        heading.setText(text);
        heading.setTextSize(10);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setTextColor(Color.BLACK);
        heading.setGravity(Gravity.CENTER);
        heading.setBackground(roundShape(TEXT_COLOR, Color.TRANSPARENT, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(19));
        lp.setMargins(0, dp(4), 0, dp(2));
        mSettings.addView(heading, lp);
    }

    //On: black pill with an outline, outlined knob. Off: green pill, filled knob
    private StateListDrawable switchThumb() {
        GradientDrawable on = new GradientDrawable();
        on.setShape(GradientDrawable.OVAL);
        on.setColor(Color.BLACK);
        on.setStroke(strokePx(), TEXT_COLOR);
        on.setSize(dp(20), dp(20));
        GradientDrawable off = new GradientDrawable();
        off.setShape(GradientDrawable.OVAL);
        off.setColor(TEXT_COLOR);
        off.setStroke(strokePx(), Color.BLACK);
        off.setSize(dp(20), dp(20));
        StateListDrawable list = new StateListDrawable();
        list.addState(new int[]{android.R.attr.state_checked}, on);
        list.addState(new int[]{}, off);
        return list;
    }

    private StateListDrawable switchTrack() {
        GradientDrawable on = roundShape(Color.BLACK, TEXT_COLOR, 10);
        on.setSize(dp(40), dp(20));
        //Darker, see-through version of the theme color
        GradientDrawable off = roundShape((TEXT_COLOR & 0x00FFFFFF) | 0xA6000000, Color.TRANSPARENT, 10);
        off.setSize(dp(40), dp(20));
        StateListDrawable list = new StateListDrawable();
        list.addState(new int[]{android.R.attr.state_checked}, on);
        list.addState(new int[]{}, off);
        return list;
    }

    private void styleSwitch(Switch sw) {
        sw.setThumbDrawable(switchThumb());
        sw.setTrackDrawable(switchTrack());
        sw.setSwitchMinWidth(dp(40));
        sw.setThumbTextPadding(0);
        sw.setTextOn("");
        sw.setTextOff("");
    }

    //Frame of a tab. The selected one has a second frame inside
    private Drawable tabFrame(boolean selected) {
        GradientDrawable outer = roundShape(Color.TRANSPARENT, TEXT_COLOR, 0);
        if (!selected) return outer;
        GradientDrawable inner = roundShape(Color.argb(90, 90, 90, 90), TEXT_COLOR, 0);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{outer, inner}) {
            @Override
            public boolean getPadding(Rect padding) {
                padding.set(0, 0, 0, 0);
                return false; //Keep the padding of the tab, the inset is only for the frame
            }
        };
        layers.setLayerInset(1, dp(3), dp(3), dp(3), dp(3));
        return layers;
    }

    private void addSettingSwitch(String text, boolean checked, CompoundButton.OnCheckedChangeListener listener) {
        Switch sw = new Switch(getContext);
        sw.setText(text);
        sw.setTextColor(TEXT_COLOR);
        sw.setTextSize(12);
        sw.setPadding(dp(2), 0, dp(2), 0);
        styleSwitch(sw);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(listener);
        mSettings.addView(sw, new LinearLayout.LayoutParams(MATCH_PARENT, dp(24)));
    }

    //Thin dark track, mint round thumb
    private SeekBar styledSeek() {
        SeekBar bar = new SeekBar(getContext);
        bar.setMax(100);

        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(Color.parseColor("#6A8F7A"));
        GradientDrawable trackFill = new GradientDrawable();
        trackFill.setColor(TEXT_COLOR);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{
                trackBg, new ClipDrawable(trackFill, Gravity.LEFT, ClipDrawable.HORIZONTAL)});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        //Fixed 2dp line, independent of the host theme's SeekBar height limits
        for (int i = 0; i < 2; i++) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                layers.setLayerHeight(i, dp(2));
                layers.setLayerGravity(i, Gravity.CENTER_VERTICAL | Gravity.FILL_HORIZONTAL);
            } else {
                layers.setLayerInset(i, 0, dp(9), 0, dp(9));
            }
        }
        bar.setProgressDrawable(layers);

        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(TEXT_COLOR);
        thumb.setSize(dp(12), dp(12));
        bar.setThumb(thumb);
        bar.setThumbOffset(dp(6));
        bar.setPadding(dp(6), 0, dp(6), 0);
        bar.setMinimumHeight(dp(24));
        bar.setBackground(null); //no theme ripple
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            bar.setSplitTrack(false); //no theme gap around the thumb
        }
        return bar;
    }

    private int defaultFor(int type) {
        if (type == 1) return 70; //icon size dp
        if (type == 2) return 70; //icon opacity %
        if (type == 4) return MENU_BG_ALPHA * 100 / 255; //menu opacity %
        return 0;
    }

    private int valueForProgress(int type, int progress, int min, int max) {
        if (progress == 0) return defaultFor(type);
        if (type == 3) return progress;
        return min + progress * (max - min) / 100;
    }

    //label may be null (the unlabeled bar under the "Settings" pill)
    private void bindSeek(final SeekBar bar, final TextView label, final String title,
                          final int min, final int max, final int type) {
        bar.setProgress(seekProgress[type]);
        if (type == 4) {
            if (label == null) topScaleBar = bar;
            else menuOpacityBar = bar;
        }
        if (label != null) {
            int p = seekProgress[type];
            label.setText(title + " -> " + (p == 0 ? "DEFAULT" : String.valueOf(valueForProgress(type, p, min, max))));
        }
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                seekProgress[type] = progress;
                int value = valueForProgress(type, progress, min, max);
                if (label != null) {
                    label.setText(title + " -> " + (progress == 0 ? "DEFAULT" : String.valueOf(value)));
                }
                if (fromUser) {
                    applySettingValue(type, value);
                    if (type == 4) {
                        SeekBar other = (seekBar == menuOpacityBar) ? topScaleBar : menuOpacityBar;
                        if (other != null) other.setProgress(progress);
                    }
                }
            }

            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
    }

    private void addSettingSeek(String title, int min, int max, int type) {
        LinearLayout block = new LinearLayout(getContext);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(dp(2), 0, dp(2), 0);
        TextView label = settingsText("", 12, false);
        block.addView(label, new LinearLayout.LayoutParams(MATCH_PARENT, dp(24)));
        SeekBar bar = styledSeek();
        bindSeek(bar, label, title, min, max, type);
        block.addView(bar, new LinearLayout.LayoutParams(MATCH_PARENT, dp(25)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.topMargin = dp(2);
        mSettings.addView(block, lp);
    }

    private void applySettingValue(int type, int value) {
        if (type == 1 && startimage != null) {
            int size = dp(value);
            ViewGroup.LayoutParams lp = startimage.getLayoutParams();
            if (lp != null) {
                lp.width = size;
                lp.height = size;
                startimage.setLayoutParams(lp);
            }
        } else if (type == 2 && mCollapsed != null) {
            ICON_ALPHA = value / 100f;
            mCollapsed.setAlpha(ICON_ALPHA);
        } else if (type == 3 && startimage != null) {
            startimage.setRotation(value * 3.6f);
        } else if (type == 4 && mExpanded != null) {
            menuAlpha = Math.max(10, Math.min(100, value)) * 255 / 100;
            mExpanded.setBackground(menuBody(menuAlpha));
        }
    }

    //Window focus is needed only while typing. Otherwise the game keeps the focus
    private void setWindowFocusable(boolean focusable) {
        if (vmParams == null || mWindowManager == null || rootFrame == null) return;
        if (focusable) vmParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        else vmParams.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        try {
            mWindowManager.updateViewLayout(rootFrame, vmParams);
        } catch (Exception ignored) {
        }
    }

    private void applyColors(int color) {
        TEXT_COLOR = color;
        TEXT_COLOR_2 = color;
        ToggleON = color;
        SeekBarColor = color;
        SeekBarProgressColor = color;
        CheckBoxColor = color;
        NumberTxtColor = String.format("#%06X", (0xFFFFFF & color));
    }

    private void applyTheme(int color) {
        int old = TEXT_COLOR;
        applyColors(color);
        if (menuTitleView != null) menuTitleView.setTextColor(color);
        if (subTitleView != null) subTitleView.setTextColor(color);
        if (starView != null) starView.invalidate();
        if (mExpanded != null) mExpanded.setBackground(menuBody(menuAlpha));
        styleBottomButtons();
        //Page header and the two extra pages have coloured backgrounds, so rebuild them
        if (mainPage != null) {
            fillPatchPage();
            showTab(currentTab);
        }
        if (pages != null) {
            stylePageHeader();
            fillLibPage();
            fillConnectPage();
        }
        mSettings.removeAllViews();
        buildScreenshotSettings(getContext);
    }

    private String titleDraft = "";

    //The items come from SettingsList() in Menu.h
    private void buildScreenshotSettings(Context context) {
        boolean firstCategory = true;
        for (String item : SettingsList()) {
            //Number_Type_Name_Min_Max, the number is optional
            String[] part = item.split("_");
            int id = 0, at = 0;
            if (part[0].matches("-?[0-9]+")) {
                id = Integer.parseInt(part[0]);
                at = 1;
            }
            String type = part[at];
            String name = part.length > at + 1 ? part[at + 1] : "";

            if (type.equals("Category")) {
                if (firstCategory) { //Shown in the page header above the page bar
                    firstCategory = false;
                    settingsTitle = name;
                } else {
                    addSettingsHeading(name);
                }
            } else if (type.equals("RichTextView")) {
                if (item.endsWith("DEVICE_INFO")) addDeviceInfoBox();
                else mSettings.addView(settingsText(item.substring(item.indexOf('_') + 1), 12, false));
            } else if (type.equals("Toggle")) {
                addSettingToggle(id, name);
            } else if (type.equals("InputText")) {
                addTitleRow(context, name);
            } else if (type.equals("SeekBar") && id <= -8 && id >= -11) {
                //-8..-11 are the setting types 1..4
                addSettingSeek(name, Integer.parseInt(part[at + 2]), Integer.parseInt(part[at + 3]), -id - 7);
            } else if (type.equals("Button")) {
                if (id == -12) addThemeRow(context, name);
                else addSettingButton(id, name);
            }
        }
    }

    private void addDeviceInfoBox() {
        deviceInfoView = settingsText("", 14, true);
        deviceInfoView.setGravity(Gravity.CENTER);
        deviceInfoView.setPadding(dp(4), dp(2), dp(4), dp(2));
        deviceInfoView.setBackground(roundShape(Color.argb(200, 0, 0, 0), TEXT_COLOR, 14));
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        infoLp.setMargins(dp(1), dp(1), dp(1), dp(1));
        mSettings.addView(deviceInfoView, infoLp);
        updateDeviceInfo();

    }

    private void addSettingToggle(final int id, final String name) {
        boolean checked = id == -3 ? Preferences.isExpanded
                : id == -4 ? boxTouchDisabled
                : id == -5 && inputFocusDisabled;
        addSettingSwitch(name, checked, new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                if (id == -3) {
                    Preferences.isExpanded = checked;
                    if (scrollView != null) scrollView.setLayoutParams(checked ? scrlLLExpanded : scrlLL);
                } else if (id == -4) {
                    boxTouchDisabled = checked;
                    updateBoxVisibility();
                } else if (id == -5) {
                    inputFocusDisabled = checked;
                    setWindowFocusable(!checked);
                }
            }
        });
    }

    private void addTitleRow(Context context, final String name) {
        //********** Change Title: outlined field + eye + ENTER **********
        LinearLayout titleRow = new LinearLayout(context);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setPadding(dp(7), dp(1), dp(1), dp(1));
        titleRow.setBackground(leafShape(Color.TRANSPARENT, TEXT_COLOR));

        LinearLayout field = new LinearLayout(context);
        field.setOrientation(LinearLayout.VERTICAL);
        field.addView(settingsText(name, 12, false), new LinearLayout.LayoutParams(MATCH_PARENT, dp(18)));

        LinearLayout inputRow = new LinearLayout(context);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        inputRow.addView(settingsText("->", 12, false), new LinearLayout.LayoutParams(WRAP_CONTENT, dp(18)));

        final TextView input = settingsText(titleDraft, 12, false);
        input.setSingleLine(true);
        input.setEllipsize(TextUtils.TruncateAt.END);
        input.setPadding(dp(5), 0, dp(2), 0);
        inputRow.addView(input, new LinearLayout.LayoutParams(0, dp(24), 1));
        field.addView(inputRow, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        titleRow.addView(field, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

        final EyeView eye = new EyeView(context);
        eye.setClickable(true);
        eye.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                eye.slashed = !eye.slashed;
                input.setTransformationMethod(eye.slashed ? PasswordTransformationMethod.getInstance() : null);
                eye.invalidate();
            }
        });
        titleRow.addView(eye, new LinearLayout.LayoutParams(dp(26), dp(26)));

        TextView enter = leafButton("ENTER", 13);
        LinearLayout.LayoutParams enterLp = new LinearLayout.LayoutParams(dp(86), MATCH_PARENT);
        enterLp.leftMargin = dp(6);
        titleRow.addView(enter, enterLp);
        enter.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showTextDialog(name, titleDraft, new TextResult() {
                    public void onText(String value) {
                        titleDraft = value;
                        input.setText(value);
                        if (menuTitleView != null) menuTitleView.setText(value);
                    }
                });
            }
        });
        LinearLayout.LayoutParams titleRowLp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(52));
        titleRowLp.topMargin = dp(6);
        mSettings.addView(titleRow, titleRowLp);

    }

    private void addThemeRow(Context context, String name) {
        //********** Change Theme **********
        LinearLayout themeRow = new LinearLayout(context);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        themeRow.setGravity(Gravity.CENTER_VERTICAL);
        themeRow.setPadding(dp(7), dp(1), dp(1), dp(1));
        themeRow.setBackground(leafShape(Color.TRANSPARENT, TEXT_COLOR));

        LinearLayout themeInfo = new LinearLayout(context);
        themeInfo.setOrientation(LinearLayout.VERTICAL);
        themeInfo.addView(settingsText(name, 12, false), new LinearLayout.LayoutParams(MATCH_PARENT, dp(22)));
        LinearLayout swatchRow = new LinearLayout(context);
        swatchRow.setOrientation(LinearLayout.HORIZONTAL);
        swatchRow.setGravity(Gravity.CENTER_VERTICAL);
        View swatch = new View(context);
        swatch.setBackground(roundShape(TEXT_COLOR, Color.TRANSPARENT, 3));
        swatchRow.addView(swatch, new LinearLayout.LayoutParams(dp(20), dp(20)));
        TextView hex = settingsText(String.format("#%06X", (0xFFFFFF & TEXT_COLOR)), 12, false);
        LinearLayout.LayoutParams hexLp = new LinearLayout.LayoutParams(WRAP_CONTENT, dp(22));
        hexLp.leftMargin = dp(8);
        swatchRow.addView(hex, hexLp);
        themeInfo.addView(swatchRow, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        themeRow.addView(themeInfo, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

        TextView theme = leafButton(name.toUpperCase(Locale.US).replace(" ", "\n"), 13);
        LinearLayout.LayoutParams themeLp = new LinearLayout.LayoutParams(dp(87), MATCH_PARENT);
        themeLp.leftMargin = dp(6);
        themeRow.addView(theme, themeLp);
        theme.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showThemeDialog();
            }
        });
        LinearLayout.LayoutParams themeRowLp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(60));
        themeRowLp.topMargin = dp(8);
        mSettings.addView(themeRow, themeRowLp);

    }

    private void addSettingButton(final int id, String name) {
        TextView button = leafButton(name, 14);
        button.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (id == -13) {
                    mCollapsed.setVisibility(View.VISIBLE);
                    mCollapsed.setAlpha(ICON_ALPHA);
                    mExpanded.setVisibility(View.GONE);
                } else if (id == -14) {
                    killMenu();
                }
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(43));
        lp.topMargin = dp(id == -13 ? 12 : 5);
        mSettings.addView(button, lp);
    }

    //Date / time / battery box. One loop for the whole life of the menu
    private void updateDeviceInfo() {
        if (infoLoopRunning) return;
        infoLoopRunning = true;
        infoHandler.post(new Runnable() {
            @Override
            public void run() {
                if (deviceInfoView != null) {
                    Intent battery = getContext.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                    int level = battery != null ? battery.getIntExtra("level", -1) : -1;
                    String batteryText = level >= 0 ? level + "%" : "N/A";
                    Date now = new Date();
                    String date = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(now);
                    String time = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(now);
                    String cal = "\uD83D\uDCC5", clock = "\uD83D\uDD52", bat = "\uD83D\uDD0B";
                    deviceInfoView.setText(cal + " DATE : " + date + " " + cal + "\n"
                            + clock + " TIME : " + time + " " + clock + "\n"
                            + bat + " BATTERY : " + batteryText + " " + bat);
                }
                if (infoLoopRunning) infoHandler.postDelayed(this, 1000);
            }
        });
    }

    private static int dpStatic(Context context, int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }

    private void ShowBox() {
        if (boxView != null) {
            boxView.destroy();
            boxView = null;
        }
        if (mWindowManager == null || vmParams == null) {
            return;
        }
        boxView = new BoxView(getContext, new BoxView.LibState() {
            @Override
            public boolean isLoaded() {
                return isLibMapped(libName);
            }
            @Override
            public String values() {
                return DisplayText();
            }
        });
        boxView.show(
                mWindowManager,
                vmParams.type,
                vmParams.flags,
                POS_X,
                POS_Y + dp(250)
        );
        updateBoxVisibility();
    }

    public void ShowMenu() {
        if (rootFrame == null || mRootContainer == null) {
            return;
        }
        if (mRootContainer.getParent() == null) {
            rootFrame.addView(mRootContainer);
        }
        ShowBox();
    }

    @SuppressLint("WrongConstant")
    public void SetWindowManagerWindowService() {
        //Variable to check later if the phone supports Draw over other apps permission
        int iparams = Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O ? 2038 : 2002;
        vmParams = new WindowManager.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, iparams, 8, -3);
        //params = new WindowManager.LayoutParams(WindowManager.LayoutParams.LAST_APPLICATION_WINDOW, 8, -3);
        vmParams.gravity = 51;
        vmParams.x = POS_X;
        vmParams.y = POS_Y;

        mWindowManager = (WindowManager) getContext.getSystemService(getContext.WINDOW_SERVICE);
        mWindowManager.addView(rootFrame, vmParams);

        overlayRequired = true;
    }

    @SuppressLint("WrongConstant")
    public void SetWindowManagerActivity() {
        vmParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                POS_X,
                POS_Y,
                WindowManager.LayoutParams.TYPE_APPLICATION,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_OVERSCAN |
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN |
                        WindowManager.LayoutParams.FLAG_SPLIT_TOUCH,
                PixelFormat.TRANSPARENT
        );
        vmParams.gravity = Gravity.TOP | Gravity.LEFT;
        vmParams.x = POS_X;
        vmParams.y = POS_Y;
        mWindowManager = (WindowManager)
                getContext.getSystemService(Context.WINDOW_SERVICE);
        if (rootFrame != null && rootFrame.getParent() == null) {
            try {
                mWindowManager.addView(rootFrame, vmParams);
            } catch (WindowManager.BadTokenException |
                     IllegalStateException e) {
                e.printStackTrace();
            }
        }
    }

    private View.OnTouchListener onTouchListener() {
        return new View.OnTouchListener() {
            final View collapsedView = mCollapsed;
            final View expandedView = mExpanded;
            private float initialTouchX, initialTouchY;
            private int initialX, initialY;

            public boolean onTouch(View view, MotionEvent motionEvent) {
                switch (motionEvent.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = vmParams.x;
                        initialY = vmParams.y;
                        initialTouchX = motionEvent.getRawX();
                        initialTouchY = motionEvent.getRawY();
                        return true;
                    case MotionEvent.ACTION_UP:
                        int rawX = (int) (motionEvent.getRawX() - initialTouchX);
                        int rawY = (int) (motionEvent.getRawY() - initialTouchY);
                        mExpanded.setAlpha(1f);
                        mCollapsed.setAlpha(1f);
                        //The check for Xdiff <10 && YDiff< 10 because sometime elements moves a little while clicking.
                        //So that is click event.
                        if (rawX < 10 && rawY < 10 && isViewCollapsed()) {
                            //When user clicks on the image view of the collapsed layout,
                            //visibility of the collapsed layout will be changed to "View.GONE"
                            //and expanded view will become visible.
                            try {
                                collapsedView.setVisibility(View.GONE);
                                expandedView.setVisibility(View.VISIBLE);
                            } catch (NullPointerException e) {

                            }
                        }
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        mExpanded.setAlpha(0.5f);
                        mCollapsed.setAlpha(0.5f);
                        //Calculate the X and Y coordinates of the view.
                        vmParams.x = initialX + ((int) (motionEvent.getRawX() - initialTouchX));
                        vmParams.y = initialY + ((int) (motionEvent.getRawY() - initialTouchY));
                        //Update the layout with new X & Y coordinate
                        mWindowManager.updateViewLayout(rootFrame, vmParams);
                        return true;
                    default:
                        return false;
                }
            }
        };
    }

    private boolean isViewCollapsed() {
        return rootFrame == null || mCollapsed.getVisibility() == View.VISIBLE;
    }

    //For our image a little converter
    private int convertDipToPixels(int i) {
        return (int) ((((float) i) * getContext.getResources().getDisplayMetrics().density) + 0.5f);
    }

    private int dp(int i) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, (float) i, getContext.getResources().getDisplayMetrics());
    }

    //The box is shown only when the menu is shown AND the user did not turn it off
    private void updateBoxVisibility() {
        if (boxView == null) return;
        boolean show = menuVisibility == View.VISIBLE && floatingBox && !boxTouchDisabled;
        boxView.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    //Launcher calls this every second, so it must not turn the floating box on by itself
    public void setVisibility(int view) {
        menuVisibility = view;
        updateBoxVisibility();
        if (rootFrame != null) {
            rootFrame.setVisibility(view);
        }
    }

    public void onDestroy() {
        infoHandler.removeCallbacksAndMessages(null);
        infoLoopRunning = false;
        if (boxView != null) {
            boxView.destroy();
            boxView = null;
        }
        removeWindow();
    }

    private void removeWindow() {
        if (rootFrame != null && mWindowManager != null
                && rootFrame.getParent() != null) {
            try {
                mWindowManager.removeViewImmediate(rootFrame);
            } catch (IllegalArgumentException |
                     IllegalStateException e) {
                e.printStackTrace();
            }
        }
    }

    private void killMenu() {
        menuToast("Menu killed", Toast.LENGTH_LONG);
        infoHandler.removeCallbacksAndMessages(null);
        infoLoopRunning = false;
        if (boxView != null) {
            boxView.destroy();
            boxView = null;
        }
        removeWindow();
    }

    // ===================== Main screen: tabs and Offset Patching =====================
    private void setSettingsOpen(boolean open) {
        settingsOpen = open;
        scrollView.removeAllViews();
        scrollView.addView(open ? pages : mainPage);
        tabScroll.setVisibility(open ? View.GONE : View.VISIBLE);
        closeView.setText(open ? "CLOSE" : "SETTING");
        scrollView.scrollTo(0, 0);
    }

    private void buildMainPage() {
        tabScroll = new HorizontalScrollView(getContext);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setLayoutParams(new LinearLayout.LayoutParams(dp(MENU_WIDTH), WRAP_CONTENT));
        tabStrip = new LinearLayout(getContext);
        tabScroll.addView(tabStrip);

        mainPage = column();
        tabHeading = new TextView(getContext);
        tabHeading.setTextSize(11);
        tabHeading.setTypeface(Typeface.DEFAULT_BOLD);
        tabHeading.setTextColor(Color.BLACK);
        tabHeading.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams headingLp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(19));
        headingLp.setMargins(dp(9), dp(3), dp(9), dp(2));
        mainPage.addView(tabHeading, headingLp);

        patchPage = column();
        patchPage.setPadding(dp(5), 0, dp(5), dp(4));
        mainPage.addView(patchPage);

        fillPatchPage();
        showTab(currentTab);
    }

    private void showTab(int tab) {
        boolean changed = tab != currentTab;
        currentTab = tab;
        tabHeading.setText(tab == hookTab ? "Normal Offset Hooking" : tabNames.get(tab));
        tabHeading.setBackground(roundShape(TEXT_COLOR, Color.TRANSPARENT, 10));
        for (int i = 0; i < tabStrip.getChildCount(); i++) {
            TextView t = (TextView) tabStrip.getChildAt(i);
            t.setTextColor(TEXT_COLOR);
            Drawable frame = tabFrame(i == tab);
            t.setBackground(frame);
        }
        for (int i = 0; i < patchPage.getChildCount(); i++) {
            //Child 0 is the patching screen, child 1 is Offset Hooking
            //Child 2 is Field Hooking, 3 Void Hooking, 4 Value Display Hooking
            boolean show = i == 0 ? tab == 0 : i == 1 ? tab == hookTab : i == 2 ? tab == fieldTab
                    : i == 3 ? tab == voidTab : tab == showTabIndex;
            patchPage.getChildAt(i).setVisibility(show ? View.VISIBLE : View.GONE);
        }
        if (tab == hookTab && hookBody != null) showHookType(hookType);
        if (tab == fieldTab && fieldBody != null) showFieldPage(fieldSub);
        if (tab == voidTab && voidBody != null) showVoidPage();
        if (tab == showTabIndex && showBody != null) showDisplayPage();
        if (changed && scrollView != null) scrollView.scrollTo(0, 0);
    }

    //The items come from PatchList() in Main.cpp
    private void fillPatchPage() {
        tabStrip.removeAllViews();
        tabNames.clear();
        hookTab = -1;
        fieldTab = -1;
        voidTab = -1;
        showTabIndex = -1;
        patchPage.removeAllViews();

        LinearLayout patcher = column();
        LinearLayout actions = null;
        for (String item : PatchList()) {
            final String name = item.substring(item.lastIndexOf('_') + 1);
            if (item.startsWith("Tab_")) {
                if (name.equals("Offset Hooking")) hookTab = tabNames.size();
                if (name.equals("Field Hooking")) fieldTab = tabNames.size();
                if (name.equals("Void Hooking")) voidTab = tabNames.size();
                if (name.equals("Value Display Hooking")) showTabIndex = tabNames.size();
                addTab(name);
            } else if (item.startsWith("-30_")) {
                addValueRow(patcher, name, true);
            } else if (item.startsWith("-31_")) {
                addValueRow(patcher, name, false);
            } else if (item.startsWith("-32_")) {
                addEasyPatcher(patcher, name);
            } else if (item.startsWith("-33_") || item.startsWith("-34_")) {
                if (actions == null) {
                    actions = new LinearLayout(getContext);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(46));
                    lp.topMargin = dp(8);
                    patcher.addView(actions, lp);
                }
                final boolean patch = item.startsWith("-33_");
                TextView button = leafButton(name, 13);
                button.setBackground(roundShape(Color.BLACK, TEXT_COLOR, 23));
                button.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        runPatch(patch);
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1);
                lp.setMargins(dp(3), 0, dp(3), 0);
                actions.addView(button, lp);
            } else if (item.startsWith("-35_")) {
                addPageButton(patcher, name, 8, new View.OnClickListener() {
                    public void onClick(View v) {
                        showArchDialog(null);
                    }
                });
            }
        }
        patchPage.addView(patcher);
        hookPage = buildHookPage();
        patchPage.addView(hookPage);
        fieldView = buildFieldPage();
        patchPage.addView(fieldView);
        voidView = buildVoidPage();
        patchPage.addView(voidView);
        showView = buildShowPage();
        patchPage.addView(showView);
    }

    // ===================== Field Hooking tab =====================
    //Update types in the order of the slider. The number is the mode of FieldHook() in Main.cpp
    private static final String[] FIELD_MODES = {"Normal Update Method", "Update (One Parameter)", "Update + Array[]",
            "Update + List<>", "Update (Uses 1st Param)", "Disable Update Method", "Static Method", "Static Class Update"};
    private static final String[] FIELD_HINTS = {
            "Suitable for methods with no parameters, for example void Update().",
            "Good for methods with just one parameter, like void Update(float dt).",
            "Use this method when you want to use the instance fields of every object inside an array field of the class.",
            "Use this method when you want to use the instance fields of every object inside a List<> field of the class.",
            "Works well with one parameter, but the instance is taken from the 1st parameter and not from this.",
            "Useful for methods with multiple parameters. The original method is not called, it only gives the instance.",
            "Suitable for static methods that return an instance, like static Camera get_main().",
            "Creates an instance manually using the class offset and the offset of the static field that holds the instance."};

    private LinearLayout buildFieldPage() {
        LinearLayout page = column();
        HorizontalScrollView strip = new HorizontalScrollView(getContext);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setBackground(roundShape(Color.TRANSPARENT, TEXT_COLOR, 8));
        fieldTabStrip = new LinearLayout(getContext);
        strip.addView(fieldTabStrip);
        //0 Hook Update Offset, 1 Link Classes, then one tab for each data type (Void is not a field)
        for (int i = 0; i < 14; i++) {
            final int index = i;
            String label = i == 0 ? "Hook Update\nOffset" : i == 1 ? "Link\nClasses" : hookTabLabel(i - 2);
            TextView tab = settingsText(label, 12, true);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(8), 0, dp(8), 0);
            tab.setMinWidth(dp(72));
            tab.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    showFieldPage(index);
                }
            });
            fieldTabStrip.addView(tab, new LinearLayout.LayoutParams(WRAP_CONTENT, dp(42)));
        }
        LinearLayout.LayoutParams stripLp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        stripLp.topMargin = dp(4);
        page.addView(strip, stripLp);
        fieldBody = column();
        page.addView(fieldBody);
        showFieldPage(fieldSub);
        return page;
    }

    private void showFieldPage(int sub) {
        fieldSub = sub;
        for (int i = 0; i < fieldTabStrip.getChildCount(); i++) {
            TextView t = (TextView) fieldTabStrip.getChildAt(i);
            t.setTextColor(TEXT_COLOR);
            t.setBackground(tabFrame(i == sub));
        }
        fieldBody.removeAllViews();
        fieldUpd.refresh = new Runnable() {
            public void run() {
                showFieldPage(fieldSub);
            }
        };
        if (sub == 0) buildFieldUpdate(fieldUpd, fieldBody, true);
        else if (sub == 1) buildFieldLink(fieldUpd, fieldBody);
        else buildFieldType(fieldBody, sub - 2);
    }

    //Small text under a pill. It can use more than one line
    private TextView fieldNote(String text) {
        TextView note = settingsText(text, 11, false);
        note.setGravity(Gravity.CENTER_VERTICAL);
        note.setPadding(dp(8), dp(2), dp(8), dp(2));
        return note;
    }

    //which: 0 update offset, 1 array/list field, 2 array/list normal offset, 3 class offset, 4 class field offset
    private TextResult fieldText(final Upd c, final int which) {
        return new TextResult() {
            public void onText(String text) {
                if (which == 0) c.update = text;
                else if (which == 1) c.arrayField = text;
                else if (which == 2) c.arrayItem = text;
                else if (which == 3) c.classOffset = text;
                else c.classField = text;
                if (c.hookOn) reapplyFieldHook(c);
            }
        };
    }

    private void fillFieldRows(final Upd c, LinearLayout rows) {
        if (c.mode == 7) {
            addEditableRow(rows, "Write Class Offset", c.classOffset, fieldText(c, 3));
            addEditableRow(rows, "Class Field Offset", c.classField, fieldText(c, 4));
            return;
        }
        addEditableRow(rows, c.mode == 6 ? "Write Static Offset" : "Write Update Offset", c.update, fieldText(c, 0));
        if (c.mode == 2 || c.mode == 3) {
            String kind = c.mode == 3 ? "List" : "Array";
            addEditableRow(rows, "Write " + kind + " Field Offset", c.arrayField, fieldText(c, 1));
            addEditableRow(rows, "Write " + kind + " Normal Offset", c.arrayItem, fieldText(c, 2));
        }
    }

    private void buildFieldUpdate(final Upd c, LinearLayout body, boolean withLoop) {
        body.addView(hookPill("Hook Update Offset"));

        final TextView typeText = settingsText("", 13, false);
        typeText.setPadding(dp(8), dp(2), dp(8), 0);
        final TextView hintText = fieldNote("");
        final LinearLayout rows = column();
        final Runnable fill = new Runnable() {
            public void run() {
                typeText.setText(Html.fromHtml("<b>Update Type -&gt;</b> " + TextUtils.htmlEncode(FIELD_MODES[c.mode])));
                hintText.setText(FIELD_HINTS[c.mode]);
                rows.removeAllViews();
                fillFieldRows(c, rows);
            }
        };
        fill.run();

        SeekBar slider = styledSeek();
        slider.setMax(FIELD_MODES.length - 1);
        slider.setProgress(c.mode);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            slider.setProgressTintList(ColorStateList.valueOf(TEXT_COLOR));
            slider.setThumbTintList(ColorStateList.valueOf(TEXT_COLOR));
        }
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser || progress == c.mode) return;
                c.mode = progress;
                fill.run();
            }

            public void onStartTrackingTouch(SeekBar bar) {
            }

            public void onStopTrackingTouch(SeekBar bar) {
                if (c.hookOn) reapplyFieldHook(c);
            }
        });

        body.addView(typeText, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        body.addView(slider, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        body.addView(hintText, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        body.addView(rows);

        final Switch hookSwitch = hookSwitch("Hook Offset");
        hookSwitch.setChecked(c.hookOn);
        hookSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton button, boolean on) {
                if (on == c.hookOn) return; //set by the code below
                boolean ok = applyFieldHook(c, on, true);
                c.hookOn = on && ok;
                if (on && !ok) button.setChecked(false);
            }
        });
        body.addView(hookSwitch, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        if (!withLoop) return;
        body.addView(hookPill("Loop Instance"));
        body.addView(fieldNote(c.engine == 2 ? "Keeps showing the values of the first instance."
                : "Stores the instance and uses it in every frame. When it is off the work is done once after each change."));
        Switch loopSwitch = hookSwitch("Loop Instance");
        loopSwitch.setChecked(c.loopOn);
        loopSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton button, boolean on) {
                c.loopOn = on;
                FieldLoop(c.engine, on);
            }
        });
        body.addView(loopSwitch, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    //true when the hook is set or removed
    private boolean applyFieldHook(Upd c, boolean enable, boolean showToast) {
        if (enable && c.mode != 7 && c.update.length() == 0) {
            menuToast("Write the offset first", Toast.LENGTH_SHORT);
            return false;
        }
        String result = FieldHook(c.engine, libName, c.update, c.mode, c.arrayField, c.arrayItem,
                c.classOffset, c.classField, enable);
        if (showToast) menuToast(result, Toast.LENGTH_SHORT);
        return result.equals("Hook set") || result.equals("Hook removed");
    }

    //An offset or the update type changed while the hook is on: set the hook again
    private void reapplyFieldHook(Upd c) {
        applyFieldHook(c, false, false);
        c.hookOn = applyFieldHook(c, true, true);
        if (!c.hookOn) {
            rootFrame.post(c.refresh);
        }
    }

    //Link Classes. One letter per class: F field, N normal offset (a method), S static method, C static class. A Array, L List<>
    private static final String[] LINK_KINDS = {"FFF", "FNN", "FFN", "FNF", "NNN", "NFF", "NNF", "NFN",
            "SFF", "SFN", "SNN", "SNF", "CFF", "CFN", "CNN", "CNF", "A", "L"};

    private static String linkWord(char kind, boolean title) {
        switch (kind) {
            case 'F': return "Field";
            case 'N': return "Normal";
            case 'S': return title ? "Static Offset" : "Static";
            case 'C': return "Static Class";
            case 'A': return "Array";
            default: return "List";
        }
    }

    //"Field/Normal/Normal"
    private static String linkName(int type) {
        String kinds = LINK_KINDS[type];
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < kinds.length(); i++) {
            if (i > 0) name.append('/');
            name.append(linkWord(kinds.charAt(i), false));
        }
        return name.toString();
    }

    //"Field + Normal + Normal"
    private static String linkTitle(int type) {
        String kinds = LINK_KINDS[type];
        if (kinds.equals("FFF")) return "Field Offsets";
        if (kinds.equals("NNN")) return "Normal Offsets";
        StringBuilder title = new StringBuilder();
        for (int i = 0; i < kinds.length(); i++) {
            if (i > 0) title.append(" + ");
            title.append(linkWord(kinds.charAt(i), true));
        }
        return title.toString();
    }

    private TextResult linkText(final Upd c, final int slot) {
        return new TextResult() {
            public void onText(String text) {
                c.links[c.linkType][slot] = text;
                if (c.linkOn) reapplyFieldLink(c);
            }
        };
    }

    //The rows depend on the link type. The slot is the number the native side expects (see linkOffs in Main.cpp)
    private void fillLinkRows(Upd c, LinearLayout rows) {
        String kinds = LINK_KINDS[c.linkType];
        if (kinds.length() == 1) {
            String word = kinds.equals("L") ? "List" : "Array";
            rows.addView(fieldNote(kinds.equals("L") ? "Either Use Field List<> or Normal List<>." : "Either Use Field Array[] or Normal Array[]."));
            addEditableRow(rows, "Write " + word + " Field Offset", c.links[c.linkType][0], linkText(c, 0));
            addEditableRow(rows, "Write " + word + " Normal Offset", c.links[c.linkType][1], linkText(c, 1));
            return;
        }
        rows.addView(hookPill(linkTitle(c.linkType)));
        char start = kinds.charAt(0);
        int pos = 0, slot = 0;
        if (start == 'C') {
            addEditableRow(rows, "Write Static Class Offset", c.links[c.linkType][0], linkText(c, 0));
            addEditableRow(rows, "Write Static Class Field", c.links[c.linkType][1], linkText(c, 1));
            pos = 1;
            slot = 2;
        } else if (start == 'S') {
            addEditableRow(rows, "Write Static Class1 Offset", c.links[c.linkType][0], linkText(c, 0));
            pos = 1;
            slot = 1;
        }
        for (; pos < 3; pos++, slot++) {
            addEditableRow(rows, "Write Class" + (pos + 1) + (kinds.charAt(pos) == 'F' ? " Field" : " Offset"),
                    c.links[c.linkType][slot], linkText(c, slot));
        }
    }

    private void buildFieldLink(final Upd c, LinearLayout body) {
        body.addView(hookPill("Connect/Link Classes"));

        final TextView typeText = settingsText("", 13, false);
        typeText.setPadding(dp(8), dp(2), dp(8), 0);
        final LinearLayout rows = column();
        final Runnable fill = new Runnable() {
            public void run() {
                typeText.setText(Html.fromHtml("<b>Link Type -&gt;</b> " + TextUtils.htmlEncode(linkName(c.linkType))));
                rows.removeAllViews();
                fillLinkRows(c, rows);
            }
        };
        fill.run();

        SeekBar slider = styledSeek();
        slider.setMax(LINK_KINDS.length - 1);
        slider.setProgress(c.linkType);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            slider.setProgressTintList(ColorStateList.valueOf(TEXT_COLOR));
            slider.setThumbTintList(ColorStateList.valueOf(TEXT_COLOR));
        }
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!fromUser || progress == c.linkType) return;
                c.linkType = progress;
                fill.run();
            }

            public void onStartTrackingTouch(SeekBar bar) {
            }

            public void onStopTrackingTouch(SeekBar bar) {
                if (c.linkOn) reapplyFieldLink(c);
            }
        });
        body.addView(typeText, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        body.addView(slider, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        body.addView(rows);

        final Switch linkSwitch = hookSwitch("Use Link");
        linkSwitch.setChecked(c.linkOn);
        linkSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton button, boolean on) {
                if (on == c.linkOn) return;
                boolean ok = applyFieldLink(c, on, true);
                c.linkOn = on && ok;
                if (on && !ok) button.setChecked(false);
            }
        });
        body.addView(linkSwitch, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        body.addView(fieldNote("The last class of the chain is used by the Data Type tabs. "
                + "Normal and Static offsets are methods of the game that return the next class."));
    }

    private boolean applyFieldLink(Upd c, boolean on, boolean showToast) {
        String[] o = c.links[c.linkType];
        String result = FieldLink(c.engine, libName, LINK_KINDS[c.linkType], o[0], o[1], o[2], o[3], on);
        if (showToast) menuToast(result, Toast.LENGTH_SHORT);
        return result.equals("Link is on") || result.equals("Link is off");
    }

    //A row or the link type changed while the link is on
    private void reapplyFieldLink(Upd c) {
        c.linkOn = applyFieldLink(c, true, true);
        if (!c.linkOn) {
            rootFrame.post(c.refresh);
        }
    }

    private void buildFieldType(LinearLayout body, final int type) {
        body.addView(hookPill(hookTypeTitle(type)));
        addEditableRow(body, "Write Field Offset", fieldOffsets[type], new TextResult() {
            public void onText(String text) {
                fieldOffsets[type] = text;
                if (fieldOn[type]) applyField(type, true);
            }
        });
        if (type == 0) {
            final Switch select = hookSwitch("Select Bool -> " + fieldValues[0]);
            select.setChecked(fieldValues[0].equals("true"));
            select.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton button, boolean on) {
                    fieldValues[0] = on ? "true" : "false";
                    select.setText("Select Bool -> " + fieldValues[0]);
                    if (fieldOn[0]) applyField(0, true);
                }
            });
            body.addView(select, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        } else {
            addValueEditor(body, type, fieldValues, type, new Runnable() {
                public void run() {
                    if (fieldOn[type]) applyField(type, true);
                }
            });
        }
        final Switch fieldSwitch = hookSwitch("Hook Field");
        fieldSwitch.setChecked(fieldOn[type]);
        fieldSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton button, boolean on) {
                if (on == fieldOn[type]) return;
                boolean ok = applyField(type, on);
                fieldOn[type] = on && ok;
                if (on && !ok) button.setChecked(false);
            }
        });
        body.addView(fieldSwitch, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    private boolean applyField(int type, boolean enable) {
        if (enable && fieldOffsets[type].length() == 0) {
            menuToast("Write the field offset first", Toast.LENGTH_SHORT);
            return false;
        }
        String result = FieldSet(type, fieldOffsets[type], fieldValues[type], enable);
        menuToast(result, Toast.LENGTH_SHORT);
        return result.startsWith("Field");
    }

    // ===================== Void Hooking tab =====================
    private String voidTypeLabel(int type) {
        if (type == VOID_RESOLUTION) return "Unity\nSet Resolution";
        if (type == VOID_CALL) return "Call\nStatic Void";
        return hookTabLabel(type);
    }

    private SeekBar modeSlider(int count, int current, final IntPick pick) {
        SeekBar slider = styledSeek();
        slider.setMax(count - 1);
        slider.setProgress(current);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            slider.setProgressTintList(ColorStateList.valueOf(TEXT_COLOR));
            slider.setThumbTintList(ColorStateList.valueOf(TEXT_COLOR));
        }
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) pick.pick(progress);
            }

            public void onStartTrackingTouch(SeekBar bar) {
            }

            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
        return slider;
    }

    private interface IntPick {
        void pick(int index);
    }

    //Scrollable row of tabs. The selected one is scrolled into view
    private View tabRow(String[] labels, final int selected, final IntPick pick) {
        final HorizontalScrollView strip = new HorizontalScrollView(getContext);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setBackground(roundShape(Color.TRANSPARENT, TEXT_COLOR, 8));
        LinearLayout row = new LinearLayout(getContext);
        strip.addView(row);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView tab = settingsText(labels[i], 12, true);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(8), 0, dp(8), 0);
            tab.setMinWidth(dp(72));
            tab.setBackground(tabFrame(i == selected));
            tab.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    pick.pick(index);
                }
            });
            row.addView(tab, new LinearLayout.LayoutParams(WRAP_CONTENT, dp(42)));
        }
        final LinearLayout tabs = row;
        strip.post(new Runnable() {
            public void run() {
                View tab = tabs.getChildAt(selected);
                if (tab != null) strip.scrollTo(tab.getLeft() - (strip.getWidth() - tab.getWidth()) / 2, 0);
            }
        });
        return strip;
    }

    //Pill with the mode name, slider, tabs and the rows of the chosen tab
    private LinearLayout buildVoidPage() {
        LinearLayout page = column();
        final TextView modePill = hookPill(VOID_MODES[voidMode]);
        page.addView(modePill);
        page.addView(modeSlider(VOID_MODES.length, voidMode, new IntPick() {
            public void pick(int mode) {
                if (mode == voidMode) return;
                voidMode = mode;
                modePill.setText(VOID_MODES[mode]);
                showVoidPage();
            }
        }), new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        voidBody = column();
        page.addView(voidBody);
        showVoidPage();
        return page;
    }

    private void showVoidPage() {
        voidBody.removeAllViews();
        voidUpd.refresh = new Runnable() {
            public void run() {
                showVoidPage();
            }
        };
        List<String> labels = new ArrayList<String>();
        if (voidMode == 2) {
            labels.add("Hook Update\nOffset");
            labels.add("Link\nClasses");
            for (int t = 0; t < 12; t++) labels.add(hookTabLabel(t));
            labels.add("Call\nVoid");
            voidBody.addView(tabRow(labels.toArray(new String[0]), voidSub, new IntPick() {
                public void pick(int index) {
                    voidSub = index;
                    showVoidPage();
                }
            }));
            if (voidSub == 0) {
                voidBody.addView(hookPill("Hook Update Offset"));
                buildFieldUpdate(voidUpd, voidBody, true);
            } else if (voidSub == 1) {
                buildFieldLink(voidUpd, voidBody);
            } else if (voidSub == 14) {
                voidBody.addView(hookPill("Call Void"));
                voidBody.addView(fieldNote("static void Method(). It is called inside Update."));
                addUpdateCallRows(voidBody, 0);
                voidBody.addView(hookPill("Call Void (Class Parameters)"));
                voidBody.addView(fieldNote("This method uses the main instance from the Update or Link Classes."));
                addUpdateCallRows(voidBody, 1);
            } else {
                voidBody.addView(hookPill(hookTypeTitle(voidSub - 2)));
                addVoidRows(voidBody, voidSub - 2, 2);
            }
            return;
        }
        int count = voidMode == 1 ? VOID_CALL + 1 : 12;
        final int type = voidType < count ? voidType : 0;
        for (int t = 0; t < count; t++) labels.add(voidTypeLabel(t));
        voidBody.addView(tabRow(labels.toArray(new String[0]), type, new IntPick() {
            public void pick(int index) {
                voidType = index;
                showVoidPage();
            }
        }));
        if (type == VOID_RESOLUTION) {
            voidBody.addView(hookPill("Unity Set Resolution"));
            addResolutionRows(voidBody);
        } else if (type == VOID_CALL) {
            voidBody.addView(hookPill("Call Static Void"));
            addCallRows(voidBody);
        } else {
            voidBody.addView(hookPill((voidMode == 1 ? "Static " : "") + hookTypeTitle(type)));
            addVoidRows(voidBody, type, voidMode);
        }
    }

    private void toast(String text) {
        menuToast(text, Toast.LENGTH_SHORT);
    }

    private interface SwitchAction {
        boolean apply(boolean on); //true when it worked
    }

    //A switch that goes back when the action fails. state[index] keeps its position
    private void addStateSwitch(LinearLayout parent, String label, final boolean[] state, final int index,
                                final SwitchAction action) {
        final Switch sw = hookSwitch(label);
        sw.setChecked(state[index]);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton button, boolean on) {
                if (on == state[index]) return; //set by the code below
                state[index] = action.apply(on) ? on : !on;
                if (state[index] != on) button.setChecked(state[index]);
            }
        });
        parent.addView(sw, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    private void addUpdateCallRows(LinearLayout parent, final int slot) {
        addEditableRow(parent, "Write Offset", updateCallOffsets[slot], new TextResult() {
            public void onText(String text) {
                updateCallOffsets[slot] = text;
            }
        });
        addStateSwitch(parent, "Enable Call Void", updateCallOn, slot, new SwitchAction() {
            public boolean apply(boolean on) {
                String result = VoidUpdateCall(slot, libName, updateCallOffsets[slot], on ? 1 : 2);
                toast(result);
                return result.equals(on ? "Calling" : "Call stopped");
            }
        });
        addPageButton(parent, "Call 1 Time Only", 4, new View.OnClickListener() {
            public void onClick(View v) {
                toast(VoidUpdateCall(slot, libName, updateCallOffsets[slot], 0));
            }
        });
    }

    private void addVoidRows(LinearLayout parent, final int type, final int mode) {
        addEditableRow(parent, "Write Offset", voidOffsets[type][mode], new TextResult() {
            public void onText(String text) {
                voidOffsets[type][mode] = text;
            }
        });
        final Runnable valueChanged = new Runnable() {
            public void run() {
                if (voidOn[type][mode]) applyVoid(type, mode, true);
            }
        };
        if (type == 0) {
            final Switch select = hookSwitch("Select Bool -> " + voidValues[type][mode]);
            select.setChecked(voidValues[type][mode].equals("true"));
            select.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton button, boolean on) {
                    voidValues[type][mode] = on ? "true" : "false";
                    select.setText("Select Bool -> " + voidValues[type][mode]);
                    valueChanged.run();
                }
            });
            parent.addView(select, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        } else {
            addValueEditor(parent, type, voidValues[type], mode, valueChanged);
        }
        addVoidSwitch(parent, type, mode);
    }

    //A changed offset is used after Hook Offset is turned off and on again
    private void addVoidSwitch(LinearLayout parent, final int type, final int mode) {
        final Switch sw = hookSwitch("Hook Offset");
        sw.setChecked(voidOn[type][mode]);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton button, boolean on) {
                if (on == voidOn[type][mode]) return; //set by the code below
                boolean ok = applyVoid(type, mode, on);
                voidOn[type][mode] = on ? ok : !ok;
                if (voidOn[type][mode] != on) button.setChecked(voidOn[type][mode]);
            }
        });
        parent.addView(sw, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    //true when the hook is set, changed or removed
    private boolean applyVoid(int type, int mode, boolean enable) {
        if (enable && voidOffsets[type][mode].length() == 0) {
            menuToast("Write the offset first", Toast.LENGTH_SHORT);
            return false;
        }
        String value = type == VOID_RESOLUTION
                ? resolutionSize + "," + (resolutionFull ? "1" : "0") : voidValues[type][mode];
        String result = mode == 2 ? VoidSet(type, libName, voidOffsets[type][mode], value, enable)
                : VoidHook(libName, voidOffsets[type][mode], type, mode, value, enable);
        menuToast(result, Toast.LENGTH_SHORT);
        return result.startsWith("Void ") || result.equals("Hook set") || result.equals("Value changed") || result.equals("Hook removed");
    }

    private void addResolutionRows(LinearLayout parent) {
        addEditableRow(parent, "Write Resolution Offset", voidOffsets[VOID_RESOLUTION][1], new TextResult() {
            public void onText(String text) {
                voidOffsets[VOID_RESOLUTION][1] = text;
            }
        });
        addEditableRow(parent, "Write Width,Height", resolutionSize, new TextResult() {
            public void onText(String text) {
                resolutionSize = text.replace(" ", "");
                if (voidOn[VOID_RESOLUTION][1]) applyVoid(VOID_RESOLUTION, 1, true);
            }
        });
        Switch full = hookSwitch("Full Screen");
        full.setChecked(resolutionFull);
        full.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton button, boolean on) {
                resolutionFull = on;
                if (voidOn[VOID_RESOLUTION][1]) applyVoid(VOID_RESOLUTION, 1, true);
            }
        });
        parent.addView(full, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        addVoidSwitch(parent, VOID_RESOLUTION, 1);
    }

    private void addCallRows(LinearLayout parent) {
        addEditableRow(parent, "Write Offset", voidCallOffset, new TextResult() {
            public void onText(String text) {
                voidCallOffset = text;
            }
        });
        final Switch sw = hookSwitch("Enable Call Void");
        sw.setChecked(voidCallOn);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton button, boolean on) {
                if (on == voidCallOn) return;
                String result = VoidCall(libName, voidCallOffset, on ? 1 : 2);
                menuToast(result, Toast.LENGTH_SHORT);
                voidCallOn = on && result.equals("Calling");
                if (on && !voidCallOn) button.setChecked(false);
            }
        });
        parent.addView(sw, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        addPageButton(parent, "Call 1 Time Only", 4, new View.OnClickListener() {
            public void onClick(View v) {
                menuToast(VoidCall(libName, voidCallOffset, 0), Toast.LENGTH_SHORT);
            }
        });
    }

    // ===================== Value Display Hooking tab =====================
    private LinearLayout buildShowPage() {
        LinearLayout page = column();
        page.addView(hookPill("Value Display Hooking"));
        Switch box = hookSwitch("Enable Floating Box");
        box.setChecked(floatingBox);
        box.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton button, boolean on) {
                floatingBox = on;
                themePrefs().edit().putBoolean("floatingBox", on).apply();
                updateBoxVisibility();
            }
        });
        page.addView(box, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        final TextView modePill = hookPill(SHOW_MODES[showMode]);
        page.addView(modePill);
        page.addView(modeSlider(SHOW_MODES.length, showMode, new IntPick() {
            public void pick(int mode) {
                if (mode == showMode) return;
                showMode = mode;
                showSub = 0;
                modePill.setText(SHOW_MODES[mode]);
                showDisplayPage();
            }
        }), new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        showBody = column();
        page.addView(showBody);
        showDisplayPage();
        return page;
    }

    private String showName(int type) {
        return type == 12 ? "Array" : type == 13 ? "List" : HOOK_TYPES[type];
    }

    private void showDisplayPage() {
        showBody.removeAllViews();
        final boolean update = showMode >= 2;
        List<String> labels = new ArrayList<String>();
        if (update) {
            labels.add("Hook Update\nOffset");
            labels.add("Link\nClasses");
        }
        for (int t = 0; t < 12; t++) labels.add(hookTabLabel(t));
        if (update) {
            labels.add("Array\nData Type");
            labels.add("List\nData Type");
        } else {
            labels.add("Array/List\nLength");
            labels.add("Offset Calls\nCounter");
        }
        showBody.addView(tabRow(labels.toArray(new String[0]), showSub, new IntPick() {
            public void pick(int index) {
                showSub = index;
                showDisplayPage();
            }
        }));

        if (!update) {
            if (showSub == 13) {
                buildCounter(showBody);
            } else if (showSub == 12) {
                for (int type = 12; type <= 13; type++) {
                    showBody.addView(hookPill((showMode == 1 ? "Static " : "") + showName(type) + " Data Type"));
                    addShowHookRows(showBody, type, showMode, "Write " + showName(type) + " Offset",
                            "Show " + showName(type) + " Length");
                }
            } else {
                showBody.addView(hookPill((showMode == 1 ? "Static " : "") + hookTypeTitle(showSub)));
                addShowHookRows(showBody, showSub, showMode, "Write Offset", "Show Value");
                if (showMode == 0) {
                    showBody.addView(hookPill("Void (" + showName(showSub) + ") Data Type"));
                    addShowHookRows(showBody, showSub, 2, "Write Offset", "Show Value");
                }
            }
            return;
        }

        final Upd c = showMode == 2 ? showUpd : listUpd;
        c.refresh = new Runnable() {
            public void run() {
                showDisplayPage();
            }
        };
        if (showSub == 0) {
            showBody.addView(hookPill("Hook Update Offset"));
            buildFieldUpdate(c, showBody, false);
            if (showMode == 2) buildUpdateDetails(showBody);
            else buildListDetails(showBody);
        } else if (showSub == 1) {
            buildFieldLink(c, showBody);
        } else {
            int type = showSub - 2;
            String name = type < 12 ? hookTypeTitle(type) : showName(type) + " Data Type";
            String label = type < 12 ? "Show Value" : "Show Length";
            showBody.addView(hookPill(name));
            addShowReadRows(showBody, showMode - 2, type, 0, "Write Offset", label);
            showBody.addView(hookPill("Field " + name));
            addShowReadRows(showBody, showMode - 2, type, 1, "Write Field Offset", label);
            showBody.addView(hookPill("Void (" + showName(type) + ") Data Type"));
            addShowHookRows(showBody, type, showMode + 1, "Write Offset", label);
        }
    }

    //row: see DISPLAY_ROWS in Main.cpp
    private void addShowHookRows(LinearLayout parent, final int type, final int row, String title, String label) {
        addEditableRow(parent, title, showHooks[type][row], new TextResult() {
            public void onText(String text) {
                showHooks[type][row] = text;
            }
        });
        addStateSwitch(parent, label, showHookOn[type], row, new SwitchAction() {
            public boolean apply(boolean on) {
                String result = DisplayHook(libName, showHooks[type][row], type, row, on);
                toast(result);
                return result.startsWith("Hook s") || result.equals("Hook removed");
            }
        });
    }

    private void addShowReadRows(LinearLayout parent, final int which, final int type, final int source,
                                 String title, String label) {
        addEditableRow(parent, title, showReads[which][type][source], new TextResult() {
            public void onText(String text) {
                showReads[which][type][source] = text;
            }
        });
        addStateSwitch(parent, label, showReadOn[which][type], source, new SwitchAction() {
            public boolean apply(boolean on) {
                String result = DisplayEntry(which, type, source, libName, showReads[which][type][source], on);
                toast(result);
                return result.startsWith("Value");
            }
        });
    }

    //option: see displayOptions in Main.cpp
    private void addOptionSwitch(LinearLayout parent, String label, final int option) {
        addStateSwitch(parent, label, showOptions, option, new SwitchAction() {
            public boolean apply(boolean on) {
                DisplayOption(option, on ? 1 : 0);
                return true;
            }
        });
    }

    private void buildUpdateDetails(LinearLayout body) {
        body.addView(hookPill("Display Address/CPS"));
        addOptionSwitch(body, "Show Address", 5);
        addOptionSwitch(body, "Show CPS", 6);
        body.addView(hookPill("Loop Instance"));
        body.addView(fieldNote("Keeps showing the values of the first instance."));
        final boolean[] loop = {showUpd.loopOn};
        addStateSwitch(body, "Loop Instance", loop, 0, new SwitchAction() {
            public boolean apply(boolean on) {
                showUpd.loopOn = on;
                FieldLoop(showUpd.engine, on);
                return true;
            }
        });
    }

    //Thin ring, with a dot inside when checked
    private StateListDrawable radioDrawable() {
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(Color.TRANSPARENT);
        ring.setStroke(dp(2), TEXT_COLOR);
        ring.setSize(dp(20), dp(20));

        GradientDrawable outer = new GradientDrawable();
        outer.setShape(GradientDrawable.OVAL);
        outer.setColor(Color.TRANSPARENT);
        outer.setStroke(dp(2), TEXT_COLOR);
        outer.setSize(dp(20), dp(20));
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(TEXT_COLOR);
        dot.setSize(dp(10), dp(10));
        LayerDrawable checked = new LayerDrawable(new Drawable[]{outer, dot});
        checked.setLayerInset(1, dp(5), dp(5), dp(5), dp(5));

        StateListDrawable list = new StateListDrawable();
        list.addState(new int[]{android.R.attr.state_checked}, checked);
        list.addState(new int[]{}, ring);
        return list;
    }

    private void addChoice(LinearLayout parent, String[] names, int current, final IntPick pick) {
        RadioGroup group = new RadioGroup(getContext);
        group.setOrientation(LinearLayout.HORIZONTAL);
        group.setBaselineAligned(false); //two-line labels must not shift a button down
        group.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < names.length; i++) {
            RadioButton button = new RadioButton(getContext);
            button.setId(1000 + i);
            button.setText(names[i]);
            button.setTextColor(TEXT_COLOR);
            button.setTextSize(11);
            button.setButtonDrawable(radioDrawable()); //own ring, not the host theme's
            button.setBackground(null);
            button.setGravity(Gravity.CENTER_VERTICAL);
            button.setMinimumHeight(dp(36));
            button.setPadding(dp(6), 0, dp(2), 0);
            RadioGroup.LayoutParams choiceLp = new RadioGroup.LayoutParams(0, WRAP_CONTENT, 1);
            choiceLp.gravity = Gravity.CENTER_VERTICAL;
            group.addView(button, choiceLp);
        }
        group.check(1000 + current);
        group.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            public void onCheckedChanged(RadioGroup radios, int id) {
                if (id >= 1000) pick.pick(id - 1000);
            }
        });
        parent.addView(group, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    private void buildListDetails(LinearLayout body) {
        body.addView(hookPill("Clear Instances Method"));
        final TextView typeText = settingsText("", 13, false);
        typeText.setPadding(dp(8), dp(2), dp(8), 0);
        final LinearLayout rows = column();
        final Runnable fill = new Runnable() {
            public void run() {
                final int slot = clearSlot;
                typeText.setText("Clear Type -> Clear Instances " + (slot + 1));
                rows.removeAllViews();
                addEditableRow(rows, "Write Clear Offset " + (slot + 1), clearOffsets[slot], new TextResult() {
                    public void onText(String text) {
                        clearOffsets[slot] = text;
                    }
                });
                addChoice(rows, new String[]{"Off", "Clear One", "Clear All"}, clearChoice[slot], new IntPick() {
                    public void pick(final int choice) {
                        if (choice == clearChoice[slot]) return;
                        if (choice == 0 && clearChoice[slot] == 0) return;
                        String result = ListClearHook(slot, libName, clearOffsets[slot], choice);
                        toast(result);
                        if (result.startsWith("Hook s") || result.equals("Hook removed") || result.equals("Value changed"))
                            clearChoice[slot] = choice;
                        else rootFrame.post(listUpd.refresh); //show the old choice again
                    }
                });
            }
        };
        fill.run();
        body.addView(typeText);
        body.addView(modeSlider(clearOffsets.length, clearSlot, new IntPick() {
            public void pick(int slot) {
                if (slot == clearSlot) return;
                clearSlot = slot;
                fill.run();
            }
        }), new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        body.addView(rows);
        addPageButton(body, "Clear All (Manually)", 4, new View.OnClickListener() {
            public void onClick(View v) {
                ListClearAll();
                toast("Instances cleared");
            }
        });

        body.addView(hookPill("Display Details"));
        addOptionSwitch(body, "Show FPS", 2);
        addOptionSwitch(body, "Show Length", 3);
        addOptionSwitch(body, "Show Address", 4);

        body.addView(hookPill("Manage Instances"));
        body.addView(fieldNote("Off: only the current instance. Loop Current: stores instances and reads each one "
                + "when it calls Update. Loop All: reads all stored instances."));
        addChoice(body, new String[]{"Off", "Loop Current", "Loop All"}, manageChoice, new IntPick() {
            public void pick(int choice) {
                manageChoice = choice;
                DisplayOption(0, choice);
            }
        });
        addEditableRow(body, "Max Instances (0 = 64)", String.valueOf(maxInstances), new TextResult() {
            public void onText(String text) {
                try {
                    maxInstances = Math.max(0, Math.min(64, Integer.parseInt(text.trim())));
                    DisplayOption(1, maxInstances);
                } catch (NumberFormatException e) {
                    toast("Wrong number");
                }
                rootFrame.post(listUpd.refresh);
            }
        });
        addPageButton(body, "Clear Instances", 4, new View.OnClickListener() {
            public void onClick(View v) {
                ListClearAll();
                toast("Instances cleared");
            }
        });
    }

    private void buildCounter(LinearLayout body) {
        final String[] pills = {"Get Normal Method Calls Count", "Get 1 Param Method Call Count",
                "Get Multi Param Calls Count"};
        final String[] hints = {"For methods with no parameters, for example void Update().",
                "For methods with one parameter, like void Update(float dt).",
                "For methods with multiple parameters."};
        final TextView typeText = settingsText("", 13, false);
        typeText.setPadding(dp(8), dp(2), dp(8), 0);
        final TextView pill = hookPill("");
        final TextView hint = fieldNote("");
        final Runnable fill = new Runnable() {
            public void run() {
                typeText.setText(Html.fromHtml("<b>Method Type -&gt;</b> " + COUNTER_MODES[counterMode]));
                pill.setText(pills[counterMode]);
                hint.setText(hints[counterMode]);
            }
        };
        fill.run();
        body.addView(typeText);
        body.addView(modeSlider(COUNTER_MODES.length, counterMode, new IntPick() {
            public void pick(int mode) {
                counterMode = mode;
                fill.run();
            }
        }), new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        body.addView(pill);
        body.addView(hint);
        addEditableRow(body, "Write Offset", counterOffset, new TextResult() {
            public void onText(String text) {
                counterOffset = text;
            }
        });
        final boolean[] state = {counterOn};
        addStateSwitch(body, "Show Counter", state, 0, new SwitchAction() {
            public boolean apply(boolean on) {
                String result = CallCounter(libName, counterOffset, on ? 1 : 0);
                toast(result);
                boolean ok = result.startsWith("Hook s") || result.equals("Hook removed");
                if (ok) counterOn = on;
                return ok;
            }
        });
        addPageButton(body, "Reset Calls Count", 4, new View.OnClickListener() {
            public void onClick(View v) {
                toast(CallCounter(libName, counterOffset, 2));
            }
        });
    }

    // ===================== Offset Hooking tab =====================
    //Value of a new hook as the native side reads it: numbers, "x,y,z" for vectors, "r,g,b,a" (0..1) for Color
    private static String hookDefault(int type) {
        switch (type) {
            case 0: return "false";
            case 1: case 3: case 5: return "0";
            case 2: case 4: return "0.0";
            case 6: return "";
            case 7: return "0.0,0.0";
            case 8: return "0.0,0.0,0.0";
            case 9: case 11: return "0.0,0.0,0.0,0.0";
            case 10: return "1.0,1.0,1.0,1.0";
            default: return "";
        }
    }

    //Vector2 = 2, Vector3 = 3, Vector4 and Quaternion = 4, the others are one value
    private int hookPartCount(int type) {
        return type == 7 ? 2 : type == 8 ? 3 : (type == 9 || type == 11) ? 4 : 1;
    }

    private String hookTypeTitle(int type) {
        return type == 12 ? "Void Data Type" : HOOK_TYPES[type] + " Data Type";
    }

    private String hookTabLabel(int type) {
        if (type == 12) return "Disable\nVoid";
        return type <= 5 ? HOOK_TYPES[type] + " Data\nType" : HOOK_TYPES[type] + "\nData Type";
    }

    private LinearLayout buildHookPage() {
        LinearLayout page = column();
        HorizontalScrollView strip = new HorizontalScrollView(getContext);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setBackground(roundShape(Color.TRANSPARENT, TEXT_COLOR, 8));
        hookTabStrip = new LinearLayout(getContext);
        strip.addView(hookTabStrip);
        for (int i = 0; i < HOOK_TYPES.length; i++) {
            final int index = i;
            TextView tab = settingsText(hookTabLabel(i), 12, true);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(8), 0, dp(8), 0);
            tab.setMinWidth(dp(72));
            tab.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    showHookType(index);
                }
            });
            hookTabStrip.addView(tab, new LinearLayout.LayoutParams(WRAP_CONTENT, dp(42)));
        }
        LinearLayout.LayoutParams stripLp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        stripLp.topMargin = dp(4);
        page.addView(strip, stripLp);
        hookBody = column();
        page.addView(hookBody);
        showHookType(hookType);
        return page;
    }

    private void showHookType(int type) {
        hookType = type;
        for (int i = 0; i < hookTabStrip.getChildCount(); i++) {
            TextView t = (TextView) hookTabStrip.getChildAt(i);
            t.setTextColor(TEXT_COLOR);
            t.setBackground(tabFrame(i == type));
        }
        hookBody.removeAllViews();
        hookBody.addView(hookPill(hookTypeTitle(type)));
        addHookRows(hookBody, type, 0);
        hookBody.addView(hookPill("Static " + hookTypeTitle(type)));
        addHookRows(hookBody, type, 1);
    }

    //Thin filled mint pill with black bold text
    private TextView hookPill(String text) {
        TextView pill = new TextView(getContext);
        pill.setText(text);
        pill.setTextSize(11);
        pill.setTypeface(Typeface.DEFAULT_BOLD);
        pill.setTextColor(Color.BLACK);
        pill.setGravity(Gravity.CENTER);
        pill.setBackground(roundShape(TEXT_COLOR, Color.TRANSPARENT, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(21));
        lp.setMargins(dp(4), dp(8), dp(4), dp(2));
        pill.setLayoutParams(lp);
        return pill;
    }

    private Switch hookSwitch(String label) {
        final Switch sw = new Switch(getContext);
        styleSwitch(sw);
        sw.setText(label);
        sw.setTextColor(TEXT_COLOR);
        sw.setTextSize(14);
        sw.setPadding(dp(7), dp(3), dp(4), dp(3));
        return sw;
    }

    private void addHookRows(LinearLayout parent, final int type, final int kind) {
        addEditableRow(parent, "Write Offset", hookOffsets[type][kind], new TextResult() {
            public void onText(String text) {
                hookOffsets[type][kind] = text;
            }
        });

        if (type == 0) {
            final Switch select = hookSwitch("Select Bool -> " + hookValues[type][kind]);
            select.setChecked(hookValues[type][kind].equals("true"));
            select.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton button, boolean on) {
                    hookValues[type][kind] = on ? "true" : "false";
                    select.setText("Select Bool -> " + hookValues[type][kind]);
                    if (hookOn[type][kind]) applyHook(type, kind, true);
                }
            });
            parent.addView(select, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        } else if (type != 12) {
            addHookValueRow(parent, type, kind);
        }

        final Switch hookSwitch = hookSwitch(type == 12 ? "Disable Void" : "Hook Offset");
        hookSwitch.setChecked(hookOn[type][kind]);
        hookSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton button, boolean on) {
                if (on == hookOn[type][kind]) return; //set by the code below
                boolean ok = applyHook(type, kind, on);
                hookOn[type][kind] = on && ok;
                if (on && !ok) button.setChecked(false);
            }
        });
        parent.addView(hookSwitch, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    //true when the hook is set, changed or removed
    private boolean applyHook(int type, int kind, boolean enable) {
        if (enable && hookOffsets[type][kind].length() == 0) {
            menuToast("Write the offset first", Toast.LENGTH_SHORT);
            return false;
        }
        String result = HookOffset(libName, hookOffsets[type][kind], type, kind, hookValues[type][kind], enable);
        menuToast(result, Toast.LENGTH_SHORT);
        return result.equals("Hook set") || result.equals("Value changed") || result.equals("Hook removed");
    }

    //"Hooking Value" / "Hooking Text" box. Vectors show one line per number, Color shows a swatch and PICK
    private void addHookValueRow(LinearLayout parent, final int type, final int kind) {
        addValueEditor(parent, type, hookValues[type], kind, new Runnable() {
            public void run() {
                if (hookOn[type][kind]) applyHook(type, kind, true);
            }
        });
    }

    private void addValueEditor(LinearLayout parent, final int type, final String[] store, final int idx, final Runnable onChanged) {
        final boolean color = type == 10;
        final int count = hookPartCount(type);
        final String name = type == 6 ? "Hooking Text" : "Hooking Value";

        LinearLayout row = new LinearLayout(getContext);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(7), dp(1), dp(1), dp(1));
        row.setBackground(leafShape(Color.TRANSPARENT, TEXT_COLOR));

        LinearLayout field = column();
        field.addView(settingsText(name, 12, false));
        final LinearLayout lines = column();
        field.addView(lines);
        row.addView(field, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

        final boolean[] hidden = {false};
        final Runnable fill = new Runnable() {
            public void run() {
                lines.removeAllViews();
                String value = store[idx];
                if (color) {
                    int argb = hookColorToArgb(value);
                    LinearLayout line = new LinearLayout(getContext);
                    line.setGravity(Gravity.CENTER_VERTICAL);
                    View swatch = new View(getContext);
                    swatch.setBackground(roundShape(argb, TEXT_COLOR, 3));
                    line.addView(swatch, new LinearLayout.LayoutParams(dp(26), dp(26)));
                    TextView hex = settingsText(String.format(Locale.US, "#%08X", argb), 12, false);
                    hex.setPadding(dp(8), 0, 0, 0);
                    line.addView(hex);
                    lines.addView(line);
                    return;
                }
                String[] parts = count > 1 ? value.split(",") : new String[]{value};
                for (String part : parts) {
                    LinearLayout line = new LinearLayout(getContext);
                    line.addView(settingsText("->", 12, false));
                    TextView text = settingsText(part, 12, false);
                    text.setPadding(dp(5), 0, 0, 0);
                    text.setTransformationMethod(hidden[0] ? PasswordTransformationMethod.getInstance() : null);
                    line.addView(text, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
                    lines.addView(line);
                }
            }
        };
        fill.run();

        final Runnable changed = new Runnable() {
            public void run() {
                fill.run();
                onChanged.run();
            }
        };

        if (!color) {
            final EyeView eye = new EyeView(getContext);
            eye.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    hidden[0] = !hidden[0];
                    eye.slashed = hidden[0];
                    eye.invalidate();
                    fill.run();
                }
            });
            row.addView(eye, new LinearLayout.LayoutParams(dp(26), dp(26)));
        }

        TextView button = leafButton(color ? "PICK" : "ENTER", 13);
        button.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (color) {
                    showColorPickDialog(hookColorToArgb(store[idx]), new ColorResult() {
                        public void onColor(int argb) {
                            store[idx] = hookArgbToColor(argb);
                            changed.run();
                        }
                    });
                } else if (count > 1) {
                    String[] labels = {"X", "Y", "Z", "W"};
                    showPartsDialog(HOOK_TYPES[type], Arrays.copyOf(labels, count),
                            store[idx].split(","), new PartsResult() {
                                public void onParts(String[] parts) {
                                    StringBuilder joined = new StringBuilder();
                                    for (int i = 0; i < parts.length; i++) {
                                        if (i > 0) joined.append(',');
                                        joined.append(parts[i]);
                                    }
                                    store[idx] = joined.toString();
                                    changed.run();
                                }
                            });
                } else {
                    showTextDialog(name, store[idx], new TextResult() {
                        public void onText(String text) {
                            store[idx] = text;
                            changed.run();
                        }
                    });
                }
            }
        });
        LinearLayout.LayoutParams buttonLp = new LinearLayout.LayoutParams(dp(86), dp(50));
        buttonLp.leftMargin = dp(6);
        row.addView(button, buttonLp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.topMargin = dp(4);
        parent.addView(row, lp);
    }

    private int hookColorToArgb(String value) {
        float[] c = {1f, 1f, 1f, 1f};
        try {
            String[] parts = value.split(",");
            for (int i = 0; i < 4 && i < parts.length; i++) c[i] = Float.parseFloat(parts[i].trim());
        } catch (NumberFormatException ignored) {
        }
        int[] v = new int[4];
        for (int i = 0; i < 4; i++) v[i] = Math.max(0, Math.min(255, Math.round(c[i] * 255f)));
        return Color.argb(v[3], v[0], v[1], v[2]);
    }

    private String hookArgbToColor(int argb) {
        return String.format(Locale.US, "%.4f,%.4f,%.4f,%.4f", Color.red(argb) / 255f,
                Color.green(argb) / 255f, Color.blue(argb) / 255f, Color.alpha(argb) / 255f);
    }

    private interface PartsResult {
        void onParts(String[] parts);
    }

    private interface ColorResult {
        void onColor(int argb);
    }

    //One number field per part (X, Y, Z, W)
    private void showPartsDialog(String heading, final String[] labels, String[] current, final PartsResult result) {
        final Dialog dialog = newDialog();
        LinearLayout box = column();
        box.setPadding(dp(4), dp(4), dp(4), dp(3));
        box.setBackground(roundShape(Color.BLACK, TEXT_COLOR, 12));

        TextView title = settingsText(heading, 20, true);
        title.setGravity(Gravity.CENTER);
        title.setPaintFlags(title.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        box.addView(title, new LinearLayout.LayoutParams(MATCH_PARENT, dp(34)));

        final EditText[] inputs = new EditText[labels.length];
        for (int i = 0; i < labels.length; i++) {
            LinearLayout fieldBox = new LinearLayout(getContext);
            fieldBox.setGravity(Gravity.CENTER_VERTICAL);
            fieldBox.setPadding(dp(10), 0, dp(6), 0);
            fieldBox.setBackground(roundShape(Color.BLACK, TEXT_COLOR, 12));
            fieldBox.addView(settingsText(labels[i], 17, true), new LinearLayout.LayoutParams(dp(28), MATCH_PARENT));

            EditText input = new EditText(getContext);
            input.setBackground(null);
            input.setSingleLine(true);
            input.setTextSize(17);
            input.setTextColor(TEXT_COLOR);
            input.setImeOptions(EditorInfo.IME_ACTION_NEXT | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED
                    | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            input.setText(i < current.length ? current[i].trim() : "0.0");
            input.setSelection(input.length());
            fieldBox.addView(input, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
            inputs[i] = input;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(40));
            lp.topMargin = dp(3);
            box.addView(fieldBox, lp);
        }

        TextView set = leafButton("SET VALUE", 14);
        set.setBackground(shape(Color.BLACK, TEXT_COLOR, 20, 20, 3, 3));
        set.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String[] parts = new String[inputs.length];
                for (int i = 0; i < inputs.length; i++) {
                    String text = inputs[i].getText().toString().trim();
                    try {
                        Float.parseFloat(text);
                    } catch (NumberFormatException ex) {
                        menuToast("Wrong number in " + labels[i], Toast.LENGTH_SHORT);
                        return;
                    }
                    parts[i] = text;
                }
                result.onParts(parts);
                dialog.dismiss();
            }
        });
        LinearLayout.LayoutParams setLp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(48));
        setLp.topMargin = dp(4);
        box.addView(set, setLp);
        showWindow(dialog, box);
    }

    //Color picker for the Color hook: A, R, G, B sliders
    private void showColorPickDialog(int argb, final ColorResult result) {
        final Dialog dialog = newDialog();
        LinearLayout box = column();
        box.setPadding(dp(4), dp(4), dp(4), dp(3));
        box.setBackground(roundShape(Color.BLACK, TEXT_COLOR, 12));

        TextView title = settingsText("Pick Color", 20, true);
        title.setGravity(Gravity.CENTER);
        title.setPaintFlags(title.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        box.addView(title, new LinearLayout.LayoutParams(MATCH_PARENT, dp(34)));

        final int[] value = {Color.alpha(argb), Color.red(argb), Color.green(argb), Color.blue(argb)};
        final View swatch = new View(getContext);
        final TextView hex = settingsText("", 16, true);
        hex.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams swatchLp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(36));
        swatchLp.setMargins(dp(6), dp(2), dp(6), dp(2));
        box.addView(swatch, swatchLp);
        box.addView(hex, new LinearLayout.LayoutParams(MATCH_PARENT, dp(28)));

        final Runnable refresh = new Runnable() {
            public void run() {
                int c = Color.argb(value[0], value[1], value[2], value[3]);
                swatch.setBackground(roundShape(c, TEXT_COLOR, 8));
                hex.setText(String.format(Locale.US, "#%08X", c));
            }
        };
        String[] names = {"A", "R", "G", "B"};
        for (int i = 0; i < 4; i++) {
            final int channel = i;
            LinearLayout line = new LinearLayout(getContext);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.addView(settingsText(names[i], 16, true), new LinearLayout.LayoutParams(dp(26), MATCH_PARENT));
            SeekBar bar = styledSeek();
            bar.setMax(255);
            bar.setProgress(value[i]);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                bar.setProgressTintList(ColorStateList.valueOf(TEXT_COLOR));
                bar.setThumbTintList(ColorStateList.valueOf(TEXT_COLOR));
            }
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    value[channel] = progress;
                    refresh.run();
                }

                public void onStartTrackingTouch(SeekBar seekBar) {
                }

                public void onStopTrackingTouch(SeekBar seekBar) {
                }
            });
            line.addView(bar, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(36));
            lp.leftMargin = dp(8);
            lp.rightMargin = dp(8);
            box.addView(line, lp);
        }
        refresh.run();

        TextView set = leafButton("SET COLOR", 14);
        set.setBackground(shape(Color.BLACK, TEXT_COLOR, 20, 20, 3, 3));
        set.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                result.onColor(Color.argb(value[0], value[1], value[2], value[3]));
                dialog.dismiss();
            }
        });
        LinearLayout.LayoutParams setLp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(48));
        setLp.topMargin = dp(4);
        box.addView(set, setLp);
        showWindow(dialog, box);
    }

    //Outlined box: name, "-> value", eye and ENTER (same look as the Offset Patching rows)
    private void addEditableRow(LinearLayout parent, final String name, String current, final TextResult result) {
        LinearLayout row = new LinearLayout(getContext);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(7), dp(1), dp(1), dp(1));
        row.setBackground(leafShape(Color.TRANSPARENT, TEXT_COLOR));

        LinearLayout field = column();
        field.addView(settingsText(name, 12, false));
        LinearLayout valueRow = new LinearLayout(getContext);
        valueRow.addView(settingsText("->", 12, false));
        final TextView value = settingsText(current, 12, false);
        value.setPadding(dp(5), 0, 0, 0);
        valueRow.addView(value, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        field.addView(valueRow);
        row.addView(field, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

        final EyeView eye = new EyeView(getContext);
        eye.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                eye.slashed = !eye.slashed;
                value.setTransformationMethod(eye.slashed ? PasswordTransformationMethod.getInstance() : null);
                eye.invalidate();
            }
        });
        row.addView(eye, new LinearLayout.LayoutParams(dp(26), dp(26)));

        TextView enter = leafButton("ENTER", 13);
        enter.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showTextDialog(name, value.getText().toString(), new TextResult() {
                    public void onText(String text) {
                        value.setText(text);
                        result.onText(text);
                    }
                });
            }
        });
        LinearLayout.LayoutParams enterLp = new LinearLayout.LayoutParams(dp(86), dp(50));
        enterLp.leftMargin = dp(6);
        row.addView(enter, enterLp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.topMargin = dp(4);
        parent.addView(row, lp);
    }

    private void addTab(String name) {
        final int index = tabNames.size();
        tabNames.add(name);
        //Only the last space breaks the line, so "Value Display Hooking" has two lines
        int space = name.lastIndexOf(' ');
        String label = space < 0 ? name : name.substring(0, space) + "\n" + name.substring(space + 1);
        TextView tab = settingsText(label, 13, true);
        tab.setMinWidth(dp(72));
        tab.setPadding(dp(5), 0, dp(5), 0);
        tab.setGravity(Gravity.CENTER);
        tab.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showTab(index);
            }
        });
        tabStrip.addView(tab, new LinearLayout.LayoutParams(WRAP_CONTENT, dp(44)));
    }

    //Outlined box: name, "-> value", eye and ENTER
    private void addValueRow(LinearLayout parent, final String name, final boolean isOffset) {
        LinearLayout row = new LinearLayout(getContext);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(7), dp(1), dp(1), dp(1));
        row.setBackground(leafShape(Color.TRANSPARENT, TEXT_COLOR));

        LinearLayout field = column();
        field.addView(settingsText(name, 12, false));
        LinearLayout valueRow = new LinearLayout(getContext);
        valueRow.addView(settingsText("->", 12, false));
        final TextView value = settingsText(isOffset ? offsetValue : hexValue, 12, false);
        value.setPadding(dp(5), 0, 0, 0);
        valueRow.addView(value, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        field.addView(valueRow);
        row.addView(field, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        if (!isOffset) hexRowValue = value;

        final EyeView eye = new EyeView(getContext);
        eye.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                eye.slashed = !eye.slashed;
                value.setTransformationMethod(eye.slashed ? PasswordTransformationMethod.getInstance() : null);
                eye.invalidate();
            }
        });
        row.addView(eye, new LinearLayout.LayoutParams(dp(26), dp(26)));

        TextView enter = leafButton("ENTER", 13);
        enter.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showTextDialog(name, isOffset ? offsetValue : hexValue, new TextResult() {
                    public void onText(String text) {
                        if (isOffset) offsetValue = text;
                        else {
                            hexValue = text;
                            hexFromMenu = false;
                        }
                        value.setText(text);
                    }
                });
            }
        });
        LinearLayout.LayoutParams enterLp = new LinearLayout.LayoutParams(dp(86), dp(50));
        enterLp.leftMargin = dp(6);
        row.addView(enter, enterLp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.topMargin = dp(4);
        parent.addView(row, lp);
    }

    //One line of HexList(): {type, value, hex arm, hex arm64, Easy Patcher name}
    private List<String[]> hexLines() {
        List<String[]> result = new LinkedList<String[]>();
        for (String item : HexList()) {
            String[] part = item.split("_", -1);
            if (part.length == 5) result.add(part);
        }
        return result;
    }

    //Easy Patcher entries of this architecture as {name, hex}
    private List<String[]> hexPresets() {
        String arch = processArchitecture();
        List<String[]> result = new LinkedList<String[]>();
        if (!arch.equals(ARCH_ARM) && !arch.equals(ARCH_ARM64) && !arch.equals(ARCH_X86) && !arch.equals(ARCH_X64))
            return result;
        if (arch.equals(ARCH_ARM) && thumbMode) arch = ARCH_THUMB;
        for (String[] line : tableLines(arch)) {
            if (line[4].length() > 0) result.add(new String[]{line[4], HexCode(line[0], line[2], line[3], arch)});
        }
        return result;
    }

    //Lines of the table that have a code for this ABI
    private List<String[]> tableLines(String arch) {
        List<String[]> result = new LinkedList<String[]>();
        for (String[] line : hexLines()) {
            if (HexCode(line[0], line[2], line[3], arch).length() > 0) result.add(line);
        }
        //Leaving a void method, listed only for Thumb
        if (arch.equals(ARCH_THUMB)) result.add(new String[]{"Void", "return", "", "", "Void (return)"});
        return result;
    }

    //ARM code must never stay selected for Thumb, and the other way round
    private void setThumbMode(boolean thumb) {
        if (thumb == thumbMode) return;
        thumbMode = thumb;
        easyIndex = 0;
        if (hexFromMenu) {
            hexValue = "";
            hexFromMenu = false;
            if (hexRowValue != null) hexRowValue.setText(hexValue);
        }
        List<String[]> presets = hexPresets();
        if (easyView != null && !presets.isEmpty()) easyView.setText(presets.get(0)[0]);
    }

    private void addEasyPatcher(LinearLayout parent, String name) {
        parent.addView(settingsText(name, 12, false), new LinearLayout.LayoutParams(MATCH_PARENT, dp(24)));
        List<String[]> presets = hexPresets();
        if (easyIndex >= presets.size()) easyIndex = 0;
        easyView = leafButton(presets.isEmpty() ? "No presets" : presets.get(easyIndex)[0], 13);
        easyView.setTypeface(Typeface.DEFAULT);
        easyView.setGravity(Gravity.CENTER_VERTICAL);
        easyView.setPadding(dp(10), 0, dp(10), 0);
        easyView.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showTypeValueDialog();
            }
        });
        parent.addView(easyView, new LinearLayout.LayoutParams(MATCH_PARENT, dp(46)));
        thumbSwitch = null;
        if (processArchitecture().equals(ARCH_ARM)) {
            thumbSwitch = hookSwitch("Thumb Mode (off = ARM)");
            thumbSwitch.setChecked(thumbMode);
            thumbSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton button, boolean on) {
                    setThumbMode(on);
                }
            });
            parent.addView(thumbSwitch, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        }
    }

    // ===================== Easy Patcher: "Select Type & Value" =====================
    private void showTypeValueDialog() {
        final List<String[]> presets = hexPresets();
        final int[] selected = {easyIndex};
        CharSequence[] rows = new CharSequence[presets.size()];
        for (int i = 0; i < rows.length; i++) rows[i] = presets.get(i)[0];

        AlertDialog.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                ? new AlertDialog.Builder(getContext, android.R.style.Theme_Material_Dialog_Alert)
                : new AlertDialog.Builder(getContext, AlertDialog.THEME_HOLO_DARK);
        builder.setTitle("Select Type & Value");
        builder.setSingleChoiceItems(rows, rows.length > 0 ? easyIndex : -1, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int which) {
                selected[0] = which;
            }
        });
        builder.setNeutralButton("More Hex", new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int which) {
                showArchDialog(new Runnable() {
                    public void run() {
                        showTypeValueDialog();
                    }
                });
            }
        });
        builder.setNegativeButton("Dismiss", null);
        builder.setPositiveButton("Select", new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int which) {
                if (selected[0] < 0 || selected[0] >= presets.size()) return;
                easyIndex = selected[0];
                hexValue = presets.get(easyIndex)[1];
                hexFromMenu = true;
                if (easyView != null) easyView.setText(presets.get(easyIndex)[0]);
                if (hexRowValue != null) hexRowValue.setText(hexValue);
            }
        });
        AlertDialog dialog = builder.create();
        if (overlayRequired && dialog.getWindow() != null) {
            dialog.getWindow().setType(Build.VERSION.SDK_INT >= 26 ? 2038 : 2002);
        }
        dialog.show();
    }

    // ===================== Hex Codes: Arch -> Datatype -> table =====================
    private void showWindow(Dialog dialog, View content) {
        dialog.setContentView(content, new ViewGroup.LayoutParams(dp(308), WRAP_CONTENT));
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            if (overlayRequired) window.setType(Build.VERSION.SDK_INT >= 26 ? 2038 : 2002);
        }
        dialog.show();
        if (window != null) window.setLayout(dp(308), WRAP_CONTENT);
    }

    private Dialog newDialog() {
        Dialog dialog = new Dialog(getContext);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        return dialog;
    }

    private TextView dialogTitle(String text, int color) {
        TextView title = settingsText(text, 22, true);
        title.setTextColor(color);
        title.setGravity(Gravity.CENTER);
        title.setPaintFlags(title.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        return title;
    }

    //Left and right corner buttons of a window
    private void addCornerButtons(LinearLayout box, TextView left, TextView right, int rightWidth, int stroke) {
        left.setBackground(shape(Color.BLACK, stroke, 5, 20, 5, 10));
        right.setBackground(shape(Color.BLACK, stroke, 20, 5, 10, 5));
        LinearLayout row = new LinearLayout(getContext);
        row.addView(left, new LinearLayout.LayoutParams(dp(88), dp(46)));
        row.addView(new View(getContext), new LinearLayout.LayoutParams(0, 1, 1));
        row.addView(right, new LinearLayout.LayoutParams(dp(rightWidth), dp(46)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.topMargin = dp(6);
        box.addView(row, lp);
    }

    //List window used by "Select Arch" and "Select Datatype"
    private void showChoiceDialog(String heading, final String[] choices, final ChoiceResult result,
                                  final Runnable onBack) {
        final Dialog dialog = newDialog();
        LinearLayout box = column();
        box.setPadding(dp(2), dp(2), dp(2), dp(2));
        box.setBackground(roundShape(Color.BLACK, TEXT_COLOR, 12));
        box.addView(dialogTitle(heading, TEXT_COLOR), new LinearLayout.LayoutParams(MATCH_PARENT, dp(36)));

        LinearLayout list = column();
        list.setPadding(dp(6), 0, dp(6), 0);
        for (int i = 0; i < choices.length; i++) {
            final int index = i;
            addPageButton(list, choices[i], i == 0 ? 2 : 8, new View.OnClickListener() {
                public void onClick(View v) {
                    dialog.dismiss();
                    result.onChoice(choices[index]);
                }
            });
        }
        ScrollView scroll = new ScrollView(getContext);
        scroll.addView(list);
        //A long list scrolls, so BACK and DISMISS stay on the screen
        int screen = getContext.getResources().getDisplayMetrics().heightPixels;
        int height = Math.min(dp(choices.length * 54), screen - dp(190));
        box.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, height));

        TextView back = leafButton("BACK", 13);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                dialog.dismiss();
                if (onBack != null) onBack.run();
            }
        });
        TextView dismiss = leafButton("DISMISS", 13);
        dismiss.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        addCornerButtons(box, back, dismiss, 88, TEXT_COLOR);
        showWindow(dialog, box);
    }

    private interface ChoiceResult {
        void onChoice(String choice);
    }

    //onBack returns to the window that opened this one, null just closes
    private void showArchDialog(final Runnable onBack) {
        showChoiceDialog("Select Arch", new String[]{ARCH_ARM, ARCH_ARM64, ARCH_X86, ARCH_X64}, new ChoiceResult() {
            public void onChoice(String arch) {
                if (arch.equals(ARCH_ARM)) showModeDialog(onBack);
                else showDatatypeDialog(arch, onBack);
            }
        }, onBack);
    }

    private void showModeDialog(final Runnable onBack) {
        showChoiceDialog("Select Mode", new String[]{"ARM", "Thumb"}, new ChoiceResult() {
            public void onChoice(String mode) {
                showDatatypeDialog(mode.equals("Thumb") ? ARCH_THUMB : ARCH_ARM, onBack);
            }
        }, new Runnable() {
            public void run() {
                showArchDialog(onBack);
            }
        });
    }

    private void showDatatypeDialog(final String arch, final Runnable archBack) {
        List<String> types = new LinkedList<String>();
        for (String[] line : tableLines(arch)) {
            if (!types.contains(line[0] + " DataType")) types.add(line[0] + " DataType");
        }
        showChoiceDialog("Select Datatype", types.toArray(new String[0]), new ChoiceResult() {
            public void onChoice(String choice) {
                showHexTable(arch, choice, archBack);
            }
        }, new Runnable() {
            public void run() {
                if (arch.equals(ARCH_ARM) || arch.equals(ARCH_THUMB)) showModeDialog(archBack);
                else showArchDialog(archBack);
            }
        });
    }

    private TextView tableCell(String text, boolean header) {
        TextView cell = settingsText(text, 13, header);
        cell.setTextColor(Color.BLACK);
        cell.setGravity(header ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        cell.setPadding(dp(5), dp(3), dp(5), dp(3));
        cell.setBackground(roundShape(Color.TRANSPARENT, Color.BLACK, 3));
        return cell;
    }

    private LinearLayout tableRow(TextView value, TextView hex) {
        LinearLayout row = new LinearLayout(getContext);
        row.addView(value, new LinearLayout.LayoutParams(dp(105), MATCH_PARENT));
        row.addView(hex, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        return row;
    }

    //archBack != null means the table was opened with "More Hex": SELECT puts the hex into the menu.
    //Otherwise it was opened with "Hex Codes" and the button copies the hex
    private void showHexTable(final String arch, final String datatype, final Runnable archBack) {
        final boolean selectMode = archBack != null;
        final List<String[]> positive = new LinkedList<String[]>(), negative = new LinkedList<String[]>();
        for (String[] line : tableLines(arch)) {
            if (datatype.equals(line[0] + " DataType")) (line[1].startsWith("-") ? negative : positive).add(line);
        }

        final Dialog dialog = newDialog();
        LinearLayout box = column();
        box.setPadding(dp(2), dp(4), dp(2), dp(2));
        box.setBackground(roundShape(TEXT_COLOR, Color.TRANSPARENT, 12));
        box.addView(dialogTitle(datatype, Color.BLACK), new LinearLayout.LayoutParams(MATCH_PARENT, dp(32)));
        TextView archView = settingsText("[ " + arch + " ]", 14, true);
        archView.setTextColor(Color.BLACK);
        archView.setGravity(Gravity.CENTER);
        box.addView(archView, new LinearLayout.LayoutParams(MATCH_PARENT, dp(20)));

        LinearLayout arrows = new LinearLayout(getContext);
        arrows.setPadding(dp(8), 0, dp(8), 0);
        final TextView previous = arrowButton("\u2190", '+');
        final TextView next = arrowButton("\u2192", '-');
        arrows.addView(previous, new LinearLayout.LayoutParams(dp(44), dp(36)));
        arrows.addView(new View(getContext), new LinearLayout.LayoutParams(0, 1, 1));
        arrows.addView(next, new LinearLayout.LayoutParams(dp(44), dp(36)));
        if (!negative.isEmpty()) box.addView(arrows);

        final LinearLayout table = column();
        final ScrollView scroll = new ScrollView(getContext);
        scroll.addView(table);
        //Short tables wrap their rows, long ones scroll between the title and the buttons
        int screen = getContext.getResources().getDisplayMetrics().heightPixels;
        int rowCount = Math.max(positive.size(), negative.size()) + 1;
        int height = Math.min(dp(rowCount * 34), screen - dp(210));
        box.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, height));

        final String[] picked = {null, null}; //hex, value
        final int[] page = {0};
        final Runnable show = new Runnable() {
            public void run() {
                picked[0] = null;
                table.removeAllViews();
                table.addView(tableRow(tableCell("Value", true), tableCell("Hex", true)));
                for (final String[] line : page[0] == 0 ? positive : negative) {
                    final String hex = HexCode(line[0], line[2], line[3], arch);
                    final LinearLayout row = tableRow(tableCell(line[1], false), tableCell(hex, false));
                    row.setClickable(true);
                    row.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View v) {
                            for (int i = 1; i < table.getChildCount(); i++) {
                                table.getChildAt(i).setBackgroundColor(Color.TRANSPARENT);
                            }
                            row.setBackgroundColor(0x77FFFFFF);
                            picked[0] = hex;
                            picked[1] = line[1];
                        }
                    });
                    table.addView(row);
                }
                previous.setVisibility(page[0] == 1 ? View.VISIBLE : View.INVISIBLE);
                next.setVisibility(page[0] == 0 ? View.VISIBLE : View.INVISIBLE);
                scroll.scrollTo(0, 0);
            }
        };
        previous.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                page[0] = 0;
                show.run();
            }
        });
        next.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                page[0] = 1;
                show.run();
            }
        });
        show.run();

        TextView back = leafButton("BACK", 13);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                dialog.dismiss();
                showDatatypeDialog(arch, archBack);
            }
        });
        TextView action = leafButton(selectMode ? "SELECT" : "COPY HEX", 13);
        action.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (picked[0] == null) {
                    menuToast("Tap a row first", Toast.LENGTH_SHORT);
                    return;
                }
                if (selectMode) {
                    //A code of the wrong architecture would crash the app
                    boolean thumb = arch.equals(ARCH_THUMB);
                    if (!(thumb ? ARCH_ARM : arch).equals(processArchitecture())) {
                        menuToast("This app runs as " + processArchitecture(), Toast.LENGTH_LONG);
                        return;
                    }
                    //The switch of Easy Patcher follows the table. Do it before the new hex is set
                    if (thumbSwitch != null) thumbSwitch.setChecked(thumb);
                    hexValue = picked[0];
                    hexFromMenu = true;
                    if (hexRowValue != null) hexRowValue.setText(hexValue);
                    if (easyView != null) easyView.setText(datatype.replace(" DataType", "") + " (" + picked[1] + ")");
                    dialog.dismiss();
                } else {
                    ClipboardManager clipboard = (ClipboardManager) getContext.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard == null) return;
                    clipboard.setPrimaryClip(ClipData.newPlainText("hex", picked[0]));
                    menuToast("Hex copied", Toast.LENGTH_SHORT);
                }
            }
        });
        addCornerButtons(box, back, action, 90, Color.TRANSPARENT);
        showWindow(dialog, box);
    }

    private void runPatch(boolean patch) {
        if (offsetValue.length() == 0) {
            menuToast("Write the offset first", Toast.LENGTH_SHORT);
            return;
        }
        if (patch && hexValue.length() == 0) {
            //Nothing typed: use the preset shown in Easy Patcher
            List<String[]> presets = hexPresets();
            if (easyIndex < presets.size()) {
                hexValue = presets.get(easyIndex)[1];
                hexFromMenu = true;
                if (hexRowValue != null) hexRowValue.setText(hexValue);
            }
        }
        String result = patch ? PatchOffset(libName, offsetValue, hexValue) : RestoreOffset(libName, offsetValue);
        menuToast(result, Toast.LENGTH_SHORT);
    }

    // ===================== Pages: settings / Define Lib / Connect =====================
    private SharedPreferences themePrefs() {
        //Own file for the theme and lib name
        return getContext.getSharedPreferences("menu_theme", Context.MODE_PRIVATE);
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(getContext);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private void buildPages() {
        pages = column();

        pageHeading = new TextView(getContext);
        pageHeading.setTextSize(11);
        pageHeading.setTypeface(Typeface.DEFAULT_BOLD);
        pageHeading.setTextColor(Color.BLACK);
        pageHeading.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams headingLp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(19));
        headingLp.setMargins(dp(9), dp(2), dp(9), 0);
        pages.addView(pageHeading, headingLp);

        pageBar = new SeekBar(getContext);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(24));
        barLp.setMargins(dp(9), 0, dp(9), 0);
        pages.addView(pageBar, barLp);

        libPage = column();
        libPage.setPadding(dp(9), 0, dp(9), dp(8));
        connectPage = column();
        connectPage.setPadding(dp(9), 0, dp(9), dp(4));
        pages.addView(mSettings);
        pages.addView(libPage);
        pages.addView(connectPage);

        stylePageHeader();
        fillLibPage();
        fillConnectPage();
        showPage(currentPage);
    }

    private void stylePageHeader() {
        pageHeading.setBackground(roundShape(TEXT_COLOR, Color.TRANSPARENT, 10));
        SeekBar fresh = styledSeek(); //Borrow the themed track and thumb
        pageBar.setOnSeekBarChangeListener(null);
        pageBar.setProgressDrawable(fresh.getProgressDrawable());
        pageBar.setThumb(fresh.getThumb());
        pageBar.setThumbOffset(dp(6));
        pageBar.setPadding(dp(6), 0, dp(6), 0);
        pageBar.setBackground(null);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            pageBar.setSplitTrack(false);
        }
        //This bar picks a page, so the track has one colour on both sides of the thumb
        ((LayerDrawable) pageBar.getProgressDrawable())
                .findDrawableByLayerId(android.R.id.progress).setAlpha(0);
        pageBar.setMax(2);
        pageBar.setProgress(currentPage);
        pageBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                showPage(progress);
            }

            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
    }

    private void showPage(int page) {
        boolean changed = page != currentPage;
        currentPage = page;
        pageHeading.setText(page == 0 ? settingsTitle : page == 1 ? libTitle : connectTitle);
        mSettings.setVisibility(page == 0 ? View.VISIBLE : View.GONE);
        libPage.setVisibility(page == 1 ? View.VISIBLE : View.GONE);
        connectPage.setVisibility(page == 2 ? View.VISIBLE : View.GONE);
        if (page == 1) refreshLibInfo();
        if (changed && scrollView != null) scrollView.scrollTo(0, 0);
    }

    private void addPageButton(LinearLayout parent, String text, int topDp, View.OnClickListener listener) {
        TextView button = leafButton(text, 14);
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(46));
        lp.topMargin = dp(topDp);
        parent.addView(button, lp);
    }

    //The items come from DefineLibList() in Menu.h
    private void fillLibPage() {
        libPage.removeAllViews();
        libInfoView = null;
        for (String item : DefineLibList()) {
            String name = item.substring(item.lastIndexOf('_') + 1);
            if (item.startsWith("Category_")) {
                libTitle = name;
            } else if (item.contains("InputText_")) {
                addLibRow(name);
            } else if (item.endsWith("LIB_INFO")) {
                libInfoView = settingsText("", 13, false);
                LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
                infoLp.topMargin = dp(8);
                libPage.addView(libInfoView, infoLp);
            } else if (item.contains("Button_")) {
                addPageButton(libPage, name, 10, new View.OnClickListener() {
                    public void onClick(View v) {
                        refreshLibInfo();
                    }
                });
            }
        }
        refreshLibInfo();
    }

    private void addLibRow(String name) {
        LinearLayout row = new LinearLayout(getContext);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(7), 0, 0, 0);
        row.setBackground(leafShape(Color.TRANSPARENT, TEXT_COLOR));

        LinearLayout field = column();
        field.addView(settingsText(name, 12, false), new LinearLayout.LayoutParams(MATCH_PARENT, dp(18)));
        LinearLayout inputRow = new LinearLayout(getContext);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        inputRow.addView(settingsText("->", 12, false), new LinearLayout.LayoutParams(WRAP_CONTENT, dp(24)));
        final TextView input = settingsText(libName, 12, false);
        input.setSingleLine(true);
        input.setEllipsize(TextUtils.TruncateAt.END);
        input.setPadding(dp(5), 0, dp(2), 0);
        inputRow.addView(input, new LinearLayout.LayoutParams(0, dp(24), 1));
        field.addView(inputRow, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        row.addView(field, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

        final EyeView eye = new EyeView(getContext);
        eye.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                eye.slashed = !eye.slashed;
                input.setTransformationMethod(eye.slashed ? PasswordTransformationMethod.getInstance() : null);
                eye.invalidate();
            }
        });
        row.addView(eye, new LinearLayout.LayoutParams(dp(26), dp(26)));

        TextView enter = leafButton("ENTER", 13);
        LinearLayout.LayoutParams enterLp = new LinearLayout.LayoutParams(dp(86), MATCH_PARENT);
        enterLp.leftMargin = dp(6);
        row.addView(enter, enterLp);

        final String dialogTitle = name;
        enter.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showTextDialog(dialogTitle, libName, new TextResult() {
                    public void onText(String value) {
                        libName = value;
                        themePrefs().edit().putString("lib", value).apply();
                        input.setText(value);
                        refreshLibInfo();
                    }
                });
            }
        });
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(52));
        rowLp.topMargin = dp(4);
        libPage.addView(row, rowLp);

    }

    //A library is loaded when it is mapped into this process
    private static boolean isLibMapped(String name) {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader("/proc/self/maps"));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.endsWith("/" + name)) return true;
            }
        } catch (IOException ignored) {
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException ignored) {
                }
            }
        }
        return false;
    }

    private String processArchitecture() {
        String dir = getContext.getApplicationInfo().nativeLibraryDir;
        if (dir != null) {
            if (dir.endsWith("arm64")) return "arm64-v8a";
            if (dir.endsWith("arm")) return "armeabi-v7a";
            if (dir.endsWith("x86_64")) return "x86_64";
            if (dir.endsWith("x86")) return "x86";
        }
        return Build.CPU_ABI;
    }

    private void refreshLibInfo() {
        if (libInfoView == null) return;
        String name = TextUtils.htmlEncode(libName);
        libInfoView.setText(Html.fromHtml("Package Name: " + getContext.getPackageName()
                + "<br>Lib Status: <b>" + (isLibMapped(libName) ? "LOADED" : "NOT LOADED") + "</b>"
                + "<br>Lib Name: " + name
                + "<br>Last Refreshed at: " + new SimpleDateFormat("HH:mm:ss a", Locale.US).format(new Date())
                + "<br>Model: " + TextUtils.htmlEncode(Build.MODEL)
                + "<br>Device: " + TextUtils.htmlEncode(Build.DEVICE)
                + "<br>Brand: " + TextUtils.htmlEncode(Build.BRAND)
                + "<br>API: " + Build.VERSION.SDK_INT
                + "<br>Game Architecture: " + processArchitecture()));
    }

    //The items come from ConnectList() in Menu.h
    private void fillConnectPage() {
        connectPage.removeAllViews();
        int buttons = 0;
        for (String item : ConnectList()) {
            String[] part = item.split("_", 3); //A link may contain "_"
            if (part[0].equals("Category")) {
                connectTitle = part[1];
            } else if (part[0].equals("ButtonLink")) {
                final String link = part.length > 2 ? part[2] : "";
                addPageButton(connectPage, part[1], buttons++ == 0 ? 4 : 12, new View.OnClickListener() {
                    public void onClick(View v) {
                        openLink(link);
                    }
                });
            } else if (part[0].equals("RichTextView")) {
                TextView footer = settingsText(item.substring(item.indexOf('_') + 1), 12, true);
                footer.setSingleLine(true);
                footer.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
                lp.topMargin = dp(10);
                connectPage.addView(footer, lp);
            }
        }
    }

    private void openLink(String url) {
        if (url.length() == 0) {
            menuToast("Link is not set", Toast.LENGTH_SHORT);
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            menuToast("No app can open this link", Toast.LENGTH_SHORT);
        }
    }

    // ===================== Text input dialog (ENTER buttons) =====================
    private interface TextResult {
        void onText(String value);
    }

    private void showTextDialog(String heading, String current, final TextResult result) {
        final Dialog dialog = new Dialog(getContext);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = column();
        box.setPadding(dp(4), dp(4), dp(4), dp(3));
        box.setBackground(roundShape(Color.BLACK, TEXT_COLOR, 12));

        TextView title = settingsText(heading, 20, true);
        title.setGravity(Gravity.CENTER);
        title.setPaintFlags(title.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        box.addView(title, new LinearLayout.LayoutParams(MATCH_PARENT, dp(34)));

        LinearLayout fieldBox = new LinearLayout(getContext);
        fieldBox.setGravity(Gravity.CENTER_VERTICAL);
        fieldBox.setPadding(dp(6), 0, dp(6), 0);
        fieldBox.setBackground(roundShape(Color.BLACK, TEXT_COLOR, 12));

        final EditText input = new EditText(getContext);
        input.setBackground(null);
        input.setSingleLine(true);
        input.setTextSize(17);
        input.setTextColor(TEXT_COLOR);
        input.setHint("Write Text");
        input.setHintTextColor((TEXT_COLOR & 0x00FFFFFF) | 0x99000000);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setText(current);
        input.setSelection(input.length());
        fieldBox.addView(input, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));

        TextView paste = leafButton("\uD83D\uDCCB", 18);
        paste.setBackground(roundShape(Color.BLACK, TEXT_COLOR, 7));
        fieldBox.addView(paste, new LinearLayout.LayoutParams(dp(28), dp(30)));
        box.addView(fieldBox, new LinearLayout.LayoutParams(MATCH_PARENT, dp(40)));

        TextView set = leafButton("SET TEXT", 14);
        set.setBackground(shape(Color.BLACK, TEXT_COLOR, 20, 20, 3, 3));
        LinearLayout.LayoutParams setLp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(48));
        setLp.topMargin = dp(4);
        box.addView(set, setLp);

        paste.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ClipboardManager clipboard = (ClipboardManager) getContext.getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData data = clipboard != null ? clipboard.getPrimaryClip() : null;
                CharSequence text = data != null && data.getItemCount() > 0
                        ? data.getItemAt(0).coerceToText(getContext) : null;
                if (text == null || text.length() == 0) {
                    menuToast("Clipboard is empty", Toast.LENGTH_SHORT);
                    return;
                }
                input.setText(text.toString().replace('\n', ' '));
                input.setSelection(input.length());
            }
        });

        final Runnable apply = new Runnable() {
            public void run() {
                String value = input.getText().toString().trim();
                if (value.length() > 0) result.onText(value);
                dialog.dismiss();
            }
        };
        set.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                apply.run();
            }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                apply.run();
                return true;
            }
        });

        dialog.setContentView(box, new ViewGroup.LayoutParams(dp(308), WRAP_CONTENT));
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            if (overlayRequired) window.setType(Build.VERSION.SDK_INT >= 26 ? 2038 : 2002);
        }
        dialog.show();
        if (window != null) window.setLayout(dp(308), WRAP_CONTENT);
    }

    // ===================== "Manual" window =====================
    //ScrollView that is as high as its text, but never higher than maxHeight
    private class MaxScrollView extends ScrollView {
        private final int maxHeight;

        MaxScrollView(Context context, int maxHeight) {
            super(context);
            this.maxHeight = maxHeight;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST));
        }
    }

    //Html text where a link <a href="RRGGBB|Name"> gets its own color and opens the Connect page link "Name"
    private CharSequence manualText(String html) {
        SpannableStringBuilder text = new SpannableStringBuilder(Html.fromHtml(html));
        for (URLSpan url : text.getSpans(0, text.length(), URLSpan.class)) {
            int start = text.getSpanStart(url), end = text.getSpanEnd(url);
            String href = url.getURL();
            int color = Color.BLUE;
            if (href.length() > 7 && href.charAt(6) == '|') {
                try {
                    color = Color.parseColor("#" + href.substring(0, 6));
                } catch (IllegalArgumentException ignored) {
                }
                href = href.substring(7);
            }
            final String target = href;
            final int linkColor = color;
            text.removeSpan(url);
            text.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View widget) {
                    openLink(connectLink(target));
                }

                @Override
                public void updateDrawState(TextPaint paint) {
                    paint.setColor(linkColor);
                    paint.setUnderlineText(true);
                }
            }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return text;
    }

    //"Youtube" -> the link of the "Youtube" button on the Connect page. A full link is used as it is
    private String connectLink(String name) {
        if (name.startsWith("http")) return name;
        for (String item : ConnectList()) {
            String[] part = item.split("_", 3);
            if (part[0].equals("ButtonLink") && part[1].equalsIgnoreCase(name)) return part.length > 2 ? part[2] : "";
        }
        return "";
    }

    private void showManualDialog() {
        final String[] list = ManualList(); //Pages are in Menu.h
        if (list.length == 0) return;
        final int[] page = {0};
        final Dialog dialog = new Dialog(getContext);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = column();
        box.setPadding(dp(2), dp(4), dp(2), dp(1));
        box.setBackground(roundShape(TEXT_COLOR, Color.TRANSPARENT, 12));

        final TextView title = settingsText("Manual", 22, true);
        title.setTextColor(Color.BLACK);
        title.setGravity(Gravity.CENTER);
        title.setPaintFlags(title.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        box.addView(title, new LinearLayout.LayoutParams(MATCH_PARENT, dp(32)));

        //The page name and both arrows share one row, the arrows are on the left and right edges
        FrameLayout header = new FrameLayout(getContext);
        final TextView pageName = settingsText("", 14, true);
        pageName.setTextColor(Color.BLACK);
        pageName.setGravity(Gravity.CENTER);
        header.addView(pageName, new FrameLayout.LayoutParams(MATCH_PARENT, dp(20), Gravity.TOP));

        LinearLayout arrows = new LinearLayout(getContext);
        arrows.setPadding(dp(8), 0, dp(8), 0);
        final TextView back = arrowButton("\u2190", '+');
        final TextView next = arrowButton("\u2192", '-');
        arrows.addView(back, new LinearLayout.LayoutParams(dp(44), dp(36)));
        arrows.addView(new View(getContext), new LinearLayout.LayoutParams(0, 1, 1));
        arrows.addView(next, new LinearLayout.LayoutParams(dp(44), dp(36)));
        header.addView(arrows, new FrameLayout.LayoutParams(MATCH_PARENT, dp(36), Gravity.TOP));
        box.addView(header, new LinearLayout.LayoutParams(MATCH_PARENT, dp(56)));

        //The window is as high as the page text, up to 70% of the screen
        int screen = getContext.getResources().getDisplayMetrics().heightPixels;
        final ScrollView scroll = new MaxScrollView(getContext, Math.min(screen * 7 / 10, screen - dp(170)));
        scroll.setBackground(roundShape(Color.TRANSPARENT, Color.BLACK, 6));
        scroll.setPadding(dp(5), dp(5), dp(5), dp(5));
        final TextView body = settingsText("", 15, false);
        body.setTextColor(Color.BLACK);
        body.setGravity(Gravity.TOP);
        body.setMovementMethod(LinkMovementMethod.getInstance());
        scroll.addView(body);
        box.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        TextView dismiss = leafButton("DISMISS", 13);
        dismiss.setBackground(shape(Color.BLACK, Color.TRANSPARENT, 5, 20, 5, 8));
        LinearLayout.LayoutParams dismissLp = new LinearLayout.LayoutParams(dp(86), dp(46));
        dismissLp.gravity = Gravity.CENTER_HORIZONTAL;
        dismissLp.topMargin = dp(2);
        box.addView(dismiss, dismissLp);

        final Runnable show = new Runnable() {
            public void run() {
                String[] part = list[page[0]].split("_", 2);
                String[] name = part[0].split("\\|", 2); //"Title|PageName" changes the big title
                title.setText(name.length > 1 ? name[0] : "Manual");
                pageName.setText("[ " + name[name.length - 1] + " ]");
                body.setText(manualText(part.length > 1 ? part[1] : ""));
                back.setVisibility(page[0] > 0 ? View.VISIBLE : View.INVISIBLE);
                next.setVisibility(page[0] < list.length - 1 ? View.VISIBLE : View.INVISIBLE);
                scroll.scrollTo(0, 0);
            }
        };
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                page[0]--;
                show.run();
            }
        });
        next.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                page[0]++;
                show.run();
            }
        });
        dismiss.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        show.run();

        dialog.setContentView(box, new ViewGroup.LayoutParams(dp(308), WRAP_CONTENT));
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            if (overlayRequired) window.setType(Build.VERSION.SDK_INT >= 26 ? 2038 : 2002);
        }
        dialog.show();
        if (window != null) window.setLayout(dp(308), WRAP_CONTENT);
    }

    //mark: '+', '-' or ' ' for a plain arrow
    private TextView arrowButton(String text, char mark) {
        TextView t = new ArrowView(getContext, text.equals("\u2190"), mark);
        t.setClickable(true);
        return t;
    }

    //Black arrow with a white "+" or "-" inside, like the original menu
    private class ArrowView extends TextView {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final boolean left;
        private final char mark;

        ArrowView(Context context, boolean left, char mark) {
            super(context);
            this.left = left;
            this.mark = mark;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float u = dp(24), x = (getWidth() - u) / 2f, y = getHeight() / 2f;
            canvas.save();
            if (left) canvas.scale(-1, 1, getWidth() / 2f, y);
            path.reset();
            path.moveTo(x, y - u * 0.13f);
            path.lineTo(x + u * 0.52f, y - u * 0.13f);
            path.lineTo(x + u * 0.52f, y - u * 0.40f);
            path.lineTo(x + u, y);
            path.lineTo(x + u * 0.52f, y + u * 0.40f);
            path.lineTo(x + u * 0.52f, y + u * 0.13f);
            path.lineTo(x, y + u * 0.13f);
            path.close();
            paint.setColor(Color.BLACK);
            canvas.drawPath(path, paint);
            canvas.restore();
            if (mark == ' ') return;
            //The mark is drawn after restore(), so it is never mirrored
            float mx = getWidth() / 2f + (left ? -0.15f : 0.15f) * u, half = u * 0.17f, thin = u * 0.06f;
            paint.setColor(Color.WHITE);
            canvas.drawRect(mx - half, y - thin, mx + half, y + thin, paint);
            if (mark == '+') canvas.drawRect(mx - thin, y - half, mx + thin, y + half, paint);
        }
    }

    //Pinwheel star of the original menu: every point has a cut on the same side
    private class StarView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        StarView(Context context) {
            super(context);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f, cy = getHeight() * 0.53f, r = getWidth() * 0.33f;
            float[] x = new float[10], y = new float[10];
            for (int i = 0; i < 10; i++) {
                double a = -Math.PI / 2 + Math.PI * i / 5;
                float radius = i % 2 == 0 ? r : r * 0.44f;
                x[i] = cx + (float) Math.cos(a) * radius;
                y[i] = cy + (float) Math.sin(a) * radius;
            }
            path.reset();
            path.setFillType(Path.FillType.EVEN_ODD); //The cuts become holes
            path.moveTo(x[0], y[0]);
            for (int i = 1; i < 10; i++) path.lineTo(x[i], y[i]);
            path.close();
            for (int tip = 0; tip < 10; tip += 2) {
                //Triangle between the center, the point and the corner before it, made smaller
                int corner = (tip + 9) % 10;
                float mx = (cx + x[tip] + x[corner]) / 3, my = (cy + y[tip] + y[corner]) / 3;
                float k = 0.60f;
                path.moveTo(mx + (cx - mx) * k, my + (cy - my) * k);
                path.lineTo(mx + (x[tip] - mx) * k, my + (y[tip] - my) * k);
                path.lineTo(mx + (x[corner] - mx) * k, my + (y[corner] - my) * k);
                path.close();
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TEXT_COLOR);
            canvas.drawPath(path, paint);
            //Thicker outer edge
            path.reset();
            path.moveTo(x[0], y[0]);
            for (int i = 1; i < 10; i++) path.lineTo(x[i], y[i]);
            path.close();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(r * 0.13f);
            canvas.drawPath(path, paint);
        }
    }

    // ===================== "Change Theme" dialog =====================
    private void showThemeDialog() {
        final int[] color = {TEXT_COLOR | 0xFF000000};
        final boolean[] syncing = {false};
        final Dialog dialog = new Dialog(getContext);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final LinearLayout box = column();
        box.setPadding(dp(2), dp(2), dp(2), dp(2));

        final TextView title = settingsText("Change Theme", 22, true);
        title.setGravity(Gravity.CENTER);
        box.addView(title, new LinearLayout.LayoutParams(MATCH_PARENT, dp(36)));

        LinearLayout hexRow = new LinearLayout(getContext);
        hexRow.setGravity(Gravity.CENTER_VERTICAL);
        hexRow.setPadding(dp(8), dp(4), dp(8), dp(6));
        final View swatch = new View(getContext);
        hexRow.addView(swatch, new LinearLayout.LayoutParams(dp(30), dp(30)));
        final TextView hash = settingsText("#", 18, false);
        LinearLayout.LayoutParams hashLp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        hashLp.leftMargin = dp(6);
        hexRow.addView(hash, hashLp);
        final EditText hex = new EditText(getContext);
        hex.setSingleLine(true);
        hex.setTextSize(15);
        hex.setPadding(dp(6), 0, dp(6), 0);
        hex.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hex.setKeyListener(DigitsKeyListener.getInstance("0123456789abcdefABCDEF"));
        hex.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        hexRow.addView(hex, new LinearLayout.LayoutParams(dp(92), dp(36)));
        hexRow.addView(new View(getContext), new LinearLayout.LayoutParams(0, 1, 1));
        final TextView copy = settingsText("\u274F COPY\nCODE", 13, true);
        copy.setGravity(Gravity.CENTER);
        hexRow.addView(copy, new LinearLayout.LayoutParams(dp(76), dp(40)));
        box.addView(hexRow);

        LinearLayout sliders = column();
        sliders.setBackgroundColor(Color.parseColor("#403C3C"));
        sliders.setPadding(dp(5), dp(1), dp(5), dp(1));
        final String[] names = {"Red", "Green", "Blue"};
        final int[] channelColors = {0xFFFF0000, 0xFF00FF00, 0xFF0000FF};
        final int[] shifts = {16, 8, 0};
        final TextView[] labels = new TextView[3];
        final SeekBar[] bars = new SeekBar[3];
        for (int i = 0; i < 3; i++) {
            labels[i] = settingsText("", 13, false);
            labels[i].setTextColor(channelColors[i]);
            sliders.addView(labels[i]);
            bars[i] = styledSeek();
            bars[i].setMax(255);
            bars[i].getThumb().setColorFilter(channelColors[i], PorterDuff.Mode.SRC_IN);
            ((LayerDrawable) bars[i].getProgressDrawable())
                    .findDrawableByLayerId(android.R.id.progress)
                    .setColorFilter(channelColors[i], PorterDuff.Mode.SRC_IN);
            sliders.addView(bars[i], new LinearLayout.LayoutParams(MATCH_PARENT, dp(19)));
        }
        box.addView(sliders);

        final TextView hint = settingsText("Long Click on \"Dismiss\" to Restore Original", 14, true);
        hint.setGravity(Gravity.CENTER);
        box.addView(hint, new LinearLayout.LayoutParams(MATCH_PARENT, dp(24)));

        LinearLayout buttons = new LinearLayout(getContext);
        final TextView dismiss = leafButton("DISMISS", 13);
        buttons.addView(dismiss, new LinearLayout.LayoutParams(dp(88), dp(46)));
        buttons.addView(new View(getContext), new LinearLayout.LayoutParams(0, 1, 1));
        final TextView save = leafButton("SAVE", 13);
        buttons.addView(save, new LinearLayout.LayoutParams(dp(88), dp(46)));
        box.addView(buttons);

        //Repaints the dialog with the picked color. The menu changes only after SAVE
        final Runnable preview = new Runnable() {
            public void run() {
                int c = color[0];
                GradientDrawable border = roundShape(Color.BLACK, Color.TRANSPARENT, 8);
                border.setStroke(dp(2), c);
                box.setBackground(border);
                swatch.setBackgroundColor(c);
                title.setTextColor(c);
                hash.setTextColor(c);
                hex.setTextColor(c);
                hex.setBackground(roundShape(Color.BLACK, c, 6));
                copy.setTextColor(c);
                hint.setTextColor(c);
                dismiss.setTextColor(c);
                dismiss.setBackground(shape(Color.BLACK, c, 4, 12, 0, 6));
                save.setTextColor(c);
                save.setBackground(shape(Color.BLACK, c, 12, 4, 6, 0));
                for (int i = 0; i < 3; i++) {
                    labels[i].setText(names[i] + " (" + ((c >> shifts[i]) & 0xFF) + ")");
                }
            }
        };
        final Runnable syncBars = new Runnable() {
            public void run() {
                for (int i = 0; i < 3; i++) bars[i].setProgress((color[0] >> shifts[i]) & 0xFF);
            }
        };
        final Runnable syncHex = new Runnable() {
            public void run() {
                syncing[0] = true;
                hex.setText(String.format("%06X", color[0] & 0xFFFFFF));
                hex.setSelection(hex.length());
                syncing[0] = false;
            }
        };
        syncBars.run();
        syncHex.run();
        preview.run();

        SeekBar.OnSeekBarChangeListener channelListener = new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                color[0] = Color.rgb(bars[0].getProgress(), bars[1].getProgress(), bars[2].getProgress());
                syncHex.run();
                preview.run();
            }

            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        };
        for (SeekBar bar : bars) bar.setOnSeekBarChangeListener(channelListener);

        hex.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            public void afterTextChanged(Editable s) {
                if (syncing[0] || !s.toString().matches("[0-9a-fA-F]{6}")) return;
                color[0] = 0xFF000000 | Integer.parseInt(s.toString(), 16);
                syncBars.run();
                preview.run();
            }
        });
        final Runnable restoreCopy = new Runnable() {
            public void run() {
                copy.setText("\u274F COPY\nCODE");
            }
        };
        copy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ClipboardManager clipboard = (ClipboardManager) getContext.getSystemService(Context.CLIPBOARD_SERVICE);
                if (clipboard == null) return;
                clipboard.setPrimaryClip(ClipData.newPlainText("color",
                        String.format("#%06X", color[0] & 0xFFFFFF)));
                menuToast("Hex Code Copied To ClipBoard", Toast.LENGTH_SHORT);
                copy.setText("\u2713 COPIED!");
                copy.removeCallbacks(restoreCopy);
                copy.postDelayed(restoreCopy, 1500);
            }
        });
        dismiss.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        dismiss.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                themePrefs().edit().remove("color").apply();
                dialog.dismiss();
                applyTheme(DEFAULT_THEME);
                return true;
            }
        });
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                themePrefs().edit().putInt("color", color[0]).apply();
                dialog.dismiss();
                applyTheme(color[0]);
            }
        });

        dialog.setContentView(box, new ViewGroup.LayoutParams(dp(308), WRAP_CONTENT));
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            if (overlayRequired) window.setType(Build.VERSION.SDK_INT >= 26 ? 2038 : 2002);
        }
        dialog.show();
        if (window != null) window.setLayout(dp(308), WRAP_CONTENT);
    }

    //Eye icon of the "Change Title" field, drawn in code so no image resource is needed
    private class EyeView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        boolean slashed;

        EyeView(Context context) {
            super(context);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float u = Math.min(getWidth(), getHeight()) * 0.86f / 22; //The eye is 22 x 15 units
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TEXT_COLOR);
            path.reset();
            path.moveTo(cx, cy - 7.5f * u);
            path.cubicTo(cx - 5 * u, cy - 7.5f * u, cx - 9.3f * u, cy - 4.4f * u, cx - 11 * u, cy);
            path.cubicTo(cx - 9.3f * u, cy + 4.4f * u, cx - 5 * u, cy + 7.5f * u, cx, cy + 7.5f * u);
            path.cubicTo(cx + 5 * u, cy + 7.5f * u, cx + 9.3f * u, cy + 4.4f * u, cx + 11 * u, cy);
            path.cubicTo(cx + 9.3f * u, cy - 4.4f * u, cx + 5 * u, cy - 7.5f * u, cx, cy - 7.5f * u);
            path.close();
            canvas.drawPath(path, paint);
            paint.setColor(Color.BLACK);
            canvas.drawCircle(cx, cy, 5.2f * u, paint);
            paint.setColor(TEXT_COLOR);
            canvas.drawCircle(cx, cy, 2.4f * u, paint);
            if (slashed) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(Color.BLACK);
                paint.setStrokeWidth(4 * u);
                canvas.drawLine(cx - 9 * u, cy - 8 * u, cx + 9 * u, cy + 8 * u, paint);
                paint.setColor(TEXT_COLOR);
                paint.setStrokeWidth(1.8f * u);
                canvas.drawLine(cx - 9 * u, cy - 8 * u, cx + 9 * u, cy + 8 * u, paint);
            }
        }
    }
}
