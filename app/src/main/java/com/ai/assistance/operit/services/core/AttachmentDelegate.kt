package com.ai.assistance.operit.services.core

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.ai.assistance.operit.R
import com.ai.assistance.operit.core.tools.packTool.PackageManager
import com.ai.assistance.operit.util.AppLogger
import com.ai.assistance.operit.util.OperitPaths
import com.ai.assistance.operit.core.tools.AIToolHandler
import com.ai.assistance.operit.core.tools.DirectoryListingData
import com.ai.assistance.operit.core.tools.FileContentData
import com.ai.assistance.operit.core.tools.FileExistsData
import com.ai.assistance.operit.data.model.AITool
import com.ai.assistance.operit.data.model.AttachmentInfo
import com.ai.assistance.operit.data.model.ToolParameter
import com.ai.assistance.operit.api.chat.voice.VoiceTranscriptionService
import com.ai.assistance.operit.data.skill.SkillRepository
import com.ai.assistance.operit.util.OCRUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import android.webkit.MimeTypeMap
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Manages attachment operations for the chat feature Handles adding, removing, and referencing
 * attachments
 */
class AttachmentDelegate(private val context: Context, private val toolHandler: AIToolHandler) {
    companion object {
        private const val TAG = "AttachmentDelegate"
        private const val OCR_INLINE_INSTRUCTION = "Do not read the file, answer the user\'s question directly based on the attachment content and the user\'s question."
        private const val PACKAGE_ATTACHMENT_PREFIX = "package_attach:"
        private const val WORKSPACE_MENTION_ATTACHMENT_PREFIX = "workspace_mention:"
    }

    // State for attachments
    private val _attachments = MutableStateFlow<List<AttachmentInfo>>(emptyList())
    val attachments: StateFlow<List<AttachmentInfo>> = _attachments
    private val attachmentListLock = Any()
    private val attachmentRevision = java.util.concurrent.atomic.AtomicLong(0L)

    /** 编辑框附件列表的版本号；任何增删改排序都会递增，用于固定一次提交身份。 */
    fun currentRevision(): Long = attachmentRevision.get()

    private fun updateAttachmentList(value: List<AttachmentInfo>) {
        _attachments.value = value
        attachmentRevision.incrementAndGet()
    }

    // Events
    private val _toastEvent = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val toastEvent: SharedFlow<String> = _toastEvent

    /** Adds multiple attachments in one shot (dedup by filePath) */
    fun addAttachments(attachments: List<AttachmentInfo>): List<AttachmentInfo> {
        if (attachments.isEmpty()) return emptyList()
        synchronized(attachmentListLock) {
            val currentList = _attachments.value
            val existingPaths = currentList.mapTo(mutableSetOf()) { it.filePath }
            val usedFileNames = currentList.mapTo(mutableSetOf()) { it.fileName }
            val toAdd =
                    attachments.mapNotNull { incoming ->
                        if (!existingPaths.add(incoming.filePath)) {
                            null
                        } else {
                            val uniqueFileName = uniqueAttachmentFileName(incoming.fileName, usedFileNames)
                            usedFileNames.add(uniqueFileName)
                            if (uniqueFileName == incoming.fileName) {
                                incoming
                            } else {
                                incoming.copy(fileName = uniqueFileName)
                            }
                        }
                    }
            if (toAdd.isNotEmpty()) {
                updateAttachmentList(currentList + toAdd)
            }
            startTranscriptionForAudio(toAdd)
            return toAdd
        }
    }

    private fun appendAttachment(attachment: AttachmentInfo): AttachmentInfo {
        synchronized(attachmentListLock) {
            val currentList = _attachments.value
            val usedFileNames = currentList.mapTo(mutableSetOf()) { it.fileName }
            val uniqueFileName = uniqueAttachmentFileName(attachment.fileName, usedFileNames)
            val attachmentToAdd =
                    if (uniqueFileName == attachment.fileName) {
                        attachment
                    } else {
                        attachment.copy(fileName = uniqueFileName)
                    }
            updateAttachmentList(currentList + attachmentToAdd)
            startTranscriptionForAudio(listOf(attachmentToAdd))
            return attachmentToAdd
        }
    }

    /**
     * 语音附件一进输入框就开始转写。
     *
     * 为什么不等点发送：转写要听完整段音频，一条 30 秒的语音往往要好几秒才出结果。等到点发送
     * 才开始，发送要么卡住、要么只能按超时发一条「转写失败」。入框就开始，等到真正发送时
     * 结果通常早就在了。
     *
     * 只认 `audio/ 类型`：别的附件没有转写这回事。
     */
    private fun startTranscriptionForAudio(attachments: List<AttachmentInfo>) {
        attachments
            .filter { it.filePath.isNotBlank() && it.isAudioAttachment() }
            .forEach { attachment ->
                VoiceTranscriptionService.ensure(context, attachment.filePath)
            }
    }

