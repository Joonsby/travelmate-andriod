package com.joonsby.travelmate.feature.trips.chat

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** 화면이 앱 전체 채팅 상태(ChatStore)를 받아 가는 통로: `hiltViewModel<ChatViewModel>().store` */
@HiltViewModel
class ChatViewModel @Inject constructor(val store: ChatStore) : ViewModel()
