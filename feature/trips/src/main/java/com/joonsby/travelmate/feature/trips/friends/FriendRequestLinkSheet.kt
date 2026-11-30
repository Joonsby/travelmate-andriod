package com.joonsby.travelmate.feature.trips.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.joonsby.travelmate.core.designsystem.TMAvatar
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMSheet
import com.joonsby.travelmate.core.designsystem.TMSheetHeight
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.tmTap
import com.joonsby.travelmate.core.model.FriendLinkClaim
import kotlinx.coroutines.launch

/**
 * 친구 초대 링크로 들어왔을 때 올라오는 바텀시트 (iOS FriendRequestLinkSheet):
 * "○○님이 친구 요청을 보냈어요" + 수락하기 / 나중에 할게요.
 * onAccept 가 끝나면 시트를 닫는다(onDismiss). 나중에 할게요는 onDismiss 후 onLater.
 */
@Composable
fun FriendRequestLinkSheet(
    claim: FriendLinkClaim,
    onAccept: suspend () -> Unit,
    onLater: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = TMTheme.colors
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    TMSheet(onDismiss = onDismiss, height = TMSheetHeight.Wrap, dismissible = !working) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding()
                .padding(start = TMSpacing.screen, end = TMSpacing.screen, top = TMSpacing.xl, bottom = TMSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TMSpacing.lg),
        ) {
            Box {
                TMAvatar(claim.user.nickname, size = 88.dp, imageUrl = claim.user.profileImageUrl)
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(30.dp)
                        .background(colors.brand, CircleShape).border(3.dp, colors.surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PersonAdd, null, tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                Text("${claim.user.nickname}님이 친구 요청을 보냈어요", style = TMTheme.type.title, color = colors.textPrimary, textAlign = TextAlign.Center)
                Text("수락하면 서로 친구가 되고,\n여행에 바로 초대할 수 있어요.", style = TMTheme.type.subheadline, color = colors.textSecondary, textAlign = TextAlign.Center)
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                TMButton("수락하기", onClick = {
                    working = true
                    scope.launch {
                        try {
                            onAccept()
                        } finally {
                            working = false
                            onDismiss()
                        }
                    }
                }, loading = working)
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).tmTap(enabled = !working) {
                        onDismiss()
                        onLater()
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("나중에 할게요", style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
                }
            }
        }
    }
}

/**
 * 친구 초대 링크(코드)를 처리한다 (iOS FriendsView.takeInvite): 서버에 받아 두고, 수락을 물어야 하면 [FriendRequestLinkSheet] 를 띄운다.
 * 이미 친구가 됐거나 내 코드면 onMessage 로 알릴 글을 넘긴다. 끝나면 onFinished.
 * 친구 화면 밖(딥링크 착지 등)에서 쓸 때를 위한 것. 친구 화면은 FriendsScreen(pendingFriendCode = …) 로 넘기면 된다.
 */
@Composable
fun FriendRequestLinkHandler(
    code: String,
    onFinished: () -> Unit,
    onMessage: (String) -> Unit = {},
    viewModel: FriendsViewModel = hiltViewModel(),
) {
    var claim by remember(code) { mutableStateOf<FriendLinkClaim?>(null) }
    LaunchedEffect(code) {
        if (viewModel.overview == null) viewModel.load()
        val result = viewModel.claimInvite(code)
        if (result == null) {
            (viewModel.toast ?: viewModel.errorMessage)?.let(onMessage)
            viewModel.toast = null
            onFinished()
        } else {
            viewModel.badge.showsIncoming.value = true
            claim = result
        }
    }
    claim?.let { c ->
        FriendRequestLinkSheet(
            c,
            onAccept = {
                c.requestId?.let { viewModel.perform(FriendsViewModel.Action.Accept(it)) }
                (viewModel.toast ?: viewModel.errorMessage)?.let(onMessage)
                viewModel.toast = null
            },
            onLater = { onMessage("‘받은 요청’에서 언제든 수락할 수 있어요") },
            onDismiss = {
                claim = null
                onFinished()
            },
        )
    }
}
