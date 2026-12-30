package com.manruhomerun.yadanbeopseok.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.manruhomerun.yadanbeopseok.designsystem.component.YadanStatusChip
import com.manruhomerun.yadanbeopseok.designsystem.component.YadanStatusChipStyle
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanBackground
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanOnPrimary
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanPrimaryGradient
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanPrimaryInk
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanSurface
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanTextMuted
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanTypography
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanbeopseokTheme
import com.manruhomerun.yadanbeopseok.model.KboStadium
import com.manruhomerun.yadanbeopseok.model.KboTeam
import com.manruhomerun.yadanbeopseok.model.Region
import com.manruhomerun.yadanbeopseok.model.STICKER_REQUIRED_VERIFIED_SPOT_COUNT
import com.manruhomerun.yadanbeopseok.model.TravelSummary
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/** 홈 여행 카드와 동일한 크기를 적용할 때 사용하는 기본값입니다. */
object YadanTravelCardDefaults {
    val Height = 264.dp

    /**
     * 빈 카드와 여행 카드에 같은 높이를 배정하기 위한 비대화형 측정 슬롯입니다.
     * 참조 문구와 실제 공통 컴포넌트를 측정만 하고 배치하지 않으며, 여행 모델을 만들지 않습니다.
     */
    @Composable
    fun HeightReference(travels: List<TravelSummary>, currentDate: LocalDate) {
        val textMeasurer = rememberTextMeasurer()
        val widestTeam = KboTeam.entries.maxBy { team ->
            textMeasurer.measure(team.displayName, YadanTypography.labelMedium.copy(fontWeight = FontWeight.ExtraBold)).size.width
        }

        Layout(
            modifier = Modifier.fillMaxWidth().padding(TRAVEL_CARD_CONTENT_PADDING),
            content = {
                Layout(content = {
                    YadanTravelCardHeader("여행 중 · DAY 3/3", YadanStatusChipStyle.LIVE, false, measurementOnly = true)
                    Region.entries.forEach { region ->
                        YadanTravelCardHeader("여행 예정 · ${region.displayName} 원정", YadanStatusChipStyle.PRIMARY, false)
                    }
                    travels.forEach { travel ->
                        val dayCount = travel.totalDayCount()
                        val visuals = travel.statusVisuals(currentDate, travel.currentDay(currentDate, dayCount), dayCount)
                        YadanTravelCardHeader(visuals.text, visuals.style, false, measurementOnly = true)
                    }
                }) { measurables, constraints ->
                    val headers = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
                    layout(constraints.maxWidth, headers.maxOf { it.height }) {}
                }
                YadanTravelCardTitle("")
                Layout(content = {
                    YadanTravelDate("12.31(일)~12.31(일)")
                    travels.forEach { YadanTravelDate(it.dateText()) }
                }) { measurables, constraints ->
                    val dates = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
                    layout(constraints.maxWidth, dates.maxOf { it.height }) {}
                }
                Layout(content = {
                    YadanTravelCardMatchup(widestTeam, widestTeam)
                    travels.mapNotNull { it.stadium }.distinct().forEach { YadanTravelCardStadium(it) }
                }) { measurables, constraints ->
                    val places = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
                    layout(constraints.maxWidth, places.maxOf { it.height }) {}
                }
                YadanTravelProgress(
                    verifiedPlaceCount = STICKER_REQUIRED_VERIFIED_SPOT_COUNT,
                    totalPlaceCount = STICKER_REQUIRED_VERIFIED_SPOT_COUNT,
                    style = YadanTravelProgressStyle.ON_DARK,
                )
                YadanTravelScheduleButton(onClick = {}, enabled = false)
            },
        ) { measurables, constraints ->
            val sizes = measurables.map { it.measure(Constraints.fixedWidth(constraints.maxWidth)) }
            val requiredHeight = sizes[0].height + sizes[1].height + sizes[3].height + sizes[5].height +
                maxOf(sizes[2].height, sizes[4].height) + TRAVEL_CARD_MINIMUM_GAP.roundToPx() * 4
            layout(constraints.maxWidth, requiredHeight) {}
        }
    }
}

