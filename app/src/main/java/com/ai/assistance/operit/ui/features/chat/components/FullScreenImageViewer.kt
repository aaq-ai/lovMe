package com.ai.assistance.operit.ui.features.chat.components

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.runtime.produceState
import kotlinx.coroutines.withContext
import com.ai.assistance.operit.util.AppLogger
import kotlinx.coroutines.Dispatchers

/**
 * 一张待看的图片。
 *
 * 聊天里的图片来自图片池，输入框里的图片来自本地文件，两者拿到的都是 [Bitmap]，
 * 所以这里只认 Bitmap，不去关心它是从哪来的。取不到的图给 null，界面上留空位而不是
 * 假装成功——那样用户会以为图就是这么小。
 */
data class ViewerImage(
        /** 已经解好的图。聊天缩略图那条路给的是 120dp 的小图，仅作兜底。 */
        val bitmap: Bitmap?,
        /**
         * 图片池里的 id。
         *
         * 给了它，查看页就按**屏幕尺寸**自己解一份高清的——聊天里那张只有 120dp
         * （约 360px），直接放大会一片模糊。没给（老调用点）才退回用 [bitmap]。
         */
        val imagePoolId: String? = null,
        /**
         * 附件原始文件的路径 / uri（没开识图那条路：图片不进图片池）。
         *
         * 给了它，查看页按屏幕尺寸从原文件重新解码——聊天里那张只有 120dp，
         * 直接放大会一片模糊。
         */
        val imageFilePath: String? = null,
)

/**
 * 全屏图片查看页的内容层。
 *
 * 它不再是独立的 Dialog：Dialog 有自己的窗口，盖在应用之上，拿不到下面那层聊天页，
 * 于是「背景模糊聊天页」这件事根本做不到，之前只能用当前图片自己放大模糊来冒充，
 * 看起来就像图片的模糊版而不是聊天页。现在它画在聊天页同一层里（见 ImageViewerHost），
 * 由外层把聊天内容模糊掉，这里只负责图片和手势。
 *
 * 手势全部交给 [ZoomableImage] 里的一个状态机，不分成几个 pointerInput 各管一段——
 * 那样它们会互相抢手势，缩放着缩放着突然翻页。
 */
@Composable
fun ImageViewerContent(
        images: List<ViewerImage>,
        initialIndex: Int,
        onDismiss: () -> Unit,
        modifier: Modifier = Modifier,
) {
    if (images.isEmpty()) return

    val startIndex = remember(initialIndex, images.size) { initialViewerIndex(initialIndex, images.size) }
    val pagerState = rememberPagerState(initialPage = startIndex) { images.size }
    // 放大时不允许翻页：那时左右拖是看边角，翻页由 ZoomableImage 在拖到边缘后自己发起。
    var pageChangeEnabled by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    Box(modifier = modifier.fillMaxSize()) {
        HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                pageSpacing = 0.dp,
                userScrollEnabled = pageChangeEnabled,
        ) { page ->
            ZoomableImage(
                    image = images[page],
                    onDismiss = onDismiss,
                    onZoomedChange = { zoomed -> pageChangeEnabled = !zoomed },
                    onRequestPage = { direction ->
                        val target = pagerState.currentPage + direction
                        if (target in images.indices) {
                            scope.launch { pagerState.animateScrollToPage(target) }
                        }
                    },
                    index = page,
                    total = images.size,
            )
        }

        // 页码只在多于一张时显示，单张显示「1/1」没有信息量
        val counter = imageCounterLabel(pagerState.currentPage, images.size)
        if (counter != null) {
            Surface(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 44.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.55f),
            ) {
                Text(
                        text = counter,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }

        Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 36.dp, end = 16.dp).size(36.dp),
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.45f),
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "关闭",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * 一张可缩放、可拖动、可下滑关闭的图片。
 *
 * 手势写在**一个** pointerInput 里按阶段判定，不用几个 detect 各管一段：
 *
 * - 双指按下 → 缩放；以两指中点为中心，1 到 5 倍连续跟手
 * - 单指并且已放大 → 拖图片；松手按甩出的速度惯性减速
 * - 单指并且拖到图片边缘还在推 → 交给外层切页
 * - 单指、未放大、向上/向下拖 → 下滑关闭，图片跟手、背景随之变淡
 * - 单击 → 关闭；双击 → 1 倍与 2.5 倍之间用动画切换
 *
 * 缩放和位移都用 Animatable，所以「回弹、双击、惯性」都是真动画，不是瞬间赋值。
 */
