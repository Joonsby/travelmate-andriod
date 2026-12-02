package com.joonsby.travelmate.feature.trips.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import com.joonsby.travelmate.core.model.TripMember

internal object ChatMentions {
    fun candidates(draft: TextFieldValue, members: List<TripMember>): List<TripMember> {
        val cursor = draft.selection.max
        val start = queryStart(draft.text, cursor) ?: return emptyList()
        val query = draft.text.substring(start + 1, cursor)
        if (members.none { it.nickname.startsWith(query, ignoreCase = true) }) return emptyList()
        return members.filter { it.nickname.contains(query, ignoreCase = true) }
            .sortedByDescending { it.nickname.startsWith(query, ignoreCase = true) }
    }

    fun insert(draft: TextFieldValue, nickname: String): TextFieldValue {
        val cursor = draft.selection.max
        val start = queryStart(draft.text, cursor) ?: return draft
        val token = "@$nickname "
        // 새 입력 상태에서는 기존 IME 조합을 끝낸다.
        return TextFieldValue(draft.text.replaceRange(start, cursor, token), TextRange(start + token.length))
    }

    private fun queryStart(text: String, cursor: Int): Int? {
        val start = text.take(cursor).lastIndexOf('@')
        if (start < 0 || (start > 0 && !text[start - 1].isWhitespace())) return null
        if (cursor - start > 21 || text.substring(start + 1, cursor).any { it == '\n' || it == '\r' }) return null
        return start
    }

    fun ranges(text: String, names: List<String>): List<IntRange> {
        val sortedNames = names.filter(String::isNotEmpty).distinct().sortedByDescending(String::length)
        val matches = mutableListOf<IntRange>()
        var index = text.indexOf('@')
        while (index >= 0) {
            val name = sortedNames.firstOrNull { name ->
                val end = index + 1 + name.length
                (index == 0 || text[index - 1].isWhitespace()) &&
                    text.startsWith(name, index + 1, ignoreCase = true) &&
                    text.getOrNull(end)?.isLetterOrDigit() != true
            }
            if (name != null) matches += index until index + 1 + name.length
            index = text.indexOf('@', index + 1 + (name?.length ?: 0))
        }
        return matches
    }

    fun ids(text: String, members: List<TripMember>): List<String> =
        ranges(text, members.map { it.nickname }).flatMap { range ->
            val nickname = text.substring(range.first + 1, range.last + 1)
            members.filter { it.nickname.equals(nickname, ignoreCase = true) }.map { it.id }
        }.distinct()

    fun highlight(text: AnnotatedString, names: List<String>, color: Color): AnnotatedString {
        val ranges = ranges(text.text, names)
        if (ranges.isEmpty()) return text
        val style = SpanStyle(color = color, fontWeight = FontWeight.Bold)
        return AnnotatedString.Builder(text).apply {
            ranges.forEach { addStyle(style, it.first, it.last + 1) }
        }.toAnnotatedString()
    }

    fun expandDeletion(old: TextFieldValue, new: TextFieldValue, names: List<String>): TextFieldValue {
        if (new.text.isEmpty() || new.text.length > old.text.length || old.text == new.text) return new
        val prefix = old.text.commonPrefixWith(new.text).length
        val suffix = old.text.drop(prefix).commonSuffixWith(new.text.drop(prefix)).length
        val end = old.text.length - suffix
        if (new.text.length == old.text.length && end - prefix != 1) return new
        val touched = ranges(old.text, names).filter { it.first < end && it.last >= prefix }
        if (touched.isEmpty()) return new
        val start = minOf(prefix, touched.first().first)
        val finish = maxOf(end, touched.last().last + 1)
        return TextFieldValue(old.text.removeRange(start, finish), TextRange(start))
    }
}
