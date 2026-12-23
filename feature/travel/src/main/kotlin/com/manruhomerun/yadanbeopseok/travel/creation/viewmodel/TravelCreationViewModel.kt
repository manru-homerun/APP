package com.manruhomerun.yadanbeopseok.travel.creation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manruhomerun.yadanbeopseok.common.SessionExpiredException
import com.manruhomerun.yadanbeopseok.data.repository.BaseballRepository
import com.manruhomerun.yadanbeopseok.data.repository.CreateTravelParams
import com.manruhomerun.yadanbeopseok.data.repository.FriendRepository
import com.manruhomerun.yadanbeopseok.data.repository.GenerateTravelCourseParams
import com.manruhomerun.yadanbeopseok.data.repository.SuggestTravelSpotsParams
import com.manruhomerun.yadanbeopseok.data.repository.TravelRepository
import com.manruhomerun.yadanbeopseok.data.repository.TravelSpotRepository
import com.manruhomerun.yadanbeopseok.model.BaseballGame
import com.manruhomerun.yadanbeopseok.model.KboStadium
import com.manruhomerun.yadanbeopseok.model.KboTeam
import com.manruhomerun.yadanbeopseok.model.Region
import com.manruhomerun.yadanbeopseok.model.TravelCompanionCondition
import com.manruhomerun.yadanbeopseok.model.TravelSpot
import com.manruhomerun.yadanbeopseok.model.TravelSpotCategory
import com.manruhomerun.yadanbeopseok.model.TravelSpotFilterCategory
import com.manruhomerun.yadanbeopseok.model.TravelTheme
import com.manruhomerun.yadanbeopseok.model.UserProfile
import com.manruhomerun.yadanbeopseok.travel.spot.viewmodel.TravelSpotSelectionTab
import com.manruhomerun.yadanbeopseok.travel.spot.viewmodel.TravelSpotSelectionUiState
import com.manruhomerun.yadanbeopseok.travel.util.toTravelErrorMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import com.manruhomerun.yadanbeopseok.travel.spot.viewmodel.TravelSpotQueryStateHolder
import com.manruhomerun.yadanbeopseok.travel.util.toggleTravelSpotSelection

/**
 * 여행 생성 과정에서 발생하는 일회성 이벤트입니다.
 *
 * 실제 화면 이동은 Route에서 이벤트를 받아 처리합니다.
 */
sealed interface TravelCreationEvent {
    /** B·01 경기장·경기 선택이 완료됐습니다. */
    data object StartSelected : TravelCreationEvent

    /** 추천 여행 코스 생성이 완료됐습니다. */
    data object CourseGenerated : TravelCreationEvent

    /** 최종 여행 저장이 완료됐습니다. */
    data object TravelSaved : TravelCreationEvent

}

/**
 * 경기장·경기 선택부터 추천 여행 저장까지 공유하는 입력 상태를 관리합니다.
 */
