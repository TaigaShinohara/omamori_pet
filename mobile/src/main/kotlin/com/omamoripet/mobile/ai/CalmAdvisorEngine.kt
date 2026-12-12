package com.omamoripet.mobile.ai

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.omamoripet.shared.model.MotionState
import com.omamoripet.shared.model.OmamoriState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

enum class AiBackendStatus {
    GEMINI_NANO_AVAILABLE,
    GEMINI_NANO_DOWNLOADABLE,
    FALLBACK_ONLY
}

data class AdvisorInput(
    val omamoriState: OmamoriState,
    val currentBpm: Int?,
    val restingBaselineBpm: Int,
    val motionState: MotionState,
    val todayElevatedCount: Int,
    val todayBreathingCount: Int,
    val lastBreathingDeltaBpm: Int?,
    val isWatchConnected: Boolean = false,
    val isJapanese: Boolean = Locale.getDefault().language == "ja"
)

data class AdvisorOutput(
    val text: String,
    val usedGeminiNano: Boolean,
    val backendStatus: AiBackendStatus
)

/** 設定画面の「生成を試す」の結果。detail は診断用（ユーザー向け文面には出さない）。 */
data class AiVerifyResult(
    val success: Boolean,
    val backendStatus: AiBackendStatus,
    val detail: String?
)

interface CalmAdvisorEngine {
    suspend fun checkBackendStatus(): AiBackendStatus
    suspend fun generateReflection(input: AdvisorInput): AdvisorOutput
    suspend fun prepareGeminiNano(): Boolean

    /** サンプル入力で実際に1回生成し、成否と診断詳細を返す（設定画面の診断用）。 */
    suspend fun verifyGeneration(): AiVerifyResult =
        AiVerifyResult(false, checkBackendStatus(), lastGenerationErrorDetail())

    /** 直近の生成・状態確認の失敗理由（診断用に保全。なければ null）。 */
    fun lastGenerationErrorDetail(): String? = null

    fun close()
}

/**
 * 確定論的・安全なローカルフォールバック助言エンジン。
 * 不安を煽る言葉を使わず、実測値のみを踏まえた短い寄り添いの言葉を返す。
 */
class TemplateCalmAdvisorEngine : CalmAdvisorEngine {
    override suspend fun checkBackendStatus(): AiBackendStatus = AiBackendStatus.FALLBACK_ONLY

    override suspend fun generateReflection(input: AdvisorInput): AdvisorOutput {
        val text = if (input.isJapanese) buildJapanese(input) else buildEnglish(input)
        return AdvisorOutput(
            text = text,
            usedGeminiNano = false,
            backendStatus = AiBackendStatus.FALLBACK_ONLY
        )
    }

    override suspend fun prepareGeminiNano(): Boolean = false

    override fun close() = Unit

    private fun buildJapanese(input: AdvisorInput): String {
        val bpm = input.currentBpm
        return when (input.omamoriState) {
            // 心拍と差分は主役カードが出しているので、ここでは文脈と次の 1 手だけを添える
            OmamoriState.ELEVATED_AT_REST ->
                "静止中に少し高めです。吐く息だけ長めにしてみましょう。"
            OmamoriState.BREATHING -> {
                "肩の力を抜いて、吐く息を長めに。"
            }
            OmamoriState.CALM -> when {
                input.motionState == MotionState.RECENT_MOVEMENT ->
                    "いまは ${bpm ?: "--"} bpm。静止が続くと普段の目安と比べられます。"
                input.lastBreathingDeltaBpm != null && input.lastBreathingDeltaBpm < 0 ->
                    "深呼吸で ${-input.lastBreathingDeltaBpm} bpm 落ち着きました。"
                else ->
                    "いつもの穏やかなペースです。"
            }
            OmamoriState.RESTING -> {
                if (input.isWatchConnected) {
                    "手首につけると、いつものリズムで見守りを再開。"
                } else {
                    "時計がなくても1分間の深呼吸ができます。"
                }
            }
        }
    }

