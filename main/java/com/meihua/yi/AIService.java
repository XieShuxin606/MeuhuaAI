package com.meihua.yi;

import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class AIService {
    private final MainActivity activity;
    private final Handler mainHandler;
    private final OkHttpClient httpClient;
    private final OkHttpClient aiClient;

    // 缓存用户输入的密钥
    private String openaiApiKey = "";
    private String mimoApiKey = "";
    private String mimoEndpoint = "https://api.xiaomimimo.com/v1";
    private String mimoModel = "mimo-v2.6-pro";

    public AIService(MainActivity activity) {
        this.activity = activity;
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build();
        // 解卦请求单独走一条长超时通道：DeepSeek 开了 thinking + reasoning_effort=high，
        // MiMo 一次要吐 5120 tokens，默认 30 秒读超时几乎必然失败。
        // newBuilder() 复用同一个连接池和调度器，不会额外占资源。
        this.aiClient = httpClient.newBuilder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .callTimeout(180, TimeUnit.SECONDS)
                .build();
    }

    // 把 OkHttp 异常翻译成用户看得懂的提示
    private String describeIOException(IOException e) {
        if (e instanceof SocketTimeoutException) {
            return "等待超时：模型思考时间过长。可以再点一次重试，或在设置里换用更快的模型。";
        }
        if (e instanceof UnknownHostException) {
            return "无法连接服务器，请检查网络后重试。";
        }
        if (e instanceof SSLException) {
            return "安全连接失败（可能是代理或证书问题），请检查网络环境。";
        }
        return "网络请求失败: " + e.getMessage();
    }

    // 前端调用：设置 OpenAI API Key
    @JavascriptInterface
    public void setOpenAIApiKey(String key) {
        this.openaiApiKey = key != null ? key.trim() : "";
    }

    // 前端调用：设置 MiMo API Key 和配置
    @JavascriptInterface
    public void setMiMoConfig(String apiKey, String endpoint, String model) {
        this.mimoApiKey = apiKey != null ? apiKey.trim() : "";
        if (endpoint != null && !endpoint.isEmpty()) {
            this.mimoEndpoint = endpoint.trim();
        }
        if (model != null && !model.isEmpty()) {
            this.mimoModel = model.trim();
        }
    }

    // 前端调用：测试 MiMo API Key
    @JavascriptInterface
    public void testMiMoApiKey(String apiKey, String callbackId) {
        String keyToTest = (apiKey != null && !apiKey.trim().isEmpty())
                ? apiKey.trim() : this.mimoApiKey;

        if (keyToTest.isEmpty()) {
            sendResultToWebView(callbackId, false, "未提供 API Key");
            return;
        }

        JSONObject requestBody = new JSONObject();
        try {
            requestBody.put("model", mimoModel);
            JSONArray messages = new JSONArray();
            JSONObject message = new JSONObject();
            message.put("role", "user");
            message.put("content", "测试连接");
            messages.put(message);
            requestBody.put("messages", messages);
            requestBody.put("max_completion_tokens", 1);
            requestBody.put("temperature", 0);
        } catch (Exception e) {
            sendResultToWebView(callbackId, false, "构建请求失败: " + e.getMessage());
            return;
        }

        String url = mimoEndpoint + "/chat/completions";
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer " + keyToTest)
                .post(RequestBody.create(
                        MediaType.parse("application/json"),
                        requestBody.toString()))
                .build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                sendResultToWebView(callbackId, false, "网络请求失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body() != null ? response.body().string() : "";
                if (response.isSuccessful()) {
                    sendResultToWebView(callbackId, true, "连接成功");
                } else {
                    sendResultToWebView(callbackId, false, "Key 验证失败: " + response.code() + " - " + responseBody);
                }
            }
        });
    }

    // 前端调用：使用 MiMo 解卦
    // 前端调用：使用 MiMo 解卦
    @JavascriptInterface
    public void mimoAiInterpret(String input, String callbackId) {
        if (mimoApiKey.isEmpty()) {
            sendResultToWebView(callbackId, false, "未配置 MIMO API Key");
            return;
        }

        // ★ 判断输入是 JSON payload 还是纯文本 prompt
        String prompt;
        try {
            JSONObject payload = new JSONObject(input);
            // 是 JSON，用 buildPrompt 构建完整提示词
            prompt = buildPrompt(payload);
        } catch (Exception e) {
            // 不是 JSON，当作纯文本 prompt 使用
            prompt = input;
        }

        JSONObject requestBody = new JSONObject();
        try {
            requestBody.put("model", mimoModel);
            JSONArray messages = new JSONArray();

            JSONObject systemMsg = new JSONObject();
            systemMsg.put("role", "system");
            systemMsg.put("content", "你是小米开发的AI助手。请用简洁的中文，根据提供的卦象信息给出解卦分析和建议。");
            messages.put(systemMsg);

            JSONObject userMsg = new JSONObject();
            userMsg.put("role", "user");
            userMsg.put("content", prompt);
            messages.put(userMsg);

            requestBody.put("messages", messages);
            requestBody.put("max_completion_tokens", 5120);
            requestBody.put("temperature", 1.0);
            requestBody.put("top_p", 0.95);
            requestBody.put("stream", false);
        } catch (Exception e) {
            sendResultToWebView(callbackId, false, "构建请求失败: " + e.getMessage());
            return;
        }

        String url = mimoEndpoint + "/chat/completions";
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer " + mimoApiKey)
                .post(RequestBody.create(
                        MediaType.parse("application/json"),
                        requestBody.toString()))
                .build();

        aiClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                sendResultToWebView(callbackId, false, describeIOException(e));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body() != null ? response.body().string() : "";
                System.out.println("[AIService] code:" + response.code() + " body:" + responseBody);
                try {
                    if (response.isSuccessful()) {
                        JSONObject json = new JSONObject(responseBody);
                        JSONArray choices = json.getJSONArray("choices");
                        if (choices.length() > 0) {
                            JSONObject firstChoice = choices.getJSONObject(0);
                            String content = "";
                            if (firstChoice.has("message")) {
                                content = firstChoice.getJSONObject("message").optString("content", "");
                            } else if (firstChoice.has("delta")) {
                                content = firstChoice.getJSONObject("delta").optString("content", "");
                            }
                            System.out.println("[AIService] content:" + content);
                            sendResultToWebView(callbackId, true, content.trim());
                        } else {
                            sendResultToWebView(callbackId, false, "AI 未返回有效结果");
                        }
                    } else {
                        sendResultToWebView(callbackId, false, "请求失败: " + response.code() + " - " + responseBody);
                    }
                } catch (Exception e) {
                    sendResultToWebView(callbackId, false, "解析响应失败: " + e.getMessage());
                }
            }
        });
    }


    // DeepSeek Key
    private String deepseekApiKey = "";
    private String deepseekEndpoint = "https://api.deepseek.com";
    private String deepseekModel = "deepseek-flash";

    @JavascriptInterface
    public void setDeepseekConfig(String apiKey, String endpoint, String model) {
        this.deepseekApiKey = apiKey != null ? apiKey.trim() : "";
        if (endpoint != null && !endpoint.isEmpty()) {
            this.deepseekEndpoint = endpoint.trim();
        }
        if (model != null && !model.isEmpty()) {
            this.deepseekModel = model.trim();
        }
    }

    @JavascriptInterface
    public void testDeepseekKey(String apiKey, String callbackId) {
        String keyToTest = (apiKey != null && !apiKey.trim().isEmpty())
                ? apiKey.trim() : this.deepseekApiKey;

        if (keyToTest.isEmpty()) {
            sendResultToWebView(callbackId, false, "未提供 API Key");
            return;
        }

        JSONObject requestBody = new JSONObject();
        try {
            requestBody.put("model", deepseekModel);
            JSONArray messages = new JSONArray();
            JSONObject message = new JSONObject();
            message.put("role", "user");
            message.put("content", "测试连接");
            messages.put(message);
            requestBody.put("messages", messages);
            requestBody.put("max_tokens", 10);
            requestBody.put("temperature", 0);
        } catch (Exception e) {
            sendResultToWebView(callbackId, false, "构建请求失败: " + e.getMessage());
            return;
        }

        String url = deepseekEndpoint + "/v1/chat/completions";
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer " + keyToTest)
                .post(RequestBody.create(
                        MediaType.parse("application/json"),
                        requestBody.toString()))
                .build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                sendResultToWebView(callbackId, false, "网络请求失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body() != null ? response.body().string() : "";
                System.out.println("[DeepSeek] code:" + response.code() + " body:" + responseBody);
                if (response.isSuccessful()) {
                    sendResultToWebView(callbackId, true, "连接成功");
                } else {
                    sendResultToWebView(callbackId, false, "Key 验证失败: " + response.code() + " - " + responseBody);
                }
            }
        });
    }


    @JavascriptInterface
    public void deepseekInterpret(String input, String callbackId) {
        if (deepseekApiKey.isEmpty()) {
            sendResultToWebView(callbackId, false, "未配置 DeepSeek API Key");
            return;
        }

        String prompt = input;
        try {
            JSONObject payload = new JSONObject(input);
            prompt = buildPrompt(payload);
        } catch (Exception e) {
            // 不是 JSON，当纯文本
        }

        JSONObject requestBody = new JSONObject();
        try {
            requestBody.put("model", deepseekModel);
            JSONArray messages = new JSONArray();

            JSONObject systemMsg = new JSONObject();
            systemMsg.put("role", "system");
            systemMsg.put("content", "你是AI助手。请用简洁的中文，根据提供的梅花易数卦象信息给出解卦分析和建议。");
            messages.put(systemMsg);

            JSONObject userMsg = new JSONObject();
            userMsg.put("role", "user");
            userMsg.put("content", prompt);
            messages.put(userMsg);

            requestBody.put("messages", messages);
            requestBody.put("max_tokens", 4096);
            requestBody.put("temperature", 1.0);
            requestBody.put("stream", false);

            JSONObject thinking = new JSONObject();
            thinking.put("type", "enabled");
            requestBody.put("thinking", thinking);

            requestBody.put("reasoning_effort", "high");
        } catch (Exception e) {
            sendResultToWebView(callbackId, false, "构建请求失败: " + e.getMessage());
            return;
        }

        String url = deepseekEndpoint + "/v1/chat/completions";
        Request request = new Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer " + deepseekApiKey)
                .post(RequestBody.create(
                        MediaType.parse("application/json"),
                        requestBody.toString()))
                .build();

        aiClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                sendResultToWebView(callbackId, false, describeIOException(e));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body() != null ? response.body().string() : "";
                System.out.println("[DeepSeek] code:" + response.code() + " body:" + responseBody);
                try {
                    if (response.isSuccessful()) {
                        JSONObject json = new JSONObject(responseBody);
                        JSONArray choices = json.getJSONArray("choices");
                        if (choices.length() > 0) {
                            JSONObject firstChoice = choices.getJSONObject(0);
                            String content = "";
                            if (firstChoice.has("message")) {
                                content = firstChoice.getJSONObject("message").optString("content", "");
                            } else if (firstChoice.has("delta")) {
                                content = firstChoice.getJSONObject("delta").optString("content", "");
                            }
                            sendResultToWebView(callbackId, true, content.trim());
                        } else {
                            sendResultToWebView(callbackId, false, "AI 未返回有效结果");
                        }
                    } else {
                        sendResultToWebView(callbackId, false, "请求失败: " + response.code() + " - " + responseBody);
                    }
                } catch (Exception e) {
                    sendResultToWebView(callbackId, false, "解析响应失败: " + e.getMessage());
                }
            }
        });
    }