    private fun replaceAttachmentByPath(attachment: AttachmentInfo) {
        synchronized(attachmentListLock) {
            val currentList = _attachments.value.filterNot { it.filePath == attachment.filePath }
            val usedFileNames = currentList.mapTo(mutableSetOf()) { it.fileName }
            val uniqueFileName = uniqueAttachmentFileName(attachment.fileName, usedFileNames)
            val attachmentToAdd =
                    if (uniqueFileName == attachment.fileName) {
                        attachment
                    } else {
                        attachment.copy(fileName = uniqueFileName)
                    }
            updateAttachmentList(currentList + attachmentToAdd)
        }
    }

    private fun uniqueAttachmentFileName(fileName: String, usedFileNames: Set<String>): String {
        if (!usedFileNames.contains(fileName)) return fileName

        val dotIndex = fileName.lastIndexOf('.')
        val hasExtension = dotIndex > 0 && dotIndex < fileName.lastIndex
        val baseName = if (hasExtension) fileName.substring(0, dotIndex) else fileName
        val extension = if (hasExtension) fileName.substring(dotIndex) else ""

        var index = 2
        var candidate = "${baseName}_$index$extension"
        while (usedFileNames.contains(candidate)) {
            index += 1
            candidate = "${baseName}_$index$extension"
        }
        return candidate
    }

    /**
     * Inserts a reference to an attachment at the current cursor position in the user's message
     * @return the formatted reference string
     */
    fun createAttachmentReference(attachment: AttachmentInfo): String {
        // Generate XML reference for the attachment
        val attachmentRef = StringBuilder("<attachment ")
        attachmentRef.append("id=\"${attachment.filePath}\" ")
        attachmentRef.append("filename=\"${attachment.fileName}\" ")
        attachmentRef.append("type=\"${attachment.mimeType}\" ")

        // Add size property
        if (attachment.fileSize > 0) {
            attachmentRef.append("size=\"${attachment.fileSize}\" ")
        }

        // Add content property (if exists)
        if (attachment.content.isNotEmpty()) {
            attachmentRef.append("content=\"${attachment.content}\" ")
        }

        attachmentRef.append("/>")

        return attachmentRef.toString()
    }

    /** Handles a photo taken by the camera */
    suspend fun handleTakenPhoto(uri: Uri) =
            withContext(Dispatchers.IO) {
                try {
                    val fileName = "camera_${System.currentTimeMillis()}.jpg"
                    val tempFile = createTempFileFromUri(uri, fileName)

                    if (tempFile != null) {
                        AppLogger.d(TAG, "Successfully created temp file from camera URI: ${tempFile.absolutePath}")

                        val attachmentInfo =
                                AttachmentInfo(
                                        filePath = tempFile.absolutePath,
                                        fileName = fileName,
                                        mimeType = "image/jpeg",
                                        fileSize = tempFile.length()
                                )

                        val addedAttachment = appendAttachment(attachmentInfo)

                        _toastEvent.emit(context.getString(R.string.attachment_photo_added, addedAttachment.fileName))
                    } else {
                        AppLogger.e(TAG, "Failed to create temp file from camera URI")
                        _toastEvent.emit(context.getString(R.string.attachment_photo_process_failed))
                    }
                } catch (e: Exception) {
                    _toastEvent.emit(context.getString(R.string.attachment_photo_add_failed, e.message ?: ""))
                    AppLogger.e(TAG, "Error adding photo attachment", e)
                }
            }

    suspend fun attachPackage(packageName: String) =
            withContext(Dispatchers.IO) { attachPackageInternal(packageName) }

    /** Handles a file or image attachment selected by the user 确保在IO线程执行所有文件操作 */
    /**
     * 一次选中的多张图片，按选择顺序占位，然后各读各的、读完整自归位。
     *
     * 为什么不再逐张调 [handleAttachment]：逐张时每张各开一个协程，谁先读完谁先追加，
     * 顺序就变成了文件大小的顺序。这里在选中的那一刻先按原顺序插入占位，读完之后
     * 凭 [AttachmentInfo.placeholderSlot] 填回自己的位置，所以发送顺序与显示序号一致。
     *
     * 占位编号取「列表里最大编号 + 1」，全局唯一：用户连点两次相册会进来两批，
     * 两批编号不能都从 0 开始，否则缩略图条的 LazyRow key 会撞（"slot-0" 重复）。
     *
     * 读取仍然并发——大图不该拖住整批——只是不再影响顺序。
     */
    suspend fun handleImageBatch(sources: List<String>) {
        if (sources.isEmpty()) return
        val placeholders =
                synchronized(attachmentListLock) {
                    val batch =
                            com.ai.assistance.operit.ui.features.chat.components
                                    .placeholderAttachmentsFor(
                                            sources,
                                            startSlot =
                                                    com.ai.assistance.operit.ui.features.chat
                                                            .components
                                                            .nextPlaceholderSlot(_attachments.value),
                                    )
                    updateAttachmentList(_attachments.value + batch)
                    batch
                }

        sources.forEachIndexed { index, source ->
            coroutineScope {
                launch(Dispatchers.IO) {
                    val slotId = placeholders[index].placeholderSlot ?: return@launch
                    val filled = readAttachmentInfo(source) ?: run {
                        // 这张读不出来：把占位撤掉，别让用户以为它还会出现。
                        synchronized(attachmentListLock) {
                            updateAttachmentList(
                                    com.ai.assistance.operit.ui.features.chat.components
                                            .removePlaceholderSlot(_attachments.value, slotId)
                            )
                        }
                        return@launch
                    }
                    synchronized(attachmentListLock) {
                        updateAttachmentList(
                                com.ai.assistance.operit.ui.features.chat.components
                                        .fillAttachmentSlot(
                                                _attachments.value,
                                                filled.copy(placeholderSlot = slotId),
                                        )
                        )
                    }
                    _toastEvent.emit(context.getString(R.string.attachment_added, filled.fileName))
                }
            }
        }
    }