private val TRAVEL_CARD_CONTENT_PADDING = 16.dp
private val TRAVEL_CARD_TITLE_MIN_FONT_SIZE = 14.sp
private val TRAVEL_CARD_PLACE_HEIGHT = 46.dp
private val TRAVEL_CARD_MINIMUM_GAP = 6.dp
private val TRAVEL_CARD_TITLE_STYLE = YadanTypography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, lineHeight = 1.25.em)

/**
 * 홈 화면에서 진행 중이거나 예정된 여행을 보여주는 카드입니다.
 *
 * 여행 목록 API의 요약 모델만 사용하며, 날짜를 기준으로 여행 중과
 * 여행 예정 상태를 구분합니다.
 *
 * @param travel 표시할 여행 요약 정보입니다.
 * @param currentDate D-day와 현재 여행 일차를 계산할 기준 날짜입니다.
 * @param onClick 일정 보기 버튼을 눌렀을 때 실행할 작업입니다.
 * @param modifier 카드의 크기와 배치를 지정할 Modifier입니다.
 * @param enabled 일정 보기 버튼의 활성화 여부입니다.
 */
@Composable
fun YadanTravelCard(
    travel: TravelSummary,
    currentDate: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val totalDayCount = travel.totalDayCount()
    val isActive = travel.isActive(currentDate)
    val currentDay =
        travel.currentDay(
            currentDate = currentDate,
            totalDayCount = totalDayCount,
        )
    val statusVisuals =
        travel.statusVisuals(
            currentDate = currentDate,
            currentDay = currentDay,
            totalDayCount = totalDayCount,
        )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = YadanTravelCardDefaults.Height),
        shape = MaterialTheme.shapes.large,
        colors =
            CardDefaults.cardColors(
                containerColor = Color.Transparent,
            ),
        elevation =
            CardDefaults.cardElevation(
                defaultElevation = 6.dp,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(YadanPrimaryGradient),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(TRAVEL_CARD_CONTENT_PADDING),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                YadanTravelCardHeader(
                    statusText = statusVisuals.text,
                    statusStyle = statusVisuals.style,
                    isLeader = travel.isLeader,
                )

                YadanTravelCardTitle(travel.name)

                if (!isActive) {
                    YadanTravelDate(
                        dateText = travel.dateText(),
                    )
                }

                val stadium = travel.stadium
                val homeTeam = travel.homeTeam
                val awayTeam = travel.awayTeam

                if (stadium != null) {
                    YadanTravelCardStadium(stadium)
                } else if (homeTeam != null && awayTeam != null) {
                    YadanTravelCardMatchup(homeTeam, awayTeam)
                }

                if (isActive) {
                    YadanTravelProgress(
                        verifiedPlaceCount = travel.verifiedSpotsCount,
                        totalPlaceCount = STICKER_REQUIRED_VERIFIED_SPOT_COUNT,
                        style = YadanTravelProgressStyle.ON_DARK,
                    )
                }

                YadanTravelScheduleButton(
                    onClick = onClick,
                    enabled = enabled,
                )
            }
        }
    }
}

/** 여행 상태와 현재 사용자의 참여 역할을 표시합니다. */
@Composable
private fun YadanTravelCardHeader(
    statusText: String,
    statusStyle: YadanStatusChipStyle,
    isLeader: Boolean,
    measurementOnly: Boolean = false,
) {
    // 배치하지 않는 측정 슬롯에서는 LIVE 칩의 무한 애니메이션을 실행하지 않습니다.
    val staticLiveMeasurement = measurementOnly && statusStyle == YadanStatusChipStyle.LIVE
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(TRAVEL_CARD_MINIMUM_GAP),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        YadanStatusChip(
            text = statusText,
            style = if (staticLiveMeasurement) YadanStatusChipStyle.PRIMARY else statusStyle,
            onDark = true,
            leadingIcon = if (staticLiveMeasurement) {
                { Icon(imageVector = Icons.Default.Star, contentDescription = null) }
            } else {
                null
            },
        )

        YadanStatusChip(
            text = if (isLeader) "방장" else "동행자",
            style =
                if (isLeader) {
                    YadanStatusChipStyle.HOST
                } else {
                    YadanStatusChipStyle.GUEST
                },
            onDark = true,
            leadingIcon = {
                Icon(
                    imageVector =
                        if (isLeader) {
                            Icons.Default.Star
                        } else {
                            Icons.Default.Lock
                        },
                    contentDescription = null,
                )
            },
        )
    }
}

