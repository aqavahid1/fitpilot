package com.fitpilot.fitness.i18n

enum class AppLang(val code: String, val isRtl: Boolean) {
    FA("fa", true),
    EN("en", false);

    companion object {
        fun fromCode(code: String?): AppLang = if (code == "en") EN else FA
    }
}

class Str(val lang: AppLang) {
    val isFa: Boolean get() = lang == AppLang.FA

    val appTitle: String get() = if (isFa) "اسمارت‌فیت" else "SmartFit"
    val appSubtitle: String get() = if (isFa) "اسمارت‌فیت • مربی هوشمند تناسب‌اندام خانگی" else "SmartFit • Smart Home Fitness Coach"

    // Bottom Navigation (5 main sections)
    val navHome: String get() = if (isFa) "خانه" else "Home"
    val navWorkout: String get() = if (isFa) "تمرین" else "Workout"
    val navChallenges: String get() = if (isFa) "چالش‌ها" else "Challenges"
    val navNutrition: String get() = if (isFa) "تغذیه" else "Nutrition"
    val navProfile: String get() = if (isFa) "پروفایل" else "Profile"

    // Onboarding & Adult Gate
    val adultOnlyTitle: String get() = if (isFa) "ویژه بزرگسالان (۱۸ سال به بالا)" else "Adults Only (18+)"
    val adultOnlyBody: String get() = if (isFa)
        "اسمارت‌فیت منحصراً برای افراد ۱۸ سال و بالاتر طراحی شده است. برای ادامه باید سن خود را تأیید کنید."
    else
        "SmartFit is designed exclusively for adults aged 18 and older. Please confirm your age to continue."
    val confirm18Check: String get() = if (isFa) "تأیید می‌کنم ۱۸ سال یا بیشتر سن دارم" else "I confirm that I am 18 years of age or older"
    val ageInputLabel: String get() = if (isFa) "سن شما (سال)" else "Your Age (years)"
    val underageBlockedTitle: String get() = if (isFa) "دسترسی محدود برای افراد زیر ۱۸ سال" else "Under-18 Access Blocked"
    val underageBlockedMsg: String get() = if (isFa)
        "متأسفانه استفاده از اسمارت‌فیت برای افراد زیر ۱۸ سال مجاز نیست. هیچ پروفایل یا اطلاعاتی ذخیره نشد."
    else
        "SmartFit cannot be used by individuals under 18. No profile or personal data has been created or stored."
    val yourNameLabel: String get() = if (isFa) "نام شما" else "Your Name"
    val goalTitle: String get() = if (isFa) "هدف اصلی شما" else "Primary Fitness Goal"
    val experienceTitle: String get() = if (isFa) "سطح تجربه" else "Experience Level"
    val lifestyleTitle: String get() = if (isFa) "سبک زندگی و فعالیت روزانه" else "Lifestyle & Activity Level"
    val timePerDayLabel: String get() = if (isFa) "زمان در دسترس روزانه (دقیقه)" else "Daily Available Time (minutes)"
    val optionalMeasurementsTitle: String get() = if (isFa) "اندازه‌گیری‌های اختیاری بدن (رمزنگاری‌شده روی دستگاه)" else "Optional Body Measurements (Encrypted Locally)"
    val startJourneyBtn: String get() = if (isFa) "شروع با فیتو" else "Start with Fito"
    val nextBtn: String get() = if (isFa) "مرحله بعد" else "Next"
    val backBtn: String get() = if (isFa) "بازگشت" else "Back"

