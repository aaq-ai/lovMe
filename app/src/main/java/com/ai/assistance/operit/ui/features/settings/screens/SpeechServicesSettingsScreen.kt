package com.ai.assistance.operit.ui.features.settings.screens

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Divider
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ai.assistance.operit.R
import com.ai.assistance.operit.api.speech.SpeechServiceFactory
import com.ai.assistance.operit.api.voice.HttpTtsResponsePipelineStep
import com.ai.assistance.operit.api.voice.VoiceServiceFactory
import com.ai.assistance.operit.data.preferences.SpeechServiceProfilesPreferences
import com.ai.assistance.operit.data.preferences.AiVoiceBarPreferences
import com.ai.assistance.operit.data.preferences.AiVoiceToneStore
import com.ai.assistance.operit.data.preferences.SpeechServicesPreferences
import com.ai.assistance.operit.util.AppLogger
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import androidx.compose.foundation.layout.Arrangement
import com.ai.assistance.operit.data.model.ApiProviderType
import com.ai.assistance.operit.data.model.ModelOption
import com.ai.assistance.operit.ui.components.CustomScaffold
import com.ai.assistance.operit.api.voice.SiliconFlowVoiceProvider
import com.ai.assistance.operit.api.voice.MimoVoiceProvider
import com.ai.assistance.operit.api.voice.DoubaoVoiceProvider
import com.ai.assistance.operit.api.voice.OpenAIRealtimeVoiceProvider
import com.ai.assistance.operit.api.voice.OpenAIVoiceProvider
import com.ai.assistance.operit.api.voice.SimpleVoiceProvider
import com.ai.assistance.operit.api.voice.VoiceListFetcher
import com.ai.assistance.operit.api.voice.VoiceService
import com.ai.assistance.operit.api.chat.llmprovider.ModelListFetcher
import androidx.compose.runtime.LaunchedEffect

