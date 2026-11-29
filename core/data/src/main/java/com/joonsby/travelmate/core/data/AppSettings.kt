package com.joonsby.travelmate.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** 설정의 화면 모드. 저장 키와 값은 iOS 와 같다 (tm.appearance = system | light | dark). */
enum class Appearance(val storageValue: String, val title: String) {
    System("system", "시스템 설정"),
    Light("light", "라이트"),
    Dark("dark", "다크");

    companion object {
        fun from(value: String?): Appearance = entries.firstOrNull { it.storageValue == value } ?: System
    }
}

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** 이 기기에만 저장하는 앱 설정값 */
@Singleton
class AppSettings @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.settingsStore

    val appearance: Flow<Appearance> = store.data.map { Appearance.from(it[APPEARANCE]) }

    suspend fun setAppearance(value: Appearance) {
        store.edit { it[APPEARANCE] = value.storageValue }
    }

    /** AI 기능(일정 짜기·주변 추천)에 정보를 보내는 데 동의했는지. 이 기기에만 저장한다. (iOS AIConsent) */
    val aiConsent: Flow<Boolean> = store.data.map { it[AI_CONSENT] == true }

    suspend fun setAIConsent(granted: Boolean) {
        store.edit { it[AI_CONSENT] = granted }
    }

    // 채팅 (iOS AppPreferences: 이 기기에만 저장)

    /** 채팅 글자 크기: small | medium | large */
    val chatTextSize: Flow<String> = store.data.map { it[CHAT_TEXT_SIZE] ?: "medium" }
    suspend fun setChatTextSize(value: String) { store.edit { it[CHAT_TEXT_SIZE] = value } }

    /** 채팅 기본 배경 (iOS ChatBackground rawValue) */
    val chatBackground: Flow<String> = store.data.map { it[CHAT_BACKGROUND] ?: "standard" }
    suspend fun setChatBackground(value: String) { store.edit { it[CHAT_BACKGROUND] = value } }

    /** 보내는 사진 화질: standard(긴 변 2048) | high(4096) */
    val photoQuality: Flow<String> = store.data.map { it[PHOTO_QUALITY] ?: "standard" }
    suspend fun setPhotoQuality(value: String) { store.edit { it[PHOTO_QUALITY] = value } }

    /** 동영상 자동 재생 (기본 켜짐) */
    val videoAutoplay: Flow<Boolean> = store.data.map { it[VIDEO_AUTOPLAY] ?: true }
    suspend fun setVideoAutoplay(value: Boolean) { store.edit { it[VIDEO_AUTOPLAY] = value } }

    private companion object {
        val CHAT_TEXT_SIZE = stringPreferencesKey("tm.chatTextSize")
        val CHAT_BACKGROUND = stringPreferencesKey("tm.chatBackground")
        val PHOTO_QUALITY = stringPreferencesKey("tm.photoQuality")
        val VIDEO_AUTOPLAY = booleanPreferencesKey("tm.videoAutoplay")
        val APPEARANCE = stringPreferencesKey("tm.appearance")
        val AI_CONSENT = booleanPreferencesKey("tm.aiConsent.v1")
    }
}
