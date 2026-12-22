package com.fitpilot.fitness.domain

/**
 * Anatomical muscle groups used for Primary vs Secondary visualization on the 3D articulated rig.
 */
enum class MuscleGroup(
    val titleFa: String,
    val titleEn: String
) {
    QUADS("چهارسر ران", "Quadriceps"),
    GLUTES("باسن (سرینی)", "Glutes"),
    HAMSTRINGS("همسترینگ (پشت ران)", "Hamstrings"),
    CALVES("ساق پا", "Calves"),
    CHEST("سینه (پکتورال)", "Chest"),
    ANTERIOR_DELT("جلوی شانه", "Front Delts"),
    SHOULDERS("شانه‌ها", "Shoulders"),
    TRICEPS("پشت بازو (سه‌سر)", "Triceps"),
    CORE("شکم و میان‌تنه", "Core & Abs"),
    OBLIQUES("پهلو (مورب شکمی)", "Obliques"),
    LOWER_BACK("کمر (راست‌کننده)", "Lower Back"),
    UPPER_BACK("بالای پشت و کتف", "Upper Back"),
    HIP_FLEXORS("خم‌کننده ران", "Hip Flexors"),
    ADDUCTORS("داخل ران", "Adductors"),
    WRISTS_FOREARMS("مچ و ساعد", "Wrists & Forearms")
}

/**
 * Full 4-phase human exercise movement cycle.
 */
enum class MovementPhase(
    val titleFa: String,
    val titleEn: String,
    val shortFa: String,
    val shortEn: String
) {
    START("وضعیت شروع", "Starting Position", "شروع", "Start"),
    EXECUTION("اجرای حرکت", "Movement Execution", "اجرا", "Move"),
    PEAK_HOLD("انتهای حرکت / مکث", "End Position / Hold", "اوج", "Peak"),
    RETURN("بازگشت کنترل‌شده", "Controlled Return", "بازگشت", "Return");

    companion object {
        fun fromCycleProgress(progress: Float): MovementPhase {
            val p = progress.coerceIn(0f, 1f)
            return when {
                p < 0.14f -> START
                p < 0.44f -> EXECUTION
                p < 0.62f -> PEAK_HOLD
                else -> RETURN
            }
        }
    }
}

/**
 * Supporting spatial reference prop drawn in 3D space so users clearly perceive contact planes.
 */
enum class ExerciseProp {
    NONE,
    MAT,
    WALL_BACK,
    WALL_FRONT
}

/**
 * Honest fidelity classification for every exercise demonstration.
 * Never claims external motion-capture or clinical certification when procedurally generated.
 */
enum class DemoFidelityStatus(
    val badgeFa: String,
    val badgeEn: String,
    val disclaimerFa: String,
    val disclaimerEn: String
) {
    PROCEDURAL_ARTICULATED(
        badgeFa = "مدل سه‌بعدی رویه‌ای",
        badgeEn = "Procedural 3D Guide",
        disclaimerFa = "راهنمای بصری با استخوان‌بندی رویه‌ای (غیرموشن‌کپچر بالینی) — برای یادگیری جهت و ترتیب حرکت.",
        disclaimerEn = "Procedural articulated 3D visual guide (not clinical motion capture) for learning alignment and flow."
    )
}

/**
 * Recommended camera angle id mapped to the UI camera control presets.
 */
enum class RecommendedCamera(val yawDeg: Float, val pitchDeg: Float) {
    THREE_QUARTER(36f, 10f),
    FRONT(0f, 5f),
    SIDE(86f, 6f)
}

/**
 * Structured biomechanical & instructional specification unique to each exercise ID.
 */
data class ExerciseDemoSpec(
    val exerciseId: String,
    val primaryMuscles: List<MuscleGroup>,
    val secondaryMuscles: List<MuscleGroup>,
    val startPositionFa: String,
    val startPositionEn: String,
    val executionFa: String,
    val executionEn: String,
    val endPositionFa: String,
    val endPositionEn: String,
    val controlledReturnFa: String,
    val controlledReturnEn: String,
    val breathingCueFa: String,
    val breathingCueEn: String,
    val commonMistakeFa: String,
    val commonMistakeEn: String,
    val mistakeWhyFa: String,
    val mistakeWhyEn: String,
    val safetyInstructionsFa: String,
    val safetyInstructionsEn: String,
    val recommendedCamera: RecommendedCamera,
    val cycleDurationMs: Int,
    val isTimedHold: Boolean,
    val prop: ExerciseProp,
    val variationLabelFa: String? = null,
    val variationLabelEn: String? = null,
    val fidelityStatus: DemoFidelityStatus = DemoFidelityStatus.PROCEDURAL_ARTICULATED
)

/**
 * Complete demonstration specs for all 17 exercises in [ExerciseCatalog].
 */
object ExerciseDemoCatalog {

