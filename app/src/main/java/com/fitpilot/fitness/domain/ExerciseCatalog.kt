package com.fitpilot.fitness.domain

enum class WorkoutCategory(val titleFa: String, val titleEn: String) {
    STRENGTH("قدرتی با وزن بدن", "Bodyweight Strength"),
    CARDIO("کاردیو و هوازی", "Cardio & HIIT"),
    YOGA("یوگا و انعطاف", "Yoga & Flexibility"),
    CORE("شکم و میان‌تنه", "Core & Abs"),
    STRETCHING("کشش و موبیلیتی", "Stretching & Mobility"),
    LIGHT("تمرین سبک و ریکاوری", "Light & Recovery")
}

enum class BodyZone(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val side: String // FRONT, BACK, BOTH
) {
    NECK("neck", "گردن", "Neck", "BOTH"),
    SHOULDERS("shoulders", "شانه‌ها", "Shoulders", "BOTH"),
    CHEST("chest", "سینه", "Chest", "FRONT"),
    UPPER_BACK("upper_back", "پشت و کتف", "Upper Back", "BACK"),
    CORE("core", "شکم و میان‌تنه", "Core & Abs", "FRONT"),
    LOWER_BACK("lower_back", "کمر", "Lower Back", "BACK"),
    WRISTS("wrists", "مچ و ساعد", "Wrists & Forearms", "BOTH"),
    HIPS("hips", "لگن و باسن", "Hips & Glutes", "BOTH"),
    KNEES("knees", "زانوها", "Knees", "FRONT"),
    ANKLES("ankles", "مچ پا و ساق", "Ankles & Calves", "BOTH")
}

enum class PoseKey {
    SQUAT,
    PUSHUP,
    PLANK,
    GLUTE_BRIDGE,
    JUMPING_JACK,
    LUNGE,
    CAT_COW,
    DOWNWARD_DOG,
    CHILD_POSE,
    BIRD_DOG,
    CRUNCH,
    MOUNTAIN_CLIMBER,
    WALL_SIT,
    WARRIOR_TWO,
    COBRA_STRETCH,
    INCLINE_PUSHUP,
    STEP_TOUCH
}

data class ExerciseItem(
    val id: String,
    val nameFa: String,
    val nameEn: String,
    val category: WorkoutCategory,
    val difficulty: String, // BEGINNER, INTERMEDIATE, ADVANCED
    val targetMusclesFa: String,
    val targetMusclesEn: String,
    val purposeFa: String,
    val purposeEn: String,
    val stepsFa: List<String>,
    val stepsEn: List<String>,
    val postureFa: String,
    val postureEn: String,
    val breathingFa: String,
    val breathingEn: String,
    val defaultSets: Int,
    val defaultRepsOrSec: Int,
    val isTimedSeconds: Boolean,
    val mistakeFa: String,
    val mistakeEn: String,
    val mistakeWhyFa: String,
    val mistakeWhyEn: String,
    val precautionFa: String,
    val precautionEn: String,
    val affectedZones: List<BodyZone>,
    val poseKey: PoseKey,
    val searchKeywordsFa: List<String>,
    val safeLowRiskAlternativeId: String? = null
)

