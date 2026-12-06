package dev.maxxing.github.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.FilePlus
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import dev.maxxing.github.model.IssueForm
import dev.maxxing.github.model.IssueFormAnswer
import dev.maxxing.github.model.IssueFormField
import dev.maxxing.github.model.IssueTemplate
import dev.maxxing.github.model.initialAnswers
import dev.maxxing.github.model.missingRequiredAnswers
import dev.maxxing.github.model.toMarkdown
import dev.maxxing.github.ui.components.GitHubMarkdown
import dev.maxxing.github.ui.i18n.appStrings

/**
 * Lists the templates declared by the repository, mirroring the template chooser GitHub shows at
 * `/issues/new`. [onChoose] gets `null` for the blank issue entry.
 */
@Composable
fun IssueTemplatePickerDialog(
    templates: List<IssueTemplate>,
    onChoose: (IssueTemplate?) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = appStrings()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.issueTemplatePickerTitle) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                templates.forEach { template ->
                    TemplateRow(
                        template = template,
                        onClick = { onChoose(template) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                TemplateRow(template = null, onClick = { onChoose(null) })
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun TemplateRow(template: IssueTemplate?, onClick: () -> Unit) {
    val strings = appStrings()
    val title = template?.name ?: strings.issueTemplateBlank
    val subtitle = when {
        template == null -> strings.issueTemplateBlankHint
        !template.supported -> strings.issueTemplateUnsupported
        else -> template.about.orEmpty()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (template == null) Lucide.FilePlus else Lucide.FileText,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}

/**
 * Compose counterpart of an issue form (`type: input` / `dropdown` / `checkboxes` …).
 * Answers are rendered into GitHub's `### Label` Markdown layout before the issue is created.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun IssueFormDialog(
    template: IssueTemplate,
    isSubmitting: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSubmit: (title: String, body: String, labels: List<String>) -> Unit
) {
    val strings = appStrings()
    val form = template.form ?: IssueForm(fields = emptyList())
    var title by remember(template.fileName) { mutableStateOf(template.title) }
    var answers by remember(template.fileName) { mutableStateOf(form.initialAnswers()) }
    var attempted by remember(template.fileName) { mutableStateOf(false) }
    val missing = form.missingRequiredAnswers(answers)
    val titleMissing = title.isBlank()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize().imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(enabled = !isSubmitting, onClick = onDismiss) {
                        Icon(Lucide.X, contentDescription = strings.closeEditor)
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = template.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        Text(
                            text = strings.issueTemplateUsing(template.fileName),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Button(
                        enabled = !isSubmitting && !titleMissing && missing.isEmpty(),
                        onClick = {
                            attempted = true
                            if (titleMissing || missing.isNotEmpty()) return@Button
                            onSubmit(title.trim(), form.toMarkdown(answers), template.labels)
                        }
                    ) {
                        Text(strings.issueFormSubmit)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                template.about?.takeIf { it.isNotBlank() }?.let { about ->
                    Text(
                        text = about,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    enabled = !isSubmitting,
                    label = { Text(strings.repoIssueTitleLabel) },
                    isError = attempted && titleMissing,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                form.fields.forEach { field ->
                    FormFieldInput(
                        field = field,
                        answer = answers[field.id],
                        invalid = attempted && missing.contains(field.id),
                        enabled = !isSubmitting,
                        onAnswer = { answer -> answers = answers + (field.id to answer) }
                    )
                }
                if (error != null) {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormFieldInput(
    field: IssueFormField,
    answer: IssueFormAnswer?,
    invalid: Boolean,
    enabled: Boolean,
    onAnswer: (IssueFormAnswer) -> Unit
) {
    val strings = appStrings()
    when (field) {
        is IssueFormField.Markdown -> GitHubMarkdown(field.value)

        is IssueFormField.Input -> OutlinedTextField(
            value = (answer as? IssueFormAnswer.Text)?.value.orEmpty(),
            onValueChange = { onAnswer(IssueFormAnswer.Text(it)) },
            enabled = enabled,
            label = { FieldLabel(field.label, field.options.any { it.required }, invalid, strings.issueFormRequired) },
            supportingText = field.supportingText(invalid, strings.issueFormRequired),
            placeholder = field.placeholder?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
            isError = invalid,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        is IssueFormField.Textarea -> OutlinedTextField(
            value = (answer as? IssueFormAnswer.Text)?.value.orEmpty(),
            onValueChange = { onAnswer(IssueFormAnswer.Text(it)) },
            enabled = enabled,
            label = { FieldLabel(field.label, field.options.any { it.required }, invalid, strings.issueFormRequired) },
            supportingText = field.supportingText(invalid, strings.issueFormRequired),
            placeholder = field.placeholder?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
            isError = invalid,
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        is IssueFormField.Dropdown -> {
            val selected = (answer as? IssueFormAnswer.Choices)?.values.orEmpty()
            Column(modifier = Modifier.fillMaxWidth()) {
                FieldLabel(field.label, field.options.any { it.required }, invalid, strings.issueFormRequired)
                field.description?.takeIf { it.isNotBlank() }?.let { description ->
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    field.options.forEach { option ->
                        val isSelected = option in selected
                        FilterChip(
                            selected = isSelected,
                            enabled = enabled,
                            onClick = {
                                val next = if (field.multiple) {
                                    if (isSelected) selected - option else selected + option
                                } else {
                                    if (isSelected) emptySet() else setOf(option)
                                }
                                onAnswer(IssueFormAnswer.Choices(next))
                            },
                            label = { Text(option) }
                        )
                    }
                }
                if (invalid) {
                    Text(
                        text = strings.issueFormRequired,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        is IssueFormField.Checkboxes -> {
            val checked = (answer as? IssueFormAnswer.Checked)?.values.orEmpty()
            Column(modifier = Modifier.fillMaxWidth()) {
                FieldLabel(field.label, field.options.any { it.required }, invalid, strings.issueFormRequired)
                field.description?.takeIf { it.isNotBlank() }?.let { description ->
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                field.options.forEachIndexed { index, option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = enabled) {
                                val current = field.options.indices.map { checked.getOrNull(it) == true }
                                onAnswer(IssueFormAnswer.Checked(current.toMutableList().also { it[index] = !it[index] }))
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked.getOrNull(index) == true,
                            enabled = enabled,
                            onCheckedChange = { value ->
                                val current = field.options.indices.map { checked.getOrNull(it) == true }
                                onAnswer(
                                    IssueFormAnswer.Checked(
                                        current.toMutableList().also { it[index] = value }
                                    )
                                )
                            }
                        )
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
                if (invalid) {
                    Text(
                        text = strings.issueFormRequired,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldLabel(label: String, required: Boolean, invalid: Boolean, requiredText: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (invalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
        if (required) {
            Text(
                text = " *",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
    if (invalid) {
        Text(
            text = requiredText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}

private fun IssueFormField.Input.supportingText(invalid: Boolean, required: String): (@Composable () -> Unit)? =
    description?.takeIf { it.isNotBlank() }?.let { text ->
        { Text(if (invalid) required else text) }
    }

private fun IssueFormField.Textarea.supportingText(invalid: Boolean, required: String): (@Composable () -> Unit)? =
    description?.takeIf { it.isNotBlank() }?.let { text ->
        { Text(if (invalid) required else text) }
    }
