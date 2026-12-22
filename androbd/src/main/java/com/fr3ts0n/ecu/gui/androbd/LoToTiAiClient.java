/*
 * LoToTi AI uses one authenticated gateway. Provider credentials, model choice
 * and failover stay on the server; only a restricted gateway token is packaged.
 */
package com.fr3ts0n.ecu.gui.androbd;

import org.json.JSONArray;
import org.json.JSONObject;
import android.util.Log;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class LoToTiAiClient
{
    interface Callback
    {
        void onAttempt();
        void onDelta(String delta);
        default void onTool(JSONObject event) {}
        void onSuccess(String text);
        void onError(String message);
    }

    interface ConnectionFactory { HttpURLConnection open(URL url) throws Exception; }
    interface Clock { long now(); }

    private static final String MODEL = "lototi-auto";
    private static final String LOG_TAG = "LoToTiAiClient";
    private static final long STATUS_TTL_MS = 90000;
    private static final long CHECK_INTERVAL_MS = 30000;
    private static final class Gateway
    {
        final String apiKey;
        final String baseUrl;
        final String model = MODEL;
        Gateway(String baseUrl, String apiKey)
        {
            this.apiKey = safe(apiKey);
            this.baseUrl = safe(baseUrl).replaceAll("/+$", "");
        }
        boolean isAgent() { return baseUrl.endsWith("/v1/agent"); }
        boolean isBeta() { return BetaAiCredential.BASE.equals(baseUrl); }
        boolean isAgUi() { return isBeta() || baseUrl.equals("https://vivo-gnmd.tail790321.ts.net:8447/v1/agent"); }
        boolean isConfigured()
        {
            try {
                URL url = new URL(baseUrl);
                return !apiKey.isEmpty() && "https".equals(url.getProtocol())
                        && !url.getHost().isEmpty() && url.getUserInfo() == null
                        && url.getQuery() == null && url.getRef() == null;
            } catch (Exception ignored) { return false; }
        }
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ExecutorService statusExecutor = Executors.newSingleThreadExecutor();
    private final Gateway gateway;
    private final ConnectionFactory connections;
    private final Clock clock;
    private boolean checking;
    private boolean connected;
    private boolean available;
    private long checkedAt;
    private String availability = "unknown";
    private volatile boolean requestReachedGateway;
    private int requestHttpCode;
    private String failureReason = "";
    private volatile long turnVersion;
    private volatile HttpURLConnection activeChat;
    void endTurn(boolean newThread) {
        turnVersion++;
        if(newThread)agUiThreadId=java.util.UUID.randomUUID().toString();
        final HttpURLConnection old=activeChat;
        if(old!=null)new Thread(old::disconnect,"LoToTi-stop-stream").start();
    }
    private volatile String agUiThreadId = java.util.UUID.randomUUID().toString();

    LoToTiAiClient()
    {
        this(BuildConfig.LOTOTI_GATEWAY_BASE_URL, BuildConfig.LOTOTI_GATEWAY_API_KEY,
                LoToTiAiClient::openConfiguredConnection, System::currentTimeMillis);
    }

    private static HttpURLConnection openConfiguredConnection(URL url) throws Exception {
        // Fixed private CONNECT relay resolves the Tailnet destination without
        // changing device DNS. The original HTTPS hostname and TLS validation remain intact.
        if ("https".equals(url.getProtocol()) && "vivo-gnmd.tail790321.ts.net".equals(url.getHost())
                && url.getPort() == 8447 && url.getPath().startsWith("/v1/agent/")) {
            java.net.Proxy proxy = new java.net.Proxy(java.net.Proxy.Type.HTTP,
                    new java.net.InetSocketAddress("100.73.225.127",8448));
            return (HttpURLConnection) url.openConnection(proxy);
        }
        return (HttpURLConnection) url.openConnection();
    }

    LoToTiAiClient(String baseUrl, String apiKey, ConnectionFactory connections, Clock clock)
    {
        this.gateway = new Gateway(baseUrl, apiKey);
        this.connections = connections;
        this.clock = clock;
    }

    synchronized JSONObject getState()
    {
        JSONObject state = new JSONObject();
        boolean fresh = checkedAt > 0 && clock.now() - checkedAt >= 0
                && clock.now() - checkedAt < STATUS_TTL_MS;
        try
        {
            state.put("configured", gateway.isConfigured());
            state.put("connected", fresh && connected);
            state.put("available", fresh && available);
            state.put("availability", !gateway.isConfigured() ? "unconfigured"
                    : checking ? "checking" : fresh ? availability : "unknown");
            state.put("checked_at", checkedAt);
            state.put("failure_reason", fresh ? failureReason : "");
        }
        catch (Exception ignored) { }
        return state;
    }

    /** A bounded synthetic request checks this token, route and actual inference.
     * It sends no diagnostic, vehicle, conversation or personal data.
     * UI visibility controls polling; native throttling coalesces duplicate calls.
     */
    void checkAvailability(Runnable changed)
    {
        synchronized (this)
        {
            if (!gateway.isConfigured() || checking
                    || (checkedAt > 0 && clock.now() - checkedAt >= 0
                    && clock.now() - checkedAt < (available ? CHECK_INTERVAL_MS : 10000)))
            {
                changed.run();
                return;
            }
            checking = true;
        }
        changed.run();
        final long probeStarted = clock.now();
        statusExecutor.execute(() -> {
            HttpURLConnection connection = null;
            boolean reached = false;
            boolean ready = false;
            int httpCode = 0;
            Exception problem = null;
            try
            {
                connection = connections.open(new URL(gateway.baseUrl + (gateway.isAgUi() ? "/ag-ui/probe" : gateway.isAgent() ? "/legacy" : "/chat/completions")));
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(30000);
                connection.setInstanceFollowRedirects(false);
                if (gateway.isAgUi()) {
                    connection.setRequestMethod("GET");
                    connection.setRequestProperty("User-Agent", "LoToTi-Android/" + BuildConfig.VERSION_NAME);
                    connection.setRequestProperty("Authorization", "Bearer " + gateway.apiKey);
                    int code = connection.getResponseCode();
                    httpCode = code;
                    reached = true;
                    if (code == 200) {
                        JSONObject reply = new JSONObject(read(connection.getInputStream()));
                        ready = "ok".equals(reply.optString("status")) && "ag-ui".equals(reply.optString("protocol")) && (gateway.isBeta() || "1.0".equals(reply.optString("a2ui")));
                    }
                } else {
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json");
                connection.setRequestProperty("Authorization", "Bearer " + gateway.apiKey);
                connection.setRequestProperty("User-Agent", "LoToTi-Android/" + BuildConfig.VERSION_NAME);
                JSONObject body = new JSONObject();
                if (gateway.isAgent()) {
                    body = agentBody("Reply OK.", "", "en");
                } else {
                    body.put("model", MODEL);
                    body.put("messages", new JSONArray().put(message("user", "Reply OK.")));
                    body.put("max_tokens", 1);
                    body.put("stream", false);
                }
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream output = connection.getOutputStream()) { output.write(bytes); }
                int code = connection.getResponseCode();
                httpCode = code;
                reached = true;
                if (code >= 200 && code < 300)
                {
                    JSONObject reply = new JSONObject(read(connection.getInputStream()));
                    JSONArray choices = reply.optJSONArray("choices");
                    ready = gateway.isAgent() ? !reply.optString("answer").trim().isEmpty()
                            : !reply.has("error") && choices != null && choices.length() > 0
                            && choices.optJSONObject(0) != null
                            && choices.optJSONObject(0).optJSONObject("message") != null;
                }
                }
            }
            catch (Exception failure) { problem = failure; /* Never expose raw errors. */ }
            finally
            {
                if (connection != null) connection.disconnect();
                synchronized (this)
                {
                    // A slower probe must not overwrite a newer chat result.
                    if (checkedAt <= probeStarted)
                    {
                        connected = reached;
                        available = ready;
                        availability = ready ? "available" : reached ? "unavailable" : "offline";
                        failureReason = ready ? "" : classifyFailure(reached,httpCode,problem);
                        checkedAt = clock.now();
                    }
                    checking = false;
                }
                changed.run();
            }
        });
    }

    static String classifyFailure(boolean reached,int code,Exception failure) {
        if (!reached) {
            if (failure instanceof javax.net.ssl.SSLException) return "secure_connection";
            if (failure instanceof java.net.SocketTimeoutException) return "network_timeout";
            return "network_unreachable";
        }
        if (code==401||code==403) return "authorization";
        if (code==409) return "request_conflict";
        if (code==429) return "busy";
        if (code>=500) return "service_unavailable";
        if (code>=400) return "request_rejected";
        if (failure instanceof java.net.SocketTimeoutException) return "response_timeout";
        return "invalid_response";
    }

    private synchronized void recordRequestResult(boolean success, boolean gatewayReached, Exception failure)
    {
        // A valid HTTP response with unusable model output is NOT network disconnection.
        connected = gatewayReached;
        available = success;
        availability = success ? "available" : gatewayReached ? "unavailable" : "offline";
        failureReason = success ? "" : classifyFailure(gatewayReached,requestHttpCode,failure);
        checkedAt = clock.now();
    }

    void ask(String question, String diagnosticContext, String responseLanguage, Callback callback)
    {
        ask(question, diagnosticContext, responseLanguage, null, callback);
    }

    void ask(String question, String diagnosticContext, String responseLanguage, JSONObject action, Callback callback)
    {
        ask(question,diagnosticContext,responseLanguage,action,null,callback);
    }

    void ask(String question, String diagnosticContext, String responseLanguage, JSONObject action, JSONObject pollState, Callback callback)
    {
        final long version=turnVersion;
        executor.execute(() -> {
            if(version!=turnVersion)return;
            if (!gateway.isConfigured())
            {
                callback.onError("LoToTi AI is not configured in this build.");
                return;
            }
            requestReachedGateway = false;
            requestHttpCode = 0;
            try
            {
                callback.onAttempt();
                String text = gateway.isAgUi() ? requestAgUi(question, diagnosticContext, responseLanguage, action, pollState, callback, version)
                        : gateway.isAgent() ? requestAgent(question, diagnosticContext, responseLanguage, callback)
                        : requestStream(gateway, question, diagnosticContext, responseLanguage, callback);
                if (!gateway.isAgent() && (text == null || text.trim().isEmpty())) {
                    // Some reasoning-capable OpenAI gateways return HTTP 200 with
                    // reasoning-only SSE chunks and no final content. Attempt one
                    // normal completion before reporting a failure to the user.
                    logDiagnostic("stream_empty; retrying standard completion");
                    text = requestNonStreaming(gateway, question, diagnosticContext, responseLanguage, callback);
                }
                if (text == null || text.trim().isEmpty()) throw new IllegalStateException("empty_completion");
                if(version!=turnVersion)return;
                recordRequestResult(true, true, null);
                callback.onSuccess(text.trim());
            }
            catch (Exception failure)
            {
                if(version!=turnVersion)return;
                // Never log provider messages, raw error bodies, questions, or tokens.
                logDiagnostic("request_failed: " + failure.getClass().getSimpleName()
                        + "; gateway_reached=" + requestReachedGateway + "; reason=" + classifyFailure(requestReachedGateway,requestHttpCode,failure));
                recordRequestResult(false, requestReachedGateway, failure);
                callback.onError("LoToTi AI is temporarily unavailable. Please try again.");
            }
        });
    }

    private static JSONObject agentBody(String question, String context, String language) throws Exception {
        JSONObject body = new JSONObject();
        String lang = safe(language).replace('_','-');
        if (!java.util.Arrays.asList("en","fr","ar-DZ","ar","tr").contains(lang)) lang = "en";
        body.put("question", safe(question));
        body.put("context", safe(context));
        body.put("language", lang);
        return body;
    }

    // AG-UI staging transport. The server owns the agent and component policy.
    private String requestAgUi(String question, String context, String language, JSONObject action, JSONObject pollState, Callback callback,long version) throws Exception {
        String threadId = agUiThreadId;
        String runId = java.util.UUID.randomUUID().toString();
        JSONObject input = new JSONObject();
        input.put("threadId", threadId); input.put("runId", runId);
        JSONObject observations = new JSONObject();
        observations.put("vehicleContext", gateway.isBeta() && !BetaAiCredential.investor() ? "" : safe(context));
        observations.put("language", agentBody(question, context, language).getString("language"));
        input.put("state", observations);
        input.put("messages", new JSONArray().put(new JSONObject().put("id", java.util.UUID.randomUUID().toString()).put("role", "user").put("content", question)));
        input.put("tools", new JSONArray()); input.put("context", new JSONArray()); JSONObject props = new JSONObject().put("uiVersion", "a2ui-1.0").put("evidenceVersion",1);
        if(gateway.isBeta()){
            if(action!=null)throw new SecurityException("legacy action unsupported");
            if(pollState!=null&&!pollState.optString("scanSession").isEmpty()){
                props.put("scanSession",pollState.optString("scanSession"));
                if(pollState.optInt("actionProtocolVersion")==1)props.put("actionProtocolVersion",1);
            }
        } else {
        if (action != null) props.put("action", action);
        if (pollState != null) {
            props.put("pollConsentVersion",1);
            props.put("scanSession",pollState.optString("scanSession"));
            props.put("pollAvailable",pollState.optJSONArray("available"));
            if(pollState.optBoolean("interpretOnly"))props.put("interpretOnly",true);
            if(pollState.has("locationGrant"))props.put("locationGrant",pollState.getJSONObject("locationGrant"));
            if(pollState.has("grant"))props.put("pollGrant",pollState.getJSONObject("grant"));
            if(pollState.has("result"))props.put("pollResult",pollState.getJSONObject("result"));
        }
        }
        input.put("forwardedProps", props);
        HttpURLConnection connection = connections.open(new URL(gateway.baseUrl + "/ag-ui"));
        try {
            activeChat=connection;
            if(version!=turnVersion)throw new java.io.InterruptedIOException();
            connection.setConnectTimeout(15000); connection.setReadTimeout(140000);
            connection.setInstanceFollowRedirects(false); connection.setRequestMethod("POST"); connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json"); connection.setRequestProperty("Accept", "text/event-stream");
            connection.setRequestProperty("User-Agent", "LoToTi-Android/" + BuildConfig.VERSION_NAME);
            connection.setRequestProperty("Authorization", "Bearer " + gateway.apiKey);
            byte[] bytes = input.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
            int code = connection.getResponseCode(); requestHttpCode=code; requestReachedGateway = true;
            if (code != 200 || !safe(connection.getContentType()).startsWith("text/event-stream")) throw new IllegalStateException("agui_http_" + code);
            JSONArray toolEvents=new JSONArray();
            StringBuilder text = new StringBuilder(); JSONObject interaction = null, pollExecution=null; String messageId = null;
            boolean started = false, ended = false, finished = false, degraded = false;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.startsWith("data: ")) continue;
                    if (line.length() > 16000) throw new IllegalStateException("agui_event_size");
                    JSONObject event = new JSONObject(line.substring(6)); String type = event.optString("type");
                    if ("RUN_STARTED".equals(type) && !started && threadId.equals(event.optString("threadId")) && runId.equals(event.optString("runId"))) started = true;
                    else if ("CUSTOM".equals(type)&&started&&!ended&&"lototi.interpretation.v1".equals(event.optString("name"))){degraded="unavailable".equals(event.getJSONObject("value").optString("status"));}
                    else if ("CUSTOM".equals(type)&&started&&!ended&&"lototi.tool.v1".equals(event.optString("name"))){
                        JSONObject v=event.getJSONObject("value");
                        if(toolEvents.length()<16){toolEvents.put(v);callback.onTool(v);}
                    }
                    else if ("TEXT_MESSAGE_START".equals(type) && started && messageId == null && "assistant".equals(event.optString("role"))) messageId = event.getString("messageId");
                    else if ("TEXT_MESSAGE_CONTENT".equals(type) && messageId != null && !ended && messageId.equals(event.optString("messageId"))) {
                        String delta = event.getString("delta"); text.append(delta); if (text.length() > 6000) throw new IllegalStateException("agui_text_size"); callback.onDelta(delta);
                    } else if ("TEXT_MESSAGE_END".equals(type) && messageId != null && messageId.equals(event.optString("messageId"))) ended = true;
                    else if ("CUSTOM".equals(type) && ended && interaction == null && "lototi.interaction".equals(event.optString("name"))) {
                        JSONObject value = event.getJSONObject("value");
                        if (!messageId.equals(value.optString("messageId")) || !"choice".equals(value.optString("type"))) throw new IllegalStateException("agui_component");
                        interaction = value;
                    } else if ("CUSTOM".equals(type) && ended && interaction == null && "lototi.a2ui.v1".equals(event.optString("name"))) {
                        JSONObject value = event.getJSONObject("value");
                        if (!messageId.equals(value.optString("messageId")) || !value.has("surfaceId") || value.optJSONObject("intent") == null || value.optJSONArray("messages") == null || value.getJSONArray("messages").length() != 3) throw new IllegalStateException("a2ui_surface");
                        interaction = value;
                    } else if ("CUSTOM".equals(type) && ended && interaction==null && pollExecution==null && "lototi.poll.execute".equals(event.optString("name"))) {
                        if(pollState==null||!pollState.has("grant"))throw new IllegalStateException("unapproved_poll");
                        JSONObject value=event.getJSONObject("value"), grant=pollState.getJSONObject("grant");
                        if(!messageId.equals(value.optString("messageId"))||!grant.getString("grantId").equals(value.optString("grantId"))||!grant.getJSONArray("measurements").toString().equals(value.getJSONArray("measurements").toString()))throw new IllegalStateException("poll_scope");
                        pollExecution=value;
                    } else if ("RUN_FINISHED".equals(type) && ended && runId.equals(event.optString("runId")) && threadId.equals(event.optString("threadId"))) { finished = true; break; }
                    else if ("RUN_ERROR".equals(type)) throw new IllegalStateException("agui_run_error");
                    else throw new IllegalStateException("agui_unexpected_event");
                }
            }
            if (!finished || text.toString().trim().isEmpty()) throw new IllegalStateException("agui_incomplete");
            JSONObject result = new JSONObject().put("text", text.toString()).put("interaction", interaction == null ? JSONObject.NULL : interaction);
            if(pollExecution!=null)result.put("pollExecution",pollExecution);
            result.put("toolEvents",toolEvents);result.put("interpretationUnavailable",degraded);
            return "LOTOTI_AGUI_V1:" + result.toString();
        } finally { activeChat=null; connection.disconnect(); }
    }

    private String requestAgent(String question, String context, String language, Callback callback) throws Exception {
        HttpURLConnection connection = connections.open(new URL(gateway.baseUrl + "/legacy"));
        try {
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(140000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + gateway.apiKey);
            connection.setRequestProperty("User-Agent", "LoToTi-Android/" + BuildConfig.VERSION_NAME);
            byte[] bytes = agentBody(question, context, language).toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
            int code = connection.getResponseCode();
            requestHttpCode=code; requestReachedGateway = true;
            if (code < 200 || code >= 300) throw new IllegalStateException("agent_http_" + code);
            JSONObject root = new JSONObject(read(connection.getInputStream()));
            String answer = root.optString("answer", "");
            if (!answer.trim().isEmpty()) callback.onDelta(answer);
            return answer;
        } finally { connection.disconnect(); }
    }

    private String requestStream(Gateway gateway, String question, String diagnosticContext,
                                 String responseLanguage, Callback callback) throws Exception
    {
        URL url = new URL(gateway.baseUrl + "/chat/completions");
        HttpURLConnection connection = connections.open(url);
        try
        {
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(120000);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Accept", "text/event-stream");
            connection.setRequestProperty("User-Agent", "LoToTi-Android/" + BuildConfig.VERSION_NAME);
        connection.setRequestProperty("Authorization", "Bearer " + gateway.apiKey);
        connection.setRequestProperty("User-Agent", "LoToTi-Android/" + BuildConfig.VERSION_NAME);

        JSONObject body = new JSONObject();
        body.put("model", gateway.model);
        // Omit temperature: GPT-6 Sol routing rejects this optional parameter at runtime.
        body.put("stream", true);
        body.put("max_tokens", 4096);
        JSONArray messages = new JSONArray();
        messages.put(message("system", systemPrompt(responseLanguage)));
        messages.put(message("user", "DIAGNOSTIC CONTEXT:\n" + safe(diagnosticContext)
                + "\n\nUSER QUESTION:\n" + safe(question)));
        body.put("messages", messages);

        byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
        connection.setFixedLengthStreamingMode(data.length);
        try (OutputStream out = connection.getOutputStream()) { out.write(data); }

        int code = connection.getResponseCode();
        requestHttpCode=code; requestReachedGateway = true;
        if (code < 200 || code >= 300)
        {
            // Consume the body without surfacing it; provider errors can contain request details.
            read(connection.getErrorStream());
            throw new IllegalStateException("HTTP " + code);
        }

        StringBuilder answer = new StringBuilder();
        StringBuilder nonSse = new StringBuilder();
        int streamEvents = 0;
        int reasoningChars = 0;
        int malformedEvents = 0;
        String finishReason = null;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                connection.getInputStream(), StandardCharsets.UTF_8)))
        {
            String line;
            while ((line = reader.readLine()) != null)
            {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) continue;
                if (!trimmed.startsWith("data:"))
                {
                    nonSse.append(trimmed);
                    continue;
                }
                String payload = trimmed.substring(5).trim();
                if (payload.isEmpty() || "[DONE]".equals(payload)) continue;
                try
                {
                    JSONObject chunk = new JSONObject(payload);
                    streamEvents++;
                    JSONArray choices = chunk.optJSONArray("choices");
                    if (choices == null || choices.length() == 0) continue;
                    JSONObject choice = choices.optJSONObject(0);
                    if (choice != null && !choice.isNull("finish_reason")) finishReason = choice.optString("finish_reason", finishReason);
                    JSONObject delta = choice == null ? null : choice.optJSONObject("delta");
                    if (delta != null)
                    {
                        String reasoning = extractContent(delta.opt("reasoning_content"));
                        if (reasoning == null || reasoning.isEmpty()) reasoning = extractContent(delta.opt("reasoning"));
                        if (reasoning != null) reasoningChars += reasoning.length();
                    }
                    String text = extractContent(delta == null ? null : delta.opt("content"));
                    if (text == null || text.isEmpty()) text = extractContent(
                            choice == null ? null : choice.optJSONObject("message") == null ? null
                                    : choice.optJSONObject("message").opt("content"));
                    if (text == null || text.isEmpty()) text = extractContent(
                            choice == null ? null : choice.opt("text"));
                    if (text != null && !text.isEmpty())
                    {
                        String addition = appendStreamingChunk(answer, text);
                        if (!addition.isEmpty()) callback.onDelta(addition);
                    }
                }
                catch (Exception ignored)
                {
                    malformedEvents++;
                    // Ignore malformed keepalive/event chunks; final content is validated below.
                }
            }
        }

        if (answer.length() > 0) return answer.toString();

        // Compatibility fallback if an OpenAI-compatible server ignored stream=true.
        if (nonSse.length() > 0)
        {
            JSONObject root = new JSONObject(nonSse.toString());
            JSONArray choices = root.optJSONArray("choices");
            if (choices != null && choices.length() > 0)
            {
                JSONObject choice = choices.optJSONObject(0);
                JSONObject fullMessage = choice == null ? null : choice.optJSONObject("message");
                String text = extractContent(fullMessage == null ? null : fullMessage.opt("content"));
                if (text != null && !text.isEmpty())
                {
                    callback.onDelta(text);
                    return text;
                }
            }
        }
        return null;
        }
        finally { connection.disconnect(); }
    }

    private static void logDiagnostic(String detail)
    {
        try { Log.w(LOG_TAG, detail); }
        catch (RuntimeException ignored) { /* Local JVM unit tests lack the Android Log runtime. */ }
    }

    private String requestNonStreaming(Gateway gateway, String question, String diagnosticContext,
                                       String responseLanguage, Callback callback) throws Exception
    {
        HttpURLConnection connection = connections.open(new URL(gateway.baseUrl + "/chat/completions"));
        try {
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(120000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + gateway.apiKey);
            connection.setRequestProperty("User-Agent", "LoToTi-Android/" + BuildConfig.VERSION_NAME);
            JSONObject body = new JSONObject();
            body.put("model", MODEL);
            body.put("stream", false);
            // Preserve provider defaults for models with fixed sampling parameters.
            body.put("max_tokens", 4096);
            JSONArray messages = new JSONArray();
            messages.put(message("system", systemPrompt(responseLanguage)));
            messages.put(message("user", "DIAGNOSTIC CONTEXT:\n" + safe(diagnosticContext)
                    + "\n\nUSER QUESTION:\n" + safe(question)));
            body.put("messages", messages);
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(payload.length);
            try (OutputStream out = connection.getOutputStream()) { out.write(payload); }
            int code = connection.getResponseCode();
            requestHttpCode=code; requestReachedGateway = true;
            if (code < 200 || code >= 300) {
                read(connection.getErrorStream());
                throw new IllegalStateException("gateway_http_" + code);
            }
            JSONObject root = new JSONObject(read(connection.getInputStream()));
            JSONArray choices = root.optJSONArray("choices");
            JSONObject choice = choices == null ? null : choices.optJSONObject(0);
            JSONObject msg = choice == null ? null : choice.optJSONObject("message");
            String text = extractContent(msg == null ? null : msg.opt("content"));
            if (text != null && !text.trim().isEmpty()) callback.onDelta(text);
            return text;
        } finally { connection.disconnect(); }
    }

    /**
     * Some OpenAI-compatible bridges emit overlapping text windows instead of
     * strict token deltas (for example "P04" then "P0420" then "20 wa...").
     * Merge the longest meaningful suffix/prefix overlap so both the live UI
     * and final answer remain readable without disabling streaming.
     */
    private static String appendStreamingChunk(StringBuilder answer, String chunk)
    {
        if (chunk == null || chunk.isEmpty()) return "";
        if (answer.length() == 0)
        {
            answer.append(chunk);
            return chunk;
        }

        String current = answer.toString();
        if (chunk.startsWith(current))
        {
            String addition = chunk.substring(current.length());
            answer.append(addition);
            return addition;
        }

        int maxOverlap = Math.min(current.length(), chunk.length());
        int overlap = 0;
        for (int size = maxOverlap; size >= 2; size--)
        {
            if (current.regionMatches(current.length() - size, chunk, 0, size))
            {
                overlap = size;
                break;
            }
        }
        String addition = chunk.substring(overlap);
        answer.append(addition);
        return addition;
    }

    private static String systemPrompt(String responseLanguage)
    {
        String lang = safe(responseLanguage);
        if (lang.isEmpty()) lang = "en";
        String languageStyle = "";
        if ("ar-DZ".equalsIgnoreCase(lang) || "ar_DZ".equalsIgnoreCase(lang))
        {
            languageStyle = "\n\nALGERIAN DARIJA LANGUAGE PROFILE:\n"
                    + "- Reply in natural Algerian Darija, primarily Arabic script.\n"
                    + "- Use Algerian Darija for all ordinary words, instructions, menus and explanations. No French filler like connexion, réglages, données, paramètres, disponible, synchronisation or tableau de bord. Keep French only for established automotive part names and precise garage terms (for example capteur, calculateur, injecteur, bobine, bougie, débitmètre, papillon, turbo, catalyseur, sonde lambda, batterie, alternateur, boîte de vitesses).\n"
                    + "- Keep OBD/DTC codes, ECU names, acronyms, CAN identifiers, model names and measurements unchanged in Latin/LTR form (for example P0301, ELM327, 7E0 -> 7E8, 13.8 V, -12.5 %).\n"
                    + "- Prefer familiar Algerian phrasing over literal Modern Standard Arabic. Do not overdo slang; stay professional, concise and mechanically useful.\n"
                    + "- Do not translate a familiar French technical term into obscure formal Arabic merely for purity.\n";
        }
        return "Your public identity is LoToTi AI. Do not introduce backend provider or model names as your identity. You are an evidence-first automotive diagnostic copilot. Your job is to help the user understand what the available vehicle data actually supports, not to fill gaps with plausible-sounding guesses.\n\n"
                + "STRICT DIAGNOSTIC RULES:\n"
                + "1. Treat SESSION STATE and DATA SOURCE labels in the supplied context as authoritative. If there is no live OBD/ECU session and no Demo ECU stream, explicitly say that vehicle/engine health cannot be assessed from phone-only sensors.\n"
                + "2. Never convert missing information into a negative finding. If no DTC records were supplied, say 'no DTC records were supplied' — never 'there are no DTCs' unless a scan explicitly reports zero.\n"
                + "3. Phone accelerometer/GPS data is auxiliary. It cannot by itself confirm suspension condition, wheel slip, engine health, transmission health, emissions health, or absence of faults.\n"
                + "4. Never swap axes or invent sensor semantics. Use the exact supplied signal label, mnemonic, unit, and source.\n"
                + "5. Separate OBSERVED facts from INTERPRETATION and from NEXT CHECKS. Use calibrated language such as 'may', 'suggests', or 'cannot determine' when evidence is incomplete.\n"
                + "6. A local DTC database definition explains a code; it does not prove that code is present on the connected vehicle.\n"
                + "7. If evidence is insufficient, ask the user to connect to the ECU or run the relevant scan instead of inventing a diagnosis.\n"
                + "8. Flag safety-critical evidence clearly, but do not manufacture urgency.\n"
                + "9. If SESSION STATE is Demo, clearly identify simulated observations as simulated.\n"
                + "10. Reply in the app language code '" + lang + "' unless the user clearly writes in or requests another language.\n"
                + "11. Treat OBD Mode 09 VIN, calibration IDs and ECU names as raw vehicle-identity evidence. Do not invent make, model, year, engine, trim or market from a VIN/WMI when those decoded details are not explicitly supplied. If you make a VIN-derived inference, label it as an inference rather than ECU-reported fact.\n"
                + "12. LIVE describes the transport/session, not provenance. Never say data comes from a physical/real vehicle or physical ECU unless context explicitly states Source type: physical_ecu. If Source type is emulator or demo, clearly describe readings and DTCs as emulated/replayed/simulated while still analyzing them diagnostically.\n"
                + "13. Use concise Markdown with short headings and bullets. Avoid long generic disclaimers and avoid repeating the raw context unless useful."
                + languageStyle;
    }

    private static JSONObject message(String role, String content) throws Exception
    {
        JSONObject message = new JSONObject();
        message.put("role", role);
        message.put("content", content);
        return message;
    }

    private static String extractContent(Object content)
    {
        if (content instanceof String) return (String) content;
        if (content instanceof JSONArray)
        {
            StringBuilder builder = new StringBuilder();
            JSONArray parts = (JSONArray) content;
            for (int i = 0; i < parts.length(); i++)
            {
                JSONObject part = parts.optJSONObject(i);
                if (part != null && part.has("text")) builder.append(part.optString("text"));
            }
            return builder.toString();
        }
        return null;
    }

    private static String read(InputStream stream) throws Exception
    {
        if (stream == null) return "";
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8)))
        {
            String line;
            while ((line = reader.readLine()) != null) builder.append(line);
        }
        return builder.toString();
    }

    private static String safe(String value)
    {
        return value == null ? "" : value.trim();
    }

    void shutdown()
    {
        executor.shutdownNow();
        statusExecutor.shutdownNow();
    }
}
