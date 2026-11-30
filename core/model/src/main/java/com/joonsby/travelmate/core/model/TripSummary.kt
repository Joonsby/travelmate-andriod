package com.joonsby.travelmate.core.model

/**
 * 여행 일정 한 장 요약에 그릴 내용 (iOS TripSummary): 날짜별로 장소를 시간 순서대로, 장소마다 어울리는 아이콘을 붙인다.
 * AI 없이 일정 데이터만으로 만든다.
 */
data class TripSummary(
    val title: String,
    val destination: String,
    val dateRange: String,
    /** "3박 4일" (날짜 오류면 null) */
    val duration: String?,
    val memberCount: Int,
    val days: List<Day>,
) {
    data class Stop(val id: String, val time: String?, val name: String, val icon: PlaceIcon)

    /** index 는 0부터 (일정 탭·지도와 같은 날짜 색) */
    data class Day(val index: Int, val date: String, val stops: List<Stop>)

    data class OrderedStop(val stop: Stop, val dayIndex: Int, val isFirstOfDay: Boolean)

    val stopCount: Int get() = days.sumOf { it.stops.size }

    /** 일정이 하나도 없는 날 */
    val freeDays: List<Day> get() = days.filter { it.stops.isEmpty() }

    /** 모든 장소를 여행 순서대로 (그림에서 한 줄로 잇는다) */
    val orderedStops: List<OrderedStop>
        get() = days.flatMap { day -> day.stops.mapIndexed { index, stop -> OrderedStop(stop, day.index, index == 0) } }

    companion object {
        fun make(trip: Trip, days: List<String>, items: List<ItineraryItem>, memberCount: Int): TripSummary {
            val summaryDays = days.mapIndexed { index, date ->
                val stops = items.filter { it.dayDate == date }
                    .withIndex()
                    // 시간 있는 일정을 시간 순서로, 시간 없는 일정은 그 뒤에 원래 순서대로
                    .sortedWith(compareBy<IndexedValue<ItineraryItem>>({ it.value.startTime ?: "99:99" }, { it.index }))
                    .map { (_, item) -> Stop(item.id, item.startTime, item.title, PlaceIcon.guess(item.title, item.placeName)) }
                Day(index, date, stops)
            }
            return TripSummary(trip.title, trip.destination, trip.shortDateRange(), trip.durationText, memberCount, summaryDays)
        }
    }
}

/** 장소 아이콘. 일정 이름·장소 이름에 든 낱말로 고른다. (맞는 낱말이 없으면 핀) */
enum class PlaceIcon {
    Airport, Stay, Cafe, Food, Ferry, Train, Drive, Bike, Beach, Sunrise, Market, Nature, Sight, Mountain, Place;

    companion object {
        /** 앞에 있는 규칙이 먼저다. (예: "협재 해수욕장 일몰"은 해변, "성산일출봉 일출"은 일출) */
        private val rules: List<Pair<PlaceIcon, List<String>>> = listOf(
            Airport to listOf("공항", "출국", "입국", "탑승", "비행기", "airport"),
            Stay to listOf("숙소", "호텔", "체크인", "체크아웃", "펜션", "리조트", "게스트하우스", "에어비앤비", "한옥스테이", "hotel"),
            Cafe to listOf("카페", "커피", "디저트", "베이커리", "빵집", "cafe", "coffee"),
            Food to listOf(
                "식당", "맛집", "점심", "저녁", "아침", "브런치", "국수", "고기", "흑돼지", "횟집", "해장국", "국밥", "레스토랑",
                "라멘", "스시", "초밥", "피자", "치킨", "포차", "술집", "식사", "밥", "restaurant",
            ),
            Ferry to listOf("배편", "선착장", "페리", "여객선", "여객터미널", "항구", "유람선"),
            Train to listOf("기차", "KTX", "SRT", "지하철", "고속버스", "터미널"),
            Drive to listOf("렌터카", "렌트", "주유", "드라이브", "주차"),
            Bike to listOf("자전거", "킥보드", "바이크", "스쿠터"),
            Beach to listOf("해수욕장", "해변", "바다", "비치", "해안", "beach"),
            Sunrise to listOf("일출", "일몰", "노을", "야경"),
            Market to listOf("시장", "쇼핑", "기념품", "백화점", "아울렛", "면세점", "마트", "몰"),
            Nature to listOf("공원", "숲", "정원", "수목원", "폭포", "호수", "계곡", "섬", "park"),
            Sight to listOf(
                "박물관", "미술관", "전시", "궁", "사찰", "성당", "타워", "전망대", "테마파크", "랜드", "월드", "명소", "관광", "유적", "museum",
            ),
            Mountain to listOf("오름", "등산", "트레킹", "한라산", "산책로"),
        )

        fun guess(vararg names: String?): PlaceIcon {
            val text = names.filterNotNull().joinToString(" ")
            val lowered = text.lowercase()
            rules.firstOrNull { (_, words) -> words.any { lowered.contains(it.lowercase()) } }?.let { return it.first }
            // "○○산", "○○봉", "○○역" 처럼 끝 글자로 알 수 있는 곳
            val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.any { it.length > 1 && (it.endsWith("산") || it.endsWith("봉")) }) return Mountain
            if (words.any { it.length > 1 && it.endsWith("역") }) return Train
            return Place
        }
    }
}
