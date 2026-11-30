package com.etrisad.zenith.ui.screens.profile

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.material.icons.outlined.Adjust
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AlarmOn
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BedtimeOff
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarViewMonth
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.DataArray
import kotlin.math.pow
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Cyclone
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.Dock
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hive
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.HourglassFull
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MilitaryTech
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Token
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
const val PROFILE_XP_BASE = 500
const val PROFILE_XP_CURVE = 1.35
enum class ProfileTier(val value: Int, val icon: ImageVector, val title: String) {
    I(1, Icons.Outlined.StarOutline, "火花"),
    V(5, Icons.Outlined.Hive, "巢穴"),
    X(10, Icons.Outlined.Token, "薄荷"),
    L(50, Icons.Outlined.Cyclone, "漩涡"),
    C(100, Icons.Outlined.FilterVintage, "绽放"),
    D(500, Icons.Outlined.MilitaryTech, "英勇"),
    M(1000, Icons.Outlined.EmojiEvents, "传奇");

    companion object {
        fun highestAtOrBelow(value: Long): ProfileTier? =
            entries.filter { value >= it.value }.maxByOrNull { it.value }
    }
}
fun toCustomRoman(value: Int): String {
    if (value <= 0) return "-"
    var rest = value
    val parts = mutableListOf<String>()
    for (tier in ProfileTier.entries.sortedByDescending { it.value }) {
        while (rest >= tier.value) {
            parts.add(tier.name)
            rest -= tier.value
        }
    }
    return parts.joinToString(" ")
}
fun tierIconsForLevel(level: Int): List<ImageVector> {
    if (level <= 0) return emptyList()
    var rest = level
    return buildList {
        for (tier in ProfileTier.entries.sortedByDescending { it.value }) {
            while (rest >= tier.value) {
                add(tier.icon)
                rest -= tier.value
            }
        }
    }
}
fun calcShieldXp(limitMillis: Long, usageMillis: Long): Int {
    if (limitMillis <= 0L) return 0
    if (usageMillis > limitMillis) return 0
    val savingsRatio = (limitMillis - usageMillis).toFloat() / limitMillis
    return 10 + (savingsRatio * 90).toInt().coerceIn(0, 90)
}
fun calcGoalXp(targetMillis: Long, usageMillis: Long): Int {
    if (targetMillis <= 0L) return 0
    val ratio = usageMillis.toFloat() / targetMillis
    return if (ratio >= 1f) {
        100 + ((ratio - 1f) * 100).toInt().coerceIn(0, 50)
    } else {
        (ratio * 100).toInt().coerceIn(0, 99)
    }
}
fun xpForLevel(level: Int): Long {
    if (level <= 1) return 0L
    return (PROFILE_XP_BASE * (level - 1).toDouble().pow(PROFILE_XP_CURVE)).toLong()
}

fun levelForXp(xp: Long): Int {
    if (xp < 0L) return 1
    var level = 1
    while (level < 10000 && xp >= xpForLevel(level + 1)) level++
    return level
}

fun levelProgressForXp(xp: Long): Float {
    val level = levelForXp(xp)
    val current = xpForLevel(level)
    val next = xpForLevel(level + 1)
    if (next <= current) return 1f
    return ((xp - current).toFloat() / (next - current)).coerceIn(0f, 1f)
}
fun formatXp(xp: Long): String {
    val res = when {
        xp >= 1_000_000_000L -> String.format(java.util.Locale.US, "%.1fB", xp / 1_000_000_000.0)
        xp >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", xp / 1_000_000.0)
        xp >= 1_000L -> String.format(java.util.Locale.US, "%.1fK", xp / 1_000.0)
        else -> xp.toString()
    }
    return res.replace(".0K", "K").replace(".0M", "M").replace(".0B", "B")
}
fun xpToNextLevel(xpTotal: Long): Long =
    (xpForLevel(levelForXp(xpTotal) + 1) - xpTotal).coerceAtLeast(0L)
data class LevelTitle(val id: String, val name: String, val requiredLevel: Int)
enum class BorderEffect { NONE, SPIN, SHINE, PULSE, WAVE }

data class AvatarBorder(
    val id: String,
    val name: String,
    val requiredLevel: Int,
    val colors: List<Color>,
    val effect: BorderEffect = BorderEffect.NONE
)