object ExerciseCatalog {
    val all: List<ExerciseItem> = listOf(
        ExerciseItem(
            id = "bodyweight_squat",
            nameFa = "اسکات با وزن بدن",
            nameEn = "Bodyweight Squat",
            category = WorkoutCategory.STRENGTH,
            difficulty = "BEGINNER",
            targetMusclesFa = "چهارسر ران، سرینی، میان‌تنه",
            targetMusclesEn = "Quadriceps, Glutes, Core",
            purposeFa = "تقویت پایین‌تنه و بهبود تعادل روزمره بدون نیاز به وزنه.",
            purposeEn = "Builds lower-body strength and daily balance without equipment.",
            stepsFa = listOf(
                "پاها را به اندازه عرض شانه باز کنید و پنجه‌ها کمی رو به بیرون باشد.",
                "سینه را بالا نگه دارید و لگن را مثل نشستن روی صندلی به عقب ببرید.",
                "تا جایی پایین بیایید که ران‌ها تقریباً موازی زمین شوند و زانوها هم‌راستای پنجه بمانند.",
                "با فشار از پاشنه‌ها و درگیر کردن عضلات باسن به حالت ایستاده برگردید."
            ),
            stepsEn = listOf(
                "Stand with feet shoulder-width apart and toes slightly turned out.",
                "Keep your chest lifted and push your hips back as if sitting into a chair.",
                "Lower until thighs are near parallel while keeping knees aligned with toes.",
                "Drive evenly through your feet to stand back up smoothly."
            ),
            postureFa = "ستون فقرات صاف، نگاه رو به جلو، زانوها به سمت داخل جمع نشوند.",
            postureEn = "Neutral spine, gaze forward, knees tracking over toes without caving in.",
            breathingFa = "هنگام پایین رفتن دم عمیق و هنگام بالا آمدن بازدم کنترل‌شده.",
            breathingEn = "Inhale steadily on the descent, exhale smoothly as you stand up.",
            defaultSets = 3,
            defaultRepsOrSec = 12,
            isTimedSeconds = false,
            mistakeFa = "جمع شدن زانوها به داخل و بلند شدن پاشنه از زمین",
            mistakeEn = "Knees caving inward and heels lifting off the floor",
            mistakeWhyFa = "این حالت فشار غیرضروری به مفصل زانو و مچ پا وارد می‌کند.",
            mistakeWhyEn = "This places uneven rotational stress on the knee and ankle joints.",
            precautionFa = "در صورت درد زانو دامنه حرکت را کم کنید یا از صندلی کمکی استفاده کنید.",
            precautionEn = "Reduce depth or use a chair behind you if you feel knee discomfort.",
            affectedZones = listOf(BodyZone.KNEES, BodyZone.HIPS, BodyZone.ANKLES),
            poseKey = PoseKey.SQUAT,
            searchKeywordsFa = listOf("پا", "ران", "باسن", "اسکات", "قدرتی", "پایین تنه"),
            safeLowRiskAlternativeId = "glute_bridge"
        ),
        ExerciseItem(
            id = "wall_incline_pushup",
            nameFa = "شنا اصلاح‌شده (دیواری / شیب‌دار)",
            nameEn = "Incline / Wall Push-Up",
            category = WorkoutCategory.STRENGTH,
            difficulty = "BEGINNER",
            targetMusclesFa = "سینه، جلوی شانه، پشت بازو",
            targetMusclesEn = "Chest, Front Shoulders, Triceps",
            purposeFa = "تقویت بالاتنه با فشار ملایم و قابل تنظیم برای مچ و شانه.",
            purposeEn = "Builds upper-body pressing strength with adjustable joint load.",
            stepsFa = listOf(
                "کف دست‌ها را کمی بازتر از عرض شانه روی دیوار یا لبه محکم مبل بگذارید.",
                "بدن را از سر تا پاشنه در یک خط صاف قرار دهید.",
                "آرنج‌ها را با زاویه ۴۵ درجه به عقب خم کنید تا سینه نزدیک تکیه‌گاه شود.",
                "با کنترل کامل بدن را به حالت شروع برگردانید."
            ),
            stepsEn = listOf(
                "Place hands slightly wider than shoulders on a wall or sturdy counter.",
                "Align head, torso, and heels into one steady line.",
                "Bend elbows at roughly 45 degrees until your chest nears the surface.",
                "Press back smoothly without locking elbows harshly."
            ),
            postureFa = "شکم کمی منقبض و کمر بدون گودی بیش از حد.",
            postureEn = "Gently braced core with a neutral lower back.",
            breathingFa = "دم هنگام نزدیک شدن به دیوار، بازدم هنگام هل دادن.",
            breathingEn = "Inhale as you lower in, exhale as you press back.",
            defaultSets = 3,
            defaultRepsOrSec = 10,
            isTimedSeconds = false,
            mistakeFa = "باز شدن بیش از حد آرنج‌ها (۹۰ درجه) و افتادن کمر",
            mistakeEn = "Elbows flaring out to 90 degrees and lower back sagging",
            mistakeWhyFa = "فشار بیش از حد به تاندون شانه و مهره‌های کمری وارد می‌کند.",
            mistakeWhyEn = "This strains the anterior shoulder capsule and lumbar spine.",
            precautionFa = "در صورت درد مچ دست از مشت بسته یا دیوار با شیب کمتر استفاده کنید.",
            precautionEn = "Use a higher wall angle or neutral wrists if wrist discomfort occurs.",
            affectedZones = listOf(BodyZone.SHOULDERS, BodyZone.WRISTS, BodyZone.CHEST),
            poseKey = PoseKey.INCLINE_PUSHUP,
            searchKeywordsFa = listOf("سینه", "بازو", "شانه", "شنا", "بالاتنه", "دیواری", "مبتدی")
        ),
        ExerciseItem(
            id = "classic_pushup",
            nameFa = "شنا سوئدی کلاسیک",
            nameEn = "Classic Push-Up",
            category = WorkoutCategory.STRENGTH,
            difficulty = "INTERMEDIATE",
            targetMusclesFa = "سینه، شانه، سه‌سر بازو، میان‌تنه",
            targetMusclesEn = "Chest, Shoulders, Triceps, Core",
            purposeFa = "تمرین کامل بالاتنه و پایداری تنه بدون تجهیزات.",
            purposeEn = "Complete upper-body and trunk stability exercise.",
            stepsFa = listOf(
                "کف دست‌ها را زیر شانه‌ها روی زمین بگذارید.",
                "بدن را در یک خط مستقیم نگه دارید و باسن را نه بالا ببرید نه رها کنید.",
                "تا نزدیکی زمین پایین بیایید و آرنج‌ها را متمایل به عقب نگه دارید.",
                "با بازدم به بالا برگردید."
            ),
            stepsEn = listOf(
                "Place palms under shoulders with fingers spread.",
                "Maintain a straight plank line from head to heels.",
                "Lower with elbows angled back at 45 degrees.",
                "Push back up steadily while keeping core engaged."
            ),
            postureFa = "گردن در امتداد ستون فقرات و شانه‌ها دور از گوش‌ها.",
            postureEn = "Neck neutral, shoulders drawn away from ears.",
            breathingFa = "دم هنگام پایین آمدن، بازدم هنگام بالا رفتن.",
            breathingEn = "Inhale on descent, exhale on press.",
            defaultSets = 3,
            defaultRepsOrSec = 10,
            isTimedSeconds = false,
            mistakeFa = "افتادن لگن به سمت زمین و جلو آمدن سر",
            mistakeEn = "Hips dropping toward the floor and head jutting forward",
            mistakeWhyFa = "باعث فشار روی کمر و کاهش کارایی عضلات سینه می‌شود.",
            mistakeWhyEn = "Compresses the lower back and reduces chest engagement.",
            precautionFa = "اگر کمر قوس می‌گیرد، زانوها را روی زمین بگذارید یا شنا شیب‌دار انجام دهید.",
            precautionEn = "Switch to knee or incline push-ups if your lower back sags.",
            affectedZones = listOf(BodyZone.SHOULDERS, BodyZone.WRISTS, BodyZone.CHEST, BodyZone.LOWER_BACK),
            poseKey = PoseKey.PUSHUP,
            searchKeywordsFa = listOf("شنا", "سینه", "بازو", "قدرتی", "بالاتنه"),
            safeLowRiskAlternativeId = "wall_incline_pushup"
        ),
        ExerciseItem(
            id = "glute_bridge",
            nameFa = "پل باسن (گلوت بریج)",
            nameEn = "Glute Bridge",
            category = WorkoutCategory.STRENGTH,
            difficulty = "BEGINNER",
            targetMusclesFa = "باسن، همسترینگ، پایدارکننده‌های کمر",
            targetMusclesEn = "Glutes, Hamstrings, Posterior Core",
            purposeFa = "تقویت باسن و پشت ران با حداقل فشار روی زانو و کمر.",
            purposeEn = "Strengthens glutes and hamstrings with minimal knee stress.",
            stepsFa = listOf(
                "به پشت روی زیرانداز دراز بکشید و زانوها را خم کنید.",
                "کف پاها به اندازه عرض لگن روی زمین باشد.",
                "باسن را منقبض کرده و لگن را بالا بیاورید تا خط صاف از شانه تا زانو ساخته شود.",
                "۲ ثانیه مکث کنید و به‌آرامی پایین بیایید."
            ),
            stepsEn = listOf(
                "Lie on your back with knees bent and feet hip-width apart.",
                "Rest arms comfortably beside your torso.",
                "Squeeze glutes and lift hips until knees, hips, and shoulders align.",
                "Pause briefly at the top and lower slowly."
            ),
            postureFa = "وزن روی تیغه‌های شانه و کف پاها، بدون فشار به گردن.",
            postureEn = "Weight on upper back and heels, neck relaxed.",
            breathingFa = "بازدم هنگام بالا آوردن لگن، دم هنگام پایین آوردن.",
            breathingEn = "Exhale as you lift hips, inhale as you lower.",
            defaultSets = 3,
            defaultRepsOrSec = 15,
            isTimedSeconds = false,
            mistakeFa = "قوس دادن بیش از حد به کمر در بالاترین نقطه",
            mistakeEn = "Hyperextending the lower back at the top",
            mistakeWhyFa = "فشار را از باسن به مهره‌های کمری منتقل می‌کند.",
            mistakeWhyEn = "Shifts load away from glutes onto the lumbar spine.",
            precautionFa = "تنها تا خط صاف بدن بالا بروید و شکم را کمی درگیر نگه دارید.",
            precautionEn = "Stop at a straight shoulder-to-knee line.",
            affectedZones = listOf(BodyZone.HIPS, BodyZone.LOWER_BACK),
            poseKey = PoseKey.GLUTE_BRIDGE,
            searchKeywordsFa = listOf("باسن", "لگن", "پشت ران", "بدون فشار به زانو", "پل", "سبک")
        ),
        ExerciseItem(
            id = "forearm_plank",
            nameFa = "پلانک ساعد",
            nameEn = "Forearm Plank",
            category = WorkoutCategory.CORE,
            difficulty = "BEGINNER",
            targetMusclesFa = "عضلات عمقی شکم، میان‌تنه، شانه‌ها",
            targetMusclesEn = "Deep Core, Abs, Shoulders",
            purposeFa = "افزایش استقامت میان‌تنه و بهبود وضعیت قامتی.",
            purposeEn = "Builds core endurance and postural stability.",
            stepsFa = listOf(
                "ساعدها را موازی روی زمین و دقیقاً زیر شانه‌ها بگذارید.",
                "بدن را از سر تا پاشنه صاف نگه دارید.",
                "عضلات شکم و باسن را به آرامی منقبض کنید.",
                "در زمان تعیین‌شده نفس منظم بکشید."
            ),
            stepsEn = listOf(
                "Rest forearms parallel on the mat directly beneath shoulders.",
                "Extend legs back and form a straight line from crown to heels.",
                "Lightly brace abs and glutes.",
                "Hold steadily while breathing calmly."
            ),
            postureFa = "نگاه به زمین بین دست‌ها، باسن نه خیلی بالا و نه افتاده.",
            postureEn = "Eyes toward the floor, hips level with shoulders.",
            breathingFa = "نفس‌های عمیق و پیوسته؛ هرگز نفس را حبس نکنید.",
            breathingEn = "Steady continuous breathing; never hold your breath.",
            defaultSets = 3,
            defaultRepsOrSec = 30,
            isTimedSeconds = true,
            mistakeFa = "گود شدن کمر یا بالا بردن زیاد باسن",
            mistakeEn = "Sagging lower back or piking hips high",
            mistakeWhyFa = "گودی کمر باعث فشار به مهره‌ها و بالا رفتن باسن از کارایی شکم می‌کاهد.",
            mistakeWhyEn = "Sagging strains the spine; piking disengages the core.",
            precautionFa = "در صورت فشار به کمر، روی زانوها پلانک بزنید یا حرکت پرنده-سگ انجام دهید.",
            precautionEn = "Drop to knees or switch to Bird-Dog if lower back feels strained.",
            affectedZones = listOf(BodyZone.CORE, BodyZone.SHOULDERS, BodyZone.LOWER_BACK),
            poseKey = PoseKey.PLANK,
            searchKeywordsFa = listOf("شکم", "پلانک", "میان‌تنه", "کمر", "استقامت"),
            safeLowRiskAlternativeId = "bird_dog"
        ),
        ExerciseItem(
            id = "bird_dog",
            nameFa = "حرکت پرنده-سگ (تعادلی کمر و شکم)",
            nameEn = "Bird-Dog",
            category = WorkoutCategory.CORE,
            difficulty = "BEGINNER",
            targetMusclesFa = "میان‌تنه، راست‌کننده ستون فقرات، باسن",
            targetMusclesEn = "Core, Erector Spinae, Glutes",
            purposeFa = "پایدارسازی ایمن ستون فقرات و تعادل با کمترین فشار مفصلی.",
            purposeEn = "Safe core and spinal stability training with low joint load.",
            stepsFa = listOf(
                "در وضعیت چهار دست و پا قرار بگیرید؛ دست‌ها زیر شانه و زانوها زیر لگن.",
                "دست راست را به جلو و پای چپ را به عقب هم‌سطح تنه بکشید.",
                "۲ ثانیه تعادل را حفظ کنید و بدون چرخاندن لگن برگردید.",
                "سمت مقابل را تکرار کنید."
            ),
            stepsEn = listOf(
                "Start on all fours with hands under shoulders and knees under hips.",
                "Extend right arm forward and left leg straight back in line with torso.",
                "Hold 2 seconds without twisting your hips, then return smoothly.",
                "Alternate sides with control."
            ),
            postureFa = "ستون فقرات کاملاً خنثی، بدون قوس گرفتن کمر هنگام کشیدن پا.",
            postureEn = "Neutral spine, avoiding lower-back arching when extending the leg.",
            breathingFa = "بازدم هنگام کشیدن دست و پا، دم هنگام بازگشت.",
            breathingEn = "Exhale on extension, inhale on return.",
            defaultSets = 3,
            defaultRepsOrSec = 10,
            isTimedSeconds = false,
            mistakeFa = "بالا بردن بیش از حد پا و چرخاندن لگن",
            mistakeEn = "Kicking the leg too high and rotating the pelvis",
            mistakeWhyFa = "باعث فشار چرخشی در ناحیه کمر می‌شود.",
            mistakeWhyEn = "Causes unwanted lumbar hyperextension and twist.",
            precautionFa = "زیر زانو از زیرانداز نرم استفاده کنید.",
            precautionEn = "Pad your knees on a soft mat if needed.",
            affectedZones = listOf(BodyZone.CORE, BodyZone.LOWER_BACK, BodyZone.HIPS),
            poseKey = PoseKey.BIRD_DOG,
            searchKeywordsFa = listOf("شکم", "کمر", "تعادل", "سبک", "پرنده سگ", "میان‌تنه")
        ),
        ExerciseItem(
            id = "dead_bug_crunch",
            nameFa = "کرانچ کنترل‌شده شکم",
            nameEn = "Controlled Abdominal Crunch",
            category = WorkoutCategory.CORE,
            difficulty = "BEGINNER",
            targetMusclesFa = "راست شکمی، عضلات مورب",
            targetMusclesEn = "Rectus Abdominis, Obliques",
            purposeFa = "تمرکز ایمن روی عضلات شکم بدون کشیدن گردن.",
            purposeEn = "Targeted abdominal training without pulling on the neck.",
            stepsFa = listOf(
                "به پشت بخوابید و زانوها را خم کنید؛ کف پاها روی زمین باشد.",
                "نوک انگشتان را کنار گوش‌ها بگذارید و چانه را کمی آزاد نگه دارید.",
                "با منقبض کردن شکم تنها تیغه‌های شانه را از زمین جدا کنید.",
                "با کنترل کامل برگردید."
            ),
            stepsEn = listOf(
                "Lie on your back with knees bent and feet flat on the floor.",
                "Rest fingertips lightly beside your temples without pulling your head.",
                "Curl upper shoulders gently using your abs.",
                "Lower slowly with full control."
            ),
            postureFa = "فاصله یک مشت بین چانه و سینه حفظ شود.",
            postureEn = "Keep a fist-width space between chin and chest.",
            breathingFa = "بازدم هنگام بالا آمدن، دم هنگام برگشت.",
            breathingEn = "Exhale as you curl up, inhale as you lower.",
            defaultSets = 3,
            defaultRepsOrSec = 14,
            isTimedSeconds = false,
            mistakeFa = "کشیدن گردن با دست‌ها به سمت جلو",
            mistakeEn = "Pulling the neck forward with the hands",
            mistakeWhyFa = "فشار به مهره‌های گردن وارد می‌کند و کارایی شکم را کم می‌کند.",
            mistakeWhyEn = "Strains cervical joints instead of engaging the abs.",
            precautionFa = "در صورت درد گردن دست‌ها را روی سینه ضربدری بگذارید.",
            precautionEn = "Cross arms over chest if you experience neck tension.",
            affectedZones = listOf(BodyZone.CORE, BodyZone.NECK),
            poseKey = PoseKey.CRUNCH,
            searchKeywordsFa = listOf("شکم", "سیکس پک", "کرانچ", "پهلو")
        ),
        ExerciseItem(
            id = "reverse_lunge",
            nameFa = "لانج به عقب (لانچ معکوس)",
            nameEn = "Reverse Lunge",
            category = WorkoutCategory.STRENGTH,
            difficulty = "INTERMEDIATE",
            targetMusclesFa = "چهارسر، باسن، تعادل تک‌پا",
            targetMusclesEn = "Quadriceps, Glutes, Single-Leg Balance",
            purposeFa = "تقویت یک‌طرفه پاها با فشار کمتر نسبت به لانج رو به جلو.",
            purposeEn = "Unilateral leg strength with gentler knee mechanics than forward lunges.",
            stepsFa = listOf(
                "ایستاده و صاف باشید، دست‌ها روی کمر یا جلوی سینه.",
                "یک پا را یک گام بلند به عقب ببرید و پنجه را روی زمین بگذارید.",
                "هر دو زانو را تا حدود ۹۰ درجه خم کنید؛ زانوی جلو هم‌راستای مچ بماند.",
                "با فشار پای جلو به حالت ایستاده برگردید."
            ),
            stepsEn = listOf(
                "Stand tall with feet hip-width apart.",
                "Step one foot backward onto the ball of your foot.",
                "Lower until both knees bend near 90 degrees with front knee over ankle.",
                "Press through the front foot to return to standing."
            ),
            postureFa = "تنه عمودی یا با زاویه بسیار کم رو به جلو، بدون چرخش زانو.",
            postureEn = "Torso upright, front knee tracking cleanly.",
            breathingFa = "دم هنگام پایین رفتن، بازدم هنگام برگشت.",
            breathingEn = "Inhale as you lower, exhale as you stand.",
            defaultSets = 3,
            defaultRepsOrSec = 10,
            isTimedSeconds = false,
            mistakeFa = "کوبیدن زانوی عقب به زمین و خم شدن شدید تنه",
            mistakeEn = "Dropping the back knee onto the floor and collapsing torso forward",
            mistakeWhyFa = "باعث ضربه به کشکک زانو و برهم خوردن تعادل می‌شود.",
            mistakeWhyEn = "Impacts the kneecap and destabilizes alignment.",
            precautionFa = "برای تعادل بیشتر می‌توانید کنار دیوار یا صندلی بایستید.",
            precautionEn = "Keep a chair nearby for light balance support if needed.",
            affectedZones = listOf(BodyZone.KNEES, BodyZone.HIPS, BodyZone.ANKLES),
            poseKey = PoseKey.LUNGE,
            searchKeywordsFa = listOf("لانج", "پا", "ران", "باسن", "تعادل"),
            safeLowRiskAlternativeId = "glute_bridge"
        ),
        ExerciseItem(
            id = "jumping_jacks",
            nameFa = "پروانه (جامپینگ جک)",
            nameEn = "Jumping Jacks",
            category = WorkoutCategory.CARDIO,
            difficulty = "BEGINNER",
            targetMusclesFa = "کل بدن، سیستم قلبی-عروقی، شانه‌ها، ساق",
            targetMusclesEn = "Full Body, Cardiovascular System, Calves",
            purposeFa = "گرم کردن سریع و افزایش ضربان قلب در فضای کوچک خانه.",
            purposeEn = "Full-body cardio warm-up in small indoor spaces.",
            stepsFa = listOf(
                "صاف بایستید، پاها جفت و دست‌ها کنار بدن.",
                "با پرش نرم، پاها را باز کنید و هم‌زمان دست‌ها را بالای سر ببرید.",
                "به‌نرمی روی پنجه فرود بیایید و به وضعیت اول برگردید.",
                "ریتم یکنواخت را حفظ کنید."
            ),
            stepsEn = listOf(
                "Stand upright with feet together and arms at your sides.",
                "Lightly jump feet wide while raising arms overhead.",
                "Land softly on the balls of your feet and return smoothly.",
                "Maintain an even rhythm."
            ),
            postureFa = "زانوها کمی نرم هنگام فرود، بدون قفل کردن مفصل.",
            postureEn = "Soft knees on landing; avoid stiff joints.",
            breathingFa = "تنفس ریتمیک و منظم از بینی و دهان.",
            breathingEn = "Steady rhythmic breathing throughout.",
            defaultSets = 3,
            defaultRepsOrSec = 30,
            isTimedSeconds = true,
            mistakeFa = "فرود سنگین روی پاشنه‌ها با زانوی قفل‌شده",
            mistakeEn = "Landing hard on heels with locked knees",
            mistakeWhyFa = "ضربه زیادی به زانو، مچ پا و کمر منتقل می‌کند.",
            mistakeWhyEn = "Transmits excessive impact force to knees and spine.",
            precautionFa = "در صورت درد زانو یا نیاز به تمرین بی‌صدا، نسخه گام‌به‌گام بدون پرش را انجام دهید.",
            precautionEn = "Use low-impact step-out jacks if you want zero jumping impact.",
            affectedZones = listOf(BodyZone.KNEES, BodyZone.ANKLES, BodyZone.SHOULDERS),
            poseKey = PoseKey.JUMPING_JACK,
            searchKeywordsFa = listOf("کاردیو", "پروانه", "هوازی", "گرم کردن", "چربی سوزی", "پرانرژی"),
            safeLowRiskAlternativeId = "step_touch_cardio"
        ),
        ExerciseItem(
            id = "step_touch_cardio",
            nameFa = "گام پهلویی کاردیو بدون پرش",
            nameEn = "Low-Impact Step Touch",
            category = WorkoutCategory.LIGHT,
            difficulty = "BEGINNER",
            targetMusclesFa = "پاها، شانه‌ها، سیستم هوازی سبک",
            targetMusclesEn = "Legs, Shoulders, Gentle Cardio",
            purposeFa = "افزایش گردش خون و ضربان قلب بدون هیچ ضربه‌ای به مفاصل.",
            purposeEn = "Elevates heart rate with zero jumping impact.",
            stepsFa = listOf(
                "یک گام به سمت راست بردارید و دست‌ها را تا سطح شانه باز کنید.",
                "پای چپ را کنار پای راست جفت کنید.",
                "همین حرکت را به سمت چپ تکرار کنید.",
                "با سرعت دلخواه و آرام ادامه دهید."
            ),
            stepsEn = listOf(
                "Step sideways to the right while swinging arms gently.",
                "Tap your left foot beside the right.",
                "Step left and tap right in a smooth rhythm.",
                "Adjust pace to match your energy."
            ),
            postureFa = "بدن رها و صاف، شانه‌ها بدون تنش.",
            postureEn = "Relaxed upright posture with loose shoulders.",
            breathingFa = "نفس عمیق و راحت؛ باید بتوانید به‌راحتی صحبت کنید.",
            breathingEn = "Easy conversational breathing pace.",
            defaultSets = 3,
            defaultRepsOrSec = 40,
            isTimedSeconds = true,
            mistakeFa = "قوز کردن و نگه داشتن شانه‌ها بالا",
            mistakeEn = "Hunching forward and shrugging shoulders",
            mistakeWhyFa = "باعث خشکی گردن و کاهش اکسیژن‌گیری می‌شود.",
            mistakeWhyEn = "Creates neck tension and limits deep breathing.",
            precautionFa = "سرعت را بر اساس سطح انرژی روزانه تنظیم کنید.",
            precautionEn = "Keep steps small and controlled.",
            affectedZones = emptyList(),
            poseKey = PoseKey.STEP_TOUCH,
            searchKeywordsFa = listOf("سبک", "بدون پرش", "بدون فشار به زانو", "کاردیو", "ریکاوری", "مبتدی")
        ),
        ExerciseItem(
            id = "mountain_climber",
            nameFa = "کوهنورد کنترل‌شده",
            nameEn = "Controlled Mountain Climber",
            category = WorkoutCategory.CARDIO,
            difficulty = "INTERMEDIATE",
            targetMusclesFa = "شکم، شانه‌ها، خم‌کننده‌های ران، هوازی",
            targetMusclesEn = "Core, Shoulders, Hip Flexors, Cardio",
            purposeFa = "ترکیب تمرین میان‌تنه و هوازی برای افزایش استقامت.",
            purposeEn = "Combines core stability with brisk cardio conditioning.",
            stepsFa = listOf(
                "در وضعیت پلانک دست صاف قرار بگیرید؛ مچ‌ها زیر شانه.",
                "یک زانو را با کنترل به سمت سینه بکشید.",
                "به‌آرامی یا با ریتم تندتر جای پاها را عوض کنید.",
                "لگن را پایین و ثابت نگه دارید."
            ),
            stepsEn = listOf(
                "Start in a tall plank with hands directly under shoulders.",
                "Drive one knee smoothly toward your chest.",
                "Switch legs in a controlled rhythm.",
                "Keep hips steady without bouncing up."
            ),
            postureFa = "دست‌ها فعال و فشار پخش روی تمام کف دست.",
            postureEn = "Active shoulders pressing evenly through the hands.",
            breathingFa = "بازدم با هر کشش زانو، بدون حبس نفس.",
            breathingEn = "Exhale rhythmically with knee drives.",
            defaultSets = 3,
            defaultRepsOrSec = 25,
            isTimedSeconds = true,
            mistakeFa = "بالا پریدن باسن و تکیه وزن به جلو",
            mistakeEn = "Bouncing hips high and collapsing shoulders",
            mistakeWhyFa = "فشار بیش از حد به مچ و شانه وارد می‌کند.",
            mistakeWhyEn = "Overloads wrists and diminishes core work.",
            precautionFa = "در صورت درد مچ دست از دسته‌های شنا یا دیوار استفاده کنید یا سرعت را کم کنید.",
            precautionEn = "Slow down or perform incline mountain climbers on a wall/bench.",
            affectedZones = listOf(BodyZone.WRISTS, BodyZone.SHOULDERS, BodyZone.CORE, BodyZone.KNEES),
            poseKey = PoseKey.MOUNTAIN_CLIMBER,
            searchKeywordsFa = listOf("کاردیو", "چربی سوزی", "کوهنورد", "شکم", "پرانرژی"),
            safeLowRiskAlternativeId = "step_touch_cardio"
        ),
        ExerciseItem(
            id = "wall_sit",
            nameFa = "نشستن ایزومتریک کنار دیوار (وال سیت)",
            nameEn = "Wall Sit",
            category = WorkoutCategory.STRENGTH,
            difficulty = "BEGINNER",
            targetMusclesFa = "چهارسر ران، استقامت پایین‌تنه",
            targetMusclesEn = "Quadriceps, Lower-Body Endurance",
            purposeFa = "تقویت ایزومتریک ران‌ها بدون حرکت ضربه‌ای.",
            purposeEn = "Static quad endurance without dynamic impact.",
            stepsFa = listOf(
                "پشت خود را به دیوار صاف تکیه دهید.",
                "پاها را یک گام جلوتر بگذارید و به‌آرامی سر بخورید تا زانوها زاویه ۹۰ تا ۱۲۰ درجه بگیرند.",
                "کمر را صاف روی دیوار نگه دارید.",
                "برای مدت تعیین‌شده نگه‌دارید و سپس با کمک دست و دیوار بلند شوید."
            ),
            stepsEn = listOf(
                "Lean your back flat against a sturdy wall.",
                "Step feet forward and slide down to a comfortable 90-120 degree knee angle.",
                "Keep lower back gently pressed against the wall.",
                "Hold steadily and slide back up slowly."
            ),
            postureFa = "زانوها پشت یا هم‌راستای مچ پا باشند، نه جلوتر از پنجه.",
            postureEn = "Shins vertical with knees above ankles.",
            breathingFa = "تنفس آرام و پیوسته در طول نگهداری.",
            breathingEn = "Calm steady breathing throughout the hold.",
            defaultSets = 3,
            defaultRepsOrSec = 30,
            isTimedSeconds = true,
            mistakeFa = "جلو افتادن زانوها از پنجه پا و قوز شانه",
            mistakeEn = "Knees drifting past toes and rounded upper back",
            mistakeWhyFa = "فشار بر تاندون کشکک زانو را افزایش می‌دهد.",
            mistakeWhyEn = "Increases patellar tendon strain.",
            precautionFa = "اگر زانو حساس است، زاویه نشستن را کم‌عمق‌تر نگه دارید.",
            precautionEn = "Stay higher (around 120 degrees) if knees are sensitive.",
            affectedZones = listOf(BodyZone.KNEES),
            poseKey = PoseKey.WALL_SIT,
            searchKeywordsFa = listOf("دیوار", "ران", "قدرتی", "پا", "بدون پرش"),
            safeLowRiskAlternativeId = "glute_bridge"
        ),
        ExerciseItem(
            id = "yoga_cat_cow",
            nameFa = "یوگای گربه-گاو (موبیلیتی ستون فقرات)",
            nameEn = "Cat-Cow Flow",
            category = WorkoutCategory.YOGA,
            difficulty = "BEGINNER",
            targetMusclesFa = "ستون فقرات، گردن، کمر، میان‌تنه",
            targetMusclesEn = "Spine, Neck, Back, Core",
            purposeFa = "کاهش خشکی صبحگاهی یا پشت‌میزی و هماهنگی نفس با حرکت.",
            purposeEn = "Eases spinal stiffness and connects breath to gentle motion.",
            stepsFa = listOf(
                "در حالت چهار دست و پا قرار بگیرید؛ دست‌ها زیر شانه، زانوها زیر لگن.",
                "با دم، شکم را آرام رها کنید، سینه را باز کنید و نگاه را کمی بالا ببرید (گاو).",
                "با بازدم، پشت را به سمت سقف گرد کنید و چانه را به سینه نزدیک کنید (گربه).",
                "حرکت را با ریتم نفس تکرار کنید."
            ),
            stepsEn = listOf(
                "Begin on hands and knees in a comfortable tabletop.",
                "Inhale: soften belly, broaden chest, and lift gaze slightly (Cow).",
                "Exhale: press palms gently, round spine upward, tuck chin (Cat).",
                "Flow smoothly with each breath."
            ),
            postureFa = "حرکت نرم و بدون فشار به انتهای دامنه گردن.",
            postureEn = "Fluid motion without forcing neck extension.",
            breathingFa = "دم در قوس باز سینه، بازدم در گرد کردن پشت.",
            breathingEn = "Inhale into extension, exhale into flexion.",
            defaultSets = 2,
            defaultRepsOrSec = 40,
            isTimedSeconds = true,
            mistakeFa = "انجام سریع حرکت بدون هماهنگی با تنفس یا فشار به گردن",
            mistakeEn = "Rushing through the flow or cranking the neck upward",
            mistakeWhyFa = "موجب تنش گردن و از بین رفتن اثر ریلکسی حرکت می‌شود.",
            mistakeWhyEn = "Creates cervical compression instead of gentle mobility.",
            precautionFa = "در صورت درد مچ دست می‌توانید روی مشت یا ساعد تکیه کنید.",
            precautionEn = "Rest on forearms if wrists are tender.",
            affectedZones = listOf(BodyZone.WRISTS, BodyZone.NECK, BodyZone.LOWER_BACK),
            poseKey = PoseKey.CAT_COW,
            searchKeywordsFa = listOf("یوگا", "کمر", "گردن", "کشش", "موبیلیتی", "پشت میز", "آرامش")
        ),
        ExerciseItem(
            id = "yoga_downward_dog",
            nameFa = "یوگای سگ سرپایین",
            nameEn = "Downward-Facing Dog",
            category = WorkoutCategory.YOGA,
            difficulty = "BEGINNER",
            targetMusclesFa = "پشت ران، ساق پا، شانه‌ها، کمر",
            targetMusclesEn = "Hamstrings, Calves, Shoulders, Back",
            purposeFa = "کشش کل زنجیره پشتی بدن و بازیابی انرژی.",
            purposeEn = "Lengthens the posterior chain and refreshes posture.",
            stepsFa = listOf(
                "از حالت چهار دست و پا، انگشتان پا را روی زمین بگذارید.",
                "لگن را به سمت بالا و عقب ببرید تا بدن شکل هشت (V برعکس) بگیرد.",
                "زانوها را کمی نرم نگه دارید تا پشت صاف بماند.",
                "پاشنه‌ها را به‌آرامی به سمت زمین هدایت کنید (اجباری به چسبیدن نیست)."
            ),
            stepsEn = listOf(
                "From tabletop, tuck toes and lift hips up and back into an inverted V.",
                "Press evenly through palms and lengthen your spine.",
                "Keep a slight bend in knees if hamstrings feel tight.",
                "Relax heels gently toward the mat."
            ),
            postureFa = "ستون فقرات کشیده و سر آزاد بین بازوها.",
            postureEn = "Long spine with head relaxed between upper arms.",
            breathingFa = "نفس‌های آرام شکمی برای رهایی تنش.",
            breathingEn = "Deep steady breaths through the nose.",
            defaultSets = 2,
            defaultRepsOrSec = 30,
            isTimedSeconds = true,
            mistakeFa = "قفل کردن زانوها و گرد کردن کمر",
            mistakeEn = "Locking knees with tight hamstrings and rounding the spine",
            mistakeWhyFa = "باعث قوز شدن کمر و فشار به شانه‌ها می‌شود.",
            mistakeWhyEn = "Shifts stretch away from hamstrings into spinal rounding.",
            precautionFa = "با خم کردن ملایم زانوها، اولویت را به صاف بودن کمر بدهید.",
            precautionEn = "Bend knees slightly to keep your back long.",
            affectedZones = listOf(BodyZone.WRISTS, BodyZone.SHOULDERS, BodyZone.ANKLES),
            poseKey = PoseKey.DOWNWARD_DOG,
            searchKeywordsFa = listOf("یوگا", "کشش", "ساق", "شانه", "پشت ران")
        ),
        ExerciseItem(
            id = "yoga_warrior_two",
            nameFa = "حرکت جنگجوی ۲ (یوگا)",
            nameEn = "Warrior II",
            category = WorkoutCategory.YOGA,
            difficulty = "INTERMEDIATE",
            targetMusclesFa = "ران‌ها، باسن، شانه‌ها، تمرکز ذهنی",
            targetMusclesEn = "Thighs, Hips, Shoulders, Focus",
            purposeFa = "تقویت پاها، باز کردن لگن و بهبود ثبات بدنی.",
            purposeEn = "Builds leg stamina, hip openness, and mental focus.",
            stepsFa = listOf(
                "پاها را باز بگذارید؛ پای جلو رو به جلو و پای عقب با زاویه حدود ۹۰ درجه.",
                "زانوی جلو را خم کنید تا بالای مچ پا قرار گیرد.",
                "دست‌ها را هم‌سطح شانه در دو طرف باز کنید.",
                "نگاه را آرام روی انگشتان دست جلو متمرکز کنید."
            ),
            stepsEn = listOf(
                "Take a wide stance with front toes forward and back foot perpendicular.",
                "Bend front knee directly over front ankle.",
                "Extend arms horizontally at shoulder height.",
                "Gaze softly past your front fingertips."
            ),
            postureFa = "تنه کاملاً عمودی در مرکز و شانه‌ها پایین.",
            postureEn = "Torso centered vertically, shoulders relaxed down.",
            breathingFa = "دم و بازدم یکنواخت و آرام.",
            breathingEn = "Smooth, grounded breaths.",
            defaultSets = 2,
            defaultRepsOrSec = 30,
            isTimedSeconds = true,
            mistakeFa = "افتادن زانوی جلو به داخل و بالا بردن شانه‌ها",
            mistakeEn = "Front knee collapsing inward and shoulders creeping toward ears",
            mistakeWhyFa = "به مفصل زانو و عضلات ذوزنقه‌ای فشار وارد می‌کند.",
            mistakeWhyEn = "Strains the medial knee and upper traps.",
            precautionFa = "فاصله پاها را متناسب با انعطاف خود تنظیم کنید.",
            precautionEn = "Shorten stance if hips or knees feel tight.",
            affectedZones = listOf(BodyZone.KNEES, BodyZone.HIPS, BodyZone.SHOULDERS),
            poseKey = PoseKey.WARRIOR_TWO,
            searchKeywordsFa = listOf("یوگا", "جنگجو", "تعادل", "پا", "تمرکز")
        ),
        ExerciseItem(
            id = "yoga_child_pose",
            nameFa = "حرکت کودک (ریلکسی و کشش کمر)",
            nameEn = "Child's Pose",
            category = WorkoutCategory.STRETCHING,
            difficulty = "BEGINNER",
            targetMusclesFa = "کمر، شانه‌ها، لگن، آرام‌سازی تنفس",
            targetMusclesEn = "Lower Back, Shoulders, Hips, Relaxation",
            purposeFa = "خنک‌سازی، ریلکسیشن عضلات کمر و بازگشت آرامش تنفسی.",
            purposeEn = "Restorative lower-back release and breathing recovery.",
            stepsFa = listOf(
                "روی زانوها بنشینید و شست پاها را به هم نزدیک کنید.",
                "تنه را به آرامی روی ران‌ها بخوابانید و دست‌ها را به جلو بکشید.",
                "پیشانی را به نرمی روی زیرانداز بگذارید.",
                "با هر بازدم تنش شانه‌ها را رها کنید."
            ),
            stepsEn = listOf(
                "Kneel comfortably with big toes touching and knees slightly wide.",
                "Fold torso gently forward and reach arms along the mat.",
                "Rest forehead lightly on the floor or a cushion.",
                "Release tension on each exhale."
            ),
            postureFa = "راحت و بدون فشار به زانو؛ در صورت نیاز زیر باسن کوسن بگذارید.",
            postureEn = "Relaxed posture; place a folded towel under hips if knees feel tight.",
            breathingFa = "دم عمیق به سمت دنده‌ها و بازدم طولانی.",
            breathingEn = "Deep breaths expanding the ribcage, long slow exhales.",
            defaultSets = 1,
            defaultRepsOrSec = 45,
            isTimedSeconds = true,
            mistakeFa = "فشار دادن زانوها در حالت سفتی بدون تکیه‌گاه",
            mistakeEn = "Forcing hips down onto tight knees without support",
            mistakeWhyFa = "ممکن است مفصل زانو را آزرده کند.",
            mistakeWhyEn = "Can irritate compressed knee joints.",
            precautionFa = "اگر زانودرد دارید، زانوها را کمتر خم کنید یا به پشت بخوابید و زانو را به سینه بغل بگیرید.",
            precautionEn = "Keep hips slightly lifted or pad behind knees if sore.",
            affectedZones = listOf(BodyZone.KNEES, BodyZone.ANKLES),
            poseKey = PoseKey.CHILD_POSE,
            searchKeywordsFa = listOf("کشش", "یوگا", "ریکاوری", "آرامش", "کمر", "سبک", "خنک کردن")
        ),
        ExerciseItem(
            id = "cobra_gentle_stretch",
            nameFa = "کشش کبرای ملایم (اسفنکس)",
            nameEn = "Gentle Cobra / Sphinx Stretch",
            category = WorkoutCategory.STRETCHING,
            difficulty = "BEGINNER",
            targetMusclesFa = "سینه، شانه‌ها، جلوی تنه، موبیلیتی ملایم کمر",
            targetMusclesEn = "Chest, Shoulders, Anterior Torso",
            purposeFa = "باز کردن قفسه سینه برای جبران نشستن طولانی پشت میز.",
            purposeEn = "Opens the chest and counteracts prolonged desk sitting.",
            stepsFa = listOf(
                "به شکم روی زمین دراز بکشید و ساعدها را زیر شانه‌ها قرار دهید.",
                "سینه را آرام رو به جلو و بالا باز کنید.",
                "باسن و پاها را رها و آرام نگه دارید.",
                "چند نفس عمیق بکشید."
            ),
            stepsEn = listOf(
                "Lie face down with forearms resting comfortably under shoulders.",
                "Gently lift your chest forward and upward.",
                "Keep shoulders away from ears and legs relaxed.",
                "Hold and breathe deeply."
            ),
            postureFa = "فقط تا حدی بالا بیایید که کشش ملایمی حس شود، بدون درد کمر.",
            postureEn = "Lift only to a comfortable gentle stretch with zero pinching.",
            breathingFa = "نفس آرام و باز در قفسه سینه.",
            breathingEn = "Smooth open-chest breathing.",
            defaultSets = 2,
            defaultRepsOrSec = 30,
            isTimedSeconds = true,
            mistakeFa = "بالا بردن بیش از حد سینه و فشردن مهره‌های کمر",
            mistakeEn = "Pushing too high and compressing the lower back",
            mistakeWhyFa = "می‌تواند باعث درد یا گرفتگی کمر شود.",
            mistakeWhyEn = "Can irritate lumbar facet joints.",
            precautionFa = "در صورت سابقه کمردرد فعال، ارتفاع را کمتر کنید یا از حرکت گربه-گاو استفاده کنید.",
            precautionEn = "Lower chest height or skip if lumbar extension feels sharp.",
            affectedZones = listOf(BodyZone.LOWER_BACK, BodyZone.NECK),
            poseKey = PoseKey.COBRA_STRETCH,
            searchKeywordsFa = listOf("کشش", "پشت میز", "سینه", "شانه", "یوگا", "موبیلیتی")
        )
    )

