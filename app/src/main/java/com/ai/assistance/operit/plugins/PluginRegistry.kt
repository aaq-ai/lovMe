package com.ai.assistance.operit.plugins

import com.ai.assistance.operit.core.chat.hooks.BubbleFormatPromptHook
import com.ai.assistance.operit.core.chat.hooks.OptionCardPromptHook
import com.ai.assistance.operit.core.chat.hooks.PromptHookRegistry
import com.ai.assistance.operit.core.chat.hooks.TagFormatPromptHook
import com.ai.assistance.operit.plugins.sticker.StickerCatalogPlugin
import com.ai.assistance.operit.plugins.toolbox.ToolboxPlugin
import com.ai.assistance.operit.plugins.toolpkg.ToolPkgCommonBridgePlugin
import com.ai.assistance.operit.plugins.workflow.WorkflowLifecyclePlugin
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ConcurrentHashMap

interface OperitPlugin {
    val id: String

    fun register()
}

object PluginRegistry {
    private val plugins = CopyOnWriteArrayList<OperitPlugin>()
    private val installedPluginIds = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var builtinsInitialized = false

    @Synchronized
    fun register(plugin: OperitPlugin) {
        plugins.removeAll { it.id == plugin.id }
        plugins.add(plugin)
    }

    @Synchronized
    fun initializeBuiltins() {
        if (builtinsInitialized) return
        builtinsInitialized = true

        register(ToolboxPlugin)
        register(ToolPkgCommonBridgePlugin)
        register(WorkflowLifecyclePlugin)
        register(StickerCatalogPlugin)
        // 标签格式说明：模型不看仓库里的文件，只有进系统提示才可能照做。
        // 注册一次就行，内容是常量，不随会话变化。
        PromptHookRegistry.registerSystemPromptComposeHook(TagFormatPromptHook)
        // 分条气泡的格式说明只跟客户端渲染有关，不跟标签协议走。
        PromptHookRegistry.registerSystemPromptComposeHook(BubbleFormatPromptHook)
        PromptHookRegistry.registerSystemPromptComposeHook(OptionCardPromptHook)
        PromptHookRegistry.registerSystemPromptComposeHook(
            com.ai.assistance.operit.core.chat.hooks.AiVoicePromptHook
        )
        installAll()
    }

    @Synchronized
    fun installAll() {
        for (plugin in plugins) {
            if (installedPluginIds.add(plugin.id)) {
                plugin.register()
            }
        }
    }
}
