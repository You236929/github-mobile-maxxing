package dev.maxxing.github.model

/**
 * An issue template read from `.github/ISSUE_TEMPLATE` in a repository.
 *
 * GitHub supports two shapes there: Markdown files with YAML front matter
 * (title/body/labels pre-filled) and YAML issue forms (`type: input`, …)
 * rendered as a questionnaire. Both are normalised into this single model.
 */
data class IssueTemplate(
    val fileName: String,
    val name: String,
    val about: String? = null,
    val title: String = "",
    val body: String = "",
    val labels: List<String> = emptyList(),
    val form: IssueForm? = null,
    val supported: Boolean = true
) {
    val isForm: Boolean get() = form != null
}

data class IssueForm(
    val description: String? = null,
    val fields: List<IssueFormField> = emptyList()
)

sealed interface IssueFormField {
    val id: String
    val label: String

    /** Static explanatory Markdown rendered as part of the form. */
    data class Markdown(val value: String) : IssueFormField {
        override val id: String = "markdown"
        override val label: String = ""
    }

    data class Input(
        override val id: String,
        override val label: String,
        val description: String? = null,
        val placeholder: String? = null,
        val initialValue: String = "",
        val required: Boolean = false
    ) : IssueFormField

    data class Textarea(
        override val id: String,
        override val label: String,
        val description: String? = null,
        val placeholder: String? = null,
        val initialValue: String = "",
        val required: Boolean = false,
        val render: String? = null
    ) : IssueFormField

    data class Dropdown(
        override val id: String,
        override val label: String,
        val description: String? = null,
        val options: List<String> = emptyList(),
        val defaultOption: String? = null,
        val multiple: Boolean = false,
        val required: Boolean = false
    ) : IssueFormField

    data class Checkboxes(
        override val id: String,
        override val label: String,
        val description: String? = null,
        val options: List<IssueFormCheckbox> = emptyList()
    ) : IssueFormField
}

data class IssueFormCheckbox(val label: String, val required: Boolean = false)

/** Answer for one field; Markdown fields never carry answers. */
sealed interface IssueFormAnswer {
    data class Text(val value: String) : IssueFormAnswer
    data class Choices(val values: Set<String>) : IssueFormAnswer
    data class Checked(val values: List<Boolean>) : IssueFormAnswer
}

/** Initial answers implied by the template (input `value:` and dropdown `default:`). */
fun IssueForm.initialAnswers(): Map<String, IssueFormAnswer> = fields.mapNotNull { field ->
    when (field) {
        is IssueFormField.Markdown -> null
        is IssueFormField.Input ->
            field.id to IssueFormAnswer.Text(field.initialValue)
        is IssueFormField.Textarea ->
            field.id to IssueFormAnswer.Text(field.initialValue)
        is IssueFormField.Dropdown -> {
            val default = field.defaultOption
            field.id to if (default.isNullOrBlank()) {
                IssueFormAnswer.Choices(emptySet())
            } else {
                IssueFormAnswer.Choices(setOf(default))
            }
        }
        is IssueFormField.Checkboxes ->
            field.id to IssueFormAnswer.Checked(List(field.options.size) { false })
    }
}.toMap()

private fun IssueFormAnswer.text(): String = when (this) {
    is IssueFormAnswer.Text -> value.trim()
    is IssueFormAnswer.Choices -> values.joinToString(", ")
    is IssueFormAnswer.Checked -> ""
}

/** Ids of fields whose `required` marker (or required checkbox) has not been satisfied. */
fun IssueForm.missingRequiredAnswers(answers: Map<String, IssueFormAnswer>): List<String> =
    fields.mapNotNull { field ->
        when (field) {
            is IssueFormField.Markdown -> null
            is IssueFormField.Input ->
                field.id.takeIf { field.required && answers[field.id]?.text().isNullOrEmpty() }
            is IssueFormField.Textarea ->
                field.id.takeIf { field.required && answers[field.id]?.text().isNullOrEmpty() }
            is IssueFormField.Dropdown ->
                field.id.takeIf { field.required && answers[field.id]?.text().isNullOrEmpty() }
            is IssueFormField.Checkboxes -> {
                val checked = (answers[field.id] as? IssueFormAnswer.Checked)?.values
                val missing = field.options.indices.any { index ->
                    field.options[index].required && checked?.getOrNull(index) != true
                }
                field.id.takeIf { missing }
            }
        }
    }

/** Renders the answers the way GitHub's issue forms do: `### Label` sections joined by blank lines. */
fun IssueForm.toMarkdown(answers: Map<String, IssueFormAnswer>): String =
    fields.mapNotNull { field ->
        if (field is IssueFormField.Markdown) return@mapNotNull null
        val answer = answers[field.id]
        val value = when (field) {
            is IssueFormField.Checkboxes -> {
                val checked = (answer as? IssueFormAnswer.Checked)?.values
                field.options.mapIndexed { index, option ->
                    "- [${if (checked?.getOrNull(index) == true) "X" else " "}] ${option.label}"
                }.joinToString("\n")
            }
            is IssueFormField.Textarea -> {
                val text = answer?.text().orEmpty()
                val rendered = if (text.isEmpty()) {
                    "_No response_"
                } else if (!field.render.isNullOrBlank()) {
                    "```${field.render}\n$text\n```"
                } else {
                    text
                }
                rendered
            }
            else -> answer?.text().orEmpty().ifEmpty { "_No response_" }
        }
        "### ${field.label.trim()}\n\n$value"
    }.joinToString("\n\n")
