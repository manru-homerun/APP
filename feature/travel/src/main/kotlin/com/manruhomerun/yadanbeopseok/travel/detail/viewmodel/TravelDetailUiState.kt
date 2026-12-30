package com.manruhomerun.yadanbeopseok.travel.detail.viewmodel

import com.manruhomerun.yadanbeopseok.model.BaseballGame
import com.manruhomerun.yadanbeopseok.model.Travel
import com.manruhomerun.yadanbeopseok.model.TravelDay
import com.manruhomerun.yadanbeopseok.model.TravelStatus

/**
 * 여행 상세 화면에서 사용하는 UI 상태입니다.
 *
 * 조회한 여행과 야구 경기 정보, 현재 선택한 일차 및
 * 화면의 로딩과 오류 상태를 관리합니다.
 */
data class TravelDetailUiState(
    /** 서버에서 조회한 여행 상세 정보입니다. */
    val travel: Travel? = null,

    /** 여행 일정에 포함된 야구 경기의 상세 정보입니다. */
    val baseballGame: BaseballGame? = null,

    /** 현재 화면에 표시할 여행 일차입니다. */
    val selectedDay: Int? = null,

    /** 여행 상세 정보를 불러오는 중인지 나타냅니다. */
    val isLoading: Boolean = true,

    /** 사용자에게 안내할 오류 메시지입니다. */
    val errorMessage: String? = null,

    /** 여행 삭제 또는 나가기 확인 창을 표시하는지 나타냅니다. */
    val isDeleteDialogVisible: Boolean = false,

    /** 여행 삭제 또는 나가기를 처리하는 중인지 나타냅니다. */
    val isDeleting: Boolean = false,

    /** 여행 삭제 또는 나가기가 끝나 홈으로 이동해야 하는지 나타냅니다. */
    val isDeleted: Boolean = false,
) {
    /** 여행 일정과 경기 또는 구장 정보를 표시할 수 있는 상태입니다. */
    val hasContent: Boolean
        get() = travel != null && (baseballGame != null || travel.baseballGame.stadium != null)

    /** 예정되었거나 진행 중인 여행만 삭제하거나 나갈 수 있습니다. */
    val canDelete: Boolean
        get() = hasContent && travel?.status != TravelStatus.COMPLETED

    /** 여행에 포함된 일차 번호 목록입니다. */
    val dayNumbers: List<Int>
        get() = travel?.days?.map { travelDay -> travelDay.day }.orEmpty()

    /** 현재 선택된 일차의 일정입니다. */
    val selectedTravelDay: TravelDay?
        get() = travel?.days?.firstOrNull { travelDay ->
            travelDay.day == selectedDay
        }

    /** 화면에 표시할 수 있는 여행 상세 정보가 있는지 나타냅니다. */
    val hasTravel: Boolean
        get() = travel != null
}
