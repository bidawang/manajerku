package com.example.manajerku.ui.screens.planning

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.manajerku.data.model.PlanItem
import com.example.manajerku.data.model.PlanPriority
import com.example.manajerku.data.model.PlanStatus
import com.example.manajerku.data.model.PlanStep
import com.example.manajerku.data.repository.PlanningRepository
import com.example.manajerku.utils.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlanningUiState(
    val isLoading: Boolean = true,
    val plans: List<PlanItem> = emptyList(),
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class PlanningViewModel(
    private val planningRepository: PlanningRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlanningUiState())
    val uiState: StateFlow<PlanningUiState> = _uiState.asStateFlow()

    init {
        loadPlans()
    }

    private fun loadPlans() {
        viewModelScope.launch {
            planningRepository.getPlans().collect { res ->
                when (res) {
                    is Resource.Success -> {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            plans = res.data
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

    fun savePlan(
        id: String = "",
        title: String,
        description: String,
        targetDate: Long?,
        estimatedCost: Double,
        currentSaved: Double,
        priority: PlanPriority,
        status: PlanStatus,
        steps: List<PlanStep> = emptyList()
    ) {
        viewModelScope.launch {
            val item = PlanItem(
                id = id,
                title = title,
                description = description,
                targetDate = targetDate,
                estimatedCost = estimatedCost,
                currentSaved = currentSaved,
                priority = priority,
                status = status,
                steps = steps
            )

            val res = if (id.isBlank()) {
                planningRepository.addPlan(item)
            } else {
                planningRepository.updatePlan(item)
            }

            when (res) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(
                        successMessage = if (id.isBlank()) "Rencana berhasil dibuat!" else "Rencana berhasil diperbarui!"
                    )
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(errorMessage = res.message)
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun getPlanById(planId: String): kotlinx.coroutines.flow.Flow<Resource<PlanItem>> {
        return planningRepository.getPlanById(planId)
    }

    fun addSaving(planId: String, amount: Double) {
        viewModelScope.launch {
            when (val res = planningRepository.addSavingToPlan(planId, amount)) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(successMessage = "Tabungan rencana berhasil ditambahkan!")
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(errorMessage = res.message)
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun addSavingToStep(planId: String, stepId: String, amount: Double) {
        viewModelScope.launch {
            when (val res = planningRepository.addSavingToStep(planId, stepId, amount)) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(successMessage = "Tabungan tahap rencana berhasil ditambahkan!")
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(errorMessage = res.message)
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun deletePlan(planId: String) {
        viewModelScope.launch {
            when (val res = planningRepository.deletePlan(planId)) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(successMessage = "Rencana berhasil dihapus")
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(errorMessage = res.message)
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun toggleStepCompletion(planId: String, stepId: String) {
        viewModelScope.launch {
            planningRepository.toggleStepCompletion(planId, stepId)
        }
    }

    fun addStepToPlan(planId: String, parentStepId: String?, step: PlanStep) {
        viewModelScope.launch {
            when (val res = planningRepository.addStepToPlan(planId, parentStepId, step)) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(successMessage = "Tahapan rencana berhasil ditambahkan!")
                }
                is Resource.Error -> {
                    _uiState.value = _uiState.value.copy(errorMessage = res.message)
                }
                is Resource.Loading -> {}
            }
        }
    }

    fun deleteStepFromPlan(planId: String, stepId: String) {
        viewModelScope.launch {
            when (val res = planningRepository.deleteStepFromPlan(planId, stepId)) {
                is Resource.Success -> {
                    _uiState.value = _uiState.value.copy(successMessage = "Tahapan berhasil dihapus")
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

    class Factory(private val planningRepository: PlanningRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PlanningViewModel::class.java)) {
                return PlanningViewModel(planningRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
