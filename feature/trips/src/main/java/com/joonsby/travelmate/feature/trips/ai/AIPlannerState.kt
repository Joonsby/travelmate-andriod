package com.joonsby.travelmate.feature.trips.ai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.joonsby.travelmate.core.model.AIDraftItem
import com.joonsby.travelmate.core.model.AIItineraryDraft
import com.joonsby.travelmate.core.model.AIItineraryLatest
import com.joonsby.travelmate.core.model.AIItineraryRequest
import com.joonsby.travelmate.core.model.AIPlace
import com.joonsby.travelmate.core.model.AIPlaceCheckItem
import com.joonsby.travelmate.core.model.ItineraryDraft
import com.joonsby.travelmate.core.data.TripRepository
import com.joonsby.travelmate.feature.trips.detail.TripDetailViewModel
import com.joonsby.travelmate.feature.trips.statusCode
import com.joonsby.travelmate.feature.trips.userFacingMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * AI로 일정 짜기 상태 (iOS AIPlannerView 의 동작).
 * 채울 날·취향 고르기 → AI 초안 미리보기(내 일정과 합친 시간표) → 고른 일정만 한 번에 추가.
 * 이미 있는 내 일정은 그대로 두고, 고른 날의 빈 시간만 AI 가 채운다.
 */
