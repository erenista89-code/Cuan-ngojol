package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.EarningsRepository
import com.example.data.model.EarningRecord
import com.example.data.model.OjolPlatform
import com.example.ui.util.startOfDayMillis
import com.example.ui.util.startOfMonthMillis
import com.example.ui.util.startOfWeekMillis
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PeriodFilter(val label: String) {
    ALL("Semua"),
    TODAY("Hari Ini"),
    WEEK("7 Hari"),
    MONTH("Bulan Ini")
}

data class EarningFormState(
    val editingId: String? = null,
    val selectedPlatform: OjolPlatform = OjolPlatform.GOJEK,
    val amountInput: String = "",
    val bonusInput: String = "",
    val expenseInput: String = "",
    val orderCount: Int = 1,
    val selectedDateMillis: Long = System.currentTimeMillis(),
    val noteInput: String = "",
    val isSubmitting: Boolean = false,
    val formError: String? = null,
    val snackbarMessage: String? = null
) {
    val parsedAmount: Long get() = amountInput.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val parsedBonus: Long get() = bonusInput.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val parsedExpense: Long get() = expenseInput.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val estimatedNet: Long get() = (parsedAmount + parsedBonus) - parsedExpense
}

data class EarningsSummary(
    val totalNet: Long = 0L,
    val totalGross: Long = 0L,
    val totalBonus: Long = 0L,
    val totalExpense: Long = 0L,
    val totalOrders: Long = 0L,
    val platformTotals: Map<OjolPlatform, Long> = emptyMap()
)

data class HistoryFilterState(
    val selectedPlatform: OjolPlatform? = null,
    val periodFilter: PeriodFilter = PeriodFilter.ALL
)

