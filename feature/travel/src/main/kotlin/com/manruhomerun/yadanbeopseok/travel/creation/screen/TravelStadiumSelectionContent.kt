package com.manruhomerun.yadanbeopseok.travel.creation.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.manruhomerun.yadanbeopseok.designsystem.component.YadanCard
import com.manruhomerun.yadanbeopseok.designsystem.component.YadanCardStyle
import com.manruhomerun.yadanbeopseok.designsystem.component.YadanRadioButton
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanOutline
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanPrimaryInk
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanSurface
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanTextMuted
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanTextPrimary
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanTypography
import com.manruhomerun.yadanbeopseok.model.KboStadium
import com.manruhomerun.yadanbeopseok.model.KboTeam
import com.manruhomerun.yadanbeopseok.travel.creation.viewmodel.TravelStartSelectionMode
import com.manruhomerun.yadanbeopseok.ui.component.YadanTeamLogo

/** 경기장 고르기와 경기 고르기를 전환하는 버튼입니다. */
@Composable
internal fun TravelStartSelectionModeSwitch(
    selectedMode: TravelStartSelectionMode,
    onModeSelected: (TravelStartSelectionMode) -> Unit,
    enabled: Boolean,
) {
    val shape = RoundedCornerShape(11.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(YadanOutline.copy(alpha = 0.6f), MaterialTheme.shapes.medium)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TravelStartSelectionMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .then(if (selected) Modifier.shadow(2.dp, shape).background(YadanSurface, shape) else Modifier)
                    .clip(shape)
                    .selectable(selected = selected, enabled = enabled, role = Role.Tab) { onModeSelected(mode) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (mode == TravelStartSelectionMode.STADIUM) "경기장 고르기" else "경기 고르기",
                    style = YadanTypography.titleSmall.copy(
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    ),
                    color = if (selected) YadanPrimaryInk else YadanTextMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** 여행을 떠날 KBO 구장 목록을 표시합니다. */
@Composable
internal fun TravelStadiumSelectionContent(selectedStadium: KboStadium?, onStadiumSelected: (KboStadium) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        KboStadium.entries.forEach { stadium ->
            val selected = stadium == selectedStadium
            YadanCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .selectable(selected = selected, role = Role.RadioButton) { onStadiumSelected(stadium) },
                style = if (selected) YadanCardStyle.SELECTED else YadanCardStyle.DEFAULT,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StadiumLogo(stadium.homeTeams)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stadium.displayName,
                            style = YadanTypography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = YadanTextPrimary,
                        )
                        Text(
                            text = "${stadium.region.shortName} · ${stadium.homeTeams.joinToString { it.displayName }}",
                            style = YadanTypography.bodyMedium,
                            color = YadanTextMuted,
                        )
                    }
                    YadanRadioButton(selected = selected, onClick = null)
                }
            }
        }
    }
}

@Composable
private fun StadiumLogo(teams: List<KboTeam>) {
    Box(modifier = Modifier.size(52.dp)) {
        if (teams.size == 1) {
            TeamLogoCircle(teams.first(), 52.dp, 36.dp)
        } else {
            TeamLogoCircle(teams[0], 34.dp, 24.dp, Modifier.align(Alignment.TopStart))
            TeamLogoCircle(teams[1], 34.dp, 24.dp, Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun TeamLogoCircle(team: KboTeam, circleSize: Dp, logoSize: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(circleSize)
            .background(YadanSurface, CircleShape)
            .border(1.dp, YadanOutline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        YadanTeamLogo(team = team, contentDescription = null, size = logoSize)
    }
}
