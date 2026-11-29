package com.joonsby.travelmate.core.model

/** 정산 계좌로 고를 수 있는 국내 금융기관 목록과 계좌번호 도우미 (iOS BankDirectory). 서버는 은행 이름을 20자까지 받는다. */
object BankDirectory {
    data class Group(val title: String, val names: List<String>)

    /** 은행 배지에 쓸 짧은 이름과 대표색 (공식 로고 대신) */
    data class Brand(val short: String, val background: Long, val foreground: Long)

    /** 금융기관 로고 (앱 assets 경로). fills 면 배지를 꽉 채우고, 아니면 흰 바탕 가운데에 둔다 */
    data class Logo(val asset: String, val fills: Boolean)

    /** 로고 (iOS BankLogos 와 같은 파일·연결). 없으면 null → 글자 배지 */
    fun logo(name: String): Logo? = logos[canonicalName(name) ?: name]

    private val logos: Map<String, Logo> = mapOf(
        "KDB산업은행" to Logo("banklogos/b002.svg", fills = true),
        "IBK기업은행" to Logo("banklogos/b003.svg", fills = true),
        "KB국민은행" to Logo("banklogos/b004.svg", fills = true),
        "수협은행" to Logo("banklogos/b007.svg", fills = true),
        "NH농협은행" to Logo("banklogos/b011.svg", fills = true),
        "우리은행" to Logo("banklogos/b020.svg", fills = true),
        "SC제일은행" to Logo("banklogos/b023.svg", fills = true),
        "한국씨티은행" to Logo("banklogos/b027.svg", fills = true),
        "부산은행" to Logo("banklogos/b032.svg", fills = true),
        "광주은행" to Logo("banklogos/jbgroup.png", fills = false),
        "제주은행" to Logo("banklogos/b035.svg", fills = true),
        "전북은행" to Logo("banklogos/jbgroup.png", fills = false),
        "경남은행" to Logo("banklogos/b039.svg", fills = true),
        "신협" to Logo("banklogos/b048.svg", fills = true),
        "저축은행" to Logo("banklogos/b050.svg", fills = true),
        "산림조합" to Logo("banklogos/b064.svg", fills = true),
        "우체국" to Logo("banklogos/b071.svg", fills = true),
        "하나은행" to Logo("banklogos/b081.svg", fills = true),
        "신한은행" to Logo("banklogos/b088.svg", fills = true),
        "케이뱅크" to Logo("banklogos/b089.svg", fills = true),
        "카카오뱅크" to Logo("banklogos/b090.svg", fills = true),
        "토스뱅크" to Logo("banklogos/b092.svg", fills = true),
        "지역농축협" to Logo("banklogos/b011.svg", fills = true),
        "지역수협" to Logo("banklogos/b007.svg", fills = true),
        "HSBC은행" to Logo("banklogos/b054.svg", fills = true),
        "도이치은행" to Logo("banklogos/b055.svg", fills = true),
        "BOA은행" to Logo("banklogos/b060.svg", fills = true),
        "중국은행" to Logo("banklogos/b062.svg", fills = true),
        "중국건설은행" to Logo("banklogos/b063.svg", fills = true),
        "유안타증권" to Logo("banklogos/b209.svg", fills = true),
        "KB증권" to Logo("banklogos/b218.svg", fills = true),
        "삼성증권" to Logo("banklogos/b240.svg", fills = true),
        "한국투자증권" to Logo("banklogos/b243.svg", fills = true),
        "NH투자증권" to Logo("banklogos/b247.svg", fills = true),
        "교보증권" to Logo("banklogos/b261.svg", fills = true),
        "현대차증권" to Logo("banklogos/b263.svg", fills = true),
        "키움증권" to Logo("banklogos/b264.svg", fills = true),
        "SK증권" to Logo("banklogos/b266.svg", fills = true),
        "대신증권" to Logo("banklogos/b267.svg", fills = true),
        "한화투자증권" to Logo("banklogos/hanwhais.png", fills = false),
        "새마을금고" to Logo("banklogos/mg.png", fills = false),
        "LS증권" to Logo("banklogos/lssec.svg", fills = false),
        "미래에셋증권" to Logo("banklogos/miraeasset.png", fills = false),
        "중국공상은행" to Logo("banklogos/icbc.png", fills = false),
        "BNP파리바은행" to Logo("banklogos/bnp.png", fills = false),
        "아이엠뱅크" to Logo("banklogos/imgroup.png", fills = false),
        "iM증권" to Logo("banklogos/imgroup.png", fills = false),
        "상상인증권" to Logo("banklogos/sangsangin.png", fills = false),
        "다올투자증권" to Logo("banklogos/daol.png", fills = false),
        "하나증권" to Logo("banklogos/b270.svg", fills = true),
        "토스증권" to Logo("banklogos/b271.svg", fills = true),
        "신한투자증권" to Logo("banklogos/b278.svg", fills = true),
        "유진투자증권" to Logo("banklogos/b280.svg", fills = true),
        "메리츠증권" to Logo("banklogos/b287.svg", fills = true),
        "카카오페이증권" to Logo("banklogos/b288.svg", fills = true),
        "부국증권" to Logo("banklogos/b290.svg", fills = true),
        "신영증권" to Logo("banklogos/b291.svg", fills = true),
        "IBK투자증권" to Logo("banklogos/b003.svg", fills = true),
        "BNK투자증권" to Logo("banklogos/b032.svg", fills = true),
        "JP모간체이스은행" to Logo("banklogos/jpmc.png", fills = true),
    )