val LEVEL_TITLES = listOf(
    LevelTitle("initiate", "入门", 2),
    LevelTitle("keeper", "守望者", 5),
    LevelTitle("warden", "守卫者", 10),
    LevelTitle("sentinel", "哨卫", 15),
    LevelTitle("paragon", "典范", 20),
    LevelTitle("luminary", "启明", 25),
    LevelTitle("zenith", "Zenith", 30),
    LevelTitle("celestial", "苍穹", 35),
    LevelTitle("eternal", "永恒", 40),
    LevelTitle("mythic", "神话", 45),
    LevelTitle("transcendent", "超凡", 50),
    LevelTitle("infinite", "无极", 55)
)
val AVATAR_BORDERS = listOf(
    AvatarBorder("ember", "余烬", 3, listOf(Color(0xFFFF7043))),
    AvatarBorder("tide", "潮汐", 5, listOf(Color(0xFF29B6F6))),
    AvatarBorder("leaf", "新叶", 7, listOf(Color(0xFF66BB6A))),
    AvatarBorder("violet", "紫罗兰", 9, listOf(Color(0xFF7E57C2))),
    AvatarBorder("rose", "玫瑰", 11, listOf(Color(0xFFEC407A)), BorderEffect.SHINE),
    AvatarBorder("moss", "苔藓", 14, listOf(Color(0xFF9CCC65), Color(0xFF2E7D32))),
    AvatarBorder("gold", "鎏金", 17, listOf(Color(0xFFFFE082), Color(0xFFFF8F00))),
    AvatarBorder("frost", "霜华", 20, listOf(Color(0xFF80DEEA), Color(0xFF00838F))),
    AvatarBorder("magma", "岩浆", 23, listOf(Color(0xFFFF8A65), Color(0xFFBF360C))),
    AvatarBorder("lagoon", "潟湖", 26, listOf(Color(0xFF4DD0E1), Color(0xFF0D47A1)), BorderEffect.SPIN),
    AvatarBorder(
        "dusk", "黄昏", 29,
        listOf(Color(0xFFCE93D8), Color(0xFF7B1FA2), Color(0xFF311B92))
    ),
    AvatarBorder(
        "sunset", "日落", 32,
        listOf(Color(0xFFFFD54F), Color(0xFFFF7043), Color(0xFFAD1457))
    ),
    AvatarBorder(
        "ocean", "海洋", 35,
        listOf(Color(0xFF80DEEA), Color(0xFF1E88E5), Color(0xFF0D47A1))
    ),
    AvatarBorder(
        "forest", "森林", 38,
        listOf(Color(0xFFAED581), Color(0xFF43A047), Color(0xFF1B5E20))
    ),
    AvatarBorder(
        "candy", "糖果", 41,
        listOf(Color(0xFFF48FB1), Color(0xFFEC407A), Color(0xFF880E4F)),
        BorderEffect.SPIN
    ),
    AvatarBorder(
        "treasure", "宝藏", 44,
        listOf(
            Color(0xFFFFF176), Color(0xFFFFC107),
            Color(0xFFFF8F00), Color(0xFFE65100)
        )
    ),
    AvatarBorder(
        "aurora", "极光", 47,
        listOf(
            Color(0xFFA7FFEB), Color(0xFF4DD0E1),
            Color(0xFF7B1FA2), Color(0xFF311B92)
        )
    ),
    AvatarBorder(
        "inferno", "炼狱", 50,
        listOf(
            Color(0xFFFFD180), Color(0xFFFF7043),
            Color(0xFFD84315), Color(0xFF3E2723)
        )
    ),
    AvatarBorder(
        "glacier", "冰川", 53,
        listOf(
            Color(0xFFE1F5FE), Color(0xFF80DEEA),
            Color(0xFF00838F), Color(0xFF004D40)
        )
    ),
    AvatarBorder(
        "spring", "春晓", 56,
        listOf(
            Color(0xFFF0F4C3), Color(0xFFAED581),
            Color(0xFF689F38), Color(0xFF33691E)
        ),
        BorderEffect.SPIN
    ),
    AvatarBorder(
        "crimson_flame", "炽焰", 59,
        listOf(
            Color(0xFFE91E63), Color(0xFFFF4081), Color(0xFFFF1744),
            Color(0xFFFF5722), Color(0xFFFFAB00)
        ),
        BorderEffect.SPIN
    ),
    AvatarBorder(
        "solar_flare", "耀斑", 62,
        listOf(
            Color(0xFFFF4081), Color(0xFFFF1744), Color(0xFFFF6D00),
            Color(0xFFFFAB00), Color(0xFFFFD600)
        ),
        BorderEffect.SHINE
    ),
    AvatarBorder(
        "emerald_forest", "翡翠林", 65,
        listOf(
            Color(0xFFFFD600), Color(0xFF76FF03), Color(0xFF00C853),
            Color(0xFF69F0AE), Color(0xFF00B8D4)
        ),
        BorderEffect.SPIN
    ),
    AvatarBorder(
        "ocean_wave", "浪涛", 68,
        listOf(
            Color(0xFF69F0AE), Color(0xFF00B8D4), Color(0xFF2979FF),
            Color(0xFF3F51B5), Color(0xFF6200EA)
        ),
        BorderEffect.SHINE
    ),
    AvatarBorder(
        "royal_amethyst", "紫晶", 71,
        listOf(
            Color(0xFF2979FF), Color(0xFF651FFF), Color(0xFF6200EA),
            Color(0xFFD500F9), Color(0xFFFF007F)
        ),
        BorderEffect.SPIN
    )
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
data class ProfileShapeDef(
    val id: String,
    val name: String,
    val requiredLevel: Int,
    val shapeResolver: @Composable () -> Shape
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val PROFILE_SHAPES = listOf(
    ProfileShapeDef("circle", "圆形", 1) { CircleShape },
    ProfileShapeDef("square", "方形", 4) { MaterialShapes.Square.toShape() },
    ProfileShapeDef("pill", "胶囊", 8) { MaterialShapes.Pill.toShape() },
    ProfileShapeDef("pentagon", "五边形", 12) { MaterialShapes.Pentagon.toShape() },
    ProfileShapeDef("gem", "宝石", 16) { MaterialShapes.Gem.toShape() },
    ProfileShapeDef("cookie7", "饼干 7", 20) { MaterialShapes.Cookie7Sided.toShape() },
    ProfileShapeDef("sunny", "晴日", 24) { MaterialShapes.Sunny.toShape() },
    ProfileShapeDef("slanted", "斜切", 28) { MaterialShapes.Slanted.toShape() },
    ProfileShapeDef("arch", "拱形", 32) { MaterialShapes.Arch.toShape() },
    ProfileShapeDef("burst", "爆裂", 36) { MaterialShapes.Burst.toShape() },
    ProfileShapeDef("puffy", "蓬松", 40) { MaterialShapes.Puffy.toShape() },
    ProfileShapeDef("bun", "圆髻", 44) { MaterialShapes.Bun.toShape() },
    ProfileShapeDef("pixel", "像素圆", 48) { MaterialShapes.PixelCircle.toShape() },
    ProfileShapeDef("flower", "花形", 52) { MaterialShapes.Flower.toShape() },
    ProfileShapeDef("cookie12", "饼干 12", 58) { MaterialShapes.Cookie12Sided.toShape() },
    ProfileShapeDef("clover", "四叶草", 64) { MaterialShapes.Clover4Leaf.toShape() },
    ProfileShapeDef("verysunny", "烈日", 70) { MaterialShapes.VerySunny.toShape() }
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileShapeDef.resolveShape(): Shape = shapeResolver()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val HERO_SHAPES = listOf(
    ProfileShapeDef("sunny", "晴日", 1) { MaterialShapes.Sunny.toShape() },
    ProfileShapeDef("cookie4", "饼干 4", 2) { MaterialShapes.Cookie4Sided.toShape() },
    ProfileShapeDef("softburst", "柔光爆裂", 3) { MaterialShapes.SoftBurst.toShape() },
    ProfileShapeDef("burst", "爆裂", 4) { MaterialShapes.Burst.toShape() },
    ProfileShapeDef("flower", "花形", 5) { MaterialShapes.Flower.toShape() },
    ProfileShapeDef("clover8", "八叶草", 6) { MaterialShapes.Clover8Leaf.toShape() },
    ProfileShapeDef("softboom", "柔光星爆", 7) { MaterialShapes.SoftBoom.toShape() },
    ProfileShapeDef("boom", "星爆", 8) { MaterialShapes.Boom.toShape() },
    ProfileShapeDef("cookie6", "饼干 6", 9) { MaterialShapes.Cookie6Sided.toShape() },
    ProfileShapeDef("cookie7", "饼干 7", 10) { MaterialShapes.Cookie7Sided.toShape() },
    ProfileShapeDef("cookie9", "饼干 9", 12) { MaterialShapes.Cookie9Sided.toShape() },
    ProfileShapeDef("cookie12", "饼干 12", 14) { MaterialShapes.Cookie12Sided.toShape() },
    ProfileShapeDef("verysunny", "烈日", 16) { MaterialShapes.VerySunny.toShape() }
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun nextLevelReward(level: Int): Pair<Int, String>? {
    val upcoming = (LEVEL_TITLES.map { it.requiredLevel to it.name } +
        AVATAR_BORDERS.map { it.requiredLevel to "${it.name}边框" } +
        PROFILE_SHAPES.map { it.requiredLevel to "${it.name}造型" } +
        HERO_SHAPES.map { it.requiredLevel to "${it.name}背景" })
        .filter { it.first > level }
    return upcoming.minByOrNull { it.first }
}

fun borderBrushFor(border: AvatarBorder): Brush =
    if (border.colors.size == 1) SolidColor(border.colors.first())
    else Brush.sweepGradient(border.colors + border.colors.first())

enum class AchievementCategory { EXPLORER, ACCUMULATION }

data class TierThreshold(val tier: ProfileTier, val required: Long, val requireLabel: String)

data class AchievementDef(
    val id: String,
    val title: String,
    val desc: String,
    val icon: ImageVector,
    val category: AchievementCategory,
    val thresholds: List<TierThreshold>,
    val tierNames: List<String> = emptyList(),
    val unlimited: Boolean = false,
    val curveGrowth: Double = 2.0
)

data class AchievementState(
    val def: AchievementDef,
    val current: Long,
    val earnedTier: ProfileTier?,
    val earnedLevel: Int,
    val next: TierThreshold?,
    val progressFraction: Float,
    val unlockedDates: Map<Int, String> = emptyMap()
)

data class ProfileAchievementStats(
    val hasPomodoro: Boolean = false,
    val hasLockdown: Boolean = false,
    val hasBedtime: Boolean = false,
    val hasAlarm: Boolean = false,
    val hasPausePoint: Boolean = false,
    val hasEyeCare: Boolean = false,
    val hasGracePeriod: Boolean = false,
    val hasShield: Boolean = false,
    val hasGoal: Boolean = false,
    val hasSchedule: Boolean = false,
    val hasQr: Boolean = false,
    val hasNfc: Boolean = false,
    val hasPreset: Boolean = false,
    val hasCustomTheme: Boolean = false,
    val hasBackup: Boolean = false,
    val hasMindful: Boolean = false,
    val hasGlimpse: Boolean = false,
    val globalBestStreak: Int = 0,
    val totalSavedMillis: Long = 0L,
    val maxAppBestStreak: Int = 0,
    val pomodoroSessions: Int = 0,
    val pomodoroFocusMillis: Long = 0L,
    val lifetimeMillis: Long = 0L,
    val bedtimeBestStreak: Int = 0,
    val shieldCount: Int = 0,
    val hasOverlayHud: Boolean = false,
    val hasDelayShield: Boolean = false,
    val hasStrictShield: Boolean = false,
    val hasCallerShield: Boolean = false,
    val hasAutoQuitShield: Boolean = false,
    val hasTarget: Boolean = false,
    val hasWebsiteTracking: Boolean = false,
    val isDeveloper: Boolean = false,
    val isCustomPerf: Boolean = false,
    val hasRepair: Boolean = false,
    val hasExcluded: Boolean = false,
    val hasWindDown: Boolean = false,
    val hasSharedProfile: Boolean = false,
    val globalCurrentStreak: Int = 0,
    val emergencyTotal: Int = 0,
    val scheduleCount: Int = 0,
    val alarmCount: Int = 0,
    val goalCount: Int = 0,
    val qrCount: Int = 0,
    val nfcCount: Int = 0,
    val taskTypeCount: Int = 0,
    val userXpTotal: Long = 0L,
    val hasCustomOverlay: Boolean = false,
    val hasFloatingBar: Boolean = false,
    val hasUsagePill: Boolean = false,
    val hasIncentiveLock: Boolean = false,
    val hasEarlyKick: Boolean = false,
    val hasBatteryReset: Boolean = false,
    val hasCustomDayStart: Boolean = false,
    val hasUnusedHours: Boolean = false,
    val hasRecovery: Boolean = false,
    val hasCleaned: Boolean = false,
    val hasBedtimeWhitelist: Boolean = false,
    val hasBedtimeDnd: Boolean = false,
    val hasShorts: Boolean = false,
    val widgetCount: Int = 0,
    val webDomainCount: Int = 0,
    val webTotalMillis: Long = 0L,
    val interceptedCount: Int = 0,
    val trackedDayCount: Int = 0,
    val underBudgetDays: Int = 0,
    val lifetimeAppCount: Int = 0,
    val customVariantCount: Int = 0,
    val infoSheetCount: Int = 0,
    val sevenDayStreak: Int = 0,
    val weekendDays: Int = 0,
    val overdrawDays: Int = 0,
    val distinctDatesCount: Int = 0,
    val nightNights: Int = 0,
    val earlyMornings: Int = 0,
    val profileFields: Int = 0,
    val hasCustomThemeAlt: Boolean = false,
    val fontChanged: Boolean = false,
    val contrastOff: Boolean = false,
    val hasCalendarEvent: Boolean = false,
    val hasOverlayTint: Boolean = false,
    val onboardingChaptersCompleted: Int = 0,
    val onboardingMastered: Boolean = false
)

private fun hoursLabel(millis: Long): String {
    val h = millis / 3_600_000L
    return if (h < 1) "${millis / 60_000L}m" else "${h}h"
}
fun formatCompactDuration(millis: Long): String {
    if (millis <= 0L) return "0m"
    val hours = millis / 3_600_000.0
    if (hours < 1) return "${millis / 60_000L}m"
    val text = "%.2f".format(hours).trimEnd('0').trimEnd('.')
    return "${text}h"
}

private val MILLIS_ACHIEVEMENTS = setOf("focus_hours", "time_saver", "loyal_tracker")

fun formatProgressNumber(defId: String, value: Long): String =
    if (defId in MILLIS_ACHIEVEMENTS) formatCompactDuration(value) else value.toString()
fun tierDisplayName(def: AchievementDef, level: Int): String {
    if (level <= 0) return def.title
    def.tierNames.getOrNull(level - 1)?.let { return it }
    if (!isUnlimited(def)) return def.title
    return generatedTierName(def.id, level)
}
private val CAPPED_ACCUMULATION_IDS = setOf("profile_polisher", "taskmaster", "widget_wielder")

fun isUnlimited(def: AchievementDef): Boolean =
    def.unlimited || (def.category == AchievementCategory.ACCUMULATION && def.id !in CAPPED_ACCUMULATION_IDS)
fun highestDenomForLevel(level: Int): ProfileTier =
    ProfileTier.entries.sortedByDescending { it.value }.firstOrNull { level >= it.value }
        ?: ProfileTier.I
fun niceNumber(v: Double): Long {
    if (!v.isFinite() || v <= 0) return Long.MAX_VALUE
    val cap = Long.MAX_VALUE / 4.0
    if (v >= cap) return Long.MAX_VALUE
    val magnitude = 10.0.pow(kotlin.math.floor(kotlin.math.log10(v)))
    val f = v / magnitude
    val snapped = when {
        f < 1.2 -> 1.0
        f < 1.75 -> 1.5
        f < 2.75 -> 2.0
        f < 3.75 -> 3.0
        f < 6.0 -> 5.0
        f < 8.5 -> 8.0
        else -> 10.0
    }
    return (snapped * magnitude).toLong().coerceAtLeast(1L)
}
fun requiredFor(def: AchievementDef, level: Int): Long {
    if (level < 1) return 1L
    val i = level - 1
    if (i < def.thresholds.size) return def.thresholds[i].required
    if (!isUnlimited(def)) return Long.MAX_VALUE
    val growth = if (def.curveGrowth > 1.0) def.curveGrowth else 2.0
    var v = def.thresholds.lastOrNull()?.required?.toDouble() ?: 1.0
    var k = def.thresholds.size
    val cap = Long.MAX_VALUE / 4.0
    while (k < level) {
        v *= growth
        if (v >= cap) return Long.MAX_VALUE
        k++
    }
    return niceNumber(v)
}
fun thresholdAtOrNull(def: AchievementDef, level: Int): TierThreshold? {
    if (level < 1) return null
    def.thresholds.getOrNull(level - 1)?.let { return it }
    if (!isUnlimited(def)) return null
    val required = requiredFor(def, level)
    if (required == Long.MAX_VALUE) return null
    return TierThreshold(
        tier = highestDenomForLevel(level),
        required = required,
        requireLabel = generatedRequireLabel(def, required)
    )
}
fun tierCountFor(def: AchievementDef, current: Long): Int {
    var level = 0
    while (level < 100000) {
        val req = requiredFor(def, level + 1)
        if (req == Long.MAX_VALUE || current < req) break
        level++
    }
    return level
}
fun nextThresholdFor(def: AchievementDef, current: Long): TierThreshold? =
    thresholdAtOrNull(def, tierCountFor(def, current) + 1)

private fun generatedRequireLabel(def: AchievementDef, required: Long): String {
    val lastLabel = def.thresholds.lastOrNull()?.requireLabel ?: ""
    val suffix = lastLabel.replace(Regex("^\\d[\\d.,]*\\s*"), "")
    return if (def.id in MILLIS_ACHIEVEMENTS) {
        val unit = suffix.replace(Regex("^[a-zA-Z]+"), "").trim()
        val base = formatCompactDuration(required)
        if (unit.isEmpty()) base else "$base $unit"
    } else {
        "$required ${suffix.trim()}".trim()
    }
}
fun historyKeyFor(def: AchievementDef, level: Int): Int {
    if (level < 1) return level
    return def.thresholds.getOrNull(level - 1)?.tier?.value ?: -level
}
fun levelForHistoryKey(def: AchievementDef, key: Int): Int {
    if (key < 0) return -key
    val idx = def.thresholds.indexOfFirst { it.tier.value == key }
    return if (idx >= 0) idx + 1 else -1
}

private val TIER_ADJECTIVES = listOf(
    "琥珀", "极地", "星辰", "蹦跳", "轻快", "深红",
    "天穹", "欢畅", "灰烬", "机巧", "宇宙", "绯红",
    "翩翩", "慵懒", "电光", "余烬", "蕨叶", "气泡",
    "迷雾", "英勇", "鎏金", "姜黄", "冰川", "欢欣",
    "花岗", "榛果", "蜜糖", "靛蓝", "精铁", "象牙",
    "快活", "杜松", "活力", "月华", "枫木", "云石",
    "温柔", "午夜", "薄雾", "糖蜜", "苔绿", "霓虹",
    "轻灵", "黑曜", "乳白", "红椒", "卵石", "胡椒",
    "水晶", "涟漪", "咆哮", "红宝", "藏红", "俏皮",
    "猩红", "日耀", "恒星", "雷霆", "黄玉", "丝绒",
    "游荡", "低语", "柳枝", "和风"
)

private val TIER_NOUNS = listOf(
    "橡果", "獾", "信标", "野牛", "断崖", "盆栽",
    "巨石", "微风", "溪流", "土穴", "木屋", "仙人掌",
    "独木舟", "峡谷", "木马", "城堡", "雪松", "彗星",
    "罗盘", "美洲狮", "郊狼", "仙鹤", "沙丘", "雄鹰",
    "榆树", "猎隼", "狐狸", "星河", "壁虎", "树林",
    "港湾", "苍鹰", "刺猬", "白鹭", "幽谷", "岩羊",
    "海岛", "胡狼", "美洲豹", "碧玉", "红隼", "潟湖",
    "云雀", "灯塔", "猞猁", "猛犸", "海牛", "草甸",
    "台地", "流星", "鼹鼠", "帝王蝶", "驼鹿", "独角鲸",
    "金块", "水獭", "猫头鹰", "河湾", "熊猫", "松林",
    "尖峰", "沙鸻", "鹌鹑", "浣熊"
)

private val generatedNameOrder = java.util.concurrent.ConcurrentHashMap<String, List<Int>>()
fun generatedTierName(defId: String, level: Int): String {
    val total = TIER_ADJECTIVES.size * TIER_NOUNS.size
    val order = generatedNameOrder.getOrPut(defId) {
        (0 until total).shuffled(kotlin.random.Random(defId.hashCode().toLong()))
    }
    val idx = order[(level - 1) % total]
    return "${TIER_ADJECTIVES[idx / TIER_NOUNS.size]} ${TIER_NOUNS[idx % TIER_NOUNS.size]}"
}
fun countTierSymbols(achievements: List<AchievementState>): Map<ProfileTier, Int> {
    val counts = ProfileTier.entries.associateWith { 0 }.toMutableMap()
    achievements.forEach { state ->
        var rest = state.earnedLevel
        for (tier in ProfileTier.entries.sortedByDescending { it.value }) {
            while (rest >= tier.value) {
                counts[tier] = (counts[tier] ?: 0) + 1
                rest -= tier.value
            }
        }
    }
    return counts
}

fun buildAchievementDefs(): List<AchievementDef> = listOf(
    AchievementDef(
        id = "onboarding_path", title = "引路者",
        desc = "完成 Zenith 引导之旅",
        icon = Icons.Outlined.Explore, category = AchievementCategory.EXPLORER,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 章"),
            TierThreshold(ProfileTier.V, 2, "2 章"),
            TierThreshold(ProfileTier.X, 3, "3 章"),
            TierThreshold(ProfileTier.L, 4, "4 章"),
            TierThreshold(ProfileTier.C, 5, "5 章"),
            TierThreshold(ProfileTier.D, 6, "6 章"),
            TierThreshold(ProfileTier.M, 7, "通关")
        ),
        tierNames = listOf(
            "初见微光", "持盾者", "静水",
            "守时者", "神谕", "典藏者", "Zenith 大师"
        )
    ),
    AchievementDef(
        id = "pomo_first", title = "专注起步",
        desc = "完成一次番茄钟专注",
        icon = Icons.Outlined.Timer, category = AchievementCategory.EXPLORER,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 次"),
            TierThreshold(ProfileTier.V, 10, "10 次"),
            TierThreshold(ProfileTier.X, 50, "50 次"),
            TierThreshold(ProfileTier.L, 100, "100 次"),
            TierThreshold(ProfileTier.C, 250, "250 次"),
            TierThreshold(ProfileTier.D, 500, "500 次"),
            TierThreshold(ProfileTier.M, 1000, "1000 次")
        ),
        tierNames = listOf(
            "初燃", "专注起步", "节奏捕手", "习惯养成",
            "专注机器", "百次俱乐部", "专注贤者"
        )
    ),
    AchievementDef(
        id = "focus_hours", title = "深度专注",
        desc = "累计番茄钟专注时长",
        icon = Icons.Outlined.HourglassEmpty, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 3_600_000L, "1h"),
            TierThreshold(ProfileTier.V, 36_000_000L, "10h"),
            TierThreshold(ProfileTier.X, 90_000_000L, "25h"),
            TierThreshold(ProfileTier.L, 180_000_000L, "50h"),
            TierThreshold(ProfileTier.C, 360_000_000L, "100h"),
            TierThreshold(ProfileTier.D, 900_000_000L, "250h"),
            TierThreshold(ProfileTier.M, 1_800_000_000L, "500h")
        ),
        tierNames = listOf(
            "首个小时", "深度专注", "心流捕手", "心流守望",
            "马拉松之心", "百夫长", "彻悟"
        )
    ),
    AchievementDef(
        id = "streak_keeper", title = "连续天数守望",
        desc = "拉长你的最佳连续天数",
        icon = Icons.Outlined.LocalFireDepartment, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 5, "5 天"),
            TierThreshold(ProfileTier.V, 15, "15 天"),
            TierThreshold(ProfileTier.X, 30, "30 天"),
            TierThreshold(ProfileTier.L, 50, "50 天"),
            TierThreshold(ProfileTier.C, 100, "100 天"),
            TierThreshold(ProfileTier.D, 200, "200 天"),
            TierThreshold(ProfileTier.M, 365, "365 天")
        ),
        tierNames = listOf(
            "一杯起步", "一袋收获", "连续守望", "连续守卫",
            "连续护卫", "连续传奇", "连续永恒"
        )
    ),
    AchievementDef(
        id = "time_saver", title = "省时达人",
        desc = "在屏蔽时限内省下时间",
        icon = Icons.Outlined.Shield, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 3_600_000L, "1h 已省下"),
            TierThreshold(ProfileTier.V, 18_000_000L, "5h 已省下"),
            TierThreshold(ProfileTier.X, 72_000_000L, "20h 已省下"),
            TierThreshold(ProfileTier.L, 180_000_000L, "50h 已省下"),
            TierThreshold(ProfileTier.C, 360_000_000L, "100h 已省下"),
            TierThreshold(ProfileTier.D, 900_000_000L, "250h 已省下"),
            TierThreshold(ProfileTier.M, 1_800_000_000L, "500h 已省下")
        ),
        tierNames = listOf(
            "分文必省", "省时达人", "囤时者", "时间金库",
            "时间银行家", "时间大亨", "时间领主"
        )
    ),
    AchievementDef(
        id = "app_streaker", title = "单应用连续",
        desc = "任一应用的最长连续天数",
        icon = Icons.Outlined.TrackChanges, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 5, "5 天"),
            TierThreshold(ProfileTier.V, 15, "15 天"),
            TierThreshold(ProfileTier.X, 30, "30 天"),
            TierThreshold(ProfileTier.L, 50, "50 天"),
            TierThreshold(ProfileTier.C, 100, "100 天"),
            TierThreshold(ProfileTier.D, 200, "200 天"),
            TierThreshold(ProfileTier.M, 365, "365 天")
        ),
        tierNames = listOf(
            "应用萌芽", "单应用连续", "应用常客", "应用信徒",
            "应用冠军", "应用传奇", "应用不朽"
        )
    ),
    AchievementDef(
        id = "lockdown_explorer", title = "锁定模式探索",
        desc = "试用锁定模式", icon = Icons.Outlined.Lock,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "bedtime_explorer", title = "睡眠模式探索",
        desc = "试用睡眠模式", icon = Icons.Outlined.Bedtime,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "alarm_explorer", title = "闹钟探索",
        desc = "设置闹钟", icon = Icons.Outlined.Alarm,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "1 个闹钟"))
    ),
    AchievementDef(
        id = "pausepoint_explorer", title = "停顿点探索",
        desc = "试用停顿点", icon = Icons.Outlined.PauseCircle,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "goal_setter", title = "目标设定",
        desc = "创建目标应用", icon = Icons.Outlined.TrackChanges,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "1 个目标"))
    ),
    AchievementDef(
        id = "shield_setter", title = "屏蔽先锋",
        desc = "用屏蔽保护应用", icon = Icons.Outlined.Shield,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "1 个屏蔽"))
    ),
    AchievementDef(
        id = "eyecare_explorer", title = "护眼探索",
        desc = "试用护眼提醒", icon = Icons.Outlined.LightMode,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "grace_explorer", title = "宽限期探索",
        desc = "试用宽限期", icon = Icons.Outlined.HourglassEmpty,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "hud_pilot", title = "会话悬浮窗",
        desc = "启用会话用量悬浮窗", icon = Icons.Outlined.PictureInPicture,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "patient_player", title = "耐心玩家",
        desc = "延迟开启而非直接屏蔽", icon = Icons.Outlined.HourglassFull,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "1 个延迟应用"))
    ),
    AchievementDef(
        id = "strict_enforcer", title = "严格执行者",
        desc = "在屏蔽上开启严格模式", icon = Icons.Outlined.Gavel,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "caller_tuned", title = "目标之声",
        desc = "启用目标语音播报", icon = Icons.Outlined.Call,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "auto_quitter", title = "自动退出",
        desc = "让 Zenith 自动退出应用", icon = Icons.Outlined.ExitToApp,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "target_setter", title = "时长目标",
        desc = "设定每日屏幕时间目标", icon = Icons.Outlined.Adjust,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "目标已设"))
    ),
    AchievementDef(
        id = "web_watcher", title = "网页监测",
        desc = "启用网站自动追踪", icon = Icons.Outlined.Public,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "dev_mode", title = "开发者模式",
        desc = "解锁开发者选项", icon = Icons.Outlined.Code,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "perf_tuner", title = "性能调校",
        desc = "自定义性能方案", icon = Icons.Outlined.Tune,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "自定义方案"))
    ),
    AchievementDef(
        id = "data_doctor", title = "数据医生",
        desc = "刷新时启用智能修复", icon = Icons.Outlined.Healing,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "ghost_mode", title = "幽灵模式",
        desc = "把应用加入私密与隐藏应用", icon = Icons.Outlined.VisibilityOff,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "1 个隐藏应用"))
    ),
    AchievementDef(
        id = "wind_downer", title = "睡前放松",
        desc = "启用睡前放松", icon = Icons.Outlined.NightsStay,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "town_crier", title = "分享达人",
        desc = "分享你的个人卡片", icon = Icons.Outlined.Campaign,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "分享一次"))
    ),
    AchievementDef(
        id = "hot_streak", title = "火热连续",
        desc = "让当前连续天数持续燃烧",
        icon = Icons.Outlined.Whatshot, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 3, "3 天"),
            TierThreshold(ProfileTier.V, 7, "7 天"),
            TierThreshold(ProfileTier.X, 14, "14 天"),
            TierThreshold(ProfileTier.L, 30, "30 天"),
            TierThreshold(ProfileTier.C, 60, "60 天"),
            TierThreshold(ProfileTier.D, 100, "100 天"),
            TierThreshold(ProfileTier.M, 200, "200 天")
        ),
        tierNames = listOf(
            "热身", "火热连续", "燃起来了", "烈焰",
            "炼狱", "势不可挡", "永恒之火"
        )
    ),
    AchievementDef(
        id = "escape_artist", title = "逃脱大师",
        desc = "应急使用的总次数",
        icon = Icons.Outlined.DirectionsRun, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 次"),
            TierThreshold(ProfileTier.V, 3, "3 次"),
            TierThreshold(ProfileTier.X, 5, "5 次"),
            TierThreshold(ProfileTier.L, 10, "10 次"),
            TierThreshold(ProfileTier.C, 20, "20 次"),
            TierThreshold(ProfileTier.D, 35, "35 次"),
            TierThreshold(ProfileTier.M, 50, "50 次")
        ),
        tierNames = listOf(
            "首次逃脱", "逃脱大师", "鬼祟", "遁形术",
            "幽灵协议", "幻影", "无法拘束"
        )
    ),
    AchievementDef(
        id = "scheduler_pro", title = "计划编排",
        desc = "启用中的专注计划",
        icon = Icons.Outlined.CalendarMonth, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 个计划"),
            TierThreshold(ProfileTier.V, 2, "2 个计划"),
            TierThreshold(ProfileTier.X, 3, "3 个计划"),
            TierThreshold(ProfileTier.L, 5, "5 个计划"),
            TierThreshold(ProfileTier.M, 8, "8 个计划")
        ),
        tierNames = listOf(
            "首个计划", "计划编排", "规划师", "时间表守望", "计划宗师"
        )
    ),
    AchievementDef(
        id = "alarm_collector", title = "闹钟收藏家",
        desc = "为你响起的闹钟",
        icon = Icons.Outlined.AlarmOn, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 个闹钟"),
            TierThreshold(ProfileTier.V, 2, "2 个闹钟"),
            TierThreshold(ProfileTier.X, 3, "3 个闹钟"),
            TierThreshold(ProfileTier.L, 5, "5 个闹钟"),
            TierThreshold(ProfileTier.M, 8, "8 个闹钟")
        ),
        tierNames = listOf(
            "第一声铃", "闹钟收藏家", "双班倒", "晨间小队", "铃声大师"
        )
    ),
    AchievementDef(
        id = "goal_getter", title = "目标起步",
        desc = "你正在培养的目标",
        icon = Icons.Outlined.Flag, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 个目标"),
            TierThreshold(ProfileTier.V, 2, "2 个目标"),
            TierThreshold(ProfileTier.X, 3, "3 个目标"),
            TierThreshold(ProfileTier.L, 5, "5 个目标"),
            TierThreshold(ProfileTier.M, 8, "8 个目标")
        ),
        tierNames = listOf(
            "首个目标", "目标起步", "目标猎手", "目标碾碎者", "目标机器"
        )
    ),
    AchievementDef(
        id = "xp_hoarder", title = "经验值囤积",
        desc = "累计经验值",
        icon = Icons.Outlined.Savings, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 500, "500 经验值"),
            TierThreshold(ProfileTier.V, 1000, "1000 经验值"),
            TierThreshold(ProfileTier.X, 2500, "2500 经验值"),
            TierThreshold(ProfileTier.L, 5000, "5000 经验值"),
            TierThreshold(ProfileTier.C, 10000, "10000 经验值"),
            TierThreshold(ProfileTier.D, 25000, "25000 经验值"),
            TierThreshold(ProfileTier.M, 50000, "50000 经验值")
        ),
        tierNames = listOf(
            "首笔积累", "经验值囤积", "经验值堆叠", "经验值金库",
            "经验值大亨", "经验值传奇", "经验值之神"
        )
    ),
    AchievementDef(
        id = "taskmaster", title = "任务大师",
        desc = "已掌握的停顿点任务类型",
        icon = Icons.Outlined.Assignment, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 种"),
            TierThreshold(ProfileTier.V, 2, "2 种"),
            TierThreshold(ProfileTier.X, 4, "4 种"),
            TierThreshold(ProfileTier.M, 6, "6 种")
        ),
        tierNames = listOf(
            "首个任务", "任务大师", "教官", "总指挥"
        )
    ),
    AchievementDef(
        id = "palette_painter", title = "调色画师",
        desc = "为悬浮窗自定义色调", icon = Icons.Outlined.Colorize,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "自定义色调"))
    ),
    AchievementDef(
        id = "floater", title = "悬浮底栏",
        desc = "让底栏悬浮", icon = Icons.Outlined.Dock,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "pill_keeper", title = "胶囊常驻",
        desc = "固定总用量胶囊", icon = Icons.Outlined.Medication,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "locked_in", title = "锁定就位",
        desc = "启用激励解锁", icon = Icons.Outlined.Lock,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "head_start", title = "提前起步",
        desc = "启用提前提醒", icon = Icons.Outlined.Bolt,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "full_charge", title = "满电重置",
        desc = "满电时重置统计", icon = Icons.Outlined.BatteryChargingFull,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "day_maker", title = "划定一天",
        desc = "设定你一天的开始", icon = Icons.Outlined.WbSunny,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "自定义起点"))
    ),
    AchievementDef(
        id = "night_off", title = "夜间停摆",
        desc = "在闲置时段暂停统计", icon = Icons.Outlined.BedtimeOff,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "second_chance", title = "再来一次",
        desc = "恢复断掉的连续天数", icon = Icons.Outlined.Replay,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "恢复一次"))
    ),
    AchievementDef(
        id = "cleaner", title = "清理助手",
        desc = "清除已卸载的应用", icon = Icons.Outlined.CleaningServices,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "清理一次"))
    ),
    AchievementDef(
        id = "bedtime_bouncer", title = "睡眠守门",
        desc = "整理睡眠模式允许清单", icon = Icons.Outlined.Hotel,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "1 个允许的应用"))
    ),
    AchievementDef(
        id = "silent_sleeper", title = "静默睡眠",
        desc = "在勿扰模式下睡眠", icon = Icons.Outlined.NotificationsOff,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "shorts_spotter", title = "短视频猎手",
        desc = "逮住正在刷的短视频", icon = Icons.Outlined.PlayCircle,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "发现一次"))
    ),
    AchievementDef(
        id = "widget_wielder", title = "小部件达人",
        desc = "把 Zenith 小部件固定到桌面",
        icon = Icons.Outlined.Widgets, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 个部件"),
            TierThreshold(ProfileTier.V, 2, "2 个部件"),
            TierThreshold(ProfileTier.X, 3, "3 个部件"),
            TierThreshold(ProfileTier.M, 5, "5 个部件")
        ),
        tierNames = listOf(
            "首次固定", "小部件达人", "桌面装饰师", "小部件墙"
        )
    ),
    AchievementDef(
        id = "web_cartographer", title = "网页测绘师",
        desc = "追踪到的不同域名",
        icon = Icons.Outlined.Explore, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 3, "3 个域名"),
            TierThreshold(ProfileTier.V, 10, "10 个域名"),
            TierThreshold(ProfileTier.X, 25, "25 个域名"),
            TierThreshold(ProfileTier.M, 50, "50 个域名")
        ),
        tierNames = listOf(
            "首个域名", "网页测绘师", "域名制图", "麦哲伦"
        )
    ),
    AchievementDef(
        id = "interceptor", title = "拦截专家",
        desc = "计划拦下的通知",
        icon = Icons.Outlined.NotificationsActive, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 10, "10 次拦截"),
            TierThreshold(ProfileTier.V, 50, "50 次拦截"),
            TierThreshold(ProfileTier.X, 200, "200 次拦截"),
            TierThreshold(ProfileTier.M, 1000, "1000 次拦截")
        ),
        tierNames = listOf(
            "首次拦截", "拦截专家", "守门人", "防火墙"
        )
    ),
    AchievementDef(
        id = "historian", title = "史官",
        desc = "保存的历史天数",
        icon = Icons.Outlined.AutoStories, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 7, "7 天"),
            TierThreshold(ProfileTier.V, 30, "30 天"),
            TierThreshold(ProfileTier.X, 90, "90 天"),
            TierThreshold(ProfileTier.L, 180, "180 天"),
            TierThreshold(ProfileTier.M, 365, "365 天")
        ),
        tierNames = listOf(
            "第一周", "史官", "编年者", "档案官", "守时者"
        )
    ),
    AchievementDef(
        id = "app_atlas", title = "应用图册",
        desc = "追踪过的不同应用",
        icon = Icons.Outlined.Map, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 10, "10 个应用"),
            TierThreshold(ProfileTier.V, 25, "25 个应用"),
            TierThreshold(ProfileTier.X, 50, "50 个应用"),
            TierThreshold(ProfileTier.L, 100, "100 个应用"),
            TierThreshold(ProfileTier.M, 200, "200 个应用")
        ),
        tierNames = listOf(
            "初次记录", "应用图册", "开路者", "测量师", "制图师"
        )
    ),
    AchievementDef(
        id = "variant_vanguard", title = "变体先锋",
        desc = "自定义停顿点变体",
        icon = Icons.Outlined.DashboardCustomize, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 种变体"),
            TierThreshold(ProfileTier.V, 2, "2 种变体"),
            TierThreshold(ProfileTier.X, 4, "4 种变体"),
            TierThreshold(ProfileTier.M, 6, "6 种变体")
        ),
        tierNames = listOf(
            "首次变形", "变体先锋", "混音师", "疯狂科学家"
        )
    ),
    AchievementDef(
        id = "under_budget", title = "预算之内",
        desc = "低于屏幕时间目标的天数",
        icon = Icons.Outlined.Savings, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 5, "5 天"),
            TierThreshold(ProfileTier.V, 10, "10 天"),
            TierThreshold(ProfileTier.X, 15, "15 天"),
            TierThreshold(ProfileTier.L, 20, "20 天"),
            TierThreshold(ProfileTier.M, 25, "25 天")
        ),
        tierNames = listOf(
            "首次省下", "预算之内", "节俭", "精算师", "极简者"
        )
    ),
    AchievementDef(
        id = "info_hunter", title = "信息猎手",
        desc = "点按各页面上的信息按钮",
        icon = Icons.Outlined.Explore, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 3, "3 个页面"),
            TierThreshold(ProfileTier.V, 8, "8 个页面"),
            TierThreshold(ProfileTier.X, 15, "15 个页面"),
            TierThreshold(ProfileTier.M, 22, "22 个页面")
        ),
        tierNames = listOf(
            "偷看者", "信息猎手", "好奇猫", "万事通"
        )
    ),
    AchievementDef(
        id = "night_owl_lite", title = "夜猫轻版",
        desc = "在午夜时段活跃",
        icon = Icons.Outlined.Bedtime, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 3, "3 晚"),
            TierThreshold(ProfileTier.X, 7, "7 晚"),
            TierThreshold(ProfileTier.M, 14, "14 晚")
        ),
        tierNames = listOf(
            "夜猫轻版", "午夜行者", "失眠者"
        )
    ),
    AchievementDef(
        id = "early_bird", title = "早起鸟",
        desc = "清晨就活跃起来",
        icon = Icons.Outlined.WbSunny, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 3, "3 个早晨"),
            TierThreshold(ProfileTier.X, 7, "7 个早晨"),
            TierThreshold(ProfileTier.M, 14, "14 个早晨")
        ),
        tierNames = listOf(
            "早起鸟", "追日者", "晨型人"
        )
    ),
    AchievementDef(
        id = "weekend_warrior", title = "周末战士",
        desc = "有活动的周末数",
        icon = Icons.Outlined.CalendarViewMonth, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 4, "4 个周末"),
            TierThreshold(ProfileTier.X, 8, "8 个周末"),
            TierThreshold(ProfileTier.M, 16, "16 个周末")
        ),
        tierNames = listOf(
            "周末战士", "周末常客", "周末老兵"
        )
    ),
    AchievementDef(
        id = "profile_polisher", title = "资料打磨",
        desc = "完善你的个人资料",
        icon = Icons.Outlined.Badge, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 项"),
            TierThreshold(ProfileTier.X, 2, "2 项"),
            TierThreshold(ProfileTier.M, 3, "3 项")
        ),
        tierNames = listOf(
            "首次填写", "资料打磨", "身份完善"
        )
    ),
    AchievementDef(
        id = "streak_roller", title = "连续累积",
        desc = "让一周连续天数滚起来",
        icon = Icons.Outlined.EventRepeat, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 7, "7 天"),
            TierThreshold(ProfileTier.X, 14, "14 天"),
            TierThreshold(ProfileTier.M, 21, "21 天")
        ),
        tierNames = listOf(
            "七天起步", "连续累积", "两周"
        )
    ),
    AchievementDef(
        id = "overachiever", title = "超额选手",
        desc = "冲过限额的天数",
        icon = Icons.Outlined.LocalFireDepartment, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 天"),
            TierThreshold(ProfileTier.X, 3, "3 天"),
            TierThreshold(ProfileTier.M, 7, "7 天")
        ),
        tierNames = listOf(
            "甜蜜负担", "超额选手", "停不下来"
        )
    ),
    AchievementDef(
        id = "midnight_owl", title = "午夜猫头鹰",
        desc = "午夜后仍活跃（00:00-04:00）", icon = Icons.Outlined.DarkMode,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "发现一次"))
    ),
    AchievementDef(
        id = "sunrise_club", title = "日出俱乐部",
        desc = "起得很早（05:00-07:00）", icon = Icons.Outlined.LightMode,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "发现一次"))
    ),
    AchievementDef(
        id = "web_surf", title = "网页冲浪",
        desc = "有网页会话被统计进来", icon = Icons.Outlined.Language,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "发现一次"))
    ),
    AchievementDef(
        id = "theme_explorer", title = "主题探索",
        desc = "试用非默认主题", icon = Icons.Outlined.Palette,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "切换一次"))
    ),
    AchievementDef(
        id = "font_explorer", title = "字体探索",
        desc = "换一种字体", icon = Icons.Outlined.TextFields,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "切换一次"))
    ),
    AchievementDef(
        id = "contrast_seeker", title = "对比度探索",
        desc = "勇敢关掉动态取色", icon = Icons.Outlined.Contrast,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "已关闭"))
    ),
    AchievementDef(
        id = "calendar_seeker", title = "日历探索",
        desc = "查看日历悬浮层", icon = Icons.Outlined.DateRange,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "打开一次"))
    ),
    AchievementDef(
        id = "overlay_tinter", title = "悬浮窗调色",
        desc = "为悬浮窗自定义颜色", icon = Icons.Outlined.ColorLens,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "自定义一次"))
    ),
    AchievementDef(
        id = "schedule_keeper", title = "计划守望",
        desc = "创建专注计划", icon = Icons.Outlined.EventRepeat,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "1 个计划"))
    ),
    AchievementDef(
        id = "qr_collector", title = "二维码收藏家",
        desc = "保存的停顿点二维码", icon = Icons.Outlined.QrCode2,
        category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 个二维码"),
            TierThreshold(ProfileTier.V, 2, "2 个二维码"),
            TierThreshold(ProfileTier.X, 3, "3 个二维码"),
            TierThreshold(ProfileTier.M, 5, "5 个二维码")
        ),
        tierNames = listOf(
            "首个二维码", "二维码收藏家", "二维码囤积", "二维码大师"
        )
    ),
    AchievementDef(
        id = "nfc_collector", title = "NFC 收藏家",
        desc = "保存的停顿点 NFC 标签", icon = Icons.Outlined.Nfc,
        category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 个标签"),
            TierThreshold(ProfileTier.V, 2, "2 个标签"),
            TierThreshold(ProfileTier.X, 3, "3 个标签"),
            TierThreshold(ProfileTier.M, 5, "5 个标签")
        ),
        tierNames = listOf(
            "首次触碰", "NFC 收藏家", "标签囤积", "NFC 大师"
        )
    ),
    AchievementDef(
        id = "preset_saver", title = "预设保存",
        desc = "保存番茄钟预设", icon = Icons.Outlined.Save,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "1 个预设"))
    ),
    AchievementDef(
        id = "theme_stylist", title = "主题造型",
        desc = "启用表现力配色", icon = Icons.Outlined.Palette,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "backup_guardian", title = "备份守护",
        desc = "用备份保护数据", icon = Icons.Outlined.Backup,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "已备份"))
    ),
    AchievementDef(
        id = "mindful_explorer", title = "正念探索",
        desc = "试用正念入口", icon = Icons.Outlined.SelfImprovement,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "glimpse_user", title = "瞥见用量",
        desc = "启用用量速览", icon = Icons.Outlined.Visibility,
        category = AchievementCategory.EXPLORER,
        thresholds = listOf(TierThreshold(ProfileTier.I, 1, "开启一次"))
    ),
    AchievementDef(
        id = "loyal_tracker", title = "忠实记录",
        desc = "Zenith 累计统计时长",
        icon = Icons.Outlined.History, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 36_000_000L, "10h"),
            TierThreshold(ProfileTier.V, 180_000_000L, "50h"),
            TierThreshold(ProfileTier.X, 360_000_000L, "100h"),
            TierThreshold(ProfileTier.L, 900_000_000L, "250h"),
            TierThreshold(ProfileTier.C, 1_800_000_000L, "500h"),
            TierThreshold(ProfileTier.D, 3_600_000_000L, "1000h"),
            TierThreshold(ProfileTier.M, 7_200_000_000L, "2000h")
        ),
        tierNames = listOf(
            "新来者", "忠实记录", "忠实常客", "忠实老兵",
            "忠实支柱", "忠实传奇", "Zenith 之魂"
        )
    ),
    AchievementDef(
        id = "night_guardian", title = "夜间守卫",
        desc = "拉长你的最佳睡眠连续天数",
        icon = Icons.Outlined.Bedtime, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 7, "7 晚"),
            TierThreshold(ProfileTier.V, 14, "14 晚"),
            TierThreshold(ProfileTier.X, 30, "30 晚"),
            TierThreshold(ProfileTier.L, 60, "60 晚"),
            TierThreshold(ProfileTier.C, 100, "100 晚"),
            TierThreshold(ProfileTier.D, 200, "200 晚"),
            TierThreshold(ProfileTier.M, 365, "365 晚")
        ),
        tierNames = listOf(
            "夜猫子", "夜间守卫", "守夜人", "夜巡者",
            "夜间哨卫", "守梦人", "睡神"
        )
    ),
    AchievementDef(
        id = "fortress_builder", title = "堡垒建造者",
        desc = "受屏蔽与目标保护的应用",
        icon = Icons.Outlined.Security, category = AchievementCategory.ACCUMULATION,
        thresholds = listOf(
            TierThreshold(ProfileTier.I, 1, "1 个应用"),
            TierThreshold(ProfileTier.V, 3, "3 个应用"),
            TierThreshold(ProfileTier.X, 5, "5 个应用"),
            TierThreshold(ProfileTier.L, 10, "10 个应用"),
            TierThreshold(ProfileTier.C, 15, "15 个应用"),
            TierThreshold(ProfileTier.D, 20, "20 个应用"),
            TierThreshold(ProfileTier.M, 30, "30 个应用")
        ),
        tierNames = listOf(
            "第一块砖", "堡垒建造者", "筑墙者", "守门人",
            "坚垒", "要塞", "永恒堡垒"
        )
    )
)
private val JOURNEY_ORDER = listOf(
    "onboarding_path",
    "target_setter", "shield_setter", "goal_setter",
    "lockdown_explorer", "bedtime_explorer", "alarm_explorer",
    "pausepoint_explorer", "grace_explorer",
    "pomo_first", "preset_saver", "schedule_keeper",
    "hot_streak", "streak_keeper", "streak_roller", "under_budget", "overachiever",
    "time_saver", "night_guardian", "night_owl_lite", "early_bird",
    "midnight_owl", "sunrise_club",
    "historian", "loyal_tracker", "app_atlas", "fortress_builder", "goal_getter",
    "weekend_warrior", "web_surf",
    "theme_stylist", "theme_explorer", "font_explorer", "contrast_seeker",
    "palette_painter", "overlay_tinter", "floater", "pill_keeper", "hud_pilot",
    "day_maker", "head_start", "info_hunter", "profile_polisher", "calendar_seeker",
    "patient_player", "strict_enforcer", "caller_tuned", "auto_quitter",
    "locked_in", "ghost_mode", "night_off",
    "mindful_explorer", "glimpse_user", "web_watcher", "full_charge",
    "eyecare_explorer", "wind_downer", "bedtime_bouncer", "silent_sleeper",
    "alarm_collector", "scheduler_pro", "qr_collector", "nfc_collector", "taskmaster", "variant_vanguard",
    "focus_hours", "xp_hoarder",
    "town_crier", "shorts_spotter", "widget_wielder",
    "second_chance", "cleaner", "backup_guardian", "data_doctor",
    "app_streaker", "web_cartographer", "interceptor", "escape_artist",
    "dev_mode", "perf_tuner"
)

