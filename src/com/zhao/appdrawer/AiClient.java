package com.zhao.appdrawer;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.net.ssl.SSLException;

/**
 * Fast, transparent OpenAI-compatible AI client (v2.0.1):
 * - SSE streaming ("stream": true) with automatic fallback to non-streaming JSON
 * - Live status & partial-count progress listener (never appears frozen)
 * - Optional reasoning_effort="low" for Gemini OpenAI-compat endpoint (auto-dropped on HTTP 400)
 * - Tight timeouts (10s connect, 35s read/idle) & fails fast on unreachable hosts (no blind retries)
 * - Thread-safe concurrent cancel across multiple parallel batch connections
 * - Strips <think>...</think> tags & markdown fences + balanced JSON extractor + NULL guard
 */
public class AiClient {
    public interface ProgressListener {
        void onStatus(String status);
        default void onCharsReceived(int totalChars) {}
    }

    public static final String[] PROVIDER_NAMES = {
            "Gemini",
            "DeepSeek",
            "通义千问 DashScope",
            "硅基流动 SiliconFlow",
            "魔搭 ModelScope",
            "本地 Ollama (免Key)",
            "xAI Grok",
            "自定义 OpenAI 兼容"
    };
    public static final String[] PROVIDER_BASES = {
            "https://generativelanguage.googleapis.com/v1beta/openai",
            "https://api.deepseek.com/v1",
            "https://dashscope.aliyuncs.com/compatible-mode/v1",
            "https://api.siliconflow.cn/v1",
            "https://api-inference.modelscope.cn/v1",
            "http://127.0.0.1:11434/v1",
            "https://api.x.ai/v1",
            ""
    };
    public static final String[] PROVIDER_MODELS = {
            "gemini-3.1-flash-lite",
            "deepseek-chat",
            "qwen-turbo",
            "Qwen/Qwen2.5-7B-Instruct",
            "Qwen/Qwen2.5-7B-Instruct",
            "qwen2.5:7b",
            "grok-4.3",
            ""
    };

    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 35000;
    private static final int TEST_READ_TIMEOUT_MS = 15000;
    private static final int MAX_ATTEMPTS = 2;

    private volatile boolean cancelled;
    private final CopyOnWriteArrayList<HttpURLConnection> activeConns = new CopyOnWriteArrayList<>();

    public boolean isCancelled() { return cancelled; }

    public void resetCancel() { cancelled = false; }

    /**
     * Safe to call from UI thread: cancels flag and disconnects all in-flight batch connections off-thread.
     */
    public void cancelAsync() {
        cancelled = true;
        final HttpURLConnection[] snapshot = activeConns.toArray(new HttpURLConnection[0]);
        if (snapshot.length > 0) {
            new Thread(() -> {
                for (HttpURLConnection conn : snapshot) {
                    try { conn.disconnect(); } catch (Throwable ignored) {}
                }
            }, "ai-cancel").start();
        }
    }

    public static String buildChatUrl(String baseUrl) {
        String base = baseUrl == null ? "" : baseUrl.trim();
        if (base.endsWith("/chat/completions")) return base;
        return base.endsWith("/") ? base + "chat/completions" : base + "/chat/completions";
    }

    public static boolean isGeminiOpenAiEndpoint(String baseUrl) {
        return baseUrl != null && baseUrl.toLowerCase(Locale.ROOT).contains("generativelanguage.googleapis.com");
    }

    public static boolean isXaiEndpoint(String baseUrl) {
        if (baseUrl == null) return false;
        String lower = baseUrl.toLowerCase(Locale.ROOT);
        return lower.contains("api.x.ai") || lower.contains("api.grok.com");
    }

    private static boolean isZhLocale() {
        return "zh".equalsIgnoreCase(Locale.getDefault().getLanguage());
    }

    private static String tr(String zh, String en) {
        return isZhLocale() ? zh : en;
    }

