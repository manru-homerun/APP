package com.manruhomerun.yadanbeopseok.data.mapper

import com.manruhomerun.yadanbeopseok.common.InvalidResponseException
import com.manruhomerun.yadanbeopseok.data.repository.CreateTravelParams
import com.manruhomerun.yadanbeopseok.data.repository.GenerateTravelCourseParams
import com.manruhomerun.yadanbeopseok.model.KboStadium
import com.manruhomerun.yadanbeopseok.model.KboTeam
import com.manruhomerun.yadanbeopseok.model.Region
import com.manruhomerun.yadanbeopseok.model.Travel
import com.manruhomerun.yadanbeopseok.model.TravelBaseballGame
import com.manruhomerun.yadanbeopseok.model.TravelCompanionCondition
import com.manruhomerun.yadanbeopseok.model.TravelCourse
import com.manruhomerun.yadanbeopseok.model.TravelDay
import com.manruhomerun.yadanbeopseok.model.TravelListPage
import com.manruhomerun.yadanbeopseok.model.TravelPlace
import com.manruhomerun.yadanbeopseok.model.TravelSpot
import com.manruhomerun.yadanbeopseok.model.TravelStatus
import com.manruhomerun.yadanbeopseok.model.TravelSummary
import com.manruhomerun.yadanbeopseok.model.TravelTheme
import com.manruhomerun.yadanbeopseok.model.TravelVerificationResult
import com.manruhomerun.yadanbeopseok.network.baseball.dto.BaseballGameResponseDto
import com.manruhomerun.yadanbeopseok.network.baseball.dto.BaseballGameScheduleItemResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelBaseballGameRequestDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelCourseAlignRequestDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelCourseBaseballGameResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelCourseGenerateRequestDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelCourseResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelCreateRequestDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelDetailResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelListResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelScheduleDayRequestDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelSpotVerifyResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelThemeResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelUpdateRequestDto
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

/**
 * 경기장 여행을 구분하는 데 필요한 경기의 번호, 날짜와 구장입니다.
 *
 * 서버는 경기 없는 여행을 지원하지 않으므로 경기장 여행은 그 구장의 지난 경기로 저장합니다.
 * 따라서 경기 날짜가 여행 기간 밖이면 경기장 여행입니다.
 */
internal data class TravelGameInfo(
    val id: Long,
    val date: LocalDate,
    val stadiumId: Long,
)

/** 경기 상세 응답에서 경기장 여행 구분에 필요한 정보만 꺼냅니다. */
internal fun BaseballGameResponseDto.toTravelGameInfo() =
    TravelGameInfo(id = gameId, date = dateTime.take(10).toLocalDate("dateTime"), stadiumId = stadium.stadiumId)

/** 경기 일정 응답에서 경기장 여행 구분에 필요한 정보만 꺼냅니다. */
internal fun BaseballGameScheduleItemResponseDto.toTravelGameInfo() =
    TravelGameInfo(id = gameId, date = dateTime.take(10).toLocalDate("dateTime"), stadiumId = stadium.stadiumId)

/**
 * 여행 목록 API 응답을 앱 내부 페이지 모델로 변환합니다.
 *
 * @param games 목록에 포함된 경기 정보. 경기 ID로 찾습니다.
 */
internal fun TravelListResponseDto.toTravelListPage(games: Map<Long, TravelGameInfo>): TravelListPage =
    TravelListPage(
        travels = contents.map { response -> response.toTravelSummary(games.getValue(response.baseballGame.id)) },
        pageNumber = pageNumber,
        pageSize = pageSize,
        totalElements = totalElements,
        totalPages = totalPages,
    )

/**
 * 여행 테마 응답 DTO를 앱 내부 여행 테마 모델로 변환합니다.
 */
internal fun TravelThemeResponseDto.toTravelTheme(): TravelTheme =
    TravelTheme(
        id = id.toString(),
        name = name,
    )

/**
 * 여행 코스 생성 응답을 저장 전 여행 코스 모델로 변환합니다.
 *
 * 서버가 반환한 관광지 배열 순서를 각 일차의 방문 순서로 사용합니다.
 * 생성 직후에는 방문 인증 정보가 없으므로 [TravelPlace]의 기본값을 사용합니다.
 *
 * @param stadium 경기 없이 선택한 구장. 경기 여행이면 null
 */
internal fun TravelCourseResponseDto.toTravelCourse(stadium: KboStadium?): TravelCourse =
    TravelCourse(
        baseballGame = baseballGame.toTravelBaseballGame(stadium),
        days = days.map { dayResponse ->
            TravelDay(
                day = dayResponse.day,
                places = dayResponse.spots.mapIndexed { index, spotResponse ->
                    TravelPlace(
                        spot = spotResponse.toTravelSpot(),
                        order = index + 1,
                    )
                },
            )
        },
    )