@SuppressLint("LocalContextGetResourceValueCall")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeechServicesSettingsScreen(
    onBackPressed: () -> Unit,
    onNavigateToTextToSpeech: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profilePrefs = remember { SpeechServiceProfilesPreferences(context) }
    val ttsProfiles by profilePrefs.ttsProfilesFlow.collectAsState(initial = emptyList())
    val sttProfiles by profilePrefs.sttProfilesFlow.collectAsState(initial = emptyList())
    val currentTtsProfile by profilePrefs.currentTtsProfileOrNullFlow.collectAsState(initial = null)
    val currentSttProfile by profilePrefs.currentSttProfileOrNullFlow.collectAsState(initial = null)
    if (currentTtsProfile == null || currentSttProfile == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val activeTtsProfile = checkNotNull(currentTtsProfile)
    val activeSttProfile = checkNotNull(currentSttProfile)
    val currentTtsProfileId = activeTtsProfile.id
    val currentSttProfileId = activeSttProfile.id
    var showCreateTtsProfileDialog by remember { mutableStateOf(false) }
    var showCreateSttProfileDialog by remember { mutableStateOf(false) }
    var showRenameTtsProfileDialog by remember { mutableStateOf(false) }
    var showRenameSttProfileDialog by remember { mutableStateOf(false) }
    var renameTtsProfileName by remember { mutableStateOf("") }
    var renameSttProfileName by remember { mutableStateOf("") }
    var ttsProfilePendingDeletionId by remember { mutableStateOf<String?>(null) }
    var sttProfilePendingDeletionId by remember { mutableStateOf<String?>(null) }
    var ttsProfileError by remember { mutableStateOf<String?>(null) }
    var sttProfileError by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTabIndex by remember { mutableStateOf(0) }
    var ttsCleanerExpanded by remember { mutableStateOf(false) }
    var ttsHttpAdvancedExpanded by remember { mutableStateOf(false) }
    var aiVoiceExpanded by remember { mutableStateOf(false) }
    var aiVoiceEnabled by remember { mutableStateOf(AiVoiceBarPreferences.isEnabled(context)) }
    val toneStore = remember { AiVoiceToneStore.getInstance(context) }
    var characterCards by remember { mutableStateOf<List<com.ai.assistance.operit.data.model.CharacterCard>>(emptyList()) }
    var showAddToneDialog by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        characterCards =
            runCatching {
                com.ai.assistance.operit.data.preferences.CharacterCardManager
                    .getInstance(context)
                    .getAllCharacterCards()
            }.getOrElse { emptyList() }
    }

    LaunchedEffect(ttsProfileError, sttProfileError) {
        val message = ttsProfileError ?: sttProfileError
        if (message != null) {
            snackbarHostState.showSnackbar(message)
        }
    }

    // --- State for TTS Settings ---
    val ttsServiceType = activeTtsProfile.serviceType
    val httpConfig = activeTtsProfile.httpConfig
    val vitsConfig = activeTtsProfile.vitsConfig
    val ttsCleanerRegexs = activeTtsProfile.cleanerRegexs
    val ttsSpeechRate = activeTtsProfile.speechRate
    val ttsPitch = activeTtsProfile.pitch

    var ttsServiceTypeInput by remember(ttsServiceType) { mutableStateOf(ttsServiceType) }
    var ttsUrlTemplateInput by remember(httpConfig) { mutableStateOf(httpConfig.urlTemplate) }
    var ttsApiKeyInput by remember(httpConfig) { mutableStateOf(httpConfig.apiKey) }
    var ttsHeadersInput by remember(httpConfig) { mutableStateOf(Json.encodeToString(httpConfig.headers)) }
    var ttsHttpMethodInput by remember(httpConfig) { mutableStateOf(httpConfig.httpMethod) }
    var ttsRequestBodyInput by remember(httpConfig) { mutableStateOf(httpConfig.requestBody) }
    var ttsContentTypeInput by remember(httpConfig) { mutableStateOf(httpConfig.contentType) }
    var ttsLocaleTagInput by remember(httpConfig) { mutableStateOf(httpConfig.localeTag) }
    var ttsVoiceIdInput by remember(httpConfig) { mutableStateOf(httpConfig.voiceId) }
    var ttsModelNameInput by remember(httpConfig) { mutableStateOf(httpConfig.modelName) }
    var ttsResponsePipelineInput by remember(httpConfig) {
        mutableStateOf(HttpTtsResponsePipelineStep.encodeList(httpConfig.responsePipeline))
    }
    var vitsPackagePathInput by remember(vitsConfig) { mutableStateOf(vitsConfig.packagePath) }
    var vitsSpeakerIdInput by remember(vitsConfig) { mutableStateOf(vitsConfig.speakerId) }
    var vitsOptionsInput by remember(vitsConfig) { mutableStateOf(Json.encodeToString(vitsConfig.options)) }
    var ttsSpeechRateInput by remember(ttsSpeechRate) { mutableStateOf(ttsSpeechRate) }
    var ttsPitchInput by remember(ttsPitch) { mutableStateOf(ttsPitch) }
    var ttsHeadersJsonError by remember { mutableStateOf<String?>(null) }
    var ttsResponsePipelineJsonError by remember { mutableStateOf<String?>(null) }
    var vitsOptionsJsonError by remember { mutableStateOf<String?>(null) }
    var httpMethodDropdownExpanded by remember { mutableStateOf(false) }
    val ttsCleanerRegexsState = remember { mutableStateListOf<String>() }
    val hasHttpTtsJsonError = ttsHeadersJsonError != null || ttsResponsePipelineJsonError != null
    val hasVitsTtsJsonError = vitsOptionsJsonError != null
    var simpleTtsVoices by remember { mutableStateOf<List<VoiceService.Voice>>(emptyList()) }
    var simpleTtsVoicesLoading by remember { mutableStateOf(false) }
    var simpleTtsVoicesError by remember { mutableStateOf<String?>(null) }
    var simpleTtsLocaleExpanded by remember { mutableStateOf(false) }
    var simpleTtsShowVoiceDialog by remember { mutableStateOf(false) }

    // --- State for STT Settings ---
    val sttServiceType = activeSttProfile.serviceType
    val sttHttpConfig = activeSttProfile.httpConfig
    var sttServiceTypeInput by remember(sttServiceType) { mutableStateOf(sttServiceType) }

    var sttEndpointUrlInput by remember(sttHttpConfig) { mutableStateOf(sttHttpConfig.endpointUrl) }
    var sttApiKeyInput by remember(sttHttpConfig) { mutableStateOf(sttHttpConfig.apiKey) }
    var sttModelNameInput by remember(sttHttpConfig) { mutableStateOf(sttHttpConfig.modelName) }

    // 同步 DataStore 的数据到 State
    LaunchedEffect(ttsCleanerRegexs) {
        if (ttsCleanerRegexs != ttsCleanerRegexsState.toList()) {
            ttsCleanerRegexsState.clear()
            ttsCleanerRegexsState.addAll(ttsCleanerRegexs)
        }
    }

    val hasPendingChanges =
        ttsServiceTypeInput != ttsServiceType ||
            ttsUrlTemplateInput != httpConfig.urlTemplate ||
            ttsApiKeyInput != httpConfig.apiKey ||
            ttsHeadersInput != Json.encodeToString(httpConfig.headers) ||
            ttsHttpMethodInput != httpConfig.httpMethod ||
            ttsRequestBodyInput != httpConfig.requestBody ||
            ttsContentTypeInput != httpConfig.contentType ||
            ttsLocaleTagInput != httpConfig.localeTag ||
            ttsVoiceIdInput != httpConfig.voiceId ||
            ttsModelNameInput != httpConfig.modelName ||
            ttsResponsePipelineInput != HttpTtsResponsePipelineStep.encodeList(httpConfig.responsePipeline) ||
            vitsPackagePathInput != vitsConfig.packagePath ||
            vitsSpeakerIdInput != vitsConfig.speakerId ||
            vitsOptionsInput != Json.encodeToString(vitsConfig.options) ||
            ttsCleanerRegexsState.toList() != ttsCleanerRegexs ||
            ttsSpeechRateInput != ttsSpeechRate ||
            ttsPitchInput != ttsPitch ||
            sttServiceTypeInput != sttServiceType ||
            sttEndpointUrlInput != sttHttpConfig.endpointUrl ||
            sttApiKeyInput != sttHttpConfig.apiKey ||
            sttModelNameInput != sttHttpConfig.modelName

    LaunchedEffect(
        ttsServiceTypeInput,
        ttsUrlTemplateInput,
        ttsApiKeyInput,
        ttsHeadersInput,
        ttsHttpMethodInput,
        ttsRequestBodyInput,
        ttsContentTypeInput,
        ttsLocaleTagInput,
        ttsVoiceIdInput,
        ttsModelNameInput,
        ttsResponsePipelineInput,
        vitsPackagePathInput,
        vitsSpeakerIdInput,
        vitsOptionsInput,
        ttsSpeechRateInput,
        ttsPitchInput,
        ttsCleanerRegexsState.toList(),
        sttServiceTypeInput,
        sttEndpointUrlInput,
        sttApiKeyInput,
        sttModelNameInput,
        currentTtsProfileId,
        currentSttProfileId,
    ) {
        if (!hasPendingChanges) return@LaunchedEffect
        if (ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.HTTP_TTS && hasHttpTtsJsonError) return@LaunchedEffect
        if (ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.VITS_TTS && hasVitsTtsJsonError) return@LaunchedEffect

        kotlinx.coroutines.delay(500)

        if (!hasPendingChanges) return@LaunchedEffect
        if (ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.HTTP_TTS && hasHttpTtsJsonError) return@LaunchedEffect
        if (ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.VITS_TTS && hasVitsTtsJsonError) return@LaunchedEffect

        val headers = if (ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.HTTP_TTS) {
            if (ttsHeadersInput.isBlank()) {
                emptyMap()
            } else {
                try {
                    Json.decodeFromString<Map<String, String>>(ttsHeadersInput)
                } catch (_: Exception) {
                    return@LaunchedEffect
                }
            }
        } else {
            emptyMap()
        }

        val responsePipeline =
            if (ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.HTTP_TTS) {
                try {
                    HttpTtsResponsePipelineStep.parseList(ttsResponsePipelineInput)
                } catch (_: Exception) {
                    return@LaunchedEffect
                }
            } else {
                httpConfig.responsePipeline
            }

        val vitsOptions =
            if (ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.VITS_TTS) {
                if (vitsOptionsInput.isBlank()) {
                    emptyMap()
                } else {
                    try {
                        Json.decodeFromString<Map<String, String>>(vitsOptionsInput)
                    } catch (_: Exception) {
                        return@LaunchedEffect
                    }
                }
            } else {
                vitsConfig.options
            }

        val httpConfigData = SpeechServicesPreferences.TtsHttpConfig(
            urlTemplate = ttsUrlTemplateInput,
            apiKey = ttsApiKeyInput,
            headers = headers,
            httpMethod = ttsHttpMethodInput,
            requestBody = ttsRequestBodyInput,
            contentType = ttsContentTypeInput,
            localeTag = ttsLocaleTagInput,
            voiceId = ttsVoiceIdInput,
            modelName = ttsModelNameInput,
            responsePipeline = responsePipeline
        )

        val vitsConfigData = SpeechServicesPreferences.VitsTtsPackageConfig(
            packagePath = vitsPackagePathInput,
            speakerId = vitsSpeakerIdInput,
            options = vitsOptions
        )

        val sttHttpConfigData = SpeechServicesPreferences.SttHttpConfig(
            endpointUrl = sttEndpointUrlInput,
            apiKey = sttApiKeyInput,
            modelName = sttModelNameInput,
        )

        try {
            profilePrefs.updateTtsProfile(
                activeTtsProfile.copy(
                    serviceType = ttsServiceTypeInput,
                    httpConfig = httpConfigData,
                    vitsConfig = vitsConfigData,
                    cleanerRegexs = ttsCleanerRegexsState.toList(),
                    speechRate = ttsSpeechRateInput,
                    pitch = ttsPitchInput,
                ),
            )

            profilePrefs.updateSttProfile(
                activeSttProfile.copy(
                    serviceType = sttServiceTypeInput,
                    httpConfig = sttHttpConfigData,
                ),
            )

            VoiceServiceFactory.resetInstance()
            SpeechServiceFactory.resetInstance()
        } catch (error: Exception) {
            AppLogger.e("SpeechServicesSettings", "Failed to save speech service profile", error)
            val message = error.message ?: "Failed to save speech service profile"
            ttsProfileError = message
            sttProfileError = message
        }
    }

    LaunchedEffect(ttsServiceTypeInput) {
        if (ttsServiceTypeInput != VoiceServiceFactory.VoiceServiceType.SIMPLE_TTS) return@LaunchedEffect
        simpleTtsVoicesLoading = true
        simpleTtsVoicesError = null
        var provider: SimpleVoiceProvider? = null
        try {
            provider = SimpleVoiceProvider(
                context = context.applicationContext,
                initialLocaleTag = ttsLocaleTagInput,
                initialVoiceId = ttsVoiceIdInput
            )
            simpleTtsVoices = provider.getAvailableVoices()
        } catch (e: Exception) {
            simpleTtsVoices = emptyList()
            simpleTtsVoicesError = e.message
        } finally {
            provider?.shutdown()
            simpleTtsVoicesLoading = false
        }
    }

    val simpleTtsLocaleOptions = remember(simpleTtsVoices) {
        simpleTtsVoices
            .map { it.locale.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    val simpleTtsSelectedVoice = remember(simpleTtsVoices, ttsVoiceIdInput) {
        simpleTtsVoices.firstOrNull { it.id == ttsVoiceIdInput }
    }
    val simpleTtsFilteredVoices = remember(simpleTtsVoices, ttsLocaleTagInput) {
        if (ttsLocaleTagInput.isBlank()) {
            simpleTtsVoices
        } else {
            simpleTtsVoices.filter { it.locale.equals(ttsLocaleTagInput, ignoreCase = true) }
                .ifEmpty { simpleTtsVoices }
        }
    }


    CustomScaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { paddingValues ->
        Box(modifier = Modifier
            .padding(paddingValues)
            .fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                // 语音消息转写：两项 tab 之上，TTS/STT 都看得到。
                item(key = "voice-message-transcription") { VoiceTranscriptionSettingsCard() }

                item {
                    SpeechServicesModeTabs(
                        selectedTabIndex = selectedTabIndex,
                        onTabSelected = { selectedTabIndex = it },
                    )
                }

                item {
                    SpeechProfileManagementBar(
                        selectedTabIndex = selectedTabIndex,
                        ttsProfiles = ttsProfiles.map { SpeechProfileOption(it.id, it.name) },
                        sttProfiles = sttProfiles.map { SpeechProfileOption(it.id, it.name) },
                        currentTtsProfileId = currentTtsProfileId,
                        currentSttProfileId = currentSttProfileId,
                        ttsProfileError = ttsProfileError,
                        sttProfileError = sttProfileError,
                        onCreateTts = { showCreateTtsProfileDialog = true },
                        onCreateStt = { showCreateSttProfileDialog = true },
                        onRenameTts = {
                            renameTtsProfileName = activeTtsProfile.name
                            showRenameTtsProfileDialog = true
                        },
                        onRenameStt = {
                            renameSttProfileName = activeSttProfile.name
                            showRenameSttProfileDialog = true
                        },
                        onSelectTts = { id ->
                            scope.launch {
                                try {
                                    profilePrefs.selectTtsProfile(id)
                                    VoiceServiceFactory.resetInstance()
                                    ttsProfileError = null
                                } catch (error: Exception) {
                                    AppLogger.e("SpeechServicesSettings", "Failed to select TTS profile", error)
                                    ttsProfileError = error.message
                                }
                            }
                        },
                        onSelectStt = { id ->
                            scope.launch {
                                try {
                                    profilePrefs.selectSttProfile(id)
                                    SpeechServiceFactory.resetInstance()
                                    sttProfileError = null
                                } catch (error: Exception) {
                                    AppLogger.e("SpeechServicesSettings", "Failed to select STT profile", error)
                                    sttProfileError = error.message
                                }
                            }
                        },
                        onDeleteTts = { id -> ttsProfilePendingDeletionId = id },
                        onDeleteStt = { id -> sttProfilePendingDeletionId = id },
                    )
                }

                if (selectedTabIndex == 0) item(key = "tts-settings") {
                // --- TTS Section ---
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {

                        Text(
                            text = stringResource(R.string.speech_services_service_type),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )

                        var ttsDropdownExpanded by remember { mutableStateOf(false) }

                        ExposedDropdownMenuBox(
                            expanded = ttsDropdownExpanded,
                            onExpandedChange = { ttsDropdownExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = when(ttsServiceTypeInput) {
                                    VoiceServiceFactory.VoiceServiceType.SIMPLE_TTS -> stringResource(R.string.speech_services_tts_type_simple)
                                    VoiceServiceFactory.VoiceServiceType.HTTP_TTS -> stringResource(R.string.speech_services_tts_type_http)
                                    VoiceServiceFactory.VoiceServiceType.OPENAI_WS_TTS -> stringResource(R.string.speech_services_tts_type_openai_ws)
                                    VoiceServiceFactory.VoiceServiceType.SILICONFLOW_TTS -> stringResource(R.string.speech_services_tts_type_siliconflow)
                                    VoiceServiceFactory.VoiceServiceType.MINIMAX_TTS -> stringResource(R.string.speech_services_tts_type_minimax)
                                    VoiceServiceFactory.VoiceServiceType.MIMO_TTS -> stringResource(R.string.speech_services_tts_type_mimo)
                                    VoiceServiceFactory.VoiceServiceType.DOUBAO_TTS -> stringResource(R.string.speech_services_tts_type_doubao)
                                    VoiceServiceFactory.VoiceServiceType.OPENAI_TTS -> stringResource(R.string.speech_services_tts_type_openai)
                                    VoiceServiceFactory.VoiceServiceType.VITS_TTS -> stringResource(R.string.speech_services_tts_type_vits)
                                },
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(stringResource(R.string.speech_services_tts_engine)) },
                                trailingIcon = { 
                                    Icon(Icons.Default.ArrowDropDown, stringResource(R.string.speech_services_dropdown_expand))
                                },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = ttsDropdownExpanded,
                                onDismissRequest = { ttsDropdownExpanded = false }
                            ) {
                                VoiceServiceFactory.VoiceServiceType.values().forEach { type ->
                                    DropdownMenuItem(
                                        text = { 
                                            Text(
                                                text = when(type) {
                                                    VoiceServiceFactory.VoiceServiceType.SIMPLE_TTS -> stringResource(R.string.speech_services_tts_type_simple)
                                                    VoiceServiceFactory.VoiceServiceType.HTTP_TTS -> stringResource(R.string.speech_services_tts_type_http)
                                                    VoiceServiceFactory.VoiceServiceType.OPENAI_WS_TTS -> stringResource(R.string.speech_services_tts_type_openai_ws)
                                                    VoiceServiceFactory.VoiceServiceType.SILICONFLOW_TTS -> stringResource(R.string.speech_services_tts_type_siliconflow)
                                                    VoiceServiceFactory.VoiceServiceType.MINIMAX_TTS -> stringResource(R.string.speech_services_tts_type_minimax)
                                                    VoiceServiceFactory.VoiceServiceType.MIMO_TTS -> stringResource(R.string.speech_services_tts_type_mimo)
                                                    VoiceServiceFactory.VoiceServiceType.DOUBAO_TTS -> stringResource(R.string.speech_services_tts_type_doubao)
                                                    VoiceServiceFactory.VoiceServiceType.OPENAI_TTS -> stringResource(R.string.speech_services_tts_type_openai)
                                                    VoiceServiceFactory.VoiceServiceType.VITS_TTS -> stringResource(R.string.speech_services_tts_type_vits)
                                                },
                                                fontWeight = if (ttsServiceTypeInput == type) FontWeight.Medium else FontWeight.Normal
                                            ) 
                                        },
                                        onClick = {
                                            ttsServiceTypeInput = type
                                            if (type == VoiceServiceFactory.VoiceServiceType.DOUBAO_TTS) {
                                                ttsUrlTemplateInput = DoubaoVoiceProvider.DEFAULT_ENDPOINT_URL
                                                ttsVoiceIdInput = DoubaoVoiceProvider.DEFAULT_VOICE_ID
                                                ttsContentTypeInput = "application/json"
                                            }
                                            ttsDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.speech_services_tts_speech_rate_value, ttsSpeechRateInput),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Slider(
                                    value = ttsSpeechRateInput,
                                    onValueChange = { ttsSpeechRateInput = it },
                                    valueRange = 0.5f..2.0f,
                                    steps = 5,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.speech_services_tts_pitch_value, ttsPitchInput),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Slider(
                                    value = ttsPitchInput,
                                    onValueChange = { ttsPitchInput = it },
                                    valueRange = 0.5f..2.0f,
                                    steps = 5,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        AnimatedVisibility(visible = ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.SIMPLE_TTS) {
                            Column {
                                Text(
                                    text = stringResource(R.string.speech_services_simple_tts_settings),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = stringResource(R.string.speech_services_simple_tts_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                ExposedDropdownMenuBox(
                                    expanded = simpleTtsLocaleExpanded,
                                    onExpandedChange = { simpleTtsLocaleExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = if (ttsLocaleTagInput.isBlank()) {
                                            stringResource(R.string.speech_services_simple_tts_locale_follow_system)
                                        } else {
                                            ttsLocaleTagInput
                                        },
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text(stringResource(R.string.speech_services_simple_tts_locale)) },
                                        trailingIcon = {
                                            Icon(
                                                Icons.Default.ArrowDropDown,
                                                contentDescription = stringResource(R.string.speech_services_dropdown_expand)
                                            )
                                        },
                                        modifier = Modifier.menuAnchor().fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = simpleTtsLocaleExpanded,
                                        onDismissRequest = { simpleTtsLocaleExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.speech_services_simple_tts_locale_follow_system)) },
                                            onClick = {
                                                ttsLocaleTagInput = ""
                                                simpleTtsLocaleExpanded = false
                                            }
                                        )
                                        simpleTtsLocaleOptions.forEach { localeTag ->
                                            DropdownMenuItem(
                                                text = { Text(localeTag) },
                                                onClick = {
                                                    ttsLocaleTagInput = localeTag
                                                    if (simpleTtsSelectedVoice?.locale?.equals(localeTag, ignoreCase = true) != true) {
                                                        ttsVoiceIdInput = ""
                                                    }
                                                    simpleTtsLocaleExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = simpleTtsSelectedVoice?.let { "${it.name} (${it.locale})" }
                                        ?: stringResource(R.string.speech_services_simple_tts_voice_default),
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text(stringResource(R.string.speech_services_simple_tts_voice)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    trailingIcon = {
                                        Row {
                                            if (ttsVoiceIdInput.isNotBlank()) {
                                                IconButton(onClick = { ttsVoiceIdInput = "" }) {
                                                    Icon(
                                                        imageVector = Icons.Default.Clear,
                                                        contentDescription = stringResource(R.string.speech_services_simple_tts_voice_clear)
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { simpleTtsShowVoiceDialog = true }) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                                    contentDescription = stringResource(R.string.speech_services_simple_tts_voice_select)
                                                )
                                            }
                                        }
                                    }
                                )

                                if (simpleTtsVoicesLoading) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.speech_services_simple_tts_loading),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                simpleTtsVoicesError?.let { msg ->
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { ttsCleanerExpanded = !ttsCleanerExpanded }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${stringResource(R.string.speech_services_tts_cleaner_title)} (${ttsCleanerRegexsState.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = stringResource(R.string.speech_services_tts_cleaner_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = if (ttsCleanerExpanded) {
                                    Icons.Default.KeyboardArrowUp
                                } else {
                                    Icons.Default.KeyboardArrowDown
                                },
                                contentDescription = stringResource(
                                    if (ttsCleanerExpanded) R.string.collapse else R.string.expand,
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        AnimatedVisibility(visible = ttsCleanerExpanded) {
                            Column {
                                ttsCleanerRegexsState.forEachIndexed { index, regex ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OutlinedTextField(
                                            value = regex,
                                            onValueChange = { ttsCleanerRegexsState[index] = it },
                                            placeholder = { Text(stringResource(R.string.speech_services_tts_cleaner_placeholder)) },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                        )
                                        IconButton(onClick = { ttsCleanerRegexsState.removeAt(index) }) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = stringResource(R.string.speech_services_tts_cleaner_delete),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TextButton(
                                        onClick = { ttsCleanerRegexsState.add("") },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.speech_services_tts_cleaner_add))
                                    }

                                    var showTemplateMenu by remember { mutableStateOf(false) }
                                    TextButton(
                                        onClick = { showTemplateMenu = true },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(stringResource(R.string.speech_services_tts_cleaner_template))
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                    }

                                    DropdownMenu(
                                        expanded = showTemplateMenu,
                                        onDismissRequest = { showTemplateMenu = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.speech_services_tts_cleaner_template_asterisk)) },
                                            onClick = {
                                                ttsCleanerRegexsState.add("\\*[^*]+\\*")
                                                showTemplateMenu = false
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.speech_services_tts_cleaner_template_double_asterisk)) },
                                            onClick = {
                                                ttsCleanerRegexsState.add("\\*\\*[^*]+\\*\\*")
                                                showTemplateMenu = false
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.speech_services_tts_cleaner_template_parenthesis)) },
                                            onClick = {
                                                ttsCleanerRegexsState.add("\\([^)]+\\)")
                                                showTemplateMenu = false
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.speech_services_tts_cleaner_template_chinese_parenthesis)) },
                                            onClick = {
                                                ttsCleanerRegexsState.add("（[^）]+）")
                                                showTemplateMenu = false
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.speech_services_tts_cleaner_template_xml)) },
                                            onClick = {
                                                ttsCleanerRegexsState.add("<[^>]+>")
                                                showTemplateMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        AnimatedVisibility(visible = ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.HTTP_TTS) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                Text(
                                    text = stringResource(R.string.speech_services_http_tts_config),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsUrlTemplateInput,
                                    onValueChange = { ttsUrlTemplateInput = it },
                                    label = { Text(stringResource(R.string.speech_services_http_url_template)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_http_url_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsApiKeyInput,
                                    onValueChange = { ttsApiKeyInput = it },
                                    label = { Text(stringResource(R.string.speech_services_http_api_key)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_http_api_key_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { ttsHttpAdvancedExpanded = !ttsHttpAdvancedExpanded }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.advanced_settings),
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = if (ttsHttpAdvancedExpanded) {
                                            Icons.Default.KeyboardArrowUp
                                        } else {
                                            Icons.Default.KeyboardArrowDown
                                        },
                                        contentDescription = stringResource(
                                            if (ttsHttpAdvancedExpanded) R.string.collapse else R.string.expand,
                                        ),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                AnimatedVisibility(visible = ttsHttpAdvancedExpanded) {
                                    Column {
                                        Spacer(modifier = Modifier.height(4.dp))

                                        OutlinedTextField(
                                            value = ttsHeadersInput,
                                            onValueChange = {
                                        ttsHeadersInput = it
                                        try {
                                            Json.decodeFromString<Map<String, String>>(it)
                                            ttsHeadersJsonError = null
                                        } catch (e: Exception) {
                                            if (it.isNotBlank() && it != "{}") {
                                                ttsHeadersJsonError = context.getString(R.string.speech_services_http_headers_error)
                                            } else {
                                                ttsHeadersJsonError = null
                                            }
                                        }
                                    },
                                            label = { Text(stringResource(R.string.speech_services_http_headers)) },
                                            placeholder = { Text(stringResource(R.string.speech_services_http_headers_placeholder)) },
                                            modifier = Modifier.fillMaxWidth(),
                                            minLines = 2,
                                            isError = ttsHeadersJsonError != null,
                                        )

                                if (ttsHeadersJsonError != null) {
                                    Text(
                                        text = ttsHeadersJsonError!!,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = ttsHttpMethodInput,
                                        onValueChange = { },
                                        label = { Text(stringResource(R.string.speech_services_http_method)) },
                                        readOnly = true,
                                        modifier = Modifier.weight(1f),
                                        trailingIcon = {
                                            DropdownMenu(
                                                expanded = httpMethodDropdownExpanded,
                                                onDismissRequest = { httpMethodDropdownExpanded = false }
                                            ) {
                                                listOf("GET", "POST").forEach { method ->
                                                    DropdownMenuItem(
                                                        text = { Text(method) },
                                                        onClick = {
                                                            ttsHttpMethodInput = method
                                                            httpMethodDropdownExpanded = false
                                                        }
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { httpMethodDropdownExpanded = true }) {
                                                Icon(Icons.Default.ArrowDropDown, stringResource(R.string.speech_services_http_method_select))
                                            }
                                        }
                                    )

                                    Spacer(modifier = Modifier.width(8.dp))

                                    OutlinedTextField(
                                        value = ttsContentTypeInput,
                                        onValueChange = { ttsContentTypeInput = it },
                                        label = { Text(stringResource(R.string.speech_services_http_content_type)) },
                                        placeholder = { Text(stringResource(R.string.speech_services_http_content_type_placeholder)) },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }

                                if (ttsHttpMethodInput == "POST") {
                                    Spacer(modifier = Modifier.height(8.dp))

                                    OutlinedTextField(
                                        value = ttsRequestBodyInput,
                                        onValueChange = { ttsRequestBodyInput = it },
                                        label = { Text(stringResource(R.string.speech_services_http_request_body)) },
                                        placeholder = { Text(stringResource(R.string.speech_services_http_request_body_placeholder)) },
                                        modifier = Modifier.fillMaxWidth(),
                                        minLines = 3
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsResponsePipelineInput,
                                    onValueChange = {
                                        ttsResponsePipelineInput = it
                                        try {
                                            HttpTtsResponsePipelineStep.parseList(it)
                                            ttsResponsePipelineJsonError = null
                                        } catch (e: Exception) {
                                            ttsResponsePipelineJsonError =
                                                if (it.isBlank() || it.trim() == "[]") {
                                                    null
                                                } else {
                                                    context.getString(R.string.speech_services_http_response_pipeline_error)
                                                }
                                        }
                                    },
                                    label = { Text(stringResource(R.string.speech_services_http_response_pipeline)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_http_response_pipeline_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 6,
                                    isError = ttsResponsePipelineJsonError != null,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_http_response_pipeline_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                if (ttsResponsePipelineJsonError != null) {
                                    Text(
                                        text = ttsResponsePipelineJsonError!!,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.VITS_TTS) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                Text(
                                    text = stringResource(R.string.speech_services_vits_config),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = vitsPackagePathInput,
                                    onValueChange = { vitsPackagePathInput = it },
                                    label = { Text(stringResource(R.string.speech_services_vits_package_path)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_vits_package_path_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_vits_package_path_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = vitsSpeakerIdInput,
                                    onValueChange = { vitsSpeakerIdInput = it },
                                    label = { Text(stringResource(R.string.speech_services_vits_speaker_id)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_vits_speaker_id_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_vits_speaker_id_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = vitsOptionsInput,
                                    onValueChange = {
                                        vitsOptionsInput = it
                                        try {
                                            if (it.isBlank()) {
                                                vitsOptionsJsonError = null
                                            } else {
                                                Json.decodeFromString<Map<String, String>>(it)
                                                vitsOptionsJsonError = null
                                            }
                                        } catch (_: Exception) {
                                            vitsOptionsJsonError = context.getString(R.string.speech_services_vits_options_error)
                                        }
                                    },
                                    label = { Text(stringResource(R.string.speech_services_vits_options)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_vits_options_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 5,
                                    isError = vitsOptionsJsonError != null,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_vits_options_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                if (vitsOptionsJsonError != null) {
                                    Text(
                                        text = vitsOptionsJsonError!!,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.SILICONFLOW_TTS) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                Text(
                                    text = stringResource(R.string.speech_services_siliconflow_config),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsApiKeyInput,
                                    onValueChange = { ttsApiKeyInput = it },
                                    label = { Text(stringResource(R.string.speech_services_siliconflow_api_key)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_siliconflow_api_key_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // 模型设置
                                Text(
                                    text = stringResource(R.string.speech_services_siliconflow_model_settings),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsModelNameInput,
                                    onValueChange = { ttsModelNameInput = it },
                                    label = { Text(stringResource(R.string.speech_services_siliconflow_model_name)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_siliconflow_model_name_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_siliconflow_model_name_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // 音色选择
                                var voiceDropdownExpanded by remember { mutableStateOf(false) }
                                val availableVoices = remember(context) { SiliconFlowVoiceProvider.getAvailableVoices(context) }
                                val selectedVoiceName = remember(ttsVoiceIdInput) {
                                    availableVoices.find { it.id == ttsVoiceIdInput }?.name ?: context.getString(R.string.speech_services_siliconflow_voice_custom)
                                }

                                Text(
                                    text = stringResource(R.string.speech_services_siliconflow_voice_settings),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // 预设音色选择下拉菜单
                                ExposedDropdownMenuBox(
                                    expanded = voiceDropdownExpanded,
                                    onExpandedChange = { voiceDropdownExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = selectedVoiceName,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text(stringResource(R.string.speech_services_siliconflow_voice_select)) },
                                        trailingIcon = {
                                            Icon(Icons.Default.ArrowDropDown, stringResource(R.string.speech_services_siliconflow_voice_select_icon))
                                        },
                                        modifier = Modifier.menuAnchor().fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = voiceDropdownExpanded,
                                        onDismissRequest = { voiceDropdownExpanded = false }
                                    ) {
                                        availableVoices.forEach { voice ->
                                            DropdownMenuItem(
                                                text = { Text(voice.name) },
                                                onClick = {
                                                    ttsVoiceIdInput = voice.id
                                                    voiceDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // 自定义音色ID输入框
                                OutlinedTextField(
                                    value = ttsVoiceIdInput,
                                    onValueChange = { ttsVoiceIdInput = it },
                                    label = { Text(stringResource(R.string.speech_services_siliconflow_voice_id)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_siliconflow_voice_id_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_siliconflow_voice_id_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )
                            }
                        }

                        AnimatedVisibility(visible = ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.MINIMAX_TTS) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                Text(
                                    text = stringResource(R.string.speech_services_minimax_config),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsUrlTemplateInput,
                                    onValueChange = { ttsUrlTemplateInput = it },
                                    label = { Text(stringResource(R.string.speech_services_minimax_url)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_minimax_url_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_minimax_url_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsApiKeyInput,
                                    onValueChange = { ttsApiKeyInput = it },
                                    label = { Text(stringResource(R.string.speech_services_minimax_api_key)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_minimax_api_key_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsModelNameInput,
                                    onValueChange = { ttsModelNameInput = it },
                                    label = { Text(stringResource(R.string.speech_services_minimax_model_name)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_minimax_model_name_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_minimax_model_name_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsVoiceIdInput,
                                    onValueChange = { ttsVoiceIdInput = it },
                                    label = { Text(stringResource(R.string.speech_services_minimax_voice_id)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_minimax_voice_id_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_minimax_voice_id_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )
                            }
                        }

                        AnimatedVisibility(visible = ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.MIMO_TTS) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                Text(
                                    text = stringResource(R.string.speech_services_mimo_config),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsUrlTemplateInput,
                                    onValueChange = { ttsUrlTemplateInput = it },
                                    label = { Text(stringResource(R.string.speech_services_mimo_url)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_mimo_url_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_mimo_url_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsApiKeyInput,
                                    onValueChange = { ttsApiKeyInput = it },
                                    label = { Text(stringResource(R.string.speech_services_mimo_api_key)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_mimo_api_key_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsModelNameInput,
                                    onValueChange = { ttsModelNameInput = it },
                                    label = { Text(stringResource(R.string.speech_services_mimo_model_name)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_mimo_model_name_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_mimo_model_name_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                var mimoVoiceDropdownExpanded by remember { mutableStateOf(false) }
                                val mimoVoices = remember { MimoVoiceProvider.AVAILABLE_VOICES }
                                val selectedMimoVoiceName = remember(ttsVoiceIdInput) {
                                    mimoVoices.find { it.id == ttsVoiceIdInput }?.name
                                        ?: context.getString(R.string.speech_services_mimo_voice_custom)
                                }

                                ExposedDropdownMenuBox(
                                    expanded = mimoVoiceDropdownExpanded,
                                    onExpandedChange = { mimoVoiceDropdownExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = selectedMimoVoiceName,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text(stringResource(R.string.speech_services_mimo_voice_select)) },
                                        trailingIcon = {
                                            Icon(Icons.Default.ArrowDropDown, stringResource(R.string.speech_services_mimo_voice_select_icon))
                                        },
                                        modifier = Modifier.menuAnchor().fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = mimoVoiceDropdownExpanded,
                                        onDismissRequest = { mimoVoiceDropdownExpanded = false }
                                    ) {
                                        mimoVoices.forEach { voice ->
                                            DropdownMenuItem(
                                                text = { Text("${voice.name} (${voice.id})") },
                                                onClick = {
                                                    ttsVoiceIdInput = voice.id
                                                    mimoVoiceDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsVoiceIdInput,
                                    onValueChange = { ttsVoiceIdInput = it },
                                    label = { Text(stringResource(R.string.speech_services_mimo_voice_id)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_mimo_voice_id_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 3,
                                    maxLines = 8,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_mimo_voice_id_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )
                            }
                        }

                        AnimatedVisibility(visible = ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.DOUBAO_TTS) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                Text(
                                    text = stringResource(R.string.speech_services_doubao_config),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsUrlTemplateInput,
                                    onValueChange = { ttsUrlTemplateInput = it },
                                    label = { Text(stringResource(R.string.speech_services_doubao_url)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_doubao_url_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_doubao_url_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsModelNameInput,
                                    onValueChange = { ttsModelNameInput = it },
                                    label = { Text(stringResource(R.string.speech_services_doubao_appid)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_doubao_appid_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsApiKeyInput,
                                    onValueChange = { ttsApiKeyInput = it },
                                    label = { Text(stringResource(R.string.speech_services_doubao_token)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_doubao_token_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                var doubaoVoiceDropdownExpanded by remember { mutableStateOf(false) }
                                val doubaoVoices = remember { DoubaoVoiceProvider.AVAILABLE_VOICES }
                                val selectedDoubaoVoiceName = remember(ttsVoiceIdInput) {
                                    doubaoVoices.find { it.id == ttsVoiceIdInput }?.name
                                        ?: context.getString(R.string.speech_services_doubao_voice_custom)
                                }

                                ExposedDropdownMenuBox(
                                    expanded = doubaoVoiceDropdownExpanded,
                                    onExpandedChange = { doubaoVoiceDropdownExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = selectedDoubaoVoiceName,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text(stringResource(R.string.speech_services_doubao_voice_select)) },
                                        trailingIcon = {
                                            Icon(Icons.Default.ArrowDropDown, stringResource(R.string.speech_services_doubao_voice_select_icon))
                                        },
                                        modifier = Modifier.menuAnchor().fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = doubaoVoiceDropdownExpanded,
                                        onDismissRequest = { doubaoVoiceDropdownExpanded = false }
                                    ) {
                                        doubaoVoices.forEach { voice ->
                                            DropdownMenuItem(
                                                text = { Text("${voice.name} (${voice.id})") },
                                                onClick = {
                                                    ttsVoiceIdInput = voice.id
                                                    doubaoVoiceDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsVoiceIdInput,
                                    onValueChange = { ttsVoiceIdInput = it },
                                    label = { Text(stringResource(R.string.speech_services_doubao_voice_id)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_doubao_voice_id_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_doubao_voice_id_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )
                            }
                        }

                        AnimatedVisibility(visible = ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.OPENAI_WS_TTS) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                Text(
                                    text = stringResource(R.string.speech_services_openai_ws_config),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsUrlTemplateInput,
                                    onValueChange = { ttsUrlTemplateInput = it },
                                    label = { Text(stringResource(R.string.speech_services_openai_ws_url)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_openai_ws_url_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_openai_ws_url_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsApiKeyInput,
                                    onValueChange = { ttsApiKeyInput = it },
                                    label = { Text(stringResource(R.string.speech_services_openai_api_key)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_openai_api_key_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsModelNameInput,
                                    onValueChange = { ttsModelNameInput = it },
                                    label = { Text(stringResource(R.string.speech_services_openai_model)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_openai_ws_model_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_openai_ws_model_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = stringResource(R.string.speech_services_openai_voice_settings),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                val builtinRealtimeVoices = remember { OpenAIRealtimeVoiceProvider.AVAILABLE_VOICES }
                                var openAiRealtimeShowVoicesDialog by remember { mutableStateOf(false) }
                                var openAiRealtimeVoiceSearchQuery by remember { mutableStateOf("") }

                                val filteredRealtimeVoices = remember(builtinRealtimeVoices, openAiRealtimeVoiceSearchQuery) {
                                    val q = openAiRealtimeVoiceSearchQuery.trim().lowercase()
                                    if (q.isBlank()) {
                                        builtinRealtimeVoices
                                    } else {
                                        builtinRealtimeVoices.filter { v ->
                                            v.id.lowercase().contains(q) || v.name.lowercase().contains(q)
                                        }
                                    }
                                }

                                LaunchedEffect(openAiRealtimeShowVoicesDialog) {
                                    if (openAiRealtimeShowVoicesDialog) {
                                        openAiRealtimeVoiceSearchQuery = ""
                                    }
                                }

                                if (openAiRealtimeShowVoicesDialog) {
                                    AlertDialog(
                                        onDismissRequest = { openAiRealtimeShowVoicesDialog = false },
                                        title = { Text(stringResource(R.string.speech_services_openai_voice_select)) },
                                        text = {
                                            Column {
                                                OutlinedTextField(
                                                    value = openAiRealtimeVoiceSearchQuery,
                                                    onValueChange = { openAiRealtimeVoiceSearchQuery = it },
                                                    label = { Text(stringResource(R.string.search)) },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Default.Search,
                                                            contentDescription = stringResource(R.string.search),
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    },
                                                    trailingIcon = {
                                                        if (openAiRealtimeVoiceSearchQuery.isNotBlank()) {
                                                            IconButton(onClick = { openAiRealtimeVoiceSearchQuery = "" }) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Clear,
                                                                    contentDescription = stringResource(R.string.clear)
                                                                )
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    singleLine = true
                                                )

                                                Spacer(modifier = Modifier.height(8.dp))

                                                if (filteredRealtimeVoices.isEmpty()) {
                                                    Text(
                                                        text = stringResource(R.string.no_models_found),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                } else {
                                                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                                                        items(
                                                            items = filteredRealtimeVoices,
                                                            key = { it.id }
                                                        ) { voice ->
                                                            val displayName = if (voice.name == voice.id) {
                                                                voice.name
                                                            } else {
                                                                "${voice.name} (${voice.id})"
                                                            }
                                                            DropdownMenuItem(
                                                                text = { Text(displayName) },
                                                                onClick = {
                                                                    ttsVoiceIdInput = voice.id
                                                                    openAiRealtimeShowVoicesDialog = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        confirmButton = {
                                            TextButton(onClick = { openAiRealtimeShowVoicesDialog = false }) {
                                                Text(stringResource(android.R.string.ok))
                                            }
                                        }
                                    )
                                }

                                OutlinedTextField(
                                    value = ttsVoiceIdInput,
                                    onValueChange = { ttsVoiceIdInput = it },
                                    label = { Text(stringResource(R.string.speech_services_openai_voice_id)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_openai_ws_voice_id_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_openai_ws_voice_id_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { openAiRealtimeShowVoicesDialog = true }) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                                contentDescription = stringResource(R.string.speech_services_openai_voice_select_icon)
                                            )
                                        }
                                    }
                                )
                            }
                        }

                        AnimatedVisibility(visible = ttsServiceTypeInput == VoiceServiceFactory.VoiceServiceType.OPENAI_TTS) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                Text(
                                    text = stringResource(R.string.speech_services_openai_config),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsUrlTemplateInput,
                                    onValueChange = { ttsUrlTemplateInput = it },
                                    label = { Text(stringResource(R.string.speech_services_openai_url)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_openai_url_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_openai_url_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsApiKeyInput,
                                    onValueChange = { ttsApiKeyInput = it },
                                    label = { Text(stringResource(R.string.speech_services_openai_api_key)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_openai_api_key_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                var openAiModels by remember { mutableStateOf<List<ModelOption>>(emptyList()) }
                                var openAiModelsFetchError by remember { mutableStateOf<String?>(null) }
                                var openAiModelsRefreshing by remember { mutableStateOf(false) }
                                var openAiShowModelsDialog by remember { mutableStateOf(false) }
                                var openAiModelSearchQuery by remember { mutableStateOf("") }

                                fun refreshOpenAiModels() {
                                    if (openAiModelsRefreshing) return
                                    openAiModelsRefreshing = true
                                    openAiModelsFetchError = null
                                    scope.launch {
                                        try {
                                            val result = ModelListFetcher.getModelsList(
                                                context = context,
                                                apiKey = ttsApiKeyInput,
                                                apiEndpoint = ttsUrlTemplateInput,
                                                apiProviderType = ApiProviderType.OPENAI_GENERIC
                                            )
                                            result.fold(
                                                onSuccess = { models ->
                                                    openAiModels = models
                                                },
                                                onFailure = { e ->
                                                    openAiModelsFetchError =
                                                        context.getString(
                                                            R.string.speech_services_openai_models_fetch_failed,
                                                            e.message ?: "Unknown error"
                                                        )
                                                }
                                            )
                                        } finally {
                                            openAiModelsRefreshing = false
                                        }
                                    }
                                }

                                val filteredOpenAiModels = remember(openAiModels, openAiModelSearchQuery) {
                                    val q = openAiModelSearchQuery.trim().lowercase()
                                    if (q.isBlank()) {
                                        openAiModels
                                    } else {
                                        openAiModels.filter { m ->
                                            m.id.lowercase().contains(q) || m.name.lowercase().contains(q)
                                        }
                                    }
                                }

                                LaunchedEffect(openAiShowModelsDialog) {
                                    if (openAiShowModelsDialog) {
                                        openAiModelSearchQuery = ""
                                    }
                                }

                                if (openAiShowModelsDialog) {
                                    AlertDialog(
                                        onDismissRequest = { openAiShowModelsDialog = false },
                                        title = { Text(stringResource(R.string.speech_services_openai_model_select)) },
                                        text = {
                                            Column {
                                                OutlinedTextField(
                                                    value = openAiModelSearchQuery,
                                                    onValueChange = { openAiModelSearchQuery = it },
                                                    label = { Text(stringResource(R.string.search_models)) },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Default.Search,
                                                            contentDescription = stringResource(R.string.search),
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    },
                                                    trailingIcon = {
                                                        if (openAiModelSearchQuery.isNotBlank()) {
                                                            IconButton(onClick = { openAiModelSearchQuery = "" }) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Clear,
                                                                    contentDescription = stringResource(R.string.clear)
                                                                )
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    singleLine = true
                                                )

                                                Spacer(modifier = Modifier.height(8.dp))

                                                if (filteredOpenAiModels.isEmpty()) {
                                                    Text(
                                                        text = stringResource(R.string.no_models_found),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                } else {
                                                    LazyColumn(
                                                        modifier = Modifier.heightIn(max = 360.dp)
                                                    ) {
                                                        items(
                                                            items = filteredOpenAiModels,
                                                            key = { it.id }
                                                        ) { model ->
                                                            val displayName = if (model.name == model.id) {
                                                                model.name
                                                            } else {
                                                                "${model.name} (${model.id})"
                                                            }
                                                            DropdownMenuItem(
                                                                text = { Text(displayName) },
                                                                onClick = {
                                                                    ttsModelNameInput = model.id
                                                                    openAiShowModelsDialog = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        confirmButton = {
                                            TextButton(
                                                onClick = { openAiShowModelsDialog = false }
                                            ) {
                                                Text(stringResource(android.R.string.ok))
                                            }
                                        }
                                    )
                                }

                                OutlinedTextField(
                                    value = ttsModelNameInput,
                                    onValueChange = { ttsModelNameInput = it },
                                    label = { Text(stringResource(R.string.speech_services_openai_model)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_openai_model_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    trailingIcon = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { refreshOpenAiModels() },
                                                enabled =
                                                    !openAiModelsRefreshing &&
                                                        ttsUrlTemplateInput.isNotBlank() &&
                                                        ttsApiKeyInput.isNotBlank()
                                            ) {
                                                if (openAiModelsRefreshing) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Default.Refresh,
                                                        contentDescription = stringResource(R.string.speech_services_openai_models_refresh)
                                                    )
                                                }
                                            }

                                            IconButton(
                                                onClick = { openAiShowModelsDialog = true },
                                                enabled = openAiModels.isNotEmpty()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                                    contentDescription = stringResource(R.string.available_models_list)
                                                )
                                            }
                                        }
                                    }
                                )

                                openAiModelsFetchError?.let { msg ->
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = stringResource(R.string.speech_services_openai_voice_settings),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                val builtinOpenAiVoices = remember { OpenAIVoiceProvider.AVAILABLE_VOICES }
                                var openAiVoices by remember { mutableStateOf<List<VoiceService.Voice>>(emptyList()) }
                                var openAiVoicesFetchError by remember { mutableStateOf<String?>(null) }
                                var openAiVoicesRefreshing by remember { mutableStateOf(false) }
                                var openAiShowVoicesDialog by remember { mutableStateOf(false) }
                                var openAiVoiceSearchQuery by remember { mutableStateOf("") }

                                fun refreshOpenAiVoices() {
                                    if (openAiVoicesRefreshing) return
                                    openAiVoicesRefreshing = true
                                    openAiVoicesFetchError = null
                                    scope.launch {
                                        try {
                                            val result = VoiceListFetcher.getVoicesList(
                                                apiKey = ttsApiKeyInput,
                                                ttsEndpointUrl = ttsUrlTemplateInput
                                            )
                                            result.fold(
                                                onSuccess = { voices ->
                                                    openAiVoices = voices
                                                },
                                                onFailure = { e ->
                                                    openAiVoicesFetchError =
                                                        context.getString(
                                                            R.string.speech_services_openai_voices_fetch_failed,
                                                            e.message ?: "Unknown error"
                                                        )
                                                }
                                            )
                                        } finally {
                                            openAiVoicesRefreshing = false
                                        }
                                    }
                                }

                                val effectiveOpenAiVoices = remember(openAiVoices, builtinOpenAiVoices) {
                                    val sourceVoices =
                                        if (openAiVoices.isNotEmpty()) openAiVoices else builtinOpenAiVoices
                                    sourceVoices.distinctBy { it.id }
                                }

                                val filteredOpenAiVoices = remember(effectiveOpenAiVoices, openAiVoiceSearchQuery) {
                                    val q = openAiVoiceSearchQuery.trim().lowercase()
                                    if (q.isBlank()) {
                                        effectiveOpenAiVoices
                                    } else {
                                        effectiveOpenAiVoices.filter { v ->
                                            v.id.lowercase().contains(q) || v.name.lowercase().contains(q)
                                        }
                                    }
                                }

                                LaunchedEffect(openAiShowVoicesDialog) {
                                    if (openAiShowVoicesDialog) {
                                        openAiVoiceSearchQuery = ""
                                    }
                                }

                                if (openAiShowVoicesDialog) {
                                    AlertDialog(
                                        onDismissRequest = { openAiShowVoicesDialog = false },
                                        title = { Text(stringResource(R.string.speech_services_openai_voice_select)) },
                                        text = {
                                            Column {
                                                OutlinedTextField(
                                                    value = openAiVoiceSearchQuery,
                                                    onValueChange = { openAiVoiceSearchQuery = it },
                                                    label = { Text(stringResource(R.string.search)) },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Default.Search,
                                                            contentDescription = stringResource(R.string.search),
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    },
                                                    trailingIcon = {
                                                        if (openAiVoiceSearchQuery.isNotBlank()) {
                                                            IconButton(onClick = { openAiVoiceSearchQuery = "" }) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Clear,
                                                                    contentDescription = stringResource(R.string.clear)
                                                                )
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    singleLine = true
                                                )

                                                Spacer(modifier = Modifier.height(8.dp))

                                                if (filteredOpenAiVoices.isEmpty()) {
                                                    Text(
                                                        text = stringResource(R.string.no_models_found),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                } else {
                                                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                                                        items(
                                                            items = filteredOpenAiVoices,
                                                            key = { it.id }
                                                        ) { voice ->
                                                            val displayName = if (voice.name == voice.id) {
                                                                voice.name
                                                            } else {
                                                                "${voice.name} (${voice.id})"
                                                            }
                                                            DropdownMenuItem(
                                                                text = { Text(displayName) },
                                                                onClick = {
                                                                    ttsVoiceIdInput = voice.id
                                                                    openAiShowVoicesDialog = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        confirmButton = {
                                            TextButton(onClick = { openAiShowVoicesDialog = false }) {
                                                Text(stringResource(android.R.string.ok))
                                            }
                                        }
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = ttsVoiceIdInput,
                                    onValueChange = { ttsVoiceIdInput = it },
                                    label = { Text(stringResource(R.string.speech_services_openai_voice_id)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_openai_voice_id_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    trailingIcon = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { refreshOpenAiVoices() },
                                                enabled =
                                                    !openAiVoicesRefreshing &&
                                                        ttsUrlTemplateInput.isNotBlank() &&
                                                        ttsApiKeyInput.isNotBlank()
                                            ) {
                                                if (openAiVoicesRefreshing) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Default.Refresh,
                                                        contentDescription = stringResource(R.string.speech_services_openai_voices_refresh)
                                                    )
                                                }
                                            }

                                            IconButton(onClick = { openAiShowVoicesDialog = true }) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                                    contentDescription = stringResource(R.string.speech_services_openai_voice_select_icon)
                                                )
                                            }
                                        }
                                    }
                                )

                                openAiVoicesFetchError?.let { msg ->
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
                }

                if (selectedTabIndex == 1) item(key = "stt-settings") {
                // --- STT Section ---
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {

                        Text(
                            text = stringResource(R.string.speech_services_service_type),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )

                        var sttDropdownExpanded by remember { mutableStateOf(false) }

                        ExposedDropdownMenuBox(
                            expanded = sttDropdownExpanded,
                            onExpandedChange = { sttDropdownExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = when(sttServiceTypeInput) {
                                    SpeechServiceFactory.SpeechServiceType.SHERPA_NCNN -> stringResource(R.string.speech_services_stt_type_sherpa)
                                    SpeechServiceFactory.SpeechServiceType.OPENAI_STT -> stringResource(R.string.speech_services_stt_type_openai)
                                    SpeechServiceFactory.SpeechServiceType.DEEPGRAM_STT -> stringResource(R.string.speech_services_stt_type_deepgram)
                                },
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(stringResource(R.string.speech_services_stt_engine)) },
                                trailingIcon = { 
                                    Icon(Icons.Default.ArrowDropDown, stringResource(R.string.speech_services_dropdown_expand))
                                },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = sttDropdownExpanded,
                                onDismissRequest = { sttDropdownExpanded = false }
                            ) {
                                SpeechServiceFactory.SpeechServiceType.values().forEach { type ->
                                    DropdownMenuItem(
                                        text = { 
                                            Text(
                                                text = when(type) {
                                                    SpeechServiceFactory.SpeechServiceType.SHERPA_NCNN -> stringResource(R.string.speech_services_stt_type_sherpa)
                                                    SpeechServiceFactory.SpeechServiceType.OPENAI_STT -> stringResource(R.string.speech_services_stt_type_openai)
                                                    SpeechServiceFactory.SpeechServiceType.DEEPGRAM_STT -> stringResource(R.string.speech_services_stt_type_deepgram)
                                                },
                                                fontWeight = if (sttServiceTypeInput == type) FontWeight.Medium else FontWeight.Normal
                                            ) 
                                        },
                                        onClick = {
                                            sttServiceTypeInput = type
                                            sttDropdownExpanded = false
                                        },
                                        enabled = true
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = sttServiceTypeInput == SpeechServiceFactory.SpeechServiceType.OPENAI_STT) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                Text(
                                    text = stringResource(R.string.speech_services_openai_stt_config),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = sttEndpointUrlInput,
                                    onValueChange = { sttEndpointUrlInput = it },
                                    label = { Text(stringResource(R.string.speech_services_openai_stt_url)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_openai_stt_url_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_openai_stt_url_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = sttApiKeyInput,
                                    onValueChange = { sttApiKeyInput = it },
                                    label = { Text(stringResource(R.string.speech_services_openai_stt_api_key)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_openai_stt_api_key_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = sttModelNameInput,
                                    onValueChange = { sttModelNameInput = it },
                                    label = { Text(stringResource(R.string.speech_services_openai_stt_model)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_openai_stt_model_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                            }
                        }

                        AnimatedVisibility(visible = sttServiceTypeInput == SpeechServiceFactory.SpeechServiceType.DEEPGRAM_STT) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                Text(
                                    text = stringResource(R.string.speech_services_deepgram_stt_config),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = sttEndpointUrlInput,
                                    onValueChange = { sttEndpointUrlInput = it },
                                    label = { Text(stringResource(R.string.speech_services_deepgram_stt_url)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_deepgram_stt_url_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.speech_services_deepgram_stt_url_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = sttApiKeyInput,
                                    onValueChange = { sttApiKeyInput = it },
                                    label = { Text(stringResource(R.string.speech_services_deepgram_stt_api_key)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_deepgram_stt_api_key_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = sttModelNameInput,
                                    onValueChange = { sttModelNameInput = it },
                                    label = { Text(stringResource(R.string.speech_services_deepgram_stt_model)) },
                                    placeholder = { Text(stringResource(R.string.speech_services_deepgram_stt_model_placeholder)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                            }
                        }
                        
                    }
                }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedTabIndex == 0) {
                                stringResource(R.string.speech_services_info_tts_desc)
                            } else {
                                stringResource(R.string.speech_services_info_stt_desc)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (selectedTabIndex == 0) item(key = "ai-voice-bar-card") {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        ),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { aiVoiceExpanded = !aiVoiceExpanded }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "AI 语音条",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text =
                                            if (aiVoiceEnabled) "已开启 · AI 用 <xw-voice> 标签指定朗读文字，点击播放"
                                            else "已关闭 · AI 用 <xw-voice> 标签指定朗读文字，点击播放",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = if (aiVoiceExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (aiVoiceExpanded) "收起" else "展开",
                                )
                            }
                            AnimatedVisibility(visible = aiVoiceExpanded) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "启用 AI 语音条",
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            Text(
                                                text = "新回复完成后自动合成带标签的语音段；普通消息不会自动朗读。",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(
                                            checked = aiVoiceEnabled,
                                            onCheckedChange = {
                                                aiVoiceEnabled = it
                                                AiVoiceBarPreferences.setEnabled(context, it)
                                            },
                                        )
                                    }
                                    // —— 编辑服务商配置 ——
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "编辑服务商配置",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = "这里只切换下方要编辑的配置；实际自动合成去向由默认音色和角色绑定音色所用的服务商决定。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    var editProviderEnum by remember { mutableStateOf(com.ai.assistance.operit.data.preferences.AiVoiceProvider.MINIMAX) }
                                    var editProviderExpanded by remember { mutableStateOf(false) }
                                    var editApiKey by remember(editProviderEnum) { mutableStateOf(toneStore.getProviderApiKey(editProviderEnum)) }
                                    ExposedDropdownMenuBox(
                                        expanded = editProviderExpanded,
                                        onExpandedChange = { editProviderExpanded = it },
                                    ) {
                                        OutlinedTextField(
                                            value = editProviderEnum.label,
                                            onValueChange = {},
                                            readOnly = true,
                                            label = { Text("编辑配置的服务商") },
                                            modifier = Modifier.fillMaxWidth().menuAnchor(),
                                            trailingIcon = { Icon(Icons.Default.ArrowDropDown, "展开") },
                                        )
                                        ExposedDropdownMenu(
                                            expanded = editProviderExpanded,
                                            onDismissRequest = { editProviderExpanded = false },
                                        ) {
                                            com.ai.assistance.operit.data.preferences.AiVoiceProvider.values().forEach { p ->
                                                DropdownMenuItem(
                                                    text = { Text(p.label) },
                                                    onClick = {
                                                        editProviderEnum = p
                                                        editProviderExpanded = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = editApiKey,
                                        onValueChange = { editApiKey = it },
                                        label = { Text("API Key（${editProviderEnum.label} 专用）") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    TextButton(onClick = {
                                        toneStore.setProviderApiKey(editProviderEnum, editApiKey)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("${editProviderEnum.label} 配置已保存")
                                        }
                                    }) {
                                        Text("保存 ${editProviderEnum.label} 配置")
                                    }
                                    if (editProviderEnum.defaultHost.isNotBlank()) {
                                        Text(
                                            text = "默认主机：${editProviderEnum.defaultHost}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    // —— 音色 ——
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "音色",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text =
                                            "可保存多个命名音色，每个音色关联服务商、音色 ID 和模型；默认音色：" +
                                                (toneStore.data.tones.firstOrNull { it.id == toneStore.data.defaultToneId }?.name
                                                    ?: "未设置"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    if (toneStore.data.tones.isEmpty()) {
                                        Text(
                                            text = "还没有音色，先添加一个。",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        toneStore.data.tones.forEach { tone ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                RadioButton(
                                                    selected = toneStore.data.defaultToneId == tone.id,
                                                    onClick = { toneStore.setDefaultTone(tone.id) },
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = tone.name,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                    )
                                                    Text(
                                                        text = listOfNotNull(
                                                            runCatching { com.ai.assistance.operit.data.preferences.AiVoiceProvider.valueOf(tone.provider).label }.getOrElse { tone.provider }.takeIf { it.isNotBlank() },
                                                            tone.voiceId.takeIf { it.isNotBlank() },
                                                            tone.model.takeIf { it.isNotBlank() },
                                                            if (tone.apiKey.isNotBlank()) "Key ✓" else null,
                                                        ).joinToString(" · "),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                IconButton(onClick = { toneStore.removeTone(tone.id) }) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "删除音色",
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { showAddToneDialog = true },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("添加音色")
                                    }

                                    // —— 角色音色绑定 ——
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "角色音色绑定",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = "未绑定的角色跟随默认音色；按角色卡的稳定 ID 绑定，不按显示名匹配，也不在角色里保存密钥。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    if (characterCards.isEmpty()) {
                                        Text(
                                            text = "还没有角色卡。",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        characterCards.forEach { card ->
                                            val boundId = toneStore.data.roleBindings[card.id]
                                            val boundName = toneStore.toneById(boundId)?.name ?: "跟随默认"
                                            var expanded by remember(card.id) { mutableStateOf(false) }
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = card.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Box {
                                                    TextButton(onClick = { expanded = true }) {
                                                        Text(boundName)
                                                    }
                                                    DropdownMenu(
                                                        expanded = expanded,
                                                        onDismissRequest = { expanded = false },
                                                    ) {
                                                        DropdownMenuItem(
                                                            text = { Text("跟随默认") },
                                                            onClick = {
                                                                toneStore.setRoleBinding(card.id, null)
                                                                expanded = false
                                                            },
                                                        )
                                                        toneStore.data.tones.forEach { tone ->
                                                            DropdownMenuItem(
                                                                text = { Text(tone.name) },
                                                                onClick = {
                                                                    toneStore.setRoleBinding(card.id, tone.id)
                                                                    expanded = false
                                                                },
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ════════ AI 语音通话 ════════
                if (selectedTabIndex == 0) item(key = "ai-voice-call-card") {
                    val callPrefs = remember { com.ai.assistance.operit.data.preferences.AiVoiceCallPreferences.getInstance(context) }
                    val callEnabled by callPrefs.enabledFlow.collectAsState()
                    val callApiKey by callPrefs.apiKeyFlow.collectAsState()
                    val callVoiceId by callPrefs.voiceIdFlow.collectAsState()
                    val callModel by callPrefs.modelFlow.collectAsState()
                    var callExpanded by remember { mutableStateOf(false) }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { callExpanded = !callExpanded },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "AI 语音通话",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = if (callEnabled) "已开启 · MOSS-Live 实时语音对话" else "已关闭",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = if (callExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                )
                            }
                            if (callExpanded) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("启用 AI 语音通话", modifier = Modifier.weight(1f))
                                    Switch(
                                        checked = callEnabled,
                                        onCheckedChange = { callPrefs.setEnabled(it) },
                                    )
                                }
                                Text(
                                    text = "开启后聊天页顶部会显示📞按钮。通过 MOSS-Live 实时语音对话，支持自然打断。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                var editCallApiKey by remember { mutableStateOf(callApiKey) }
                                OutlinedTextField(
                                    value = editCallApiKey,
                                    onValueChange = { editCallApiKey = it },
                                    label = { Text("MOSS-Live API Key") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                var editCallVoiceId by remember { mutableStateOf(callVoiceId) }
                                OutlinedTextField(
                                    value = editCallVoiceId,
                                    onValueChange = { editCallVoiceId = it },
                                    label = { Text("音色 ID（留空用默认）") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                var editCallModel by remember { mutableStateOf(callModel) }
                                OutlinedTextField(
                                    value = editCallModel,
                                    onValueChange = { editCallModel = it },
                                    label = { Text("模型（默认 moss-live-1.1）") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "接口地址：wss://api.moss.cn/v1/realtime",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                TextButton(onClick = {
                                    callPrefs.setApiKey(editCallApiKey)
                                    callPrefs.setVoiceId(editCallVoiceId)
                                    callPrefs.setModel(editCallModel)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("语音通话配置已保存")
                                    }
                                }) {
                                    Text("保存配置")
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Divider()
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "通话界面外观",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                // 渐变可见度
                                val editGradientAlpha by callPrefs.gradientAlphaFlow.collectAsState()
                                Text(
                                    text = "默认渐变可见度: ${(editGradientAlpha * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Slider(
                                    value = editGradientAlpha,
                                    onValueChange = { callPrefs.setGradientAlpha(it) },
                                    valueRange = 0f..1f,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                // 壁纸可见度
                                val editWallpaperAlpha by callPrefs.wallpaperAlphaFlow.collectAsState()
                                Text(
                                    text = "壁纸可见度: ${(editWallpaperAlpha * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Slider(
                                    value = editWallpaperAlpha,
                                    onValueChange = { callPrefs.setWallpaperAlpha(it) },
                                    valueRange = 0f..1f,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                // 壁纸选择
                                val editWallpaperUri by callPrefs.wallpaperUriFlow.collectAsState()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (editWallpaperUri.isNotBlank()) "已设置壁纸" else "未设置壁纸",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (editWallpaperUri.isNotBlank()) {
                                        TextButton(onClick = { callPrefs.setWallpaperUri("") }) {
                                            Text("清除")
                                        }
                                    }
                                }
                                val wallpaperPickerLauncher = rememberLauncherForActivityResult(
                                    contract = ActivityResultContracts.OpenDocument(),
                                ) { uri ->
                                    uri?.let {
                                        // 持久化读权限
                                        try {
                                            context.contentResolver.takePersistableUriPermission(
                                                it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                                            )
                                        } catch (_: Exception) {}
                                        callPrefs.setWallpaperUri(it.toString())
                                    }
                                }
                                TextButton(onClick = {
                                    wallpaperPickerLauncher.launch(arrayOf("image/*"))
                                }) {
                                    Text("从相册选择壁纸")
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
                if (selectedTabIndex == 0) item {
                    OutlinedButton(
                        onClick = onNavigateToTextToSpeech,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.speech_services_test_tts))
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showAddToneDialog) {
        var toneName by remember { mutableStateOf("") }
        var toneProviderEnum by remember { mutableStateOf(com.ai.assistance.operit.data.preferences.AiVoiceProvider.MINIMAX) }
        var toneProviderExpanded by remember { mutableStateOf(false) }
        var toneApiKey by remember { mutableStateOf("") }
        var toneVoiceId by remember { mutableStateOf("") }
        var toneModel by remember { mutableStateOf(toneProviderEnum.defaultModel) }
        var toneSpeed by remember { mutableStateOf(1.0f) }
        AlertDialog(
            onDismissRequest = { showAddToneDialog = false },
            title = { Text("添加音色") },
            text = {
                Column {
                    OutlinedTextField(
                        value = toneName,
                        onValueChange = { toneName = it },
                        label = { Text("音色名称") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    // 服务商下拉
                    ExposedDropdownMenuBox(
                        expanded = toneProviderExpanded,
                        onExpandedChange = { toneProviderExpanded = it },
                    ) {
                        OutlinedTextField(
                            value = toneProviderEnum.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("服务商") },
                            modifier = Modifier.fillMaxWidth().menuAnchor(),
                            trailingIcon = { Icon(Icons.Default.ArrowDropDown, "展开") },
                        )
                        ExposedDropdownMenu(
                            expanded = toneProviderExpanded,
                            onDismissRequest = { toneProviderExpanded = false },
                        ) {
                            com.ai.assistance.operit.data.preferences.AiVoiceProvider.values().forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p.label) },
                                    onClick = {
                                        toneProviderEnum = p
                                        toneModel = p.defaultModel
                                        toneProviderExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = toneApiKey,
                        onValueChange = { toneApiKey = it },
                        label = { Text("API Key（${toneProviderEnum.label} 专用）") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = toneVoiceId,
                        onValueChange = { toneVoiceId = it },
                        label = { Text("音色 ID") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = toneModel,
                        onValueChange = { toneModel = it },
                        label = { Text("模型（留空用默认 ${toneProviderEnum.defaultModel.ifBlank { "—" }}）") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    if (toneProviderEnum.defaultHost.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "默认主机：${toneProviderEnum.defaultHost}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "语速 ${"%.2f".format(toneSpeed)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Slider(
                        value = toneSpeed,
                        onValueChange = { toneSpeed = it },
                        valueRange = 0.5f..2.0f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = toneName.trim()
                        if (name.isNotEmpty()) {
                            toneStore.addTone(name, toneProviderEnum.name, toneApiKey, toneVoiceId, toneModel)
                            showAddToneDialog = false
                        }
                    },
                    enabled = toneName.trim().isNotEmpty(),
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddToneDialog = false }) {
                    Text("取消")
                }
            },
        )
    }

    if (simpleTtsShowVoiceDialog) {
        AlertDialog(
            onDismissRequest = { simpleTtsShowVoiceDialog = false },
            title = { Text(stringResource(R.string.speech_services_simple_tts_voice_select)) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    item {
                        TextButton(
                            onClick = {
                                ttsVoiceIdInput = ""
                                simpleTtsShowVoiceDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.speech_services_simple_tts_voice_default))
                        }
                    }
                    items(simpleTtsFilteredVoices) { voice ->
                        TextButton(
                            onClick = {
                                ttsVoiceIdInput = voice.id
                                if (ttsLocaleTagInput.isBlank()) {
                                    ttsLocaleTagInput = voice.locale
                                }
                                simpleTtsShowVoiceDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${voice.name} (${voice.locale})")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { simpleTtsShowVoiceDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    if (showCreateTtsProfileDialog) {
        SpeechProfileNameDialog(
            title = stringResource(R.string.speech_services_profile_create),
            onDismiss = { showCreateTtsProfileDialog = false },
            onConfirm = { name ->
                scope.launch {
                    try {
                        profilePrefs.createTtsProfile(name, activeTtsProfile)
                        VoiceServiceFactory.resetInstance()
                        ttsProfileError = null
                        showCreateTtsProfileDialog = false
                        snackbarHostState.showSnackbar(context.getString(R.string.speech_services_profile_created))
                    } catch (error: Exception) {
                        AppLogger.e("SpeechServicesSettings", "Failed to create TTS profile", error)
                        ttsProfileError = error.message
                    }
                }
            },
        )
    }

    if (showCreateSttProfileDialog) {
        SpeechProfileNameDialog(
            title = stringResource(R.string.speech_services_profile_create),
            onDismiss = { showCreateSttProfileDialog = false },
            onConfirm = { name ->
                scope.launch {
                    try {
                        profilePrefs.createSttProfile(name, activeSttProfile)
                        SpeechServiceFactory.resetInstance()
                        sttProfileError = null
                        showCreateSttProfileDialog = false
                        snackbarHostState.showSnackbar(context.getString(R.string.speech_services_profile_created))
                    } catch (error: Exception) {
                        AppLogger.e("SpeechServicesSettings", "Failed to create STT profile", error)
                        sttProfileError = error.message
                    }
                }
            },
        )
    }

    if (showRenameTtsProfileDialog) {
        SpeechProfileNameDialog(
            title = stringResource(R.string.rename_action),
            initialName = renameTtsProfileName,
            onDismiss = {
                showRenameTtsProfileDialog = false
                renameTtsProfileName = ""
            },
            onConfirm = { name ->
                scope.launch {
                    try {
                        profilePrefs.updateTtsProfile(activeTtsProfile.copy(name = name))
                        ttsProfileError = null
                        showRenameTtsProfileDialog = false
                        renameTtsProfileName = ""
                        snackbarHostState.showSnackbar(context.getString(R.string.config_renamed))
                    } catch (error: Exception) {
                        AppLogger.e("SpeechServicesSettings", "Failed to rename TTS profile", error)
                        ttsProfileError = error.message
                    }
                }
            },
        )
    }

    if (showRenameSttProfileDialog) {
        SpeechProfileNameDialog(
            title = stringResource(R.string.rename_action),
            initialName = renameSttProfileName,
            onDismiss = {
                showRenameSttProfileDialog = false
                renameSttProfileName = ""
            },
            onConfirm = { name ->
                scope.launch {
                    try {
                        profilePrefs.updateSttProfile(activeSttProfile.copy(name = name))
                        sttProfileError = null
                        showRenameSttProfileDialog = false
                        renameSttProfileName = ""
                        snackbarHostState.showSnackbar(context.getString(R.string.config_renamed))
                    } catch (error: Exception) {
                        AppLogger.e("SpeechServicesSettings", "Failed to rename STT profile", error)
                        sttProfileError = error.message
                    }
                }
            },
        )
    }

    val ttsProfilePendingDeletion = ttsProfiles.firstOrNull { it.id == ttsProfilePendingDeletionId }
    if (ttsProfilePendingDeletion != null) {
        SpeechProfileDeleteDialog(
            profileName = ttsProfilePendingDeletion.name,
            onDismiss = { ttsProfilePendingDeletionId = null },
            onConfirm = {
                scope.launch {
                    try {
                        profilePrefs.deleteTtsProfile(ttsProfilePendingDeletion.id)
                        ttsProfileError = null
                        ttsProfilePendingDeletionId = null
                        snackbarHostState.showSnackbar(context.getString(R.string.config_deleted))
                    } catch (error: Exception) {
                        AppLogger.e("SpeechServicesSettings", "Failed to delete TTS profile", error)
                        ttsProfileError = error.message
                    }
                }
            },
        )
    }

    val sttProfilePendingDeletion = sttProfiles.firstOrNull { it.id == sttProfilePendingDeletionId }
    if (sttProfilePendingDeletion != null) {
        SpeechProfileDeleteDialog(
            profileName = sttProfilePendingDeletion.name,
            onDismiss = { sttProfilePendingDeletionId = null },
            onConfirm = {
                scope.launch {
                    try {
                        profilePrefs.deleteSttProfile(sttProfilePendingDeletion.id)
                        sttProfileError = null
                        sttProfilePendingDeletionId = null
                        snackbarHostState.showSnackbar(context.getString(R.string.config_deleted))
                    } catch (error: Exception) {
                        AppLogger.e("SpeechServicesSettings", "Failed to delete STT profile", error)
                        sttProfileError = error.message
                    }
                }
            },
        )
    }
}

@Composable
private fun SpeechServicesModeTabs(
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
) {
    TabRow(selectedTabIndex = selectedTabIndex) {
        Tab(
            selected = selectedTabIndex == 0,
            onClick = { onTabSelected(0) },
            text = { Text(stringResource(R.string.speech_services_info_tts_title)) },
        )
        Tab(
            selected = selectedTabIndex == 1,
            onClick = { onTabSelected(1) },
            text = { Text(stringResource(R.string.speech_services_info_stt_title)) },
        )
    }
}

private data class SpeechProfileOption(
    val id: String,
    val name: String,
)

@Composable
private fun SpeechProfileManagementBar(
    selectedTabIndex: Int,
    ttsProfiles: List<SpeechProfileOption>,
    sttProfiles: List<SpeechProfileOption>,
    currentTtsProfileId: String,
    currentSttProfileId: String,
    ttsProfileError: String?,
    sttProfileError: String?,
    onCreateTts: () -> Unit,
    onCreateStt: () -> Unit,
    onRenameTts: () -> Unit,
    onRenameStt: () -> Unit,
    onSelectTts: (String) -> Unit,
    onSelectStt: (String) -> Unit,
    onDeleteTts: (String) -> Unit,
    onDeleteStt: (String) -> Unit,
) {
    if (selectedTabIndex == 0) {
        SpeechProfileSelector(
            title = stringResource(R.string.speech_services_tts_profiles),
            profiles = ttsProfiles,
            activeProfileId = currentTtsProfileId,
            errorMessage = ttsProfileError,
            onCreate = onCreateTts,
            onRename = onRenameTts,
            onSelect = onSelectTts,
            onDelete = onDeleteTts,
        )
    } else {
        SpeechProfileSelector(
            title = stringResource(R.string.speech_services_stt_profiles),
            profiles = sttProfiles,
            activeProfileId = currentSttProfileId,
            errorMessage = sttProfileError,
            onCreate = onCreateStt,
            onRename = onRenameStt,
            onSelect = onSelectStt,
            onDelete = onDeleteStt,
        )
    }
}

/** Renders the active speech profile and the independent profile actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeechProfileSelector(
    title: String,
    profiles: List<SpeechProfileOption>,
    activeProfileId: String,
    errorMessage: String?,
    onCreate: () -> Unit,
    onRename: () -> Unit,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val activeProfileName = profiles.first { it.id == activeProfileId }.name

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onCreate) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.new_action),
            )
        }
        IconButton(
            onClick = onRename,
            enabled = profiles.any { it.id == activeProfileId },
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = stringResource(R.string.rename_action),
            )
        }
    }
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true },
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            tonalElevation = 0.5.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.speech_services_profile_current),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = activeProfileName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.speech_services_dropdown_expand),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            profiles.forEach { profile ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(profile.name, modifier = Modifier.weight(1f))
                            if (profile.id != activeProfileId) {
                                IconButton(onClick = {
                                    expanded = false
                                    onDelete(profile.id)
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.speech_services_profile_delete),
                                    )
                                }
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(profile.id)
                    },
                )
            }
        }
    }
    if (errorMessage != null) {
        Text(
            text = errorMessage,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Collects a profile name before creating a copied independent profile. */
@Composable
private fun SpeechProfileNameDialog(
    title: String,
    initialName: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.profile_name)) },
                placeholder = { Text(stringResource(R.string.profile_name_placeholder)) },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
            ) { Text(stringResource(android.R.string.ok)) }
        },
    )
}

/** Confirms deletion of an inactive speech profile. */
@Composable
private fun SpeechProfileDeleteDialog(
    profileName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.speech_services_profile_delete)) },
        text = {
            Text(stringResource(R.string.speech_services_profile_delete_message, profileName))
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(android.R.string.ok)) }
        },
    )
}
