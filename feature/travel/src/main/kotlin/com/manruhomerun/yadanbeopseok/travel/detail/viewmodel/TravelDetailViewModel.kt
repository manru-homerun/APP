package com.manruhomerun.yadanbeopseok.travel.detail.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manruhomerun.yadanbeopseok.common.ApiException
import com.manruhomerun.yadanbeopseok.common.InvalidResponseException
import com.manruhomerun.yadanbeopseok.common.NetworkConnectionException
import com.manruhomerun.yadanbeopseok.common.NetworkTimeoutException
import com.manruhomerun.yadanbeopseok.common.SessionExpiredException
import com.manruhomerun.yadanbeopseok.data.repository.BaseballRepository
import com.manruhomerun.yadanbeopseok.data.repository.TravelRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.net.HttpURLConnection.HTTP_NOT_FOUND
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch


/**
 * 여행 상세 정보, 야구 경기와 현재 선택한 일차를 관리합니다.
 */
@HiltViewModel
class TravelDetailViewModel @Inject constructor(
    private val baseballRepository: BaseballRepository,
    private val travelRepository: TravelRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(TravelDetailUiState())
    val uiState: StateFlow<TravelDetailUiState> = _uiState.asStateFlow()


    private var currentTravelId: String? = null
    private var loadJob: Job? = null

    /**
     * 전달받은 여행 ID로 여행과 해당 야구 경기의 상세 정보를 조회합니다.
     *
     * 동일한 여행과 경기 정보를 이미 불러왔다면 재요청하지 않습니다.
     */
    fun loadTravel(travelId: String) {
        val normalizedTravelId = travelId.trim()

        if (normalizedTravelId.isEmpty()) {
            loadJob?.cancel()
            currentTravelId = null

            _uiState.value = TravelDetailUiState(
                isLoading = false,
                errorMessage = "여행 정보를 확인할 수 없습니다.",
            )
            return
        }

        val currentState = _uiState.value
        val isAlreadyLoaded =
            currentTravelId == normalizedTravelId &&
                currentState.hasContent

        if (isAlreadyLoaded) return

        currentTravelId = normalizedTravelId
        requestTravel(normalizedTravelId)
    }

    /**
     * 현재 여행과 야구 경기 상세 정보 조회를 다시 시도합니다.
     */
    fun retry() {
        if (_uiState.value.isLoading) return

        val travelId = currentTravelId ?: return
        requestTravel(travelId)
    }

    /**
     * 인증 화면 등 다른 화면에서 돌아왔을 때 현재 여행을 다시 조회합니다.
     *
     * 기존 여행 정보가 있으면 화면을 유지한 상태로 최신 인증 정보를 반영합니다.
     */
    fun refreshTravel() {
        if (loadJob?.isActive == true) return

        val currentState = _uiState.value
        if (currentState.isDeleting || currentState.isDeleted) return

        val travelId = currentTravelId ?: return
        val preserveCurrentContent = currentState.hasTravel

        requestTravel(
            travelId = travelId,
            preserveCurrentContent = preserveCurrentContent,
        )
    }

    /**
     * 여행 상세 화면에 표시할 일차를 변경합니다.
     */
    fun selectDay(day: Int) {
        val currentState = _uiState.value

        if (day !in currentState.dayNumbers) return

        _uiState.update {
            it.copy(selectedDay = day)
        }
    }

    /** 여행 삭제 또는 나가기 확인 창을 표시합니다. */
    fun showDeleteDialog() {
        if (!_uiState.value.canDelete) return

        _uiState.update { it.copy(isDeleteDialogVisible = true) }
    }

    /** 처리 중이 아닐 때만 여행 삭제 또는 나가기 확인 창을 닫습니다. */
    fun dismissDeleteDialog() {
        if (_uiState.value.isDeleting) return

        _uiState.update { it.copy(isDeleteDialogVisible = false) }
    }

    /**
     * 현재 여행을 삭제하거나 여행에서 나갑니다.
     *
     * 서버에 여행이 이미 없으면 목적이 달성된 상태이므로 완료로 처리합니다.
     */
    fun deleteTravel() {
        val currentState = _uiState.value
        if (!currentState.isDeleteDialogVisible || currentState.isDeleting || currentState.isDeleted) return

        val travel = currentState.travel ?: return
        loadJob?.cancel()
        _uiState.update { it.copy(isDeleting = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                travelRepository.deleteTravel(travel.id)
                finishDelete(isDeleted = true)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: SessionExpiredException) {
                finishDelete(isDeleted = false)
            } catch (exception: Exception) {
                if (exception is ApiException && exception.statusCode == HTTP_NOT_FOUND) {
                    finishDelete(isDeleted = true)
                } else {
                    finishDelete(isDeleted = false, errorMessage = exception.toTravelDeleteErrorMessage(travel.isLeader))
                }
            }
        }
    }

    /** 확인 창을 닫고 여행 삭제 또는 나가기 결과를 화면 상태에 반영합니다. */
    private fun finishDelete(isDeleted: Boolean, errorMessage: String? = null) {
        _uiState.update {
            it.copy(
                isDeleteDialogVisible = false,
                isDeleting = false,
                isDeleted = isDeleted,
                errorMessage = errorMessage,
            )
        }
    }

    /**
     * Snackbar에 오류를 표시한 뒤 저장된 문구를 제거합니다.
     */
    fun clearErrorMessage() {
        _uiState.update {
            it.copy(errorMessage = null)
        }
    }

    /**
     * 여행 상세를 조회한 뒤 여행에 포함된 야구 경기 상세를 조회합니다.
     *
     * 두 요청이 모두 성공한 경우에만 화면에 여행 일정을 표시합니다.
     */
    private fun requestTravel(travelId: String, preserveCurrentContent: Boolean = false) {
        loadJob?.cancel()

        if (preserveCurrentContent) {
            _uiState.update {
                it.copy(errorMessage = null)
            }
        } else {
            _uiState.update {
                it.copy(
                    travel = null,
                    baseballGame = null,
                    selectedDay = null,
                    isLoading = true,
                    errorMessage = null,
                )
            }
        }

        loadJob = viewModelScope.launch {
            try {
                val travel = travelRepository.getTravel(travelId)
                val baseballGame = travel.baseballGame.id?.let { gameId -> baseballRepository.getGame(gameId) }
                val currentSelectedDay = _uiState.value.selectedDay
                val selectedDay = currentSelectedDay?.takeIf { day ->
                    travel.days.any { travelDay -> travelDay.day == day }
                } ?: travel.days.firstOrNull()?.day

                _uiState.update {
                    it.copy(
                        travel = travel,
                        baseballGame = baseballGame,
                        selectedDay = selectedDay,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: SessionExpiredException) {
                _uiState.update { it.copy(isLoading = false, errorMessage = null) }
            } catch (exception: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = exception.toTravelDetailErrorMessage()) }
            }
        }
    }
}