    private fun buildEnglish(input: AdvisorInput): String {
        val bpm = input.currentBpm
        return when (input.omamoriState) {
            OmamoriState.ELEVATED_AT_REST ->
                "A little high while still. Lengthen each exhale."
            OmamoriState.BREATHING ->
                "Drop your shoulders and lengthen each exhale."
            OmamoriState.CALM -> when {
                input.motionState == MotionState.RECENT_MOVEMENT ->
                    "${bpm ?: "--"} bpm now. Stay still a while to compare with your baseline."
                input.lastBreathingDeltaBpm != null && input.lastBreathingDeltaBpm < 0 ->
                    "Your breath eased your heart rate by ${-input.lastBreathingDeltaBpm} bpm."
                else ->
                    "Steady at your usual calm pace."
            }
            OmamoriState.RESTING -> {
                if (input.isWatchConnected) {
                    "Put on your Watch to resume quiet awareness."
                } else {
                    "Start a 1-minute breath anytime, no watch required."
                }
            }
        }
    }
}

/**
 * 端末AIクライアントの抽象。実機なしテストではフェイクに差し替える
 * （端末AI組み込みガイドの「状態機械は抽象クライアントの上に置く」型）。
 */
interface NanoTextClient {
    suspend fun checkStatus(): Int
    suspend fun download()
    suspend fun generate(prompt: String): String?
    fun close()
}

private const val MAX_OUTPUT_TOKENS = 64

/** ML Kit GenAI Prompt API（Gemini Nano / AICore）の実クライアント。 */
class MlKitNanoTextClient : NanoTextClient {
    private val model by lazy { Generation.getClient() }

    override suspend fun checkStatus(): Int = model.checkStatus()

    override suspend fun download() {
        model.download().collect { /* wait for download completion */ }
    }

    override suspend fun generate(prompt: String): String? {
        val request = generateContentRequest(TextPart(prompt)) {
            // 「1 文・40 字以内」を求めているため、和文でも十分な長さ。長引く生成を打ち切る。
            maxOutputTokens = MAX_OUTPUT_TOKENS
        }
        return model.generateContent(request).candidates.firstOrNull()?.text?.trim()
    }

    override fun close() {
        runCatching { model.close() }
    }
}

/**
 * Pixel 等対応端末で Gemini Nano (ML Kit GenAI Prompt API / AICore) を優先使用し、
 * 非対応・準備中・エラー時は TemplateCalmAdvisorEngine へシームレスにフォールバックする。
 *
 * 状態機械（端末AI組み込みガイド準拠）:
 * - 状態確認・生成・DL にはタイムアウトを付ける。
 * - 状態確認が失敗（例外・タイムアウト）しても諦めず、生成を直接1回試す（probe）。
 *   状態APIだけ失敗して生成は通る端末が実在するため。成功したら利用可に昇格させる。
 * - 生成の例外（AICore 初回初期化失敗が多い）は少し待って全体で1回だけ再試行する。
 * - 通常フローではモデルを勝手にダウンロードしない（DL は設定画面の準備からのみ）。
 * - 失敗理由は lastGenerationErrorDetail に保全し、設定画面の診断で読めるようにする。
 */
