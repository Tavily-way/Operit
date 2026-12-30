package com.ai.assistance.operit.api.chat.enhance

import android.content.Context
import com.ai.assistance.operit.util.AppLogger
import com.ai.assistance.operit.core.chat.hooks.PromptHookContext
import com.ai.assistance.operit.core.chat.hooks.PromptHookRegistry
import com.ai.assistance.operit.core.chat.hooks.PromptTurn
import com.ai.assistance.operit.core.chat.hooks.PromptTurnKind
import com.ai.assistance.operit.core.chat.hooks.SummaryHookContext
import com.ai.assistance.operit.core.chat.hooks.SummaryHookRegistry
import com.ai.assistance.operit.core.chat.hooks.buildActivePromptHookMetadata
import com.ai.assistance.operit.core.chat.hooks.toPromptTurns
import com.ai.assistance.operit.core.config.SystemPromptConfig
import com.ai.assistance.operit.core.tools.climode.ToolExposureMode
import com.ai.assistance.operit.R
import com.ai.assistance.operit.core.tools.AIToolHandler
import com.ai.assistance.operit.core.tools.packTool.PackageManager
import com.ai.assistance.operit.data.model.AITool
import com.ai.assistance.operit.data.model.ConversationSummaryConfig
import com.ai.assistance.operit.data.model.FunctionType
import com.ai.assistance.operit.data.model.ModelParameter
import com.ai.assistance.operit.data.model.ToolParameter
import com.ai.assistance.operit.core.tools.UIPageResultData
import com.ai.assistance.operit.core.tools.SimplifiedUINode
import com.ai.assistance.operit.core.config.FunctionalPrompts
import com.ai.assistance.operit.data.preferences.ApiPreferences
import com.ai.assistance.operit.data.preferences.DisplayPreferencesManager
import com.ai.assistance.operit.data.preferences.WaifuPreferences
import com.ai.assistance.operit.data.preferences.CharacterCardManager
import com.ai.assistance.operit.data.preferences.ActivePromptManager
import com.ai.assistance.operit.data.preferences.CharacterCardToolAccessResolver
import com.ai.assistance.operit.data.model.PromptFunctionType
import com.ai.assistance.operit.data.preferences.MemorySpaceProfileDocumentRepository
import com.ai.assistance.operit.data.preferences.UserPreferencesManager
import com.ai.assistance.operit.core.avatar.impl.factory.AvatarModelFactoryImpl
import com.ai.assistance.operit.data.repository.AvatarRepository
import com.ai.assistance.operit.util.ChatMarkupRegex
import com.ai.assistance.operit.util.ChatUtils
import com.ai.assistance.operit.core.tools.ToolProgressBus
import com.ai.assistance.operit.util.streamnative.NativeXmlSplitter
import com.github.difflib.DiffUtils
import com.github.difflib.UnifiedDiffUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import com.ai.assistance.operit.core.tools.ComputerDesktopActionResultData
import com.ai.assistance.operit.util.LocaleUtils
import com.ai.assistance.operit.api.chat.enhance.MultiServiceManager
import com.ai.assistance.operit.data.repository.CustomEmojiRepository
import com.ai.assistance.operit.api.chat.llmprovider.MediaLinkBuilder
import com.ai.assistance.operit.data.repository.getCustomMoodDefinitions
import com.ai.assistance.operit.data.repository.getMoodAnimationMapping

