package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LeaderboardEntry
import com.example.data.OddsLabRepository
import com.example.data.OddsMath
import com.example.data.PredictionSlip
import com.example.data.SlipSelection
import com.example.data.SlipStatus
import com.example.data.Sport
import com.example.data.UiState
import com.example.data.UserProfile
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HouseCalculatorInputs(
    val dailyUsers: Float = 2500f,
    val avgStakeTokens: Float = 120f,
    val vigPercent: Float = 5.0f,
) {
    val dailyHandle: Double get() = dailyUsers.toDouble() * avgStakeTokens.toDouble()
    val rtpPercent: Double get() = (100.0 / (1.0 + (vigPercent / 100.0))).coerceIn(0.0, 100.0)
    val effectiveHoldPercent: Double get() = (100.0 - rtpPercent).coerceIn(0.0, 100.0)
    val dailyHouseSurplus: Double get() = dailyHandle * (effectiveHoldPercent / 100.0)
    val monthlyHouseSurplus: Double get() = dailyHouseSurplus * 30.0
    val annualHouseSurplus: Double get() = dailyHouseSurplus * 365.0
}

class OddsLabViewModel(
    private val userId: String,
    private val repository: OddsLabRepository,
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(userId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            emit(UiState.Error(root.message ?: "Unable to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val slipsState: StateFlow<UiState<List<PredictionSlip>>> = repository.observeSlips(userId)
        .map<List<PredictionSlip>, UiState<List<PredictionSlip>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            emit(UiState.Error(root.message ?: "Unable to load prediction slips"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            emit(UiState.Error(root.message ?: "Unable to load leaderboard"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    private val _selectedSport = MutableStateFlow<Sport?>(null)
    val selectedSport: StateFlow<Sport?> = _selectedSport.asStateFlow()

    private val _slipFilter = MutableStateFlow<SlipStatus?>(null)
    val slipFilter: StateFlow<SlipStatus?> = _slipFilter.asStateFlow()

    private val _cartSelections = MutableStateFlow<List<SlipSelection>>(emptyList())
    val cartSelections: StateFlow<List<SlipSelection>> = _cartSelections.asStateFlow()

    private val _stakeInput = MutableStateFlow("100")
    val stakeInput: StateFlow<String> = _stakeInput.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _calculator = MutableStateFlow(HouseCalculatorInputs())
    val calculator: StateFlow<HouseCalculatorInputs> = _calculator.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProfile()
            result.onFailure {
                _events.tryEmit(it.message ?: "Could not initialize user profile")
            }
        }
    }

    fun selectSport(sport: Sport?) {
        _selectedSport.value = sport
    }

    fun selectSlipFilter(status: SlipStatus?) {
        _slipFilter.value = status
    }

    fun toggleSelection(selection: SlipSelection) {
        val current = _cartSelections.value
        val existingForMatch = current.firstOrNull { it.matchId == selection.matchId }
        val updated = when {
            existingForMatch != null && existingForMatch.outcomeId == selection.outcomeId -> {
                current.filterNot { it.matchId == selection.matchId }
            }
            existingForMatch != null -> {
                current.map { if (it.matchId == selection.matchId) selection else it }
            }
            current.size >= 8 -> {
                _events.tryEmit("Maximum 8 legs allowed per virtual parlay slip.")
                current
            }
            else -> current + selection
        }
        _cartSelections.value = updated
    }

    fun removeSelection(matchId: String) {
        _cartSelections.value = _cartSelections.value.filterNot { it.matchId == matchId }
    }

    fun clearCart() {
        _cartSelections.value = emptyList()
    }

    fun updateStakeInput(value: String) {
        val filtered = value.filter { it.isDigit() || it == '.' }.take(9)
        if (filtered.count { it == '.' } <= 1) {
            _stakeInput.value = filtered
        }
    }

    fun setQuickStake(amount: Int) {
        _stakeInput.value = amount.toString()
    }

    fun updateCalculatorDailyUsers(value: Float) {
        _calculator.value = _calculator.value.copy(dailyUsers = value)
    }

    fun updateCalculatorAvgStake(value: Float) {
        _calculator.value = _calculator.value.copy(avgStakeTokens = value)
    }

    fun updateCalculatorVig(value: Float) {
        _calculator.value = _calculator.value.copy(vigPercent = value)
    }

    fun placeVirtualSlip(onSuccess: () -> Unit = {}) {
        val profile = (profileState.value as? UiState.Success)?.data ?: run {
            _events.tryEmit("Profile still loading. Please try again.")
            return
        }
        val selections = _cartSelections.value
        if (selections.isEmpty()) {
            _events.tryEmit("Tap any odd to add it to your slip.")
            return
        }
        val stake = _stakeInput.value.toDoubleOrNull() ?: 0.0
        if (stake < 1.0) {
            _events.tryEmit("Enter a virtual stake of at least 1 PT.")
            return
        }
        if (stake > profile.virtualBalance) {
            _events.tryEmit("Insufficient virtual balance (${OddsMath.formatTokens(profile.virtualBalance)}).")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.placeSlip(profile, selections, stake)
            _isBusy.value = false
            result.onSuccess {
                _cartSelections.value = emptyList()
                _events.tryEmit("Virtual slip placed! Head to Slips to simulate the result.")
                onSuccess()
            }.onFailure {
                _events.tryEmit(it.message ?: "Failed to place virtual slip.")
            }
        }
    }

    fun resolveSlip(slip: PredictionSlip) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.resolveSlip(profile, slip)
            _isBusy.value = false
            result.onSuccess { won ->
                if (won) {
                    _events.tryEmit("Win! +${OddsMath.formatTokens(slip.potentialPayout)} added to your virtual bankroll.")
                } else {
                    _events.tryEmit("Slip settled as Loss. Check House Lab to see how vig shapes returns.")
                }
            }.onFailure {
                _events.tryEmit(it.message ?: "Could not settle slip.")
            }
        }
    }

    fun deleteSlip(slipId: String) {
        viewModelScope.launch {
            val result = repository.deleteSlip(slipId)
            result.onSuccess {
                _events.tryEmit("Slip removed from history.")
            }.onFailure {
                _events.tryEmit(it.message ?: "Could not delete slip.")
            }
        }
    }

    fun saveHouseMargin(vigPercent: Double) {
        viewModelScope.launch {
            val result = repository.updateHouseMargin(vigPercent)
            result.onSuccess {
                _events.tryEmit("Market vig updated to ${OddsMath.formatPercent(vigPercent)}.")
            }.onFailure {
                _events.tryEmit(it.message ?: "Failed to update house margin.")
            }
        }
    }

    fun claimDailyBonus(onSuccess: () -> Unit = {}) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.claimDailyBonus(profile)
            _isBusy.value = false
            result.onSuccess { (tierDay, reward) ->
                _events.tryEmit("Day $tierDay Bonus claimed: +$reward PT added to your bankroll!")
                onSuccess()
            }.onFailure {
                _events.tryEmit(it.message ?: "Bonus unavailable right now.")
            }
        }
    }

    fun claimLowBalanceRefill() {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.claimLowBalanceRefill(profile)
            _isBusy.value = false
            result.onSuccess { refill ->
                _events.tryEmit("Low-balance rescue applied: +${OddsMath.formatTokens(refill)}!")
            }.onFailure {
                _events.tryEmit(it.message ?: "Refill unavailable right now.")
            }
        }
    }

    fun updateHandle(newHandle: String) {
        viewModelScope.launch {
            val result = repository.updateHandle(newHandle)
            result.onSuccess {
                _events.tryEmit("Predictor handle updated.")
            }.onFailure {
                _events.tryEmit(it.message ?: "Could not update handle.")
            }
        }
    }

    fun resetBankroll() {
        viewModelScope.launch {
            val result = repository.resetBankroll()
            result.onSuccess {
                _events.tryEmit("Virtual bankroll reset to 1,000 PT.")
            }.onFailure {
                _events.tryEmit(it.message ?: "Could not reset bankroll.")
            }
        }
    }
}
