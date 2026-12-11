package com.antirc.android.utils

import android.net.Uri

object UrlHelper {

    /**
     * 构造标准 Chrome User-Agent，去除 Android WebView 默认的 "; wv" 标记，
     * 避免触发 Google 登录页面的 403 disallowed_useragent 拦截。
     */
    fun buildSafeUserAgent(defaultUserAgent: String, desktopMode: Boolean): String {
        if (desktopMode) {
            return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        }
        return defaultUserAgent
            .replace("; wv", "")
            .replace(Regex("Version/\\d+\\.\\d+\\s"), "")
    }

    /**
     * 补全用户输入的 URL 协议头。局域网/本地地址默认 http://，外网默认 https://。
     */
    fun sanitizeUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return trimmed
        }
        return if (isLocalAddress(trimmed)) "http://$trimmed" else "https://$trimmed"
    }

    fun isValidUrl(input: String): Boolean {
        val sanitized = sanitizeUrl(input)
        return try {
            val uri = Uri.parse(sanitized)
            (uri.scheme == "http" || uri.scheme == "https") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    /**
     * 提取链接中的 Google 多账户编号 (/u/<index>/)。
     */
    fun extractGoogleSessionIndex(url: String): String? {
        return try {
            val path = Uri.parse(url).path ?: return null
            val match = Regex("^/u/(\\d+)(?:/|\$)").find(path)
            match?.groupValues?.getOrNull(1)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 在连接前根据已保存的 googleSessionIndex 恢复 /u/<index>/r/... 路径。
     */
    fun prepareConnectionUrl(rawUrl: String, savedSessionIndex: String?): String {
        val sanitized = sanitizeUrl(rawUrl)
        if (savedSessionIndex.isNullOrBlank()) return sanitized
        return try {
            val uri = Uri.parse(sanitized)
            if (uri.host?.lowercase() != "antigravity.google.com") return sanitized
            val path = uri.path ?: return sanitized
            if (path.startsWith("/u/")) return sanitized
            if (!path.startsWith("/r/")) return sanitized
            uri.buildUpon().path("/u/$savedSessionIndex$path").build().toString()
        } catch (_: Exception) {
            sanitized
        }
    }

    /**
     * 从剪贴板文本中提取潜在的 Antigravity Remote URL。
     */
    fun extractRemoteUrlFromClipboard(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val regex = Regex("https?://[^\\s]+")
        val match = regex.find(text.trim())?.value ?: return null
        return if (match.contains("antigravity.google.com") || isValidUrl(match)) match else null
    }

    private fun isLocalAddress(input: String): Boolean {
        val candidate = if (input.contains("://")) input else "http://$input"
        val host = Uri.parse(candidate).host?.lowercase() ?: return false
        if (host == "localhost" || host.endsWith(".local") || host == "::1") return true
        val parts = host.split(".")
        if (parts.size != 4) return false
        val nums = parts.map { it.toIntOrNull() ?: return false }
        if (nums.any { it !in 0..255 }) return false
        val a = nums[0]
        val b = nums[1]
        return a == 127 || a == 10 || (a == 192 && b == 168) || (a == 172 && b in 16..31)
    }
}
