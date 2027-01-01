package com.ai.assistance.operit.data.preferences

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 支持的 AI 语音条服务商。 */
enum class AiVoiceProvider(val label: String, val defaultHost: String, val defaultModel: String) {
    MINIMAX("MiniMax", "api.minimaxi.com", "speech-2.8-hd"),
    ELEVENLABS("ElevenLabs", "api.elevenlabs.io", "eleven_multilingual_v2"),
    MOSS("MOSS", "api.mosi.cn", "moss-tts"),
    FISH_AUDIO("Fish Audio", "api.fish.audio", "s3-pro"),
    CUSTOM_HTTP("自定义 HTTP", "自定义填写", ""),
}

/** 一个命名音色：名字 + 服务商 + API Key + 音色 ID + 模型。 */
@Serializable
data class AiVoiceTone(
    val id: String,
    val name: String,
    val provider: String = "",
    val apiKey: String = "",
    val voiceId: String = "",
    val model: String = "",
)

@Serializable
data class AiVoiceToneData(
    val tones: List<AiVoiceTone> = emptyList(),
    val defaultToneId: String? = null,
    /** 角色卡稳定 ID → 音色 ID。没绑定的角色跟随默认音色。 */
    val roleBindings: Map<String, String> = emptyMap(),
)

/**
 * AI 语音条的命名音色与角色音色绑定。
 *
 * 按角色卡的稳定 ID 绑定，不按显示名匹配（改名不会把绑定弄丢），也不在角色里保存密钥：
 * 音色只存「服务商 / 音色 ID / 模型」，密钥始终用当前 TTS 配置那一个。
 */
class AiVoiceToneStore private constructor(private val context: Context) {
    // —— 服务商级别 API Key 持久化 ——
    private val providerPrefs by lazy {
        context.getSharedPreferences("ai_voice_provider_keys", Context.MODE_PRIVATE)
    }

    /** 读取某服务商的全局 API Key */
    fun getProviderApiKey(provider: AiVoiceProvider): String {
        return providerPrefs.getString(provider.name, "") ?: ""
    }

    /** 保存某服务商的全局 API Key */
    fun setProviderApiKey(provider: AiVoiceProvider, apiKey: String) {
        providerPrefs.edit().putString(provider.name, apiKey.trim()).apply()
    }

    companion object {
        private const val PREFS_NAME = "ai_voice_tone_prefs"
        private const val KEY_DATA = "data"
        private val json = Json { ignoreUnknownKeys = true }

        @Volatile private var instance: AiVoiceToneStore? = null

        fun getInstance(context: Context): AiVoiceToneStore =
            instance ?: synchronized(this) {
                instance ?: AiVoiceToneStore(context.applicationContext).also { instance = it }
            }
    }

    var data: AiVoiceToneData by mutableStateOf(load())
        private set

    private fun load(): AiVoiceToneData {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_DATA, null)
        if (raw.isNullOrBlank()) return AiVoiceToneData()
        return runCatching { json.decodeFromString<AiVoiceToneData>(raw) }.getOrElse { AiVoiceToneData() }
    }

    private fun save(next: AiVoiceToneData) {
        data = next
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DATA, json.encodeToString(next))
            .apply()
    }

    fun addTone(name: String, provider: String, apiKey: String, voiceId: String, model: String): AiVoiceTone {
        val tone = AiVoiceTone(
            id = java.util.UUID.randomUUID().toString(),
            name = name.trim(),
            provider = provider.trim(),
            apiKey = apiKey.trim(),
            voiceId = voiceId.trim(),
            model = model.trim(),
        )
        val next = data.copy(tones = data.tones + tone)
        save(next)
        return tone
    }

    fun removeTone(id: String) {
        val next = data.copy(
            tones = data.tones.filterNot { it.id == id },
            defaultToneId = if (data.defaultToneId == id) null else data.defaultToneId,
            roleBindings = data.roleBindings.filterValues { it != id },
        )
        save(next)
    }

    fun setDefaultTone(id: String?) {
        save(data.copy(defaultToneId = id))
    }

    /** id 为 null/空表示「跟随默认」（删掉绑定）。 */
    fun setRoleBinding(cardId: String, toneId: String?) {
        val next = data.roleBindings.toMutableMap()
        if (toneId.isNullOrBlank()) next.remove(cardId) else next[cardId] = toneId
        save(data.copy(roleBindings = next))
    }

    fun toneById(id: String?): AiVoiceTone? =
        if (id.isNullOrBlank()) null else data.tones.firstOrNull { it.id == id }

    /** 某张角色卡该用哪个音色：绑定优先，没绑就跟随默认；都没有时为 null。 */
    fun toneForCard(cardId: String?): AiVoiceTone? {
        val bound = cardId?.let { data.roleBindings[it] }
        return toneById(bound) ?: toneById(data.defaultToneId)
    }
}
