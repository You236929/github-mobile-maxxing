package dev.maxxing.github.network

import dev.maxxing.github.model.WorkflowDispatchInput

/**
 * Reads the `on.workflow_dispatch.inputs` section of a workflow file so the
 * app can render the same typed form GitHub's web UI shows on "Run workflow".
 *
 * This is a deliberately small reader for the issue-forms style subset used by
 * `workflow_dispatch` inputs: nested keys, scalars, quoted scalars, block
 * scalars (`|`, `>`) and inline or block `options` lists. Anything unknown is
 * ignored rather than failing the whole workflow.
 */
object WorkflowInputParser {

    private data class Line(val indent: Int, val content: String)

    fun parseInputs(yaml: String): List<WorkflowDispatchInput> {
        val lines = yaml.replace("\r", "").lines().mapNotNull { raw ->
            val expanded = raw.replace("\t", "  ")
            if (expanded.isBlank()) return@mapNotNull null
            val trimmed = expanded.trim()
            if (trimmed.startsWith("#")) return@mapNotNull null
            Line(expanded.takeWhile { it == ' ' }.length, trimmed)
        }

        val dispatchIndex = lines.indexOfFirst { it.content.startsWith("workflow_dispatch:") }
        if (dispatchIndex < 0) return emptyList()
        val dispatchIndent = lines[dispatchIndex].indent

        val inputsIndex = lines.indices.firstOrNull { index ->
            index > dispatchIndex &&
                lines[index].indent > dispatchIndent &&
                lines[index].content.startsWith("inputs:")
        } ?: return emptyList()
        val inputsIndent = lines[inputsIndex].indent

        val first = lines.getOrNull(inputsIndex + 1) ?: return emptyList()
        if (first.indent <= inputsIndent) return emptyList()
        val keyIndent = first.indent

        val result = mutableListOf<WorkflowDispatchInput>()
        var name: String? = null
        var description: String? = null
        var required = false
        var default: String? = null
        var type = "string"
        var options = emptyList<String>()

        fun flush() {
            val current = name ?: return
            result += WorkflowDispatchInput(
                name = current,
                description = description,
                required = required,
                default = default,
                type = type,
                options = options
            )
        }

        var index = inputsIndex + 1
        while (index < lines.size) {
            val line = lines[index]
            if (line.indent <= inputsIndent) break
            if (line.indent == keyIndent) {
                flush()
                name = keyOf(line.content)
                description = null
                required = false
                default = null
                type = "string"
                options = emptyList()
                index++
                continue
            }
            if (line.indent < keyIndent) {
                index++
                continue
            }
            val key = keyOf(line.content)
            if (key == null) {
                index++
                continue
            }
            val value = valueOf(line.content)
            when (key) {
                "description" -> {
                    if (value.isBlank() || value == "|" || value == ">") {
                        val (block, next) = collectBlock(lines, index + 1, line.indent, folded = value.startsWith(">"))
                        description = block.ifBlank { null }
                        index = next
                        continue
                    }
                    description = scalar(value)
                }
                "required" -> required = value.trim().equals("true", ignoreCase = true)
                "default" -> default = scalar(value).ifBlank { null }
                "type" -> type = scalar(value).ifBlank { "string" }
                "options" -> {
                    if (value.trim().startsWith("[")) {
                        options = inlineList(value)
                    } else {
                        val (list, next) = collectOptions(lines, index + 1, line.indent)
                        options = list
                        index = next
                        continue
                    }
                }
            }
            index++
        }
        flush()
        return result
    }

    private fun keyOf(content: String): String? {
        val colon = content.indexOf(':')
        if (colon <= 0) return null
        val key = content.substring(0, colon).trim().trim('"', '\'')
        if (key.isEmpty() || key.contains(' ')) return null
        return key
    }

    private fun valueOf(content: String): String {
        val colon = content.indexOf(':')
        if (colon < 0) return ""
        return content.substring(colon + 1).trim()
    }

    private fun scalar(value: String): String {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return ""
        val quoted = trimmed.length >= 2 &&
            ((trimmed.first() == '"' && trimmed.last() == '"') ||
                (trimmed.first() == '\'' && trimmed.last() == '\''))
        if (quoted) return trimmed.substring(1, trimmed.length - 1)
        // Strip a trailing " # comment" that is outside quotes.
        var inSingle = false
        var inDouble = false
        var cut = trimmed.length
        trimmed.forEachIndexed { i, c ->
            when {
                c == '\'' && !inDouble -> inSingle = !inSingle
                c == '"' && !inSingle -> inDouble = !inDouble
                c == '#' && !inSingle && !inDouble && i > 0 && trimmed[i - 1].isWhitespace() -> {
                    cut = i
                    return@forEachIndexed
                }
            }
        }
        return trimmed.substring(0, cut).trim()
    }

    private fun inlineList(value: String): List<String> {
        val inner = value.trim().removePrefix("[").removeSuffix("]")
        if (inner.isBlank()) return emptyList()
        return inner.split(',')
            .map { scalar(it) }
            .filter { it.isNotBlank() }
    }

    private fun collectBlock(
        lines: List<Line>,
        start: Int,
        parentIndent: Int,
        folded: Boolean
    ): Pair<String, Int> {
        var index = start
        val collected = mutableListOf<String>()
        while (index < lines.size && lines[index].indent > parentIndent) {
            collected += lines[index].content
            index++
        }
        val text = if (folded) collected.joinToString(" ") else collected.joinToString("\n")
        return text.trim() to index
    }

    private fun collectOptions(
        lines: List<Line>,
        start: Int,
        parentIndent: Int
    ): Pair<List<String>, Int> {
        var index = start
        val options = mutableListOf<String>()
        while (index < lines.size && lines[index].indent > parentIndent) {
            val content = lines[index].content
            if (!content.startsWith("-")) break
            val raw = content.removePrefix("-").trim()
            // "- {label: x}" style maps are not valid for workflow_dispatch.
            val option = if (raw.contains(':')) "" else scalar(raw)
            if (option.isNotBlank()) options += option
            index++
        }
        return options to index
    }
}