    fun findById(id: String): ExerciseItem? = all.find { it.id == id }

    /**
     * Supports natural Persian sentence search + English keywords + category/muscle matching.
     */
    fun searchNatural(query: String): List<ExerciseItem> {
        val cleaned = query.trim().lowercase()
        if (cleaned.isEmpty()) return all

        // Normalize Persian characters (ي -> ی, ك -> ک)
        val normalized = cleaned
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace("‌", " ")

        val stopWords = setOf(
            "برای", "میخوام", "می‌خوام", "تمرین", "حرکت", "ورزش", "یه", "یک",
            "با", "در", "به", "که", "داشته", "باشم", "کنم", "بده", "چی", "خوبه",
            "for", "want", "workout", "exercise", "with", "the", "a", "my"
        )
        val tokens = normalized.split(Regex("\\s+"))
            .filter { it.length > 1 && it !in stopWords }
            .ifEmpty { listOf(normalized) }

        val wantsNoKneePressure = normalized.contains("بدون فشار به زانو") ||
            normalized.contains("زانودرد") || normalized.contains("زانو درد") ||
            normalized.contains("knee safe")

        val wantsNoJump = normalized.contains("بدون پرش") || normalized.contains("کم صدا") ||
            normalized.contains("بی صدا") || normalized.contains("low impact")

        return all.mapNotNull { item ->
            if (wantsNoKneePressure && BodyZone.KNEES in item.affectedZones) return@mapNotNull null
            if (wantsNoJump && item.id in setOf("jumping_jacks", "mountain_climber")) return@mapNotNull null

            val haystack = buildString {
                append(item.nameFa).append(' ')
                append(item.nameEn).append(' ')
                append(item.category.titleFa).append(' ')
                append(item.category.titleEn).append(' ')
                append(item.targetMusclesFa).append(' ')
                append(item.targetMusclesEn).append(' ')
                append(item.purposeFa).append(' ')
                append(item.purposeEn).append(' ')
                append(item.searchKeywordsFa.joinToString(" "))
            }.lowercase().replace('ي', 'ی').replace('ك', 'ک')

            val score = tokens.count { token -> haystack.contains(token) }
            if (score > 0 || wantsNoKneePressure || wantsNoJump) item to score else null
        }.sortedByDescending { it.second }.map { it.first }
    }
}

