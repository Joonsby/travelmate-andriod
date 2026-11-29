package com.joonsby.travelmate.feature.trips.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.joonsby.travelmate.core.data.PlaceRepository
import com.joonsby.travelmate.core.designsystem.TMRadius
import com.joonsby.travelmate.core.designsystem.TMSpacing
import com.joonsby.travelmate.core.designsystem.TMTheme
import com.joonsby.travelmate.core.model.LatLng
import com.joonsby.travelmate.core.model.PlaceSearchKind
import com.joonsby.travelmate.core.model.PlaceSuggestion
import com.joonsby.travelmate.core.model.ResolvedPlace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Google 장소 검색 자동완성 (서버를 거친다). 입력이 잠깐 멈추면 찾고, 고르면 좌표·주소를 받아 온다.
 * 같은 검색(입력 → 고르기)은 같은 session 으로 묶어 Google 요금이 한 번으로 계산되게 한다.
 */
class PlaceSearchState(private val places: PlaceRepository, private val kind: PlaceSearchKind, private val scope: CoroutineScope) {
    var suggestions by mutableStateOf<List<PlaceSuggestion>>(emptyList())
        private set
    private var query = ""
    private var job: Job? = null
    private var session = UUID.randomUUID().toString()

    /** 이 위치 근처 결과를 먼저 보여 준다 (예: 여행지) */
    var near: LatLng? = null
        set(value) {
            field = value
            if (query.isNotEmpty()) search()
        }

    fun update(query: String) {
        this.query = query.trim()
        search()
    }

    fun clear() {
        job?.cancel()
        query = ""
        suggestions = emptyList()
    }

    private fun search() {
        job?.cancel()
        val query = query
        if (query.isEmpty()) {
            suggestions = emptyList()
            return
        }
        job = scope.launch {
            delay(250)
            suggestions = try {
                places.autocomplete(query, kind, near, session)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    /** 자동완성 항목을 실제 장소(좌표·주소)로 바꾼다. */
    suspend fun resolve(suggestion: PlaceSuggestion): ResolvedPlace? {
        val used = session
        session = UUID.randomUUID().toString()
        val info = try {
            places.details(suggestion.placeId, used, full = false)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        return ResolvedPlace(
            name = info.name.ifEmpty { suggestion.title },
            address = info.address ?: suggestion.subtitle,
            latitude = info.latitude,
            longitude = info.longitude,
        )
    }
}

/** 자동완성 결과 목록 (입력 칸 아래에 붙여 쓴다). Google 결과를 지도 없이 보여 주므로 출처를 적는다. */
@Composable
fun PlaceSuggestionList(suggestions: List<PlaceSuggestion>, onSelect: (PlaceSuggestion) -> Unit) {
    if (suggestions.isEmpty()) return
    val colors = TMTheme.colors
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(TMRadius.md)).background(colors.surfaceMuted).padding(horizontal = TMSpacing.md)) {
        suggestions.forEach { suggestion ->
            Row(
                Modifier.fillMaxWidth().clickable { onSelect(suggestion) }.padding(vertical = TMSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(TMSpacing.sm),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Rounded.Place, null, tint = colors.brand, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(suggestion.title, style = TMTheme.type.subheadline.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                    suggestion.subtitle?.takeIf { it.isNotEmpty() }?.let { Text(it, style = TMTheme.type.caption, color = colors.textSecondary) }
                }
            }
            HorizontalDivider(color = colors.border)
        }
        Text(
            "검색 결과 Google 지도",
            style = TMTheme.type.caption,
            color = colors.textTertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth().padding(vertical = TMSpacing.xs),
        )
    }
}