/** 경기 직전 관광지 번호를 앱의 삽입 위치로 바꾸고, 경기장 여행은 지난 경기 대신 구장을 1일차에 연결합니다. */
private fun TravelCourseBaseballGameResponseDto.toTravelBaseballGame(stadium: KboStadium?) = TravelBaseballGame(
    id = if (stadium == null) id.toString() else null,
    day = if (stadium == null) day else 1,
    baseballGameAfterIdx = baseballGameAfterIdx + 1,
    stadium = stadium,
)

/** 서버 구장 ID를 앱 구장으로 바꾸고, 모르는 값이면 잘못된 응답으로 처리합니다. */
private fun Long.toKboStadium(): KboStadium =
    KboStadium.findByServerId(this) ?: throw InvalidResponseException(message = "Unknown stadiumId: $this")

/**
 * 앱 내부의 여행 코스 생성 조건을 서버 요청 DTO로 변환합니다.
 *
 * 동행 조건은 서버 계약에 맞춰 CHILD, ELDERLY, WHEELCHAIR 문자열로 전달합니다.
 *
 * @param stadiumGame 경기장 여행에 사용할 지난 경기. 경기 여행이면 null
 */
internal fun GenerateTravelCourseParams.toTravelCourseGenerateRequestDto(stadiumGame: TravelGameInfo?) =
    TravelCourseGenerateRequestDto(
        startDate = (stadiumGame?.date ?: startDate).toString(),
        endDate = resolveCourseEndDate(startDate, endDate, stadiumGame).toString(),
        baseballGameId = resolveGameId(baseballGameId, stadiumGame),
        regionCode = region.legalDongCode,
        friends = friendIds,
        companionConditions = companionConditions.map { condition -> condition.toRequestValue() },
        theme = themeId.toRequestId("themeId"),
        travelSpotIdList = travelSpotIds,
    )

/**
 * 코스 생성과 재정렬에 보낼 종료일을 계산합니다.
 *
 * 서버는 시작일과 경기 날짜로 경기 일차를 계산합니다. 경기장 여행은 시작일을 지난 경기 날짜로 보내
 * 구장이 1일차에 배치되게 하고, 종료일은 실제 여행과 일수가 같도록 맞춥니다.
 */
private fun resolveCourseEndDate(startDate: LocalDate, endDate: LocalDate, stadiumGame: TravelGameInfo?): LocalDate =
    stadiumGame?.date?.plus(startDate.daysUntil(endDate), DateTimeUnit.DAY) ?: endDate

/** 경기장 여행이면 지난 경기 번호를, 경기 여행이면 선택한 경기 번호를 반환합니다. */
private fun resolveGameId(gameId: String?, stadiumGame: TravelGameInfo?): Long =
    stadiumGame?.id ?: requireNotNull(gameId) { "baseballGameId is required." }.toRequestId("baseballGameId")

/**
 * 저장 전 여행 코스를 서버의 일정 재정렬 요청 DTO로 변환합니다.
 *
 * @param stadiumGame 경기장 여행에 사용할 지난 경기. 경기 여행이면 null
 */
internal fun TravelCourse.toTravelCourseAlignRequestDto(
    startDate: LocalDate,
    endDate: LocalDate,
    stadiumGame: TravelGameInfo?,
) =
    TravelCourseAlignRequestDto(
        startDate = (stadiumGame?.date ?: startDate).toString(),
        endDate = resolveCourseEndDate(startDate, endDate, stadiumGame).toString(),
        baseballGame = baseballGame.toTravelBaseballGameRequestDto(stadiumGame),
        schedule = days.toTravelScheduleDayRequestDtos(),
    )

/**
 * 앱 내부의 최종 여행 정보를 서버 저장 요청 DTO로 변환합니다.
 *
 * 일차와 관광지 순서는 각 모델의 day와 order 값을 기준으로 정렬합니다.
 * 경기장 여행도 날짜는 실제 여행 날짜를 보냅니다.
 *
 * @param stadiumGame 경기장 여행에 사용할 지난 경기. 경기 여행이면 null
 */
internal fun CreateTravelParams.toTravelCreateRequestDto(stadiumGame: TravelGameInfo?) =
    TravelCreateRequestDto(
        startDate = startDate.toString(),
        endDate = endDate.toString(),
        baseballGame = course.baseballGame.toTravelBaseballGameRequestDto(stadiumGame),
        name = name,
        regionCode = region.legalDongCode,
        friends = friendIds,
        theme = themeId.toRequestId("themeId"),
        schedule = course.days.toTravelScheduleDayRequestDtos(),
    )

