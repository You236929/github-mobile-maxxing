package dev.maxxing.github.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.FileCode
import com.composables.icons.lucide.ListChecks
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Maximize2
import com.composables.icons.lucide.MessageSquarePlus
import com.composables.icons.lucide.MoveHorizontal
import com.composables.icons.lucide.WrapText
import com.composables.icons.lucide.X
import dev.maxxing.github.model.DiffLine
import dev.maxxing.github.model.DiffLineKind
import dev.maxxing.github.model.FileChangeStatus
import dev.maxxing.github.model.PullFileChange
import dev.maxxing.github.ui.i18n.appStrings
import dev.maxxing.github.ui.theme.GraphiteContrast
import dev.maxxing.github.ui.theme.LocalGraphitePalette

/**
 * Emits flat, virtualized LazyColumn items for a PR file diff so large diffs scroll at 120fps.
 */
fun LazyListScope.diffFileLazyItems(
    file: PullFileChange,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onCommentFile: (() -> Unit)? = null,
    onClickLine: ((DiffLine) -> Unit)? = null,
    onOpenFullScreen: (() -> Unit)? = null
) {
    item(key = "diff_hdr_${file.filename}", contentType = "diff_header") {
        DiffFileHeaderRow(
            file = file,
            expanded = expanded,
            onToggleExpand = onToggleExpand,
            onCommentFile = onCommentFile,
            onOpenFullScreen = onOpenFullScreen
        )
    }

    if (!expanded) return

    if (file.hunks.isEmpty()) {
        item(key = "diff_empty_${file.filename}", contentType = "diff_empty") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (onOpenFullScreen != null) it.clickable(onClick = onOpenFullScreen) else it }
            ) {
                val strings = appStrings()
                Text(
                    text = if (file.patch == null) strings.diffBinaryOrLarge else strings.diffEmptyPatch,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
        return
    }

    val lineDigits = computeDiffMaxLineDigits(file)

    file.hunks.forEachIndexed { hunkIdx, hunk ->
        val wordHighlights = computeHunkWordHighlights(hunk)
        item(key = "diff_hunk_${file.filename}_$hunkIdx", contentType = "diff_hunk") {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (onOpenFullScreen != null) it.clickable(onClick = onOpenFullScreen) else it }
            ) {
                Text(
                    text = hunk.header,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        itemsIndexed(
            items = hunk.lines,
            key = { lineIdx, _ -> "diff_line_${file.filename}_${hunkIdx}_$lineIdx" },
            contentType = { _, _ -> "diff_line" }
        ) { lineIdx, line ->
            val effectiveLineClick = when {
                onOpenFullScreen != null -> { { onOpenFullScreen() } }
                onClickLine != null && line.kind != DiffLineKind.META -> { { onClickLine(line) } }
                else -> null
            }
            DiffLineRow(
                line = line,
                lineDigits = lineDigits,
                inlineHighlightRanges = wordHighlights[lineIdx].orEmpty(),
                onClick = effectiveLineClick
            )
        }
    }
}

@Composable
private fun DiffFileHeaderRow(
    file: PullFileChange,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onCommentFile: (() -> Unit)? = null,
    onOpenFullScreen: (() -> Unit)? = null
) {
    val strings = appStrings()
    val graphitePalette = LocalGraphitePalette.current
    val additionsColor = GraphiteContrast.additionsCounterColor(
        MaterialTheme.colorScheme,
        graphitePalette
    )
    val statusColor = when (file.status) {
        FileChangeStatus.ADDED -> Color(0xFF16A34A)
        FileChangeStatus.REMOVED -> MaterialTheme.colorScheme.error
        FileChangeStatus.RENAMED -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (expanded) Lucide.ChevronDown else Lucide.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Lucide.FileCode,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = file.filename,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "+${file.additions}",
                style = MaterialTheme.typography.labelSmall,
                color = additionsColor,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "-${file.deletions}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(8.dp))
            ExpressiveStatusPill(
                label = strings.fileStatusBadge(file.status),
                containerColor = statusColor.copy(alpha = 0.2f),
                contentColor = MaterialTheme.colorScheme.onSurface
            )
            if (onOpenFullScreen != null) {
                IconButton(onClick = onOpenFullScreen, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Lucide.Maximize2,
                        contentDescription = strings.openFullScreenDiff,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onCommentFile != null) {
                IconButton(onClick = onCommentFile, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Lucide.MessageSquarePlus,
                        contentDescription = strings.commentOnFile,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

fun computeDiffMaxLineDigits(file: PullFileChange): Int {
    val maxLine = file.hunks.maxOfOrNull { hunk ->
        hunk.lines.maxOfOrNull { line ->
            maxOf(line.oldLineNumber ?: 0, line.newLineNumber ?: 0)
        } ?: 0
    } ?: 0
    return maxOf(4, maxLine.toString().length)
}

internal fun estimateDiffVisualUnits(text: String): Int {
    var units = 0
    for (ch in text) {
        units += when {
            ch == '\t' -> 4
            ch.code >= 0x2E80 -> 2
            else -> 1
        }
    }
    return units
}

fun collectWidestDiffLineCandidates(
    file: PullFileChange,
    limit: Int = 5
): List<String> {
    if (limit <= 0) return emptyList()
    return file.hunks
        .asSequence()
        .flatMap { it.lines.asSequence() }
        .map { it.content }
        .filter { it.isNotEmpty() }
        .sortedByDescending { estimateDiffVisualUnits(it) }
        .take(limit)
        .toList()
}

@Composable
fun DiffLineRow(
    line: DiffLine,
    lineDigits: Int = 4,
    wrapLines: Boolean = false,
    fontSizeSp: Float = 12f,
    lineHeightSp: Float = 18f,
    verticalPaddingDp: Float = 1f,
    inlineHighlightRanges: List<IntRange> = emptyList(),
    selected: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onClick: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val graphitePalette = LocalGraphitePalette.current
    val lineColors = GraphiteContrast.diffLineColors(
        colorScheme = colorScheme,
        kind = line.kind,
        selected = selected,
        graphitePalette = graphitePalette
    )
    val prefix = when (line.kind) {
        DiffLineKind.ADDED -> "+"
        DiffLineKind.REMOVED -> "-"
        DiffLineKind.META -> " "
        DiffLineKind.CONTEXT -> " "
    }
    val selectionBorder = lineColors.selectionBorder
    val verticalPadding = if (selectionBorder != null) maxOf(verticalPaddingDp, 1.5f) else verticalPaddingDp

    Row(
        modifier = modifier
            .background(lineColors.background)
            .then(
                if (selectionBorder != null) {
                    Modifier.border(1.5.dp, selectionBorder).semantics { this.selected = true }
                } else {
                    Modifier
                }
            )
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 10.dp, vertical = verticalPadding.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = line.oldLineNumber?.toString()?.padStart(lineDigits, ' ') ?: " ".repeat(lineDigits),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = lineColors.lineNumber
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = line.newLineNumber?.toString()?.padStart(lineDigits, ' ') ?: " ".repeat(lineDigits),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = lineColors.lineNumber
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = prefix,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            ),
            color = lineColors.prefix
        )
        Spacer(Modifier.width(4.dp))
        val textColor = lineColors.content
        val wordHighlightBg = lineColors.inlineSpanBackground
        val textStyle = MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = fontSizeSp.sp,
            lineHeight = lineHeightSp.sp
        )
        if (inlineHighlightRanges.isNotEmpty() && wordHighlightBg != null) {
            val highlighted = remember(
                line.content,
                inlineHighlightRanges,
                textColor,
                wordHighlightBg,
                lineColors.inlineSpanForeground
            ) {
                buildHighlightedDiffLineText(
                    content = line.content,
                    highlightRanges = inlineHighlightRanges,
                    defaultColor = textColor,
                    highlightBackground = wordHighlightBg,
                    highlightTextColor = lineColors.inlineSpanForeground
                )
            }
            Text(
                text = highlighted,
                style = textStyle,
                color = textColor,
                maxLines = if (wrapLines) Int.MAX_VALUE else 1,
                softWrap = wrapLines,
                overflow = if (wrapLines) TextOverflow.Clip else TextOverflow.Visible
            )
        } else {
            Text(
                text = line.content,
                style = textStyle,
                color = textColor,
                maxLines = if (wrapLines) Int.MAX_VALUE else 1,
                softWrap = wrapLines,
                overflow = if (wrapLines) TextOverflow.Clip else TextOverflow.Visible
            )
        }
    }
}

/**
 * Full-screen diff viewer launched when tapping a diff section, matching the full-screen
 * editor visual hierarchy with horizontal scroll / line wrap toggle, prev/next file switching,
 * and optional inline PR review comment support.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaxxingFullScreenDiffViewer(
    file: PullFileChange,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    files: List<PullFileChange> = listOf(file),
    onSelectFile: ((PullFileChange) -> Unit)? = null,
    onCommentFile: (() -> Unit)? = null,
    onCommentLine: ((DiffLine) -> Unit)? = null,
    onOpenReviewMode: (() -> Unit)? = null,
    backEnabled: Boolean = true
) {
    var wrapLines by remember { mutableStateOf(false) }
    val currentIndex = remember(file.filename, files) {
        files.indexOfFirst { it.filename == file.filename }.coerceAtLeast(0)
    }
    val hasPrev = onSelectFile != null && currentIndex > 0
    val hasNext = onSelectFile != null && currentIndex in 0 until files.lastIndex
    val lineDigits = remember(file) { computeDiffMaxLineDigits(file) }
    val listState = remember(file.filename) { LazyListState(firstVisibleItemIndex = 0) }
    val hScroll = remember(file.filename) { ScrollState(0) }
    val hunkWordHighlights = remember(file) { file.hunks.map { computeHunkWordHighlights(it) } }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val contentStyle = MaterialTheme.typography.bodySmall.copy(
        fontFamily = FontFamily.Monospace,
        fontSize = 12.5f.sp,
        lineHeight = 19f.sp
    )
    val lineNumStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
    val prefixStyle = MaterialTheme.typography.bodySmall.copy(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold
    )
    val measuredContentWidthDp = remember(file, lineDigits, contentStyle, lineNumStyle, density) {
        val sampleDigits = "0".repeat(lineDigits)
        val numWidthPx = textMeasurer.measure(sampleDigits, lineNumStyle, maxLines = 1, softWrap = false).size.width
        val prefixWidthPx = textMeasurer.measure("+", prefixStyle, maxLines = 1, softWrap = false).size.width
        val lineCandidates = collectWidestDiffLineCandidates(file, limit = 8)
        val maxContentPx = lineCandidates.maxOfOrNull { text ->
            textMeasurer.measure(text, contentStyle, maxLines = 1, softWrap = false).size.width
        } ?: 0
        val maxHunkPx = file.hunks.maxOfOrNull { hunk ->
            textMeasurer.measure(hunk.header, lineNumStyle, maxLines = 1, softWrap = false).size.width
        } ?: 0
        val lineRowTotalDp = with(density) {
            (numWidthPx * 2 + prefixWidthPx + maxContentPx).toDp()
        } + 66.dp // horizontal row padding + spacers + breathing room
        val hunkRowTotalDp = with(density) {
            maxHunkPx.toDp()
        } + 48.dp
        maxOf(lineRowTotalDp, hunkRowTotalDp)
    }

    val strings = appStrings()
    val statusColor = when (file.status) {
        FileChangeStatus.ADDED -> Color(0xFF16A34A)
        FileChangeStatus.REMOVED -> MaterialTheme.colorScheme.error
        FileChangeStatus.RENAMED -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    MaxxingPredictiveBackContainer(
        enabled = backEnabled,
        onBack = onDismiss,
        modifier = modifier
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file.filename.substringAfterLast('/'),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "+${file.additions} / -${file.deletions} · ${file.filename}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ExpressiveStatusPill(
                            label = strings.fileStatusBadge(file.status),
                            containerColor = statusColor.copy(alpha = 0.2f),
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val hasMultiFileNav = files.size > 1 && onSelectFile != null
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val minRowWidth = maxWidth
                        val unifiedScrollWidth = maxOf(minRowWidth, measuredContentWidthDp)
                        val rowModifier = if (wrapLines) Modifier.fillMaxWidth() else Modifier.width(unifiedScrollWidth)
                        val listModifier = if (wrapLines) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier.fillMaxSize().horizontalScroll(hScroll)
                        }

                        SelectionContainer(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                modifier = listModifier,
                                contentPadding = PaddingValues(
                                    top = 8.dp,
                                    bottom = (if (hasMultiFileNav) 160.dp else 104.dp) + navBottom
                                )
                            ) {
                                if (file.hunks.isEmpty()) {
                                    item(key = "fs_empty_${file.filename}") {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = rowModifier
                                        ) {
                                            Text(
                                                text = if (file.patch == null) {
                                                    strings.diffBinaryOrLarge
                                                } else {
                                                    strings.diffEmptyPatch
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(20.dp)
                                            )
                                        }
                                    }
                                } else {
                                    file.hunks.forEachIndexed { hunkIdx, hunk ->
                                        val wordHighlights = hunkWordHighlights.getOrElse(hunkIdx) { emptyMap() }
                                        item(key = "fs_hunk_${file.filename}_$hunkIdx", contentType = "fs_diff_hunk") {
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                                modifier = rowModifier
                                            ) {
                                                Text(
                                                    text = hunk.header,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    maxLines = if (wrapLines) Int.MAX_VALUE else 1,
                                                    softWrap = wrapLines,
                                                    overflow = if (wrapLines) TextOverflow.Clip else TextOverflow.Visible,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                        itemsIndexed(
                                            items = hunk.lines,
                                            key = { lineIdx, _ -> "fs_line_${file.filename}_${hunkIdx}_$lineIdx" },
                                            contentType = { _, _ -> "fs_diff_line" }
                                        ) { lineIdx, line ->
                                            DiffLineRow(
                                                line = line,
                                                lineDigits = lineDigits,
                                                wrapLines = wrapLines,
                                                fontSizeSp = 12.5f,
                                                lineHeightSp = 19f,
                                                verticalPaddingDp = 2.5f,
                                                inlineHighlightRanges = wordHighlights[lineIdx].orEmpty(),
                                                modifier = rowModifier,
                                                onClick = if (onCommentLine != null && line.kind != DiffLineKind.META) {
                                                    { onCommentLine(line) }
                                                } else null
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Two-tier MD3E Floating Bottom Dock with unified vertical spring transition
                    MaxxingFloatingDockTransition(
                        visible = backEnabled,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Tier 2 (upper): File navigation pill [←] [3 / 25] [→]
                        if (hasMultiFileNav) {
                            val navLeadShape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp)
                            val navMidShape = RoundedCornerShape(6.dp)
                            val navTrailShape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp)
                            val counterShape = when {
                                hasPrev && hasNext -> navMidShape
                                hasPrev -> navTrailShape
                                hasNext -> navLeadShape
                                else -> CircleShape
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                tonalElevation = 3.dp,
                                shadowElevation = 3.dp
                            ) {
                                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                                    Row(
                                        modifier = Modifier
                                            .animateContentSize(
                                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 520f)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        AnimatedVisibility(
                                            visible = hasPrev,
                                            enter = expandHorizontally(spring(dampingRatio = 0.85f, stiffness = 520f)) + fadeIn(),
                                            exit = shrinkHorizontally(spring(dampingRatio = 0.85f, stiffness = 520f)) + fadeOut()
                                        ) {
                                            Surface(
                                                onClick = { if (hasPrev) onSelectFile(files[currentIndex - 1]) },
                                                shape = navLeadShape,
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Lucide.ArrowLeft,
                                                        contentDescription = strings.diffPrevFile,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Surface(
                                            shape = counterShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.height(38.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 16.dp).widthIn(min = 64.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${currentIndex + 1} / ${files.size}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                        AnimatedVisibility(
                                            visible = hasNext,
                                            enter = expandHorizontally(spring(dampingRatio = 0.85f, stiffness = 520f)) + fadeIn(),
                                            exit = shrinkHorizontally(spring(dampingRatio = 0.85f, stiffness = 520f)) + fadeOut()
                                        ) {
                                            Surface(
                                                onClick = { if (hasNext) onSelectFile(files[currentIndex + 1]) },
                                                shape = navTrailShape,
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Lucide.ArrowRight,
                                                        contentDescription = strings.diffNextFile,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Tier 1 (bottom): [←] [Comment] + detached circle [Wrap/Scroll toggle]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                        ) {
                            val backPillShape = RoundedCornerShape(
                                topStart = 22.dp,
                                bottomStart = 22.dp,
                                topEnd = 6.dp,
                                bottomEnd = 6.dp
                            )
                            val trailingPillShape = RoundedCornerShape(
                                topStart = 6.dp,
                                bottomStart = 6.dp,
                                topEnd = 22.dp,
                                bottomEnd = 22.dp
                            )

                            HorizontalFloatingToolbar(
                                expanded = true,
                                colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                                    toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    toolbarContentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                modifier = Modifier.height(56.dp)
                            ) {
                                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Surface(
                                            onClick = onDismiss,
                                            shape = backPillShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Lucide.ArrowLeft,
                                                    contentDescription = strings.closeDiffViewer,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        if (onCommentFile != null) {
                                            Surface(
                                                onClick = onCommentFile,
                                                shape = trailingPillShape,
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.height(44.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .padding(horizontal = 16.dp)
                                                        .widthIn(min = 112.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                                                ) {
                                                    Icon(
                                                        imageVector = Lucide.MessageSquarePlus,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = strings.reviewCommentLabel,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        } else {
                                            Surface(
                                                shape = trailingPillShape,
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.height(44.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(horizontal = 16.dp)
                                                        .widthIn(min = 112.dp, max = 200.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = file.filename.substringAfterLast('/'),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Surface(
                                onClick = { wrapLines = !wrapLines },
                                shape = CircleShape,
                                color = if (wrapLines) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (wrapLines) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                tonalElevation = 3.dp,
                                shadowElevation = 3.dp,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (wrapLines) Lucide.WrapText else Lucide.MoveHorizontal,
                                        contentDescription = if (wrapLines) strings.diffScrollMode else strings.diffWrapMode,
                                        modifier = Modifier.size(20.dp)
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

@Composable
fun DiffFileCard(
    file: PullFileChange,
    initiallyExpanded: Boolean = true,
    modifier: Modifier = Modifier
) {
    var expanded by remember(file.filename) { mutableStateOf(initiallyExpanded) }
    Column(modifier = modifier.fillMaxWidth()) {
        DiffFileHeaderRow(
            file = file,
            expanded = expanded,
            onToggleExpand = { expanded = !expanded }
        )
        if (expanded) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val hScroll = rememberScrollState()
            SelectionContainer {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(hScroll)
                        .padding(bottom = 8.dp)
                ) {
                    file.hunks.forEach { hunk ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = hunk.header,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        hunk.lines.forEach { line ->
                            DiffLineRow(line = line)
                        }
                    }
                }
            }
        }
    }
}

data class CodeDisplayLine(
    val lineNumber: Int?,
    val text: String
)

private const val CODE_MAX_LINE_SEGMENT_CHARS = 1000
private const val CODE_MAX_HIGHLIGHT_CHARS = 512

/**
 * Prepares source code lines for high-FPS virtualized rendering by splitting ultra-long
 * minified/generated single lines into bounded segments while preserving 1-based line numbers.
 */
fun prepareCodeDisplayLines(
    code: String,
    maxSegmentChars: Int = CODE_MAX_LINE_SEGMENT_CHARS
): List<CodeDisplayLine> {
    if (code.isEmpty()) return listOf(CodeDisplayLine(1, ""))
    val rawLines = code.split('\n')
    val out = ArrayList<CodeDisplayLine>(rawLines.size)
    rawLines.forEachIndexed { index, raw ->
        val clean = if (raw.endsWith('\r')) raw.dropLast(1) else raw
        if (clean.length <= maxSegmentChars) {
            out.add(CodeDisplayLine(index + 1, clean))
        } else {
            var start = 0
            var first = true
            while (start < clean.length) {
                val end = (start + maxSegmentChars).coerceAtMost(clean.length)
                out.add(CodeDisplayLine(if (first) index + 1 else null, clean.substring(start, end)))
                first = false
                start = end
            }
        }
    }
    return out
}

@Composable
fun CodeViewer(
    code: String,
    filename: String,
    modifier: Modifier = Modifier
) {
    val displayLines = remember(code) { prepareCodeDisplayLines(code) }
    val keywordColor = MaterialTheme.colorScheme.primary
    val stringColor = Color(0xFF16A34A)
    val commentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    val numberColor = MaterialTheme.colorScheme.tertiary
    val defaultColor = MaterialTheme.colorScheme.onSurface

    val maxLineNum = remember(displayLines) {
        displayLines.lastOrNull { it.lineNumber != null }?.lineNumber ?: displayLines.size
    }
    val gutterWidth = remember(maxLineNum) {
        val digits = maxLineNum.toString().length
        (digits * 8 + 18).coerceAtLeast(42).dp
    }

    val syncHighlighted = remember(displayLines, filename, keywordColor, defaultColor) {
        if (displayLines.size <= 150) {
            displayLines.map { line ->
                highlightCodeLineFast(
                    line = line.text,
                    keywordColor = keywordColor,
                    stringColor = stringColor,
                    commentColor = commentColor,
                    numberColor = numberColor,
                    defaultColor = defaultColor
                )
            }
        } else null
    }
    val asyncHighlighted by produceState<List<AnnotatedString>?>(
        initialValue = syncHighlighted,
        displayLines,
        filename,
        keywordColor,
        defaultColor
    ) {
        if (syncHighlighted == null) {
            value = withContext(Dispatchers.Default) {
                displayLines.map { line ->
                    highlightCodeLineFast(
                        line = line.text,
                        keywordColor = keywordColor,
                        stringColor = stringColor,
                        commentColor = commentColor,
                        numberColor = numberColor,
                        defaultColor = defaultColor
                    )
                }
            }
        }
    }
    val prebuiltLines = syncHighlighted ?: asyncHighlighted

    val hScroll = rememberScrollState()
    val codeTextStyle = MaterialTheme.typography.bodySmall.copy(
        fontFamily = FontFamily.Monospace,
        fontSize = 12.5.sp,
        lineHeight = 18.sp
    )
    val lineNumStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
    val lineNumColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(hScroll),
            contentPadding = PaddingValues(vertical = 10.dp)
        ) {
            itemsIndexed(
                items = displayLines,
                key = { index, _ -> index },
                contentType = { _, _ -> "code_line" }
            ) { index, displayLine ->
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.width(gutterWidth)) {
                        Text(
                            text = displayLine.lineNumber?.toString().orEmpty(),
                            style = lineNumStyle,
                            color = lineNumColor
                        )
                    }
                    val styled = prebuiltLines?.getOrNull(index)
                    if (styled != null) {
                        Text(
                            text = styled,
                            style = codeTextStyle,
                            softWrap = false
                        )
                    } else {
                        Text(
                            text = displayLine.text,
                            style = codeTextStyle,
                            color = defaultColor,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

private val CODE_KEYWORDS = setOf(
    "fun", "val", "var", "class", "interface", "object", "data", "sealed", "enum", "return",
    "if", "else", "when", "for", "while", "import", "package", "private", "public", "internal",
    "override", "suspend", "actual", "expect", "const", "typealias", "def", "async", "await",
    "function", "export", "from", "let", "struct", "impl", "fn", "pub", "use", "match",
    "true", "false", "null", "None", "self", "this", "super"
)

private fun isIdentStart(ch: Char): Boolean = ch in 'a'..'z' || ch in 'A'..'Z' || ch == '_'
private fun isIdentPart(ch: Char): Boolean = isIdentStart(ch) || ch in '0'..'9'

/**
 * Zero-regex O(N) syntax highlighter safe for running in background batch workers without
 * Regex engine backtracking or per-frame UI thread allocations.
 */
fun highlightCodeLineFast(
    line: String,
    keywordColor: Color,
    stringColor: Color,
    commentColor: Color,
    numberColor: Color,
    defaultColor: Color
): AnnotatedString {
    if (line.isEmpty() || line.length > CODE_MAX_HIGHLIGHT_CHARS) {
        return buildAnnotatedString {
            withStyle(SpanStyle(color = defaultColor)) { append(line) }
        }
    }
    return buildAnnotatedString {
        var i = 0
        val len = line.length
        while (i < len) {
            val c = line[i]
            when {
                c == '#' || (c == '/' && i + 1 < len && line[i + 1] == '/') -> {
                    withStyle(SpanStyle(color = commentColor)) {
                        append(line, i, len)
                    }
                    break
                }
                c == '"' || c == '\'' -> {
                    val quote = c
                    var j = i + 1
                    while (j < len) {
                        val q = line[j]
                        if (q == '\\' && j + 1 < len) {
                            j += 2
                        } else if (q == quote) {
                            j++
                            break
                        } else {
                            j++
                        }
                    }
                    withStyle(SpanStyle(color = stringColor)) {
                        append(line, i, j)
                    }
                    i = j
                }
                c in '0'..'9' -> {
                    var j = i + 1
                    var sawDot = false
                    while (j < len) {
                        val d = line[j]
                        if (d in '0'..'9') {
                            j++
                        } else if (d == '.' && !sawDot && j + 1 < len && line[j + 1] in '0'..'9') {
                            sawDot = true
                            j++
                        } else {
                            break
                        }
                    }
                    withStyle(SpanStyle(color = numberColor)) {
                        append(line, i, j)
                    }
                    i = j
                }
                isIdentStart(c) -> {
                    var j = i + 1
                    while (j < len && isIdentPart(line[j])) j++
                    val word = line.substring(i, j)
                    if (word in CODE_KEYWORDS) {
                        withStyle(SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold)) {
                            append(word)
                        }
                    } else {
                        withStyle(SpanStyle(color = defaultColor)) {
                            append(word)
                        }
                    }
                    i = j
                }
                else -> {
                    var j = i + 1
                    while (j < len) {
                        val n = line[j]
                        if (n == '#' || n == '"' || n == '\'' || n in '0'..'9' || isIdentStart(n) ||
                            (n == '/' && j + 1 < len && line[j + 1] == '/')
                        ) {
                            break
                        }
                        j++
                    }
                    withStyle(SpanStyle(color = defaultColor)) {
                        append(line, i, j)
                    }
                    i = j
                }
            }
        }
    }
}
