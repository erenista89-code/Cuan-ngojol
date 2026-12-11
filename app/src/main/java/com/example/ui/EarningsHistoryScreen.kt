package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EarningRecord
import com.example.data.model.OjolPlatform
import com.example.ui.theme.ExpenseAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.util.formatGroupDateHeader
import com.example.ui.util.formatRupiah
import com.example.ui.util.formatShortDate
import com.example.ui.util.formatTime
import com.example.ui.util.startOfDayMillis

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EarningsHistoryScreen(
    earningsState: UiState<List<EarningRecord>>,
    filteredHistory: List<EarningRecord>,
    filteredSummary: EarningsSummary,
    filterState: HistoryFilterState,
    onSelectPeriod: (PeriodFilter) -> Unit,
    onSelectPlatform: (OjolPlatform?) -> Unit,
    onEditRecord: (EarningRecord) -> Unit,
    onDeleteRecord: (EarningRecord) -> Unit,
    onNavigateToInput: () -> Unit
) {
    var selectedRecordForSheet by remember { mutableStateOf<EarningRecord?>(null) }
    var recordToDelete by remember { mutableStateOf<EarningRecord?>(null) }

    if (recordToDelete != null) {
        val target = recordToDelete!!
        AlertDialog(
            onDismissRequest = { recordToDelete = null },
            title = { Text("Hapus Catatan?") },
            text = {
                Text(
                    "Catatan ${target.platformEnum.displayName} sebesar ${formatRupiah(target.netAmount)} akan dihapus permanen."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRecord(target)
                        recordToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { recordToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (selectedRecordForSheet != null) {
        val record = selectedRecordForSheet!!
        ModalBottomSheet(
            onDismissRequest = { selectedRecordForSheet = null }
        ) {
            RecordDetailSheetContent(
                record = record,
                onEdit = {
                    selectedRecordForSheet = null
                    onEditRecord(record)
                },
                onDelete = {
                    selectedRecordForSheet = null
                    recordToDelete = record
                }
            )
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (earningsState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Memuat riwayat pendapatan...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.widthIn(max = 460.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "Gagal Memuat Riwayat",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = earningsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            is UiState.Success -> {
                val groupedByDay = remember(filteredHistory) {
                    filteredHistory.groupBy { startOfDayMillis(it.dateMillis) }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .testTag("history_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Summary Card
                    item(key = "summary_header") {
                        HistorySummaryCard(summary = filteredSummary)
                    }

                    // Period & Platform Filter Row
                    item(key = "filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PeriodFilter.entries.forEach { period ->
                                    FilterChip(
                                        selected = filterState.periodFilter == period,
                                        onClick = { onSelectPeriod(period) },
                                        label = { Text(period.label) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("period_filter_${period.name.lowercase()}")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = filterState.selectedPlatform == null,
                                    onClick = { onSelectPlatform(null) },
                                    label = { Text("Semua Layanan") },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("history_filter_all")
                                )
                                OjolPlatform.entries.forEach { platform ->
                                    val isSelected = filterState.selectedPlatform == platform
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            onSelectPlatform(if (isSelected) null else platform)
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = platform.containerColor,
                                            selectedLabelColor = platform.contentColor
                                        ),
                                        label = { Text(platform.displayName) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("history_filter_${platform.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    if (filteredHistory.isEmpty()) {
                        item(key = "empty_state") {
                            EmptyHistoryState(
                                hasAnyRecords = earningsState.data.isNotEmpty(),
                                onNavigateToInput = onNavigateToInput,
                                onResetFilters = {
                                    onSelectPeriod(PeriodFilter.ALL)
                                    onSelectPlatform(null)
                                }
                            )
                        }
                    } else {
                        groupedByDay.forEach { (dayStart, records) ->
                            val dayNet = records.sumOf { it.netAmount }
                            item(key = "header_$dayStart") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatGroupDateHeader(dayStart),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatRupiah(dayNet),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            items(
                                items = records,
                                key = { it.id.ifEmpty { "${it.dateMillis}_${it.platform}_${it.amount}" } }
                            ) { record ->
                                EarningHistoryCard(
                                    record = record,
                                    onClick = { selectedRecordForSheet = record }
                                )
                            }
                        }
                    }

                    item(key = "bottom_spacer") {
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySummaryCard(summary: EarningsSummary) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Total Pendapatan Bersih",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatRupiah(summary.totalNet),
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "${summary.totalOrders} Order",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryStatChip("Kotor", formatRupiah(summary.totalGross), MaterialTheme.colorScheme.onSurface)
                SummaryStatChip("Bonus", formatRupiah(summary.totalBonus), MaterialTheme.colorScheme.primary)
                SummaryStatChip("Keluar", formatRupiah(summary.totalExpense), ExpenseAmber)
            }

            // Platform Breakdown Stacked Bar (when total > 0)
            val positivePlatforms = summary.platformTotals.filterValues { it > 0L }
            val positiveSum = positivePlatforms.values.sum()
            if (positiveSum > 0L) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                    ) {
                        OjolPlatform.entries.forEach { platform ->
                            val value = positivePlatforms[platform] ?: 0L
                            if (value > 0L) {
                                val weight = (value.toFloat() / positiveSum.toFloat()).coerceAtLeast(0.04f)
                                Box(
                                    modifier = Modifier
                                        .weight(weight)
                                        .height(8.dp)
                                        .background(platform.brandColor)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OjolPlatform.entries.forEach { platform ->
                            val valRupiah = summary.platformTotals[platform] ?: 0L
                            if (valRupiah != 0L) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(platform.brandColor)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "${platform.displayName}: ${formatRupiah(valRupiah)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
private fun SummaryStatChip(label: String, value: String, color: Color) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = color
        )
    }
}

@Composable
private fun EarningHistoryCard(
    record: EarningRecord,
    onClick: () -> Unit
) {
    val platform = record.platformEnum
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("earning_card_${record.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Platform Badge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(platform.containerColor)
            ) {
                Text(
                    text = platform.shortBadge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = platform.contentColor
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = platform.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${record.orderCount} order",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                val subDetails = buildList {
                    add("Kotor ${formatRupiah(record.amount)}")
                    if (record.bonusAmount > 0L) add("+Bonus ${formatRupiah(record.bonusAmount)}")
                    if (record.expenseAmount > 0L) add("-Keluar ${formatRupiah(record.expenseAmount)}")
                }.joinToString(" • ")

                Text(
                    text = subDetails,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (!record.note.isNullOrBlank()) {
                    Text(
                        text = record.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatRupiah(record.netAmount),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (record.netAmount < 0) ExpenseAmber else MaterialTheme.colorScheme.primary
                )
                val timeMillis = record.createdAt?.toDate()?.time ?: record.dateMillis
                Text(
                    text = formatTime(timeMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyHistoryState(
    hasAnyRecords: Boolean,
    onNavigateToInput: () -> Unit,
    onResetFilters: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_history_1796917130292),
                contentDescription = "Belum ada catatan pendapatan",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp))
            )

            Text(
                text = if (hasAnyRecords) {
                    "Tidak Ada Catatan yang Cocok"
                } else {
                    stringResource(R.string.empty_history_title)
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Text(
                text = if (hasAnyRecords) {
                    "Coba ubah filter layanan atau rentang tanggal untuk melihat catatan lainnya."
                } else {
                    stringResource(R.string.empty_history_desc)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Button(
                onClick = if (hasAnyRecords) onResetFilters else onNavigateToInput,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = if (hasAnyRecords) Icons.AutoMirrored.Rounded.ReceiptLong else Icons.Rounded.Add,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(if (hasAnyRecords) "Tampilkan Semua" else "Catat Pendapatan Sekarang")
            }
        }
    }
}

@Composable
private fun RecordDetailSheetContent(
    record: EarningRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val platform = record.platformEnum
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(platform.containerColor)
            ) {
                Text(
                    text = platform.shortBadge,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = platform.contentColor
                )
            }
            Column {
                Text(
                    text = platform.displayName,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = formatShortDate(record.dateMillis),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider()

        DetailLine("Pendapatan Kotor", formatRupiah(record.amount))
        DetailLine("Bonus / Tips", formatRupiah(record.bonusAmount))
        DetailLine("Bensin / Pengeluaran", "-${formatRupiah(record.expenseAmount)}")
        DetailLine("Jumlah Order", "${record.orderCount} order")
        if (!record.note.isNullOrBlank()) {
            DetailLine("Catatan", record.note)
        }

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pendapatan Bersih",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = formatRupiah(record.netAmount),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onDelete,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("sheet_delete_button")
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Hapus")
            }

            Button(
                onClick = onEdit,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("sheet_edit_button")
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Edit")
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End
        )
    }
}