    /** 계좌번호 자릿수 (하이픈 제외) */
    val accountDigits = 8..16

    const val SECURITIES_TITLE = "증권사"

    val groups: List<Group> = listOf(
        Group("은행", listOf(
            "KB국민은행", "신한은행", "우리은행", "하나은행", "NH농협은행", "IBK기업은행",
            "카카오뱅크", "토스뱅크", "케이뱅크", "SC제일은행", "한국씨티은행", "KDB산업은행", "수협은행",
            "아이엠뱅크", "부산은행", "경남은행", "광주은행", "전북은행", "제주은행",
        )),
        Group("서민금융·우체국", listOf(
            "새마을금고", "신협", "우체국", "저축은행", "지역농축협", "지역수협", "산림조합",
        )),
        Group("외국계 은행", listOf(
            "HSBC은행", "도이치은행", "BOA은행", "JP모간체이스은행", "BNP파리바은행", "중국공상은행", "중국은행", "중국건설은행",
        )),
        Group(SECURITIES_TITLE, listOf(
            "미래에셋증권", "삼성증권", "한국투자증권", "NH투자증권", "KB증권", "키움증권", "신한투자증권", "하나증권",
            "대신증권", "메리츠증권", "유안타증권", "교보증권", "한화투자증권", "SK증권", "유진투자증권", "현대차증권",
            "iM증권", "LS증권", "IBK투자증권", "BNK투자증권", "신영증권", "부국증권", "다올투자증권", "상상인증권",
            "토스증권", "카카오페이증권",
        )),
    )

    val allNames: List<String> = groups.flatMap { it.names }

    /** 은행 선택 시트의 증권사 탭 목록 */
    val securities: List<String> = groups.first { it.title == SECURITIES_TITLE }.names

    /** 은행 선택 시트의 은행 탭 목록 (증권사 외 전부) */
    val banks: List<String> = groups.filter { it.title != SECURITIES_TITLE }.flatMap { it.names }

    /** 예전에 직접 입력한 이름("국민", "대구은행")을 목록의 이름으로 맞춘다. 맞출 수 없으면 null */
    fun canonicalName(name: String): String? {
        val trimmed = name.trim()
        if (trimmed in allNames) return trimmed
        return aliases[trimmed.replace(" ", "")]
    }

