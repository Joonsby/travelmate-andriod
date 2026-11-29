package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joonsby.travelmate.core.designsystem.TMButton
import com.joonsby.travelmate.core.designsystem.TMButtonKind
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import kotlinx.coroutines.launch

private const val RECENT_PACK = "recent"

/** 분류 탭 아이콘 (분류의 첫 이모티콘은 대표 모양이 아닐 때가 있다) */
private val stickerGroupIcons = mapOf(
    "smileys" to "😀", "people" to "👋", "nature" to "🐶", "food" to "🍔", "travel" to "✈️",
    "activities" to "⚽", "objects" to "💡", "symbols" to "❤️", "flags" to "🏁",
)

/**
 * 키보드 자리에 여는 이모티콘 창 (iOS StickerPanel). 높이 320.
 * 위쪽 묶음 탭(최근·기본·움직이는·트래비), 분류가 여럿인 묶음은 그 아래 분류 탭, 그리고 이모티콘 격자.
 * 하나를 누르면 onPick(id, glyph) — 보내기 전 미리보기는 [StickerPickPreview].
 * 사람 이모티콘(오른쪽 아래 작은 삼각형)은 길게 누르면 피부색을 고른다. 고른 색은 다음에도 쓴다.
 */
@Composable
fun StickerPanel(store: ChatStore, onPick: (id: String, glyph: String) -> Unit, modifier: Modifier = Modifier) {
    StickerLibrary.attach(LocalContext.current)
    val library = StickerLibrary
    val colors = TMTheme.colors
    val scope = rememberCoroutineScope()
    var packId by rememberSaveable { mutableStateOf(RECENT_PACK) }
    val groupIds = remember { mutableStateMapOf<String, String>() }
    val packs = library.catalog?.packs.orEmpty()
    val pack = packs.firstOrNull { it.id == packId }
    fun selectedGroup(p: StickerPack) = p.groups.firstOrNull { it.id == groupIds[p.id] } ?: p.groups.firstOrNull()

    LaunchedEffect(Unit) {
        library.load(store)
        if (library.recent.isEmpty() && packId == RECENT_PACK) library.catalog?.packs?.firstOrNull()?.let { packId = it.id }
    }

    Column(modifier.fillMaxWidth().height(320.dp).background(colors.surface)) {
        // 묶음 탭
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = TMSpacing.md, vertical = TMSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
        ) {
            StickerPackTab("최근", packId == RECENT_PACK, { packId = RECENT_PACK }) {
                Icon(Icons.Rounded.Schedule, null, Modifier.size(18.dp))
            }
            packs.forEach { p ->
                StickerPackTab(p.title, packId == p.id, { packId = p.id }) {
                    p.groups.firstOrNull()?.stickers?.firstOrNull()?.let { first -> StickerImage(first.id, store, size = 20.dp, glyph = first.glyph) }
                }
            }
        }
        // 분류 탭
        if (pack != null && pack.groups.size > 1) {
            val selected = selectedGroup(pack)?.id
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = TMSpacing.md, end = TMSpacing.md, bottom = TMSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                pack.groups.forEach { group ->
                    val isSelected = selected == group.id
                    Text(
                        "${stickerGroupIcons[group.id] ?: group.stickers.firstOrNull()?.glyph.orEmpty()} ${group.title}",
                        style = TMTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isSelected) colors.brand else colors.textSecondary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isSelected) colors.brand.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable(role = Role.Tab) { groupIds[pack.id] = group.id }
                            .padding(horizontal = TMSpacing.xs, vertical = 4.dp),
                    )
                }
            }
        }
        HorizontalDivider(color = colors.border)
        val stickers = pack?.let { selectedGroup(it)?.stickers } ?: if (packId == RECENT_PACK) library.recent else emptyList()
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                library.catalog == null && library.failed -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                ) {
                    Text("이모티콘을 불러오지 못했어요.", style = TMTheme.type.subheadline, color = colors.textSecondary)
                    TMButton("다시 시도", { scope.launch { library.load(store) } }, kind = TMButtonKind.Secondary, fullWidth = false, compact = true)
                }
                library.catalog == null -> CircularProgressIndicator(color = colors.brand)
                stickers.isEmpty() -> Text("보낸 이모티콘이 여기에 모여요.", style = TMTheme.type.subheadline, color = colors.textTertiary)
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(64.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = TMSpacing.sm, vertical = TMSpacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(TMSpacing.xs),
                ) {
                    items(stickers, key = { it.id }) { sticker -> StickerCell(sticker, store, onPick) }
                    pack?.attribution?.let { attribution ->
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                attribution, fontSize = 11.sp, color = colors.textTertiary,
                                modifier = Modifier.padding(top = TMSpacing.xs, bottom = TMSpacing.sm).fillMaxWidth(),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StickerPackTab(title: String, selected: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val colors = TMTheme.colors
    val tint = if (selected) colors.onBrand else colors.textSecondary
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (selected) colors.brand else colors.surfaceMuted)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = TMSpacing.sm, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides tint) { icon() }
        }
        Text(title, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = tint)
    }
}