fun buildAchievementStates(stats: ProfileAchievementStats): List<AchievementState> {
    val defs = buildAchievementDefs().sortedBy {
        JOURNEY_ORDER.indexOf(it.id).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE
    }
    val currentById = mapOf(
        "onboarding_path" to (
            stats.onboardingChaptersCompleted + if (stats.onboardingMastered) 1 else 0
        ).toLong(),
        "pomo_first" to stats.pomodoroSessions.toLong(),
        "focus_hours" to stats.pomodoroFocusMillis,
        "streak_keeper" to stats.globalBestStreak.toLong(),
        "time_saver" to stats.totalSavedMillis,
        "app_streaker" to stats.maxAppBestStreak.toLong(),
        "lockdown_explorer" to if (stats.hasLockdown) 1L else 0L,
        "bedtime_explorer" to if (stats.hasBedtime) 1L else 0L,
        "alarm_explorer" to if (stats.hasAlarm) 1L else 0L,
        "pausepoint_explorer" to if (stats.hasPausePoint) 1L else 0L,
        "goal_setter" to if (stats.hasGoal) 1L else 0L,
        "shield_setter" to if (stats.hasShield) 1L else 0L,
        "eyecare_explorer" to if (stats.hasEyeCare) 1L else 0L,
        "grace_explorer" to if (stats.hasGracePeriod) 1L else 0L,
        "schedule_keeper" to if (stats.hasSchedule) 1L else 0L,
        "qr_collector" to stats.qrCount.toLong(),
        "nfc_collector" to stats.nfcCount.toLong(),
        "preset_saver" to if (stats.hasPreset) 1L else 0L,
        "hud_pilot" to if (stats.hasOverlayHud) 1L else 0L,
        "patient_player" to if (stats.hasDelayShield) 1L else 0L,
        "strict_enforcer" to if (stats.hasStrictShield) 1L else 0L,
        "caller_tuned" to if (stats.hasCallerShield) 1L else 0L,
        "auto_quitter" to if (stats.hasAutoQuitShield) 1L else 0L,
        "target_setter" to if (stats.hasTarget) 1L else 0L,
        "web_watcher" to if (stats.hasWebsiteTracking) 1L else 0L,
        "dev_mode" to if (stats.isDeveloper) 1L else 0L,
        "perf_tuner" to if (stats.isCustomPerf) 1L else 0L,
        "data_doctor" to if (stats.hasRepair) 1L else 0L,
        "ghost_mode" to if (stats.hasExcluded) 1L else 0L,
        "wind_downer" to if (stats.hasWindDown) 1L else 0L,
        "town_crier" to if (stats.hasSharedProfile) 1L else 0L,
        "hot_streak" to stats.globalCurrentStreak.toLong(),
        "escape_artist" to stats.emergencyTotal.toLong(),
        "scheduler_pro" to stats.scheduleCount.toLong(),
        "alarm_collector" to stats.alarmCount.toLong(),
        "goal_getter" to stats.goalCount.toLong(),
        "xp_hoarder" to stats.userXpTotal,
        "taskmaster" to stats.taskTypeCount.toLong(),
        "theme_explorer" to if (stats.hasCustomThemeAlt) 1L else 0L,
        "font_explorer" to if (stats.fontChanged) 1L else 0L,
        "contrast_seeker" to if (stats.contrastOff) 1L else 0L,
        "calendar_seeker" to if (stats.hasCalendarEvent) 1L else 0L,
        "overlay_tinter" to if (stats.hasOverlayTint) 1L else 0L,
        "info_hunter" to stats.infoSheetCount.toLong(),
        "night_owl_lite" to stats.nightNights.toLong(),
        "early_bird" to stats.earlyMornings.toLong(),
        "weekend_warrior" to stats.weekendDays.toLong(),
        "profile_polisher" to stats.profileFields.toLong(),
        "streak_roller" to stats.sevenDayStreak.toLong(),
        "overachiever" to stats.overdrawDays.toLong(),
        "midnight_owl" to if (stats.nightNights > 0) 1L else 0L,
        "sunrise_club" to if (stats.earlyMornings > 0) 1L else 0L,
        "web_surf" to if (stats.webTotalMillis > 0L) 1L else 0L,
        "palette_painter" to if (stats.hasCustomOverlay) 1L else 0L,
        "floater" to if (stats.hasFloatingBar) 1L else 0L,
        "pill_keeper" to if (stats.hasUsagePill) 1L else 0L,
        "locked_in" to if (stats.hasIncentiveLock) 1L else 0L,
        "head_start" to if (stats.hasEarlyKick) 1L else 0L,
        "full_charge" to if (stats.hasBatteryReset) 1L else 0L,
        "day_maker" to if (stats.hasCustomDayStart) 1L else 0L,
        "night_off" to if (stats.hasUnusedHours) 1L else 0L,
        "second_chance" to if (stats.hasRecovery) 1L else 0L,
        "cleaner" to if (stats.hasCleaned) 1L else 0L,
        "bedtime_bouncer" to if (stats.hasBedtimeWhitelist) 1L else 0L,
        "silent_sleeper" to if (stats.hasBedtimeDnd) 1L else 0L,
        "shorts_spotter" to if (stats.hasShorts) 1L else 0L,
        "widget_wielder" to stats.widgetCount.toLong(),
        "web_cartographer" to stats.webDomainCount.toLong(),
        "interceptor" to stats.interceptedCount.toLong(),
        "historian" to stats.trackedDayCount.toLong(),
        "app_atlas" to stats.lifetimeAppCount.toLong(),
        "variant_vanguard" to stats.customVariantCount.toLong(),
        "under_budget" to stats.underBudgetDays.toLong(),
        "theme_stylist" to if (stats.hasCustomTheme) 1L else 0L,
        "backup_guardian" to if (stats.hasBackup) 1L else 0L,
        "mindful_explorer" to if (stats.hasMindful) 1L else 0L,
        "glimpse_user" to if (stats.hasGlimpse) 1L else 0L,
        "loyal_tracker" to stats.lifetimeMillis,
        "night_guardian" to stats.bedtimeBestStreak.toLong(),
        "fortress_builder" to stats.shieldCount.toLong()
    )
    return defs.map { def ->
        val current = currentById[def.id] ?: 0L
        val earnedLevel = tierCountFor(def, current)
        val earnedTier = thresholdAtOrNull(def, earnedLevel)?.tier
        val next = nextThresholdFor(def, current)
        val progress = when {
            next == null -> 1f
            next.required <= 0L -> 1f
            else -> (current.toFloat() / next.required).coerceIn(0f, 1f)
        }
        AchievementState(
            def = def,
            current = current,
            earnedTier = earnedTier,
            earnedLevel = earnedLevel,
            next = next,
            progressFraction = progress
        )
    }
}

fun achievementProgressLabel(state: AchievementState): String {
    val next = state.next ?: return "最高等级 ${state.earnedTier?.name ?: ""}"
    return if (state.def.id in MILLIS_ACHIEVEMENTS) {
        "${formatCompactDuration(state.current)} / ${next.requireLabel}"
    } else {
        "${state.current} / ${next.requireLabel}"
    }
}