class AIPlannerState(
    private val viewModel: TripDetailViewModel,
    private val repository: TripRepository,
    private val scope: CoroutineScope,
    initialDays: List<String>?,
) {
    enum class Pace(val serverName: String, val title: String) { Relaxed("relaxed", "여유롭게"), Normal("normal", "보통"), Packed("packed", "알차게") }

    /** 만들어 둔 AI 일정 한 안: 내용과 고른 일정·찾은 장소 (안을 바꿔 봐도 고른 것이 그대로 남는다) */
    private data class Option(val draft: AIItineraryDraft, val days: List<String>, val selected: Set<Int>, val places: Map<Int, AIPlace>)

    companion object {
        val INTERESTS = listOf("맛집", "카페", "자연", "바다", "역사·문화", "쇼핑", "액티비티", "야경", "사진 명소", "아이와 함께")
        private const val FALLBACK = "AI 일정을 만들지 못했어요. 잠시 후 다시 시도해 주세요."
    }

    private val tripId get() = viewModel.trip.id
    private val days get() = viewModel.days

    // 채울 날
    var targetDays by mutableStateOf((initialDays.orEmpty().toSet() intersect days.toSet()).ifEmpty { days.toSet() })
    /** 지금 보고 있는 초안을 만들 때 고른 날 */
    var draftDays by mutableStateOf<List<String>>(emptyList())
        private set
    /** 전에 만들어 보관된 AI 일정을 이어서 보여 줄 때, 그 일정을 만든 때 (ISO) */
    var resumedAt by mutableStateOf<String?>(null)
        private set

    // 취향
    var pace by mutableStateOf(Pace.Normal)
    var interests by mutableStateOf(setOf("맛집"))
    var mustVisit by mutableStateOf("")
    var notes by mutableStateOf("")

    // 진행 상태
    var isGenerating by mutableStateOf(false)
        private set
    private var job: Job? = null
    var draft by mutableStateOf<AIItineraryDraft?>(null)
        private set
    private var options by mutableStateOf<List<Option>>(emptyList())
    val optionCount get() = options.size
    var optionIndex by mutableStateOf<Int?>(null)
        private set
    var selected by mutableStateOf<Set<Int>>(emptySet())
    var places by mutableStateOf<Map<Int, AIPlace>>(emptyMap())
        private set
    var isResolving by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set
    /** 추가하기 전에 처음 보는 장소의 위치를 찾는 중 */
    var isCheckingPlaces by mutableStateOf(false)
        private set
    /** 추가할 때 여행지에서 너무 멀어 뺀 일정 ("제목 — 이유") */
    var droppedOnSave by mutableStateOf<List<String>>(emptyList())
    /** 나머지는 추가했는지 (알림을 닫으면 화면도 닫는다) */
    var savedWithDrops by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)

    /** 고른 날 (여행 순서대로) */
    val chosenDays: List<String> get() = days.filter { it in targetDays }
    /** 고른 날에 이미 있는 내 일정 수 */
    val myItemCount: Int get() = chosenDays.sumOf { viewModel.items(it).size }
    /** 내 일정이 있으면 빈 시간 채우기, 없으면 새로 짜기 */
    val fillsGaps: Boolean get() = myItemCount > 0

    /** "AI가 2일차의 빈 시간을 채우고 있어요" / "AI가 제주 4일 일정을 짜고 있어요" */
    val generatingTitle: String
        get() {
            val chosen = chosenDays
            val span = when (chosen.size) {
                1 -> "${days.indexOf(chosen[0]) + 1}일차"
                days.size -> "${viewModel.trip.destination} ${chosen.size}일"
                else -> "고른 ${chosen.size}일"
            }
            return if (fillsGaps) "AI가 ${span}의 빈 시간을 채우고 있어요" else "AI가 $span 일정을 짜고 있어요"
        }

    /** 화면을 열 때: 남은 횟수를 받고, 만드는 중에 나갔다 왔으면 다 만들 때까지 기다렸다 보여 준다. */
    suspend fun start() {
        viewModel.ai.refreshItineraryUsage()
        if (draft == null && !isGenerating) resumeKeptDraft(waitingIfGenerating = true)
    }

    fun generate() {
        job?.cancel()
        // 초안 만들기는 횟수를 쓰지 않는다. (일정에 추가할 때 1회)
        job = scope.launch { runGenerate() }
    }

    fun cancel() = job?.cancel()

    private suspend fun runGenerate() {
        isGenerating = true
        errorMessage = null
        val chosen = chosenDays
        val request = AIItineraryRequest(
            pace = pace.serverName,
            interests = INTERESTS.filter { it in interests },
            mustVisit = mustVisit.trim().ifEmpty { null },
            notes = notes.trim().ifEmpty { null },
            days = chosen,
        )
        try {
            val result = repository.generateItinerary(tripId, request)
            viewModel.ai.applyItineraryUsage(result.usage, result.tripUsage)
            resumedAt = null
            isGenerating = false
            show(result, chosen)
        } catch (e: CancellationException) {
            isGenerating = false
            throw e
        } catch (e: Exception) {
            isGenerating = false
            // 연결이 끊기거나 오래 걸려 끊겨도 서버는 계속 만들고 있을 수 있다. 보관된 결과를 기다려 이어 보여 준다.
            val rejected = e.statusCode?.let { it in 400..499 } == true
            if (!rejected && resumeKeptDraft(waitingIfGenerating = true)) return
            viewModel.ai.refreshItineraryUsage()
            errorMessage = userFacingMessage(e, FALLBACK)
        }
    }

    /** 만든 AI 일정을 미리보기로 보여 준다. (이미 있는 일정과 시간이 겹치는 항목은 처음부터 빼 둔다) */
    private suspend fun show(result: AIItineraryDraft, forDays: List<String>) {
        draftDays = forDays
        draft = result
        selected = result.items.indices.filter { conflict(result.items[it]) == null }.toSet()
        places = emptyMap()
        options = options + Option(result, forDays, selected, emptyMap())
        optionIndex = options.lastIndex
        resolvePlaces(result)
        stashCurrent()
    }

    fun conflict(item: AIDraftItem) = viewModel.conflictingItem(item.dayDate, item.startTime, null)

    fun toggle(index: Int) {
        val item = draft?.items?.getOrNull(index) ?: return
        if (conflict(item) != null) return
        selected = if (index in selected) selected - index else selected + index
    }

    /** 보고 있는 안의 고른 일정·찾은 장소를 보관함에 적어 둔다. */
    private fun stashCurrent() {
        val index = optionIndex ?: return
        val current = draft ?: return
        if (index !in options.indices) return
        options = options.toMutableList().also { it[index] = Option(current, draftDays, selected, places) }
    }

    /** 만들어 둔 다른 안으로 바꿔 본다. */
    fun switchTo(index: Int) {
        if (index !in options.indices) return
        stashCurrent()
        val option = options[index]
        draft = option.draft
        draftDays = option.days
        selected = option.selected
        places = option.places
        optionIndex = index
        resumedAt = null
    }

    fun showLastOption() = switchTo(options.lastIndex)

    /** 지금 안은 보관해 두고 취향 고르기로 돌아간다. */
    fun backToForm() {
        stashCurrent()
        draft = null
        optionIndex = null
        selected = emptySet()
        places = emptyMap()
        resumedAt = null
    }

    /** 서버에 보관된 가장 최근 AI 일정을 이어서 보여 준다. 보여 줬으면 true */
    private suspend fun resumeKeptDraft(waitingIfGenerating: Boolean): Boolean {
        suspend fun fetch(): AIItineraryLatest? = try {
            repository.latestItinerary(tripId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        var latest = fetch() ?: return false
        val wasGenerating = latest.status == "generating"
        if (wasGenerating) {
            if (!waitingIfGenerating) return false
            isGenerating = true
            try {
                // 3초마다 확인한다. (서버는 5분이 지나도록 끝나지 않으면 실패로 본다)
                repeat(110) {
                    if (latest.status != "generating") return@repeat
                    delay(3_000)
                    fetch()?.let { latest = it }
                }
            } finally {
                isGenerating = false
            }
        }
        viewModel.ai.refreshItineraryUsage()
        val kept = latest.draft
        if (latest.status != "ready" || kept == null) {
            // 기다린 끝에 실패했을 때만 알린다.
            if (latest.status == "failed" && wasGenerating) {
                errorMessage = latest.error ?: FALLBACK
                return true
            }
            return false
        }
        resumedAt = latest.generatedAt ?: java.time.Instant.now().toString()
        show(kept, latest.days ?: days)
        return true
    }

    /** 장소 이름을 여행지 근처에서 찾아 좌표·주소를 붙인다. 서버가 찾아 둔 장소를 쓰고, 찾지 못한 이름만 한 번 더 묻는다. */
    private suspend fun resolvePlaces(result: AIItineraryDraft) {
        isResolving = true
        try {
            val found = mutableMapOf<String, AIPlace>()
            result.items.forEach { item -> val name = item.placeName; val place = item.place; if (name != null && place != null) found[name] = place }
            val names = result.items.filter { it.placePending != true }.mapNotNull { it.placeName }.toSet() - found.keys
            resolveNames(names.sorted()).forEach { (k, v) -> found.putIfAbsent(k, v) }
            places = result.items.withIndex().mapNotNull { (index, item) -> item.placeName?.let(found::get)?.let { index to it } }.toMap()
        } finally {
            isResolving = false
        }
    }

    /** 이름들을 서버(Google 장소 검색)에서 찾는다. 서버가 안 되면(키 없음·연결 실패) 못 찾은 것으로 둔다. */
    private suspend fun resolveNames(names: List<String>): Map<String, AIPlace> {
        if (names.isEmpty()) return emptyMap()
        val near = viewModel.searchCenter()
        val results = try {
            repository.resolvePlaces(tripId, names.take(40), near)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
        return results.mapNotNull { r -> r.place?.let { r.query to it } }.toMap()
    }

    /** 고른 일정 중 처음 보는 장소의 위치를 찾는다. 여행지에서 너무 멀어 뺀 일정은 "제목 — 이유" 로 돌려준다. */
    private suspend fun checkPendingPlaces(pending: List<Int>, current: AIItineraryDraft): List<String> {
        val request = pending.map { index ->
            val item = current.items[index]
            AIPlaceCheckItem(index, item.dayDate, item.startTime, item.title, item.placeName)
        }
        return try {
            val result = repository.checkAIPlaces(tripId, request)
            val updated = places.toMutableMap()
            result.places.filter { it.ref in current.items.indices }.forEach { found -> found.place?.let { updated[found.ref] = it } }
            places = updated
            val removed = result.removed.filter { it.ref in current.items.indices }
            selected = selected - removed.map { it.ref }.toSet()
            removed.map { "${current.items[it.ref].title} — ${it.reason}" }
        } catch (e: Exception) {
            if (e is CancellationException || e.statusCode != 404) throw e
            // 장소 확인이 따로 없는 예전 서버: 이름으로 찾는다.
            val found = resolveNames(pending.mapNotNull { current.items[it].placeName }.distinct().sorted())
            places = places + pending.mapNotNull { i -> current.items[i].placeName?.let(found::get)?.let { i to it } }
            emptyList()
        }
    }

    /** 고른 일정을 추가한다. 다 끝나 화면을 닫아도 되면 onDone 을 부른다. */
    fun save(onDone: () -> Unit) {
        val current = draft ?: return
        scope.launch {
            isSaving = true
            try {
                var dropped = emptyList<String>()
                val pending = selected.sorted().filter { current.items[it].placePending == true && places[it] == null }
                if (pending.isNotEmpty()) {
                    isCheckingPlaces = true
                    dropped = try {
                        checkPendingPlaces(pending, current)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        errorMessage = userFacingMessage(e, "장소 위치를 확인하지 못했어요. 잠시 후 다시 시도해 주세요.")
                        return@launch
                    } finally {
                        isCheckingPlaces = false
                    }
                }
                // 고른 일정이 모두 너무 멀어 빠졌으면 알리기만 한다.
                if (selected.isEmpty()) {
                    droppedOnSave = dropped
                    return@launch
                }
                val drafts = selected.sorted().map { index ->
                    val item = current.items[index]
                    val place = places[index]
                    ItineraryDraft(item.dayDate, item.startTime, item.title, item.placeName, place?.address, place?.latitude, place?.longitude, item.memo)
                }
                // 일정에 추가할 때 하루 AI 일정 횟수에서 1회를 쓴다. (예전 서버는 만들 때 이미 썼으므로 404 면 그냥 추가한다)
                try {
                    val usage = repository.confirmItinerary(tripId)
                    viewModel.ai.applyItineraryUsage(usage.user, usage.trip)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (e.statusCode != 404) {
                        errorMessage = userFacingMessage(e, "일정을 추가하지 못했어요. 잠시 후 다시 시도해 주세요.")
                        return@launch
                    }
                }
                if (viewModel.addItems(drafts)) {
                    // 다 쓴 AI 일정은 서버 보관함에서 지운다. 실패해도 하루 뒤 지워진다.
                    scope.launch { runCatching { repository.discardLatestItinerary(tripId) } }
                    if (dropped.isEmpty()) onDone()
                    else {
                        savedWithDrops = true
                        droppedOnSave = dropped
                    }
                } else {
                    errorMessage = viewModel.errorMessage
                }
            } finally {
                isSaving = false
            }
        }
    }
}
