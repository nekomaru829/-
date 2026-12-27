package com.example.model

enum class HabitMotionCategory(val label: String) {
    MORNING("朝・起床"),
    CARE("洗面・ケア"),
    FOOD("食事・飲物"),
    MOVE("移動・外出"),
    DIGITAL("スマホ・機器"),
    STUDY("勉強・仕事"),
    EXERCISE("運動・休憩"),
    HOME("家事・生活"),
    SOCIAL("交流・連絡"),
    NIGHT("夜・就寝"),
    BELONGINGS("持ち物・準備")
}

enum class HabitMotionType(
    val displayLabel: String,
    val category: HabitMotionCategory,
    val defaultVerification: HabitVerificationType
) {
    // 起床・朝の準備
    WAKE_UP("起床・アラーム", HabitMotionCategory.MORNING, HabitVerificationType.LONG_PRESS_HOLD),
    SIT_UP("起き上がる", HabitMotionCategory.MORNING, HabitVerificationType.LONG_PRESS_HOLD),
    MAKE_BED("布団を整える", HabitMotionCategory.MORNING, HabitVerificationType.LONG_PRESS_HOLD),
    OPEN_CURTAIN("カーテンを開ける", HabitMotionCategory.MORNING, HabitVerificationType.LONG_PRESS_HOLD),
    OPEN_WINDOW("換気・窓開け", HabitMotionCategory.MORNING, HabitVerificationType.LONG_PRESS_HOLD),
    MORNING_STRETCH("伸びをする", HabitMotionCategory.MORNING, HabitVerificationType.MOTION_RHYTHM),
    YAWN("あくびをする", HabitMotionCategory.MORNING, HabitVerificationType.LONG_PRESS_HOLD),
    CHECK_CLOCK("時計を見る", HabitMotionCategory.MORNING, HabitVerificationType.LONG_PRESS_HOLD),
    WEAR_SLIPPERS("スリッパを履く", HabitMotionCategory.MORNING, HabitVerificationType.LONG_PRESS_HOLD),
    LIGHT_ON("電気をつける", HabitMotionCategory.MORNING, HabitVerificationType.LONG_PRESS_HOLD),
    LIGHT_OFF("電気を消す", HabitMotionCategory.NIGHT, HabitVerificationType.LONG_PRESS_HOLD),
    CHANGE_CLOTHES("服を選ぶ・着替える", HabitMotionCategory.MORNING, HabitVerificationType.TIMER),

    // 洗面・身だしなみ
    FAUCET_WATER("蛇口・水を出す", HabitMotionCategory.CARE, HabitVerificationType.LONG_PRESS_HOLD),
    WASH_HANDS("手洗い", HabitMotionCategory.CARE, HabitVerificationType.MOTION_RHYTHM),
    WASH_FACE("洗顔", HabitMotionCategory.CARE, HabitVerificationType.MOTION_RHYTHM),
    WIPE_TOWEL("タオルで拭く", HabitMotionCategory.CARE, HabitVerificationType.MOTION_RHYTHM),
    BRUSH_TEETH("歯磨き", HabitMotionCategory.CARE, HabitVerificationType.MOTION_RHYTHM),
    RINSE_MOUTH("口をすすぐ", HabitMotionCategory.CARE, HabitVerificationType.LONG_PRESS_HOLD),
    COMB_HAIR("髪をとかす", HabitMotionCategory.CARE, HabitVerificationType.MOTION_RHYTHM),
    DRY_HAIR("髪を乾かす", HabitMotionCategory.CARE, HabitVerificationType.TIMER),
    LOOK_MIRROR("鏡を見る", HabitMotionCategory.CARE, HabitVerificationType.LONG_PRESS_HOLD),
    GLASSES("眼鏡・コンタクト", HabitMotionCategory.CARE, HabitVerificationType.LONG_PRESS_HOLD),
    MAKEUP("化粧・スキンケア", HabitMotionCategory.CARE, HabitVerificationType.TIMER),
    PERFUME("香水・ミスト", HabitMotionCategory.CARE, HabitVerificationType.LONG_PRESS_HOLD),
    TRIM_NAILS("爪を切る", HabitMotionCategory.CARE, HabitVerificationType.TIMER),
    SHOWER("シャワー・入浴", HabitMotionCategory.CARE, HabitVerificationType.TIMER),

    // 食事・飲み物
    POUR_WATER("水を注ぐ", HabitMotionCategory.FOOD, HabitVerificationType.LONG_PRESS_HOLD),
    DRINK_WATER("水を飲む", HabitMotionCategory.FOOD, HabitVerificationType.LONG_PRESS_HOLD),
    DRINK_TEA("お茶を飲む", HabitMotionCategory.FOOD, HabitVerificationType.LONG_PRESS_HOLD),
    BREW_COFFEE("コーヒーを淹れる", HabitMotionCategory.FOOD, HabitVerificationType.TIMER),
    FRIDGE("冷蔵庫を開閉", HabitMotionCategory.FOOD, HabitVerificationType.LONG_PRESS_HOLD),
    PREPARE_PLATE("お皿を並べる", HabitMotionCategory.FOOD, HabitVerificationType.LONG_PRESS_HOLD),
    EAT("食べる・箸", HabitMotionCategory.FOOD, HabitVerificationType.TIMER),
    EAT_SPOON("スプーンで食べる", HabitMotionCategory.FOOD, HabitVerificationType.TIMER),
    TOAST_BREAD("パンを焼く", HabitMotionCategory.FOOD, HabitVerificationType.TIMER),
    CRACK_EGG("卵を割る", HabitMotionCategory.FOOD, HabitVerificationType.LONG_PRESS_HOLD),
    STIR_COOK("混ぜる・炒める", HabitMotionCategory.FOOD, HabitVerificationType.MOTION_RHYTHM),
    COOK("鍋・湯沸かし", HabitMotionCategory.FOOD, HabitVerificationType.TIMER),
    WASH_DISHES("食器を洗う", HabitMotionCategory.FOOD, HabitVerificationType.MOTION_RHYTHM),

    // 移動・外出
    WEAR_SHOES("靴を履く・結ぶ", HabitMotionCategory.MOVE, HabitVerificationType.LONG_PRESS_HOLD),
    DOOR_OUT("ドアを開けて外出", HabitMotionCategory.MOVE, HabitVerificationType.LONG_PRESS_HOLD),
    WALK("歩く", HabitMotionCategory.MOVE, HabitVerificationType.WALK_DISTANCE),
    RUN("走る", HabitMotionCategory.MOVE, HabitVerificationType.WALK_DISTANCE),
    STAND_STILL("立ち止まる", HabitMotionCategory.MOVE, HabitVerificationType.TIMER),
    STAIRS("階段を上る", HabitMotionCategory.MOVE, HabitVerificationType.WALK_DISTANCE),
    STAIRS_DOWN("階段を下りる", HabitMotionCategory.MOVE, HabitVerificationType.WALK_DISTANCE),
    ELEVATOR("エレベーター", HabitMotionCategory.MOVE, HabitVerificationType.TIMER),
    TRAFFIC_LIGHT("信号待ち・横断", HabitMotionCategory.MOVE, HabitVerificationType.TIMER),
    BICYCLE("自転車に乗る", HabitMotionCategory.MOVE, HabitVerificationType.TIMER),
    TRAIN("電車に乗る", HabitMotionCategory.MOVE, HabitVerificationType.TIMER),
    UMBRELLA("傘をさす", HabitMotionCategory.MOVE, HabitVerificationType.LONG_PRESS_HOLD),

    // スマホ・デジタル
    PHONE_CHECK("スマホを見る", HabitMotionCategory.DIGITAL, HabitVerificationType.LONG_PRESS_HOLD),
    PHONE_PUT_AWAY("スマホを置く", HabitMotionCategory.DIGITAL, HabitVerificationType.LONG_PRESS_HOLD),
    CHARGE_PHONE("スマホを充電", HabitMotionCategory.DIGITAL, HabitVerificationType.LONG_PRESS_HOLD),
    TYPING_PC("PC・タイピング", HabitMotionCategory.DIGITAL, HabitVerificationType.TIMER),
    HEADPHONES("音楽・イヤホン", HabitMotionCategory.DIGITAL, HabitVerificationType.TIMER),
    SCREEN_BREAK("目を休める", HabitMotionCategory.DIGITAL, HabitVerificationType.TIMER),
    MUTE_ALARM("通知オフ・静音", HabitMotionCategory.DIGITAL, HabitVerificationType.LONG_PRESS_HOLD),

    // 勉強・仕事
    STUDY("勉強・読書", HabitMotionCategory.STUDY, HabitVerificationType.TIMER),
    WRITE("メモ・日記・書く", HabitMotionCategory.STUDY, HabitVerificationType.LONG_PRESS_HOLD),
    READ_NOTES("ノート見直し", HabitMotionCategory.STUDY, HabitVerificationType.TIMER),
    DESK_TIDY("机を片付ける", HabitMotionCategory.STUDY, HabitVerificationType.MOTION_RHYTHM),
    POMODORO("集中タイマー", HabitMotionCategory.STUDY, HabitVerificationType.TIMER),
    CALENDAR_PLAN("予定を確認する", HabitMotionCategory.STUDY, HabitVerificationType.LONG_PRESS_HOLD),

    // 運動・呼吸
    STRETCH("ストレッチ", HabitMotionCategory.EXERCISE, HabitVerificationType.MOTION_RHYTHM),
    SQUAT("スクワット", HabitMotionCategory.EXERCISE, HabitVerificationType.MOTION_RHYTHM),
    PUSH_UP("腕立て伏せ", HabitMotionCategory.EXERCISE, HabitVerificationType.MOTION_RHYTHM),
    JUMP_ROPE("縄跳び", HabitMotionCategory.EXERCISE, HabitVerificationType.MOTION_RHYTHM),
    PLANK("プランク・体幹", HabitMotionCategory.EXERCISE, HabitVerificationType.TIMER),
    YOGA("ヨガ・姿勢", HabitMotionCategory.EXERCISE, HabitVerificationType.TIMER),
    BREATHE("深呼吸・瞑想", HabitMotionCategory.EXERCISE, HabitVerificationType.TIMER),
    SHOULDER_ROLL("肩回し", HabitMotionCategory.EXERCISE, HabitVerificationType.MOTION_RHYTHM),

    // 家事・生活
    CLEAN("掃除・ほうき", HabitMotionCategory.HOME, HabitVerificationType.MOTION_RHYTHM),
    VACUUM("掃除機をかける", HabitMotionCategory.HOME, HabitVerificationType.MOTION_RHYTHM),
    LAUNDRY("洗濯・干す", HabitMotionCategory.HOME, HabitVerificationType.MOTION_RHYTHM),
    FOLD_CLOTHES("服をたたむ", HabitMotionCategory.HOME, HabitVerificationType.TIMER),
    TAKE_OUT_TRASH("ゴミを捨てる", HabitMotionCategory.HOME, HabitVerificationType.LONG_PRESS_HOLD),
    WATER_PLANT("植物に水やり", HabitMotionCategory.HOME, HabitVerificationType.LONG_PRESS_HOLD),
    WIPE_TABLE("テーブルを拭く", HabitMotionCategory.HOME, HabitVerificationType.MOTION_RHYTHM),
    VENTILATE("部屋を整える", HabitMotionCategory.HOME, HabitVerificationType.LONG_PRESS_HOLD),

    // コミュニケーション
    GREET("挨拶・手を振る", HabitMotionCategory.SOCIAL, HabitVerificationType.LONG_PRESS_HOLD),
    CALL("電話する", HabitMotionCategory.SOCIAL, HabitVerificationType.TIMER),
    CHAT("返信・メッセージ", HabitMotionCategory.SOCIAL, HabitVerificationType.LONG_PRESS_HOLD),
    SMILE("笑顔・感謝", HabitMotionCategory.SOCIAL, HabitVerificationType.LONG_PRESS_HOLD),

    // 夜・就寝
    SLEEP_PREP("睡眠準備・月", HabitMotionCategory.NIGHT, HabitVerificationType.TIMER),
    BATH_TUB("湯船に浸かる", HabitMotionCategory.NIGHT, HabitVerificationType.TIMER),
    AROMA("アロマ・リラックス", HabitMotionCategory.NIGHT, HabitVerificationType.TIMER),
    LIE_DOWN("布団に入る・就寝", HabitMotionCategory.NIGHT, HabitVerificationType.LONG_PRESS_HOLD),

    // 持ち物・外出準備
    PACK_BAG("荷物を準備", HabitMotionCategory.BELONGINGS, HabitVerificationType.LONG_PRESS_HOLD),
    KEYS("鍵を持つ・施錠", HabitMotionCategory.BELONGINGS, HabitVerificationType.LONG_PRESS_HOLD),
    WALLET("財布・IC確認", HabitMotionCategory.BELONGINGS, HabitVerificationType.LONG_PRESS_HOLD),
    WATER_BOTTLE("水筒を持つ", HabitMotionCategory.BELONGINGS, HabitVerificationType.LONG_PRESS_HOLD),
    MEDICINE("薬・サプリ", HabitMotionCategory.BELONGINGS, HabitVerificationType.LONG_PRESS_HOLD);

    companion object {
        private val KEYWORD_RULES: List<Pair<List<String>, HabitMotionType>> = listOf(
            // 起床・朝
            listOf("目覚まし", "アラーム", "alarm", "起床", "起きる") to WAKE_UP,
            listOf("起き上が", "sit up", "situp") to SIT_UP,
            listOf("布団", "ベッド", "シーツ", "枕", "bed", "make bed") to MAKE_BED,
            listOf("カーテン", "curtain", "朝日", "日光", "太陽") to OPEN_CURTAIN,
            listOf("窓", "換気", "window", "空気") to OPEN_WINDOW,
            listOf("伸び", "のび", "morning stretch") to MORNING_STRETCH,
            listOf("あくび", "yawn", "眠") to YAWN,
            listOf("時計", "時間", "clock", "watch") to CHECK_CLOCK,
            listOf("スリッパ", "slipper") to WEAR_SLIPPERS,
            listOf("電気を消", "消灯", "light off", "暗く") to LIGHT_OFF,
            listOf("電気", "照明", "ライト", "light on") to LIGHT_ON,
            listOf("服", "着替", "上着", "シャツ", "clothe", "outfit") to CHANGE_CLOTHES,

            // 洗面・ケア
            listOf("歯磨", "歯ぶらし", "歯ブラシ", "歯磨き", "brush", "teeth") to BRUSH_TEETH,
            listOf("うがい", "口をすす", "すすぐ", "rinse", "mouth") to RINSE_MOUTH,
            listOf("手洗", "手を洗", "石鹸", "hand wash", "wash hand") to WASH_HANDS,
            listOf("洗顔", "顔を洗", "水を顔", "wash face") to WASH_FACE,
            listOf("タオル", "拭く", "towel") to WIPE_TOWEL,
            listOf("蛇口", "水を出す", "faucet") to FAUCET_WATER,
            listOf("シャワー", "shower") to SHOWER,
            listOf("風呂", "入浴", "湯船", "bath") to BATH_TUB,
            listOf("髪をとか", "くし", "ブラッシング", "comb", "brush hair") to COMB_HAIR,
            listOf("ドライヤー", "髪を乾", "hair dry", "dryer") to DRY_HAIR,
            listOf("鏡", "mirror") to LOOK_MIRROR,
            listOf("眼鏡", "メガネ", "コンタクト", "glass", "contact") to GLASSES,
            listOf("化粧", "メイク", "スキンケア", "化粧水", "makeup", "skincare") to MAKEUP,
            listOf("香水", "ミスト", "perfume", "spray") to PERFUME,
            listOf("爪", "nail") to TRIM_NAILS,

            // 食事・飲物
            listOf("コーヒー", "珈琲", "coffee", "ドリップ", "カフェ") to BREW_COFFEE,
            listOf("お茶", "紅茶", "緑茶", "白湯", "ハーブ", "tea", "warm drink") to DRINK_TEA,
            listOf("水を注", "注ぐ", "pour") to POUR_WATER,
            listOf("水筒", "ボトル", "bottle") to WATER_BOTTLE,
            listOf("水", "水分", "drink water", "hydrate") to DRINK_WATER,
            listOf("冷蔵庫", "食材", "fridge", "refrigerator") to FRIDGE,
            listOf("皿", "並べ", "plate", "dish set") to PREPARE_PLATE,
            listOf("食器", "皿洗", "洗う", "wash dish") to WASH_DISHES,
            listOf("パン", "トースト", "toast", "bread") to TOAST_BREAD,
            listOf("卵", "たまご", "egg") to CRACK_EGG,
            listOf("混ぜ", "炒め", "フライパン", "stir", "fry") to STIR_COOK,
            listOf("鍋", "お湯", "沸か", "料理", "cook", "boil", "pot") to COOK,
            listOf("スプーン", "スープ", "ヨーグルト", "カレー", "spoon", "soup") to EAT_SPOON,
            listOf("食べ", "食事", "ご飯", "ごはん", "箸", "朝ごはん", "朝食", "昼", "夕", "eat", "meal") to EAT,

            // 移動・外出
            listOf("靴紐", "靴", "スニーカー", "shoe") to WEAR_SHOES,
            listOf("玄関", "ドア", "外出", "外に出", "door", "leave") to DOOR_OUT,
            listOf("階段を下", "下り", "stairs down") to STAIRS_DOWN,
            listOf("階段", "stairs") to STAIRS,
            listOf("エレベーター", "elevator") to ELEVATOR,
            listOf("信号", "横断", "歩道", "crosswalk", "signal") to TRAFFIC_LIGHT,
            listOf("自転車", "バイク", "サイクリング", "bike", "bicycle") to BICYCLE,
            listOf("電車", "バス", "駅", "train", "commute") to TRAIN,
            listOf("傘", "雨具", "umbrella") to UMBRELLA,
            listOf("走", "ジョグ", "ラン", "run", "jog") to RUN,
            listOf("立ち止ま", "停止", "stand still") to STAND_STILL,
            listOf("歩", "散歩", "ウォーキング", "walk") to WALK,

            // スマホ・デジタル
            listOf("充電", "バッテリー", "charge", "charger") to CHARGE_PHONE,
            listOf("スマホを置", "デジタルデトックス", "スマホ見ない", "put phone", "phone away") to PHONE_PUT_AWAY,
            listOf("通知", "マナー", "静音", "mute", "silent") to MUTE_ALARM,
            listOf("パソコン", "PC", "タイピング", "キーボード", "仕事", "作業", "type", "laptop", "computer") to TYPING_PC,
            listOf("イヤホン", "音楽", "ヘッドホン", "ラジオ", "ポッドキャスト", "music", "audio", "headphone") to HEADPHONES,
            listOf("目を休", "画面", "ブルーライト", "休憩", "まばたき", "eye", "screen break") to SCREEN_BREAK,
            listOf("スマホ", "携帯", "phone") to PHONE_CHECK,

            // 勉強・仕事
            listOf("日記", "メモ", "書く", "記入", "write", "journal", "diary") to WRITE,
            listOf("ノート", "復習", "見直", "note", "review") to READ_NOTES,
            listOf("机", "デスク", "desk") to DESK_TIDY,
            listOf("タイマー", "ポモドーロ", "集中", "pomodoro", "focus") to POMODORO,
            listOf("予定", "カレンダー", "スケジュール", "タスク", "plan", "calendar", "task") to CALENDAR_PLAN,
            listOf("勉強", "読書", "本", "読む", "学習", "宿題", "英単語", "study", "read", "book") to STUDY,

            // 運動・呼吸
            listOf("スクワット", "squat") to SQUAT,
            listOf("腕立て", "プッシュアップ", "push", "pushup") to PUSH_UP,
            listOf("縄跳び", "ジャンプ", "なわとび", "jump", "rope") to JUMP_ROPE,
            listOf("プランク", "体幹", "腹筋", "plank", "core") to PLANK,
            listOf("ヨガ", "姿勢", "背筋", "yoga", "posture") to YOGA,
            listOf("肩", "首", "shoulder", "neck") to SHOULDER_ROLL,
            listOf("深呼吸", "呼吸", "瞑想", "息", "breathe", "meditat") to BREATHE,
            listOf("ストレッチ", "体操", "柔軟", "stretch") to STRETCH,

            // 家事・生活
            listOf("掃除機", "vacuum") to VACUUM,
            listOf("洗濯", "干す", "laundry") to LAUNDRY,
            listOf("たたむ", "畳む", "fold") to FOLD_CLOTHES,
            listOf("ゴミ", "ごみ", "捨て", "trash", "garbage") to TAKE_OUT_TRASH,
            listOf("植物", "花", "水やり", "植木", "plant") to WATER_PLANT,
            listOf("テーブル", "拭", "台所", "wipe") to WIPE_TABLE,
            listOf("片付", "整理", "整頓", "整える", "tidy") to VENTILATE,
            listOf("掃除", "ほうき", "掃く", "clean", "sweep") to CLEAN,

            // 交流・連絡
            listOf("電話", "通話", "call", "tel") to CALL,
            listOf("返信", "メッセージ", "メール", "連絡", "LINE", "chat", "message") to CHAT,
            listOf("笑顔", "感謝", "ありがとう", "smile", "gratitude") to SMILE,
            listOf("挨拶", "あいさつ", "おはよう", "手を振", "greet", "wave") to GREET,

            // 夜・就寝
            listOf("アロマ", "リラックス", "お香", "aroma", "relax") to AROMA,
            listOf("就寝", "寝る", "眠る", "布団に入", "lie down", "sleep") to LIE_DOWN,
            listOf("睡眠", "夜", "おやすみ", "sleep prep", "night") to SLEEP_PREP,

            // 持ち物
            listOf("鍵", "施錠", "戸締り", "key", "lock") to KEYS,
            listOf("財布", "定期", "IC", "wallet", "card") to WALLET,
            listOf("薬", "サプリ", "ビタミン", "目薬", "medicine", "vitamin", "pill") to MEDICINE,
            listOf("荷物", "バッグ", "カバン", "リュック", "準備", "pack", "bag") to PACK_BAG
        )

        fun fromNameOrDefault(raw: String): HabitMotionType =
            fromNameOrKeyword(raw, "")

        fun fromNameOrKeyword(raw: String, fallbackTitle: String = ""): HabitMotionType {
            val cleaned = raw.trim()
            if (cleaned.isNotEmpty()) {
                entries.firstOrNull { it.name.equals(cleaned, ignoreCase = true) }?.let { return it }
            }
            val combined = "$cleaned $fallbackTitle".lowercase()
            if (combined.isNotBlank()) {
                KEYWORD_RULES.firstOrNull { (keywords, _) ->
                    keywords.any { kw -> kw.lowercase() in combined }
                }?.let { return it.second }
            }
            return WALK
        }
    }
}

