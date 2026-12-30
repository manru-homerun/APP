package com.manruhomerun.yadanbeopseok.network.travel.api

import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelCourseAlignRequestDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelCourseGenerateRequestDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelCourseResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelCreateRequestDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelDetailResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelListResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelSpotVerifyRequestDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelSpotVerifyResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelStickerResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelThemeResponseDto
import com.manruhomerun.yadanbeopseok.network.travel.dto.TravelUpdateRequestDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 야단법석 백엔드의 여행 조회, 생성 및 수정 API를 정의합니다.
 *
 * 인증이 필요한 요청에는 AuthInterceptor가 야단법석 Access Token을
 * Authorization 헤더에 자동으로 추가합니다.
 */
interface TravelApi {
    /**
     * 상태를 기준으로 현재 사용자의 여행 목록을 조회합니다.
     *
     * 서버의 여행 상태 Enum과 동일한 [TravelQueryStatus]를 전달합니다.
     */
    @GET("travel")
    suspend fun getTravels(
        @Query("status") status: TravelQueryStatus,
        @Query("pageNumber") pageNumber: Int = 1,
        @Query("pageSize") pageSize: Int = 10,
    ): TravelListResponseDto

    /**
     * 여행 ID에 해당하는 일차별 상세 일정을 조회합니다.
     */
    @GET("travel/{travelId}")
    suspend fun getTravel(@Path("travelId") travelId: String): TravelDetailResponseDto

    /**
     * 여행 만들기에서 선택할 수 있는 여행 테마 목록을 조회합니다.
     */
    @GET("travel/themes")
    suspend fun getTravelThemes(): List<TravelThemeResponseDto>

    /**
     * 선택한 경기, 날짜, 테마, 동행자와 관광지를 바탕으로
     * 최초 여행 코스를 생성합니다.
     */
    @POST("travel/generate")
    suspend fun generateTravelCourse(
        @Body request: TravelCourseGenerateRequestDto,
    ): TravelCourseResponseDto

    /**
     * 경기 배치를 유지하면서 일차별 관광지 순서를 재정렬합니다.
     */
    @POST("travel/align")
    suspend fun alignTravelCourse(
        @Body request: TravelCourseAlignRequestDto,
    ): TravelCourseResponseDto

    /**
     * 생성된 여행 코스를 최종 저장합니다.
     *
     * 성공하면 서버는 204 No Content를 반환하며 응답 Body는 없습니다.
     */
    @POST("travel")
    suspend fun createTravel(
        @Body request: TravelCreateRequestDto,
    )

    /**
     * 저장된 여행의 이름과 일차별 관광지 일정을 수정합니다.
     *
     * 성공하면 서버는 204 No Content를 반환합니다.
     */
    @PUT("travel/{travelId}")
    suspend fun updateTravel(
        @Path("travelId") travelId: String,
        @Body request: TravelUpdateRequestDto,
    )

    /**
     * 방장이면 모든 참여자의 여행을 삭제하고, 동행자이면 본인만 여행에서 나갑니다.
     *
     * 서버는 성공 시 204 No Content를 반환합니다.
     */
    @DELETE("travel/{travelId}")
    suspend fun deleteTravel(@Path("travelId") travelId: String)

    /**
     * 현재 사용자의 위치와 여행 일정상의 배치 정보로 관광지 방문 인증을 요청합니다.
     *
     * 인증 성공 시 현재 사용자가 해당 여행에서 인증한 관광지 수를 직접 반환합니다.
     */
    @POST("travel/{travelId}/spots/{spotId}/verification")
    suspend fun verifyTravelSpot(
        @Path("travelId") travelId: String,
        @Path("spotId") spotId: String,
        @Body request: TravelSpotVerifyRequestDto,
    ): TravelSpotVerifyResponseDto

    /**
     * 특정 여행에서 획득한 스티커팩과 스티커 목록을 조회합니다.
     *
     * 공통 응답 Wrapper 없이 직접 반환하며,
     * 미획득 상태에서는 응답의 stickerPack이 null입니다.
     */
    @GET("travel/{travelId}/stickers")
    suspend fun getTravelStickerPack(@Path("travelId") travelId: String): TravelStickerResponseDto
}

/**
 * 여행 목록 조회 API에서 사용하는 서버 여행 상태입니다.
 */
enum class TravelQueryStatus {
    PLANNING,
    IN_PROGRESS,
    COMPLETED,
}