class GeminiNanoAdvisorEngine(
    private val client: NanoTextClient = MlKitNanoTextClient(),
    private val fallback: TemplateCalmAdvisorEngine = TemplateCalmAdvisorEngine(),
    private val statusTimeoutMs: Long = 6_000,
    private val generateTimeoutMs: Long = 18_000,
    private val downloadTimeoutMs: Long = 120_000,
    private val retryDelayMs: Long = 1_000
) : CalmAdvisorEngine {

    @Volatile
    private var lastErrorDetail: String? = null

    override fun lastGenerationErrorDetail(): String? = lastErrorDetail

    private fun recordError(where: String, error: Throwable) {
        recordDetail("$where: ${error.javaClass.simpleName}: ${error.message ?: "no message"}")
    }

    private fun recordDetail(detail: String) {
        lastErrorDetail = detail.take(300)
    }

    /** 状態確認。失敗したら null（= checkFailed、probe で救済する）。 */
    private suspend fun checkStatusOrNull(): Int? {
        return try {
            withTimeoutOrNull(statusTimeoutMs) { client.checkStatus() }
                ?: run {
                    recordDetail("checkStatus: timeout after ${statusTimeoutMs}ms")
                    null
                }
        } catch (e: Exception) {
            recordError("checkStatus", e)
            null
        }
    }

    private fun Int?.toBackendStatus(): AiBackendStatus = when (this) {
        FeatureStatus.AVAILABLE -> AiBackendStatus.GEMINI_NANO_AVAILABLE
        FeatureStatus.DOWNLOADABLE -> AiBackendStatus.GEMINI_NANO_DOWNLOADABLE
        else -> AiBackendStatus.FALLBACK_ONLY
    }

    override suspend fun checkBackendStatus(): AiBackendStatus = withContext(Dispatchers.IO) {
        checkStatusOrNull().toBackendStatus()
    }

    override suspend fun prepareGeminiNano(): Boolean = withContext(Dispatchers.IO) {
        try {
            val prepared = withTimeoutOrNull(downloadTimeoutMs) {
                if (client.checkStatus() == FeatureStatus.DOWNLOADABLE) {
                    client.download()
                }
                client.checkStatus() == FeatureStatus.AVAILABLE
            }
            if (prepared == null) {
                recordDetail("prepare: timeout after ${downloadTimeoutMs}ms")
            }
            prepared == true
        } catch (e: Exception) {
            recordError("prepare", e)
            false
        }
    }

    override suspend fun generateReflection(input: AdvisorInput): AdvisorOutput = withContext(Dispatchers.IO) {
        val status = checkStatusOrNull()
        val backendStatus = status.toBackendStatus()
        if (input.motionState == MotionState.RECENT_MOVEMENT) {
            return@withContext fallback.generateReflection(input).copy(backendStatus = backendStatus)
        }
        when (status) {
            FeatureStatus.AVAILABLE -> {
                val generated = generateWithRetry(buildPrompt(input))
                if (generated != null) {
                    return@withContext AdvisorOutput(generated, true, AiBackendStatus.GEMINI_NANO_AVAILABLE)
                }
                fallback.generateReflection(input).copy(backendStatus = backendStatus)
            }
            FeatureStatus.DOWNLOADABLE ->
                fallback.generateReflection(input).copy(backendStatus = backendStatus)
            FeatureStatus.UNAVAILABLE ->
                fallback.generateReflection(input).copy(backendStatus = backendStatus)
            null -> {
                // probe: 状態確認が取れない端末でも、生成が通れば利用可として扱う。
                val generated = generateWithRetry(buildPrompt(input))
                if (generated != null) {
                    AdvisorOutput(generated, true, AiBackendStatus.GEMINI_NANO_AVAILABLE)
                } else {
                    fallback.generateReflection(input).copy(backendStatus = AiBackendStatus.FALLBACK_ONLY)
                }
            }
            else -> fallback.generateReflection(input).copy(backendStatus = backendStatus)
        }
    }

    /** 生成を試す。例外は1回だけ再試行し、空応答は失敗として診断に残す。 */
    private suspend fun generateWithRetry(prompt: String): String? {
        var lastFailureWasException = false
        repeat(2) { attempt ->
            try {
                val text = withTimeoutOrNull(generateTimeoutMs) { client.generate(prompt) }
                if (text == null) {
                    recordDetail("generate: timeout or empty after ${generateTimeoutMs}ms")
                    lastFailureWasException = true
                } else if (text.isBlank()) {
                    lastErrorDetail = "generate: empty response".take(300)
                    return null
                } else {
                    return splitAdviceLead(text).first
                }
            } catch (e: Exception) {
                recordError("generate", e)
                lastFailureWasException = true
            }
            if (attempt == 0 && lastFailureWasException) {
                delay(retryDelayMs)
            }
        }
        return null
    }

    override suspend fun verifyGeneration(): AiVerifyResult = withContext(Dispatchers.IO) {
        val status = checkStatusOrNull()
        val backendStatus = status.toBackendStatus()
        if (status == FeatureStatus.DOWNLOADABLE || status == FeatureStatus.UNAVAILABLE) {
            return@withContext AiVerifyResult(false, backendStatus, lastErrorDetail)
        }
        val sample = AdvisorInput(
            omamoriState = OmamoriState.CALM,
            currentBpm = 62,
            restingBaselineBpm = 65,
            motionState = MotionState.STILL_CONFIRMED,
            todayElevatedCount = 0,
            todayBreathingCount = 1,
            lastBreathingDeltaBpm = -3
        )
        val generated = generateWithRetry(buildPrompt(sample))
        if (generated != null) {
            AiVerifyResult(true, AiBackendStatus.GEMINI_NANO_AVAILABLE, null)
        } else {
            AiVerifyResult(false, backendStatus, lastErrorDetail)
        }
    }

    private fun buildPrompt(input: AdvisorInput): String {
        val delta = input.currentBpm?.let { it - input.restingBaselineBpm }
        val stateMeaningJa = when (input.omamoriState) {
            OmamoriState.CALM -> "落ち着いている（平常時ペース）"
            OmamoriState.ELEVATED_AT_REST -> "3分以上静止中なのに普段より心拍が高め"
            OmamoriState.BREATHING -> "深呼吸ガイド中"
            OmamoriState.RESTING -> "装着・計測待機中"
        }
        val breathDeltaJa = input.lastBreathingDeltaBpm?.let {
            if (it < 0) "直近の深呼吸で心拍が ${-it} bpm 低下" else "直近の深呼吸完了（変化: +$it bpm）"
        } ?: "直近の深呼吸前後比較なし"

        return if (input.isJapanese) {
            """
            あなたは「お守りペット」という穏やかなセルフケアアプリの相棒です。
            以下の実測データだけに基づき、不安や緊張を和らげる優しい日本語のひとことを、1文・40字以内で返してください。
            医療診断や危険を煽る表現、データにない憶測、前置きや絵文字は禁止です。
            - 状態: $stateMeaningJa
            - 現在心拍: ${input.currentBpm ?: "未計測"} bpm（平常時目安: ${input.restingBaselineBpm} bpm、差分: ${delta ?: "不明"}）
            - 動作状態: ${input.motionState.name}
            - 本日の静止中心拍上昇回数: ${input.todayElevatedCount} 回
            - 本日の深呼吸回数: ${input.todayBreathingCount} 回（$breathDeltaJa）
            """.trimIndent()
        } else {
            """
            You are Omamori Pet, a gentle wellness companion.
            Based ONLY on these real measurements, reply with ONE short calm sentence (at most 20 words) to reassure the user.
            Never diagnose, never alarm, never speculate beyond the numbers, and add no preamble or emoji.
            - State: ${input.omamoriState.name}
            - Current HR: ${input.currentBpm ?: "N/A"} bpm (Resting baseline: ${input.restingBaselineBpm} bpm, Delta: ${delta ?: "N/A"})
            - Motion: ${input.motionState.name}
            - Elevated-at-rest notices today: ${input.todayElevatedCount}
            - Breathing sessions today: ${input.todayBreathingCount} (Last delta: ${input.lastBreathingDeltaBpm ?: "N/A"})
            """.trimIndent()
        }
    }

    override fun close() {
        client.close()
    }
}