/** 실제 카드와 높이 측정에서 같은 대진 컴포넌트와 패딩을 사용합니다. */
@Composable
private fun YadanTravelCardMatchup(homeTeam: KboTeam, awayTeam: KboTeam) {
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = TRAVEL_CARD_PLACE_HEIGHT),
        shape = MaterialTheme.shapes.medium,
        color = Color.Black.copy(alpha = 0.16f),
        border = BorderStroke(1.5.dp, YadanOnPrimary.copy(alpha = 0.14f)),
    ) {
        YadanGameMatchup(
            homeTeam = homeTeam,
            awayTeam = awayTeam,
            style = YadanGameMatchupStyle.ON_DARK,
            showHomeIndicator = false,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

/** 제목 칸은 가장 작은 글자 두 줄 높이로 같게 유지하고, 긴 이름은 글자를 줄여 최대 두 줄로 표시합니다. */
@Composable
private fun YadanTravelCardTitle(name: String) {
    // 줄 높이 1.25배인 두 줄에 여유 1dp를 더해, 글꼴을 키워도 두 줄이 모두 들어갑니다.
    val titleHeight = with(LocalDensity.current) { TRAVEL_CARD_TITLE_MIN_FONT_SIZE.toDp() * 2.5f + 1.dp }

    Box(modifier = Modifier.fillMaxWidth().height(titleHeight), contentAlignment = Alignment.CenterStart) {
        Text(
            text = name,
            style = TRAVEL_CARD_TITLE_STYLE,
            color = YadanOnPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = TRAVEL_CARD_TITLE_MIN_FONT_SIZE, maxFontSize = 24.sp, stepSize = 0.5.sp),
        )
    }
}

/** 경기 없이 떠나는 여행의 홈구단 로고와 구장 이름을 표시합니다. */
@Composable
private fun YadanTravelCardStadium(stadium: KboStadium) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = TRAVEL_CARD_PLACE_HEIGHT),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        stadium.homeTeams.forEach { team ->
            Box(
                modifier = Modifier.size(TRAVEL_CARD_PLACE_HEIGHT).background(YadanOnPrimary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                YadanTeamLogo(team = team, contentDescription = null, size = 32.dp)
            }
        }

        Text(
            text = stadium.displayName,
            modifier = Modifier.padding(start = 6.dp),
            style = YadanTypography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = YadanOnPrimary,
        )
    }
}

/** 여행 시작일과 종료일을 표시합니다. */
@Composable
private fun YadanTravelDate(
    dateText: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.DateRange,
            contentDescription = null,
            modifier = Modifier.size(17.dp),
            tint = YadanOnPrimary.copy(alpha = 0.82f),
        )

        Text(
            text = dateText,
            style =
                YadanTypography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                ),
            color = YadanOnPrimary.copy(alpha = 0.88f),
        )
    }
}

/** 여행 상세 일정으로 이동하는 카드 내부 버튼입니다. */
@Composable
private fun YadanTravelScheduleButton(
    onClick: () -> Unit,
    enabled: Boolean,
) {
    Button(
        onClick = onClick,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = YadanSurface,
                contentColor = YadanPrimaryInk,
                disabledContainerColor = YadanSurface.copy(alpha = 0.55f),
                disabledContentColor = YadanPrimaryInk.copy(alpha = 0.55f),
            ),
        elevation = null,
        contentPadding =
            PaddingValues(
                horizontal = 16.dp,
                vertical = 0.dp,
            ),
    ) {
        Text(
            text = "일정 보기",
            modifier = Modifier.weight(1f, fill = false),
            textAlign = TextAlign.Center,
            style =
                YadanTypography.bodyMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                ),
        )

        Spacer(modifier = Modifier.width(6.dp))

        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** 여행 시작일과 종료일을 기준으로 전체 여행 일수를 계산합니다. */
private fun TravelSummary.totalDayCount(): Int =
    (endDate.toEpochDays() - startDate.toEpochDays() + 1L)
        .coerceAtLeast(1L)
        .coerceAtMost(Int.MAX_VALUE.toLong())
        .toInt()

