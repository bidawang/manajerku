package com.example.manajerku.ui.screens.reminders

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.manajerku.data.model.ReminderCategory
import com.example.manajerku.data.model.ReminderItem
import com.example.manajerku.data.repository.ReminderRepository
import com.example.manajerku.utils.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RemindersUiState(
    val isLoading: Boolean = true,
    val reminders: List<ReminderItem> = emptyList(),
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class RemindersViewModel(
    private val reminderRepository: ReminderRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RemindersUiState())
    val uiState: StateFlow<RemindersUiState> = _uiState.asStateFlow()

    init {
        loadReminders()
    }

    private fun loadReminders() {
        viewModelScope.launch {
            reminderRepository.getReminders().collect { res ->
                when (res) {
                    is Resource.Success -> {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            reminders = res.data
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

    fun saveReminder(
        context: Context,
        id: String = "",
        title: String,
        description: String,
        dateTime: Long,
        isRecurring: Boolean,
        category: ReminderCategory,
        isCompleted: Boolean = false
    ) {
        viewModelScope.launch {
            val item = ReminderItem(
                id = id,
                title = title,
                description = description,
                dateTime = dateTime,
                isRecurring = isRecurring,
                category = category,
                isCompleted = isCompleted
            )

            val res = if (id.isBlank()) {
                reminderRepository.addReminder(context, item)
            } else {
                reminderRepository.updateReminder(context, item)
            }

            when (res) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(
                        successMessage = if (id.isBlank()) "Pengingat berhasil dibuat & alarm dijadwalkan!" else "Pengingat berhasil diperbarui!"
                    )
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(errorMessage = res.message)
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun toggleReminder(context: Context, reminderId: String, isCompleted: Boolean) {
        viewModelScope.launch {
            when (val res = reminderRepository.toggleReminderCompletion(context, reminderId, isCompleted)) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(
                        successMessage = if (isCompleted) "Pengingat ditandai selesai" else "Pengingat diaktifkan kembali"
                    )
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(errorMessage = res.message)
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun deleteReminder(context: Context, reminderId: String) {
        viewModelScope.launch {
            when (val res = reminderRepository.deleteReminder(context, reminderId)) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(successMessage = "Pengingat berhasil dihapus")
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

    class Factory(private val reminderRepository: ReminderRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(RemindersViewModel::class.java)) {
                return RemindersViewModel(reminderRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