//    // 前端调用：使用 OpenAI 解卦
//    @JavascriptInterface
//    public void openaiInterpret(String payloadJson, String callbackId) {
//        if (openaiApiKey.isEmpty()) {
//            sendResultToWebView(callbackId, false, "未配置 OPENAI_API_KEY");
//            return;
//        }
//
//        try {
//            JSONObject payload = new JSONObject(payloadJson);
//            String prompt = buildPrompt(payload);
//
//            JSONObject requestBody = new JSONObject();
//            requestBody.put("model", "gpt-3.5-turbo");
//            JSONArray messages = new JSONArray();
//            JSONObject message = new JSONObject();
//            message.put("role", "user");
//            message.put("content", prompt);
//            messages.put(message);
//            requestBody.put("messages", messages);
//            requestBody.put("temperature", 0.8);
//            requestBody.put("max_tokens", 200);
//
//            Request request = new Request.Builder()
//                    .url("https://api.openai.com/v1/chat/completions")
//                    .addHeader("Content-Type", "application/json")
//                    .addHeader("Authorization", "Bearer " + openaiApiKey)
//                    .post(RequestBody.create(
//                            MediaType.parse("application/json"),
//                            requestBody.toString()))
//                    .build();
//
//            httpClient.newCall(request).enqueue(new Callback() {
//                @Override
//                public void onFailure(Call call, IOException e) {
//                    sendResultToWebView(callbackId, false, "网络请求失败: " + e.getMessage());
//                }
//
//                @Override
//                public void onResponse(Call call, Response response) throws IOException {
//                    String responseBody = response.body() != null ? response.body().string() : "";
//                    try {
//                        if (response.isSuccessful()) {
//                            JSONObject json = new JSONObject(responseBody);
//                            JSONArray choices = json.getJSONArray("choices");
//                            if (choices.length() > 0) {
//                                String content = choices.getJSONObject(0)
//                                        .getJSONObject("message")
//                                        .optString("content", "");
//                                sendResultToWebView(callbackId, true, content.trim());
//                            } else {
//                                sendResultToWebView(callbackId, false, "AI 未返回有效结果");
//                            }
//                        } else {
//                            sendResultToWebView(callbackId, false, "请求失败: " + response.code() + " - " + responseBody);
//                        }
//                    } catch (Exception e) {
//                        sendResultToWebView(callbackId, false, "解析响应失败: " + e.getMessage());
//                    }
//                }
//            });
//        } catch (Exception e) {
//            sendResultToWebView(callbackId, false, "处理请求失败: " + e.getMessage());
//        }
//    }

    // 构建 OpenAI 解卦提示词（完全复制 server.js 中的逻辑）
    private String buildPrompt(JSONObject payload) {
        try {
            String q = payload.optString("q", "无");
            String method = payload.optString("method", "");
            int ui = payload.optInt("ui", 0);
            int li = payload.optInt("li", 0);
            int cl = payload.optInt("cl", 0);
            String lunar = payload.optString("lunar", "");
            String gz = payload.optString("gz", "");
            String st = payload.optString("st", "");
            String tiPos = payload.optString("tiPos", "");
            String yongPos = payload.optString("yongPos", "");
            JSONArray lines = payload.optJSONArray("lines");

            String[] trigrams = {"乾", "兑", "离", "震", "巽", "坎", "艮", "坤"};
            String[] hexMap = {"天", "泽", "火", "雷", "风", "水", "山", "地"};

            String uiName = ui >= 0 && ui < trigrams.length ? trigrams[ui] : "";
            String liName = li >= 0 && li < trigrams.length ? trigrams[li] : "";
            String full = (ui >= 0 && ui < hexMap.length ? hexMap[ui] : "") +
                    (li >= 0 && li < hexMap.length ? hexMap[li] : "");

            String linesText = "";
            if (lines != null && lines.length() == 6) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < lines.length(); i++) {
                    int v = lines.optInt(i, 0);
                    if (i > 0) sb.append("，");
                    sb.append("第").append(6 - i).append("爻：").append(v == 1 ? "阳爻" : "阴爻");
                }
                linesText = sb.toString();
            }

            String hexName = getHexName(lines, 1, cl);
            String hexChanged = getHexName(lines, 2, cl);

            return String.format(
                    "请根据以下卦象信息生成一段简洁的中文解卦参考，说明卦象特征、体用关系和关键建议\n\n" +
                            "提问：%s\n方式：%s\n本卦：%s%s（%s）\n互卦：%s\n变卦：%s\n" +
                            "体用关系：%s为体，%s为用\n动爻：第%d爻\n农历：%s\n干支：%s\n节气：%s\n八卦爻序：%s\n",
                    q, method, uiName, liName, full, hexName, hexChanged,
                    tiPos, yongPos, cl, lunar, gz, st, linesText);
        } catch (Exception e) {
            return "构建提示词失败: " + e.getMessage();
        }
    }

    // 计算卦名（复制 server.js 中的逻辑）
    private String getHexName(JSONArray lines, int type, int cl) {
        if (lines == null || lines.length() != 6) return "";

        if (type == 1) { // 互卦
            int[] ml = {lines.optInt(1, 0), lines.optInt(2, 0), lines.optInt(3, 0)};
            int[] mu = {lines.optInt(2, 0), lines.optInt(3, 0), lines.optInt(4, 0)};
            return triToName(mu) + triToName(ml);
        } else if (type == 2) { // 变卦
            int[] changed = new int[6];
            for (int i = 0; i < 6; i++) {
                changed[i] = lines.optInt(i, 0);
            }
            if (cl >= 1 && cl <= 6) {
                changed[cl - 1] = 1 - changed[cl - 1];
            }
            int[] upper = {changed[3], changed[4], changed[5]};
            int[] lower = {changed[0], changed[1], changed[2]};
            return triToName(upper) + triToName(lower);
        }
        return "";
    }

    // 三爻转卦名
    private String triToName(int[] tri) {
        if (tri == null || tri.length != 3) return "";
        String key = "" + tri[0] + tri[1] + tri[2];
        switch (key) {
            case "111": return "乾";
            case "110": return "兑";
            case "101": return "离";
            case "100": return "震";
            case "011": return "巽";
            case "010": return "坎";
            case "001": return "艮";
            case "000": return "坤";
            default: return "";
        }
    }

    // 回调到 WebView
    private void sendResultToWebView(String callbackId, boolean success, String result) {
        mainHandler.post(() -> {
            String js = String.format(
                    "javascript:if(window._aiCallback && window._aiCallback['%s']){window._aiCallback['%s'](%s, %s)}",
                    callbackId, callbackId,
                    success ? "true" : "false",
                    JSONObject.quote(result != null ? result : "")
            );
            activity.runWebViewJavascript(js);
        });
    }
}