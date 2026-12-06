package dev.maxxing.github.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.FileCode
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import dev.maxxing.github.ui.components.MaxxingFullScreenEditorScaffold
import dev.maxxing.github.ui.i18n.appStrings

/** One starter workflow offered when creating a new Actions workflow file. */
data class WorkflowStarter(
    val name: String,
    val description: String,
    val fileName: String,
    val content: String
)

/**
 * Starter workflows, mirroring the suggestions GitHub shows on
 * "Actions → New workflow". Bodies are intentionally compact but valid.
 */
object WorkflowStarters {

    private val checkoutAndRun = """
        name: CI
        on:
          push:
            branches: [ main ]
          pull_request:

        jobs:
          build:
            runs-on: ubuntu-latest
            steps:
              - uses: actions/checkout@v4
              - name: Run a one-line script
                run: echo "Hello, world!"
    """.trimIndent()

    val all: List<WorkflowStarter> = listOf(
        WorkflowStarter(
            name = "Simple workflow",
            description = "Start with a minimal workflow that runs on every push and pull request.",
            fileName = "blank.yml",
            content = checkoutAndRun
        ),
        WorkflowStarter(
            name = "Manual workflow",
            description = "Run on demand with workflow_dispatch inputs.",
            fileName = "manual.yml",
            content = """
                name: Manual workflow
                on:
                  workflow_dispatch:
                    inputs:
                      environment:
                        description: "Environment to deploy"
                        required: true
                        default: "staging"

                jobs:
                  run:
                    runs-on: ubuntu-latest
                    steps:
                      - uses: actions/checkout@v4
                      - name: Show input
                        run: echo "environment=${'$'}{{ inputs.environment }}"
            """.trimIndent()
        ),
        WorkflowStarter(
            name = "Gradle CI",
            description = "Build and test a Gradle project with the wrapper and dependency cache.",
            fileName = "gradle.yml",
            content = """
                name: Gradle CI
                on:
                  push:
                    branches: [ main ]
                  pull_request:

                jobs:
                  build:
                    runs-on: ubuntu-latest
                    steps:
                      - uses: actions/checkout@v4
                      - uses: actions/setup-java@v4
                        with:
                          distribution: temurin
                          java-version: '21'
                      - uses: gradle/actions/setup-gradle@v4
                      - name: Build and test
                        run: ./gradlew build --no-daemon
            """.trimIndent()
        ),
        WorkflowStarter(
            name = "Android CI",
            description = "Assemble a debug APK and upload it as an artifact.",
            fileName = "android.yml",
            content = """
                name: Android CI
                on:
                  push:
                    branches: [ main ]
                  pull_request:

                jobs:
                  build:
                    runs-on: ubuntu-latest
                    steps:
                      - uses: actions/checkout@v4
                      - uses: actions/setup-java@v4
                        with:
                          distribution: temurin
                          java-version: '21'
                      - uses: gradle/actions/setup-gradle@v4
                      - name: Assemble debug APK
                        run: ./gradlew :androidApp:assembleDebug --no-daemon
                      - uses: actions/upload-artifact@v4
                        with:
                          name: debug-apk
                          path: androidApp/build/outputs/apk/debug/*.apk
            """.trimIndent()
        ),
        WorkflowStarter(
            name = "Node.js CI",
            description = "Install, lint and test a Node.js project.",
            fileName = "node.js.yml",
            content = """
                name: Node.js CI
                on:
                  push:
                    branches: [ main ]
                  pull_request:

                jobs:
                  build:
                    runs-on: ubuntu-latest
                    steps:
                      - uses: actions/checkout@v4
                      - uses: actions/setup-node@v4
                        with:
                          node-version: '20'
                          cache: npm
                      - run: npm ci
                      - run: npm test
            """.trimIndent()
        ),
        WorkflowStarter(
            name = "Python application",
            description = "Install dependencies and run tests on multiple Python versions.",
            fileName = "python-app.yml",
            content = """
                name: Python application
                on:
                  push:
                    branches: [ main ]
                  pull_request:

                jobs:
                  build:
                    runs-on: ubuntu-latest
                    steps:
                      - uses: actions/checkout@v4
                      - uses: actions/setup-python@v5
                        with:
                          python-version: '3.12'
                      - run: pip install -r requirements.txt
                      - run: pytest
            """.trimIndent()
        ),
        WorkflowStarter(
            name = "Release on tag",
            description = "Create a GitHub Release when a version tag is pushed.",
            fileName = "release.yml",
            content = """
                name: Release
                on:
                  push:
                    tags:
                      - 'v*'

                permissions:
                  contents: write

                jobs:
                  release:
                    runs-on: ubuntu-latest
                    steps:
                      - uses: actions/checkout@v4
                      - name: Publish release
                        uses: softprops/action-gh-release@v2
            """.trimIndent()
        )
    )

