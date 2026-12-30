package com.manruhomerun.yadanbeopseok.data.repository.impl

import com.manruhomerun.yadanbeopseok.common.InvalidResponseException
import com.manruhomerun.yadanbeopseok.data.mapper.TravelGameInfo
import com.manruhomerun.yadanbeopseok.data.mapper.toTravel
import com.manruhomerun.yadanbeopseok.data.mapper.toTravelCourse
import com.manruhomerun.yadanbeopseok.data.mapper.toTravelCourseAlignRequestDto
import com.manruhomerun.yadanbeopseok.data.mapper.toTravelCourseGenerateRequestDto
import com.manruhomerun.yadanbeopseok.data.mapper.toTravelCreateRequestDto
import com.manruhomerun.yadanbeopseok.data.mapper.toTravelGameInfo
import com.manruhomerun.yadanbeopseok.data.mapper.toTravelListPage
import com.manruhomerun.yadanbeopseok.data.mapper.toTravelTheme
import com.manruhomerun.yadanbeopseok.data.mapper.toTravelUpdateRequestDto
import com.manruhomerun.yadanbeopseok.data.repository.CreateTravelParams
import com.manruhomerun.yadanbeopseok.data.repository.GenerateTravelCourseParams
import com.manruhomerun.yadanbeopseok.data.repository.TravelRepository
import com.manruhomerun.yadanbeopseok.model.KboStadium
import com.manruhomerun.yadanbeopseok.model.Travel
import com.manruhomerun.yadanbeopseok.model.TravelCourse
import com.manruhomerun.yadanbeopseok.model.TravelListPage
import com.manruhomerun.yadanbeopseok.model.TravelStatus
import com.manruhomerun.yadanbeopseok.model.TravelTheme
import com.manruhomerun.yadanbeopseok.network.baseball.api.BaseballApi
import com.manruhomerun.yadanbeopseok.network.common.error.ApiCallExecutor
import com.manruhomerun.yadanbeopseok.network.travel.api.TravelApi
import com.manruhomerun.yadanbeopseok.network.travel.api.TravelQueryStatus
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlin.time.Clock
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

/**
 * 여행 조회, 생성 및 수정에 필요한 데이터를 제공하는 Repository 구현체입니다.
 */