    /**
     * 读取一张图片，返回可用的附件信息；读不出来返回 null。
     *
     * 从 [handleAttachment] 里抽出来的：那边读完会立刻追加进列表，但批量选图时追加的
     * 先后由完成时间决定，所以批量路径要自己拿到结果再决定放哪。
     */
    suspend fun readAttachmentInfo(filePath: String): AttachmentInfo? =
            withContext(Dispatchers.IO) {
                try {
                    var sourceUri: Uri? = null
                    var fileName: String? = null
                    var mimeType: String? = null

                    if (filePath.startsWith("content://")) {
                        val uri = Uri.parse(filePath)
                        sourceUri = uri
                        fileName = getFileNameFromUri(uri)
                        mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
                    } else {
                        val localPath =
                                if (filePath.startsWith("file://")) Uri.parse(filePath).path
                                else filePath
                        if (localPath.isNullOrBlank()) {
                            _toastEvent.emit(context.getString(R.string.attachment_cannot_attach, filePath))
                            return@withContext null
                        }
                        val file = java.io.File(localPath)
                        if (!file.exists()) {
                            _toastEvent.emit(context.getString(R.string.attachment_file_not_exist))
                            return@withContext null
                        }
                        sourceUri = Uri.fromFile(file)
                        fileName = file.name
                        mimeType = getMimeTypeFromPath(localPath) ?: "application/octet-stream"
                    }

                    val resolvedUri = sourceUri
                    val resolvedFileName = fileName
                    val resolvedMimeType = mimeType
                    if (resolvedUri == null ||
                                    resolvedFileName.isNullOrBlank() ||
                                    resolvedMimeType.isNullOrBlank()
                    ) {
                        _toastEvent.emit(context.getString(R.string.attachment_cannot_attach, filePath))
                        return@withContext null
                    }

                    val tempFile = createTempFileFromUri(resolvedUri, resolvedFileName)
                    if (tempFile == null || !tempFile.exists()) {
                        AppLogger.e(TAG, "Failed to create temp file from source: $resolvedUri")
                        _toastEvent.emit(context.getString(R.string.attachment_cannot_attach, resolvedFileName))
                        return@withContext null
                    }

                    AttachmentInfo(
                            filePath = tempFile.absolutePath,
                            fileName = resolvedFileName,
                            mimeType = resolvedMimeType,
                            fileSize = tempFile.length()
                    )
                } catch (e: Exception) {
                    _toastEvent.emit(context.getString(R.string.attachment_add_failed, e.message ?: ""))
                    AppLogger.e(TAG, "Error reading attachment", e)
                    null
                }
            }

