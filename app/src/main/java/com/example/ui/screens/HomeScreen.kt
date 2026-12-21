package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.DateRangeFilter
import com.example.data.model.LedgerEntry
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserPreferences
import com.example.ui.components.BalanceHeroCard
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LedgerTheme
import com.example.ui.viewmodel.HomeFilterState
import com.example.ui.viewmodel.LedgerSummary
import com.example.util.BengaliFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    transactionsState: UiState<List<LedgerEntry>>,
    filteredEntries: List<LedgerEntry>,
    summary: LedgerSummary,
    preferences: UserPreferences,
    filterState: HomeFilterState,
    userName: String?,
    onDateRangeSelected: (DateRangeFilter) -> Unit,
    onSpecificDateSelected: (String?) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onTypeFilterChanged: (TransactionType?) -> Unit,
    onEntryClick: (LedgerEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val useBn = preferences.useBengaliDigits
    var showSearch by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val groupedByDay = remember(filteredEntries) {
        filteredEntries.groupBy { it.dateKey }
            .toSortedMap(compareByDescending { it })
    }

    val periodLabel = if (filterState.selectedDateKey != null) {
        BengaliFormat.formatShortDayMonth(filterState.selectedDateKey, useBn)
    } else {
        when (filterState.dateRange) {
            DateRangeFilter.TODAY -> "আজকের"
            DateRangeFilter.WEEK -> "গত ৭ দিনের"
            DateRangeFilter.MONTH -> "চলতি মাসের"
            DateRangeFilter.ALL -> "সর্বমোট"
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (!userName.isNullOrBlank()) "স্বাগতম, ${userName.substringBefore(' ')}" else "হিসাব খাতা",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = BengaliFormat.formatRelativeDayHeader(BengaliFormat.todayDateKey(), useBn),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) onSearchQueryChanged("")
                        },
                        modifier = Modifier.testTag("search_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "অনুসন্ধান",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.testTag("filter_date_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "নির্দিষ্ট তারিখ নির্বাচন করুন",
                            tint = if (filterState.selectedDateKey != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            }
                        )
                    }
                }
            }
        }

        // Animated Search Bar
        item {
            AnimatedVisibility(visible = showSearch || filterState.searchQuery.isNotEmpty()) {
                OutlinedTextField(
                    value = filterState.searchQuery,
                    onValueChange = onSearchQueryChanged,
                    placeholder = { Text("বিবরণ, বিভাগ বা মাধ্যমে খুঁজুন...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (filterState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "অনুসন্ধান মুছুন"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input")
                )
            }
        }

        // Hero Balance Card
        item {
            BalanceHeroCard(
                periodLabel = periodLabel,
                netBalance = summary.netBalance,
                totalIncome = summary.totalIncome,
                totalExpense = summary.totalExpense,
                monthlyExpense = summary.monthlyExpense,
                monthlyBudget = preferences.monthlyBudget,
                useBengaliDigits = useBn
            )
        }

        // Date Range Filter Chips + Type Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DateRangeFilter.entries.forEach { range ->
                    val selected = filterState.selectedDateKey == null && filterState.dateRange == range
                    FilterChip(
                        selected = selected,
                        onClick = { onDateRangeSelected(range) },
                        label = { Text(range.labelBn) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("range_chip_${range.name.lowercase()}")
                    )
                }

                if (filterState.selectedDateKey != null) {
                    FilterChip(
                        selected = true,
                        onClick = { onSpecificDateSelected(null) },
                        label = {
                            Text(BengaliFormat.formatShortDayMonth(filterState.selectedDateKey, useBn))
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "তারিখ ফিল্টার সরান",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                FilterChip(
                    selected = filterState.typeFilter == TransactionType.EXPENSE,
                    onClick = {
                        onTypeFilterChanged(
                            if (filterState.typeFilter == TransactionType.EXPENSE) null else TransactionType.EXPENSE
                        )
                    },
                    label = { Text("শুধু খরচ") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LedgerTheme.colors.expenseContainer,
                        selectedLabelColor = LedgerTheme.colors.expense
                    )
                )

                FilterChip(
                    selected = filterState.typeFilter == TransactionType.INCOME,
                    onClick = {
                        onTypeFilterChanged(
                            if (filterState.typeFilter == TransactionType.INCOME) null else TransactionType.INCOME
                        )
                    },
                    label = { Text("শুধু আয়") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LedgerTheme.colors.incomeContainer,
                        selectedLabelColor = LedgerTheme.colors.income
                    )
                )
            }
        }

        // State content
        when (transactionsState) {
            is UiState.Loading -> {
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
            }

            is UiState.Error -> {
                item {
                    Surface(
                        color = LedgerTheme.colors.expenseContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "তথ্য লোড করতে সমস্যা হয়েছে: ${transactionsState.message}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LedgerTheme.colors.expense,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            is UiState.Success -> {
                if (groupedByDay.isEmpty()) {
                    item {
                        EmptyLedgerState(
                            title = "কোনো হিসাব পাওয়া যায়নি",
                            subtitle = if (filterState.searchQuery.isNotBlank() || filterState.typeFilter != null) {
                                "ফিল্টার পরিবর্তন করে আবার দেখুন অথবা নিচের বাটন থেকে নতুন হিসাব যোগ করুন।"
                            } else {
                                "নিচের ‘নতুন হিসাব’ বাটনে ট্যাপ করে আপনার প্রথম আয় বা খরচ লিখে রাখুন।"
                            }
                        )
                    }
                } else {
                    groupedByDay.forEach { (dateKey, dayEntries) ->
                        val dayIncome = dayEntries
                            .filter { it.parsedType == TransactionType.INCOME }
                            .sumOf { it.amount }
                        val dayExpense = dayEntries
                            .filter { it.parsedType == TransactionType.EXPENSE }
                            .sumOf { it.amount }
                        val dayNet = dayIncome - dayExpense

                        item(key = "header_$dateKey") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = BengaliFormat.formatRelativeDayHeader(dateKey, useBn),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = BengaliFormat.formatTaka(
                                        amount = dayNet,
                                        useBengali = useBn,
                                        includeSign = true,
                                        isExpense = dayNet < 0
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (dayNet >= 0) LedgerTheme.colors.income else LedgerTheme.colors.expense,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        items(items = dayEntries, key = { it.id }) { entry ->
                            TransactionRowCard(
                                entry = entry,
                                useBengaliDigits = useBn,
                                onClick = { onEntryClick(entry) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onSpecificDateSelected(BengaliFormat.toDateKey(millis + 12 * 3600_000L))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("দেখুন")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onSpecificDateSelected(null)
                        showDatePicker = false
                    }
                ) {
                    Text("সব দিন")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