    // Fito Greetings & Coach
    val fitoName: String get() = if (isFa) "فیتو" else "Fito"
    fun fitoGreeting(name: String): String = if (isFa)
        "سلام $name جان! من فیتوام — آماده یک تمرین هوشمند، ایمن و پرانرژی با ریتم خودت هستی؟"
    else
        "Hey $name! I'm Fito — ready for a smart, safe, energizing home session at your pace?"
    val askFito: String get() = if (isFa) "گفت‌وگو با فیتو" else "Chat with Fito"
    val offlineNotice: String get() = if (isFa)
        "اتصال اینترنت برقرار نیست. برای گفت‌وگو و تحلیل جمینی اینترنت لازم است؛ تمام تمرین‌ها، ثبت غذا، آب و گام‌شمار به‌صورت آفلاین فعال هستند."
    else
        "You are offline. Internet is required for Gemini AI coaching, while all workouts, logs, and step tracking work offline."

    // Consent Dialog
    val consentTitle: String get() = if (isFa) "تأیید صریح اشتراک‌گذاری با جمینی" else "Explicit Gemini Data Consent"
    val consentSubtitle: String get() = if (isFa)
        "هیچ اطلاعاتی بدون اجازه شما ارسال نمی‌شود. دقیقاً انتخاب کنید چه مواردی برای این درخواست به جمینی ارسال شود:"
    else
        "No personal data is ever sent silently. Choose the exact items to share for this single request:"
    val consentPreviewLabel: String get() = if (isFa) "پیش‌نمایش دقیق متن ارسالی:" else "Exact Payload Preview:"
    val consentApprove: String get() = if (isFa) "تأیید و ارسال" else "Approve & Send"
    val consentCancel: String get() = if (isFa) "انصراف" else "Cancel"

    // Dashboard
    val todayWorkout: String get() = if (isFa) "تمرین امروز" else "Today's Workout"
    val quickActions: String get() = if (isFa) "دسترسی سریع" else "Quick Actions"
    val stepsLabel: String get() = if (isFa) "گام‌های امروز" else "Today's Steps"
    val waterLabel: String get() = if (isFa) "آب دریافتی" else "Water Intake"
    val nutritionLabel: String get() = if (isFa) "خلاصه تغذیه" else "Nutrition Summary"
    val xpLevelLabel: String get() = if (isFa) "سطح و XP" else "XP & Level"
    val weeklyChallenges: String get() = if (isFa) "چالش‌های فعال" else "Active Challenges"
    val bodyTrendTitle: String get() = if (isFa) "روند وزن و اندازه‌ها" else "Weight & Measurements"
    val progressReportTitle: String get() = if (isFa) "آمار و گزارش پیشرفت" else "Stats & Progress"

    // Workouts
    val startWorkout: String get() = if (isFa) "شروع تمرین" else "Start Workout"
    val searchPersianHint: String get() = if (isFa) "جستجو با جمله فارسی (مثلاً: تمرین شکم بدون فشار به زانو)" else "Search naturally (e.g. core or knee-safe)"
    val createPlan: String get() = if (isFa) "ساخت برنامه شخصی" else "Create Custom Plan"
    val yogaSection: String get() = if (isFa) "بخش ویژه یوگا" else "Yoga Studio"
    val cardioSection: String get() = if (isFa) "کاردیو و گام" else "Cardio & Steps"
    val noEquipmentBadge: String get() = if (isFa) "بدون نیاز به تجهیزات" else "No Equipment Needed"
    val noCameraNotice: String get() = if (isFa)
        "شمارش تکرارها به‌صورت دستی و با کنترل شما انجام می‌شود (بدون نیاز به دوربین)."
    else
        "Repetitions are logged manually by you — no camera rep tracking is used."

    // Safety
    val injurySafetyTitle: String get() = if (isFa) "ایمنی درد و آسیب" else "Injury & Pain Safety"
    val nonDiagnosticDisclaimer: String get() = if (isFa)
        "توجه: اسمارت‌فیت تشخیص پزشکی نمی‌دهد. در صورت درد شدید، تورم، بی‌حسی یا ادامه درد حتماً با پزشک یا فیزیوتراپیست مشورت کنید."
    else
        "Notice: SmartFit does not diagnose medical conditions. Consult a qualified healthcare professional for severe, persistent, or worsening pain."
}