    suspend fun handleAttachment(filePath: String) =
            withContext(Dispatchers.IO) {
                try {
                    when {
                        filePath == "screen_capture" -> {
                            captureScreenContent()
                            return@withContext
                        }
                        filePath == "notifications_capture" -> {
                            captureNotifications()
                            return@withContext
                        }
                        filePath == "location_capture" -> {
                            captureLocation()
                            return@withContext
                        }
                        filePath.startsWith(PACKAGE_ATTACHMENT_PREFIX) -> {
                            attachPackageInternal(filePath.removePrefix(PACKAGE_ATTACHMENT_PREFIX).trim())
                            return@withContext
                        }
                    }

                    var sourceUri: Uri? = null
                    var fileName: String? = null
                    var mimeType: String? = null

                    if (filePath.startsWith("content://")) {
                        val uri = Uri.parse(filePath)
                        AppLogger.d(TAG, "Handling content URI: $uri")

                        sourceUri = uri
                        fileName = getFileNameFromUri(uri)
                        mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
                    } else {
                        val localPath = if (filePath.startsWith("file://")) Uri.parse(filePath).path else filePath
                        if (localPath.isNullOrBlank()) {
                            _toastEvent.emit(context.getString(R.string.attachment_cannot_attach, filePath))
                            return@withContext
                        }

                        val file = java.io.File(localPath)
                        if (!file.exists()) {
                            _toastEvent.emit(context.getString(R.string.attachment_file_not_exist))
                            return@withContext
                        }

                        sourceUri = Uri.fromFile(file)
                        fileName = file.name
                        mimeType = getMimeTypeFromPath(localPath) ?: "application/octet-stream"
                    }

                    val resolvedUri = sourceUri
                    val resolvedFileName = fileName
                    val resolvedMimeType = mimeType
                    if (resolvedUri == null || resolvedFileName.isNullOrBlank() || resolvedMimeType.isNullOrBlank()) {
                        _toastEvent.emit(context.getString(R.string.attachment_cannot_attach, filePath))
                        return@withContext
                    }

                    AppLogger.d(TAG, "Copying attachment source to a local temporary file: $resolvedUri")
                    val tempFile = createTempFileFromUri(resolvedUri, resolvedFileName)
                    if (tempFile == null || !tempFile.exists()) {
                        AppLogger.e(TAG, "Failed to create temp file from source: $resolvedUri")
                        _toastEvent.emit(context.getString(R.string.attachment_cannot_attach, resolvedFileName))
                        return@withContext
                    }

                    val attachmentInfo =
                            AttachmentInfo(
                                    filePath = tempFile.absolutePath,
                                    fileName = resolvedFileName,
                                    mimeType = resolvedMimeType,
                                    fileSize = tempFile.length()
                            )
                    val addedAttachment = appendAttachment(attachmentInfo)

                    _toastEvent.emit(context.getString(R.string.attachment_added, addedAttachment.fileName))
                } catch (e: Exception) {
                    _toastEvent.emit(context.getString(R.string.attachment_add_failed, e.message ?: ""))
                    AppLogger.e(TAG, "Error adding attachment", e)
                }
            }

