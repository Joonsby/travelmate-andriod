package com.joonsby.travelmate.core.model

import kotlinx.serialization.Serializable
import kotlin.math.roundToLong

/** 경비 분류. serverName 은 서버 값과 같다. */
enum class ExpenseCategory(val serverName: String, val title: String) {
    Food("food", "식비"), Transport("transport", "교통"), Lodging("lodging", "숙소"),
    Activity("activity", "관광·체험"), Shopping("shopping", "쇼핑"), Etc("etc", "기타");

    companion object {
        /** 알 수 없는 분류가 오면 기타로 본다. */
        fun from(value: String?) = entries.firstOrNull { it.serverName == value } ?: Etc
    }
}

/** 한 사람의 부담액 */
@Serializable
data class ExpenseShare(
    val userId: String,
    /** 원화 부담액 (정산 기준) */
    val amount: Int,
    /** 직접 정한 금액이면 true, 남은 금액을 똑같이 나눠 받은 몫이면 false */
    val fixed: Boolean? = null,
    /** 외화 경비일 때 그 통화 기준 부담액 */
    val originalAmount: Double? = null,
) {
    val isFixed: Boolean get() = fixed == true
}

/** 경비 한 건. 금액은 원 단위 정수. */
@Serializable
data class Expense(
    val id: String,
    val title: String,
    val amount: Int,
    val category: String = "etc",
    val paidBy: String? = null,
    val spentOn: String? = null,
    val shares: List<ExpenseShare> = emptyList(),
    /** 외화 경비: 통화, 원래 금액, 그때의 환율(1단위당 원). 원화면 "KRW" 이고 나머지는 null */
    val currency: String? = null,
    val originalAmount: Double? = null,
    val exchangeRate: Double? = null,
    /** 서버의 마지막 수정 시각. 수정할 때 그대로 돌려보내 다른 멤버가 먼저 고쳤는지 확인한다. */
    val updatedAt: String? = null,
    /** 경비를 등록한 사람. 이 사람만 삭제할 수 있다 (비어 있으면 방장). */
    val createdBy: String? = null,
) {
    val expenseCategory: ExpenseCategory get() = ExpenseCategory.from(category)
    val isForeign: Boolean get() = (currency ?: "KRW") != "KRW" && originalAmount != null
    /** "¥3,200" (원화면 null) */
    val originalText: String? get() = if (isForeign) originalAmount?.let { TMCurrency.find(currency).format(it) } else null
}

/** 경비 입력값. shares 의 amount 는 경비 통화 기준 (원화면 원, 외화면 그 통화) */
data class ExpenseDraft(
    val title: String,
    val amount: Int,
    val category: ExpenseCategory,
    val paidBy: String,
    val spentOn: String?,
    val shares: List<ShareInput>,
    val currency: String = "KRW",
    val originalAmount: Double? = null,
    val exchangeRate: Double? = null,
    /** 수정할 때 불러온 경비의 수정 시각 (그 사이 다른 사람이 고쳤으면 서버가 409로 막는다) */
    val updatedAt: String? = null,
) {
    @Serializable
    data class ShareInput(val userId: String, val fixed: Boolean, val amount: Double)
}

/** 외화 1단위가 몇 원인지 */
@Serializable
data class ExchangeRate(val from: String, val to: String, val rate: Double, val updatedAt: String? = null)

/** 경비에 쓸 수 있는 통화. 서버(GET /api/exchange-rates/currencies)와 같은 목록이다. */
data class TMCurrency(val code: String, val name: String, val symbol: String, val fractionDigits: Int) {
    val isWon: Boolean get() = code == "KRW"

    /** "¥3,200", "$19.99" */
    fun format(amount: Double): String {
        val digits = if (fractionDigits == 0 || amount == Math.rint(amount)) 0 else 2
        return symbol + "%,.${digits}f".format(amount)
    }

