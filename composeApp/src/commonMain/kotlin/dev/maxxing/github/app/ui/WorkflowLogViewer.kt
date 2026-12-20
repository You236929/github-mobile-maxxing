package dev.maxxing.github.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.FileCode
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Terminal
import com.composables.icons.lucide.TriangleAlert
import dev.maxxing.github.model.WorkflowJobStep
import dev.maxxing.github.model.WorkflowJobSummary
import dev.maxxing.github.ui.components.MaxxingLoadingState
import dev.maxxing.github.ui.i18n.appStrings

internal enum class WorkflowLogLineKind {
    NORMAL,
    COMMAND,
    WARNING,
    ERROR,
    NOTICE
}

internal data class WorkflowLogLine(
    val lineNumber: Int,
    val timestamp: String?,
    val text: String,
    val kind: WorkflowLogLineKind
)

internal sealed interface WorkflowLogBlock {
    data class PlainLines(val lines: List<WorkflowLogLine>) : WorkflowLogBlock
    data class SubGroup(
        val id: String,
        val title: String,
        val lines: List<WorkflowLogLine>,
        val errorCount: Int,
        val warningCount: Int
    ) : WorkflowLogBlock
}

internal data class WorkflowLogSection(
    val id: String,
    val title: String,
    val stepNumber: Int?,
    val status: String?,
    val conclusion: String?,
    val blocks: List<WorkflowLogBlock>,
    val totalLines: Int,
    val errorCount: Int,
    val warningCount: Int
)

private val ISO_TIMESTAMP_REGEX = Regex("""^(\d{4}-\d{2}-\d{2}T(\d{2}:\d{2}:\d{2})(?:\.\d+)?Z)\s?(.*)$""")
private val ANSI_ESCAPE_REGEX = Regex("""\u001B\[[0-9;]*[A-Za-z]""")
private val BOM_CHAR = '\uFEFF'

