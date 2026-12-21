package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CategoryBreakdown
import com.example.data.model.DailyFlowPoint
import com.example.data.model.DateRangeFilter
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntry
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserPreferences
import com.example.data.repository.LedgerRepository
import com.example.util.BengaliFormat
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class HomeFilterState(
    val dateRange: DateRangeFilter = DateRangeFilter.MONTH,
    val selectedDateKey: String? = null,
    val searchQuery: String = "",
    val typeFilter: TransactionType? = null
)

data class ReportsUiState(
    val year: Int,
    val monthZeroBased: Int,
    val breakdownType: TransactionType = TransactionType.EXPENSE
)

data class LedgerSummary(
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val netBalance: Double = 0.0,
    val monthlyExpense: Double = 0.0,
    val monthlyIncome: Double = 0.0
)

class LedgerViewModel(
    private val userId: String,
    private val repository: LedgerRepository
) : ViewModel() {

    val transactionsState: StateFlow<UiState<List<LedgerEntry>>> =
        repository.observeTransactions(userId)
            .map<List<LedgerEntry>, UiState<List<LedgerEntry>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.message ?: "হিসাব লোড করা যায়নি।"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val preferencesState: StateFlow<UserPreferences> =
        repository.observePreferences(userId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UserPreferences(userId = userId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UserPreferences(userId = userId)
            )

    private val _filterState = MutableStateFlow(HomeFilterState())
    val filterState: StateFlow<HomeFilterState> = _filterState.asStateFlow()

    private val initialMonth = BengaliFormat.currentYearMonth()
    private val _reportsState = MutableStateFlow(
        ReportsUiState(year = initialMonth.first, monthZeroBased = initialMonth.second)
    )
    val reportsState: StateFlow<ReportsUiState> = _reportsState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val filteredTransactions: StateFlow<List<LedgerEntry>> = combine(
        transactionsState,
        _filterState
    ) { state, filter ->
        val entries = (state as? UiState.Success)?.data ?: return@combine emptyList()
        val todayKey = BengaliFormat.todayDateKey()
        val (curYear, curMonth) = BengaliFormat.currentYearMonth()
        val currentMonthKey = BengaliFormat.monthKey(curYear, curMonth)
        val query = filter.searchQuery.trim().lowercase()

        entries.filter { entry ->
            val dateMatches = if (filter.selectedDateKey != null) {
                entry.dateKey == filter.selectedDateKey
            } else {
                when (filter.dateRange) {
                    DateRangeFilter.TODAY -> entry.dateKey == todayKey
                    DateRangeFilter.WEEK -> BengaliFormat.isInLastDays(entry.dateEpochMillis, 7)
                    DateRangeFilter.MONTH -> entry.dateKey.startsWith(currentMonthKey)
                    DateRangeFilter.ALL -> true
                }
            }
            val typeMatches = filter.typeFilter == null || entry.parsedType == filter.typeFilter
            val searchMatches = query.isEmpty() ||
                entry.title.lowercase().contains(query) ||
                entry.parsedCategory.labelBn.lowercase().contains(query) ||
                entry.parsedPayment.labelBn.lowercase().contains(query) ||
                (entry.note?.lowercase()?.contains(query) == true)

            dateMatches && typeMatches && searchMatches
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val summaryState: StateFlow<LedgerSummary> = combine(
        transactionsState,
        filteredTransactions
    ) { allState, filtered ->
        val allEntries = (allState as? UiState.Success)?.data ?: emptyList()
        val (curYear, curMonth) = BengaliFormat.currentYearMonth()
        val currentMonthKey = BengaliFormat.monthKey(curYear, curMonth)

        val monthlyEntries = allEntries.filter { it.dateKey.startsWith(currentMonthKey) }
        val monthlyIncome = monthlyEntries
            .filter { it.parsedType == TransactionType.INCOME }
            .sumOf { it.amount }
        val monthlyExpense = monthlyEntries
            .filter { it.parsedType == TransactionType.EXPENSE }
            .sumOf { it.amount }

        val periodIncome = filtered
            .filter { it.parsedType == TransactionType.INCOME }
            .sumOf { it.amount }
        val periodExpense = filtered
            .filter { it.parsedType == TransactionType.EXPENSE }
            .sumOf { it.amount }

        LedgerSummary(
            totalIncome = periodIncome,
            totalExpense = periodExpense,
            netBalance = periodIncome - periodExpense,
            monthlyExpense = monthlyExpense,
            monthlyIncome = monthlyIncome
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LedgerSummary())

    fun setDateRange(filter: DateRangeFilter) {
        _filterState.value = _filterState.value.copy(
            dateRange = filter,
            selectedDateKey = null
        )
    }

    fun selectSpecificDate(dateKey: String?) {
        _filterState.value = _filterState.value.copy(selectedDateKey = dateKey)
    }

    fun setSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun setTypeFilter(type: TransactionType?) {
        _filterState.value = _filterState.value.copy(typeFilter = type)
    }

    fun shiftReportMonth(delta: Int) {
        val current = _reportsState.value
        val (newYear, newMonth) = BengaliFormat.shiftMonth(current.year, current.monthZeroBased, delta)
        _reportsState.value = current.copy(year = newYear, monthZeroBased = newMonth)
    }

    fun setReportBreakdownType(type: TransactionType) {
        _reportsState.value = _reportsState.value.copy(breakdownType = type)
    }

    fun computeCategoryBreakdown(
        entries: List<LedgerEntry>,
        monthKey: String,
        type: TransactionType
    ): List<CategoryBreakdown> {
        val scoped = entries.filter {
            it.dateKey.startsWith(monthKey) && it.parsedType == type
        }
        val total = scoped.sumOf { it.amount }
        if (total <= 0.0) return emptyList()
        return scoped.groupBy { it.parsedCategory }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amount }
                CategoryBreakdown(
                    category = cat,
                    totalAmount = sum,
                    percentage = ((sum / total) * 100.0).toFloat(),
                    count = list.size
                )
            }
            .sortedByDescending { it.totalAmount }
    }

    fun computeLast7DaysTrend(entries: List<LedgerEntry>): List<DailyFlowPoint> {
        val cal = Calendar.getInstance()
        val points = mutableListOf<DailyFlowPoint>()
        for (i in 6 downTo 0) {
            val dayCal = Calendar.getInstance().apply {
                timeInMillis = cal.timeInMillis
                add(Calendar.DAY_OF_YEAR, -i)
            }
            val key = BengaliFormat.toDateKey(dayCal.timeInMillis)
            val label = BengaliFormat.formatShortWeekday(dayCal.timeInMillis)
            val dayEntries = entries.filter { it.dateKey == key }
            points.add(
                DailyFlowPoint(
                    dateKey = key,
                    label = label,
                    income = dayEntries.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount },
                    expense = dayEntries.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
                )
            )
        }
        return points
    }

    fun saveTransaction(
        existingId: String?,
        title: String,
        amount: Double,
        type: TransactionType,
        category: LedgerCategory,
        paymentMethod: PaymentMethod,
        note: String?,
        dateEpochMillis: Long,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addTransaction(
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    paymentMethod = paymentMethod,
                    note = note,
                    dateEpochMillis = dateEpochMillis
                )
            } else {
                repository.updateTransaction(
                    transactionId = existingId,
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    paymentMethod = paymentMethod,
                    note = note,
                    dateEpochMillis = dateEpochMillis
                )
            }
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(
                    if (existingId.isNullOrBlank()) "নতুন হিসাব সংরক্ষিত হয়েছে।" else "হিসাব আপডেট হয়েছে।"
                )
                onComplete()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "সংরক্ষণ করা যায়নি। আবার চেষ্টা করুন।")
            }
        }
    }

    fun deleteTransaction(transactionId: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteTransaction(transactionId)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit("হিসাবটি মুছে ফেলা হয়েছে।")
                onComplete()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "মুছে ফেলা যায়নি।")
            }
        }
    }

    fun savePreferences(monthlyBudget: Double, useBengaliDigits: Boolean) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.savePreferences(monthlyBudget, useBengaliDigits)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit("সেটিংস সংরক্ষিত হয়েছে।")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "সেটিংস সংরক্ষণ করা যায়নি।")
            }
        }
    }

    fun buildShareSummaryText(
        entries: List<LedgerEntry>,
        year: Int,
        monthZeroBased: Int,
        useBengali: Boolean
    ): String {
        val monthKey = BengaliFormat.monthKey(year, monthZeroBased)
        val monthTitle = BengaliFormat.formatMonthYear(year, monthZeroBased, useBengali)
        val monthly = entries.filter { it.dateKey.startsWith(monthKey) }
        val income = monthly.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
        val expense = monthly.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
        val balance = income - expense
        val topCategories = computeCategoryBreakdown(entries, monthKey, TransactionType.EXPENSE)
            .take(4)
            .joinToString("\n") {
                "• ${it.category.labelBn}: ${BengaliFormat.formatTaka(it.totalAmount, useBengali)}"
            }
            .ifBlank { "• এখনো কোনো খরচ যুক্ত হয়নি" }

        return buildString {
            appendLine("হিসাব খাতা — $monthTitle")
            appendLine("━━━━━━━━━━━━━━")
            appendLine("মোট আয়: ${BengaliFormat.formatTaka(income, useBengali)}")
            appendLine("মোট খরচ: ${BengaliFormat.formatTaka(expense, useBengali)}")
            appendLine("নিট ব্যালেন্স: ${BengaliFormat.formatTaka(balance, useBengali)}")
            appendLine()
            appendLine("প্রধান খরচের খাত:")
            append(topCategories)
        }
    }
}
