package com.etrisad.zenith.ui.components.pausepoint

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Nature
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.random.Random

enum class PausePointTaskType(val displayName: String, val description: String, val icon: ImageVector) {
    WAITING("等待", "按设定时长等待后才能继续", Icons.Outlined.AccessTime),
    BREATHING("呼吸", "跟着做一次呼吸练习", Icons.Outlined.Nature),
    WALK("走动", "走够一定步数", Icons.AutoMirrored.Outlined.DirectionsWalk),
    QR_SCAN("扫码", "扫描二维码", Icons.Outlined.QrCodeScanner),
    NFC_SCAN("NFC 扫描", "扫描已登记的 NFC 标签", Icons.Outlined.Nfc),
    NUMBER_SLIDE("滑块拼图", "滑动方块还原拼图", Icons.Outlined.GridView),
    SWITCH("开关谜题", "按顺序拨对开关", Icons.Outlined.ToggleOn),
    COUNTING("计数", "完成一次计数练习", Icons.Outlined.FitnessCenter),
    TYPING("打字", "准确打出指定文字", Icons.Outlined.Keyboard),
    MATH("算术", "解一道简单的算术题", Icons.Outlined.Calculate),
    CHOOSE_APP("选应用", "打开建议的目标应用", Icons.Outlined.TouchApp)
}

sealed class PausePointTask {
    abstract val type: PausePointTaskType
    abstract val instruction: String

    data class Waiting(
        val durationSeconds: Int = 15
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.WAITING
        override val instruction get() = "等待 $durationSeconds 秒后继续"
    }

    data class Breathing(
        val rounds: Int = 3
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.BREATHING
        override val instruction get() = "深呼吸 $rounds 次"
    }

    data class Walk(
        val steps: Int = 10
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.WALK
        override val instruction get() = "走开 $steps 步再回来"
    }

    data class QrScan(
        val code: String = "PAUSE-${Random.nextInt(100000, 999999)}",
        val validCodes: List<String> = emptyList(),
        val acceptAny: Boolean = false
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.QR_SCAN
        override val instruction get() =
            if (validCodes.isNotEmpty()) "扫描你保存的任一二维码"
            else "扫描二维码以继续"
    }

    data class NfcScan(
        val validTagIds: List<String> = emptyList(),
        val acceptAny: Boolean = false
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.NFC_SCAN
        override val instruction get() =
            if (validTagIds.isNotEmpty()) "贴近你登记的任一 NFC 标签以继续"
            else "贴近 NFC 标签以继续"
    }

    data class NumberSlide(
        val size: Int = 3
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.NUMBER_SLIDE
        override val instruction get() = "滑动方块还原拼图"
    }

    data class Switch(
        val leverCount: Int = 4,
        val timeoutSeconds: Int? = null
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.SWITCH
        override val instruction get() = "按顺序拨对开关以继续"
    }

    data class Math(
        val maxOperand: Int = 20,
        val operator: MathOperator = MathOperator.ADD
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.MATH
        override val instruction get() = "解出这道算术题以继续"
    }

    data class Counting(
        val targetNumber: Int = Random.nextInt(5, 21),
        val label: String = ""
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.COUNTING
        override val instruction get() = if (label.isNotEmpty()) "做 $targetNumber 次$label" else "数到 $targetNumber"
    }

    data class Typing(
        val sentence: String = sentencePool.random()
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.TYPING
        override val instruction get() = "准确打出下面这句话"
    }

    data class ChooseApp(
        val suggestedPackage: String = "",
        val suggestedAppName: String = "一个高效应用"
    ) : PausePointTask() {
        override val type get() = PausePointTaskType.CHOOSE_APP
        override val instruction get() = "改为打开 $suggestedAppName"
    }

    companion object {
        val sentencePool = listOf(
            "保持专注与正念。",
            "小步也能带来大改变。",
            "每一刻都是新的开始。",
            "进步比完美重要。",
            "专注于当下这一刻。",
            "你能做成了不起的事。",
            "专注于最重要的事。",
            "一次只做一件事。"
        )
    }
}

enum class MathOperator(val symbol: String, val displaySymbol: String) {
    ADD("+", "+"),
    SUBTRACT("-", "−"),
    MULTIPLY("*", "×"),
    DIVIDE(":", "÷");

    fun apply(a: Int, b: Int): Int = when (this) {
        ADD -> a + b
        SUBTRACT -> a - b
        MULTIPLY -> a * b
        DIVIDE -> if (b != 0) a / b else 0
    }

    companion object {
        fun fromSymbol(raw: String?): MathOperator {
            if (raw.isNullOrBlank()) return ADD
            val s = raw.trim()
            return when (s) {
                "+", "＋" -> ADD
                "-", "−", "–", "—" -> SUBTRACT
                "*", "x", "X", "×", "✕", "·" -> MULTIPLY
                "/", ":", "÷", "／" -> DIVIDE
                else -> ADD
            }
        }

        fun normalize(raw: String?): String = fromSymbol(raw).symbol
    }
}

