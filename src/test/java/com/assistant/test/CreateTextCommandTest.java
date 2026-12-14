package com.assistant.test;

import com.assistant.ai.NLUModule;
import com.assistant.command.impl.CreateTextCommand;
import com.assistant.core.CommandData;
import com.assistant.core.Config;
import com.assistant.system.SystemUtil;
import org.mockito.MockedStatic;
import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.mockito.Mockito.*;
import static org.testng.Assert.assertTrue;

public class CreateTextCommandTest {

    private final NLUModule mockNluModule = mock(NLUModule.class);
    private final CreateTextCommand command = new CreateTextCommand(mockNluModule);

    /**
     * 测试 prompt 为空时的提示信息
     */
    @Test
    public void testExecute_EmptyPrompt() {
        CommandData data = new CommandData("create_text", "", "");
        String feedback = command.execute(data);
        assertEquals(feedback, "请告诉我您想要写什么，例如'写一篇关于人工智能的文章'。");
        // 确保没有调用 NLUModule
        verify(mockNluModule, never()).generateTextStream(anyString());
    }

    /**
     * 测试在 Mock 模式下执行 (逻辑隔离，不调用 NLU/API)
     */
    @Test
    public void testExecute_MockMode() {
        String userPrompt = "写一篇关于量子计算的文章";
        CommandData data = new CommandData("create_text", "", userPrompt);

        try (MockedStatic<Config> mockedConfig = mockStatic(Config.class);
             MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {

            // 设置 Mock 模式
            mockedConfig.when(Config::isConfigValid).thenReturn(false);
            // 依赖 Config.isConfigValid() || Config.ENABLE_MOCK
            // 假设 ENABLE_MOCK 为 true

            String feedback = command.execute(data);

            // 1. 验证 NLU API 未被调用
            verify(mockNluModule, never()).generateTextStream(anyString());

            // 2. 验证返回的文本是 Mock 文本
            assertTrue(feedback.contains("【Mock文本】"), "应返回 Mock 模式的文本");

            // 3. 验证 SystemUtil.pasteText 被调用
            mockedSystem.verify(() -> SystemUtil.pasteText(anyString()), times(1));

        } catch (Exception e) {
            // 静态 Mock 异常处理
            e.printStackTrace();
        }
    }

    /**
     * 测试 API 调用成功路径
     */
    @Test
    public void testExecute_ApiSuccess() throws Exception {
        String userPrompt = "写一篇关于 Unit Test 的文章";
        String generatedContent = "单元测试是软件开发中的重要一环。";
        CommandData data = new CommandData("create_text", "", userPrompt);

        try (MockedStatic<Config> mockedConfig = mockStatic(Config.class);
             MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {

            // 禁用 Mock 模式，并设置配置有效
            mockedConfig.when(Config::isConfigValid).thenReturn(true);

            // 模拟 NLUModule 返回成功内容
            when(mockNluModule.generateTextStream(userPrompt)).thenReturn(generatedContent);

            String feedback = command.execute(data);

            // 1. 验证 NLU API 被调用
            verify(mockNluModule, times(1)).generateTextStream(userPrompt);

            // 2. 验证返回的反馈文本
            assertEquals(feedback, "文本生成内容已成功粘贴到活动窗口。");

            // 3. 验证 SystemUtil.pasteText 被调用且内容正确
            mockedSystem.verify(() -> SystemUtil.pasteText(generatedContent), times(1));

        }
    }

    /**
     * 测试 API 返回空内容路径
     */
    @Test
    public void testExecute_ApiReturnsEmpty() throws Exception {
        String userPrompt = "写一篇短文";
        CommandData data = new CommandData("create_text", "", userPrompt);

        try (MockedStatic<Config> mockedConfig = mockStatic(Config.class);
             MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {

            mockedConfig.when(Config::isConfigValid).thenReturn(true);

            // 模拟 NLUModule 返回空内容
            when(mockNluModule.generateTextStream(userPrompt)).thenReturn("");

            String feedback = command.execute(data);

            // 1. 验证 NLU API 被调用
            verify(mockNluModule, times(1)).generateTextStream(userPrompt);

            // 2. 验证返回的反馈文本
            assertEquals(feedback, "抱歉，文本生成服务返回了空内容。");

            // 3. 验证 SystemUtil.pasteText 未被调用
            mockedSystem.verify(() -> SystemUtil.pasteText(anyString()), never());
        }
    }
}