class EarningsViewModel(
    private val repository: EarningsRepository,
    private val currentUserId: String
) : ViewModel() {

    val earningsState: StateFlow<UiState<List<EarningRecord>>> = repository.observeEarnings(currentUserId)
        .map<List<EarningRecord>, UiState<List<EarningRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing earnings", rootError)
            emit(UiState.Error(rootError.message ?: "Gagal memuat riwayat pendapatan."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _formState = MutableStateFlow(EarningFormState())
    val formState: StateFlow<EarningFormState> = _formState.asStateFlow()

    private val _filterState = MutableStateFlow(HistoryFilterState())
    val filterState: StateFlow<HistoryFilterState> = _filterState.asStateFlow()

    val todaySummary: StateFlow<EarningsSummary> = earningsState
        .map { state ->
            val items = (state as? UiState.Success)?.data.orEmpty()
            val todayStart = startOfDayMillis()
            val todayEnd = todayStart + 86_400_000L
            computeSummary(items.filter { it.dateMillis in todayStart until todayEnd })
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = EarningsSummary()
        )

    val filteredHistory: StateFlow<List<EarningRecord>> = combine(
        earningsState,
        _filterState
    ) { state, filter ->
        val items = (state as? UiState.Success)?.data.orEmpty()
        val now = System.currentTimeMillis()
        val minMillis = when (filter.periodFilter) {
            PeriodFilter.ALL -> 0L
            PeriodFilter.TODAY -> startOfDayMillis(now)
            PeriodFilter.WEEK -> startOfWeekMillis(now)
            PeriodFilter.MONTH -> startOfMonthMillis(now)
        }
        items.filter { record ->
            val matchesPlatform = filter.selectedPlatform == null || record.platformEnum == filter.selectedPlatform
            val matchesPeriod = record.dateMillis >= minMillis
            matchesPlatform && matchesPeriod
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val filteredSummary: StateFlow<EarningsSummary> = filteredHistory
        .map { computeSummary(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = EarningsSummary()
        )

    fun selectPlatform(platform: OjolPlatform) {
        _formState.update { it.copy(selectedPlatform = platform, formError = null) }
    }

    fun updateAmountInput(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(9)
        _formState.update { it.copy(amountInput = digits, formError = null) }
    }

    fun addQuickAmount(delta: Long) {
        _formState.update { current ->
            val updated = (current.parsedAmount + delta).coerceAtMost(50_000_000L)
            current.copy(amountInput = updated.toString(), formError = null)
        }
    }

    fun updateBonusInput(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(8)
        _formState.update { it.copy(bonusInput = digits, formError = null) }
    }

    fun updateExpenseInput(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(8)
        _formState.update { it.copy(expenseInput = digits, formError = null) }
    }

    fun incrementOrderCount() {
        _formState.update { it.copy(orderCount = (it.orderCount + 1).coerceAtMost(200), formError = null) }
    }

    fun decrementOrderCount() {
        _formState.update { it.copy(orderCount = (it.orderCount - 1).coerceAtLeast(1), formError = null) }
    }

    fun updateDateMillis(millis: Long) {
        _formState.update { it.copy(selectedDateMillis = millis, formError = null) }
    }

    fun updateNoteInput(text: String) {
        _formState.update { it.copy(noteInput = text.take(200), formError = null) }
    }

    fun startEditing(record: EarningRecord) {
        _formState.value = EarningFormState(
            editingId = record.id,
            selectedPlatform = record.platformEnum,
            amountInput = record.amount.toString(),
            bonusInput = if (record.bonusAmount > 0L) record.bonusAmount.toString() else "",
            expenseInput = if (record.expenseAmount > 0L) record.expenseAmount.toString() else "",
            orderCount = record.orderCount.toInt().coerceIn(1, 200),
            selectedDateMillis = record.dateMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
            noteInput = record.note.orEmpty()
        )
    }

    fun cancelEditing() {
        _formState.update {
            EarningFormState(selectedPlatform = it.selectedPlatform)
        }
    }

    fun clearSnackbar() {
        _formState.update { it.copy(snackbarMessage = null) }
    }

    fun setFilterPlatform(platform: OjolPlatform?) {
        _filterState.update { it.copy(selectedPlatform = platform) }
    }

    fun setPeriodFilter(period: PeriodFilter) {
        _filterState.update { it.copy(periodFilter = period) }
    }

    fun submitForm(onSaved: () -> Unit = {}) {
        val form = _formState.value
        val amount = form.parsedAmount
        val bonus = form.parsedBonus
        val expense = form.parsedExpense
        val orders = form.orderCount.toLong()

        when {
            amount <= 0L -> {
                _formState.update { it.copy(formError = "Masukkan nominal pendapatan kotor (> Rp 0).") }
                return
            }
            amount > 50_000_000L -> {
                _formState.update { it.copy(formError = "Nominal pendapatan maksimal Rp 50.000.000.") }
                return
            }
            bonus > 20_000_000L -> {
                _formState.update { it.copy(formError = "Bonus maksimal Rp 20.000.000.") }
                return
            }
            expense > 20_000_000L -> {
                _formState.update { it.copy(formError = "Pengeluaran maksimal Rp 20.000.000.") }
                return
            }
            form.noteInput.trim().length > 200 -> {
                _formState.update { it.copy(formError = "Catatan maksimal 200 karakter.") }
                return
            }
        }

        viewModelScope.launch {
            _formState.update { it.copy(isSubmitting = true, formError = null) }
            val editingId = form.editingId
            val result = if (editingId == null) {
                repository.addEarning(
                    platform = form.selectedPlatform,
                    amount = amount,
                    bonusAmount = bonus,
                    expenseAmount = expense,
                    orderCount = orders,
                    dateMillis = form.selectedDateMillis,
                    note = form.noteInput
                )
            } else {
                repository.updateEarning(
                    earningId = editingId,
                    platform = form.selectedPlatform,
                    amount = amount,
                    bonusAmount = bonus,
                    expenseAmount = expense,
                    orderCount = orders,
                    dateMillis = form.selectedDateMillis,
                    note = form.noteInput
                )
            }

            result.fold(
                onSuccess = {
                    val msg = if (editingId == null) {
                        "Pendapatan ${form.selectedPlatform.displayName} berhasil dicatat!"
                    } else {
                        "Catatan ${form.selectedPlatform.displayName} diperbarui!"
                    }
                    _formState.value = EarningFormState(
                        selectedPlatform = form.selectedPlatform,
                        snackbarMessage = msg
                    )
                    onSaved()
                },
                onFailure = { error ->
                    _formState.update {
                        it.copy(
                            isSubmitting = false,
                            formError = error.localizedMessage ?: "Gagal menyimpan catatan."
                        )
                    }
                }
            )
        }
    }

    fun deleteRecord(record: EarningRecord) {
        viewModelScope.launch {
            val result = repository.deleteEarning(record.id)
            result.fold(
                onSuccess = {
                    _formState.update {
                        it.copy(snackbarMessage = "Catatan ${record.platformEnum.displayName} dihapus.")
                    }
                },
                onFailure = { error ->
                    _formState.update {
                        it.copy(snackbarMessage = error.localizedMessage ?: "Gagal menghapus catatan.")
                    }
                }
            )
        }
    }

    private fun computeSummary(records: List<EarningRecord>): EarningsSummary {
        var net = 0L
        var gross = 0L
        var bonus = 0L
        var expense = 0L
        var orders = 0L
        val byPlatform = mutableMapOf<OjolPlatform, Long>()
        for (item in records) {
            net += item.netAmount
            gross += item.amount
            bonus += item.bonusAmount
            expense += item.expenseAmount
            orders += item.orderCount
            val p = item.platformEnum
            byPlatform[p] = (byPlatform[p] ?: 0L) + item.netAmount
        }
        return EarningsSummary(
            totalNet = net,
            totalGross = gross,
            totalBonus = bonus,
            totalExpense = expense,
            totalOrders = orders,
            platformTotals = byPlatform
        )
    }

    private companion object {
        const val TAG = "EarningsVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