enum class CardioActivity(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val metValue: Double
) {
    WALKING("walking", "پیاده‌روی", "Walking", 3.5),
    RUNNING("running", "دویدن", "Running", 8.0),
    CYCLING("cycling", "دوچرخه‌سواری", "Cycling", 6.5),
    JUMP_ROPE("jump_rope", "طناب‌زنی", "Jump Rope", 9.0),
    HIIT("hiit", "کاردیو / HIIT خانگی", "Home Cardio / HIIT", 7.5);

    fun estimateCalories(minutes: Int, weightKg: Float = 70f): Int {
        if (minutes <= 0) return 0
        // Standard ACSM metabolic equation: kcal = MET * 3.5 * weight(kg) / 200 * minutes
        return ((metValue * 3.5 * weightKg.coerceIn(40f, 150f) / 200.0) * minutes).toInt()
    }
}

data class GymAreaUnlock(
    val id: String,
    val nameFa: String,
    val nameEn: String,
    val requiredXp: Int
)

data class GymEquipmentUnlock(
    val id: String,
    val nameFa: String,
    val nameEn: String,
    val requiredXp: Int
)

data class BadgeItem(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val descFa: String,
    val descEn: String
)

/** Generic progression and achievement data. Fito is the only in-app coach character. */
object FitnessProgressionCatalog {
    val gymAreas = listOf(
        GymAreaUnlock("studio_core", "سالن مرکزی مدرن آبی و سفید", "Modern Blue & White Studio", 0),
        GymAreaUnlock("yoga_corner", "بخش نورگیر یوگا و کشش", "Sunlit Yoga & Mobility Corner", 150),
        GymAreaUnlock("cardio_zone", "منطقه کاردیو و استقامت", "Cardio & Endurance Zone", 350),
        GymAreaUnlock("recovery_lounge", "سالن ریکاوری و آرامش", "Recovery & Mobility Lounge", 650)
    )

