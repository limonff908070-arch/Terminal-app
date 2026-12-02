package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.WorkspaceSqlRecordEntity
import com.example.model.DiagnosisRecord
import com.example.model.toCopyableGuidelinesText
import java.text.DateFormat
import java.util.Date

private enum class SqlFilterTab(val label: String) {
    ALL("All"),
    TROUBLESHOOT("Troubleshoot"),
    RUNNER("Run Guide"),
    BUG_FIX("Bug & Fix"),
    FEATURES("Features"),
    COMMANDS("Commands")
}

private sealed interface UnifiedSqlItem {
    val key: String
    val sortTimestamp: Long
    val title: String
    val fileName: String?
    val summary: String
    val badge: String
    val filterTab: SqlFilterTab
    val copyText: String

    data class DiagnosisEntry(
        val record: DiagnosisRecord
    ) : UnifiedSqlItem {
        override val key: String = "diag_${record.id}"
        override val sortTimestamp: Long = record.createdAt
        override val title: String = record.result.problemTitle
        override val fileName: String? = record.fileName
        override val summary: String = record.result.rootCauseSummary.ifBlank { record.terminalPreview }
        override val badge: String = "TROUBLESHOOT"
        override val filterTab: SqlFilterTab = SqlFilterTab.TROUBLESHOOT
        override val copyText: String = record.result.toCopyableGuidelinesText()
    }

    data class WorkspaceEntry(
        val entity: WorkspaceSqlRecordEntity
    ) : UnifiedSqlItem {
        override val key: String = "work_${entity.id}"
        override val sortTimestamp: Long = entity.createdAt
        override val title: String = entity.title
        override val fileName: String? = entity.fileName
        override val summary: String = entity.summary
        override val badge: String = when (entity.toolType) {
            "PROJECT_RUNNER" -> "RUN GUIDE"
            "BUG_SCAN" -> "BUG SCAN"
            "FIXED_FILE" -> "FIXED FILE"
            "BUG_PROMPT" -> "BUG PROMPT"
            "FEATURE_EXPLORER" -> "FEATURES"
            "TERMUX_COMMAND" -> "COMMAND"
            "PROJECT_ZIP" -> "ZIP SCAN"
            else -> entity.toolType
        }
        override val filterTab: SqlFilterTab = when (entity.toolType) {
            "PROJECT_RUNNER", "PROJECT_ZIP" -> SqlFilterTab.RUNNER
            "BUG_SCAN", "FIXED_FILE", "BUG_PROMPT" -> SqlFilterTab.BUG_FIX
            "FEATURE_EXPLORER" -> SqlFilterTab.FEATURES
            "TERMUX_COMMAND" -> SqlFilterTab.COMMANDS
            else -> SqlFilterTab.ALL
        }
        override val copyText: String = entity.contentText
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SqlDatabaseBottomSheet(
    diagnosisRecords: List<DiagnosisRecord>,
    workspaceRecords: List<WorkspaceSqlRecordEntity>,
    onDismiss: () -> Unit,
    onOpenDiagnosis: (DiagnosisRecord) -> Unit,
    onCopyContent: (String) -> Unit,
    onDeleteDiagnosis: (Long) -> Unit,
    onDeleteWorkspaceRecord: (Long) -> Unit,
    onClearAll: () -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedTab by rememberSaveable { mutableStateOf(SqlFilterTab.ALL) }

    val allItems = remember(diagnosisRecords, workspaceRecords) {
        val diagItems = diagnosisRecords.map { UnifiedSqlItem.DiagnosisEntry(it) }
        val workItems = workspaceRecords.map { UnifiedSqlItem.WorkspaceEntry(it) }
        (workItems + diagItems).sortedByDescending { it.sortTimestamp }
    }

    val filteredItems = remember(allItems, searchQuery, selectedTab) {
        val query = searchQuery.trim().lowercase()
        allItems.filter { item ->
            val matchesTab = selectedTab == SqlFilterTab.ALL || item.filterTab == selectedTab
            val matchesQuery = query.isEmpty() ||
                item.title.lowercase().contains(query) ||
                item.summary.lowercase().contains(query) ||
                (item.fileName?.lowercase()?.contains(query) == true)
            matchesTab && matchesQuery
        }
    }

    val timeFormatter = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.sql_sheet_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${stringResource(R.string.sql_sheet_subtitle)} • ${allItems.size} rows",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (allItems.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAll,
                        modifier = Modifier.testTag("sql_clear_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.sql_clear_all),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sql_search_input"),
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                placeholder = {
                    Text(
                        text = stringResource(R.string.sql_search_hint),
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
                )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SqlFilterTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    FilterChip(
                        selected = selected,
                        onClick = { selectedTab = tab },
                        label = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.testTag("sql_filter_${tab.name.lowercase()}")
                    )
                }
            }

            if (filteredItems.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.sql_empty_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.sql_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 18.dp)
                ) {
                    items(filteredItems, key = { it.key }) { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.testTag("sql_row_${item.key}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = item.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }

                                    Text(
                                        text = timeFormatter.format(Date(item.sortTimestamp)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                val metaLine = listOfNotNull(
                                    item.fileName?.takeIf { it.isNotBlank() },
                                    item.summary.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")

                                if (metaLine.isNotBlank()) {
                                    Text(
                                        text = metaLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { onCopyContent(item.copyText) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("sql_copy_${item.key}"),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.action_copy),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }

                                    if (item is UnifiedSqlItem.DiagnosisEntry) {
                                        OutlinedButton(
                                            onClick = { onOpenDiagnosis(item.record) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("sql_open_${item.key}"),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.sql_open_record),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.weight(1f))

                                    IconButton(
                                        onClick = {
                                            when (item) {
                                                is UnifiedSqlItem.DiagnosisEntry -> onDeleteDiagnosis(item.record.id)
                                                is UnifiedSqlItem.WorkspaceEntry -> onDeleteWorkspaceRecord(item.entity.id)
                                            }
                                        },
                                        modifier = Modifier.testTag("sql_delete_${item.key}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete record",
                                            tint = MaterialTheme.colorScheme.error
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