    val allSpecs: Map<String, ExerciseDemoSpec> = mapOf(
        "bodyweight_squat" to ExerciseDemoSpec(
            exerciseId = "bodyweight_squat",
            primaryMuscles = listOf(MuscleGroup.QUADS, MuscleGroup.GLUTES),
            secondaryMuscles = listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.CORE, MuscleGroup.CALVES),
            startPositionFa = "صاف بایستید، پاها هم‌عرض شانه، پنجه‌ها کمی رو به بیرون و نگاه رو به جلو.",
            startPositionEn = "Stand tall with feet shoulder-width apart, toes slightly out, gaze forward.",
            executionFa = "با دم، لگن را به عقب بدهید و هم‌زمان زانوها را هم‌راستای پنجه‌ها خم کنید؛ دست‌ها برای تعادل جلو می‌آیند.",
            executionEn = "Inhale, push hips back while bending knees in line with toes; raise arms forward for balance.",
            endPositionFa = "ران‌ها نزدیک موازی زمین، پاشنه‌ها کاملاً روی زمین، سینه باز و ستون فقرات خنثی.",
            endPositionEn = "Thighs near parallel to the floor, heels planted flat, chest tall, neutral spine.",
            controlledReturnFa = "با بازدم، از وسط پا و پاشنه فشار بیاورید و باسن را منقبض کنید تا آرام بایستید.",
            controlledReturnEn = "Exhale, press evenly through feet and heels, and squeeze glutes to stand smoothly.",
            breathingCueFa = "دم عمیق هنگام پایین رفتن • بازدم پیوسته هنگام بلند شدن",
            breathingCueEn = "Inhale down • Exhale smoothly as you rise",
            commonMistakeFa = "جمع شدن زانوها به داخل (والگوس) و بلند شدن پاشنه‌ها از زمین",
            commonMistakeEn = "Knees caving inward (valgus) and heels lifting off the floor",
            mistakeWhyFa = "فشار چرخشی نامتقارن روی مینیسک زانو و تاندون کشکک وارد می‌کند.",
            mistakeWhyEn = "Applies uneven rotational shear to the knees and ankle joints.",
            safetyInstructionsFa = "در صورت درد زانو عمق حرکت را کم کنید یا روی یک صندلی محکم بنشینید و بلند شوید.",
            safetyInstructionsEn = "Limit depth or squat to a sturdy chair if you notice knee discomfort.",
            recommendedCamera = RecommendedCamera.THREE_QUARTER,
            cycleDurationMs = 3400,
            isTimedHold = false,
            prop = ExerciseProp.NONE
        ),
        "wall_incline_pushup" to ExerciseDemoSpec(
            exerciseId = "wall_incline_pushup",
            primaryMuscles = listOf(MuscleGroup.CHEST, MuscleGroup.ANTERIOR_DELT),
            secondaryMuscles = listOf(MuscleGroup.TRICEPS, MuscleGroup.CORE),
            startPositionFa = "رو به دیوار یا لبه محکم مبل بایستید؛ دست‌ها هم‌سطح سینه و کمی بازتر از شانه روی دیوار.",
            startPositionEn = "Face a sturdy wall or counter; palms planted slightly wider than shoulders at chest height.",
            executionFa = "با دم، آرنج‌ها را با زاویه حدود ۴۵ درجه خم کنید و بدن را یکپارچه به دیوار نزدیک کنید.",
            executionEn = "Inhale, bend elbows at ~45° and lower your body as one straight plank toward the wall.",
            endPositionFa = "سینه نزدیک دیوار، بدن صاف از سر تا پاشنه، بدون گود شدن کمر و بدون بالا رفتن شانه‌ها.",
            endPositionEn = "Chest close to the wall, straight head-to-heel alignment, core gently braced.",
            controlledReturnFa = "با بازدم، کف دست‌ها را روی دیوار فشار دهید و بدون قفل شدید آرنج به حالت شروع برگردید.",
            controlledReturnEn = "Exhale, press through palms and return steadily without snapping elbows locked.",
            breathingCueFa = "دم هنگام نزدیک شدن به دیوار • بازدم هنگام هل دادن عقب",
            breathingCueEn = "Inhale toward wall • Exhale as you press back",
            commonMistakeFa = "باز کردن آرنج‌ها تا ۹۰ درجه و افتادن شکم به سمت دیوار",
            commonMistakeEn = "Flaring elbows to 90° and sagging hips toward the wall",
            mistakeWhyFa = "فشار را از سینه به کپسول جلوی شانه و مهره‌های کمری منتقل می‌کند.",
            mistakeWhyEn = "Shifts load off the chest into the anterior shoulder and lumbar spine.",
            safetyInstructionsFa = "اگر مچ درد دارد، زاویه ایستادن را صاف‌تر بگیرید تا فشار کمتری وارد شود.",
            safetyInstructionsEn = "Stand closer to the wall for a gentler angle if your wrists or shoulders are sensitive.",
            recommendedCamera = RecommendedCamera.SIDE,
            cycleDurationMs = 3100,
            isTimedHold = false,
            prop = ExerciseProp.WALL_FRONT,
            variationLabelFa = "نسخه اصلاح‌شده دیواری / کم‌فشار",
            variationLabelEn = "Incline / Wall Low-Load Variation"
        ),
        "classic_pushup" to ExerciseDemoSpec(
            exerciseId = "classic_pushup",
            primaryMuscles = listOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS),
            secondaryMuscles = listOf(MuscleGroup.ANTERIOR_DELT, MuscleGroup.CORE, MuscleGroup.GLUTES),
            startPositionFa = "در وضعیت پلانک بالا روی دست و پنجه پا؛ دست‌ها کمی بازتر از شانه و بدن در یک خط صاف.",
            startPositionEn = "High plank on palms and toes; hands slightly wider than shoulders, body straight.",
            executionFa = "با دم، آرنج‌ها را با زاویه ۴۵ درجه متمایل به عقب خم کنید و قفسه سینه را آرام پایین بیاورید.",
            executionEn = "Inhale, angle elbows back ~45°, and lower your chest under full control.",
            endPositionFa = "سینه چند سانتی‌متر بالای زمین، گردن خنثی، باسن هم‌سطح شانه و پاشنه‌ها.",
            endPositionEn = "Chest just above the mat, neck neutral, hips level with shoulders and heels.",
            controlledReturnFa = "با بازدم، زمین را به سمت پایین هل دهید و یکپارچه به پلانک بالا برگردید.",
            controlledReturnEn = "Exhale, press through the floor and rise back into a solid high plank.",
            breathingCueFa = "دم هنگام پایین آمدن • بازدم هنگام بالا رفتن",
            breathingCueEn = "Inhale lowering • Exhale pressing up",
            commonMistakeFa = "افتادن لگن (قوس کمر) و باز شدن بیش از حد آرنج‌ها",
            commonMistakeEn = "Hips sagging toward floor and elbows flaring wide",
            mistakeWhyFa = "فشار فشاری روی کمر و تاندون‌های شانه ایجاد می‌کند.",
            mistakeWhyEn = "Compresses the lower back and irritates shoulder tendons.",
            safetyInstructionsFa = "در صورت افتادگی کمر، فوراً به نسخه دیواری/شیب‌دار یا روی زانو برگردید.",
            safetyInstructionsEn = "Switch to wall/incline or knee push-ups if your lower back starts to sag.",
            recommendedCamera = RecommendedCamera.SIDE,
            cycleDurationMs = 3000,
            isTimedHold = false,
            prop = ExerciseProp.MAT,
            variationLabelFa = "نسخه استاندارد روی زمین",
            variationLabelEn = "Full Floor Classic Variation"
        ),
        "glute_bridge" to ExerciseDemoSpec(
            exerciseId = "glute_bridge",
            primaryMuscles = listOf(MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS),
            secondaryMuscles = listOf(MuscleGroup.CORE, MuscleGroup.LOWER_BACK),
            startPositionFa = "به پشت روی زیرانداز دراز بکشید؛ زانوها خم، کف پاها هم‌عرض لگن و دست‌ها کنار بدن.",
            startPositionEn = "Lie supine on the mat, knees bent, feet flat hip-width apart, arms resting beside torso.",
            executionFa = "با بازدم، شکم را آرام منقبض کنید و از فشار پاشنه‌ها لگن را به‌تدریج بالا بیاورید.",
            executionEn = "Exhale, lightly brace core, and drive through heels to lift hips smoothly.",
            endPositionFa = "خط صاف از شانه تا لگن و زانو؛ مکث ۱ تا ۲ ثانیه‌ای با انقباض باسن.",
            endPositionEn = "Straight diagonal line from shoulders through hips to knees; brief glute squeeze.",
            controlledReturnFa = "با دم، مهره‌به‌مهره و با کنترل لگن را به زمین برگردانید.",
            controlledReturnEn = "Inhale and lower hips back to the mat slowly with control.",
            breathingCueFa = "بازدم هنگام بالا بردن لگن • دم هنگام پایین آمدن",
            breathingCueEn = "Exhale lifting • Inhale lowering",
            commonMistakeFa = "بالا بردن بیش از حد لگن و قوس دادن شدید به کمر",
            commonMistakeEn = "Overarching the lower back at the top",
            mistakeWhyFa = "کار را از عضلات باسن به مهره‌های کمری منتقل می‌کند.",
            mistakeWhyEn = "Transfers stress from glutes onto the lumbar spine.",
            safetyInstructionsFa = "وزن را روی تیغه‌های شانه و کف پا نگه دارید و به گردن فشار نیاورید.",
            safetyInstructionsEn = "Keep weight across upper back and feet, never pushing into your neck.",
            recommendedCamera = RecommendedCamera.SIDE,
            cycleDurationMs = 3200,
            isTimedHold = false,
            prop = ExerciseProp.MAT
        ),
        "forearm_plank" to ExerciseDemoSpec(
            exerciseId = "forearm_plank",
            primaryMuscles = listOf(MuscleGroup.CORE, MuscleGroup.OBLIQUES),
            secondaryMuscles = listOf(MuscleGroup.SHOULDERS, MuscleGroup.GLUTES, MuscleGroup.LOWER_BACK),
            startPositionFa = "ساعدها را موازی روی زیرانداز دقیقاً زیر شانه‌ها قرار دهید و روی پنجه پا قرار بگیرید.",
            startPositionEn = "Place forearms parallel on the mat directly under shoulders, propped on toes.",
            executionFa = "زانوها را بلند کنید، باسن و شکم را منقبض کنید و خط صاف بدن را شکل دهید.",
            executionEn = "Lift knees off the mat, lightly brace abs and glutes, and lock in neutral alignment.",
            endPositionFa = "بدن در یک خط صاف و ایزومتریک از تاج سر تا پاشنه؛ نگاه به زمین بین دست‌ها.",
            endPositionEn = "Steady isometric plank line from head to heels; eyes focused between forearms.",
            controlledReturnFa = "در پایان زمان، با کنترل زانوها را به آرامی روی زیرانداز بگذارید.",
            controlledReturnEn = "When finished, lower knees gently to the mat with control.",
            breathingCueFa = "نفس‌های پیوسته و آرام از شکم • نفس را حبس نکنید",
            breathingCueEn = "Steady calm breathing • Never hold your breath",
            commonMistakeFa = "افتادن لگن به سمت زمین یا بالا بردن زیاد باسن",
            commonMistakeEn = "Hips sagging downward or piking too high",
            mistakeWhyFa = "گودی کمر باعث فشار به مهره‌ها می‌شود و پیک کردن شکم را آزاد می‌کند.",
            mistakeWhyEn = "Sagging strains lumbar joints; piking disengages core muscles.",
            safetyInstructionsFa = "اگر کمر تیر می‌کشد زانوها را زمین بگذارید یا به حرکت پرنده-سگ بروید.",
            safetyInstructionsEn = "Drop to knees or switch to Bird-Dog if you feel lower-back strain.",
            recommendedCamera = RecommendedCamera.SIDE,
            cycleDurationMs = 3800,
            isTimedHold = true,
            prop = ExerciseProp.MAT
        ),
        "bird_dog" to ExerciseDemoSpec(
            exerciseId = "bird_dog",
            primaryMuscles = listOf(MuscleGroup.CORE, MuscleGroup.LOWER_BACK),
            secondaryMuscles = listOf(MuscleGroup.GLUTES, MuscleGroup.SHOULDERS, MuscleGroup.UPPER_BACK),
            startPositionFa = "در وضعیت چهار دست و پا؛ کف دست‌ها زیر شانه، زانوها زیر لگن و کمر صاف.",
            startPositionEn = "Tabletop position on hands and knees; wrists under shoulders, knees under hips.",
            executionFa = "با بازدم، دست راست را مستقیم جلو و پای چپ را عقب هم‌سطح تنه بکشید.",
            executionEn = "Exhale and extend right arm forward with left leg straight back in line with torso.",
            endPositionFa = "تنه کاملاً ثابت و لگن افقی؛ مکث ۲ ثانیه‌ای بدون چرخش کمر.",
            endPositionEn = "Pelvis level without twisting; brief controlled hold at torso height.",
            controlledReturnFa = "با دم، دست و پا را آرام به وضعیت چهار دست و پا برگردانید و سمت مقابل را آماده کنید.",
            controlledReturnEn = "Inhale and return arm and leg smoothly to tabletop before switching sides.",
            breathingCueFa = "بازدم هنگام کشیدن دست و پا • دم هنگام بازگشت",
            breathingCueEn = "Exhale extending • Inhale returning",
            commonMistakeFa = "بالا پرتاب کردن پا بالاتر از لگن و گود شدن کمر",
            commonMistakeEn = "Kicking leg above hip height and overarching the spine",
            mistakeWhyFa = "فشار چرخشی و قوسی غیرضروری به مهره‌های کمر وارد می‌کند.",
            mistakeWhyEn = "Creates unwanted lumbar extension and pelvic rotation.",
            safetyInstructionsFa = "برای راحتی زانوها از زیرانداز نرم یا حوله تاشده استفاده کنید.",
            safetyInstructionsEn = "Pad knees with a soft mat or folded towel if needed.",
            recommendedCamera = RecommendedCamera.THREE_QUARTER,
            cycleDurationMs = 3600,
            isTimedHold = false,
            prop = ExerciseProp.MAT
        ),
        "dead_bug_crunch" to ExerciseDemoSpec(
            exerciseId = "dead_bug_crunch",
            primaryMuscles = listOf(MuscleGroup.CORE),
            secondaryMuscles = listOf(MuscleGroup.OBLIQUES, MuscleGroup.HIP_FLEXORS),
            startPositionFa = "به پشت روی زیرانداز دراز بکشید؛ زانوها خم، کف پا روی زمین، انگشتان کنار شقیقه.",
            startPositionEn = "Lie on your back with knees bent, feet flat, fingertips resting gently beside temples.",
            executionFa = "با بازدم، تنها با انقباض شکم، تیغه‌های شانه را آرام چند سانتی‌متر بالا بیاورید.",
            executionEn = "Exhale and curl only your upper shoulders gently off the mat using abdominal tension.",
            endPositionFa = "کمر همچنان چسبیده به زمین، فاصله یک مشت بین چانه و سینه حفظ شود.",
            endPositionEn = "Lower back anchored softly to the mat; fist-width gap between chin and chest.",
            controlledReturnFa = "با دم، شانه‌ها را بدون رها کردن ناگهانی آرام روی زیرانداز بخوابانید.",
            controlledReturnEn = "Inhale and uncurl slowly back down without dropping your head.",
            breathingCueFa = "بازدم هنگام بالا آمدن • دم هنگام برگشت به زمین",
            breathingCueEn = "Exhale curling up • Inhale lowering",
            commonMistakeFa = "کشیدن سر و گردن با دست‌ها به جلو",
            commonMistakeEn = "Pulling the head and neck forward with the hands",
            mistakeWhyFa = "به مهره‌های گردن فشار وارد کرده و کارایی عضلات شکم را کم می‌کند.",
            mistakeWhyEn = "Strains cervical joints while reducing abdominal work.",
            safetyInstructionsFa = "اگر گردن حساس است دست‌ها را به‌صورت ضربدری روی سینه قرار دهید.",
            safetyInstructionsEn = "Cross arms gently over your chest if you feel any neck tension.",
            recommendedCamera = RecommendedCamera.SIDE,
            cycleDurationMs = 3000,
            isTimedHold = false,
            prop = ExerciseProp.MAT
        ),
        "reverse_lunge" to ExerciseDemoSpec(
            exerciseId = "reverse_lunge",
            primaryMuscles = listOf(MuscleGroup.QUADS, MuscleGroup.GLUTES),
            secondaryMuscles = listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES, MuscleGroup.CORE),
            startPositionFa = "صاف بایستید، پاها هم‌عرض لگن، دست‌ها کنار تنه یا روی کمر برای تعادل.",
            startPositionEn = "Stand upright with feet hip-width apart and hands ready for balance.",
            executionFa = "با دم، یک پا را کنترل‌شده به عقب گام بردارید و هر دو زانو را آرام خم کنید.",
            executionEn = "Inhale, step one foot backward onto the toes, and lower both knees smoothly.",
            endPositionFa = "هر دو زانو نزدیک ۹۰ درجه؛ زانوی جلو بالای مچ پا و تنه عمودی و متعادل.",
            endPositionEn = "Both knees bent near 90°; front knee stacked over ankle, torso tall and steady.",
            controlledReturnFa = "با بازدم، با فشار کف پای جلو بدن را بالا کشیده و پای عقب را کنار پای جلو بیاورید.",
            controlledReturnEn = "Exhale, press through the front foot, and step back neatly to standing.",
            breathingCueFa = "دم هنگام گام عقب و پایین رفتن • بازدم هنگام بازگشت",
            breathingCueEn = "Inhale lowering • Exhale pressing back up",
            commonMistakeFa = "افتادن زانوی جلو به داخل و خم شدن شدید تنه روی ران",
            commonMistakeEn = "Front knee caving inward and torso collapsing forward",
            mistakeWhyFa = "باعث فشار نامتعادل روی کشکک زانو و برهم خوردن تعادل می‌شود.",
            mistakeWhyEn = "Stresses the medial knee and reduces stability.",
            safetyInstructionsFa = "برای تعادل بیشتر می‌توانید کنار دیوار یا پشتی صندلی تمرین کنید.",
            safetyInstructionsEn = "Keep a wall or sturdy chair nearby for light balance support if needed.",
            recommendedCamera = RecommendedCamera.SIDE,
            cycleDurationMs = 3400,
            isTimedHold = false,
            prop = ExerciseProp.NONE
        ),
        "jumping_jacks" to ExerciseDemoSpec(
            exerciseId = "jumping_jacks",
            primaryMuscles = listOf(MuscleGroup.CALVES, MuscleGroup.SHOULDERS),
            secondaryMuscles = listOf(MuscleGroup.QUADS, MuscleGroup.GLUTES, MuscleGroup.ADDUCTORS, MuscleGroup.CORE),
            startPositionFa = "صاف بایستید، پاها نزدیک به هم و دست‌ها رها در کنار بدن.",
            startPositionEn = "Stand upright with feet close together and arms relaxed at your sides.",
            executionFa = "با یک پرش نرم و کوتاه، پاها را به دو طرف باز کرده و دست‌ها را هم‌زمان بالای سر ببرید.",
            executionEn = "Hop softly onto the balls of your feet, widening legs while sweeping arms overhead.",
            endPositionFa = "پاها بازتر از عرض شانه، زانوها نرم و انعطاف‌پذیر، دست‌ها بالای سر نزدیک به هم.",
            endPositionEn = "Feet wide with soft athletic knees, arms extended comfortably overhead.",
            controlledReturnFa = "با پرش نرم برگشتی، پاها را جمع کنید و دست‌ها را با کنترل کنار بدن پایین بیاورید.",
            controlledReturnEn = "Hop lightly back together and sweep arms smoothly down to your sides.",
            breathingCueFa = "تنفس ریتمیک و منظم • بدون حبس نفس در طول تکرارها",
            breathingCueEn = "Steady rhythmic breathing throughout",
            commonMistakeFa = "فرود سنگین روی پاشنه‌ها با زانوهای کاملاً قفل‌شده",
            commonMistakeEn = "Stiff heel landing with locked knees",
            mistakeWhyFa = "ضربه بالایی به مفصل زانو، مچ پا و کمر منتقل می‌کند.",
            mistakeWhyEn = "Sends sharp impact force into knees, ankles, and spine.",
            safetyInstructionsFa = "در صورت درد زانو یا نیاز به تمرین بی‌صدا، از نسخه گام پهلویی بدون پرش استفاده کنید.",
            safetyInstructionsEn = "Switch to Low-Impact Step Touch if knees hurt or you want zero jumping.",
            recommendedCamera = RecommendedCamera.FRONT,
            cycleDurationMs = 1500,
            isTimedHold = false,
            prop = ExerciseProp.NONE,
            variationLabelFa = "هوازی پرتحرک با پرش نرم",
            variationLabelEn = "Full Jumping Cardio Variation"
        ),
        "step_touch_cardio" to ExerciseDemoSpec(
            exerciseId = "step_touch_cardio",
            primaryMuscles = listOf(MuscleGroup.QUADS, MuscleGroup.GLUTES),
            secondaryMuscles = listOf(MuscleGroup.CALVES, MuscleGroup.SHOULDERS, MuscleGroup.ADDUCTORS),
            startPositionFa = "صاف بایستید، پاها هم‌عرض لگن و شانه‌ها رها؛ بدون هیچ پرشی.",
            startPositionEn = "Stand comfortably with feet hip-width apart and shoulders relaxed — zero jumping.",
            executionFa = "یک گام نرم به راست بردارید، وزن را منتقل کنید و دست‌ها را تا سطح سینه باز کنید.",
            executionEn = "Step softly to the right, shift body weight, and sweep arms comfortably out to chest level.",
            endPositionFa = "پای دیگر را کنار پای تکیه‌گاه به نرمی بزنید (تپ) و سپس جهت حرکت را عوض کنید.",
            endPositionEn = "Lightly tap the trailing foot beside the lead foot before gliding to the opposite side.",
            controlledReturnFa = "با همین ریتم آرام به سمت چپ گام بردارید و دست‌ها را کنترل‌شده جمع کنید.",
            controlledReturnEn = "Step smoothly back left while relaxing arms back down in rhythm.",
            breathingCueFa = "تنفس راحت و روان در حد توان صحبت کردن",
            breathingCueEn = "Easy conversational breathing pace",
            commonMistakeFa = "قوز کردن و بالا کشیدن شانه‌ها به سمت گوش",
            commonMistakeEn = "Slouching forward and shrugging shoulders upward",
            mistakeWhyFa = "گردن را خشک کرده و تنفس عمیق هوازی را محدود می‌کند.",
            mistakeWhyEn = "Creates neck tension and restricts full breathing.",
            safetyInstructionsFa = "این حرکت فاقد پرش و ضربه است؛ طول گام را متناسب با راحتی خود تنظیم کنید.",
            safetyInstructionsEn = "Zero-impact movement; keep step width comfortable for your joints.",
            recommendedCamera = RecommendedCamera.FRONT,
            cycleDurationMs = 2400,
            isTimedHold = false,
            prop = ExerciseProp.NONE,
            variationLabelFa = "نسخه کم‌فشار و بدون پرش",
            variationLabelEn = "Zero-Jump Low-Impact Variation"
        ),
        "mountain_climber" to ExerciseDemoSpec(
            exerciseId = "mountain_climber",
            primaryMuscles = listOf(MuscleGroup.CORE, MuscleGroup.HIP_FLEXORS),
            secondaryMuscles = listOf(MuscleGroup.SHOULDERS, MuscleGroup.QUADS, MuscleGroup.WRISTS_FOREARMS),
            startPositionFa = "پلانک دست صاف؛ کف دست‌ها زیر شانه، پاها کشیده به عقب و لگن ثابت.",
            startPositionEn = "High plank with palms anchored beneath shoulders and legs extended straight back.",
            executionFa = "یک زانو را بدون بالا بردن لگن، با کنترل به سمت سینه بکشید.",
            executionEn = "Drive one knee smoothly toward your chest without letting hips bounce upward.",
            endPositionFa = "زانوی جلو نزدیک میان‌تنه و پای عقب کشیده؛ وزن پخش روی کف دست‌ها.",
            endPositionEn = "Lead knee tucked under torso, trail leg long, steady weight over palms.",
            controlledReturnFa = "پای جلو را به عقب برگردانید و هم‌زمان زانوی مقابل را آرام وارد حرکت کنید.",
            controlledReturnEn = "Return the leg back to plank and smoothly alternate to the opposite knee.",
            breathingCueFa = "بازدم ریتمیک با هر بار کشیدن زانو • نفس را حبس نکنید",
            breathingCueEn = "Rhythmic exhale with each knee drive",
            commonMistakeFa = "بالا پریدن باسن و خم شدن به جلو روی مچ‌ها",
            commonMistakeEn = "Bouncing hips upward and collapsing shoulders",
            mistakeWhyFa = "فشار شدیدی روی مچ دست و شانه ایجاد می‌کند و تمرکز شکم را از بین می‌برد.",
            mistakeWhyEn = "Overloads wrists and shoulders while reducing core engagement.",
            safetyInstructionsFa = "در صورت درد مچ، سرعت را کم کنید یا حرکت را روی لبه مبل/دیوار انجام دهید.",
            safetyInstructionsEn = "Slow the tempo or place hands on an elevated bench if wrists feel tender.",
            recommendedCamera = RecommendedCamera.SIDE,
            cycleDurationMs = 2000,
            isTimedHold = false,
            prop = ExerciseProp.MAT
        ),
        "wall_sit" to ExerciseDemoSpec(
            exerciseId = "wall_sit",
            primaryMuscles = listOf(MuscleGroup.QUADS),
            secondaryMuscles = listOf(MuscleGroup.GLUTES, MuscleGroup.CALVES, MuscleGroup.CORE),
            startPositionFa = "پشت خود را کاملاً به دیوار تکیه دهید و پاها را حدود یک گام جلوتر بگذارید.",
            startPositionEn = "Rest your back flat against a sturdy wall with feet stepped forward hip-width.",
            executionFa = "آرام روی دیوار سر بخورید تا زانوها زاویه راحت ۹۰ تا ۱۲۰ درجه بگیرند.",
            executionEn = "Slide smoothly down the wall until knees settle at a comfortable 90°–120° angle.",
            endPositionFa = "ساق‌ها عمودی بالای مچ پا، کمر چسبیده به دیوار و دست‌ها آرام کنار بدن یا روی دیوار.",
            endPositionEn = "Shins vertical over ankles, lower back gently pressed to wall, arms relaxed.",
            controlledReturnFa = "در پایان نگهداری، با فشار کف پاها و کمک دیوار به‌آرامی به ایستاده برگردید.",
            controlledReturnEn = "When finished, press evenly through your feet and slide slowly back up.",
            breathingCueFa = "تنفس آرام و عمیق در کل مدت نگهداری ایزومتریک",
            breathingCueEn = "Calm steady breaths throughout the isometric hold",
            commonMistakeFa = "جلو افتادن زانوها از پنجه پا و قوز کردن بالای پشت",
            commonMistakeEn = "Knees drifting far ahead of toes and rounded upper back",
            mistakeWhyFa = "فشار روی تاندون کشکک زانو را به‌طور محسوسی بالا می‌برد.",
            mistakeWhyEn = "Increases compressive load on the patellar tendon.",
            safetyInstructionsFa = "در صورت حساسیت زانو، بالاتر بایستید (زاویه حدود ۱۲۰ درجه).",
            safetyInstructionsEn = "Hold a higher angle (~120°) if your knees feel sensitive.",
            recommendedCamera = RecommendedCamera.SIDE,
            cycleDurationMs = 4000,
            isTimedHold = true,
            prop = ExerciseProp.WALL_BACK
        ),
        "yoga_cat_cow" to ExerciseDemoSpec(
            exerciseId = "yoga_cat_cow",
            primaryMuscles = listOf(MuscleGroup.LOWER_BACK, MuscleGroup.UPPER_BACK),
            secondaryMuscles = listOf(MuscleGroup.CORE, MuscleGroup.SHOULDERS, MuscleGroup.WRISTS_FOREARMS),
            startPositionFa = "چهار دست و پا روی زیرانداز؛ مچ‌ها زیر شانه و زانوها دقیقاً زیر لگن.",
            startPositionEn = "Tabletop on the mat; wrists directly under shoulders, knees under hips.",
            executionFa = "با دم، شکم را آرام رها کنید و سینه را باز کنید (گاو)؛ سپس با بازدم پشت را گرد کنید (گربه).",
            executionEn = "Inhale into gentle spinal extension (Cow), then exhale to round the spine smoothly (Cat).",
            endPositionFa = "موج حرکت نرم از لگن تا قفسه سینه بدون فشار به انتهای گردن.",
            endPositionEn = "Fluid spinal wave moving smoothly between open chest and rounded upper back.",
            controlledReturnFa = "با دم بعدی به‌آرامی دوباره ستون فقرات را باز و خنثی کنید.",
            controlledReturnEn = "Transition smoothly back with your next inhale.",
            breathingCueFa = "دم در قوس باز سینه (گاو) • بازدم در گرد کردن پشت (گربه)",
            breathingCueEn = "Inhale Cow • Exhale Cat",
            commonMistakeFa = "انجام خیلی سریع حرکت یا عقب بردن شدید سر",
            commonMistakeEn = "Rushing quickly or cranking the neck sharply upward",
            mistakeWhyFa = "باعث خشکی گردن و کاهش اثر آرام‌بخشی و موبیلیتی حرکت می‌شود.",
            mistakeWhyEn = "Compresses the cervical spine instead of gently mobilizing the back.",
            safetyInstructionsFa = "در صورت درد مچ دست می‌توانید روی مشت یا ساعد تکیه دهید.",
            safetyInstructionsEn = "Rest on forearms or soft fists if your wrists feel sensitive.",
            recommendedCamera = RecommendedCamera.SIDE,
            cycleDurationMs = 4200,
            isTimedHold = false,
            prop = ExerciseProp.MAT
        ),
        "yoga_downward_dog" to ExerciseDemoSpec(
            exerciseId = "yoga_downward_dog",
            primaryMuscles = listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES),
            secondaryMuscles = listOf(MuscleGroup.SHOULDERS, MuscleGroup.UPPER_BACK, MuscleGroup.WRISTS_FOREARMS),
            startPositionFa = "از چهار دست و پا، انگشتان پا را به زیرانداز تکیه دهید و دست‌ها را محکم نگه دارید.",
            startPositionEn = "Start from tabletop with toes tucked and palms grounded shoulder-width apart.",
            executionFa = "با بازدم، لگن را به سمت بالا و عقب ببرید تا بدن شکل هشت (V برعکس) بسازد.",
            executionEn = "Exhale and lift hips up and back into an inverted-V shape, lengthening the spine.",
            endPositionFa = "ستون فقرات کشیده، سر آزاد بین بازوها، زانوها کمی نرم و پاشنه‌ها آرام به سمت زمین.",
            endPositionEn = "Long flat spine, head relaxed between arms, soft knees, heels easing downward.",
            controlledReturnFa = "با دم آرام زانوها را خم کنید و به وضعیت چهار دست و پا برگردید.",
            controlledReturnEn = "Inhale and gently bend knees back down to tabletop.",
            breathingCueFa = "نفس‌های عمیق و پیوسته از بینی در طول نگهداری",
            breathingCueEn = "Deep steady nasal breaths during the hold",
            commonMistakeFa = "قفل کردن زانوها با پشت ران خشک و گرد کردن کمر",
            commonMistakeEn = "Forcing knees locked with tight hamstrings and rounding the spine",
            mistakeWhyFa = "کشش را از پشت ران برداشته و به مهره‌های کمر و شانه منتقل می‌کند.",
            mistakeWhyEn = "Shifts stress into the lower back instead of lengthening hamstrings.",
            safetyInstructionsFa = "در صورت فشار یا سفتی پشت ران، زانوها را به‌اندازه کافی خم نگه دارید.",
            safetyInstructionsEn = "Keep a generous knee bend to prioritize a long neutral spine.",
            recommendedCamera = RecommendedCamera.SIDE,
            cycleDurationMs = 4200,
            isTimedHold = true,
            prop = ExerciseProp.MAT
        ),
        "yoga_warrior_two" to ExerciseDemoSpec(
            exerciseId = "yoga_warrior_two",
            primaryMuscles = listOf(MuscleGroup.QUADS, MuscleGroup.GLUTES),
            secondaryMuscles = listOf(MuscleGroup.ADDUCTORS, MuscleGroup.SHOULDERS, MuscleGroup.CORE),
            startPositionFa = "پاها را باز قرار دهید؛ پنجه پای جلو به سمت حرکت و پای عقب عمود بر آن.",
            startPositionEn = "Take a wide stance with front toes pointing out and back foot grounded perpendicular.",
            executionFa = "زانوی جلو را خم کنید تا درست بالای مچ قرار گیرد و دست‌ها را هم‌سطح شانه باز کنید.",
            executionEn = "Bend front knee directly over ankle and float arms horizontally at shoulder height.",
            endPositionFa = "تنه کاملاً عمودی در مرکز، شانه‌ها پایین و نگاه آرام روی دست جلو.",
            endPositionEn = "Torso centered upright over pelvis, shoulders relaxed, gaze over front hand.",
            controlledReturnFa = "در پایان، با بازدم زانوی جلو را آرام صاف کنید و دست‌ها را پایین بیاورید.",
            controlledReturnEn = "When finished, gently straighten the front leg and relax arms down.",
            breathingCueFa = "دم و بازدم آرام و عمیق • شانه‌ها را بالا نکشید",
            breathingCueEn = "Smooth grounded breathing; keep shoulders relaxed",
            commonMistakeFa = "افتادن زانوی جلو به سمت داخل و منقبض شدن شانه‌ها کنار گوش",
            commonMistakeEn = "Front knee collapsing inward and shrugging shoulders upward",
            mistakeWhyFa = "به بخش داخلی زانو و عضلات بالای گردن فشار می‌آورد.",
            mistakeWhyEn = "Strains the medial knee and upper trapezius.",
            safetyInstructionsFa = "فاصله پاها را متناسب با انعطاف لگن تنظیم کنید تا تعادل کامل بماند.",
            safetyInstructionsEn = "Shorten your stance if hips or knees feel strained.",
            recommendedCamera = RecommendedCamera.FRONT,
            cycleDurationMs = 4400,
            isTimedHold = true,
            prop = ExerciseProp.MAT
        ),
        "yoga_child_pose" to ExerciseDemoSpec(
            exerciseId = "yoga_child_pose",
            primaryMuscles = listOf(MuscleGroup.LOWER_BACK, MuscleGroup.GLUTES),
            secondaryMuscles = listOf(MuscleGroup.SHOULDERS, MuscleGroup.UPPER_BACK, MuscleGroup.CALVES),
            startPositionFa = "روی زانوها بنشینید؛ شست پاها نزدیک به هم و زانوها کمی باز.",
            startPositionEn = "Kneel comfortably on the mat with big toes near each other and knees slightly wide.",
            executionFa = "با بازدم، لگن را آرام به عقب ببرید و تنه را روی ران‌ها به جلو بخوابانید.",
            executionEn = "Exhale, ease hips back toward heels, and fold torso softly forward over thighs.",
            endPositionFa = "دست‌ها کشیده جلو روی زیرانداز، سر و پیشانی رها و شانه‌ها آزاد.",
            endPositionEn = "Arms extended forward along the mat, head resting gently down, shoulders soft.",
            controlledReturnFa = "با دم، کف دست‌ها را به آرامی به سمت زانو بیاورید و تنه را صاف کنید.",
            controlledReturnEn = "Inhale, walk hands slowly back, and roll gently upright.",
            breathingCueFa = "دم عمیق به پهلو و دنده‌ها • بازدم طولانی برای رهاسازی",
            breathingCueEn = "Wide ribcage inhales • Long slow exhales",
            commonMistakeFa = "فشار دادن اجباری لگن به پاشنه‌ها روی زانوی خشک بدون تکیه‌گاه",
            commonMistakeEn = "Forcing hips straight onto stiff knees without support",
            mistakeWhyFa = "باعث فشار فشاری روی مفصل زانو و مچ پا می‌شود.",
            mistakeWhyEn = "Compresses tight knee and ankle joints.",
            safetyInstructionsFa = "در صورت زانودرد، زیر باسن کوسن بگذارید یا عمق خم شدن را کمتر کنید.",
            safetyInstructionsEn = "Place a folded blanket under hips or behind knees if uncomfortable.",
            recommendedCamera = RecommendedCamera.SIDE,
            cycleDurationMs = 4600,
            isTimedHold = true,
            prop = ExerciseProp.MAT
        ),
        "cobra_gentle_stretch" to ExerciseDemoSpec(
            exerciseId = "cobra_gentle_stretch",
            primaryMuscles = listOf(MuscleGroup.LOWER_BACK, MuscleGroup.CHEST),
            secondaryMuscles = listOf(MuscleGroup.SHOULDERS, MuscleGroup.CORE, MuscleGroup.HIP_FLEXORS),
            startPositionFa = "به شکم روی زیرانداز دراز بکشید؛ ساعدها زیر شانه و پاها کشیده و آرام.",
            startPositionEn = "Lie prone on the mat with forearms resting under shoulders and legs relaxed long.",
            executionFa = "با دم، قفسه سینه را به‌آرامی رو به جلو و بالا باز کنید و شانه‌ها را پایین نگه دارید.",
            executionEn = "Inhale and gently glide chest forward and upward while drawing shoulders down.",
            endPositionFa = "کشش ملایم و خوشایند در جلوی تنه و کمر؛ بدون فشار و درد تیرکشنده.",
            endPositionEn = "Gentle open-chest stretch with relaxed hips and zero lumbar pinching.",
            controlledReturnFa = "با بازدم، سینه را با کنترل آرام روی زیرانداز پایین بیاورید.",
            controlledReturnEn = "Exhale and lower your chest smoothly back down to the mat.",
            breathingCueFa = "نفس‌های باز و عمیق در قفسه سینه",
            breathingCueEn = "Smooth open-chest breathing",
            commonMistakeFa = "بالا بردن بیش از حد تنه و فشردن مهره‌های پایین کمر",
            commonMistakeEn = "Pressing up too steeply and crunching the lower back",
            mistakeWhyFa = "مفاصل پشتی مهره‌های کمری را تحت فشار و گرفتگی قرار می‌دهد.",
            mistakeWhyEn = "Compresses lumbar facet joints.",
            safetyInstructionsFa = "در صورت احساس هرگونه تیزی در کمر، ارتفاع را کمتر کنید یا توقف نمایید.",
            safetyInstructionsEn = "Reduce chest height immediately or skip if lower back feels sharp.",
            recommendedCamera = RecommendedCamera.SIDE,
            cycleDurationMs = 4200,
            isTimedHold = true,
            prop = ExerciseProp.MAT
        )
    )

    fun specFor(exercise: ExerciseItem): ExerciseDemoSpec =
        allSpecs[exercise.id] ?: fallbackSpecFor(exercise)

    fun specForId(exerciseId: String): ExerciseDemoSpec? = allSpecs[exerciseId]

    private fun fallbackSpecFor(exercise: ExerciseItem): ExerciseDemoSpec = ExerciseDemoSpec(
        exerciseId = exercise.id,
        primaryMuscles = when {
            BodyZone.CHEST in exercise.affectedZones -> listOf(MuscleGroup.CHEST, MuscleGroup.ANTERIOR_DELT)
            BodyZone.CORE in exercise.affectedZones -> listOf(MuscleGroup.CORE)
            BodyZone.HIPS in exercise.affectedZones -> listOf(MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS)
            else -> listOf(MuscleGroup.QUADS, MuscleGroup.CORE)
        },
        secondaryMuscles = listOf(MuscleGroup.SHOULDERS, MuscleGroup.CALVES),
        startPositionFa = exercise.stepsFa.firstOrNull().orEmpty(),
        startPositionEn = exercise.stepsEn.firstOrNull().orEmpty(),
        executionFa = exercise.stepsFa.getOrElse(1) { exercise.purposeFa },
        executionEn = exercise.stepsEn.getOrElse(1) { exercise.purposeEn },
        endPositionFa = exercise.stepsFa.getOrElse(2) { exercise.postureFa },
        endPositionEn = exercise.stepsEn.getOrElse(2) { exercise.postureEn },
        controlledReturnFa = exercise.stepsFa.lastOrNull().orEmpty(),
        controlledReturnEn = exercise.stepsEn.lastOrNull().orEmpty(),
        breathingCueFa = exercise.breathingFa,
        breathingCueEn = exercise.breathingEn,
        commonMistakeFa = exercise.mistakeFa,
        commonMistakeEn = exercise.mistakeEn,
        mistakeWhyFa = exercise.mistakeWhyFa,
        mistakeWhyEn = exercise.mistakeWhyEn,
        safetyInstructionsFa = exercise.precautionFa,
        safetyInstructionsEn = exercise.precautionEn,
        recommendedCamera = RecommendedCamera.THREE_QUARTER,
        cycleDurationMs = 3400,
        isTimedHold = exercise.isTimedSeconds,
        prop = ExerciseProp.NONE
    )
}