    companion object {
        val all = listOf(
            TMCurrency("KRW", "원", "₩", 0), TMCurrency("JPY", "일본 엔", "¥", 0), TMCurrency("USD", "미국 달러", "$", 2),
            TMCurrency("EUR", "유로", "€", 2), TMCurrency("CNY", "중국 위안", "¥", 2), TMCurrency("TWD", "대만 달러", "NT$", 0),
            TMCurrency("HKD", "홍콩 달러", "HK$", 2), TMCurrency("THB", "태국 바트", "฿", 2), TMCurrency("VND", "베트남 동", "₫", 0),
            TMCurrency("PHP", "필리핀 페소", "₱", 2), TMCurrency("SGD", "싱가포르 달러", "S$", 2), TMCurrency("MYR", "말레이시아 링깃", "RM", 2),
            TMCurrency("IDR", "인도네시아 루피아", "Rp", 0), TMCurrency("GBP", "영국 파운드", "£", 2), TMCurrency("AUD", "호주 달러", "A$", 2),
            TMCurrency("CAD", "캐나다 달러", "C$", 2), TMCurrency("CHF", "스위스 프랑", "CHF ", 2), TMCurrency("NZD", "뉴질랜드 달러", "NZ$", 2),
        )
        val won = all[0]

        fun find(code: String?) = all.firstOrNull { it.code == code } ?: won

        /** 여행지 이름으로 기본 통화를 고른다 (예: "일본 도쿄" → 엔). 모르면 원. */
        fun suggested(destination: String): TMCurrency {
            val rules = listOf(
                "JPY" to listOf("일본", "도쿄", "오사카", "교토", "후쿠오카", "삿포로", "오키나와", "나고야", "japan", "tokyo", "osaka"),
                "USD" to listOf("미국", "뉴욕", "하와이", "괌", "사이판", "로스앤젤레스", "LA", "샌프란시스코", "라스베이거스", "usa", "new york"),
                "EUR" to listOf("프랑스", "파리", "독일", "이탈리아", "로마", "스페인", "바르셀로나", "네덜란드", "포르투갈", "그리스", "오스트리아", "유럽"),
                "CNY" to listOf("중국", "베이징", "상하이", "칭다오"),
                "TWD" to listOf("대만", "타이베이", "가오슝", "타이중"),
                "HKD" to listOf("홍콩"),
                "THB" to listOf("태국", "방콕", "푸켓", "치앙마이"),
                "VND" to listOf("베트남", "다낭", "하노이", "호치민", "나트랑", "푸꾸옥"),
                "PHP" to listOf("필리핀", "세부", "보라카이", "마닐라"),
                "SGD" to listOf("싱가포르"),
                "MYR" to listOf("말레이시아", "쿠알라룸푸르", "코타키나발루"),
                "IDR" to listOf("인도네시아", "발리", "자카르타"),
                "GBP" to listOf("영국", "런던"),
                "AUD" to listOf("호주", "시드니", "멜버른"),
                "CAD" to listOf("캐나다", "밴쿠버", "토론토"),
                "CHF" to listOf("스위스"),
                "NZD" to listOf("뉴질랜드"),
            )
            val lowered = destination.lowercase()
            return rules.firstOrNull { (_, keywords) -> keywords.any { lowered.contains(it.lowercase()) } }?.let { find(it.first) } ?: won
        }

        /** 여행지 통화를 원 다음에 둔 고르기 순서 */
        fun ordered(destination: String): List<TMCurrency> {
            val suggested = suggested(destination)
            return listOf(won) + (if (suggested.isWon) emptyList() else listOf(suggested)) + all.filter { it != won && it != suggested }
        }
    }
}

/** "35,000원" */
val Int.wonText: String get() = "%,d원".format(this)

