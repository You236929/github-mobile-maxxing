package dev.maxxing.github.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Paperclip
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Send
import dev.maxxing.github.ui.i18n.AppStrings
import dev.maxxing.github.ui.i18n.appStrings

data class EditorTextMetrics(
    val lines: Int,
    val characters: Int
)

private val CompactEditorHeaderMaxWidth = 440.dp

/**
 * On narrow phones the full-screen editor header switches to a compact two-row layout with an
 * icon-only Preview/Write action when Markdown preview is supported, so the title and subtitle
 * keep enough width; wider layouts keep the labeled text button. Editors without Markdown preview
 * always keep the single-row header.
 */
fun editorHeaderUsesCompactPreview(
    maxWidth: Dp,
    supportsMarkdownPreview: Boolean
): Boolean = supportsMarkdownPreview && maxWidth < CompactEditorHeaderMaxWidth

fun measureEditorText(text: String): EditorTextMetrics {
    if (text.isEmpty()) return EditorTextMetrics(lines = 0, characters = 0)
    return EditorTextMetrics(
        lines = text.count { it == '\n' } + 1,
        characters = text.length
    )
}

fun formatEditorMetrics(text: String, strings: AppStrings): String {
    val metrics = measureEditorText(text)
    return strings.formatEditorMetricsLabel(metrics.lines, metrics.characters)
}

/**
 * Appends a Markdown attachment snippet cleanly onto [currentBody], separating it from
 * preceding text with a blank line when appropriate.
 */
fun appendAttachmentMarkdown(currentBody: String, snippet: String): String {
    val cleanSnippet = snippet.trim()
    if (cleanSnippet.isEmpty()) return currentBody
    if (currentBody.isBlank()) return cleanSnippet
    val separator = when {
        currentBody.endsWith("\n\n") -> ""
        currentBody.endsWith("\n") -> "\n"
        else -> "\n\n"
    }
    return "$currentBody$separator$cleanSnippet"
}

/**
 * Full-screen editor surface replacing cramped modal dialogs for file, Gist,
 * issue, PR, release, discussion, and comment editing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaxxingFullScreenEditorScaffold(
    title: String,
    saveLabel: String,
    canSave: Boolean,
    isSubmitting: Boolean,
    bodyValue: String,
    onBodyChange: (String) -> Unit,
    bodyLabel: String,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    errorMsg: String? = null,
    bodyPlaceholder: String? = null,
    useMonospace: Boolean = false,
    supportsMarkdownPreview: Boolean = false,
    bodyEditable: Boolean = true,
    metadataSummary: String? = null,
    initiallyMetadataExpanded: Boolean = true,
    onAttachMedia: (() -> Unit)? = null,
    isAttachingMedia: Boolean = false,
    headerContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    var metadataExpanded by remember(title, initiallyMetadataExpanded) {
        mutableStateOf(initiallyMetadataExpanded)
    }
    var isPreviewMode by remember { mutableStateOf(false) }
    val strings = appStrings()

    MaxxingPredictiveBackContainer(
        enabled = true,
        onBack = { if (!isSubmitting) onDismiss() },
        modifier = modifier
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxSize().imePadding()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subLine = buildString {
                                        if (!subtitle.isNullOrBlank()) {
                                            append(subtitle)
                                            append(" · ")
                                        }
                                        append(formatEditorMetrics(bodyValue, strings))
                                    }
                                    Text(
                                        text = subLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (onAttachMedia != null) {
                                    Surface(
                                        onClick = onAttachMedia,
                                        enabled = !isSubmitting && !isAttachingMedia && !isPreviewMode,
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (isAttachingMedia) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Lucide.Paperclip,
                                                    contentDescription = strings.editorAttachMedia,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (isSubmitting) {
                                MaxxingWavyProgress()
                            }
                        }
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }

                    if (headerContent != null) {
                        if (metadataSummary != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { metadataExpanded = !metadataExpanded }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = metadataSummary,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (metadataExpanded) Lucide.ChevronUp else Lucide.ChevronDown,
                                    contentDescription = if (metadataExpanded) strings.collapseDetails else strings.expandDetails,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        AnimatedVisibility(visible = metadataSummary == null || metadataExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                content = headerContent
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }

                    if (isPreviewMode && supportsMarkdownPreview) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp)
                        ) {
                            if (bodyValue.isBlank()) {
                                Text(
                                    text = strings.nothingToPreview,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                GitHubMarkdown(bodyValue)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = bodyValue,
                            onValueChange = onBodyChange,
                            enabled = !isSubmitting && bodyEditable,
                            readOnly = !bodyEditable,
                            label = { Text(bodyLabel) },
                            placeholder = bodyPlaceholder?.let { { Text(it) } },
                            shape = RoundedCornerShape(18.dp),
                            textStyle = if (useMonospace) {
                                MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 92.dp)
                        )
                    }
                }

                // MD3E Floating Bottom Dock with unified vertical spring transition
                MaxxingFloatingDockTransition(
                    visible = true,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                ) {
                    val backInteraction = remember { MutableInteractionSource() }
                    val backPressed by backInteraction.collectIsPressedAsState()
                    val backInnerRadius by animateDpAsState(
                        targetValue = if (backPressed) 14.dp else 6.dp,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 620f)
                    )
                    val backPillShape = RoundedCornerShape(
                        topStart = 22.dp,
                        bottomStart = 22.dp,
                        topEnd = backInnerRadius,
                        bottomEnd = backInnerRadius
                    )
                    val trailPillShape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 22.dp, bottomEnd = 22.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                        ) {
                            Surface(
                                onClick = onDismiss,
                                enabled = !isSubmitting,
                                interactionSource = backInteraction,
                                shape = backPillShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Lucide.ArrowLeft,
                                        contentDescription = strings.closeEditor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (supportsMarkdownPreview) {
                                ToggleButton(
                                    checked = isPreviewMode,
                                    onCheckedChange = { isPreviewMode = it },
                                    enabled = !isSubmitting,
                                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                                    colors = FilledTonalToggleButtonDefaults.colors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                    modifier = Modifier.height(44.dp).widthIn(min = 112.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPreviewMode) Lucide.Pencil else Lucide.Eye,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isPreviewMode) strings.writeMode else strings.previewMode,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else {
                                Surface(
                                    shape = trailPillShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 16.dp)
                                            .widthIn(min = 112.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = saveLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                        }
                    }

                    val submitEnabled = canSave && !isSubmitting && !isAttachingMedia
                    Surface(
                        onClick = onSave,
                        enabled = submitEnabled,
                        shape = CircleShape,
                        color = if (submitEnabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (submitEnabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        },
                        tonalElevation = 3.dp,
                        shadowElevation = 3.dp,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Lucide.Send,
                                    contentDescription = saveLabel,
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
