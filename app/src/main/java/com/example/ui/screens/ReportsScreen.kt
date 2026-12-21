package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CategoryBreakdown
import com.example.data.model.DailyFlowPoint
import com.example.data.model.LedgerEntry
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserPreferences
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.WeeklyIncomeExpenseBarChart
import com.example.ui.theme.LedgerTheme
import com.example.ui.viewmodel.ReportsUiState
import com.example.util.BengaliFormat
import com.example.util.LedgerExporter
import kotlinx.coroutines.launch

@Composable
fun ReportsScreen(
    transactionsState: UiState<List<LedgerEntry>>,
    reportsState: ReportsUiState,
    preferences: UserPreferences,
    computeBreakdown: (List<LedgerEntry>, String, TransactionType) -> List<CategoryBreakdown>,
    computeTrend: (List<LedgerEntry>) -> List<DailyFlowPoint>,
    onShiftMonth: (Int) -> Unit,
    onBreakdownTypeChanged: (TransactionType) -> Unit,
    onExportMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExporting by remember { mutableStateOf(false) }

    val useBn = preferences.useBengaliDigits
    val semantic = LedgerTheme.colors
    val monthKey = BengaliFormat.monthKey(reportsState.year, reportsState.monthZeroBased)
    val monthLabel = BengaliFormat.formatMonthYear(reportsState.year, reportsState.monthZeroBased, useBn)
    val allEntries = (transactionsState as? UiState.Success)?.data ?: emptyList()

    val monthlyEntries = remember(allEntries, monthKey) {
        allEntries.filter { it.dateKey.startsWith(monthKey) }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                val res = LedgerExporter.writePdfToUri(
                    context = context,
                    uri = uri,
                    title = "হিসাব খাতা — মাসিক রিপোর্ট",
                    periodLabel = monthLabel,
                    entries = monthlyEntries,
                    useBengaliDigits = useBn
                )
                isExporting = false
                res.onSuccess { onExportMessage("PDF রিপোর্ট সংরক্ষিত হয়েছে।") }
                    .onFailure { err -> onExportMessage(err.localizedMessage ?: "PDF তৈরি করা যায়নি।") }
            }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                val res = LedgerExporter.writeCsvToUri(
                    context = context,
                    uri = uri,
                    entries = monthlyEntries,
                    useBengaliDigits = useBn
                )
                isExporting = false
                res.onSuccess { onExportMessage("CSV ফাইল সংরক্ষিত হয়েছে।") }
                    .onFailure { err -> onExportMessage(err.localizedMessage ?: "CSV তৈরি করা যায়নি।") }
            }
        }
    }
    val monthlyIncome = remember(monthlyEntries) {
        monthlyEntries.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
    }
    val monthlyExpense = remember(monthlyEntries) {
        monthlyEntries.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
    }
    val netSavings = monthlyIncome - monthlyExpense
    val savingsRate = if (monthlyIncome > 0.0) {
        ((netSavings / monthlyIncome) * 100.0).toInt().coerceIn(-999, 100)
    } else 0

    val breakdown = remember(allEntries, monthKey, reportsState.breakdownType) {
        computeBreakdown(allEntries, monthKey, reportsState.breakdownType)
    }
    val breakdownTotal = if (reportsState.breakdownType == TransactionType.EXPENSE) {
        monthlyExpense
    } else {
        monthlyIncome
    }
    val trendPoints = remember(allEntries) { computeTrend(allEntries) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "মাসিক রিপোর্ট",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Month selector bar
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onShiftMonth(-1) },
                        modifier = Modifier.testTag("report_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "আগের মাস"
                        )
                    }
                    Text(
                        text = BengaliFormat.formatMonthYear(
                            reportsState.year,
                            reportsState.monthZeroBased,
                            useBn
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { onShiftMonth(1) },
                        modifier = Modifier.testTag("report_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "পরের মাস"
                        )
                    }
                }
            }
        }

        // Download current month PDF / CSV row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val safeKey = monthKey.replace("-", "_")
                        pdfLauncher.launch("hisab_khata_$safeKey.pdf")
                    },
                    enabled = !isExporting && transactionsState is UiState.Success,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("report_download_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = "PDF ডাউনলোড",
                        tint = semantic.expense,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PDF ডাউনলোড", maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        val safeKey = monthKey.replace("-", "_")
                        csvLauncher.launch("hisab_khata_$safeKey.csv")
                    },
                    enabled = !isExporting && transactionsState is UiState.Success,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("report_download_csv_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = "CSV ডাউনলোড",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CSV ডাউনলোড", maxLines = 1)
                }
            }
        }

        // Summary metric cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "মোট আয়",
                    value = BengaliFormat.formatTaka(monthlyIncome, useBn),
                    valueColor = semantic.income,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "মোট খরচ",
                    value = BengaliFormat.formatTaka(monthlyExpense, useBn),
                    valueColor = semantic.expense,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "সঞ্চয় হার",
                    value = BengaliFormat.formatPercent(savingsRate, useBn),
                    valueColor = if (savingsRate >= 0) MaterialTheme.colorScheme.primary else semantic.expense,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (transactionsState is UiState.Loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            // Breakdown Card with Donut Chart
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "বিভাগভিত্তিক বিশ্লেষণ",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(4.dp)) {
                                TransactionType.entries.forEach { option ->
                                    val selected = reportsState.breakdownType == option
                                    val activeBg = if (option == TransactionType.EXPENSE) {
                                        semantic.expense
                                    } else {
                                        semantic.income
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(9.dp))
                                            .clickable { onBreakdownTypeChanged(option) }
                                            .testTag("report_type_${option.name.lowercase()}"),
                                        color = if (selected) activeBg else Color.Transparent,
                                        shape = RoundedCornerShape(9.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = option.labelBn,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (breakdown.isEmpty()) {
                            EmptyLedgerState(
                                title = "এই মাসে কোনো ${reportsState.breakdownType.labelBn} নেই",
                                subtitle = "অন্য মাস নির্বাচন করুন অথবা নতুন হিসাব যুক্ত করুন।"
                            )
                        } else {
                            CategoryDonutChart(
                                items = breakdown,
                                totalAmount = breakdownTotal,
                                centerLabel = "মোট ${reportsState.breakdownType.labelBn}",
                                useBengaliDigits = useBn
                            )
                        }
                    }
                }
            }

            // Ranked Category List
            if (breakdown.isNotEmpty()) {
                items(items = breakdown, key = { it.category.name }) { item ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(item.category.accentColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.category.icon,
                                        contentDescription = item.category.labelBn,
                                        tint = item.category.accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.category.labelBn,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${BengaliFormat.localizeDigits(item.count.toString(), useBn)}টি হিসাব • ${BengaliFormat.formatPercent(item.percentage.toInt(), useBn)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = BengaliFormat.formatTaka(item.totalAmount, useBn),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = item.category.accentColor
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((item.percentage / 100f).coerceIn(0.03f, 1f))
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(item.category.accentColor)
                                )
                            }
                        }
                    }
                }
            }

            // Last 7 days income vs expense chart
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "গত ৭ দিনের আয়-ব্যয়",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        WeeklyIncomeExpenseBarChart(points = trendPoints)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LedgerTheme.colors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = valueColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