internal fun parseWorkflowLogSections(
    rawLogs: String,
    steps: List<WorkflowJobStep> = emptyList()
): List<WorkflowLogSection> {
    if (rawLogs.isBlank()) return emptyList()

    val rawLines = rawLogs.lineSequence().toList()
    data class MutableSubGroup(
        val title: String,
        val lines: MutableList<WorkflowLogLine> = mutableListOf()
    )
    data class MutableSection(
        var title: String,
        val blocks: MutableList<WorkflowLogBlock> = mutableListOf(),
        val currentPlain: MutableList<WorkflowLogLine> = mutableListOf(),
        var openGroup: MutableSubGroup? = null
    ) {
        fun flushPlain() {
            if (currentPlain.isNotEmpty()) {
                blocks.add(WorkflowLogBlock.PlainLines(currentPlain.toList()))
                currentPlain.clear()
            }
        }

        fun closeGroup(sectionIdx: Int) {
            val grp = openGroup ?: return
            val errs = grp.lines.count { it.kind == WorkflowLogLineKind.ERROR }
            val warns = grp.lines.count { it.kind == WorkflowLogLineKind.WARNING }
            blocks.add(
                WorkflowLogBlock.SubGroup(
                    id = "s${sectionIdx}_g${blocks.size}",
                    title = grp.title,
                    lines = grp.lines.toList(),
                    errorCount = errs,
                    warningCount = warns
                )
            )
            openGroup = null
        }
    }

    val sections = mutableListOf<MutableSection>()
    fun currentSection(): MutableSection {
        if (sections.isEmpty()) {
            sections.add(MutableSection(title = "Set up job"))
        }
        return sections.last()
    }

    fun isTopLevelStepGroup(groupTitle: String): Boolean {
        val lower = groupTitle.trim().lowercase()
        return lower.startsWith("run ") ||
            lower.startsWith("post ") ||
            lower.startsWith("complete job") ||
            lower.startsWith("cleaning up") ||
            steps.any { step ->
                val sName = step.name.trim()
                sName.isNotEmpty() && (
                    groupTitle.equals(sName, ignoreCase = true) ||
                        groupTitle.equals("Run $sName", ignoreCase = true)
                    )
            }
    }

    rawLines.forEachIndexed { idx, original ->
        val cleaned = original.trimStart(BOM_CHAR).replace(ANSI_ESCAPE_REGEX, "")
        val tsMatch = ISO_TIMESTAMP_REGEX.matchEntire(cleaned)
        val shortTime = tsMatch?.groupValues?.getOrNull(2)
        val body = tsMatch?.groupValues?.getOrNull(3) ?: cleaned

        when {
            body.startsWith("##[group]") -> {
                val groupTitle = body.removePrefix("##[group]").trim().ifEmpty { "Details" }
                if (isTopLevelStepGroup(groupTitle)) {
                    if (sections.isNotEmpty()) {
                        val prev = sections.last()
                        prev.closeGroup(sections.lastIndex)
                        prev.flushPlain()
                    }
                    val next = MutableSection(title = groupTitle)
                    next.openGroup = MutableSubGroup(title = groupTitle)
                    sections.add(next)
                } else {
                    val sec = currentSection()
                    sec.closeGroup(sections.lastIndex)
                    sec.flushPlain()
                    sec.openGroup = MutableSubGroup(title = groupTitle)
                }
            }
            body.startsWith("##[endgroup]") -> {
                val sec = currentSection()
                sec.closeGroup(sections.lastIndex)
            }
            else -> {
                val (kind, displayText) = when {
                    body.startsWith("##[error]") -> WorkflowLogLineKind.ERROR to body.removePrefix("##[error]").trimStart()
                    body.startsWith("##[warning]") -> WorkflowLogLineKind.WARNING to body.removePrefix("##[warning]").trimStart()
                    body.startsWith("##[command]") -> WorkflowLogLineKind.COMMAND to body.removePrefix("##[command]").trimStart()
                    body.startsWith("##[notice]") -> WorkflowLogLineKind.NOTICE to body.removePrefix("##[notice]").trimStart()
                    body.startsWith("##[debug]") -> WorkflowLogLineKind.NORMAL to body.removePrefix("##[debug]").trimStart()
                    else -> WorkflowLogLineKind.NORMAL to body
                }
                val parsedLine = WorkflowLogLine(
                    lineNumber = idx + 1,
                    timestamp = shortTime,
                    text = displayText,
                    kind = kind
                )
                val sec = currentSection()
                val activeGroup = sec.openGroup
                if (activeGroup != null) {
                    activeGroup.lines.add(parsedLine)
                } else {
                    sec.currentPlain.add(parsedLine)
                }
            }
        }
    }

    sections.forEachIndexed { idx, sec ->
        sec.closeGroup(idx)
        sec.flushPlain()
    }

    val nonEmpty = sections.filter { it.blocks.isNotEmpty() }
    val usedStepNumbers = mutableSetOf<Int>()

    return nonEmpty.mapIndexed { idx, sec ->
        val allLines = sec.blocks.flatMap { block ->
            when (block) {
                is WorkflowLogBlock.PlainLines -> block.lines
                is WorkflowLogBlock.SubGroup -> block.lines
            }
        }
        val matchedStep = steps.firstOrNull { step ->
            step.number !in usedStepNumbers && (
                step.name.equals(sec.title, ignoreCase = true) ||
                    "Run ${step.name}".equals(sec.title, ignoreCase = true) ||
                    sec.title.contains(step.name, ignoreCase = true)
                )
        } ?: steps.getOrNull(idx)?.takeIf { it.number !in usedStepNumbers }
        if (matchedStep != null) usedStepNumbers.add(matchedStep.number)

        WorkflowLogSection(
            id = "section_$idx",
            title = matchedStep?.name?.takeIf { it.isNotBlank() } ?: sec.title,
            stepNumber = matchedStep?.number ?: (idx + 1),
            status = matchedStep?.status,
            conclusion = matchedStep?.conclusion,
            blocks = sec.blocks.toList(),
            totalLines = allLines.size,
            errorCount = allLines.count { it.kind == WorkflowLogLineKind.ERROR },
            warningCount = allLines.count { it.kind == WorkflowLogLineKind.WARNING }
        )
    }
}

private enum class WorkflowLogFilterMode { ALL, ISSUES_ONLY }