    val yourself: WorkflowStarter = WorkflowStarter(
        name = "",
        description = "",
        fileName = "main.yml",
        content = checkoutAndRun
    )
}

/**
 * Template picker shown before the workflow editor, like GitHub's
 * "New workflow" page that lists starter workflows above
 * "set up a workflow yourself".
 */
@Composable
fun WorkflowTemplatePickerDialog(
    onChoose: (WorkflowStarter) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = appStrings()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.workflowChooseTemplateTitle) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item(key = "yourself") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Lucide.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.workflowSetupYourself,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = strings.workflowSetupYourselfHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onChoose(WorkflowStarters.yourself) }) {
                            Text(strings.workflowChoose)
                        }
                    }
                }
                items(items = WorkflowStarters.all, key = { it.fileName }) { starter ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Lucide.FileCode, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = starter.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = starter.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { onChoose(starter) }) {
                            Text(strings.workflowChoose)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

/**
 * Workflow file editor: the file name under `.github/workflows/`, the commit
 * message and the YAML body. The commit is made straight to the repository's
 * default branch through the contents API, exactly like GitHub's web editor
 * when "Commit directly" is selected.
 */
@Composable
fun WorkflowEditorDialog(
    starter: WorkflowStarter,
    isSubmitting: Boolean,
    errorMsg: String?,
    onDismiss: () -> Unit,
    onCommit: (path: String, commitMessage: String, content: String) -> Unit
) {
    val strings = appStrings()
    var fileName by remember(starter) { mutableStateOf(starter.fileName) }
    var commitMessage by remember(starter) { mutableStateOf("Create ${starter.fileName}") }
    var content by remember(starter) { mutableStateOf(starter.content) }
    var attempted by remember(starter) { mutableStateOf(false) }

    val cleanName = fileName.trim()
    val fileNameValid = cleanName.isNotEmpty() &&
        !cleanName.contains('/') &&
        !cleanName.contains('\\') &&
        (cleanName.endsWith(".yml") || cleanName.endsWith(".yaml"))
    val path = ".github/workflows/$cleanName"

    MaxxingFullScreenEditorScaffold(
        title = strings.workflowNewTitle,
        subtitle = starter.name.takeIf { it.isNotBlank() } ?: strings.workflowSetupYourself,
        saveLabel = strings.workflowCreateAction,
        canSave = fileNameValid && content.isNotBlank(),
        isSubmitting = isSubmitting,
        bodyValue = content,
        onBodyChange = { content = it },
        bodyLabel = strings.workflowContentLabel,
        onDismiss = onDismiss,
        onSave = {
            attempted = true
            if (fileNameValid && content.isNotBlank()) {
                onCommit(
                    path,
                    commitMessage.trim().ifBlank { "Create $cleanName" },
                    content
                )
            }
        },
        errorMsg = errorMsg,
        useMonospace = true,
        headerContent = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.workflowFileNameLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = ".github/workflows/",
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.width(4.dp))
                    OutlinedTextField(
                        value = fileName,
                        onValueChange = { fileName = it },
                        modifier = Modifier.weight(1f),
                        enabled = !isSubmitting,
                        singleLine = true,
                        isError = attempted && !fileNameValid,
                        supportingText = if (attempted && !fileNameValid) {
                            { Text(strings.workflowFileNameInvalid) }
                        } else null
                    )
                }
                Text(
                    text = path,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace
                )
                OutlinedTextField(
                    value = commitMessage,
                    onValueChange = { commitMessage = it },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting,
                    singleLine = true,
                    label = { Text(strings.workflowCommitMessageLabel) }
                )
            }
        }
    )
}