/**
 * 수정할 여행 이름, 경기 위치와 일차별 관광지 일정을 요청 DTO로 변환합니다.
 */
internal fun TravelCourse.toTravelUpdateRequestDto(name: String) =
    TravelUpdateRequestDto(
        name = name,
        baseballGameAfterIdx = baseballGame.baseballGameAfterIdx - 1,
        schedule = days.toTravelScheduleDayRequestDtos(),
    )

/**
 * 앱 내부 야구 경기 배치 정보를 서버 요청 DTO로 변환합니다.
 */
private fun TravelBaseballGame.toTravelBaseballGameRequestDto(stadiumGame: TravelGameInfo?) =
    TravelBaseballGameRequestDto(
        id = resolveGameId(id, stadiumGame),
        baseballGameAfterIdx = baseballGameAfterIdx - 1,
    )

/**
 * 일차와 관광지 방문 순서를 정렬하여 서버 일정 요청 목록으로 변환합니다.
 */
private fun List<TravelDay>.toTravelScheduleDayRequestDtos() =
    sortedBy { travelDay -> travelDay.day }
        .map { travelDay ->
            TravelScheduleDayRequestDto(
                day = travelDay.day,
                travelSpotIdList = travelDay.places
                    .sortedBy { place -> place.order }
                    .map { place -> place.spot.id },
            )
        }

/**
 * 여행 상세 응답을 앱 내부 여행 모델로 변환합니다.
 *
 * @param travelId 상세 조회에 사용한 여행 ID
 * @param currentDate 여행 상태를 계산할 기준 날짜
 * @param game 여행에 저장된 경기의 날짜와 구장 정보
 */
internal fun TravelDetailResponseDto.toTravel(
    travelId: String,
    currentDate: LocalDate,
    game: TravelGameInfo,
): Travel {
    val parsedStartDate = startDate.toLocalDate("from")
    val parsedEndDate = endDate.toLocalDate("to")

    if (parsedEndDate < parsedStartDate) {
        throw InvalidResponseException(
            message = "Travel end date is earlier than start date.",
        )
    }

    val travelRegion = regionCode.toRegion()

    // 서버는 관광지가 없는 일차를 응답에서 제외하므로 여행 기간에 맞춰 빈 일차를 채웁니다.
    val spotsByDay = days.associate { dayResponse -> dayResponse.day to dayResponse.travelSpotList }
    val totalDayCount = parsedStartDate.daysUntil(parsedEndDate) + 1

    val travelDays = (1..totalDayCount).map { day ->
        TravelDay(
            day = day,
            places = spotsByDay[day].orEmpty().mapIndexed { index, spotResponse ->
                TravelPlace(
                    spot = TravelSpot(
                        id = spotResponse.id,
                        name = spotResponse.name,
                        region = travelRegion,
                        category = spotResponse.category.toTravelSpotCategory(),
                        imageUrl = spotResponse.image,
                    ),
                    order = index + 1,
                    isVerified = spotResponse.isVerified,
                )
            },
        )
    }

    val totalSpotsCount = travelDays.sumOf { travelDay -> travelDay.places.size }
    val normalizedVerifiedSpotsCount = verifiedSpotsCount.toValidatedCount("vertifiedSpotsCnt")

    validateSpotCounts(
        spotsCount = totalSpotsCount,
        verifiedSpotsCount = normalizedVerifiedSpotsCount,
    )

    return Travel(
        id = travelId,
        startDate = parsedStartDate,
        endDate = parsedEndDate,
        baseballGame = baseballGame.toTravelBaseballGame(game.findStadium(parsedStartDate, parsedEndDate)),
        name = name,
        region = travelRegion,
        friends = friends,
        isLeader = isLeader,
        themeId = themeId.toString(),
        verifiedSpotsCount = normalizedVerifiedSpotsCount,
        days = travelDays,
        status = resolveTravelStatus(
            startDate = parsedStartDate,
            endDate = parsedEndDate,
            currentDate = currentDate,
        ),
    )
}

/** 경기 날짜가 여행 기간 밖이면 경기장 여행이므로 구장을 반환하고, 경기 여행이면 null을 반환합니다. */
private fun TravelGameInfo.findStadium(startDate: LocalDate, endDate: LocalDate): KboStadium? =
    if (date in startDate..endDate) null else stadiumId.toKboStadium()

/**
 * 여행 목록의 개별 응답을 앱 내부 여행 요약 모델로 변환합니다.
 */