/** 기준 날짜가 여행 기간에 포함되는지 확인합니다. */
private fun TravelSummary.isActive(
    currentDate: LocalDate,
): Boolean =
    currentDate >= startDate &&
        currentDate <= endDate

/** 여행 중인 경우 기준 날짜가 몇 일차인지 계산합니다. */
private fun TravelSummary.currentDay(
    currentDate: LocalDate,
    totalDayCount: Int,
): Int =
    (currentDate.toEpochDays() - startDate.toEpochDays() + 1L)
        .coerceIn(
            minimumValue = 1L,
            maximumValue = totalDayCount.toLong(),
        )
        .toInt()

/** 기준 날짜를 사용해 여행 중 또는 여행 예정 칩 정보를 생성합니다. */
private fun TravelSummary.statusVisuals(
    currentDate: LocalDate,
    currentDay: Int,
    totalDayCount: Int,
): TravelStatusVisuals {
    if (isActive(currentDate)) {
        return TravelStatusVisuals(
            text = "여행 중 · DAY $currentDay/$totalDayCount",
            style = YadanStatusChipStyle.LIVE,
        )
    }

    val remainingDays =
        startDate.toEpochDays() - currentDate.toEpochDays()
    val dDayText =
        when {
            remainingDays > 0L -> "D-$remainingDays"
            remainingDays == 0L -> "D-DAY"
            else -> "여행 예정"
        }

    return TravelStatusVisuals(
        text = "$dDayText · ${region.displayName} 원정",
        style = YadanStatusChipStyle.PRIMARY,
    )
}

/** 여행 시작일과 종료일을 카드에 표시할 문자열로 변환합니다. */
private fun TravelSummary.dateText(): String =
    if (startDate == endDate) {
        startDate.toShortDateText()
    } else {
        "${startDate.toShortDateText()}~${endDate.toShortDateText()}"
    }

private fun LocalDate.toShortDateText(): String =
    "${month.number}.$day(${dayOfWeek.toKoreanShortName()})"

private data class TravelStatusVisuals(
    val text: String,
    val style: YadanStatusChipStyle,
)

@Preview(
    name = "Yadan travel cards - 320dp",
    showBackground = true,
    backgroundColor = 0xFFFAFAFA,
    widthDp = 320,
)
@Preview(
    name = "Yadan travel cards - 360dp",
    showBackground = true,
    backgroundColor = 0xFFFAFAFA,
    widthDp = 360,
)
@Preview(
    name = "Yadan travel cards - 411dp",
    showBackground = true,
    backgroundColor = 0xFFFAFAFA,
    widthDp = 411,
)
@Composable
private fun YadanTravelCardPreview() {
    val activeTravel =
        TravelSummary(
            id = "travel-1",
            name = "롯데 자이언츠와 함께하는 부산 사직 장거리 원정 여행",
            startDate = LocalDate(2026, 5, 22),
            endDate = LocalDate(2026, 5, 23),
            baseballGameId = "game-1",
            homeTeam = KboTeam.LOTTE,
            awayTeam = KboTeam.KIA,
            region = Region.BUSAN,
            isLeader = true,
            spotsCount = 6,
            verifiedSpotsCount = 1,
            hasSticker = false,
        )

    val upcomingTravel =
        activeTravel.copy(
            id = "travel-2",
            name = "주말 동안 떠나는 부산 야구장과 대표 관광지 원정 여행",
            startDate = LocalDate(2026, 5, 23),
            endDate = LocalDate(2026, 5, 24),
            isLeader = false,
            verifiedSpotsCount = 0,
        )

    YadanbeopseokTheme {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(YadanBackground)
                    .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "여행 중",
                style = YadanTypography.labelMedium,
                color = YadanTextMuted,
            )

            YadanTravelCard(
                travel = activeTravel,
                currentDate = LocalDate(2026, 5, 22),
                onClick = {},
                modifier = Modifier.height(YadanTravelCardDefaults.Height),
            )

            Text(
                text = "여행 예정",
                style = YadanTypography.labelMedium,
                color = YadanTextMuted,
            )

            YadanTravelCard(
                travel = upcomingTravel,
                currentDate = LocalDate(2026, 5, 20),
                onClick = {},
                modifier = Modifier.height(YadanTravelCardDefaults.Height),
            )
        }
    }
}
