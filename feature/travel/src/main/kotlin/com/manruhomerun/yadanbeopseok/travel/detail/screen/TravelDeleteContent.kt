package com.manruhomerun.yadanbeopseok.travel.detail.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.manruhomerun.yadanbeopseok.designsystem.component.YadanButton
import com.manruhomerun.yadanbeopseok.designsystem.component.YadanButtonStyle
import com.manruhomerun.yadanbeopseok.designsystem.component.YadanIconButton
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanError
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanOutline
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanShapes
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanSurface
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanTextPrimary
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanTextSecondary
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanTypography
import com.manruhomerun.yadanbeopseok.designsystem.theme.YadanbeopseokTheme

/** 방장에게는 여행 삭제, 동행자에게는 여행 나가기를 제공하는 상단 메뉴입니다. */
@Composable
internal fun TravelDetailMenu(isLeader: Boolean, onDeleteClick: () -> Unit) {
    var isExpanded by remember { mutableStateOf(false) }

    Box {
        YadanIconButton(onClick = { isExpanded = true }) {
            Icon(imageVector = Icons.Default.MoreHoriz, contentDescription = "여행 메뉴")
        }

        DropdownMenu(
            expanded = isExpanded,
            onDismissRequest = { isExpanded = false },
            offset = DpOffset(x = (-8).dp, y = 0.dp),
            shape = YadanShapes.medium,
            containerColor = YadanSurface,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(width = 1.5.dp, color = YadanOutline),
        ) {
            Box(
                modifier = Modifier
                    .clickable(role = Role.Button) {
                        isExpanded = false
                        onDeleteClick()
                    }
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isLeader) "여행 삭제" else "여행 나가기",
                    style = YadanTypography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = YadanError,
                )
            }
        }
    }
}

/**
 * 여행을 삭제하거나 나가기 전에 함께 사라지는 정보를 안내하고 다시 확인합니다.
 *
 * 처리 중에는 창을 닫거나 버튼을 다시 누를 수 없습니다.
 */
@Composable
internal fun TravelDeleteDialog(
    isLeader: Boolean,
    isDeleting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Dialog(onDismissRequest = { if (!isDeleting) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(color = YadanSurface, shape = YadanShapes.extraLarge)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 24.dp, end = 20.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (isLeader) "여행을 삭제할까요?" else "여행에서 나갈까요?",
                style = YadanTypography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = YadanTextPrimary,
                textAlign = TextAlign.Center,
            )

            Text(
                text = if (isLeader) {
                    "함께 가는 친구의 목록에서도 사라져요.\n방문 인증 기록과 스티커도 함께 삭제되며\n되돌릴 수 없어요."
                } else {
                    "내 방문 인증 기록과 스티커도 함께 삭제되며\n되돌릴 수 없어요."
                },
                modifier = Modifier.padding(top = 10.dp, bottom = 22.dp),
                style = YadanTypography.bodyMedium,
                color = YadanTextSecondary,
                textAlign = TextAlign.Center,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YadanButton(
                    text = "취소",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    style = YadanButtonStyle.GHOST,
                    enabled = !isDeleting,
                )

                YadanButton(
                    text = if (isLeader) "삭제" else "나가기",
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    style = YadanButtonStyle.DANGER,
                    isLoading = isDeleting,
                    reserveOppositeIconSpace = false,
                )
            }
        }
    }
}

@Preview(name = "여행 삭제 확인")
@Preview(name = "여행 삭제 확인 - 작은 화면·큰 글꼴", widthDp = 320, heightDp = 480, fontScale = 2f)
@Composable
private fun TravelDeleteDialogPreview() = YadanbeopseokTheme {
    TravelDeleteDialog(isLeader = true, isDeleting = false, onDismiss = {}, onConfirm = {})
}

@Preview(name = "여행 나가기 처리 중")
@Composable
private fun TravelLeaveDialogPreview() = YadanbeopseokTheme {
    TravelDeleteDialog(isLeader = false, isDeleting = true, onDismiss = {}, onConfirm = {})
}