    public static boolean shouldRetryOnException(Throwable t) {
        if (t instanceof ConnectException
                || t instanceof UnknownHostException
                || t instanceof NoRouteToHostException
                || t instanceof SSLException) {
            return false;
        }
        return t instanceof SocketTimeoutException || t instanceof IOException;
    }

    private static final int MAX_TAGS_PER_APP = 3;

    public static String buildPrompt(List<String> knownCategories, String userInstruction, List<AppItem> batch) {
        return buildPrompt(knownCategories, userInstruction, batch, null);
    }

    public static String buildPrompt(List<String> knownCategories, String userInstruction,
                                     List<AppItem> batch, Map<String, List<String>> ruleHints) {
        StringBuilder cats = new StringBuilder();
        for (String c : knownCategories) {
            if (cats.length() > 0) cats.append("、");
            cats.append(c);
        }
        StringBuilder list = new StringBuilder();
        for (AppItem a : batch) {
            list.append(a.pkg).append('|').append(a.label);
            if (ruleHints != null) {
                List<String> h = ruleHints.get(a.pkg);
                if (h != null && !h.isEmpty()) {
                    list.append("|已知:");
                    for (int i = 0; i < h.size(); i++) {
                        if (i > 0) list.append('、');
                        list.append(h.get(i));
                    }
                }
            }
            list.append('\n');
        }
        StringBuilder sb = new StringBuilder();
        sb.append("你是为「强迫症懒人」设计的安卓应用精细分类助手。\n");
        sb.append("1.宁细勿粗：严禁为省分类把不同用途的应用硬塞进「生活服务」「工具」「其他」等大杂烩。");
        sb.append("哪怕只有1-2个应用，只要用途明确就应新建精准细分分类（推荐2-4字，如：外卖、餐饮美食、买菜生鲜、快递物流、政务社保、缴费通信、运动健康、求职招聘、房产租房、浏览器、天气、网盘、阅读、票务、车控、数码社区、网络代理、密码安全、记账、股票基金等）。\n");
        sb.append("2.允许重复（一应用多类）：明显横跨多个场景时返回1-3个标签，最核心放第1位。示例：淘宝闪购→[\"外卖\",\"购物支付\"]，美团→[\"外卖\",\"餐饮美食\"]，支付宝→[\"购物支付\",\"金融银行\"]，Google Maps→[\"Google系列\",\"出行地图\"]，交管12123→[\"政务社保\",\"出行地图\"]。\n");
        sb.append("3.语义一致时复用已有分类名，避免同义词分裂（已有「外卖」就勿再建「外卖配送」，已有「运动健康」就勿再建「健康生活」，已有「购物支付」就勿再建「购物」）。\n");
        sb.append("4.纠错规则：若某行带「已知:...」，请保留该核心标签（仅可补充次要标签）。特别注意：「商城/购物」类子应用（如抖音商城）归购物而非视频音乐；Kromite/Cromite 是浏览器而非阅读；Lindo 是 LINUX DO 社区客户端而非阅读；Eta Flat 是 AI 助手而非桌面美化/图标包。\n");
        sb.append("已有分类（仅贴切时复用，不贴切请大胆新建细分）：").append(cats).append("。\n");
        String inst = userInstruction == null ? "" : userInstruction.trim();
        if (!inst.isEmpty()) {
            sb.append("用户诉求（最高优先级）：").append(inst).append("。\n");
        }
        sb.append("仅返回JSON对象{\"包名\":[\"分类1\",\"分类2\"]}，分类名<=6字(最长12字)，无解释/无思考/无代码块：\n").append(list);
        return sb.toString();
    }

    public static String preferredReasoningEffort(String baseUrl, String model) {
        if (!isGeminiOpenAiEndpoint(baseUrl)) return null;
        if (model != null && model.toLowerCase(Locale.ROOT).contains("3.1-flash-lite")) {
            return "minimal";
        }
        return "low";
    }

    public Map<String, List<String>> classifyBatch(
            String baseUrl,
            String model,
            String apiKey,
            List<String> knownCategories,
            String userInstruction,
            boolean useJsonMode,
            List<AppItem> batch,
            ProgressListener listener
    ) throws Exception {
        return classifyBatch(baseUrl, model, apiKey, knownCategories, userInstruction, useJsonMode, batch, null, listener);
    }

