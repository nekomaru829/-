package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.model.HabitMotionType

/**
 * Lightweight pure-Compose Canvas animation dispatcher covering 90+ daily-life habits.
 * Zero PNG/GIF/Lottie assets — reuses shared vector primitives for minimal APK footprint.
 */
@Composable
fun HabitMotionIcon(
    motionType: HabitMotionType,
    tint: Color,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    /** When provided (e.g., from step sensor), animation advances with real physical motion. */
    motionPhaseOverride: Float? = null
) {
    val transition = rememberInfiniteTransition(label = "habit_motion_${motionType.name}")
    val durationMs = when (motionType) {
        HabitMotionType.RUN -> 620
        HabitMotionType.JUMP_ROPE -> 640
        HabitMotionType.BRUSH_TEETH, HabitMotionType.WASH_HANDS, HabitMotionType.WIPE_TABLE -> 700
        HabitMotionType.WALK, HabitMotionType.STAIRS, HabitMotionType.STAIRS_DOWN -> 960
        HabitMotionType.CLEAN, HabitMotionType.VACUUM, HabitMotionType.STIR_COOK -> 1060
        HabitMotionType.WASH_FACE, HabitMotionType.WIPE_TOWEL, HabitMotionType.TRIM_NAILS -> 1250
        HabitMotionType.SQUAT, HabitMotionType.PUSH_UP, HabitMotionType.SIT_UP -> 1420
        HabitMotionType.EAT, HabitMotionType.EAT_SPOON, HabitMotionType.STUDY, HabitMotionType.WRITE -> 1580
        HabitMotionType.DRINK_TEA, HabitMotionType.DRINK_WATER, HabitMotionType.BREW_COFFEE -> 2150
        HabitMotionType.SCREEN_BREAK -> 2400
        HabitMotionType.SLEEP_PREP, HabitMotionType.LIE_DOWN, HabitMotionType.AROMA -> 2600
        HabitMotionType.BREATHE, HabitMotionType.YOGA -> 3200
        else -> 1750
    }
    val smoothEasing = motionType == HabitMotionType.BREATHE ||
        motionType == HabitMotionType.STRETCH ||
        motionType == HabitMotionType.MORNING_STRETCH ||
        motionType == HabitMotionType.SQUAT ||
        motionType == HabitMotionType.PUSH_UP ||
        motionType == HabitMotionType.YOGA

    val autoPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = if (smoothEasing) FastOutSlowInEasing else LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "habit_phase"
    )
    val t = when {
        motionPhaseOverride != null -> ((motionPhaseOverride % 1f) + 1f) % 1f
        isPlaying -> autoPhase
        else -> 0.14f
    }

    Canvas(modifier = modifier) {
        when (motionType) {
            // 起床・朝
            HabitMotionType.WAKE_UP -> drawWakeUpAlarm(t, tint)
            HabitMotionType.SIT_UP -> drawSitUp(t, tint)
            HabitMotionType.MAKE_BED, HabitMotionType.LIE_DOWN -> drawMakeBed(t, tint)
            HabitMotionType.OPEN_CURTAIN -> drawOpenCurtain(t, tint)
            HabitMotionType.OPEN_WINDOW, HabitMotionType.VENTILATE -> drawOpenWindow(t, tint)
            HabitMotionType.MORNING_STRETCH, HabitMotionType.STRETCH, HabitMotionType.YOGA, HabitMotionType.SHOULDER_ROLL -> drawStretchPerson(t, tint)
            HabitMotionType.YAWN -> drawYawnFace(t, tint)
            HabitMotionType.CHECK_CLOCK, HabitMotionType.POMODORO -> drawCheckClock(t, tint)
            HabitMotionType.WEAR_SLIPPERS, HabitMotionType.WEAR_SHOES -> drawWearSlippers(t, tint)
            HabitMotionType.LIGHT_ON -> drawLightBulb(t, tint, turnOn = true)
            HabitMotionType.LIGHT_OFF -> drawLightBulb(t, tint, turnOn = false)
            HabitMotionType.CHANGE_CLOTHES -> drawClothesHanger(t, tint)

            // 洗面・ケア
            HabitMotionType.FAUCET_WATER -> drawFaucetWater(t, tint)
            HabitMotionType.WASH_HANDS -> drawWashHands(t, tint)
            HabitMotionType.WASH_FACE, HabitMotionType.RINSE_MOUTH -> drawWashFace(t, tint)
            HabitMotionType.WIPE_TOWEL -> drawTowelWipe(t, tint)
            HabitMotionType.BRUSH_TEETH -> drawBrushTeeth(t, tint)
            HabitMotionType.COMB_HAIR -> drawCombHair(t, tint)
            HabitMotionType.DRY_HAIR -> drawHairDryer(t, tint)
            HabitMotionType.LOOK_MIRROR, HabitMotionType.MAKEUP -> drawMirror(t, tint)
            HabitMotionType.GLASSES -> drawGlasses(t, tint)
            HabitMotionType.PERFUME -> drawSprayPerfume(t, tint)
            HabitMotionType.TRIM_NAILS -> drawNailTrim(t, tint)
            HabitMotionType.SHOWER, HabitMotionType.BATH_TUB -> drawShower(t, tint)

            // 食事・飲物
            HabitMotionType.POUR_WATER -> drawPourPitcher(t, tint)
            HabitMotionType.DRINK_WATER, HabitMotionType.WATER_BOTTLE -> drawGroundedCup(t, tint, isTea = false)
            HabitMotionType.DRINK_TEA -> drawGroundedCup(t, tint, isTea = true)
            HabitMotionType.BREW_COFFEE -> drawGroundedCup(t, tint, isTea = true, isCoffee = true)
            HabitMotionType.FRIDGE -> drawFridge(t, tint)
            HabitMotionType.PREPARE_PLATE -> drawPlateStack(t, tint)
            HabitMotionType.EAT -> drawGroundedBowl(t, tint, isSpoon = false)
            HabitMotionType.EAT_SPOON -> drawGroundedBowl(t, tint, isSpoon = true)
            HabitMotionType.TOAST_BREAD -> drawToastBread(t, tint)
            HabitMotionType.CRACK_EGG -> drawCrackEgg(t, tint)
            HabitMotionType.STIR_COOK -> drawCookingPot(t, tint, isStir = true)
            HabitMotionType.COOK -> drawCookingPot(t, tint, isStir = false)
            HabitMotionType.WASH_DISHES -> drawWashDishes(t, tint)

            // 移動・外出
            HabitMotionType.DOOR_OUT, HabitMotionType.ELEVATOR -> drawDoorOut(t, tint)
            HabitMotionType.WALK, HabitMotionType.TRAFFIC_LIGHT, HabitMotionType.STAND_STILL -> drawWalkingPerson(t, tint, isRunning = false)
            HabitMotionType.RUN -> drawWalkingPerson(t, tint, isRunning = true)
            HabitMotionType.STAIRS -> drawStairsClimb(t, tint, goingDown = false)
            HabitMotionType.STAIRS_DOWN -> drawStairsClimb(t, tint, goingDown = true)
            HabitMotionType.BICYCLE -> drawBicycle(t, tint)
            HabitMotionType.TRAIN -> drawTrain(t, tint)
            HabitMotionType.UMBRELLA -> drawUmbrella(t, tint)

            // スマホ・機器
            HabitMotionType.PHONE_CHECK -> drawPhoneAction(t, tint, "check")
            HabitMotionType.PHONE_PUT_AWAY -> drawPhoneAction(t, tint, "away")
            HabitMotionType.CHARGE_PHONE -> drawPhoneAction(t, tint, "charge")
            HabitMotionType.MUTE_ALARM -> drawPhoneAction(t, tint, "mute")
            HabitMotionType.TYPING_PC -> drawTypingLaptop(t, tint)
            HabitMotionType.HEADPHONES -> drawHeadphones(t, tint)
            HabitMotionType.SCREEN_BREAK -> drawEyeBreak(t, tint)

            // 勉強・仕事
            HabitMotionType.STUDY, HabitMotionType.READ_NOTES -> drawGroundedBook(t, tint)
            HabitMotionType.WRITE, HabitMotionType.CALENDAR_PLAN -> drawGroundedWrite(t, tint)
            HabitMotionType.DESK_TIDY -> drawWipeTable(t, tint)

            // 運動・呼吸
            HabitMotionType.SQUAT -> drawSquatPerson(t, tint)
            HabitMotionType.PUSH_UP, HabitMotionType.PLANK -> drawPushUpPerson(t, tint)
            HabitMotionType.JUMP_ROPE -> drawJumpRopePerson(t, tint)
            HabitMotionType.BREATHE, HabitMotionType.AROMA -> drawBreatheRings(t, tint)

            // 家事・生活
            HabitMotionType.CLEAN -> drawCleanBroom(t, tint)
            HabitMotionType.VACUUM -> drawVacuum(t, tint)
            HabitMotionType.LAUNDRY -> drawLaundry(t, tint)
            HabitMotionType.FOLD_CLOTHES -> drawFoldClothes(t, tint)
            HabitMotionType.TAKE_OUT_TRASH -> drawTakeOutTrash(t, tint)
            HabitMotionType.WATER_PLANT -> drawWaterPlant(t, tint)
            HabitMotionType.WIPE_TABLE -> drawWipeTable(t, tint)

            // 交流・夜・持ち物
            HabitMotionType.GREET, HabitMotionType.SMILE -> drawWaveHand(t, tint)
            HabitMotionType.CALL -> drawPhoneAction(t, tint, "check")
            HabitMotionType.CHAT -> drawChatBubble(t, tint)
            HabitMotionType.SLEEP_PREP -> drawSleepMoon(t, tint)
            HabitMotionType.KEYS -> drawKey(t, tint)
            HabitMotionType.WALLET, HabitMotionType.PACK_BAG -> drawBagPack(t, tint)
            HabitMotionType.MEDICINE -> drawMedicinePill(t, tint)
        }
    }
}