/** 여행 삭제 또는 나가기 예외를 사용자 안내 문구로 변환합니다. */
private fun Exception.toTravelDeleteErrorMessage(isLeader: Boolean): String =
    when (this) {
        is NetworkConnectionException -> "인터넷 연결을 확인한 후 다시 시도해주세요."
        is NetworkTimeoutException -> "서버 응답이 지연되고 있습니다. 잠시 후 다시 시도해주세요."
        else -> if (isLeader) {
            "여행을 삭제하지 못했습니다. 잠시 후 다시 시도해주세요."
        } else {
            "여행에서 나가지 못했습니다. 잠시 후 다시 시도해주세요."
        }
    }

/**
 * 여행 또는 경기 상세 조회 예외를 사용자 안내 문구로 변환합니다.
 */
private fun Exception.toTravelDetailErrorMessage(): String =
    when (this) {
        is NetworkConnectionException ->
            "인터넷 연결을 확인한 후 다시 시도해주세요."

        is NetworkTimeoutException ->
            "서버 응답이 지연되고 있습니다. 잠시 후 다시 시도해주세요."

        is ApiException,
        is InvalidResponseException,
            -> "여행 정보를 불러오지 못했습니다. 잠시 후 다시 시도해주세요."

        else ->
            "여행 정보를 불러오지 못했습니다. 잠시 후 다시 시도해주세요."
    }
