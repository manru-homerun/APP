package com.manruhomerun.yadanbeopseok.model

import kotlinx.datetime.LocalDateTime

/**
 * 앱 내부에서 사용하는 KBO 구단 모델입니다.
 *
 * @property serverId 서버에서 사용하는 구단 ID
 * @property displayName 화면에 표시하는 짧은 구단명
 * @property fullName 화면에 표시하는 전체 구단명
 */
enum class KboTeam(
    val serverId: Long,
    val displayName: String,
    val fullName: String,
) {
    LOTTE(
        serverId = 9L,
        displayName = "롯데",
        fullName = "롯데 자이언츠",
    ),
    KIA(
        serverId = 1L,
        displayName = "KIA",
        fullName = "KIA 타이거즈",
    ),
    SAMSUNG(
        serverId = 7L,
        displayName = "삼성",
        fullName = "삼성 라이온즈",
    ),
    LG(
        serverId = 2L,
        displayName = "LG",
        fullName = "LG 트윈스",
    ),
    DOOSAN(
        serverId = 3L,
        displayName = "두산",
        fullName = "두산 베어스",
    ),
    KIWOOM(
        serverId = 6L,
        displayName = "키움",
        fullName = "키움 히어로즈",
    ),
    SSG(
        serverId = 8L,
        displayName = "SSG",
        fullName = "SSG 랜더스",
    ),
    NC(
        serverId = 10L,
        displayName = "NC",
        fullName = "NC 다이노스",
    ),
    HANWHA(
        serverId = 4L,
        displayName = "한화",
        fullName = "한화 이글스",
    ),
    KT(
        serverId = 5L,
        displayName = "KT",
        fullName = "KT 위즈",
    );

    companion object {
        /**
         * 서버 구단 ID와 일치하는 KBO 구단을 반환합니다.
         */
        fun findByServerId(serverId: Long): KboTeam? =
            entries.firstOrNull { team ->
                team.serverId == serverId
            }
    }
}

/**
 * 경기 없이 여행을 만들 때 고를 수 있는 KBO 구장입니다.
 *
 * @property serverId 서버에서 사용하는 구장 ID
 * @property displayName 화면에 표시하는 구장 이름
 * @property region 구장이 있는 여행 지역
 * @property homeTeams 구장을 홈으로 사용하는 구단 목록
 */
enum class KboStadium(
    val serverId: Long,
    val displayName: String,
    val region: Region,
    val homeTeams: List<KboTeam>,
) {
    JAMSIL(2L, "잠실야구장", Region.SEOUL, listOf(KboTeam.LG, KboTeam.DOOSAN)),
    GOCHEOK(5L, "고척 스카이돔", Region.SEOUL, listOf(KboTeam.KIWOOM)),
    MUNHAK(7L, "인천 SSG 랜더스필드", Region.INCHEON, listOf(KboTeam.SSG)),
    SUWON(4L, "수원 KT 위즈 파크", Region.SUWON, listOf(KboTeam.KT)),
    DAEJEON(3L, "대전 한화생명 볼파크", Region.DAEJEON, listOf(KboTeam.HANWHA)),
    DAEGU(6L, "대구삼성라이온즈파크", Region.DAEGU, listOf(KboTeam.SAMSUNG)),
    GWANGJU(1L, "광주-KIA 챔피언스 필드", Region.GWANGJU, listOf(KboTeam.KIA)),
    SAJIK(8L, "사직야구장", Region.BUSAN, listOf(KboTeam.LOTTE)),
    CHANGWON(9L, "창원 NC 파크", Region.CHANGWON, listOf(KboTeam.NC));

    companion object {
        /** 서버 구장 ID와 일치하는 구장을 반환합니다. */
        fun findByServerId(serverId: Long): KboStadium? =
            entries.firstOrNull { stadium -> stadium.serverId == serverId }
    }
}

/**
 * 경기 일정에서 사용하는 구장 요약 모델입니다.
 */
data class BaseballStadiumSummary(
    val id: String,
    val name: String,
)

/**
 * 경기 상세에서 사용하는 전체 구장 모델입니다.
 */
data class BaseballStadium(
    val id: String,
    val name: String,
    val region: Region,
    val latitude: Double,
    val longitude: Double,
)

/**
 * 구단 또는 구장별 경기 일정에서 사용하는 경기 요약 모델입니다.
 */
data class BaseballGameSummary(
    val id: String,
    val stadium: BaseballStadiumSummary,
    val homeTeam: KboTeam,
    val awayTeam: KboTeam,
    val gameDateTime: LocalDateTime,
)

/**
 * 특정 경기의 상세 정보를 나타내는 앱 내부 모델입니다.
 */
data class BaseballGame(
    val id: String,
    val stadium: BaseballStadium,
    val homeTeam: KboTeam,
    val awayTeam: KboTeam,
    val gameDateTime: LocalDateTime,
    val gameType: BaseballGameType,
    val homeTeamScore: Int? = null,
    val awayTeamScore: Int? = null,
    val isCanceled: Boolean = false,
)

/**
 * 서버에서 제공하는 경기 종류입니다.
 */
enum class BaseballGameType {
    REGULAR,
    EXHIBITION,
    POSTSEASON,
    ALL_STAR,
    UNKNOWN,
}