    suspend fun attachPastedText(text: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val externalDir = java.io.File(context.filesDir, "attachments")
                if (!externalDir.exists()) {
                    externalDir.mkdirs()
                }

                val noMediaFile = File(externalDir, ".nomedia")
                if (!noMediaFile.exists()) {
                    noMediaFile.createNewFile()
                }

                val textFile = File.createTempFile("pasted_text_", ".txt", externalDir)
                textFile.writeText(text, Charsets.UTF_8)

                val addedAttachment =
                    appendAttachment(
                        AttachmentInfo(
                            filePath = textFile.absolutePath,
                            fileName = textFile.name,
                            mimeType = "text/plain",
                            fileSize = textFile.length(),
                        )
                    )
                _toastEvent.emit(
                    context.getString(R.string.chat_pasted_text_attached, addedAttachment.fileName)
                )
                true
            } catch (e: Exception) {
                AppLogger.e(TAG, "Error creating pasted text attachment", e)
                _toastEvent.emit(context.getString(R.string.attachment_add_failed, e.message ?: ""))
                false
            }
        }

    /** 从URI创建临时文件 */
    private suspend fun createTempFileFromUri(uri: Uri, fileName: String): java.io.File? =
            withContext(Dispatchers.IO) {
                try {
                    val fileExtension = fileName.substringAfterLast('.', "jpg")

                    // 图片附件要留在聊天记录里，不能放启动即清的 cleanOnExit，
                    // 否则重启后照片被删、气泡只剩文件名（301274.jpg）。
                    // 用应用私有 files/attachments：私有目录不随进程退出清理，
                    // 也不需要 WRITE 权限；下载/导出的副本才用公共目录。
                    val externalDir = java.io.File(context.filesDir, "attachments")

                    // 确保目录存在
                    if (!externalDir.exists()) {
                        externalDir.mkdirs()
                    }

                    // 确保.nomedia文件存在，防止媒体扫描
                    val noMediaFile = java.io.File(externalDir, ".nomedia")
                    if (!noMediaFile.exists()) {
                        noMediaFile.createNewFile()
                    }

                    val tempFile = java.io.File.createTempFile("attachment_", ".$fileExtension", externalDir)

                    context.contentResolver.openInputStream(uri)?.use { input ->
                        tempFile.outputStream().use { output -> input.copyTo(output) }
                    }

                    if (tempFile.exists() && tempFile.length() > 0) {
                        AppLogger.d(TAG, "Successfully created temp image file: ${tempFile.absolutePath}")
                        return@withContext tempFile
                    }

                    return@withContext null
                } catch (e: Exception) {
                    AppLogger.e(TAG, "Failed to create temp file", e)
                    return@withContext null
                }
            }

    private suspend fun attachPackageInternal(packageName: String) {
        if (packageName.isBlank()) {
            _toastEvent.emit(context.getString(R.string.attachment_package_failed, packageName))
            return
        }

        val packageManager = PackageManager.getInstance(context, toolHandler)
        val isStandardPackage =
            packageManager.getAvailablePackages().containsKey(packageName) &&
                !packageManager.isToolPkgContainer(packageName)
        val isSkillPackage =
            SkillRepository.getInstance(context.applicationContext).getAiVisibleSkillPackages().containsKey(packageName)
        val isMcpPackage = packageManager.getAvailableServerPackages().containsKey(packageName)

        if (!isStandardPackage && !isSkillPackage && !isMcpPackage) {
            _toastEvent.emit(context.getString(R.string.attachment_package_failed, packageName))
            return
        }

        if (isStandardPackage) {
            packageManager.enablePackage(packageName)
        }

        val packageContent = packageManager.usePackage(packageName)
        if (isPackageAttachmentError(packageName, packageContent)) {
            AppLogger.w(TAG, "添加包附件失败: $packageName, reason=$packageContent")
            _toastEvent.emit(context.getString(R.string.attachment_package_failed, packageName))
            return
        }

        val attachmentInfo =
            AttachmentInfo(
                filePath = packageAttachmentPath(packageName),
                fileName = packageAttachmentDisplayName(packageName),
                mimeType = "text/plain",
                fileSize = packageContent.length.toLong(),
                content = packageContent
            )
        replaceAttachmentByPath(attachmentInfo)
        _toastEvent.emit(context.getString(R.string.attachment_package_added, packageName))
    }

    fun removePackageAttachment(packageName: String) {
        val normalizedPackageName = packageName.trim()
        if (normalizedPackageName.isEmpty()) return

        removeAttachment(packageAttachmentPath(normalizedPackageName))
    }

    suspend fun attachWorkspaceMention(
        workspacePath: String,
        relativePath: String,
        workspaceEnv: String? = null,
    ) = withContext(Dispatchers.IO) {
        val normalizedRelativePath = normalizeWorkspaceRelativePath(relativePath)
        if (workspacePath.isBlank() || normalizedRelativePath.isBlank()) {
            return@withContext
        }

        val fullPath = buildWorkspaceChildPath(workspacePath, normalizedRelativePath)
        val existsData = readWorkspaceEntryMetadata(fullPath, workspaceEnv)
        if (existsData == null || !existsData.exists) {
            _toastEvent.emit(context.getString(R.string.attachment_file_not_exist))
            return@withContext
        }

        val content =
            if (existsData.isDirectory) {
                buildWorkspaceDirectoryMentionContent(
                    fullPath = fullPath,
                    relativePath = normalizedRelativePath,
                    workspaceEnv = workspaceEnv,
                )
            } else {
                buildWorkspaceFileMentionContent(
                    fullPath = fullPath,
                    relativePath = normalizedRelativePath,
                    workspaceEnv = workspaceEnv,
                )
            }

        val attachmentInfo =
            AttachmentInfo(
                filePath = workspaceMentionAttachmentPath(normalizedRelativePath),
                fileName = normalizedRelativePath,
                mimeType =
                    if (existsData.isDirectory) {
                        "application/vnd.workspace-directory+plain"
                    } else {
                        "text/plain"
                    },
                fileSize = content.length.toLong(),
                content = content,
            )

        replaceAttachmentByPath(attachmentInfo)
    }

    fun removeWorkspaceMentionAttachment(relativePath: String) {
        val normalizedRelativePath = normalizeWorkspaceRelativePath(relativePath)
        if (normalizedRelativePath.isEmpty()) return
        removeAttachment(workspaceMentionAttachmentPath(normalizedRelativePath))
    }

    private fun packageAttachmentPath(packageName: String): String {
        return "$PACKAGE_ATTACHMENT_PREFIX$packageName"
    }

    private fun packageAttachmentDisplayName(packageName: String): String {
        return "包: $packageName"
    }

    private fun workspaceMentionAttachmentPath(relativePath: String): String {
        return "$WORKSPACE_MENTION_ATTACHMENT_PREFIX$relativePath"
    }

    private fun normalizeWorkspaceRelativePath(relativePath: String): String {
        return relativePath.trim().replace('\\', '/').trim('/')
    }

    private fun buildWorkspaceChildPath(workspacePath: String, relativePath: String): String {
        val normalizedRoot = workspacePath.trimEnd('/', '\\')
        val normalizedChild = relativePath.trimStart('/', '\\')
        return if (normalizedRoot.isEmpty()) {
            normalizedChild
        } else {
            "$normalizedRoot/$normalizedChild"
        }
    }

    private suspend fun readWorkspaceEntryMetadata(
        fullPath: String,
        workspaceEnv: String?,
    ): FileExistsData? {
        return if (workspaceEnv.isNullOrBlank()) {
            val file = File(fullPath)
            FileExistsData(
                path = fullPath,
                exists = file.exists(),
                isDirectory = file.isDirectory,
                size = if (file.exists() && !file.isDirectory) file.length() else 0L,
            )
        } else {
            val result =
                toolHandler.executeTool(
                    AITool(
                        name = "file_exists",
                        parameters = listOf(
                            ToolParameter("path", fullPath),
                            ToolParameter("environment", workspaceEnv),
                        ),
                    ),
                )
            result.result as? FileExistsData
        }
    }

    private suspend fun buildWorkspaceFileMentionContent(
        fullPath: String,
        relativePath: String,
        workspaceEnv: String?,
    ): String {
        val parameters =
            buildList {
                add(ToolParameter("path", fullPath))
                add(ToolParameter("text_only", "true"))
                if (!workspaceEnv.isNullOrBlank()) {
                    add(ToolParameter("environment", workspaceEnv))
                }
            }
        val result =
            toolHandler.executeTool(
                AITool(
                    name = "read_file_full",
                    parameters = parameters,
                ),
            )
        val content = (result.result as? FileContentData)?.content.orEmpty()
        return buildString {
            appendLine("Selected workspace file: $relativePath")
            appendLine("This file was referenced via @ mention.")
            appendLine()
            appendLine("File content:")
            append(content)
        }
    }

    private suspend fun buildWorkspaceDirectoryMentionContent(
        fullPath: String,
        relativePath: String,
        workspaceEnv: String?,
    ): String {
        val parameters =
            buildList {
                add(ToolParameter("path", fullPath))
                if (!workspaceEnv.isNullOrBlank()) {
                    add(ToolParameter("environment", workspaceEnv))
                }
            }
        val result =
            toolHandler.executeTool(
                AITool(
                    name = "list_files",
                    parameters = parameters,
                ),
            )
        val listing = result.result as? DirectoryListingData
        return buildString {
            appendLine("Selected workspace directory: $relativePath")
            appendLine("This directory was referenced via @ mention.")
            appendLine()
            appendLine("Directory entries:")
            if (listing == null || listing.entries.isEmpty()) {
                appendLine("(empty)")
            } else {
                listing.entries
                    .sortedWith(
                        compareBy<DirectoryListingData.FileEntry> { !it.isDirectory }
                            .thenBy { it.name.lowercase() },
                    )
                    .forEach { entry ->
                        val kind = if (entry.isDirectory) "[DIR]" else "[FILE]"
                        appendLine("$kind ${entry.name}")
                    }
            }
        }
    }

    private fun isPackageAttachmentError(packageName: String, packageContent: String): Boolean {
        if (packageContent.isBlank()) {
            return true
        }
        return packageContent.startsWith("Package not found: ") ||
            packageContent.startsWith("Failed to load package data for: ") ||
            packageContent.startsWith("Missing required environment variables for package ") ||
            packageContent.startsWith("ToolPkg container '") ||
            packageContent.contains(" is inactive.") ||
            packageContent.startsWith("MCP server '") ||
            packageContent.startsWith("Cannot connect to MCP server") ||
            packageContent.startsWith("Cannot get MCP server configuration") ||
            packageContent == "Skill '$packageName' is set to not show to AI"
    }

    /** Removes an attachment by its file path */
    fun removeAttachment(filePath: String) {
        synchronized(attachmentListLock) {
            updateAttachmentList(_attachments.value.filter { it.filePath != filePath })
        }
    }

    /**
     * 只移除本次已经随消息一起提交（落库）的那几项附件。
     *
     * 按对象身份移除，不按路径：等待落库期间撤掉再重新选择的同路径附件是另一个对象，
     * 必须留在编辑器里；等待期间新加的附件也不动。不删文件、不动图片池、
     * 不碰其他会话的输入。
     */
    fun removeSubmittedAttachments(submitted: List<AttachmentInfo>) {
        if (submitted.isEmpty()) return
        synchronized(attachmentListLock) {
            updateAttachmentList(
                    StagedSubmittedInputPolicy.remainingAttachments(submitted, _attachments.value)
            )
        }
    }

    /**
     * 长按拖动排序：把 [from] 位置的附件搬到 [to] 位置。
     *
     * 顺序就是发送顺序，所以这里只改列表本身，不碰文件。界面上序号立刻跟着变，
     * 消息里图片的先后和发给模型的先后也都从这份列表来，三处不会各自为政。
     */
    fun moveAttachment(from: Int, to: Int) {
        synchronized(attachmentListLock) {
            updateAttachmentList(
                    com.ai.assistance.operit.ui.features.chat.components.moveItem(
                            from = from,
                            to = to,
                            items = _attachments.value,
                    )
            )
        }
    }

    /** Clear all attachments */
    fun clearAttachments() {
        synchronized(attachmentListLock) {
            updateAttachmentList(emptyList())
        }
    }

    /** Update attachments with a new list */
    fun updateAttachments(newAttachments: List<AttachmentInfo>) {
        synchronized(attachmentListLock) {
            updateAttachmentList(newAttachments)
        }
    }

    /**
     * Captures the current screen content and attaches it to the message Uses the get_page_info
     * AITool to retrieve UI structure 确保在IO线程中执行
     */
    suspend fun captureScreenContent() =
            withContext(Dispatchers.IO) {
                try {
                    val screenshotTool = AITool(name = "capture_screenshot", parameters = emptyList())
                    val screenshotResult = toolHandler.executeTool(screenshotTool)
                    if (!screenshotResult.success) {
                        _toastEvent.emit(context.getString(R.string.attachment_screen_content_failed, screenshotResult.error ?: context.getString(R.string.attachment_screenshot_failed)))
                        return@withContext
                    }

                    val screenshotPath = screenshotResult.result.toString().trim()
                    if (screenshotPath.isBlank()) {
                        _toastEvent.emit(context.getString(R.string.attachment_screen_content_failed, context.getString(R.string.attachment_screenshot_failed)))
                        return@withContext
                    }

                    val imageOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(screenshotPath, imageOptions)
                    val screenshotWidth = imageOptions.outWidth
                    val screenshotHeight = imageOptions.outHeight
                    val positionInfo =
                        if (screenshotWidth > 0 && screenshotHeight > 0) {
                            context.getString(R.string.attachment_location_full_screen, screenshotWidth, screenshotHeight)
                        } else {
                            context.getString(R.string.attachment_location_full_screen_simple)
                        }

                    val ocrText = OCRUtils.recognizeText(
                        context = context,
                        uri = Uri.fromFile(File(screenshotPath)),
                        quality = OCRUtils.Quality.HIGH
                    ).trim()

                    if (ocrText.isBlank()) {
                        _toastEvent.emit(context.getString(R.string.attachment_no_screen_text))
                        return@withContext
                    }

                    val captureId = "screen_ocr_${System.currentTimeMillis()}"
                    val content =
                        buildString {
                            append(context.getString(R.string.attachment_screen_content))
                            append(positionInfo)
                            append("\n\n")
                            append(ocrText)
                            append("\n\n")
                            append(OCR_INLINE_INSTRUCTION)
                        }
                    val attachmentInfo =
                        AttachmentInfo(
                            filePath = captureId,
                            fileName = "screen_content.txt",
                            mimeType = "text/plain",
                            fileSize = content.length.toLong(),
                            content = content
                        )

                    appendAttachment(attachmentInfo)

                    _toastEvent.emit(context.getString(R.string.attachment_screen_content_added))

                    // 清理临时截图文件
                    try {
                        File(screenshotPath).delete()
                    } catch (_: Exception) {}
                } catch (e: Exception) {
                    _toastEvent.emit(context.getString(R.string.attachment_screen_content_failed, e.message ?: ""))
                    AppLogger.e(TAG, "Error capturing screen content", e)
                }
            }

    /** 获取设备当前通知并作为附件添加到消息 使用get_notifications AITool获取通知数据 确保在IO线程中执行 */
    suspend fun captureNotifications(limit: Int = 10) =
            withContext(Dispatchers.IO) {
                try {
                    // 创建工具参数
                    val toolParams =
                            listOf(
                                    ToolParameter("limit", limit.toString()),
                                    ToolParameter("include_ongoing", "true")
                            )

                    // 创建工具
                    val notificationsToolTask =
                            AITool(name = "get_notifications", parameters = toolParams)

                    // 执行工具
                    val result = toolHandler.executeTool(notificationsToolTask)

                    if (result.success) {
                        // 生成唯一ID
                        val captureId = "notifications_${System.currentTimeMillis()}"
                        val notificationsContent = result.result.toString()

                        // 创建附件信息
                        val attachmentInfo =
                                AttachmentInfo(
                                        filePath = captureId,
                                        fileName = "notifications.json",
                                        mimeType = "application/json",
                                        fileSize = notificationsContent.length.toLong(),
                                        content = notificationsContent
                                )

                        appendAttachment(attachmentInfo)

                        _toastEvent.emit(context.getString(R.string.attachment_notifications_added))
                    } else {
                        _toastEvent.emit(context.getString(R.string.attachment_notifications_failed, result.error ?: context.getString(R.string.attachment_unknown_error)))
                    }
                } catch (e: Exception) {
                    _toastEvent.emit(context.getString(R.string.attachment_notifications_failed, e.message ?: ""))
                    AppLogger.e(TAG, "Error capturing notifications", e)
                }
            }

    /** 获取设备当前位置并作为附件添加到消息 使用get_device_location AITool获取位置数据 确保在IO线程中执行 */
    suspend fun captureLocation(highAccuracy: Boolean = true) =
            withContext(Dispatchers.IO) {
                try {
                    // 创建工具参数
                    val toolParams =
                            listOf(
                                    ToolParameter("high_accuracy", highAccuracy.toString()),
                                    ToolParameter("timeout", "10") // 10秒超时
                            )

                    // 创建工具
                    val locationToolTask =
                            AITool(name = "get_device_location", parameters = toolParams)

                    // 执行工具
                    val result = toolHandler.executeTool(locationToolTask)

                    if (result.success) {
                        // 生成唯一ID
                        val captureId = "location_${System.currentTimeMillis()}"
                        val locationContent = result.result.toString()

                        // 创建附件信息
                        val attachmentInfo =
                                AttachmentInfo(
                                        filePath = captureId,
                                        fileName = "location.json",
                                        mimeType = "application/json",
                                        fileSize = locationContent.length.toLong(),
                                        content = locationContent
                                )

                        appendAttachment(attachmentInfo)

                        _toastEvent.emit(context.getString(R.string.attachment_location_added))
                    } else {
                        _toastEvent.emit(context.getString(R.string.attachment_location_failed, result.error ?: context.getString(R.string.attachment_unknown_error)))
                    }
                } catch (e: Exception) {
                    _toastEvent.emit(context.getString(R.string.attachment_location_failed, e.message ?: ""))
                    AppLogger.e(TAG, "Error capturing location", e)
                }
            }

    /** 获取当前时间并作为附件添加到消息 */
    suspend fun captureCurrentTime() =
            withContext(Dispatchers.IO) {
                try {
                    val captureId = "time_${System.currentTimeMillis()}"
                    val timeText =
                        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

                    val content = context.getString(R.string.attachment_current_time, timeText)
                    val attachmentInfo =
                        AttachmentInfo(
                            filePath = captureId,
                            fileName = "time.txt",
                            mimeType = "text/plain",
                            fileSize = content.length.toLong(),
                            content = content
                        )

                    appendAttachment(attachmentInfo)

                    _toastEvent.emit(context.getString(R.string.attachment_time_added))
                } catch (e: Exception) {
                    _toastEvent.emit(context.getString(R.string.attachment_time_failed, e.message ?: ""))
                    AppLogger.e(TAG, "Error capturing current time", e)
                }
            }

    /**
     * 捕获记忆文件夹并作为附件添加到消息
     * @param folderPaths 选中的记忆文件夹路径列表
     */
    suspend fun captureMemoryFolders(folderPaths: List<String>) =
            withContext(Dispatchers.IO) {
                try {
                    if (folderPaths.isEmpty()) {
                        _toastEvent.emit(context.getString(R.string.attachment_no_memory_folder))
                        return@withContext
                    }

                    // 生成唯一ID
                    val captureId = "memory_context_${System.currentTimeMillis()}"

                    // 构建XML格式的记忆上下文
                    val memoryContext = buildMemoryContextXml(folderPaths)

                    // 创建附件信息
                    val attachmentInfo =
                            AttachmentInfo(
                                    filePath = captureId,
                                    fileName = "memory_context.xml",
                                    mimeType = "application/xml",
                                    fileSize = memoryContext.length.toLong(),
                                    content = memoryContext
                            )

                    appendAttachment(attachmentInfo)

                    val folderCountText = if (folderPaths.size == 1) {
                        context.getString(R.string.attachment_memory_folder_added, folderPaths[0])
                    } else {
                        context.getString(R.string.attachment_memory_folders_added, folderPaths.size)
                    }
                    _toastEvent.emit(folderCountText)
                } catch (e: Exception) {
                    _toastEvent.emit(context.getString(R.string.attachment_memory_folder_failed, e.message ?: ""))
                    AppLogger.e(TAG, "Error capturing memory folders", e)
                }
            }

    /**
     * 构建记忆上下文XML字符串
     */
    private fun buildMemoryContextXml(folderPaths: List<String>): String {
        val foldersText = folderPaths.joinToString("\n") { "  - $it" }
        val examplePath = folderPaths.firstOrNull() ?: "some/folder/path"

        return """
<memory_context>
 <available_folders>
$foldersText
 </available_folders>
 <instruction>
- **CRITICAL**: To search within the folders listed above, you **MUST** use the `query_memory` tool and provide the `folder_path` parameter.
- The `folder_path` parameter's value **MUST** be one of the paths from the `<available_folders>` list.
- Autonomously decide whether a search is needed and what query to use based on the user's question.
- Example: `<tool name="query_memory"><param name="query">search query</param><param name="folder_path">$examplePath</param></tool>`
 </instruction>
</memory_context>""".trimIndent()
    }

    /** Get file name from content URI */
    private suspend fun getFileNameFromUri(uri: Uri): String =
            withContext(Dispatchers.IO) {
                val contentResolver = context.contentResolver
                var fileName = context.getString(R.string.attachment_unknown_file)

                try {
                    contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val displayNameIndex =
                                    cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (displayNameIndex != -1) {
                                fileName = cursor.getString(displayNameIndex)
                            }
                        }
                    }
                } catch (e: Exception) {
                    AppLogger.e(TAG, "Error getting file name from URI", e)
                }

                return@withContext fileName
            }

    /** Get MIME type from file path */
    private fun getMimeTypeFromPath(filePath: String): String? {
        val extension = filePath.substringAfterLast('.', "").lowercase()
        if (extension.isBlank()) return null
        return when (extension) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "heic" -> "image/heic"
            "txt" -> "text/plain"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "pdf" -> "application/pdf"
            "doc", "docx" -> "application/msword"
            "xls", "xlsx" -> "application/vnd.ms-excel"
            "zip" -> "application/zip"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "m4a" -> "audio/mp4"
            "aac" -> "audio/aac"
            "ogg" -> "audio/ogg"
            "flac" -> "audio/flac"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "3gp" -> "video/3gpp"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        }
    }
}
