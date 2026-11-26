package com.example.manajerku.ui.screens.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.manajerku.data.model.CategoryItem
import com.example.manajerku.data.model.FinancePeriod
import com.example.manajerku.data.model.FinanceSummary
import com.example.manajerku.data.model.TransactionItem
import com.example.manajerku.data.model.TransactionType
import com.example.manajerku.data.repository.FinanceRepository
import com.example.manajerku.utils.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

enum class FinanceTab(val title: String) {
    ALL("Semua"),
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran"),
    RECAP("Rekap & Grafik")
}

data class FinanceUiState(
    val isLoading: Boolean = true,
    val selectedTab: FinanceTab = FinanceTab.ALL,
    val selectedPeriod: FinancePeriod = FinancePeriod.MONTHLY,
    val selectedCategoryFilter: String? = null,
    val allTransactions: List<TransactionItem> = emptyList(),
    val filteredTransactions: List<TransactionItem> = emptyList(),
    val categories: List<CategoryItem> = emptyList(),
    val summary: FinanceSummary = FinanceSummary(),
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class FinanceViewModel(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FinanceUiState())
    val uiState: StateFlow<FinanceUiState> = _uiState.asStateFlow()

    init {
        loadTransactions()
        loadCategories()
        loadSummary(_uiState.value.selectedPeriod)
    }

    private fun loadTransactions() {
        viewModelScope.launch {
            financeRepository.getTransactions().collect { res ->
                when (res) {
                    is Resource.Success -> {
                        val transactions = res.data
                        val filtered = applyFilters(
                            transactions = transactions,
                            tab = _uiState.value.selectedTab,
                            period = _uiState.value.selectedPeriod,
                            categoryFilter = _uiState.value.selectedCategoryFilter
                        )
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            allTransactions = transactions,
                            filteredTransactions = filtered
                        )
                    }
                    is Resource.Error -> {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = res.message
                        )
                    }
                    is Resource.Loading -> {
                        _uiState.value = _uiState.value.copy(isLoading = true)
                    }
                }
            }
        }
    }

    private fun loadCategories() {
        viewModelScope.launch {
            financeRepository.getCategories().collect { res ->
                if (res is Resource.Success) {
                    _uiState.value = _uiState.value.copy(categories = res.data)
                }
            }
        }
    }

    private fun loadSummary(period: FinancePeriod) {
        viewModelScope.launch {
            financeRepository.getFinanceSummary(period).collect { res ->
                if (res is Resource.Success) {
                    _uiState.value = _uiState.value.copy(summary = res.data)
                }
            }
        }
    }

    fun setTab(tab: FinanceTab) {
        val filtered = applyFilters(
            transactions = _uiState.value.allTransactions,
            tab = tab,
            period = _uiState.value.selectedPeriod,
            categoryFilter = _uiState.value.selectedCategoryFilter
        )
        _uiState.value = _uiState.value.copy(
            selectedTab = tab,
            filteredTransactions = filtered
        )
    }

    fun setPeriod(period: FinancePeriod) {
        val filtered = applyFilters(
            transactions = _uiState.value.allTransactions,
            tab = _uiState.value.selectedTab,
            period = period,
            categoryFilter = _uiState.value.selectedCategoryFilter
        )
        _uiState.value = _uiState.value.copy(
            selectedPeriod = period,
            filteredTransactions = filtered
        )
        loadSummary(period)
    }

    fun setCategoryFilter(category: String?) {
        val filtered = applyFilters(
            transactions = _uiState.value.allTransactions,
            tab = _uiState.value.selectedTab,
            period = _uiState.value.selectedPeriod,
            categoryFilter = category
        )
        _uiState.value = _uiState.value.copy(
            selectedCategoryFilter = category,
            filteredTransactions = filtered
        )
    }

    fun saveTransaction(
        id: String = "",
        title: String,
        amount: Double,
        type: TransactionType,
        category: String = "",
        date: Long = System.currentTimeMillis(),
        note: String = "",
        paymentMethod: String = ""
    ) {
        viewModelScope.launch {
            val item = TransactionItem(
                id = id,
                title = title,
                amount = amount,
                type = type,
                category = category,
                date = date,
                note = note,
                paymentMethod = paymentMethod
            )

            val res = if (id.isBlank()) {
                financeRepository.addTransaction(item)
            } else {
                financeRepository.updateTransaction(item)
            }

            when (res) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(
                        successMessage = if (id.isBlank()) "Transaksi berhasil disimpan!" else "Transaksi berhasil diperbarui!"
                    )
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(errorMessage = res.message)
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            when (val res = financeRepository.deleteTransaction(transactionId)) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(successMessage = "Transaksi berhasil dihapus")
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(errorMessage = res.message)
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun addCustomCategory(name: String, type: TransactionType) {
        viewModelScope.launch {
            val category = CategoryItem(
                name = name,
                type = type,
                colorHex = if (type == TransactionType.INCOME) 0xFF2E7D32 else 0xFFC62828
            )
            when (val res = financeRepository.addCategory(category)) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(successMessage = "Kategori '$name' berhasil ditambahkan")
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(errorMessage = res.message)
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(
            errorMessage = null,
            successMessage = null
        )
    }

    private fun applyFilters(
        transactions: List<TransactionItem>,
        tab: FinanceTab,
        period: FinancePeriod,
        categoryFilter: String?
    ): List<TransactionItem> {
        val calendar = Calendar.getInstance()
        val currentYear = calendar.get(Calendar.YEAR)
        val currentMonth = calendar.get(Calendar.MONTH)
        val currentDay = calendar.get(Calendar.DAY_OF_YEAR)

        return transactions.filter { item ->
            // Tab filter
            val matchesTab = when (tab) {
                FinanceTab.ALL -> true
                FinanceTab.INCOME -> item.type == TransactionType.INCOME
                FinanceTab.EXPENSE -> item.type == TransactionType.EXPENSE
                FinanceTab.RECAP -> true
            }

            // Category filter
            val matchesCategory = categoryFilter == null || item.category == categoryFilter

            // Period filter
            calendar.timeInMillis = item.date
            val matchesPeriod = when (period) {
                FinancePeriod.DAILY -> calendar.get(Calendar.YEAR) == currentYear &&
                        calendar.get(Calendar.DAY_OF_YEAR) == currentDay
                FinancePeriod.MONTHLY -> calendar.get(Calendar.YEAR) == currentYear &&
                        calendar.get(Calendar.MONTH) == currentMonth
                FinancePeriod.YEARLY -> calendar.get(Calendar.YEAR) == currentYear
                FinancePeriod.ALL -> true
            }

            matchesTab && matchesCategory && matchesPeriod
        }
    }

    class Factory(private val financeRepository: FinanceRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(FinanceViewModel::class.java)) {
                return FinanceViewModel(financeRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