data class PausePointVariant(
    val label: String = "",
    val text: String = "",
    val seconds: Int = 0,
    val rounds: Int = 0,
    val steps: Int = 0,
    val size: Int = 0,
    val levers: Int = 0,
    val maxOperand: Int = 0,
    val target: Int = 0,
    val mathOperator: String = "+"
) {
    val resolvedMathOperator: MathOperator get() = MathOperator.fromSymbol(mathOperator)
}

data class PausePointConfig(
    val waitingVariants: List<PausePointVariant> = PausePointDefaults.waitingVariants,
    val breathingVariants: List<PausePointVariant> = PausePointDefaults.breathingVariants,
    val walkVariants: List<PausePointVariant> = PausePointDefaults.walkVariants,
    val numberSlideVariants: List<PausePointVariant> = PausePointDefaults.numberSlideVariants,
    val switchVariants: List<PausePointVariant> = PausePointDefaults.switchVariants,
    val mathVariants: List<PausePointVariant> = PausePointDefaults.mathVariants,
    val countingVariants: List<PausePointVariant> = PausePointDefaults.countingVariants,
    val typingVariants: List<PausePointVariant> = PausePointDefaults.typingVariants
) {
    fun variantsFor(type: PausePointTaskType): List<PausePointVariant> = when (type) {
        PausePointTaskType.WAITING -> waitingVariants
        PausePointTaskType.BREATHING -> breathingVariants
        PausePointTaskType.WALK -> walkVariants
        PausePointTaskType.NUMBER_SLIDE -> numberSlideVariants
        PausePointTaskType.SWITCH -> switchVariants
        PausePointTaskType.MATH -> mathVariants
        PausePointTaskType.COUNTING -> countingVariants
        PausePointTaskType.TYPING -> typingVariants
        PausePointTaskType.QR_SCAN -> emptyList()
        PausePointTaskType.NFC_SCAN -> emptyList()
        PausePointTaskType.CHOOSE_APP -> emptyList()
    }
}

object PausePointDefaults {
    val waitingVariants = listOf(PausePointVariant(seconds = 15))
    val breathingVariants = listOf(PausePointVariant(rounds = 3))
    val walkVariants = listOf(PausePointVariant(steps = 10))
    val numberSlideVariants = listOf(PausePointVariant(size = 3))
    val switchVariants = listOf(PausePointVariant(levers = 4))
    val mathVariants = listOf(
        PausePointVariant(maxOperand = 20, mathOperator = "+"),
        PausePointVariant(maxOperand = 20, mathOperator = "-"),
        PausePointVariant(maxOperand = 12, mathOperator = "*"),
        PausePointVariant(maxOperand = 12, mathOperator = ":")
    )
    val countingVariants = listOf(PausePointVariant(target = 15))
    val typingVariants = PausePointTask.sentencePool.map { PausePointVariant(text = it) }

    fun variantsFor(type: PausePointTaskType): List<PausePointVariant> = when (type) {
        PausePointTaskType.WAITING -> waitingVariants
        PausePointTaskType.BREATHING -> breathingVariants
        PausePointTaskType.WALK -> walkVariants
        PausePointTaskType.NUMBER_SLIDE -> numberSlideVariants
        PausePointTaskType.SWITCH -> switchVariants
        PausePointTaskType.MATH -> mathVariants
        PausePointTaskType.COUNTING -> countingVariants
        PausePointTaskType.TYPING -> typingVariants
        PausePointTaskType.QR_SCAN -> emptyList()
        PausePointTaskType.NFC_SCAN -> emptyList()
        PausePointTaskType.CHOOSE_APP -> emptyList()
    }
}

object PausePointEngine {

    fun normalizeNfcId(raw: String): String =
        raw.trim().uppercase().replace(":", "").replace(" ", "").replace("-", "")

    fun hasUsableQrCodes(qrCodes: List<String>): Boolean =
        qrCodes.any { it.trim().isNotEmpty() }

    fun hasUsableNfcTags(nfcTagIds: List<String>): Boolean =
        nfcTagIds.any { normalizeNfcId(it).isNotEmpty() }

    private fun pickVariant(variants: List<PausePointVariant>, fallback: List<PausePointVariant>): PausePointVariant {
        val pool = variants.ifEmpty { fallback }
        return if (pool.isNotEmpty()) pool.random() else PausePointVariant()
    }

    fun isTypeAvailable(
        type: PausePointTaskType,
        qrCodes: List<String> = emptyList(),
        nfcTagIds: List<String> = emptyList(),
        goalPackageNames: Set<String> = emptySet(),
        cameraGranted: Boolean = true,
        nfcAvailable: Boolean = true
    ): Boolean = when (type) {
        PausePointTaskType.QR_SCAN -> hasUsableQrCodes(qrCodes) && cameraGranted
        PausePointTaskType.NFC_SCAN -> hasUsableNfcTags(nfcTagIds) && nfcAvailable
        PausePointTaskType.CHOOSE_APP -> goalPackageNames.isNotEmpty()
        else -> true
    }

