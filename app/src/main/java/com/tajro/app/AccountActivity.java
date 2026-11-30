package com.tajro.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.method.TransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.FirebaseException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.net.HttpURLConnection;
import java.net.URL;

public class AccountActivity extends Activity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText nameInput;
    private EditText loginInput;
    private EditText passwordInput;
    private EditText verificationCodeInput;

    private TextView statusText;
    private TextView modeTitle;

    private Button emailModeButton;
    private Button phoneModeButton;
    private Button registerButton;
    private Button loginButton;
    private Button verifyCodeButton;
    private Button saveProfileButton;
    private Button logoutButton;
    private Button deleteAccountButton;

    private int themeColor;

    private String appliedLanguage;

    // مقصدی که پس از ورود موفق باید باز شود
    private String destinationAfterLogin;

    // 0 = ورود
    // 1 = ثبت نام
    private int accountMode = 0;

    // false = ایمیل
    // true = شماره تلفن
    private boolean phoneMode = false;

    private String verificationId;
    private PhoneAuthProvider.ForceResendingToken resendToken;

    // 0 = بدون درخواست
    // 1 = ثبت نام با شماره
    // 2 = ورود با شماره
    private int phoneVerificationMode = 0;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(
                LanguageManager.applyLanguage(newBase)
        );
    }

    private String arabicText(String fa) {
        // نصوص حالة الحساب تحتوي على معلومات متغيرة مثل البريد أو رقم الهاتف.
        if (fa.startsWith("✅ وارد شده\u200cاید\n\n")) {
            if (fa.contains("اطلاعات شخصی شما مخفی است")) {
                return "✅ تم تسجيل الدخول\n\n" +
                        "🟢 متصل الآن\n\n" +
                        "👁️ معلوماتك الشخصية مخفية";
            }
            if (fa.contains("ایمیل:\n")) {
                return "✅ تم تسجيل الدخول\n\n" +
                        "🟢 متصل الآن\n\n" +
                        "البريد الإلكتروني:\n" +
                        fa.substring(fa.indexOf("ایمیل:\n") + "ایمیل:\n".length());
            }
            if (fa.contains("شماره تلفن:\n")) {
                return "✅ تم تسجيل الدخول\n\n" +
                        "🟢 متصل الآن\n\n" +
                        "رقم الهاتف:\n" +
                        fa.substring(fa.indexOf("شماره تلفن:\n") + "شماره تلفن:\n".length());
            }
        }

        switch (fa) {
            case "👤 اکانت من": return "👤 حسابي";
            case "🔐 ورود": return "🔐 تسجيل الدخول";
            case "📝 ثبت‌نام": return "📝 إنشاء حساب";
            case "📧 ایمیل": return "📧 البريد الإلكتروني";
            case "📱 شماره تلفن": return "📱 رقم الهاتف";
            case "نام شما": return "اسمك";
            case "ایمیل یا شماره تلفن خود را وارد کنید": return "أدخل بريدك الإلكتروني أو رقم هاتفك";
            case "رمز ورود": return "كلمة المرور";
            case "کد تأیید SMS را وارد کنید": return "أدخل رمز التحقق عبر SMS";
            case "✅ تأیید کد": return "✅ تأكيد الرمز";
            case "💾 ذخیره نام": return "💾 حفظ الاسم";
            case "🚪 خروج": return "🚪 تسجيل الخروج";
            case "🗑️ حذف دائمی حساب": return "🗑️ حذف الحساب نهائياً";
            case "از حساب خارج شدید 🔒": return "تم تسجيل الخروج من الحساب 🔒";
            case "اول وارد حساب شوید": return "يرجى تسجيل الدخول أولاً";
            case "حذف دائمی حساب؟": return "هل تريد حذف الحساب نهائياً؟";
            case "این کار اطلاعات حساب شما را به‌طور دائم حذف می‌کند.": return "سيؤدي هذا الإجراء إلى حذف بيانات حسابك نهائياً.";
            case "انصراف": return "إلغاء";
            case "حذف کن": return "احذف";
            case "🔐 ورود به حساب": return "🔐 تسجيل الدخول إلى الحساب";
            case "📝 ساخت حساب جدید": return "📝 إنشاء حساب جديد";
            case "شماره تلفن خود را وارد کنید": return "أدخل رقم هاتفك";
            case "ایمیل خود را وارد کنید": return "أدخل بريدك الإلكتروني";
            case "ایمیل و رمز ورود را وارد کنید": return "أدخل البريد الإلكتروني وكلمة المرور";
            case "رمز ورود باید حداقل ۶ حرف باشد": return "يجب أن تتكون كلمة المرور من 6 أحرف على الأقل";
            case "اکانت با موفقیت ساخته شد 🎉": return "تم إنشاء الحساب بنجاح 🎉";
            case "خطا: ": return "خطأ: ";
            case "شماره تلفن را وارد کنید": return "أدخل رقم الهاتف";
            case "نام نمایشی را وارد کنید": return "أدخل الاسم الظاهر";
            case "ورود موفق بود ✅": return "تم تسجيل الدخول بنجاح ✅";
            case "ورود ناموفق: ": return "فشل تسجيل الدخول: ";
            case "این روش ورود فعلاً در دسترس نیست.": return "طريقة تسجيل الدخول هذه غير متاحة حالياً.";
            case "کد تأیید به شماره شما ارسال شد 📱": return "تم إرسال رمز التحقق إلى رقمك 📱";
            case "ابتدا کد SMS را درخواست کنید": return "اطلب رمز SMS أولاً";
            case "کد تأیید را وارد کنید": return "أدخل رمز التحقق";
            case "درخواست تأیید شماره معتبر نیست. دوباره شماره را وارد کنید.": return "طلب التحقق من الرقم غير صالح. أدخل الرقم مرة أخرى.";
            case "کاربر": return "مستخدم";
            case "اکانت با شماره تلفن ساخته شد 🎉": return "تم إنشاء الحساب برقم الهاتف 🎉";
            case "ورود با شماره موفق بود ✅": return "تم تسجيل الدخول برقم الهاتف بنجاح ✅";
            case "تأیید کد ناموفق: ": return "فشل تأكيد الرمز: ";
            case "ابتدا وارد حساب شوید": return "يرجى تسجيل الدخول أولاً";
            case "نام شما ذخیره شد ✅": return "تم حفظ اسمك ✅";
            case "خطا در ذخیره نام: ": return "خطأ في حفظ الاسم: ";
            case "🔒 وارد حساب نشده‌اید": return "🔒 لم يتم تسجيل الدخول إلى الحساب";
            case "تأیید خروج از حساب": return "تأكيد تسجيل الخروج من الحساب";
            case "آیا مطمئن هستید که می‌خواهید از حساب خارج شوید؟": return "هل أنت متأكد أنك تريد تسجيل الخروج؟";
            case "لغو": return "إلغاء";
            case "تأیید خروج": return "تسجيل الخروج";
            case "نام خود را وارد کنید": return "أدخل اسمك";
            case "توکن ورود دریافت نشد.": return "تعذر الحصول على رمز تسجيل الدخول.";
            case "پاک‌سازی فایل‌ها موفق نشد.": return "تعذر تنظيف الملفات.";
            case "حساب حذف شد.": return "تم حذف الحساب.";
            case "فایل‌ها پاک شدند؛ حذف حساب ناموفق بود. دوباره وارد شوید و تلاش کنید.": return "تم تنظيف الملفات، لكن تعذر حذف الحساب. سجّل الدخول مرة أخرى وحاول.";
            case "پاک‌سازی انجام نشد؛ حساب حذف نشد. ": return "تعذرت عملية التنظيف؛ لم يتم حذف الحساب. ";
            default: return fa;
        }
    }

    private String text(
            String fa,
            String en,
            String ps,
            String ur,
            String hi
    ) {
        String lang = LanguageManager.getLanguage(this);

        if ("ar".equals(lang)) {
            return arabicText(fa);
        }

        if ("en".equals(lang)) {
            return en;
        }

        if ("ps".equals(lang)) {
            return ps;
        }

        if ("ur".equals(lang)) {
            return ur;
        }

        if ("hi".equals(lang)) {
            return hi;
        }

        return fa;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        appliedLanguage =
                LanguageManager.getLanguage(this);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        destinationAfterLogin = getIntent().getStringExtra("open_after_login");

        themeColor =
                ThemeManager.getThemeColor(this);

        createAccountScreen();

        showCurrentUser();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        destinationAfterLogin = intent.getStringExtra("open_after_login");
    }

    // پس از ورود موفق، کاربر را به بخشی که انتخاب کرده بود برمی‌گرداند.
    private void openRequestedDestination() {
        String destination = destinationAfterLogin;
        destinationAfterLogin = null;

        if ("chat".equals(destination)) {
            Intent intent = new Intent(this, ChatActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        } else if ("experiences".equals(destination)) {
            Intent intent = new Intent(this, ExperienceListActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        }
    }

    // ==========================================
    // ساخت صفحه حساب
    // ==========================================

    private void createAccountScreen() {

        LinearLayout layout =
                new LinearLayout(this);

        layout.setOrientation(
                LinearLayout.VERTICAL
        );

        layout.setPadding(
                dp(20),
                dp(28),
                dp(20),
                dp(28)
        );

        layout.setBackgroundColor(
                ThemeManager.getBackgroundColor(this)
        );

        TextView title =
                new TextView(this);

        title.setText(
                text(
                        "👤 اکانت من",
                        "👤 My Account",
                        "👤 زما اکاونټ",
                        "👤 میرا اکاؤنٹ",
                        "👤 मेरा अकाउंट"
                )
        );

        title.setTextSize(27);
        title.setTextColor(themeColor);
        title.setTypeface(
                Typeface.DEFAULT,
                Typeface.BOLD
        );

        title.setGravity(Gravity.CENTER);

        title.setPadding(
                0,
                0,
                0,
                dp(22)
        );

        layout.addView(title);

        // ==========================================
        // انتخاب حالت
        // ==========================================

        LinearLayout modeLayout =
                new LinearLayout(this);

        modeLayout.setOrientation(
                LinearLayout.HORIZONTAL
        );

        modeLayout.setGravity(
                Gravity.CENTER
        );

        Button loginModeButton =
                new Button(this);

        loginModeButton.setText(
                text(
                        "🔐 ورود",
                        "🔐 Login",
                        "🔐 ننوتل",
                        "🔐 لاگ اِن",
                        "🔐 लॉग इन"
                )
        );

        styleButton(loginModeButton);

        Button registerModeButton =
                new Button(this);

        registerModeButton.setText(
                text(
                        "📝 ثبت‌نام",
                        "📝 Sign Up",
                        "📝 نوم‌لیکنه",
                        "📝 رجسٹریشن",
                        "📝 साइन अप"
                )
        );

        styleButton(registerModeButton);

        modeLayout.addView(
                loginModeButton,
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        modeLayout.addView(
                registerModeButton,
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        layout.addView(modeLayout);

        modeTitle =
                new TextView(this);

        modeTitle.setTextSize(18);
        modeTitle.setTextColor(themeColor);
        modeTitle.setGravity(Gravity.CENTER);
        modeTitle.setTypeface(
                Typeface.DEFAULT,
                Typeface.BOLD
        );

        modeTitle.setPadding(
                0,
                dp(18),
                0,
                dp(12)
        );

        layout.addView(modeTitle);

        // ==========================================
        // انتخاب ایمیل / شماره
        // ==========================================

        LinearLayout methodLayout =
                new LinearLayout(this);

        methodLayout.setOrientation(
                LinearLayout.HORIZONTAL
        );

        methodLayout.setGravity(
                Gravity.CENTER
        );

        emailModeButton =
                new Button(this);

        emailModeButton.setText(
                text(
                        "📧 ایمیل",
                        "📧 Email",
                        "📧 برېښنالیک",
                        "📧 ای میل",
                        "📧 ईमेल"
                )
        );

        styleButton(emailModeButton);

        phoneModeButton =
                new Button(this);

        phoneModeButton.setText(
                text(
                        "📱 شماره تلفن",
                        "📱 Phone",
                        "📱 د تلیفون شمېره",
                        "📱 فون نمبر",
                        "📱 फोन नंबर"
                )
        );

        styleButton(phoneModeButton);
        phoneModeButton.setVisibility(View.GONE);

        methodLayout.addView(
                emailModeButton,
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        layout.addView(methodLayout);

        // ==========================================
        // نام نمایشی
        // ==========================================

        nameInput =
                new EditText(this);

        nameInput.setHint(
                text(
                        "نام شما",
                        "Your name",
                        "ستاسو نوم",
                        "آپ کا نام",
                        "आपका नाम"
                )
        );

        nameInput.setSingleLine(true);

        layout.addView(nameInput);
        styleInputField(nameInput);

        // ==========================================
        // ایمیل یا شماره تلفن
        // ==========================================

        loginInput =
                new EditText(this);

        loginInput.setHint(
                text(
                        "ایمیل یا شماره تلفن خود را وارد کنید",
                        "Enter your email or phone number",
                        "خپل برېښنالیک یا د تلیفون شمېره دننه کړئ",
                        "اپنا ای میل یا فون نمبر درج کریں",
                        "अपना ईमेल या फोन नंबर दर्ज करें"
                )
        );

        loginInput.setSingleLine(true);

        loginInput.setInputType(
                InputType.TYPE_CLASS_TEXT
        );

        layout.addView(loginInput);
        styleInputField(loginInput);

        // ==========================================
        // رمز ورود
        // ==========================================

        passwordInput =
                new EditText(this);

        passwordInput.setHint(
                text(
                        "رمز ورود",
                        "Password",
                        "پټ نوم",
                        "پاس ورڈ",
                        "पासवर्ड"
                )
        );

        passwordInput.setSingleLine(true);

        passwordInput.setInputType(
                InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_PASSWORD
        );

        // از همان ابتدا تمام نویسه‌ها مخفی می‌مانند؛ حتی نویسهٔ آخر هنگام تایپ.
        passwordInput.setTransformationMethod(
                new AlwaysMaskedPasswordTransformationMethod()
        );

        layout.addView(passwordInput);
        styleInputField(passwordInput);

        // styleInputField() calls setSingleLine(true), which can replace
        // the password transformation. Reapply masking after styling.
        passwordInput.setTransformationMethod(
                new AlwaysMaskedPasswordTransformationMethod()
        );

        attachPasswordEye(passwordInput);

        // ==========================================
        // کد SMS
        // ==========================================

        verificationCodeInput =
                new EditText(this);

        verificationCodeInput.setHint(
                text(
                        "کد تأیید SMS را وارد کنید",
                        "Enter SMS verification code",
                        "د SMS د تایید کوډ دننه کړئ",
                        "SMS تصدیقی کوڈ درج کریں",
                        "SMS सत्यापन कोड दर्ज करें"
                )
        );

        verificationCodeInput.setSingleLine(true);

        verificationCodeInput.setInputType(
                InputType.TYPE_CLASS_NUMBER
        );

        verificationCodeInput.setVisibility(
                View.GONE
        );

        layout.addView(
                verificationCodeInput
        );
        styleInputField(verificationCodeInput);

        // ==========================================
        // دکمه ثبت نام
        // ==========================================

        registerButton =
                new Button(this);

        registerButton.setText(
                text(
                        "📝 ثبت‌نام",
                        "📝 Sign Up",
                        "📝 نوم‌لیکنه",
                        "📝 رجسٹریشن",
                        "📝 साइन अप"
                )
        );

        styleButton(registerButton);

        layout.addView(registerButton);

        // ==========================================
        // دکمه ورود
        // ==========================================

        loginButton =
                new Button(this);

        loginButton.setText(
                text(
                        "🔐 ورود",
                        "🔐 Login",
                        "🔐 ننوتل",
                        "🔐 لاگ اِن",
                        "🔐 लॉग इन"
                )
        );

        styleButton(loginButton);

        layout.addView(loginButton);

        // ==========================================
        // دکمه تأیید کد
        // ==========================================

        verifyCodeButton =
                new Button(this);

        verifyCodeButton.setText(
                text(
                        "✅ تأیید کد",
                        "✅ Verify Code",
                        "✅ کوډ تایید کړئ",
                        "✅ کوڈ کی تصدیق کریں",
                        "✅ कोड सत्यापित करें"
                )
        );

        styleButton(verifyCodeButton);

        verifyCodeButton.setVisibility(
                View.GONE
        );

        layout.addView(
                verifyCodeButton
        );

        // ==========================================
        // ذخیره پروفایل
        // ==========================================

        saveProfileButton =
                new Button(this);

        saveProfileButton.setText(
                text(
                        "💾 ذخیره نام",
                        "💾 Save Name",
                        "💾 نوم خوندي کړئ",
                        "💾 نام محفوظ کریں",
                        "💾 नाम सेव करें"
                )
        );

        styleButton(saveProfileButton);

        layout.addView(
                saveProfileButton
        );

        // ==========================================
        // خروج
        // ==========================================

        logoutButton =
                new Button(this);

        logoutButton.setText(
                text(
                        "🚪 خروج",
                        "🚪 Logout",
                        "🚪 وتل",
                        "🚪 لاگ آؤٹ",
                        "🚪 लॉग आउट"
                )
        );

        styleButton(logoutButton);

        layout.addView(
                logoutButton
        );

        // ==========================================
        // حذف دائمی حساب
        // ==========================================
        deleteAccountButton = new Button(this);
        deleteAccountButton.setText(text(
                "🗑️ حذف دائمی حساب",
                "🗑️ Delete Account Permanently",
                "🗑️ حساب د تل لپاره ړنګول",
                "🗑️ اکاؤنٹ مستقل حذف کریں",
                "🗑️ खाता स्थायी रूप से हटाएँ"
        ));
        styleButton(deleteAccountButton);
        layout.addView(deleteAccountButton);

        // ==========================================
        // وضعیت
        // ==========================================

        statusText =
                new TextView(this);

        statusText.setTextSize(16);
        statusText.setTextColor(ThemeManager.getNormalTextColor(this));
        statusText.setBackground(createCardBackground());
        statusText.setElevation(dp(2));

        statusText.setGravity(
                Gravity.CENTER
        );

        statusText.setPadding(
                dp(16),
                dp(18),
                dp(16),
                dp(18)
        );

        layout.addView(statusText);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setClipToPadding(false);
        scrollView.setBackgroundColor(ThemeManager.getBackgroundColor(this));
        scrollView.addView(
                layout,
                new ScrollView.LayoutParams(
                        ScrollView.LayoutParams.MATCH_PARENT,
                        ScrollView.LayoutParams.WRAP_CONTENT
                )
        );
        setContentView(scrollView);

        // حالت اولیه: ورود با ایمیل
        accountMode = 0;
        phoneMode = false;

        updateScreen();

        // ==========================================
        // ورود
        // ==========================================

        loginModeButton.setOnClickListener(v -> {

            accountMode = 0;

            verificationId = null;
            resendToken = null;
            phoneVerificationMode = 0;

            verificationCodeInput.setText("");

            updateScreen();
        });

        // ==========================================
        // ثبت نام
        // ==========================================

        registerModeButton.setOnClickListener(v -> {

            accountMode = 1;

            verificationId = null;
            resendToken = null;
            phoneVerificationMode = 0;

            verificationCodeInput.setText("");

            updateScreen();
        });

        // ==========================================
        // ایمیل
        // ==========================================

        emailModeButton.setOnClickListener(v -> {

            phoneMode = false;

            verificationId = null;
            resendToken = null;
            phoneVerificationMode = 0;

            verificationCodeInput.setText("");

            updateScreen();
        });

        // ==========================================
        // شماره تلفن
        // ==========================================

        phoneModeButton.setOnClickListener(v -> {

            phoneMode = true;

            verificationId = null;
            resendToken = null;
            phoneVerificationMode = 0;

            verificationCodeInput.setText("");

            updateScreen();
        });

        // ==========================================
        // ثبت نام
        // ==========================================

        registerButton.setOnClickListener(v ->
                registerUser()
        );

        // ==========================================
        // ورود
        // ==========================================

        loginButton.setOnClickListener(v ->
                loginUser()
        );

        // ==========================================
        // تأیید کد
        // ==========================================

        verifyCodeButton.setOnClickListener(v ->
                verifyPhoneCode()
        );

        // ==========================================
        // ذخیره پروفایل
        // ==========================================

        saveProfileButton.setOnClickListener(v ->
                saveProfile()
        );

        // ==========================================
        // خروج
        // ==========================================

        logoutButton.setOnClickListener(v -> {

            // خروج فقط پس از تأیید صریح کاربر انجام می‌شود.
            new AlertDialog.Builder(AccountActivity.this)
                    .setTitle(text(
                            "تأیید خروج از حساب",
                            "Confirm logout",
                            "له حساب څخه د وتلو تایید",
                            "اکاؤنٹ سے لاگ آؤٹ کی تصدیق",
                            "लॉग आउट की पुष्टि"
                    ))
                    .setMessage(text(
                            "آیا مطمئن هستید که می‌خواهید از حساب خارج شوید؟",
                            "Are you sure you want to log out?",
                            "ایا ډاډه یاست چې له حساب څخه وتل غواړئ؟",
                            "کیا آپ واقعی اپنے اکاؤنٹ سے لاگ آؤٹ کرنا چاہتے ہیں؟",
                            "क्या आप वाकई लॉग आउट करना चाहते हैं?"
                    ))
                    .setNegativeButton(text(
                            "لغو",
                            "Cancel",
                            "لغوه",
                            "منسوخ",
                            "रद्द करें"
                    ), (dialog, which) -> dialog.dismiss())
                    .setPositiveButton(text(
                            "تأیید خروج",
                            "Log out",
                            "وتل",
                            "لاگ آؤٹ",
                            "लॉग आउट"
                    ), (dialog, which) -> {

                        FirebaseUser user = auth.getCurrentUser();
                        if (user != null) {
                            // ثبت وضعیت آفلاین آغاز می‌شود؛ خروج محلی منتظر شبکه نمی‌ماند.
                            setUserOffline(user.getUid());
                        }

                        auth.signOut();
                        AppLockManager.lockSession(AccountActivity.this);
                        clearLoginFields();

                        Toast.makeText(
                                AccountActivity.this,
                                text(
                                        "از حساب خارج شدید 🔒",
                                        "You have logged out 🔒",
                                        "تاسو له حساب څخه ووتل 🔒",
                                        "آپ اکاؤنٹ سے لاگ آؤٹ ہو گئے ہیں 🔒",
                                        "आप लॉग आउट हो गए हैं 🔒"
                                ),
                                Toast.LENGTH_SHORT
                        ).show();

                        // همه صفحه‌های قبلیِ وابسته به نشست بسته می‌شوند.
                        // پس از خروج، کاربر فقط به صفحه اصلیِ بدون حساب برمی‌گردد.
                        Intent homeIntent = new Intent(
                                AccountActivity.this,
                                MainActivity.class
                        );
                        homeIntent.addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK |
                                Intent.FLAG_ACTIVITY_CLEAR_TASK
                        );
                        startActivity(homeIntent);
                        finish();
                    })
                    .show();
        });

        // ==========================================
        // حذف دائمی حساب با تأیید کاربر
        // ==========================================
        deleteAccountButton.setOnClickListener(v -> {
            FirebaseUser user = auth.getCurrentUser();
            if (user == null) {
                Toast.makeText(this,
                        text("اول وارد حساب شوید", "Please log in first", "لومړی ننوتل وکړئ", "پہلے لاگ اِن کریں", "पहले लॉग इन करें"),
                        Toast.LENGTH_LONG).show();
                return;
            }

            new AlertDialog.Builder(AccountActivity.this)
                    .setTitle(text("حذف دائمی حساب؟", "Delete account permanently?", "حساب د تل لپاره ړنګول؟", "اکاؤنٹ مستقل حذف کریں؟", "खाता स्थायी रूप से हटाएँ?"))
                    .setMessage(text(
                            "این کار اطلاعات حساب شما را به‌طور دائم حذف می‌کند.",
                            "This permanently deletes your account information.",
                            "دا ستاسو د حساب معلومات د تل لپاره ړنګوي.",
                            "یہ آپ کے اکاؤنٹ کی معلومات مستقل طور پر حذف کر دے گا۔",
                            "यह आपके खाते की जानकारी स्थायी रूप से हटा देगा।"
                    ))
                    .setNegativeButton(text("انصراف", "Cancel", "لغوه", "منسوخ", "रद्द करें"), (dialog, which) -> dialog.dismiss())
                    .setPositiveButton(text("حذف کن", "Delete", "ړنګول", "حذف کریں", "हटाएँ"), (dialog, which) -> permanentlyDeleteAccount(user))
                    .show();
        });
    }

    // ==========================================
    // تنظیم ظاهر صفحه
    // ==========================================

    private void updateScreen() {

        if (accountMode == 0) {

            modeTitle.setText(
                    text(
                            "🔐 ورود به حساب",
                            "🔐 Login to Account",
                            "🔐 حساب ته ننوتل",
                            "🔐 اکاؤنٹ میں لاگ اِن",
                            "🔐 अकाउंट में लॉग इन"
                    )
            );

            registerButton.setVisibility(
                    View.GONE
            );

            loginButton.setVisibility(
                    View.VISIBLE
            );

        } else {

            modeTitle.setText(
                    text(
                            "📝 ساخت حساب جدید",
                            "📝 Create New Account",
                            "📝 نوی حساب جوړ کړئ",
                            "📝 نیا اکاؤنٹ بنائیں",
                            "📝 नया अकाउंट बनाएं"
                    )
            );

            registerButton.setVisibility(
                    View.VISIBLE
            );

            loginButton.setVisibility(
                    View.GONE
            );
        }

        if (phoneMode) {

            loginInput.setInputType(
                    InputType.TYPE_CLASS_PHONE
            );

            loginInput.setHint(
                    text(
                            "شماره تلفن خود را وارد کنید",
                            "Enter your phone number",
                            "خپل د تلیفون شمېره دننه کړئ",
                            "اپنا فون نمبر درج کریں",
                            "अपना फोन नंबर दर्ज करें"
                    )
            );

            passwordInput.setVisibility(
                    View.GONE
            );

        } else {

            loginInput.setInputType(
                    InputType.TYPE_CLASS_TEXT |
                    InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            );

            loginInput.setHint(
                    text(
                            "ایمیل خود را وارد کنید",
                            "Enter your email",
                            "خپل برېښنالیک دننه کړئ",
                            "اپنا ای میل درج کریں",
                            "अपना ईमेल दर्ज करें"
                    )
            );

            passwordInput.setVisibility(
                    View.VISIBLE
            );

            verificationCodeInput.setVisibility(
                    View.GONE
            );

            verifyCodeButton.setVisibility(
                    View.GONE
            );
        }

        if (phoneMode) {

            if (verificationId != null) {

                verificationCodeInput.setVisibility(
                        View.VISIBLE
                );

                verifyCodeButton.setVisibility(
                        View.VISIBLE
                );

            } else {

                verificationCodeInput.setVisibility(
                        View.GONE
                );

                verifyCodeButton.setVisibility(
                        View.GONE
                );
            }
        }

        // نام نمایشی فقط برای ثبت نام لازم است
        if (accountMode == 1) {

            nameInput.setVisibility(
                    View.VISIBLE
            );

        } else {

            nameInput.setVisibility(
                    View.GONE
            );
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        String currentLanguage =
                LanguageManager.getLanguage(this);

        if (appliedLanguage != null
                && !currentLanguage.equals(
                appliedLanguage)) {

            recreate();
            return;
        }
    }

    // ==========================================
    // ثبت نام
    // ==========================================

    private void registerUser() {

        if (phoneMode) {

            registerWithPhone();

        } else {

            registerWithEmail();
        }
    }

    // ==========================================
    // ثبت نام با ایمیل
    // ==========================================

    private void registerWithEmail() {

        String email =
                loginInput.getText()
                        .toString()
                        .trim();

        String password =
                passwordInput.getText()
                        .toString();

        String name =
                nameInput.getText()
                        .toString()
                        .trim();

        if (email.isEmpty()
                || password.isEmpty()) {

            Toast.makeText(
                    this,
                    text(
                            "ایمیل و رمز ورود را وارد کنید",
                            "Enter email and password",
                            "برېښنالیک او پټ نوم دننه کړئ",
                            "ای میل اور پاس ورڈ درج کریں",
                            "ईमेल और पासवर्ड दर्ज करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (password.length() < 6) {

            Toast.makeText(
                    this,
                    text(
                            "رمز ورود باید حداقل ۶ حرف باشد",
                            "Password must be at least 6 characters",
                            "پټ نوم باید لږ تر لږه ۶ توري ولري",
                            "پاس ورڈ کم از کم ۶ حروف کا ہونا چاہیے",
                            "पासवर्ड कम से कम 6 अक्षरों का होना चाहिए"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (name.isEmpty()) {

            Toast.makeText(
                    this,
                    text(
                            "نام خود را وارد کنید",
                            "Enter your name",
                            "خپل نوم دننه کړئ",
                            "اپنا نام درج کریں",
                            "अपना नाम दर्ज करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        final String finalName = name;

        auth.createUserWithEmailAndPassword(
                        email,
                        password
                )
                .addOnSuccessListener(authResult -> {

                    FirebaseUser user =
                            auth.getCurrentUser();

                    if (user != null) {

                        saveUserToFirestore(
                                user,
                                finalName
                        );
                    }

                    clearLoginFields();

                    Toast.makeText(
                            AccountActivity.this,
                            text(
                                    "اکانت با موفقیت ساخته شد 🎉",
                                    "Account created successfully 🎉",
                                    "اکاونټ په بریالیتوب جوړ شو 🎉",
                                    "اکاؤنٹ کامیابی سے بن گیا 🎉",
                                    "अकाउंट सफलतापूर्वक बनाया गया 🎉"
                            ),
                            Toast.LENGTH_LONG
                    ).show();

                    showCurrentUser();
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            AccountActivity.this,
                            text(
                                    "خطا: ",
                                    "Error: ",
                                    "تېروتنه: ",
                                    "خرابی: ",
                                    "त्रुटि: "
                            ) + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    // ==========================================
    // ثبت نام با شماره
    // ==========================================

    private void registerWithPhone() {

        String phone =
                normalizePhoneNumber(
                        loginInput.getText()
                                .toString()
                                .trim()
                );

        String name =
                nameInput.getText()
                        .toString()
                        .trim();

        if (phone.isEmpty()) {

            Toast.makeText(
                    this,
                    text(
                            "شماره تلفن را وارد کنید",
                            "Enter your phone number",
                            "د تلیفون شمېره دننه کړئ",
                            "فون نمبر درج کریں",
                            "फोन नंबर दर्ज करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (name.isEmpty()) {

            Toast.makeText(
                    this,
                    text(
                            "نام خود را وارد کنید",
                            "Enter your name",
                            "خپل نوم دننه کړئ",
                            "اپنا نام درج کریں",
                            "अपना नाम दर्ज करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        startPhoneVerification(
                phone,
                1
        );
    }

    // ==========================================
    // ورود
    // ==========================================

    private void loginUser() {

        if (phoneMode) {

            loginWithPhone();

        } else {

            loginWithEmail();
        }
    }

    // ==========================================
    // ورود با ایمیل
    // ==========================================

    private void loginWithEmail() {

        String email =
                loginInput.getText()
                        .toString()
                        .trim();

        String password =
                passwordInput.getText()
                        .toString();

        if (email.isEmpty()
                || password.isEmpty()) {

            Toast.makeText(
                    this,
                    text(
                            "ایمیل و رمز ورود را وارد کنید",
                            "Enter email and password",
                            "برېښنالیک او پټ نوم دننه کړئ",
                            "ای میل اور پاس ورڈ درج کریں",
                            "ईमेल और पासवर्ड दर्ज करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        auth.signInWithEmailAndPassword(
                        email,
                        password
                )
                .addOnSuccessListener(authResult -> {

                    FirebaseUser user =
                            auth.getCurrentUser();

                    if (user != null) {

                        loadUserProfile(user);

                        setUserOnline(
                                user.getUid()
                        );
                    }

                    clearLoginFields();

                    Toast.makeText(
                            AccountActivity.this,
                            text(
                                    "ورود موفق بود ✅",
                                    "Login successful ✅",
                                    "ننوتل بریالی شو ✅",
                                    "لاگ اِن کامیاب ہوا ✅",
                                    "लॉग इन सफल हुआ ✅"
                            ),
                            Toast.LENGTH_LONG
                    ).show();

                    showCurrentUser();
                    openRequestedDestination();
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            AccountActivity.this,
                            text(
                                    "ورود ناموفق: ",
                                    "Login failed: ",
                                    "ننوتل ناکام شو: ",
                                    "لاگ اِن ناکام: ",
                                    "लॉग इन विफल: "
                            ) + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    // ==========================================
    // ورود با شماره
    // ==========================================

    private void loginWithPhone() {

        String phone =
                normalizePhoneNumber(
                        loginInput.getText()
                                .toString()
                                .trim()
                );

        if (phone.isEmpty()) {

            Toast.makeText(
                    this,
                    text(
                            "شماره تلفن را وارد کنید",
                            "Enter your phone number",
                            "د تلیفون شمېره دننه کړئ",
                            "فون نمبر درج کریں",
                            "फोन नंबर दर्ज करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        startPhoneVerification(
                phone,
                2
        );
    }

    // ==========================================
    // ارسال کد SMS
    // mode:
    // 1 = ثبت نام
    // 2 = ورود
    // ==========================================

    private void startPhoneVerification(
            String phone,
            int mode
    ) {

        // حالت درخواست فعلی را قبل از ارسال SMS ذخیره می‌کنیم
        phoneVerificationMode = mode;

        verificationId = null;
        resendToken = null;

        PhoneAuthOptions options =
                PhoneAuthOptions.newBuilder(auth)
                        .setPhoneNumber(phone)
                        .setTimeout(
                                60L,
                                TimeUnit.SECONDS
                        )
                        .setActivity(this)
                        .setCallbacks(
                                new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {

                                    @Override
                                    public void onVerificationCompleted(
                                            PhoneAuthCredential credential
                                    ) {

                                        // اگر درخواست دیگر معتبر نیست
                                        // آن را اجرا نمی‌کنیم.
                                        if (phoneVerificationMode != 1
                                                && phoneVerificationMode != 2) {
                                            return;
                                        }

                                        completePhoneLogin(
                                                credential,
                                                phoneVerificationMode
                                        );
                                    }
                                    
                                    @Override
public void onVerificationFailed(FirebaseException e) {

    Toast.makeText(
        AccountActivity.this,
        text(
                "این روش ورود فعلاً در دسترس نیست.",
                "This sign-in method is currently unavailable.",
                "دا د ننوتلو طریقه اوس شتون نه لري.",
                "یہ سائن اِن طریقہ فی الحال دستیاب نہیں ہے۔",
                "यह साइन-इन तरीका अभी उपलब्ध नहीं है।"
        ),
        Toast.LENGTH_LONG
).show();

    verificationId = null;
    resendToken = null;
    updateScreen();
}
                

                                    @Override
                                    public void onCodeSent(
                                            String id,
                                            PhoneAuthProvider.ForceResendingToken token
                                    ) {

                                        if (phoneVerificationMode != 1
                                                && phoneVerificationMode != 2) {
                                            return;
                                        }

                                        verificationId = id;
                                        resendToken = token;

                                        verificationCodeInput.setText("");

                                        updateScreen();

                                        Toast.makeText(
                                                AccountActivity.this,
                                                text(
                                                        "کد تأیید به شماره شما ارسال شد 📱",
                                                        "Verification code sent 📱",
                                                        "د تایید کوډ واستول شو 📱",
                                                        "تصدیقی کوڈ بھیج دیا گیا 📱",
                                                        "सत्यापन कोड भेजा गया 📱"
                                                ),
                                                Toast.LENGTH_LONG
                                        ).show();
                                    }
                                }
                        )
                        .build();

        PhoneAuthProvider.verifyPhoneNumber(
                options
        );
    }

    // ==========================================
    // تأیید کد SMS
    // ==========================================

    private void verifyPhoneCode() {

        String code =
                verificationCodeInput
                        .getText()
                        .toString()
                        .trim();

        if (verificationId == null
                || verificationId.isEmpty()) {

            Toast.makeText(
                    this,
                    text(
                            "ابتدا کد SMS را درخواست کنید",
                            "Request the SMS code first",
                            "لومړی د SMS کوډ وغواړئ",
                            "پہلے SMS کوڈ حاصل کریں",
                            "पहले SMS कोड प्राप्त करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (code.isEmpty()) {

            Toast.makeText(
                    this,
                    text(
                            "کد تأیید را وارد کنید",
                            "Enter the verification code",
                            "د تایید کوډ دننه کړئ",
                            "تصدیقی کوڈ درج کریں",
                            "सत्यापन कोड दर्ज करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        PhoneAuthCredential credential =
                PhoneAuthProvider.getCredential(
                        verificationId,
                        code
                );

        // از accountMode استفاده نمی‌کنیم.
        // همان حالت واقعی درخواست SMS استفاده می‌شود.
        int mode = phoneVerificationMode;

        if (mode != 1 && mode != 2) {

            Toast.makeText(
                    this,
                    text(
                            "درخواست تأیید شماره معتبر نیست. دوباره شماره را وارد کنید.",
                            "Phone verification request is no longer valid. Please request a new code.",
                            "د تلیفون د تایید غوښتنه نوره معتبره نه ده. بیا کوډ وغواړئ.",
                            "فون کی تصدیق کی درخواست اب معتبر نہیں۔ دوبارہ کوڈ حاصل کریں۔",
                            "फोन सत्यापन अनुरोध अब मान्य नहीं है। नया कोड प्राप्त करें।"
                    ),
                    Toast.LENGTH_LONG
            ).show();

            return;
        }

        completePhoneLogin(
                credential,
                mode
        );
    }

    // ==========================================
    // تکمیل ورود/ثبت نام شماره
    // ==========================================

    private void completePhoneLogin(
            PhoneAuthCredential credential,
            int mode
    ) {

        auth.signInWithCredential(
                        credential
                )
                .addOnSuccessListener(authResult -> {

                    FirebaseUser user =
                            auth.getCurrentUser();

                    if (user == null) {
                        return;
                    }

                    String name =
                            nameInput.getText()
                                    .toString()
                                    .trim();

                    // --------------------------------------
                    // ثبت نام با شماره
                    // --------------------------------------

                    if (mode == 1) {

                        // Name is required before starting phone registration.
                        // Never create a profile with a blank or generic name.
                        if (name.isEmpty()) {
                            Toast.makeText(
                                    AccountActivity.this,
                                    text(
                                            "نام خود را وارد کنید",
                                            "Enter your name",
                                            "خپل نوم دننه کړئ",
                                            "اپنا نام درج کریں",
                                            "अपना नाम दर्ज करें"
                                    ),
                                    Toast.LENGTH_LONG
                            ).show();
                            auth.signOut();
                            return;
                        }

                        saveUserToFirestore(
                                user,
                                name
                        );

                        Toast.makeText(
                                AccountActivity.this,
                                text(
                                        "اکانت با شماره تلفن ساخته شد 🎉",
                                        "Phone account created 🎉",
                                        "د تلیفون اکاونټ جوړ شو 🎉",
                                        "فون اکاؤنٹ بن گیا 🎉",
                                        "फोन अकाउंट बनाया गया 🎉"
                                ),
                                Toast.LENGTH_LONG
                        ).show();

                    } else {

                        // --------------------------------------
                        // ورود با شماره
                        // --------------------------------------

                        loadUserProfile(user);

                        setUserOnline(
                                user.getUid()
                        );

                        Toast.makeText(
                                AccountActivity.this,
                                text(
                                        "ورود با شماره موفق بود ✅",
                                        "Phone login successful ✅",
                                        "د تلیفون له لارې ننوتل بریالي شو ✅",
                                        "فون سے لاگ اِن کامیاب ہوا ✅",
                                        "फोन से लॉग इन सफल हुआ ✅"
                                ),
                                Toast.LENGTH_LONG
                        ).show();
                    }

                    verificationId = null;
                    resendToken = null;
                    phoneVerificationMode = 0;

                    clearLoginFields();

                    updateScreen();

                    showCurrentUser();

                    // ورود با شماره نیز مقصد انتخاب‌شده را باز می‌کند؛
                    // ثبت‌نام با شماره رفتار قبلی خود را حفظ می‌کند.
                    if (mode == 2) {
                        openRequestedDestination();
                    }
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            AccountActivity.this,
                            text(
                                    "تأیید کد ناموفق: ",
                                    "Code verification failed: ",
                                    "د کوډ تایید ناکام شو: ",
                                    "کوڈ کی تصدیق ناکام: ",
                                    "कोड सत्यापन विफल: "
                            ) + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    // ==========================================
    // تبدیل شماره به فرمت Firebase
    // ==========================================

    private String normalizePhoneNumber(
            String phone
    ) {

        if (phone == null) {
            return "";
        }

        phone =
                phone.trim()
                        .replace(" ", "")
                        .replace("-", "")
                        .replace("(", "")
                        .replace(")", "");

        // افغانستان:
        // 07xxxxxxxxx
        // تبدیل به:
        // +937xxxxxxxxx

        if (phone.startsWith("07")) {

            phone =
                    "+93" +
                    phone.substring(1);

        } else if (phone.startsWith("0093")) {

            phone =
                    "+" +
                    phone.substring(2);

        } else if (phone.startsWith("937")) {

            phone =
                    "+" +
                    phone;

        }

        return phone;
    }

    // ==========================================
    // پاک کردن اطلاعات ورود
    // ==========================================

    private void clearLoginFields() {

        loginInput.setText("");

        passwordInput.setText("");

        verificationCodeInput.setText("");

        verificationId = null;

        resendToken = null;

        phoneVerificationMode = 0;
    }

    // ==========================================
    // ذخیره پروفایل
    // ==========================================

    private void saveProfile() {

        FirebaseUser user =
                auth.getCurrentUser();

        if (user == null) {

            Toast.makeText(
                    this,
                    text(
                            "ابتدا وارد حساب شوید",
                            "Please log in first",
                            "لومړی خپل حساب ته ننوتل وکړئ",
                            "پہلے اپنے اکاؤنٹ میں لاگ اِن کریں",
                            "पहले अपने अकाउंट में लॉग इन करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        String name =
                nameInput.getText()
                        .toString()
                        .trim();

        if (name.isEmpty()) {

            Toast.makeText(
                    this,
                    text(
                            "نام خود را وارد کنید",
                            "Enter your name",
                            "خپل نوم دننه کړئ",
                            "اپنا نام درج کریں",
                            "अपना नाम दर्ज करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Map<String, Object> data =
                new HashMap<>();

        data.put(
                "name",
                name
        );

        // Keep email and phone private in Firebase Authentication.
        // Remove legacy public copies from the Firestore user document.
        data.put("email", FieldValue.delete());
        data.put("phoneNumber", FieldValue.delete());

        data.put(
                "userId",
                user.getUid()
        );

        data.put(
                "updatedAt",
                FieldValue.serverTimestamp()
        );

        db.collection("users")
                .document(user.getUid())
                .set(
                        data,
                        SetOptions.merge()
                )
                .addOnSuccessListener(unused -> {
                    sendBroadcast(new Intent("com.tajro.app.PROFILE_UPDATED")
                            .setPackage(getPackageName()).putExtra("userId", user.getUid()));

                    Toast.makeText(
                            AccountActivity.this,
                            text(
                                    "نام شما ذخیره شد ✅",
                                    "Your name was saved ✅",
                                    "ستاسو نوم خوندي شو ✅",
                                    "آپ کا نام محفوظ ہو گیا ہے ✅",
                                    "आपका नाम सेव हो गया है ✅"
                            ),
                            Toast.LENGTH_SHORT
                    );
                })
                .addOnFailureListener(e -> {

                    Toast.makeText(
                            AccountActivity.this,
                            text(
                                    "خطا در ذخیره نام: ",
                                    "Error saving name: ",
                                    "د نوم په خوندي کولو کې تېروتنه: ",
                                    "نام محفوظ کرنے میں خرابی: ",
                                    "नाम सेव करने में त्रुटि: "
                            ) + e.getMessage(),
                            Toast.LENGTH_LONG
                    );
                });
    }

    // ==========================================
    // ذخیره کاربر در Firestore
    // ==========================================

    private void saveUserToFirestore(
            FirebaseUser user,
            String name
    ) {

        Map<String, Object> data =
                new HashMap<>();

        data.put(
                "name",
                name
        );

        // Email and phone stay in Firebase Authentication, not public user data.
        data.put("email", FieldValue.delete());
        data.put("phoneNumber", FieldValue.delete());

        data.put(
                "userId",
                user.getUid()
        );

        data.put(
                "online",
                true
        );

        data.put(
                "lastSeen",
                FieldValue.serverTimestamp()
        );

        data.put(
                "typingTo",
                ""
        );

        db.collection("users")
                .document(user.getUid())
                .set(data, SetOptions.merge())
                .addOnSuccessListener(unused -> sendBroadcast(
                        new Intent("com.tajro.app.PROFILE_UPDATED")
                                .setPackage(getPackageName())
                                .putExtra("userId", user.getUid())))
                .addOnFailureListener(error -> android.util.Log.e(
                        "AccountProfile", "Could not save initial profile", error));
    }

    // ==========================================
    // آنلاین
    // ==========================================

    private void setUserOnline(
            String uid
    ) {

        Map<String, Object> data =
                new HashMap<>();

        data.put(
                "online",
                true
        );

        data.put(
                "lastSeen",
                FieldValue.serverTimestamp()
        );

        db.collection("users")
                .document(uid)
                .set(
                        data,
                        SetOptions.merge()
                );
    }

    // ==========================================
    // آفلاین
    // ==========================================

    private void setUserOffline(
            String uid
    ) {

        Map<String, Object> data =
                new HashMap<>();

        data.put(
                "online",
                false
        );

        data.put(
                "lastSeen",
                FieldValue.serverTimestamp()
        );

        data.put(
                "typingTo",
                ""
        );

        db.collection("users")
                .document(uid)
                .set(
                        data,
                        SetOptions.merge()
                );
    }

    // ==========================================
    // خواندن پروفایل
    // ==========================================

    private void loadUserProfile(
            FirebaseUser user
    ) {

        db.collection("users")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(document -> {

                    if (document.exists()) {

                        String name =
                                document.getString(
                                        "name"
                                );

                        if (name != null
                                && !name.isEmpty()) {

                            nameInput.setText(name);
                        }
                    }
                });
    }

    
private void permanentlyDeleteAccount(FirebaseUser user) {
    deleteAccountButton.setEnabled(false);

    user.getIdToken(false)
            .addOnSuccessListener(tokenResult -> {
                String idToken = tokenResult.getToken();

                if (idToken == null || idToken.isEmpty()) {
                    deleteAccountButton.setEnabled(true);
                    Toast.makeText(
                            this,
                            text(
                                    "توکن ورود دریافت نشد.",
                                    "Could not retrieve the login token.",
                                    "د ننوتلو ټوکن ترلاسه نه شو.",
                                    "لاگ اِن ٹوکن حاصل نہیں ہو سکا۔",
                                    "लॉगिन टोकन प्राप्त नहीं हो सका।"
                            ),
                            Toast.LENGTH_LONG
                    ).show();
                    return;
                }

                new Thread(() -> {
                    HttpURLConnection connection = null;

                    try {
                        URL url = new URL(
                                "https://gorbhuqmkjlkrklhasdh.supabase.co/functions/v1/delete-user-data"
                        );

                        connection = (HttpURLConnection)
                                url.openConnection();

                        connection.setRequestMethod("POST");
                        connection.setConnectTimeout(20000);
                        connection.setReadTimeout(30000);
                        connection.setDoOutput(true);

                        connection.setRequestProperty(
                                "Authorization", "Bearer " + idToken
                        );
                        connection.setRequestProperty(
                                "apikey",
                                "sb_publishable_a02sM3MABB4afGU90ZBdFA_OTYG6gUs"
                        );
                        connection.setRequestProperty(
                                "Content-Type", "application/json"
                        );

                        byte[] body =
                                "{\"dryRun\":false}".getBytes(
                                        java.nio.charset.StandardCharsets.UTF_8
                                );

                        try (java.io.OutputStream out =
                                     connection.getOutputStream()) {
                            out.write(body);
                        }

                        int code = connection.getResponseCode();

                        java.io.InputStream stream =
                                code >= 200 && code < 300
                                        ? connection.getInputStream()
                                        : connection.getErrorStream();

                        StringBuilder response = new StringBuilder();

                        if (stream != null) {
                            try (java.io.BufferedReader reader =
                                         new java.io.BufferedReader(
                                                 new java.io.InputStreamReader(
                                                         stream,
                                                         java.nio.charset.StandardCharsets.UTF_8
                                                 ))) {
                                String line;
                                while ((line = reader.readLine()) != null) {
                                    response.append(line);
                                }
                            }
                        }

                        org.json.JSONObject result =
                                new org.json.JSONObject(response.toString());

                        if (code < 200 || code >= 300
                                || !result.optBoolean("success", false)
                                || result.optBoolean("dryRun", true)) {
                            throw new Exception(
                                    text(
                                            "پاک‌سازی فایل‌ها موفق نشد.",
                                            "Could not clean up the files.",
                                            "د فایلونو پاکول بریالي نه شول.",
                                            "فائلوں کی صفائی کامیاب نہیں ہوئی۔",
                                            "फ़ाइलों की सफ़ाई सफल नहीं हुई।"
                                    )
                            );
                        }

                        runOnUiThread(() ->
                                user.delete()
                                        .addOnSuccessListener(unused -> {
                                            String uid = user.getUid();

                                            AppLockManager.lockSession(
                                                    AccountActivity.this
                                            );
                                            clearLoginFields();

                                            db.collection("users")
                                                    .document(uid)
                                                    .delete()
                                                    .addOnCompleteListener(task -> {
                                                        Toast.makeText(
                                                                AccountActivity.this,
                                                                text(
                                                                        "حساب حذف شد.",
                                                                        "Account deleted.",
                                                                        "حساب ړنګ شو.",
                                                                        "اکاؤنٹ حذف ہو گیا۔",
                                                                        "खाता हटा दिया गया।"
                                                                ),
                                                                Toast.LENGTH_LONG
                                                        ).show();
                                                        finish();
                                                    });
                                        })
                                        .addOnFailureListener(e -> {
                                            deleteAccountButton.setEnabled(true);
                                            Toast.makeText(
                                                    AccountActivity.this,
                                                    text(
                                                            "فایل‌ها پاک شدند؛ حذف حساب ناموفق بود. دوباره وارد شوید و تلاش کنید.",
                                                            "Files were cleaned up, but the account could not be deleted. Sign in again and try.",
                                                            "فایلونه پاک شول، خو حساب ړنګ نه شو. بیا ننوتل وکړئ او هڅه وکړئ.",
                                                            "فائلیں صاف ہو گئیں، لیکن اکاؤنٹ حذف نہیں ہو سکا۔ دوبارہ لاگ اِن کر کے کوشش کریں۔",
                                                            "फ़ाइलें साफ़ हो गईं, लेकिन खाता हटाया नहीं जा सका। फिर से लॉग इन करके प्रयास करें।"
                                                    ),
                                                    Toast.LENGTH_LONG
                                            ).show();
                                        })
                        );

                    } catch (Exception e) {
                        runOnUiThread(() -> {
                            deleteAccountButton.setEnabled(true);
                            Toast.makeText(
                                    AccountActivity.this,
                                    text(
                                            "پاک‌سازی انجام نشد؛ حساب حذف نشد. ",
                                            "Cleanup failed; the account was not deleted. ",
                                            "پاکول ترسره نه شو؛ حساب ړنګ نه شو. ",
                                            "صفائی نہیں ہو سکی؛ اکاؤنٹ حذف نہیں ہوا۔ ",
                                            "सफ़ाई नहीं हो सकी; खाता नहीं हटाया गया। "
                                    ) + e.getMessage(),
                                    Toast.LENGTH_LONG
                            ).show();
                        });
                    } finally {
                        if (connection != null) {
                            connection.disconnect();
                        }
                    }
                }).start();
            })
            .addOnFailureListener(e -> {
                deleteAccountButton.setEnabled(true);
                Toast.makeText(
                        this,
                        text(
                                "توکن ورود دریافت نشد.",
                                "Could not retrieve the login token.",
                                "د ننوتلو ټوکن ترلاسه نه شو.",
                                "لاگ اِن ٹوکن حاصل نہیں ہو سکا۔",
                                "लॉगिन टोकन प्राप्त नहीं हो सका।"
                        ),
                        Toast.LENGTH_LONG
                ).show();
            });
}

    // ==========================================
    // حذف ایمیل و شماره از پروفایل عمومی Firestore
    // ==========================================

    private void removePrivateContactFields(String uid) {
        Map<String, Object> privateFields = new HashMap<>();
        privateFields.put("email", FieldValue.delete());
        privateFields.put("phoneNumber", FieldValue.delete());

        db.collection("users")
                .document(uid)
                .set(privateFields, SetOptions.merge());
    }

    // ==========================================
    // نمایش وضعیت حساب
    // ==========================================

    private void showCurrentUser() {

        FirebaseUser user =
                auth.getCurrentUser();

        if (user != null) {

            loadUserProfile(user);

            // Clean legacy email/phone copies from this user's public profile.
            removePrivateContactFields(user.getUid());

            setUserOnline(
                    user.getUid()
            );

            if (AppLockManager.isPersonalInfoHidden(
                    this
            )) {

                statusText.setText(
                        text(
                                "✅ وارد شده‌اید\n\n" +
                                "🟢 آنلاین\n\n" +
                                "👁️ اطلاعات شخصی شما مخفی است",

                                "✅ You are logged in\n\n" +
                                "🟢 Online\n\n" +
                                "👁️ Your personal information is hidden",

                                "✅ تاسو ننوتلي یاست\n\n" +
                                "🟢 آنلاین\n\n" +
                                "👁️ ستاسو شخصي معلومات پټ دي",

                                "✅ آپ لاگ اِن ہیں\n\n" +
                                "🟢 آن لائن\n\n" +
                                "👁️ آپ کی ذاتی معلومات چھپی ہوئی ہیں",

                                "✅ आप लॉग इन हैं\n\n" +
                                "🟢 ऑनलाइन\n\n" +
                                "👁️ आपकी निजी जानकारी छिपी हुई है"
                        )
                );

            } else {

                String email =
                        user.getEmail();

                String phone =
                        user.getPhoneNumber();

                if (email != null
                        && !email.isEmpty()) {

                    statusText.setText(
                            text(
                                    "✅ وارد شده‌اید\n\n" +
                                    "🟢 آنلاین\n\n" +
                                    "ایمیل:\n" +
                                    email,

                                    "✅ You are logged in\n\n" +
                                    "🟢 Online\n\n" +
                                    "Email:\n" +
                                    email,

                                    "✅ تاسو ننوتلي یاست\n\n" +
                                    "🟢 آنلاین\n\n" +
                                    "برېښنالیک:\n" +
                                    email,

                                    "✅ آپ لاگ اِن ہیں\n\n" +
                                    "🟢 آن لائن\n\n" +
                                    "ای میل:\n" +
                                    email,

                                    "✅ आप लॉग इन हैं\n\n" +
                                    "🟢 ऑनलाइन\n\n" +
                                    "ईमेल:\n" +
                                    email
                            )
                    );

                } else if (phone != null
                        && !phone.isEmpty()) {

                    statusText.setText(
                            text(
                                    "✅ وارد شده‌اید\n\n" +
                                    "🟢 آنلاین\n\n" +
                                    "شماره تلفن:\n" +
                                    phone,

                                    "✅ You are logged in\n\n" +
                                    "🟢 Online\n\n" +
                                    "Phone:\n" +
                                    phone,

                                    "✅ تاسو ننوتلي یاست\n\n" +
                                    "🟢 آنلاین\n\n" +
                                    "د تلیفون شمېره:\n" +
                                    phone,

                                    "✅ آپ لاگ اِن ہیں\n\n" +
                                    "🟢 آن لائن\n\n" +
                                    "فون نمبر:\n" +
                                    phone,

                                    "✅ आप लॉग इन हैं\n\n" +
                                    "🟢 ऑनलाइन\n\n" +
                                    "फोन नंबर:\n" +
                                    phone
                            )
                    );
                }
            }

        } else {

            statusText.setText(
                    text(
                            "🔒 وارد حساب نشده‌اید",
                            "🔒 You are not logged in",
                            "🔒 تاسو حساب ته نه یاست ننوتلي",
                            "🔒 آپ اکاؤنٹ میں لاگ اِن نہیں ہیں",
                            "🔒 आप लॉग इन नहीं हैं"
                    )
            );
        }
    }

    // ==========================================
    // استایل دکمه
    // ==========================================

    private void styleButton(
            Button button
    ) {

        button.setAllCaps(false);
        button.setTextColor(ThemeManager.getTextColor(this));
        button.setTextSize(16);
        button.setMinHeight(dp(66));
        button.setPadding(dp(14), dp(12), dp(14), dp(12));
        button.setBackground(createCardBackground());
        button.setElevation(dp(2));
        button.setStateListAnimator(null);
    }

    // کارت سفید/تیره هماهنگ با حالت روز و شب
    private GradientDrawable createCardBackground() {
        GradientDrawable background = new GradientDrawable();
        background.setColor(ThemeManager.getSurfaceColor(this));
        background.setCornerRadius(dp(22));
        background.setStroke(dp(1), ThemeManager.getBorderColor(this));
        return background;
    }

    private void styleInputField(EditText field) {
        field.setTextColor(ThemeManager.getNormalTextColor(this));
        field.setHintTextColor(ThemeManager.getHintTextColor(this));
        field.setTextSize(16);
        field.setSingleLine(true);
        field.setPadding(dp(16), dp(14), dp(16), dp(14));
        field.setBackground(createCardBackground());
        field.setElevation(dp(1));
    }


    // آیکن چشم برای نمایش/مخفی‌کردن رمز
    private static class PasswordEyeDrawable extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final boolean visible;

        PasswordEyeDrawable(boolean visible) {
            this.visible = visible;
            paint.setColor(android.graphics.Color.GRAY);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(2.0f);
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float w = b.width(), h = b.height();
            float cx = b.left + w / 2f, cy = b.top + h / 2f;
            android.graphics.Path eye = new android.graphics.Path();
            eye.moveTo(b.left + 2, cy);
            eye.cubicTo(b.left + w * .28f, b.top + h * .18f, b.left + w * .72f, b.top + h * .18f, b.right - 2, cy);
            eye.cubicTo(b.left + w * .72f, b.bottom - h * .18f, b.left + w * .28f, b.bottom - h * .18f, b.left + 2, cy);
            canvas.drawPath(eye, paint);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            canvas.drawCircle(cx, cy, w * .12f, paint);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            if (!visible) {
                canvas.drawLine(b.left + 3, b.bottom - 3, b.right - 3, b.top + 3, paint);
            }
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(android.graphics.ColorFilter colorFilter) { paint.setColorFilter(colorFilter); invalidateSelf(); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        @Override public int getIntrinsicWidth() { return 24; }
        @Override public int getIntrinsicHeight() { return 24; }
    }

    // همه نویسه‌ها از همان لحظه ورود مخفی می‌شوند؛ آخرین رقم نیز آشکار نمی‌شود.
    private static class AlwaysMaskedPasswordTransformationMethod
            implements TransformationMethod {

        @Override
        public CharSequence getTransformation(CharSequence source, android.view.View view) {
            if (source == null) return "";
            return new CharSequence() {
                @Override public int length() {
                    return source.length();
                }

                @Override public char charAt(int index) {
                    return '•';
                }

                @Override public CharSequence subSequence(int start, int end) {
                    StringBuilder masked = new StringBuilder(end - start);
                    for (int i = start; i < end; i++) masked.append('•');
                    return masked.toString();
                }

                @Override public String toString() {
                    StringBuilder masked = new StringBuilder(source.length());
                    for (int i = 0; i < source.length(); i++) masked.append('•');
                    return masked.toString();
                }
            };
        }

        @Override
        public void onFocusChanged(android.view.View view, CharSequence sourceText,
                                   boolean focused, int direction, Rect previouslyFocusedRect) {
            // هنگام تغییر فوکوس نیز رمز مخفی باقی می‌ماند.
        }
    }

    // نمایش رمز فقط با لمس عمدی آیکن چشم فعال می‌شود.
    private void attachPasswordEye(EditText field) {
        final boolean[] visible = {false};
        field.setCompoundDrawablePadding(dp(8));
        field.setCompoundDrawablesWithIntrinsicBounds(
                null, null, new PasswordEyeDrawable(false), null);

        field.setOnTouchListener((view, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_UP) {
                android.graphics.drawable.Drawable eye = field.getCompoundDrawables()[2];
                if (eye != null && event.getX() >= field.getWidth()
                        - field.getPaddingRight() - eye.getBounds().width() - dp(8)) {
                    int cursor = field.getSelectionStart();
                    visible[0] = !visible[0];

                    field.setTransformationMethod(visible[0]
                            ? null
                            : new AlwaysMaskedPasswordTransformationMethod());

                    field.setSelection(Math.max(0, Math.min(cursor, field.length())));
                    field.setCompoundDrawablesWithIntrinsicBounds(
                            null, null, new PasswordEyeDrawable(visible[0]), null);
                    field.performClick();
                    return true;
                }
            }
            return false;
        });
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }


    // ==========================================
    // رنگ پس‌زمینه
    // ==========================================

    private int getLightThemeColor() {

        int red =
                Color.red(themeColor);

        int green =
                Color.green(themeColor);

        int blue =
                Color.blue(themeColor);

        red =
                red +
                (255 - red) * 92 / 100;

        green =
                green +
                (255 - green) * 92 / 100;

        blue =
                blue +
                (255 - blue) * 92 / 100;

        return Color.rgb(
                red,
                green,
                blue
        );
    }
                }
