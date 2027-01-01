package com.ai.assistance.operit.core.chat.voice

import android.content.Context
import com.ai.assistance.operit.api.voice.VoiceServiceFactory
import com.ai.assistance.operit.api.voice.VoiceService
import com.ai.assistance.operit.api.voice.HttpVoiceProvider
import com.ai.assistance.operit.api.voice.MiniMaxVoiceProvider
import com.ai.assistance.operit.api.voice.MimoVoiceProvider
import com.ai.assistance.operit.api.voice.DoubaoVoiceProvider
import com.ai.assistance.operit.data.preferences.AiVoiceProvider
import com.ai.assistance.operit.data.preferences.AiVoiceTone
import com.ai.assistance.operit.data.preferences.SpeechServicesPreferences
import com.ai.assistance.operit.data.preferences.AiVoiceBarPreferences
import com.ai.assistance.operit.data.preferences.AiVoiceToneStore
import com.ai.assistance.operit.util.AppLogger
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * 把一段文字合成成语音文件，供 AI 语音条播放。
 *
 * 只做「文字 → 本地文件」：合成完存到 filesDir/ai_voice/，按「文字 + 音色」哈希缓存，
 * 同一句不重复请求。播放交给聊天页共用的 VoicePlaybackController。
 */
object AiVoiceSynthesizer {
    private const val TAG = "AiVoiceSynthesizer"
    private val cache = ConcurrentHashMap<String, File>()

    /** 没有开启开关时返回 null，调用方直接不画语音条。 */
    suspend fun audioFor(context: Context, text: String, cardId: String? = null): File? {
        if (text.isBlank()) return null
        if (!AiVoiceBarPreferences.isEnabled(context)) return null
        val tone = AiVoiceToneStore.getInstance(context).toneForCard(cardId)
        val voice = tone?.voiceId.orEmpty().trim()
        val model = tone?.model.orEmpty().trim()
        val key = hashKey(text + "|" + voice + "|" + model)
        cache[key]?.takeIf { it.isFile && it.length() > 0L }?.let { return it }
        return try {
            val dir = File(context.applicationContext.filesDir, "ai_voice").apply { mkdirs() }
            val target = File(dir, "$key.mp3")
            if (target.isFile && target.length() > 0L) {
                cache[key] = target
                return target
            }
            val extra = linkedMapOf<String, String>()
            if (voice.isNotBlank()) extra["voice"] = voice
            if (model.isNotBlank()) extra["model"] = model
            // 有独立 apiKey 的音色用自己的服务实例合成，没有时退回全局 TTS
            val service = if (tone != null && tone.provider.isNotBlank()) {
                createServiceForTone(context, tone)
            } else {
                VoiceServiceFactory.getInstance(context.applicationContext)
            }
            val temp = service.synthesizeToFile(text, extra)
            if (temp == null || !temp.isFile || temp.length() == 0L) {
                AppLogger.w(TAG, "TTS 引擎不支持合成到文件或合成结果为空")
                return null
            }
            temp.copyTo(target, overwrite = true)
            runCatching { temp.delete() }
            cache[key] = target
            target
        } catch (error: Throwable) {
            AppLogger.w(TAG, "AI 语音条合成失败: ${error.message}", error)
            null
        }
    }

    /**
     * 按音色的服务商和 Key 创建一个临时 VoiceService 实例。
     * 只用于 synthesizeToFile，不走全局单例，不影响正在播放的 TTS。
     */
    private suspend fun createServiceForTone(context: Context, tone: AiVoiceTone): VoiceService {
        val appCtx = context.applicationContext
        val provider = runCatching { AiVoiceProvider.valueOf(tone.provider) }.getOrNull()
        // apiKey 优先用音色自带的，没有则取服务商全局 Key
        val toneStore = com.ai.assistance.operit.data.preferences.AiVoiceToneStore.getInstance(appCtx)
        val resolvedApiKey = tone.apiKey.ifBlank {
            provider?.let { toneStore.getProviderApiKey(it) } ?: ""
        }
        val config = SpeechServicesPreferences.TtsHttpConfig(
            urlTemplate = "",
            apiKey = resolvedApiKey,
            headers = emptyMap(),
            voiceId = tone.voiceId,
            modelName = tone.model,
        )
        val svc: VoiceService = when (provider) {
            AiVoiceProvider.MINIMAX -> MiniMaxVoiceProvider(appCtx, config)
            else -> {
                // 其他服务商暂时退回全局 TTS
                VoiceServiceFactory.getInstance(appCtx)
            }
        }
        svc.initialize()
        return svc
    }

    private fun hashKey(text: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
