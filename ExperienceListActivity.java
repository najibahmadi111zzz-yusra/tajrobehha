package com.tajro.app;
import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.content.Context;
import android.content.Intent;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.net.Uri;
import android.util.Base64;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import android.content.ContentValues;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.HorizontalScrollView;
import android.widget.TextView;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.widget.Toast;
import android.widget.EditText;
import android.widget.VideoView;
import android.widget.ProgressBar;
import android.widget.MediaController;
import android.widget.SeekBar;
import android.text.TextWatcher;
import android.text.Editable;
import android.os.Handler;
import android.os.Looper;
import android.media.MediaMetadataRetriever;
import android.app.Dialog;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.ListenerRegistration;
import java.net.URL;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
public class ExperienceListActivity extends Activity {
    private static final String SUPABASE_URL =
            "https://gorbhuqmkjlkrklhasdh.supabase.co";
    private static final String SUPABASE_PUBLISHABLE_KEY =
            "sb_publishable_a02sM3MABB4afGU90ZBdFA_OTYG6gUs";
    private static final String PROFILE_BUCKET = "profile_photos_public";
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private LinearLayout layout;
    private RecyclerView feedRecyclerView;
    private ExperienceFeedAdapter feedAdapter;
    private View feedHeaderView;
    private final List<DocumentSnapshot> experienceFeedDocuments = new ArrayList<>();
    private TextView pullRefreshIndicator;
    private LinearLayout storiesLayout;
    private LinearLayout friendsLayout;
    private TextView friendsCountView;
    private boolean refreshBatchActive = false;
    private int refreshTasksRemaining = 0;
    private boolean isPullRefreshing = false;
    private float pullStartY = 0f;
    private boolean pullGestureStarted = false;
    private int appliedThemeColor;
    private boolean appliedNightMode;
    // فید به‌صورت صفحه‌ای دریافت می‌شود تا با زیادشدن پست‌ها حافظه و اینترنت بی‌جهت مصرف نشود.
    private static final int EXPERIENCE_PAGE_SIZE = 20;
    private DocumentSnapshot lastExperienceDocument = null;
    private boolean hasMoreExperiences = false;
    private boolean hasLoadedFirstExperiencePage = false;
    private boolean isLoadingMoreExperiences = false;
    private int experienceFeedGeneration = 0;
    private Button loadMoreExperiencesButton;
    // فقط یک ویدیوی فید در هر لحظه پخش می‌شود.
    private VideoView activeExperienceVideo;
    private TextView activeExperienceVideoControl;
    private final Set<String> autoStartedExperienceVideos = new HashSet<>();
    private boolean firstFeedVideoAutoStarted = false;
    private VideoView pendingAutoStartExperienceVideo;
    private TextView pendingAutoStartExperienceVideoControl;
    private String pendingAutoStartExperienceVideoKey;
    // اشتراک‌گذاری درخواست پروفایل بین کارت‌های یک کاربر؛ جلوگیری از خواندن تکراری Firestore
    private final Map<String, UserProfileData> userProfileCache = new HashMap<>();
    private final Map<String, List<ProfileViewTarget>> pendingProfileTargets = new HashMap<>();
    private final Set<String> userProfileRequests = new HashSet<>();
    private final Map<String, List<ProfileViewTarget>> activeProfileTargets = new HashMap<>();
    private boolean profileSyncReceiverRegistered = false;
    private final BroadcastReceiver profileSyncReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String changedUserId = intent == null ? null : intent.getStringExtra("userId");
            if (changedUserId == null || changedUserId.trim().isEmpty() || db == null) return;
            refreshUserProfileTargets(changedUserId);
        }
    };
    // تعداد محدود کارگرها برای دانلود عکس‌ها؛ جلوگیری از ساخت ده‌ها Thread هم‌زمان
    private static final ExecutorService IMAGE_EXECUTOR = Executors.newFixedThreadPool(3);
    // جلوگیری از شروع چند دانلود آفلاین برای یک ویدیو
    private final Set<String> videosBeingCached = Collections.synchronizedSet(new HashSet<>());
    private static final long MAX_OFFLINE_VIDEO_CACHE_BYTES = 150L * 1024L * 1024L;
    private static class UserProfileData {
        final String name;
        final String photoUrl;
        UserProfileData(String name, String photoUrl) {
            this.name = name;
            this.photoUrl = photoUrl;
        }
    }
    private static class ProfileViewTarget {
        final TextView nameView;
        final ImageView imageView;
        final String userId;
        ProfileViewTarget(String userId, TextView nameView, ImageView imageView) {
            this.userId = userId;
            this.nameView = nameView;
            this.imageView = imageView;
        }
    }
    // فرم انتشار تجربه در همین صفحه
    private boolean isPublishing = false;
    private Dialog activeOperationDialog;
    private static final int REQUEST_PICK_EXPERIENCE_IMAGE = 7314;
    private static final int REQUEST_PICK_EXPERIENCE_VIDEO = 7316;
    private static final String EXPERIENCE_UPLOAD_FUNCTION =
            SUPABASE_URL + "/functions/v1/upload-experience-image";
    private static final String VIDEO_UPLOAD_FUNCTION =
            SUPABASE_URL + "/functions/v1/upload-experience-video";
    private static final String VIDEO_SIGNED_URL_FUNCTION =
            SUPABASE_URL + "/functions/v1/experience-video-url";
    private static final int REQUEST_PICK_STORY_MEDIA = 7315;
    private static final long MAX_STORY_VIDEO_BYTES = 20L * 1024L * 1024L;
    private static final int MAX_STORY_VIDEO_SECONDS = 60;
    private Uri selectedStoryMediaUri;
    private String selectedStoryMediaType = "";
    private Uri selectedImageUri;
    private Uri selectedVideoUri;
    private ImageView imagePreview;
    private TextView imageStatus;
    private EditText experienceTitleField;
    private EditText experienceTextField;
    private Button publishButton;
    /*
     * جلوگیری از نمایش یک تجربه تکراری
     */
    private Set<String> displayedExperienceKeys =
            new HashSet<>();
    // ================================
    // اعمال زبان
    // ================================
    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(
                LanguageManager.applyLanguage(newBase)
        );
    }
    // ================================
    // ترجمه
    // ================================
    private String text(String fa) {
        String lang =
                LanguageManager.getLanguage(this);
        // English
        if ("en".equals(lang)) {
            if (fa.equals("ذخیره‌شده")) return "Saved";
            // Video overlay action translations
            if (fa.equals("واکنش")) return "Like";
            if (fa.equals("کامنت")) return "Comments";
            if (fa.equals("ذخیره")) return "Save";
            if (fa.equals("اشتراک‌گذاری")) return "Share";
            if (fa.equals("پروفایل")) return "Profile";
            // Bookmark feature translations
            if (fa.equals("🔖 ذخیره")) return "🔖 Save";
            if (fa.equals("🔖 ذخیره‌شده")) return "🔖 Saved";
            if (fa.equals("برای ذخیره تجربه وارد حساب شوید.")) return "Please log in to save this experience.";
            if (fa.equals("تجربه ذخیره شد.")) return "Experience saved.";
            if (fa.equals("از ذخیره‌شده‌ها برداشته شد.")) return "Removed from saved experiences.";
            if (fa.equals("ذخیره تجربه ناموفق بود.")) return "Could not save the experience.";
            if (fa.equals("حذف از ذخیره‌شده‌ها ناموفق بود.")) return "Could not remove the saved experience.";
            if (fa.equals("بررسی وضعیت ذخیره ناموفق بود.")) return "Could not check the saved status.";
            if (fa.equals("خطا در بارگذاری وضعیت ذخیره.")) return "Could not load the saved status.";
            if (fa.equals("تجربه")) return "Experience";
            if (fa.equals("تجربه‌ها")) return "Experiences";
            if (fa.equals("📚 تجربه‌های کاربران")) return "📚 Users' Experiences";
            if (fa.equals("هر تجربه یک درس و هر داستان چراغیست")) return "Every Experience Is a Lesson, Every Story a Light";
            if (fa.equals("داستان‌های ۲۴ ساعته")) return "24-hour Stories";
            if (fa.equals("دوستان")) return "Friends";
            if (fa.equals("داستان من")) return "My Story";
            if (fa.equals("داستان کوتاه خود را بنویسید...")) return "Write a short story...";
            if (fa.equals("داستان جدید")) return "New Story";
            if (fa.equals("انتشار")) return "Publish";
            if (fa.equals("داستان منتشر شد.")) return "Story published.";
            if (fa.equals("هنوز دوستی اضافه نشده است.")) return "No friends added yet.";
            if (fa.equals("این داستان پس از ۲۴ ساعت ناپدید می‌شود.")) return "This story disappears after 24 hours.";
            if (fa.equals("⋮ گزینه‌های تجربه")) return "⋮ Experience options";
            if (fa.equals("شریک‌سازی تجربه")) return "Share experience";
            if (fa.equals("هنوز تجربه‌ای منتشر نشده است.\n\nاولین تجربه خود را ثبت کنید! ✍️"))
                return "No experiences have been published yet.\n\nShare your first experience! ✍️";
            if (fa.equals("بدون عنوان"))
                return "No title";
            if (fa.equals("کاربر"))
                return "User";
            if (fa.equals("برای لایک کردن وارد حساب شوید"))
                return "Please log in to like";
            if (fa.equals("✏️ ویرایش"))
                return "✏️ Edit";
            if (fa.equals("🗑️ حذف"))
                return "🗑️ Delete";
            if (fa.equals("مطمئن هستید این تجربه حذف شود؟"))
                return "Are you sure you want to delete this experience?";
            if (fa.equals("لغو"))
                return "Cancel";
            if (fa.equals("حذف"))
                return "Delete";
            if (fa.equals("تجربه حذف شد 🗑️"))
                return "Experience deleted 🗑️";
            if (fa.equals("خطا در حذف تجربه"))
                return "Error deleting experience";
            if (fa.equals("خطا در دریافت تجربه‌ها"))
                return "Error loading experiences";
            if (fa.equals("بارگذاری تجربه‌های بیشتر")) return "Load more experiences";
            if (fa.equals("در حال بارگذاری…")) return "Loading…";
            if (fa.equals("برای دریافت تجربه‌های بیشتر اتصال اینترنت لازم است.")) return "An internet connection is required to load more experiences.";
            if (fa.equals("بارگذاری تجربه‌های بیشتر ناموفق بود.")) return "Could not load more experiences.";
            if (fa.equals("خطا در برداشتن لایک"))
                return "Error removing like";
            if (fa.equals("خطا در ثبت لایک"))
                return "Error adding like";
            if (fa.equals("خطا در بررسی لایک"))
                return "Error checking like";
            if (fa.equals("کامنت را ویرایش کنید")) return "Edit comment";
            if (fa.equals("ویرایش")) return "Edit";
            if (fa.equals("حذف کامنت")) return "Delete comment";
            if (fa.equals("آیا از حذف این کامنت مطمئن هستید؟")) return "Are you sure you want to delete this comment?";
            if (fa.equals("کامنت ویرایش شد.")) return "Comment updated.";
            if (fa.equals("کامنت حذف شد.")) return "Comment deleted.";
            if (fa.equals("ویرایش کامنت ناموفق بود.")) return "Could not edit comment.";
            if (fa.equals("حذف کامنت ناموفق بود.")) return "Could not delete comment.";
            if (fa.equals("تجربه‌های ذخیره‌شده")) return "Saved experiences";
            if (fa.equals("هنوز تجربه‌ای ذخیره نکرده‌اید.")) return "You haven't saved any experiences yet.";
            if (fa.equals("حذف از ذخیره‌شده‌ها")) return "Remove from saved";
            if (fa.equals("تجربه ذخیره‌شده در دسترس نیست.")) return "This saved experience is unavailable.";
            if (fa.equals("برای دیدن تجربه‌های ذخیره‌شده وارد حساب شوید.")) return "Please log in to view saved experiences.";
            if (fa.equals("مشاهده تجربه‌هایی که برای بعد ذخیره کرده‌اید")) return "View experiences you saved for later";
            if (fa.equals("خطا در بارگذاری تجربه‌های ذخیره‌شده.")) return "Could not load saved experiences.";
            // V6: complete settings, stories, and profile translations
            if (fa.equals("تنظیمات")) return "Settings";
            if (fa.equals("چت خصوصی")) return "Private chat";
            if (fa.equals("↓ برای تازه‌سازی، صفحه را پایین بکشید")) return "↓ Pull down to refresh";
            if (fa.equals("↓ رها کنید تا تازه‌سازی شود")) return "↓ Release to refresh";
            if (fa.equals("در حال تازه‌سازی داستان‌ها، دوستان و تجربه‌ها...")) return "Refreshing stories, friends, and experiences...";
            if (fa.equals("تنظیمات تجربه‌ها")) return "Experience settings";
            if (fa.equals("تازه‌سازی تجربه‌ها")) return "Refresh experiences";
            if (fa.equals("بارگذاری دوباره پست‌ها، داستان‌ها و دوستان")) return "Reload posts, stories, and friends";
            if (fa.equals("در حال تازه‌سازی...")) return "Refreshing...";
            if (fa.equals("حساب و تنظیمات حساب")) return "Account and account settings";
            if (fa.equals("مدیریت اطلاعات، ورود و تنظیمات حساب کاربری")) return "Manage your information, sign-in, and account settings";
            if (fa.equals("بستن")) return "Close";
            if (fa.equals("داستان‌ها")) return "Stories";
            if (fa.equals("پروفایل من")) return "My profile";
            if (fa.equals("دنبال‌کننده")) return "Follower";
            if (fa.equals("دنبال می‌کند")) return "Following";
            if (fa.equals("دنبال‌کنندگان")) return "Followers";
            if (fa.equals("دنبال کردن")) return "Follow";
            if (fa.equals("🤝 درخواست دوستی")) return "🤝 Friend request";
            if (fa.equals("📩 درخواست‌های دوستی")) return "📩 Friend requests";
            if (fa.equals("درباره من")) return "About me";
            if (fa.equals("شهر")) return "City";
            if (fa.equals("تخصص")) return "Profession";
            if (fa.equals("✏️ تغییر نام نمایشی")) return "✏️ Change display name";
            if (fa.equals("❤️ مشاهده واکنش‌ها")) return "❤️ View reactions";
            if (fa.equals("برای تغییر عکس پروفایل، بخش عکس حساب را باز کنید.")) return "To change your profile photo, open the account photo section.";
            if (fa.equals("پروفایل بارگذاری نشد؛ اتصال را بررسی کنید.")) return "Could not load profile; check your connection.";
            if (fa.equals("نام نمایشی")) return "Display name";
            if (fa.equals("تغییر نام نمایشی")) return "Change display name";
            if (fa.equals("نام نمی‌تواند خالی باشد")) return "Name cannot be empty";
            if (fa.equals("نام تغییر کرد")) return "Name updated";
            if (fa.equals("تغییر نام ناموفق بود")) return "Could not change name";
            if (fa.equals("هنوز واکنشی دریافت نشده است.")) return "No reactions received yet.";
            if (fa.equals("واکنش‌های دریافتی")) return "Received reactions";
            if (fa.equals("دنبال می‌کنید")) return "Following";
            if (fa.equals("هنوز کسی در این فهرست نیست.")) return "There is nobody in this list yet.";
            if (fa.equals("فهرست بارگذاری نشد.")) return "Could not load the list.";
            if (fa.equals("این کاربر عکس پروفایل ندارد.")) return "This user has no profile photo.";
            if (fa.equals("درخواست‌های دوستی")) return "Friend requests";
            if (fa.equals("درخواست دوستی جدیدی نداری.")) return "You have no new friend requests.";
            if (fa.equals("قبول")) return "Accept";
            if (fa.equals("رد")) return "Decline";
            if (fa.equals("بستن")) return "Close";
        }
        // پښتو
        if ("ps".equals(lang)) {
            if (fa.equals("ذخیره‌شده")) return "خوندي شوې";
            // Video overlay action translations
            if (fa.equals("واکنش")) return "غبرګون";
            if (fa.equals("کامنت")) return "تبصرې";
            if (fa.equals("ذخیره")) return "خوندي کول";
            if (fa.equals("اشتراک‌گذاری")) return "شریکول";
            if (fa.equals("پروفایل")) return "پروفایل";
            // Bookmark feature translations
            if (fa.equals("🔖 ذخیره")) return "🔖 خوندي کول";
            if (fa.equals("🔖 ذخیره‌شده")) return "🔖 خوندي شوې";
            if (fa.equals("برای ذخیره تجربه وارد حساب شوید.")) return "د دې تجربې د خوندي کولو لپاره خپل حساب ته ننوځئ.";
            if (fa.equals("تجربه ذخیره شد.")) return "تجربه خوندي شوه.";
            if (fa.equals("از ذخیره‌شده‌ها برداشته شد.")) return "تجربه له خوندي شوو څخه لرې شوه.";
            if (fa.equals("ذخیره تجربه ناموفق بود.")) return "د تجربې خوندي کول ناکام شول.";
            if (fa.equals("حذف از ذخیره‌شده‌ها ناموفق بود.")) return "له خوندي شوو څخه د تجربې لرې کول ناکام شول.";
            if (fa.equals("بررسی وضعیت ذخیره ناموفق بود.")) return "د خوندي کېدو حالت کتل ناکام شول.";
            if (fa.equals("خطا در بارگذاری وضعیت ذخیره.")) return "د خوندي کېدو حالت پورته کول ناکام شول.";
            if (fa.equals("تجربه")) return "تجربه";
            if (fa.equals("تجربه‌ها")) return "تجربې";
            if (fa.equals("📚 تجربه‌های کاربران")) return "📚 د کاروونکو تجربې";
            if (fa.equals("هر تجربه یک درس و هر داستان چراغیست")) return "هره تجربه یو درس دی او هره کیسه یوه رڼا ده";
            if (fa.equals("داستان‌های ۲۴ ساعته")) return "۲۴ ساعته کیسې";
            if (fa.equals("دوستان")) return "ملګري";
            if (fa.equals("داستان من")) return "زما کیسه";
            if (fa.equals("داستان کوتاه خود را بنویسید...")) return "خپله لنډه کیسه ولیکئ...";
            if (fa.equals("داستان جدید")) return "نوې کیسه";
            if (fa.equals("انتشار")) return "خپرول";
            if (fa.equals("داستان منتشر شد.")) return "کیسه خپره شوه.";
            if (fa.equals("هنوز دوستی اضافه نشده است.")) return "تر اوسه ملګری نه دی زیات شوی.";
            if (fa.equals("این داستان پس از ۲۴ ساعت ناپدید می‌شود.")) return "دا کیسه له ۲۴ ساعتونو وروسته ورکېږي.";
            if (fa.equals("⋮ گزینه‌های تجربه")) return "⋮ د تجربې اختیارونه";
            if (fa.equals("شریک‌سازی تجربه")) return "تجربه شریکول";
            if (fa.equals("هنوز تجربه‌ای منتشر نشده است.\n\nاولین تجربه خود را ثبت کنید! ✍️"))
                return "تر اوسه هېڅ تجربه نه ده خپره شوې.\n\nخپله لومړۍ تجربه ثبت کړئ! ✍️";
            if (fa.equals("بدون عنوان"))
                return "بې سرلیک";
            if (fa.equals("کاربر"))
                return "کارن";
            if (fa.equals("برای لایک کردن وارد حساب شوید"))
                return "د خوښولو لپاره خپل حساب ته ننوځئ";
            if (fa.equals("✏️ ویرایش"))
                return "✏️ سمون";
            if (fa.equals("🗑️ حذف"))
                return "🗑️ ړنګول";
            if (fa.equals("مطمئن هستید این تجربه حذف شود؟"))
                return "ایا ډاډه یاست چې دا تجربه ړنګه شي؟";
            if (fa.equals("لغو"))
                return "لغوه";
            if (fa.equals("حذف"))
                return "ړنګول";
            if (fa.equals("تجربه حذف شد 🗑️"))
                return "تجربه ړنګه شوه 🗑️";
            if (fa.equals("خطا در حذف تجربه"))
                return "د تجربې په ړنګولو کې تېروتنه";
            if (fa.equals("خطا در دریافت تجربه‌ها"))
                return "د تجربو په ترلاسه کولو کې تېروتنه";
            if (fa.equals("بارگذاری تجربه‌های بیشتر")) return "نورې تجربې پورته کړئ";
            if (fa.equals("در حال بارگذاری…")) return "پورته کېږي…";
            if (fa.equals("برای دریافت تجربه‌های بیشتر اتصال اینترنت لازم است.")) return "د نورو تجربو لپاره انټرنېټ ته اړتیا ده.";
            if (fa.equals("بارگذاری تجربه‌های بیشتر ناموفق بود.")) return "د نورو تجربو پورته کول ناکام شول.";
            if (fa.equals("خطا در برداشتن لایک"))
                return "د خوښونې په لرې کولو کې تېروتنه";
            if (fa.equals("خطا در ثبت لایک"))
                return "د خوښونې په ثبتولو کې تېروتنه";
            if (fa.equals("خطا در بررسی لایک"))
                return "د خوښونې په کتلو کې تېروتنه";
            if (fa.equals("کامنت را ویرایش کنید")) return "تبصره سمول کړئ";
            if (fa.equals("ویرایش")) return "سمون";
            if (fa.equals("حذف کامنت")) return "تبصره ړنګول";
            if (fa.equals("آیا از حذف این کامنت مطمئن هستید؟")) return "ایا ډاډه یاست چې دا تبصره ړنګه کړئ؟";
            if (fa.equals("کامنت ویرایش شد.")) return "تبصره سمه شوه.";
            if (fa.equals("کامنت حذف شد.")) return "تبصره ړنګه شوه.";
            if (fa.equals("ویرایش کامنت ناموفق بود.")) return "د تبصرې سمون ناکام شو.";
            if (fa.equals("حذف کامنت ناموفق بود.")) return "د تبصرې ړنګول ناکام شول.";
            if (fa.equals("تجربه‌های ذخیره‌شده")) return "خوندي شوې تجربې";
            if (fa.equals("هنوز تجربه‌ای ذخیره نکرده‌اید.")) return "تاسو تر اوسه کومه تجربه نه ده خوندي کړې.";
            if (fa.equals("حذف از ذخیره‌شده‌ها")) return "له خوندي شوو څخه لرې کول";
            if (fa.equals("تجربه ذخیره‌شده در دسترس نیست.")) return "دا خوندي شوې تجربه شتون نه لري.";
            if (fa.equals("برای دیدن تجربه‌های ذخیره‌شده وارد حساب شوید.")) return "د خوندي شوو تجربو د لیدلو لپاره خپل حساب ته ننوځئ.";
            if (fa.equals("مشاهده تجربه‌هایی که برای بعد ذخیره کرده‌اید")) return "هغه تجربې وګورئ چې وروسته مو لپاره خوندي کړې دي";
            if (fa.equals("خطا در بارگذاری تجربه‌های ذخیره‌شده.")) return "د خوندي شوو تجربو په پورته کولو کې تېروتنه.";
            // V6: complete settings, stories, and profile translations
            if (fa.equals("تنظیمات")) return "امستنې";
            if (fa.equals("چت خصوصی")) return "ځانګړې خبرې";
            if (fa.equals("↓ برای تازه‌سازی، صفحه را پایین بکشید")) return "↓ د تازه کولو لپاره پاڼه ښکته راکاږئ";
            if (fa.equals("↓ رها کنید تا تازه‌سازی شود")) return "↓ د تازه کولو لپاره یې خوشې کړئ";
            if (fa.equals("در حال تازه‌سازی داستان‌ها، دوستان و تجربه‌ها...")) return "کیسې، ملګري او تجربې تازه کېږي...";
            if (fa.equals("تنظیمات تجربه‌ها")) return "د تجربو امستنې";
            if (fa.equals("تازه‌سازی تجربه‌ها")) return "تجربې تازه کول";
            if (fa.equals("بارگذاری دوباره پست‌ها، داستان‌ها و دوستان")) return "پوسټونه، کیسې او ملګري بیا پورته کول";
            if (fa.equals("در حال تازه‌سازی...")) return "تازه کېږي...";
            if (fa.equals("حساب و تنظیمات حساب")) return "حساب او د حساب امستنې";
            if (fa.equals("مدیریت اطلاعات، ورود و تنظیمات حساب کاربری")) return "خپل معلومات، ننوتل او د حساب امستنې اداره کړئ";
            if (fa.equals("بستن")) return "بندول";
            if (fa.equals("داستان‌ها")) return "کیسې";
            if (fa.equals("پروفایل من")) return "زما پېژندنه";
            if (fa.equals("دنبال‌کننده")) return "تعقیبوونکی";
            if (fa.equals("دنبال می‌کند")) return "تعقیبوي";
            if (fa.equals("دنبال‌کنندگان")) return "تعقیبوونکي";
            if (fa.equals("دنبال کردن")) return "تعقیبول";
            if (fa.equals("🤝 درخواست دوستی")) return "🤝 د ملګرتیا غوښتنه";
            if (fa.equals("📩 درخواست‌های دوستی")) return "📩 د ملګرتیا غوښتنې";
            if (fa.equals("درباره من")) return "زما په اړه";
            if (fa.equals("شهر")) return "ښار";
            if (fa.equals("تخصص")) return "مسلک";
            if (fa.equals("✏️ تغییر نام نمایشی")) return "✏️ د ښودل کېدونکي نوم بدلول";
            if (fa.equals("❤️ مشاهده واکنش‌ها")) return "❤️ غبرګونونه کتل";
            if (fa.equals("برای تغییر عکس پروفایل، بخش عکس حساب را باز کنید.")) return "د پېژندنې انځور بدلولو لپاره د حساب د انځور برخه پرانیزئ.";
            if (fa.equals("پروفایل بارگذاری نشد؛ اتصال را بررسی کنید.")) return "پېژندنه پورته نه شوه؛ خپل انټرنېټ وګورئ.";
            if (fa.equals("نام نمایشی")) return "ښودل کېدونکی نوم";
            if (fa.equals("تغییر نام نمایشی")) return "د ښودل کېدونکي نوم بدلول";
            if (fa.equals("نام نمی‌تواند خالی باشد")) return "نوم تش نه شي پاتې کېدای";
            if (fa.equals("نام تغییر کرد")) return "نوم بدل شو";
            if (fa.equals("تغییر نام ناموفق بود")) return "د نوم بدلول ناکام شول";
            if (fa.equals("هنوز واکنشی دریافت نشده است.")) return "تر اوسه کوم غبرګون نه دی ترلاسه شوی.";
            if (fa.equals("واکنش‌های دریافتی")) return "ترلاسه شوي غبرګونونه";
            if (fa.equals("دنبال می‌کنید")) return "تعقیبوئ";
            if (fa.equals("هنوز کسی در این فهرست نیست.")) return "تر اوسه په دې لړلیک کې څوک نشته.";
            if (fa.equals("فهرست بارگذاری نشد.")) return "لړلیک پورته نه شو.";
            if (fa.equals("این کاربر عکس پروفایل ندارد.")) return "دا کارن د پېژندنې انځور نه لري.";
            if (fa.equals("درخواست‌های دوستی")) return "د ملګرتیا غوښتنې";
            if (fa.equals("درخواست دوستی جدیدی نداری.")) return "تاسو د ملګرتیا نوې غوښتنه نه لرئ.";
            if (fa.equals("قبول")) return "منل";
            if (fa.equals("رد")) return "ردول";
        }
        // اردو
        if ("ur".equals(lang)) {
            if (fa.equals("ذخیره‌شده")) return "محفوظ شدہ";
            // Video overlay action translations
            if (fa.equals("واکنش")) return "ردِعمل";
            if (fa.equals("کامنت")) return "تبصرے";
            if (fa.equals("ذخیره")) return "محفوظ کریں";
            if (fa.equals("اشتراک‌گذاری")) return "شیئر کریں";
            if (fa.equals("پروفایل")) return "پروفائل";
            // Bookmark feature translations
            if (fa.equals("🔖 ذخیره")) return "🔖 محفوظ کریں";
            if (fa.equals("🔖 ذخیره‌شده")) return "🔖 محفوظ شدہ";
            if (fa.equals("برای ذخیره تجربه وارد حساب شوید.")) return "اس تجربے کو محفوظ کرنے کے لیے اپنے اکاؤنٹ میں لاگ اِن کریں۔";
            if (fa.equals("تجربه ذخیره شد.")) return "تجربہ محفوظ ہو گیا۔";
            if (fa.equals("از ذخیره‌شده‌ها برداشته شد.")) return "تجربہ محفوظ شدہ فہرست سے ہٹا دیا گیا۔";
            if (fa.equals("ذخیره تجربه ناموفق بود.")) return "تجربہ محفوظ نہیں ہو سکا۔";
            if (fa.equals("حذف از ذخیره‌شده‌ها ناموفق بود.")) return "محفوظ شدہ فہرست سے تجربہ نہیں ہٹایا جا سکا۔";
            if (fa.equals("بررسی وضعیت ذخیره ناموفق بود.")) return "محفوظ ہونے کی حالت معلوم نہیں ہو سکی۔";
            if (fa.equals("خطا در بارگذاری وضعیت ذخیره.")) return "محفوظ شدہ حالت لوڈ نہیں ہو سکی۔";
            if (fa.equals("تجربه")) return "تجربہ";
            if (fa.equals("تجربه‌ها")) return "تجربات";
            if (fa.equals("📚 تجربه‌های کاربران")) return "📚 صارفین کے تجربات";
            if (fa.equals("هر تجربه یک درس و هر داستان چراغیست")) return "ہر تجربہ ایک سبق ہے اور ہر کہانی ایک چراغ ہے";
            if (fa.equals("داستان‌های ۲۴ ساعته")) return "۲۴ گھنٹے کی کہانیاں";
            if (fa.equals("دوستان")) return "دوست";
            if (fa.equals("داستان من")) return "میری کہانی";
            if (fa.equals("داستان کوتاه خود را بنویسید...")) return "اپنی مختصر کہانی لکھیں...";
            if (fa.equals("داستان جدید")) return "نئی کہانی";
            if (fa.equals("انتشار")) return "شائع کریں";
            if (fa.equals("داستان منتشر شد.")) return "کہانی شائع ہو گئی۔";
            if (fa.equals("هنوز دوستی اضافه نشده است.")) return "ابھی کوئی دوست شامل نہیں۔";
            if (fa.equals("این داستان پس از ۲۴ ساعت ناپدید می‌شود.")) return "یہ کہانی ۲۴ گھنٹے بعد غائب ہو جائے گی۔";
            if (fa.equals("⋮ گزینه‌های تجربه")) return "⋮ تجربے کے اختیارات";
            if (fa.equals("شریک‌سازی تجربه")) return "تجربہ شیئر کریں";
            if (fa.equals("هنوز تجربه‌ای منتشر نشده است.\n\nاولین تجربه خود را ثبت کنید! ✍️"))
                return "ابھی تک کوئی تجربہ شائع نہیں ہوا۔\n\nاپنا پہلا تجربہ شیئر کریں! ✍️";
            if (fa.equals("بدون عنوان"))
                return "بغیر عنوان";
            if (fa.equals("کاربر"))
                return "صارف";
            if (fa.equals("برای لایک کردن وارد حساب شوید"))
                return "لائک کرنے کے لیے اپنے اکاؤنٹ میں لاگ اِن کریں";
            if (fa.equals("✏️ ویرایش"))
                return "✏️ ترمیم";
            if (fa.equals("🗑️ حذف"))
                return "🗑️ حذف";
            if (fa.equals("مطمئن هستید این تجربه حذف شود؟"))
                return "کیا آپ واقعی یہ تجربہ حذف کرنا چاہتے ہیں؟";
            if (fa.equals("لغو"))
                return "منسوخ";
            if (fa.equals("حذف"))
                return "حذف";
            if (fa.equals("تجربه حذف شد 🗑️"))
                return "تجربہ حذف ہوگیا 🗑️";
            if (fa.equals("خطا در حذف تجربه"))
                return "تجربہ حذف کرنے میں خرابی";
            if (fa.equals("خطا در دریافت تجربه‌ها"))
                return "تجربات حاصل کرنے میں خرابی";
            if (fa.equals("بارگذاری تجربه‌های بیشتر")) return "مزید تجربات لوڈ کریں";
            if (fa.equals("در حال بارگذاری…")) return "لوڈ ہو رہا ہے…";
            if (fa.equals("برای دریافت تجربه‌های بیشتر اتصال اینترنت لازم است.")) return "مزید تجربات کے لیے انٹرنیٹ کنکشن ضروری ہے۔";
            if (fa.equals("بارگذاری تجربه‌های بیشتر ناموفق بود.")) return "مزید تجربات لوڈ نہیں ہو سکے۔";
            if (fa.equals("خطا در برداشتن لایک"))
                return "لائک ہٹانے میں خرابی";
            if (fa.equals("خطا در ثبت لایک"))
                return "لائک کرنے میں خرابی";
            if (fa.equals("خطا در بررسی لایک"))
                return "لائک چیک کرنے میں خرابی";
            if (fa.equals("کامنت را ویرایش کنید")) return "تبصرہ ترمیم کریں";
            if (fa.equals("ویرایش")) return "ترمیم";
            if (fa.equals("حذف کامنت")) return "تبصرہ حذف کریں";
            if (fa.equals("آیا از حذف این کامنت مطمئن هستید؟")) return "کیا آپ واقعی یہ تبصرہ حذف کرنا چاہتے ہیں؟";
            if (fa.equals("کامنت ویرایش شد.")) return "تبصرہ ترمیم ہوگیا۔";
            if (fa.equals("کامنت حذف شد.")) return "تبصرہ حذف ہوگیا۔";
            if (fa.equals("ویرایش کامنت ناموفق بود.")) return "تبصرہ ترمیم نہیں ہو سکا۔";
            if (fa.equals("حذف کامنت ناموفق بود.")) return "تبصرہ حذف نہیں ہو سکا۔";
            if (fa.equals("تجربه‌های ذخیره‌شده")) return "محفوظ شدہ تجربات";
            if (fa.equals("هنوز تجربه‌ای ذخیره نکرده‌اید.")) return "آپ نے ابھی کوئی تجربہ محفوظ نہیں کیا۔";
            if (fa.equals("حذف از ذخیره‌شده‌ها")) return "محفوظ فہرست سے ہٹائیں";
            if (fa.equals("تجربه ذخیره‌شده در دسترس نیست.")) return "یہ محفوظ تجربہ دستیاب نہیں۔";
            if (fa.equals("برای دیدن تجربه‌های ذخیره‌شده وارد حساب شوید.")) return "محفوظ تجربات دیکھنے کے لیے لاگ اِن کریں۔";
            if (fa.equals("مشاهده تجربه‌هایی که برای بعد ذخیره کرده‌اید")) return "بعد کے لیے محفوظ کیے گئے تجربات دیکھیں";
            if (fa.equals("خطا در بارگذاری تجربه‌های ذخیره‌شده.")) return "محفوظ تجربات لوڈ نہیں ہو سکے۔";
            // V6: complete settings, stories, and profile translations
            if (fa.equals("تنظیمات")) return "ترتیبات";
            if (fa.equals("چت خصوصی")) return "نجی چیٹ";
            if (fa.equals("↓ برای تازه‌سازی، صفحه را پایین بکشید")) return "↓ تازہ کرنے کے لیے صفحہ نیچے کھینچیں";
            if (fa.equals("↓ رها کنید تا تازه‌سازی شود")) return "↓ تازہ کرنے کے لیے چھوڑ دیں";
            if (fa.equals("در حال تازه‌سازی داستان‌ها، دوستان و تجربه‌ها...")) return "کہانیاں، دوست اور تجربات تازہ کیے جا رہے ہیں...";
            if (fa.equals("تنظیمات تجربه‌ها")) return "تجربات کی ترتیبات";
            if (fa.equals("تازه‌سازی تجربه‌ها")) return "تجربات تازہ کریں";
            if (fa.equals("بارگذاری دوباره پست‌ها، داستان‌ها و دوستان")) return "پوسٹس، کہانیاں اور دوست دوبارہ لوڈ کریں";
            if (fa.equals("در حال تازه‌سازی...")) return "تازہ کیا جا رہا ہے...";
            if (fa.equals("حساب و تنظیمات حساب")) return "اکاؤنٹ اور اکاؤنٹ کی ترتیبات";
            if (fa.equals("مدیریت اطلاعات، ورود و تنظیمات حساب کاربری")) return "اپنی معلومات، لاگ اِن اور اکاؤنٹ کی ترتیبات سنبھالیں";
            if (fa.equals("بستن")) return "بند کریں";
            if (fa.equals("داستان‌ها")) return "کہانیاں";
            if (fa.equals("پروفایل من")) return "میری پروفائل";
            if (fa.equals("دنبال‌کننده")) return "فالوور";
            if (fa.equals("دنبال می‌کند")) return "فالو کر رہے ہیں";
            if (fa.equals("دنبال‌کنندگان")) return "فالوورز";
            if (fa.equals("دنبال کردن")) return "فالو کریں";
            if (fa.equals("🤝 درخواست دوستی")) return "🤝 دوستی کی درخواست";
            if (fa.equals("📩 درخواست‌های دوستی")) return "📩 دوستی کی درخواستیں";
            if (fa.equals("درباره من")) return "میرے بارے میں";
            if (fa.equals("شهر")) return "شہر";
            if (fa.equals("تخصص")) return "پیشہ";
            if (fa.equals("✏️ تغییر نام نمایشی")) return "✏️ نمایشی نام تبدیل کریں";
            if (fa.equals("❤️ مشاهده واکنش‌ها")) return "❤️ ردِعمل دیکھیں";
            if (fa.equals("برای تغییر عکس پروفایل، بخش عکس حساب را باز کنید.")) return "پروفائل تصویر بدلنے کے لیے اکاؤنٹ کے تصویر والے حصے میں جائیں۔";
            if (fa.equals("پروفایل بارگذاری نشد؛ اتصال را بررسی کنید.")) return "پروفائل لوڈ نہیں ہو سکی؛ انٹرنیٹ کنکشن دیکھیں۔";
            if (fa.equals("نام نمایشی")) return "نمایشی نام";
            if (fa.equals("تغییر نام نمایشی")) return "نمایشی نام تبدیل کریں";
            if (fa.equals("نام نمی‌تواند خالی باشد")) return "نام خالی نہیں ہو سکتا";
            if (fa.equals("نام تغییر کرد")) return "نام تبدیل ہو گیا";
            if (fa.equals("تغییر نام ناموفق بود")) return "نام تبدیل نہیں ہو سکا";
            if (fa.equals("هنوز واکنشی دریافت نشده است.")) return "ابھی تک کوئی ردِعمل موصول نہیں ہوا۔";
            if (fa.equals("واکنش‌های دریافتی")) return "موصولہ ردِعمل";
            if (fa.equals("دنبال می‌کنید")) return "فالو کر رہے ہیں";
            if (fa.equals("هنوز کسی در این فهرست نیست.")) return "اس فہرست میں ابھی کوئی نہیں۔";
            if (fa.equals("فهرست بارگذاری نشد.")) return "فہرست لوڈ نہیں ہو سکی۔";
            if (fa.equals("این کاربر عکس پروفایل ندارد.")) return "اس صارف کی پروفائل تصویر نہیں ہے۔";
            if (fa.equals("درخواست‌های دوستی")) return "دوستی کی درخواستیں";
            if (fa.equals("درخواست دوستی جدیدی نداری.")) return "آپ کے پاس دوستی کی کوئی نئی درخواست نہیں۔";
            if (fa.equals("قبول")) return "قبول کریں";
            if (fa.equals("رد")) return "مسترد کریں";
        }
        // हिन्दी
        if ("hi".equals(lang)) {
            if (fa.equals("ذخیره‌شده")) return "सहेजा गया";
            // Video overlay action translations
            if (fa.equals("واکنش")) return "प्रतिक्रिया";
            if (fa.equals("کامنت")) return "टिप्पणियाँ";
            if (fa.equals("ذخیره")) return "सहेजें";
            if (fa.equals("اشتراک‌گذاری")) return "साझा करें";
            if (fa.equals("پروفایل")) return "प्रोफ़ाइल";
            // Bookmark feature translations
            if (fa.equals("🔖 ذخیره")) return "🔖 सहेजें";
            if (fa.equals("🔖 ذخیره‌شده")) return "🔖 सहेजा गया";
            if (fa.equals("برای ذخیره تجربه وارد حساب شوید.")) return "इस अनुभव को सहेजने के लिए अपने खाते में लॉग इन करें।";
            if (fa.equals("تجربه ذخیره شد.")) return "अनुभव सहेज लिया गया।";
            if (fa.equals("از ذخیره‌شده‌ها برداشته شد.")) return "अनुभव सहेजी गई सूची से हटा दिया गया।";
            if (fa.equals("ذخیره تجربه ناموفق بود.")) return "अनुभव सहेजा नहीं जा सका।";
            if (fa.equals("حذف از ذخیره‌شده‌ها ناموفق بود.")) return "सहेजी गई सूची से अनुभव हटाया नहीं जा सका।";
            if (fa.equals("بررسی وضعیت ذخیره ناموفق بود.")) return "सहेजने की स्थिति जाँची नहीं जा सकी।";
            if (fa.equals("خطا در بارگذاری وضعیت ذخیره.")) return "सहेजने की स्थिति लोड नहीं हो सकी।";
            if (fa.equals("تجربه")) return "अनुभव";
            if (fa.equals("تجربه‌ها")) return "अनुभव";
            if (fa.equals("📚 تجربه‌های کاربران")) return "📚 उपयोगकर्ताओं के अनुभव";
            if (fa.equals("هر تجربه یک درس و هر داستان چراغیست")) return "हर अनुभव एक सबक है और हर कहानी एक रोशनी है";
            if (fa.equals("داستان‌های ۲۴ ساعته")) return "२४ घंटे की कहानियाँ";
            if (fa.equals("دوستان")) return "मित्र";
            if (fa.equals("داستان من")) return "मेरी कहानी";
            if (fa.equals("داستان کوتاه خود را بنویسید...")) return "अपनी छोटी कहानी लिखें...";
            if (fa.equals("داستان جدید")) return "नई कहानी";
            if (fa.equals("انتشار")) return "प्रकाशित करें";
            if (fa.equals("داستان منتشر شد.")) return "कहानी प्रकाशित हुई।";
            if (fa.equals("هنوز دوستی اضافه نشده است.")) return "अभी कोई मित्र नहीं जोड़ा गया है।";
            if (fa.equals("این داستان پس از ۲۴ ساعت ناپدید می‌شود.")) return "यह कहानी २४ घंटे बाद गायब हो जाएगी।";
            if (fa.equals("⋮ گزینه‌های تجربه")) return "⋮ अनुभव विकल्प";
            if (fa.equals("شریک‌سازی تجربه")) return "अनुभव साझा करें";
            if (fa.equals("هنوز تجربه‌ای منتشر نشده است.\n\nاولین تجربه خود را ثبت کنید! ✍️"))
                return "अभी तक कोई अनुभव प्रकाशित नहीं हुआ है।\n\nअपना पहला अनुभव साझा करें! ✍️";
            if (fa.equals("بدون عنوان"))
                return "बिना शीर्षक";
            if (fa.equals("کاربر"))
                return "उपयोगकर्ता";
            if (fa.equals("برای لایک کردن وارد حساب شوید"))
                return "लाइक करने के लिए अपने खाते में लॉग इन करें";
            if (fa.equals("✏️ ویرایش"))
                return "✏️ संपादित करें";
            if (fa.equals("🗑️ حذف"))
                return "🗑️ हटाएँ";
            if (fa.equals("مطمئن هستید این تجربه حذف شود؟"))
                return "क्या आप वाकई इस अनुभव को हटाना चाहते हैं?";
            if (fa.equals("لغو"))
                return "रद्द करें";
            if (fa.equals("حذف"))
                return "हटाएँ";
            if (fa.equals("تجربه حذف شد 🗑️"))
                return "अनुभव हटा दिया गया 🗑️";
            if (fa.equals("خطا در حذف تجربه"))
                return "अनुभव हटाने में त्रुटि";
            if (fa.equals("خطا در دریافت تجربه‌ها"))
                return "अनुभव प्राप्त करने में त्रुटि";
            if (fa.equals("بارگذاری تجربه‌های بیشتر")) return "और अनुभव लोड करें";
            if (fa.equals("در حال بارگذاری…")) return "लोड हो रहा है…";
            if (fa.equals("برای دریافت تجربه‌های بیشتر اتصال اینترنت لازم است.")) return "और अनुभव लोड करने के लिए इंटरनेट कनेक्शन आवश्यक है।";
            if (fa.equals("بارگذاری تجربه‌های بیشتر ناموفق بود.")) return "और अनुभव लोड नहीं हो सके।";
            if (fa.equals("خطا در برداشتن لایک"))
                return "लाइक हटाने में त्रुटि";
            if (fa.equals("خطا در ثبت لایک"))
                return "लाइक करने में त्रुटि";
            if (fa.equals("خطا در بررسی لایک"))
                return "लाइक जाँचने में त्रुटि";
            if (fa.equals("کامنت را ویرایش کنید")) return "टिप्पणी संपादित करें";
            if (fa.equals("ویرایش")) return "संपादित करें";
            if (fa.equals("حذف کامنت")) return "टिप्पणी हटाएँ";
            if (fa.equals("آیا از حذف این کامنت مطمئن هستید؟")) return "क्या आप वाकई यह टिप्पणी हटाना चाहते हैं?";
            if (fa.equals("کامنت ویرایش شد.")) return "टिप्पणी अपडेट हुई।";
            if (fa.equals("کامنت حذف شد.")) return "टिप्पणी हटा दी गई।";
            if (fa.equals("ویرایش کامنت ناموفق بود.")) return "टिप्पणी संपादित नहीं हो सकी।";
            if (fa.equals("حذف کامنت ناموفق بود.")) return "टिप्पणी हटाई नहीं जा सकी।";
            if (fa.equals("تجربه‌های ذخیره‌شده")) return "सहेजे गए अनुभव";
            if (fa.equals("هنوز تجربه‌ای ذخیره نکرده‌اید.")) return "आपने अभी तक कोई अनुभव सहेजा नहीं है।";
            if (fa.equals("حذف از ذخیره‌شده‌ها")) return "सहेजी गई सूची से हटाएँ";
            if (fa.equals("تجربه ذخیره‌شده در دسترس نیست.")) return "यह सहेजा गया अनुभव उपलब्ध नहीं है।";
            if (fa.equals("برای دیدن تجربه‌های ذخیره‌شده وارد حساب شوید.")) return "सहेजे गए अनुभव देखने के लिए लॉग इन करें।";
            if (fa.equals("مشاهده تجربه‌هایی که برای بعد ذخیره کرده‌اید")) return "बाद के लिए सहेजे गए अनुभव देखें";
            if (fa.equals("خطا در بارگذاری تجربه‌های ذخیره‌شده.")) return "सहेजे गए अनुभव लोड नहीं हो सके।";
            // V6: complete settings, stories, and profile translations
            if (fa.equals("تنظیمات")) return "सेटिंग्स";
            if (fa.equals("چت خصوصی")) return "निजी चैट";
            if (fa.equals("↓ برای تازه‌سازی، صفحه را پایین بکشید")) return "↓ रीफ़्रेश करने के लिए पेज नीचे खींचें";
            if (fa.equals("↓ رها کنید تا تازه‌سازی شود")) return "↓ रीफ़्रेश करने के लिए छोड़ें";
            if (fa.equals("در حال تازه‌سازی داستان‌ها، دوستان و تجربه‌ها...")) return "कहानियाँ, मित्र और अनुभव रीफ़्रेश हो रहे हैं...";
            if (fa.equals("تنظیمات تجربه‌ها")) return "अनुभव सेटिंग्स";
            if (fa.equals("تازه‌سازی تجربه‌ها")) return "अनुभव रीफ़्रेश करें";
            if (fa.equals("بارگذاری دوباره پست‌ها، داستان‌ها و دوستان")) return "पोस्ट, कहानियाँ और मित्र फिर से लोड करें";
            if (fa.equals("در حال تازه‌سازی...")) return "रीफ़्रेश हो रहा है...";
            if (fa.equals("حساب و تنظیمات حساب")) return "खाता और खाता सेटिंग्स";
            if (fa.equals("مدیریت اطلاعات، ورود و تنظیمات حساب کاربری")) return "अपनी जानकारी, लॉगिन और खाता सेटिंग्स प्रबंधित करें";
            if (fa.equals("بستن")) return "बंद करें";
            if (fa.equals("داستان‌ها")) return "कहानियाँ";
            if (fa.equals("پروفایل من")) return "मेरी प्रोफ़ाइल";
            if (fa.equals("دنبال‌کننده")) return "फ़ॉलोअर";
            if (fa.equals("دنبال می‌کند")) return "फ़ॉलो कर रहे हैं";
            if (fa.equals("دنبال‌کنندگان")) return "फ़ॉलोअर्स";
            if (fa.equals("دنبال کردن")) return "फ़ॉलो करें";
            if (fa.equals("🤝 درخواست دوستی")) return "🤝 मित्रता अनुरोध";
            if (fa.equals("📩 درخواست‌های دوستی")) return "📩 मित्रता अनुरोध";
            if (fa.equals("درباره من")) return "मेरे बारे में";
            if (fa.equals("شهر")) return "शहर";
            if (fa.equals("تخصص")) return "विशेषज्ञता";
            if (fa.equals("✏️ تغییر نام نمایشی")) return "✏️ प्रदर्शित नाम बदलें";
            if (fa.equals("❤️ مشاهده واکنش‌ها")) return "❤️ प्रतिक्रियाएँ देखें";
            if (fa.equals("برای تغییر عکس پروفایل، بخش عکس حساب را باز کنید.")) return "प्रोफ़ाइल फ़ोटो बदलने के लिए खाता फ़ोटो अनुभाग खोलें।";
            if (fa.equals("پروفایل بارگذاری نشد؛ اتصال را بررسی کنید.")) return "प्रोफ़ाइल लोड नहीं हुई; इंटरनेट कनेक्शन जाँचें।";
            if (fa.equals("نام نمایشی")) return "प्रदर्शित नाम";
            if (fa.equals("تغییر نام نمایشی")) return "प्रदर्शित नाम बदलें";
            if (fa.equals("نام نمی‌تواند خالی باشد")) return "नाम खाली नहीं हो सकता";
            if (fa.equals("نام تغییر کرد")) return "नाम बदल गया";
            if (fa.equals("تغییر نام ناموفق بود")) return "नाम बदलना विफल हुआ";
            if (fa.equals("هنوز واکنشی دریافت نشده است.")) return "अभी तक कोई प्रतिक्रिया नहीं मिली।";
            if (fa.equals("واکنش‌های دریافتی")) return "प्राप्त प्रतिक्रियाएँ";
            if (fa.equals("دنبال می‌کنید")) return "फ़ॉलो कर रहे हैं";
            if (fa.equals("هنوز کسی در این فهرست نیست.")) return "इस सूची में अभी कोई नहीं है।";
            if (fa.equals("فهرست بارگذاری نشد.")) return "सूची लोड नहीं हो सकी।";
            if (fa.equals("این کاربر عکس پروفایل ندارد.")) return "इस उपयोगकर्ता की प्रोफ़ाइल फ़ोटो नहीं है।";
            if (fa.equals("درخواست‌های دوستی")) return "मित्रता अनुरोध";
            if (fa.equals("درخواست دوستی جدیدی نداری.")) return "आपके पास कोई नया मित्रता अनुरोध नहीं है।";
            if (fa.equals("قبول")) return "स्वीकार करें";
            if (fa.equals("رد")) return "अस्वीकार करें";
        }
        // متن‌های فرم انتشار تجربه
        if ("en".equals(lang)) {
            if (fa.equals("✍️ ثبت تجربه جدید")) return "✍️ Share an Experience";
            if (fa.equals("عنوان تجربه را بنویسید")) return "Write the experience title";
            if (fa.equals("تجربه خود را با دیگران شریک کنید...")) return "Share your experience with others...";
            if (fa.equals("🚀 انتشار تجربه")) return "🚀 Publish Experience";
            if (fa.equals("🖼 انتخاب عکس")) return "🖼 Choose photo";
            if (fa.equals("عکس انتخاب نشده است")) return "No photo selected";
            if (fa.equals("عکس انتخاب شد؛ هنگام انتشار بارگذاری می‌شود")) return "Photo selected; it will upload when published";
            if (fa.equals("لطفاً ابتدا وارد اکانت خود شوید")) return "Please log in first";
            if (fa.equals("لطفاً عنوان و متن تجربه را وارد کنید")) return "Please enter a title and text";
            if (fa.equals("عنوان تجربه خیلی طولانی است")) return "The title is too long";
            if (fa.equals("متن تجربه خیلی طولانی است")) return "The text is too long";
            if (fa.equals("⏳ در حال بررسی...")) return "⏳ Checking...";
            if (fa.equals("این تجربه قبلاً منتشر شده است ❤️")) return "This experience has already been published ❤️";
            if (fa.equals("تجربه با موفقیت منتشر شد! 🎉")) return "Experience published successfully! 🎉";
            if (fa.equals("خطا در بررسی تجربه: ")) return "Error checking experience: ";
            if (fa.equals("خطا در انتشار تجربه: ")) return "Error publishing experience: ";
        }
        if ("ps".equals(lang)) {
            if (fa.equals("✍️ ثبت تجربه جدید")) return "✍️ نوې تجربه خپره کړئ";
            if (fa.equals("عنوان تجربه را بنویسید")) return "د تجربې سرلیک ولیکئ";
            if (fa.equals("تجربه خود را با دیگران شریک کنید...")) return "خپله تجربه له نورو سره شریکه کړئ...";
            if (fa.equals("🚀 انتشار تجربه")) return "🚀 تجربه خپره کړئ";
            if (fa.equals("🖼 انتخاب عکس")) return "🖼 عکس وټاکئ";
            if (fa.equals("عکس انتخاب نشده است")) return "عکس نه دی ټاکل شوی";
            if (fa.equals("عکس انتخاب شد؛ هنگام انتشار بارگذاری می‌شود")) return "عکس ټاکل شوی؛ د خپرولو پر مهال پورته کېږي";
            if (fa.equals("لطفاً ابتدا وارد اکانت خود شوید")) return "لومړی خپل حساب ته ننوځئ";
            if (fa.equals("لطفاً عنوان و متن تجربه را وارد کنید")) return "د تجربې سرلیک او متن ولیکئ";
            if (fa.equals("عنوان تجربه خیلی طولانی است")) return "د سرلیک اوږدوالی ډېر دی";
            if (fa.equals("متن تجربه خیلی طولانی است")) return "د متن اوږدوالی ډېر دی";
            if (fa.equals("⏳ در حال بررسی...")) return "⏳ د کتلو په حال کې...";
            if (fa.equals("این تجربه قبلاً منتشر شده است ❤️")) return "دا تجربه مخکې خپره شوې ده ❤️";
            if (fa.equals("تجربه با موفقیت منتشر شد! 🎉")) return "تجربه په بریالیتوب خپره شوه! 🎉";
            if (fa.equals("خطا در بررسی تجربه: ")) return "د تجربې په کتلو کې تېروتنه: ";
            if (fa.equals("خطا در انتشار تجربه: ")) return "د تجربې په خپرولو کې تېروتنه: ";
        }
        if ("ur".equals(lang)) {
            if (fa.equals("✍️ ثبت تجربه جدید")) return "✍️ نیا تجربہ شیئر کریں";
            if (fa.equals("عنوان تجربه را بنویسید")) return "تجربے کا عنوان لکھیں";
            if (fa.equals("تجربه خود را با دیگران شریک کنید...")) return "اپنا تجربہ دوسروں کے ساتھ شیئر کریں...";
            if (fa.equals("🚀 انتشار تجربه")) return "🚀 تجربہ شائع کریں";
            if (fa.equals("🖼 انتخاب عکس")) return "🖼 تصویر منتخب کریں";
            if (fa.equals("عکس انتخاب نشده است")) return "کوئی تصویر منتخب نہیں";
            if (fa.equals("لطفاً ابتدا وارد اکانت خود شوید")) return "براہِ کرم پہلے لاگ اِن کریں";
            if (fa.equals("لطفاً عنوان و متن تجربه را وارد کنید")) return "عنوان اور متن درج کریں";
            if (fa.equals("⏳ در حال بررسی...")) return "⏳ جانچ جاری ہے...";
            if (fa.equals("تجربه با موفقیت منتشر شد! 🎉")) return "تجربہ کامیابی سے شائع ہوا! 🎉";
        }
        if ("hi".equals(lang)) {
            if (fa.equals("✍️ ثبت تجربه جدید")) return "✍️ नया अनुभव साझा करें";
            if (fa.equals("عنوان تجربه را بنویسید")) return "अनुभव का शीर्षक लिखें";
            if (fa.equals("تجربه خود را با دیگران شریک کنید...")) return "अपना अनुभव साझा करें...";
            if (fa.equals("🚀 انتشار تجربه")) return "🚀 अनुभव प्रकाशित करें";
            if (fa.equals("🖼 انتخاب عکس")) return "🖼 तस्वीर चुनें";
            if (fa.equals("عکس انتخاب نشده است")) return "कोई तस्वीर नहीं चुनी गई";
            if (fa.equals("لطفاً ابتدا وارد اکانت خود شوید")) return "पहले लॉग इन करें";
            if (fa.equals("لطفاً عنوان و متن تجربه را وارد کنید")) return "शीर्षक और पाठ दर्ज करें";
            if (fa.equals("⏳ در حال بررسی...")) return "⏳ जाँच हो रही है...";
            if (fa.equals("تجربه با موفقیت منتشر شد! 🎉")) return "अनुभव सफलतापूर्वक प्रकाशित हुआ! 🎉";
        }
        // العربية
        if ("ar".equals(lang)) {
            if (fa.equals("ذخیره‌شده")) return "محفوظ";
            // Video overlay action translations
            if (fa.equals("واکنش")) return "تفاعل";
            if (fa.equals("کامنت")) return "التعليقات";
            if (fa.equals("ذخیره")) return "حفظ";
            if (fa.equals("اشتراک‌گذاری")) return "مشاركة";
            if (fa.equals("پروفایل")) return "الملف الشخصي";
            // Bookmark feature translations
            if (fa.equals("🔖 ذخیره")) return "🔖 حفظ";
            if (fa.equals("🔖 ذخیره‌شده")) return "🔖 محفوظ";
            if (fa.equals("برای ذخیره تجربه وارد حساب شوید.")) return "يرجى تسجيل الدخول لحفظ هذه التجربة.";
            if (fa.equals("تجربه ذخیره شد.")) return "تم حفظ التجربة.";
            if (fa.equals("از ذخیره‌شده‌ها برداشته شد.")) return "تمت إزالة التجربة من المحفوظات.";
            if (fa.equals("ذخیره تجربه ناموفق بود.")) return "تعذّر حفظ التجربة.";
            if (fa.equals("حذف از ذخیره‌شده‌ها ناموفق بود.")) return "تعذّرت إزالة التجربة من المحفوظات.";
            if (fa.equals("بررسی وضعیت ذخیره ناموفق بود.")) return "تعذّر التحقق من حالة الحفظ.";
            if (fa.equals("خطا در بارگذاری وضعیت ذخیره.")) return "تعذّر تحميل حالة الحفظ.";
            if (fa.equals("تجربه")) return "تجربة";
            if (fa.equals("هنوز تجربه‌ای منتشر نشده است.\n\n")) return "لم تُنشر أي تجربة بعد.\n\n";
            if (fa.equals("اولین تجربه خود را ثبت کنید! ✍️")) return "كن أول من يشارك تجربته! ✍️";
            if (fa.equals("❤️ واکنش")) return "❤️ تفاعل";
            if (fa.equals("۰")) return "٠";
            if (fa.equals("۱")) return "١";
            if (fa.equals("۲")) return "٢";
            if (fa.equals("۳")) return "٣";
            if (fa.equals("۴")) return "٤";
            if (fa.equals("۵")) return "٥";
            if (fa.equals("۶")) return "٦";
            if (fa.equals("۷")) return "٧";
            if (fa.equals("۸")) return "٨";
            if (fa.equals("۹")) return "٩";
            if (fa.equals("تجربه‌ها")) return "التجارب";
            if (fa.equals("📚 تجربه‌های کاربران")) return "📚 تجارب المستخدمين";
            if (fa.equals("هر تجربه یک درس و هر داستان چراغیست")) return "كل تجربة درس، وكل قصة نور";
            if (fa.equals("⋮ گزینه‌های تجربه")) return "⋮ خيارات التجربة";
            if (fa.equals("شریک‌سازی تجربه")) return "مشاركة التجربة";
            if (fa.equals("هنوز تجربه‌ای منتشر نشده است.\n\nاولین تجربه خود را ثبت کنید! ✍️")) return "لم تُنشر أي تجربة بعد.\\n\\nكن أول من يشارك تجربته! ✍️";
            if (fa.equals("بدون عنوان")) return "بلا عنوان";
            if (fa.equals("کاربر")) return "مستخدم";
            if (fa.equals("برای لایک کردن وارد حساب شوید")) return "يرجى تسجيل الدخول للإعجاب";
            if (fa.equals("✏️ ویرایش")) return "✏️ تعديل";
            if (fa.equals("🗑️ حذف")) return "🗑️ حذف";
            if (fa.equals("مطمئن هستید این تجربه حذف شود؟")) return "هل أنت متأكد من حذف هذه التجربة؟";
            if (fa.equals("لغو")) return "إلغاء";
            if (fa.equals("حذف")) return "حذف";
            if (fa.equals("تجربه حذف شد 🗑️")) return "تم حذف التجربة 🗑️";
            if (fa.equals("خطا در حذف تجربه")) return "حدث خطأ أثناء حذف التجربة";
            if (fa.equals("خطا در دریافت تجربه‌ها")) return "حدث خطأ أثناء تحميل التجارب";
            if (fa.equals("خطا در برداشتن لایک")) return "حدث خطأ أثناء إزالة الإعجاب";
            if (fa.equals("خطا در ثبت لایک")) return "حدث خطأ أثناء تسجيل الإعجاب";
            if (fa.equals("خطا در بررسی لایک")) return "حدث خطأ أثناء التحقق من الإعجاب";
            if (fa.equals("✍️ ثبت تجربه جدید")) return "✍️ نشر تجربة جديدة";
            if (fa.equals("عنوان تجربه را بنویسید")) return "اكتب عنوان التجربة";
            if (fa.equals("تجربه خود را با دیگران شریک کنید...")) return "شارك تجربتك مع الآخرين...";
            if (fa.equals("🚀 انتشار تجربه")) return "🚀 نشر التجربة";
            if (fa.equals("🖼 انتخاب عکس")) return "🖼 اختيار صورة";
            if (fa.equals("عکس انتخاب نشده است")) return "لم يتم اختيار صورة";
            if (fa.equals("عکس انتخاب شد؛ هنگام انتشار بارگذاری می‌شود")) return "تم اختيار الصورة؛ سيتم رفعها عند النشر";
            if (fa.equals("لطفاً ابتدا وارد اکانت خود شوید")) return "يرجى تسجيل الدخول أولاً";
            if (fa.equals("لطفاً عنوان و متن تجربه را وارد کنید")) return "يرجى إدخال عنوان التجربة ونصها";
            if (fa.equals("عنوان تجربه خیلی طولانی است")) return "عنوان التجربة طويل جداً";
            if (fa.equals("متن تجربه خیلی طولانی است")) return "نص التجربة طويل جداً";
            if (fa.equals("⏳ در حال بررسی...")) return "⏳ جارٍ التحقق...";
            if (fa.equals("این تجربه قبلاً منتشر شده است ❤️")) return "تم نشر هذه التجربة مسبقاً ❤️";
            if (fa.equals("تجربه با موفقیت منتشر شد! 🎉")) return "تم نشر التجربة بنجاح! 🎉";
            if (fa.equals("خطا در بررسی تجربه: ")) return "خطأ أثناء التحقق من التجربة: ";
            if (fa.equals("خطا در انتشار تجربه: ")) return "خطأ أثناء نشر التجربة: ";
            if (fa.equals("↓ برای تازه‌سازی، صفحه را پایین بکشید")) return "↓ اسحب الصفحة للأسفل للتحديث";
            if (fa.equals("↓ رها کنید تا تازه‌سازی شود")) return "↓ اترك للتحديث";
            if (fa.equals("در حال تازه‌سازی تجربه‌ها...")) return "جارٍ تحديث التجارب...";
            if (fa.equals("پروفایل من")) return "ملفي الشخصي";
            if (fa.equals("انتخاب عکس تجربه")) return "اختيار صورة التجربة";
            if (fa.equals("باز کردن گالری ممکن نشد")) return "تعذّر فتح المعرض";
            if (fa.equals("⏳ در حال بارگذاری عکس...")) return "⏳ جارٍ تحميل الصورة...";
            if (fa.equals("بارگذاری عکس ناموفق بود: ")) return "فشل رفع الصورة: ";
            if (fa.equals("لطفاً ابتدا وارد حساب خود شوید")) return "يرجى تسجيل الدخول أولاً";
            if (fa.equals("توکن ورود دریافت نشد")) return "لم يتم استلام رمز تسجيل الدخول";
            if (fa.equals("فایل عکس قابل خواندن نیست")) return "تعذّرت قراءة ملف الصورة";
            if (fa.equals("حجم عکس باید کمتر از ۴ مگابایت باشد")) return "يجب أن يكون حجم الصورة أقل من 4 ميغابايت";
            if (fa.equals("نشانی عکس از سرور دریافت نشد")) return "لم يتم استلام رابط الصورة من الخادم";
            if (fa.equals("خطای ناشناخته در آپلود عکس")) return "خطأ غير معروف أثناء رفع الصورة";
            if (fa.equals("دریافت توکن Firebase ناموفق بود")) return "فشل الحصول على رمز Firebase";
            if (fa.equals("خواندن عکس ممکن نشد")) return "تعذّرت قراءة الصورة";
            if (fa.equals("👍 واکنش")) return "👍 تفاعل";
            if (fa.equals("واکنش خود را انتخاب کنید")) return "اختر تفاعلك";
            if (fa.equals("👍 لایک")) return "👍 إعجاب";
            if (fa.equals("❤️ قلب")) return "❤️ قلب";
            if (fa.equals("💬 کامنت")) return "💬 تعليق";
            if (fa.equals("↗ اشتراک‌گذاری")) return "↗ مشاركة";
            if (fa.equals("⬇️ ذخیره عکس در گالری")) return "⬇️ حفظ الصورة في المعرض";
            if (fa.equals("بستن")) return "إغلاق";
            if (fa.equals("تصویر تجربه")) return "صورة التجربة";
            if (fa.equals("⬇️ ذخیره در گالری")) return "⬇️ حفظ في المعرض";
            if (fa.equals("آدرس عکس موجود نیست")) return "رابط الصورة غير متوفر";
            if (fa.equals("برای ذخیره در گالری، نسخهٔ جدید برنامه را نصب کنید")) return "ثبّت الإصدار الجديد من التطبيق لحفظ الصورة في المعرض";
            if (fa.equals("در حال ذخیره عکس...")) return "جارٍ حفظ الصورة...";
            if (fa.equals("تصویر قابل خواندن نیست")) return "تعذّرت قراءة الصورة";
            if (fa.equals("ذخیره‌سازی شروع نشد")) return "لم يبدأ الحفظ";
            if (fa.equals("نوشتن تصویر انجام نشد")) return "تعذّرت كتابة الصورة";
            if (fa.equals("عکس با موفقیت در گالری ذخیره شد 📸")) return "تم حفظ الصورة في المعرض بنجاح 📸";
            if (fa.equals("ذخیره عکس ناموفق بود؛ اتصال اینترنت را بررسی کنید")) return "فشل حفظ الصورة؛ تحقق من اتصال الإنترنت";
            if (fa.equals("اشتراک‌گذاری تجربه")) return "مشاركة التجربة";
            if (fa.equals("💬 کامنت (")) return "💬 التعليقات (";
            if (fa.equals("نظر خود را بنویسید...")) return "اكتب تعليقك...";
            if (fa.equals("کامنت‌ها")) return "التعليقات";
            if (fa.equals("ثبت کامنت")) return "إرسال التعليق";
            if (fa.equals("هنوز کامنتی ثبت نشده است.")) return "لا توجد تعليقات بعد.";
            if (fa.equals("بارگذاری کامنت‌ها ناموفق بود")) return "فشل تحميل التعليقات";
            if (fa.equals("برای ثبت کامنت وارد حساب شوید")) return "يرجى تسجيل الدخول لإضافة تعليق";
            if (fa.equals("متن کامنت را بنویسید")) return "اكتب نص التعليق";
            if (fa.equals("کامنت ثبت شد")) return "تم إرسال التعليق";
            if (fa.equals("ثبت کامنت ناموفق بود")) return "فشل إرسال التعليق";
            if (fa.equals("واکنش‌دهندگان")) return "المتفاعلون";
            if (fa.equals("بارگذاری واکنش‌ها ناموفق بود")) return "فشل تحميل التفاعلات";
            if (fa.equals("همه")) return "الكل";
            if (fa.equals("بارگذاری تعداد قلب‌ها ناموفق بود")) return "فشل تحميل عدد القلوب";
            if (fa.equals("خطا در برداشتن قلب")) return "حدث خطأ أثناء إزالة القلب";
            if (fa.equals("خطا در ثبت قلب")) return "حدث خطأ أثناء تسجيل القلب";
            if (fa.equals("خطا در بررسی قلب")) return "حدث خطأ أثناء التحقق من القلب";
            if (fa.equals("نام کاربری")) return "اسم المستخدم";
            if (fa.equals("درباره من")) return "نبذة عني";
            if (fa.equals("شهر")) return "المدينة";
            if (fa.equals("تخصص")) return "التخصص";
            if (fa.equals("🤝 درخواست دوستی")) return "🤝 طلب صداقة";
            if (fa.equals("📩 درخواست‌های دوستی")) return "📩 طلبات الصداقة";
            if (fa.equals("پروفایل کاربر")) return "الملف الشخصي";
            if (fa.equals("پروفایل بارگذاری نشد؛ اتصال را بررسی کنید.")) return "تعذّر تحميل الملف الشخصي؛ تحقق من الاتصال.";
            if (fa.equals("این کاربر عکس پروفایل ندارد.")) return "هذا المستخدم ليس لديه صورة شخصية.";
            if (fa.equals("✅ دوست هستید")) return "✅ أنتما صديقان";
            if (fa.equals("⏳ درخواست فرستاده شده")) return "⏳ تم إرسال الطلب";
            if (fa.equals("برای درخواست دوستی اول وارد حساب شوید.")) return "يرجى تسجيل الدخول أولاً لإرسال طلب صداقة.";
            if (fa.equals("درخواست دوستی فرستاده شد.")) return "تم إرسال طلب الصداقة.";
            if (fa.equals("ارسال درخواست ناموفق بود؛ قوانین فایربیس را بررسی کنید.")) return "فشل إرسال الطلب؛ تحقق من قواعد Firebase.";
            if (fa.equals("بررسی درخواست دوستی ناموفق بود.")) return "فشل التحقق من طلب الصداقة.";
            if (fa.equals("در حال دریافت نام کاربر…")) return "جارٍ تحميل اسم المستخدم…";
            if (fa.equals("قبول")) return "قبول";
            if (fa.equals("رد")) return "رفض";
            if (fa.equals("درخواست دوستی جدیدی نداری.")) return "ليس لديك طلبات صداقة جديدة.";
            if (fa.equals("درخواست‌های دوستی")) return "طلبات الصداقة";
            if (fa.equals("دریافت درخواست‌ها ناموفق بود؛ قوانین فایربیس را بررسی کنید.")) return "فشل تحميل الطلبات؛ تحقق من قواعد Firebase.";
            if (fa.equals("✅ قبول شد")) return "✅ تم القبول";
            if (fa.equals("رد شد")) return "تم الرفض";
            if (fa.equals("پاسخ ثبت شد.")) return "تم تسجيل الرد.";
            if (fa.equals("ثبت پاسخ ناموفق بود؛ قوانین فایربیس را بررسی کنید.")) return "فشل تسجيل الرد؛ تحقق من قواعد Firebase.";
            if (fa.equals("کامنت را ویرایش کنید")) return "تعديل التعليق";
            if (fa.equals("ویرایش")) return "تعديل";
            if (fa.equals("حذف کامنت")) return "حذف التعليق";
            if (fa.equals("آیا از حذف این کامنت مطمئن هستید؟")) return "هل أنت متأكد من حذف هذا التعليق؟";
            if (fa.equals("کامنت ویرایش شد.")) return "تم تعديل التعليق.";
            if (fa.equals("کامنت حذف شد.")) return "تم حذف التعليق.";
            if (fa.equals("ویرایش کامنت ناموفق بود.")) return "تعذّر تعديل التعليق.";
            if (fa.equals("حذف کامنت ناموفق بود.")) return "تعذّر حذف التعليق.";
            if (fa.equals("تجربه‌های ذخیره‌شده")) return "التجارب المحفوظة";
            if (fa.equals("هنوز تجربه‌ای ذخیره نکرده‌اید.")) return "لم تحفظ أي تجربة بعد.";
            if (fa.equals("حذف از ذخیره‌شده‌ها")) return "إزالة من المحفوظات";
            if (fa.equals("تجربه ذخیره‌شده در دسترس نیست.")) return "هذه التجربة المحفوظة غير متاحة.";
            if (fa.equals("برای دیدن تجربه‌های ذخیره‌شده وارد حساب شوید.")) return "يرجى تسجيل الدخول لرؤية التجارب المحفوظة.";
            if (fa.equals("مشاهده تجربه‌هایی که برای بعد ذخیره کرده‌اید")) return "عرض التجارب التي حفظتها لوقت لاحق";
            if (fa.equals("خطا در بارگذاری تجربه‌های ذخیره‌شده.")) return "تعذّر تحميل التجارب المحفوظة.";
            // V6: complete settings, stories, and profile translations
            if (fa.equals("تنظیمات")) return "الإعدادات";
            if (fa.equals("چت خصوصی")) return "محادثة خاصة";
            if (fa.equals("در حال تازه‌سازی داستان‌ها، دوستان و تجربه‌ها...")) return "جارٍ تحديث القصص والأصدقاء والتجارب...";
            if (fa.equals("تنظیمات تجربه‌ها")) return "إعدادات التجارب";
            if (fa.equals("تازه‌سازی تجربه‌ها")) return "تحديث التجارب";
            if (fa.equals("بارگذاری دوباره پست‌ها، داستان‌ها و دوستان")) return "إعادة تحميل المنشورات والقصص والأصدقاء";
            if (fa.equals("در حال تازه‌سازی...")) return "جارٍ التحديث...";
            if (fa.equals("حساب و تنظیمات حساب")) return "الحساب وإعداداته";
            if (fa.equals("مدیریت اطلاعات، ورود و تنظیمات حساب کاربری")) return "إدارة معلوماتك وتسجيل الدخول وإعدادات الحساب";
            if (fa.equals("بستن")) return "إغلاق";
            if (fa.equals("داستان‌ها")) return "القصص";
            if (fa.equals("پروفایل من")) return "ملفي الشخصي";
            if (fa.equals("دنبال‌کننده")) return "متابع";
            if (fa.equals("دنبال می‌کند")) return "يتابع";
            if (fa.equals("دنبال‌کنندگان")) return "المتابعون";
            if (fa.equals("دنبال کردن")) return "متابعة";
            if (fa.equals("🤝 درخواست دوستی")) return "🤝 طلب صداقة";
            if (fa.equals("📩 درخواست‌های دوستی")) return "📩 طلبات الصداقة";
            if (fa.equals("درباره من")) return "نبذة عني";
            if (fa.equals("شهر")) return "المدينة";
            if (fa.equals("تخصص")) return "التخصص";
            if (fa.equals("✏️ تغییر نام نمایشی")) return "✏️ تغيير الاسم الظاهر";
            if (fa.equals("❤️ مشاهده واکنش‌ها")) return "❤️ عرض التفاعلات";
            if (fa.equals("برای تغییر عکس پروفایل، بخش عکس حساب را باز کنید.")) return "لتغيير صورة الملف الشخصي، افتح قسم صورة الحساب.";
            if (fa.equals("پروفایل بارگذاری نشد؛ اتصال را بررسی کنید.")) return "تعذّر تحميل الملف الشخصي؛ تحقق من الاتصال.";
            if (fa.equals("نام نمایشی")) return "الاسم الظاهر";
            if (fa.equals("تغییر نام نمایشی")) return "تغيير الاسم الظاهر";
            if (fa.equals("نام نمی‌تواند خالی باشد")) return "لا يمكن أن يكون الاسم فارغاً";
            if (fa.equals("نام تغییر کرد")) return "تم تغيير الاسم";
            if (fa.equals("تغییر نام ناموفق بود")) return "تعذّر تغيير الاسم";
            if (fa.equals("هنوز واکنشی دریافت نشده است.")) return "لم يتم استلام أي تفاعل بعد.";
            if (fa.equals("واکنش‌های دریافتی")) return "التفاعلات المستلمة";
            if (fa.equals("دنبال می‌کنید")) return "يتابع";
            if (fa.equals("هنوز کسی در این فهرست نیست.")) return "لا يوجد أحد في هذه القائمة بعد.";
            if (fa.equals("فهرست بارگذاری نشد.")) return "تعذّر تحميل القائمة.";
            if (fa.equals("این کاربر عکس پروفایل ندارد.")) return "ليس لهذا المستخدم صورة ملف شخصي.";
            if (fa.equals("درخواست‌های دوستی")) return "طلبات الصداقة";
            if (fa.equals("درخواست دوستی جدیدی نداری.")) return "ليس لديك طلبات صداقة جديدة.";
            if (fa.equals("قبول")) return "قبول";
            if (fa.equals("رد")) return "رفض";
        }
        // V7: complete translations for story, video, publishing, and reaction flows
        if ("en".equals(lang)) {
            if (fa.equals("داستان متنی")) return "Text story";
            if (fa.equals("انتخاب عکس")) return "Choose photo";
            if (fa.equals("انتخاب ویدیو")) return "Choose video";
            if (fa.equals("متن داستان خالی یا بیش از حد طولانی است.")) return "Story text is empty or too long.";
            if (fa.equals("توضیح کوتاه (اختیاری)")) return "Short description (optional)";
            if (fa.equals("در حال آماده‌سازی و انتشار داستان…")) return "Preparing and publishing story…";
            if (fa.equals("برای انتشار داستان ابتدا وارد حساب شوید.")) return "Please sign in before publishing a story.";
            if (fa.equals("انتشار داستان ناموفق بود: ")) return "Could not publish story: ";
            if (fa.equals("فقط ویدیوی MP4 مجاز است.")) return "Only MP4 videos are allowed.";
            if (fa.equals("حجم ویدیو باید حداکثر ۲۰ مگابایت باشد.")) return "Video size must be 20 MB or less.";
            if (fa.equals("مدت ویدیو قابل تشخیص نیست.")) return "Could not determine video duration.";
            if (fa.equals("مدت ویدیو باید حداکثر ۶۰ ثانیه باشد.")) return "Video duration must be 60 seconds or less.";
            if (fa.equals("مسیر ویدیو در اطلاعات پست موجود نیست.")) return "Video path is missing from post information.";
            if (fa.equals("برای دیدن ویدیو وارد حساب شوید.")) return "Please sign in to view the video.";
            if (fa.equals("توکن ورود دریافت نشد.")) return "Sign-in token was not received.";
            if (fa.equals("پخش ویدیو ممکن نشد: ")) return "Could not play video: ";
            if (fa.equals("دریافت توکن Firebase ناموفق بود.")) return "Could not obtain Firebase token.";
            if (fa.equals("متن داستان خالی است.")) return "Story text is empty.";
            if (fa.equals("حداکثر طول داستان ۲۰۰۰ حرف است.")) return "Story text can be up to 2,000 characters.";
            if (fa.equals("در حال انتشار داستان…")) return "Publishing story…";
            if (fa.equals("زمان این داستان تمام شده است.")) return "This story has expired.";
            if (fa.equals("پخش ویدیو ممکن نشد.")) return "Could not play video.";
            if (fa.equals("داستان")) return "Story";
            if (fa.equals("در حال دریافت واکنش‌ها…")) return "Loading reactions…";
            if (fa.equals("واکنش‌های داستان")) return "Story reactions";
            if (fa.equals("قلب‌ها")) return "Hearts";
            if (fa.equals("لایک‌ها")) return "Likes";
            if (fa.equals("همدردی‌ها")) return "Support";
            if (fa.equals("کاربر iNtaj")) return "iNtaj user";
            if (fa.equals("هنوز واکنشی ثبت نشده است.")) return "No reactions yet.";
            if (fa.equals("دریافت فهرست واکنش‌ها ناموفق بود: ")) return "Could not load reaction list: ";
            if (fa.equals("برای واکنش دادن ابتدا وارد حساب شوید.")) return "Please sign in to react.";
            if (fa.equals("ارسال واکنش انجام نشد؛ دسترسی داستان را بررسی کنید.")) return "Could not send reaction; check story permissions.";
            if (fa.equals("ویرایش داستان")) return "Edit story";
            if (fa.equals("داستان ویرایش شد.")) return "Story updated.";
            if (fa.equals("ویرایش داستان ناموفق بود: ")) return "Could not edit story: ";
            if (fa.equals("حذف داستان")) return "Delete story";
            if (fa.equals("آیا از حذف این داستان مطمئن هستید؟")) return "Are you sure you want to delete this story?";
            if (fa.equals("در حال حذف داستان…")) return "Deleting story…";
            if (fa.equals("داستان حذف شد.")) return "Story deleted.";
            if (fa.equals("حذف داستان ناموفق بود: ")) return "Could not delete story: ";
            if (fa.equals("انتشار تجربه")) return "Publish experience";
            if (fa.equals("تجربه‌ای برای شریک‌سازی داری؟")) return "Have an experience to share?";
            if (fa.equals("انتشار تجربه جدید")) return "Publish a new experience";
            if (fa.equals("افزودن عکس یا ویدیو به تجربه")) return "Add a photo or video to the experience";
            if (fa.equals("▧  انتخاب عکس")) return "▧  Choose photo";
            if (fa.equals("▶  ویدیو ۶۰ ثانیه‌ای")) return "▶  60-second video";
            if (fa.equals("🚀  انتشار تجربه")) return "🚀  Publish experience";
            if (fa.equals("انتخاب ویدیوی تجربه")) return "Choose experience video";
            if (fa.equals("در حال انتشار تجربه…")) return "Publishing experience…";
            if (fa.equals("⏳ در حال بارگذاری ویدیو...")) return "⏳ Uploading video...";
            if (fa.equals("بارگذاری ویدیو ناموفق بود: ")) return "Video upload failed: ";
            if (fa.equals("عکس یا ویدیو انتخاب نشده است")) return "No photo or video selected";
            if (fa.equals("ویدیو انتخاب شد؛ هنگام انتشار بارگذاری می‌شود")) return "Video selected; it will upload when published";
            if (fa.equals("ذخیره ویدیو")) return "Save video";
            if (fa.equals("روشن یا خاموش کردن صدا")) return "Turn sound on or off";
            if (fa.equals("آیا می‌خواهید این ویدیو در گوشی ذخیره شود؟")) return "Do you want to save this video to your phone?";
            if (fa.equals("ذخیره کن")) return "Save";
            if (fa.equals("ذخیره این ویدیوی قدیمی پشتیبانی نمی‌شود")) return "Saving this older video is not supported";
            if (fa.equals("پخش ویدیو ممکن نشد؛ اتصال یا فرمت فایل را بررسی کنید.")) return "Could not play video; check your connection or file format.";
            if (fa.equals("لایک")) return "Like";
            if (fa.equals("قلب")) return "Heart";
            if (fa.equals("در حال حذف تجربه…")) return "Deleting experience…";
            if (fa.equals("شما قبلاً این تجربه را لایک کرده‌اید؛ هر تجربه فقط یک واکنش دارد.")) return "You have already liked this experience; each experience allows only one reaction.";
            if (fa.equals("خطا در ثبت یا برداشتن قلب")) return "Could not add or remove heart";
            if (fa.equals("شما قبلاً برای این تجربه قلب گذاشته‌اید؛ هر تجربه فقط یک واکنش دارد.")) return "You have already reacted with a heart; each experience allows only one reaction.";
            if (fa.equals("خطا در ثبت یا برداشتن لایک")) return "Could not add or remove like";
            if (fa.equals("برای ذخیره ویدیو وارد حساب شوید")) return "Please sign in to save the video";
            if (fa.equals("در حال آماده‌سازی ذخیره ویدیو…")) return "Preparing video for saving…";
            if (fa.equals("ویدیو در پوشه Movies/iNtaj ذخیره شد")) return "Video saved in Movies/iNtaj";
            if (fa.equals("دریافت توکن برای ذخیره ویدیو ناموفق بود")) return "Could not obtain token to save video";
            if (fa.equals("عملیات دنبال‌کردن انجام نشد؛ قوانین فایربیس را بررسی کنید.")) return "Could not follow user; check Firebase rules.";
            if (fa.equals("وضعیت دنبال‌کردن دریافت نشد.")) return "Could not retrieve follow status.";
        }
        if ("ps".equals(lang)) {
            if (fa.equals("داستان متنی")) return "متني کیسه";
            if (fa.equals("انتخاب عکس")) return "عکس وټاکئ";
            if (fa.equals("انتخاب ویدیو")) return "ویډیو وټاکئ";
            if (fa.equals("متن داستان خالی یا بیش از حد طولانی است.")) return "د کیسې متن تش دی یا ډېر اوږد دی.";
            if (fa.equals("توضیح کوتاه (اختیاری)")) return "لنډه تشریح (اختیاري)";
            if (fa.equals("در حال آماده‌سازی و انتشار داستان…")) return "کیسه چمتو کېږي او خپرېږي…";
            if (fa.equals("برای انتشار داستان ابتدا وارد حساب شوید.")) return "د کیسې تر خپرولو مخکې خپل حساب ته ننوځئ.";
            if (fa.equals("انتشار داستان ناموفق بود: ")) return "د کیسې خپرول ناکام شول: ";
            if (fa.equals("فقط ویدیوی MP4 مجاز است.")) return "یوازې MP4 ویډیوګانې منل کېږي.";
            if (fa.equals("حجم ویدیو باید حداکثر ۲۰ مگابایت باشد.")) return "د ویډیو اندازه باید تر ۲۰ مېګابایټه زیاته نه وي.";
            if (fa.equals("مدت ویدیو قابل تشخیص نیست.")) return "د ویډیو موده ونه پېژندل شوه.";
            if (fa.equals("مدت ویدیو باید حداکثر ۶۰ ثانیه باشد.")) return "د ویډیو موده باید تر ۶۰ ثانیو زیاته نه وي.";
            if (fa.equals("مسیر ویدیو در اطلاعات پست موجود نیست.")) return "د پوسټ په معلوماتو کې د ویډیو لاره نشته.";
            if (fa.equals("برای دیدن ویدیو وارد حساب شوید.")) return "د ویډیو لیدلو لپاره خپل حساب ته ننوځئ.";
            if (fa.equals("توکن ورود دریافت نشد.")) return "د ننوتلو نښه ترلاسه نه شوه.";
            if (fa.equals("پخش ویدیو ممکن نشد: ")) return "ویډیو ونه چلېده: ";
            if (fa.equals("دریافت توکن Firebase ناموفق بود.")) return "د Firebase نښه ترلاسه نه شوه.";
            if (fa.equals("متن داستان خالی است.")) return "د کیسې متن تش دی.";
            if (fa.equals("حداکثر طول داستان ۲۰۰۰ حرف است.")) return "د کیسې متن تر ۲۰۰۰ تورو پورې کېدای شي.";
            if (fa.equals("در حال انتشار داستان…")) return "کیسه خپرېږي…";
            if (fa.equals("زمان این داستان تمام شده است.")) return "د دې کیسې وخت پای ته رسېدلی دی.";
            if (fa.equals("پخش ویدیو ممکن نشد.")) return "ویډیو ونه چلېده.";
            if (fa.equals("داستان")) return "کیسه";
            if (fa.equals("در حال دریافت واکنش‌ها…")) return "غبرګونونه ترلاسه کېږي…";
            if (fa.equals("واکنش‌های داستان")) return "د کیسې غبرګونونه";
            if (fa.equals("قلب‌ها")) return "زړونه";
            if (fa.equals("لایک‌ها")) return "خوښونې";
            if (fa.equals("همدردی‌ها")) return "خواخوږي";
            if (fa.equals("کاربر iNtaj")) return "د iNtaj کارن";
            if (fa.equals("هنوز واکنشی ثبت نشده است.")) return "تر اوسه کوم غبرګون نه دی ثبت شوی.";
            if (fa.equals("دریافت فهرست واکنش‌ها ناموفق بود: ")) return "د غبرګونونو لېست ترلاسه نه شو: ";
            if (fa.equals("برای واکنش دادن ابتدا وارد حساب شوید.")) return "د غبرګون ښودلو لپاره لومړی حساب ته ننوځئ.";
            if (fa.equals("ارسال واکنش انجام نشد؛ دسترسی داستان را بررسی کنید.")) return "غبرګون ونه لېږل شو؛ د کیسې اجازه‌لیکونه وګورئ.";
            if (fa.equals("ویرایش داستان")) return "کیسه سمول";
            if (fa.equals("داستان ویرایش شد.")) return "کیسه بدله شوه.";
            if (fa.equals("ویرایش داستان ناموفق بود: ")) return "کیسه بدله نه شوه: ";
            if (fa.equals("حذف داستان")) return "کیسه ړنګول";
            if (fa.equals("آیا از حذف این داستان مطمئن هستید؟")) return "ایا ډاډه یاست چې دا کیسه ړنګول غواړئ؟";
            if (fa.equals("در حال حذف داستان…")) return "کیسه ړنګېږي…";
            if (fa.equals("داستان حذف شد.")) return "کیسه ړنګه شوه.";
            if (fa.equals("حذف داستان ناموفق بود: ")) return "کیسه ړنګه نه شوه: ";
            if (fa.equals("انتشار تجربه")) return "تجربه خپرول";
            if (fa.equals("تجربه‌ای برای شریک‌سازی داری؟")) return "د شریکولو لپاره تجربه لرئ؟";
            if (fa.equals("انتشار تجربه جدید")) return "نوې تجربه خپره کړئ";
            if (fa.equals("افزودن عکس یا ویدیو به تجربه")) return "تجربې ته عکس یا ویډیو ورزیاته کړئ";
            if (fa.equals("▧  انتخاب عکس")) return "▧  عکس وټاکئ";
            if (fa.equals("▶  ویدیو ۶۰ ثانیه‌ای")) return "▶  ۶۰ ثانیې ویډیو";
            if (fa.equals("🚀  انتشار تجربه")) return "🚀  تجربه خپره کړئ";
            if (fa.equals("انتخاب ویدیوی تجربه")) return "د تجربې ویډیو وټاکئ";
            if (fa.equals("در حال انتشار تجربه…")) return "تجربه خپرېږي…";
            if (fa.equals("⏳ در حال بارگذاری ویدیو...")) return "⏳ ویډیو پورته کېږي...";
            if (fa.equals("بارگذاری ویدیو ناموفق بود: ")) return "د ویډیو پورته کول ناکام شول: ";
            if (fa.equals("عکس یا ویدیو انتخاب نشده است")) return "عکس یا ویډیو نه ده ټاکل شوې";
            if (fa.equals("ویدیو انتخاب شد؛ هنگام انتشار بارگذاری می‌شود")) return "ویډیو وټاکل شوه؛ د خپرولو پر مهال به پورته شي";
            if (fa.equals("ذخیره ویدیو")) return "ویډیو خوندي کول";
            if (fa.equals("روشن یا خاموش کردن صدا")) return "غږ فعال یا بند کړئ";
            if (fa.equals("آیا می‌خواهید این ویدیو در گوشی ذخیره شود؟")) return "ایا غواړئ دا ویډیو په خپل تلیفون کې خوندي کړئ؟";
            if (fa.equals("ذخیره کن")) return "خوندي کړه";
            if (fa.equals("ذخیره این ویدیوی قدیمی پشتیبانی نمی‌شود")) return "د دې زړې ویډیو خوندي کول نه ملاتړ کېږي";
            if (fa.equals("پخش ویدیو ممکن نشد؛ اتصال یا فرمت فایل را بررسی کنید.")) return "ویډیو ونه چلېده؛ انټرنېټ یا د فایل بڼه وګورئ.";
            if (fa.equals("لایک")) return "خوښول";
            if (fa.equals("قلب")) return "زړه";
            if (fa.equals("در حال حذف تجربه…")) return "تجربه ړنګېږي…";
            if (fa.equals("شما قبلاً این تجربه را لایک کرده‌اید؛ هر تجربه فقط یک واکنش دارد.")) return "تاسو دا تجربه مخکې خوښه کړې؛ هرې تجربې ته یوازې یو غبرګون ورکول کېږي.";
            if (fa.equals("خطا در ثبت یا برداشتن قلب")) return "د زړه په ثبت یا لرې کولو کې تېروتنه";
            if (fa.equals("شما قبلاً برای این تجربه قلب گذاشته‌اید؛ هر تجربه فقط یک واکنش دارد.")) return "تاسو دې تجربې ته مخکې زړه ورکړی؛ هرې تجربې ته یوازې یو غبرګون ورکول کېږي.";
            if (fa.equals("خطا در ثبت یا برداشتن لایک")) return "د خوښونې په ثبت یا لرې کولو کې تېروتنه";
            if (fa.equals("برای ذخیره ویدیو وارد حساب شوید")) return "د ویډیو خوندي کولو لپاره حساب ته ننوځئ";
            if (fa.equals("در حال آماده‌سازی ذخیره ویدیو…")) return "ویډیو د خوندي کولو لپاره چمتو کېږي…";
            if (fa.equals("ویدیو در پوشه Movies/iNtaj ذخیره شد")) return "ویډیو په Movies/iNtaj پوښۍ کې خوندي شوه";
            if (fa.equals("دریافت توکن برای ذخیره ویدیو ناموفق بود")) return "د ویډیو خوندي کولو لپاره نښه ترلاسه نه شوه";
            if (fa.equals("عملیات دنبال‌کردن انجام نشد؛ قوانین فایربیس را بررسی کنید.")) return "د تعقیبولو کار ترسره نه شو؛ د Firebase اصول وګورئ.";
            if (fa.equals("وضعیت دنبال‌کردن دریافت نشد.")) return "د تعقیب حالت ترلاسه نه شو.";
        }
        if ("ur".equals(lang)) {
            if (fa.equals("داستان متنی")) return "متنی کہانی";
            if (fa.equals("انتخاب عکس")) return "تصویر منتخب کریں";
            if (fa.equals("انتخاب ویدیو")) return "ویڈیو منتخب کریں";
            if (fa.equals("متن داستان خالی یا بیش از حد طولانی است.")) return "کہانی کا متن خالی ہے یا بہت طویل ہے۔";
            if (fa.equals("توضیح کوتاه (اختیاری)")) return "مختصر وضاحت (اختیاری)";
            if (fa.equals("در حال آماده‌سازی و انتشار داستان…")) return "کہانی تیار اور شائع کی جا رہی ہے…";
            if (fa.equals("برای انتشار داستان ابتدا وارد حساب شوید.")) return "کہانی شائع کرنے سے پہلے اپنے اکاؤنٹ میں لاگ اِن کریں۔";
            if (fa.equals("انتشار داستان ناموفق بود: ")) return "کہانی شائع نہیں ہو سکی: ";
            if (fa.equals("فقط ویدیوی MP4 مجاز است.")) return "صرف MP4 ویڈیوز کی اجازت ہے۔";
            if (fa.equals("حجم ویدیو باید حداکثر ۲۰ مگابایت باشد.")) return "ویڈیو کا حجم زیادہ سے زیادہ ۲۰ میگابائٹ ہونا چاہیے۔";
            if (fa.equals("مدت ویدیو قابل تشخیص نیست.")) return "ویڈیو کا دورانیہ معلوم نہیں ہو سکا۔";
            if (fa.equals("مدت ویدیو باید حداکثر ۶۰ ثانیه باشد.")) return "ویڈیو کا دورانیہ زیادہ سے زیادہ ۶۰ سیکنڈ ہونا چاہیے۔";
            if (fa.equals("مسیر ویدیو در اطلاعات پست موجود نیست.")) return "پوسٹ کی معلومات میں ویڈیو کا راستہ موجود نہیں۔";
            if (fa.equals("برای دیدن ویدیو وارد حساب شوید.")) return "ویڈیو دیکھنے کے لیے لاگ اِن کریں۔";
            if (fa.equals("توکن ورود دریافت نشد.")) return "لاگ اِن ٹوکن موصول نہیں ہوا۔";
            if (fa.equals("پخش ویدیو ممکن نشد: ")) return "ویڈیو نہیں چل سکی: ";
            if (fa.equals("دریافت توکن Firebase ناموفق بود.")) return "Firebase ٹوکن حاصل نہیں ہو سکا۔";
            if (fa.equals("متن داستان خالی است.")) return "کہانی کا متن خالی ہے۔";
            if (fa.equals("حداکثر طول داستان ۲۰۰۰ حرف است.")) return "کہانی کا متن زیادہ سے زیادہ ۲۰۰۰ حروف ہو سکتا ہے۔";
            if (fa.equals("در حال انتشار داستان…")) return "کہانی شائع کی جا رہی ہے…";
            if (fa.equals("زمان این داستان تمام شده است.")) return "اس کہانی کی مدت ختم ہو چکی ہے۔";
            if (fa.equals("پخش ویدیو ممکن نشد.")) return "ویڈیو نہیں چل سکی۔";
            if (fa.equals("داستان")) return "کہانی";
            if (fa.equals("در حال دریافت واکنش‌ها…")) return "ردِعمل لوڈ ہو رہے ہیں…";
            if (fa.equals("واکنش‌های داستان")) return "کہانی کے ردِعمل";
            if (fa.equals("قلب‌ها")) return "دل";
            if (fa.equals("لایک‌ها")) return "پسندیدگیاں";
            if (fa.equals("همدردی‌ها")) return "ہمدردی";
            if (fa.equals("کاربر iNtaj")) return "iNtaj صارف";
            if (fa.equals("هنوز واکنشی ثبت نشده است.")) return "ابھی تک کوئی ردِعمل درج نہیں ہوا۔";
            if (fa.equals("دریافت فهرست واکنش‌ها ناموفق بود: ")) return "ردِعمل کی فہرست لوڈ نہیں ہو سکی: ";
            if (fa.equals("برای واکنش دادن ابتدا وارد حساب شوید.")) return "ردِعمل دینے کے لیے پہلے لاگ اِن کریں۔";
            if (fa.equals("ارسال واکنش انجام نشد؛ دسترسی داستان را بررسی کنید.")) return "ردِعمل نہیں بھیجا جا سکا؛ کہانی کی اجازتیں دیکھیں۔";
            if (fa.equals("ویرایش داستان")) return "کہانی میں ترمیم کریں";
            if (fa.equals("داستان ویرایش شد.")) return "کہانی میں ترمیم ہو گئی۔";
            if (fa.equals("ویرایش داستان ناموفق بود: ")) return "کہانی میں ترمیم نہیں ہو سکی: ";
            if (fa.equals("حذف داستان")) return "کہانی حذف کریں";
            if (fa.equals("آیا از حذف این داستان مطمئن هستید؟")) return "کیا آپ واقعی یہ کہانی حذف کرنا چاہتے ہیں؟";
            if (fa.equals("در حال حذف داستان…")) return "کہانی حذف کی جا رہی ہے…";
            if (fa.equals("داستان حذف شد.")) return "کہانی حذف ہو گئی۔";
            if (fa.equals("حذف داستان ناموفق بود: ")) return "کہانی حذف نہیں ہو سکی: ";
            if (fa.equals("انتشار تجربه")) return "تجربہ شائع کریں";
            if (fa.equals("تجربه‌ای برای شریک‌سازی داری؟")) return "کیا آپ کے پاس شیئر کرنے کے لیے کوئی تجربہ ہے؟";
            if (fa.equals("انتشار تجربه جدید")) return "نیا تجربہ شائع کریں";
            if (fa.equals("افزودن عکس یا ویدیو به تجربه")) return "تجربے میں تصویر یا ویڈیو شامل کریں";
            if (fa.equals("▧  انتخاب عکس")) return "▧  تصویر منتخب کریں";
            if (fa.equals("▶  ویدیو ۶۰ ثانیه‌ای")) return "▶  ۶۰ سیکنڈ کی ویڈیو";
            if (fa.equals("🚀  انتشار تجربه")) return "🚀  تجربہ شائع کریں";
            if (fa.equals("انتخاب ویدیوی تجربه")) return "تجربے کی ویڈیو منتخب کریں";
            if (fa.equals("در حال انتشار تجربه…")) return "تجربہ شائع کیا جا رہا ہے…";
            if (fa.equals("⏳ در حال بارگذاری ویدیو...")) return "⏳ ویڈیو اپ لوڈ ہو رہی ہے...";
            if (fa.equals("بارگذاری ویدیو ناموفق بود: ")) return "ویڈیو اپ لوڈ نہیں ہو سکی: ";
            if (fa.equals("عکس یا ویدیو انتخاب نشده است")) return "کوئی تصویر یا ویڈیو منتخب نہیں";
            if (fa.equals("ویدیو انتخاب شد؛ هنگام انتشار بارگذاری می‌شود")) return "ویڈیو منتخب ہو گئی؛ اشاعت کے وقت اپ لوڈ ہوگی";
            if (fa.equals("ذخیره ویدیو")) return "ویڈیو محفوظ کریں";
            if (fa.equals("روشن یا خاموش کردن صدا")) return "آواز آن یا آف کریں";
            if (fa.equals("آیا می‌خواهید این ویدیو در گوشی ذخیره شود؟")) return "کیا آپ یہ ویڈیو اپنے فون میں محفوظ کرنا چاہتے ہیں؟";
            if (fa.equals("ذخیره کن")) return "محفوظ کریں";
            if (fa.equals("ذخیره این ویدیوی قدیمی پشتیبانی نمی‌شود")) return "اس پرانی ویڈیو کو محفوظ کرنے کی سہولت موجود نہیں";
            if (fa.equals("پخش ویدیو ممکن نشد؛ اتصال یا فرمت فایل را بررسی کنید.")) return "ویڈیو نہیں چل سکی؛ کنکشن یا فائل فارمیٹ چیک کریں۔";
            if (fa.equals("لایک")) return "پسند";
            if (fa.equals("قلب")) return "دل";
            if (fa.equals("در حال حذف تجربه…")) return "تجربہ حذف کیا جا رہا ہے…";
            if (fa.equals("شما قبلاً این تجربه را لایک کرده‌اید؛ هر تجربه فقط یک واکنش دارد.")) return "آپ اس تجربے کو پہلے ہی پسند کر چکے ہیں؛ ہر تجربے پر صرف ایک ردِعمل دیا جا سکتا ہے۔";
            if (fa.equals("خطا در ثبت یا برداشتن قلب")) return "دل شامل یا ہٹانے میں خرابی";
            if (fa.equals("شما قبلاً برای این تجربه قلب گذاشته‌اید؛ هر تجربه فقط یک واکنش دارد.")) return "آپ اس تجربے پر پہلے ہی دل دے چکے ہیں؛ ہر تجربے پر صرف ایک ردِعمل دیا جا سکتا ہے۔";
            if (fa.equals("خطا در ثبت یا برداشتن لایک")) return "پسند شامل یا ہٹانے میں خرابی";
            if (fa.equals("برای ذخیره ویدیو وارد حساب شوید")) return "ویڈیو محفوظ کرنے کے لیے لاگ اِن کریں";
            if (fa.equals("در حال آماده‌سازی ذخیره ویدیو…")) return "ویڈیو محفوظ کرنے کے لیے تیار کی جا رہی ہے…";
            if (fa.equals("ویدیو در پوشه Movies/iNtaj ذخیره شد")) return "ویڈیو Movies/iNtaj فولڈر میں محفوظ ہو گئی";
            if (fa.equals("دریافت توکن برای ذخیره ویدیو ناموفق بود")) return "ویڈیو محفوظ کرنے کے لیے ٹوکن حاصل نہیں ہو سکا";
            if (fa.equals("عملیات دنبال‌کردن انجام نشد؛ قوانین فایربیس را بررسی کنید.")) return "فالو کرنے کا عمل مکمل نہیں ہوا؛ Firebase قواعد دیکھیں۔";
            if (fa.equals("وضعیت دنبال‌کردن دریافت نشد.")) return "فالو کی حالت حاصل نہیں ہو سکی۔";
        }
        if ("hi".equals(lang)) {
            if (fa.equals("داستان متنی")) return "टेक्स्ट कहानी";
            if (fa.equals("انتخاب عکس")) return "तस्वीर चुनें";
            if (fa.equals("انتخاب ویدیو")) return "वीडियो चुनें";
            if (fa.equals("متن داستان خالی یا بیش از حد طولانی است.")) return "कहानी का पाठ खाली है या बहुत लंबा है।";
            if (fa.equals("توضیح کوتاه (اختیاری)")) return "संक्षिप्त विवरण (वैकल्पिक)";
            if (fa.equals("در حال آماده‌سازی و انتشار داستان…")) return "कहानी तैयार और प्रकाशित की जा रही है…";
            if (fa.equals("برای انتشار داستان ابتدا وارد حساب شوید.")) return "कहानी प्रकाशित करने से पहले लॉग इन करें।";
            if (fa.equals("انتشار داستان ناموفق بود: ")) return "कहानी प्रकाशित नहीं हो सकी: ";
            if (fa.equals("فقط ویدیوی MP4 مجاز است.")) return "केवल MP4 वीडियो की अनुमति है।";
            if (fa.equals("حجم ویدیو باید حداکثر ۲۰ مگابایت باشد.")) return "वीडियो का आकार अधिकतम २० MB होना चाहिए।";
            if (fa.equals("مدت ویدیو قابل تشخیص نیست.")) return "वीडियो की अवधि पता नहीं चल सकी।";
            if (fa.equals("مدت ویدیو باید حداکثر ۶۰ ثانیه باشد.")) return "वीडियो की अवधि अधिकतम ६० सेकंड होनी चाहिए।";
            if (fa.equals("مسیر ویدیو در اطلاعات پست موجود نیست.")) return "पोस्ट की जानकारी में वीडियो का पथ मौजूद नहीं है।";
            if (fa.equals("برای دیدن ویدیو وارد حساب شوید.")) return "वीडियो देखने के लिए लॉग इन करें।";
            if (fa.equals("توکن ورود دریافت نشد.")) return "लॉग इन टोकन प्राप्त नहीं हुआ।";
            if (fa.equals("پخش ویدیو ممکن نشد: ")) return "वीडियो नहीं चल सका: ";
            if (fa.equals("دریافت توکن Firebase ناموفق بود.")) return "Firebase टोकन प्राप्त नहीं हो सका।";
            if (fa.equals("متن داستان خالی است.")) return "कहानी का पाठ खाली है।";
            if (fa.equals("حداکثر طول داستان ۲۰۰۰ حرف است.")) return "कहानी का पाठ अधिकतम २००० अक्षरों का हो सकता है।";
            if (fa.equals("در حال انتشار داستان…")) return "कहानी प्रकाशित हो रही है…";
            if (fa.equals("زمان این داستان تمام شده است.")) return "इस कहानी की अवधि समाप्त हो गई है।";
            if (fa.equals("پخش ویدیو ممکن نشد.")) return "वीडियो नहीं चल सका।";
            if (fa.equals("داستان")) return "कहानी";
            if (fa.equals("در حال دریافت واکنش‌ها…")) return "प्रतिक्रियाएँ लोड हो रही हैं…";
            if (fa.equals("واکنش‌های داستان")) return "कहानी की प्रतिक्रियाएँ";
            if (fa.equals("قلب‌ها")) return "दिल";
            if (fa.equals("لایک‌ها")) return "पसंद";
            if (fa.equals("همدردی‌ها")) return "सहानुभूति";
            if (fa.equals("کاربر iNtaj")) return "iNtaj उपयोगकर्ता";
            if (fa.equals("هنوز واکنشی ثبت نشده است.")) return "अभी तक कोई प्रतिक्रिया दर्ज नहीं हुई।";
            if (fa.equals("دریافت فهرست واکنش‌ها ناموفق بود: ")) return "प्रतिक्रियाओं की सूची लोड नहीं हो सकी: ";
            if (fa.equals("برای واکنش دادن ابتدا وارد حساب شوید.")) return "प्रतिक्रिया देने के लिए पहले लॉग इन करें।";
            if (fa.equals("ارسال واکنش انجام نشد؛ دسترسی داستان را بررسی کنید.")) return "प्रतिक्रिया नहीं भेजी जा सकी; कहानी की अनुमतियाँ जाँचें।";
            if (fa.equals("ویرایش داستان")) return "कहानी संपादित करें";
            if (fa.equals("داستان ویرایش شد.")) return "कहानी संपादित हो गई।";
            if (fa.equals("ویرایش داستان ناموفق بود: ")) return "कहानी संपादित नहीं हो सकी: ";
            if (fa.equals("حذف داستان")) return "कहानी हटाएँ";
            if (fa.equals("آیا از حذف این داستان مطمئن هستید؟")) return "क्या आप वाकई इस कहानी को हटाना चाहते हैं?";
            if (fa.equals("در حال حذف داستان…")) return "कहानी हटाई जा रही है…";
            if (fa.equals("داستان حذف شد.")) return "कहानी हटा दी गई।";
            if (fa.equals("حذف داستان ناموفق بود: ")) return "कहानी हटाई नहीं जा सकी: ";
            if (fa.equals("انتشار تجربه")) return "अनुभव प्रकाशित करें";
            if (fa.equals("تجربه‌ای برای شریک‌سازی داری؟")) return "क्या आपके पास साझा करने के लिए कोई अनुभव है?";
            if (fa.equals("انتشار تجربه جدید")) return "नया अनुभव प्रकाशित करें";
            if (fa.equals("افزودن عکس یا ویدیو به تجربه")) return "अनुभव में तस्वीर या वीडियो जोड़ें";
            if (fa.equals("▧  انتخاب عکس")) return "▧  तस्वीर चुनें";
            if (fa.equals("▶  ویدیو ۶۰ ثانیه‌ای")) return "▶  ६० सेकंड का वीडियो";
            if (fa.equals("🚀  انتشار تجربه")) return "🚀  अनुभव प्रकाशित करें";
            if (fa.equals("انتخاب ویدیوی تجربه")) return "अनुभव का वीडियो चुनें";
            if (fa.equals("در حال انتشار تجربه…")) return "अनुभव प्रकाशित हो रहा है…";
            if (fa.equals("⏳ در حال بارگذاری ویدیو...")) return "⏳ वीडियो अपलोड हो रहा है...";
            if (fa.equals("بارگذاری ویدیو ناموفق بود: ")) return "वीडियो अपलोड विफल हुआ: ";
            if (fa.equals("عکس یا ویدیو انتخاب نشده است")) return "कोई तस्वीर या वीडियो नहीं चुना गया";
            if (fa.equals("ویدیو انتخاب شد؛ هنگام انتشار بارگذاری می‌شود")) return "वीडियो चुना गया; प्रकाशित करते समय अपलोड होगा";
            if (fa.equals("ذخیره ویدیو")) return "वीडियो सहेजें";
            if (fa.equals("روشن یا خاموش کردن صدا")) return "आवाज़ चालू या बंद करें";
            if (fa.equals("آیا می‌خواهید این ویدیو در گوشی ذخیره شود؟")) return "क्या आप इस वीडियो को अपने फ़ोन में सहेजना चाहते हैं?";
            if (fa.equals("ذخیره کن")) return "सहेजें";
            if (fa.equals("ذخیره این ویدیوی قدیمی پشتیبانی نمی‌شود")) return "इस पुराने वीडियो को सहेजने की सुविधा उपलब्ध नहीं है";
            if (fa.equals("پخش ویدیو ممکن نشد؛ اتصال یا فرمت فایل را بررسی کنید.")) return "वीडियो नहीं चल सका; कनेक्शन या फ़ाइल फ़ॉर्मैट जाँचें।";
            if (fa.equals("لایک")) return "पसंद";
            if (fa.equals("قلب")) return "दिल";
            if (fa.equals("در حال حذف تجربه…")) return "अनुभव हटाया जा रहा है…";
            if (fa.equals("شما قبلاً این تجربه را لایک کرده‌اید؛ هر تجربه فقط یک واکنش دارد.")) return "आप इस अनुभव को पहले ही पसंद कर चुके हैं; हर अनुभव पर केवल एक प्रतिक्रिया दी जा सकती है।";
            if (fa.equals("خطا در ثبت یا برداشتن قلب")) return "दिल जोड़ने या हटाने में त्रुटि";
            if (fa.equals("شما قبلاً برای این تجربه قلب گذاشته‌اید؛ هر تجربه فقط یک واکنش دارد.")) return "आप इस अनुभव पर पहले ही दिल दे चुके हैं; हर अनुभव पर केवल एक प्रतिक्रिया दी जा सकती है।";
            if (fa.equals("خطا در ثبت یا برداشتن لایک")) return "पसंद जोड़ने या हटाने में त्रुटि";
            if (fa.equals("برای ذخیره ویدیو وارد حساب شوید")) return "वीडियो सहेजने के लिए लॉग इन करें";
            if (fa.equals("در حال آماده‌سازی ذخیره ویدیو…")) return "वीडियो सहेजने के लिए तैयार हो रहा है…";
            if (fa.equals("ویدیو در پوشه Movies/iNtaj ذخیره شد")) return "वीडियो Movies/iNtaj फ़ोल्डर में सहेजा गया";
            if (fa.equals("دریافت توکن برای ذخیره ویدیو ناموفق بود")) return "वीडियो सहेजने के लिए टोकन प्राप्त नहीं हो सका";
            if (fa.equals("عملیات دنبال‌کردن انجام نشد؛ قوانین فایربیس را بررسی کنید.")) return "फ़ॉलो करने की प्रक्रिया पूरी नहीं हुई; Firebase नियम जाँचें।";
            if (fa.equals("وضعیت دنبال‌کردن دریافت نشد.")) return "फ़ॉलो स्थिति प्राप्त नहीं हो सकी।";
        }
        if ("ar".equals(lang)) {
            if (fa.equals("داستان متنی")) return "قصة نصية";
            if (fa.equals("انتخاب عکس")) return "اختيار صورة";
            if (fa.equals("انتخاب ویدیو")) return "اختيار فيديو";
            if (fa.equals("متن داستان خالی یا بیش از حد طولانی است.")) return "نص القصة فارغ أو طويل جداً.";
            if (fa.equals("توضیح کوتاه (اختیاری)")) return "وصف قصير (اختياري)";
            if (fa.equals("در حال آماده‌سازی و انتشار داستان…")) return "جارٍ إعداد القصة ونشرها…";
            if (fa.equals("برای انتشار داستان ابتدا وارد حساب شوید.")) return "يرجى تسجيل الدخول قبل نشر القصة.";
            if (fa.equals("انتشار داستان ناموفق بود: ")) return "تعذّر نشر القصة: ";
            if (fa.equals("فقط ویدیوی MP4 مجاز است.")) return "يُسمح فقط بمقاطع MP4.";
            if (fa.equals("حجم ویدیو باید حداکثر ۲۰ مگابایت باشد.")) return "يجب ألا يتجاوز حجم الفيديو ٢٠ ميغابايت.";
            if (fa.equals("مدت ویدیو قابل تشخیص نیست.")) return "تعذّر تحديد مدة الفيديو.";
            if (fa.equals("مدت ویدیو باید حداکثر ۶۰ ثانیه باشد.")) return "يجب ألا تتجاوز مدة الفيديو ٦٠ ثانية.";
            if (fa.equals("مسیر ویدیو در اطلاعات پست موجود نیست.")) return "مسار الفيديو غير موجود في معلومات المنشور.";
            if (fa.equals("برای دیدن ویدیو وارد حساب شوید.")) return "يرجى تسجيل الدخول لمشاهدة الفيديو.";
            if (fa.equals("توکن ورود دریافت نشد.")) return "لم يتم استلام رمز تسجيل الدخول.";
            if (fa.equals("پخش ویدیو ممکن نشد: ")) return "تعذّر تشغيل الفيديو: ";
            if (fa.equals("دریافت توکن Firebase ناموفق بود.")) return "تعذّر الحصول على رمز Firebase.";
            if (fa.equals("متن داستان خالی است.")) return "نص القصة فارغ.";
            if (fa.equals("حداکثر طول داستان ۲۰۰۰ حرف است.")) return "الحد الأقصى لنص القصة ٢٠٠٠ حرف.";
            if (fa.equals("در حال انتشار داستان…")) return "جارٍ نشر القصة…";
            if (fa.equals("زمان این داستان تمام شده است.")) return "انتهت مدة هذه القصة.";
            if (fa.equals("پخش ویدیو ممکن نشد.")) return "تعذّر تشغيل الفيديو.";
            if (fa.equals("داستان")) return "قصة";
            if (fa.equals("در حال دریافت واکنش‌ها…")) return "جارٍ تحميل التفاعلات…";
            if (fa.equals("واکنش‌های داستان")) return "تفاعلات القصة";
            if (fa.equals("قلب‌ها")) return "القلوب";
            if (fa.equals("لایک‌ها")) return "الإعجابات";
            if (fa.equals("همدردی‌ها")) return "التعاطف";
            if (fa.equals("کاربر iNtaj")) return "مستخدم iNtaj";
            if (fa.equals("هنوز واکنشی ثبت نشده است.")) return "لم يتم تسجيل أي تفاعل بعد.";
            if (fa.equals("دریافت فهرست واکنش‌ها ناموفق بود: ")) return "تعذّر تحميل قائمة التفاعلات: ";
            if (fa.equals("برای واکنش دادن ابتدا وارد حساب شوید.")) return "يرجى تسجيل الدخول أولاً للتفاعل.";
            if (fa.equals("ارسال واکنش انجام نشد؛ دسترسی داستان را بررسی کنید.")) return "تعذّر إرسال التفاعل؛ تحقق من أذونات القصة.";
            if (fa.equals("ویرایش داستان")) return "تعديل القصة";
            if (fa.equals("داستان ویرایش شد.")) return "تم تعديل القصة.";
            if (fa.equals("ویرایش داستان ناموفق بود: ")) return "تعذّر تعديل القصة: ";
            if (fa.equals("حذف داستان")) return "حذف القصة";
            if (fa.equals("آیا از حذف این داستان مطمئن هستید؟")) return "هل أنت متأكد من حذف هذه القصة؟";
            if (fa.equals("در حال حذف داستان…")) return "جارٍ حذف القصة…";
            if (fa.equals("داستان حذف شد.")) return "تم حذف القصة.";
            if (fa.equals("حذف داستان ناموفق بود: ")) return "تعذّر حذف القصة: ";
            if (fa.equals("انتشار تجربه")) return "نشر تجربة";
            if (fa.equals("تجربه‌ای برای شریک‌سازی داری؟")) return "هل لديك تجربة لمشاركتها؟";
            if (fa.equals("انتشار تجربه جدید")) return "نشر تجربة جديدة";
            if (fa.equals("افزودن عکس یا ویدیو به تجربه")) return "إضافة صورة أو فيديو إلى التجربة";
            if (fa.equals("▧  انتخاب عکس")) return "▧  اختيار صورة";
            if (fa.equals("▶  ویدیو ۶۰ ثانیه‌ای")) return "▶  فيديو لمدة ٦٠ ثانية";
            if (fa.equals("🚀  انتشار تجربه")) return "🚀  نشر التجربة";
            if (fa.equals("انتخاب ویدیوی تجربه")) return "اختيار فيديو التجربة";
            if (fa.equals("در حال انتشار تجربه…")) return "جارٍ نشر التجربة…";
            if (fa.equals("⏳ در حال بارگذاری ویدیو...")) return "⏳ جارٍ رفع الفيديو...";
            if (fa.equals("بارگذاری ویدیو ناموفق بود: ")) return "فشل رفع الفيديو: ";
            if (fa.equals("عکس یا ویدیو انتخاب نشده است")) return "لم يتم اختيار صورة أو فيديو";
            if (fa.equals("ویدیو انتخاب شد؛ هنگام انتشار بارگذاری می‌شود")) return "تم اختيار الفيديو؛ سيتم رفعه عند النشر";
            if (fa.equals("ذخیره ویدیو")) return "حفظ الفيديو";
            if (fa.equals("روشن یا خاموش کردن صدا")) return "تشغيل الصوت أو إيقافه";
            if (fa.equals("آیا می‌خواهید این ویدیو در گوشی ذخیره شود؟")) return "هل تريد حفظ هذا الفيديو على هاتفك؟";
            if (fa.equals("ذخیره کن")) return "حفظ";
            if (fa.equals("ذخیره این ویدیوی قدیمی پشتیبانی نمی‌شود")) return "لا يدعم حفظ هذا الفيديو القديم";
            if (fa.equals("پخش ویدیو ممکن نشد؛ اتصال یا فرمت فایل را بررسی کنید.")) return "تعذّر تشغيل الفيديو؛ تحقق من الاتصال أو تنسيق الملف.";
            if (fa.equals("لایک")) return "إعجاب";
            if (fa.equals("قلب")) return "قلب";
            if (fa.equals("در حال حذف تجربه…")) return "جارٍ حذف التجربة…";
            if (fa.equals("شما قبلاً این تجربه را لایک کرده‌اید؛ هر تجربه فقط یک واکنش دارد.")) return "لقد أعجبت بهذه التجربة مسبقاً؛ يُسمح بتفاعل واحد فقط لكل تجربة.";
            if (fa.equals("خطا در ثبت یا برداشتن قلب")) return "حدث خطأ أثناء إضافة القلب أو إزالته";
            if (fa.equals("شما قبلاً برای این تجربه قلب گذاشته‌اید؛ هر تجربه فقط یک واکنش دارد.")) return "لقد وضعت قلباً لهذه التجربة مسبقاً؛ يُسمح بتفاعل واحد فقط لكل تجربة.";
            if (fa.equals("خطا در ثبت یا برداشتن لایک")) return "حدث خطأ أثناء إضافة الإعجاب أو إزالته";
            if (fa.equals("برای ذخیره ویدیو وارد حساب شوید")) return "يرجى تسجيل الدخول لحفظ الفيديو";
            if (fa.equals("در حال آماده‌سازی ذخیره ویدیو…")) return "جارٍ تجهيز الفيديو للحفظ…";
            if (fa.equals("ویدیو در پوشه Movies/iNtaj ذخیره شد")) return "تم حفظ الفيديو في مجلد Movies/iNtaj";
            if (fa.equals("دریافت توکن برای ذخیره ویدیو ناموفق بود")) return "تعذّر الحصول على الرمز لحفظ الفيديو";
            if (fa.equals("عملیات دنبال‌کردن انجام نشد؛ قوانین فایربیس را بررسی کنید.")) return "تعذّر تنفيذ المتابعة؛ تحقق من قواعد Firebase.";
            if (fa.equals("وضعیت دنبال‌کردن دریافت نشد.")) return "تعذّر جلب حالة المتابعة.";
        }
        return fa;
    }
    // ================================
    // اندازه
    // ================================
    private int dp(int value) {
        return (int) (
                value *
                        getResources()
                                .getDisplayMetrics()
                                .density
        );
    }
    // پالت مرکزی رنگ؛ تمام اجزای این صفحه از ThemeManager پیروی می‌کنند.
    private int pageBackgroundColor() {
        return ThemeManager.getBackgroundColor(this);
    }
    private int cardSurfaceColor() {
        return ThemeManager.getSurfaceColor(this);
    }
    private int primaryTextColor() {
        return ThemeManager.getTextColor(this);
    }
    private int secondaryTextColor() {
        return ThemeManager.getNormalTextColor(this);
    }
    private int themeBorderColor() {
        return ThemeManager.getBorderColor(this);
    }
    private int themeAccentColor() {
        return ThemeManager.getThemeColor(this);
    }
    private boolean isDarkThemePalette() {
        return ThemeManager.isNightMode(this);
    }
    private void applyExperienceSystemBars() {
        boolean dark = isDarkThemePalette();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(pageBackgroundColor());
            getWindow().setNavigationBarColor(pageBackgroundColor());
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            int flags = getWindow().getDecorView().getSystemUiVisibility();
            if (!dark) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            } else {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
    }
    @Override
    protected void onResume() {
        super.onResume();
        if (!profileSyncReceiverRegistered) {
            IntentFilter filter = new IntentFilter("com.tajro.app.PROFILE_UPDATED");
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(profileSyncReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(profileSyncReceiver, filter);
            profileSyncReceiverRegistered = true;
        }
        // اگر صفحه حساب هنگام توقف این Activity نام/عکس را تغییر داده باشد،
        // با بازگشت کاربر همه پروفایل‌های حاضر در فید دوباره از سرور خوانده می‌شوند.
        for (String activeUserId : new ArrayList<>(activeProfileTargets.keySet())) {
            refreshUserProfileTargets(activeUserId);
        }
        int currentThemeColor = ThemeManager.getThemeColor(this);
boolean currentNightMode = ThemeManager.isNightMode(this);
if (appliedThemeColor != currentThemeColor ||
        appliedNightMode != currentNightMode) {
    recreate();
  } 
}
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        appliedThemeColor = ThemeManager.getThemeColor(this);
        appliedNightMode = ThemeManager.isNightMode(this);
        applyExperienceSystemBars();
        auth = FirebaseAuth.getInstance();
        // صفحه تجربه‌ها فقط برای کاربران واردشده قابل دسترسی است.
        if (auth.getCurrentUser() == null) {
            Intent intent = new Intent(ExperienceListActivity.this, AccountActivity.class);
            // پس از ورود موفق، مستقیم به بخش تجربه‌ها برگردد.
            intent.putExtra("open_after_login", "experiences");
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
            return;
        }
        db = FirebaseFirestore.getInstance();
        // نوار بالایی ثابت؛ فقط این بخش هنگام پیمایش در جای خود می‌ماند.
        LinearLayout pageRoot = new LinearLayout(this);
        pageRoot.setOrientation(LinearLayout.VERTICAL);
        pageRoot.setBackgroundColor(pageBackgroundColor());
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        header.setPadding(dp(12), dp(5), dp(12), dp(5));
        GradientDrawable headerBackground = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{
                        Color.rgb(10, 28, 72),
                        Color.rgb(17, 52, 105),
                        Color.rgb(12, 73, 101)
                });
        headerBackground.setCornerRadius(dp(18));
        headerBackground.setStroke(dp(1), Color.rgb(190, 159, 82));
        header.setBackground(headerBackground);
        header.setElevation(dp(3));
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(62));
        headerParams.setMargins(dp(12), dp(8), dp(12), dp(2));
        pageRoot.addView(header, headerParams);
        TextView settingsIcon = new TextView(this);
        settingsIcon.setText("⚙");
        settingsIcon.setTextSize(19);
        settingsIcon.setTextColor(Color.WHITE);
        settingsIcon.setGravity(Gravity.CENTER);
        GradientDrawable settingsIconBg = new GradientDrawable();
        settingsIconBg.setShape(GradientDrawable.OVAL);
        settingsIconBg.setColor(Color.argb(48, 255, 255, 255));
        settingsIconBg.setStroke(dp(1), Color.argb(145, 255, 255, 255));
        settingsIcon.setBackground(settingsIconBg);
        settingsIcon.setContentDescription(text("تنظیمات"));
        header.addView(settingsIcon, new LinearLayout.LayoutParams(dp(42), dp(42)));
        settingsIcon.setOnClickListener(v -> showExperienceSettingsPanel());
        TextView title = new TextView(this);
        title.setText(text("تجربه‌ها"));
        title.setTextSize(21);
        title.setTextColor(Color.WHITE);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        title.setSingleLine(true);
        title.setLetterSpacing(0.01f);
        header.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        TextView chatIcon = new TextView(this);
        chatIcon.setText("💬");
        chatIcon.setTextSize(18);
        chatIcon.setGravity(Gravity.CENTER);
        chatIcon.setTextColor(Color.WHITE);
        GradientDrawable chatIconBg = new GradientDrawable();
        chatIconBg.setShape(GradientDrawable.OVAL);
        chatIconBg.setColor(Color.argb(48, 255, 255, 255));
        chatIconBg.setStroke(dp(1), Color.argb(145, 255, 255, 255));
        chatIcon.setBackground(chatIconBg);
        chatIcon.setContentDescription(text("چت خصوصی"));
        header.addView(chatIcon, new LinearLayout.LayoutParams(dp(42), dp(42)));
        chatIcon.setOnClickListener(v -> {
            Intent chatIntent = new Intent(ExperienceListActivity.this, ChatActivity.class);
            startActivity(chatIntent);
        });
        // سربرگ محتوایی فید (انتشار، استوری، دوستان و پروفایل) به‌عنوان آیتم اول RecyclerView.
        // خود پست‌ها جداگانه و به‌شکل بازیافت‌پذیر نمایش داده می‌شوند.
        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(14), dp(10), dp(14), dp(12));
        layout.setBackgroundColor(pageBackgroundColor());
        layout.addView(buildPublishEntryButton());
        layout.addView(buildSectionHeading(text("داستان‌ها"), "✨"));
        HorizontalScrollView storiesScroller = new HorizontalScrollView(this);
        storiesScroller.setHorizontalScrollBarEnabled(false);
        storiesScroller.setClipToPadding(false);
        storiesScroller.setClipChildren(false);
        storiesScroller.setPadding(dp(4), 0, dp(4), 0);
        storiesLayout = new LinearLayout(this);
        storiesLayout.setOrientation(LinearLayout.HORIZONTAL);
        storiesLayout.setPadding(0, dp(4), 0, dp(8));
        storiesLayout.setClipToPadding(false);
        storiesLayout.setClipChildren(false);
        storiesScroller.addView(storiesLayout);
        layout.addView(storiesScroller);
        layout.addView(buildSectionHeading("دوستان", "👥"));
        HorizontalScrollView friendsScroller = new HorizontalScrollView(this);
        friendsScroller.setHorizontalScrollBarEnabled(false);
        friendsLayout = new LinearLayout(this);
        friendsLayout.setOrientation(LinearLayout.HORIZONTAL);
        friendsLayout.setPadding(0, dp(4), 0, dp(8));
        friendsScroller.addView(friendsLayout);
        layout.addView(friendsScroller);
        layout.addView(buildMyProfileHeader());
        pullRefreshIndicator = new TextView(this);
        pullRefreshIndicator.setText(text("↓ برای تازه‌سازی، صفحه را پایین بکشید"));
        pullRefreshIndicator.setTextSize(13);
        pullRefreshIndicator.setTextColor(themeAccentColor());
        pullRefreshIndicator.setGravity(Gravity.CENTER);
        pullRefreshIndicator.setPadding(dp(8), dp(9), dp(8), dp(9));
        pullRefreshIndicator.setVisibility(View.GONE);
        layout.addView(pullRefreshIndicator, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        feedHeaderView = layout;
        feedRecyclerView = new RecyclerView(this);
        feedRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        feedRecyclerView.setHasFixedSize(false);
        feedRecyclerView.setItemAnimator(null);
        feedRecyclerView.setItemViewCacheSize(4);
        feedRecyclerView.setClipToPadding(false);
        feedRecyclerView.setPadding(0, 0, 0, dp(20));
        feedAdapter = new ExperienceFeedAdapter();
        feedRecyclerView.setAdapter(feedAdapter);
        pageRoot.addView(feedRecyclerView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        // بارگذاری خودکار صفحه بعدی بر اساس آخرین آیتم قابل مشاهده در RecyclerView.
        feedRecyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                RecyclerView.LayoutManager manager = recyclerView.getLayoutManager();
                if (manager instanceof LinearLayoutManager) {
                    LinearLayoutManager linear = (LinearLayoutManager) manager;
                    int lastVisible = linear.findLastVisibleItemPosition();
                    int total = feedAdapter == null ? 0 : feedAdapter.getItemCount();
                    if (hasMoreExperiences && !isLoadingMoreExperiences
                            && total > 0 && lastVisible >= total - 4) {
                        loadMoreExperiences();
                    }
                }
                VideoView playingVideo = activeExperienceVideo;
                if (playingVideo != null && playingVideo.isPlaying()
                        && !isExperienceVideoMostlyVisible(playingVideo)) {
                    stopActiveExperienceVideo();
                }
                tryAutoStartFirstVisibleExperienceVideo();
            }
        });
        setContentView(pageRoot);
        // Pull-to-refresh با حفظ رفتار قبلی، بر اساس موقعیت RecyclerView.
        feedRecyclerView.setOnTouchListener((view, event) -> {
            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    pullStartY = event.getY();
                    pullGestureStarted = !feedRecyclerView.canScrollVertically(-1);
                    break;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (pullGestureStarted && !feedRecyclerView.canScrollVertically(-1)) {
                        float distance = event.getY() - pullStartY;
                        if (distance > dp(35) && !isPullRefreshing) {
                            pullRefreshIndicator.setVisibility(View.VISIBLE);
                            pullRefreshIndicator.setText(text("↓ رها کنید تا تازه‌سازی شود"));
                        }
                    }
                    break;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    if (pullGestureStarted && !feedRecyclerView.canScrollVertically(-1)) {
                        float distance = event.getY() - pullStartY;
                        if (distance >= dp(85) && !isPullRefreshing) {
                            isPullRefreshing = true;
                            pullRefreshIndicator.setVisibility(View.VISIBLE);
                            pullRefreshIndicator.setText(text("در حال تازه‌سازی داستان‌ها، دوستان و تجربه‌ها..."));
                            refreshAllSections();
                        } else {
                            pullRefreshIndicator.setVisibility(View.GONE);
                        }
                    }
                    pullGestureStarted = false;
                    break;
            }
            return false;
        });
        loadExperiences();
        loadStories();
        loadFriends();
    }
    // پنل تنظیمات سبک که بدون ترک صفحه تجربه‌ها باز می‌شود.
    private void showExperienceSettingsPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(14), dp(14), dp(10));
        panel.setBackgroundColor(cardSurfaceColor());
        TextView heading = new TextView(this);
        heading.setText("⚙  " + text("تنظیمات تجربه‌ها"));
        heading.setTextSize(17);
        heading.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        heading.setTextColor(primaryTextColor());
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setPadding(dp(4), dp(2), dp(4), dp(9));
        panel.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog settingsDialog = new AlertDialog.Builder(this).setView(panel).create();
        View refreshItem = createSettingsPanelItem("⟳", text("تازه‌سازی تجربه‌ها"),
                text("بارگذاری دوباره پست‌ها، داستان‌ها و دوستان"));
        LinearLayout.LayoutParams refreshParams = new LinearLayout.LayoutParams(-1, dp(60));
        refreshParams.bottomMargin = dp(10);
        panel.addView(refreshItem, refreshParams);
        View savedItem = createSettingsPanelItem("🔖", text("تجربه‌های ذخیره‌شده"),
                text("مشاهده تجربه‌هایی که برای بعد ذخیره کرده‌اید"));
        LinearLayout.LayoutParams savedParams = new LinearLayout.LayoutParams(-1, dp(60));
        savedParams.bottomMargin = dp(10);
        panel.addView(savedItem, savedParams);
        savedItem.setOnClickListener(v -> {
            settingsDialog.dismiss();
            showSavedExperiences();
        });
        refreshItem.setOnClickListener(v -> {
            settingsDialog.dismiss();
            if (!refreshBatchActive) {
                isPullRefreshing = true;
                if (pullRefreshIndicator != null) {
                    pullRefreshIndicator.setVisibility(View.VISIBLE);
                    pullRefreshIndicator.setText(text("در حال تازه‌سازی..."));
                }
                refreshAllSections();
            }
        });
        // پروفایل از این پنل حذف شده؛ دسترسی آن در خود صفحه تجربه‌ها موجود است.
        View accountItem = createSettingsPanelItem("⚙", text("حساب و تنظیمات حساب"),
                text("مدیریت اطلاعات، ورود و تنظیمات حساب کاربری"));
        panel.addView(accountItem, new LinearLayout.LayoutParams(-1, dp(60)));
        accountItem.setOnClickListener(v -> {
            settingsDialog.dismiss();
            startActivity(new Intent(ExperienceListActivity.this, AccountActivity.class));
        });
        settingsDialog.setButton(AlertDialog.BUTTON_NEGATIVE, text("بستن"),
                (dialog, which) -> dialog.dismiss());
        settingsDialog.show();
        if (settingsDialog.getWindow() != null) {
            settingsDialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            settingsDialog.getWindow().setLayout(
                    Math.min(getResources().getDisplayMetrics().widthPixels - dp(36), dp(380)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }
    private View createSettingsPanelItem(String icon, String title, String subtitle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable rowBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{cardSurfaceColor(), cardSurfaceColor()});
        rowBg.setCornerRadius(dp(14));
        rowBg.setStroke(dp(1), themeBorderColor());
        row.setBackground(rowBg);
        row.setElevation(dp(1));
        row.setClickable(true);
        row.setFocusable(true);
        TextView iconView = new TextView(this);
        iconView.setText(icon);
        iconView.setTextSize(19);
        iconView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        iconView.setTextColor(themeAccentColor());
        iconView.setGravity(Gravity.CENTER);
        GradientDrawable iconBg = new GradientDrawable();
        iconBg.setColor(cardSurfaceColor());
        iconBg.setCornerRadius(dp(11));
        iconView.setBackground(iconBg);
        row.addView(iconView, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(8), 0, 0, 0);
        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(13);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleView.setTextColor(primaryTextColor());
        labels.addView(titleView);
        TextView subtitleView = new TextView(this);
        subtitleView.setText(subtitle);
        subtitleView.setTextSize(10);
        subtitleView.setTextColor(secondaryTextColor());
        subtitleView.setPadding(0, dp(2), 0, 0);
        labels.addView(subtitleView);
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextSize(22);
        arrow.setTypeface(Typeface.DEFAULT_BOLD);
        arrow.setTextColor(secondaryTextColor());
        arrow.setGravity(Gravity.CENTER);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(26), dp(42)));
        return row;
    }
    private View buildSectionHeading(String titleText, String emoji) {
        LinearLayout heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setPadding(dp(4), dp(12), dp(4), dp(3));
        TextView title = new TextView(this);
        title.setText(emoji + "  " + text(titleText));
        title.setTextSize(17);
        title.setTextColor(primaryTextColor());
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        if ("دوستان".equals(titleText)) {
            friendsCountView = new TextView(this);
            friendsCountView.setText("(0)");
            friendsCountView.setTextSize(13);
            friendsCountView.setTextColor(secondaryTextColor());
            friendsCountView.setGravity(Gravity.CENTER);
            heading.addView(friendsCountView);
        }
        return heading;
    }
    private void refreshAllSections() {
        if (refreshBatchActive) return;
        refreshBatchActive = true;
        refreshTasksRemaining = 3;
        loadExperiences();
        loadStories();
        loadFriends();
    }
    private void finishRefreshTask() {
        if (!refreshBatchActive) return;
        refreshTasksRemaining--;
        if (refreshTasksRemaining <= 0) {
            refreshBatchActive = false;
            isPullRefreshing = false;
            if (pullRefreshIndicator != null) pullRefreshIndicator.setVisibility(View.GONE);
        }
    }
    private void loadStories() {
        if (storiesLayout == null) return;
        storiesLayout.removeAllViews();
        addStoryCreateTile();
        Timestamp now = Timestamp.now();
        db.collection("stories").whereGreaterThan("expiresAt", now)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (storiesLayout == null) return;
                    List<DocumentSnapshot> active = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        Timestamp expiry = doc.getTimestamp("expiresAt");
                        if (expiry != null && expiry.toDate().after(new Date())) active.add(doc);
                    }
                    Collections.sort(active, (a, b) -> {
                        Timestamp ta = a.getTimestamp("createdAt");
                        Timestamp tb = b.getTimestamp("createdAt");
                        long va = ta == null ? 0L : ta.toDate().getTime();
                        long vb = tb == null ? 0L : tb.toDate().getTime();
                        return Long.compare(vb, va);
                    });
                    for (DocumentSnapshot story : active) addStoryTile(story);
                    finishRefreshTask();
                })
                .addOnFailureListener(error -> {
                    // در حالت آفلاین، نسخه کش‌شده داستان‌ها نیز نمایش داده شود.
                    db.collection("stories").whereGreaterThan("expiresAt", Timestamp.now())
                            .get(Source.CACHE)
                            .addOnSuccessListener(cached -> {
                                if (storiesLayout != null) {
                                    for (DocumentSnapshot story : cached.getDocuments()) {
                                        Timestamp expiry = story.getTimestamp("expiresAt");
                                        if (expiry != null && expiry.toDate().after(new Date())) addStoryTile(story);
                                    }
                                }
                                finishRefreshTask();
                            })
                            .addOnFailureListener(e -> finishRefreshTask());
                });
    }
    private void addStoryCreateTile() {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(4), dp(4), dp(4), dp(4));
        FrameLayout circleFrame = new FrameLayout(this);
        GradientDrawable ring = new GradientDrawable();
        ring.setColor(cardSurfaceColor());
        ring.setShape(GradientDrawable.OVAL);
        ring.setStroke(dp(3), Color.rgb(24, 142, 155));
        circleFrame.setBackground(ring);
        TextView plus = new TextView(this);
        plus.setText("＋");
        plus.setTextSize(34);
        plus.setTextColor(themeAccentColor());
        plus.setGravity(Gravity.CENTER);
        circleFrame.addView(plus, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        TextView plusBadge = new TextView(this);
        plusBadge.setText("+");
        plusBadge.setTextSize(13);
        plusBadge.setTextColor(Color.WHITE);
        plusBadge.setGravity(Gravity.CENTER);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(Color.rgb(28, 176, 104));
        badgeBg.setShape(GradientDrawable.OVAL);
        badgeBg.setStroke(dp(2), Color.WHITE);
        plusBadge.setBackground(badgeBg);
        FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(
                dp(23), dp(23), Gravity.BOTTOM | Gravity.RIGHT);
        circleFrame.addView(plusBadge, badgeParams);
        tile.addView(circleFrame, new LinearLayout.LayoutParams(dp(68), dp(68)));
        TextView label = new TextView(this);
        label.setText(text("داستان من"));
        label.setTextSize(11);
        label.setTextColor(primaryTextColor());
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        tile.addView(label);
        tile.setOnClickListener(v -> showCreateStoryDialog());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(80), dp(94));
        lp.setMargins(dp(3), 0, dp(3), 0);
        storiesLayout.addView(tile, lp);
    }
    private void addStoryTile(DocumentSnapshot story) {
        String uid = story.getString("userId");
        String storyText = firstNonEmpty(story.getString("text"),
                "video".equals(story.getString("mediaType")) ? "داستان ویدیویی" : "داستان تصویری");
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(4), dp(4), dp(4), dp(4));
        FrameLayout avatarFrame = new FrameLayout(this);
        GradientDrawable ring = new GradientDrawable();
        ring.setColor(cardSurfaceColor());
        ring.setShape(GradientDrawable.OVAL);
        ring.setStroke(dp(3), Color.rgb(220, 72, 111));
        avatarFrame.setBackground(ring);
        avatarFrame.setPadding(dp(3), dp(3), dp(3), dp(3));
        ImageView avatar = new ImageView(this);
        avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable avatarBg = new GradientDrawable();
        avatarBg.setColor(cardSurfaceColor());
        avatarBg.setShape(GradientDrawable.OVAL);
        avatar.setBackground(avatarBg);
        avatar.setClipToOutline(true);
        FrameLayout.LayoutParams avatarParams = new FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER);
        avatarFrame.addView(avatar, avatarParams);
        TextView fallback = new TextView(this);
        fallback.setText("✦");
        fallback.setTextSize(24);
        fallback.setTextColor(Color.WHITE);
        fallback.setGravity(Gravity.CENTER);
        avatarFrame.addView(fallback, avatarParams);
        View onlineDot = makeOnlineDot(false);
        FrameLayout.LayoutParams dotParams = new FrameLayout.LayoutParams(dp(13), dp(13), Gravity.BOTTOM | Gravity.RIGHT);
        dotParams.setMargins(0, 0, dp(1), dp(1));
        avatarFrame.addView(onlineDot, dotParams);
        tile.addView(avatarFrame, new LinearLayout.LayoutParams(dp(68), dp(68)));
        TextView authorName = new TextView(this);
        authorName.setText(text("کاربر"));
        authorName.setTextColor(primaryTextColor());
        authorName.setTextSize(10);
        authorName.setGravity(Gravity.CENTER);
        authorName.setMaxLines(1);
        authorName.setMaxWidth(dp(76));
        tile.addView(authorName);
        tile.setOnClickListener(v -> showStory(story));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(80), dp(94));
        lp.setMargins(dp(3), 0, dp(3), 0);
        storiesLayout.addView(tile, lp);
        if (uid != null && !uid.isEmpty()) {
            db.collection("users").document(uid).get().addOnSuccessListener(user -> {
                String name = firstNonEmpty(user.getString("name"), user.getString("username"), user.getString("displayName"), "کاربر");
                String photo = firstNonEmpty(user.getString("photoUrl"), user.getString("profilePhoto"), user.getString("profilePhotoUrl"), user.getString("photo"), "");
                authorName.setText(name);
                if (!photo.isEmpty()) { fallback.setVisibility(View.GONE); loadProfileImage(photo, avatar); }
                boolean online = isUserRecentlyOnline(user);
                setOnlineDot(onlineDot, online);
                tile.setContentDescription(name + "، " + storyText);
            });
        }
    }
    private View makeOnlineDot(boolean online) {
        View dot = new View(this);
        setOnlineDot(dot, online);
        return dot;
    }
    private void setOnlineDot(View dot, boolean online) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(online ? Color.rgb(35, 190, 91) : Color.rgb(150, 160, 165));
        shape.setStroke(dp(2), Color.WHITE);
        dot.setBackground(shape);
    }
    private void showCreateStoryDialog() {
        final String[] choices = {
                text("داستان متنی"),
                text("انتخاب عکس"),
                text("انتخاب ویدیو")
        };
        new AlertDialog.Builder(this)
                .setTitle(text("داستان جدید"))
                .setItems(choices, (dialog, which) -> {
                    if (which == 0) {
                        showTextStoryComposer();
                    } else {
                        openStoryMediaPicker(which == 1 ? "image" : "video");
                    }
                })
                .setNegativeButton(text("لغو"), null)
                .show();
    }
    private void showTextStoryComposer() {
        EditText input = new EditText(this);
        input.setHint(text("داستان کوتاه خود را بنویسید..."));
        input.setMinLines(3);
        input.setMaxLines(6);
        input.setGravity(Gravity.TOP | Gravity.RIGHT);
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        new AlertDialog.Builder(this)
                .setTitle(text("داستان جدید"))
                .setView(input)
                .setNegativeButton(text("لغو"), null)
                .setPositiveButton(text("انتشار"), (dialog, which) -> {
                    String value = input.getText().toString().trim();
                    if (value.isEmpty() || value.length() > 2000) {
                        Toast.makeText(this, text("متن داستان خالی یا بیش از حد طولانی است."), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    publishTextStory(value);
                }).show();
    }
    private void openStoryMediaPicker(String type) {
        selectedStoryMediaType = type;
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType(type.equals("image") ? "image/*" : "video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(intent,
                    text(type.equals("image") ? "انتخاب عکس داستان" : "انتخاب ویدیوی داستان")),
                    REQUEST_PICK_STORY_MEDIA);
        } catch (Exception e) {
            Toast.makeText(this, text("باز کردن گالری ممکن نشد"), Toast.LENGTH_SHORT).show();
        }
    }
    private void showStoryMediaCaptionDialog(Uri uri, String mediaType) {
        EditText caption = new EditText(this);
        caption.setHint(text("توضیح کوتاه (اختیاری)"));
        caption.setMinLines(2);
        caption.setMaxLines(4);
        caption.setGravity(Gravity.TOP | Gravity.RIGHT);
        new AlertDialog.Builder(this)
                .setTitle(text(mediaType.equals("image") ? "انتشار داستان تصویری" : "انتشار داستان ویدیویی"))
                .setView(caption)
                .setNegativeButton(text("لغو"), null)
                .setPositiveButton(text("انتشار"), (d, w) ->
                        publishMediaStory(uri, mediaType, caption.getText().toString().trim()))
                .show();
    }
    private void publishMediaStory(Uri uri, String mediaType, String caption) {
        showOperationProgress(text("در حال آماده‌سازی و انتشار داستان…"));
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            dismissOperationProgress();
            Toast.makeText(this, text("برای انتشار داستان ابتدا وارد حساب شوید."), Toast.LENGTH_SHORT).show();
            return;
        }
        if ("image".equals(mediaType)) {
            uploadExperienceImage(uri, new ImageUploadCallback() {
                @Override public void onSuccess(String mediaUrl) {
                    saveMediaStory(user.getUid(), caption, "image", mediaUrl, null, 0, 0);
                }
                @Override public void onError(String error) {
                    dismissOperationProgress();
                    Toast.makeText(ExperienceListActivity.this,
                            text("بارگذاری عکس ناموفق بود: ") + error, Toast.LENGTH_LONG).show();
                }
            });
        } else {
            uploadStoryVideo(uri, new VideoUploadCallback() {
                @Override public void onSuccess(String mediaUrl, String path, long size, int duration) {
                    saveMediaStory(user.getUid(), caption, "video", mediaUrl, path, size, duration);
                }
                @Override public void onError(String error) {
                    dismissOperationProgress();
                    Toast.makeText(ExperienceListActivity.this, error, Toast.LENGTH_LONG).show();
                }
            });
        }
    }
    /** جزئیات دقیق خطای Firestore را برای عیب‌یابی ثبت و نمایش می‌دهد. */
    private String describeFirestoreFailure(String operation, Exception error) {
        String details = error == null || error.getMessage() == null
                ? "خطای نامشخص" : error.getMessage();
        if (error instanceof com.google.firebase.firestore.FirebaseFirestoreException) {
            com.google.firebase.firestore.FirebaseFirestoreException firestoreError =
                    (com.google.firebase.firestore.FirebaseFirestoreException) error;
            details = "کد Firestore: " + firestoreError.getCode().name()
                    + " | " + details;
        } else if (error != null) {
            details = error.getClass().getSimpleName() + " | " + details;
        }
        Log.e("ExperiencePublish", operation + " failed: " + details, error);
        return details;
    }
    private void saveMediaStory(String uid, String caption, String mediaType,
                                String mediaUrl, String videoPath, long size, int duration) {
        Map<String, Object> story = new HashMap<>();
        story.put("userId", uid);
        story.put("text", caption == null ? "" : caption);
        story.put("mediaType", mediaType);
        // طبق Firestore Rules، mediaUrl فقط برای عکس مجاز است؛ ویدیوی خصوصی فقط path دارد.
        if ("image".equals(mediaType) && mediaUrl != null && !mediaUrl.trim().isEmpty()) {
            story.put("mediaUrl", mediaUrl);
        }
        story.put("createdAt", FieldValue.serverTimestamp());
        story.put("expiresAt", new Timestamp(new Date(
                System.currentTimeMillis() + 23L * 60L * 60L * 1000L + 50L * 60L * 1000L)));
        if ("video".equals(mediaType)) {
            story.put("videoBucket", "experience_videos");
            story.put("videoPath", videoPath);
            story.put("mediaSizeBytes", size);
            story.put("durationSeconds", duration);
        }
        db.collection("stories").add(story)
                .addOnSuccessListener(ref -> {
                    dismissOperationProgress();
                    Toast.makeText(this, text("داستان منتشر شد."), Toast.LENGTH_SHORT).show();
                    loadStories();
                })
                .addOnFailureListener(e -> {
                    dismissOperationProgress();
                    String details = describeFirestoreFailure("Story publish", e);
                    Toast.makeText(this, text("انتشار داستان ناموفق بود: ") + details,
                            Toast.LENGTH_LONG).show();
                });
    }
    private interface VideoUploadCallback {
        void onSuccess(String publicUrl, String path, long size, int durationSeconds);
        void onError(String error);
    }
    private void uploadStoryVideo(Uri uri, VideoUploadCallback callback) {
        FirebaseUser user = auth.getCurrentUser();
        String selectedMime = getContentResolver().getType(uri);
        if (selectedMime != null && !"video/mp4".equalsIgnoreCase(selectedMime)) {
            callback.onError(text("فقط ویدیوی MP4 مجاز است."));
            return;
        }
        if (user == null) {
            callback.onError(text("برای انتشار داستان ابتدا وارد حساب شوید."));
            return;
        }
        long fileSize = -1;
        try (android.database.Cursor cursor = getContentResolver().query(
                uri, new String[]{android.provider.OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE);
                if (index >= 0 && !cursor.isNull(index)) fileSize = cursor.getLong(index);
            }
        } catch (Exception ignored) { }
        if (fileSize <= 0 || fileSize > MAX_STORY_VIDEO_BYTES) {
            callback.onError(text("حجم ویدیو باید حداکثر ۲۰ مگابایت باشد."));
            return;
        }
        int durationSeconds;
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(this, uri);
            String duration = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION);
            long durationMs = duration == null ? 0 : Long.parseLong(duration);
            durationSeconds = (int) Math.ceil(durationMs / 1000.0);
        } catch (Exception e) {
            callback.onError(text("مدت ویدیو قابل تشخیص نیست."));
            return;
        } finally {
            try { retriever.release(); } catch (Exception ignored) { }
        }
        if (durationSeconds <= 0 || durationSeconds > MAX_STORY_VIDEO_SECONDS) {
            callback.onError(text("مدت ویدیو باید حداکثر ۶۰ ثانیه باشد."));
            return;
        }
        final long checkedSize = fileSize;
        final int checkedDuration = durationSeconds;
        user.getIdToken(false).addOnSuccessListener(tokenResult -> {
            String idToken = tokenResult.getToken();
            if (idToken == null || idToken.isEmpty()) {
                callback.onError(text("توکن ورود دریافت نشد"));
                return;
            }
            new Thread(() -> {
                HttpURLConnection connection = null;
                try {
                    JSONObject request = new JSONObject();
                    request.put("mimeType", "video/mp4");
                    request.put("fileSize", checkedSize);
                    request.put("durationSeconds", checkedDuration);
                    URL functionUrl = new URL(VIDEO_UPLOAD_FUNCTION);
                    connection = (HttpURLConnection) functionUrl.openConnection();
                    connection.setRequestMethod("POST");
                    connection.setDoOutput(true);
                    connection.setConnectTimeout(30000);
                    connection.setReadTimeout(60000);
                    connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
                    connection.setRequestProperty("Authorization", "Bearer " + idToken);
                    connection.setRequestProperty("Content-Type", "application/json");
                    try (OutputStream out = connection.getOutputStream()) {
                        out.write(request.toString().getBytes("UTF-8"));
                    }
                    int code = connection.getResponseCode();
                    InputStream response = code >= 200 && code < 300
                            ? connection.getInputStream() : connection.getErrorStream();
                    StringBuilder responseText = new StringBuilder();
                    if (response != null) {
                        try (BufferedReader reader = new BufferedReader(
                                new InputStreamReader(response, "UTF-8"))) {
                            String line;
                            while ((line = reader.readLine()) != null) responseText.append(line);
                        }
                    }
                    JSONObject result = new JSONObject(responseText.toString());
                    if (code < 200 || code >= 300 || !result.optBoolean("success", false)) {
                        throw new Exception(result.optString("error", "ساخت لینک آپلود ناموفق بود"));
                    }
                    String signedUrl = result.optString("uploadUrl", "");
                    String path = result.optString("path", "");
                    String token = result.optString("token", "");
                    if (signedUrl.isEmpty() || path.isEmpty() || token.isEmpty()) {
                        throw new Exception("اطلاعات لینک آپلود ناقص است");
                    }
                    HttpURLConnection upload = (HttpURLConnection) new URL(signedUrl).openConnection();
                    upload.setRequestMethod("PUT");
                    upload.setDoOutput(true);
                    upload.setConnectTimeout(45000);
                    upload.setReadTimeout(180000);
                    upload.setRequestProperty("Content-Type", "video/mp4");
                    upload.setRequestProperty("x-upsert", "false");
                    // بافر بزرگ‌تر، سربار رفت‌وبرگشت و کپی داده را در آپلود کم می‌کند.
                    upload.setChunkedStreamingMode(64 * 1024);
                    try (InputStream in = getContentResolver().openInputStream(uri);
                         OutputStream out = upload.getOutputStream()) {
                        if (in == null) throw new Exception("فایل ویدیو قابل خواندن نیست");
                        byte[] chunk = new byte[64 * 1024];
                        int count;
                        long total = 0;
                        while ((count = in.read(chunk)) != -1) {
                            total += count;
                            if (total > MAX_STORY_VIDEO_BYTES) {
                                throw new Exception("حجم ویدیو بیشتر از ۲۰ مگابایت است");
                            }
                            out.write(chunk, 0, count);
                        }
                        out.flush();
                    }
                    int uploadCode = upload.getResponseCode();
                    if (uploadCode < 200 || uploadCode >= 300) {
                        throw new Exception("بارگذاری ویدیو ناموفق بود (HTTP " + uploadCode + ")");
                    }
                    upload.disconnect();
                    // باکت خصوصی است؛ URL عمومی نساز. برای پخش، لینک موقت از Edge Function گرفته می‌شود.
                    runOnUiThread(() ->
                            callback.onSuccess("", path, checkedSize, checkedDuration));
                } catch (Exception e) {
                    String message = e.getMessage() == null ? "خطا در آپلود ویدیو" : e.getMessage();
                    runOnUiThread(() -> callback.onError(message));
                } finally {
                    if (connection != null) connection.disconnect();
                }
            }).start();
        }).addOnFailureListener(e -> callback.onError(text("دریافت توکن Firebase ناموفق بود")));
    }
    /** دریافت لینک موقت برای فایل ویدیویی خصوصی؛ فایل دوباره آپلود نمی‌شود. */
    private void loadPrivateExperienceVideo(String videoPath, VideoView videoView) {
        if (videoPath == null || videoPath.trim().isEmpty()) {
            Toast.makeText(this, text("مسیر ویدیو در اطلاعات پست موجود نیست."), Toast.LENGTH_LONG).show();
            return;
        }
        // اگر ویدیو قبلاً کامل دیده/دریافت شده باشد، بدون اینترنت و بدون لینک موقت پخش می‌شود.
        File offlineVideo = getCachedPrivateVideo(videoPath);
        if (offlineVideo != null) {
            videoView.post(() -> {
                if (!isFinishing() && videoView.getParent() != null) {
                    videoView.setVideoPath(offlineVideo.getAbsolutePath());
                    videoView.requestFocus();
                }
            });
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, text("برای دیدن ویدیو وارد حساب شوید."), Toast.LENGTH_LONG).show();
            return;
        }
        currentUser.getIdToken(false).addOnSuccessListener(tokenResult -> {
            String idToken = tokenResult.getToken();
            if (idToken == null || idToken.trim().isEmpty()) {
                Toast.makeText(this, text("توکن ورود دریافت نشد."), Toast.LENGTH_LONG).show();
                return;
            }
            new Thread(() -> {
                HttpURLConnection connection = null;
                try {
                    JSONObject request = new JSONObject();
                    request.put("path", videoPath);
                    connection = (HttpURLConnection) new URL(VIDEO_SIGNED_URL_FUNCTION).openConnection();
                    connection.setRequestMethod("POST");
                    connection.setDoOutput(true);
                    connection.setConnectTimeout(20000);
                    connection.setReadTimeout(30000);
                    connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
                    connection.setRequestProperty("Authorization", "Bearer " + idToken);
                    connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                    try (OutputStream out = connection.getOutputStream()) {
                        out.write(request.toString().getBytes(StandardCharsets.UTF_8));
                    }
                    int code = connection.getResponseCode();
                    InputStream response = code >= 200 && code < 300
                            ? connection.getInputStream() : connection.getErrorStream();
                    StringBuilder responseText = new StringBuilder();
                    if (response != null) {
                        try (BufferedReader reader = new BufferedReader(
                                new InputStreamReader(response, StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = reader.readLine()) != null) responseText.append(line);
                        }
                    }
                    JSONObject result = new JSONObject(responseText.toString());
                    String signedUrl = result.optString("url", "");
                    if (code < 200 || code >= 300 || !result.optBoolean("success", false)
                            || signedUrl.trim().isEmpty()) {
                        throw new Exception(result.optString("error", "دریافت لینک امن پخش ناموفق بود")
                                + " (HTTP " + code + ")");
                    }
                    runOnUiThread(() -> {
                        if (!isFinishing() && videoView.getParent() != null) {
                            // URI را پس از اتصال View به پنجره تنظیم می‌کنیم تا Surface آماده باشد.
                            videoView.post(() -> {
                                if (!isFinishing() && videoView.getParent() != null) {
                                    videoView.setVideoURI(Uri.parse(signedUrl));
                                    videoView.requestFocus();
                                }
                            });
                        }
                    });
                    // پس از اولین بازشدن، نسخه کامل ویدیو در حافظه خصوصی برنامه ذخیره می‌شود.
                    // این دانلود در پس‌زمینه انجام می‌شود و لینک موقت را برای دفعات بعد لازم نمی‌سازد.
                    cachePrivateVideoFromUrl(signedUrl, videoPath);
                } catch (Exception e) {
                    String message = e.getMessage() == null
                            ? "دریافت لینک موقت ویدیو ناموفق بود" : e.getMessage();
                    runOnUiThread(() -> Toast.makeText(ExperienceListActivity.this,
                            text("پخش ویدیو ممکن نشد: ") + message, Toast.LENGTH_LONG).show());
                } finally {
                    if (connection != null) connection.disconnect();
                }
            }).start();
        }).addOnFailureListener(e -> Toast.makeText(this,
                text("دریافت توکن Firebase ناموفق بود."), Toast.LENGTH_LONG).show());
    }
    private void publishTextStory(String value) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            Toast.makeText(this, text("برای انتشار داستان ابتدا وارد حساب شوید."), Toast.LENGTH_SHORT).show();
            return;
        }
        String cleanText = value == null ? "" : value.trim();
        if (cleanText.isEmpty()) {
            Toast.makeText(this, text("متن داستان خالی است."), Toast.LENGTH_SHORT).show();
            return;
        }
        if (cleanText.length() > 2000) {
            Toast.makeText(this, text("حداکثر طول داستان ۲۰۰۰ حرف است."), Toast.LENGTH_SHORT).show();
            return;
        }
        Map<String, Object> story = new HashMap<>();
        story.put("userId", user.getUid());
        story.put("text", cleanText);
        story.put("mediaType", "text");
        // createdAt از زمان معتبر سرور ثبت می‌شود. برای رعایت محدودیت ۲۴ ساعته Rules،
        // زمان انقضا کمی کمتر از ۲۴ ساعت تنظیم می‌شود تا اختلاف ساعت معمول گوشی باعث رد درخواست نشود.
        // برای ۲۴ ساعت دقیق از لحظه ثبت سرور، باید expiresAt در Cloud Function ساخته شود.
        long safeExpiryMillis = Timestamp.now().toDate().getTime() + 23L * 60L * 60L * 1000L + 50L * 60L * 1000L;
        story.put("createdAt", FieldValue.serverTimestamp());
        story.put("expiresAt", new Timestamp(new Date(safeExpiryMillis)));
        showOperationProgress(text("در حال انتشار داستان…"));
        db.collection("stories").add(story)
                .addOnSuccessListener(ref -> {
                    dismissOperationProgress();
                    Toast.makeText(this, text("داستان منتشر شد."), Toast.LENGTH_SHORT).show();
                    loadStories();
                })
                .addOnFailureListener(e -> {
                    dismissOperationProgress();
                    Log.e("TajrobehhaStories", "Story publish failed", e);
                    Toast.makeText(this, text("انتشار داستان ناموفق بود: ") + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }
    private void showStory(DocumentSnapshot story) {
        Timestamp expiry = story.getTimestamp("expiresAt");
        if (expiry == null || !expiry.toDate().after(new Date())) {
            Toast.makeText(this, text("زمان این داستان تمام شده است."), Toast.LENGTH_SHORT).show();
            loadStories();
            return;
        }
        String uid = story.getString("userId");
        final String storyOwner = uid == null ? "" : uid;
        String body = firstNonEmpty(story.getString("text"), "");
        String mediaType = firstNonEmpty(story.getString("mediaType"), "text");
        String mediaUrl = firstNonEmpty(story.getString("mediaUrl"), "");
        String videoPath = firstNonEmpty(story.getString("videoPath"), "");
        String myId = auth.getCurrentUser() == null ? "" : auth.getCurrentUser().getUid();
        LinearLayout viewer = new LinearLayout(this);
        viewer.setOrientation(LinearLayout.VERTICAL);
        viewer.setGravity(Gravity.CENTER);
        // حاشیه داخلی اضافی حذف می‌شود تا رسانه فضای مفید پنجره را بگیرد.
        viewer.setPadding(0, 0, 0, 0);
        viewer.setBackgroundColor(Color.rgb(18, 24, 32));
        boolean hasMedia = ("image".equals(mediaType) && !mediaUrl.isEmpty())
                || ("video".equals(mediaType) && (!videoPath.isEmpty() || !mediaUrl.isEmpty()));
        FrameLayout mediaFrame = new FrameLayout(this);
        LinearLayout.LayoutParams mediaFrameParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(390));
        mediaFrameParams.bottomMargin = 0;
        if ("image".equals(mediaType) && !mediaUrl.isEmpty()) {
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            mediaFrame.addView(image, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            loadExperienceImage(mediaUrl, image);
        } else if ("video".equals(mediaType)
                && (!videoPath.isEmpty() || !mediaUrl.isEmpty())) {
            VideoView video = new VideoView(this);
            FrameLayout.LayoutParams storyVideoParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    Gravity.CENTER);
            video.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            mediaFrame.addView(video, storyVideoParams);
            // کنترل‌ها پیش از درخواست لینک ثبت می‌شوند تا رویداد آماده‌شدن از دست نرود.
            MediaController controls = new MediaController(this);
            controls.setAnchorView(video);
            video.setMediaController(controls);
            video.setOnPreparedListener(mp -> {
                mp.setLooping(true);
                video.start();
            });
            video.setOnErrorListener((mp, what, extra) -> {
                Log.e("iNtajStoryVideo", "Story video playback error: " + what + "/" + extra);
                Toast.makeText(this, text("پخش ویدیو ممکن نشد."), Toast.LENGTH_SHORT).show();
                return true;
            });
            // ویدیوهای جدید از باکت خصوصی با لینک موقت پخش می‌شوند؛ URL قدیمی حفظ شده است.
            if (!videoPath.isEmpty()) {
                loadPrivateExperienceVideo(videoPath, video);
            } else {
                video.setVideoURI(Uri.parse(mediaUrl)); // سازگاری با داستان‌های قدیمی
            }
        }
        // نوار واکنش‌ها در سمت راست رسانه؛ عددها زنده از Firestore به‌روز می‌شوند.
        LinearLayout reactionRail = new LinearLayout(this);
        reactionRail.setOrientation(LinearLayout.VERTICAL);
        reactionRail.setGravity(Gravity.CENTER);
        reactionRail.setPadding(dp(5), dp(8), dp(5), dp(8));
        GradientDrawable railBackground = new GradientDrawable();
        railBackground.setColor(0x990B1720);
        railBackground.setCornerRadius(dp(22));
        reactionRail.setBackground(railBackground);
        FrameLayout.LayoutParams railParams = new FrameLayout.LayoutParams(
                dp(58), ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        railParams.setMargins(0, 0, dp(7), 0);
        String[] reactionTypes = {"heart", "like", "sad"};
        String[] reactionEmojis = {"❤️", "👍", "😥"};
        Map<String, TextView> reactionCountViews = new HashMap<>();
        for (int i = 0; i < reactionTypes.length; i++) {
            final String type = reactionTypes[i];
            LinearLayout reactionItem = new LinearLayout(this);
            reactionItem.setOrientation(LinearLayout.VERTICAL);
            reactionItem.setGravity(Gravity.CENTER);
            reactionItem.setPadding(0, dp(4), 0, dp(4));
            TextView emoji = new TextView(this);
            emoji.setText(reactionEmojis[i]);
            emoji.setTextSize(19);
            emoji.setGravity(Gravity.CENTER);
            emoji.setContentDescription(text(type.equals("heart") ? "قلب" : type.equals("like") ? "لایک" : "همدردی"));
            emoji.setOnClickListener(v -> sendStoryReaction(story, type));
            reactionItem.addView(emoji, new LinearLayout.LayoutParams(dp(42), dp(29)));
            TextView count = new TextView(this);
            count.setText("0");
            count.setTextColor(Color.WHITE);
            count.setTextSize(11);
            count.setGravity(Gravity.CENTER);
            count.setOnClickListener(v -> showStoryReactionList(story.getReference(), type));
            reactionCountViews.put(type, count);
            reactionItem.addView(count, new LinearLayout.LayoutParams(dp(42), dp(19)));
            reactionRail.addView(reactionItem);
        }
        TextView totalReactions = new TextView(this);
        totalReactions.setText("👥\n0");
        totalReactions.setTextColor(Color.WHITE);
        totalReactions.setTextSize(11);
        totalReactions.setGravity(Gravity.CENTER);
        totalReactions.setPadding(0, dp(5), 0, 0);
        totalReactions.setOnClickListener(v -> showStoryReactionList(story.getReference(), null));
        reactionRail.addView(totalReactions, new LinearLayout.LayoutParams(dp(46), dp(42)));
        if (hasMedia) {
            mediaFrame.addView(reactionRail, railParams);
            viewer.addView(mediaFrame, mediaFrameParams);
        } else {
            // داستان متنی نیز شمارنده‌ها و فهرست واکنش‌ها را در دسترس دارد.
            viewer.addView(reactionRail, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        // برای داستان رسانه‌ای بدون توضیح، TextView خالی ساخته نمی‌شود؛
        // این View قبلاً فضای خالی غیرضروری زیر عکس/ویدیو ایجاد می‌کرد.
        if (!body.trim().isEmpty()) {
            TextView caption = new TextView(this);
            caption.setText(body);
            caption.setTextColor(Color.WHITE);
            caption.setTextSize(16);
            caption.setGravity(Gravity.CENTER);
            caption.setPadding(dp(12), dp(10), dp(12), dp(10));
            viewer.addView(caption, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(text("داستان"))
                .setView(viewer)
                .setPositiveButton(text("بستن"), null);
        if (!myId.isEmpty() && myId.equals(storyOwner)) {
            builder.setNeutralButton(text("ویرایش"), (dialog, which) -> editStory(story, body));
            builder.setNegativeButton(text("حذف"), (dialog, which) -> confirmDeleteStory(story));
        }
        AlertDialog dialog = builder.create();
        dialog.show();
        // عرض دیالوگ رسانه را صریح تنظیم می‌کنیم تا قاب ویدیو در یک سمت فشرده نشود.
        if (hasMedia && dialog.getWindow() != null) {
            int availableWidth = getResources().getDisplayMetrics().widthPixels - dp(24);
            int storyDialogWidth = Math.min(availableWidth, dp(480));
            dialog.getWindow().setLayout(
                    storyDialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        final ListenerRegistration[] reactionListener = {null};
        reactionListener[0] = story.getReference().collection("reactions")
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null) {
                        Log.w("iNtajStoryReactions", "Could not load story reactions", error);
                        return;
                    }
                    int hearts = 0, likes = 0, sad = 0;
                    for (DocumentSnapshot reaction : snapshot.getDocuments()) {
                        String type = reaction.getString("type");
                        if ("heart".equals(type)) hearts++;
                        else if ("like".equals(type)) likes++;
                        else if ("sad".equals(type)) sad++;
                    }
                    if (dialog.isShowing()) {
                        reactionCountViews.get("heart").setText(String.valueOf(hearts));
                        reactionCountViews.get("like").setText(String.valueOf(likes));
                        reactionCountViews.get("sad").setText(String.valueOf(sad));
                        totalReactions.setText("👥\n" + snapshot.size());
                    }
                });
        dialog.setOnDismissListener(d -> {
            if (reactionListener[0] != null) reactionListener[0].remove();
        });
        if (!storyOwner.isEmpty()) {
            db.collection("users").document(storyOwner).get().addOnSuccessListener(user -> {
                String ownerName = firstNonEmpty(user.getString("name"),
                        user.getString("username"), user.getString("displayName"), text("کاربر"));
                if (dialog.isShowing()) dialog.setTitle(ownerName + " · " + text("داستان"));
            });
        }
    }
    private void showStoryReactionList(DocumentReference storyRef, String typeFilter) {
        if (storyRef == null) return;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(10), dp(14), dp(10));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        TextView loading = new TextView(this);
        loading.setText(text("در حال دریافت واکنش‌ها…"));
        loading.setTextSize(14);
        loading.setPadding(dp(8), dp(12), dp(8), dp(12));
        root.addView(loading);
        AlertDialog listDialog = new AlertDialog.Builder(this)
                .setTitle(text("واکنش‌های داستان"))
                .setView(scroll)
                .setPositiveButton(text("بستن"), null)
                .create();
        listDialog.show();
        storyRef.collection("reactions").get().addOnSuccessListener(snapshot -> {
            root.removeAllViews();
            int shown = 0;
            String[] types = {"heart", "like", "sad"};
            String[] emojis = {"❤️", "👍", "😥"};
            for (int i = 0; i < types.length; i++) {
                final String type = types[i];
                if (typeFilter != null && !typeFilter.equals(type)) continue;
                List<DocumentSnapshot> matching = new ArrayList<>();
                for (DocumentSnapshot item : snapshot.getDocuments()) {
                    if (type.equals(item.getString("type"))) matching.add(item);
                }
                if (matching.isEmpty() && typeFilter != null) continue;
                TextView heading = new TextView(this);
                heading.setText(emojis[i] + "  " + (type.equals("heart") ? text("قلب‌ها") : type.equals("like") ? text("لایک‌ها") : text("همدردی‌ها")) + "  (" + matching.size() + ")");
                heading.setTextSize(15);
                heading.setTypeface(null, Typeface.BOLD);
                heading.setTextColor(primaryTextColor());
                heading.setPadding(dp(6), dp(12), dp(6), dp(7));
                root.addView(heading);
                for (DocumentSnapshot reaction : matching) {
                    shown++;
                    String reactorId = firstNonEmpty(reaction.getString("userId"), reaction.getId());
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(5), dp(7), dp(5), dp(7));
                    TextView person = new TextView(this);
                    person.setText(text("در حال دریافت نام کاربر…"));
                    person.setTextSize(14);
                    person.setTextColor(primaryTextColor());
                    row.addView(person, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    TextView mark = new TextView(this);
                    mark.setText(emojis[i]);
                    mark.setTextSize(19);
                    row.addView(mark);
                    root.addView(row);
                    db.collection("users").document(reactorId).get().addOnSuccessListener(user -> {
                        String name = firstNonEmpty(user.getString("name"), user.getString("displayName"),
                                user.getString("username"), text("کاربر"));
                        person.setText(name);
                    }).addOnFailureListener(e -> person.setText(text("کاربر iNtaj")));
                }
            }
            if (shown == 0) {
                TextView empty = new TextView(this);
                empty.setText(text("هنوز واکنشی ثبت نشده است."));
                empty.setTextSize(14);
                empty.setPadding(dp(8), dp(16), dp(8), dp(16));
                root.addView(empty);
            }
        }).addOnFailureListener(error -> {
            root.removeAllViews();
            TextView failed = new TextView(this);
            failed.setText(text("دریافت فهرست واکنش‌ها ناموفق بود: ") + error.getMessage());
            failed.setTextSize(14);
            root.addView(failed);
        });
    }
    private void sendStoryReaction(DocumentSnapshot story, String reactionType) {
        FirebaseUser current = auth.getCurrentUser();
        if (current == null) {
            Toast.makeText(this, text("برای واکنش دادن ابتدا وارد حساب شوید."), Toast.LENGTH_SHORT).show();
            return;
        }
        if (story == null || story.getId() == null || story.getId().trim().isEmpty()) return;
        Map<String, Object> reactionData = new HashMap<>();
        reactionData.put("userId", current.getUid());
        reactionData.put("type", reactionType);
        reactionData.put("createdAt", FieldValue.serverTimestamp());
        story.getReference().collection("reactions").document(current.getUid())
                .set(reactionData)
                .addOnSuccessListener(unused -> Toast.makeText(this,
                        text(reactionType.equals("heart") ? "قلب فرستاده شد ❤️" :
                                reactionType.equals("like") ? "لایک فرستاده شد 👍" : "همدردی فرستاده شد 😥"),
                        Toast.LENGTH_SHORT).show())
                .addOnFailureListener(error -> Toast.makeText(this,
                        text("ارسال واکنش انجام نشد؛ دسترسی داستان را بررسی کنید."),
                        Toast.LENGTH_LONG).show());
    }
    private void editStory(DocumentSnapshot story, String oldText) {
        EditText input = new EditText(this);
        input.setText(oldText);
        input.setMinLines(3);
        input.setMaxLines(7);
        input.setGravity(Gravity.TOP | Gravity.RIGHT);
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        new AlertDialog.Builder(this).setTitle(text("ویرایش داستان")).setView(input)
                .setNegativeButton(text("لغو"), null)
                .setPositiveButton(text("ذخیره"), (d, w) -> {
                    String value = input.getText().toString().trim();
                    String mediaType = firstNonEmpty(story.getString("mediaType"), "text");
                    if (value.isEmpty() || value.length() > 2000) {
                        Toast.makeText(this, text("متن داستان خالی یا بیش از حد طولانی است."), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    story.getReference().update("text", value)
                            .addOnSuccessListener(v -> { Toast.makeText(this, text("داستان ویرایش شد."), Toast.LENGTH_SHORT).show(); loadStories(); })
                            .addOnFailureListener(e -> Toast.makeText(this, text("ویرایش داستان ناموفق بود: ") + e.getMessage(), Toast.LENGTH_LONG).show());
                }).show();
    }
    private void confirmDeleteStory(DocumentSnapshot story) {
        new AlertDialog.Builder(this).setTitle(text("حذف داستان"))
                .setMessage(text("آیا از حذف این داستان مطمئن هستید؟"))
                .setNegativeButton(text("لغو"), null)
                .setPositiveButton(text("حذف"), (d, w) -> {
                    showOperationProgress(text("در حال حذف داستان…"));
                    story.getReference().delete()
                        .addOnSuccessListener(v -> { dismissOperationProgress(); Toast.makeText(this, text("داستان حذف شد."), Toast.LENGTH_SHORT).show(); loadStories(); })
                        .addOnFailureListener(e -> { dismissOperationProgress(); Toast.makeText(this, text("حذف داستان ناموفق بود: ") + e.getMessage(), Toast.LENGTH_LONG).show(); });
                })
                .show();
    }
    private void loadFriends() {
        if (friendsLayout == null) return;
        friendsLayout.removeAllViews();
        String myId = auth.getCurrentUser() == null ? "" : auth.getCurrentUser().getUid();
        if (myId.isEmpty()) { finishRefreshTask(); return; }
        final Set<String> friendIds = new HashSet<>();
        final int[] completed = {0};
        com.google.firebase.firestore.Query[] queries = new com.google.firebase.firestore.Query[]{
                db.collection("friendRequests").whereEqualTo("senderId", myId),
                db.collection("friendRequests").whereEqualTo("receiverId", myId)
        };
        for (com.google.firebase.firestore.Query query : queries) {
            query.get().addOnSuccessListener(snapshot -> {
                for (DocumentSnapshot request : snapshot.getDocuments()) {
                    if (!"accepted".equals(request.getString("status"))) continue;
                    String sender = request.getString("senderId");
                    String receiver = request.getString("receiverId");
                    String other = myId.equals(sender) ? receiver : sender;
                    if (other != null && !other.isEmpty() && !myId.equals(other)) friendIds.add(other);
                }
                if (++completed[0] == 2) displayFriends(friendIds);
            }).addOnFailureListener(error -> {
                if (++completed[0] == 2) displayFriends(friendIds);
            });
        }
    }
    private void displayFriends(Set<String> friendIds) {
        if (friendsLayout == null) return;
        friendsLayout.removeAllViews();
        if (friendsCountView != null) {
            friendsCountView.setText("(" + friendIds.size() + ")");
        }
        if (friendIds.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(text("هنوز دوستی اضافه نشده است."));
            empty.setTextColor(secondaryTextColor());
            empty.setTextSize(13);
            empty.setPadding(dp(10), dp(15), dp(10), dp(15));
            friendsLayout.addView(empty);
            finishRefreshTask();
            return;
        }
        for (String uid : friendIds) {
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(7), dp(7), dp(7), dp(7));
            ImageView avatar = new ImageView(this);
            avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable circle = new GradientDrawable();
            circle.setColor(cardSurfaceColor());
            circle.setShape(GradientDrawable.OVAL);
            circle.setStroke(dp(2), themeBorderColor());
            avatar.setBackground(circle);
            avatar.setClipToOutline(true);
            FrameLayout avatarFrame = new FrameLayout(this);
            avatarFrame.addView(avatar, new FrameLayout.LayoutParams(dp(54), dp(54), Gravity.CENTER));
            View onlineDot = makeOnlineDot(false);
            FrameLayout.LayoutParams friendDotParams = new FrameLayout.LayoutParams(dp(13), dp(13), Gravity.BOTTOM | Gravity.RIGHT);
            friendDotParams.setMargins(0, 0, dp(1), dp(1));
            avatarFrame.addView(onlineDot, friendDotParams);
            item.addView(avatarFrame, new LinearLayout.LayoutParams(dp(58), dp(58)));
            TextView name = new TextView(this);
            name.setText(text("کاربر"));
            name.setTextSize(11);
            name.setTextColor(primaryTextColor());
            name.setGravity(Gravity.CENTER);
            name.setMaxWidth(dp(78));
            name.setMaxLines(1);
            item.addView(name);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(78), dp(91));
            lp.setMargins(0, 0, dp(6), 0);
            friendsLayout.addView(item, lp);
            db.collection("users").document(uid).get().addOnSuccessListener(user -> {
                String displayName = firstNonEmpty(user.getString("name"), user.getString("username"), user.getString("displayName"), text("کاربر"));
                String photo = firstNonEmpty(user.getString("photoUrl"), user.getString("profilePhoto"), user.getString("profilePhotoUrl"), user.getString("photo"), "");
                name.setText(displayName);
                if (!photo.isEmpty()) loadProfileImage(photo, avatar);
                boolean online = isUserRecentlyOnline(user);
                setOnlineDot(onlineDot, online);
                View.OnClickListener open = v -> showPublicProfile(uid, displayName, photo);
                item.setOnClickListener(open);
            });
        }
        finishRefreshTask();
    }
    // نشانگر چرخشی مشترک برای عملیات انتشار، بارگذاری و حذف
    private void showOperationProgress(String message) {
        dismissOperationProgress();
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(22), dp(18), dp(22), dp(18));
        ProgressBar spinner = new ProgressBar(this);
        content.addView(spinner, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView label = new TextView(this);
        label.setText(message);
        label.setTextSize(14);
        label.setTextColor(primaryTextColor());
        label.setPadding(dp(14), 0, 0, 0);
        content.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        activeOperationDialog = new Dialog(this);
        activeOperationDialog.setContentView(content);
        activeOperationDialog.setCancelable(false);
        if (activeOperationDialog.getWindow() != null) {
            activeOperationDialog.getWindow().setBackgroundDrawableResource(android.R.color.white);
            activeOperationDialog.getWindow().setLayout(
                    Math.min(getResources().getDisplayMetrics().widthPixels - dp(48), dp(340)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        activeOperationDialog.show();
        if (activeOperationDialog.getWindow() != null) {
            activeOperationDialog.getWindow().setLayout(
                    Math.min(getResources().getDisplayMetrics().widthPixels - dp(48), dp(340)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }
    private void dismissOperationProgress() {
        if (activeOperationDialog != null) {
            try { if (activeOperationDialog.isShowing()) activeOperationDialog.dismiss(); }
            catch (Exception ignored) { }
            activeOperationDialog = null;
        }
    }
    // وضعیت آنلاین فقط وقتی سبز می‌شود که پرچم آنلاین و آخرین ضربان تازه باشد.
    private boolean isUserRecentlyOnline(DocumentSnapshot user) {
        if (user == null) return false;
        boolean onlineFlag = Boolean.TRUE.equals(user.getBoolean("isOnline"))
                || Boolean.TRUE.equals(user.getBoolean("online"));
        if (!onlineFlag) return false;
        Timestamp seen = user.getTimestamp("lastSeen");
        if (seen == null) seen = user.getTimestamp("lastActive");
        if (seen == null) seen = user.getTimestamp("updatedAt");
        if (seen == null) return false;
        long age = System.currentTimeMillis() - seen.toDate().getTime();
        return age >= -30000L && age <= 120000L;
    }
    // نمایش عکس و نام حساب فعلی در بالای فهرست تجربه‌ها
    private View buildMyProfileHeader() {
        LinearLayout profileCard = new LinearLayout(this);
        profileCard.setOrientation(LinearLayout.HORIZONTAL);
        profileCard.setGravity(Gravity.CENTER_VERTICAL);
        profileCard.setPadding(dp(14), dp(11), dp(14), dp(11));
        GradientDrawable cardBackground = new GradientDrawable();
        cardBackground.setColor(cardSurfaceColor());
        cardBackground.setCornerRadius(dp(18));
        cardBackground.setStroke(dp(1), themeBorderColor());
        profileCard.setBackground(cardBackground);
        profileCard.setElevation(dp(2));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, dp(12), 0, dp(8));
        profileCard.setLayoutParams(cardParams);
        ImageView avatar = new ImageView(this);
        avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable avatarBackground = new GradientDrawable();
        avatarBackground.setColor(cardSurfaceColor());
        avatarBackground.setShape(GradientDrawable.OVAL);
        avatarBackground.setStroke(dp(2), themeBorderColor());
        avatar.setBackground(avatarBackground);
        avatar.setClipToOutline(true);
        FrameLayout myAvatarFrame = new FrameLayout(this);
        myAvatarFrame.addView(avatar, new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.CENTER));
        View myOnlineDot = makeOnlineDot(false);
        FrameLayout.LayoutParams myDotParams = new FrameLayout.LayoutParams(dp(13), dp(13),
                Gravity.BOTTOM | Gravity.RIGHT);
        myAvatarFrame.addView(myOnlineDot, myDotParams);
        profileCard.addView(myAvatarFrame, new LinearLayout.LayoutParams(dp(56), dp(56)));
        LinearLayout nameColumn = new LinearLayout(this);
        nameColumn.setOrientation(LinearLayout.VERTICAL);
        nameColumn.setGravity(Gravity.CENTER_VERTICAL);
        nameColumn.setPadding(dp(12), 0, dp(5), 0);
        TextView nameView = new TextView(this);
        nameView.setText(text("کاربر"));
        nameView.setTextSize(17);
        nameView.setTextColor(primaryTextColor());
        nameView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        nameView.setSingleLine(true);
        nameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        nameColumn.addView(nameView);
        TextView profileHint = new TextView(this);
        profileHint.setText(text("پروفایل من"));
        profileHint.setTextSize(12);
        profileHint.setTextColor(secondaryTextColor());
        profileHint.setPadding(0, dp(3), 0, 0);
        nameColumn.addView(profileHint);
        profileCard.addView(nameColumn, new LinearLayout.LayoutParams(
                0, dp(58), 1));
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            final String uid = currentUser.getUid();
            String fallbackName = firstNonEmpty(
                    currentUser.getDisplayName(),
                    text("کاربر"));
            nameView.setText(fallbackName);
            View.OnClickListener openFallbackProfile =
                    v -> showPublicProfile(uid, fallbackName, "");
            profileCard.setOnClickListener(openFallbackProfile);
            avatar.setOnClickListener(openFallbackProfile);
            nameView.setOnClickListener(openFallbackProfile);
            db.collection("users").document(uid).get()
                    .addOnSuccessListener(userDocument -> {
                        if (!userDocument.exists()) return;
                        String name = firstNonEmpty(
                                userDocument.getString("name"),
                                userDocument.getString("username"),
                                userDocument.getString("displayName"),
                                fallbackName);
                        String photoUrl = firstNonEmpty(
                                userDocument.getString("photoUrl"),
                                userDocument.getString("profilePhoto"),
                                userDocument.getString("profilePhotoUrl"),
                                userDocument.getString("photo"),
                                "");
                        nameView.setText(name);
                        if (!photoUrl.isEmpty()) {
                            loadProfileImage(photoUrl, avatar);
                        }
                        boolean myOnline = isUserRecentlyOnline(userDocument);
                        setOnlineDot(myOnlineDot, myOnline);
                        View.OnClickListener openMyProfile =
                                v -> showPublicProfile(uid, name, photoUrl);
                        profileCard.setOnClickListener(openMyProfile);
                        avatar.setOnClickListener(openMyProfile);
                        nameView.setOnClickListener(openMyProfile);
                    });
        }
        return profileCard;
    }
    // دکمه انتشار جدا از فید؛ فرم فقط هنگام انتخاب کاربر باز می‌شود.
    // دکمه انتشار کوچک و دایره‌ای در سمت راست نوار انتشار.
    private View buildPublishEntryButton() {
        LinearLayout entry = new LinearLayout(this);
        entry.setOrientation(LinearLayout.HORIZONTAL);
        entry.setGravity(Gravity.CENTER_VERTICAL);
        entry.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        entry.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cardSurfaceColor());
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), themeBorderColor());
        entry.setBackground(bg);
        entry.setElevation(dp(2));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(10));
        entry.setLayoutParams(params);
        TextView action = new TextView(this);
        action.setText("＋");
        action.setTextSize(27);
        action.setTypeface(Typeface.DEFAULT_BOLD);
        action.setTextColor(Color.WHITE);
        action.setGravity(Gravity.CENTER);
        GradientDrawable actionBg = new GradientDrawable();
        actionBg.setShape(GradientDrawable.OVAL);
        actionBg.setColor(themeAccentColor());
        actionBg.setStroke(dp(1), Color.rgb(18, 130, 137));
        action.setBackground(actionBg);
        action.setContentDescription(text("انتشار تجربه"));
        entry.addView(action, new LinearLayout.LayoutParams(dp(46), dp(46)));
        TextView prompt = new TextView(this);
        prompt.setText(text("تجربه‌ای برای شریک‌سازی داری؟"));
        prompt.setTextSize(14);
        prompt.setTextColor(secondaryTextColor());
        prompt.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        prompt.setPadding(dp(12), 0, dp(8), 0);
        entry.addView(prompt, new LinearLayout.LayoutParams(0, dp(46), 1f));
        entry.setOnClickListener(v -> {
            LinearLayout form = buildPublishForm();
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle(text("انتشار تجربه جدید"))
                    .setView(form)
                    .setNegativeButton(text("بستن"), null)
                    .create();
            dialog.show();
        });
        return entry;
    }
    private LinearLayout buildPublishForm() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(14), dp(13), dp(14), dp(14));
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{cardSurfaceColor(), cardSurfaceColor()});
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), themeBorderColor());
        form.setBackground(bg);
        form.setElevation(dp(2));
        LinearLayout.LayoutParams formParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        formParams.setMargins(0, 0, 0, dp(16));
        form.setLayoutParams(formParams);
        TextView formTitle = new TextView(this);
        formTitle.setText(text("✍️ ثبت تجربه جدید"));
        formTitle.setTextSize(19);
        formTitle.setTextColor(themeAccentColor());
        formTitle.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        formTitle.setGravity(Gravity.CENTER);
        formTitle.setPadding(0, 0, 0, dp(13));
        form.addView(formTitle);
        TextView mediaHint = new TextView(this);
        mediaHint.setText(text("افزودن عکس یا ویدیو به تجربه"));
        mediaHint.setTextSize(12);
        mediaHint.setTextColor(secondaryTextColor());
        mediaHint.setGravity(Gravity.CENTER);
        mediaHint.setPadding(0, 0, 0, dp(8));
        form.addView(mediaHint);
        LinearLayout mediaRow = new LinearLayout(this);
        mediaRow.setOrientation(LinearLayout.HORIZONTAL);
        mediaRow.setGravity(Gravity.CENTER_VERTICAL);
        mediaRow.setWeightSum(2f);
        form.addView(mediaRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));
        Button chooseImageButton = new Button(this);
        chooseImageButton.setText(text("▧  انتخاب عکس"));
        chooseImageButton.setTextSize(13);
        chooseImageButton.setAllCaps(false);
        styleMediaChoiceButton(chooseImageButton, false);
        LinearLayout.LayoutParams imageButtonParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        imageButtonParams.setMargins(0, 0, dp(6), 0);
        mediaRow.addView(chooseImageButton, imageButtonParams);
        chooseImageButton.setOnClickListener(v -> launchExperienceMediaPicker(false));
        Button chooseVideoButton = new Button(this);
        chooseVideoButton.setText(text("▶  ویدیو ۶۰ ثانیه‌ای"));
        chooseVideoButton.setTextSize(13);
        chooseVideoButton.setAllCaps(false);
        styleMediaChoiceButton(chooseVideoButton, true);
        LinearLayout.LayoutParams videoButtonParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        videoButtonParams.setMargins(dp(6), 0, 0, 0);
        mediaRow.addView(chooseVideoButton, videoButtonParams);
        chooseVideoButton.setOnClickListener(v -> launchExperienceMediaPicker(true));
        imageStatus = new TextView(this);
        imageStatus.setText(text("عکس انتخاب نشده است"));
        imageStatus.setTextSize(12);
        imageStatus.setTextColor(secondaryTextColor());
        imageStatus.setGravity(Gravity.CENTER);
        imageStatus.setPadding(dp(4), dp(8), dp(4), dp(8));
        form.addView(imageStatus);
        imagePreview = new ImageView(this);
        imagePreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        imagePreview.setVisibility(View.GONE);
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(180));
        previewParams.setMargins(0, 0, 0, dp(10));
        form.addView(imagePreview, previewParams);
        experienceTitleField = new EditText(this);
        experienceTitleField.setSingleLine(true);
        experienceTitleField.setTextSize(15);
        experienceTitleField.setHint(text("عنوان تجربه را بنویسید"));
        experienceTitleField.setPadding(dp(13), dp(11), dp(13), dp(11));
        experienceTitleField.setBackground(createPublishFieldBackground());
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        titleParams.setMargins(0, dp(5), 0, 0);
        form.addView(experienceTitleField, titleParams);
        experienceTextField = new EditText(this);
        experienceTextField.setTextSize(15);
        experienceTextField.setGravity(Gravity.TOP | Gravity.RIGHT);
        experienceTextField.setMinLines(4);
        experienceTextField.setHint(text("تجربه خود را با دیگران شریک کنید..."));
        experienceTextField.setPadding(dp(13), dp(12), dp(13), dp(12));
        experienceTextField.setBackground(createPublishFieldBackground());
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(125));
        bodyParams.setMargins(0, dp(10), 0, dp(12));
        form.addView(experienceTextField, bodyParams);
        publishButton = new Button(this);
        publishButton.setText(text("🚀  انتشار تجربه"));
        publishButton.setTextSize(15);
        publishButton.setAllCaps(false);
        stylePublishButton(publishButton);
        LinearLayout.LayoutParams publishParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        publishParams.setMargins(0, dp(2), 0, 0);
        form.addView(publishButton, publishParams);
        publishButton.setOnClickListener(v -> publishFromInlineForm());
        return form;
    }
    private void launchExperienceMediaPicker(boolean video) {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(video ? "video/mp4" : "image/*");
        String chooserTitle = video ? text("انتخاب ویدیوی تجربه") : text("انتخاب عکس تجربه");
        int requestCode = video ? REQUEST_PICK_EXPERIENCE_VIDEO : REQUEST_PICK_EXPERIENCE_IMAGE;
        startActivityForResult(Intent.createChooser(intent, chooserTitle), requestCode);
    }
    private GradientDrawable createPublishFieldBackground() {
        GradientDrawable fieldBg = new GradientDrawable();
        fieldBg.setColor(cardSurfaceColor());
        fieldBg.setCornerRadius(dp(13));
        fieldBg.setStroke(dp(1), themeBorderColor());
        return fieldBg;
    }
    private void styleMediaChoiceButton(Button button, boolean video) {
        int top = isDarkThemePalette() ? cardSurfaceColor()
                : (video ? Color.rgb(225, 242, 248) : Color.rgb(239, 247, 250));
        int bottom = isDarkThemePalette() ? cardSurfaceColor()
                : (video ? Color.rgb(210, 234, 243) : Color.rgb(229, 241, 246));
        GradientDrawable shape = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        shape.setCornerRadius(dp(14));
        shape.setStroke(dp(1), isDarkThemePalette()
                ? themeBorderColor()
                : (video ? Color.rgb(171, 211, 225) : Color.rgb(196, 220, 230)));
        button.setBackground(shape);
        button.setTextColor(themeAccentColor());
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        button.setPadding(dp(5), 0, dp(5), 0);
        button.setMinHeight(dp(48));
        button.setElevation(dp(1));
    }
    private void stylePublishButton(Button button) {
        GradientDrawable shape = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(10, 105, 133), Color.rgb(12, 73, 101)});
        shape.setCornerRadius(dp(16));
        button.setBackground(shape);
        button.setTextColor(Color.WHITE);
        button.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        button.setPadding(dp(14), dp(8), dp(14), dp(8));
        button.setElevation(dp(3));
    }
    private void publishFromInlineForm() {
        if (isPublishing) return;
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            Toast.makeText(this, text("لطفاً ابتدا وارد اکانت خود شوید"), Toast.LENGTH_LONG).show();
            return;
        }
        String titleText = experienceTitleField.getText().toString().trim();
        String experience = experienceTextField.getText().toString().trim();
        if (titleText.isEmpty() || experience.isEmpty()) {
            Toast.makeText(this, text("لطفاً عنوان و متن تجربه را وارد کنید"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (titleText.length() > 150) {
            Toast.makeText(this, text("عنوان تجربه خیلی طولانی است"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (experience.length() > 10000) {
            Toast.makeText(this, text("متن تجربه خیلی طولانی است"), Toast.LENGTH_SHORT).show();
            return;
        }
        isPublishing = true;
        showOperationProgress(text("در حال انتشار تجربه…"));
        publishButton.setEnabled(false);
        publishButton.setAlpha(0.6f);
        publishButton.setText(text("⏳ در حال بررسی..."));
        String contentKey = createContentKey(user.getUid(), titleText, experience);
        db.collection("experiences").whereEqualTo("contentKey", contentKey).limit(1).get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.isEmpty()) {
                        resetPublishButton();
                        Toast.makeText(this, text("این تجربه قبلاً منتشر شده است ❤️"), Toast.LENGTH_LONG).show();
                        return;
                    }
                    publishInlineExperience(user, titleText, experience, contentKey);
                })
                .addOnFailureListener(e -> {
                    resetPublishButton();
                    Toast.makeText(this, text("خطا در بررسی تجربه: ") + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }
    private void publishInlineExperience(FirebaseUser user, String titleText,
                                         String experience, String contentKey) {
        if (selectedVideoUri != null) {
            publishButton.setText(text("⏳ در حال بارگذاری ویدیو..."));
            uploadStoryVideo(selectedVideoUri, new VideoUploadCallback() {
                @Override public void onSuccess(String videoUrl, String path, long size, int duration) {
                    saveInlineExperience(user, titleText, experience, contentKey,
                            null, videoUrl, path, size, duration);
                }
                @Override public void onError(String error) {
                    resetPublishButton();
                    Toast.makeText(ExperienceListActivity.this,
                            text("بارگذاری ویدیو ناموفق بود: ") + error, Toast.LENGTH_LONG).show();
                }
            });
        } else if (selectedImageUri != null) {
            publishButton.setText(text("⏳ در حال بارگذاری عکس..."));
            uploadExperienceImage(selectedImageUri, new ImageUploadCallback() {
                @Override public void onSuccess(String imageUrl) {
                    saveInlineExperience(user, titleText, experience, contentKey,
                            imageUrl, null, null, 0L, 0);
                }
                @Override public void onError(String error) {
                    resetPublishButton();
                    Toast.makeText(ExperienceListActivity.this,
                            text("بارگذاری عکس ناموفق بود: ") + error, Toast.LENGTH_LONG).show();
                }
            });
        } else {
            saveInlineExperience(user, titleText, experience, contentKey,
                    null, null, null, 0L, 0);
        }
    }
    private void saveInlineExperience(FirebaseUser user, String titleText,
                                      String experience, String contentKey, String imageUrl,
                                      String videoUrl, String videoPath, long mediaSize, int duration) {
        Map<String, Object> data = new java.util.HashMap<>();
        data.put("title", titleText);
        data.put("text", experience);
        data.put("userId", user.getUid());
        // Do not copy the account email into publicly readable experience documents.
        data.put("contentKey", contentKey);
        data.put("likesCount", 0L);
        data.put("timestamp", FieldValue.serverTimestamp());
        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            data.put("imageUrl", imageUrl);
            data.put("mediaType", "image");
        }
        if (videoPath != null && !videoPath.trim().isEmpty()) {
            // طبق Rules، videoUrl برای ویدیوی خصوصی ممنوع است؛ فقط مسیر ذخیره می‌شود.
            data.put("videoPath", videoPath);
            data.put("videoBucket", "experience_videos");
            data.put("mediaType", "video");
            data.put("mediaSizeBytes", mediaSize);
            data.put("durationSeconds", duration);
        }
        db.collection("experiences").add(data)
                .addOnSuccessListener(ref -> {
                    experienceTitleField.setText("");
                    experienceTextField.setText("");
                    selectedImageUri = null;
                    selectedVideoUri = null;
                    imagePreview.setImageDrawable(null);
                    imagePreview.setVisibility(View.GONE);
                    imageStatus.setText(text("عکس یا ویدیو انتخاب نشده است"));
                    resetPublishButton();
                    Toast.makeText(this, text("تجربه با موفقیت منتشر شد! 🎉"), Toast.LENGTH_LONG).show();
                    loadExperiences();
                })
                .addOnFailureListener(e -> {
                    resetPublishButton();
                    String details = describeFirestoreFailure("Experience publish", e);
                    Toast.makeText(this, text("خطا در انتشار تجربه: ") + details,
                            Toast.LENGTH_LONG).show();
                });
    }
    private void resetPublishButton() {
        dismissOperationProgress();
        isPublishing = false;
        if (publishButton != null) {
            publishButton.setEnabled(true);
            publishButton.setAlpha(1f);
            publishButton.setText(text("🚀 انتشار تجربه"));
        }
    }
    private interface ImageUploadCallback {
        void onSuccess(String imageUrl);
        void onError(String error);
    }
    private void loadExperiences() {
        if (db == null || feedAdapter == null) return;
        // هر بار تازه‌سازی یک نسل جدید می‌سازد تا پاسخ دیررس درخواست قبلی فید را خراب نکند.
        final int generation = ++experienceFeedGeneration;
        isLoadingMoreExperiences = false;
        lastExperienceDocument = null;
        hasMoreExperiences = false;
        hasLoadedFirstExperiencePage = false;
        displayedExperienceKeys.clear();
        experienceFeedDocuments.clear();
        refreshExperienceFeedAdapter();
        removeLoadMoreExperiencesButton();
        db.collection("experiences")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(EXPERIENCE_PAGE_SIZE)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (generation != experienceFeedGeneration || isFinishing()) return;
                    displayExperienceSnapshot(snapshot, false);
                })
                .addOnFailureListener(error -> {
                    if (generation != experienceFeedGeneration || isFinishing()) return;
                    loadCachedExperiencesAfterFailure(error, generation);
                });
    }
    // در صورت قطع اینترنت، صفحهٔ اول فقط از داده‌های کش‌شدهٔ همین دستگاه خوانده می‌شود.
    private void loadCachedExperiencesAfterFailure(Exception networkError, int generation) {
        db.collection("experiences")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(EXPERIENCE_PAGE_SIZE)
                .get(Source.CACHE)
                .addOnSuccessListener(cached -> {
                    if (generation != experienceFeedGeneration || isFinishing()) return;
                    if (cached != null && !cached.isEmpty()) {
                        Log.i("ExperiencesOffline", "Showing cached first feed page after network failure");
                        displayExperienceSnapshot(cached, false);
                    } else {
                        finishRefreshTask();
                        if (!refreshBatchActive) {
                            isPullRefreshing = false;
                            if (pullRefreshIndicator != null) pullRefreshIndicator.setVisibility(View.GONE);
                        }
                        showEmptyMessage();
                        Toast.makeText(this, text("خطا در دریافت تجربه‌ها"), Toast.LENGTH_SHORT).show();
                        Log.w("ExperiencesOffline", "No cached feed available", networkError);
                    }
                })
                .addOnFailureListener(cacheError -> {
                    if (generation != experienceFeedGeneration || isFinishing()) return;
                    finishRefreshTask();
                    if (!refreshBatchActive) {
                        isPullRefreshing = false;
                        if (pullRefreshIndicator != null) pullRefreshIndicator.setVisibility(View.GONE);
                    }
                    showEmptyMessage();
                    Toast.makeText(this, text("خطا در دریافت تجربه‌ها"), Toast.LENGTH_SHORT).show();
                    Log.w("ExperiencesOffline", "No cached feed available", cacheError);
                });
    }
    private void loadMoreExperiences() {
        if (isLoadingMoreExperiences || !hasMoreExperiences
                || lastExperienceDocument == null || db == null) return;
        isLoadingMoreExperiences = true;
        refreshExperienceFeedAdapter();
        final int generation = experienceFeedGeneration;
        if (loadMoreExperiencesButton != null) {
            loadMoreExperiencesButton.setEnabled(false);
            loadMoreExperiencesButton.setText(text("در حال بارگذاری…"));
        }
        db.collection("experiences")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .startAfter(lastExperienceDocument)
                .limit(EXPERIENCE_PAGE_SIZE)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (generation != experienceFeedGeneration || isFinishing()) return;
                    isLoadingMoreExperiences = false;
                    displayExperienceSnapshot(snapshot, true);
                })
                .addOnFailureListener(networkError -> {
                    if (generation != experienceFeedGeneration || isFinishing()) return;
                    // هنگام آفلاین‌شدن، صفحهٔ بعدی فقط از کش محلی درخواست می‌شود.
                    db.collection("experiences")
                            .orderBy("timestamp", Query.Direction.DESCENDING)
                            .startAfter(lastExperienceDocument)
                            .limit(EXPERIENCE_PAGE_SIZE)
                            .get(Source.CACHE)
                            .addOnSuccessListener(cached -> {
                                if (generation != experienceFeedGeneration || isFinishing()) return;
                                isLoadingMoreExperiences = false;
                                if (cached != null && !cached.isEmpty()) {
                                    displayExperienceSnapshot(cached, true);
                                } else {
                                    updateLoadMoreExperiencesButton();
                                    Toast.makeText(this, text("برای دریافت تجربه‌های بیشتر اتصال اینترنت لازم است."), Toast.LENGTH_SHORT).show();
                                }
                            })
                            .addOnFailureListener(cacheError -> {
                                if (generation != experienceFeedGeneration || isFinishing()) return;
                                isLoadingMoreExperiences = false;
                                updateLoadMoreExperiencesButton();
                                Log.w("ExperiencesFeed", "Could not load next cached page", cacheError);
                                Toast.makeText(this, text("بارگذاری تجربه‌های بیشتر ناموفق بود."), Toast.LENGTH_SHORT).show();
                            });
                });
    }
    private void displayExperienceSnapshot(
            com.google.firebase.firestore.QuerySnapshot queryDocumentSnapshots,
            boolean append
    ) {
        if (!append) {
            hasLoadedFirstExperiencePage = true;
            finishRefreshTask();
            if (!refreshBatchActive) {
                isPullRefreshing = false;
                if (pullRefreshIndicator != null) pullRefreshIndicator.setVisibility(View.GONE);
            }
            experienceFeedDocuments.clear();
            displayedExperienceKeys.clear();
        }
        if (queryDocumentSnapshots == null) {
            updateLoadMoreExperiencesButton();
            return;
        }
        if (!queryDocumentSnapshots.isEmpty()) {
            lastExperienceDocument = queryDocumentSnapshots.getDocuments()
                    .get(queryDocumentSnapshots.size() - 1);
        }
        hasMoreExperiences = queryDocumentSnapshots.size() >= EXPERIENCE_PAGE_SIZE;
        FirebaseUser currentUser = auth.getCurrentUser();
        String currentUserId = currentUser == null ? null : currentUser.getUid();
        int displayedCount = 0;
        for (DocumentSnapshot document : queryDocumentSnapshots) {
            String uniqueKey = getExperienceUniqueKey(document);
            if (displayedExperienceKeys.contains(uniqueKey)) continue;
            displayedExperienceKeys.add(uniqueKey);
            experienceFeedDocuments.add(document);
            displayedCount++;
        }
        if (displayedExperienceKeys.isEmpty()) {
            if (!append) showEmptyMessage();
        } else if (displayedCount == 0 && append) {
            Log.d("ExperiencesFeed", "Page contained only already displayed experience keys");
        }
        refreshExperienceFeedAdapter();
        updateLoadMoreExperiencesButton();
    }
    private void updateLoadMoreExperiencesButton() {
        if (!hasMoreExperiences || displayedExperienceKeys.isEmpty()) {
            loadMoreExperiencesButton = null;
        }
        refreshExperienceFeedAdapter();
    }
    private void removeLoadMoreExperiencesButton() {
        loadMoreExperiencesButton = null;
    }
    private void refreshExperienceFeedAdapter() {
        if (feedAdapter != null) feedAdapter.notifyDataSetChanged();
    }
    private String getExperienceUniqueKey(
            DocumentSnapshot document
    ) {
        String contentKey =
                document.getString(
                        "contentKey"
                );
        if (contentKey != null &&
                !contentKey.trim().isEmpty()) {
            return contentKey;
        }
        String userId =
                document.getString("userId");
        String title =
                document.getString("title");
        String text =
                document.getString("text");
        if (userId == null) {
            userId = "";
        }
        if (title == null) {
            title = "";
        }
        if (text == null) {
            text = "";
        }
        String value =
                userId +
                        "|" +
                        normalizeText(title) +
                        "|" +
                        normalizeText(text);
        return Integer.toHexString(
                value.hashCode()
        );
    }
    private String createContentKey(
            String userId,
            String title,
            String text
    ) {
        String value =
                userId +
                        "|" +
                        normalizeText(title) +
                        "|" +
                        normalizeText(text);
        return Integer.toHexString(
                value.hashCode()
        );
    }
    private void uploadExperienceImage(Uri uri, ImageUploadCallback callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.onError(text("لطفاً ابتدا وارد حساب خود شوید"));
            return;
        }
        user.getIdToken(false)
                .addOnSuccessListener(tokenResult -> {
                    String idToken = tokenResult.getToken();
                    if (idToken == null || idToken.isEmpty()) {
                        callback.onError(text("توکن ورود دریافت نشد"));
                        return;
                    }
                    new Thread(() -> {
                        HttpURLConnection connection = null;
                        try {
                            String mime = getContentResolver().getType(uri);
                            if (mime == null ||
                                    !("image/jpeg".equals(mime)
                                    || "image/png".equals(mime)
                                    || "image/webp".equals(mime))) {
                                mime = "image/jpeg";
                            }
                            byte[] imageBytes;
                            try (InputStream input =
                                         getContentResolver().openInputStream(uri);
                                 ByteArrayOutputStream buffer =
                                         new ByteArrayOutputStream()) {
                                if (input == null) {
                                    throw new Exception(text("فایل عکس قابل خواندن نیست"));
                                }
                                byte[] chunk = new byte[64 * 1024];
                                int count;
                                int total = 0;
                                final int maxBytes = 4 * 1024 * 1024;
                                while ((count = input.read(chunk)) != -1) {
                                    total += count;
                                    if (total > maxBytes) {
                                        throw new Exception(
                                                text("حجم عکس باید کمتر از ۴ مگابایت باشد"));
                                    }
                                    buffer.write(chunk, 0, count);
                                }
                                imageBytes = buffer.toByteArray();
                            }
                            JSONObject requestBody = new JSONObject();
                            requestBody.put(
                                    "imageBase64",
                                    Base64.encodeToString(
                                            imageBytes,
                                            Base64.NO_WRAP
                                    )
                            );
                            requestBody.put("mimeType", mime);
                            URL url = new URL(EXPERIENCE_UPLOAD_FUNCTION);
                            connection = (HttpURLConnection) url.openConnection();
                            connection.setRequestMethod("POST");
                            connection.setDoOutput(true);
                            connection.setConnectTimeout(30000);
                            connection.setReadTimeout(60000);
                            connection.setRequestProperty(
                                    "apikey", SUPABASE_PUBLISHABLE_KEY);
                            connection.setRequestProperty(
                                    "Authorization", "Bearer " + idToken);
                            connection.setRequestProperty(
                                    "Content-Type", "application/json; charset=UTF-8");
                            connection.setRequestProperty("Accept", "application/json");
                            byte[] body = requestBody.toString().getBytes("UTF-8");
                            try (OutputStream output = connection.getOutputStream()) {
                                output.write(body);
                                output.flush();
                            }
                            int responseCode = connection.getResponseCode();
                            InputStream responseStream =
                                    responseCode >= 200 && responseCode < 300
                                            ? connection.getInputStream()
                                            : connection.getErrorStream();
                            StringBuilder responseText = new StringBuilder();
                            if (responseStream != null) {
                                try (BufferedReader reader = new BufferedReader(
                                        new InputStreamReader(
                                                responseStream, "UTF-8"))) {
                                    String line;
                                    while ((line = reader.readLine()) != null) {
                                        responseText.append(line);
                                    }
                                }
                            }
                            JSONObject responseJson =
                                    new JSONObject(responseText.toString());
                            if (responseCode >= 200 && responseCode < 300
                                    && responseJson.optBoolean("success", false)) {
                                String imageUrl =
                                        responseJson.optString("imageUrl", "");
                                if (imageUrl.isEmpty()) {
                                    throw new Exception(
                                            text("نشانی عکس از سرور دریافت نشد"));
                                }
                                runOnUiThread(() -> callback.onSuccess(imageUrl));
                            } else {
                                String error = responseJson.optString(
                                        "error", "HTTP " + responseCode);
                                runOnUiThread(() -> callback.onError(error));
                            }
                        } catch (Exception e) {
                            String error = e.getMessage() == null
                                    ? text("خطای ناشناخته در آپلود عکس")
                                    : e.getMessage();
                            runOnUiThread(() -> callback.onError(error));
                        } finally {
                            if (connection != null) {
                                connection.disconnect();
                            }
                        }
                    }).start();
                })
                .addOnFailureListener(e ->
                        callback.onError(text("دریافت توکن Firebase ناموفق بود")));
    }
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_STORY_MEDIA
                && resultCode == RESULT_OK
                && data != null
                && data.getData() != null) {
            selectedStoryMediaUri = data.getData();
            showStoryMediaCaptionDialog(selectedStoryMediaUri, selectedStoryMediaType);
            return;
        }
        if (requestCode == REQUEST_PICK_EXPERIENCE_VIDEO
                && resultCode == RESULT_OK && data != null && data.getData() != null) {
            selectedVideoUri = data.getData();
            selectedImageUri = null;
            imagePreview.setImageDrawable(null);
            imagePreview.setVisibility(View.GONE);
            imageStatus.setText(text("ویدیو انتخاب شد؛ هنگام انتشار بارگذاری می‌شود"));
            return;
        }
        if (requestCode == REQUEST_PICK_EXPERIENCE_IMAGE
                && resultCode == RESULT_OK
                && data != null
                && data.getData() != null) {
            selectedImageUri = data.getData();
            selectedVideoUri = null;
            try {
                imagePreview.setImageURI(selectedImageUri);
                imagePreview.setVisibility(View.VISIBLE);
                imageStatus.setText(text("عکس انتخاب شد؛ هنگام انتشار بارگذاری می‌شود"));
            } catch (Exception e) {
                selectedImageUri = null;
                imagePreview.setVisibility(View.GONE);
                imageStatus.setText(text("خواندن عکس ممکن نشد"));
                Toast.makeText(this, text("خواندن عکس ممکن نشد"), Toast.LENGTH_SHORT).show();
            }
        }
    }
    private String normalizeText(
            String value
    ) {
        if (value == null) {
            return "";
        }
        return value
                .trim()
                .replaceAll("\\s+", " ")
                .toLowerCase(
                        java.util.Locale.ROOT
                );
    }
    private void showEmptyMessage() {
        hasLoadedFirstExperiencePage = true;
        if (experienceFeedDocuments.isEmpty()) {
            refreshExperienceFeedAdapter();
        }
    }
    private boolean isExperienceVideoMostlyVisible(View video) {
        if (video == null || video.getHeight() <= 0) return false;
        android.graphics.Rect visibleRect = new android.graphics.Rect();
        return video.getGlobalVisibleRect(visibleRect)
                && visibleRect.height() >= video.getHeight() * 0.60f;
    }
    private void tryAutoStartFirstVisibleExperienceVideo() {
        VideoView candidate = pendingAutoStartExperienceVideo;
        TextView control = pendingAutoStartExperienceVideoControl;
        String key = pendingAutoStartExperienceVideoKey;
        if (firstFeedVideoAutoStarted || candidate == null || control == null
                || key == null || !isExperienceVideoMostlyVisible(candidate)) return;
        firstFeedVideoAutoStarted = true;
        autoStartedExperienceVideos.add(key);
        pendingAutoStartExperienceVideo = null;
        pendingAutoStartExperienceVideoControl = null;
        pendingAutoStartExperienceVideoKey = null;
        startFeedVideo(candidate, control, key);
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (candidate.isPlaying()) control.setVisibility(View.GONE);
        }, 1400);
    }
    private class ExperienceFeedAdapter extends RecyclerView.Adapter<ExperienceFeedAdapter.FeedViewHolder> {
        private static final int TYPE_HEADER = 0;
        private static final int TYPE_POST = 1;
        private static final int TYPE_EMPTY = 2;
        private static final int TYPE_FOOTER = 3;
        class FeedViewHolder extends RecyclerView.ViewHolder {
            final FrameLayout container;
            String boundKey;
            FeedViewHolder(FrameLayout itemView) {
                super(itemView);
                container = itemView;
            }
        }
        @Override
        public int getItemViewType(int position) {
            if (position == 0) return TYPE_HEADER;
            int postCount = experienceFeedDocuments.size();
            if (postCount == 0) return TYPE_EMPTY;
            if (position <= postCount) return TYPE_POST;
            return TYPE_FOOTER;
        }
        @Override
        public FeedViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            FrameLayout container = new FrameLayout(ExperienceListActivity.this);
            container.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return new FeedViewHolder(container);
        }
        @Override
        public void onBindViewHolder(FeedViewHolder holder, int position) {
            int type = getItemViewType(position);
            if (type == TYPE_HEADER) {
                if (holder.boundKey == null || !"__header__".equals(holder.boundKey)) {
                    holder.container.removeAllViews();
                    if (feedHeaderView.getParent() instanceof ViewGroup) {
                        ((ViewGroup) feedHeaderView.getParent()).removeView(feedHeaderView);
                    }
                    holder.container.addView(feedHeaderView, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    holder.boundKey = "__header__";
                }
                return;
            }
            if (type == TYPE_POST) {
                DocumentSnapshot document = experienceFeedDocuments.get(position - 1);
                String key = getExperienceUniqueKey(document) + "|"
                        + String.valueOf(document.getData() == null ? 0 : document.getData().hashCode());
                if (!key.equals(holder.boundKey)) {
                    releaseHolderVideo(holder);
                    holder.container.removeAllViews();
                    FirebaseUser currentUser = auth.getCurrentUser();
                    String uid = currentUser == null ? null : currentUser.getUid();
                    View card = createExperienceCard(document, uid);
                    FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    cardParams.setMargins(dp(1), dp(2), dp(1), dp(10));
                    holder.container.addView(card, cardParams);
                    holder.boundKey = key;
                }
                return;
            }
            releaseHolderVideo(holder);
            holder.container.removeAllViews();
            if (type == TYPE_EMPTY) {
                TextView empty = new TextView(ExperienceListActivity.this);
                empty.setText(text("هنوز تجربه‌ای منتشر نشده است.\n\n")
                        + text("اولین تجربه خود را ثبت کنید! ✍️"));
                empty.setTextSize(18);
                empty.setTextColor(secondaryTextColor());
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(dp(20), dp(45), dp(20), dp(45));
                holder.container.addView(empty);
                holder.boundKey = "__empty__";
            } else {
                Button more = new Button(ExperienceListActivity.this);
                more.setAllCaps(false);
                more.setText(isLoadingMoreExperiences
                        ? text("در حال بارگذاری…") : text("بارگذاری تجربه‌های بیشتر"));
                more.setTextSize(14);
                more.setTextColor(themeAccentColor());
                more.setOnClickListener(v -> loadMoreExperiences());
                FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
                params.setMargins(dp(8), dp(12), dp(8), dp(18));
                holder.container.addView(more, params);
                loadMoreExperiencesButton = more;
                holder.boundKey = "__footer__";
            }
        }
        @Override
        public int getItemCount() {
            int count = 1 + experienceFeedDocuments.size();
            if (experienceFeedDocuments.isEmpty()) {
                return count + (hasLoadedFirstExperiencePage ? 1 : 0);
            }
            if (hasMoreExperiences) return count + 1;
            return count;
        }
        private void releaseHolderVideo(FeedViewHolder holder) {
            if (activeExperienceVideo != null && isDescendantOf(holder.container, activeExperienceVideo)) {
                stopActiveExperienceVideo();
            }
            if (pendingAutoStartExperienceVideo != null
                    && isDescendantOf(holder.container, pendingAutoStartExperienceVideo)) {
                pendingAutoStartExperienceVideo = null;
                pendingAutoStartExperienceVideoControl = null;
                pendingAutoStartExperienceVideoKey = null;
            }
        }
        @Override
        public void onViewRecycled(FeedViewHolder holder) {
            releaseHolderVideo(holder);
            super.onViewRecycled(holder);
        }
    }
    private boolean isDescendantOf(ViewGroup parent, View child) {
        View current = child;
        while (current != null) {
            if (current == parent) return true;
            if (!(current.getParent() instanceof View)) break;
            current = (View) current.getParent();
        }
        return false;
    }
    // =========================================================
    // کارت حرفه‌ای تجربه
    // =========================================================
    private View createExperienceCard(
            DocumentSnapshot document,
            String currentUserId
    ) {
        String experienceTitle =
                document.getString("title");
        String experienceText =
                document.getString("text");
        String userId =
                document.getString("userId");
        if (experienceTitle == null ||
                experienceTitle.trim().isEmpty()) {
            experienceTitle =
                    text("بدون عنوان");
        }
        if (experienceText == null) {
            experienceText = "";
        }
        String experienceImageUrl = document.getString("imageUrl");
        if (experienceImageUrl == null || experienceImageUrl.trim().isEmpty()) {
            experienceImageUrl = document.getString("photoUrl");
        }
        String documentId =
                document.getId();
        // =====================================================
        // کارت اصلی
        // =====================================================
        LinearLayout card =
                new LinearLayout(this);
        card.setOrientation(
                LinearLayout.VERTICAL
        );
        card.setPadding(
                dp(12),
                dp(11),
                dp(12),
                dp(8)
        );
        GradientDrawable cardBackground =
                new GradientDrawable();
        cardBackground.setColor(cardSurfaceColor());
        cardBackground.setCornerRadius(
                dp(16)
        );
        cardBackground.setStroke(dp(1), themeBorderColor());
        card.setBackground(
                cardBackground
        );
        card.setElevation(
                dp(3)
        );
        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
        cardParams.setMargins(
                dp(1),
                dp(2),
                dp(1),
                dp(10)
        );
        card.setLayoutParams(cardParams);
        // =====================================================
        // ردیف پروفایل
        // =====================================================
        LinearLayout authorRow =
                new LinearLayout(this);
        authorRow.setOrientation(
                LinearLayout.HORIZONTAL
        );
        authorRow.setGravity(
                Gravity.CENTER_VERTICAL
        );
        authorRow.setPadding(
                dp(2),
                dp(1),
                dp(2),
                dp(8)
        );
        // =====================================================
        // عکس پروفایل دایره‌ای
        // =====================================================
        ImageView profileImage =
                new ImageView(this);
        profileImage.setScaleType(
                ImageView.ScaleType.CENTER_CROP
        );
        GradientDrawable imageBackground =
                new GradientDrawable();
        imageBackground.setColor(cardSurfaceColor());
        imageBackground.setShape(
                GradientDrawable.OVAL
        );
        imageBackground.setStroke(dp(2), themeBorderColor());
        profileImage.setBackground(
                imageBackground
        );
        // باعث می‌شود خود تصویر نیز داخل دایره بریده شود
        profileImage.setClipToOutline(true);
        // =====================================================
        // نام کاربر
        // =====================================================
        TextView authorName =
                new TextView(this);
        authorName.setText(
                text("کاربر")
        );
        authorName.setTextSize(16);
        authorName.setTextColor(primaryTextColor());
        authorName.setTypeface(
                Typeface.create(
                        "sans-serif-medium",
                        Typeface.BOLD
                )
        );
        authorName.setGravity(
                Gravity.CENTER_VERTICAL
        );
        authorName.setSingleLine(true);
        authorName.setEllipsize(
                android.text.TextUtils.TruncateAt.END
        );
        authorName.setPadding(
                dp(11),
                0,
                dp(4),
                0
        );
        FrameLayout postAvatarFrame = new FrameLayout(this);
        postAvatarFrame.addView(profileImage, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
        View postOnlineDot = makeOnlineDot(false);
        FrameLayout.LayoutParams postDotParams = new FrameLayout.LayoutParams(dp(12), dp(12), Gravity.BOTTOM | Gravity.RIGHT);
        postDotParams.setMargins(0, 0, 0, 0);
        postAvatarFrame.addView(postOnlineDot, postDotParams);
        authorRow.addView(postAvatarFrame, new LinearLayout.LayoutParams(dp(46), dp(46)));
        authorRow.addView(
                authorName,
                new LinearLayout.LayoutParams(
                        0,
                        dp(44),
                        1
                )
        );
        card.addView(authorRow);
        // =====================================================
        // گرفتن نام و عکس واقعی پروفایل
        // =====================================================
        if (userId != null &&
                !userId.trim().isEmpty()) {
            loadUserProfile(
                    userId,
                    authorName,
                    profileImage,
                    text("کاربر")
            );
            db.collection("users").document(userId).get().addOnSuccessListener(userStatus -> {
                boolean online = isUserRecentlyOnline(userStatus);
                setOnlineDot(postOnlineDot, online);
            });
        }
        // =====================================================
        // خط ظریف زیر مشخصات کاربر
        // =====================================================
        View separator =
                new View(this);
        separator.setBackgroundColor(themeBorderColor());
        card.addView(
                separator,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(1)
                )
        );
        // =====================================================
        // عنوان تجربه
        // =====================================================
        TextView experienceTitleView =
                new TextView(this);
        experienceTitleView.setText(
                experienceTitle
        );
        experienceTitleView.setTextSize(17);
        experienceTitleView.setTextColor(primaryTextColor());
        experienceTitleView.setTypeface(
                Typeface.create(
                        "sans-serif",
                        Typeface.BOLD
                )
        );
        experienceTitleView.setGravity(
                Gravity.RIGHT
        );
        experienceTitleView.setLineSpacing(
                dp(2),
                1.05f
        );
        experienceTitleView.setPadding(
                dp(5),
                dp(15),
                dp(5),
                dp(4)
        );
        card.addView(
                experienceTitleView
        );
        // =====================================================
        // متن تجربه
        // =====================================================
        TextView experience =
                new TextView(this);
        experience.setText(
                experienceText
        );
        experience.setTextSize(15);
        experience.setTextColor(primaryTextColor());
        experience.setTypeface(
                Typeface.create(
                        "sans-serif",
                        Typeface.NORMAL
                )
        );
        experience.setGravity(
                Gravity.RIGHT
        );
        experience.setLineSpacing(
                dp(4),
                1.08f
        );
        experience.setPadding(
                dp(5),
                dp(5),
                dp(5),
                dp(12)
        );
        card.addView(
                experience
        );
        FrameLayout videoFrameForActions = null;
        // پخش‌کننده ویدیوی فید: بدون حاشیه، کنترل مرکزی، صدای قابل کنترل و نوار ظریف پایین.
        String experienceVideoUrl = document.getString("videoUrl"); // سازگاری با پست‌های قدیمی
        String experienceVideoPath = document.getString("videoPath");
        if ((experienceVideoPath != null && !experienceVideoPath.trim().isEmpty())
                || (experienceVideoUrl != null && !experienceVideoUrl.trim().isEmpty())) {
            final String stableVideoPath = experienceVideoPath == null ? "" : experienceVideoPath.trim();
            final String stableVideoUrl = experienceVideoUrl == null ? "" : experienceVideoUrl.trim();
            final String videoKey = document.getId();
            FrameLayout videoFrame = new FrameLayout(this);
            videoFrameForActions = videoFrame;
            GradientDrawable videoFrameBackground = new GradientDrawable();
            videoFrameBackground.setColor(Color.BLACK);
            videoFrameBackground.setCornerRadius(dp(12));
            videoFrame.setBackground(videoFrameBackground);
            // VideoView uses a separate Surface; clipping its parent outline can hide the video
            // image on some Android devices while audio continues. Keep the frame unclipped.
            // قاب ویدیو با اندازه متوسط و نسبت نزدیک به 4:5؛ بدون بیرون‌زدگی از کارت.
            LinearLayout.LayoutParams videoFrameParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(320));
            // کارت برای متن و عنوان padding دارد؛ ویدیو را با حاشیه منفی افقی
            // تا لبه داخلی کارت گسترش می‌دهیم تا نوار خالی کناره‌ها باقی نماند.
            // ارتفاع فعلی 360 و سقف تطبیق نسبت تصویر 520 بدون تغییر حفظ می‌شوند.
            videoFrameParams.setMargins(-dp(12), dp(8), -dp(12), dp(12));
            VideoView experienceVideo = new VideoView(this);
            // از پوشاندن Surface ویدیو با پس‌زمینه خود VideoView جلوگیری می‌کنیم.
            experienceVideo.setBackgroundColor(Color.TRANSPARENT);
            videoFrame.addView(experienceVideo, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            // لایه مرکزی فقط هنگام توقف/بارگذاری دیده می‌شود.
            TextView centerPlay = new TextView(this);
            centerPlay.setText("▶");
            centerPlay.setTextColor(Color.WHITE);
            centerPlay.setTextSize(30);
            centerPlay.setGravity(Gravity.CENTER);
            centerPlay.setBackground(createVideoControlCircle());
            FrameLayout.LayoutParams centerParams = new FrameLayout.LayoutParams(dp(66), dp(66), Gravity.CENTER);
            videoFrame.addView(centerPlay, centerParams);
            // نوار پایین: ذخیره، صدا و پیشرفت باریک.
            LinearLayout bottomPanel = new LinearLayout(this);
            bottomPanel.setOrientation(LinearLayout.VERTICAL);
            bottomPanel.setPadding(dp(10), dp(3), dp(10), dp(4));
            bottomPanel.setBackgroundColor(0x66000000);
            FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
            videoFrame.addView(bottomPanel, bottomParams);
            SeekBar videoSeek = new SeekBar(this);
            videoSeek.setMax(1000);
            videoSeek.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.rgb(20, 190, 164)));
            videoSeek.setThumbTintList(android.content.res.ColorStateList.valueOf(Color.rgb(20, 190, 164)));
            videoSeek.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x88FFFFFF));
            LinearLayout.LayoutParams seekParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(20));
            bottomPanel.addView(videoSeek, seekParams);
            LinearLayout actionRow = new LinearLayout(this);
            actionRow.setGravity(Gravity.CENTER_VERTICAL);
            actionRow.setOrientation(LinearLayout.HORIZONTAL);
            TextView saveVideo = new TextView(this);
            saveVideo.setText("⇩"); saveVideo.setTextColor(Color.WHITE); saveVideo.setTextSize(23);
            saveVideo.setGravity(Gravity.CENTER); saveVideo.setContentDescription(text("ذخیره ویدیو"));
            actionRow.addView(saveVideo, new LinearLayout.LayoutParams(dp(42), dp(34)));
            TextView muteButton = new TextView(this);
            muteButton.setText("🔊"); muteButton.setTextColor(Color.WHITE); muteButton.setTextSize(17);
            muteButton.setGravity(Gravity.CENTER); muteButton.setContentDescription(text("روشن یا خاموش کردن صدا"));
            actionRow.addView(muteButton, new LinearLayout.LayoutParams(dp(42), dp(34)));
            TextView videoTime = new TextView(this);
            videoTime.setTextColor(Color.WHITE); videoTime.setTextSize(11);
            videoTime.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
            actionRow.addView(videoTime, new LinearLayout.LayoutParams(0, dp(30), 1));
            bottomPanel.addView(actionRow);
            final boolean[] seeking = {false};
            final boolean[] muted = {false};
            final boolean[] prepared = {false};
            final boolean[] completed = {false};
            final Runnable[] progressTask = new Runnable[1];
            Handler videoHandler = new Handler(Looper.getMainLooper());
            final Runnable[] hideCenterControl = new Runnable[1];
            hideCenterControl[0] = () -> {
                if (experienceVideo.isPlaying()) centerPlay.setVisibility(View.GONE);
            };
            progressTask[0] = () -> {
                if (!prepared[0]) return;
                int duration = experienceVideo.getDuration();
                int position = experienceVideo.getCurrentPosition();
                if (duration > 0) {
                    if (!seeking[0]) videoSeek.setProgress((int) (position * 1000L / duration));
                    videoTime.setText(formatVideoTime(position) + " / " + formatVideoTime(duration));
                }
                if (experienceVideo.isPlaying()) videoHandler.postDelayed(progressTask[0], 350);
            };
            videoSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onStartTrackingTouch(SeekBar bar) { seeking[0] = true; }
                public void onStopTrackingTouch(SeekBar bar) {
                    if (prepared[0] && experienceVideo.getDuration() > 0)
                        experienceVideo.seekTo((int) (bar.getProgress() * (long) experienceVideo.getDuration() / 1000L));
                    seeking[0] = false;
                }
                public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                    if (fromUser && prepared[0] && experienceVideo.getDuration() > 0)
                        videoTime.setText(formatVideoTime((int)(value * (long)experienceVideo.getDuration() / 1000L))
                                + " / " + formatVideoTime(experienceVideo.getDuration()));
                }
            });
            Runnable togglePlayback = () -> {
                videoHandler.removeCallbacks(hideCenterControl[0]);
                if (pendingAutoStartExperienceVideo == experienceVideo) {
                    pendingAutoStartExperienceVideo = null;
                    pendingAutoStartExperienceVideoControl = null;
                    pendingAutoStartExperienceVideoKey = null;
                    firstFeedVideoAutoStarted = true;
                }
                toggleFeedVideo(experienceVideo, centerPlay, videoKey);
                if (experienceVideo.isPlaying()) {
                    videoHandler.post(progressTask[0]);
                    videoHandler.postDelayed(hideCenterControl[0], 1400);
                }
            };
            centerPlay.setOnClickListener(v -> togglePlayback.run());
            // A tap on the playing picture reveals the pause control briefly; it does not
            // pause the video by itself. The centered control performs pause/resume.
            experienceVideo.setOnClickListener(v -> {
                if (experienceVideo.isPlaying()) {
                    videoHandler.removeCallbacks(hideCenterControl[0]);
                    centerPlay.setText("Ⅱ");
                    centerPlay.setVisibility(View.VISIBLE);
                    videoHandler.postDelayed(hideCenterControl[0], 1800);
                } else {
                    centerPlay.setText("▶");
                    centerPlay.setVisibility(View.VISIBLE);
                }
            });
            saveVideo.setOnClickListener(v -> new AlertDialog.Builder(ExperienceListActivity.this)
                    .setTitle(text("ذخیره ویدیو"))
                    .setMessage(text("آیا می‌خواهید این ویدیو در گوشی ذخیره شود؟"))
                    .setNegativeButton(text("لغو"), null)
                    .setPositiveButton(text("ذخیره کن"), (dialog, which) -> {
                        if (stableVideoPath.isEmpty()) {
                            Toast.makeText(ExperienceListActivity.this,
                                    text("ذخیره این ویدیوی قدیمی پشتیبانی نمی‌شود"), Toast.LENGTH_LONG).show();
                        } else saveExperienceVideo(stableVideoPath);
                    }).show());
            muteButton.setOnClickListener(v -> {
                muted[0] = !muted[0];
                if (prepared[0]) {
                    try {
                        android.media.MediaPlayer mp = (android.media.MediaPlayer) experienceVideo.getTag();
                        if (mp != null) mp.setVolume(muted[0] ? 0f : 1f, muted[0] ? 0f : 1f);
                    } catch (Exception ignored) { }
                }
                muteButton.setText(muted[0] ? "🔇" : "🔊");
            });
            experienceVideo.setOnPreparedListener(mp -> {
                prepared[0] = true;
                completed[0] = false;
                experienceVideo.setTag(mp);
                // حفظ نسبت تصویر اصلی داخل قاب 4:5؛ از کشیده‌شدن یا تغییر ناگهانی اندازه جلوگیری می‌شود.
                try { mp.setVideoScalingMode(android.media.MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT); }
                catch (Exception ignored) { }
                final int sourceVideoWidth = mp.getVideoWidth();
                final int sourceVideoHeight = mp.getVideoHeight();
                if (sourceVideoWidth <= 0 || sourceVideoHeight <= 0) {
                    Log.e("iNtajVideo", "Prepared media has no decoded video dimensions: " + videoKey);
                } else {
                    // قاب را دقیقاً با نسبت واقعی فایل تنظیم می‌کنیم؛ در نتیجه VideoView
                    // برای پرکردن قاب مجبور به ایجاد نوار سیاه در کناره‌ها نمی‌شود.
                    videoFrame.post(() -> {
                        int frameWidth = videoFrame.getWidth();
                        if (frameWidth > 0 && sourceVideoWidth > 0 && sourceVideoHeight > 0) {
                            int targetHeight = Math.round(
                                    frameWidth * (sourceVideoHeight / (float) sourceVideoWidth));
                            targetHeight = Math.max(dp(180), Math.min(targetHeight, dp(850)));
                            videoFrameParams.height = targetHeight;
                            videoFrame.setLayoutParams(videoFrameParams);
                        }
                    });
                }
                videoSeek.setProgress(0);
                videoTime.setText("00:00 / " + formatVideoTime(experienceVideo.getDuration()));
                mp.setLooping(false);
                mp.setVolume(muted[0] ? 0f : 1f, muted[0] ? 0f : 1f);
                // نخستین ویدیو فقط زمانی خودکار پخش می‌شود که واقعاً در دید کاربر باشد.
                if (!firstFeedVideoAutoStarted) {
                    pendingAutoStartExperienceVideo = experienceVideo;
                    pendingAutoStartExperienceVideoControl = centerPlay;
                    pendingAutoStartExperienceVideoKey = videoKey;
                    centerPlay.setVisibility(View.VISIBLE);
                    centerPlay.setText("▶");
                    tryAutoStartFirstVisibleExperienceVideo();
                } else {
                    centerPlay.setVisibility(View.VISIBLE);
                    centerPlay.setText("▶");
                }
            });
            experienceVideo.setOnCompletionListener(mp -> {
                completed[0] = true;
                videoHandler.removeCallbacks(hideCenterControl[0]);
                centerPlay.setVisibility(View.VISIBLE);
                centerPlay.setText("▶");
                videoSeek.setProgress(1000);
                videoHandler.removeCallbacks(progressTask[0]);
                if (activeExperienceVideo == experienceVideo) {
                    activeExperienceVideo = null;
                    activeExperienceVideoControl = null;
                }
            });
            experienceVideo.setOnErrorListener((mp, what, extra) -> {
                if (pendingAutoStartExperienceVideo == experienceVideo) {
                    pendingAutoStartExperienceVideo = null;
                    pendingAutoStartExperienceVideoControl = null;
                    pendingAutoStartExperienceVideoKey = null;
                }
                centerPlay.setVisibility(View.VISIBLE);
                centerPlay.setText("▶");
                Toast.makeText(ExperienceListActivity.this,
                        text("پخش ویدیو ممکن نشد؛ اتصال یا فرمت فایل را بررسی کنید."), Toast.LENGTH_LONG).show();
                return true;
            });
            if (!stableVideoPath.isEmpty()) loadPrivateExperienceVideo(stableVideoPath, experienceVideo);
            else experienceVideo.setVideoURI(Uri.parse(stableVideoUrl));
            card.addView(videoFrame, videoFrameParams);
        }
        // تصویر تجربه (در صورت وجود)
        if (experienceImageUrl != null && !experienceImageUrl.trim().isEmpty()) {
            ImageView experienceImage = new ImageView(this);
            // نمایش یکپارچه مانند فید فیسبوک؛ بدون نوار یا حاشیه خالی اطراف عکس.
            experienceImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
            experienceImage.setAdjustViewBounds(false);
            experienceImage.setBackgroundColor(Color.TRANSPARENT);
            LinearLayout.LayoutParams experienceImageParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(285));
            experienceImageParams.setMargins(dp(8), dp(8), dp(8), dp(14));
            card.addView(experienceImage, experienceImageParams);
            loadExperienceImage(experienceImageUrl, experienceImage);
            final String imageToOpen = experienceImageUrl;
            experienceImage.setOnClickListener(v -> showExperienceImage(imageToOpen));
        }
        // =====================================================
        // ردیف لایک + تاریخ
        // =====================================================
        LinearLayout likeRow =
                new LinearLayout(this);
        likeRow.setOrientation(
                LinearLayout.HORIZONTAL
        );
        likeRow.setGravity(
                Gravity.CENTER_VERTICAL
        );
        likeRow.setPadding(
                dp(2),
                dp(2),
                dp(2),
                dp(3)
        );
        // واکنش یکپارچه: لمس کوتاه لایک، نگه‌داشتن برای انتخاب لایک یا قلب
        TextView likeButton = new TextView(this);
        likeButton.setText(text("👍 واکنش"));
        likeButton.setTextSize(14);
        likeButton.setTextColor(Color.rgb(22, 105, 177));
        likeButton.setGravity(Gravity.CENTER);
        likeButton.setPadding(dp(8), 0, dp(8), 0);
        likeButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        likeButton.setBackground(createReactionBackground(
                Color.rgb(239, 247, 255), Color.rgb(193, 220, 246)));
        likeRow.addView(likeButton, new LinearLayout.LayoutParams(dp(92), dp(36)));
        TextView heartButton = new TextView(this);
        heartButton.setText("♡");
        heartButton.setTextSize(22);
        heartButton.setTextColor(Color.rgb(211, 48, 72));
        heartButton.setGravity(Gravity.CENTER);
        heartButton.setContentDescription(text("❤️ قلب"));
        likeRow.addView(heartButton, new LinearLayout.LayoutParams(dp(38), dp(36)));
        TextView likeCount = new TextView(this);
        likeCount.setText(text("۰")); likeCount.setTextSize(13);
        likeCount.setTextColor(secondaryTextColor());
        likeCount.setGravity(Gravity.CENTER_VERTICAL);
        likeCount.setPadding(dp(4), 0, dp(8), 0);
        likeRow.addView(likeCount, new LinearLayout.LayoutParams(dp(25), dp(36)));
        TextView heartCount = new TextView(this);
        heartCount.setText(text("۰")); heartCount.setTextSize(13);
        heartCount.setTextColor(Color.rgb(211, 48, 72));
        heartCount.setGravity(Gravity.CENTER_VERTICAL);
        heartCount.setPadding(dp(2), 0, dp(5), 0);
        likeRow.addView(heartCount, new LinearLayout.LayoutParams(dp(25), dp(36)));
        likeCount.setOnClickListener(v -> showReactors(document.getReference(), "all"));
        heartCount.setOnClickListener(v -> showReactors(document.getReference(), "all"));
        likeButton.setOnClickListener(v -> {
            if (currentUserId == null) {
                Toast.makeText(ExperienceListActivity.this, text("برای لایک کردن وارد حساب شوید"), Toast.LENGTH_SHORT).show();
                return;
            }
            toggleLike(document, currentUserId, likeButton, likeCount);
        });
        likeButton.setOnLongClickListener(v -> {
            if (currentUserId == null) {
                Toast.makeText(ExperienceListActivity.this, text("برای لایک کردن وارد حساب شوید"), Toast.LENGTH_SHORT).show();
                return true;
            }
            LinearLayout chooser = new LinearLayout(ExperienceListActivity.this);
            chooser.setOrientation(LinearLayout.HORIZONTAL);
            chooser.setGravity(Gravity.CENTER);
            chooser.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            chooser.setPadding(dp(16), dp(16), dp(16), dp(16));
            GradientDrawable chooserBg = new GradientDrawable();
            chooserBg.setColor(cardSurfaceColor());
            chooserBg.setCornerRadius(dp(22));
            chooserBg.setStroke(dp(1), themeBorderColor());
            chooser.setBackground(chooserBg);
            TextView likeChoice = new TextView(ExperienceListActivity.this);
            likeChoice.setText("👍  " + text("لایک"));
            likeChoice.setTextSize(15);
            likeChoice.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            likeChoice.setTextColor(Color.rgb(31, 105, 178));
            likeChoice.setGravity(Gravity.CENTER);
            likeChoice.setBackground(createReactionBackground(
                    Color.rgb(235, 245, 255), Color.rgb(174, 211, 245)));
            TextView heartChoice = new TextView(ExperienceListActivity.this);
            heartChoice.setText("❤️  " + text("قلب"));
            heartChoice.setTextSize(15);
            heartChoice.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            heartChoice.setTextColor(Color.rgb(190, 45, 72));
            heartChoice.setGravity(Gravity.CENTER);
            heartChoice.setBackground(createReactionBackground(
                    Color.rgb(255, 239, 243), Color.rgb(246, 190, 203)));
            LinearLayout.LayoutParams reactionChoiceParams =
                    new LinearLayout.LayoutParams(0, dp(48), 1);
            chooser.addView(likeChoice, reactionChoiceParams);
            LinearLayout.LayoutParams heartParams =
                    new LinearLayout.LayoutParams(0, dp(48), 1);
            heartParams.setMargins(dp(10), 0, 0, 0);
            chooser.addView(heartChoice, heartParams);
            AlertDialog reactionDialog = new AlertDialog.Builder(ExperienceListActivity.this)
                    .setView(chooser).create();
            likeChoice.setOnClickListener(choice -> { reactionDialog.dismiss(); toggleLike(document, currentUserId, likeButton, likeCount); });
            heartChoice.setOnClickListener(choice -> { reactionDialog.dismiss(); toggleHeart(document, currentUserId, heartButton, heartCount); });
            reactionDialog.show();
            if (reactionDialog.getWindow() != null) {
                reactionDialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
                reactionDialog.getWindow().setLayout(
                        Math.min(getResources().getDisplayMetrics().widthPixels - dp(40), dp(340)),
                        ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            return true;
        });
        // =====================================================
        // تاریخ و ساعت
        // =====================================================
        TextView dateTime =
                new TextView(this);
        dateTime.setText(
                getExperienceDateTime(
                        document
                )
        );
        dateTime.setTextSize(10);
        dateTime.setTextColor(secondaryTextColor());
        dateTime.setGravity(
                Gravity.CENTER_VERTICAL |
                        Gravity.RIGHT
        );
        dateTime.setSingleLine(true);
        dateTime.setEllipsize(
                android.text.TextUtils.TruncateAt.END
        );
        LinearLayout.LayoutParams dateParams =
                new LinearLayout.LayoutParams(
                        0,
                        dp(35),
                        1
                );
        likeRow.addView(
                dateTime,
                dateParams
        );
        card.addView(likeRow);
        // وضعیت جداگانهٔ لایک و قلب
        loadLikeStatus(document, currentUserId, likeButton, likeCount);
        loadHeartStatus(document, heartButton, heartCount);
        heartButton.setOnClickListener(v -> {
            if (currentUserId == null || currentUserId.trim().isEmpty()) {
                Toast.makeText(ExperienceListActivity.this,
                        text("برای لایک کردن وارد حساب شوید"), Toast.LENGTH_SHORT).show();
                return;
            }
            toggleHeart(document, currentUserId, heartButton, heartCount);
        });
        // کامنت و اشتراک‌گذاری مستقیماً روی کارت اصلی
        LinearLayout socialRow = new LinearLayout(this);
        socialRow.setOrientation(LinearLayout.HORIZONTAL);
        socialRow.setGravity(Gravity.CENTER_VERTICAL);
        socialRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView commentsButton = new TextView(this);
        commentsButton.setText(text("💬 کامنت"));
        commentsButton.setTextSize(13);
        commentsButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        commentsButton.setTextColor(themeAccentColor());
        commentsButton.setGravity(Gravity.CENTER);
        commentsButton.setPadding(dp(8), dp(8), dp(8), dp(8));
        commentsButton.setElevation(dp(2));
        commentsButton.setBackground(createReactionBackground(
                Color.rgb(235, 248, 250), Color.rgb(125, 195, 205)));
        TextView shareButtonCard = new TextView(this);
        shareButtonCard.setText(text("↗ اشتراک‌گذاری"));
        shareButtonCard.setTextSize(13);
        shareButtonCard.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        shareButtonCard.setTextColor(isDarkThemePalette()
                ? primaryTextColor() : Color.rgb(113, 83, 25));
        shareButtonCard.setGravity(Gravity.CENTER);
        shareButtonCard.setPadding(dp(8), dp(8), dp(8), dp(8));
        shareButtonCard.setElevation(dp(2));
        shareButtonCard.setBackground(createReactionBackground(
                Color.rgb(255, 249, 231), Color.rgb(220, 190, 115)));
        TextView savePostButton = new TextView(this);
        savePostButton.setText(text("🔖 ذخیره"));
        savePostButton.setTextSize(13);
        savePostButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        savePostButton.setTextColor(primaryTextColor());
        savePostButton.setGravity(Gravity.CENTER);
        savePostButton.setPadding(dp(6), dp(8), dp(6), dp(8));
        savePostButton.setElevation(dp(2));
        savePostButton.setBackground(createReactionBackground(
                cardSurfaceColor(), themeAccentColor()));
        savePostButton.setContentDescription(text("🔖 ذخیره"));
        LinearLayout.LayoutParams commentParams = new LinearLayout.LayoutParams(0, dp(44), 1);
        commentParams.setMargins(dp(3), dp(5), dp(3), dp(2));
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0, dp(44), 1);
        saveParams.setMargins(dp(3), dp(5), dp(3), dp(2));
        LinearLayout.LayoutParams shareParams = new LinearLayout.LayoutParams(0, dp(44), 1);
        shareParams.setMargins(dp(3), dp(5), dp(3), dp(2));
        socialRow.addView(commentsButton, commentParams);
        socialRow.addView(savePostButton, saveParams);
        socialRow.addView(shareButtonCard, shareParams);
        card.addView(socialRow);
        loadCommentCount(document.getReference(), commentsButton);
        loadSavedExperienceStatus(document.getId(), savePostButton);
        savePostButton.setOnClickListener(v -> toggleSavedExperience(document, savePostButton));
        commentsButton.setOnClickListener(v -> showComments(document.getReference(), commentsButton));
        // نسخه‌های ثابت برای استفاده داخل lambda اشتراک‌گذاری
        final String shareTitle = experienceTitle;
        final String shareText = experienceText;
        final String shareImageUrl = experienceImageUrl;
        shareButtonCard.setOnClickListener(v -> shareExperience(
                detailSafe(shareTitle),
                detailSafe(shareText),
                shareImageUrl
        ));
        // نوار شناور اختصاصی ویدیو: واکنش، کامنت، نشانک و اشتراک‌گذاری روی خود ویدیو.
        // برای تجربه‌های متنی/عکسی، ردیف استاندارد پایین کارت بدون تغییر باقی می‌ماند.
        if (videoFrameForActions != null) {
            likeButton.setVisibility(View.GONE);
            heartButton.setVisibility(View.GONE);
            likeCount.setVisibility(View.GONE);
            heartCount.setVisibility(View.GONE);
            socialRow.setVisibility(View.GONE);
            LinearLayout actionRail = new LinearLayout(this);
            actionRail.setOrientation(LinearLayout.VERTICAL);
            actionRail.setGravity(Gravity.CENTER_HORIZONTAL);
            actionRail.setPadding(dp(3), dp(8), dp(3), dp(8));
            GradientDrawable railBackground = new GradientDrawable();
            railBackground.setColor(0x77000000);
            railBackground.setCornerRadius(dp(25));
            railBackground.setStroke(dp(1), 0x33FFFFFF);
            actionRail.setBackground(railBackground);
            actionRail.setElevation(dp(5));
            FrameLayout.LayoutParams railParams = new FrameLayout.LayoutParams(
                    dp(62), ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            railParams.setMargins(0, 0, dp(8), dp(8));
            // آواتار کوچک از همان اطلاعات پروفایل موجود؛ مسیر ویرایش عکس جداگانه‌ای اضافه نمی‌شود.
            FrameLayout avatarHolder = new FrameLayout(this);
            ImageView videoAuthorAvatar = new ImageView(this);
            videoAuthorAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable avatarShape = new GradientDrawable();
            avatarShape.setShape(GradientDrawable.OVAL);
            avatarShape.setColor(cardSurfaceColor());
            avatarShape.setStroke(dp(2), Color.WHITE);
            videoAuthorAvatar.setBackground(avatarShape);
            videoAuthorAvatar.setClipToOutline(true);
            avatarHolder.addView(videoAuthorAvatar, new FrameLayout.LayoutParams(dp(43), dp(43), Gravity.CENTER));
            TextView avatarFallbackName = new TextView(this);
            avatarFallbackName.setVisibility(View.GONE);
            if (userId != null && !userId.trim().isEmpty()) {
                loadUserProfile(userId, avatarFallbackName, videoAuthorAvatar, text("کاربر"));
            } else if (profileImage.getDrawable() != null) {
                videoAuthorAvatar.setImageDrawable(profileImage.getDrawable());
            }
            avatarHolder.setContentDescription(text("پروفایل"));
            avatarHolder.setOnClickListener(v -> {
                if (userId != null && !userId.trim().isEmpty()) {
                    showPublicProfile(userId, authorName.getText().toString(), "");
                }
            });
            LinearLayout.LayoutParams avatarRailParams = new LinearLayout.LayoutParams(dp(48), dp(52));
            avatarRailParams.bottomMargin = dp(5);
            actionRail.addView(avatarHolder, avatarRailParams);
            LinearLayout likeAction = createVideoOverlayAction("♡", text("واکنش"));
            LinearLayout commentAction = createVideoOverlayAction("💬", text("کامنت"));
            LinearLayout saveAction = createVideoOverlayAction("🔖", text("ذخیره"));
            LinearLayout shareAction = createVideoOverlayAction("↗", text("اشتراک‌گذاری"));
            TextView saveOverlayCaption = (TextView) saveAction.getChildAt(2);
            savePostButton.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    boolean isSaved = s != null && s.toString().equals(text("🔖 ذخیره‌شده"));
                    saveOverlayCaption.setText(isSaved ? text("ذخیره‌شده") : text("ذخیره"));
                }
                @Override public void afterTextChanged(Editable editable) { }
            });
            TextView overlayLikeCount = (TextView) likeAction.getTag();
            TextView overlayHeartSymbol = (TextView) likeAction.getChildAt(0);
            TextView overlayCommentCount = (TextView) commentAction.getTag();
            bindVideoOverlayCount(heartCount, overlayLikeCount, false);
            boolean initiallyHearted = "♥".contentEquals(heartButton.getText());
            overlayHeartSymbol.setText(initiallyHearted ? "♥" : "♡");
            overlayHeartSymbol.setTextColor(initiallyHearted
                    ? Color.rgb(255, 55, 85) : Color.WHITE);
            heartButton.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                    boolean active = value != null && "♥".contentEquals(value);
                    overlayHeartSymbol.setText(active ? "♥" : "♡");
                    overlayHeartSymbol.setTextColor(active ? Color.rgb(255, 55, 85) : Color.WHITE);
                }
                @Override public void afterTextChanged(Editable value) { }
            });
            bindVideoOverlayCount(commentsButton, overlayCommentCount, true);
            likeAction.setContentDescription(text("واکنش"));
            commentAction.setContentDescription(text("کامنت"));
            saveAction.setContentDescription(text("ذخیره"));
            shareAction.setContentDescription(text("اشتراک‌گذاری"));
            likeAction.setOnClickListener(v -> heartButton.performClick());
            commentAction.setOnClickListener(v -> commentsButton.performClick());
            saveAction.setOnClickListener(v -> savePostButton.performClick());
            shareAction.setOnClickListener(v -> shareButtonCard.performClick());
            actionRail.addView(likeAction);
            actionRail.addView(commentAction);
            actionRail.addView(saveAction);
            actionRail.addView(shareAction);
            videoFrameForActions.addView(actionRail, railParams);
        }
        // جزئیات برای همه کاربران؛ ویرایش و حذف فقط داخل صفحه جزئیات و برای مالک
        Button detailsButton = new Button(this);
        detailsButton.setText(text("⋮ گزینه‌های تجربه"));
        detailsButton.setTextSize(13);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        detailsParams.setMargins(0, dp(5), 0, 0);
        card.addView(detailsButton, detailsParams);
        final String detailTitle = experienceTitle;
        final String detailText = experienceText;
        final String detailImageUrl = experienceImageUrl;
        final boolean isMyExperience = currentUserId != null && userId != null
                && currentUserId.equals(userId);
        detailsButton.setOnClickListener(v -> showExperienceDetails(
                documentId, detailTitle, detailText, detailImageUrl,
                getExperienceDateTime(document), isMyExperience, card));
        return card;
    }
    // =========================================================
    // جزئیات کامل تجربه + ویرایش/حذف فقط برای مالک
    // =========================================================
    private void showExperienceDetails(
            String documentId,
            String titleValue,
            String bodyValue,
            String imageUrl,
            String dateValue,
            boolean isOwner,
            View cardToRemove) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(13), dp(8), dp(13), dp(8));
        scroll.addView(box);
        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setAdjustViewBounds(true);
            box.addView(image, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(250)));
            loadExperienceImage(imageUrl, image);
            image.setOnClickListener(v -> showExperienceImage(imageUrl));
            // دکمهٔ ذخیرهٔ عکس در گالری، داخل جزئیات تجربه
            Button saveImageButton = new Button(this);
            saveImageButton.setText(text("⬇️ ذخیره عکس در گالری"));
            saveImageButton.setTextSize(14);
            saveImageButton.setAllCaps(false);
            saveImageButton.setTextColor(Color.WHITE);
            android.graphics.drawable.GradientDrawable saveBg =
                    new android.graphics.drawable.GradientDrawable();
            saveBg.setColor(Color.rgb(12, 125, 105));
            saveBg.setCornerRadius(dp(14));
            saveImageButton.setBackground(saveBg);
            LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
            saveParams.gravity = Gravity.CENTER_HORIZONTAL;
            saveParams.setMargins(0, dp(6), 0, dp(6));
            saveImageButton.setTextSize(12);
            saveImageButton.setPadding(dp(13), 0, dp(13), 0);
            saveImageButton.setCompoundDrawablePadding(dp(4));
            box.addView(saveImageButton, saveParams);
            saveImageButton.setOnClickListener(v -> saveExperienceImage(imageUrl));
        }
        TextView titleView = new TextView(this);
        titleView.setText(titleValue == null ? text("بدون عنوان") : titleValue);
        titleView.setTextSize(19);
        titleView.setTextColor(primaryTextColor());
        titleView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        titleView.setGravity(Gravity.RIGHT);
        titleView.setPadding(0, dp(12), 0, dp(8));
        box.addView(titleView);
        TextView bodyView = new TextView(this);
        bodyView.setText(bodyValue == null ? "" : bodyValue);
        bodyView.setTextSize(16);
        bodyView.setTextColor(primaryTextColor());
        bodyView.setGravity(Gravity.RIGHT);
        bodyView.setLineSpacing(dp(4), 1.08f);
        box.addView(bodyView);
        if (dateValue != null && !dateValue.isEmpty()) {
            TextView dateView = new TextView(this);
            dateView.setText(dateValue);
            dateView.setTextSize(12);
            dateView.setTextColor(secondaryTextColor());
            dateView.setPadding(0, dp(12), 0, dp(4));
            box.addView(dateView);
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(text("⋮ گزینه‌های تجربه"))
                .setView(scroll)
                .setNegativeButton(text("بستن"), null)
                .create();
        if (isOwner) {
            dialog.setButton(AlertDialog.BUTTON_NEUTRAL, text("✏️ ویرایش"),
                    (d, which) -> {
                        Intent intent = new Intent(ExperienceListActivity.this,
                                EditExperienceActivity.class);
                        intent.putExtra("documentId", documentId);
                        intent.putExtra("title", titleValue == null ? "" : titleValue);
                        intent.putExtra("text", bodyValue == null ? "" : bodyValue);
                        startActivity(intent);
                    });
            dialog.setButton(AlertDialog.BUTTON_POSITIVE, text("🗑️ حذف"),
                    (d, which) -> new AlertDialog.Builder(ExperienceListActivity.this)
                            .setMessage(text("مطمئن هستید این تجربه حذف شود؟"))
                            .setNegativeButton(text("لغو"), null)
                            .setPositiveButton(text("حذف"), (confirm, choice) ->
                                    {
                                        showOperationProgress(text("در حال حذف تجربه…"));
                                        db.collection("experiences").document(documentId).delete()
                                            .addOnSuccessListener(unused -> {
                                                dismissOperationProgress();
                                                Toast.makeText(ExperienceListActivity.this,
                                                        text("تجربه حذف شد 🗑️"), Toast.LENGTH_SHORT).show();
                                                if (cardToRemove.getParent() instanceof ViewGroup) {
                                                    ((ViewGroup) cardToRemove.getParent()).removeView(cardToRemove);
                                                }
                                            })
                                            .addOnFailureListener(e -> {
                                                dismissOperationProgress();
                                                Toast.makeText(ExperienceListActivity.this,
                                                    text("خطا در حذف تجربه"), Toast.LENGTH_LONG).show();
                                            });
                                    })
                            .show());
        }
        dialog.show();
        if (isOwner) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(themeAccentColor());
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Color.rgb(190, 45, 55));
        }
    }
    private void showExperienceImage(String imageUrl) {
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setAdjustViewBounds(true);
        image.setBackgroundColor(Color.BLACK);
        loadExperienceImage(imageUrl, image);
        int maxHeight = (int)(getResources().getDisplayMetrics().heightPixels * 0.72f);
        new AlertDialog.Builder(this)
                .setTitle(text("تصویر تجربه"))
                .setView(image)
                .setNegativeButton(text("بستن"), null)
                .setPositiveButton(text("⬇️ ذخیره در گالری"),
                        (dialog, which) -> saveExperienceImage(imageUrl))
                .show();
    }
    /**
     * دانلود عکس تجربه و ذخیرهٔ آن در پوشهٔ Pictures/Tajrobehha؛
     * در اندروید ۱۰ به بالا از MediaStore استفاده می‌شود و اجازهٔ ذخیره‌سازی
     * جداگانه لازم نیست.
     */
    private void saveExperienceImage(String imageUrl) {
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            Toast.makeText(this, text("آدرس عکس موجود نیست"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Toast.makeText(this,
                    text("برای ذخیره در گالری، نسخهٔ جدید برنامه را نصب کنید"),
                    Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, text("در حال ذخیره عکس..."), Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            Bitmap bitmap = null;
            try {
                HttpURLConnection connection =
                        (HttpURLConnection) new URL(imageUrl).openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setInstanceFollowRedirects(true);
                try (InputStream input = connection.getInputStream()) {
                    bitmap = BitmapFactory.decodeStream(input);
                } finally {
                    connection.disconnect();
                }
                if (bitmap == null) throw new IOException(text("تصویر قابل خواندن نیست"));
                String fileName = "Tajrobehha_" + System.currentTimeMillis() + ".jpg";
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                values.put(MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/Tajrobehha");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
                android.net.Uri imageUri = getContentResolver().insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (imageUri == null) throw new IOException(text("ذخیره‌سازی شروع نشد"));
                try (OutputStream output = getContentResolver().openOutputStream(imageUri)) {
                    if (output == null || !bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output)) {
                        getContentResolver().delete(imageUri, null, null);
                        throw new IOException(text("نوشتن تصویر انجام نشد"));
                    }
                }
                ContentValues finished = new ContentValues();
                finished.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContentResolver().update(imageUri, finished, null, null);
                runOnUiThread(() -> Toast.makeText(ExperienceListActivity.this,
                        text("عکس با موفقیت در گالری ذخیره شد 📸"), Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(ExperienceListActivity.this,
                        text("ذخیره عکس ناموفق بود؛ اتصال اینترنت را بررسی کنید"),
                        Toast.LENGTH_LONG).show());
            } finally {
                if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
            }
        }).start();
    }
    private String experienceCacheKey(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes("UTF-8"));
            StringBuilder out = new StringBuilder();
            for (byte b : digest) out.append(String.format(java.util.Locale.US, "%02x", b));
            return out.toString();
        } catch (Exception e) {
            return Integer.toHexString(String.valueOf(value).hashCode());
        }
    }
    // تصاویر مشاهده‌شده در فضای دائمی خصوصی برنامه ذخیره می‌شوند تا آفلاین باقی بمانند.
    private File experienceCacheDir(String type) {
        String folderName = "tajro_" + type + "_cache";
        File dir = new File(getFilesDir(), folderName);
        if (!dir.exists()) {
            // کش نسخه قبلی را به محل دائمی منتقل می‌کنیم تا دانلودهای قبلی از دست نروند.
            File legacy = new File(getCacheDir(), folderName);
            if (legacy.isDirectory()) {
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
                File[] oldFiles = legacy.listFiles();
                if (oldFiles != null) {
                    for (File oldFile : oldFiles) {
                        File destination = new File(dir, oldFile.getName());
                        if (!destination.exists()) oldFile.renameTo(destination);
                    }
                }
            }
        }
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }
    // فایل ویدیوی مشاهده‌شده در حافظه خصوصی برنامه نگهداری می‌شود؛ به گالری منتقل نمی‌شود.
    private File getCachedPrivateVideo(String videoPath) {
        File dir = experienceCacheDir("videos");
        File file = new File(dir, experienceCacheKey(videoPath) + ".mp4");
        if (file.isFile() && file.length() > 0
                && file.length() <= MAX_STORY_VIDEO_BYTES) {
            file.setLastModified(System.currentTimeMillis());
            return file;
        }
        return null;
    }
    // دانلود پس‌زمینه برای تماشای آفلاین در دفعات بعد؛ فایل ناقص هرگز به‌عنوان ویدیوی کامل استفاده نمی‌شود.
    private void cachePrivateVideoFromUrl(String signedUrl, String videoPath) {
        if (signedUrl == null || signedUrl.trim().isEmpty()
                || videoPath == null || videoPath.trim().isEmpty()) return;
        File existing = getCachedPrivateVideo(videoPath);
        if (existing != null) return;
        final String cacheKey = experienceCacheKey(videoPath);
        if (!videosBeingCached.add(cacheKey)) return;
        new Thread(() -> {
            HttpURLConnection connection = null;
            File dir = experienceCacheDir("videos");
            File target = new File(dir, cacheKey + ".mp4");
            File temp = new File(dir, cacheKey + ".mp4.part");
            try {
                connection = (HttpURLConnection) new URL(signedUrl).openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(90000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty("Accept-Encoding", "identity");
                int code = connection.getResponseCode();
                if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
                long declared = connection.getContentLengthLong();
                if (declared > MAX_STORY_VIDEO_BYTES) throw new IOException("Video cache limit exceeded");
                long total = 0L;
                try (InputStream in = connection.getInputStream();
                     FileOutputStream out = new FileOutputStream(temp, false)) {
                    byte[] buffer = new byte[64 * 1024];
                    int count;
                    while ((count = in.read(buffer)) != -1) {
                        total += count;
                        if (total > MAX_STORY_VIDEO_BYTES) throw new IOException("Video cache limit exceeded");
                        out.write(buffer, 0, count);
                    }
                    out.flush();
                    out.getFD().sync();
                }
                if (total <= 0 || (declared > 0 && total != declared)) {
                    throw new IOException("Incomplete video cache");
                }
                if (target.exists()) target.delete();
                if (!temp.renameTo(target)) throw new IOException("Could not finalize video cache");
                trimExperienceCache(dir, MAX_OFFLINE_VIDEO_CACHE_BYTES);
                Log.i("ExperiencesOffline", "Video cached for offline playback: " + cacheKey);
            } catch (Exception e) {
                // لینک امضاشده ممکن است منقضی شود؛ فایل ناقص پاک می‌شود و دفعه بعد دوباره دریافت خواهد شد.
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
                Log.w("ExperiencesOffline", "Video could not be cached for offline playback", e);
            } finally {
                if (connection != null) connection.disconnect();
                videosBeingCached.remove(cacheKey);
            }
        }, "intaj-video-cache").start();
    }
    // ذخیره دائمی عکس؛ دانلود نیمه‌تمام با Range در تلاش بعدی ادامه می‌یابد.
    private File cacheExperienceImage(String url) {
        File dir = experienceCacheDir("images");
        File target = new File(dir, experienceCacheKey(url));
        if (target.isFile() && target.length() > 0) {
            target.setLastModified(System.currentTimeMillis());
            return target;
        }
        HttpURLConnection connection = null;
        File temp = new File(dir, target.getName() + ".tmp");
        try {
            long offset = temp.isFile() ? temp.length() : 0L;
            if (offset > 15L * 1024L * 1024L) { temp.delete(); offset = 0L; }
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(20000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("Accept-Encoding", "identity");
            if (offset > 0) connection.setRequestProperty("Range", "bytes=" + offset + "-");
            int code = connection.getResponseCode();
            if (offset > 0 && code == HttpURLConnection.HTTP_OK) {
                temp.delete();
                offset = 0L;
            } else if (offset > 0 && code != HttpURLConnection.HTTP_PARTIAL) {
                return null;
            } else if (offset == 0 && (code < 200 || code >= 300)) {
                return null;
            }
            long declared = connection.getContentLengthLong();
            if (declared > 15L * 1024L * 1024L || offset + Math.max(0L, declared) > 15L * 1024L * 1024L) return null;
            long total = offset;
            try (InputStream in = connection.getInputStream();
                 FileOutputStream out = new FileOutputStream(temp, offset > 0)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    total += count;
                    if (total > 15L * 1024L * 1024L) throw new IOException("Image too large");
                    out.write(buffer, 0, count);
                }
                out.flush();
                out.getFD().sync();
            }
            if (total == 0) { temp.delete(); return null; }
            String contentRange = connection.getHeaderField("Content-Range");
            if (code == HttpURLConnection.HTTP_PARTIAL && contentRange != null) {
                int slash = contentRange.lastIndexOf('/');
                if (slash > 0) {
                    try {
                        long expected = Long.parseLong(contentRange.substring(slash + 1).trim());
                        if (expected > total || expected != total) return null;
                    } catch (NumberFormatException ignored) { }
                }
            }
            if (!temp.renameTo(target)) return null;
            return target;
        } catch (Exception e) {
            // فایل .tmp حفظ می‌شود تا پس از برگشت اینترنت ادامه دانلود ممکن باشد.
            Log.w("ExperiencesOffline", "Image download interrupted; partial file retained", e);
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
    private void trimExperienceCache(File dir, long maxBytes) {
        File[] files = dir.listFiles();
        if (files == null) return;
        long total = 0;
        for (File file : files) if (file.isFile() && !file.getName().endsWith(".tmp")) total += file.length();
        java.util.Arrays.sort(files, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (File file : files) {
            if (total <= maxBytes) break;
            if (!file.isFile()) continue;
            long size = file.length();
            if (file.delete()) total -= size;
        }
    }
    private void loadExperienceImage(String imageUrl, ImageView imageView) {
        if (imageUrl == null || imageUrl.trim().isEmpty() || imageView == null) return;
        final String key = imageUrl.trim();
        imageView.setTag(key);
        IMAGE_EXECUTOR.execute(() -> {
            Bitmap bitmap = null;
            try {
                File cached = cacheExperienceImage(key);
                if (cached != null) {
                    BitmapFactory.Options bounds = new BitmapFactory.Options();
                    bounds.inJustDecodeBounds = true;
                    BitmapFactory.decodeFile(cached.getAbsolutePath(), bounds);
                    int sample = 1;
                    while (bounds.outWidth / sample > 1200 || bounds.outHeight / sample > 1800) sample *= 2;
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inSampleSize = sample;
                    options.inPreferredConfig = Bitmap.Config.RGB_565;
                    bitmap = BitmapFactory.decodeFile(cached.getAbsolutePath(), options);
                }
            } catch (Exception ignored) { }
            final Bitmap loaded = bitmap;
            if (loaded != null) runOnUiThread(() -> {
                if (!isFinishing() && key.equals(imageView.getTag())) imageView.setImageBitmap(loaded);
                else if (!loaded.isRecycled()) loaded.recycle();
            });
        });
    }
    // =========================================================
    // لایک
    // =========================================================
    private String detailSafe(String value) { return value == null ? "" : value; }
    private void shareExperience(String title, String body, String imageUrl) {
        StringBuilder out = new StringBuilder();
        if (!title.trim().isEmpty()) out.append(title.trim()).append("\n\n");
        out.append(body == null ? "" : body.trim());
        if (imageUrl != null && !imageUrl.trim().isEmpty()) out.append("\n\n").append(imageUrl.trim());
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, out.toString());
        startActivity(Intent.createChooser(intent, text("اشتراک‌گذاری تجربه")));
    }
    private void loadCommentCount(DocumentReference experience, TextView target) {
        experience.collection("comments").get().addOnSuccessListener(q ->
                target.setText(text("💬 کامنت (") + formatCount(q.size()) + ")"));
    }
    private void showComments(DocumentReference experience, TextView countView) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(10), dp(14), dp(8));
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        content.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(280)));
        EditText input = new EditText(this);
        input.setHint(text("نظر خود را بنویسید..."));
        input.setGravity(Gravity.RIGHT | Gravity.TOP);
        content.addView(input);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(text("کامنت‌ها"))
                .setView(content).setNegativeButton(text("بستن"), null)
                .setPositiveButton(text("ثبت کامنت"), null).create();
        Runnable reload = () -> renderExperienceComments(experience, list, countView);
        reload.run();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            FirebaseUser user = auth == null ? null : auth.getCurrentUser();
            String value = input.getText().toString().trim();
            if (user == null) {
                Toast.makeText(this, text("برای ثبت کامنت وارد حساب شوید"), Toast.LENGTH_SHORT).show();
                return;
            }
            if (value.isEmpty()) {
                input.setError(text("متن کامنت را بنویسید"));
                return;
            }
            Map<String, Object> data = new HashMap<>();
            data.put("userId", user.getUid());
            data.put("text", value);
            data.put("timestamp", FieldValue.serverTimestamp());
            experience.collection("comments").add(data).addOnSuccessListener(ref -> {
                input.setText("");
                reload.run();
                Toast.makeText(this, text("کامنت ثبت شد"), Toast.LENGTH_SHORT).show();
            }).addOnFailureListener(e ->
                    Toast.makeText(this, text("ثبت کامنت ناموفق بود"), Toast.LENGTH_SHORT).show());
        }));
        dialog.show();
    }
    private void renderExperienceComments(DocumentReference experience, LinearLayout list,
                                          TextView countView) {
        experience.collection("comments").get().addOnSuccessListener(q -> {
            if (isFinishing()) return;
            list.removeAllViews();
            countView.setText(text("💬 کامنت (") + formatCount(q.size()) + ")");
            if (q.isEmpty()) {
                TextView empty = new TextView(this);
                empty.setText(text("هنوز کامنتی ثبت نشده است."));
                empty.setTextColor(secondaryTextColor());
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(dp(8), dp(18), dp(8), dp(18));
                list.addView(empty);
                return;
            }
            for (DocumentSnapshot d : q.getDocuments()) {
                String uid = d.getString("userId");
                String comment = d.getString("text");
                String commentId = d.getId();
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(9), dp(7), dp(9), dp(7));
                row.setBackground(createReactionBackground(cardSurfaceColor(), themeBorderColor()));
                LinearLayout heading = new LinearLayout(this);
                heading.setOrientation(LinearLayout.HORIZONTAL);
                heading.setGravity(Gravity.CENTER_VERTICAL);
                ImageView commentAvatar = new ImageView(this);
                commentAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
                GradientDrawable commentAvatarBg = new GradientDrawable();
                commentAvatarBg.setShape(GradientDrawable.OVAL);
                commentAvatarBg.setColor(cardSurfaceColor());
                commentAvatarBg.setStroke(dp(1), themeBorderColor());
                commentAvatar.setBackground(commentAvatarBg);
                commentAvatar.setClipToOutline(true);
                LinearLayout.LayoutParams commentAvatarParams =
                        new LinearLayout.LayoutParams(dp(34), dp(34));
                commentAvatarParams.setMargins(0, 0, dp(8), 0);
                heading.addView(commentAvatar, commentAvatarParams);
                TextView name = new TextView(this);
                name.setText(text("کاربر"));
                name.setTextSize(13);
                name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                name.setTextColor(themeAccentColor());
                heading.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
                FirebaseUser current = auth == null ? null : auth.getCurrentUser();
                boolean ownComment = current != null && current.getUid().equals(uid);
                if (ownComment) {
                    TextView more = new TextView(this);
                    more.setText("⋮");
                    more.setTextSize(22);
                    more.setTextColor(secondaryTextColor());
                    more.setGravity(Gravity.CENTER);
                    more.setPadding(dp(10), 0, dp(4), 0);
                    heading.addView(more, new LinearLayout.LayoutParams(dp(38), dp(34)));
                    more.setOnClickListener(v -> showCommentActions(
                            experience, commentId, comment == null ? "" : comment,
                            list, countView));
                }
                row.addView(heading);
                TextView body = new TextView(this);
                body.setText(comment == null ? "" : comment);
                body.setTextSize(14);
                body.setTextColor(primaryTextColor());
                body.setGravity(Gravity.RIGHT);
                body.setPadding(0, dp(4), 0, dp(2));
                row.addView(body);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
                rowParams.setMargins(0, 0, 0, dp(7));
                list.addView(row, rowParams);
                if (uid != null && !uid.trim().isEmpty()) {
                    db.collection("users").document(uid).get().addOnSuccessListener(u -> {
                        String displayName = firstNonEmpty(u.getString("name"),
                                u.getString("username"), u.getString("displayName"), text("کاربر"));
                        name.setText(displayName);
                        String photo = firstNonEmpty(u.getString("photoUrl"),
                                u.getString("profilePhoto"), u.getString("profilePhotoUrl"),
                                u.getString("photo"), "");
                        if (!photo.isEmpty()) loadProfileImage(photo, commentAvatar);
                    });
                }
            }
        }).addOnFailureListener(e ->
                Toast.makeText(this, text("بارگذاری کامنت‌ها ناموفق بود"), Toast.LENGTH_SHORT).show());
    }
    private void showCommentActions(DocumentReference experience, String commentId, String oldText,
                                    LinearLayout list, TextView countView) {
        String[] options = {text("ویرایش"), text("حذف کامنت")};
        new AlertDialog.Builder(this).setItems(options, (dialog, which) -> {
            if (which == 0) {
                EditText editor = new EditText(this);
                editor.setText(oldText);
                editor.setGravity(Gravity.RIGHT | Gravity.TOP);
                new AlertDialog.Builder(this).setTitle(text("کامنت را ویرایش کنید"))
                        .setView(editor).setNegativeButton(text("لغو"), null)
                        .setPositiveButton(text("ویرایش"), (d, w) -> {
                            String updated = editor.getText().toString().trim();
                            if (updated.isEmpty()) {
                                Toast.makeText(this, text("متن کامنت را بنویسید"), Toast.LENGTH_SHORT).show();
                                return;
                            }
                            experience.collection("comments").document(commentId)
                                    .update("text", updated)
                                    .addOnSuccessListener(unused -> {
                                        renderExperienceComments(experience, list, countView);
                                        Toast.makeText(this, text("کامنت ویرایش شد."), Toast.LENGTH_SHORT).show();
                                    }).addOnFailureListener(error ->
                                            Toast.makeText(this, text("ویرایش کامنت ناموفق بود."), Toast.LENGTH_SHORT).show());
                        }).show();
            } else if (which == 1) {
                new AlertDialog.Builder(this).setMessage(text("آیا از حذف این کامنت مطمئن هستید؟"))
                        .setNegativeButton(text("لغو"), null)
                        .setPositiveButton(text("حذف"), (d, w) ->
                                experience.collection("comments").document(commentId).delete()
                                        .addOnSuccessListener(unused -> {
                                            renderExperienceComments(experience, list, countView);
                                            Toast.makeText(this, text("کامنت حذف شد."), Toast.LENGTH_SHORT).show();
                                        }).addOnFailureListener(error ->
                                                Toast.makeText(this, text("حذف کامنت ناموفق بود."), Toast.LENGTH_SHORT).show()))
                        .show();
            }
        }).show();
    }
    private void showReactors(DocumentReference experience, String initialTab) {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout tabs = new LinearLayout(this); tabs.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout people = new LinearLayout(this); people.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this); scroll.addView(people);
        root.addView(tabs); root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(320)));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(text("واکنش‌دهندگان")).setView(root).setPositiveButton(text("بستن"), null).create();
        final String[] selected = {"all"};
        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            people.removeAllViews();
            ArrayList<String> collections = new ArrayList<>();
            if ("all".equals(selected[0]) || "likes".equals(selected[0])) collections.add("likes");
            if ("all".equals(selected[0]) || "hearts".equals(selected[0])) collections.add("hearts");
            for (String col : collections) experience.collection(col).get().addOnSuccessListener(q -> {
                for (DocumentSnapshot d : q.getDocuments()) {
                    String uid = d.getString("userId"); if (uid == null) uid = d.getId();
                    final String userId = uid;
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(9), dp(6), dp(9), dp(6));
                    row.setBackground(createReactionBackground(cardSurfaceColor(), themeBorderColor()));
                    ImageView avatar = new ImageView(this);
                    avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    avatar.setImageResource(android.R.drawable.sym_def_app_icon);
                    GradientDrawable reactorAvatarBg = new GradientDrawable();
                    reactorAvatarBg.setShape(GradientDrawable.OVAL);
                    reactorAvatarBg.setColor(cardSurfaceColor());
                    reactorAvatarBg.setStroke(dp(1), themeBorderColor());
                    avatar.setBackground(reactorAvatarBg);
                    avatar.setClipToOutline(true);
                    LinearLayout.LayoutParams reactorAvatarParams =
                            new LinearLayout.LayoutParams(dp(36), dp(36));
                    reactorAvatarParams.setMargins(0, 0, dp(8), 0);
                    row.addView(avatar, reactorAvatarParams);
                    TextView name = new TextView(this); name.setText(text("کاربر")); name.setTextSize(14); name.setPadding(dp(4),0,dp(4),0); name.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT);
                    row.addView(name, new LinearLayout.LayoutParams(0, dp(40), 1));
                    LinearLayout.LayoutParams reactorRowParams = new LinearLayout.LayoutParams(-1, -2);
                    reactorRowParams.setMargins(0, 0, 0, dp(6));
                    people.addView(row, reactorRowParams);
                    db.collection("users").document(userId).get().addOnSuccessListener(u -> {
                        String n = u.getString("name"); if (n == null || n.trim().isEmpty()) n = u.getString("username"); if (n == null || n.trim().isEmpty()) n = u.getString("displayName");
                        name.setText(("likes".equals(col) ? "👍 " : "❤️ ") + (n == null || n.trim().isEmpty() ? text("کاربر") : n));
                        String photo = u.getString("photoUrl"); if (photo == null) photo = u.getString("profilePhotoUrl"); if (photo == null) photo = u.getString("profilePhoto"); if (photo == null) photo = u.getString("photo");
                        if (photo != null && !photo.trim().isEmpty()) loadProfileImage(photo, avatar);
                    });
                }
            }).addOnFailureListener(e -> Toast.makeText(this, text("بارگذاری واکنش‌ها ناموفق بود"), Toast.LENGTH_SHORT).show());
        };
        String[] labels = {text("همه"), text("👍 لایک"), text("❤️ قلب")}; String[] keys = {"all", "likes", "hearts"};
        for (int i=0;i<labels.length;i++) { final String key=keys[i]; Button b=new Button(this); b.setText(labels[i]); tabs.addView(b,new LinearLayout.LayoutParams(0,dp(44),1)); b.setOnClickListener(v->{selected[0]=key;render[0].run();}); }
        dialog.show(); render[0].run();
    }
    private GradientDrawable createReactionBackground(int fill, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        if (isDarkThemePalette()) {
            drawable.setColor(cardSurfaceColor());
            drawable.setStroke(dp(1), themeBorderColor());
        } else {
            drawable.setColor(fill);
            drawable.setStroke(dp(1), stroke);
        }
        drawable.setCornerRadius(dp(18));
        return drawable;
    }
    private void loadHeartStatus(DocumentSnapshot experience, TextView heartButton,
                                 TextView heartCount) {
        CollectionReference hearts = experience.getReference().collection("hearts");
        String uid = auth == null || auth.getCurrentUser() == null
                ? null : auth.getCurrentUser().getUid();
        hearts.get().addOnSuccessListener(snapshot -> {
            if (heartCount != null) heartCount.setText(formatCount(snapshot.size()));
        }).addOnFailureListener(e ->
                Toast.makeText(ExperienceListActivity.this,
                        text("بارگذاری تعداد قلب‌ها ناموفق بود"), Toast.LENGTH_SHORT).show());
        if (uid == null || heartButton == null) {
            if (heartButton != null) {
                heartButton.setText("♡");
                heartButton.setTextColor(Color.rgb(211, 48, 72));
            }
            return;
        }
        hearts.document(uid).get().addOnSuccessListener(mine -> {
            if (heartButton == null || isFinishing()) return;
            boolean active = mine.exists();
            heartButton.setText(active ? "♥" : "♡");
            heartButton.setTextColor(active ? Color.rgb(230, 35, 70) : Color.rgb(211, 48, 72));
        }).addOnFailureListener(e ->
                Log.w("ExperienceHeart", "Could not load current user's heart state", e));
    }
    private void toggleHeart(DocumentSnapshot experience, String currentUserId,
                             TextView heartButton, TextView heartCount) {
        if (currentUserId == null || currentUserId.trim().isEmpty()) return;
        DocumentReference experienceRef = experience.getReference();
        DocumentReference heartRef = experienceRef.collection("hearts").document(currentUserId);
        DocumentReference likeRef = experienceRef.collection("likes").document(currentUserId);
        heartButton.setEnabled(false);
        db.runTransaction(transaction -> {
            DocumentSnapshot heartSnap = transaction.get(heartRef);
            DocumentSnapshot likeSnap = transaction.get(likeRef);
            if (heartSnap.exists()) {
                transaction.delete(heartRef);
                return "removed";
            }
            if (likeSnap.exists()) return "has_like";
            Map<String, Object> data = new HashMap<>();
            data.put("userId", currentUserId);
            data.put("timestamp", FieldValue.serverTimestamp());
            transaction.set(heartRef, data);
            return "added";
        }).addOnSuccessListener(result -> {
            heartButton.setEnabled(true);
            if ("has_like".equals(result)) {
                Toast.makeText(this,
                        text("شما قبلاً این تجربه را لایک کرده‌اید؛ هر تجربه فقط یک واکنش دارد."),
                        Toast.LENGTH_SHORT).show();
            } else {
                boolean active = "added".equals(result);
                heartButton.setText(active ? "♥" : "♡");
                heartButton.setTextColor(active ? Color.rgb(230, 35, 70) : Color.rgb(211, 48, 72));
            }
            loadHeartStatus(experience, heartButton, heartCount);
        }).addOnFailureListener(e -> {
            heartButton.setEnabled(true);
            Toast.makeText(this, text("خطا در ثبت یا برداشتن قلب"), Toast.LENGTH_SHORT).show();
            loadHeartStatus(experience, heartButton, heartCount);
        });
    }
    private void loadLikeStatus(
            DocumentSnapshot experience,
            String currentUserId,
            TextView likeButton,
            TextView likeCount
    ) {
        DocumentReference likesReference =
                experience.getReference()
                        .collection("likes")
                        .document(
                                currentUserId == null
                                        ? "anonymous"
                                        : currentUserId
                        );
        likesReference.get()
                .addOnSuccessListener(
                        likeDocument -> {
                            boolean liked =
                                    likeDocument.exists();
                            likeButton.setText(
                                    liked
                                            ? text("👍 لایک")
                                            : text("👍 لایک")
                            );
                            loadLikeCount(
                                    experience,
                                    likeCount
                            );
                        }
                )
                .addOnFailureListener(
                        e -> loadLikeCount(
                                experience,
                                likeCount
                        )
                );
    }
    private void loadLikeCount(
            DocumentSnapshot experience,
            TextView likeCount
    ) {
        Long savedCount =
                experience.getLong(
                        "likesCount"
                );
        if (savedCount != null) {
            // likesCount is maintained transactionally by toggleLike().
            // Trust this field instead of downloading every like document
            // for every feed card.
            likeCount.setText(formatCount(Math.max(0L, savedCount)));
            return;
        }
        // Compatibility fallback for older experiences created before
        // likesCount was added to the experience document.
        experience.getReference()
                .collection("likes")
                .get()
                .addOnSuccessListener(querySnapshot ->
                        likeCount.setText(formatCount(querySnapshot.size())));
    }
    private void toggleLike(
            DocumentSnapshot experience,
            String currentUserId,
            TextView likeButton,
            TextView likeCount
    ) {
        if (currentUserId == null || currentUserId.trim().isEmpty()) return;
        DocumentReference experienceRef = experience.getReference();
        DocumentReference likeRef = experienceRef.collection("likes").document(currentUserId);
        DocumentReference heartRef = experienceRef.collection("hearts").document(currentUserId);
        db.runTransaction(transaction -> {
            // همه اسناد مورد نیاز قبل از شروع نوشتن خوانده می‌شوند.
            DocumentSnapshot experienceSnap = transaction.get(experienceRef);
            DocumentSnapshot likeSnap = transaction.get(likeRef);
            DocumentSnapshot heartSnap = transaction.get(heartRef);
            if (!experienceSnap.exists()) {
                throw new com.google.firebase.firestore.FirebaseFirestoreException(
                        "Experience not found",
                        com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND
                );
            }
            if (heartSnap.exists()) return "has_heart";
            Long savedCount = experienceSnap.getLong("likesCount");
            // Older experiences may not have likesCount. In that case,
            // preserve the legacy counter behavior rather than writing an
            // incorrect count starting from zero.
            long count = savedCount == null ? 0L : Math.max(0L, savedCount);
            if (likeSnap.exists()) {
                transaction.delete(likeRef);
                if (savedCount != null) {
                    transaction.update(experienceRef, "likesCount", Math.max(0L, count - 1L));
                }
                return "removed";
            }
            java.util.HashMap<String, Object> data = new java.util.HashMap<>();
            data.put("userId", currentUserId);
            data.put("timestamp", FieldValue.serverTimestamp());
            transaction.set(likeRef, data);
            if (savedCount != null) {
                transaction.update(experienceRef, "likesCount", count + 1L);
            }
            return "added";
        }).addOnSuccessListener(result -> {
            if ("has_heart".equals(result)) {
                Toast.makeText(this, text("شما قبلاً برای این تجربه قلب گذاشته‌اید؛ هر تجربه فقط یک واکنش دارد."), Toast.LENGTH_SHORT).show();
            } else {
                likeButton.setText(text("👍 لایک"));
            }
            loadLikeCountFromSubcollection(experienceRef, likeCount);
        }).addOnFailureListener(e -> {
            Toast.makeText(this, text("خطا در ثبت یا برداشتن لایک"), Toast.LENGTH_SHORT).show();
            loadLikeCountFromSubcollection(experienceRef, likeCount);
        });
    }
    private void loadLikeCountFromSubcollection(
            DocumentReference experienceReference,
            TextView likeCount
    ) {
        // Read the single experience document: toggleLike() updates
        // likesCount in the same Firestore transaction as the like itself.
        // This avoids downloading the complete likes subcollection after
        // each tap. Keep the old-subcollection fallback for legacy records.
        experienceReference.get()
                .addOnSuccessListener(experienceSnapshot -> {
                    Long savedCount = experienceSnapshot.getLong("likesCount");
                    if (savedCount != null) {
                        likeCount.setText(formatCount(Math.max(0L, savedCount)));
                    } else {
                        experienceReference.collection("likes").get()
                                .addOnSuccessListener(snapshot ->
                                        likeCount.setText(formatCount(snapshot.size())));
                    }
                });
    }
    private String formatCount(long count) {
        return toPersianDigits(
                String.valueOf(count)
        );
    }
    private int getCountFromText(
            TextView textView
    ) {
        try {
            String value =
                    textView.getText()
                            .toString()
                            .trim();
            value =
                    value
                            .replace(text("۰"), "0")
                            .replace(text("۱"), "1")
                            .replace(text("۲"), "2")
                            .replace(text("۳"), "3")
                            .replace(text("۴"), "4")
                            .replace(text("۵"), "5")
                            .replace(text("۶"), "6")
                            .replace(text("۷"), "7")
                            .replace(text("۸"), "8")
                            .replace(text("۹"), "9");
            return Integer.parseInt(value);
        } catch (Exception e) {
            return 0;
        }
    }
    // =========================================================
    // تاریخ
    // =========================================================
    private String getExperienceDateTime(
            DocumentSnapshot document
    ) {
        try {
            Timestamp timestamp =
                    document.getTimestamp(
                            "timestamp"
                    );
            if (timestamp == null) {
                return "";
            }
            Date date =
                    timestamp.toDate();
            Calendar calendar =
                    Calendar.getInstance();
            calendar.setTime(date);
            int gy =
                    calendar.get(Calendar.YEAR);
            int gm =
                    calendar.get(Calendar.MONTH) + 1;
            int gd =
                    calendar.get(Calendar.DAY_OF_MONTH);
            int hour =
                    calendar.get(Calendar.HOUR_OF_DAY);
            int minute =
                    calendar.get(Calendar.MINUTE);
            int second =
                    calendar.get(Calendar.SECOND);
            String lang = LanguageManager.getLanguage(this);
            String dateText;
            // زبان انگلیسی: تاریخ میلادی؛ زبان‌های دری/فارسی و دیگر زبان‌های راست‌به‌چپ: هجری شمسی.
            if ("en".equals(lang)) {
                dateText = String.format(
                        java.util.Locale.US,
                        "%04d/%02d/%02d - %02d:%02d:%02d",
                        gy, gm, gd, hour, minute, second
                );
                return dateText;
            }
            int[] jalali = gregorianToJalali(gy, gm, gd);
            dateText = String.format(
                    java.util.Locale.US,
                    "%04d/%02d/%02d - %02d:%02d:%02d",
                    jalali[0], jalali[1], jalali[2], hour, minute, second
            );
            return toPersianDigits(dateText);
        } catch (Exception e) {
            return "";
        }
    }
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
        int gy2 =
                gy - 1600;
        int gm2 =
                gm - 1;
        int gd2 =
                gd - 1;
        int gDayNo =
                365 * gy2
                        + (gy2 + 3) / 4
                        - (gy2 + 99) / 100
                        + (gy2 + 399) / 400;
        for (int i = 0; i < gm2; ++i) {
            gDayNo +=
                    gDaysInMonth[i];
        }
        if (gm2 > 1 &&
                (
                        (gy % 4 == 0 &&
                                gy % 100 != 0)
                                ||
                                (gy % 400 == 0)
                )) {
            gDayNo++;
        }
        gDayNo += gd2;
        int jDayNo =
                gDayNo - 79;
        int jNp =
                jDayNo / 12053;
        jDayNo %= 12053;
        int jy =
                979 +
                        33 * jNp +
                        4 * (jDayNo / 1461);
        jDayNo %= 1461;
        if (jDayNo >= 366) {
            jy +=
                    (jDayNo - 1) / 365;
            jDayNo =
                    (jDayNo - 1) % 365;
        }
        int jm;
        int jd;
        for (
                jm = 0;
                jm < 11 &&
                        jDayNo >=
                                jDaysInMonth[jm];
                ++jm
        ) {
            jDayNo -=
                    jDaysInMonth[jm];
        }
        jd =
                jDayNo + 1;
        return new int[]{
                jy,
                jm + 1,
                jd
        };
    }
    private String toPersianDigits(
            String value
    ) {
        return value
                .replace("0", text("۰"))
                .replace("1", text("۱"))
                .replace("2", text("۲"))
                .replace("3", text("۳"))
                .replace("4", text("۴"))
                .replace("5", text("۵"))
                .replace("6", text("۶"))
                .replace("7", text("۷"))
                .replace("8", text("۸"))
                .replace("9", text("۹"));
    }
    // =========================================================
    // اطلاعات پروفایل
    // =========================================================
    private void loadUserProfile(
            String userId,
            TextView authorName,
            ImageView profileImage,
            String fallbackName
    ) {
        if (userId == null || userId.trim().isEmpty()) return;
        ProfileViewTarget target = new ProfileViewTarget(userId, authorName, profileImage);
        UserProfileData cached = userProfileCache.get(userId);
        if (cached != null) {
            applyUserProfile(target, cached);
            return;
        }
        List<ProfileViewTarget> waiting = pendingProfileTargets.get(userId);
        if (waiting == null) {
            waiting = new ArrayList<>();
            pendingProfileTargets.put(userId, waiting);
        }
        waiting.add(target);
        // برای هر کاربر فقط یک درخواست هم‌زمان ارسال می‌شود.
        if (!userProfileRequests.add(userId)) return;
        DocumentReference userRef = db.collection("users").document(userId);
        // ابتدا کش محلی Firestore: اگر موجود باشد نام تقریباً فوری نمایش داده می‌شود.
        userRef.get(Source.CACHE).addOnSuccessListener(cachedDocument -> {
            if (cachedDocument.exists()) {
                UserProfileData data = makeUserProfileData(cachedDocument, fallbackName);
                userProfileCache.put(userId, data);
                List<ProfileViewTarget> cachedTargets = pendingProfileTargets.get(userId);
                if (cachedTargets != null) {
                    for (ProfileViewTarget cachedTarget : cachedTargets) {
                        applyUserProfile(cachedTarget, data);
                    }
                }
            }
        }).addOnCompleteListener(cacheTask -> {
            // سپس نسخه سرور برای دریافت نام/عکس تازه؛ نتیجه کش تا رسیدن سرور حفظ می‌شود.
            userRef.get(Source.SERVER).addOnSuccessListener(serverDocument -> {
                UserProfileData data = makeUserProfileData(serverDocument, fallbackName);
                userProfileCache.put(userId, data);
                applyPendingUserProfile(userId, data);
            }).addOnFailureListener(error -> {
                // اگر شبکه قطع بود، اطلاعات کش‌شده یا نام جایگزین باقی می‌ماند.
                if (userProfileCache.get(userId) == null) {
                    UserProfileData fallback = new UserProfileData(fallbackName, "");
                    applyPendingUserProfile(userId, fallback);
                } else {
                    pendingProfileTargets.remove(userId);
                    userProfileRequests.remove(userId);
                }
            });
        });
    }
    private UserProfileData makeUserProfileData(DocumentSnapshot document, String fallbackName) {
        String name = fallbackName;
        String photoUrl = "";
        if (document != null && document.exists()) {
            name = firstNonEmpty(document.getString("name"),
                    document.getString("username"),
                    document.getString("displayName"), fallbackName);
            photoUrl = firstNonEmpty(document.getString("photoUrl"),
                    document.getString("profilePhoto"),
                    document.getString("profilePhotoUrl"),
                    document.getString("photo"), "");
        }
        return new UserProfileData(name, photoUrl);
    }
    private void applyPendingUserProfile(String userId, UserProfileData data) {
        List<ProfileViewTarget> targets = pendingProfileTargets.remove(userId);
        userProfileRequests.remove(userId);
        if (targets == null) return;
        for (ProfileViewTarget target : targets) applyUserProfile(target, data);
    }
    private void refreshUserProfileTargets(String userId) {
        if (userId == null || userId.trim().isEmpty() || db == null) return;
        userProfileCache.remove(userId);
        userProfileRequests.remove(userId);
        pendingProfileTargets.remove(userId);
        db.collection("users").document(userId).get(Source.SERVER)
                .addOnSuccessListener(document -> {
                    if (isFinishing() || !document.exists()) return;
                    UserProfileData fresh = makeUserProfileData(document, "کاربر");
                    userProfileCache.put(userId, fresh);
                    List<ProfileViewTarget> targets = activeProfileTargets.get(userId);
                    if (targets == null) return;
                    for (ProfileViewTarget target : new ArrayList<>(targets)) {
                        if (target.nameView != null && target.imageView != null
                                && userId.equals(target.nameView.getTag())) {
                            applyUserProfile(target, fresh);
                        }
                    }
                })
                .addOnFailureListener(error -> Log.w("ProfileSync", "Could not refresh changed profile", error));
    }
    private void applyUserProfile(ProfileViewTarget target, UserProfileData data) {
        if (target.nameView == null || target.imageView == null) return;
        target.nameView.setTag(target.userId);
        List<ProfileViewTarget> activeTargets = activeProfileTargets.get(target.userId);
        if (activeTargets == null) {
            activeTargets = new ArrayList<>();
            activeProfileTargets.put(target.userId, activeTargets);
        }
        boolean alreadyTracked = false;
        for (ProfileViewTarget existing : activeTargets) {
            if (existing.nameView == target.nameView) { alreadyTracked = true; break; }
        }
        if (!alreadyTracked) activeTargets.add(target);
        target.nameView.setText(data.name);
        if (data.photoUrl != null && !data.photoUrl.isEmpty()) {
            target.imageView.setTag(data.photoUrl);
            loadProfileImage(data.photoUrl, target.imageView);
        }
        View.OnClickListener openProfile = v ->
                showPublicProfile(target.userId, data.name, data.photoUrl);
        authorRowClickable(target.imageView, target.nameView, openProfile);
    }
    private void authorRowClickable(ImageView image, TextView name, View.OnClickListener listener) {
        image.setClickable(true);
        name.setClickable(true);
        image.setOnClickListener(listener);
        name.setOnClickListener(listener);
    }
    private String firstNonEmpty(String... values) {
        if (values != null) {
            for (String value : values) {
                if (value != null && !value.trim().isEmpty()) return value.trim();
            }
        }
        return "";
    }
    // دکمهٔ فشرده و خوانا برای نوار شناور روی ویدیو.
    private LinearLayout createVideoOverlayAction(String icon, String caption) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(2), dp(3), dp(2), dp(3));
        item.setClickable(true);
        item.setFocusable(true);
        GradientDrawable actionSurface = new GradientDrawable();
        actionSurface.setColor(0x2AFFFFFF);
        actionSurface.setCornerRadius(dp(17));
        actionSurface.setStroke(dp(1), 0x55FFFFFF);
        item.setBackground(actionSurface);
        item.setElevation(dp(2));
        TextView symbol = new TextView(this);
        symbol.setText(icon);
        symbol.setTextColor(Color.WHITE);
        symbol.setTextSize(27);
        symbol.setGravity(Gravity.CENTER);
        symbol.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        item.addView(symbol, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(32)));
        TextView count = new TextView(this);
        count.setText("0");
        count.setTextColor(Color.WHITE);
        count.setTextSize(10);
        count.setGravity(Gravity.CENTER);
        item.addView(count, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(15)));
        TextView title = new TextView(this);
        title.setText(caption);
        title.setTextColor(Color.WHITE);
        title.setTextSize(9);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        item.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(15)));
        item.setTag(count);
        return item;
    }
    // شمارندهٔ نوار روی ویدیو از همان TextViewهای اصلی تغذیه می‌شود تا دو منبع داده نداشته باشیم.
    private void bindVideoOverlayCount(TextView source, TextView target, boolean parseParentheses) {
        if (source == null || target == null) return;
        Runnable update = () -> {
            String value = source.getText() == null ? "0" : source.getText().toString();
            if (parseParentheses) {
                int open = value.lastIndexOf('(');
                int close = value.lastIndexOf(')');
                if (open >= 0 && close > open) value = value.substring(open + 1, close);
                else value = "0";
            }
            target.setText(value.trim().isEmpty() ? "0" : value.trim());
        };
        update.run();
        source.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { update.run(); }
            @Override public void afterTextChanged(Editable editable) { }
        });
    }
    private void showSavedExperiences() {
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        if (user == null) {
            Toast.makeText(this, text("برای دیدن تجربه‌های ذخیره‌شده وارد حساب شوید."),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(10), dp(6), dp(10), dp(6));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(text("تجربه‌های ذخیره‌شده"))
                .setView(scroll).setPositiveButton(text("بستن"), null).create();
        dialog.show();
        db.collection("users").document(user.getUid()).collection("savedExperiences")
                .orderBy("savedAt", Query.Direction.DESCENDING)
                .get().addOnSuccessListener(saved -> {
                    list.removeAllViews();
                    if (saved.isEmpty()) {
                        TextView empty = new TextView(this);
                        empty.setText(text("هنوز تجربه‌ای ذخیره نکرده‌اید."));
                        empty.setTextColor(secondaryTextColor());
                        empty.setGravity(Gravity.CENTER);
                        empty.setPadding(dp(12), dp(24), dp(12), dp(24));
                        list.addView(empty);
                        return;
                    }
                    for (DocumentSnapshot bookmark : saved.getDocuments()) {
                        String experienceId = bookmark.getString("experienceId");
                        if (experienceId == null || experienceId.trim().isEmpty()) {
                            experienceId = bookmark.getId();
                        }
                        final String id = experienceId;
                        LinearLayout row = new LinearLayout(this);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(dp(8), dp(6), dp(8), dp(6));
                        row.setBackground(createReactionBackground(cardSurfaceColor(), themeBorderColor()));
                        TextView title = new TextView(this);
                        title.setText(firstNonEmpty(bookmark.getString("title"), text("تجربه")));
                        title.setTextColor(primaryTextColor());
                        title.setTextSize(13);
                        title.setMaxLines(2);
                        title.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
                        row.addView(title, new LinearLayout.LayoutParams(0, dp(46), 1f));
                        TextView remove = new TextView(this);
                        remove.setText("✕");
                        remove.setTextColor(Color.rgb(190, 55, 65));
                        remove.setTextSize(18);
                        remove.setGravity(Gravity.CENTER);
                        row.addView(remove, new LinearLayout.LayoutParams(dp(36), dp(36)));
                        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
                        rowParams.setMargins(0, 0, 0, dp(5));
                        list.addView(row, rowParams);
                        row.setOnClickListener(v -> db.collection("experiences").document(id)
                                .get().addOnSuccessListener(experienceDoc -> {
                                    if (!experienceDoc.exists()) {
                                        Toast.makeText(this, text("تجربه ذخیره‌شده در دسترس نیست."),
                                                Toast.LENGTH_SHORT).show();
                                        return;
                                    }
                                    dialog.dismiss();
                                    showExperienceDetails(id,
                                            experienceDoc.getString("title"),
                                            experienceDoc.getString("text"),
                                            firstNonEmpty(experienceDoc.getString("imageUrl"),
                                                    experienceDoc.getString("image")),
                                            getExperienceDateTime(experienceDoc), false, null);
                                }).addOnFailureListener(error ->
                                        Toast.makeText(this, text("تجربه ذخیره‌شده در دسترس نیست."),
                                                Toast.LENGTH_SHORT).show()));
                        remove.setOnClickListener(v -> bookmark.getReference().delete()
                                .addOnSuccessListener(unused -> {
                                    list.removeView(row);
                                    if (list.getChildCount() == 0) {
                                        TextView empty = new TextView(this);
                                        empty.setText(text("هنوز تجربه‌ای ذخیره نکرده‌اید."));
                                        empty.setGravity(Gravity.CENTER);
                                        empty.setPadding(dp(12), dp(24), dp(12), dp(24));
                                        list.addView(empty);
                                    }
                                    Toast.makeText(this, text("از ذخیره‌شده‌ها برداشته شد."),
                                            Toast.LENGTH_SHORT).show();
                                }).addOnFailureListener(error ->
                                        Toast.makeText(this, text("حذف از ذخیره‌شده‌ها ناموفق بود."),
                                                Toast.LENGTH_SHORT).show()));
                    }
                }).addOnFailureListener(error ->
                        Toast.makeText(this, text("خطا در بارگذاری تجربه‌های ذخیره‌شده."),
                                Toast.LENGTH_SHORT).show());
    }
    // نشانک تجربه‌ها: هر کاربر فقط زیرمجموعهٔ ذخیره‌شده‌های حساب خودش را می‌بیند.
    private void loadSavedExperienceStatus(String experienceId, TextView button) {
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        if (user == null) {
            button.setText(text("🔖 ذخیره"));
            return;
        }
        db.collection("users").document(user.getUid())
                .collection("savedExperiences").document(experienceId)
                .get()
                .addOnSuccessListener(saved -> {
                    if (button.getParent() != null) {
                        button.setText(saved.exists() ? text("🔖 ذخیره‌شده") : text("🔖 ذخیره"));
                        button.setContentDescription(saved.exists()
                                ? text("🔖 ذخیره‌شده") : text("🔖 ذخیره"));
                    }
                })
                .addOnFailureListener(error ->
                        Log.w("ExperienceBookmark", "Could not load saved status", error));
    }
    private void toggleSavedExperience(DocumentSnapshot experience, TextView button) {
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        if (user == null) {
            Toast.makeText(this, text("برای ذخیره تجربه وارد حساب شوید."), Toast.LENGTH_SHORT).show();
            return;
        }
        final String uid = user.getUid();
        final DocumentReference savedRef = db.collection("users").document(uid)
                .collection("savedExperiences").document(experience.getId());
        button.setEnabled(false);
        savedRef.get().addOnSuccessListener(existing -> {
            if (existing.exists()) {
                savedRef.delete().addOnSuccessListener(unused -> {
                    button.setText(text("🔖 ذخیره"));
                    button.setContentDescription(text("🔖 ذخیره"));
                    button.setEnabled(true);
                    Toast.makeText(this, text("از ذخیره‌شده‌ها برداشته شد."),
                            Toast.LENGTH_SHORT).show();
                }).addOnFailureListener(error -> {
                    button.setEnabled(true);
                    Toast.makeText(this, text("حذف از ذخیره‌شده‌ها ناموفق بود."),
                            Toast.LENGTH_SHORT).show();
                    Log.w("ExperienceBookmark", "Could not remove bookmark", error);
                });
            } else {
                Map<String, Object> data = new HashMap<>();
                data.put("experienceId", experience.getId());
                data.put("userId", experience.getString("userId"));
                data.put("title", firstNonEmpty(experience.getString("title"), text("تجربه")));
                data.put("savedAt", FieldValue.serverTimestamp());
                savedRef.set(data).addOnSuccessListener(unused -> {
                    button.setText(text("🔖 ذخیره‌شده"));
                    button.setContentDescription(text("🔖 ذخیره‌شده"));
                    button.setEnabled(true);
                    Toast.makeText(this, text("تجربه ذخیره شد."),
                            Toast.LENGTH_SHORT).show();
                }).addOnFailureListener(error -> {
                    button.setEnabled(true);
                    Toast.makeText(this, text("ذخیره تجربه ناموفق بود."),
                            Toast.LENGTH_SHORT).show();
                    Log.w("ExperienceBookmark", "Could not save bookmark", error);
                });
            }
        }).addOnFailureListener(error -> {
            button.setEnabled(true);
            Toast.makeText(this, text("بررسی وضعیت ذخیره ناموفق بود."),
                    Toast.LENGTH_SHORT).show();
            Log.w("ExperienceBookmark", "Could not check bookmark", error);
        });
    }
    // پروفایل عمومی با چیدمان نزدیک به TikTok؛ اطلاعات خصوصی نمایش داده نمی‌شود.
    private void showPublicProfile(String uid, String fallbackName, String photoUrl) {
        if (uid == null || uid.trim().isEmpty()) return;
        db.collection("users").document(uid).get().addOnSuccessListener(d -> {
            String name = firstNonEmpty(d.getString("name"), d.getString("displayName"), d.getString("username"), fallbackName, text("کاربر"));
            String username = firstNonEmpty(d.getString("username"), d.getString("userName"));
            if (!username.isEmpty() && !username.startsWith("@")) username = "@" + username;
            String photo = firstNonEmpty(d.getString("photoUrl"), d.getString("profilePhoto"), d.getString("profilePhotoUrl"), d.getString("photo"), photoUrl, "");
            String myId = auth.getCurrentUser() == null ? "" : auth.getCurrentUser().getUid();
            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setGravity(Gravity.CENTER_HORIZONTAL);
            panel.setPadding(dp(18), dp(16), dp(18), dp(14));
            ScrollView scroll = new ScrollView(this);
            scroll.addView(panel);
            ImageView avatar = new ImageView(this);
            avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable avatarBg = new GradientDrawable();
            avatarBg.setColor(cardSurfaceColor());
            avatarBg.setShape(GradientDrawable.OVAL);
            avatarBg.setStroke(dp(2), themeBorderColor());
            avatar.setBackground(avatarBg);
            avatar.setClipToOutline(true);
            panel.addView(avatar, new LinearLayout.LayoutParams(dp(112), dp(112)));
            if (!photo.isEmpty()) loadProfileImage(photo, avatar);
            avatar.setOnClickListener(v -> showLargeProfilePhoto(photo, name));
            TextView nameView = new TextView(this);
            nameView.setText(name);
            nameView.setTextSize(21);
            nameView.setTypeface(null, Typeface.BOLD);
            nameView.setTextColor(primaryTextColor());
            nameView.setGravity(Gravity.CENTER);
            nameView.setPadding(0, dp(9), 0, dp(2));
            panel.addView(nameView, new LinearLayout.LayoutParams(-1, -2));
            TextView usernameView = new TextView(this);
            usernameView.setText(username.isEmpty() ? "@" + uid.substring(0, Math.min(8, uid.length())) : username);
            usernameView.setTextSize(14);
            usernameView.setTextColor(secondaryTextColor());
            usernameView.setGravity(Gravity.CENTER);
            panel.addView(usernameView, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout stats = new LinearLayout(this);
            stats.setOrientation(LinearLayout.HORIZONTAL);
            stats.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams statsParams = new LinearLayout.LayoutParams(-1, -2);
            statsParams.setMargins(0, dp(18), 0, dp(14));
            panel.addView(stats, statsParams);
            TextView followersStat = createProfileStat(text("دنبال‌کننده"), "…");
            TextView followingStat = createProfileStat(text("دنبال می‌کند"), "…");
            stats.addView(followersStat, new LinearLayout.LayoutParams(0, -2, 1));
            stats.addView(followingStat, new LinearLayout.LayoutParams(0, -2, 1));
            loadProfileCount(uid, "followers", followersStat);
            loadProfileCount(uid, "following", followingStat);
            followersStat.setOnClickListener(v -> showFollowList(uid, "followers", text("دنبال‌کنندگان")));
            followingStat.setOnClickListener(v -> showFollowList(uid, "following", text("دنبال می‌کند")));
            if (!myId.isEmpty() && !uid.equals(myId)) {
                Button followButton = new Button(this);
                followButton.setAllCaps(false);
                followButton.setText(text("دنبال کردن"));
                panel.addView(followButton, new LinearLayout.LayoutParams(-1, dp(44)));
                refreshFollowButton(uid, myId, followButton);
                followButton.setOnClickListener(v -> toggleFollow(uid, myId, followButton, followersStat));
                Button friendButton = new Button(this);
                friendButton.setText(text("🤝 درخواست دوستی"));
                friendButton.setAllCaps(false);
                panel.addView(friendButton, new LinearLayout.LayoutParams(-1, dp(42)));
                setFriendButtonState(uid, friendButton);
                friendButton.setOnClickListener(v -> sendFriendRequest(uid, friendButton));
            } else if (uid.equals(myId)) {
                Button incoming = new Button(this);
                incoming.setText(text("📩 درخواست‌های دوستی"));
                incoming.setAllCaps(false);
                panel.addView(incoming, new LinearLayout.LayoutParams(-1, -2));
                incoming.setOnClickListener(v -> showIncomingFriendRequests());
            }
            addProfileDetail(panel, text("درباره من"), firstNonEmpty(d.getString("bio"), d.getString("about"), d.getString("description")));
            addProfileDetail(panel, text("شهر"), firstNonEmpty(d.getString("city"), d.getString("location")));
            addProfileDetail(panel, text("تخصص"), firstNonEmpty(d.getString("profession"), d.getString("job"), d.getString("occupation")));
            if (uid.equals(myId)) {
                Button editName = new Button(this);
                editName.setText(text("✏️ تغییر نام نمایشی")); editName.setAllCaps(false);
                panel.addView(editName, new LinearLayout.LayoutParams(-1, dp(44)));
                editName.setOnClickListener(v -> showEditOwnDisplayName(uid, name));
                Button reactions = new Button(this);
                reactions.setText(text("❤️ مشاهده واکنش‌ها")); reactions.setAllCaps(false);
                panel.addView(reactions, new LinearLayout.LayoutParams(-1, dp(44)));
                reactions.setOnClickListener(v -> showMyReceivedReactions(uid));
                TextView photoNote = new TextView(this);
                photoNote.setText(text("برای تغییر عکس پروفایل، بخش عکس حساب را باز کنید."));
                photoNote.setTextSize(12); photoNote.setTextColor(secondaryTextColor());
                panel.addView(photoNote);
            }
            AlertDialog profileDialog = new AlertDialog.Builder(this)
                    .setView(scroll).setPositiveButton(text("بستن"), null).create();
            profileDialog.show();
        }).addOnFailureListener(e -> Toast.makeText(this, text("پروفایل بارگذاری نشد؛ اتصال را بررسی کنید."), Toast.LENGTH_SHORT).show());
    }
    @Override
    protected void onPause() {
        stopActiveExperienceVideo();
        if (profileSyncReceiverRegistered) {
            try { unregisterReceiver(profileSyncReceiver); } catch (IllegalArgumentException ignored) { }
            profileSyncReceiverRegistered = false;
        }
        super.onPause();
    }
    // توقف متمرکز برای جلوگیری از باقی‌ماندن صدای ویدیوی قبلی در فید.
    private void stopActiveExperienceVideo() {
        VideoView video = activeExperienceVideo;
        TextView control = activeExperienceVideoControl;
        activeExperienceVideo = null;
        activeExperienceVideoControl = null;
        if (video != null) {
            try {
                if (video.isPlaying()) video.pause();
            } catch (Exception ignored) { }
        }
        if (control != null) {
            control.setText("▶");
            control.setVisibility(View.VISIBLE);
        }
    }
    private GradientDrawable createVideoControlCircle() {
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(0x77000000);
        bg.setStroke(dp(1), 0x99FFFFFF);
        return bg;
    }
    private void startFeedVideo(VideoView video, TextView control, String key) {
        if (activeExperienceVideo != null && activeExperienceVideo != video) {
            stopActiveExperienceVideo();
        }
        activeExperienceVideo = video;
        activeExperienceVideoControl = control;
        try {
            if (video.getCurrentPosition() >= video.getDuration() && video.getDuration() > 0) video.seekTo(0);
            video.start();
            control.setText("Ⅱ");
            control.setVisibility(View.VISIBLE);
        } catch (Exception e) {
            control.setText("▶"); control.setVisibility(View.VISIBLE);
        }
    }
    private void toggleFeedVideo(VideoView video, TextView control, String key) {
        if (video == null) return;
        try {
            if (video.isPlaying()) {
                video.pause();
                control.setText("▶");
                control.setVisibility(View.VISIBLE);
                if (activeExperienceVideo == video) {
                    activeExperienceVideo = null;
                    activeExperienceVideoControl = null;
                }
            } else {
                startFeedVideo(video, control, key);
            }
        } catch (Exception ignored) { control.setVisibility(View.VISIBLE); }
    }
    /** لینک امضاشده تازه می‌گیرد و ویدیو را فقط با تأیید کاربر در Movies ذخیره می‌کند. */
    private void saveExperienceVideo(String videoPath) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            Toast.makeText(this, text("برای ذخیره ویدیو وارد حساب شوید"), Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, text("در حال آماده‌سازی ذخیره ویدیو…"), Toast.LENGTH_SHORT).show();
        user.getIdToken(false).addOnSuccessListener(token -> new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                JSONObject body = new JSONObject(); body.put("path", videoPath);
                conn = (HttpURLConnection) new URL(VIDEO_SIGNED_URL_FUNCTION).openConnection();
                conn.setRequestMethod("POST"); conn.setDoOutput(true);
                conn.setConnectTimeout(20000); conn.setReadTimeout(30000);
                conn.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
                conn.setRequestProperty("Authorization", "Bearer " + token.getToken());
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                try (OutputStream out = conn.getOutputStream()) {
                    out.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
                int code = conn.getResponseCode();
                InputStream response = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
                StringBuilder json = new StringBuilder();
                if (response != null) try (BufferedReader br = new BufferedReader(new InputStreamReader(response, StandardCharsets.UTF_8))) {
                    String line; while ((line = br.readLine()) != null) json.append(line);
                }
                JSONObject result = new JSONObject(json.toString());
                String signedUrl = result.optString("url", "");
                if (code < 200 || code >= 300 || signedUrl.isEmpty())
                    throw new IOException(result.optString("error", "لینک ویدیو دریافت نشد"));
                HttpURLConnection download = (HttpURLConnection) new URL(signedUrl).openConnection();
                download.setConnectTimeout(20000); download.setReadTimeout(60000);
                String name = "iNtaj_" + System.currentTimeMillis() + ".mp4";
                ContentValues values = new ContentValues();
                values.put(MediaStore.Video.Media.DISPLAY_NAME, name);
                values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
                values.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/iNtaj");
                values.put(MediaStore.Video.Media.IS_PENDING, 1);
                android.net.Uri target = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
                if (target == null) throw new IOException("ذخیره‌سازی شروع نشد");
                try (InputStream in = download.getInputStream(); OutputStream out = getContentResolver().openOutputStream(target)) {
                    if (out == null) throw new IOException("فایل مقصد باز نشد");
                    byte[] buffer = new byte[8192]; int count;
                    while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                    out.flush();
                } catch (Exception e) {
                    getContentResolver().delete(target, null, null); throw e;
                } finally { download.disconnect(); }
                ContentValues done = new ContentValues(); done.put(MediaStore.Video.Media.IS_PENDING, 0);
                getContentResolver().update(target, done, null, null);
                runOnUiThread(() -> Toast.makeText(this, text("ویدیو در پوشه Movies/iNtaj ذخیره شد"), Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                String message = e.getMessage() == null ? "ذخیره ویدیو ناموفق بود" : e.getMessage();
                runOnUiThread(() -> Toast.makeText(this, text(message), Toast.LENGTH_LONG).show());
            } finally { if (conn != null) conn.disconnect(); }
        }).start()).addOnFailureListener(e -> Toast.makeText(this,
                text("دریافت توکن برای ذخیره ویدیو ناموفق بود"), Toast.LENGTH_LONG).show());
    }
    private String formatVideoTime(int milliseconds) {
        int seconds = Math.max(0, milliseconds / 1000);
        return String.format(java.util.Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
    }
    private void showEditOwnDisplayName(String uid, String currentName) {
        EditText field = new EditText(this); field.setSingleLine(true); field.setText(currentName);
        field.setSelection(field.getText().length()); field.setHint(text("نام نمایشی"));
        new AlertDialog.Builder(this).setTitle(text("تغییر نام نمایشی")).setView(field)
                .setNegativeButton(text("لغو"), null)
                .setPositiveButton(text("ذخیره"), (dialog, which) -> {
                    String value = field.getText().toString().trim();
                    if (value.isEmpty()) { Toast.makeText(this, text("نام نمی‌تواند خالی باشد"), Toast.LENGTH_SHORT).show(); return; }
                    Map<String,Object> updates = new HashMap<>();
                    updates.put("name", value); updates.put("displayName", value);
                    db.collection("users").document(uid).update(updates)
                            .addOnSuccessListener(v -> Toast.makeText(this, text("نام تغییر کرد"), Toast.LENGTH_SHORT).show())
                            .addOnFailureListener(e -> Toast.makeText(this, text("تغییر نام ناموفق بود"), Toast.LENGTH_SHORT).show());
                }).show();
    }
    private void showMyReceivedReactions(String uid) {
        db.collection("experiences").whereEqualTo("userId", uid).limit(50).get()
                .addOnSuccessListener(posts -> {
                    if (posts.isEmpty()) { Toast.makeText(this, text("هنوز واکنشی دریافت نشده است."), Toast.LENGTH_SHORT).show(); return; }
                    LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
                    ScrollView scroll = new ScrollView(this); scroll.addView(root);
                    AlertDialog dialog = new AlertDialog.Builder(this).setTitle(text("واکنش‌های دریافتی"))
                            .setView(scroll).setPositiveButton(text("بستن"), null).create();
                    for (DocumentSnapshot post : posts.getDocuments()) {
                        TextView item = new TextView(this);
                        item.setText(firstNonEmpty(post.getString("title"), post.getString("text"), text("تجربه")));
                        item.setTextSize(14); item.setPadding(dp(12), dp(12), dp(12), dp(12));
                        root.addView(item);
                        item.setOnClickListener(v -> showReactors(post.getReference(), "all"));
                    }
                    dialog.show();
                }).addOnFailureListener(e -> Toast.makeText(this, text("بارگذاری واکنش‌ها ناموفق بود"), Toast.LENGTH_SHORT).show());
    }
    private TextView createProfileStat(String label, String count) {
        TextView view = new TextView(this);
        view.setText(count + "\n" + label);
        view.setTextSize(13);
        view.setTextColor(primaryTextColor());
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(5), dp(5), dp(5), dp(5));
        return view;
    }
    private void loadProfileCount(String uid, String collection, TextView target) {
        db.collection("users").document(uid).collection(collection).get()
                .addOnSuccessListener(q -> {
                    String label = collection.equals("followers") ? text("دنبال‌کننده") : text("دنبال می‌کند");
                    target.setText(q.size() + "\n" + label);
                });
    }
    private void refreshFollowButton(String targetUid, String myId, Button button) {
        db.collection("users").document(myId).collection("following").document(targetUid).get()
                .addOnSuccessListener(doc -> {
                    button.setText(doc.exists() ? text("دنبال می‌کنید") : text("دنبال کردن"));
                    button.setEnabled(true);
                }).addOnFailureListener(e -> button.setEnabled(true));
    }
    private void toggleFollow(String targetUid, String myId, Button button, TextView followersStat) {
        if (targetUid.equals(myId)) return;
        DocumentReference following = db.collection("users").document(myId).collection("following").document(targetUid);
        DocumentReference follower = db.collection("users").document(targetUid).collection("followers").document(myId);
        button.setEnabled(false);
        following.get().addOnSuccessListener(existing -> {
            com.google.firebase.firestore.WriteBatch batch = db.batch();
            if (existing.exists()) {
                batch.delete(following);
                batch.delete(follower);
            } else {
                Map<String, Object> followingData = new HashMap<>();
                followingData.put("userId", targetUid);
                followingData.put("createdAt", FieldValue.serverTimestamp());
                Map<String, Object> followerData = new HashMap<>();
                followerData.put("userId", myId);
                followerData.put("createdAt", FieldValue.serverTimestamp());
                batch.set(following, followingData);
                batch.set(follower, followerData);
            }
            batch.commit().addOnSuccessListener(v -> {
                refreshFollowButton(targetUid, myId, button);
                loadProfileCount(targetUid, "followers", followersStat);
            }).addOnFailureListener(e -> {
                button.setEnabled(true);
                Toast.makeText(this, text("عملیات دنبال‌کردن انجام نشد؛ قوانین فایربیس را بررسی کنید."), Toast.LENGTH_LONG).show();
            });
        }).addOnFailureListener(e -> {
            button.setEnabled(true);
            Toast.makeText(this, text("وضعیت دنبال‌کردن دریافت نشد."), Toast.LENGTH_SHORT).show();
        });
    }
    private void showFollowList(String profileUid, String collection, String title) {
        db.collection("users").document(profileUid).collection(collection).get()
                .addOnSuccessListener(snapshot -> {
                    LinearLayout rows = new LinearLayout(this);
                    rows.setOrientation(LinearLayout.VERTICAL);
                    ScrollView scroll = new ScrollView(this);
                    scroll.addView(rows);
                    if (snapshot.isEmpty()) {
                        TextView empty = new TextView(this);
                        empty.setText(text("هنوز کسی در این فهرست نیست."));
                        empty.setPadding(dp(18), dp(18), dp(18), dp(18));
                        rows.addView(empty);
                    }
                    for (DocumentSnapshot item : snapshot.getDocuments()) {
                        String otherUid = item.getString("userId");
                        if (otherUid == null || otherUid.trim().isEmpty()) continue;
                        TextView row = new TextView(this);
                        row.setText(text("در حال دریافت نام کاربر…"));
                        row.setTextSize(15);
                        row.setPadding(dp(14), dp(12), dp(14), dp(12));
                        rows.addView(row);
                        db.collection("users").document(otherUid).get().addOnSuccessListener(user -> {
                            String n = firstNonEmpty(user.getString("name"), user.getString("displayName"), user.getString("username"), text("کاربر"));
                            row.setText(n);
                            row.setOnClickListener(v -> showPublicProfile(otherUid, n, firstNonEmpty(user.getString("photoUrl"), user.getString("profilePhoto"))));
                        });
                    }
                    new AlertDialog.Builder(this).setTitle(title).setView(scroll).setPositiveButton(text("بستن"), null).show();
                }).addOnFailureListener(e -> Toast.makeText(this, text("فهرست بارگذاری نشد."), Toast.LENGTH_SHORT).show());
    }
    private void addProfileDetail(LinearLayout panel, String label, String value) {
        if (value == null || value.trim().isEmpty()) return;
        TextView detail = new TextView(this);
        detail.setText(label + ": " + value);
        detail.setTextSize(15);
        detail.setTextColor(primaryTextColor());
        detail.setGravity(Gravity.RIGHT);
        detail.setPadding(dp(4), dp(7), dp(4), dp(7));
        panel.addView(detail, new LinearLayout.LayoutParams(-1, -2));
    }
    private void showLargeProfilePhoto(String photo, String name) {
        if (photo == null || photo.trim().isEmpty()) {
            Toast.makeText(this, text("این کاربر عکس پروفایل ندارد."), Toast.LENGTH_SHORT).show();
            return;
        }
        ImageView image = new ImageView(this);
        image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        loadProfileImage(photo, image);
        new AlertDialog.Builder(this).setTitle(name).setView(image).setPositiveButton(text("بستن"), null).show();
    }
    private void setFriendButtonState(String otherUid, Button button) {
        String myId = auth.getCurrentUser() == null ? "" : auth.getCurrentUser().getUid();
        if (myId.isEmpty()) return;
        db.collection("friendRequests").whereEqualTo("senderId", myId).get()
                .addOnSuccessListener(q -> {
                    DocumentSnapshot match = null;
                    for (DocumentSnapshot item : q.getDocuments()) {
                        if (otherUid.equals(item.getString("receiverId"))) { match = item; break; }
                    }
                    if (match == null) button.setText(text("🤝 درخواست دوستی"));
                    else {
                        String status = match.getString("status");
                        button.setText("accepted".equals(status) ? text("✅ دوست هستید") : text("⏳ درخواست فرستاده شده"));
                        button.setEnabled(!"accepted".equals(status));
                    }
                }).addOnFailureListener(e -> button.setText(text("🤝 درخواست دوستی")));
    }
    private void sendFriendRequest(String receiverId, Button button) {
        FirebaseUser current = auth.getCurrentUser();
        if (current == null) {
            Toast.makeText(this, text("برای درخواست دوستی اول وارد حساب شوید."), Toast.LENGTH_SHORT).show();
            return;
        }
        String senderId = current.getUid();
        if (senderId.equals(receiverId)) return;
        button.setEnabled(false);
        db.collection("friendRequests").whereEqualTo("senderId", senderId).get()
                .addOnSuccessListener(existing -> {
                    for (DocumentSnapshot item : existing.getDocuments()) {
                        if (receiverId.equals(item.getString("receiverId"))) {
                            String status = item.getString("status");
                            button.setText("accepted".equals(status) ? text("✅ دوست هستید") : text("⏳ درخواست فرستاده شده"));
                            button.setEnabled(!"accepted".equals(status));
                            return;
                        }
                    }
                    Map<String, Object> request = new java.util.HashMap<>();
                    request.put("senderId", senderId);
                    request.put("receiverId", receiverId);
                    request.put("status", "pending");
                    request.put("createdAt", FieldValue.serverTimestamp());
                    db.collection("friendRequests").add(request)
                            .addOnSuccessListener(ref -> {
                                button.setText(text("⏳ درخواست فرستاده شده"));
                                button.setEnabled(false);
                                Toast.makeText(this, text("درخواست دوستی فرستاده شد."), Toast.LENGTH_SHORT).show();
                            })
                            .addOnFailureListener(e -> {
                                button.setEnabled(true);
                                Toast.makeText(this, text("ارسال درخواست ناموفق بود؛ قوانین فایربیس را بررسی کنید."), Toast.LENGTH_LONG).show();
                            });
                }).addOnFailureListener(e -> {
                    button.setEnabled(true);
                    Toast.makeText(this, text("بررسی درخواست دوستی ناموفق بود."), Toast.LENGTH_SHORT).show();
                });
    }
    private void showIncomingFriendRequests() {
        FirebaseUser current = auth.getCurrentUser();
        if (current == null) return;
        String myId = current.getUid();
        db.collection("friendRequests").whereEqualTo("receiverId", myId).get()
                .addOnSuccessListener(snapshot -> {
                    LinearLayout list = new LinearLayout(this);
                    list.setOrientation(LinearLayout.VERTICAL);
                    ScrollView scroller = new ScrollView(this);
                    scroller.addView(list);
                    boolean hasPending = false;
                    for (DocumentSnapshot request : snapshot.getDocuments()) {
                        if (!"pending".equals(request.getString("status"))) continue;
                        hasPending = true;
                        String senderId = request.getString("senderId");
                        LinearLayout row = new LinearLayout(this);
                        row.setOrientation(LinearLayout.VERTICAL);
                        row.setPadding(dp(10), dp(8), dp(10), dp(8));
                        TextView sender = new TextView(this);
                        sender.setText(text("در حال دریافت نام کاربر…"));
                        row.addView(sender);
                        if (senderId != null) db.collection("users").document(senderId).get().addOnSuccessListener(u ->
                                sender.setText(firstNonEmpty(u.getString("name"), u.getString("username"), text("کاربر"))));
                        LinearLayout actions = new LinearLayout(this);
                        Button accept = new Button(this); accept.setText(text("قبول"));
                        Button reject = new Button(this); reject.setText(text("رد"));
                        actions.addView(accept, new LinearLayout.LayoutParams(0, -2, 1));
                        actions.addView(reject, new LinearLayout.LayoutParams(0, -2, 1));
                        row.addView(actions);
                        list.addView(row);
                        accept.setOnClickListener(v -> respondFriendRequest(request, "accepted", accept, reject));
                        reject.setOnClickListener(v -> respondFriendRequest(request, "rejected", accept, reject));
                    }
                    if (!hasPending) {
                        TextView empty = new TextView(this);
                        empty.setText(text("درخواست دوستی جدیدی نداری."));
                        empty.setPadding(dp(18), dp(18), dp(18), dp(18));
                        list.addView(empty);
                    }
                    new AlertDialog.Builder(this).setTitle(text("درخواست‌های دوستی")).setView(scroller).setPositiveButton(text("بستن"), null).show();
                }).addOnFailureListener(e -> Toast.makeText(this, text("دریافت درخواست‌ها ناموفق بود؛ قوانین فایربیس را بررسی کنید."), Toast.LENGTH_LONG).show());
    }
    private void respondFriendRequest(DocumentSnapshot request, String status, Button accept, Button reject) {
        request.getReference().update("status", status)
                .addOnSuccessListener(unused -> {
                    accept.setEnabled(false); reject.setEnabled(false);
                    accept.setText("accepted".equals(status) ? text("✅ قبول شد") : text("قبول"));
                    reject.setText("rejected".equals(status) ? text("رد شد") : text("رد"));
                    Toast.makeText(this, text("پاسخ ثبت شد."), Toast.LENGTH_SHORT).show();
                    if ("accepted".equals(status)) loadFriends();
                }).addOnFailureListener(e -> Toast.makeText(this, text("ثبت پاسخ ناموفق بود؛ قوانین فایربیس را بررسی کنید."), Toast.LENGTH_LONG).show());
    }
    // =========================================================
    // بارگذاری عکس پروفایل
    // =========================================================
    private void loadProfileImage(String photoUrl, ImageView imageView) {
        if (photoUrl == null || photoUrl.trim().isEmpty() || imageView == null) return;
        final String storedUrl = photoUrl.trim();
        imageView.setTag(storedUrl);
        File cachedProfile = new File(experienceCacheDir("profiles"), experienceCacheKey(storedUrl));
        if (cachedProfile.isFile() && cachedProfile.length() > 0) {
            cachedProfile.setLastModified(System.currentTimeMillis());
            showCachedProfileImage(cachedProfile, imageView, storedUrl);
        }
        if (storedUrl.contains("/storage/v1/object/public/" + PROFILE_BUCKET + "/") ||
                storedUrl.contains("/storage/v1/object/" + PROFILE_BUCKET + "/")) {
            loadPrivateProfileImage(storedUrl, imageView);
            return;
        }
        IMAGE_EXECUTOR.execute(() -> downloadProfileImage(storedUrl, imageView, storedUrl));
    }
    private void loadPrivateProfileImage(String storedUrl, ImageView imageView) {
        IMAGE_EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            try {
                String marker = "/" + PROFILE_BUCKET + "/";
                int markerIndex = storedUrl.indexOf(marker);
                if (markerIndex < 0) return;
                String objectPath = storedUrl.substring(markerIndex + marker.length());
                int queryIndex = objectPath.indexOf('?');
                if (queryIndex >= 0) objectPath = objectPath.substring(0, queryIndex);
                objectPath = URLDecoder.decode(objectPath, "UTF-8");
                FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
                if (currentUser == null) return;
                String idToken = Tasks.await(currentUser.getIdToken(false)).getToken();
                URL functionUrl = new URL(SUPABASE_URL + "/functions/v1/profile-photo-url");
                connection = (HttpURLConnection) functionUrl.openConnection();
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(30000);
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                connection.setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY);
                connection.setRequestProperty("Authorization", "Bearer " + idToken);
                JSONObject body = new JSONObject();
                body.put("path", objectPath);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
                int code = connection.getResponseCode();
                InputStream response = code >= 200 && code < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                if (response == null || code < 200 || code >= 300) return;
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int count;
                while ((count = response.read(buffer)) != -1) bytes.write(buffer, 0, count);
                response.close();
                String signedUrl = new JSONObject(bytes.toString("UTF-8")).optString("url", "");
                if (!signedUrl.isEmpty()) downloadProfileImage(signedUrl, imageView, storedUrl);
            } catch (Exception ignored) {
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }
    private void showCachedProfileImage(File cached, ImageView imageView, String expectedTag) {
        IMAGE_EXECUTOR.execute(() -> {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(cached.getAbsolutePath(), bounds);
            int sample = 1;
            while (bounds.outWidth / sample > 600 || bounds.outHeight / sample > 600) sample *= 2;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap bitmap = BitmapFactory.decodeFile(cached.getAbsolutePath(), options);
            if (bitmap != null) runOnUiThread(() -> {
                if (!isFinishing() && expectedTag.equals(imageView.getTag())) imageView.setImageBitmap(bitmap);
                else if (!bitmap.isRecycled()) bitmap.recycle();
            });
        });
    }
    private void downloadProfileImage(String url, ImageView imageView, String stableCacheKey) {
        HttpURLConnection connection = null;
        File temp = null;
        try {
            File dir = experienceCacheDir("profiles");
            String key = experienceCacheKey(stableCacheKey);
            File cached = new File(dir, key);
            if (!cached.isFile() || cached.length() == 0) {
                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                int code = connection.getResponseCode();
                if (code < 200 || code >= 300) return;
                long size = connection.getContentLengthLong();
                if (size > 8L * 1024L * 1024L) return;
                temp = new File(dir, key + ".tmp");
                long total = 0;
                try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(temp)) {
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        total += count;
                        if (total > 8L * 1024L * 1024L) throw new IOException("Profile too large");
                        output.write(buffer, 0, count);
                    }
                }
                if (total == 0 || !temp.renameTo(cached)) {
                    temp.delete();
                    return;
                }
            }
            showCachedProfileImage(cached, imageView, stableCacheKey);
        } catch (Exception ignored) {
            if (temp != null) temp.delete();
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
    }
