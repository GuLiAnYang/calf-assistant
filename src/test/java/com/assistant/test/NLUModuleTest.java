package com.assistant.test;

import com.assistant.ai.NLUModule;
import com.assistant.core.AssistantEngine;
import com.assistant.core.CommandData;
import com.assistant.core.Config;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive; // 【新增导入】
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.testng.Assert.*;

/**
 * NLUModule 单元测试：重点测试意图解析、错误处理和对话历史管理。
 * 通过 Mock HttpClient 来模拟 LLM API 的响应。
 */
public class NLUModuleTest {

    @Mock
    private AssistantEngine assistantEngine;
    @Mock
    private HttpClient mockHttpClient; // Mock 真正的 HttpClient
    @Mock
    private HttpResponse<String> mockHttpResponse; // Mock API 响应

    private NLUModule nluModule;
    private MockedStatic<Config> configMock; // Mock 静态配置
    /**
     * 辅助方法：使用反射强制调用 NLUModule 的私有 addMessageToHistory 方法。
     * @param module 要调用的 NLUModule 实例
     */
    private void callAddMessageToHistory(NLUModule module, String role, String content) {
        try {
            java.lang.reflect.Method method = NLUModule.class.getDeclaredMethod("addMessageToHistory", String.class, String.class);
            method.setAccessible(true); // 强制取消 private 访问限制
            method.invoke(module, role, content);
        } catch (Exception e) {
            // 如果反射失败（例如方法名或参数列表不匹配），则中断测试
            throw new RuntimeException("反射调用 addMessageToHistory 失败", e);
        }
    }
    @BeforeMethod
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        // 注入 Mock 的 HttpClient
        nluModule = new NLUModule(assistantEngine);
        // 通过反射或其他方式（或使用 Spy）将 mockHttpClient 注入 nluModule
        // 由于 HttpClient 是 final，最简单的方式是使用 Spy 或在构造时传入 Mock。
        // 假设 NLUModule 已经有 setHttpClient 方法或通过构造函数/反射注入。
        // 这里采用最直接的假设：NLUModule 可以被实例化，且其内部的 httpClient 可以被mock掉 (通过 PowerMock/Mockito-Inline)
        // 实际操作中，我们使用反射注入 mockHttpClient
        injectMockHttpClient();


        // Mock Config.isConfigValid() 静态方法
        configMock = mockStatic(Config.class);
        configMock.when(Config::isConfigValid).thenReturn(true);

