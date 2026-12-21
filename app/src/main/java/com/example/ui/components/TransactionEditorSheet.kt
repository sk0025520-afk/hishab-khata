package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntry
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionType
import com.example.ui.theme.LedgerTheme
import com.example.util.BengaliFormat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorSheet(
    editingEntry: LedgerEntry?,
    isSaving: Boolean,
    useBengaliDigits: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        title: String,
        amount: Double,
        type: TransactionType,
        category: LedgerCategory,
        paymentMethod: PaymentMethod,
        note: String?,
        dateEpochMillis: Long
    ) -> Unit,
    onDelete: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LedgerTheme.colors

    var type by remember(editingEntry) {
        mutableStateOf(editingEntry?.parsedType ?: TransactionType.EXPENSE)
    }
    var amountText by remember(editingEntry) {
        mutableStateOf(
            if (editingEntry != null) {
                if (editingEntry.amount % 1.0 == 0.0) {
                    editingEntry.amount.toLong().toString()
                } else {
                    editingEntry.amount.toString()
                }
            } else ""
        )
    }
    var titleText by remember(editingEntry) {
        mutableStateOf(editingEntry?.title ?: "")
    }
    var category by remember(editingEntry) {
        mutableStateOf(
            editingEntry?.parsedCategory
                ?: if (type == TransactionType.EXPENSE) LedgerCategory.FOOD else LedgerCategory.SALARY
        )
    }
    var paymentMethod by remember(editingEntry) {
        mutableStateOf(editingEntry?.parsedPayment ?: PaymentMethod.CASH)
    }
    var noteText by remember(editingEntry) {
        mutableStateOf(editingEntry?.note ?: "")
    }
    var dateMillis by remember(editingEntry) {
        mutableLongStateOf(editingEntry?.dateEpochMillis?.takeIf { it > 0L } ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val availableCategories = remember(type) { LedgerCategory.forType(type) }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingEntry == null) "নতুন হিসাব যোগ করুন" else "হিসাব সম্পাদনা",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (editingEntry != null) {
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        enabled = !isSaving,
                        colors = ButtonDefaults.textButtonColors(contentColor = semantic.expense),
                        modifier = Modifier.testTag("delete_entry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "মুছে ফেলুন",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("মুছুন")
                    }
                }
            }

            // Segmented Expense / Income Toggle
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    TransactionType.entries.forEach { option ->
                        val selected = type == option
                        val activeBg = if (option == TransactionType.EXPENSE) {
                            semantic.expense
                        } else {
                            semantic.income
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    type = option
                                    if (category.type != option) {
                                        category = LedgerCategory.forType(option).first()
                                    }
                                }
                                .testTag("type_toggle_${option.name.lowercase()}"),
                            color = if (selected) activeBg else Color.Transparent,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = option.labelBn,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Amount input
            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    amountText = BengaliFormat.normalizeAmountInput(raw)
                    validationError = null
                },
                label = { Text("টাকার পরিমাণ *") },
                prefix = {
                    Text(
                        text = "৳ ",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (type == TransactionType.EXPENSE) semantic.expense else semantic.income,
                        fontWeight = FontWeight.Bold
                    )
                },
                textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = validationError != null,
                supportingText = validationError?.let { msg -> { Text(msg) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("amount_input"),
                shape = RoundedCornerShape(14.dp)
            )

            // Quick amount add chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(100, 500, 1000, 5000).forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            val current = amountText.toDoubleOrNull() ?: 0.0
                            val next = current + preset
                            amountText = if (next % 1.0 == 0.0) next.toLong().toString() else next.toString()
                            validationError = null
                        },
                        label = {
                            Text(
                                text = "+ ৳${BengaliFormat.localizeDigits(preset.toString(), useBengaliDigits)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    )
                }
            }

            // Title input
            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it.take(80) },
                label = { Text("বিবরণ (যেমন: সকালের বাজার)") },
                placeholder = { Text(category.labelBn) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("title_input"),
                shape = RoundedCornerShape(14.dp)
            )

            // Category selector
            Text(
                text = "বিভাগ নির্বাচন করুন",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                availableCategories.forEach { cat ->
                    val selected = category == cat
                    FilterChip(
                        selected = selected,
                        onClick = { category = cat },
                        leadingIcon = {
                            Icon(
                                imageVector = cat.icon,
                                contentDescription = null,
                                tint = if (selected) Color.White else cat.accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = { Text(cat.labelBn) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cat.accentColor,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (selected) cat.accentColor else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("category_chip_${cat.name.lowercase()}")
                    )
                }
            }

            // Payment method selector
            Text(
                text = "পেমেন্ট মাধ্যম",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentMethod.entries.forEach { method ->
                    val selected = paymentMethod == method
                    FilterChip(
                        selected = selected,
                        onClick = { paymentMethod = method },
                        leadingIcon = {
                            Icon(
                                imageVector = method.icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(method.labelBn) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            // Date selector button
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("date_picker_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarToday,
                    contentDescription = "তারিখ পরিবর্তন করুন",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "তারিখ: ${BengaliFormat.formatDateLabel(BengaliFormat.toDateKey(dateMillis), useBengaliDigits)}",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            // Optional note
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it.take(200) },
                label = { Text("নোট (ঐচ্ছিক)") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_input"),
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Save button
            Button(
                onClick = {
                    val parsed = amountText.toDoubleOrNull()
                    if (parsed == null || parsed <= 0.0) {
                        validationError = "অনুগ্রহ করে ০ এর বেশি সঠিক পরিমাণ লিখুন।"
                        return@Button
                    }
                    if (parsed > 1_000_000_000.0) {
                        validationError = "পরিমাণ সীমার বাইরে।"
                        return@Button
                    }
                    onSave(
                        editingEntry?.id,
                        titleText.trim().ifBlank { category.labelBn },
                        parsed,
                        type,
                        category,
                        paymentMethod,
                        noteText.trim().ifBlank { null },
                        dateMillis
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (type == TransactionType.EXPENSE) semantic.expense else semantic.income,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_entry_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Text(
                        text = if (editingEntry == null) "হিসাব সংরক্ষণ করুন" else "পরিবর্তন সংরক্ষণ করুন",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selected ->
                            dateMillis = BengaliFormat.startOfDayMillis(selected) + 12 * 3600_000L
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("নির্বাচন করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("বাতিল")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeleteConfirm && editingEntry != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("হিসাবটি মুছে ফেলবেন?") },
            text = {
                Text("‘${editingEntry.title.ifBlank { editingEntry.parsedCategory.labelBn }}’ (${BengaliFormat.formatTaka(editingEntry.amount, useBengaliDigits)}) স্থায়ীভাবে মুছে ফেলা হবে।")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(editingEntry.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.expense)
                ) {
                    Text("মুছে ফেলুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("বাতিল")
                }
            }
        )
    }
}
