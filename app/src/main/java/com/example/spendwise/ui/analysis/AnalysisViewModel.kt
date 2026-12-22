package com.example.spendwise.ui.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spendwise.domain.savings.SavingsGoal
import com.example.spendwise.domain.savings.SavingsGoalRepository
import com.example.spendwise.domain.workbook.AnalysisFilter
import com.example.spendwise.domain.workbook.TrackedBillState
import com.example.spendwise.domain.workbook.TrackedBillStatus
import com.example.spendwise.domain.workbook.TrackedBillsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AnalysisViewModel @Inject constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
    private val trackedBillsRepository: TrackedBillsRepository,
) : ViewModel() {

    val savingsGoals: StateFlow<List<SavingsGoal>> = savingsGoalRepository.goals
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = emptyList(),
        )

    val trackedBillStates: StateFlow<Map<String, TrackedBillState>> = trackedBillsRepository.states
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = emptyMap(),
        )

    fun saveGoal(goal: SavingsGoal) {
        viewModelScope.launch {
            savingsGoalRepository.saveGoal(goal)
        }
    }

    fun contributeToGoal(goalId: String, amount: BigDecimal) {
        viewModelScope.launch {
            savingsGoalRepository.contribute(goalId, amount)
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            savingsGoalRepository.deleteGoal(goalId)
        }
    }

    fun setBillStatus(merchantKey: String, status: TrackedBillStatus) {
        viewModelScope.launch {
            trackedBillsRepository.setStatus(
                merchantKey = merchantKey,
                status = status,
                date = AnalysisFilter.todayIsoDate(),
            )
        }
    }
}