/** 금액 입력 칸의 글자를 세 자리마다 콤마로 맞춘다. 예: "1234567" → "1,234,567", "1234.5" → "1,234.5" (iOS TMAmountInput) */
object AmountInput {
    fun grouped(text: String, allowsDecimal: Boolean = false, maxIntegerDigits: Int = 10, maxFractionDigits: Int = 2): String {
        val integer = StringBuilder()
        val fraction = StringBuilder()
        var hasDot = false
        for (c in text) {
            if (c in '0'..'9') {
                if (hasDot) { if (fraction.length < maxFractionDigits) fraction.append(c) }
                else if (integer.length < maxIntegerDigits) integer.append(c)
            } else if (c == '.' && allowsDecimal && !hasDot) hasDot = true
        }
        // 앞쪽 0은 하나만 남긴다. ("007" → "7", "0.5" 는 그대로)
        while (integer.length > 1 && integer.startsWith("0")) integer.deleteCharAt(0)
        if (hasDot && integer.isEmpty()) integer.append('0')
        val grouped = StringBuilder()
        integer.forEachIndexed { index, c ->
            if (index > 0 && (integer.length - index) % 3 == 0) grouped.append(',')
            grouped.append(c)
        }
        return if (hasDot) "$grouped.$fraction" else grouped.toString()
    }

    /** 콤마를 뺀 숫자 */
    fun number(text: String): Double? = text.replace(",", "").toDoubleOrNull()

    /** 정수면 소수점 없이 ("3200", "3.5") */
    fun plain(value: Double): String = if (value == Math.rint(value)) value.toLong().toString() else value.toString()
}

/**
 * 경비 부담액 나누기: 정산 참여자 선택, 직접 정한 금액 고정, 남은 금액 균등 분배. (iOS ExpenseSplit)
 * 금액은 모두 정수 최소 단위로 다룬다. 서버와 같은 규칙: 남은 금액의 나머지는 id 순으로 앞사람부터 1씩 더 낸다.
 */
