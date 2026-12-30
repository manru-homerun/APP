package com.manruhomerun.yadanbeopseok.network.baseball.dto

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.buildJsonObject

/**
 * 특정 경기의 상세 응답 DTO입니다.
 *
 * 경기 종류, 취소 여부, 경기 결과와 여행 생성에 필요한
 * 전체 구장 정보를 포함합니다.
 */
@Serializable
data class BaseballGameResponseDto(
    val gameId: Long,
    val dateTime: String,
    val awayTeam: BaseballTeamResponseDto,
    val homeTeam: BaseballTeamResponseDto,
    val stadium: BaseballStadiumResponseDto,
    val type: String,
    val canceled: Boolean? = null,
    val gameResult: BaseballGameResultResponseDto? = null,
)

/**
 * 구단 또는 구장별 일정에 포함되는 경기 요약 DTO입니다.
 *
 * 경기 일정 카드에 필요한 경기 시간, 구단과 구장 요약 정보를 포함합니다.
 */
@Serializable
data class BaseballGameScheduleItemResponseDto(
    val gameId: Long,
    val dateTime: String,
    val awayTeam: BaseballTeamResponseDto,
    val homeTeam: BaseballTeamResponseDto,
    val stadium: BaseballStadiumSummaryResponseDto,
)

/**
 * 경기 응답에 포함된 구단 정보입니다.
 */
@Serializable
data class BaseballTeamResponseDto(
    val teamId: Long,
    val teamName: String,
    val teamLogo: String? = null,
)

/**
 * 경기 상세 응답에 포함된 전체 구장 정보입니다.
 *
 * 현재 Mapper는 regionCode를 Region.legalDongCode와 대응하는
 * 5자리 법정동 코드 문자열로 해석합니다. 예: 서울은 "11000"입니다.
 */
@Serializable
data class BaseballStadiumResponseDto(
    val stadiumId: Long,
    val stadiumName: String,
    val regionCode: String,
    val latitude: Double,
    val longitude: Double,
)

/**
 * 경기 일정 응답에 포함된 구장 요약 정보입니다.
 */
@Serializable
data class BaseballStadiumSummaryResponseDto(
    val stadiumId: Long,
    val stadiumName: String,
)

/**
 * 종료된 경기의 최종 점수입니다.
 *
 * 경기 예정 상태에서는 상세 응답의 gameResult가 null입니다.
 */
@Serializable
data class BaseballGameResultResponseDto(
    val awayTeamScore: Int,
    val homeTeamScore: Int,
)

/**
 * 구단 또는 구장별 기준일 이후 경기 일정 응답입니다.
 *
 * 서버 버전에 따라 contents를 가진 객체 또는 경기 배열로 반환되며 두 형식을 모두 읽습니다.
 */
@OptIn(ExperimentalSerializationApi::class)
@KeepGeneratedSerializer
@Serializable(with = BaseballGameScheduleResponseSerializer::class)
data class BaseballGameScheduleResponseDto(val contents: List<BaseballGameScheduleItemResponseDto>)

/** 경기 배열로 받은 일정을 contents를 가진 객체 형식으로 맞춥니다. */
internal object BaseballGameScheduleResponseSerializer :
    JsonTransformingSerializer<BaseballGameScheduleResponseDto>(BaseballGameScheduleResponseDto.generatedSerializer()) {
    override fun transformDeserialize(element: JsonElement): JsonElement =
        if (element is JsonArray) buildJsonObject { put("contents", element) } else element
}