    public Map<String, List<String>> classifyBatch(
            String baseUrl,
            String model,
            String apiKey,
            List<String> knownCategories,
            String userInstruction,
            boolean useJsonMode,
            List<AppItem> batch,
            Map<String, List<String>> ruleHints,
            ProgressListener listener
    ) throws Exception {
        String prompt = buildPrompt(knownCategories, userInstruction, batch, ruleHints);
        String effort = preferredReasoningEffort(baseUrl, model);
        String content = sendWithRetry(baseUrl, model, apiKey, prompt, useJsonMode,
                true, effort, READ_TIMEOUT_MS, MAX_ATTEMPTS, listener);
        return parseMultiCategoryResponse(content);
    }

    public String testConnection(String baseUrl, String model, String apiKey) throws Exception {
        return diagnoseConnection(baseUrl, model, apiKey, false, null);
    }

    /**
     * Multi-stage diagnostic tester that pinpoints DNS vs TCP vs HTTP/Auth vs Model latency
     * without ever hanging silently on blackholed hosts or DNS timeouts.
     */
    public String diagnoseConnection(String baseUrl, String model, String apiKey,
                                     boolean vpnActive, ProgressListener listener) {
        StringBuilder report = new StringBuilder();
        String chatUrl = buildChatUrl(baseUrl);
        report.append(tr("VPN状态：", "VPN status: "))
                .append(vpnActive ? tr("已检测到 VPN", "VPN detected") : tr("未检测到 VPN", "No VPN detected")).append('\n');

        URL parsed;
        try {
            parsed = new URL(chatUrl);
        } catch (Exception e) {
            return report.append(tr("× 接口地址无效：", "× Invalid endpoint URL: ")).append(chatUrl).toString();
        }
        String host = parsed.getHost();
        int port = parsed.getPort() > 0 ? parsed.getPort() : ("https".equalsIgnoreCase(parsed.getProtocol()) ? 443 : 80);

        // Stage 1: DNS resolution (hard 4s cap because bionic DNS ignores HttpURLConnection timeout)
        if (listener != null) listener.onStatus(tr("DNS解析中", "Resolving DNS"));
        long tDns = System.currentTimeMillis();
        java.net.InetAddress[] addrs;
        java.util.concurrent.ExecutorService dnsPool = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            java.util.concurrent.Future<java.net.InetAddress[]> f =
                    dnsPool.submit(() -> java.net.InetAddress.getAllByName(host));
            addrs = f.get(4, java.util.concurrent.TimeUnit.SECONDS);
            long dnsMs = System.currentTimeMillis() - tDns;
            String firstIp = (addrs != null && addrs.length > 0) ? addrs[0].getHostAddress() : "?";
            report.append(tr("✓ DNS 解析：", "✓ DNS resolved: ")).append(firstIp).append(" (").append(dnsMs).append("ms)\n");
        } catch (java.util.concurrent.TimeoutException e) {
            return report.append(tr("× DNS 解析超时（>4s）：", "× DNS timed out (>4s): ")).append(host)
                    .append("\n\n").append(endpointHint(baseUrl)).toString();
        } catch (Throwable e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            return report.append(tr("× DNS 解析失败：", "× DNS failed: ")).append(cause.getMessage())
                    .append("\n\n").append(endpointHint(baseUrl)).toString();
        } finally {
            dnsPool.shutdownNow();
        }

