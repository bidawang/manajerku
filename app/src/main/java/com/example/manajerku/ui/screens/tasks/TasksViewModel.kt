package com.example.manajerku.ui.screens.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.manajerku.data.model.SubTask
import com.example.manajerku.data.model.TaskItem
import com.example.manajerku.data.model.TaskPriority
import com.example.manajerku.data.model.TaskStatus
import com.example.manajerku.data.repository.TaskRepository
import com.example.manajerku.utils.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TasksUiState(
    val isLoading: Boolean = true,
    val allTasks: List<TaskItem> = emptyList(),
    val filteredTasks: List<TaskItem> = emptyList(),
    val selectedStatusFilter: TaskStatus? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class TasksViewModel(
    private val taskRepository: TaskRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TasksUiState())
    val uiState: StateFlow<TasksUiState> = _uiState.asStateFlow()

    init {
        loadTasks()
    }

    private fun loadTasks() {
        viewModelScope.launch {
            taskRepository.getTasks().collect { res ->
                when (res) {
                    is Resource.Success -> {
                        val tasks = res.data
                        val filtered = filterTasks(tasks, _uiState.value.selectedStatusFilter)
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            allTasks = tasks,
                            filteredTasks = filtered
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

    fun setFilterStatus(status: TaskStatus?) {
        val filtered = filterTasks(_uiState.value.allTasks, status)
        _uiState.value = _uiState.value.copy(
            selectedStatusFilter = status,
            filteredTasks = filtered
        )
    }

    fun saveTask(
        id: String = "",
        title: String,
        description: String,
        deadline: Long?,
        priority: TaskPriority,
        status: TaskStatus,
        subtasks: List<SubTask>
    ) {
        viewModelScope.launch {
            val item = TaskItem(
                id = id,
                title = title,
                description = description,
                deadline = deadline,
                priority = priority,
                status = status,
                subtasks = subtasks
            )

            val res = if (id.isBlank()) {
                taskRepository.addTask(item)
            } else {
                taskRepository.updateTask(item)
            }

            when (res) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(
                        successMessage = if (id.isBlank()) "Tugas berhasil dibuat!" else "Tugas berhasil diperbarui!"
                    )
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(errorMessage = res.message)
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun updateTaskStatus(taskId: String, status: TaskStatus) {
        viewModelScope.launch {
            when (val res = taskRepository.updateTaskStatus(taskId, status)) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(successMessage = "Status tugas diperbarui")
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(errorMessage = res.message)
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun toggleSubTask(taskId: String, subTaskId: String) {
        viewModelScope.launch {
            taskRepository.toggleSubTask(taskId, subTaskId)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            when (val res = taskRepository.deleteTask(taskId)) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(successMessage = "Tugas berhasil dihapus")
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

    private fun filterTasks(tasks: List<TaskItem>, status: TaskStatus?): List<TaskItem> {
        return if (status == null) {
            tasks
        } else {
            tasks.filter { it.status == status }
        }
    }

    class Factory(private val taskRepository: TaskRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(TasksViewModel::class.java)) {
                return TasksViewModel(taskRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
