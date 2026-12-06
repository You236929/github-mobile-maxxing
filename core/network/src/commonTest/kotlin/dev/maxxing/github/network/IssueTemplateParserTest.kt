package dev.maxxing.github.network

import dev.maxxing.github.model.IssueFormField
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class IssueTemplateParserTest {

    // Shape taken from wzgrx/PureLive's 1-bug.yml: block scalars (|) inside
    // markdown values, descriptions and placeholders, inline label lists,
    // dropdown options and per-option required checkboxes.
    private val bugForm = """
        name: 问题反馈 / Bug report
        description: 闪退、打不开、功能不正常。
        title: "[问题] "
        labels: ["bug", "待分类"]
        body:
          - type: markdown
            attributes:
              value: |
                欢迎反馈已有功能与公开回放的bug。
                - 一个 issue 只写一个问题。
          - type: checkboxes
            id: checks
            attributes:
              label: 提交前确认
              options:
                - label: 我已经搜索过，没有相同的问题
                  required: true
                - label: 这个 issue 只写了一个问题
                  required: true
          - type: input
            id: version
            attributes:
              label: 应用版本
              description: 在“设置 → 关于”里看。
              placeholder: 5.4.4（5108）
            validations:
              required: true
          - type: dropdown
            id: client
            attributes:
              label: 使用的端
              options:
                - Android 手机
                - Windows
            validations:
              required: true
          - type: textarea
            id: steps
            attributes:
              label: 复现步骤
              description: |
                从打开应用开始，一步一步写。
                别人照做能看到同样的问题。
              placeholder: |
                1. 打开应用
                2. 点某个直播间
            validations:
              required: true
          - type: textarea
            id: log
            attributes:
              label: 日志
              description: 导出方法见设置。
              render: text
            validations:
              required: false
    """.trimIndent()

    @Test
    fun parsesFormWithBlockScalarsAndOptions() {
        val template = IssueTemplateParser.parse("1-bug.yml", bugForm)
        assertNotNull(template)
        assertTrue(template.supported, "block scalars must not make a form unsupported")
        assertEquals("问题反馈 / Bug report", template.name)
        assertEquals("[问题] ", template.title)
        assertEquals(listOf("bug", "待分类"), template.labels)
        val form = assertNotNull(template.form)
        assertEquals(6, form.fields.size)

        val markdown = form.fields[0] as IssueFormField.Markdown
        assertTrue("一个 issue 只写一个问题" in markdown.value)
        assertTrue(markdown.value.contains("\n"), "block scalar keeps its line breaks")

        val checkboxes = form.fields[1] as IssueFormField.Checkboxes
        assertEquals(2, checkboxes.options.size)
        assertTrue(checkboxes.options.all { it.required })

        val version = form.fields[2] as IssueFormField.Input
        assertEquals("应用版本", version.label)
        assertTrue(version.required)

        val client = form.fields[3] as IssueFormField.Dropdown
        assertEquals(listOf("Android 手机", "Windows"), client.options)

        val steps = form.fields[4] as IssueFormField.Textarea
        assertTrue(steps.placeholder!!.contains("点某个直播间"), "block placeholder keeps both lines")
        assertEquals("text", (form.fields[5] as IssueFormField.Textarea).render)
    }

    @Test
    fun ignoresConfigFile() {
        assertEquals(null, IssueTemplateParser.parse("config.yml", "blank_issues_enabled: false"))
    }

    @Test
    fun parsesMarkdownTemplateAndLabels() {
        val template = IssueTemplateParser.parse(
            "bug.md",
            """
            ---
            name: Bug report
            about: Something is broken
            title: "[bug] "
            labels: bug, ui
            ---

            Describe the bug.
            """.trimIndent()
        )
        assertNotNull(template)
        assertEquals("Bug report", template.name)
        assertEquals(listOf("bug", "ui"), template.labels)
        assertTrue(template.body.contains("Describe the bug."))
    }
}