        // Stage 2: TCP reachability (hard 5s cap; local TUN VPN may ACK in 1ms)
        if (listener != null) listener.onStatus(tr("TCP连接", "TCP connect ") + port);
        long tTcp = System.currentTimeMillis();
        try (java.net.Socket sock = new java.net.Socket()) {
            sock.connect(new java.net.InetSocketAddress(addrs[0], port), 5000);
            long tcpMs = System.currentTimeMillis() - tTcp;
            report.append("✓ TCP ").append(port).append(tr(" 连通（", " connected (")).append(tcpMs).append("ms)\n");
        } catch (Throwable e) {
            long tcpMs = System.currentTimeMillis() - tTcp;
            return report.append("× TCP ").append(port).append(tr(" 连接失败（", " connect failed (")).append(tcpMs).append("ms): ")
                    .append(e.getClass().getSimpleName()).append(" - ").append(e.getMessage())
                    .append(tr("\n说明：域名能解析但端口连不通，通常是网络被拦截或代理未覆盖本应用。",
                            "\nNote: DNS resolved but port is unreachable. Network may be blocked or proxy excludes this app."))
                    .append("\n\n").append(endpointHint(baseUrl)).toString();
        }

        // Stage 2b: Real TLS handshake (proves VPN proxy node actually forwards traffic to host!)
        if ("https".equalsIgnoreCase(parsed.getProtocol())) {
            if (listener != null) listener.onStatus(tr("TLS握手中", "TLS handshake"));
            long tTls = System.currentTimeMillis();
            try (java.net.Socket raw = new java.net.Socket()) {
                raw.connect(new java.net.InetSocketAddress(addrs[0], port), 5000);
                raw.setSoTimeout(6000);
                javax.net.ssl.SSLSocketFactory factory =
                        (javax.net.ssl.SSLSocketFactory) javax.net.ssl.SSLSocketFactory.getDefault();
                try (javax.net.ssl.SSLSocket ssl =
                             (javax.net.ssl.SSLSocket) factory.createSocket(raw, host, port, true)) {
                    ssl.setSoTimeout(6000);
                    javax.net.ssl.SSLParameters sp = ssl.getSSLParameters();
                    sp.setServerNames(java.util.Collections.singletonList(new javax.net.ssl.SNIHostName(host)));
                    ssl.setSSLParameters(sp);
                    ssl.startHandshake();
                    long tlsMs = System.currentTimeMillis() - tTls;
                    report.append(tr("✓ TLS 握手成功（", "✓ TLS handshake OK (")).append(tlsMs).append("ms, ")
                            .append(ssl.getSession().getProtocol()).append(")\n");
                }
            } catch (Throwable e) {
                long tlsMs = System.currentTimeMillis() - tTls;
                return report.append(tr("× TLS 握手失败（", "× TLS handshake failed (")).append(tlsMs).append("ms): ")
                        .append(e.getClass().getSimpleName()).append(" - ").append(e.getMessage())
                        .append(tr("\n说明：TCP 1ms 只是本地 VPN 接管了连接，但远程节点无法与 " + host + " 完成加密握手。请切换 VPN 节点或检查分流规则！",
                                "\nNote: Fast local TCP may be intercepted by VPN, while the remote node failed TLS with " + host + ". Switch VPN node or check routing rules."))
                        .toString();
            }
        }

        // Stage 2c: Lightweight HTTP GET probe (verifies server RTT independently of model inference)
        if (listener != null) listener.onStatus(tr("HTTP探测中", "Probing HTTP"));
        String probeUrl = isGeminiOpenAiEndpoint(baseUrl)
                ? "https://generativelanguage.googleapis.com/v1beta/models"
                : (baseUrl.endsWith("/") ? baseUrl + "models" : baseUrl + "/models");
        long tHttp = System.currentTimeMillis();
        HttpURLConnection probeConn = null;
        try {
            probeConn = (HttpURLConnection) new URL(probeUrl).openConnection();
            probeConn.setRequestMethod("GET");
            probeConn.setConnectTimeout(6000);
            probeConn.setReadTimeout(6000);
            probeConn.setRequestProperty("Connection", "close");
            if (isGeminiOpenAiEndpoint(baseUrl) && apiKey != null && !apiKey.trim().isEmpty()) {
                probeConn.setRequestProperty("x-goog-api-key", apiKey.trim());
            } else if (apiKey != null && !apiKey.trim().isEmpty()) {
                probeConn.setRequestProperty("Authorization", "Bearer " + apiKey.trim());
            }
            int code = probeConn.getResponseCode();
            long httpMs = System.currentTimeMillis() - tHttp;
            report.append(tr("✓ HTTP 往返正常（", "✓ HTTP probe OK (")).append(httpMs).append(tr("ms，状态 ", "ms, status ")).append(code).append(")\n");
        } catch (Throwable e) {
            long httpMs = System.currentTimeMillis() - tHttp;
            report.append(tr("! HTTP 探测异常（", "! HTTP probe error (")).append(httpMs).append("ms): ")
                    .append(e.getClass().getSimpleName()).append(" - ").append(e.getMessage()).append('\n');
        } finally {
            if (probeConn != null) try { probeConn.disconnect(); } catch (Throwable ignored) {}
        }

