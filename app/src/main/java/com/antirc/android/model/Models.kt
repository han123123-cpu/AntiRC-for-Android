package com.antirc.android.model

import java.util.UUID

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class ConnectionRecord(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val googleSessionIndex: String? = null,
    val lastConnectedAt: Long = System.currentTimeMillis()
)

data class AppSettings(
    val keepScreenOn: Boolean = true,
    val desktopUserAgent: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

data class ChatMessage(
    val id: String,
    val role: String, // "user" | "assistant"
    val text: String
)

data class ConversationSnapshot(
    val status: String = "waiting", // "waiting" | "ready" | "login"
    val title: String = "",
    val isGenerating: Boolean = false,
    val messages: List<ChatMessage> = emptyList()
)