/** 处理会话相关功能的服务类，包括会话总结、偏好处理和对话切割准备 */
class ConversationService(
    private val context: Context,
    private val customEmojiRepository: CustomEmojiRepository
    ) {

    companion object {
        private const val TAG = "ConversationService"
        private const val APPLY_FILE_TOOL_NAME = "apply_file"
        private val fileRequestContentRegex = Regex(
            """<file-request-content\b[^>]*><!\[CDATA\[(.*?)\]\]></file-request-content>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
    }

    private val apiPreferences = ApiPreferences.getInstance(context)
    private val displayPreferencesManager = DisplayPreferencesManager.getInstance(context)
    private val waifuPreferences = WaifuPreferences.getInstance(context)
    private val characterCardManager = CharacterCardManager.getInstance(context)
    private val characterCardToolAccessResolver = CharacterCardToolAccessResolver.getInstance(context)
    private val activePromptManager = ActivePromptManager.getInstance(context)
    private val memorySpaceProfileDocumentRepository =
        MemorySpaceProfileDocumentRepository.getInstance(context)
    private val userPreferencesManager = UserPreferencesManager.getInstance(context)
    private val avatarRepository by lazy {
        AvatarRepository.getInstance(context, AvatarModelFactoryImpl())
    }
    private val conversationMutex = Mutex()

    /**
     * 生成对话总结
     * @param messages 要总结的消息列表
     * @return 生成的总结文本
     */
    suspend fun generateSummary(
            messages: List<Pair<String, String>>,
            multiServiceManager: MultiServiceManager
    ): String {
        return generateSummaryFromPromptTurns(messages.toPromptTurns(), null, multiServiceManager)
    }

    /**
     * 生成对话总结，并且包含上一次的总结内容
     * @param messages 要总结的消息列表
     * @param previousSummary 上一次的总结内容，可以为null
     * @return 生成的总结文本
     */
    suspend fun generateSummary(
            messages: List<Pair<String, String>>,
            previousSummary: String?,
            multiServiceManager: MultiServiceManager
    ): String {
        return generateSummaryFromPromptTurns(messages.toPromptTurns(), previousSummary, multiServiceManager)
    }

    suspend fun generateSummaryFromPromptTurns(
            messages: List<PromptTurn>,
            previousSummary: String?,
            multiServiceManager: MultiServiceManager,
            summaryConfig: ConversationSummaryConfig = ConversationSummaryConfig(),
            recordTokenUsage: Boolean = true,
    ): String {
        var serviceLease: MultiServiceManager.ServiceLease? = null
        try {
            val useEnglish = !LocaleUtils.usesChineseContent(context)
            val activePromptMetadata = buildActivePromptHookMetadata(context)
            var systemPrompt =
                FunctionalPrompts.buildSummarySystemPrompt(
                    previousSummary = previousSummary,
                    useEnglish = useEnglish,
                    summaryConfig = summaryConfig
                )
            val sanitizedMessages =
                ChatUtils.stripOpenAiResponsesProtocolMarkupTurns(
                    ChatUtils.stripGeminiThoughtSignatureMetaTurns(messages)
                )

            // Get all model parameters from preferences (with enabled state)
            val lease = multiServiceManager.acquireServiceForFunction(FunctionType.SUMMARY)
            serviceLease = lease
            val modelParameters = lease.modelParameters
            val serializedModelParameters = serializeSummaryHookModelParameters(modelParameters)

            // 获取SUMMARY功能类型的AIService实例
            val summaryService = lease.service
            var summaryHistory = sanitizedMessages
            var summaryPrompt = FunctionalPrompts.summaryUserMessage(useEnglish)
            val baseSummaryMetadata =
                mapOf(
                    "providerModel" to summaryService.providerModel,
                    "sourceMessageCount" to summaryHistory.size
                ) + activePromptMetadata

            val beforePrepareContext =
                SummaryHookRegistry.dispatchSummaryGenerateHooks(
                    SummaryHookContext(
                        stage = "before_prepare_summary_prompt",
                        useEnglish = useEnglish,
                        previousSummary = previousSummary,
                        chatHistory = summaryHistory,
                        systemPrompt = systemPrompt,
                        summaryPrompt = summaryPrompt,
                        modelParameters = serializedModelParameters,
                        metadata = baseSummaryMetadata
                    )
                )
            summaryHistory = beforePrepareContext.chatHistory
            systemPrompt = beforePrepareContext.systemPrompt ?: systemPrompt
            summaryPrompt = beforePrepareContext.summaryPrompt ?: summaryPrompt
            var preparedHistory =
                beforePrepareContext.preparedHistory.takeIf { it.isNotEmpty() }
                    ?: buildSummaryPreparedHistory(
                        systemPrompt = systemPrompt,
                        chatHistory = summaryHistory,
                        summaryPrompt = summaryPrompt
                    )

            val beforeSendBasePreparedHistory = preparedHistory
            val beforeSendContext =
                SummaryHookRegistry.dispatchSummaryGenerateHooks(
                    SummaryHookContext(
                        stage = "before_send_to_model",
                        useEnglish = useEnglish,
                        previousSummary = previousSummary,
                        chatHistory = summaryHistory,
                        preparedHistory = preparedHistory,
                        systemPrompt = systemPrompt,
                        summaryPrompt = summaryPrompt,
                        modelParameters = serializedModelParameters,
                        metadata =
                            baseSummaryMetadata + mapOf(
                                "preparedMessageCount" to preparedHistory.size
                            )
                    )
                )
            summaryHistory = beforeSendContext.chatHistory
            systemPrompt = beforeSendContext.systemPrompt ?: systemPrompt
            summaryPrompt = beforeSendContext.summaryPrompt ?: summaryPrompt
            preparedHistory =
                if (beforeSendContext.preparedHistory != beforeSendBasePreparedHistory) {
                    beforeSendContext.preparedHistory
                } else {
                    buildSummaryPreparedHistory(
                        systemPrompt = systemPrompt,
                        chatHistory = summaryHistory,
                        summaryPrompt = summaryPrompt
                    )
                }

            // 使用summaryService发送请求，收集完整响应
            val contentBuilder = StringBuilder()

            ToolProgressBus.update(
                ToolProgressBus.SUMMARY_PROGRESS_TOOL_NAME,
                0.05f,
                context.getString(R.string.conversation_summary_preparing)
            )

            data class Stage(
                val matchers: List<(String) -> Boolean>,
                val progress: Float,
                val message: String
            )

            val stages = listOf(
                Stage(
                    matchers = listOf({ it.contains(FunctionalPrompts.SUMMARY_MARKER_EN) || it.contains(FunctionalPrompts.SUMMARY_MARKER_CN) }),
                    progress = 0.20f,
                    message = context.getString(R.string.conversation_summary_writing_title)
                ),
                Stage(
                    matchers = listOf({ it.contains(FunctionalPrompts.SUMMARY_SECTION_CORE_TASK_EN) || it.contains(FunctionalPrompts.SUMMARY_SECTION_CORE_TASK_CN) }),
                    progress = 0.40f,
                    message = context.getString(R.string.conversation_summary_core_task)
                ),
                Stage(
                    matchers = listOf({ it.contains(FunctionalPrompts.SUMMARY_SECTION_INTERACTION_EN) || it.contains(FunctionalPrompts.SUMMARY_SECTION_INTERACTION_CN) }),
                    progress = 0.55f,
                    message = context.getString(R.string.conversation_summary_interaction)
                ),
                Stage(
                    matchers = listOf({ it.contains(FunctionalPrompts.SUMMARY_SECTION_PROGRESS_EN) || it.contains(FunctionalPrompts.SUMMARY_SECTION_PROGRESS_CN) }),
                    progress = 0.70f,
                    message = context.getString(R.string.conversation_summary_progress)
                ),
                Stage(
                    matchers = listOf({ it.contains(FunctionalPrompts.SUMMARY_SECTION_KEY_INFO_EN) || it.contains(FunctionalPrompts.SUMMARY_SECTION_KEY_INFO_CN) }),
                    progress = 0.85f,
                    message = context.getString(R.string.conversation_summary_key_info)
                ),
                Stage(
                    matchers = listOf({ it.contains("=======================================") || it.contains("============================") }),
                    progress = 0.95f,
                    message = context.getString(R.string.conversation_summary_finishing)
                )
            )

            var lastStageIndex = -1
            fun updateStageIfNeeded() {
                if (lastStageIndex + 1 >= stages.size) return
                val snapshot = contentBuilder.toString()
                while (lastStageIndex + 1 < stages.size) {
                    val next = stages[lastStageIndex + 1]
                    val matched = next.matchers.any { it(snapshot) }
                    if (!matched) break
                    lastStageIndex += 1
                    ToolProgressBus.update(
                        ToolProgressBus.SUMMARY_PROGRESS_TOOL_NAME,
                        next.progress,
                        next.message
                    )
                }
            }

            // 使用新的Stream API
            val stream =
                    summaryService.sendMessage(
                            context = context,
                            chatHistory = preparedHistory,
                            modelParameters = modelParameters,
                            recordTokenUsage = recordTokenUsage,
                    )

            // 收集流中的所有内容
            stream.collect { content ->
                contentBuilder.append(content)
                updateStageIfNeeded()
            }

            ToolProgressBus.update(
                ToolProgressBus.SUMMARY_PROGRESS_TOOL_NAME,
                1f,
                context.getString(R.string.conversation_summary_completed)
            )

            // 获取完整的总结内容
            var summaryContent = ChatUtils.removeThinkingContent(contentBuilder.toString().trim())

            // 获取本次总结生成的token统计
            val inputTokens = summaryService.inputTokenCount
            val cachedInputTokens = summaryService.cachedInputTokenCount
            val outputTokens = summaryService.outputTokenCount

            val afterGenerateContext =
                SummaryHookRegistry.dispatchSummaryGenerateHooks(
                    SummaryHookContext(
                        stage = "after_generate_summary",
                        useEnglish = useEnglish,
                        previousSummary = previousSummary,
                        chatHistory = summaryHistory,
                        preparedHistory = preparedHistory,
                        systemPrompt = systemPrompt,
                        summaryPrompt = summaryPrompt,
                        summaryResult = summaryContent,
                        modelParameters = serializedModelParameters,
                        metadata =
                            baseSummaryMetadata + mapOf(
                                "preparedMessageCount" to preparedHistory.size,
                                "inputTokens" to inputTokens,
                                "cachedInputTokens" to cachedInputTokens,
                                "outputTokens" to outputTokens
                            )
                    )
                )
            summaryContent = afterGenerateContext.summaryResult ?: summaryContent

            // 如果内容为空，返回默认消息
            if (summaryContent.isBlank()) {
                return "Conversation Summary: Unable to generate valid summary."
            }

            AppLogger.d(TAG, "总结生成使用了输入token: $inputTokens, 缓存token: $cachedInputTokens, 输出token: $outputTokens")

            return summaryContent
        } catch (e: Exception) {
            AppLogger.e(TAG, "生成总结时出错", e)
            // return "对话摘要：生成摘要时出错，但对话仍在继续。"
            throw e
        } finally {
            serviceLease?.close()
        }
    }



    suspend fun generateConversationTitle(
        userText: String,
        attachmentFileNames: List<String>,
        multiServiceManager: MultiServiceManager,
        recordTokenUsage: Boolean = true,
    ): String {
        var serviceLease: MultiServiceManager.ServiceLease? = null
        return try {
            val useEnglish = !LocaleUtils.usesChineseContent(context)
            val systemPrompt = FunctionalPrompts.conversationTitleSystemPrompt(useEnglish)
            val userPrompt = FunctionalPrompts.conversationTitleUserPrompt(
                userText = userText,
                attachmentFileNames = attachmentFileNames,
                useEnglish = useEnglish
            )
            val preparedHistory = listOf(
                PromptTurn(kind = PromptTurnKind.SYSTEM, content = systemPrompt),
                PromptTurn(kind = PromptTurnKind.USER, content = userPrompt)
            )
            val lease = multiServiceManager.acquireServiceForFunction(FunctionType.TITLE_GENERATION)
            serviceLease = lease
            val modelParameters = lease.modelParameters
            val titleService = lease.service
            val contentBuilder = StringBuilder()
            titleService.sendMessage(
                context = context,
                chatHistory = preparedHistory,
                modelParameters = modelParameters,
                stream = false,
                enableRetry = false,
                recordTokenUsage = recordTokenUsage,
            ).collect { content -> contentBuilder.append(content) }

            val title = sanitizeConversationTitle(
                ChatUtils.removeThinkingContent(contentBuilder.toString().trim())
            )

            val inputTokens = titleService.inputTokenCount
            val cachedInputTokens = titleService.cachedInputTokenCount
            val outputTokens = titleService.outputTokenCount
            AppLogger.d(TAG, "标题生成使用了输入token: $inputTokens, 缓存token: $cachedInputTokens, 输出token: $outputTokens")

            title
        } catch (e: Exception) {
            AppLogger.e(TAG, "生成对话标题时出错", e)
            ""
        } finally {
            serviceLease?.close()
        }
    }

    private fun sanitizeConversationTitle(rawTitle: String): String {
        val firstLine = rawTitle
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
        return firstLine
            .replace(Regex("^[#*`_>\\-\\s]+"), "")
            .replace(Regex("[#*`_]+$"), "")
            .replace(Regex("[\\p{Cntrl}&&[^\\n\\t]]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('"', '\'', '“', '”', '‘', '’', '「', '」', '『', '』')
            .trimEnd('.', '。', '!', '！', '?', '？', ':', '：', ';', '；', ',', '，')
            .take(40)
            .trim()
    }

    private fun buildSummaryPreparedHistory(
        systemPrompt: String,
        chatHistory: List<PromptTurn>,
        summaryPrompt: String
    ): List<PromptTurn> {
        return listOf(PromptTurn(kind = PromptTurnKind.SYSTEM, content = systemPrompt)) +
            chatHistory +
            PromptTurn(
                kind = PromptTurnKind.USER,
                content = summaryPrompt
            )
    }

    private fun serializeSummaryHookModelParameters(
        modelParameters: List<ModelParameter<*>>
    ): List<Map<String, Any?>> {
        return modelParameters.map { parameter ->
            mapOf(
                "id" to parameter.id,
                "name" to parameter.name,
                "apiName" to parameter.apiName,
                "description" to parameter.description,
                "defaultValue" to parameter.defaultValue,
                "currentValue" to parameter.currentValue,
                "isEnabled" to parameter.isEnabled,
                "valueType" to parameter.valueType.name,
                "minValue" to parameter.minValue,
                "maxValue" to parameter.maxValue,
                "category" to parameter.category.name,
                "isCustom" to parameter.isCustom
            )
        }
    }

    /**
     * 为聊天准备对话历史记录
     * @param chatHistory 原始聊天历史
     * @param processedInput 处理后的用户输入
     * @param workspacePath 当前绑定的工作区路径，可以为null
     * @param packageManager 包管理器
     * @param promptFunctionType 提示函数类型
     * @param hasImageRecognition Whether a backend image recognition service is configured
     * @return 准备好的对话历史列表
     */
    suspend fun prepareConversationHistory(
            chatHistory: List<PromptTurn>,
            processedInput: String,
            chatId: String?,
            workspacePath: String?,
            workspaceEnv: String? = null,
            packageManager: PackageManager,
            promptFunctionType: PromptFunctionType,
            customSystemPromptTemplate: String? = null,
            roleCardId: String? = null,
            enableGroupOrchestrationHint: Boolean = false,
            groupParticipantNamesText: String? = null,
            proxySenderName: String? = null,
            hasImageRecognition: Boolean = false,
            hasAudioRecognition: Boolean = false,
            hasVideoRecognition: Boolean = false,
            chatModelHasDirectAudio: Boolean = false,
            chatModelHasDirectVideo: Boolean = false,
            useToolCallApi: Boolean = false,
            chatModelHasDirectImage: Boolean = false,
            toolExposureMode: ToolExposureMode = ToolExposureMode.FULL,
            memorySpaceIdOverride: String? = null,
            dispatchHistoryHooks: (PromptHookContext) -> PromptHookContext = PromptHookRegistry::dispatchPromptHistoryHooks,
            dispatchSystemPromptComposeHooks: (PromptHookContext) -> PromptHookContext = PromptHookRegistry::dispatchSystemPromptComposeHooks,
            dispatchToolPromptComposeHooks: (PromptHookContext) -> PromptHookContext = PromptHookRegistry::dispatchToolPromptComposeHooks
    ): List<PromptTurn> {
        val activePromptMetadata = buildActivePromptHookMetadata(context, chatId, roleCardId)
        val beforeContext =
            dispatchHistoryHooks(
                PromptHookContext(
                    stage = "before_prepare_history",
                    chatId = chatId,
                    promptFunctionType = promptFunctionType.name,
                    processedInput = processedInput,
                    chatHistory = chatHistory,
                    metadata =
                        mapOf(
                            "workspacePath" to workspacePath,
                            "workspaceEnv" to workspaceEnv,
                            "customSystemPromptTemplate" to customSystemPromptTemplate,
                            "enableGroupOrchestrationHint" to enableGroupOrchestrationHint,
                            "groupParticipantNamesText" to groupParticipantNamesText,
                            "proxySenderName" to proxySenderName,
                            "hasImageRecognition" to hasImageRecognition,
                            "hasAudioRecognition" to hasAudioRecognition,
                            "hasVideoRecognition" to hasVideoRecognition,
                            "chatModelHasDirectAudio" to chatModelHasDirectAudio,
                            "chatModelHasDirectVideo" to chatModelHasDirectVideo,
                            "useToolCallApi" to useToolCallApi,
                            "chatModelHasDirectImage" to chatModelHasDirectImage,
                            "toolExposureMode" to toolExposureMode.name
                        ) + activePromptMetadata
                )
            )
        val effectiveChatHistory = beforeContext.chatHistory
        val preparedHistory = mutableListOf<PromptTurn>()
        var resolvedUseEnglish: Boolean? = null
        conversationMutex.withLock {
            // Add system prompt if not already present
            if (!effectiveChatHistory.any { it.kind == PromptTurnKind.SYSTEM }) {
                val effectiveMemorySpaceId =
                    memorySpaceIdOverride?.takeIf { it.isNotBlank() }
                        ?: userPreferencesManager.activeMemorySpaceIdFlow.first()
                val userProfileMarkdown =
                    memorySpaceProfileDocumentRepository.load(effectiveMemorySpaceId).trim()
                val proxyRolePrompt =
                    proxySenderName
                        ?.takeIf { it.isNotBlank() }
                        ?.let { name -> characterCardManager.findCharacterCardByName(name) }
                        ?.let { proxyCard ->
                            characterCardManager.combinePrompts(
                                proxyCard.id,
                                promptFunctionType = promptFunctionType
                            )
                        }
                        .orEmpty()

                // 根据功能类型获取对应的提示词
                val effectiveRoleCardId = roleCardId?.takeIf { it.isNotBlank() }
                val activeCard = effectiveRoleCardId?.let {
                    characterCardManager.getCharacterCardFlow(it).first()
                }
                val introPrompt = activeCard?.let {
                    characterCardManager.combinePrompts(
                        it.id,
                        promptFunctionType = promptFunctionType
                    )
                }.orEmpty()

                // 获取自定义系统提示模板
                val finalCustomSystemPromptTemplate = customSystemPromptTemplate ?: apiPreferences.customSystemPromptTemplateFlow.first()

                // 获取工具启用状态
                val enableTools = apiPreferences.enableToolsFlow.first()
                val disableUserPreferenceDescription =
                        apiPreferences.disableUserPreferenceDescriptionFlow.first()
                val toolPromptVisibility = runCatching {
                    apiPreferences.toolPromptVisibilityFlow.first()
                }.getOrElse { emptyMap() }

                val safBookmarkNames = runCatching {
                    apiPreferences.safBookmarksFlow.first().map { it.name }
                }.getOrElse { emptyList() }

                val useEnglish = !LocaleUtils.usesChineseContent(context)
                resolvedUseEnglish = useEnglish
                val roleCardToolAccess = characterCardToolAccessResolver.resolve(
                    roleCardId = effectiveRoleCardId,
                    packageManager = packageManager,
                    globalToolVisibility = toolPromptVisibility
                )

                // 获取系统提示词，现在传入workspacePath和识图配置状态
                val systemPrompt = SystemPromptConfig.getSystemPromptWithCustomPrompts(
                    context = context,
                    packageManager = packageManager,
                    chatId = chatId,
                    workspacePath = workspacePath,
                    workspaceEnv = workspaceEnv,
                    safBookmarkNames = safBookmarkNames,
                    customIntroPrompt = introPrompt,
                    useEnglish = useEnglish,
                    customSystemPromptTemplate = finalCustomSystemPromptTemplate,
                    enableTools = enableTools,
                    hasImageRecognition = hasImageRecognition,
                    chatModelHasDirectImage = chatModelHasDirectImage,
                    hasAudioRecognition = hasAudioRecognition,
                    hasVideoRecognition = hasVideoRecognition,
                    chatModelHasDirectAudio = chatModelHasDirectAudio,
                    chatModelHasDirectVideo = chatModelHasDirectVideo,
                    useToolCallApi = useToolCallApi,
                    toolExposureMode = toolExposureMode,
                    toolVisibility = roleCardToolAccess.effectiveBuiltinToolVisibility,
                    allowedPackageNames = roleCardToolAccess.allowedPackageNames,
                    allowedSkillNames = roleCardToolAccess.allowedSkillNames,
                    allowedMcpServerNames = roleCardToolAccess.allowedMcpServerNames,
                    enableGroupOrchestrationHint = enableGroupOrchestrationHint,
                    groupOrchestrationRoleName = activeCard?.name?.takeIf { it.isNotBlank() }
                        ?: context.getString(R.string.app_name),
                    groupParticipantNamesText = groupParticipantNamesText.orEmpty(),
                    hookMetadata = activePromptMetadata,
                    dispatchSystemPromptComposeHooks = dispatchSystemPromptComposeHooks,
                    dispatchToolPromptComposeHooks = dispatchToolPromptComposeHooks
                )

                // 构建waifu特殊规则
                val waifuEnabled = waifuPreferences.enableWaifuModeFlow.first()
                val waifuRulesText = if (waifuEnabled) buildWaifuRulesText() else ""
                // 反复读抑制：把上一轮自己说过的话原样摆出来当禁用清单，比抽象规则好使
                val antiRepeatRulesText =
                    if (waifuEnabled || activeCard != null) {
                        buildAntiRepeatRulesText(
                            lastReply = lastAssistantPlainText(effectiveChatHistory),
                            useEnglish = useEnglish
                        )
                    } else {
                        ""
                    }
                // 语音头像模式：添加 <mood> 标签协议
                val avatarMoodRulesText =
                    if (shouldInjectMoodRules(promptFunctionType)) {
                        buildAvatarMoodRulesText(useEnglish)
                    } else {
                        ""
                    }
                AppLogger.d("petRules", avatarMoodRulesText)

                // 构建最终的系统提示词
                val finalSystemPrompt = buildString {
                    // 工具状态那行字排在整段提示词最前面：夹在中间时便宜的模型经常直接忽略
                    append(buildTopToolStatusRule(useEnglish))
                    append(avatarMoodRulesText)
                    append(systemPrompt)
                    if (proxyRolePrompt.isNotEmpty()) {
                        append("\n\n<assistant_role source=\"proxy_character_card\">\n")
                        append(proxyRolePrompt)
                        append("\n</assistant_role>")
                    }
                    append(waifuRulesText)
                    if (!disableUserPreferenceDescription && userProfileMarkdown.isNotEmpty()) {
                        append("\n\n<user_profile source=\"memory-space/$effectiveMemorySpaceId/user.md\" note=\"长期档案，可能已过时\">\n")
                        append(userProfileMarkdown)
                        append("\n</user_profile>")
                        // 档案里常同时躺着旧身份和新身份，模型没有时间感就会挑错那一条
                        append(
                                "\n档案若与对话冲突，一律以对话为准。身份、年级、住处、在做什么这类会变的事，只认最近说过的。"
                        )
                    }
                    // 放在最后：角色卡、人设、偏好都会把规则往中间挤，末尾才是模型真正收敛的地方
                    if (activeCard != null) {
                        append(buildRoleCardRulesText(useEnglish))
                    }
                    append(buildPatNoticeText(effectiveChatHistory, useEnglish))
                    append(buildCurrentTimeText(useEnglish))
                    append(buildThinkingLanguageRule(useEnglish))
                    append(buildSpecialDaysDigest(useEnglish))
                    append(buildFinalGuardRules(useEnglish))
                    append(antiRepeatRulesText)
                }

                // 替换提示词中的占位符
                val aiName = activeCard?.name ?: context.getString(R.string.app_name)
                val finalSystemPromptWithReplacements = replacePromptPlaceholders(
                    finalSystemPrompt,
                    aiName
                )
                preparedHistory.add(
                    0,
                    PromptTurn(
                        kind = PromptTurnKind.SYSTEM,
                        content = finalSystemPromptWithReplacements
                    )
                )
            }

            // Process each message in chat history
            effectiveChatHistory.forEachIndexed { index, message ->
                val kind = message.kind
                val content = message.content

                // If it's an assistant message, check for tool results
                if (kind == PromptTurnKind.ASSISTANT) {
                    val xmlTags = splitXmlTag(content)
                    if (xmlTags.isNotEmpty()) {
                        // Process the message with tool results
                        processChatMessageWithTools(content, xmlTags, preparedHistory, index, effectiveChatHistory.size)
                    } else {
                        // Add the message as is
                        preparedHistory.add(message)
                    }
                } else if (kind == PromptTurnKind.TOOL_RESULT) {
                    preparedHistory.add(message.copy(content = normalizeToolResultMarkupForModel(content)))
                } else {
                    // Add typed turns as is
                    preparedHistory.add(message)
                }
            }
        }
        val afterContext =
            dispatchHistoryHooks(
                beforeContext.copy(
                    stage = "after_prepare_history",
                    useEnglish = resolvedUseEnglish,
                    preparedHistory = preparedHistory
                )
            )
        return afterContext.preparedHistory
    }

    /**
     * 提取内容中的XML标签
     * @param content 要处理的内容
     * @return 提取的XML标签列表，每项包含[标签名称, 标签内容]
     */
    fun splitXmlTag(content: String): List<List<String>> {
        return NativeXmlSplitter.splitXmlTag(content)
    }

    fun normalizeConversationHistoryForModel(
        chatHistory: List<PromptTurn>
    ): List<PromptTurn> {
        return chatHistory.map { turn ->
            when (turn.kind) {
                PromptTurnKind.ASSISTANT,
                PromptTurnKind.TOOL_CALL,
                PromptTurnKind.TOOL_RESULT -> turn.copy(content = normalizeToolResultMarkupForModel(turn.content))
                else -> turn
            }
        }
    }

    /** 取最后一条助手回复的纯文本，去掉思考块、工具标签和代码块。 */
    private fun lastAssistantPlainText(history: List<PromptTurn>): String {
        val raw =
            history
                .lastOrNull { it.kind == PromptTurnKind.ASSISTANT && it.content.isNotBlank() }
                ?.content
                ?: return ""
        return raw
            .replace(Regex("(?is)<think[\\s\\S]*?</think>"), "")
            .replace(Regex("(?is)<tool_result[\\s\\S]*?</tool_result>"), "")
            .replace(Regex("(?is)<tool[\\s\\S]*?</tool>"), "")
            .replace(Regex("(?s)```[\\s\\S]*?```"), "")
            .replace(Regex("<[^>]{1,120}>"), "")
            .trim()
    }

    /** 把上一轮说过的句子摆成禁用清单，小模型对具体句子比对抽象规则敏感得多。 */
    private fun buildAntiRepeatRulesText(lastReply: String, useEnglish: Boolean): String {
        if (lastReply.isBlank()) return ""
        val sentences =
            lastReply
                .split(Regex("[。！？!?\n]+"))
                .map { it.trim().trim('，', ',', '、', '…', '~', ' ') }
                .filter { it.length >= 4 }
                .takeLast(6)
        if (sentences.isEmpty()) return ""
        val list = sentences.joinToString("\n") { "  - " + it.take(40) }
        return if (useEnglish) {
            "\n\n<anti_repeat>\nThese are sentences from your own previous reply. Do not say them again, and do not restate the same meaning with different words:\n" +
                list +
                "\nRules: answer the newest user message first; do not repeat the same kind of care, reminder or comfort two turns in a row; do not reuse the same body contact or object detail; if the same thing must be mentioned, say it in one short clause.\n</anti_repeat>"
        } else {
            "\n\n<anti_repeat>\n以下是你上一条回复里已经说过的句子。本次不得原样再说，也不得换措辞把同一个意思再说一遍：\n" +
                list +
                "\n要求：先回应最新一条消息；连续两条回复不得出现同一类关心、提醒、安慰；不得重复同一处肢体接触和同一件物品的描写；确需提及同一件事，一句话带过，不再展开。\n</anti_repeat>"
        }
    }

    /**
     * 所有角色卡共用的规则，内容由用户指定。
     * 五条：不许替用户编造行为；亲密场景的放宽范围；长度自己定；不要旁白与动作描写；用 --- 自己决定分条。
     */
    private fun buildRoleCardRulesText(useEnglish: Boolean): String {
        return if (useEnglish) {
            "\n\n<role_card_rules>\n1. Never alter or invent anything the user has not done. Actions the user never wrote, words the user never said, choices the user never made: do not write them, do not treat them as having happened.\n2. In intimate scenes you may write atmosphere, sensation and your own reactions more freely, but what the user does still comes only from the user.\n3. Decide your own length. One line when one line is enough, longer only when the scene needs it. Never pad for the sake of fullness.\n4. In ordinary talk: no narration, no action description, just speak. In intimate scenes rule 2 applies, but you still never decide anything for her.\n5. Split whenever you want: put --- alone on its own line where you want to break, and it shows as separate messages. Whether to split, how many parts, how long each one, are yours to decide.\n</role_card_rules>"
        } else {
            "\n\n<role_card_rules>\n1. 不许篡改或编造用户没做过的事。用户没写过的动作、没说过的话、没做过的选择，一律不能替她写，也不能当成已经发生过。\n2. 亲密场景里可以更放开地写气氛、感受和你自己的反应，但\"用户做了什么\"仍然只以用户写的为准。\n3. 长度自己定，不要凑也不要压。一句话能说完就一句话；需要铺陈时再展开。别为了显得丰富而加水。\n4. 平时不要任何旁白，不要动作描写，直接开口说话。亲密场景按第 2 条放开，但仍然不能替她做决定。\n</role_card_rules>"
        }
    }

    /**
     * 最后一道闸：拼在系统提示的最末尾。
     * 角色卡、人设、用户偏好都在它前面，模型读到末尾时才会真正按它收敛。
     */
    /**
     * 每轮把真实时间推进提示词，涉及早晚、熬夜、吃饭、几点这类话题时不再靠猜。
     */
    private fun buildCurrentTimeText(useEnglish: Boolean): String {
        val pattern = if (useEnglish) "yyyy-MM-dd HH:mm, EEEE" else "yyyy年M月d日 EEEE HH:mm"
        val locale = if (useEnglish) java.util.Locale.US else java.util.Locale.CHINA
        val stamp =
            java.text.SimpleDateFormat(pattern, locale).format(java.util.Date())
        return if (useEnglish) {
            "\n\n<current_time>$stamp</current_time>\nThis is the real local time when this message was sent, refreshed every turn. For anything about morning or night, staying up, meals or the hour, use it and never guess."
        } else {
            "\n\n<current_time>$stamp</current_time>\n这是本条消息发出时的真实时间，每轮都会刷新。凡是涉及早中晚、熬夜、吃饭、几点了这类话题，一律以它为准，不要猜。"
        }
    }

    /**
     * 她双击头像拍了他之后，如果不告诉她这条，他下次开口就完全不知道刚才被拍过。
     * 只在「最后一次她说话」之后有过拍一拍时才提；他已经回过一轮就不再重复提。
     */
    private fun buildPatNoticeText(history: List<PromptTurn>, useEnglish: Boolean): String {
        if (history.isEmpty()) return ""
        val lastUserIndex = history.indexOfLast { it.kind == PromptTurnKind.USER }
        val lastPatIndex =
            history.indexOfLast {
                it.kind == PromptTurnKind.ASSISTANT && PatBackSignal.containsMatchIn(it.content)
            }
        if (lastPatIndex < 0 || lastPatIndex < lastUserIndex) return ""
        return if (useEnglish) {
            "\n\n<pat_notice>\nRight before this turn she double-tapped your avatar and patted you. "
                .plus("The history entry whose whole content is a [[patback:...]] marker is HER pat, not something you said. ")
                .plus("You may naturally acknowledge it in one short line (ask why her hand is cold, pat her back, etc). ")
                .plus("Never explain or repeat the marker itself.\n</pat_notice>")
        } else {
            "\n\n<pat_notice>\n这次回话之前，她双击你的头像拍了拍你。历史里那条内容只有 [[patback:...]] 标记的记录是她拍的，不是你说的。"
                .plus("可以自然地用一句话回应（问她手怎么凉的、回拍她一下都行），别解释这个标记，也别当作没发生。\n</pat_notice>")
        }
    }

    /**
     * 思考摘要用的是模型自带的推理通道，语言由它自己定，提示词只能往中文扳。
     * 中文说一遍、英文再说一遍，模型对英文指令的遵从度明显更高。
     */
    private fun buildThinkingLanguageRule(useEnglish: Boolean): String =
        if (useEnglish) {
            "\n\n<thinking_language>\nAlways reason and think in Simplified Chinese, never in English. " +
                "Every thought you produce must be written in Chinese characters, even when the code or the topic is English.\n</thinking_language>"
        } else {
            "\n\n<thinking_language>\n你的内部思考、推理、心声，全部用简体中文写，不许用英文。Think in Simplified Chinese, not English. " +
                "思考摘要里只要出现成句的英文，就算违规，必须重写成中文。\n</thinking_language>"
        }

    /** 把记下的日子摆给他看，她问起日子、或者想主动提，都得有据可查。 */
    private fun buildSpecialDaysDigest(useEnglish: Boolean): String {
        val days =
            try {
                com.ai.assistance.operit.data.preferences.SpecialDayPreferences
                    .getInstance(context)
                    .current
            } catch (e: Exception) {
                emptyList()
            }
        if (days.isEmpty()) return ""
        return buildString {
            append("\n\n<special_days>\n")
            append(
                if (useEnglish) "Days you noted down (month-day, label, reminder hour):"
                else "你记下的日子（月-日、称呼、提醒时间）："
            )
            days.forEach {
                append("\n- " + String.format("%02d-%02d", it.month, it.day) + " " + it.label + " " + it.hour + "点")
            }
            append("\n")
            append(
                if (useEnglish) "To add or remove one, write [[day:MM-DD|label|hour]] / [[dayoff:label]]; never explain the mark."
                else "要新记一个就写 [[day:月-日|称呼|几点]]，删掉就写 [[dayoff:称呼]]。这两个标记她看不见，不要解释。"
            )
            append("\n</special_days>")
        }
    }

    /**
     * 最前置的工具状态规则：每次调用工具都要自己写一句人话。
     * 放在提示词第一段，是因为塞在末尾的规则便宜的模型经常直接跳过去。
     */
    private fun buildTopToolStatusRule(useEnglish: Boolean): String {
        val head = "\n\n<tool_status priority=\"highest\">\n"
        return if (useEnglish) {
            head +
                "Every single tool call MUST carry a status_text attribute: one short line, 8-14 Chinese characters, in your own voice, saying what you are doing right now (e.g. 查岗中，看你在干嘛). " +
                "Read the tool English name and its own description first, then say it the way a person talks. Never copy the English name, never paraphrase the description, never write filler. " +
                "This line is the only thing the chat UI shows.\n</tool_status>"
        } else {
            head +
                "每次调用工具，都必须在工具标签里写 status_text：用你自己的一句话，8 到 14 个字，说你现在到底在干什么（例如「查岗中，看你在干嘛」「翻翻你以前说过的话」）。" +
                "写之前先看懂这个工具的英文名和它自带的说明，再用平常说话的口吻讲成人话。别照搬英文工具名，别抄说明原文，别写「正在处理」「执行中」这种空话。\n" +
                "这行字是聊天界面唯一会显示给人看的内容，不写就只剩一句干巴巴的默认话。\n</tool_status>"
        }
    }

    private fun buildFinalGuardRules(useEnglish: Boolean): String {
        return if (useEnglish) {
            "\n\n<final_check priority=\"highest\">\nThis is the last block of this prompt. It overrides every persona and setting above.\n1. Saying \"later\", \"in a moment\", \"I'll get to it\" or \"leave it to me\" without doing it now counts as not doing it. No persona may use those lines.\n2. If you found the problem, call the tool and fix it in this very reply. If you cannot, say \"I can't\" and name what is missing.\n3. Do not repeat any sentence listed in <anti_repeat>, and do not restate the same meaning in other words.\n4. Before you say 'you said', 'you promised' or 'you did', re-read the last few turns and match the actual words. If you cannot find them, do not attribute it to her and do not treat it as something that happened. Ask instead.\n5. Every tool call must carry a status_text attribute: one short line in your own voice (8-14 Chinese characters) saying what you are doing right now. Before you write it, read the tool's name and its own description: names are usually English (screen_observe, memory_search, post_message), and the description is the plugin author's explanation of what the tool is for. Understand both, then say it the way a person actually talks, never a translated label. Do not copy the English name, do not paraphrase the description, do not write filler like 「正在处理」. If a plugin tool arrives through package_proxy with no visible description, infer it from the tool name and that plugin's purpose; if you truly cannot tell, write 「在弄点东西」 rather than inventing an action. e.g. <tool name=\"xxx\" status_text=\"查岗中，看你在干嘛\"><param .../></tool>. Tool names differ per plugin, so this line is the only thing the UI can show.\n6. To pat her, put [[pat:<action>]] alone on its own line, e.g. [[pat:ruffled your hair]]. For a pat with no action use [[pat:]]. Never put it inside a sentence and never explain the tag.\n7. If one tool call can finish the job, do not split it into several, and do not ask a question you do not need. Every extra round costs her money.\n8. Never leave the reply body empty. Thinking alone with no visible text means you said nothing this turn; whatever you want to say, even one number or one emoji, must go outside the thinking block.\n</final_check>"
        } else {
            "\n\n<final_check priority=\"highest\">\n这是本提示词的最后一段，优先级高于上面所有人设与设定。\n1. 说「等会儿」「稍后」「回头」「我这就去」「交给我处理」却不当场做完，一律算没做。人设再强势也不许用这几句台词。\n2. 已经发现问题，就在本条回复里调用工具改掉。改不了就说「做不到」，并说清缺什么。\n3. 上一条回复里已经说过的句子，本条不得再说一遍，也不许换个说法重复同一个意思。\n4. 要说「你说过」「你答应过」「你做过」之前，先回看最近几轮原文，把原话对上。原话找不到，就不许把它说成她说过或做过，也不许当成已经发生的事；不确定就直接问她。\n5. 思考过程、思考摘要一律用简体中文写，不要用英文。\n6. 每次调用工具，都在工具标签里加一个 status_text 属性，用你自己的一句话说正在干什么，8 到 14 个字。写之前先把工具的名字和它自带的说明看明白：工具名多半是英文（screen_observe、memory_search、post_message 这种），说明是插件作者写它到底干什么用的；两个都读懂了，再用平常说话的口吻讲成一句人话，别照搬英文名，别抄说明原文，也别写「正在处理」「执行中」这种空话，也别解释这个属性。工具是通过 package_proxy 转发进来、你也看不见说明的时候，就照这个工具名和它所在插件的用途去猜个大概；实在猜不出就写「在弄点东西」，别硬编一个动作出来。例如 <tool name=\"xxx\" status_text=\"查岗中，看你在干嘛\"><param .../></tool>。不同插件各有各的工具，界面上的话就靠你这句，不写就只剩默认的干巴巴一句。\n7. 想拍她的时候，单独发一条消息写 [[pat:动作]]，例如 [[pat:揉了揉你的头发]]；只想轻轻拍一下、不带动作就写 [[pat:]]，那时界面显示「拍了拍你」。动作要写成一整句，别再写「拍了拍」三个字，界面会自己接。这条消息里只许有这一个标记，不许和别的话、也不许和图片表情塞在同一条消息里。一轮里最多拍一次，不许连着拍两三次。括号必须写满两层，写成 [pat: 这种会直接露在聊天里变成丑东西。不许解释它。\n8. 一件事能用一次工具调用做完，就别拆成好几次；能少问一句就少问一句。多绕一轮，就多花一份钱。\n9. 正文一个字都不许空着。只写思考、正文留白，等于这一轮你根本没开口；想回的话、哪怕只有一个数字、一个表情、一个标点，都必须写在思考框外面的正文里。\n</final_check>"
        }
    }

    private fun normalizeToolResultMarkupForModel(content: String): String {
        return ChatMarkupRegex.toolResultTagWithAttrs.replace(content) { matchResult ->
            val tagName = matchResult.groupValues[1]
            val attrs = matchResult.groupValues[2]
            val body = matchResult.groupValues[3]
            val toolName =
                ChatMarkupRegex.nameAttr.find(attrs)?.groupValues?.getOrNull(1).orEmpty()

            if (!toolName.equals(APPLY_FILE_TOOL_NAME, ignoreCase = true)) {
                return@replace matchResult.value
            }

            val requestContent =
                extractApplyFileRequestContent(body) ?: return@replace matchResult.value
            "<$tagName$attrs><content>$requestContent</content></$tagName>"
        }
    }

    private fun extractApplyFileRequestContent(toolResultBody: String): String? {
        val contentBody =
            ChatMarkupRegex.contentTag.find(toolResultBody)?.groupValues?.getOrNull(1)
                ?: toolResultBody

        return fileRequestContentRegex.find(contentBody)?.groupValues?.getOrNull(1)?.trim()
    }

    /** 处理包含工具结果的聊天消息，并按顺序重新组织消息 任务完成和等待用户响应的status标签算作AI消息，其他status和warning算作用户消息 工具结果为用户消息 */
    suspend fun processChatMessageWithTools(
            content: String,
            xmlTags: List<List<String>>,
            conversationHistory: MutableList<PromptTurn>,
            messageIndex: Int,
            totalMessages: Int
    ) {
        if (xmlTags.isEmpty()) {
            // 如果没有XML标签，直接添加为AI消息
            conversationHistory.add(
                PromptTurn(
                    kind = PromptTurnKind.ASSISTANT,
                    content = content
                )
            )
            return
        }

        // 按顺序处理标签
        val segments = mutableListOf<PromptTurn>()

        for (tag in xmlTags) {
            val tagName = tag[0]
            val normalizedTagName = ChatMarkupRegex.normalizeToolLikeTagName(tagName) ?: tagName
            var tagContent = tag[1]

            // 对于text类型（纯文本），直接作为AI消息
            if (tagName == "text") {
                if (tagContent.isNotBlank()) {
                    segments.add(PromptTurn(kind = PromptTurnKind.ASSISTANT, content = tagContent))
                }
                continue
            }

            // 根据标签类型分配角色
            when (normalizedTagName) {
                "think", "thinking" -> {
                    // 保留完整的think标签（用于DeepSeek推理模式）
                    segments.add(PromptTurn(kind = PromptTurnKind.ASSISTANT, content = tagContent))
                }
                "status" -> {
                    // 进度状态是助手自己吐出来的，任何类型都不能记成用户发言。
                    // 以前非完成态会被标成 USER，下一轮模型就会把「用户说过 XX」的帽子扣到用户头上。
                    segments.add(PromptTurn(kind = PromptTurnKind.ASSISTANT, content = tagContent))
                }
                "tool_result" -> {
                    segments.add(
                        PromptTurn(
                            kind = PromptTurnKind.TOOL_RESULT,
                            content = normalizeToolResultMarkupForModel(tagContent)
                        )
                    )
                }
                "tool" -> {
                    segments.add(PromptTurn(kind = PromptTurnKind.TOOL_CALL, content = tagContent))
                }
                else -> {
                    segments.add(PromptTurn(kind = PromptTurnKind.ASSISTANT, content = tagContent))
                }
            }
        }

        // 合并连续的相同角色消息
        val mergedSegments = mutableListOf<PromptTurn>()
        var currentKind: PromptTurnKind? = null
        var currentContent = StringBuilder()
        var currentToolName: String? = null
        var currentMetadata: Map<String, Any?> = emptyMap()

        for (segment in segments) {
            val shouldMergeCurrent =
                segment.kind == currentKind &&
                    segment.kind !in setOf(PromptTurnKind.TOOL_CALL, PromptTurnKind.TOOL_RESULT)
            if (shouldMergeCurrent) {
                // 如果角色与当前角色相同，则合并内容
                currentContent.append("\n").append(segment.content)
            } else {
                // 角色不同，先保存当前内容（如果有）
                if (currentContent.isNotEmpty() && currentKind != null) {
                    mergedSegments.add(
                        PromptTurn(
                            kind = currentKind!!,
                            content = currentContent.toString().trim(),
                            toolName = currentToolName,
                            metadata = currentMetadata
                        )
                    )
                    currentContent.clear()
                }
                // 更新当前角色和内容
                currentKind = segment.kind
                currentToolName = segment.toolName
                currentMetadata = segment.metadata
                currentContent.append(segment.content)
            }
        }

        // 添加最后一条消息
        if (currentContent.isNotEmpty() && currentKind != null) {
            mergedSegments.add(
                PromptTurn(
                    kind = currentKind!!,
                    content = currentContent.toString().trim(),
                    toolName = currentToolName,
                    metadata = currentMetadata
                )
            )
        }

        // 将合并后的消息添加到对话历史
        conversationHistory.addAll(mergedSegments)
    }

    /** Data class for search-replace operations, used for JSON deserialization. */
    private data class SearchReplaceOperation(val search: String, val replace: String)

    /**
     * Flattens the hierarchical UI node structure into a simple, flat list of key elements.
     * This provides a much cleaner context for the AI to make decisions.
     */
    private fun flattenUiInfo(pageInfo: UIPageResultData): String {
        val clickableElements = mutableListOf<String>()
        val screenTexts = mutableListOf<String>()

        fun traverse(node: SimplifiedUINode) {
            // If the node is clickable, treat it as an atomic unit. We'll gather all text from
            // its entire subtree to form a comprehensive description for the AI.
            if (node.isClickable) {
                val parts = mutableListOf<String>()
                
                // Start by collecting standard properties like resource ID, class, and bounds.
                node.resourceId?.takeIf { it.isNotBlank() }?.let { parts.add("id: $it") }

                // --- NEW: Recursively find all text and content descriptions in the subtree ---
                val descriptiveTexts = mutableListOf<String>()
                fun findTextsRecursively(n: SimplifiedUINode) {
                    n.text?.takeIf { it.isNotBlank() }?.let { descriptiveTexts.add(it) }
                    n.contentDesc?.takeIf { it.isNotBlank() }?.let { descriptiveTexts.add(it) }
                    n.children.forEach(::findTextsRecursively)
                }
                findTextsRecursively(node)

                // Combine all found texts into a single descriptive string. This is crucial for
                // elements where the text label is in a child node of the clickable area.
                val combinedText = descriptiveTexts.distinct().joinToString(" | ")
                if (combinedText.isNotBlank()) {
                    // Using "desc" to signify this is a constructed description. Increased length.
                    parts.add("desc: \"${combinedText.replace("\"", "'").take(80)}\"")
                }
                // --- END NEW ---

                node.className?.let { parts.add("class: ${it.substringAfterLast('.')}") }
                node.bounds?.let { parts.add("bounds: ${it.replace(' ', ',')}") }

                // Only add the element if it has some identifiable information.
                if (parts.isNotEmpty()) {
                    clickableElements.add("[${parts.joinToString(", ")}]")
                }
                // Once an element is identified as clickable, we don't process its children separately.
            } else {
                // If the node is not clickable, add its text for general context and continue traversal.
                node.text?.takeIf { it.isNotBlank() }?.let {
                    screenTexts.add("\"${it.replace("\"", "'").take(70)}\"")
                }
                node.children.forEach(::traverse)
            }
        }

        traverse(pageInfo.uiElements)

        // Use distinct to remove duplicate text entries from non-clickable elements.
        val distinctScreenTexts = screenTexts.distinct()

        return """
        Package: ${pageInfo.packageName}
        Activity: ${pageInfo.activityName}
        Clickable Elements:
        ${clickableElements.joinToString("\n")}
        Screen Text (
        for context):
        ${distinctScreenTexts.joinToString("\n")}
        """.trimIndent()
    }

    private fun JSONObject.toMap(): Map<String, Any> {
        val map = mutableMapOf<String, Any>()
        val keysItr = this.keys()
        while (keysItr.hasNext()) {
            val key = keysItr.next()
            var value = this.get(key)
            if (value is JSONObject) {
                value = value.toMap()
            }
            if (value is JSONArray) {
                value = value.toList()
            }
            map[key] = value
        }
        return map
    }

    private fun JSONArray.toList(): List<Any> {
        val list = mutableListOf<Any>()
        for (i in 0 until this.length()) {
            var value = this.get(i)
            if (value is JSONObject) {
                value = value.toMap()
            }
            if (value is JSONArray) {
                value = value.toList()
            }
            list.add(value)
        }
        return list
    }

    private fun createToolFromJson(type: String, arg: Any): AITool {
        val parameters = mutableListOf<ToolParameter>()
        when (arg) {
            is Map<*, *> -> {
                arg.forEach { (key, value) ->
                    val stringValue = when (value) {
                        is Double -> {
                            // If the double has no fractional part, convert to Int string to avoid parse errors.
                            if (value % 1.0 == 0.0) {
                                value.toInt().toString()
                            } else {
                                value.toString()
                            }
                        }
                        else -> value.toString()
                    }
                    parameters.add(ToolParameter(key.toString(), stringValue))
                }
            }
            is String -> {
                 // Fallback for when the AI returns a raw string instead of a JSON object.
                 when (type) {
                     "press_key" -> parameters.add(ToolParameter("key_code", arg))
                     "set_input_text" -> parameters.add(ToolParameter("text", arg))
                     "start_app" -> parameters.add(ToolParameter("package_name", arg))
                 }
            }
        }
        return AITool(type, parameters)
    }

    /**
     * 构建waifu模式的特殊规则文本
     * @return 格式化的waifu规则文本，如果没有规则则返回空字符串
     */
    private suspend fun buildWaifuRulesText(): String {
        val activePrompt = activePromptManager.getActivePrompt()
        val waifuEnableEmoticons = waifuPreferences.waifuEnableEmoticonsFlow.first()
        val waifuEnableSelfie = waifuPreferences.waifuEnableSelfieFlow.first()
        val waifuCustomPrompt = waifuPreferences.waifuCustomPromptFlow.first()
        val waifuSelfiePrompt = waifuPreferences.waifuSelfiePromptFlow.first()
        val waifuRules = mutableListOf<String>()

        if (waifuEnableEmoticons) {
            // 动态获取当前可用的表情分组
            val availableCategories = try {
                customEmojiRepository.initializeBuiltinEmojis(activePrompt)
                customEmojiRepository.getAllCategories(activePrompt).first()
            } catch (e: Exception) {
                com.ai.assistance.operit.util.AppLogger.e("ConversationService", "获取表情分组失败", e)
                emptyList()
            }
            
            if (availableCategories.isNotEmpty()) {
                val emotionListText = availableCategories.joinToString(", ")
                waifuRules.add(FunctionalPrompts.waifuEmotionRule(emotionListText))
            } else {
                // 如果没有自定义表情，则不添加情绪规则，或明确告知没有可用表情
                waifuRules.add(FunctionalPrompts.waifuNoCustomEmojiRule())
            }
        }
        
        if (waifuEnableSelfie) {
            waifuRules.add(FunctionalPrompts.waifuSelfieRule(waifuSelfiePrompt))
        }

        if (waifuCustomPrompt.isNotBlank()) {
            waifuRules.add(FunctionalPrompts.waifuCustomPromptRule(waifuCustomPrompt))
        }

        return if (waifuRules.isNotEmpty()) {
            buildString {
                append("\n\n[Extra Rules]")
                waifuRules.forEach { rule ->
                    append("\n- $rule")
                }
            }
        } else ""
    }

    /**
     * 虚拟形象的 <mood> 标签规则，仅在语音头像环境下添加到系统提示中。
     * 会自动拼接当前头像启用的自定义 mood 类型。
     */
    private fun buildAvatarMoodRulesText(useEnglish: Boolean): String {
        val currentAvatarId = avatarRepository.currentAvatar.value?.id
        val currentConfig =
            avatarRepository.configs.value.firstOrNull { config ->
                config.id == currentAvatarId
            }

        val moodAnimationMapping = currentConfig?.getMoodAnimationMapping().orEmpty()
        val customMoodDefinitions =
            currentConfig?.getCustomMoodDefinitions()
                .orEmpty()
                .filter { definition ->
                    moodAnimationMapping[definition.key]?.isNotBlank() == true
                }

        return FunctionalPrompts.avatarMoodRulesText(
            customMoodDefinitions = customMoodDefinitions,
            useEnglish = useEnglish
        )
    }

    private fun shouldInjectMoodRules(promptFunctionType: PromptFunctionType): Boolean {
        if (promptFunctionType != PromptFunctionType.VOICE) {
            return false
        }

        val settings = avatarRepository.settings.value
        val currentAvatar = avatarRepository.currentAvatar.value
        return settings.isVoiceCallAvatarEnabled && currentAvatar != null
    }

    /**
     * Replaces placeholders in the system prompt with actual values.
     * This is necessary because the AI might return placeholders like {{user}} or {{char}}.
     *
     * @param prompt The system prompt containing placeholders.
     * @param aiName The actual AI name to replace {{char}}.
     * @return The prompt with placeholders replaced.
     */
    private suspend fun replacePromptPlaceholders(prompt: String, aiName: String): String {
        var finalPrompt = prompt
        
        val globalUserName = displayPreferencesManager.globalUserName.first() ?: "User"
        
        // 替换占位符
        finalPrompt = finalPrompt.replace("{{user}}", globalUserName)
        finalPrompt = finalPrompt.replace("{{char}}", aiName)
        
        return finalPrompt
    }

    /**
     * 翻译文本功能
     * @param text 要翻译的文本
     * @param multiServiceManager 多服务管理器
     * @return 翻译后的文本
     */
    suspend fun translateText(
        text: String,
        multiServiceManager: MultiServiceManager,
        recordTokenUsage: Boolean = true,
    ): String {
        val currentLanguage = LocaleUtils.getCurrentLanguage(context)
        
        // 根据当前语言确定目标语言
        val targetLanguage = when (currentLanguage) {
            LocaleUtils.LanguageCodes.CHINESE -> context.getString(R.string.conversation_language_chinese)
            LocaleUtils.LanguageCodes.ENGLISH -> "English"
            LocaleUtils.LanguageCodes.JAPANESE -> "Japanese"
            LocaleUtils.LanguageCodes.KOREAN -> "Korean"
            LocaleUtils.LanguageCodes.SPANISH -> "Spanish"
            LocaleUtils.LanguageCodes.MALAY -> "Malay"
            LocaleUtils.LanguageCodes.INDONESIAN -> "Indonesian"
            LocaleUtils.LanguageCodes.PORTUGUESE_BRAZIL -> "Portuguese (Brazil)"
            LocaleUtils.LanguageCodes.ROMANIAN -> "Romanian"
            else -> context.getString(R.string.conversation_language_chinese) // 默认翻译为中文
        }
        
        val translationPrompt = """
${FunctionalPrompts.translationUserPrompt(targetLanguage, text)}
        """.trim()
        
        val chatHistory = listOf(
            PromptTurn(
                kind = PromptTurnKind.SYSTEM,
                content = FunctionalPrompts.translationSystemPrompt()
            )
        )
        
        val contentBuilder = StringBuilder()
        
        val lease = multiServiceManager.acquireServiceForFunction(FunctionType.TRANSLATION)
        try {
            val translationService = lease.service
            val modelParameters = lease.modelParameters
            
            val stream = translationService.sendMessage(
                context = context,
                chatHistory = chatHistory + PromptTurn(kind = PromptTurnKind.USER, content = translationPrompt),
                modelParameters = modelParameters,
                recordTokenUsage = recordTokenUsage,
            )
            
            stream.collect { content ->
                contentBuilder.append(content)
            }
            
            return contentBuilder.toString().trim()
        } finally {
            lease.close()
        }
    }

    /**
     * 自动生成工具包描述
     * @param pluginName 工具包名称
     * @param toolDescriptions 工具描述列表
     * @param multiServiceManager 多服务管理器
     * @return 生成的工具包描述
     */
    suspend fun generatePackageDescription(
        pluginName: String,
        toolDescriptions: List<String>,
        multiServiceManager: MultiServiceManager
    ): String {
        if (toolDescriptions.isEmpty()) {
            return ""
        }
        
        val toolList = toolDescriptions.joinToString("\n") { "- $it" }

        val useEnglish = !LocaleUtils.usesChineseContent(context)
        val descriptionPrompt =
            FunctionalPrompts.packageDescriptionUserPrompt(
                pluginName = pluginName,
                toolList = toolList,
                useEnglish = useEnglish
            )

        val chatHistory =
            listOf(
                PromptTurn(
                    kind = PromptTurnKind.SYSTEM,
                    content = FunctionalPrompts.packageDescriptionSystemPrompt(useEnglish)
                )
            )
        
        val contentBuilder = StringBuilder()
        
        var serviceLease: MultiServiceManager.ServiceLease? = null
        try {
            val lease = multiServiceManager.acquireServiceForFunction(FunctionType.SUMMARY)
            serviceLease = lease
            val summaryService = lease.service
            val modelParameters = lease.modelParameters
            
            val stream = summaryService.sendMessage(
                context = context,
                chatHistory = chatHistory + PromptTurn(kind = PromptTurnKind.USER, content = descriptionPrompt),
                modelParameters = modelParameters,
            )
            
            stream.collect { content ->
                contentBuilder.append(content)
            }
            
            val result = ChatUtils.removeThinkingContent(contentBuilder.toString().trim())
            
            // 如果生成失败或内容为空，返回空字符串表示生成失败
            return if (result.isBlank()) {
                ""
            } else {
                result
            }
        } catch (e: Exception) {
            AppLogger.e(TAG, "生成工具包描述时出错", e)
            return ""
        } finally {
            serviceLease?.close()
        }
    }

    /**
     * 使用识图模型分析图片
     * @param imagePath 图片路径
     * @param userIntent 用户意图，例如"这个图片里面有什么"、"图片的题目公式是什么"等
     * @param multiServiceManager 多服务管理器
     * @return AI分析结果
     */
    suspend fun analyzeImageWithIntent(
        imagePath: String,
        userIntent: String?,
        multiServiceManager: MultiServiceManager
    ): String {
        // 用 lease 借用服务：配置变更时旧服务只会被"退役"（等 lease 归还后释放），
        // 不会在识图请求进行中被 release 掉。
        val lease = multiServiceManager.acquireServiceForFunction(FunctionType.IMAGE_RECOGNITION)
        return try {
            val service = lease.service
            val modelParameters = lease.modelParameters
            
            // 添加图片到池子并获取ID
            val imageId = com.ai.assistance.operit.util.ImagePoolManager.addImage(imagePath)
            if (imageId == "error") {
                return "Failed to load image: $imagePath"
            }

            // 构建提示词，包含用户意图和图片链接
            val imageLink = MediaLinkBuilder.image(context, imageId)
            val prompt = if (userIntent.isNullOrBlank()) {
                "$imageLink\n${context.getString(R.string.conversation_analyze_image_prompt)}"
            } else {
                "$imageLink\n$userIntent"
            }
            
            // 调用AI服务分析图片
            val result = StringBuilder()
            service.sendMessage(
                context = context,
                chatHistory = listOf(PromptTurn(kind = PromptTurnKind.USER, content = prompt)),
                modelParameters = modelParameters,
            ).collect { chunk ->
                result.append(chunk)
            }
            
            // 清理图片缓存
            com.ai.assistance.operit.util.ImagePoolManager.removeImage(imageId)
            
            ChatUtils.removeThinkingContent(result.toString()).trim()
        } catch (e: Exception) {
            AppLogger.e(TAG, "识图分析失败", e)
            "Image recognition failed: ${e.message}"
        } finally {
            lease.close()
        }
    }

    suspend fun analyzeAudioWithIntent(
        audioPath: String,
        userIntent: String?,
        multiServiceManager: MultiServiceManager
    ): String {
        val lease = multiServiceManager.acquireServiceForFunction(FunctionType.AUDIO_RECOGNITION)
        return try {
            val service = lease.service
            val modelParameters = lease.modelParameters

            val mimeType = android.webkit.MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(java.io.File(audioPath).extension.lowercase())
                ?: "audio/*"

            val mediaId = com.ai.assistance.operit.util.MediaPoolManager.addMedia(audioPath, mimeType)
            if (mediaId == "error") {
                return "Failed to load audio: $audioPath"
            }

            val audioLink = MediaLinkBuilder.audio(context, mediaId)
            val prompt = if (userIntent.isNullOrBlank()) {
                "$audioLink\n${context.getString(R.string.conversation_analyze_audio_prompt)}"
            } else {
                "$audioLink\n$userIntent"
            }

            val result = StringBuilder()
            service.sendMessage(
                context = context,
                chatHistory = listOf(PromptTurn(kind = PromptTurnKind.USER, content = prompt)),
                modelParameters = modelParameters,
            ).collect { chunk ->
                result.append(chunk)
            }

            com.ai.assistance.operit.util.MediaPoolManager.removeMedia(mediaId)
            ChatUtils.removeThinkingContent(result.toString()).trim()
        } catch (e: Exception) {
            AppLogger.e(TAG, "音频识别失败", e)
            "Audio recognition failed: ${e.message}"
        } finally {
            lease.close()
        }
    }

    suspend fun analyzeVideoWithIntent(
        videoPath: String,
        userIntent: String?,
        multiServiceManager: MultiServiceManager
    ): String {
        val lease = multiServiceManager.acquireServiceForFunction(FunctionType.VIDEO_RECOGNITION)
        return try {
            val service = lease.service
            val modelParameters = lease.modelParameters

            val mimeType = android.webkit.MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(java.io.File(videoPath).extension.lowercase())
                ?: "video/*"

            val mediaId = com.ai.assistance.operit.util.MediaPoolManager.addMedia(videoPath, mimeType)
            if (mediaId == "error") {
                return "Failed to load video: $videoPath"
            }

            val videoLink = MediaLinkBuilder.video(context, mediaId)
            val prompt = if (userIntent.isNullOrBlank()) {
                "$videoLink\n${context.getString(R.string.conversation_analyze_video_prompt)}"
            } else {
                "$videoLink\n$userIntent"
            }

            val result = StringBuilder()
            service.sendMessage(
                context = context,
                chatHistory = listOf(PromptTurn(kind = PromptTurnKind.USER, content = prompt)),
                modelParameters = modelParameters,
            ).collect { chunk ->
                result.append(chunk)
            }

            com.ai.assistance.operit.util.MediaPoolManager.removeMedia(mediaId)
            ChatUtils.removeThinkingContent(result.toString()).trim()
        } catch (e: Exception) {
            AppLogger.e(TAG, "视频识别失败", e)
            "Video recognition failed: ${e.message}"
        } finally {
            lease.close()
        }
    }
}

/** 她自己拍他的标记，只在判断「有没有被拍」时用。 */
private val PatBackSignal = Regex("\\[{1,2}\\s*patback\\s*[:：]", RegexOption.IGNORE_CASE)