/** 피부색을 고를 수 있는 이모티콘 표시 (오른쪽 아래 작은 삼각형) */
private val ToneCorner = GenericShape { size, _ ->
    moveTo(size.width, 0f)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}

/** 격자 한 칸: 누르면 고르고, 피부색이 있으면 길게 눌러 색을 고른다. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StickerCell(sticker: Sticker, store: ChatStore, onPick: (String, String) -> Unit) {
    val library = StickerLibrary
    val colors = TMTheme.colors
    val shown = sticker.toned(library.tone)
    val hasTones = !sticker.tones.isNullOrEmpty()
    var choosing by remember { mutableStateOf(false) }
    Box(
        Modifier
            .combinedClickable(
                onClickLabel = "고르기",
                onLongClickLabel = if (hasTones) "피부색 고르기" else null,
                onLongClick = if (hasTones) ({ choosing = true }) else null,
                onClick = { onPick(shown.id, shown.glyph) },
            )
            .semantics { contentDescription = sticker.name ?: sticker.glyph }
            .padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        StickerImage(shown.id, store, size = 60.dp, glyph = shown.glyph)
        if (hasTones) Box(Modifier.align(Alignment.BottomEnd).size(8.dp).background(colors.textTertiary, ToneCorner))
        DropdownMenu(choosing, { choosing = false }, containerColor = colors.surface) {
            Row(Modifier.padding(horizontal = TMSpacing.xs), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (index in 0..(sticker.tones?.size ?: 0)) {
                    val option = sticker.toned(index)
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(TMRadius.sm))
                            .background(if (index == library.tone) colors.brand.copy(alpha = 0.15f) else Color.Transparent)
                            .clickable(role = Role.Button) {
                                library.chooseTone(index)
                                choosing = false
                                onPick(option.id, option.glyph)
                            }
                            .semantics { contentDescription = StickerLibrary.toneNames.getOrElse(index) { "" } }
                            .padding(4.dp),
                    ) {
                        StickerImage(option.id, store, size = 44.dp, glyph = option.glyph)
                    }
                }
            }
        }
    }
}

/** 입력칸 위: 보내려고 고른 이모티콘 (96). 오른쪽 x 로 뺀다. (iOS stickerPreview) */
@Composable
fun StickerPickPreview(stickerId: String, glyph: String, store: ChatStore, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(start = TMSpacing.md, end = TMSpacing.md, top = TMSpacing.xs), verticalAlignment = Alignment.Top) {
        StickerImage(stickerId, store, size = 96.dp, glyph = glyph, motion = StickerMotion.Loop)
        Spacer(Modifier.weight(1f))
        Icon(
            Icons.Rounded.Cancel, "이모티콘 빼기", tint = TMTheme.colors.textTertiary,
            modifier = Modifier.size(28.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onRemove),
        )
    }
}