enum class HabitVerificationType(val displayLabel: String) {
    WALK_DISTANCE("歩数センサー"),
    TIMER("タイマー"),
    MOTION_RHYTHM("動き＋タイマー"),
    LONG_PRESS_HOLD("長押し判定");

    companion object {
        fun fromNameOrDefault(raw: String): HabitVerificationType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: LONG_PRESS_HOLD
    }
}

enum class HabitShortcutKind {
    EMOTION,
    ROUTINE
}

data class HabitStep(
    val id: String,
    val title: String,
    val motionType: HabitMotionType = HabitMotionType.WALK,
    val verificationType: HabitVerificationType = HabitVerificationType.LONG_PRESS_HOLD,
    val targetValue: Int = 60,
    val unit: String = "秒"
)

data class HabitRoutine(
    val id: String,
    val title: String,
    val steps: List<HabitStep> = emptyList()
)

data class HabitShortcut(
    val id: String,
    val label: String,
    val kind: HabitShortcutKind = HabitShortcutKind.EMOTION,
    val promptHint: String = "",
    val routineId: String = ""
)

data class HabitContextConfig(
    val includeWeather: Boolean = true,
    val includeTimetable: Boolean = true,
    val includeScheduleAndTasks: Boolean = true,
    val includeActivity: Boolean = true,
    val includeScreenTime: Boolean = true,
    /** 0 = 最小, 1 = 標準, 2 = 詳細 */
    val detailLevel: Int = 1
)

