package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.designsystem.TMBanner
import com.joonsby.travelmate.core.designsystem.TMBannerStyle
import com.joonsby.travelmate.core.designsystem.TMEmptyState
import com.joonsby.travelmate.core.designsystem.TMLoading
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.designsystem.TMTopBar
import com.joonsby.travelmate.core.designsystem.tmCard
import com.joonsby.travelmate.core.designsystem.tmScreenBackground
import com.joonsby.travelmate.core.model.ChatMessage
import com.joonsby.travelmate.feature.trips.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import java.net.URI

/**
 * 서랍 모아 보기 목록을 페이지로 불러온다. 서버는 최신 순으로 주고, 다음 페이지는 지금까지 받은 마지막(가장 오래된) id 를 before 로.
 * 새 메시지가 없는 페이지가 오면 끝으로 본다.
 */
@Stable
private class ChatDrawerPager(private val store: ChatStore, private val tripId: String, private val type: String) {
    var items by mutableStateOf<List<ChatMessage>?>(null)
    var error by mutableStateOf<String?>(null)
    var loading by mutableStateOf(false)
    var hasMore by mutableStateOf(true)

    suspend fun loadMore() {
        if (loading || !hasMore) return
        loading = true
        try {
            val current = items.orEmpty()
            val page = store.media(type, tripId, before = current.lastOrNull()?.id)
            val known = current.mapTo(HashSet()) { it.id }
            val fresh = page.filterNot { it.id in known }
            items = current + fresh
            hasMore = fresh.isNotEmpty()
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = userFacingMessage(e, "불러오지 못했어요.")
            if (items == null) hasMore = false
        } finally {
            loading = false
        }
    }
}

/** 사진·동영상 전체 보기 (iOS ChatMediaGallery): 3칸 격자, 끝까지 내리면 이전 것을 더 불러온다. */
@Composable
internal fun ChatDrawerMediaPage(store: ChatStore, tripId: String, onBack: () -> Unit, onOpenMedia: (ChatMessage) -> Unit) {
    val pager = remember(tripId) { ChatDrawerPager(store, tripId, "media") }
    val grid = rememberLazyGridState()
    val parts = remember(pager.items) { pager.items.orEmpty().flatMap(::chatDrawerMediaParts) }
    LaunchedEffect(pager) { pager.loadMore() }
    LaunchedEffect(grid, pager) {
        snapshotFlow { (grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) to grid.layoutInfo.totalItemsCount }
            .distinctUntilChanged()
            .filter { (last, total) -> total > 0 && last >= total - 6 }
            .collect { pager.loadMore() }
    }
    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar("사진·동영상", onBack = onBack)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyVerticalGrid(
                GridCells.Fixed(3),
                state = grid,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                pager.error?.let { message ->
                    item(span = { GridItemSpan(maxLineSpan) }) { TMBanner(TMBannerStyle.Error, message, Modifier.padding(TMSpacing.md)) }
                }
                items(parts, key = { it.id }) { part ->
                    ChatDrawerThumbnail(store, part, radius = 0) { onOpenMedia(part) }
                }
                if (pager.loading && parts.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { TMLoading(height = 64.dp) }
                }
            }
            when {
                pager.items == null && pager.error == null -> TMLoading(modifier = Modifier.align(Alignment.Center))
                pager.items?.isEmpty() == true && pager.error == null -> TMEmptyState(
                    Icons.Rounded.PhotoLibrary, "사진·동영상이 없어요", "+ 버튼에서 앨범이나 카메라로 보낼 수 있어요.",
                    Modifier.align(Alignment.TopCenter).padding(top = TMSpacing.xxl),
                )
            }
        }
    }
}