    // 은행별 계좌번호 자리 나눔 (자릿수 → 묶음)
    private val groupings: Map<String, Map<Int, List<Int>>> = mapOf(
        "KB국민은행" to mapOf(14 to listOf(6, 2, 6), 12 to listOf(3, 2, 4, 3)),
        "신한은행" to mapOf(12 to listOf(3, 3, 6), 11 to listOf(3, 2, 6)),
        "우리은행" to mapOf(13 to listOf(4, 3, 6)),
        "하나은행" to mapOf(14 to listOf(3, 6, 5)),
        "NH농협은행" to mapOf(13 to listOf(3, 4, 4, 2), 14 to listOf(3, 4, 4, 3)),
        "IBK기업은행" to mapOf(14 to listOf(3, 6, 2, 3)),
        "카카오뱅크" to mapOf(13 to listOf(4, 2, 7)),
        "토스뱅크" to mapOf(12 to listOf(4, 4, 4)),
        "케이뱅크" to mapOf(12 to listOf(3, 3, 6)),
        "SC제일은행" to mapOf(11 to listOf(3, 2, 6)),
        "새마을금고" to mapOf(13 to listOf(4, 2, 7)),
        "신협" to mapOf(12 to listOf(3, 3, 6)),
        "우체국" to mapOf(14 to listOf(6, 2, 6)),
    )

    /** 숫자만 남긴 계좌번호 */
    fun digits(text: String): String = text.filter { it in '0'..'9' }

    /** 화면에 보일 계좌번호: 은행과 자릿수를 알면 하이픈으로 나누고, 모르면 받은 그대로. partial 이면 입력 중인 번호도 앞에서부터 나눈다. */
    fun displayNumber(number: String, bank: String?, partial: Boolean = false): String {
        val digits = digits(number)
        val name = bank?.let { canonicalName(it) ?: it } ?: return number
        val patterns = groupings[name] ?: return number
        val pattern = patterns[digits.length]
            ?: if (partial) patterns.maxBy { it.key }.takeIf { digits.length < it.key }?.value else null
        pattern ?: return number
        val parts = mutableListOf<String>()
        var rest = digits
        for (size in pattern) {
            if (rest.isEmpty()) break
            parts += rest.take(size)
            rest = rest.drop(size)
        }
        if (rest.isNotEmpty()) parts += rest
        return parts.joinToString("-")
    }

    // 많이 쓰는 순서 (자릿수만으로 고를 때 앞에 둔다)
    private val suggestionOrder = listOf(
        "KB국민은행", "신한은행", "우리은행", "하나은행", "NH농협은행", "카카오뱅크", "토스뱅크", "IBK기업은행",
        "케이뱅크", "우체국", "새마을금고", "신협", "SC제일은행",
    )

    // 앞자리로 꽤 확실하게 알 수 있는 은행
    private val prefixHints: List<Pair<String, String>> = listOf(
        "3333" to "카카오뱅크", "3355" to "카카오뱅크", "3388" to "카카오뱅크", "7777" to "카카오뱅크", "7979" to "카카오뱅크",
        "1000" to "토스뱅크", "1001" to "토스뱅크", "1908" to "토스뱅크",
        "1002" to "우리은행",
        "110" to "신한은행",
        "9002" to "새마을금고", "9003" to "새마을금고", "9100" to "새마을금고",
        "301" to "NH농협은행", "302" to "NH농협은행", "312" to "NH농협은행",
        "351" to "NH농협은행", "352" to "NH농협은행", "356" to "NH농협은행",
    )