    val gymEquipment = listOf(
        GymEquipmentUnlock("yoga_mat", "زیرانداز تمرین", "Training Mat", 0),
        GymEquipmentUnlock("step_box", "باکس تمرین تعادلی", "Balance Step Box", 100),
        GymEquipmentUnlock("hydration_bar", "ایستگاه آبرسانی هوشمند", "Hydration Station", 250),
        GymEquipmentUnlock("spin_corner", "دوچرخه ثابت", "Stationary Bike", 450),
        GymEquipmentUnlock("wall_mirror_lights", "آینه و نورپردازی حرفه‌ای", "Pro Studio Lighting", 750)
    )

    val badges = listOf(
        BadgeItem("first_workout", "قدم اول", "First Step", "اولین تمرین خود را تکمیل کردید.", "Completed your first workout."),
        BadgeItem("hydration_hero", "قهرمان آبرسانی", "Hydration Hero", "رسیدن به هدف آب روزانه.", "Reached daily water goal."),
        BadgeItem("zen_explorer", "آرامش‌جو", "Zen Explorer", "یک جلسه یوگا یا کشش کامل.", "Completed a yoga or mobility session."),
        BadgeItem("consistency_3", "تداوم ۳ روزه", "3-Day Rhythm", "۳ روز فعالیت متعادل.", "3 active days of healthy consistency."),
        BadgeItem("safety_first", "پایش هوشمند ایمنی", "Safety First", "ثبت آگاهانه وضعیت سلامت.", "Mindfully logged pain/safety check.")
    )

    fun levelForXp(xp: Int): Int = (xp.coerceAtLeast(0) / 100) + 1
}
