package com.tajro.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SearchView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.text.SimpleDateFormat;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class ExchangeActivity extends Activity {

    private ExchangeData exchangeData;

    private Spinner currencySpinner;
    private Spinner typeSpinner;

    private EditText customerNameInput;
    private EditText phoneInput;
    private EditText amountInput;
    private EditText rateInput;
    private EditText noteInput;

    private TextView totalText;
    private TextView balanceText;
    private TextView ratesInfoText;

    // نرخ مستقل طلا و نقره؛ هیچ‌یک از داده‌های معاملات ارز را تغییر نمی‌دهد.
    private Spinner metalCurrencySpinner;
    private LinearLayout metalsCard;
    private TextView goldPricesText;
    private TextView silverPricesText;
    private TextView metalsUpdateText;
    private double goldSpotUsdOz = 0;
    private double silverSpotUsdOz = 0;
    private long metalsUpdatedAt = 0;
    private boolean metalsRequestInProgress = false;
    private static final String METALS_PREFS = "tajro_metal_rates_cache";
    private static final double TROY_OUNCE_GRAMS = 31.1035d;
    private static final long METALS_REFRESH_INTERVAL = 60L * 60L * 1000L;

    private String[] currencies;

    private String appliedLanguage;

    private final Handler rateRefreshHandler =
            new Handler(Looper.getMainLooper());

    private final Runnable rateRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            if (exchangeData != null) {
                exchangeData.forceUpdateRates();
                rateRefreshHandler.postDelayed(() -> updateRate(), 20000L);
            }
            refreshMetalPrices(false);
            rateRefreshHandler.postDelayed(this, 60L * 60L * 1000L);
        }
    };

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(
                LanguageManager.applyLanguage(newBase)
        );
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        appliedLanguage =
                LanguageManager.getLanguage(this);

        exchangeData = ExchangeData.get(this);
        currencies = ExchangeData.getCurrencies();

        applyExchangeTheme();
        createScreen();
    }

    // =========================================================
    // زبان
    // =========================================================

    private String text(
            String fa,
            String en,
            String ps,
            String ur,
            String hi
    ) {

        String lang =
                LanguageManager.getLanguage(this);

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

    private String arabicText(String fa) {
        if ("افغانی".equals(fa)) return "أفغاني";
        if ("دالر".equals(fa)) return "دولار أمريكي";
        if ("یورو".equals(fa)) return "يورو";
        if ("پوند انگلیس".equals(fa)) return "جنيه إسترليني";
        if ("ریال سعودی".equals(fa)) return "ريال سعودي";
        if ("درهم امارات".equals(fa)) return "درهم إماراتي";
        if ("دینار کویت".equals(fa)) return "دينار كويتي";
        if ("دینار عراق".equals(fa)) return "دينار عراقي";
        if ("روپیه هند".equals(fa)) return "روبية هندية";
        if ("روپیه پاکستانی".equals(fa)) return "روبية باكستانية";
        if ("لیر ترکیه".equals(fa)) return "ليرة تركية";
        if ("تومان".equals(fa)) return "تومان";
        if ("نرخ طلا".equals(fa)) return "سعر الذهب";
        if ("نرخ نقره".equals(fa)) return "سعر الفضة";
        if ("عیار".equals(fa)) return "العيار";
        if ("قیمت هر گرام".equals(fa)) return "السعر لكل غرام";
        if ("انتخاب ارز محلی".equals(fa)) return "اختر العملة المحلية";
        if ("منبع: Gold API".equals(fa)) return "المصدر: Gold API";
        if ("قیمت‌ها نرخ لحظه‌ای جهانی بر اساس هر گرام‌اند؛ نرخ خریدوفروش زیورآلات محلی ممکن است متفاوت باشد.".equals(fa)) return "الأسعار فورية استرشادية لكل غرام؛ وقد تختلف أسعار شراء وبيع المشغولات محلياً.";
        if ("آخرین بروزرسانی: ".equals(fa)) return "آخر تحديث: ";
        if ("در حال دریافت نرخ طلا و نقره...".equals(fa)) return "جارٍ جلب أسعار الذهب والفضة...";
        if ("نرخ فلزات دریافت نشد؛ اتصال اینترنت را بررسی کنید.".equals(fa)) return "تعذر جلب أسعار المعادن؛ تحقق من اتصال الإنترنت.";
        if ("در انتظار دریافت نرخ".equals(fa)) return "بانتظار جلب السعر";
        if ("قیمت محلی در دسترس نیست".equals(fa)) return "السعر المحلي غير متاح";
        if ("خرید".equals(fa)) return "شراء";
        if ("فروش".equals(fa)) return "بيع";
        if ("نقدی".equals(fa)) return "نقدي";
        if ("💱 صرافی تجربه‌ها".equals(fa)) return "💱 صرافة تجارب";
        if ("ثبت و مدیریت خرید و فروش ارز".equals(fa)) return "تسجيل وإدارة شراء وبيع العملات";
        if ("نام مشتری".equals(fa)) return "اسم العميل";
        if ("شماره تلفن".equals(fa)) return "رقم الهاتف";
        if ("انتخاب ارز".equals(fa)) return "اختر العملة";
        if ("نوع معامله".equals(fa)) return "نوع المعاملة";
        if ("مقدار ارز".equals(fa)) return "كمية العملة";
        if ("نرخ هر واحد به افغانی".equals(fa)) return "سعر الوحدة بالأفغاني";
        if ("یادداشت / توضیحات".equals(fa)) return "ملاحظة / توضيحات";
        if ("مجموع: 0 افغانی".equals(fa)) return "الإجمالي: 0 أفغاني";
        if ("موجودی: 0".equals(fa)) return "الرصيد: 0";
        if ("موجودی: ".equals(fa)) return "الرصيد: ";
        if ("✅ موجودی ".equals(fa)) return "✅ الرصيد ";
        if ("🧮 محاسبه".equals(fa)) return "🧮 حساب";
        if ("💾 ثبت معامله".equals(fa)) return "💾 تسجيل المعاملة";
        if ("📜 تاریخچه معاملات".equals(fa)) return "📜 سجل المعاملات";
        if ("👤 مشتریان".equals(fa)) return "👤 العملاء";
        if ("📊 گزارش صرافی".equals(fa)) return "📊 تقرير الصرافة";
        if ("💰 مدیریت موجودی".equals(fa)) return "💰 إدارة الرصيد";
        if ("💰 موجودی همه ارزها".equals(fa)) return "💰 أرصدة جميع العملات";
        if ("🔄 تبدیل ارز".equals(fa)) return "🔄 تحويل العملات";
        if ("🔐 گاوصندوق هوشمند".equals(fa)) return "🔐 الخزنة الذكية";
        if ("گاوصندوق در دسترس نیست".equals(fa)) return "الخزنة غير متاحة";
        if ("⚙️ تنظیمات".equals(fa)) return "⚙️ الإعدادات";
        if ("موجودی فعلی: 0".equals(fa)) return "الرصيد الحالي: 0";
        if ("مقدار موجودی جدید".equals(fa)) return "مقدار الرصيد الجديد";
        if ("💾 ذخیره موجودی".equals(fa)) return "💾 حفظ الرصيد";
        if ("ارز را انتخاب کنید".equals(fa)) return "يرجى اختيار العملة";
        if ("موجودی فعلی: ".equals(fa)) return "الرصيد الحالي: ";
        if ("مقدار موجودی را وارد کنید".equals(fa)) return "أدخل مقدار الرصيد";
        if ("مقدار موجودی نادرست است".equals(fa)) return "مقدار الرصيد غير صحيح";
        if ("بستن".equals(fa)) return "إغلاق";
        if ("نرخ افغانی: ۱".equals(fa)) return "سعر الأفغاني: ١";
        if ("هنوز دریافت نشده".equals(fa)) return "لم يتم الاستلام بعد";
        if ("خرید: ".equals(fa)) return "شراء: ";
        if ("فروش: ".equals(fa)) return "بيع: ";
        if ("آخرین دریافت: ".equals(fa)) return "آخر تحديث: ";
        if ("موجودی ".equals(fa)) return "الرصيد ";
        if ("مجموع: ".equals(fa)) return "الإجمالي: ";
        if ("مقدار و نرخ را درست وارد کنید".equals(fa)) return "أدخل المقدار والسعر بشكل صحيح";
        if ("ارز و نوع معامله را انتخاب کنید".equals(fa)) return "اختر العملة ونوع المعاملة";
        if ("مقدار ارز را وارد کنید".equals(fa)) return "أدخل كمية العملة";
        if ("نرخ ارز را وارد کنید".equals(fa)) return "أدخل سعر العملة";
        if ("مقدار یا نرخ نادرست است".equals(fa)) return "المقدار أو السعر غير صحيح";
        if ("مقدار و نرخ باید بیشتر از صفر باشد".equals(fa)) return "يجب أن يكون المقدار والسعر أكبر من صفر";
        if ("افغانی ارز پایه است؛ ارز خارجی را انتخاب کنید.".equals(fa)) return "الأفغاني هو العملة الأساسية؛ اختر عملة أجنبية.";
        if ("موجودی افغانی صرافی کافی نیست.".equals(fa)) return "رصيد الأفغاني في الصرافة غير كافٍ.";
        if ("خطا در ثبت معامله؛ موجودی تغییر نکرد.".equals(fa)) return "حدث خطأ أثناء تسجيل المعاملة؛ لم يتغير الرصيد.";
        if ("✅ معامله با موفقیت ثبت شد".equals(fa)) return "✅ تم تسجيل المعاملة بنجاح";
        if ("تجربه‌ها".equals(fa)) return "تجارب";
        if ("رسید معامله".equals(fa)) return "إيصال المعاملة";
        if ("شناسه معامله: ".equals(fa)) return "معرّف المعاملة: ";
        if ("تاریخ هجری: ".equals(fa)) return "التاريخ الهجري: ";
        if ("مشتری: ".equals(fa)) return "العميل: ";
        if ("بدون نام".equals(fa)) return "بدون اسم";
        if ("تلفن: ".equals(fa)) return "الهاتف: ";
        if ("نوع معامله: ".equals(fa)) return "نوع المعاملة: ";
        if ("ارز: ".equals(fa)) return "العملة: ";
        if ("مقدار: ".equals(fa)) return "المقدار: ";
        if ("نرخ هر واحد: ".equals(fa)) return "سعر الوحدة: ";
        if ("مبلغ نهایی: ".equals(fa)) return "المبلغ النهائي: ";
        if ("یادداشت: ".equals(fa)) return "ملاحظة: ";
        if ("وضعیت حساب: ".equals(fa)) return "حالة الحساب: ";
        if ("تشکر از شما 🌹".equals(fa)) return "شكراً لكم 🌹";
        if ("🧾 رسید معامله".equals(fa)) return "🧾 إيصال المعاملة";
        if ("📋 کپی".equals(fa)) return "📋 نسخ";
        if ("📤 اشتراک‌گذاری".equals(fa)) return "📤 مشاركة";
        if ("رسید معامله تجربه‌ها".equals(fa)) return "إيصال معاملة تجارب";
        if ("📋 رسید کپی شد".equals(fa)) return "📋 تم نسخ الإيصال";
        if ("🧾 رسید معامله تجربه‌ها".equals(fa)) return "🧾 إيصال معاملة تجارب";
        if ("📤 ارسال رسید با...".equals(fa)) return "📤 إرسال الإيصال عبر...";
        if ("برنامه‌ای برای اشتراک‌گذاری پیدا نشد".equals(fa)) return "لم يتم العثور على تطبيق للمشاركة";
        if ("هنوز معامله‌ای ثبت نشده است.".equals(fa)) return "لم يتم تسجيل أي معاملة بعد.";
        if ("باشه".equals(fa)) return "حسناً";
        if ("نوع: ".equals(fa)) return "النوع: ";
        if ("نرخ: ".equals(fa)) return "السعر: ";
        if ("حساب: ".equals(fa)) return "الحساب: ";
        if ("هنوز مشتری ثبت نشده است.".equals(fa)) return "لم يتم تسجيل أي عميل بعد.";
        if ("🔎 جستجوی نام مشتری".equals(fa)) return "🔎 البحث عن اسم العميل";
        if ("بدهکاری: ".equals(fa)) return "المديونية: ";
        if ("افغانی\\n".equals(fa)) return "أفغاني\\n";
        if ("طلبکاری: ".equals(fa)) return "المستحقات: ";
        if ("مانده حساب: ".equals(fa)) return "رصيد الحساب: ";
        if ("🔎 مشتری با این نام پیدا نشد.".equals(fa)) return "🔎 لم يتم العثور على عميل بهذا الاسم.";
        if ("👥 تعداد نتیجه: ".equals(fa)) return "👥 عدد النتائج: ";
        if ("گزارش صرافی".equals(fa)) return "تقرير الصرافة";
        if ("تعداد معاملات: ".equals(fa)) return "عدد المعاملات: ";
        if ("مجموع خرید: ".equals(fa)) return "إجمالي المشتريات: ";
        if ("مجموع فروش: ".equals(fa)) return "إجمالي المبيعات: ";
        if ("اختلاف فروش و خرید: ".equals(fa)) return "الفرق بين البيع والشراء: ";
        if ("📊 گزارش".equals(fa)) return "📊 التقرير";
        if ("مقدار برای تبدیل".equals(fa)) return "المقدار للتحويل";
        if ("نتیجه: 0".equals(fa)) return "النتيجة: 0";
        if ("🔄 تبدیل".equals(fa)) return "🔄 تحويل";
        if ("از ارز".equals(fa)) return "من العملة";
        if ("به ارز".equals(fa)) return "إلى العملة";
        if ("نتیجه: ".equals(fa)) return "النتيجة: ";
        if ("مقدار را درست وارد کنید".equals(fa)) return "أدخل المقدار بشكل صحيح";
        if ("🗑 پاک کردن تاریخچه معاملات".equals(fa)) return "🗑 مسح سجل المعاملات";
        if ("⚠️ پاک کردن تمام اطلاعات صرافی".equals(fa)) return "⚠️ حذف جميع بيانات الصرافة";
        if ("⚙️ تنظیمات صرافی".equals(fa)) return "⚙️ إعدادات الصرافة";
        if ("⚠️ هشدار".equals(fa)) return "⚠️ تحذير";
        if ("آیا مطمئن هستید که تاریخچه معاملات حذف شود؟".equals(fa)) return "هل أنت متأكد من حذف سجل المعاملات؟";
        if ("لغو".equals(fa)) return "إلغاء";
        if ("ادامه".equals(fa)) return "متابعة";
        if ("تأیید نهایی".equals(fa)) return "التأكيد النهائي";
        if ("این عملیات تاریخچه معاملات را حذف می‌کند.".equals(fa)) return "ستؤدي هذه العملية إلى حذف سجل المعاملات.";
        if ("حذف".equals(fa)) return "حذف";
        if ("تاریخچه معاملات حذف شد".equals(fa)) return "تم حذف سجل المعاملات";
        if ("⚠️ هشدار بسیار مهم".equals(fa)) return "⚠️ تحذير مهم جداً";
        if ("تمام موجودی‌ها، معاملات، مشتریان و نرخ‌ها حذف می‌شوند.".equals(fa)) return "سيتم حذف جميع الأرصدة والمعاملات والعملاء والأسعار.";
        if ("آیا واقعاً می‌خواهید تمام اطلاعات صرافی پاک شود؟".equals(fa)) return "هل تريد حقاً حذف جميع بيانات الصرافة؟";
        if ("حذف همه".equals(fa)) return "حذف الكل";
        if ("تمام اطلاعات پاک شد".equals(fa)) return "تم حذف جميع البيانات";
        return fa;
    }

    private String getCurrencyDisplayName(
            String currency
    ) {

        if (ExchangeData.AFN.equals(currency)) {
            return text(
                    "افغانی",
                    "Afghani",
                    "افغانۍ",
                    "افغانی",
                    "अफ़गानी"
            );
        }

        if (ExchangeData.USD.equals(currency)) {
            return text(
                    "دالر",
                    "US Dollar",
                    "ډالر",
                    "ڈالر",
                    "डॉलर"
            );
        }

        if (ExchangeData.EUR.equals(currency)) {
            return text(
                    "یورو",
                    "Euro",
                    "یورو",
                    "یورو",
                    "यूरो"
            );
        }

        if (ExchangeData.GBP.equals(currency)) {
            return text(
                    "پوند انگلیس",
                    "British Pound",
                    "برتانوي پونډ",
                    "برطانوی پاؤنڈ",
                    "ब्रिटिश पाउंड"
            );
        }

        if (ExchangeData.SAR.equals(currency)) {
            return text(
                    "ریال سعودی",
                    "Saudi Riyal",
                    "سعودي ریال",
                    "سعودی ریال",
                    "सऊदी रियाल"
            );
        }

        if (ExchangeData.AED.equals(currency)) {
            return text(
                    "درهم امارات",
                    "UAE Dirham",
                    "اماراتي درهم",
                    "اماراتی درہم",
                    "यूएई दिरहम"
            );
        }

        if (ExchangeData.KWD.equals(currency)) {
            return text(
                    "دینار کویت",
                    "Kuwaiti Dinar",
                    "کویټي دینار",
                    "کویتی دینار",
                    "कुवैती दीनार"
            );
        }

        if (ExchangeData.IQD.equals(currency)) {
            return text(
                    "دینار عراق",
                    "Iraqi Dinar",
                    "عراقي دینار",
                    "عراقی دینار",
                    "इराकी दीनार"
            );
        }

        if (ExchangeData.INR.equals(currency)) {
            return text(
                    "روپیه هند",
                    "Indian Rupee",
                    "هندي روپۍ",
                    "بھارتی روپیہ",
                    "भारतीय रुपया"
            );
        }

        if (ExchangeData.PKR.equals(currency)) {
            return text(
                    "روپیه پاکستانی",
                    "Pakistani Rupee",
                    "پاکستانۍ روپۍ",
                    "پاکستانی روپیہ",
                    "पाकिस्तानी रुपया"
            );
        }

        if (ExchangeData.TRY.equals(currency)) {
            return text(
                    "لیر ترکیه",
                    "Turkish Lira",
                    "ترکي لیره",
                    "ترکی لیرا",
                    "तुर्की लीरा"
            );
        }

        if (ExchangeData.TOMAN.equals(currency)) {
            return text(
                    "تومان",
                    "Toman",
                    "تومان",
                    "تومان",
                    "तोमान"
            );
        }

        return currency;
    }

    private String getDisplayedTransactionType(
            String canonical
    ) {

        if ("خرید".equals(canonical)) {
            return text(
                    "خرید",
                    "Buy",
                    "پېرود",
                    "خرید",
                    "खरीद"
            );
        }

        if ("فروش".equals(canonical)) {
            return text(
                    "فروش",
                    "Sell",
                    "پلور",
                    "فروخت",
                    "बिक्री"
            );
        }

        return canonical;
    }

    private String getDisplayedAccountStatus(
            String canonical
    ) {

        if ("نقدی".equals(canonical)) {
            return text(
                    "نقدی",
                    "Cash",
                    "نغدي",
                    "نقد",
                    "नकद"
            );
        }

        return canonical;
    }

    // =========================================================
    // اندازه
    // =========================================================

    private int dp(int value) {

        return (int) (
                value *
                        getResources()
                                .getDisplayMetrics()
                                .density +
                        0.5f
        );
    }

    private TextView makeText(
            String value,
            float size
    ) {

        TextView tv =
                new TextView(this);

        tv.setText(value);
        tv.setTextSize(size);

        tv.setPadding(
                dp(8),
                dp(10),
                dp(8),
                dp(10)
        );

        return tv;
    }

    private EditText makeInput(
            String hint
    ) {

        EditText input =
                new EditText(this);

        input.setHint(hint);
        input.setTextSize(16);

        input.setPadding(
                dp(12),
                dp(8),
                dp(12),
                dp(8)
        );

        return input;
    }

    private Button makeButton(
            String value
    ) {

        Button button =
                new Button(this);

        button.setText(value);
        button.setTextSize(15);

        return button;
    }

    // =========================================================
    // پرچم ارز
    // =========================================================

    private String getCurrencyFlag(
            String currency
    ) {

        if (ExchangeData.AFN.equals(currency)) {
            return "🇦🇫";
        }

        if (ExchangeData.USD.equals(currency)) {
            return "🇺🇸";
        }

        if (ExchangeData.EUR.equals(currency)) {
            return "🇪🇺";
        }

        if (ExchangeData.GBP.equals(currency)) {
            return "🇬🇧";
        }

        if (ExchangeData.SAR.equals(currency)) {
            return "🇸🇦";
        }

        if (ExchangeData.AED.equals(currency)) {
            return "🇦🇪";
        }

        if (ExchangeData.IQD.equals(currency)) {
            return "🇮🇶";
        }

        if (ExchangeData.KWD.equals(currency)) {
            return "🇰🇼";
        }

        if (ExchangeData.INR.equals(currency)) {
            return "🇮🇳";
        }

        if (ExchangeData.PKR.equals(currency)) {
            return "🇵🇰";
        }

        if (ExchangeData.TRY.equals(currency)) {
            return "🇹🇷";
        }

        if (ExchangeData.TOMAN.equals(currency)) {
            return "🇮🇷";
        }

        return "🌐";
    }

    // =========================================================
    // آداپتر ارز
    // =========================================================

    private ArrayAdapter<String> createCurrencyAdapter(
            String[] items
    ) {

        return new ArrayAdapter<String>(
                this,
                android.R.layout.simple_spinner_item,
                items
        ) {

            @Override
            public View getView(
                    int position,
                    View convertView,
                    android.view.ViewGroup parent
            ) {

                TextView tv =
                        (TextView) super.getView(
                                position,
                                convertView,
                                parent
                        );

                String currency =
                        items[position];

                tv.setText(
                        getCurrencyFlag(currency)
                                + "  "
                                + getCurrencyDisplayName(currency)
                );

                tv.setTextSize(16);
                tv.setTextColor(EX_TEXT);

                tv.setGravity(
                        Gravity.CENTER_VERTICAL
                );

                tv.setPadding(
                        dp(12),
                        dp(8),
                        dp(12),
                        dp(8)
                );

                return tv;
            }

            @Override
            public View getDropDownView(
                    int position,
                    View convertView,
                    android.view.ViewGroup parent
            ) {

                TextView tv =
                        (TextView) super.getDropDownView(
                                position,
                                convertView,
                                parent
                        );

                String currency =
                        items[position];

                tv.setText(
                        getCurrencyFlag(currency)
                                + "  "
                                + getCurrencyDisplayName(currency)
                );

                tv.setTextSize(16);

                tv.setPadding(
                        dp(12),
                        dp(12),
                        dp(12),
                        dp(12)
                );

                tv.setGravity(
                        Gravity.CENTER_VERTICAL
                );

                return tv;
            }
        };
    }

    // =========================================================
    // صفحه اصلی
    // =========================================================

    // رنگ‌های پویا بر اساس تم انتخاب‌شده برنامه
    private int EX_BG;
    private int EX_NAVY;
    private int EX_TEAL;
    private int EX_TEXT;
    private int EX_MUTED;
    private int EX_CARD;
    private int EX_FIELD;
    private int EX_BORDER;
    private int EX_SUMMARY;
    private int appliedThemeColor;
    private boolean appliedNightMode;

    private void applyExchangeTheme() {
        appliedThemeColor = ThemeManager.getThemeColor(this);
        appliedNightMode = ThemeManager.isNightMode(this);

        EX_BG = appliedNightMode ? Color.rgb(15, 23, 32) : Color.rgb(244, 247, 250);
        EX_NAVY = appliedNightMode ? Color.rgb(25, 39, 54) : appliedThemeColor;
        EX_TEAL = appliedThemeColor;
        EX_TEXT = appliedNightMode ? Color.rgb(238, 243, 247) : Color.rgb(39, 55, 68);
        EX_MUTED = appliedNightMode ? Color.rgb(174, 188, 200) : Color.rgb(111, 127, 140);
        EX_CARD = appliedNightMode ? Color.rgb(27, 39, 52) : Color.WHITE;
        EX_FIELD = appliedNightMode ? Color.rgb(36, 51, 66) : Color.rgb(247, 249, 251);
        EX_BORDER = appliedNightMode ? Color.rgb(58, 75, 91) : Color.rgb(226, 232, 237);
        EX_SUMMARY = appliedNightMode ? Color.rgb(31, 57, 65) : Color.rgb(230, 242, 245);
    }

    private GradientDrawable rounded(int color, int radiusDp, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeColor != Color.TRANSPARENT) drawable.setStroke(dp(1), strokeColor);
        return drawable;
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(10), dp(14), dp(10));
        card.setBackground(rounded(EX_CARD, 18, appliedNightMode ? Color.rgb(48, 64, 80) : Color.rgb(230, 235, 240)));
        card.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        return card;
    }

    private void addCard(LinearLayout parent, LinearLayout card) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        parent.addView(card, lp);
    }

    private TextView sectionLabel(String value) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(13);
        label.setTextColor(EX_MUTED);
        label.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        label.setPadding(dp(3), dp(5), dp(3), dp(3));
        return label;
    }

    private void styleField(EditText field) {
        field.setTextSize(14);
        field.setSingleLine(true);
        field.setTextColor(EX_TEXT);
        field.setHintTextColor(EX_MUTED);
        field.setPadding(dp(12), dp(7), dp(12), dp(7));
        field.setBackground(rounded(EX_FIELD, 11, EX_BORDER));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        lp.bottomMargin = dp(5);
        field.setLayoutParams(lp);
    }

    private void styleSpinner(Spinner spinner) {
        spinner.setBackground(rounded(EX_FIELD, 11, EX_BORDER));
        spinner.setPadding(dp(7), dp(2), dp(7), dp(2));
        spinner.setMinimumHeight(dp(44));
    }

    private Button actionButton(String value, boolean primary) {
        Button button = new Button(this);
        button.setText(value);
        button.setTextSize(13);
        button.setAllCaps(false);
        button.setTextColor(primary ? Color.WHITE : EX_TEXT);
        button.setBackground(rounded(primary ? EX_TEAL :
                (appliedNightMode ? Color.rgb(43, 59, 74) : Color.rgb(232, 239, 243)), 13,
                primary ? EX_TEAL : EX_BORDER));
        button.setElevation(dp(1));
        button.setPadding(dp(7), 0, dp(7), 0);
        button.setMinHeight(dp(46));
        button.setMinimumHeight(dp(46));
        return button;
    }

    private void createScreen() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(EX_BG);
        scrollView.setClipToPadding(false);

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setPadding(dp(14), dp(12), dp(14), dp(22));
        scrollView.addView(main);

        // کشیدن صفحه به پایین در ابتدای صفحه، نرخ‌های بازار را دستی تازه می‌کند.
        final float[] refreshTouchStartY = new float[]{0f};
        scrollView.setOnTouchListener((view, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                refreshTouchStartY[0] = event.getY();
            } else if (event.getAction() == MotionEvent.ACTION_UP) {
                float distance = event.getY() - refreshTouchStartY[0];
                if (scrollView.getScrollY() == 0 && distance > dp(90)) {
                    refreshMarketRates();
                }
            }
            return false;
        });

        // سربرگ جمع‌وجور و حرفه‌ای
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER);
        header.setPadding(dp(16), dp(15), dp(16), dp(15));
        header.setBackground(rounded(EX_NAVY, 20, Color.TRANSPARENT));
        header.setElevation(dp(3));
        TextView title = new TextView(this);
        title.setText(text("💱 صرافی تجربه‌ها", "💱 Tajro Exchange", "💱 د تجربو صرافي", "💱 تجربہ ایکسچینج", "💱 तजरो एक्सचेंज"));
        title.setTextSize(22);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        TextView subtitle = new TextView(this);
        subtitle.setText(text("مدیریت آسان خرید و فروش ارز", "Simple currency exchange management", "د اسعارو د پېر او پلور اسانه مدیریت", "کرنسی کی خرید و فروخت کا آسان انتظام", "मुद्रा विनिमय का आसान प्रबंधन"));
        subtitle.setTextSize(12);
        subtitle.setTextColor(Color.rgb(207, 224, 235));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(3), 0, 0);
        header.addView(title);
        header.addView(subtitle);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(-1, -2);
        headerLp.bottomMargin = dp(12);
        main.addView(header, headerLp);

        // نرخ طلا و نقره در همان صفحه صرافی؛ جدا از فرم و اطلاعات معاملات.
        createMetalsCard(main);

        // کارت مشخصات مشتری
        LinearLayout customerCard = makeCard();
        customerCard.addView(sectionLabel(text("اطلاعات مشتری", "Customer details", "د پېرودونکي معلومات", "صارف کی معلومات", "ग्राहक विवरण")));
        customerNameInput = makeInput(text("نام مشتری", "Customer name", "د پېرودونکي نوم", "صارف کا نام", "ग्राहक का नाम"));
        styleField(customerNameInput);
        customerCard.addView(customerNameInput);
        phoneInput = makeInput(text("شماره تلفن", "Phone number", "د ټیلیفون شمېره", "فون نمبر", "फ़ोन नंबर"));
        phoneInput.setInputType(InputType.TYPE_CLASS_PHONE);
        styleField(phoneInput);
        customerCard.addView(phoneInput);
        addCard(main, customerCard);

        // کارت جزئیات معامله
        LinearLayout tradeCard = makeCard();
        tradeCard.addView(sectionLabel(text("جزئیات معامله", "Transaction details", "د معاملې جزئیات", "معاملے کی تفصیلات", "लेन-देन विवरण")));

        tradeCard.addView(sectionLabel(text("انتخاب ارز", "Select currency", "اسعار وټاکئ", "کرنسی منتخب کریں", "मुद्रा चुनें")));
        currencySpinner = new Spinner(this);
        ArrayAdapter<String> currencyAdapter = createCurrencyAdapter(currencies);
        currencyAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        currencySpinner.setAdapter(currencyAdapter);
        String preferredCurrency = LocalCurrencyManager.getSelectedOrDetectedCurrency(this);
        for (int i = 0; i < currencies.length; i++) {
            if (preferredCurrency.equals(currencies[i])) { currencySpinner.setSelection(i); break; }
        }
        styleSpinner(currencySpinner);
        tradeCard.addView(currencySpinner, new LinearLayout.LayoutParams(-1, dp(44)));

        tradeCard.addView(sectionLabel(text("نوع معامله", "Transaction type", "د معاملې ډول", "معاملے کی قسم", "लेन-देन का प्रकार")));
        typeSpinner = new Spinner(this);
        String[] displayedTypes = {getDisplayedTransactionType("خرید"), getDisplayedTransactionType("فروش")};
        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, displayedTypes);
        typeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        typeSpinner.setAdapter(typeAdapter);
        typeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { updateRate(); }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        styleSpinner(typeSpinner);
        LinearLayout.LayoutParams spinnerLp = new LinearLayout.LayoutParams(-1, dp(44));
        spinnerLp.bottomMargin = dp(5);
        tradeCard.addView(typeSpinner, spinnerLp);

        amountInput = makeInput(text("مقدار ارز", "Currency amount", "د اسعارو اندازه", "کرنسی کی مقدار", "मुद्रा की मात्रा"));
        amountInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        styleField(amountInput);
        tradeCard.addView(sectionLabel(text("مقدار ارز", "Amount", "اندازه", "مقدار", "मात्रा")));
        tradeCard.addView(amountInput);

        rateInput = makeInput(text("نرخ هر واحد به افغانی", "Rate per unit in Afghani", "د هر واحد نرخ په افغانۍ", "فی یونٹ افغانی نرخ", "प्रति इकाई अफ़गानी दर"));
        rateInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        styleField(rateInput);
        tradeCard.addView(sectionLabel(text("نرخ هر واحد به افغانی", "Rate per unit in Afghani", "د هر واحد نرخ په افغانۍ", "فی یونٹ افغانی نرخ", "प्रति इकाई अफ़गानी दर")));
        tradeCard.addView(rateInput);

        ratesInfoText = makeText("", 12);
        ratesInfoText.setTextColor(EX_MUTED);
        ratesInfoText.setPadding(dp(4), dp(3), dp(4), dp(5));
        tradeCard.addView(ratesInfoText);

        noteInput = makeInput(text("یادداشت / توضیحات", "Note / description", "یادښت / توضیحات", "نوٹ / وضاحت", "नोट / विवरण"));
        styleField(noteInput);
        tradeCard.addView(noteInput);
        addCard(main, tradeCard);

        // کارت نتیجه و موجودی
        LinearLayout summaryCard = makeCard();
        summaryCard.setBackground(rounded(EX_SUMMARY, 17, EX_BORDER));
        totalText = makeText(text("مجموع: 0 افغانی", "Total: 0 Afghani", "ټول: ۰ افغانۍ", "کل: 0 افغانی", "कुल: 0 अफ़गानी"), 17);
        totalText.setTextColor(EX_TEXT);
        totalText.setTypeface(null, android.graphics.Typeface.BOLD);
        totalText.setGravity(Gravity.CENTER);
        balanceText = makeText(text("موجودی: 0", "Balance: 0", "موجودي: ۰", "بیلنس: 0", "शेष: 0"), 14);
        balanceText.setTextColor(EX_TEAL);
        balanceText.setGravity(Gravity.CENTER);
        summaryCard.addView(totalText);
        summaryCard.addView(balanceText);
        addCard(main, summaryCard);

        // دکمه‌های اصلی کوچک‌تر و مرتب‌تر
        Button calculateButton = actionButton(text("🧮 محاسبه", "🧮 Calculate", "🧮 حساب", "🧮 حساب کریں", "🧮 गणना"), false);
        LinearLayout.LayoutParams calcLp = new LinearLayout.LayoutParams(-1, dp(45));
        calcLp.bottomMargin = dp(7);
        main.addView(calculateButton, calcLp);
        calculateButton.setOnClickListener(v -> calculateTotal());

        Button saveButton = actionButton(text("💾 ثبت معامله", "💾 Save transaction", "💾 معامله ثبت کړئ", "💾 معاملہ محفوظ کریں", "💾 लेन-देन सहेजें"), true);
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(-1, dp(48));
        saveLp.bottomMargin = dp(12);
        main.addView(saveButton, saveLp);
        saveButton.setOnClickListener(v -> saveTransaction());

        // ابزارهای جانبی در چیدمان دو ستونه
        LinearLayout toolsCard = makeCard();
        toolsCard.addView(sectionLabel(text("ابزارهای صرافی", "Exchange tools", "د صرافۍ وسایل", "ایکسچینج ٹولز", "एक्सचेंज टूल्स")));
        addToolRow(toolsCard,
                text("📜 تاریخچه معاملات", "📜 History", "📜 تاریخچه", "📜 تاریخ", "📜 इतिहास"),
                text("👤 مشتریان", "👤 Customers", "👤 پېرودونکي", "👤 صارفین", "👤 ग्राहक"),
                v -> showHistory(), v -> showCustomers());
        addToolRow(toolsCard,
                text("📊 گزارش صرافی", "📊 Reports", "📊 راپور", "📊 رپورٹ", "📊 रिपोर्ट"),
                text("💰 مدیریت موجودی", "💰 Manage balance", "💰 موجودي", "💰 بیلنس", "💰 शेष"),
                v -> showReport(), v -> showBalanceManager());
        addToolRow(toolsCard,
                text("💱 موجودی همه ارزها", "💱 All balances", "💱 ټولې موجودۍ", "💱 تمام بیلنس", "💱 सभी शेष"),
                text("🔄 تبدیل ارز", "🔄 Converter", "🔄 بدلول", "🔄 کنورٹر", "🔄 परिवर्तक"),
                v -> showBalances(), v -> showConverter());
        addToolRow(toolsCard,
                text("🔐 گاوصندوق", "🔐 Smart vault", "🔐 خزانه", "🔐 والٹ", "🔐 तिजोरी"),
                text("⚙️ تنظیمات", "⚙️ Settings", "⚙️ تنظیمات", "⚙️ ترتیبات", "⚙️ सेटिंग्स"),
                v -> {
                    try { startActivity(new Intent(this, VaultActivity.class)); }
                    catch (Exception e) { Toast.makeText(this, text("گاوصندوق در دسترس نیست", "Vault is not available", "خزانه شتون نه لري", "والٹ دستیاب نہیں ہے", "तिजोरी उपलब्ध नहीं है"), Toast.LENGTH_SHORT).show(); }
                }, v -> showSettings());
        addCard(main, toolsCard);

        currencySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateBalance();
                updateRate();
                if (position >= 0 && position < currencies.length) {
                    LocalCurrencyManager.saveSelectedCurrency(ExchangeActivity.this, currencies[position]);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });

        setContentView(scrollView);
        updateBalance();
        updateRate();
        loadCachedMetalPrices();
        refreshMetalPrices(false);
    }

    private void addToolRow(LinearLayout parent, String firstText, String secondText,
                            View.OnClickListener firstAction, View.OnClickListener secondAction) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Button first = actionButton(firstText, false);
        Button second = actionButton(secondText, false);
        LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, dp(43), 1f);
        cell.setMargins(dp(3), dp(4), dp(3), dp(4));
        row.addView(first, cell);
        LinearLayout.LayoutParams cell2 = new LinearLayout.LayoutParams(0, dp(43), 1f);
        cell2.setMargins(dp(3), dp(4), dp(3), dp(4));
        row.addView(second, cell2);
        first.setOnClickListener(firstAction);
        second.setOnClickListener(secondAction);
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }


    // =========================================================
    // نرخ طلا و نقره - مستقل از سیستم معاملات ارز
    // =========================================================

    private void createMetalsCard(LinearLayout parent) {
        metalsCard = makeCard();
        metalsCard.addView(sectionLabel(text(
                "نرخ طلا", "Gold rate", "د سرو زرو نرخ", "سونے کی شرح", "सोने का भाव"
        )));

        TextView currencyLabel = makeText(text(
                "انتخاب ارز محلی", "Select local currency", "ځايي اسعار وټاکئ",
                "مقامی کرنسی منتخب کریں", "स्थानीय मुद्रा चुनें"
        ), 12);
        currencyLabel.setTextColor(EX_MUTED);
        metalsCard.addView(currencyLabel);

        metalCurrencySpinner = new Spinner(this);
        ArrayAdapter<String> adapter = createCurrencyAdapter(currencies);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        metalCurrencySpinner.setAdapter(adapter);

        String preferred = LocalCurrencyManager.getSelectedOrDetectedCurrency(this);
        for (int i = 0; i < currencies.length; i++) {
            if (preferred != null && preferred.equals(currencies[i])) {
                metalCurrencySpinner.setSelection(i);
                break;
            }
        }
        styleSpinner(metalCurrencySpinner);
        metalsCard.addView(metalCurrencySpinner, new LinearLayout.LayoutParams(-1, dp(42)));

        goldPricesText = makeText(text(
                "در انتظار دریافت نرخ", "Waiting for price", "د نرخ ترلاسه کېدو ته انتظار",
                "قیمت کے انتظار میں", "भाव की प्रतीक्षा"
        ), 13);
        goldPricesText.setTextColor(EX_TEXT);
        goldPricesText.setPadding(dp(4), dp(8), dp(4), dp(7));
        metalsCard.addView(goldPricesText);

        TextView silverHeading = sectionLabel(text(
                "نرخ نقره", "Silver rate", "د سپینو زرو نرخ", "چاندی کی شرح", "चाँदी का भाव"
        ));
        metalsCard.addView(silverHeading);

        silverPricesText = makeText(text(
                "در انتظار دریافت نرخ", "Waiting for price", "د نرخ ترلاسه کېدو ته انتظار",
                "قیمت کے انتظار میں", "भाव की प्रतीक्षा"
        ), 13);
        silverPricesText.setTextColor(EX_TEXT);
        silverPricesText.setPadding(dp(4), dp(8), dp(4), dp(7));
        metalsCard.addView(silverPricesText);

        metalsUpdateText = makeText("", 11);
        metalsUpdateText.setTextColor(EX_MUTED);
        metalsUpdateText.setPadding(dp(4), dp(3), dp(4), dp(2));
        metalsCard.addView(metalsUpdateText);

        TextView source = makeText(text(
                "منبع: Gold API", "Source: Gold API", "سرچینه: Gold API",
                "ماخذ: Gold API", "स्रोत: Gold API"
        ), 11);
        source.setTextColor(EX_TEAL);
        metalsCard.addView(source);

        TextView disclaimer = makeText(text(
                "قیمت‌ها نرخ لحظه‌ای جهانی بر اساس هر گرام‌اند؛ نرخ خریدوفروش زیورآلات محلی ممکن است متفاوت باشد.",
                "Indicative live spot prices per gram; local jewelry buying and selling prices may differ.",
                "دا هر ګرام لپاره د بازار اټکلي شېبه‌یي نرخ دی؛ د ګاڼو ځايي پېر او پلور بیه توپیر لرلی شي.",
                "یہ فی گرام عالمی اسپاٹ قیمت ہے؛ مقامی زیورات کی خرید و فروخت کی قیمت مختلف ہو سکتی ہے۔",
                "ये प्रति ग्राम वैश्विक स्पॉट भाव हैं; स्थानीय आभूषण खरीद-बिक्री की कीमत अलग हो सकती है।"
        ), 10);
        disclaimer.setTextColor(EX_MUTED);
        disclaimer.setPadding(dp(4), dp(4), dp(4), 0);
        metalsCard.addView(disclaimer);

        metalCurrencySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parentView, View view, int position, long id) {
                if (position >= 0 && position < currencies.length) {
                    LocalCurrencyManager.saveSelectedCurrency(
                            ExchangeActivity.this, currencies[position]);
                    renderMetalPrices();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parentView) { }
        });

        addCard(parent, metalsCard);
    }

    private void loadCachedMetalPrices() {
        android.content.SharedPreferences cache =
                getSharedPreferences(METALS_PREFS, MODE_PRIVATE);
        goldSpotUsdOz = Double.longBitsToDouble(
                cache.getLong("gold_usd_oz_bits", Double.doubleToLongBits(0d)));
        silverSpotUsdOz = Double.longBitsToDouble(
                cache.getLong("silver_usd_oz_bits", Double.doubleToLongBits(0d)));
        metalsUpdatedAt = cache.getLong("updated_at", 0L);
        renderMetalPrices();
    }

    private void refreshMetalPrices(boolean force) {
        if (metalsRequestInProgress) return;
        if (!force && metalsUpdatedAt > 0
                && System.currentTimeMillis() - metalsUpdatedAt < METALS_REFRESH_INTERVAL) {
            return;
        }

        metalsRequestInProgress = true;
        if (metalsUpdateText != null) {
            metalsUpdateText.setText(text(
                    "در حال دریافت نرخ طلا و نقره...", "Fetching gold and silver rates...",
                    "د سرو زرو او سپینو زرو نرخونه ترلاسه کېږي...",
                    "سونے اور چاندی کے ریٹس حاصل ہو رہے ہیں...",
                    "सोने और चाँदी के भाव प्राप्त हो रहे हैं..."
            ));
        }

        Thread worker = new Thread(() -> {
            HttpURLConnection goldConnection = null;
            HttpURLConnection silverConnection = null;
            try {
                JSONObject gold = fetchMetalJson("https://api.gold-api.com/price/XAU");
                JSONObject silver = fetchMetalJson("https://api.gold-api.com/price/XAG");

                double newGold = gold.optDouble("price", 0d);
                double newSilver = silver.optDouble("price", 0d);
                if (!isValidMetalPrice(newGold) || !isValidMetalPrice(newSilver)) {
                    throw new IllegalStateException("Invalid precious metal price");
                }

                String goldUpdated = gold.optString("updatedAt", "");
                String silverUpdated = silver.optString("updatedAt", "");
                long sourceTime = parseMetalTimestamp(goldUpdated);
                long silverTime = parseMetalTimestamp(silverUpdated);
                long updated = sourceTime > 0 && silverTime > 0
                        ? Math.min(sourceTime, silverTime) : System.currentTimeMillis();

                runOnUiThread(() -> {
                    goldSpotUsdOz = newGold;
                    silverSpotUsdOz = newSilver;
                    metalsUpdatedAt = updated;
                    getSharedPreferences(METALS_PREFS, MODE_PRIVATE).edit()
                            .putLong("gold_usd_oz_bits", Double.doubleToLongBits(newGold))
                            .putLong("silver_usd_oz_bits", Double.doubleToLongBits(newSilver))
                            .putLong("updated_at", updated)
                            .apply();
                    metalsRequestInProgress = false;
                    renderMetalPrices();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    metalsRequestInProgress = false;
                    if (metalsUpdateText != null) {
                        if (metalsUpdatedAt > 0) {
                            renderMetalPrices();
                            metalsUpdateText.setText(metalsUpdateText.getText() + "\n"
                                    + text("دریافت تازه انجام نشد؛ نرخ ذخیره‌شده نمایش داده می‌شود.",
                                    "Refresh failed; showing the last saved prices.",
                                    "تازه کول ناکام شو؛ وروستی خوندي نرخونه ښودل کېږي.",
                                    "تازہ کاری ناکام؛ آخری محفوظ قیمت دکھائے جا رہے ہیں۔",
                                    "रीफ्रेश विफल; अंतिम सहेजे भाव दिखाए जा रहे हैं।"));
                        } else {
                            metalsUpdateText.setText(text(
                                    "نرخ فلزات دریافت نشد؛ اتصال اینترنت را بررسی کنید.",
                                    "Could not fetch metal prices; check your internet connection.",
                                    "د فلزاتو نرخونه ترلاسه نه شول؛ انټرنېټ وګورئ.",
                                    "دھاتوں کے ریٹس نہیں ملے؛ انٹرنیٹ چیک کریں۔",
                                    "धातुओं के भाव नहीं मिले; इंटरनेट जाँचें।"
                            ));
                        }
                    }
                });
            }
        }, "PreciousMetalRates");
        worker.start();
    }

    private JSONObject fetchMetalJson(String endpoint) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "NTAJ-Android");
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new java.io.IOException("Metal API HTTP " + status);
            }
            InputStream stream = connection.getInputStream();
            BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
            StringBuilder body = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) body.append(line);
            reader.close();
            stream.close();
            return new JSONObject(body.toString());
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private boolean isValidMetalPrice(double value) {
        return value > 0 && !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private long parseMetalTimestamp(String value) {
        if (value == null || value.trim().isEmpty()) return 0L;
        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ssX",
                "yyyy-MM-dd'T'HH:mm:ss.SSSX",
                "yyyy-MM-dd'T'HH:mm:ss'Z'"
        };
        for (String pattern : patterns) {
            try {
                SimpleDateFormat parser = new SimpleDateFormat(pattern, Locale.US);
                parser.setTimeZone(TimeZone.getTimeZone("UTC"));
                Date parsed = parser.parse(value);
                if (parsed != null) return parsed.getTime();
            } catch (Exception ignored) { }
        }
        return 0L;
    }

    private void renderMetalPrices() {
        if (goldPricesText == null || silverPricesText == null) return;
        String currency = ExchangeData.AFN;
        if (metalCurrencySpinner != null && metalCurrencySpinner.getSelectedItem() != null) {
            int position = metalCurrencySpinner.getSelectedItemPosition();
            if (position >= 0 && position < currencies.length) currency = currencies[position];
        }

        if (!isValidMetalPrice(goldSpotUsdOz) || !isValidMetalPrice(silverSpotUsdOz)) {
            String waiting = text("در انتظار دریافت نرخ", "Waiting for price",
                    "د نرخ ترلاسه کېدو ته انتظار", "قیمت کے انتظار میں", "भाव की प्रतीक्षा");
            goldPricesText.setText(waiting);
            silverPricesText.setText(waiting);
            return;
        }

        double localPerUsd = getLocalCurrencyPerUsd(currency);
        boolean localAvailable = isValidMetalPrice(localPerUsd);
        goldPricesText.setText(buildMetalRows(true, currency, localPerUsd, localAvailable));
        silverPricesText.setText(buildMetalRows(false, currency, localPerUsd, localAvailable));

        if (metalsUpdateText != null) {
            String time = new SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.getDefault())
                    .format(new Date(metalsUpdatedAt));
            metalsUpdateText.setText(text(
                    "آخرین بروزرسانی: ", "Last updated: ", "وروستی تازه کېدل: ",
                    "آخری تازہ کاری: ", "अंतिम अपडेट: "
            ) + time);
        }
    }

    private double getLocalCurrencyPerUsd(String currency) {
        if (ExchangeData.USD.equals(currency)) return 1d;
        if (ExchangeData.AFN.equals(currency)) {
            if (!exchangeData.hasFreshOnlineRate(ExchangeData.USD)) return 0d;
            return exchangeData.getRate(ExchangeData.USD);
        }

        // نرخ‌های فعلی صرافی به افغانی برای هر واحد ارز هستند؛
        // بنابراین تبدیل USD به ارز انتخابی از مسیر AFN انجام می‌شود.
        if (!exchangeData.hasFreshOnlineRate(ExchangeData.USD)
                || !exchangeData.hasFreshOnlineRate(currency)) return 0d;
        double afnPerUsd = exchangeData.getRate(ExchangeData.USD);
        double afnPerLocal = exchangeData.getRate(currency);
        if (!isValidMetalPrice(afnPerUsd) || !isValidMetalPrice(afnPerLocal)) return 0d;
        return afnPerUsd / afnPerLocal;
    }

    private String buildMetalRows(boolean gold, String currency,
                                 double localPerUsd, boolean localAvailable) {
        StringBuilder result = new StringBuilder();
        result.append(text("عیار", "Purity", "عیار", "خالص پن", "शुद्धता"));
        result.append("       ");
        result.append(text("قیمت هر گرام", "Price per gram", "د هر ګرام بیه",
                "فی گرام قیمت", "प्रति ग्राम कीमत"));
        result.append("\n");

        int[] purities = gold ? new int[]{24, 22, 21, 18, 14}
                : new int[]{999, 925, 900};
        for (int purity : purities) {
            double factor = gold ? purity / 24d : purity / 1000d;
            double usdPerGram = (gold ? goldSpotUsdOz : silverSpotUsdOz)
                    / TROY_OUNCE_GRAMS * factor;
            result.append(gold ? purity + "K" : String.valueOf(purity));
            result.append("       $");
            result.append(formatMetalNumber(usdPerGram));
            result.append(" USD");
            if (localAvailable) {
                result.append("   •   ");
                result.append(formatMetalNumber(usdPerGram * localPerUsd));
                result.append(" ");
                result.append(getCurrencyDisplayName(currency));
            }
            result.append("\n");
        }
        if (!localAvailable) {
            result.append(text("قیمت محلی در دسترس نیست", "Local price unavailable",
                    "ځايي بیه نشته", "مقامی قیمت دستیاب نہیں", "स्थानीय कीमत उपलब्ध नहीं"));
        }
        return result.toString().trim();
    }

    private String formatMetalNumber(double value) {
        if (!isValidMetalPrice(value)) return "—";
        return String.format(Locale.US, "%,.2f", value);
    }

    // =========================================================
    // مدیریت موجودی
    // =========================================================

    private void showBalanceManager() {

        LinearLayout layout =
                new LinearLayout(this);

        layout.setOrientation(
                LinearLayout.VERTICAL
        );

        layout.setPadding(
                dp(15),
                dp(5),
                dp(15),
                dp(5)
        );

        Spinner spinner =
                new Spinner(this);

        ArrayAdapter<String> adapter =
                createCurrencyAdapter(currencies);

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinner.setAdapter(adapter);

        TextView currentText =
                makeText(
                        text(
                                "موجودی فعلی: 0",
                                "Current balance: 0",
                                "اوسنی موجودي: ۰",
                                "موجودہ بیلنس: 0",
                                "वर्तमान शेष: 0"
                        ),
                        17
                );

        currentText.setGravity(
                Gravity.CENTER
        );

        EditText amount =
                makeInput(
                        text(
                                "مقدار موجودی جدید",
                                "New balance amount",
                                "د نوې موجودۍ اندازه",
                                "نئے بیلنس کی مقدار",
                                "नए शेष की मात्रा"
                        )
                );

        amount.setInputType(
                InputType.TYPE_CLASS_NUMBER |
                        InputType.TYPE_NUMBER_FLAG_DECIMAL
        );

        Button save =
                makeButton(
                        text(
                                "💾 ذخیره موجودی",
                                "💾 Save balance",
                                "💾 موجودي خوندي کړئ",
                                "💾 بیلنس محفوظ کریں",
                                "💾 शेष सहेजें"
                        )
                );

        layout.addView(
                makeText(
                        text(
                                "ارز را انتخاب کنید",
                                "Select currency",
                                "اسعار وټاکئ",
                                "کرنسی منتخب کریں",
                                "मुद्रा चुनें"
                        ),
                        16
                )
        );

        layout.addView(spinner);
        layout.addView(currentText);
        layout.addView(amount);
        layout.addView(save);

        spinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id
                    ) {

                        String currency =
                                currencies[position];

                        currentText.setText(
                                text(
                                        "موجودی فعلی: ",
                                        "Current balance: ",
                                        "اوسنی موجودي: ",
                                        "موجودہ بیلنس: ",
                                        "वर्तमान शेष: "
                                ) +
                                        getCurrencyFlag(currency) +
                                        " " +
                                        formatNumber(
                                                exchangeData
                                                        .getBalance(
                                                                currency
                                                        )
                                        )
                        );
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent
                    ) {
                    }
                }
        );

        save.setOnClickListener(
                v -> {

                    String currency =
                            spinner
                                    .getSelectedItem()
                                    .toString();

                    String value =
                            amount.getText()
                                    .toString()
                                    .trim();

                    if (value.isEmpty()) {

                        Toast.makeText(
                                this,
                                text(
                                        "مقدار موجودی را وارد کنید",
                                        "Enter the balance amount",
                                        "د موجودۍ اندازه ولیکئ",
                                        "بیلنس کی مقدار درج کریں",
                                        "शेष की मात्रा दर्ज करें"
                                ),
                                Toast.LENGTH_SHORT
                        ).show();

                        return;
                    }

                    try {

                        double newBalance =
                                Double.parseDouble(value);

                        if (
                                Double.isNaN(newBalance) ||
                                Double.isInfinite(newBalance) ||
                                newBalance < 0
                        ) {
                            throw new Exception();
                        }

                        exchangeData.setBalance(
                                currency,
                                newBalance
                        );

                        updateBalance();

                        currentText.setText(
                                text(
                                        "موجودی فعلی: ",
                                        "Current balance: ",
                                        "اوسنی موجودي: ",
                                        "موجودہ بیلنس: ",
                                        "वर्तमान शेष: "
                                ) +
                                        getCurrencyFlag(currency) +
                                        " " +
                                        formatNumber(newBalance)
                        );

                        amount.setText("");

                        Toast.makeText(
                                this,
                                text(
                                        "✅ موجودی " +
                                                getCurrencyDisplayName(currency) +
                                                " ذخیره شد",
                                        "✅ Balance of " +
                                                getCurrencyDisplayName(currency) +
                                                " saved",
                                        "✅ د " +
                                                getCurrencyDisplayName(currency) +
                                                " موجودي خوندي شوه",
                                        "✅ " +
                                                getCurrencyDisplayName(currency) +
                                                " کا بیلنس محفوظ ہوگیا",
                                        "✅ " +
                                                getCurrencyDisplayName(currency) +
                                                " का शेष सहेजा गया"
                                ),
                                Toast.LENGTH_SHORT
                        ).show();

                    } catch (Exception e) {

                        Toast.makeText(
                                this,
                                text(
                                        "مقدار موجودی نادرست است",
                                        "Invalid balance amount",
                                        "د موجودۍ اندازه ناسمه ده",
                                        "بیلنس کی مقدار غلط ہے",
                                        "शेष की मात्रा गलत है"
                                ),
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );

        new AlertDialog.Builder(this)
                .setTitle(
                        text(
                                "💰 مدیریت موجودی",
                                "💰 Balance management",
                                "💰 د موجودۍ مدیریت",
                                "💰 بیلنس کا انتظام",
                                "💰 शेष प्रबंधन"
                        )
                )
                .setView(layout)
                .setNegativeButton(
                        text(
                                "بستن",
                                "Close",
                                "بندول",
                                "بند کریں",
                                "बंद करें"
                        ),
                        null
                )
                .show();
    }

    // =========================================================
    // نرخ
    // =========================================================

    private void updateRate() {

        if (currencySpinner == null || rateInput == null || exchangeData == null) {
            return;
        }

        Object selected = currencySpinner.getSelectedItem();
        if (selected == null) return;

        String currency = selected.toString();
        if (ExchangeData.AFN.equals(currency)) {
            rateInput.setText("1");
            if (ratesInfoText != null) {
                ratesInfoText.setText(text(
                        "نرخ افغانی: ۱", "Afghani rate: 1", "د افغانۍ نرخ: ۱", "افغانی کی شرح: ۱", "अफ़गानी दर: १"
                ));
            }
            return;
        }

        double buyRate = exchangeData.getBuyRate(currency);
        double sellRate = exchangeData.getSellRate(currency);
        boolean buying = typeSpinner == null || typeSpinner.getSelectedItemPosition() == 0;
        double selectedRate = buying ? buyRate : sellRate;

        if (selectedRate > 0) {
            rateInput.setText(formatNumber(selectedRate));
        }

        if (ratesInfoText != null) {
            String updateLabel;
            long updatedAt = exchangeData.getLastRateUpdateTime();
            if (updatedAt > 0) {
                updateLabel = new SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.getDefault())
                        .format(new Date(updatedAt));
            } else {
                updateLabel = text("هنوز دریافت نشده", "Not fetched yet", "تر اوسه نه دی ترلاسه شوی", "ابھی موصول نہیں ہوا", "अभी प्राप्त नहीं हुआ");
            }
            ratesInfoText.setText(
                    text("خرید: ", "Buy: ", "پېرود: ", "خرید: ", "खरीद: ") + formatNumber(buyRate)
                            + "    " + text("فروش: ", "Sell: ", "پلور: ", "فروخت: ", "बिक्री: ") + formatNumber(sellRate)
                            + "\n" + text("آخرین دریافت: ", "Last fetched: ", "وروستی ترلاسه کول: ", "آخری وصولی: ", "अंतिम प्राप्ति: ") + updateLabel
            );
        }
    }

    // =========================================================
    // موجودی
    // =========================================================

    private void updateBalance() {

        if (
                exchangeData == null ||
                currencySpinner == null ||
                balanceText == null
        ) {
            return;
        }

        Object selected =
                currencySpinner.getSelectedItem();

        if (selected == null) {
            return;
        }

        String currency =
                selected.toString();

        double balance =
                exchangeData.getBalance(currency);

        balanceText.setText(
                text(
                        "موجودی ",
                        "Balance ",
                        "موجودي ",
                        "بیلنس ",
                        "शेष "
                ) +
                        getCurrencyFlag(currency) +
                        " " +
                        getCurrencyDisplayName(currency) +
                        ": " +
                        formatNumber(balance)
        );
    }

    // =========================================================
    // محاسبه
    // =========================================================

    private void calculateTotal() {

        try {

            double amount =
                    Double.parseDouble(
                            amountInput
                                    .getText()
                                    .toString()
                                    .trim()
                    );

            double rate =
                    Double.parseDouble(
                            rateInput
                                    .getText()
                                    .toString()
                                    .trim()
                    );

            if (amount <= 0 || rate <= 0) {
                throw new Exception();
            }

            double total = amount * rate;

            totalText.setText(
                    text(
                            "مجموع: ",
                            "Total: ",
                            "ټول: ",
                            "کل: ",
                            "कुल: "
                    ) +
                            formatNumber(total) +
                            " " +
                            text(
                                    "افغانی",
                                    "Afghani",
                                    "افغانۍ",
                                    "افغانی",
                                    "अफ़गानी"
                            )
            );

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    text(
                            "مقدار و نرخ را درست وارد کنید",
                            "Enter a valid amount and rate",
                            "اندازه او نرخ سم ولیکئ",
                            "مقدار اور نرخ درست درج کریں",
                            "मात्रा और दर सही दर्ज करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    // =========================================================
    // ثبت معامله
    // =========================================================

    private void saveTransaction() {

        String customerName =
                customerNameInput.getText()
                        .toString()
                        .trim();

        String phone =
                phoneInput.getText()
                        .toString()
                        .trim();

        Object currencyObject =
                currencySpinner.getSelectedItem();

        if (currencyObject == null) {

            Toast.makeText(
                    this,
                    text(
                            "ارز و نوع معامله را انتخاب کنید",
                            "Select currency and transaction type",
                            "اسعار او د معاملې ډول وټاکئ",
                            "کرنسی اور معاملے کی قسم منتخب کریں",
                            "मुद्रा और लेन-देन का प्रकार चुनें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        String currency =
                currencyObject.toString();

        int typePosition =
                typeSpinner.getSelectedItemPosition();

        String type;

        if (typePosition == 0) {
            type = "خرید";
        } else {
            type = "فروش";
        }

        String amountText =
                amountInput.getText()
                        .toString()
                        .trim();

        String rateText =
                rateInput.getText()
                        .toString()
                        .trim();

        String note =
                noteInput.getText()
                        .toString()
                        .trim();

        if (amountText.isEmpty()) {

            Toast.makeText(
                    this,
                    text(
                            "مقدار ارز را وارد کنید",
                            "Enter the currency amount",
                            "د اسعارو اندازه ولیکئ",
                            "کرنسی کی مقدار درج کریں",
                            "मुद्रा की मात्रा दर्ज करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (rateText.isEmpty()) {

            Toast.makeText(
                    this,
                    text(
                            "نرخ ارز را وارد کنید",
                            "Enter the exchange rate",
                            "د اسعارو نرخ ولیکئ",
                            "کرنسی کی شرح درج کریں",
                            "विनिमय दर दर्ज करें"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        double amount;
        double rate;

        try {

            amount =
                    Double.parseDouble(amountText);

            rate =
                    Double.parseDouble(rateText);

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    text(
                            "مقدار یا نرخ نادرست است",
                            "Invalid amount or rate",
                            "اندازه یا نرخ ناسم دی",
                            "مقدار یا شرح غلط ہے",
                            "मात्रा या दर गलत है"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (
                Double.isNaN(amount) ||
                Double.isInfinite(amount) ||
                Double.isNaN(rate) ||
                Double.isInfinite(rate) ||
                amount <= 0 ||
                rate <= 0
        ) {

            Toast.makeText(
                    this,
                    text(
                            "مقدار و نرخ باید بیشتر از صفر باشد",
                            "Amount and rate must be greater than zero",
                            "اندازه او نرخ باید له صفر څخه زیات وي",
                            "مقدار اور شرح صفر سے زیادہ ہونی چاہیے",
                            "मात्रा और दर शून्य से अधिक होनी चाहिए"
                    ),
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (ExchangeData.AFN.equals(currency)) {

            Toast.makeText(
                    this,
                    text(
                            "افغانی ارز پایه است؛ ارز خارجی را انتخاب کنید.",
                            "Afghani is the base currency; select a foreign currency.",
                            "افغانۍ بنسټیز اسعار دي؛ بهرني اسعار وټاکئ.",
                            "افغانی بنیادی کرنسی ہے؛ غیر ملکی کرنسی منتخب کریں۔",
                            "अफ़गानी आधार मुद्रा है; विदेशी मुद्रा चुनें।"
                    ),
                    Toast.LENGTH_LONG
            ).show();

            return;
        }

        double total = amount * rate;

        double afnBalance =
                exchangeData.getBalance(
                        ExchangeData.AFN
                );

        double currencyBalance =
                exchangeData.getBalance(currency);

        if ("خرید".equals(type)) {

            if (afnBalance < total) {

                Toast.makeText(
                        this,
                        text(
                                "موجودی افغانی صرافی کافی نیست.",
                                "The exchange does not have enough Afghani balance.",
                                "د صرافۍ افغانۍ موجودي کافي نه ده.",
                                "ایکسچینج میں افغانی کا بیلنس کافی نہیں ہے۔",
                                "एक्सचेंज में अफ़गानी का शेष पर्याप्त नहीं है।"
                        ),
                        Toast.LENGTH_LONG
                ).show();

                return;
            }

        } else {

            if (currencyBalance < amount) {

                Toast.makeText(
                        this,
                        text(
                                "موجودی " +
                                        getCurrencyDisplayName(currency) +
                                        " کافی نیست.",
                                "Not enough " +
                                        getCurrencyDisplayName(currency) +
                                        " balance.",
                                "د " +
                                        getCurrencyDisplayName(currency) +
                                        " موجودي کافي نه ده.",
                                getCurrencyDisplayName(currency) +
                                        " کا بیلنس کافی نہیں ہے۔",
                                getCurrencyDisplayName(currency) +
                                        " का शेष पर्याप्त नहीं है।"
                        ),
                        Toast.LENGTH_LONG
                ).show();

                return;
            }
        }

        boolean saved =
                exchangeData.saveTransaction(
                        customerName,
                        phone,
                        currency,
                        type,
                        amount,
                        rate,
                        "نقدی",
                        note
                );

        if (!saved) {

            Toast.makeText(
                    this,
                    text(
                            "خطا در ثبت معامله؛ موجودی تغییر نکرد.",
                            "Transaction could not be saved; balance was not changed.",
                            "د معاملې په ثبتولو کې ستونزه؛ موجودي بدله نه شوه.",
                            "معاملہ محفوظ نہیں ہوا؛ بیلنس تبدیل نہیں ہوا۔",
                            "लेन-देन सहेजा नहीं गया; शेष नहीं बदला।"
                    ),
                    Toast.LENGTH_LONG
            ).show();

            return;
        }

        if ("خرید".equals(type)) {

            exchangeData.setBalance(
                    ExchangeData.AFN,
                    afnBalance - total
            );

            exchangeData.addBalance(
                    currency,
                    amount
            );

        } else {

            exchangeData.setBalance(
                    currency,
                    currencyBalance - amount
            );

            exchangeData.addBalance(
                    ExchangeData.AFN,
                    total
            );
        }

        exchangeData.setRate(
                currency,
                rate
        );

        totalText.setText(
                text(
                        "مجموع: ",
                        "Total: ",
                        "ټول: ",
                        "کل: ",
                        "कुल: "
                ) +
                        formatNumber(total) +
                        " " +
                        text(
                                "افغانی",
                                "Afghani",
                                "افغانۍ",
                                "افغانی",
                                "अफ़गानी"
                        )
        );

        updateBalance();

        long transactionId =
                System.currentTimeMillis();

        String date =
                formatDate(transactionId);

        String receipt =
                createReceiptText(
                        transactionId,
                        customerName,
                        phone,
                        currency,
                        type,
                        amount,
                        rate,
                        total,
                        note,
                        date
                );

        customerNameInput.setText("");
        phoneInput.setText("");
        amountInput.setText("");
        rateInput.setText("");
        noteInput.setText("");

        updateRate();

        Toast.makeText(
                this,
                text(
                        "✅ معامله با موفقیت ثبت شد",
                        "✅ Transaction saved successfully",
                        "✅ معامله په بریالیتوب ثبت شوه",
                        "✅ معاملہ کامیابی سے محفوظ ہوگیا",
                        "✅ लेन-देन सफलतापूर्वक सहेजा गया"
                ),
                Toast.LENGTH_SHORT
        ).show();

        showTransactionReceipt(receipt);
    }

    // =========================================================
    // رسید
    // =========================================================

    private String createReceiptText(
            long transactionId,
            String customerName,
            String phone,
            String currency,
            String type,
            double amount,
            double rate,
            double total,
            String note,
            String date
    ) {

        StringBuilder receipt =
                new StringBuilder();

        receipt.append(
                "━━━━━━━━━━━━━━━━━━━━\n"
        );

        receipt.append(
                "       💱 " +
                        text(
                                "تجربه‌ها",
                                "Tajrobehha",
                                "تجربې",
                                "تجربے",
                                "तजरोबेहा"
                        ) +
                        "\n"
        );

        receipt.append(
                "       🧾 " +
                        text(
                                "رسید معامله",
                                "Transaction receipt",
                                "د معاملې رسید",
                                "معاملے کی رسید",
                                "लेन-देन रसीद"
                        ) +
                        "\n"
        );

        receipt.append(
                "━━━━━━━━━━━━━━━━━━━━\n\n"
        );

        receipt.append(
                "🆔 " +
                        text(
                                "شناسه معامله: ",
                                "Transaction ID: ",
                                "د معاملې پېژندنه: ",
                                "معاملے کی شناخت: ",
                                "लेन-देन आईडी: "
                        )
        );

        receipt.append(transactionId);
        receipt.append("\n");

        receipt.append(
                "📅 " +
                        text(
                                "تاریخ هجری: ",
                                "Hijri date: ",
                                "هجري نېټه: ",
                                "ہجری تاریخ: ",
                                "हिजरी तारीख: "
                        )
        );

        receipt.append(date);
        receipt.append("\n\n");

        receipt.append(
                "👤 " +
                        text(
                                "مشتری: ",
                                "Customer: ",
                                "پېرودونکی: ",
                                "صارف: ",
                                "ग्राहक: "
                        )
        );

        receipt.append(
                customerName.isEmpty()
                        ? text(
                                "بدون نام",
                                "No name",
                                "بې نومه",
                                "بغیر نام",
                                "बिना नाम"
                        )
                        : customerName
        );

        receipt.append("\n");

        if (!phone.isEmpty()) {

            receipt.append(
                    "📱 " +
                            text(
                                    "تلفن: ",
                                    "Phone: ",
                                    "ټیلیفون: ",
                                    "فون: ",
                                    "फ़ोन: "
                            )
            );

            receipt.append(phone);
            receipt.append("\n");
        }

        receipt.append("\n");

        receipt.append(
                "🔄 " +
                        text(
                                "نوع معامله: ",
                                "Transaction type: ",
                                "د معاملې ډول: ",
                                "معاملے کی قسم: ",
                                "लेन-देन प्रकार: "
                        )
        );

        receipt.append(
                getDisplayedTransactionType(type)
        );

        receipt.append("\n");

        receipt.append(
                "💱 " +
                        text(
                                "ارز: ",
                                "Currency: ",
                                "اسعار: ",
                                "کرنسی: ",
                                "मुद्रा: "
                        )
        );

        receipt.append(
                getCurrencyFlag(currency)
        );

        receipt.append(" ");
        receipt.append(
                getCurrencyDisplayName(currency)
        );
        receipt.append("\n");

        receipt.append(
                "📦 " +
                        text(
                                "مقدار: ",
                                "Amount: ",
                                "اندازه: ",
                                "مقدار: ",
                                "मात्रा: "
                        )
        );

        receipt.append(
                formatNumber(amount)
        );

        receipt.append("\n");

        receipt.append(
                "📈 " +
                        text(
                                "نرخ هر واحد: ",
                                "Rate per unit: ",
                                "د هر واحد نرخ: ",
                                "فی یونٹ شرح: ",
                                "प्रति इकाई दर: "
                        )
        );

        receipt.append(
                formatNumber(rate)
        );

        receipt.append(
                " " +
                        text(
                                "افغانی",
                                "Afghani",
                                "افغانۍ",
                                "افغانی",
                                "अफ़गानी"
                        ) +
                        "\n"
        );

        receipt.append(
                "💰 " +
                        text(
                                "مبلغ نهایی: ",
                                "Final amount: ",
                                "وروستۍ اندازه: ",
                                "حتمی رقم: ",
                                "अंतिम राशि: "
                        )
        );

        receipt.append(
                formatNumber(total)
        );

        receipt.append(
                " " +
                        text(
                                "افغانی",
                                "Afghani",
                                "افغانۍ",
                                "افغانی",
                                "अफ़गानी"
                        ) +
                        "\n"
        );

        if (!note.isEmpty()) {

            receipt.append("\n");
            receipt.append(
                    "📝 " +
                            text(
                                    "یادداشت: ",
                                    "Note: ",
                                    "یادښت: ",
                                    "نوٹ: ",
                                    "नोट: "
                            )
            );
            receipt.append(note);
            receipt.append("\n");
        }

        receipt.append("\n");
        receipt.append(
                "💵 " +
                        text(
                                "وضعیت حساب: ",
                                "Account status: ",
                                "د حساب حالت: ",
                                "اکاؤنٹ کی حالت: ",
                                "खाते की स्थिति: "
                        ) +
                        getDisplayedAccountStatus("نقدی") +
                        "\n"
        );

        receipt.append(
                "━━━━━━━━━━━━━━━━━━━━\n"
        );

        receipt.append(
                "        " +
                        text(
                                "تشکر از شما 🌹",
                                "Thank you 🌹",
                                "له تاسو مننه 🌹",
                                "آپ کا شکریہ 🌹",
                                "धन्यवाद 🌹"
                        ) +
                        "\n"
        );

        receipt.append(
                "━━━━━━━━━━━━━━━━━━━━"
        );

        return receipt.toString();
    }

    // =========================================================
    // نمایش رسید
    // =========================================================

    private void showTransactionReceipt(
            String receipt
    ) {

        TextView receiptView =
                makeText(receipt, 16);

        receiptView.setTextIsSelectable(true);
        receiptView.setGravity(Gravity.RIGHT);

        receiptView.setPadding(
                dp(18),
                dp(15),
                dp(18),
                dp(15)
        );

        ScrollView scrollView =
                new ScrollView(this);

        scrollView.addView(receiptView);

        AlertDialog dialog =
                new AlertDialog.Builder(this)
                        .setTitle(
                                text(
                                        "🧾 رسید معامله",
                                        "🧾 Transaction receipt",
                                        "🧾 د معاملې رسید",
                                        "🧾 معاملے کی رسید",
                                        "🧾 लेन-देन रसीद"
                                )
                        )
                        .setView(scrollView)
                        .setNegativeButton(
                                text(
                                        "بستن",
                                        "Close",
                                        "بندول",
                                        "بند کریں",
                                        "बंद करें"
                                ),
                                null
                        )
                        .setNeutralButton(
                                text(
                                        "📋 کپی",
                                        "📋 Copy",
                                        "📋 کاپي",
                                        "📋 کاپی",
                                        "📋 कॉपी"
                                ),
                                null
                        )
                        .setPositiveButton(
                                text(
                                        "📤 اشتراک‌گذاری",
                                        "📤 Share",
                                        "📤 شریکول",
                                        "📤 شیئر کریں",
                                        "📤 साझा करें"
                                ),
                                null
                        )
                        .create();

        dialog.setOnShowListener(
                d -> {

                    Button copyButton =
                            dialog.getButton(
                                    AlertDialog.BUTTON_NEUTRAL
                            );

                    Button shareButton =
                            dialog.getButton(
                                    AlertDialog.BUTTON_POSITIVE
                            );

                    copyButton.setOnClickListener(
                            v -> copyReceipt(receipt)
                    );

                    shareButton.setOnClickListener(
                            v -> shareReceipt(receipt)
                    );
                }
        );

        dialog.show();
    }

    private void copyReceipt(
            String receipt
    ) {

        ClipboardManager clipboard =
                (ClipboardManager)
                        getSystemService(
                                CLIPBOARD_SERVICE
                        );

        if (clipboard != null) {

            clipboard.setPrimaryClip(
                    ClipData.newPlainText(
                            text(
                                    "رسید معامله تجربه‌ها",
                                    "Tajrobehha transaction receipt",
                                    "د تجربو د معاملې رسید",
                                    "تجربے کی معاملے کی رسید",
                                    "तजरोबेहा लेन-देन रसीद"
                            ),
                            receipt
                    )
            );

            Toast.makeText(
                    this,
                    text(
                            "📋 رسید کپی شد",
                            "📋 Receipt copied",
                            "📋 رسید کاپي شو",
                            "📋 رسید کاپی ہوگئی",
                            "📋 रसीद कॉपी की गई"
                    ),
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void shareReceipt(
            String receipt
    ) {

        Intent shareIntent =
                new Intent(Intent.ACTION_SEND);

        shareIntent.setType("text/plain");

        shareIntent.putExtra(
                Intent.EXTRA_TITLE,
                text(
                        "🧾 رسید معامله تجربه‌ها",
                        "🧾 Tajrobehha transaction receipt",
                        "🧾 د تجربو د معاملې رسید",
                        "🧾 تجربے کی معاملے کی رسید",
                        "🧾 तजरोबेहा लेन-देन रसीद"
                )
        );

        shareIntent.putExtra(
                Intent.EXTRA_SUBJECT,
                text(
                        "رسید معامله تجربه‌ها",
                        "Tajrobehha transaction receipt",
                        "د تجربو د معاملې رسید",
                        "تجربے کی معاملے کی رسید",
                        "तजरोबेहा लेन-देन रसीद"
                )
        );

        shareIntent.putExtra(
                Intent.EXTRA_TEXT,
                receipt
        );

        if (shareIntent.resolveActivity(
                getPackageManager()
        ) != null) {

            startActivity(
                    Intent.createChooser(
                            shareIntent,
                            text(
                                    "📤 ارسال رسید با...",
                                    "📤 Send receipt with...",
                                    "📤 رسید په دې سره ولېږئ...",
                                    "📤 رسید اس کے ذریعے بھیجیں...",
                                    "📤 रसीद इसके साथ भेजें..."
                            )
                    )
            );

        } else {

            Toast.makeText(
                    this,
                    text(
                            "برنامه‌ای برای اشتراک‌گذاری پیدا نشد",
                            "No app found for sharing",
                            "د شریکولو لپاره کوم اپ ونه موندل شو",
                            "شیئر کرنے کے لیے کوئی ایپ نہیں ملی",
                            "साझा करने के लिए कोई ऐप नहीं मिला"
                    ),
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    // =========================================================
    // تاریخچه
    // =========================================================

    private void showHistory() {

        JSONArray transactions =
                exchangeData.getTransactionsArray();

        if (
                transactions == null ||
                transactions.length() == 0
        ) {

            new AlertDialog.Builder(this)
                    .setTitle(
                            text(
                                    "📜 تاریخچه معاملات",
                                    "📜 Transaction history",
                                    "📜 د معاملو تاریخچه",
                                    "📜 معاملات کی تاریخ",
                                    "📜 लेन-देन इतिहास"
                            )
                    )
                    .setMessage(
                            text(
                                    "هنوز معامله‌ای ثبت نشده است.",
                                    "No transactions have been recorded yet.",
                                    "تر اوسه هېڅ معامله نه ده ثبت شوې.",
                                    "ابھی تک کوئی معاملہ درج نہیں ہوا۔",
                                    "अभी तक कोई लेन-देन दर्ज नहीं हुआ है।"
                            )
                    )
                    .setPositiveButton(
                            text(
                                    "باشه",
                                    "OK",
                                    "سمه ده",
                                    "ٹھیک ہے",
                                    "ठीक है"
                            ),
                            null
                    )
                    .show();

            return;
        }

        LinearLayout list =
                new LinearLayout(this);

        list.setOrientation(
                LinearLayout.VERTICAL
        );

        list.setPadding(
                dp(10),
                dp(5),
                dp(10),
                dp(10)
        );

        for (
                int i = transactions.length() - 1;
                i >= 0;
                i--
        ) {

            JSONObject transaction =
                    transactions.optJSONObject(i);

            if (transaction == null) {
                continue;
            }

            String customer =
                    transaction.optString(
                            "customerName",
                            "بدون نام"
                    );

            String currency =
                    transaction.optString(
                            "currency",
                            ""
                    );

            String type =
                    transaction.optString(
                            "type",
                            ""
                    );

            double amount =
                    transaction.optDouble(
                            "amount",
                            0
                    );

            double rate =
                    transaction.optDouble(
                            "rate",
                            0
                    );

            double total =
                    transaction.optDouble(
                            "total",
                            0
                    );

            String phone =
                    transaction.optString(
                            "phone",
                            ""
                    );

            String accountStatus =
                    transaction.optString(
                            "accountStatus",
                            "نقدی"
                    );

            String note =
                    transaction.optString(
                            "note",
                            ""
                    );

            long date =
                    transaction.optLong(
                            "date",
                            0
                    );

            String itemText =
                    "👤 " +
                            text(
                                    "مشتری: ",
                                    "Customer: ",
                                    "پېرودونکی: ",
                                    "صارف: ",
                                    "ग्राहक: "
                            ) +
                            customer +

                            "\n📱 " +
                            text(
                                    "تلفن: ",
                                    "Phone: ",
                                    "ټیلیفون: ",
                                    "فون: ",
                                    "फ़ोन: "
                            ) +
                            phone +

                            "\n💱 " +
                            text(
                                    "نوع: ",
                                    "Type: ",
                                    "ډول: ",
                                    "قسم: ",
                                    "प्रकार: "
                            ) +
                            getDisplayedTransactionType(type) +

                            "\n💵 " +
                            text(
                                    "ارز: ",
                                    "Currency: ",
                                    "اسعار: ",
                                    "کرنسی: ",
                                    "मुद्रा: "
                            ) +
                            getCurrencyFlag(currency) +
                            " " +
                            getCurrencyDisplayName(currency) +

                            "\n📦 " +
                            text(
                                    "مقدار: ",
                                    "Amount: ",
                                    "اندازه: ",
                                    "مقدار: ",
                                    "मात्रा: "
                            ) +
                            formatNumber(amount) +

                            "\n📈 " +
                            text(
                                    "نرخ: ",
                                    "Rate: ",
                                    "نرخ: ",
                                    "شرح: ",
                                    "दर: "
                            ) +
                            formatNumber(rate) +

                            "\n💰 " +
                            text(
                                    "مجموع: ",
                                    "Total: ",
                                    "ټول: ",
                                    "کل: ",
                                    "कुल: "
                            ) +
                            formatNumber(total) +
                            " " +
                            text(
                                    "افغانی",
                                    "Afghani",
                                    "افغانۍ",
                                    "افغانی",
                                    "अफ़गानी"
                            ) +

                            "\n📋 " +
                            text(
                                    "حساب: ",
                                    "Account: ",
                                    "حساب: ",
                                    "اکاؤنٹ: ",
                                    "खाता: "
                            ) +
                            getDisplayedAccountStatus(accountStatus) +

                            "\n📝 " +
                            text(
                                    "یادداشت: ",
                                    "Note: ",
                                    "یادښت: ",
                                    "نوٹ: ",
                                    "नोट: "
                            ) +
                            note +

                            "\n📅 " +
                            text(
                                    "تاریخ هجری: ",
                                    "Hijri date: ",
                                    "هجري نېټه: ",
                                    "ہجری تاریخ: ",
                                    "हिजरी तारीख: "
                            ) +
                            formatDate(date);

            TextView item =
                    makeText(
                            itemText,
                            15
                    );

            list.addView(item);

            View line =
                    new View(this);

            line.setLayoutParams(
                    new LinearLayout.LayoutParams(
                            -1,
                            dp(1)
                    )
            );

            list.addView(line);
        }

        ScrollView scroll =
                new ScrollView(this);

        scroll.addView(list);

        new AlertDialog.Builder(this)
                .setTitle(
                        text(
                                "📜 تاریخچه معاملات",
                                "📜 Transaction history",
                                "📜 د معاملو تاریخچه",
                                "📜 معاملات کی تاریخ",
                                "📜 लेन-देन इतिहास"
                        )
                )
                .setView(scroll)
                .setPositiveButton(
                        text(
                                "بستن",
                                "Close",
                                "بندول",
                                "بند کریں",
                                "बंद करें"
                        ),
                        null
                )
                .show();
    }

    // =========================================================
    // مشتریان + جستجو
    // =========================================================

    private void showCustomers() {

        List<String> names =
                exchangeData.getCustomerNames();

        if (
                names == null ||
                names.isEmpty()
        ) {

            new AlertDialog.Builder(this)
                    .setTitle(
                            text(
                                    "👤 مشتریان",
                                    "👤 Customers",
                                    "👤 پېرودونکي",
                                    "👤 صارفین",
                                    "👤 ग्राहक"
                            )
                    )
                    .setMessage(
                            text(
                                    "هنوز مشتری ثبت نشده است.",
                                    "No customers have been registered yet.",
                                    "تر اوسه هېڅ پېرودونکی نه دی ثبت شوی.",
                                    "ابھی تک کوئی صارف درج نہیں ہوا۔",
                                    "अभी तक कोई ग्राहक दर्ज नहीं हुआ है।"
                            )
                    )
                    .setPositiveButton(
                            text(
                                    "باشه",
                                    "OK",
                                    "سمه ده",
                                    "ٹھیک ہے",
                                    "ठीक है"
                            ),
                            null
                    )
                    .show();

            return;
        }

        LinearLayout layout =
                new LinearLayout(this);

        layout.setOrientation(
                LinearLayout.VERTICAL
        );

        layout.setPadding(
                dp(10),
                dp(5),
                dp(10),
                dp(5)
        );

        SearchView searchView =
                new SearchView(this);

        searchView.setIconifiedByDefault(false);

        searchView.setQueryHint(
                text(
                        "🔎 جستجوی نام مشتری",
                        "🔎 Search customer name",
                        "🔎 د پېرودونکي نوم ولټوئ",
                        "🔎 صارف کا نام تلاش کریں",
                        "🔎 ग्राहक का नाम खोजें"
                )
        );

        layout.addView(searchView);

        TextView resultText =
                makeText("", 16);

        resultText.setPadding(
                dp(8),
                dp(15),
                dp(8),
                dp(15)
        );

        ScrollView resultScroll =
                new ScrollView(this);

        resultScroll.addView(resultText);

        LinearLayout.LayoutParams resultParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(400)
                );

        resultScroll.setLayoutParams(
                resultParams
        );

        layout.addView(resultScroll);

        resultText.setText(
                buildCustomerSearchResult(
                        names,
                        ""
                )
        );

        searchView.setOnQueryTextListener(
                new SearchView.OnQueryTextListener() {

                    @Override
                    public boolean onQueryTextSubmit(
                            String query
                    ) {

                        resultText.setText(
                                buildCustomerSearchResult(
                                        names,
                                        query
                                )
                        );

                        return true;
                    }

                    @Override
                    public boolean onQueryTextChange(
                            String newText
                    ) {

                        resultText.setText(
                                buildCustomerSearchResult(
                                        names,
                                        newText
                                )
                        );

                        return true;
                    }
                }
        );

        new AlertDialog.Builder(this)
                .setTitle(
                        text(
                                "👤 مشتریان",
                                "👤 Customers",
                                "👤 پېرودونکي",
                                "👤 صارفین",
                                "👤 ग्राहक"
                        )
                )
                .setView(layout)
                .setPositiveButton(
                        text(
                                "بستن",
                                "Close",
                                "بندول",
                                "بند کریں",
                                "बंद करें"
                        ),
                        null
                )
                .show();
    }

    // =========================================================
    // ساخت نتایج جستجوی مشتری
    // =========================================================

    private String buildCustomerSearchResult(
            List<String> names,
            String query
    ) {

        String search =
                normalizePersian(query);

        StringBuilder result =
                new StringBuilder();

        int count = 0;

        for (String name : names) {

            if (
                    name == null ||
                    name.trim().isEmpty()
            ) {
                continue;
            }

            String normalizedName =
                    normalizePersian(name);

            if (
                    !search.isEmpty() &&
                    !normalizedName.contains(search)
            ) {
                continue;
            }

            double debt =
                    exchangeData.getCustomerDebt(name);

            double credit =
                    exchangeData.getCustomerCredit(name);

            double balance =
                    exchangeData.getCustomerBalance(name);

            result.append("━━━━━━━━━━━━━━━━\n");

            result.append("👤 ")
                    .append(name)
                    .append("\n");

            result.append(
                    "🔴 " +
                            text(
                                    "بدهکاری: ",
                                    "Debt: ",
                                    "پور: ",
                                    "واجب الادا: ",
                                    "ऋण: "
                            )
            )
                    .append(formatNumber(debt))
                    .append(" ")
                    .append(
                            text(
                                    "افغانی\n",
                                    "Afghani\n",
                                    "افغانۍ\n",
                                    "افغانی\n",
                                    "अफ़गानी\n"
                            )
                    );

            result.append(
                    "🟢 " +
                            text(
                                    "طلبکاری: ",
                                    "Credit: ",
                                    "طلب: ",
                                    "قرض: ",
                                    "लेनदार: "
                            )
            )
                    .append(formatNumber(credit))
                    .append(" ")
                    .append(
                            text(
                                    "افغانی\n",
                                    "Afghani\n",
                                    "افغانۍ\n",
                                    "افغانی\n",
                                    "अफ़गानी\n"
                            )
                    );

            result.append(
                    "💰 " +
                            text(
                                    "مانده حساب: ",
                                    "Account balance: ",
                                    "د حساب پاتې: ",
                                    "اکاؤنٹ بیلنس: ",
                                    "खाते का शेष: "
                            )
            )
                    .append(formatNumber(balance))
                    .append(" ")
                    .append(
                            text(
                                    "افغانی\n",
                                    "Afghani\n",
                                    "افغانۍ\n",
                                    "افغانی\n",
                                    "अफ़गानी\n"
                            )
                    );

            count++;
        }

        if (count == 0) {

            return text(
                    "🔎 مشتری با این نام پیدا نشد.",
                    "🔎 No customer found with this name.",
                    "🔎 په دې نوم کوم پېرودونکی ونه موندل شو.",
                    "🔎 اس نام سے کوئی صارف نہیں ملا۔",
                    "🔎 इस नाम का कोई ग्राहक नहीं मिला।"
            );
        }

        return text(
                "👥 تعداد نتیجه: ",
                "👥 Results: ",
                "👥 د پایلو شمېر: ",
                "👥 نتائج کی تعداد: ",
                "👥 परिणाम: "
        ) +
                count +
                "\n\n" +
                result.toString();
    }

    // =========================================================
    // یکسان‌سازی حروف فارسی برای جستجو
    // =========================================================

    private String normalizePersian(
            String value
    ) {

        if (value == null) {
            return "";
        }

        return value
                .trim()
                .replace('ي', 'ی')
                .replace('ى', 'ی')
                .replace('ك', 'ک')
                .toLowerCase(Locale.ROOT);
    }

    // =========================================================
    // گزارش
    // =========================================================

    private void showReport() {

        double buy =
                exchangeData.getTotalBuy();

        double sell =
                exchangeData.getTotalSell();

        int count =
                exchangeData.getTransactionCount();

        double difference =
                sell - buy;

        String report =
                "📊 " +
                        text(
                                "گزارش صرافی",
                                "Exchange report",
                                "د صرافۍ راپور",
                                "ایکسچینج رپورٹ",
                                "एक्सचेंज रिपोर्ट"
                        ) +

                        "\n\n" +
                        text(
                                "تعداد معاملات: ",
                                "Transactions: ",
                                "معاملې: ",
                                "معاملات: ",
                                "लेन-देन: "
                        ) +
                        count +

                        "\n\n" +
                        text(
                                "مجموع خرید: ",
                                "Total purchases: ",
                                "ټول پېرود: ",
                                "کل خرید: ",
                                "कुल खरीद: "
                        ) +
                        formatNumber(buy) +
                        " " +
                        text(
                                "افغانی",
                                "Afghani",
                                "افغانۍ",
                                "افغانی",
                                "अफ़गानी"
                        ) +

                        "\n\n" +
                        text(
                                "مجموع فروش: ",
                                "Total sales: ",
                                "ټول پلور: ",
                                "کل فروخت: ",
                                "कुल बिक्री: "
                        ) +
                        formatNumber(sell) +
                        " " +
                        text(
                                "افغانی",
                                "Afghani",
                                "افغانۍ",
                                "افغانی",
                                "अफ़गानी"
                        ) +

                        "\n\n" +
                        text(
                                "اختلاف فروش و خرید: ",
                                "Sales minus purchases: ",
                                "د پلور او پېرود توپیر: ",
                                "فروخت اور خرید کا فرق: ",
                                "बिक्री और खरीद का अंतर: "
                        ) +
                        formatNumber(difference) +
                        " " +
                        text(
                                "افغانی",
                                "Afghani",
                                "افغانۍ",
                                "افغانی",
                                "अफ़गानी"
                        );

        new AlertDialog.Builder(this)
                .setTitle(
                        text(
                                "📊 گزارش",
                                "📊 Report",
                                "📊 راپور",
                                "📊 رپورٹ",
                                "📊 रिपोर्ट"
                        )
                )
                .setMessage(report)
                .setPositiveButton(
                        text(
                                "بستن",
                                "Close",
                                "بندول",
                                "بند کریں",
                                "बंद करें"
                        ),
                        null
                )
                .show();
    }

    // =========================================================
    // موجودی همه ارزها
    // =========================================================

    private void refreshMarketRates() {
        Toast.makeText(this,
                text("در حال دریافت نرخ‌های تازه...", "Refreshing market rates...",
                        "د تازه نرخونو ترلاسه کول...", "تازہ ریٹس حاصل ہو رہے ہیں...", "ताज़ा दरें प्राप्त हो रही हैं..."),
                Toast.LENGTH_SHORT).show();

        refreshMetalPrices(true);
        exchangeData.forceUpdateRates(success -> runOnUiThread(() -> {
            updateBalance();
            updateRate();
            if (success) {
                Toast.makeText(this,
                        text("نرخ همه ارزها تازه شد.", "All currency rates have been refreshed.",
                                "د ټولو اسعارو نرخونه تازه شول.", "تمام کرنسیوں کے ریٹس تازہ ہو گئے۔", "सभी मुद्राओं की दरें ताज़ा हो गईं।"),
                        Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this,
                        text("دریافت نرخ‌ها کامل نشد؛ نرخ قبلی به‌عنوان نرخ تازه نشان داده نمی‌شود.",
                                "Rates could not be fully refreshed; old rates are not marked as current.",
                                "د نرخونو تازه کول بشپړ نه شول؛ زاړه نرخونه د تازه په توګه نه ښودل کېږي.",
                                "ریٹس مکمل تازہ نہیں ہو سکے؛ پرانے ریٹس کو موجودہ نہیں دکھایا جائے گا۔",
                                "दरें पूरी तरह ताज़ा नहीं हुईं; पुरानी दरों को वर्तमान नहीं दिखाया जाएगा।"),
                        Toast.LENGTH_LONG).show();
            }
        }));
    }

    private void showBalances() {

        StringBuilder result =
                new StringBuilder();

        boolean ratesFresh = exchangeData.areRatesFresh();
        if (!ratesFresh) {
            result.append(text(
                    "نرخ‌های بازار هنوز تازه نشده‌اند؛ صفحه را از بالا به پایین بکشید تا نرخ‌ها دریافت شوند.",
                    "Market rates are not fresh yet. Pull down from the top to refresh them.",
                    "د بازار نرخونه لا تازه شوي نه دي؛ د تازه کولو لپاره پاڼه ښکته کش کړئ.",
                    "مارکیٹ ریٹس تازہ نہیں ہیں؛ تازہ کرنے کے لیے صفحہ نیچے کھینچیں۔",
                    "बाज़ार दरें अभी ताज़ा नहीं हैं; ताज़ा करने के लिए पेज नीचे खींचें।"
            ));
            result.append("\n\n");
        }

        for (String currency : currencies) {

            double balance =
                    exchangeData.getBalance(currency);

            double rate =
                    ExchangeData.AFN.equals(currency)
                            ? 1.0
                            : exchangeData.getRate(currency);

            result.append(
                    getCurrencyFlag(currency)
            );

            result.append(" ");
            result.append(
                    getCurrencyDisplayName(currency)
            );

            result.append(
                    "\n" +
                            text(
                                    "موجودی: ",
                                    "Balance: ",
                                    "موجودي: ",
                                    "بیلنس: ",
                                    "शेष: "
                            )
            );

            result.append(
                    formatNumber(balance)
            );

            result.append(
                    "\n" +
                            text(
                                    "نرخ: ",
                                    "Rate: ",
                                    "نرخ: ",
                                    "شرح: ",
                                    "दर: "
                            )
            );

            result.append(
                    exchangeData.hasFreshOnlineRate(currency)
                            ? formatNumber(rate)
                            : text("در دسترس نیست", "Unavailable", "نه شته", "دستیاب نہیں", "उपलब्ध नहीं")
            );

            result.append("\n\n");
        }

        new AlertDialog.Builder(this)
                .setTitle(
                        text(
                                "💰 موجودی همه ارزها",
                                "💰 All currency balances",
                                "💰 د ټولو اسعارو موجودي",
                                "💰 تمام کرنسیوں کا بیلنس",
                                "💰 सभी मुद्राओं का शेष"
                        )
                )
                .setMessage(result.toString())
                .setPositiveButton(
                        text(
                                "بستن",
                                "Close",
                                "بندول",
                                "بند کریں",
                                "बंद करें"
                        ),
                        null
                )
                .show();
    }

    // =========================================================
    // تبدیل ارز
    // =========================================================

    private void showConverter() {

        LinearLayout layout =
                new LinearLayout(this);

        layout.setOrientation(
                LinearLayout.VERTICAL
        );

        layout.setPadding(
                dp(15),
                dp(5),
                dp(15),
                dp(5)
        );

        Spinner fromSpinner =
                new Spinner(this);

        Spinner toSpinner =
                new Spinner(this);

        ArrayAdapter<String> adapterFrom =
                createCurrencyAdapter(currencies);

        adapterFrom.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        ArrayAdapter<String> adapterTo =
                createCurrencyAdapter(currencies);

        adapterTo.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        fromSpinner.setAdapter(adapterFrom);
        toSpinner.setAdapter(adapterTo);

        EditText amount =
                makeInput(
                        text(
                                "مقدار برای تبدیل",
                                "Amount to convert",
                                "د بدلولو اندازه",
                                "تبدیل کرنے کی مقدار",
                                "परिवर्तित करने की मात्रा"
                        )
                );

        amount.setInputType(
                InputType.TYPE_CLASS_NUMBER |
                        InputType.TYPE_NUMBER_FLAG_DECIMAL
        );

        TextView result =
                makeText(
                        text(
                                "نتیجه: 0",
                                "Result: 0",
                                "پایله: ۰",
                                "نتیجہ: 0",
                                "परिणाम: 0"
                        ),
                        17
                );

        Button convert =
                makeButton(
                        text(
                                "🔄 تبدیل",
                                "🔄 Convert",
                                "🔄 بدلول",
                                "🔄 تبدیل کریں",
                                "🔄 बदलें"
                        )
                );

        layout.addView(
                makeText(
                        text(
                                "از ارز",
                                "From currency",
                                "له اسعارو",
                                "کس کرنسی سے",
                                "किस मुद्रा से"
                        ),
                        15
                )
        );

        layout.addView(fromSpinner);

        layout.addView(
                makeText(
                        text(
                                "به ارز",
                                "To currency",
                                "ته اسعارو",
                                "کس کرنسی میں",
                                "किस मुद्रा में"
                        ),
                        15
                )
        );

        layout.addView(toSpinner);

        layout.addView(amount);
        layout.addView(convert);
        layout.addView(result);

        convert.setOnClickListener(
                v -> {

                    try {

                        double value =
                                Double.parseDouble(
                                        amount.getText()
                                                .toString()
                                                .trim()
                                );

                        if (value <= 0) {
                            throw new Exception();
                        }

                        String from =
                                fromSpinner
                                        .getSelectedItem()
                                        .toString();

                        String to =
                                toSpinner
                                        .getSelectedItem()
                                        .toString();

                        double fromRate =
                                getRateToAFN(from);

                        double toRate =
                                getRateToAFN(to);

                        if (
                                fromRate <= 0 ||
                                toRate <= 0
                        ) {
                            throw new Exception();
                        }

                        double afn =
                                value * fromRate;

                        double converted =
                                afn / toRate;

                        result.setText(
                                text(
                                        "نتیجه: ",
                                        "Result: ",
                                        "پایله: ",
                                        "نتیجہ: ",
                                        "परिणाम: "
                                ) +
                                        formatNumber(converted) +
                                        " " +
                                        getCurrencyFlag(to) +
                                        " " +
                                        getCurrencyDisplayName(to)
                        );

                    } catch (Exception e) {

                        Toast.makeText(
                                this,
                                text(
                                        "مقدار را درست وارد کنید",
                                        "Enter a valid amount",
                                        "سمه اندازه ولیکئ",
                                        "درست مقدار درج کریں",
                                        "सही मात्रा दर्ज करें"
                                ),
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );

        new AlertDialog.Builder(this)
                .setTitle(
                        text(
                                "🔄 تبدیل ارز",
                                "🔄 Currency converter",
                                "🔄 د اسعارو بدلول",
                                "🔄 کرنسی تبدیل کریں",
                                "🔄 मुद्रा परिवर्तक"
                        )
                )
                .setView(layout)
                .setPositiveButton(
                        text(
                                "بستن",
                                "Close",
                                "بندول",
                                "بند کریں",
                                "बंद करें"
                        ),
                        null
                )
                .show();
    }

    private double getRateToAFN(
            String currency
    ) {

        if (ExchangeData.AFN.equals(currency)) {
            return 1;
        }

        return exchangeData.getRate(currency);
    }

    // =========================================================
    // تنظیمات
    // =========================================================

    private void showSettings() {

        String[] options = {
                text(
                        "🗑 پاک کردن تاریخچه معاملات",
                        "🗑 Clear transaction history",
                        "🗑 د معاملو تاریخچه پاکول",
                        "🗑 معاملات کی تاریخ صاف کریں",
                        "🗑 लेन-देन इतिहास साफ करें"
                ),
                text(
                        "⚠️ پاک کردن تمام اطلاعات صرافی",
                        "⚠️ Clear all exchange data",
                        "⚠️ د صرافۍ ټول معلومات پاکول",
                        "⚠️ تمام ایکسچینج ڈیٹا صاف کریں",
                        "⚠️ सभी एक्सचेंज डेटा साफ करें"
                )
        };

        new AlertDialog.Builder(this)
                .setTitle(
                        text(
                                "⚙️ تنظیمات صرافی",
                                "⚙️ Exchange settings",
                                "⚙️ د صرافۍ تنظیمات",
                                "⚙️ ایکسچینج ترتیبات",
                                "⚙️ एक्सचेंज सेटिंग्स"
                        )
                )
                .setItems(
                        options,
                        (dialog, which) -> {

                            if (which == 0) {
                                confirmClearTransactions();
                            } else {
                                confirmClearAllData();
                            }
                        }
                )
                .setNegativeButton(
                        text(
                                "بستن",
                                "Close",
                                "بندول",
                                "بند کریں",
                                "बंद करें"
                        ),
                        null
                )
                .show();
    }

    private void confirmClearTransactions() {

        new AlertDialog.Builder(this)
                .setTitle(
                        text(
                                "⚠️ هشدار",
                                "⚠️ Warning",
                                "⚠️ خبرداری",
                                "⚠️ انتباہ",
                                "⚠️ चेतावनी"
                        )
                )
                .setMessage(
                        text(
                                "آیا مطمئن هستید که تاریخچه معاملات حذف شود؟",
                                "Are you sure you want to delete the transaction history?",
                                "ایا ډاډه یاست چې د معاملو تاریخچه پاکه شي؟",
                                "کیا آپ واقعی معاملات کی تاریخ حذف کرنا چاہتے ہیں؟",
                                "क्या आप वाकई लेन-देन इतिहास हटाना चाहते हैं؟"
                        )
                )
                .setNegativeButton(
                        text(
                                "لغو",
                                "Cancel",
                                "لغوه",
                                "منسوخ",
                                "रद्द करें"
                        ),
                        null
                )
                .setPositiveButton(
                        text(
                                "ادامه",
                                "Continue",
                                "دوام",
                                "جاری رکھیں",
                                "जारी रखें"
                        ),
                        (dialog, which) -> {

                            new AlertDialog.Builder(this)
                                    .setTitle(
                                            text(
                                                    "تأیید نهایی",
                                                    "Final confirmation",
                                                    "وروستی تایید",
                                                    "حتمی تصدیق",
                                                    "अंतिम पुष्टि"
                                            )
                                    )
                                    .setMessage(
                                            text(
                                                    "این عملیات تاریخچه معاملات را حذف می‌کند.",
                                                    "This will delete the transaction history.",
                                                    "دا کار به د معاملو تاریخچه پاکه کړي.",
                                                    "یہ کارروائی معاملات کی تاریخ حذف کر دے گی۔",
                                                    "यह कार्रवाई लेन-देन इतिहास हटा देगी।"
                                            )
                                    )
                                    .setNegativeButton(
                                            text(
                                                    "لغو",
                                                    "Cancel",
                                                    "لغوه",
                                                    "منسوخ",
                                                    "रद्द करें"
                                            ),
                                            null
                                    )
                                    .setPositiveButton(
                                            text(
                                                    "حذف",
                                                    "Delete",
                                                    "حذف",
                                                    "حذف کریں",
                                                    "हटाएं"
                                            ),
                                            (d, w) -> {

                                                exchangeData
                                                        .clearTransactions();

                                                Toast.makeText(
                                                        this,
                                                        text(
                                                                "تاریخچه معاملات حذف شد",
                                                                "Transaction history deleted",
                                                                "د معاملو تاریخچه پاکه شوه",
                                                                "معاملات کی تاریخ حذف ہوگئی",
                                                                "लेन-देन इतिहास हटा दिया गया"
                                                        ),
                                                        Toast.LENGTH_LONG
                                                ).show();
                                            }
                                    )
                                    .show();
                        }
                )
                .show();
    }

    private void confirmClearAllData() {

        new AlertDialog.Builder(this)
                .setTitle(
                        text(
                                "⚠️ هشدار بسیار مهم",
                                "⚠️ Very important warning",
                                "⚠️ ډېره مهمه خبرداری",
                                "⚠️ بہت اہم انتباہ",
                                "⚠️ बहुत महत्वपूर्ण चेतावनी"
                        )
                )
                .setMessage(
                        text(
                                "تمام موجودی‌ها، معاملات، مشتریان و نرخ‌ها حذف می‌شوند.",
                                "All balances, transactions, customers and rates will be deleted.",
                                "ټولې موجودۍ، معاملې، پېرودونکي او نرخونه به پاک شي.",
                                "تمام بیلنس، معاملات، صارفین اور شرحیں حذف ہو جائیں گی۔",
                                "सभी शेष, लेन-देन, ग्राहक और दरें हटा दी जाएंगी।"
                        )
                )
                .setNegativeButton(
                        text(
                                "لغو",
                                "Cancel",
                                "لغوه",
                                "منسوخ",
                                "रद्द करें"
                        ),
                        null
                )
                .setPositiveButton(
                        text(
                                "ادامه",
                                "Continue",
                                "دوام",
                                "جاری رکھیں",
                                "जारी रखें"
                        ),
                        (dialog, which) -> {

                            new AlertDialog.Builder(this)
                                    .setTitle(
                                            text(
                                                    "تأیید نهایی",
                                                    "Final confirmation",
                                                    "وروستی تایید",
                                                    "حتمی تصدیق",
                                                    "अंतिम पुष्टि"
                                            )
                                    )
                                    .setMessage(
                                            text(
                                                    "آیا واقعاً می‌خواهید تمام اطلاعات صرافی پاک شود؟",
                                                    "Do you really want to delete all exchange data?",
                                                    "ایا رښتیا غواړئ د صرافۍ ټول معلومات پاک کړئ؟",
                                                    "کیا آپ واقعی تمام ایکسچینج ڈیٹا حذف کرنا چاہتے ہیں؟",
                                                    "क्या आप वाकई सभी एक्सचेंज डेटा हटाना चाहते हैं؟"
                                            )
                                    )
                                    .setNegativeButton(
                                            text(
                                                    "لغو",
                                                    "Cancel",
                                                    "لغوه",
                                                    "منسوخ",
                                                    "रद्द करें"
                                            ),
                                            null
                                    )
                                    .setPositiveButton(
                                            text(
                                                    "حذف همه",
                                                    "Delete all",
                                                    "ټول حذف کړئ",
                                                    "سب حذف کریں",
                                                    "सभी हटाएं"
                                            ),
                                            (d, w) -> {

                                                exchangeData
                                                        .clearAllData();

                                                updateBalance();
                                                updateRate();

                                                Toast.makeText(
                                                        this,
                                                        text(
                                                                "تمام اطلاعات پاک شد",
                                                                "All data deleted",
                                                                "ټول معلومات پاک شول",
                                                                "تمام معلومات حذف ہوگئے",
                                                                "सभी डेटा हटा दिया गया"
                                                        ),
                                                        Toast.LENGTH_LONG
                                                ).show();
                                            }
                                    )
                                    .show();
                        }
                )
                .show();
    }

    // =========================================================
    // فرمت عدد
    // =========================================================

    private String formatNumber(
            double value
    ) {

        if (value == Math.floor(value)) {

            return String.format(
                    Locale.US,
                    "%.0f",
                    value
            );
        }

        return String.format(
                Locale.US,
                "%.4f",
                value
        );
    }

    // =========================================================
    // تبدیل میلادی به هجری شمسی
    // =========================================================

    private String formatDate(
            long timestamp
    ) {

        if (timestamp <= 0) {
            return "";
        }

        Calendar cal =
                Calendar.getInstance();

        cal.setTime(
                new Date(timestamp)
        );

        int gy =
                cal.get(Calendar.YEAR);

        int gm =
                cal.get(Calendar.MONTH) + 1;

        int gd =
                cal.get(Calendar.DAY_OF_MONTH);

        int[] jalali =
                gregorianToJalali(
                        gy,
                        gm,
                        gd
                );

        String hour =
                String.format(
                        Locale.US,
                        "%02d",
                        cal.get(Calendar.HOUR_OF_DAY)
                );

        String minute =
                String.format(
                        Locale.US,
                        "%02d",
                        cal.get(Calendar.MINUTE)
                );

        return String.format(
                Locale.US,
                "%04d/%02d/%02d - %s:%s",
                jalali[0],
                jalali[1],
                jalali[2],
                hour,
                minute
        );
    }

    // =========================================================
    // تبدیل دقیق تاریخ میلادی به جلالی
    // =========================================================

    private int[] gregorianToJalali(
            int gy,
            int gm,
            int gd
    ) {

        int[] gDaysInMonth = {
                31, 28, 31, 30, 31, 30,
                31, 31, 30, 31, 30, 31
        };

        int[] jDaysInMonth = {
                31, 31, 31, 31, 31, 31,
                30, 30, 30, 30, 30, 29
        };

        int gy2 = gy - 1600;
        int gm2 = gm - 1;
        int gd2 = gd - 1;

        int gDayNo =
                365 * gy2
                        + (gy2 + 3) / 4
                        - (gy2 + 99) / 100
                        + (gy2 + 399) / 400;

        for (int i = 0; i < gm2; ++i) {
            gDayNo += gDaysInMonth[i];
        }

        if (
                gm2 > 1 &&
                (
                        gy % 4 == 0 &&
                        gy % 100 != 0
                )
                ||
                gy % 400 == 0
        ) {
            gDayNo++;
        }

        gDayNo += gd2;

        int jDayNo =
                gDayNo - 79;

        int jNp =
                jDayNo / 12053;

        jDayNo %= 12053;

        int jy =
                979 + 33 * jNp
                        + 4 * (jDayNo / 1461);

        jDayNo %= 1461;

        if (jDayNo >= 366) {

            jy +=
                    (jDayNo - 1) / 365;

            jDayNo =
                    (jDayNo - 1) % 365;
        }

        int jm;

        for (
                jm = 0;
                jm < 11 &&
                        jDayNo >= jDaysInMonth[jm];
                ++jm
        ) {
            jDayNo -=
                    jDaysInMonth[jm];
        }

        int jd =
                jDayNo + 1;

        return new int[]{
                jy,
                jm + 1,
                jd
        };
    }

    // =========================================================
    // برگشت / تغییر زبان
    // =========================================================

    @Override
    protected void onResume() {

        super.onResume();

        String currentLanguage =
                LanguageManager.getLanguage(this);

        if (
                appliedLanguage != null &&
                !currentLanguage.equals(appliedLanguage)
        ) {

            recreate();
            return;
        }

        int currentThemeColor = ThemeManager.getThemeColor(this);
        boolean currentNightMode = ThemeManager.isNightMode(this);
        if (appliedThemeColor != currentThemeColor ||
                appliedNightMode != currentNightMode) {
            recreate();
            return;
        }

        if (exchangeData != null) {

            exchangeData.forceUpdateRates();
            updateBalance();
            updateRate();
            refreshMetalPrices(false);
            rateRefreshHandler.postDelayed(() -> updateRate(), 15000L);
            rateRefreshHandler.removeCallbacks(rateRefreshRunnable);
            rateRefreshHandler.postDelayed(rateRefreshRunnable, 60L * 60L * 1000L);
        }
    }

    @Override
    protected void onPause() {
        rateRefreshHandler.removeCallbacks(rateRefreshRunnable);
        super.onPause();
    }
                               }
