package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.LedgerEntry
import com.example.data.model.UserPreferences
import com.example.ui.theme.LedgerTheme
import com.example.util.BengaliFormat
import com.example.util.LedgerExporter
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    displayName: String?,
    email: String?,
    preferences: UserPreferences,
    allEntries: List<LedgerEntry>,
    isSaving: Boolean,
    shareTextProvider: () -> String,
    onSavePreferences: (monthlyBudget: Double, useBengaliDigits: Boolean) -> Unit,
    onExportMessage: (String) -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LedgerTheme.colors
    var budgetText by remember(preferences.monthlyBudget) {
        mutableStateOf(
            if (preferences.monthlyBudget > 0.0) preferences.monthlyBudget.toLong().toString() else ""
        )
    }
    var useBengaliDigits by remember(preferences.useBengaliDigits) {
        mutableStateOf(preferences.useBengaliDigits)
    }
    var exportCurrentMonthOnly by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val (curYear, curMonth) = remember { BengaliFormat.currentYearMonth() }
    val curMonthKey = remember(curYear, curMonth) { BengaliFormat.monthKey(curYear, curMonth) }
    val scopedEntries = remember(allEntries, exportCurrentMonthOnly, curMonthKey) {
        if (exportCurrentMonthOnly) allEntries.filter { it.dateKey.startsWith(curMonthKey) } else allEntries
    }
    val periodLabel = if (exportCurrentMonthOnly) {
        BengaliFormat.formatMonthYear(curYear, curMonth, useBengaliDigits)
    } else {
        "সকল হিসাবের সারসংক্ষেপ"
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
                    title = "হিসাব খাতা — রিপোর্ট",
                    periodLabel = periodLabel,
                    entries = scopedEntries,
                    useBengaliDigits = useBengaliDigits
                )
                isExporting = false
                res.onSuccess { onExportMessage("PDF ফাইল সফলভাবে সংরক্ষিত হয়েছে।") }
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
                    entries = scopedEntries,
                    useBengaliDigits = useBengaliDigits
                )
                isExporting = false
                res.onSuccess { onExportMessage("CSV ফাইল সফলভাবে সংরক্ষিত হয়েছে।") }
                    .onFailure { err -> onExportMessage(err.localizedMessage ?: "CSV তৈরি করা যায়নি।") }
            }
        }
    }

    LaunchedEffect(preferences.useBengaliDigits) {
        useBengaliDigits = preferences.useBengaliDigits
    }

    val initial = (displayName?.firstOrNull() ?: email?.firstOrNull() ?: 'হ').uppercaseChar().toString()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "সেটিংস ও বাজেট",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // User Profile Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName?.takeIf { it.isNotBlank() } ?: "হিসাব খাতা ব্যবহারকারী",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!email.isNullOrBlank()) {
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = "ক্লাউডে সংযুক্ত",
                                tint = semantic.income,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "ক্লাউড সিঙ্ক চালু আছে",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.income
                            )
                        }
                    }
                }
            }
        }

        // Monthly Budget Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(semantic.warningContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = "মাসিক বাজেট",
                                tint = semantic.warning,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "মাসিক খরচের বাজেট",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "০ দিলে বাজেট বার বন্ধ থাকবে",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = BengaliFormat.normalizeAmountInput(it) },
                        label = { Text("মাসিক বাজেট (৳)") },
                        prefix = { Text("৳ ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("budget_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = "বাংলা সংখ্যা",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "বাংলা সংখ্যা ব্যবহার করুন",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (useBengaliDigits) "উদাহরণ: ৳ ১২,৫০০" else "উদাহরণ: ৳ 12,500",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = useBengaliDigits,
                            onCheckedChange = { checked ->
                                useBengaliDigits = checked
                                val currentBudget = budgetText.toDoubleOrNull() ?: preferences.monthlyBudget
                                onSavePreferences(currentBudget, checked)
                            },
                            modifier = Modifier.testTag("bengali_digits_switch")
                        )
                    }

                    Button(
                        onClick = {
                            val parsed = budgetText.toDoubleOrNull() ?: 0.0
                            onSavePreferences(parsed, useBengaliDigits)
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_budget_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text("বাজেট সংরক্ষণ করুন")
                        }
                    }
                }
            }
        }

        // Download / Export PDF & CSV card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "হিসাব ডাউনলোড",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "হিসাব ডাউনলোড (PDF / CSV)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "ফোনে ফাইল হিসেবে সংরক্ষণ করুন",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = exportCurrentMonthOnly,
                            onClick = { exportCurrentMonthOnly = true },
                            label = { Text("চলতি মাস") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("export_scope_month")
                        )
                        FilterChip(
                            selected = !exportCurrentMonthOnly,
                            onClick = { exportCurrentMonthOnly = false },
                            label = { Text("সব হিসাব") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("export_scope_all")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val suffix = if (exportCurrentMonthOnly) curMonthKey.replace("-", "_") else "all"
                                pdfLauncher.launch("hisab_khata_$suffix.pdf")
                            },
                            enabled = !isExporting,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.expense,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_download_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = "PDF ডাউনলোড",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PDF")
                        }

                        Button(
                            onClick = {
                                val suffix = if (exportCurrentMonthOnly) curMonthKey.replace("-", "_") else "all"
                                csvLauncher.launch("hisab_khata_$suffix.csv")
                            },
                            enabled = !isExporting,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_download_csv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = "CSV ডাউনলোড",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CSV / Excel")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val shareText = shareTextProvider()
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "মাসিক হিসাব খাতা রিপোর্ট")
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "রিপোর্ট শেয়ার করুন"))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("share_report_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "শেয়ার করুন",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("এই মাসের হিসাব শেয়ার করুন")
                    }
                }
            }
        }

        // Sign Out button
        item {
            OutlinedButton(
                onClick = { showSignOutDialog = true },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, semantic.expense.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.expense),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = "সাইন আউট",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("সাইন আউট করুন")
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("সাইন আউট করবেন?") },
            text = { Text("আপনার সব হিসাব ক্লাউডে নিরাপদে সংরক্ষিত আছে। পুনরায় লগইন করলে সব তথ্য আবার দেখতে পাবেন।") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOutClick()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.expense)
                ) {
                    Text("সাইন আউট")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("বাতিল")
                }
            }
        )
    }
}
