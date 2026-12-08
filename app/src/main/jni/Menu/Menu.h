bool iconValid, settingsValid, initValid;

//Big letter cause crash
void setText(JNIEnv *env, jobject obj, const char* text){
    //https://stackoverflow.com/a/33627640/3763113
    //A little JNI calls here. You really really need a great knowledge if you want to play with JNI stuff
    //Html.fromHtml("");
    jclass html = (*env).FindClass(OBFUSCATE("android/text/Html"));
    jmethodID fromHtml = (*env).GetStaticMethodID(html, OBFUSCATE("fromHtml"), OBFUSCATE("(Ljava/lang/String;)Landroid/text/Spanned;"));

    //setText("");
    jclass textView = (*env).FindClass(OBFUSCATE("android/widget/TextView"));
    jmethodID setText = (*env).GetMethodID(textView, OBFUSCATE("setText"), OBFUSCATE("(Ljava/lang/CharSequence;)V"));

    //Java string
    jstring jstr = (*env).NewStringUTF(text);
    (*env).CallVoidMethod(obj, setText,  (*env).CallStaticObjectMethod(html, fromHtml, jstr));
}

jstring Icon(JNIEnv *env, jobject thiz) {
    iconValid = true;

    //Use https://www.base64encode.org/ to encode your image to base64
    return env->NewStringUTF(
            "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");
}

jstring IconWebViewData(JNIEnv *env, jobject thiz) {
    iconValid = true;
    //WebView support GIF animation. Upload your image or GIF on imgur.com or other sites

    // From internet (Requires android.permission.INTERNET)
    // return env->NewStringUTF(OBFUSCATE("https://i.imgur.com/SujJ85j.gif"));

    // Base64 html:
    // return env->NewStringUTF("data:image/png;base64, <encoded base64 here>");

    // To disable it, return NULL. It will use normal image above:
    // return NULL

    //return env->NewStringUTF(OBFUSCATE_KEY("https://i.imgur.com/SujJ85j.gif", 'u'));
    return NULL;
}

//Turns a C array into a Java String[]
static jobjectArray toJavaArray(JNIEnv *env, const char **items, int count) {
    jobjectArray ret = (jobjectArray)
            env->NewObjectArray(count, env->FindClass(OBFUSCATE("java/lang/String")),
                                env->NewStringUTF(""));
    for (int i = 0; i < count; i++) {
        jstring item = env->NewStringUTF(items[i]);
        env->SetObjectArrayElement(ret, i, item);
        env->DeleteLocalRef(item);
    }
    return ret;
}

//********** Settings screen (star button). Items are shown in this order **********//
//Do not change the negative numbers, Menu.java uses them to know what each item does
jobjectArray SettingsList(JNIEnv *env, jobject activityObject) {
    const char *features[] = {
            OBFUSCATE("Category_Settings"),
            OBFUSCATE("RichTextView_DEVICE_INFO"), //Date / time / battery box
            OBFUSCATE("-3_Toggle_Auto size vertically"),
            OBFUSCATE("-4_Toggle_Disable Box Touch"),
            OBFUSCATE("-5_Toggle_Disable Input Focus"),
            OBFUSCATE("Category_Menu"),
            OBFUSCATE("-7_InputText_Change Title"),
            OBFUSCATE("-8_SeekBar_Icon Size_24_80"), //Name_Min_Max
            OBFUSCATE("-9_SeekBar_Icon Opacity_10_100"),
            OBFUSCATE("-10_SeekBar_Spin Icon_0_100"),
            OBFUSCATE("-11_SeekBar_Menu Opacity_10_100"),
            OBFUSCATE("-12_Button_Change Theme"),
            OBFUSCATE("-13_Button_Hide Menu"),
            OBFUSCATE("-14_Button_Kill Menu"),
    };

    settingsValid = true;

    return toJavaArray(env, features, sizeof features / sizeof features[0]);
}

//********** "Define Lib" page **********//
jobjectArray DefineLibList(JNIEnv *env, jobject activityObject) {
    const char *features[] = {
            OBFUSCATE("Category_Define Lib"),
            OBFUSCATE("-20_InputText_Write Lib Name"),
            OBFUSCATE("RichTextView_LIB_INFO"), //Package, lib status and device info
            OBFUSCATE("-21_Button_Refresh"),
    };

    return toJavaArray(env, features, sizeof features / sizeof features[0]);
}