/** 파일·링크 목록 (iOS ChatMessageList). type = "file" | "link" */
@Composable
internal fun ChatDrawerListPage(store: ChatStore, tripId: String, type: String, title: String, onBack: () -> Unit, onOpenMedia: (ChatMessage) -> Unit) {
    val pager = remember(tripId, type) { ChatDrawerPager(store, tripId, type) }
    val list = rememberLazyListState()
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(pager) { pager.loadMore() }
    LaunchedEffect(list, pager) {
        snapshotFlow { (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) to list.layoutInfo.totalItemsCount }
            .distinctUntilChanged()
            .filter { (last, total) -> total > 0 && last >= total - 4 }
            .collect { pager.loadMore() }
    }
    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar(title, onBack = onBack)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(TMSpacing.md),
                verticalArrangement = Arrangement.spacedBy(TMSpacing.md),
                modifier = Modifier.fillMaxSize(),
            ) {
                pager.error?.let { message -> item { TMBanner(TMBannerStyle.Error, message) } }
                items(pager.items.orEmpty(), key = { it.id }) { message ->
                    Column(verticalArrangement = Arrangement.spacedBy(TMSpacing.xs)) {
                        if (type == "file") {
                            ChatDrawerFileCard(message) { onOpenMedia(message) }
                        } else {
                            chatDrawerFirstLink(message.body)?.let { url ->
                                ChatDrawerLinkCard(url) { runCatching { uriHandler.openUri(url) } }
                            }
                        }
                        Text(
                            "${message.sender?.nickname ?: "알 수 없음"} · ${RoomTimeFormat.listTime(message.createdAt)}",
                            style = TMTheme.type.caption, color = TMTheme.colors.textTertiary,
                        )
                    }
                }
                if (pager.loading && !pager.items.isNullOrEmpty()) item { TMLoading(height = 64.dp) }
            }
            when {
                pager.items == null && pager.error == null -> TMLoading(modifier = Modifier.align(Alignment.Center))
                pager.items?.isEmpty() == true && pager.error == null -> TMEmptyState(
                    if (type == "file") Icons.Rounded.Description else Icons.Rounded.Link,
                    "${title}가 없어요",
                    if (type == "file") "+ 버튼의 파일로 보낼 수 있어요." else "링크가 든 메시지가 여기에 모여요.",
                    Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

/** 파일 한 개: 아이콘, 이름, 크기 */
@Composable
private fun ChatDrawerFileCard(message: ChatMessage, onClick: () -> Unit) {
    val colors = TMTheme.colors
    Row(
        Modifier.fillMaxWidth().tmCard(padding = TMSpacing.sm).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(TMRadius.sm)).background(colors.brand.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            @Suppress("DEPRECATION")
            Icon(Icons.Rounded.InsertDriveFile, null, tint = colors.brand, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                message.payload?.fileName ?: message.body, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            message.payload?.size?.let { Text(chatDrawerFileSize(it), style = TMTheme.type.caption, color = colors.textTertiary) }
        }
    }
}

/** 링크 카드: 사이트와 주소 (iOS LinkPreviewCard 의 제목·이미지 미리보기는 없다) */
@Composable
private fun ChatDrawerLinkCard(url: String, onClick: () -> Unit) {
    val colors = TMTheme.colors
    val host = runCatching { URI(url).host }.getOrNull()?.removePrefix("www.")
    Column(
        Modifier.fillMaxWidth().tmCard(padding = TMSpacing.sm).clickable(role = Role.Button, onClickLabel = "링크 열기", onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(host ?: url, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(url, style = TMTheme.type.caption, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val chatDrawerLinkPattern = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

/** 글 안의 첫 http(s) 링크 (끝의 문장부호는 뺀다) */
internal fun chatDrawerFirstLink(text: String): String? =
    chatDrawerLinkPattern.find(text)?.value?.trimEnd('.', ',', ')', ']', '!', '?', ';', ':', '」', '』')

/** "1.2MB" */
internal fun chatDrawerFileSize(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> "%.1fGB".format(bytes / 1_000_000_000.0)
    bytes >= 1_000_000 -> "%.1fMB".format(bytes / 1_000_000.0)
    bytes >= 1_000 -> "%dKB".format(bytes / 1_000)
    else -> "${bytes}B"
}

/** 채팅방 설정 (iOS ChatRoomSettings): 배경 (이 기기에만 저장) */
@Composable
internal fun ChatRoomSettingsPage(background: ChatBackground, onSelect: (ChatBackground) -> Unit, onBack: () -> Unit) {
    val colors = TMTheme.colors
    val type = TMTheme.type
    Column(Modifier.fillMaxSize().tmScreenBackground()) {
        TMTopBar("채팅방 설정", onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(TMSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            Text("배경", style = type.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary, modifier = Modifier.padding(horizontal = TMSpacing.xs))
            Column(Modifier.tmCard(padding = TMSpacing.sm)) {
                ChatBackground.entries.forEachIndexed { index, option ->
                    if (index > 0) HorizontalDivider(thickness = 0.5.dp, color = colors.border)
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { onSelect(option) }.padding(vertical = TMSpacing.xs, horizontal = TMSpacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                    ) {
                        Box(Modifier.size(32.dp).clip(RoundedCornerShape(6.dp)).background(option.color).border(1.dp, colors.border, RoundedCornerShape(6.dp)))
                        Text(option.title, style = type.body, color = colors.textPrimary, modifier = Modifier.weight(1f))
                        if (option == background) Icon(Icons.Rounded.Check, "선택됨", tint = colors.brand, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Text("배경은 이 기기의 이 채팅방에만 적용돼요.", style = type.footnote, color = colors.textTertiary, modifier = Modifier.padding(horizontal = TMSpacing.xs))
        }
    }
}