private fun TravelResponseDto.toTravelSummary(game: TravelGameInfo): TravelSummary {
    val parsedStartDate = startDate.toLocalDate("from")
    val parsedEndDate = endDate.toLocalDate("to")

    if (parsedEndDate < parsedStartDate) {
        throw InvalidResponseException(
            message = "Travel end date is earlier than start date.",
        )
    }

    val normalizedVerifiedSpotsCount = verifiedSpotsCount.toValidatedCount("vertifiedSpotsCnt")

    validateSpotCounts(
        spotsCount = spotsCount,
        verifiedSpotsCount = normalizedVerifiedSpotsCount,
    )

    val stadium = game.findStadium(parsedStartDate, parsedEndDate)

    return TravelSummary(
        id = id,
        name = name,
        startDate = parsedStartDate,
        endDate = parsedEndDate,
        baseballGameId = if (stadium == null) baseballGame.id.toString() else null,
        homeTeam = if (stadium == null) baseballGame.homeTeamId.toKboTeam("homeTeamId") else null,
        awayTeam = if (stadium == null) baseballGame.awayTeamId.toKboTeam("awayTeamId") else null,
        region = regionCode.toRegion(),
        isLeader = isLeader,
        spotsCount = spotsCount,
        verifiedSpotsCount = normalizedVerifiedSpotsCount,
        hasSticker = hasSticker,
        stadium = stadium,
    )
}

/**
 * 전체 장소 수와 방문 인증 수의 정합성을 검증합니다.
 */
private fun validateSpotCounts(spotsCount: Int, verifiedSpotsCount: Int) {
    val hasInvalidCount =
        spotsCount < 0 ||
            verifiedSpotsCount < 0 ||
            verifiedSpotsCount > spotsCount

    if (hasInvalidCount) {
        throw InvalidResponseException(
            message = "Invalid travel spot counts.",
        )
    }
}

/**
 * 서버의 Long 개수를 앱 내부 Int 개수로 안전하게 변환합니다.
 */
private fun Long.toValidatedCount(fieldName: String): Int {
    if (this !in 0L..Int.MAX_VALUE.toLong()) {
        throw InvalidResponseException(
            message = "Invalid $fieldName.",
        )
    }

    return toInt()
}

/**
 * 여행 기간과 기준 날짜를 사용해 여행 상태를 계산합니다.
 */
private fun resolveTravelStatus(
    startDate: LocalDate,
    endDate: LocalDate,
    currentDate: LocalDate,
): TravelStatus = when {
    currentDate < startDate -> TravelStatus.UPCOMING
    currentDate > endDate -> TravelStatus.COMPLETED
    else -> TravelStatus.ACTIVE
}

/**
 * 서버의 날짜 문자열을 앱의 LocalDate로 변환합니다.
 */
private fun String.toLocalDate(
    fieldName: String,
): LocalDate = try {
    LocalDate.parse(this)
} catch (exception: IllegalArgumentException) {
    throw InvalidResponseException(
        message = "Invalid $fieldName date.",
        cause = exception,
    )
}

/**
 * 서버의 KBO 구단 ID를 앱의 KBO 구단으로 변환합니다.
 */
internal fun Long?.toKboTeam(fieldName: String): KboTeam =
    this?.let(KboTeam::findByServerId)
        ?: throw InvalidResponseException(
            message = "Unsupported $fieldName: $this",
        )

/**
 * 서버의 시도 코드를 앱의 야구 여행 지역으로 변환합니다.
 */
private fun String.toRegion(): Region =
    Region.findByLegalDongCode(this)
        ?: throw InvalidResponseException(
            message = "Unsupported travel region code: $this",
        )

/**
 * 앱 내부의 문자열 ID를 서버 요청에서 사용하는 숫자 ID로 변환합니다.
 */
internal fun String.toRequestId(fieldName: String): Long {
    return toLongOrNull() ?: throw IllegalArgumentException("$fieldName must be numeric.")
}

/** 앱의 동행 조건을 서버 요청 Enum 이름으로 변환합니다. */
internal fun TravelCompanionCondition.toRequestValue(): String = when (this) {
    TravelCompanionCondition.CHILD -> "CHILD"
    TravelCompanionCondition.SENIOR -> "ELDERLY"
    TravelCompanionCondition.WHEELCHAIR -> "WHEELCHAIR"
}

/**
 * 관광지 방문 인증 응답을 앱 내부 인증 결과로 변환합니다.
 */
internal fun TravelSpotVerifyResponseDto.toTravelVerificationResult(): TravelVerificationResult =
    TravelVerificationResult(
        totalVerifiedSpotsCount = totalVerifiedSpotsCount.toValidatedCount(
            fieldName = "totalVerifiedSpotsCnt",
        ),
    )