//********** "Connect with me on" page **********//
//Format: ButtonLink_Name_Link. Put your own links here, an empty link shows "Link is not set"
jobjectArray ConnectList(JNIEnv *env, jobject activityObject) {
    const char *features[] = {
            OBFUSCATE("Category_Connect with me on"),
            OBFUSCATE("ButtonLink_Youtube_https://www.youtube.com/@BillionzGaming"),
            OBFUSCATE("ButtonLink_Telegram_https://t.me/+710R9dqJ3XUxNTI0"),
            OBFUSCATE("ButtonLink_Telegram Backup_https://t.me/AboutBillionzGaming"),
            OBFUSCATE("ButtonLink_Instagram_https://www.instagram.com/imbillionzgaming"),
            OBFUSCATE("ButtonLink_Website_https://www.billionzgaming.xyz/"),
            OBFUSCATE("RichTextView_If you want to connect with the developer, use the buttons above"),
    };

    return toJavaArray(env, features, sizeof features / sizeof features[0]);
}

//********** "Manual" window (tap the star) **********//
//One line = one page. Format: PageName_Text. The text supports simple HTML.
//A page name can be "Title|PageName" to change the big title (the last page uses "Outro|Credits & Thanks").
//Links: <a href="RRGGBB|Name">text</a>. Name is a button of the Connect page (Youtube, Telegram...) or a full link
jobjectArray ManualList(JNIEnv *env, jobject activityObject) {
    const char *pages[] = {
            OBFUSCATE("Introduction_<b>Welcome to <font color=\"#3498DB\">Billionz Gaming Offset Tester</font></b><br>"
                      "Your Reverse Engineering Companion.<br><br>"
                      "The <b>Offset Tester</b> is a powerful and versatile tool designed to streamline the process of reverse engineering library offsets and testing them in real-time. "
                      "This multi-functional tool empowers you to test various data types and quickly identify the offsets that work best for your specific needs.<br>"
                      "<h2>Here's a quick breakdown of the essential steps:</h2>"
                      "<b><u>1. Setting Your Target Library</u>:</b><br>"
                      "The first and most crucial step is to define the target library you want to work with. "
                      "This information is essential for the <b>Offset Tester</b> to function correctly. "
                      "You can specify the library name in the settings. "
                      "If you leave this field blank, the tool will automatically default to \"libil2cpp.so.\"<br><br>"
                      "<b><u>2. Knowing Your Target DataType</u>:</b><br>"
                      "Ensure you know the right datatype you are hooking to avoid conflict. "
                      "If your datatype isn't found, you can message the developer to add them.<br><br>"
                      "<b><u>3. Knowing The Function</u>:</b><br>"
                      "You should know which function suits your target offset better."
                      "<h2>Key Benefits of the Offset Tester:</h2>"
                      "<b>&#8226; Real-time Testing:</b><br>"
                      "Test your offsets instantly and observe the results in real-time, saving you valuable time and effort.<br>"
                      "<b>&#8226; Multi-functional:</b><br>"
                      "Support for various data types enables you to test and analyze offsets for diverse applications.<br>"
                      "<b>&#8226; Streamlined Process:</b><br>"
                      "Simplify the reverse engineering process by providing a dedicated and user-friendly platform for offset testing.<br><br>"
                      "<b><u>Important Note:</u></b><br>"
                      "Please be aware that the <b>Offset Tester</b> does not support hooking the same offset twice. "
                      "Once an offset has been inputted and hooked, it cannot be used again unless the tool is restarted. "
                      "This ensures stability and prevents conflicts during the hooking process."
                      "<h2>Contributions and Requests:</h2>"
                      "Contributions and requests are accepted! Kindly use the links in the settings to connect with us and share your ideas or feedback. "
                      "Your input matters a lot to us.<br><br>"
                      "The <b>Offset Tester</b> is your go-to tool for efficiently and effectively reverse engineering library offsets. "
                      "Start your reverse engineering journey today and unlock the full potential of your target library!"),
            OBFUSCATE("Offset Patching_The <b>Offset Patching</b> feature in the <b>Offset Tester</b> is where precision meets simplicity. "
                      "This function allows you to effortlessly input your target offset and the desired hex values, instantly applying patches to your library.<br><br>"
                      "But don't worry about making permanent changes&#8212;our <b>Restore</b> function lets you reverse any patches with a single click, ensuring that you can experiment without risk.<br><br>"
                      "For those who prefer a quicker method, the <b>Easy Patching</b> feature is your best friend. "
                      "It enables you to select the desired hex from a pre-added range, eliminating the need to manually input hex values&#8212;<i>no stress, just results.</i><br><br>"
                      "Need to find the perfect hex code? The <b>Hex Codes</b> button provides a comprehensive list of various datatype hex codes, "
                      "all thanks to the invaluable contributions from <b><a href=\"3498DB|https://t.me/ZLI_HACKS\">Draco</a></b>. "
                      "This collection ensures you always have the right code at your fingertips, making the patching process smoother than ever."),
            OBFUSCATE("Offset Hooking_<b>Offset Hooking</b> in the <b>Offset Tester</b> offers powerful functionality for those who want more control over their offsets.<br><br>"
                      "Supporting a wide range of data types such as <i>bool, int, float, string</i>, and more, it is versatile enough to handle various applications.<br><br>"
                      "With <b>Offset Hooking</b>, you can seamlessly hook both static and dynamic offsets, giving you flexibility in how you modify your target library.<br><br>"
                      "The tool supports direct hooking, allowing you to input your desired values or text directly&#8212;ensuring precise control over modifications.<br><br>"
                      "Although this feature can return values back to their original state, it's important to note that it may not be as reliable as the <b>Offset Patching Restore</b> function.<br><br>"
                      "Nonetheless, <b>Offset Hooking</b> remains a robust tool for implementing complex and customizable changes, perfect for users seeking more control."),
            OBFUSCATE("Field Offset Hooking_<b>Field Hooking</b> in the <b>Offset Tester</b> is designed to hook field offsets seamlessly, regardless of the update type or classes involved.<br><br>"
                      "This function is divided into three key parts, each providing unique capabilities for a comprehensive modding experience.<br><br>"
                      "<b>Update Part:</b> The Update Part allows you to input multiple offset types, enabling the use of different offsets, no matter how varied they are. "
                      "If you're concerned about slow update calls, worry no more! "
                      "The update mechanism in this tool loops instances incredibly fast&#8212;running faster than traditional updates&#8212;allowing you to patch your field offsets in milliseconds. "
                      "Speed is key here, and we've got you covered to ensure a smooth and efficient experience.<br><br>"
                      "<b>Linking Classes Part:</b> This part offers the flexibility to connect updates to other classes and use class instances on your field offsets. "
                      "You can link fields (both static and normal), methods (static and normal), lists, arrays, and more. It's incredibly versatile! "
                      "However, if you don't need to use linked classes, you can simply leave this field blank&#8212;no harm done. "
                      "Just be cautious of inputting incorrect offsets or unnecessary data, as that may lead to crashes or failed hooks.<br><br>"
                      "<b>Datatype Part:</b> The Datatype Part supports a wide array of data types, such as <i>bool, int, float, string, Color</i>, and even <i>color</i>. "
                      "This enables you to set your target offset, define your values, and hook them effortlessly. "
                      "Additionally, there's a feature to turn off certain functions, but do note that values only return to their original state if the offset allows it."),
            OBFUSCATE("Void Offset Hooking_<b>Void Hooking</b> in the <b>Offset Tester</b> provides several versatile options for hooking void functions. "
                      "Whether you're working with static or non-static voids, or need to hook with or without an update, this feature has you covered.<br><br>"
                      "<b>Void Hooking Without Update:</b> This option is ideal when the class you're working with has no update offset or class linking capability. "
                      "It allows you to set your offset and desired value or text, then hook the function to enable or disable features. "
                      "However, note that values will only revert to their original state if the offset allows it. "
                      "This is a great solution when class updates aren't required for void hooking.<br><br>"
                      "<b>Hooking Static Void:</b> Static void functions don't require updates, making this method perfect for hooking them. "
                      "Simply set your offset and desired value or text, and the function will enable or disable the feature instantly. "
                      "With execution happening within milliseconds, your static hooks will run quickly, even if they're called later in the process. "
                      "Values return to their original state only if the offset permits.<br><br>"
                      "<b>Void Hooking Using Update:</b> When the class has an update offset, this method is your best bet. "
                      "It allows you to hook the void using updates, set your offset, and define the desired value or text. "
                      "The function can enable or disable the feature, and like the others, values will return to their original state if supported by the offset. "
                      "Additionally, this method includes an instance looping mechanism for fast execution, even if updates are slow. "
                      "It supports class linking, allowing you to hook offsets from another class, and offers multiple data types for customization."),
            OBFUSCATE("Get Original Values_<b>Get Original Value</b> in the <b>Billionz Gaming Offset Tester</b> provides a wide range of options to retrieve the current values of your offsets in real-time. "
                      "Whether you're working with static or non-static voids, need to get original values with or without updates, or even retrieve values from a list, this feature has you covered.<br><br>"
                      "<b>Get Original Value Without Update:</b> This option is ideal when the class you're working with has no update offset or class linking capability. "
                      "It allows you to set your offset and retrieve the original value or text in real-time. "
                      "It supports both normal method and void offsets, with various data types available for each.<br><br>"
                      "<b>Get Static Original Value:</b> For static original values, this method is ideal as static functions don't require updates. "
                      "Simply set your offset and retrieve the original value or text instantly.<br>"
                      "The execution is swift, happening within milliseconds, ensuring you get static values quickly, even if they're called later in the process. "
                      "Note that this method is specifically for static void offsets.<br><br>"
                      "<b>Get Original Value Using Update:</b> When the class has an update offset, this method is your go-to choice. "
                      "It allows you to retrieve the original values of offsets using updates. "
                      "Set your offset and enable the function to get the current value or text in real-time. "
                      "This method supports retrieving values for normal methods, fields, and void offsets.<br>"
                      "It also includes an instance looping mechanism to ensure fast execution, even with slow updates. "
                      "Additionally, it supports class linking, allowing you to retrieve offsets from other classes, but it doesn't support connecting through lists or arrays. "
                      "Multiple data types are supported for flexibility.<br><br>"
                      "<b>Get Original Value in List:</b> If you're dealing with multiple entities or unsure whether an update works across instances, this method is the best choice. "
                      "It allows you to retrieve the original values of offsets, separating them by instance, and get the current value or text for each entity. "
                      "This method supports normal methods, fields, and void offsets, and includes an instance management mechanism that can loop through (current/all/none) instances and clear invalid instances.<br>"
                      "It also offers a <b>Clear Instance</b> function to manually remove instances when an offset is no longer valid or using automatic mode via offsets (e.g., OnDestroy, OnWin, IsDead). "
                      "This function supports class linking, including connection through lists and arrays, and offers multiple data types for customization."),
            OBFUSCATE("Outro|Credits & Thanks_If you've read this far, it means you now have a solid understanding of how the <b>Offset Tester Tool</b> works. "
                      "However, if there are any aspects you still find unclear, don't worry! "
                      "I'll be uploading a comprehensive tutorial soon, showcasing this tool in action, and guiding you step-by-step through its use. "
                      "This tool was meticulously <b>developed and designed by <a href=\"FE0000|https://t.me/IMBIllionzGaming\">Billionz Gaming</a></b>. "
                      "Special thanks go to everyone who has supported the project in one way or another. "
                      "Your contributions have made this tool a reality. "
                      "We encourage you to connect with us through the links provided in the settings or below to contribute, request new features, or simply join our community. "
                      "Your feedback is invaluable in helping us improve and grow. Let's keep building something amazing together!<br>"
                      "<b><a href=\"FF008C|https://www.instagram.com/billionzgamingvip\">INSTAGRAM</a></b><br>"
                      "<b><a href=\"4386FE|Telegram\">TELEGRAM</a></b><br>"
                      "<b><a href=\"FE0000|https://www.youtube.com/@BillionzGaming1\">YOUTUBE</a></b><br>"
                      "<b><a href=\"00FF01|Website\">WEBSITE</a></b><br>"
                      "We look forward to having you as part of the <a href=\"000000|https://t.me/IMBIllionzGaming\"><b><u>Billionz Gaming</u></b></a> community! "
                      "Stay tuned for future updates, tools, and tutorials. "
                      "Your journey into reverse engineering has just begun, and we're here to help you every step of the way!"),
    };

    return toJavaArray(env, pages, sizeof pages / sizeof pages[0]);
}