        // 确保每次测试前清除历史记录
        nluModule.clearHistory();
    }

    // 假设通过反射注入 mockHttpClient (实际项目中需要处理异常)
    private void injectMockHttpClient() {
        try {
            java.lang.reflect.Field field = NLUModule.class.getDeclaredField("httpClient");
            field.setAccessible(true);
            field.set(nluModule, mockHttpClient);
        } catch (Exception e) {
            throw new RuntimeException("无法注入 mockHttpClient", e);
        }
    }


    // 确保在每个测试结束时关闭 MockedStatic
    @org.testng.annotations.AfterMethod
    public void tearDown() {
        if (configMock != null) {
            configMock.close();
        }
    }

    // --- 1. 意图解析测试 (parseCommand) ---

    @Test(description = "测试1.1：成功解析 open_app 指令")
    public void testParseCommand_OpenAppSuccess() throws Exception {
        String argsJson = "{\"action\": \"open_app\", \"target\": \"微信\"}";
        String mockResponse = buildChatResponse(argsJson, true);

        // 【修正 1】使用 doReturn 解决泛型不匹配错误
        doReturn(mockHttpResponse)
                .when(mockHttpClient).send(any(HttpRequest.class), any());

        when(mockHttpResponse.statusCode()).thenReturn(200);
        when(mockHttpResponse.body()).thenReturn(mockResponse);

        CommandData result = nluModule.parseCommand("打开微信");

        assertEquals(result.getAction(), "open_app");
        assertEquals(result.getTarget(), "微信");
        assertEquals(result.getPrompt(), "");
        verify(mockHttpClient, times(1)).send(any(HttpRequest.class), any());
    }

    @Test(description = "测试1.2：成功解析 create_text 指令")
    public void testParseCommand_CreateTextSuccess() throws Exception {
        String argsJson = "{\"action\": \"create_text\", \"prompt\": \"写一篇关于量子计算的文章\"}";
        String mockResponse = buildChatResponse(argsJson, true);

        // 【修正 1】使用 doReturn 解决泛型不匹配错误
        doReturn(mockHttpResponse)
                .when(mockHttpClient).send(any(HttpRequest.class), any());

        when(mockHttpResponse.statusCode()).thenReturn(200);
        when(mockHttpResponse.body()).thenReturn(mockResponse);

        CommandData result = nluModule.parseCommand("帮我写一篇关于量子计算的文章");

        assertEquals(result.getAction(), "create_text");
        assertEquals(result.getTarget(), "");
        assertEquals(result.getPrompt(), "写一篇关于量子计算的文章");
    }

    @Test(description = "测试1.3：API 调用失败（状态码非200）")
    public void testParseCommand_ApiFailure() throws Exception {
        // 【修正 1】使用 doReturn 解决泛型不匹配错误
        doReturn(mockHttpResponse)
                .when(mockHttpClient).send(any(HttpRequest.class), any());

        when(mockHttpResponse.statusCode()).thenReturn(500);
        when(mockHttpResponse.body()).thenReturn("Internal Server Error");

        CommandData result = nluModule.parseCommand("随便说点什么");

        // 验证返回一个错误指令
        assertEquals(result.getAction(), "error");
        assertTrue(result.getPrompt().contains("LLM API 调用失败"));
    }

    // --- 2. 文本生成测试 (generateTextStream) ---

    @Test(description = "测试2.1：成功流式生成文本")
    public void testGenerateTextStream_Success() throws Exception {
        String expectedText = "这是一个流式生成的文本回复。";
        String sseContent = createSseResponse(expectedText);

        // 【修正 1】使用 doReturn 解决泛型不匹配错误
        doReturn(mockHttpResponse)
                .when(mockHttpClient).send(any(HttpRequest.class), any());

        when(mockHttpResponse.statusCode()).thenReturn(200);

        // 【修正 2】在 Lambda 中使用块表达式 {}
        // Mock HttpResponse.body() 方法，它返回一个 Stream<String>
        when(mockHttpResponse.body()).thenAnswer(invocation -> {
            // 模拟流式数据
            return sseContent.lines();
        });


        String result = nluModule.generateTextStream("帮我生成一篇文章");

        assertEquals(result, expectedText);

        // 验证历史记录是否正确更新 (用户消息 + 助手回复)
        List<JsonObject> history = getConversationHistory();
        assertEquals(history.size(), 2);
        assertTrue(history.get(0).get("content").getAsString().contains("帮我生成一篇文章"));
        assertTrue(history.get(1).get("content").getAsString().contains(expectedText));
    }


    @Test(description = "测试2.2：文本生成 API 失败")
    public void testGenerateTextStream_ApiFailure() throws Exception {
        // 【修正 1】使用 doReturn 解决泛型不匹配错误
        doReturn(mockHttpResponse)
                .when(mockHttpClient).send(any(HttpRequest.class), any());

        when(mockHttpResponse.statusCode()).thenReturn(400);
        when(mockHttpResponse.body()).thenReturn("API Key Invalid");
        // 模拟 nluModule 中 conversationHistory 初始状态
        String userQuery = "我的初始问题";
        callAddMessageToHistory(nluModule, "user", userQuery);
        assertEquals(getConversationHistory().size(), 1);

        String result = nluModule.generateTextStream("一个问题");

        assertNull(result);

        // 验证失败后，刚刚添加的用户消息被移除 (回滚)
        assertEquals(getConversationHistory().size(), 1, "API 失败后，用户消息应被回滚。");
        assertTrue(getConversationHistory().get(0).get("content").getAsString().contains("我的初始问题"));
    }

    // --- 3. 历史记录管理测试 (Conversation History) ---

    @Test(description = "测试3.1：历史记录最大长度限制")
    public void testConversationHistory_Limit() {
        String userQuery = "我的问题";
        for (int i = 0; i < 10; i++) {
            callAddMessageToHistory(nluModule, "user", userQuery + i);
        }

        // 确保历史记录不会超过 MAX_HISTORY_TURNS * 2 = 10 条消息 (5轮对话)
        // NLUModule 内部逻辑应保证不超过 MAX_HISTORY_TURNS
        // 假设 MAX_HISTORY_TURNS = 5
        List<JsonObject> history = getConversationHistory();
        assertEquals(history.size(), 5);
        assertTrue(history.get(0).get("content").getAsString().contains("Message 5"));
        assertTrue(history.get(4).get("content").getAsString().contains("Message 9"));
    }

    // --- 辅助方法 ---

    /**
     * 【修正 3】修改 buildChatResponse 辅助方法，使用 addProperty 添加 String
     */
    private String buildChatResponse(String content, boolean isToolCall) {
        JsonObject message = new JsonObject();
        message.addProperty("role", "assistant");

        if (isToolCall) {
            // 模拟 function_call 字段
            JsonObject functionCall = new JsonObject();
            functionCall.addProperty("name", "tool_call");
            functionCall.addProperty("arguments", content);
            message.add("function_call", functionCall);
            // 文本内容为空
            message.addProperty("content", "");
        } else {
            // 模拟普通文本回复
            message.addProperty("content", content);
        }

        JsonArray messages = new JsonArray();
        messages.add(message);

        JsonObject result = new JsonObject();
        // 模拟NLUModule解析需要的字段
        // 【修正 3】这里确保使用的都是 addProperty 或 add(key, JsonElement)
        result.addProperty("function_name", "tool_call");
        result.addProperty("function_args", isToolCall ? content : "{}");
        result.add("message", message);
        result.add("messages", messages); // 完整的 message 列表

        return new Gson().toJson(result);
    }

    /**
     * 生成一个百度千帆/ERNIE API 风格的 SSE 响应体
     */
    private String createSseResponse(String fullText) {
        StringBuilder sb = new StringBuilder();
        int chunkLength = fullText.length() / 4;

        // 确保 SSE 数据格式正确: data: {"result": "chunk"}
        for (int i = 0; i < fullText.length(); i += chunkLength) {
            String chunk = fullText.substring(i, Math.min(i + chunkLength, fullText.length()));
            JsonObject data = new JsonObject();
            data.addProperty("result", chunk);
            sb.append("data: ").append(new Gson().toJson(data)).append("\n\n");
        }
        sb.append("data: [DONE]\n\n");
        return sb.toString();
    }

    /**
     * 通过反射获取 NLUModule 的 conversationHistory 字段
     */
    private List<JsonObject> getConversationHistory() {
        try {
            java.lang.reflect.Field field = NLUModule.class.getDeclaredField("conversationHistory");
            field.setAccessible(true);
            return (List<JsonObject>) field.get(nluModule);
        } catch (Exception e) {
            throw new RuntimeException("无法获取 conversationHistory 字段", e);
        }
    }
}
