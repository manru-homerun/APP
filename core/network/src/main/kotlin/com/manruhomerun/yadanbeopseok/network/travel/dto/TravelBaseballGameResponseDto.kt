package com.manruhomerun.yadanbeopseok.network.travel.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 여행 목록에 포함되는 야구 경기 요약 응답 DTO입니다.
 *
 * 경기 없이 떠나는 여행은 [stadiumId]만 전달받습니다.
 *
 * @property id 야구 경기 고유 식별자
 * @property stadiumId 경기 없이 선택한 구장 ID
 * @property homeTeamId 서버에서 사용하는 홈팀 ID
 * @property awayTeamId 서버에서 사용하는 원정팀 ID
 */
@Serializable
data class TravelBaseballGameResponseDto(
    val id: Long? = null,
    val stadiumId: Long? = null,
    @SerialName("homeTeam")
    val homeTeamId: Long? = null,
    @SerialName("awayTeam")
    val awayTeamId: Long? = null,
)
