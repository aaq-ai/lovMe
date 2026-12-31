package com.ai.assistance.operit.core.chat.voice

import android.content.Context
import com.ai.assistance.operit.api.voice.VoiceServiceFactory
import com.ai.assistance.operit.data.preferences.AiVoiceBarPreferences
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
    suspend fun audioFor(context: Context, text: String): File? {
        if (text.isBlank()) return null
        if (!AiVoiceBarPreferences.isEnabled(context)) return null
        val key = hashKey(text)
        cache[key]?.takeIf { it.isFile && it.length() > 0L }?.let { return it }
        return try {
            val dir = File(context.applicationContext.filesDir, "ai_voice").apply { mkdirs() }
            val target = File(dir, "$key.mp3")
            if (target.isFile && target.length() > 0L) {
                cache[key] = target
                return target
            }
            val service = VoiceServiceFactory.getInstance(context.applicationContext)
            val temp = service.synthesizeToFile(text)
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

    private fun hashKey(text: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