@HiltViewModel
class TravelCreationViewModel @Inject constructor(
    private val baseballRepository: BaseballRepository,
    private val travelRepository: TravelRepository,
    private val travelSpotRepository: TravelSpotRepository,
    private val friendRepository: FriendRepository,
) : ViewModel() {
    /** 같은 ViewModel에서만 화면 상태를 유지하는 메모리 전용 생성 흐름 식별자입니다. */
    internal val creationFlowId = UUID.randomUUID().toString()

    private val _uiState = MutableStateFlow(TravelCreationUiState())
    val uiState: StateFlow<TravelCreationUiState> = _uiState.asStateFlow()

    private val _gameSelectionUiState = MutableStateFlow(TravelGameSelectionUiState())
    val gameSelectionUiState: StateFlow<TravelGameSelectionUiState> = _gameSelectionUiState.asStateFlow()

    private val _themeSelectionUiState = MutableStateFlow(TravelThemeSelectionUiState())
    val themeSelectionUiState: StateFlow<TravelThemeSelectionUiState> = _themeSelectionUiState.asStateFlow()

    private val _companionSelectionUiState =
        MutableStateFlow(TravelCompanionSelectionUiState())
    val companionSelectionUiState: StateFlow<TravelCompanionSelectionUiState> = _companionSelectionUiState.asStateFlow()

    private val _events = Channel<TravelCreationEvent>(Channel.BUFFERED)
    val events: Flow<TravelCreationEvent> = _events.receiveAsFlow()

    private val spotQuery = TravelSpotQueryStateHolder(
        repository = travelSpotRepository,
        scope = viewModelScope,
    )
    val spotSelectionUiState: StateFlow<TravelSpotSelectionUiState> = spotQuery.uiState

    private var scheduleLoadJob: Job? = null
    private var gameDetailLoadJob: Job? = null
    private var themeLoadJob: Job? = null
    private var companionLoadJob: Job? = null

    private var hasLoadedThemes = false
    private var hasLoadedCompanions = false

    /**
     * B·01에 처음 진입했을 때 기준 구단의 경기 일정을 조회합니다.
     *
     * 같은 구단으로 이미 초기화됐다면 다시 요청하지 않습니다.
     */
    fun initializeGameSelection(team: KboTeam) {
        if (_gameSelectionUiState.value.selectedTeam == team) return

        loadGameSchedule(team)
    }

    /** 경기장 고르기와 경기 고르기를 전환하고, 경기 일정은 처음 열 때 조회합니다. */
    fun selectStartSelectionMode(mode: TravelStartSelectionMode) {
        val currentState = _gameSelectionUiState.value
        if (currentState.selectionMode == mode || currentState.isGameDetailLoading) return

        _gameSelectionUiState.update { it.copy(selectionMode = mode) }
        if (mode == TravelStartSelectionMode.GAME && currentState.selectedTeam == null) {
            initializeGameSelection(KboTeam.DOOSAN)
        }
    }

    /** 경기장 고르기에서 구장을 선택합니다. */
    fun selectStadium(stadium: KboStadium) {
        _gameSelectionUiState.update { it.copy(selectedStadium = stadium) }
    }

    /** B·01의 구단 필터를 변경하고 해당 구단의 경기 일정을 조회합니다. */
    fun selectScheduleTeam(team: KboTeam) {
        if (_gameSelectionUiState.value.selectedTeam == team) return

        loadGameSchedule(team)
    }

    /** B·01 경기 카드의 선택 상태를 변경합니다. */
    fun selectGameSummary(gameId: String) {
        val currentState = _gameSelectionUiState.value

        if (currentState.isScheduleLoading || currentState.isGameDetailLoading) return
        if (currentState.games.none { game -> game.id == gameId }) return
        if (currentState.selectedGameId == gameId) return

        clearErrorMessage()

        _gameSelectionUiState.update {
            it.copy(
                selectedGameId = gameId,
                errorMessage = null,
            )
        }
    }

    /**
     * A·05에서 전달받은 경기 ID로 경기 상세 정보를 조회하고
     * B·02부터 여행 만들기를 시작할 수 있도록 준비합니다.
     */
    fun initializeSelectedGame(gameId: String) {
        val normalizedGameId = gameId.trim()
        if (normalizedGameId.isEmpty()) return
        if (_uiState.value.selectedGame?.id == normalizedGameId) return

        loadSelectedGame(normalizedGameId, requireCurrentSelection = false)
    }

    /**
     * B·01에서 선택한 경기장이나 경기를 공유 입력 상태에 저장합니다.
     * 경기를 선택했다면 상세 정보를 먼저 조회합니다.
     */
    fun confirmSelectedGame() {
        val currentState = _gameSelectionUiState.value

        if (!currentState.isContinueEnabled) return

        if (currentState.selectionMode == TravelStartSelectionMode.STADIUM) {
            saveSelectedStadium(currentState.selectedStadium ?: return)
            viewModelScope.launch { _events.send(TravelCreationEvent.StartSelected) }
            return
        }

        val selectedGame = currentState.selectedGame ?: return

        loadSelectedGame(selectedGame.id, requireCurrentSelection = true)
    }

    /** 현재 선택된 구단의 경기 일정 조회를 다시 시도합니다. */
    fun retryGameSchedule() {
        val currentState = _gameSelectionUiState.value
        val selectedTeam = currentState.selectedTeam ?: return

        if (currentState.isScheduleLoading) return

        loadGameSchedule(selectedTeam)
    }

    /** B·02 동행 조건의 선택 여부를 전환합니다. */
    fun toggleCompanionCondition(condition: TravelCompanionCondition) {
        _uiState.update { currentState ->
            val selectedConditions = currentState.selectedCompanionConditions

            val updatedConditions = if (condition in selectedConditions) {
                selectedConditions - condition
            } else {
                selectedConditions + condition
            }

            currentState.copy(
                selectedCompanionConditions = updatedConditions,
                generatedCourse = null,
                errorMessage = null,
            )
        }
    }

    /** B·03 여행 테마 목록을 최초 한 번 조회합니다. */
    fun initializeThemeSelection() {
        if (hasLoadedThemes || _themeSelectionUiState.value.isLoading) return

        loadTravelThemes()
    }

    /** B·03 여행 테마 목록 조회를 다시 시도합니다. */
    fun retryThemeSelection() {
        if (_themeSelectionUiState.value.isLoading) return

        loadTravelThemes()
    }

    /** B·03 여행 테마를 하나만 선택합니다. */
    fun selectTheme(theme: TravelTheme) {
        _uiState.update { currentState ->
            if (currentState.selectedTheme?.id == theme.id) {
                currentState
            } else {
                currentState.copy(
                    selectedTheme = theme,
                    generatedCourse = null,
                    errorMessage = null,
                )
            }
        }
    }

    /** B·04 동행자로 선택할 수 있는 친구 목록을 최초 한 번 조회합니다. */
    fun initializeCompanionSelection() {
        if (hasLoadedCompanions || _companionSelectionUiState.value.isLoading) return

        loadCompanions()
    }

    /** B·04 친구 목록 조회를 다시 시도합니다. */
    fun retryCompanionSelection() {
        if (_companionSelectionUiState.value.isLoading) return

        loadCompanions()
    }

    /** B·04 동행자의 선택 여부를 전환합니다. */
    fun toggleCompanion(companion: UserProfile) {
        if (companion.nickname.isNullOrBlank()) return

        _uiState.update { currentState ->
            val selectedCompanions = currentState.selectedCompanions
            val isSelected = selectedCompanions.any { it.id == companion.id }

            if (!isSelected && selectedCompanions.size >= MAX_COMPANION_COUNT) {
                return@update currentState
            }

            val updatedCompanions = if (isSelected) {
                selectedCompanions.filterNot { it.id == companion.id }
            } else {
                selectedCompanions + companion
            }

            currentState.copy(
                selectedCompanions = updatedCompanions,
                generatedCourse = null,
                errorMessage = null,
            )
        }
    }

    /**
     * B·05에서 선택한 여행 기간을 저장합니다.
     *
     * 최대 2박 3일이며 경기 여행은 경기일을 반드시 포함해야 합니다.
     */
    fun selectDateRange(startDate: LocalDate, endDate: LocalDate) {
        val currentState = _uiState.value
        if (currentState.region == null) return
        if (!isValidDateRange(currentState.selectedGame, startDate, endDate)) return

        _uiState.update {
            it.copy(
                startDate = startDate,
                endDate = endDate,
                generatedCourse = null,
                errorMessage = null,
            )
        }
    }

    /** B06 진입 시 선택한 경기장이나 경기 지역의 관광지 목록을 준비합니다. */
    fun initializeTravelSpotSelection() {
        val params = _uiState.value.toSuggestTravelSpotsParams() ?: return
        spotQuery.initializeTravelSpotSelection(params)
    }

    fun selectTravelSpotTab(tab: TravelSpotSelectionTab) {
        updateSuggestionParams()
        spotQuery.selectTravelSpotTab(tab)
    }

    fun updateTravelSpotSearchQuery(query: String) = spotQuery.updateTravelSpotSearchQuery(query)

    fun searchTravelSpots() = spotQuery.searchTravelSpots()

    fun clearTravelSpotSearch() = spotQuery.clearTravelSpotSearch()

    fun selectTravelSpotCategory(category: TravelSpotCategory?) = spotQuery.selectTravelSpotCategory(category)

    fun selectTravelSpotDibsCategory(category: TravelSpotFilterCategory?) =
        spotQuery.selectTravelSpotDibsCategory(category)

    /** 관광지 상세에서 B06으로 돌아오면 현재 목록을 갱신합니다. */
    fun refreshTravelSpotSelection() {
        updateSuggestionParams()
        spotQuery.refreshTravelSpotSelection()
    }

    fun retryTravelSpotSelection() {
        updateSuggestionParams()
        spotQuery.retryTravelSpotSelection()
    }

    fun loadNextTravelSpotDibsPage() = spotQuery.loadNextDibsPage()

    fun loadNextTravelSpotSearchPage() = spotQuery.loadNextSearchPage()

    /** 필수 포함 관광지를 선택·해제하고 이전 생성 결과를 초기화합니다. */
    fun toggleTravelSpot(travelSpot: TravelSpot) {
        _uiState.update { currentState ->
            val isSelected = currentState.selectedTravelSpots.any { spot ->
                spot.id == travelSpot.id
            }
            val hasReachedSelectionLimit =
                currentState.selectedTravelSpots.size >= MAX_SELECTED_TRAVEL_SPOT_COUNT

            if (!isSelected && hasReachedSelectionLimit) {
                return@update currentState
            }

            currentState.copy(
                selectedTravelSpots = currentState.selectedTravelSpots.toggleTravelSpotSelection(travelSpot),
                generatedCourse = null,
                errorMessage = null,
            )
        }
    }

    /** B·07에서 최종 저장할 여행 이름을 변경합니다. */
    fun updateTravelName(name: String) {
        _uiState.update {
            it.copy(
                travelName = name,
                errorMessage = null,
            )
        }
    }

    /**
     * B07에서 C01 편집 화면으로 전달할 현재 여행 생성 정보를 반환합니다.
     *
     * 아직 추천 코스가 생성되지 않았거나 필수 입력이 부족하면 null을 반환합니다.
     */
    fun getCurrentCreateTravelParams(): CreateTravelParams? =
        _uiState.value.toCreateTravelParams()

    /** B07에서 C01로 전달할 맞춤 관광지 추천 조건을 반환합니다. */
    fun getCurrentSuggestTravelSpotsParams(): SuggestTravelSpotsParams? =
        _uiState.value.toSuggestTravelSpotsParams()

    /** 추천 결과에서 B·06으로 돌아갈 때 생성된 추천 코스만 제거합니다. */
    fun clearGeneratedCourse() {
        val currentState = _uiState.value
        if (currentState.isGenerating || currentState.isSaving) return

        _uiState.update {
            it.copy(
                generatedCourse = null,
                errorMessage = null,
            )
        }
    }

    /** 현재 입력값으로 AI 추천 여행 코스를 생성합니다. */
    fun generateTravelCourse() {
        val currentState = _uiState.value
        if (currentState.isGenerating || currentState.isSaving) return

        val params = currentState.toGenerateTravelCourseParams() ?: return

        _uiState.update {
            it.copy(
                generatedCourse = null,
                isGenerating = true,
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            try {
                val generatedCourse = travelRepository.generateTravelCourse(params)
                val defaultName = currentState.toDefaultTravelName()

                _uiState.update {
                    it.copy(
                        generatedCourse = generatedCourse,
                        travelName = it.travelName.ifBlank { defaultName },
                        isGenerating = false,
                    )
                }

                _events.send(TravelCreationEvent.CourseGenerated)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: SessionExpiredException) {
                _uiState.update { it.copy(isGenerating = false) }
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = exception.toTravelErrorMessage(
                            fallbackMessage = "여행 코스를 만들지 못했습니다.",
                        ),
                    )
                }
            }
        }
    }

    /** 생성된 여행 코스를 최종 저장합니다. */
    fun saveTravel() {
        val currentState = _uiState.value
        if (currentState.isGenerating || currentState.isSaving) return

        val params = currentState.toCreateTravelParams() ?: return

        _uiState.update {
            it.copy(
                isSaving = true,
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            try {
                travelRepository.createTravel(params)

                _uiState.update {
                    it.copy(isSaving = false)
                }

                _events.send(TravelCreationEvent.TravelSaved)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: SessionExpiredException) {
                _uiState.update { it.copy(isSaving = false) }
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = exception.toTravelErrorMessage(
                            fallbackMessage = "여행을 저장하지 못했습니다.",
                        ),
                    )
                }
            }
        }
    }

    /** 여행 만들기의 공통 오류 안내를 제거합니다. */
    fun clearErrorMessage() {
        _uiState.update {
            it.copy(errorMessage = null)
        }
    }

    /** 새로운 여행 만들기를 시작할 수 있도록 모든 상태를 초기화합니다. */
    fun resetCreation() {
        cancelLoadingJobs()

        hasLoadedThemes = false
        hasLoadedCompanions = false

        _uiState.value = TravelCreationUiState()
        _gameSelectionUiState.value = TravelGameSelectionUiState()
        _themeSelectionUiState.value = TravelThemeSelectionUiState()
        _companionSelectionUiState.value = TravelCompanionSelectionUiState()
        resetTravelSpotSelection()
    }

    /**
     * 경기 상세 정보를 조회해 여행 만들기 공유 상태에 저장합니다.
     *
     * [requireCurrentSelection]이 true이면 B·01에서 현재 선택된 경기와
     * 조회 결과의 경기 ID가 일치할 때만 저장합니다.
     * 경기 선택 중 실패는 공통 오류 안내로, 경기 일정에서 직접 진입한 실패는
     * 경기 조회 상태로 전달해 기존 재시도 동작을 유지합니다.
     */
    private fun loadSelectedGame(gameId: String, requireCurrentSelection: Boolean) {
        gameDetailLoadJob?.cancel()

        if (requireCurrentSelection) clearErrorMessage()

        _gameSelectionUiState.update {
            it.copy(
                isGameDetailLoading = true,
                errorMessage = null,
            )
        }

        gameDetailLoadJob = viewModelScope.launch {
            try {
                val game = baseballRepository.getGame(gameId)

                val selectedGameId = _gameSelectionUiState.value.selectedGameId
                val isSelectionChanged = requireCurrentSelection && selectedGameId != gameId

                if (isSelectionChanged) {
                    _gameSelectionUiState.update {
                        it.copy(isGameDetailLoading = false)
                    }
                    return@launch
                }

                saveSelectedGame(game)

                _gameSelectionUiState.update {
                    it.copy(isGameDetailLoading = false)
                }

                _events.send(TravelCreationEvent.StartSelected)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: SessionExpiredException) {
                _gameSelectionUiState.update { it.copy(isGameDetailLoading = false) }
            } catch (exception: Exception) {
                val errorMessage = exception.toTravelErrorMessage(
                    fallbackMessage = "경기 정보를 불러오지 못했습니다.",
                )

                _gameSelectionUiState.update {
                    it.copy(
                        isGameDetailLoading = false,
                        errorMessage = if (requireCurrentSelection) null else errorMessage,
                    )
                }

                if (requireCurrentSelection) {
                    _uiState.update { it.copy(errorMessage = errorMessage) }
                }
            }
        }
    }

    /** 선택한 구단의 요청일 기준 최대 2주 경기 일정을 조회합니다. */
    private fun loadGameSchedule(team: KboTeam) {
        scheduleLoadJob?.cancel()
        gameDetailLoadJob?.cancel()
        clearErrorMessage()

        val confirmedGameId = _uiState.value.selectedGame?.id

        _gameSelectionUiState.update {
            it.copy(
                selectedTeam = team,
                games = emptyList(),
                selectedGameId = confirmedGameId,
                isScheduleLoading = true,
                isGameDetailLoading = false,
                errorMessage = null,
            )
        }

        scheduleLoadJob = viewModelScope.launch {
            try {
                val games = baseballRepository.getTeamGameSchedule(team)
                    .sortedBy { game -> game.gameDateTime }

                if (_gameSelectionUiState.value.selectedTeam != team) {
                    return@launch
                }

                val selectedGameId = confirmedGameId?.takeIf { gameId ->
                    games.any { game -> game.id == gameId }
                }

                _gameSelectionUiState.update {
                    it.copy(
                        games = games,
                        selectedGameId = selectedGameId,
                        isScheduleLoading = false,
                        errorMessage = null,
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: SessionExpiredException) {
                _gameSelectionUiState.update { it.copy(isScheduleLoading = false) }
            } catch (exception: Exception) {
                if (_gameSelectionUiState.value.selectedTeam == team) {
                    _gameSelectionUiState.update {
                        it.copy(
                            games = emptyList(),
                            selectedGameId = null,
                            isScheduleLoading = false,
                            errorMessage = exception.toTravelErrorMessage(
                                fallbackMessage = "경기 일정을 불러오지 못했습니다.",
                            ),
                        )
                    }
                }
            }
        }
    }

    /** 서버에서 여행 테마 목록을 조회합니다. */
    private fun loadTravelThemes() {
        themeLoadJob?.cancel()

        _themeSelectionUiState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
            )
        }

        themeLoadJob = viewModelScope.launch {
            try {
                val themes = travelRepository.getTravelThemes()
                hasLoadedThemes = true

                _themeSelectionUiState.update {
                    it.copy(
                        themes = themes,
                        isLoading = false,
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: SessionExpiredException) {
                _themeSelectionUiState.update { it.copy(isLoading = false) }
            } catch (exception: Exception) {
                _themeSelectionUiState.update {
                    it.copy(
                        themes = emptyList(),
                        isLoading = false,
                        errorMessage = exception.toTravelErrorMessage(
                            fallbackMessage = "여행 테마를 불러오지 못했습니다.",
                        ),
                    )
                }
            }
        }
    }

    /** 서버에서 현재 사용자의 친구 목록을 조회합니다. */
    private fun loadCompanions() {
        companionLoadJob?.cancel()

        _companionSelectionUiState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
            )
        }

        companionLoadJob = viewModelScope.launch {
            try {
                val companions = friendRepository.getFriends().friends.map { friend ->
                    friend.user
                }

                hasLoadedCompanions = true

                _companionSelectionUiState.update {
                    it.copy(
                        friends = companions,
                        isLoading = false,
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: SessionExpiredException) {
                _companionSelectionUiState.update { it.copy(isLoading = false) }
            } catch (exception: Exception) {
                _companionSelectionUiState.update {
                    it.copy(
                        friends = emptyList(),
                        isLoading = false,
                        errorMessage = exception.toTravelErrorMessage(
                            fallbackMessage = "친구 목록을 불러오지 못했습니다.",
                        ),
                    )
                }
            }
        }
    }


    /** 선택한 경기 상세 정보를 여행 생성 공유 상태에 저장합니다. */
    private fun saveSelectedGame(game: BaseballGame) {
        if (_uiState.value.selectedGame?.id == game.id) return

        resetTravelSpotSelection()

        _uiState.update {
            it.copy(
                selectedGame = game,
                selectedStadium = null,
                startDate = null,
                endDate = null,
                selectedTravelSpots = emptyList(),
                generatedCourse = null,
                travelName = "",
                errorMessage = null,
            )
        }
    }

    /** 선택한 경기장을 저장하고, 이전 선택에 종속된 날짜와 관광지, 이름을 초기화합니다. */
    private fun saveSelectedStadium(stadium: KboStadium) {
        if (_uiState.value.selectedStadium == stadium) return

        resetTravelSpotSelection()

        _uiState.update {
            it.copy(
                selectedGame = null,
                selectedStadium = stadium,
                startDate = null,
                endDate = null,
                selectedTravelSpots = emptyList(),
                generatedCourse = null,
                travelName = "",
                errorMessage = null,
            )
        }
    }

    /** 선택한 경기장이나 경기가 바뀌었을 때 기존 지역의 관광지 목록을 초기화합니다. */
    private fun resetTravelSpotSelection() {
        spotQuery.reset()
    }

    /** 현재 입력값을 공통 관광지 조회기에 반영합니다. */
    private fun updateSuggestionParams() {
        val params = _uiState.value.toSuggestTravelSpotsParams() ?: return
        spotQuery.updateSuggestionParams(params)
    }

    /** ViewModel에서 실행 중인 모든 조회 작업을 취소합니다. */
    private fun cancelLoadingJobs() {
        scheduleLoadJob?.cancel()
        gameDetailLoadJob?.cancel()
        themeLoadJob?.cancel()
        companionLoadJob?.cancel()
    }
}

/** 여행 코스 생성 요청에 필요한 입력값으로 변환합니다. */
private fun TravelCreationUiState.toGenerateTravelCourseParams(): GenerateTravelCourseParams? {
    val region = region ?: return null
    val theme = selectedTheme ?: return null
    val resolvedStartDate = startDate ?: return null
    val resolvedEndDate = endDate ?: return null

    if (!isValidDateRange(selectedGame, resolvedStartDate, resolvedEndDate)) return null

    val friendIds = selectedCompanions.toFriendIdsOrNull() ?: return null

    return GenerateTravelCourseParams(
        startDate = resolvedStartDate,
        endDate = resolvedEndDate,
        baseballGameId = selectedGame?.id,
        stadium = selectedStadium,
        region = region,
        friendIds = friendIds,
        companionConditions = selectedCompanionConditions.toList(),
        themeId = theme.id,
        travelSpotIds = selectedTravelSpots.map { spot -> spot.id },
    )
}

/** 최종 여행 저장 요청에 필요한 입력값으로 변환합니다. */
private fun TravelCreationUiState.toCreateTravelParams(): CreateTravelParams? {
    val region = region ?: return null
    val theme = selectedTheme ?: return null
    val resolvedStartDate = startDate ?: return null
    val resolvedEndDate = endDate ?: return null
    val resolvedCourse = generatedCourse ?: return null
    val resolvedName = travelName.trim().takeIf { it.isNotEmpty() } ?: return null
    val friendIds = selectedCompanions.toFriendIdsOrNull() ?: return null

    return CreateTravelParams(
        startDate = resolvedStartDate,
        endDate = resolvedEndDate,
        name = resolvedName,
        region = region,
        friendIds = friendIds,
        themeId = theme.id,
        course = resolvedCourse,
    )
}

/** 맞춤 관광지 추천 요청에 필요한 현재 입력값으로 변환합니다. */
private fun TravelCreationUiState.toSuggestTravelSpotsParams(): SuggestTravelSpotsParams? {
    val region = region ?: return null
    val theme = selectedTheme ?: return null
    val resolvedStartDate = startDate ?: return null
    val resolvedEndDate = endDate ?: return null

    if (!isValidDateRange(selectedGame, resolvedStartDate, resolvedEndDate)) return null

    return SuggestTravelSpotsParams(
        startDate = resolvedStartDate,
        endDate = resolvedEndDate,
        region = region,
        companionConditions = selectedCompanionConditions.toList(),
        companionCount = selectedCompanions.size,
        themeId = theme.id,
        travelSpotIds = selectedTravelSpots.map { spot -> spot.id },
    )
}

/** 선택한 사용자들의 UUID를 서버 요청값으로 변환합니다. */
private fun List<UserProfile>.toFriendIdsOrNull(): List<String>? {
    val ids = map { user -> user.id.trim() }
    return ids.takeIf { friendIds -> friendIds.all { id -> id.isNotEmpty() } }
}

/** 여행 기간이 최대 2박 3일인지 검사하고, 경기 여행은 경기일 포함 여부도 검사합니다. */
internal fun isValidDateRange(
    game: BaseballGame?,
    startDate: LocalDate,
    endDate: LocalDate,
): Boolean {
    if (endDate < startDate) return false
    if (endDate > startDate.plus(MAX_TRAVEL_NIGHTS, DateTimeUnit.DAY)) return false

    return game == null || game.gameDateTime.date in startDate..endDate
}

/** 지역명, 분리된 팀명 접두사와 야구장 접미사를 정리해 기본 여행 이름을 생성합니다. */
private fun TravelCreationUiState.toDefaultTravelName(): String {
    val region = region ?: return ""
    val sourceName = selectedGame?.stadium?.name ?: selectedStadium?.displayName ?: return ""
    val suffix = if (selectedGame != null) "직관 여행" else "야구 여행"
    val regionName = when (region) {
        Region.SEOUL -> "서울"
        Region.INCHEON -> "인천"
        else -> region.displayName
    }
    val normalizedStadiumName = sourceName
        .trim()
        .removePrefix(region.displayName)
        .trimStart { it.isWhitespace() || it == '-' }
        .removePrefix(regionName)
        .trimStart { it.isWhitespace() || it == '-' }
    val teamPrefix = KboTeam.entries.firstOrNull { team ->
        val teamName = team.displayName
        val nextCharacter = normalizedStadiumName.getOrNull(teamName.length)
        normalizedStadiumName.startsWith(teamName, ignoreCase = true) &&
            (nextCharacter == null || nextCharacter.isWhitespace() || nextCharacter == '-')
    }?.displayName.orEmpty()
    // 구단명을 빼면 "파크"만 남는 구장은 원래 이름을 유지합니다.
    val stadiumName = normalizedStadiumName
        .drop(teamPrefix.length)
        .trimStart { it.isWhitespace() || it == '-' }
        .removeSuffix("야구장")
        .trim()
        .let { name -> if (name == "파크") normalizedStadiumName else name }

    return listOf(regionName, stadiumName, suffix)
        .filter(String::isNotBlank)
        .joinToString(" ")
}

internal const val MAX_COMPANION_COUNT = 2
internal const val MAX_TRAVEL_NIGHTS = 2