@Composable
internal fun WorkflowLogViewer(
    job: WorkflowJobSummary,
    logs: String?,
    isLoading: Boolean,
    onBack: () -> Unit
) {
    val strings = appStrings()
    val expressiveUiEnabled = LocalExpressiveUiEnabled.current
    val sections = remember(logs, job.steps) {
        if (logs.isNullOrBlank()) emptyList() else parseWorkflowLogSections(logs, job.steps)
    }
    var filterMode by remember(job.id) { mutableStateOf(WorkflowLogFilterMode.ALL) }
    var showTimestamps by remember(job.id) { mutableStateOf(false) }
    var wrapLines by remember(job.id) { mutableStateOf(true) }

    val totalIssueCount = remember(sections) {
        sections.sumOf { it.errorCount + it.warningCount }
    }

    val expandedSections = remember(job.id, sections) {
        mutableStateMapOf<String, Boolean>().apply {
            sections.forEach { sec ->
                put(sec.id, false)
            }
        }
    }
    val expandedSubGroups = remember(job.id, sections) {
        mutableStateMapOf<String, Boolean>().apply {
            sections.forEach { sec ->
                sec.blocks.filterIsInstance<WorkflowLogBlock.SubGroup>().forEach { grp ->
                    put(grp.id, false)
                }
            }
        }
    }

    val visibleSections = remember(sections, filterMode) {
        if (filterMode == WorkflowLogFilterMode.ALL) {
            sections
        } else {
            sections.mapNotNull { sec ->
                val filteredBlocks = sec.blocks.mapNotNull { block ->
                    when (block) {
                        is WorkflowLogBlock.PlainLines -> {
                            val kept = block.lines.filter {
                                it.kind == WorkflowLogLineKind.ERROR || it.kind == WorkflowLogLineKind.WARNING
                            }
                            if (kept.isEmpty()) null else WorkflowLogBlock.PlainLines(kept)
                        }
                        is WorkflowLogBlock.SubGroup -> {
                            val kept = block.lines.filter {
                                it.kind == WorkflowLogLineKind.ERROR || it.kind == WorkflowLogLineKind.WARNING
                            }
                            if (kept.isEmpty()) null else block.copy(lines = kept)
                        }
                    }
                }
                if (filteredBlocks.isEmpty()) null else sec.copy(blocks = filteredBlocks)
            }
        }
    }

    val anyExpanded = sections.any { expandedSections[it.id] == true }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!expressiveUiEnabled) {
                            MaxxingHeaderIconButton(
                                icon = Lucide.ArrowLeft,
                                contentDescription = strings.actionsJobsBack,
                                onClick = onBack
                            )
                        }
                        val (jIcon, jTint) = actionStatusVisual(job.status, job.conclusion)
                        Icon(jIcon, contentDescription = null, tint = jTint, modifier = Modifier.size(18.dp))
                        Text(
                            text = job.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        MaxxingHeaderIconButton(
                            icon = Lucide.Clock,
                            contentDescription = "Timestamps",
                            onClick = { showTimestamps = !showTimestamps },
                            containerColor = if (showTimestamps) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (showTimestamps) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        )
                        MaxxingHeaderActionButton(
                            label = if (wrapLines) strings.diffScrollMode else strings.diffWrapMode,
                            onClick = { wrapLines = !wrapLines }
                        )
                    }

                    if (!isLoading && sections.isNotEmpty()) {
                        MaxxingDockConnectedPillGroup(
                            items = WorkflowLogFilterMode.entries,
                            selectedPredicate = { filterMode == it },
                            labelProvider = { mode ->
                                when (mode) {
                                    WorkflowLogFilterMode.ALL -> "${strings.actionsAllRuns} (${sections.size})"
                                    WorkflowLogFilterMode.ISSUES_ONLY -> "Errors / Warnings ($totalIssueCount)"
                                }
                            },
                            iconProvider = { mode ->
                                when (mode) {
                                    WorkflowLogFilterMode.ALL -> Lucide.Terminal
                                    WorkflowLogFilterMode.ISSUES_ONLY -> Lucide.CircleAlert
                                }
                            },
                            onSelect = { filterMode = it },
                            fillEqualWidth = true,
                            unselectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }
                }
            }

            when {
                isLoading -> Box(
                    Modifier
                        .fillMaxSize()
                        .padding(bottom = if (expressiveUiEnabled) MaxxingDockBottomInset else 0.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MaxxingLoadingState(message = strings.actionsLoadingLogs)
                }

                logs.isNullOrBlank() || sections.isEmpty() -> MaxxingCenteredEmptyState(
                    icon = Lucide.FileCode,
                    title = strings.actionsNoLogs
                )

                visibleSections.isEmpty() -> MaxxingCenteredEmptyState(
                    icon = Lucide.CircleCheck,
                    title = "No errors or warnings",
                    actionLabel = strings.actionsAllRuns,
                    onAction = { filterMode = WorkflowLogFilterMode.ALL }
                )

                else -> {
                    SelectionContainer(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                top = 12.dp,
                                end = 12.dp,
                                bottom = rememberMaxxingDockBottomPadding(legacyBottom = 24.dp)
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = visibleSections,
                                key = { _, section -> section.id },
                                contentType = { _, _ -> "log_section" }
                            ) { _, section ->
                                val isExpanded = expandedSections[section.id] == true ||
                                    filterMode == WorkflowLogFilterMode.ISSUES_ONLY
                                WorkflowLogSectionCard(
                                    section = section,
                                    expanded = isExpanded,
                                    expandedSubGroups = expandedSubGroups,
                                    forceExpandSubGroups = filterMode == WorkflowLogFilterMode.ISSUES_ONLY,
                                    showTimestamps = showTimestamps,
                                    wrapLines = wrapLines,
                                    onToggleExpand = {
                                        expandedSections[section.id] = !isExpanded
                                    },
                                    onToggleSubGroup = { grpId ->
                                        expandedSubGroups[grpId] = !(expandedSubGroups[grpId] == true)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (expressiveUiEnabled) {
            val labelPillShape = rememberConnectedPillShape(
                index = 1,
                count = 2,
                pressed = false,
                outerRadius = 22.dp,
                innerRadius = 6.dp,
                keepOuterConcentric = true
            )
            MaxxingDockAppearTransition(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                MaxxingDockThreeSlotBar(
                    onBack = onBack,
                    centerContent = {
                        Surface(
                            shape = labelPillShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .height(44.dp)
                                .weight(1f, fill = false)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Lucide.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = job.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    rightContent = {}
                )
            }
        }
    }
}

@Composable
private fun WorkflowLogSectionCard(
    section: WorkflowLogSection,
    expanded: Boolean,
    expandedSubGroups: Map<String, Boolean>,
    forceExpandSubGroups: Boolean,
    showTimestamps: Boolean,
    wrapLines: Boolean,
    onToggleExpand: () -> Unit,
    onToggleSubGroup: (String) -> Unit
) {
    val (statusIcon, statusTint) = when {
        section.errorCount > 0 || section.conclusion == "failure" || section.conclusion == "timed_out" ->
            Lucide.CircleAlert to MaterialTheme.colorScheme.error
        section.status != null -> actionStatusVisual(section.status, section.conclusion)
        else -> Lucide.CircleCheck to Color(0xFF16A34A)
    }

    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Stage 1: Step / Section Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (expanded) Lucide.ChevronDown else Lucide.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = section.stepNumber?.let { "$it. ${section.title}" } ?: section.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (section.errorCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ) {
                        Text(
                            text = "${section.errorCount} err",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                if (section.warningCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFF59E0B).copy(alpha = 0.20f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Text(
                            text = "${section.warningCount} warn",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Text(
                        text = "${section.totalLines}L",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    section.blocks.forEach { block ->
                        when (block) {
                            is WorkflowLogBlock.SubGroup -> {
                                val grpExpanded = forceExpandSubGroups || (expandedSubGroups[block.id] == true)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        // Stage 2: Nested Group Header
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onToggleSubGroup(block.id) }
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (grpExpanded) Lucide.ChevronDown else Lucide.ChevronRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = block.title,
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${block.lines.size}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        AnimatedVisibility(visible = grpExpanded) {
                                            WorkflowLogLinesBlock(
                                                lines = block.lines,
                                                showTimestamps = showTimestamps,
                                                wrapLines = wrapLines,
                                                modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            is WorkflowLogBlock.PlainLines -> {
                                WorkflowLogLinesBlock(
                                    lines = block.lines,
                                    showTimestamps = showTimestamps,
                                    wrapLines = wrapLines
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkflowLogLinesBlock(
    lines: List<WorkflowLogLine>,
    showTimestamps: Boolean,
    wrapLines: Boolean,
    modifier: Modifier = Modifier
) {
    val hScroll = rememberScrollState()
    val containerModifier = if (wrapLines) {
        modifier.fillMaxWidth()
    } else {
        modifier.fillMaxWidth().horizontalScroll(hScroll)
    }
    Column(
        modifier = containerModifier,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        lines.forEach { line ->
            val bgColor = when (line.kind) {
                WorkflowLogLineKind.ERROR -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                WorkflowLogLineKind.WARNING -> Color(0xFFF59E0B).copy(alpha = 0.14f)
                WorkflowLogLineKind.NOTICE -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.30f)
                else -> Color.Transparent
            }
            val textColor = when (line.kind) {
                WorkflowLogLineKind.ERROR -> MaterialTheme.colorScheme.error
                WorkflowLogLineKind.WARNING -> Color(0xFFD97706)
                WorkflowLogLineKind.COMMAND -> MaterialTheme.colorScheme.primary
                WorkflowLogLineKind.NOTICE -> MaterialTheme.colorScheme.tertiary
                WorkflowLogLineKind.NORMAL -> MaterialTheme.colorScheme.onSurface
            }
            Row(
                modifier = Modifier
                    .then(if (wrapLines) Modifier.fillMaxWidth() else Modifier)
                    .background(bgColor, RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.5.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = line.lineNumber.toString().padStart(4, ' '),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    maxLines = 1,
                    softWrap = false
                )
                if (showTimestamps && !line.timestamp.isNullOrBlank()) {
                    Text(
                        text = line.timestamp,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
                if (line.kind == WorkflowLogLineKind.ERROR) {
                    Icon(
                        imageVector = Lucide.CircleAlert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 2.dp).size(12.dp)
                    )
                } else if (line.kind == WorkflowLogLineKind.WARNING) {
                    Icon(
                        imageVector = Lucide.TriangleAlert,
                        contentDescription = null,
                        tint = Color(0xFFD97706),
                        modifier = Modifier.padding(top = 2.dp).size(12.dp)
                    )
                }
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        lineHeight = 16.5.sp
                    ),
                    color = textColor,
                    maxLines = if (wrapLines) Int.MAX_VALUE else 1,
                    softWrap = wrapLines
                )
            }
        }
    }
}