data class ExpenseSplit(
    /** 화면에 보이는 순서의 멤버 id */
    val memberIds: List<String>,
    val included: Set<String> = memberIds.toSet(),
    /** 직접 정한 금액 (최소 단위). 정산 참여자만 들어 있다. */
    val fixedAmounts: Map<String, Long> = emptyMap(),
    /** 총액 (최소 단위) */
    val total: Long = 0,
    /** 1 이면 금액 1단위, 100 이면 0.01단위가 최소 단위 */
    val scale: Int = 1,
) {
    sealed interface Issue {
        data object NoParticipants : Issue
        data class FixedExceedsTotal(val over: Long) : Issue
        /** 모두 직접 정했는데 합계가 총액보다 이만큼 적다(+) / 많다(-) */
        data class TotalMismatch(val diff: Long) : Issue
    }

    val participants: List<String> get() = memberIds.filter { it in included }
    val hasFixed: Boolean get() = fixedAmounts.isNotEmpty()
    fun isIncluded(id: String) = id in included
    fun isFixed(id: String) = fixedAmounts.containsKey(id)
    val fixedSum: Long get() = fixedAmounts.values.sum()

    /** 참여자별 부담액. 참여하지 않는 사람은 들어 있지 않다(= 0). */
    val amounts: Map<String, Long>
        get() {
            val result = fixedAmounts.toMutableMap()
            val auto = participants.filter { !fixedAmounts.containsKey(it) }.sortedWith(idOrder)
            if (auto.isEmpty()) return result
            val remaining = maxOf(0, total - fixedSum)
            val base = remaining / auto.size
            val remainder = remaining % auto.size
            auto.forEachIndexed { index, id -> result[id] = base + if (index < remainder) 1 else 0 }
            return result
        }

    fun amount(id: String): Long = amounts[id] ?: 0

    /** 저장을 막는 문제. 없으면 null */
    val issue: Issue?
        get() = when {
            included.isEmpty() -> Issue.NoParticipants
            fixedSum > total -> Issue.FixedExceedsTotal(fixedSum - total)
            included.size == fixedAmounts.size && fixedSum != total -> Issue.TotalMismatch(total - fixedSum)
            else -> null
        }

    /** 총액이나 단위가 바뀌면 직접 정한 금액은 그대로 두고 나머지만 다시 나눈다. */
    fun update(total: Long, scale: Int): ExpenseSplit {
        val fixed = if (scale != this.scale) fixedAmounts.mapValues { it.value * scale / this.scale } else fixedAmounts
        return copy(total = total, scale = scale, fixedAmounts = fixed)
    }

    /** 체크: 빼면 부담액과 고정 상태를 지우고, 다시 넣으면 자동 배분 대상이 된다. */
    fun toggle(id: String): ExpenseSplit = when {
        id in included -> copy(included = included - id, fixedAmounts = fixedAmounts - id)
        id in memberIds -> copy(included = included + id)
        else -> this
    }

    /** 금액을 직접 정한다. 이 금액은 고정되고, 나머지 사람에게 남은 금액이 다시 나뉜다. */
    fun setAmount(amount: Long, id: String): ExpenseSplit =
        if (id !in memberIds) this else copy(included = included + id, fixedAmounts = fixedAmounts + (id to maxOf(0, amount)))

    fun unfix(id: String) = copy(fixedAmounts = fixedAmounts - id)
    fun resetEvenly() = copy(fixedAmounts = emptyMap())

    companion object {
        /** 저장된 경비 되살리기: 참여자와 직접 정한 금액을 그대로 둔다. */
        fun restoring(memberIds: List<String>, shares: List<Triple<String, Long, Boolean>>, total: Long, scale: Int): ExpenseSplit {
            val members = memberIds.toSet()
            return ExpenseSplit(
                memberIds, shares.map { it.first }.toSet() intersect members,
                shares.filter { it.third && it.first in members }.associate { it.first to it.second }, total, scale,
            )
        }

        /** 정수로 계산할 최소 단위의 배수. 소수점 없는 통화의 정수 금액은 1, 그 밖에는 0.01단위(100). */
        fun scale(currency: TMCurrency, total: Double): Int = if (currency.fractionDigits == 0 && total == Math.rint(total)) 1 else 100

        fun minor(value: Double, scale: Int): Long = (value * scale).roundToLong()

        /** 나머지를 누구에게 줄지 정하는 순서. 서버처럼 숫자 id 순으로 비교한다. */
        val idOrder = Comparator<String> { a, b ->
            val x = a.toLongOrNull()
            val y = b.toLongOrNull()
            if (x != null && y != null) x.compareTo(y) else a.compareTo(b)
        }
    }
}

/** 지출 내역 날짜 묶음 (1일차, 2일차… / 여행 기간 밖 / 날짜 없음) */
data class ExpenseDayGroup(val date: String?, val dayIndex: Int?, val expenses: List<Expense>) {
    val id: String get() = date ?: "none"
    val total: Int get() = expenses.sumOf { it.amount }

    companion object {
        /** 여행 날짜 순서대로, 그다음 여행 기간 밖 날짜(날짜 순), 마지막에 날짜 없는 경비. 날짜를 기록한 경비가 없으면 null */
        fun group(expenses: List<Expense>, days: List<String>): List<ExpenseDayGroup>? {
            if (expenses.none { it.spentOn != null }) return null
            val byDate = expenses.filter { it.spentOn != null }.groupBy { it.spentOn!! }
            val groups = days.mapIndexedNotNull { index, day -> byDate[day]?.let { ExpenseDayGroup(day, index, it) } }.toMutableList()
            byDate.keys.filter { it !in days }.sorted().forEach { date -> groups += ExpenseDayGroup(date, null, byDate.getValue(date)) }
            val undated = expenses.filter { it.spentOn == null }
            if (undated.isNotEmpty()) groups += ExpenseDayGroup(null, null, undated)
            return groups
        }
    }
}
