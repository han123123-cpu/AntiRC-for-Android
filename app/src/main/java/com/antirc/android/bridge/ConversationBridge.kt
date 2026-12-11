package com.antirc.android.bridge

import android.content.Context
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.antirc.android.model.ChatMessage
import com.antirc.android.model.ConversationSnapshot
import org.json.JSONObject

class ConversationBridge(
    private val context: Context,
    private val onSnapshotUpdated: (ConversationSnapshot) -> Unit,
    private val onZhTranslatedCount: (Int) -> Unit = {}
) {
    @JavascriptInterface
    fun postSnapshot(jsonString: String) {
        try {
            val obj = JSONObject(jsonString)
            val status = obj.optString("status", "waiting")
            val title = obj.optString("title", "")
            val isGenerating = obj.optBoolean("isGenerating", false)
            val msgArray = obj.optJSONArray("messages")
            val messages = buildList {
                if (msgArray != null) {
                    for (i in 0 until msgArray.length()) {
                        val item = msgArray.getJSONObject(i)
                        add(
                            ChatMessage(
                                id = item.optString("id", "msg-$i"),
                                role = item.optString("role", "assistant"),
                                text = item.optString("text", "")
                            )
                        )
                    }
                }
            }
            onSnapshotUpdated(
                ConversationSnapshot(
                    status = status,
                    title = title,
                    isGenerating = isGenerating,
                    messages = messages
                )
            )
        } catch (_: Exception) {
            // 忽略畸形快照
        }
    }

    @JavascriptInterface
    fun getZhDictChunkCount(): Int {
        return getOrLoadDictChunks(context).size
    }

    @JavascriptInterface
    fun getZhDictChunk(index: Int): String {
        val chunks = getOrLoadDictChunks(context)
        return if (index in chunks.indices) chunks[index] else ""
    }

    @JavascriptInterface
    fun onZhEngineReady(translatedCount: Int) {
        onZhTranslatedCount(translatedCount)
    }

    @JavascriptInterface
    fun log(message: String) {
        Log.d("AntiRCBridge", message)
    }

    companion object {
        const val JS_INTERFACE_NAME = "AndroidBridge"
        private const val DICT_CHUNK_SIZE = 32_000

        @Volatile
        private var cachedDictChunks: List<String>? = null

        fun preloadDictionary(context: Context) {
            getOrLoadDictChunks(context.applicationContext)
        }

        private fun getOrLoadDictChunks(context: Context): List<String> {
            cachedDictChunks?.let { return it }
            synchronized(this) {
                cachedDictChunks?.let { return it }
                val loaded = try {
                    val json = context.assets.open("antigravity-dict-zh.json").bufferedReader().use { it.readText() }
                    val list = ArrayList<String>((json.length / DICT_CHUNK_SIZE) + 1)
                    var pos = 0
                    while (pos < json.length) {
                        val end = minOf(pos + DICT_CHUNK_SIZE, json.length)
                        list.add(json.substring(pos, end))
                        pos = end
                    }
                    list
                } catch (e: Exception) {
                    Log.e("AntiRCBridge", "Failed to load antigravity-dict-zh.json", e)
                    emptyList()
                }
                cachedDictChunks = loaded
                return loaded
            }
        }

        /**
         * 专为移动端 WebView 打造的轻量极速汉化引擎（约 5KB）：
         * - 通过 AndroidBridge 分片拉取完整 6,300+ 社区词典，彻底规避 WebView evaluateJavascript / Binder 大小限制
         * - 自动覆盖主文档、子 iframe 与 ShadowDOM，并避开代码和聊天正文
         */
        val ZH_TRANSLATOR_ENGINE_SCRIPT = """
            (function() {
                try {
                    if (location.hostname === 'accounts.google.com') return;
                    if (window.__antircZhRunning) {
                        if (typeof window.__antircZhScan === 'function') window.__antircZhScan();
                        return;
                    }
                    var bridge = window.$JS_INTERFACE_NAME;
                    if (!bridge) {
                        try { bridge = window.top && window.top.$JS_INTERFACE_NAME; } catch (_) {}
                    }
                    if (!bridge || typeof bridge.getZhDictChunkCount !== 'function') return;

                    window.__antircZhRunning = true;

                    var exactDict = null;
                    var lowerDict = null;
                    var totalTranslated = 0;

                    function ensureDict() {
                        if (exactDict) return true;
                        var count = bridge.getZhDictChunkCount();
                        if (!count || count <= 0) return false;
                        var parts = [];
                        for (var i = 0; i < count; i++) {
                            parts.push(bridge.getZhDictChunk(i));
                        }
                        exactDict = JSON.parse(parts.join(''));
                        lowerDict = new Map();
                        var keys = Object.keys(exactDict);
                        for (var k = 0; k < keys.length; k++) {
                            var key = keys[k];
                            var lk = key.toLowerCase();
                            if (!lowerDict.has(lk)) lowerDict.set(lk, exactDict[key]);
                        }
                        return true;
                    }

                    function formatDuration(s) {
                        return String(s).trim()
                            .replace(/(\d+)\s*d(?:ays?)?\b/gi, '$1 天 ')
                            .replace(/(\d+)\s*h(?:(?:ou)?rs?)?\b/gi, '$1 小时 ')
                            .replace(/(\d+)\s*m(?:in(?:ute)?s?)?\b/gi, '$1 分钟 ')
                            .replace(/(\d+)\s*s(?:ec(?:ond)?s?)?\b/gi, '$1 秒 ')
                            .replace(/\s+/g, ' ').trim();
                    }

                    function translateText(raw) {
                        if (!raw || raw.length > 260) return null;
                        var trimmed = raw.trim();
                        if (!trimmed || /^[\d\s.,:%+\-/<>]+$/.test(trimmed)) return null;
                        if (/^https?:\/\//i.test(trimmed)) return null;
                        if (/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmed)) return null;
                        if (/^[\u4e00-\u9fff\s\d，。！？：；（）【】《》“”‘’、\-·]+$/.test(trimmed)) return null;

                        var hit = exactDict[trimmed];
                        if (!hit) hit = lowerDict.get(trimmed.toLowerCase());

                        if (!hit) {
                            var puncMatch = trimmed.match(/^(.*?)(\.\.\.|…|:|\.)$/);
                            if (puncMatch && puncMatch[1]) {
                                var base = puncMatch[1].trim();
                                var baseHit = exactDict[base] || lowerDict.get(base.toLowerCase());
                                if (baseHit) {
                                    var p = puncMatch[2];
                                    hit = baseHit + (p === ':' ? '：' : (p === '.' ? '。' : '…'));
                                }
                            }
                        }

                        if (!hit) {
                            var m;
                            if ((m = trimmed.match(/^(\d+)\s+files?\s+changed$/i))) {
                                hit = m[1] + ' 个文件已更改';
                            } else if ((m = trimmed.match(/^(\d+)([smhd])\s+ago$/i))) {
                                var u = m[2].toLowerCase();
                                var unit = u === 's' ? '秒前' : (u === 'm' ? '分钟前' : (u === 'h' ? '小时前' : '天前'));
                                hit = m[1] + ' ' + unit;
                            } else if ((m = trimmed.match(/^Thought for\s+(\d+(?:\.\d+)?)s$/i))) {
                                hit = '已思考 ' + m[1] + ' 秒';
                            } else if ((m = trimmed.match(/^Thought for\s+(\d+)m\s*(\d+)s$/i))) {
                                hit = '已思考 ' + m[1] + ' 分 ' + m[2] + ' 秒';
                            } else if ((m = trimmed.match(/^Resets in\s+(.+)$/i))) {
                                hit = formatDuration(m[1]) + '后重置';
                            }
                        }

                        if (!hit || hit === trimmed) return null;
                        var idx = raw.indexOf(trimmed);
                        return idx >= 0 ? (raw.slice(0, idx) + hit + raw.slice(idx + trimmed.length)) : hit;
                    }

                    function isProtectedElement(el) {
                        if (!el || el.nodeType !== 1) return false;
                        var tag = el.tagName;
                        if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT' || tag === 'CODE' || tag === 'PRE') return true;
                        if (el.closest && el.closest('pre, code, [data-lexical-editor="true"], [contenteditable="true"], [data-testid="user-input-step"], .rendered-markdown')) {
                            return true;
                        }
                        return false;
                    }

                    function translateAttrs(el) {
                        if (!el || el.nodeType !== 1) return;
                        var attrs = ['placeholder', 'aria-placeholder', 'data-placeholder', 'title', 'aria-label'];
                        for (var i = 0; i < attrs.length; i++) {
                            var a = attrs[i];
                            var val = el.getAttribute(a);
                            if (val) {
                                var next = translateText(val);
                                if (next && next !== val) {
                                    el.setAttribute(a, next);
                                    totalTranslated++;
                                }
                            }
                        }
                    }

                    function walk(root) {
                        if (!root) return;
                        if (root.nodeType === 3) {
                            var p = root.parentElement;
                            if (p && !isProtectedElement(p)) {
                                var res = translateText(root.nodeValue);
                                if (res && res !== root.nodeValue) {
                                    root.nodeValue = res;
                                    totalTranslated++;
                                }
                            }
                            return;
                        }
                        if (root.nodeType === 1) {
                            translateAttrs(root);
                            if (root.shadowRoot) {
                                observeRoot(root.shadowRoot);
                                walk(root.shadowRoot);
                            }
                            if (isProtectedElement(root)) return;
                        }
                        var children = root.childNodes;
                        if (!children) return;
                        for (var i = 0; i < children.length; i++) {
                            walk(children[i]);
                        }
                    }

                    var observedRoots = typeof WeakSet !== 'undefined' ? new WeakSet() : null;
                    var scanTimer = null;

                    function scheduleScan() {
                        if (scanTimer) return;
                        scanTimer = setTimeout(function() {
                            scanTimer = null;
                            runScan();
                        }, 120);
                    }

                    function observeRoot(target) {
                        if (!target) return;
                        if (observedRoots) {
                            if (observedRoots.has(target)) return;
                            observedRoots.add(target);
                        }
                        try {
                            var obs = new MutationObserver(function(mutations) {
                                for (var i = 0; i < mutations.length; i++) {
                                    if (mutations[i].type === 'childList' || mutations[i].type === 'characterData') {
                                        scheduleScan();
                                        return;
                                    }
                                }
                            });
                            obs.observe(target, { childList: true, subtree: true, characterData: true });
                        } catch (_) {}
                    }

                    function runScan() {
                        try {
                            if (!ensureDict() || !document.body) return;
                            walk(document.body);
                            observeRoot(document.body);
                            if (bridge.onZhEngineReady) bridge.onZhEngineReady(totalTranslated);
                        } catch (e) {
                            if (bridge.log) bridge.log('zh-scan-err: ' + (e && e.message ? e.message : e));
                        }
                    }

                    window.__antircZhScan = runScan;

                    if (typeof Element !== 'undefined' && Element.prototype && Element.prototype.attachShadow) {
                        var origShadow = Element.prototype.attachShadow;
                        Element.prototype.attachShadow = function() {
                            var sr = origShadow.apply(this, arguments);
                            setTimeout(function() { observeRoot(sr); walk(sr); }, 50);
                            return sr;
                        };
                    }

                    try {
                        var origPush = history.pushState;
                        history.pushState = function() {
                            var r = origPush.apply(this, arguments);
                            setTimeout(runScan, 120);
                            return r;
                        };
                        var origReplace = history.replaceState;
                        history.replaceState = function() {
                            var r = origReplace.apply(this, arguments);
                            setTimeout(runScan, 120);
                            return r;
                        };
                        window.addEventListener('popstate', function() { setTimeout(runScan, 120); });
                    } catch (_) {}

                    function boot() {
                        setTimeout(runScan, 0);
                        setTimeout(runScan, 250);
                        setTimeout(runScan, 900);
                        setTimeout(runScan, 2200);
                    }

                    if (document.readyState === 'loading') {
                        document.addEventListener('DOMContentLoaded', boot);
                    } else {
                        boot();
                    }
                } catch (e) {
                    if (window.$JS_INTERFACE_NAME && window.$JS_INTERFACE_NAME.log) {
                        window.$JS_INTERFACE_NAME.log('zh-boot-err: ' + (e && e.message ? e.message : e));
                    }
                }
            })();
        """.trimIndent()

        /**
         * 注入页面的 DOM 观测脚本：
         * 对应 reference-AntiRC 中的 Antigravity 2.0 选择器约定，周期性或 DOM 变化时回传快照。
         */
        val OBSERVER_SCRIPT = """
            (function() {
                if (window.__antiRcBridgeInstalled) return;
                window.__antiRcBridgeInstalled = true;

                function collectSnapshot() {
                    try {
                        var host = location.hostname;
                        if (host === 'accounts.google.com') {
                            window.$JS_INTERFACE_NAME.postSnapshot(JSON.stringify({
                                status: 'login',
                                title: 'Google 登录',
                                isGenerating: false,
                                messages: []
                            }));
                            return;
                        }

                        var root = document.querySelector('[data-testid="conversation-view"], [data-cascade-id]');
                        if (!root) {
                            window.$JS_INTERFACE_NAME.postSnapshot(JSON.stringify({
                                status: 'waiting',
                                title: document.title || 'Antigravity',
                                isGenerating: false,
                                messages: []
                            }));
                            return;
                        }

                        var messages = [];
                        var nodes = root.querySelectorAll('[data-testid="user-input-step"], .rendered-markdown, [data-native-role]');
                        nodes.forEach(function(el, idx) {
                            var isUser = el.getAttribute('data-testid') === 'user-input-step' || el.getAttribute('data-native-role') === 'user';
                            var text = (el.innerText || '').trim();
                            if (text.length > 0) {
                                messages.push({
                                    id: 'm-' + idx,
                                    role: isUser ? 'user' : 'assistant',
                                    text: text
                                });
                            }
                        });

                        var cancelBtn = document.querySelector('[data-testid="input-send-button-cancel-tooltip"], [aria-label*="Stop"], [aria-label*="Cancel"]');
                        window.$JS_INTERFACE_NAME.postSnapshot(JSON.stringify({
                            status: 'ready',
                            title: document.title || 'Antigravity',
                            isGenerating: !!cancelBtn,
                            messages: messages
                        }));
                    } catch (e) {}
                }

                var timer = null;
                var observer = new MutationObserver(function() {
                    if (timer) clearTimeout(timer);
                    timer = setTimeout(collectSnapshot, 220);
                });
                observer.observe(document.documentElement || document.body, {
                    childList: true,
                    subtree: true,
                    characterData: true
                });
                collectSnapshot();
            })();
        """.trimIndent()

        /**
         * 将 App 的浅色/深色主题同步注入到官方网页视图。
         */
        fun buildWebAppearanceScript(isLightTheme: Boolean): String {
            val lightFlag = if (isLightTheme) "true" else "false"
            return """
                (function() {
                    var isLight = $lightFlag;
                    if (location.hostname === 'accounts.google.com') return;

                    var styleId = '__antirc_light_theme_style';
                    var existing = document.getElementById(styleId);
                    if (isLight) {
                        document.documentElement.style.colorScheme = 'light';
                        if (!existing) {
                            var st = document.createElement('style');
                            st.id = styleId;
                            st.textContent = [
                                'html { filter: invert(0.92) hue-rotate(180deg) !important; background: #f8fafc !important; }',
                                'img, video, picture, canvas, svg image { filter: invert(1) hue-rotate(180deg) !important; }'
                            ].join('\n');
                            (document.head || document.documentElement).appendChild(st);
                        }
                    } else {
                        document.documentElement.style.colorScheme = 'dark';
                        if (existing) existing.remove();
                    }
                })();
            """.trimIndent()
        }

        /**
         * 通过安全 JSON 编码向网页 Lexical / textarea 输入框写入文本并点击发送。
         */
        fun sendMessageToPage(webView: WebView, text: String, onResult: (Boolean) -> Unit) {
            val escaped = JSONObject.quote(text)
            val script = """
                (function() {
                    var editor = document.querySelector('[data-lexical-editor="true"][contenteditable="true"], textarea');
                    if (!editor) return false;
                    editor.focus();
                    if (editor.tagName === 'TEXTAREA') {
                        editor.value = $escaped;
                        editor.dispatchEvent(new Event('input', { bubbles: true }));
                    } else {
                        document.execCommand('selectAll', false, null);
                        document.execCommand('insertText', false, $escaped);
                    }
                    setTimeout(function() {
                        var btn = document.querySelector('[data-testid="send-button"], button[aria-label="Send message"]');
                        if (btn && !btn.disabled) btn.click();
                    }, 80);
                    return true;
                })();
            """.trimIndent()
            webView.evaluateJavascript(script) { result ->
                onResult(result == "true")
            }
        }
    }
}