data class HabitConfig(
    val shortcuts: List<HabitShortcut> = DefaultShortcuts,
    val routines: List<HabitRoutine> = DefaultRoutines,
    val contextConfig: HabitContextConfig = HabitContextConfig()
) {
    companion object {
        val DefaultMorningRoutine = HabitRoutine(
            id = "routine_morning",
            title = "朝の習慣",
            steps = listOf(
                HabitStep(
                    id = "m1",
                    title = "水を1杯飲む",
                    motionType = HabitMotionType.DRINK_WATER,
                    verificationType = HabitVerificationType.LONG_PRESS_HOLD,
                    targetValue = 1,
                    unit = "杯"
                ),
                HabitStep(
                    id = "m2",
                    title = "100m歩く",
                    motionType = HabitMotionType.WALK,
                    verificationType = HabitVerificationType.WALK_DISTANCE,
                    targetValue = 100,
                    unit = "m"
                ),
                HabitStep(
                    id = "m3",
                    title = "2分歯磨き",
                    motionType = HabitMotionType.BRUSH_TEETH,
                    verificationType = HabitVerificationType.MOTION_RHYTHM,
                    targetValue = 120,
                    unit = "秒"
                ),
                HabitStep(
                    id = "m4",
                    title = "洗顔する",
                    motionType = HabitMotionType.WASH_FACE,
                    verificationType = HabitVerificationType.MOTION_RHYTHM,
                    targetValue = 30,
                    unit = "秒"
                ),
                HabitStep(
                    id = "m5",
                    title = "1分ストレッチ",
                    motionType = HabitMotionType.STRETCH,
                    verificationType = HabitVerificationType.MOTION_RHYTHM,
                    targetValue = 60,
                    unit = "秒"
                ),
                HabitStep(
                    id = "m6",
                    title = "30秒深呼吸",
                    motionType = HabitMotionType.BREATHE,
                    verificationType = HabitVerificationType.TIMER,
                    targetValue = 30,
                    unit = "秒"
                )
            )
        )

        val DefaultRoutines = listOf(DefaultMorningRoutine)

        val DefaultShortcuts = listOf(
            HabitShortcut(
                id = "emo_tired",
                label = "疲れた",
                kind = HabitShortcutKind.EMOTION,
                promptHint = "疲れた"
            ),
            HabitShortcut(
                id = "emo_active",
                label = "活発",
                kind = HabitShortcutKind.EMOTION,
                promptHint = "活発"
            ),
            HabitShortcut(
                id = "emo_sleepy",
                label = "寝不足",
                kind = HabitShortcutKind.EMOTION,
                promptHint = "寝不足"
            ),
            HabitShortcut(
                id = "rt_morning",
                label = "朝の習慣",
                kind = HabitShortcutKind.ROUTINE,
                routineId = DefaultMorningRoutine.id
            )
        )
    }
}

data class ActiveHabitSession(
    val routineTitle: String,
    val steps: List<HabitStep>,
    val currentStepIndex: Int = 0,
    val isFromAi: Boolean = false,
    val sourceEmotion: String = "",
    val isAllCompleted: Boolean = false,
    val isStreamingMore: Boolean = false
)

data class HabitAiStreamStatus(
    val phaseLabel: String = "",
    val loadedSources: List<String> = emptyList(),
    val streamedTitle: String = "",
    val streamedStepCount: Int = 0,
    val isGenerating: Boolean = false
)
