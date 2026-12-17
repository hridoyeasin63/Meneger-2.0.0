package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.ExpenseRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class ExpenseViewModel(
    private val repository: ExpenseRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val categories: StateFlow<List<CategoryEntity>> = repository.allCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allExpenses: StateFlow<List<ExpenseEntity>> = repository.allExpenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userPreferences: StateFlow<UserPreferences> = preferencesRepository.userPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    // Filtered Expenses according to selected category filter
    val filteredExpenses: StateFlow<List<ExpenseEntity>> = combine(
        allExpenses,
        userPreferences
    ) { expensesList, prefs ->
        val selectedCatId = prefs.selectedCategoryFilter
        if (selectedCatId != -1L) {
            expensesList.filter { it.categoryId == selectedCatId }
        } else {
            expensesList
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSelectedCategoryFilter(categoryId: Long) {
        viewModelScope.launch {
            preferencesRepository.updateSelectedCategoryFilter(categoryId)
        }
    }

    fun addCategory(name: String, budget: Double, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.insertCategory(name, budget)
                .onSuccess {
                    _snackbarMessage.value = "Category created successfully"
                    onSuccess()
                }
                .onFailure { error ->
                    _snackbarMessage.value = error.message ?: "An error occurred"
                }
        }
    }

    fun editCategory(category: CategoryEntity, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateCategory(category)
                .onSuccess {
                    _snackbarMessage.value = "Category updated successfully"
                    onSuccess()
                }
                .onFailure { error ->
                    _snackbarMessage.value = error.message ?: "An error occurred"
                }
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCategory(category)
            _snackbarMessage.value = "Category and all its expenses deleted"
        }
    }

    fun addExpense(
        description: String,
        amount: Double,
        date: Long,
        categoryId: Long,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.insertExpense(description, amount, date, categoryId)
                .onSuccess {
                    _snackbarMessage.value = "Expense added successfully"
                    onSuccess()
                }
                .onFailure { error ->
                    _snackbarMessage.value = error.message ?: "An error occurred"
                }
        }
    }

    fun editExpense(expense: ExpenseEntity, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateExpense(expense)
                .onSuccess {
                    _snackbarMessage.value = "Expense updated successfully"
                    onSuccess()
                }
                .onFailure { error ->
                    _snackbarMessage.value = error.message ?: "An error occurred"
                }
        }
    }

    fun moveExpenseCategory(expenseId: Long, newCategoryId: Long) {
        viewModelScope.launch {
            repository.moveExpenseCategory(expenseId, newCategoryId)
                .onSuccess {
                    _snackbarMessage.value = "Category changed successfully"
                }
                .onFailure { error ->
                    _snackbarMessage.value = error.message ?: "An error occurred"
                }
        }
    }

    fun moveExpenseUp(expense: ExpenseEntity, currentList: List<ExpenseEntity>) {
        val index = currentList.indexOfFirst { it.id == expense.id }
        if (index > 0) {
            val prevExpense = currentList[index - 1]
            val higherDate = maxOf(expense.date, prevExpense.date) + 1000L
            val lowerDate = minOf(expense.date, prevExpense.date) - 1000L
            viewModelScope.launch {
                repository.updateExpense(expense.copy(date = higherDate))
                repository.updateExpense(prevExpense.copy(date = lowerDate))
            }
        }
    }

    fun moveExpenseDown(expense: ExpenseEntity, currentList: List<ExpenseEntity>) {
        val index = currentList.indexOfFirst { it.id == expense.id }
        if (index >= 0 && index < currentList.size - 1) {
            val nextExpense = currentList[index + 1]
            val higherDate = maxOf(expense.date, nextExpense.date) + 1000L
            val lowerDate = minOf(expense.date, nextExpense.date) - 1000L
            viewModelScope.launch {
                repository.updateExpense(nextExpense.copy(date = higherDate))
                repository.updateExpense(expense.copy(date = lowerDate))
            }
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
            _snackbarMessage.value = "Expense record deleted"
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }
}