    fun availableAlternatives(
        currentType: PausePointTaskType,
        enabledTypes: Set<PausePointTaskType>,
        qrCodes: List<String> = emptyList(),
        nfcTagIds: List<String> = emptyList(),
        goalPackageNames: Set<String> = emptySet(),
        cameraGranted: Boolean = true,
        nfcAvailable: Boolean = true
    ): List<PausePointTaskType> = enabledTypes
        .filter { it != currentType }
        .filter {
            isTypeAvailable(
                type = it,
                qrCodes = qrCodes,
                nfcTagIds = nfcTagIds,
                goalPackageNames = goalPackageNames,
                cameraGranted = cameraGranted,
                nfcAvailable = nfcAvailable
            )
        }

    fun generateTask(
        enabledTypes: Set<PausePointTaskType> = PausePointTaskType.entries.toSet(),
        goalPackageNames: Set<String> = emptySet(),
        goalAppNames: Map<String, String> = emptyMap(),
        qrCodes: List<String> = emptyList(),
        nfcTagIds: List<String> = emptyList(),
        config: PausePointConfig = PausePointConfig(),
        cameraGranted: Boolean = true,
        nfcAvailable: Boolean = true
    ): PausePointTask {
        val filteredTypes = enabledTypes
            .filter { type ->
                when (type) {
                    PausePointTaskType.QR_SCAN -> hasUsableQrCodes(qrCodes) && cameraGranted
                    PausePointTaskType.NFC_SCAN -> hasUsableNfcTags(nfcTagIds) && nfcAvailable
                    PausePointTaskType.CHOOSE_APP -> goalPackageNames.isNotEmpty()
                    else -> true
                }
            }
            .toList()
        if (filteredTypes.isEmpty()) return PausePointTask.Waiting()

        val selectedType = filteredTypes.random()

        return when (selectedType) {
            PausePointTaskType.WAITING -> PausePointTask.Waiting(
                durationSeconds = pickVariant(config.waitingVariants, PausePointDefaults.waitingVariants).seconds.coerceAtLeast(1)
            )
            PausePointTaskType.BREATHING -> PausePointTask.Breathing(
                rounds = pickVariant(config.breathingVariants, PausePointDefaults.breathingVariants).rounds.coerceAtLeast(1)
            )
            PausePointTaskType.WALK -> PausePointTask.Walk(
                steps = pickVariant(config.walkVariants, PausePointDefaults.walkVariants).steps.coerceAtLeast(1)
            )
            PausePointTaskType.QR_SCAN -> PausePointTask.QrScan(
                code = if (qrCodes.isNotEmpty()) qrCodes.random() else "PAUSE-${Random.nextInt(100000, 999999)}",
                validCodes = qrCodes
            )
            PausePointTaskType.NFC_SCAN -> PausePointTask.NfcScan(
                validTagIds = nfcTagIds
            )
            PausePointTaskType.NUMBER_SLIDE -> PausePointTask.NumberSlide(
                size = pickVariant(config.numberSlideVariants, PausePointDefaults.numberSlideVariants).size.coerceAtLeast(3)
            )
            PausePointTaskType.SWITCH -> {
                val v = pickVariant(config.switchVariants, PausePointDefaults.switchVariants)
                PausePointTask.Switch(
                    leverCount = v.levers.coerceAtLeast(2),
                    timeoutSeconds = v.seconds.takeIf { it > 0 }
                )
            }
            PausePointTaskType.MATH -> {
                val v = pickVariant(config.mathVariants, PausePointDefaults.mathVariants)
                PausePointTask.Math(
                    maxOperand = v.maxOperand.coerceAtLeast(1),
                    operator = MathOperator.fromSymbol(v.mathOperator)
                )
            }
            PausePointTaskType.COUNTING -> {
                val v = pickVariant(config.countingVariants, PausePointDefaults.countingVariants)
                PausePointTask.Counting(
                    targetNumber = v.target.coerceAtLeast(1),
                    label = v.label
                )
            }
            PausePointTaskType.TYPING -> {
                val text = pickVariant(config.typingVariants, PausePointDefaults.typingVariants).text
                PausePointTask.Typing(
                    sentence = text.ifBlank { PausePointTask.sentencePool.random() }
                )
            }
            PausePointTaskType.CHOOSE_APP -> {
                if (goalPackageNames.isNotEmpty()) {
                    val randomGoal = goalPackageNames.random()
                    PausePointTask.ChooseApp(
                        suggestedPackage = randomGoal,
                        suggestedAppName = goalAppNames[randomGoal] ?: "一个高效应用"
                    )
                } else {
                    PausePointTask.Waiting()
                }
            }
        }
    }
}
