package com.joonsby.travelmate.core.model

/** 영수증 사진에서 읽은 경비 정보 (iOS ReceiptReading). 기기 안에서 글자를 읽으므로 서버·AI 비용이 들지 않는다. */
data class ReceiptReading(
    /** 결제한 금액 (외화면 소수점이 있을 수 있다) */
    val amount: Double? = null,
    /** 가게 이름 */
    val merchant: String? = null,
    /** 결제한 날 "YYYY-MM-DD" */
    val date: String? = null,
) {
    val isEmpty: Boolean get() = amount == null && merchant == null && date == null
}

/** 영수증 글자 줄에서 합계 금액·가게 이름·날짜를 찾는다 (iOS ReceiptParser) */
object ReceiptParser {
    /** 금액이 적힌 줄의 이름표 (앞에 있을수록 실제 결제 금액에 가깝다) */
    private val totalKeywords = listOf(
        listOf("결제금액", "승인금액", "받을금액", "카드결제", "결제 금액", "승인 금액"),
        listOf("합계", "총액", "총금액", "총 금액", "합 계", "판매금액", "청구금액", "grand total", "total", "amount due", "合計", "お会計"),
    )

    /** 가게 이름이 아닌 줄 */
    private val nonMerchantWords = listOf(
        "영수증", "receipt", "카드", "사업자", "대표", "tel", "전화", "주소", "매출", "승인",
        "일시", "번호", "고객", "결제", "합계", "부가세", "과세", "면세", "포스", "pos", "주문",
    )

    fun parse(rawLines: List<String>): ReceiptReading {
        val lines = rawLines.map { it.trim() }.filter { it.isNotEmpty() }
        return ReceiptReading(totalAmount(lines), merchant(lines), date(lines))
    }

    private fun totalAmount(lines: List<String>): Double? {
        for (keywords in totalKeywords) {
            lines.forEachIndexed { index, line ->
                val lowered = line.lowercase().replace(" ", "")
                if (keywords.none { lowered.contains(it.lowercase().replace(" ", "")) }) return@forEachIndexed
                // 같은 줄에 금액이 없으면 바로 다음 줄에서 찾는다.
                val amount = amounts(line).maxOrNull() ?: lines.getOrNull(index + 1)?.let { amounts(it).maxOrNull() }
                if (amount != null) return amount
            }
        }
        // 이름표가 없으면 천 단위 쉼표가 있는 금액 중 가장 큰 것
        return lines.flatMap { amounts(it, requireGrouping = true) }.maxOrNull()
    }

    private val phonePattern = Regex("""\d{2,4}-\d{2,4}-\d{3,4}""")
    private val datePattern = Regex("""\d{4}[-./]\d{1,2}[-./]\d{1,2}""")
    private val timePattern = Regex("""\d{1,2}:\d{2}(:\d{2})?""")
    private val groupedPattern = Regex("""\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?""")
    private val anyPattern = Regex("""\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?""")

    /** 줄 안의 금액들. 전화번호·사업자번호(-), 카드번호(*), 날짜·시간은 뺀다. */
    fun amounts(line: String, requireGrouping: Boolean = false): List<Double> {
        if (line.contains("*") || phonePattern.containsMatchIn(line)) return emptyList()
        val cleaned = timePattern.replace(datePattern.replace(line, " "), " ")
        return (if (requireGrouping) groupedPattern else anyPattern).findAll(cleaned).mapNotNull { match ->
            // 0원, 너무 큰 숫자(바코드·카드 승인번호 등)는 금액이 아니다.
            match.value.replace(",", "").toDoubleOrNull()?.takeIf { it > 0 && it < 100_000_000 }
        }.toList()
    }

    private fun merchant(lines: List<String>): String? {
        // "상호: ○○", "가맹점명 ○○"
        for (line in lines) {
            for (label in listOf("상호명", "상호", "가맹점명", "가맹점", "매장명", "store")) {
                val start = line.indexOf(label, ignoreCase = true).takeIf { it >= 0 } ?: continue
                val value = line.substring(start + label.length).trim(' ', ':', '：', '-')
                if (isMerchantLike(value)) return value.take(30)
            }
        }
        // 없으면 위쪽 몇 줄 중 가게 이름처럼 보이는 첫 줄
        return lines.take(6).firstOrNull(::isMerchantLike)?.take(30)
    }

    private fun isMerchantLike(text: String): Boolean {
        val lowered = text.lowercase()
        if (text.length !in 2..30 || text.none { it.isLetter() }) return false
        if (nonMerchantWords.any { lowered.contains(it) }) return false
        // 숫자가 대부분이면 (전화번호·금액) 가게 이름이 아니다.
        return text.count { it.isDigit() } * 2 < text.length
    }

    private val receiptDate = Regex("""(20\d{2})\s*[-./년]\s*(\d{1,2})\s*[-./월]\s*(\d{1,2})""")

    private fun date(lines: List<String>): String? {
        for (line in lines) {
            val match = receiptDate.find(line) ?: continue
            val (y, m, d) = match.destructured
            val month = m.toInt()
            val day = d.toInt()
            if (month !in 1..12 || day !in 1..31) continue
            return "%04d-%02d-%02d".format(y.toInt(), month, day)
        }
        return null
    }
}

/** 가게 이름으로 분류를 짐작한다 (모르면 null) */
fun ExpenseCategory.Companion.guess(merchant: String): ExpenseCategory? = when (PlaceIcon.guess(merchant)) {
    PlaceIcon.Food, PlaceIcon.Cafe -> ExpenseCategory.Food
    PlaceIcon.Airport, PlaceIcon.Ferry, PlaceIcon.Train, PlaceIcon.Drive, PlaceIcon.Bike -> ExpenseCategory.Transport
    PlaceIcon.Stay -> ExpenseCategory.Lodging
    PlaceIcon.Market -> ExpenseCategory.Shopping
    PlaceIcon.Beach, PlaceIcon.Sunrise, PlaceIcon.Nature, PlaceIcon.Sight, PlaceIcon.Mountain -> ExpenseCategory.Activity
    PlaceIcon.Place -> null
}