/**
 * 按屏幕尺寸从附件原文件 / uri 解一张图。
 *
 * 非识图那条路图片没进图片池，只有 120dp 的缩略图；点进来要重新读原文件，
 * 不能拿缩略图放大。读不到返回 null（调用方退回已有 bitmap / 显示占位）。
 */
private fun decodeAttachmentBitmap(
        context: android.content.Context,
        pathOrUri: String?,
        targetPx: Int,
): Bitmap? {
    val raw = pathOrUri?.trim().orEmpty()
    if (raw.isEmpty()) return null
    return try {
        val bytes =
                if (raw.startsWith("content://")) {
                    context.contentResolver.openInputStream(android.net.Uri.parse(raw))
                            ?.use { it.readBytes() }
                } else {
                    val file = java.io.File(if (raw.startsWith("file://")) raw.removePrefix("file://") else raw)
                    if (file.exists() && file.isFile) file.readBytes() else null
                }
        bytes?.let {
            com.ai.assistance.operit.util.ImageBitmapLimiter.decodeForDisplay(
                    bytes = it,
                    targetPx = targetPx,
            )
        }
    } catch (e: Exception) {
        AppLogger.e("FullScreenImageViewer", "附件原图解码失败: $raw", e)
        null
    }
}
@Composable
private fun ZoomableImage(
        image: ViewerImage,
        onDismiss: () -> Unit,
        onZoomedChange: (Boolean) -> Unit,
        onRequestPage: (direction: Int) -> Unit,
        index: Int,
        total: Int,
) {
    // 查看页要的是「看得清」，和聊天里的 120dp 缩略图不是一个尺寸要求。
    // 有 pool id 就按屏幕尺寸另解一份高清（长边取屏幕长边），解之前先显示手里
    // 已有的那张（可能是缩略图，也可能是 null）；没有 pool id 的老调用点直接用传入的图。
    val zoomContext = androidx.compose.ui.platform.LocalContext.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val screenLongEdgePx =
            remember(density, configuration.screenWidthDp, configuration.screenHeightDp) {
                    val longDp = maxOf(configuration.screenWidthDp, configuration.screenHeightDp)
                    with(density) { longDp.dp.roundToPx() }
            }
    val fullBitmap by
            produceState<Bitmap?>(
                    initialValue = null,
                    image.imagePoolId,
                    image.imageFilePath,
                    screenLongEdgePx,
            ) {
                    val poolId = image.imagePoolId
                    val filePath = image.imageFilePath
                    value =
                            if (poolId == null && filePath == null) {
                                    null
                            } else if (poolId == null) {
                                    // 没开识图：图片不经过图片池，直接从原文件按屏幕尺寸解码。
                                    withContext(Dispatchers.IO) {
                                            decodeAttachmentBitmap(
                                                    zoomContext,
                                                    filePath,
                                                    screenLongEdgePx,
                                            )
                                    }
                            } else {
                                    withContext(Dispatchers.IO) {
                                            try {
                                                    val data = com.ai.assistance.operit.util.ImagePoolManager.getImage(poolId)
                                                    val base64 = data?.base64
                                                    if (base64 == null) {
                                                            null
                                                    } else {
                                                            val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
                                                            com.ai.assistance.operit.util.ImageBitmapLimiter.decodeForDisplay(
                                                                    bytes = bytes,
                                                                    targetPx = screenLongEdgePx,
                                                            )
                                                    }
                                            } catch (e: Exception) {
                                                    AppLogger.e("FullScreenImageViewer", "高清图解码失败: $poolId", e)
                                                    null
                                            }
                                    }
                            }
            }
    // 高清版没到位时先用已有的那张，界面上不会空白
    val bitmap = fullBitmap ?: image.bitmap

    val scaleAnim = remember(image) { Animatable(1f) }
    val offsetXAnim = remember(image) { Animatable(0f) }
    val offsetYAnim = remember(image) { Animatable(0f) }
    // 下滑关闭的竖向位移，和上面的拖动位移分开：它让整张图往下走，且松手不足距离要弹回
    val dismissAnim = remember(image) { Animatable(0f) }

    var viewport by remember { mutableStateOf(Size.Zero) }
    var imageSize by remember { mutableStateOf(Size.Zero) }
    val scope = rememberCoroutineScope()

    // 图片按 Fit 显示后的实际尺寸：缩放边界必须按它算，不能按屏幕算，
    // 否则宽图在上下方向会被允许拖出黑边
    val displaySize =
            remember(imageSize, viewport) {
                val fitted =
                        if (imageSize.width > 0f && imageSize.height > 0f) {
                            val scale =
                                    minOf(
                                            viewport.width / imageSize.width,
                                            viewport.height / imageSize.height,
                                    )
                            Size(imageSize.width * scale, imageSize.height * scale)
                        } else {
                            viewport
                        }
                fitted
            }

    // 放大状态变化时通知外层，决定要不要允许翻页
    LaunchedEffect(scaleAnim.value) { onZoomedChange(ImageViewerMath.isZoomed(scaleAnim.value)) }

    if (bitmap == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "图片已过期", color = Color.White.copy(alpha = 0.7f))
        }
        return
    }

    Box(
            modifier =
                    Modifier.fillMaxSize()
                            .onSizeChanged { viewport = Size(it.width.toFloat(), it.height.toFloat()) }
                            .pointerInput(image, displaySize) {
                                var lastTapTime = 0L
                                var lastTapPos = Offset.Zero

                                awaitEachGesture {
                                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                                    var isPinching = false
                                    var isDraggingVertically = false
                                    var isDraggingHorizontally = false
                                    var totalResidualX = 0f
                                    // 循环里最后的触点位置，松手后判断「有没有明显拖动」要用
                                    var lastPosition = firstDown.position

                                    do {
                                        val event = awaitPointerEvent()
                                        event.changes.firstOrNull()?.let { lastPosition = it.position }
                                        val pressedCount = event.changes.count { it.pressed }

                                        if (pressedCount >= 2) {
                                            // 双指：缩放 + 以中点为中心平移
                                            isPinching = true
                                            val zoom = event.calculateZoom()
                                            if (zoom != 1f) {
                                                val centroid = event.calculateCentroid(useCurrent = true)
                                                val oldScale = scaleAnim.value
                                                val newScale = ImageViewerMath.coerceScale(oldScale * zoom)
                                                val jumped =
                                                        ImageViewerMath.offsetAfterPinch(
                                                                currentOffset = Offset2D(offsetXAnim.value, offsetYAnim.value),
                                                                focus = Offset2D(centroid.x - viewport.width / 2f, centroid.y - viewport.height / 2f),
                                                                oldScale = oldScale,
                                                                newScale = newScale,
                                                        )
                                                val clamped =
                                                        ImageViewerMath.clampOffset(
                                                                jumped,
                                                                displaySize.width,
                                                                displaySize.height,
                                                                newScale,
                                                        )
                                                scope.launch {
                                                    scaleAnim.snapTo(newScale)
                                                    offsetXAnim.snapTo(clamped.x)
                                                    offsetYAnim.snapTo(clamped.y)
                                                }
                                            }
                                            val pan = event.calculatePan()
                                            if (pan != Offset.Zero) {
                                                val clamped =
                                                        ImageViewerMath.clampOffset(
                                                                Offset2D(offsetXAnim.value + pan.x, offsetYAnim.value + pan.y),
                                                                displaySize.width,
                                                                displaySize.height,
                                                                scaleAnim.value,
                                                        )
                                                scope.launch {
                                                    offsetXAnim.snapTo(clamped.x)
                                                    offsetYAnim.snapTo(clamped.y)
                                                }
                                            }
                                            event.changes.forEach { it.consume() }
                                        } else if (pressedCount == 1 && !isPinching) {
                                            val change = event.changes.firstOrNull { it.pressed } ?: break
                                            val delta = change.positionChange()

                                            if (ImageViewerMath.isZoomed(scaleAnim.value)) {
                                                // 已放大：先拖图片，拖到边界还有剩余才切页
                                                if (!isDraggingHorizontally &&
                                                        kotlin.math.abs(delta.x) > kotlin.math.abs(delta.y)) {
                                                    isDraggingHorizontally = true
                                                }
                                                if (isDraggingHorizontally) {
                                                    val desiredX = offsetXAnim.value + delta.x
                                                    val clamped =
                                                            ImageViewerMath.clampOffset(
                                                                    Offset2D(desiredX, offsetYAnim.value),
                                                                    displaySize.width,
                                                                    displaySize.height,
                                                                    scaleAnim.value,
                                                            )
                                                    // 夹完之后跟期望差多少，就是「顶到边还在推」的位移
                                                    totalResidualX += desiredX - clamped.x
                                                    val desiredY = offsetYAnim.value + delta.y
                                                    val clampedY =
                                                            ImageViewerMath.clampOffset(
                                                                    Offset2D(clamped.x, desiredY),
                                                                    displaySize.width,
                                                                    displaySize.height,
                                                                    scaleAnim.value,
                                                            )
                                                    scope.launch {
                                                        offsetXAnim.snapTo(clampedY.x)
                                                        offsetYAnim.snapTo(clampedY.y)
                                                    }
                                                } else {
                                                    val clamped =
                                                            ImageViewerMath.clampOffset(
                                                                    Offset2D(offsetXAnim.value + delta.x, offsetYAnim.value + delta.y),
                                                                    displaySize.width,
                                                                    displaySize.height,
                                                                    scaleAnim.value,
                                                            )
                                                    scope.launch {
                                                        offsetXAnim.snapTo(clamped.x)
                                                        offsetYAnim.snapTo(clamped.y)
                                                    }
                                                }
                                                change.consume()
                                            } else {
                                                // 1 倍：上下拖是关闭，左右留给翻页
                                                if (!isDraggingVertically &&
                                                        kotlin.math.abs(delta.y) > kotlin.math.abs(delta.x)) {
                                                    isDraggingVertically = true
                                                }
                                                if (isDraggingVertically && delta.y > 0f) {
                                                    scope.launch {
                                                        dismissAnim.snapTo((dismissAnim.value + delta.y).coerceAtLeast(0f))
                                                    }
                                                    change.consume()
                                                }
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })

                                    // 手势结束：按各种情况收尾
                                    when {
                                        isPinching -> {
                                            val target = ImageViewerMath.scaleOnRelease(scaleAnim.value)
                                            if (target != scaleAnim.value) {
                                                scope.launch {
                                                    scaleAnim.animateTo(target, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
                                                }
                                            }
                                        }
                                        ImageViewerMath.isZoomed(scaleAnim.value) && isDraggingHorizontally -> {
                                            // 拖到边缘还继续推，够距离就切页
                                            if (ImageViewerMath.shouldSwitchPage(totalResidualX)) {
                                                onRequestPage(ImageViewerMath.pageSwitchDirection(totalResidualX))
                                            }
                                        }
                                        isDraggingVertically -> {
                                            if (dismissAnim.value > ImageViewerMath.DISMISS_DRAG_DISTANCE_PX) {
                                                onDismiss()
                                            } else {
                                                scope.launch {
                                                    dismissAnim.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                                                }
                                            }
                                        }
                                    }

                                    // 没有明显拖动才当点击处理
                                    val moved = (firstDown.position - lastPosition).getDistance() > 16f
                                    if (!isPinching && !isDraggingVertically && !isDraggingHorizontally && !moved) {
                                        val now = System.currentTimeMillis()
                                        if (now - lastTapTime < 300 && (firstDown.position - lastTapPos).getDistance() < 120f) {
                                            // 双击：1 倍 → 2.5 倍（以点击位置为中心），放大着 → 回 1 倍
                                            lastTapTime = 0L
                                            if (ImageViewerMath.isZoomed(scaleAnim.value)) {
                                                scope.launch {
                                                    launch {
                                                        offsetXAnim.animateTo(0f, tween(ImageViewerMath.DOUBLE_TAP_DURATION_MS))
                                                    }
                                                    launch {
                                                        offsetYAnim.animateTo(0f, tween(ImageViewerMath.DOUBLE_TAP_DURATION_MS))
                                                    }
                                                    scaleAnim.animateTo(1f, tween(ImageViewerMath.DOUBLE_TAP_DURATION_MS))
                                                }
                                            } else {
                                                val tapFromCenter =
                                                        Offset2D(
                                                                firstDown.position.x - viewport.width / 2f,
                                                                firstDown.position.y - viewport.height / 2f,
                                                        )
                                                val targetOffset =
                                                        ImageViewerMath.clampOffset(
                                                                ImageViewerMath.offsetAfterDoubleTapZoom(
                                                                        tapFromCenter,
                                                                        ImageViewerMath.DOUBLE_TAP_SCALE,
                                                                ),
                                                                displaySize.width,
                                                                displaySize.height,
                                                                ImageViewerMath.DOUBLE_TAP_SCALE,
                                                        )
                                                scope.launch {
                                                    launch {
                                                        offsetXAnim.animateTo(targetOffset.x, tween(ImageViewerMath.DOUBLE_TAP_DURATION_MS))
                                                    }
                                                    launch {
                                                        offsetYAnim.animateTo(targetOffset.y, tween(ImageViewerMath.DOUBLE_TAP_DURATION_MS))
                                                    }
                                                    scaleAnim.animateTo(ImageViewerMath.DOUBLE_TAP_SCALE, tween(ImageViewerMath.DOUBLE_TAP_DURATION_MS))
                                                }
                                            }
                                        } else {
                                            // 单击：关闭
                                            lastTapTime = now
                                            lastTapPos = firstDown.position
                                            onDismiss()
                                        }
                                    }
                                }
                            },
            contentAlignment = Alignment.Center,
    ) {
        Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "第 ${index + 1} 张，共 $total 张",
                modifier =
                        Modifier.fillMaxSize()
                                .onSizeChanged { imageSize = Size(it.width.toFloat(), it.height.toFloat()) }
                                .graphicsLayer(
                                        scaleX = scaleAnim.value,
                                        scaleY = scaleAnim.value,
                                        translationX = offsetXAnim.value,
                                        translationY = offsetYAnim.value + dismissAnim.value,
                                ),
                contentScale = ContentScale.Fit,
        )
    }
}
/**
 * 独立窗口版查看页，只给拿不到聊天页根部 launcher 的调用点用。
 *
 * 它仍然是 Dialog，所以背景只能是暗的，无法模糊聊天页——这是窗口限制，不是取舍。
 * 聊天页自己的图片和输入框缩略图都走 ImageViewerHost，不会用到这里。
 */
@Composable
fun ImageViewerStandalone(images: List<ViewerImage>, initialIndex: Int, onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(
            onDismissRequest = onDismiss,
            properties =
                    androidx.compose.ui.window.DialogProperties(
                            usePlatformDefaultWidth = false,
                            decorFitsSystemWindows = false,
                    )
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))) {
            ImageViewerContent(images = images, initialIndex = initialIndex, onDismiss = onDismiss)
        }
    }
}