/**
 * 本文を「先頭の 1 文」と「続き」に分ける。短い本文（和文 40 字・欧文 80 字以内）や
 * 1 文だけの本文は分けない。続きがなければ第 2 要素は null。
 * 上限を超えても終端記号がない長い 1 文は、文の途中で切らずそのまま返す。
 * 表示（「もっと読む」）と、Gemini Nano の出力の切り詰め（[GeminiNanoAdvisorEngine]）で同じ基準を使う。
 */
internal fun splitAdviceLead(text: String): Pair<String, String?> {
    val trimmed = text.trim()
    val hasCjk = trimmed.any { it.code > 0x2E7F }
    val limit = if (hasCjk) 40 else 80
    if (trimmed.length <= limit) return trimmed to null
    var cut = -1
    for (i in trimmed.indices) {
        val c = trimmed[i]
        val isTerminator = when (c) {
            '。', '！', '？' -> true
            '.', '!', '?' -> i + 1 >= trimmed.length || trimmed[i + 1].isWhitespace()
            else -> false
        }
        if (isTerminator) {
            cut = i
            break
        }
    }
    // 終端記号の直後の閉じ括弧・引用符は文に含める（「…です。」）。
    while (cut < trimmed.lastIndex && trimmed[cut + 1] in "」』）)”\"'") cut++
    if (cut < 0 || cut >= trimmed.lastIndex) return trimmed to null
    val lead = trimmed.substring(0, cut + 1).trim()
    val rest = trimmed.substring(cut + 1).trim()
    return if (rest.isEmpty()) trimmed to null else lead to rest
}