internal class TravelRepositoryImpl @Inject constructor(
    private val travelApi: TravelApi,
    private val baseballApi: BaseballApi,
    private val apiCallExecutor: ApiCallExecutor,
) : TravelRepository {
    /** 경기 ID별로 이미 조회한 경기 정보입니다. */
    private val gamesById = ConcurrentHashMap<Long, TravelGameInfo>()

    /** 구장별로 경기장 여행에 사용할 지난 경기입니다. */
    private val gamesByStadium = ConcurrentHashMap<KboStadium, TravelGameInfo>()

    /** 지정한 상태의 여행 목록 한 페이지를 조회합니다. */
    override suspend fun getTravels(
        status: TravelStatus,
        pageNumber: Int,
        pageSize: Int,
    ): TravelListPage {
        val response = apiCallExecutor.execute {
            travelApi.getTravels(
                status = status.toTravelQueryStatus(),
                pageNumber = pageNumber,
                pageSize = pageSize,
            )
        }

        val games = coroutineScope {
            response.contents.map { travel -> travel.baseballGame.id }.distinct()
                .map { gameId -> async { getGameInfo(gameId) } }
                .awaitAll()
                .associateBy { game -> game.id }
        }

        return response.toTravelListPage(games)
    }

    /**
     * 여행 ID에 해당하는 상세 일정과 방문 인증 상태를 조회합니다.
     */
    override suspend fun getTravel(travelId: String): Travel {
        val response = apiCallExecutor.execute {
            travelApi.getTravel(travelId = travelId)
        }

        val currentDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

        return response.toTravel(
            travelId = travelId,
            currentDate = currentDate,
            game = getGameInfo(response.baseballGame.id),
        )
    }

    /**
     * 여행 만들기에서 선택할 수 있는 여행 테마 목록을 조회합니다.
     */
    override suspend fun getTravelThemes(): List<TravelTheme> {
        val response = apiCallExecutor.execute {
            travelApi.getTravelThemes()
        }

        return response.map { dto ->
            dto.toTravelTheme()
        }
    }

    /**
     * 여행 만들기에서 선택한 조건으로 최초 여행 코스를 생성합니다.
     */
    override suspend fun generateTravelCourse(params: GenerateTravelCourseParams): TravelCourse {
        val stadiumGame = params.stadium?.let { stadium -> findPastGame(stadium) }
        val request = params.toTravelCourseGenerateRequestDto(stadiumGame)

        val response = apiCallExecutor.execute {
            travelApi.generateTravelCourse(request = request)
        }

        return response.toTravelCourse(params.stadium)
    }

    /**
     * 저장 전 여행 코스의 관광지 순서를 거리 기준으로 재정렬합니다.
     */
    override suspend fun alignTravelCourse(
        startDate: LocalDate,
        endDate: LocalDate,
        course: TravelCourse,
    ): TravelCourse {
        val stadium = course.baseballGame.stadium
        val request = course.toTravelCourseAlignRequestDto(
            startDate = startDate,
            endDate = endDate,
            stadiumGame = stadium?.let { findPastGame(it) },
        )

        val response = apiCallExecutor.execute {
            travelApi.alignTravelCourse(request = request)
        }

        return response.toTravelCourse(stadium)
    }

    /**
     * 사용자가 최종 확정한 여행 코스를 서버에 저장합니다.
     */
    override suspend fun createTravel(params: CreateTravelParams) {
        val stadiumGame = params.course.baseballGame.stadium?.let { stadium -> findPastGame(stadium) }
        val request = params.toTravelCreateRequestDto(stadiumGame)

        apiCallExecutor.execute {
            travelApi.createTravel(request = request)
        }
    }

    /**
     * 저장된 여행의 이름, 야구 경기 배치와 일차별 관광지 일정을 수정합니다.
     */
    override suspend fun updateTravel(
        travelId: String,
        name: String,
        course: TravelCourse,
    ) {
        val request = course.toTravelUpdateRequestDto(name = name)

        apiCallExecutor.execute {
            travelApi.updateTravel(
                travelId = travelId,
                request = request,
            )
        }
    }

    /** 방장이면 모든 참여자의 여행을 삭제하고, 동행자이면 본인만 여행에서 나갑니다. */
    override suspend fun deleteTravel(travelId: String) {
        apiCallExecutor.execute { travelApi.deleteTravel(travelId) }
    }

    /** 경기의 날짜와 구장을 조회합니다. 한 번 조회한 경기는 다시 요청하지 않습니다. */
    private suspend fun getGameInfo(gameId: Long): TravelGameInfo =
        gamesById[gameId] ?: apiCallExecutor.execute { baseballApi.getGame(gameId.toString()) }
            .toTravelGameInfo()
            .also { game -> gamesById[gameId] = game }

    /**
     * 구장에서 이미 열린 경기 하나를 찾습니다.
     *
     * 홈 구단의 지난 시즌 일정을 날짜순으로 조회하며, 한 번 찾은 경기는 다시 조회하지 않습니다.
     * 서버가 한 번에 주는 일정의 양과 관계없이 마지막으로 받은 경기의 다음 날부터 이어서 찾습니다.
     */
    private suspend fun findPastGame(stadium: KboStadium): TravelGameInfo {
        gamesByStadium[stadium]?.let { game -> return game }

        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        var baselineDate = PAST_GAME_SEARCH_START_DATE

        while (baselineDate < today) {
            val response = apiCallExecutor.execute {
                baseballApi.getTeamGameSchedule(
                    teamId = stadium.homeTeams.first().serverId,
                    baselineDate = baselineDate.toString(),
                )
            }
            val games = response.contents.map { game -> game.toTravelGameInfo() }
            val pastGame = games.firstOrNull { game -> game.stadiumId == stadium.serverId && game.date < today }

            if (pastGame != null) {
                gamesByStadium[stadium] = pastGame
                return pastGame
            }

            val lastGameDate = games.maxOfOrNull { game -> game.date }
            baselineDate = if (lastGameDate == null) {
                baselineDate.plus(EMPTY_SCHEDULE_SKIP_DAYS, DateTimeUnit.DAY)
            } else {
                maxOf(baselineDate, lastGameDate).plus(1, DateTimeUnit.DAY)
            }
        }

        throw InvalidResponseException(message = "No past game at stadium: ${stadium.serverId}")
    }
}

/** 경기장 여행에 사용할 지난 경기를 찾기 시작하는 날짜입니다. */
private val PAST_GAME_SEARCH_START_DATE = LocalDate(2026, 8, 1)

/** 조회한 기간에 경기가 없을 때 건너뛸 일수입니다. 서버의 최소 조회 기간인 9일과 같습니다. */
private const val EMPTY_SCHEDULE_SKIP_DAYS = 9

private fun TravelStatus.toTravelQueryStatus(): TravelQueryStatus =
    when (this) {
        TravelStatus.UPCOMING -> TravelQueryStatus.PLANNING
        TravelStatus.ACTIVE -> TravelQueryStatus.IN_PROGRESS
        TravelStatus.COMPLETED -> TravelQueryStatus.COMPLETED
    }