    /** 입력한 계좌번호로 은행 후보를 고른다. 앞자리가 맞는 은행 먼저, 그다음 자릿수가 맞는 은행을 많이 쓰는 순서로. */
    fun suggestedBanks(number: String, limit: Int = 3): List<String> {
        val digits = digits(number)
        if (digits.length < 4) return emptyList()
        fun score(bank: String): Int {
            val lengths = groupings[bank]?.keys.orEmpty()
            val longest = lengths.maxOrNull() ?: return 0
            if (digits.length > longest) return 0
            var score = if (digits.length in lengths) 10 else 1
            if (prefixHints.any { it.second == bank && digits.startsWith(it.first) }) score += 100
            return score
        }
        return suggestionOrder
            .map { it to score(it) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    /** 추천 버튼에 쓰는 짧은 이름 ("KB국민은행" → "KB국민") */
    fun shortName(name: String): String =
        if (name.endsWith("은행") && name.length > 3) name.dropLast(2) else name

    /** 은행 선택 격자에 쓰는 짧은 이름 (은행 이름이 짧으면 그대로) */
    fun gridLabel(name: String): String =
        if (name.endsWith("은행") && name.length > 4) name.dropLast(2) else name

    /** 은행 선택 시트 검색: 이름에 검색어가 들어 있거나 예전 이름으로 맞는 기관 */
    fun search(query: String): List<String> {
        val key = query.trim().replace(" ", "")
        if (key.isEmpty()) return allNames
        return allNames.filter { it.contains(key, ignoreCase = true) || canonicalName(key) == it }
    }

    data class Pasted(val bank: String?, val number: String?)

    /** 은행 앱에서 복사한 "국민 123456-01-234567 홍길동" 같은 글에서 은행과 계좌번호(8자리 이상)를 찾는다. */
    fun parsePasted(text: String): Pasted {
        val compact = text.replace(" ", "")
        // 긴 이름부터 찾아야 "KB국민은행" 이 "국민" 보다 먼저 맞는다.
        val candidates = (allNames.map { it to it } + aliases.map { it.key to it.value })
            .sortedByDescending { it.first.length }
        val bank = candidates.firstOrNull { compact.contains(it.first, ignoreCase = true) }?.second

        // 숫자·하이픈 덩어리와, 그 덩어리 바로 뒤가 빈칸이었는지
        val runs = mutableListOf<Pair<String, Boolean>>()
        val current = StringBuilder()
        fun close(spaceAfter: Boolean) {
            val d = digits(current.toString())
            if (d.isNotEmpty()) runs += d to spaceAfter
            current.clear()
        }
        for (c in text) {
            if (c in '0'..'9' || c == '-') {
                current.append(c)
            } else {
                close(spaceAfter = c == ' ')
                if (c != ' ') runs += "" to false // 다른 글자는 덩어리를 끊는다
            }
        }
        close(spaceAfter = false)

        var best = ""
        var index = 0
        while (index < runs.size) {
            var joined = runs[index].first
            var next = index
            while (runs[next].second && next + 1 < runs.size && runs[next + 1].first.isNotEmpty() &&
                joined.length + runs[next + 1].first.length <= accountDigits.last
            ) {
                next += 1
                joined += runs[next].first
            }
            if (joined.length > best.length) best = joined
            // 이어 붙인 덩어리 다음부터 본다. (뒤의 금액까지 붙지 않게)
            index = next + 1
        }
        return Pasted(bank, best.takeIf { it.length >= 8 })
    }

    /** 은행 배지의 짧은 이름과 색. 목록에 색이 없으면 이름 앞 두 글자, 연한 파랑 */
    fun brand(name: String): Brand {
        val canonical = canonicalName(name) ?: name
        brands[canonical]?.let { return it }
        val short = if (canonical.endsWith("증권")) canonical.dropLast(2).take(2) else canonical.take(2)
        return Brand(short, 0xE3F0FD, 0x1E6FC0)
    }

    /** 배지 글자: 공백·기호를 뺀 앞 두 글자 (코드 포인트 단위라 이모지가 끊기지 않는다). 없으면 "?" */
    fun fallbackText(name: String): String {
        val points = name.codePoints().toArray().filter { !Character.isWhitespace(it) }
        val meaningful = points.filter { Character.isLetterOrDigit(it) }
        val chosen = meaningful.ifEmpty { points }
        if (chosen.isEmpty()) return "?"
        return chosen.take(2).joinToString("") { String(Character.toChars(it)) }
    }

    private val brands: Map<String, Brand> = mapOf(
        "KB국민은행" to Brand("KB", 0xFFBC00, 0x3D2E00),
        "신한은행" to Brand("신한", 0x0046FF, 0xFFFFFF),
        "우리은행" to Brand("우리", 0x0067AC, 0xFFFFFF),
        "하나은행" to Brand("하나", 0x00857A, 0xFFFFFF),
        "NH농협은행" to Brand("NH", 0x1AAB4B, 0xFFFFFF),
        "IBK기업은행" to Brand("IBK", 0x1D5AA8, 0xFFFFFF),
        "카카오뱅크" to Brand("카카오", 0xFFE300, 0x191919),
        "토스뱅크" to Brand("토스", 0x0064FF, 0xFFFFFF),
        "케이뱅크" to Brand("K", 0x1A1F71, 0xFFFFFF),
        "SC제일은행" to Brand("SC", 0x0473EA, 0xFFFFFF),
        "한국씨티은행" to Brand("씨티", 0x056DAE, 0xFFFFFF),
        "KDB산업은행" to Brand("KDB", 0x0054A6, 0xFFFFFF),
        "수협은행" to Brand("수협", 0x0072BC, 0xFFFFFF),
        "아이엠뱅크" to Brand("iM", 0x00A0B0, 0xFFFFFF),
        "부산은행" to Brand("BNK", 0xD6001C, 0xFFFFFF),
        "경남은행" to Brand("BNK", 0xD6001C, 0xFFFFFF),
        "광주은행" to Brand("광주", 0x0F4C9C, 0xFFFFFF),
        "전북은행" to Brand("전북", 0x0F4C9C, 0xFFFFFF),
        "제주은행" to Brand("제주", 0x0046FF, 0xFFFFFF),
        "새마을금고" to Brand("MG", 0x0A58A8, 0xFFFFFF),
        "신협" to Brand("신협", 0x0B5BAA, 0xFFFFFF),
        "우체국" to Brand("우체국", 0xE2231A, 0xFFFFFF),
        "토스증권" to Brand("토스", 0x0064FF, 0xFFFFFF),
        "카카오페이증권" to Brand("카카오", 0xFFE300, 0x191919),
    )

    private val aliases: Map<String, String> = linkedMapOf(
        "국민" to "KB국민은행", "국민은행" to "KB국민은행", "KB국민" to "KB국민은행", "KB" to "KB국민은행",
        "신한" to "신한은행", "우리" to "우리은행", "하나" to "하나은행",
        "농협" to "NH농협은행", "농협은행" to "NH농협은행", "NH농협" to "NH농협은행", "NH" to "NH농협은행",
        "기업" to "IBK기업은행", "기업은행" to "IBK기업은행", "IBK" to "IBK기업은행",
        "카카오" to "카카오뱅크", "토스" to "토스뱅크", "케이" to "케이뱅크", "K뱅크" to "케이뱅크",
        "SC제일" to "SC제일은행", "SC" to "SC제일은행", "제일은행" to "SC제일은행",
        "씨티" to "한국씨티은행", "씨티은행" to "한국씨티은행",
        "산업" to "KDB산업은행", "산업은행" to "KDB산업은행", "수협" to "수협은행",
        "대구" to "아이엠뱅크", "대구은행" to "아이엠뱅크", "iM뱅크" to "아이엠뱅크", "DGB대구은행" to "아이엠뱅크",
        "부산" to "부산은행", "경남" to "경남은행", "광주" to "광주은행", "전북" to "전북은행", "제주" to "제주은행",
        "새마을" to "새마을금고", "신협은행" to "신협", "우체국은행" to "우체국",
    )
}