        // Stage 3: Actual HTTP API POST (single attempt, 20s read timeout, no temperature for Gemini 3+)
        if (listener != null) listener.onStatus(tr("等待模型回复", "Waiting for model"));
        long tApi = System.currentTimeMillis();
        try {
            String effort = preferredReasoningEffort(baseUrl, model);
            String resp = sendWithRetry(baseUrl, model, apiKey, "请只回复：OK", false,
                    false, effort, 20000, 1, null);
            long apiMs = System.currentTimeMillis() - tApi;
            String clean = stripThinkingAndFences(resp);
            if (clean.length() > 40) clean = clean.substring(0, 40) + "…";
            report.append(tr("✓ 模型返回成功（", "✓ Model replied (")).append(apiMs).append("ms): ").append(clean);
            return report.toString();
        } catch (Throwable e) {
            long apiMs = System.currentTimeMillis() - tApi;
            return report.append(tr("× 模型调用失败（", "× Model request failed (")).append(apiMs).append("ms): ")
                    .append(e.getClass().getSimpleName()).append(" - ")
                    .append(e.getMessage() != null ? e.getMessage() : "").toString();
        }
    }

    private String sendWithRetry(String baseUrl, String model, String apiKey,
                                 String prompt, boolean tryJsonMode, boolean tryStream,
                                 String initialReasoningEffort, int readTimeoutMs, int maxAttempts,
                                 ProgressListener listener) throws Exception {
        String url = buildChatUrl(baseUrl);
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            throw new Exception(tr("接口地址必须以 https:// 或 http:// 开头", "Endpoint URL must start with https:// or http://"));
        }

        boolean jsonMode = tryJsonMode;
        boolean stream = tryStream;
        String reasoningEffort = initialReasoningEffort;
        Exception lastErr = null;

        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            if (cancelled) throw new IOException(tr("已取消", "Cancelled"));
            try {
                if (listener != null) {
                    listener.onStatus(attempt == 0
                            ? (stream ? tr("正在连接接口（流式）…", "Connecting (streaming)…") : tr("正在连接接口…", "Connecting…"))
                            : tr("正在第 " + (attempt + 1) + " 次尝试…", "Retrying (attempt " + (attempt + 1) + ")…"));
                }
                return sendOnce(url, model, apiKey, prompt, jsonMode, stream, reasoningEffort, readTimeoutMs, listener);
            } catch (HttpStatusException e) {
                lastErr = e;
                if (e.code == 400) {
                    if (reasoningEffort != null && (e.bodyLower.contains("reasoning_effort") || e.bodyLower.contains("thinking"))) {
                        reasoningEffort = null;
                        attempt--;
                        continue;
                    }
                    if (jsonMode && e.bodyLower.contains("response_format")) {
                        jsonMode = false;
                        attempt--;
                        continue;
                    }
                    if (stream && e.bodyLower.contains("stream")) {
                        stream = false;
                        attempt--;
                        continue;
                    }
                }
                if (e.code == 429 || e.code == 500 || e.code == 502 || e.code == 503 || e.code == 504) {
                    if (attempt + 1 < maxAttempts) {
                        if (listener != null) listener.onStatus(tr("服务商返回 HTTP " + e.code + "，2秒后重试…", "HTTP " + e.code + ", retrying in 2s…"));
                        sleepBackoff(attempt);
                        continue;
                    }
                }
                throw e;
            } catch (SocketTimeoutException e) {
                lastErr = e;
                if (stream && attempt == 0 && maxAttempts > 1) {
                    // Some proxies buffer SSE streams; fallback to non-streaming once on timeout
                    stream = false;
                    if (listener != null) listener.onStatus(tr("流式响应超时，切换普通模式重试…", "Stream timed out, retrying non-streaming…"));
                    continue;
                }
                if (attempt + 1 < maxAttempts) {
                    if (listener != null) listener.onStatus(tr("响应超时，正在重试…", "Timed out, retrying…"));
                    sleepBackoff(attempt);
                    continue;
                }
                throw new Exception(tr("请求超时（超过 " + (readTimeoutMs / 1000) + " 秒无响应）。",
                        "Request timed out (>" + (readTimeoutMs / 1000) + "s). ") + endpointHint(baseUrl));
            } catch (IOException e) {
                if (cancelled) throw e;
                lastErr = e;
                if (!shouldRetryOnException(e)) {
                    throw new Exception(tr("无法连接服务商：", "Cannot reach provider: ") + e.getMessage() + " " + endpointHint(baseUrl));
                }
                if (attempt + 1 < maxAttempts) {
                    if (listener != null) listener.onStatus(tr("网络波动，2秒后重试…", "Network hiccup, retrying in 2s…"));
                    sleepBackoff(attempt);
                    continue;
                }
                throw new Exception(tr("网络错误：", "Network error: ") + e.getMessage() + " " + endpointHint(baseUrl));
            }
        }
        throw lastErr != null ? lastErr : new Exception(tr("请求失败", "Request failed"));
    }

    private String endpointHint(String baseUrl) {
        if (isGeminiOpenAiEndpoint(baseUrl)) {
            return tr("若在国内网络环境，请检查代理是否覆盖本应用，或改用 DeepSeek / 通义千问 / 硅基流动。",
                    "Check proxy/VPN routing for this app, or switch to DeepSeek / Qwen / SiliconFlow.");
        }
        if (isXaiEndpoint(baseUrl)) {
            return tr("请确认网络代理可访问 api.x.ai，并检查 console.x.ai 账户额度与 API Key 是否有效。",
                    "Verify access to api.x.ai and check your API key and credits at console.x.ai.");
        }
        if (baseUrl != null && (baseUrl.contains("127.0.0.1") || baseUrl.contains("localhost"))) {
            return tr("请确认本地 Ollama 服务已启动。", "Make sure your local Ollama server is running.");
        }
        return tr("请检查网络或接口地址，也可点设置里的「测试连接」排查。",
                "Check your network or endpoint URL, or tap Test Connection in Settings.");
    }

    private String sendOnce(String urlStr, String model, String apiKey, String prompt,
                            boolean jsonMode, boolean stream, String reasoningEffort,
                            int readTimeoutMs, ProgressListener listener) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("model", model);
        // Gemini 3+ docs recommend leaving temperature unset (default 1.0); <1.0 can cause loops/latency spikes.
        if (!isGeminiOpenAiEndpoint(urlStr)) {
            payload.put("temperature", 0.1);
        }
        if (stream) {
            payload.put("stream", true);
        }
        if (reasoningEffort != null && !reasoningEffort.isEmpty()) {
            payload.put("reasoning_effort", reasoningEffort);
        }
        if (jsonMode) {
            JSONObject fmt = new JSONObject();
            fmt.put("type", "json_object");
            payload.put("response_format", fmt);
        }
        JSONArray messages = new JSONArray();
        JSONObject userMsg = new JSONObject();
        userMsg.put("role", "user");
        userMsg.put("content", prompt);
        messages.put(userMsg);
        payload.put("messages", messages);

        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            activeConns.add(conn);
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(readTimeoutMs);
            conn.setDoOutput(true);
            conn.setRequestProperty("Connection", "close");
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            if (stream) {
                conn.setRequestProperty("Accept", "text/event-stream, application/json");
            }
            if (apiKey != null && !apiKey.trim().isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + apiKey.trim());
            }
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                String body = readAll(conn.getErrorStream());
                String compact = body.replaceAll("\\s+", " ");
                if (compact.length() > 220) compact = compact.substring(0, 220);
                throw new HttpStatusException(code, compact);
            }
            String contentType = conn.getContentType();
            boolean isSse = contentType != null && contentType.toLowerCase(Locale.ROOT).contains("text/event-stream");
            if (stream && isSse) {
                return readSseStream(conn.getInputStream(), listener);
            }
            String body = readAll(conn.getInputStream());
            // Some endpoints send SSE lines without setting text/event-stream header
            if (body.trim().startsWith("data:")) {
                return parseSsePayloadText(body);
            }
            JSONObject root = new JSONObject(body);
            JSONArray choices = root.getJSONArray("choices");
            JSONObject msg = choices.getJSONObject(0).getJSONObject("message");
            return msg.optString("content", "");
        } finally {
            if (conn != null) {
                activeConns.remove(conn);
                try { conn.disconnect(); } catch (Throwable ignored) {}
            }
        }
    }

    private String readSseStream(InputStream is, ProgressListener listener) throws IOException {
        if (is == null) return "";
        StringBuilder content = new StringBuilder();
        int totalChars = 0;
        long lastNotify = 0;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (cancelled) throw new IOException(tr("已取消", "Cancelled"));
                String piece = extractSseDelta(line);
                if (piece == null) continue;
                if (DONE_SENTINEL.equals(piece)) break;
                content.append(piece);
                totalChars += piece.length();
                if (listener != null) {
                    long now = System.currentTimeMillis();
                    if (now - lastNotify > 250) {
                        lastNotify = now;
                        listener.onCharsReceived(totalChars);
                    }
                }
            }
        }
        return content.toString();
    }

    private static final String DONE_SENTINEL = "\u0000__SSE_DONE__\u0000";

    public static String parseSsePayloadText(String raw) {
        StringBuilder sb = new StringBuilder();
        for (String line : raw.split("\\r?\\n")) {
            String piece = extractSseDelta(line);
            if (piece == null) continue;
            if (DONE_SENTINEL.equals(piece)) break;
            sb.append(piece);
        }
        return sb.toString();
    }

    public static String extractSseDelta(String line) {
        if (line == null) return null;
        String trimmed = line.trim();
        if (!trimmed.startsWith("data:")) return null;
        String data = trimmed.substring(5).trim();
        if (data.isEmpty()) return null;
        if ("[DONE]".equals(data)) return DONE_SENTINEL;
        try {
            JSONObject obj = new JSONObject(data);
            JSONArray choices = obj.optJSONArray("choices");
            if (choices == null || choices.length() == 0) return null;
            JSONObject c0 = choices.optJSONObject(0);
            if (c0 == null) return null;
            JSONObject delta = c0.optJSONObject("delta");
            if (delta != null && !delta.isNull("content")) {
                return delta.optString("content", "");
            }
            JSONObject msg = c0.optJSONObject("message");
            if (msg != null && !msg.isNull("content")) {
                return msg.optString("content", "");
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private void sleepBackoff(int attempt) throws InterruptedException {
        long ms = Math.min(4000L, (long) Math.pow(2, attempt) * 1500L);
        for (long elapsed = 0; elapsed < ms; elapsed += 200L) {
            if (cancelled) throw new InterruptedException(tr("已取消", "Cancelled"));
            Thread.sleep(Math.min(200L, ms - elapsed));
        }
    }

    private static String readAll(InputStream is) throws IOException {
        if (is == null) return "";
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        }
    }

    // ---- Pure, JVM-testable response parsing helpers ----

    public static String stripThinkingAndFences(String raw) {
        if (raw == null) return "";
        String s = raw.replaceAll("(?is)<think>.*?</think>", "");
        int openThink = s.toLowerCase(Locale.ROOT).indexOf("<think>");
        if (openThink >= 0) {
            int closeBrace = s.lastIndexOf('}');
            if (closeBrace < openThink) {
                s = s.substring(0, openThink);
            }
        }
        return s.replaceAll("(?i)```json\\s*", "").replace("```", "").trim();
    }

    public static String extractBalancedJsonObject(String text) {
        if (text == null) return null;
        int n = text.length();
        for (int start = 0; start < n; start++) {
            if (text.charAt(start) != '{') continue;
            int depth = 0;
            boolean inStr = false;
            boolean escape = false;
            for (int i = start; i < n; i++) {
                char c = text.charAt(i);
                if (inStr) {
                    if (escape) {
                        escape = false;
                    } else if (c == '\\') {
                        escape = true;
                    } else if (c == '"') {
                        inStr = false;
                    }
                } else {
                    if (c == '"') {
                        inStr = true;
                    } else if (c == '{') {
                        depth++;
                    } else if (c == '}') {
                        depth--;
                        if (depth == 0) {
                            return text.substring(start, i + 1);
                        }
                    }
                }
            }
        }
        return null;
    }

    public static Map<String, List<String>> parseMultiCategoryResponse(String rawContent) throws Exception {
        String cleaned = stripThinkingAndFences(rawContent);
        String jsonStr = extractBalancedJsonObject(cleaned);
        if (jsonStr == null) {
            throw new Exception(tr("AI 返回内容无法解析为 JSON 对象，请重试", "AI response could not be parsed as JSON. Please retry."));
        }
        JSONObject obj = new JSONObject(jsonStr);
        Map<String, List<String>> out = new LinkedHashMap<>();
        JSONArray names = obj.names();
        if (names != null) {
            for (int i = 0; i < names.length(); i++) {
                String pkg = names.getString(i);
                if (obj.isNull(pkg)) continue;
                Set<String> clean = new LinkedHashSet<>();
                JSONArray arr = obj.optJSONArray(pkg);
                if (arr != null) {
                    for (int j = 0; j < arr.length(); j++) {
                        if (arr.isNull(j)) continue;
                        addNormalizedTag(clean, arr.optString(j, ""));
                    }
                } else {
                    String single = obj.optString(pkg, "");
                    // Gracefully handle models that ignore array format and emit "外卖,购物支付" or "外卖 / 购物支付"
                    for (String part : single.split("[,，、;/|]")) {
                        addNormalizedTag(clean, part);
                    }
                }
                if (clean.size() > 1) {
                    clean.remove(RuleEngine.CAT_OTHER);
                }
                if (!clean.isEmpty()) {
                    List<String> limited = new ArrayList<>();
                    for (String t : clean) {
                        limited.add(t);
                        if (limited.size() >= MAX_TAGS_PER_APP) break;
                    }
                    out.put(pkg, limited);
                }
            }
        }
        return out;
    }

    private static void addNormalizedTag(Set<String> out, String raw) {
        String val = RuleEngine.normalizeCategory(raw);
        if (val != null && RuleEngine.isValidCategory(val)) {
            out.add(val);
        }
    }

    public static Map<String, String> parseCategoryResponse(String rawContent) throws Exception {
        Map<String, List<String>> multi = parseMultiCategoryResponse(rawContent);
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> e : multi.entrySet()) {
            if (!e.getValue().isEmpty()) {
                out.put(e.getKey(), e.getValue().get(0));
            }
        }
        return out;
    }

    private static final class HttpStatusException extends Exception {
        final int code;
        final String bodyLower;
        HttpStatusException(int code, String compactBody) {
            super(tr("服务商返回 HTTP ", "Provider returned HTTP ") + code + (compactBody.isEmpty() ? "" : (isZhLocale() ? "：" : ": ") + compactBody));
            this.code = code;
            this.bodyLower = compactBody.toLowerCase(Locale.ROOT);
        }
    }
}
