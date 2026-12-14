package com.assistant.test;

import com.assistant.ai.NLUModule;
import com.assistant.ai.TTSModule;
import com.assistant.command.impl.AnswerQuestionCommand;
import com.assistant.core.CommandData;
import com.assistant.core.Config;
import org.mockito.MockedStatic;
import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;
import static org.mockito.Mockito.*;

public class AnswerQuestionCommandTest {

    private final NLUModule mockNluModule = mock(NLUModule.class);
    private final TTSModule mockTtsModule = mock(TTSModule.class);
    private final AnswerQuestionCommand command = new AnswerQuestionCommand(mockNluModule, mockTtsModule);

    /**
     * 测试 prompt 为空时的提示信息
     */
    @Test
    public void testExecute_EmptyPrompt() {
        CommandData data = new CommandData("answer_question", "", "");
        String feedback = command.execute(data);
        assertEquals(feedback, "对不起，听不懂呢。");
        verify(mockNluModule, never()).generateTextStream(anyString());
    }

    /**
     * 测试在 Mock 模式下执行
     */
    @Test
    public void testExecute_MockMode() {
        String userPrompt = "HTTP是什么";
        CommandData data = new CommandData("answer_question", "", userPrompt);

        try (MockedStatic<Config> mockedConfig = mockStatic(Config.class)) {
            // 启用 Mock 模式 (通过 isConfigValid() || ENABLE_MOCK)
            mockedConfig.when(Config::isConfigValid).thenReturn(false);

            String feedback = command.execute(data);

            // 1. 验证 NLU API 未被调用
            verify(mockNluModule, never()).generateTextStream(anyString());

            // 2. 验证返回的文本是 Mock 文本
            assertTrue(feedback.contains("【Mock回答】"), "应返回 Mock 模式的文本");
        }
    }

    /**
     * 测试 API 调用成功路径
     */
    @Test
    public void testExecute_ApiSuccess() throws Exception {
        String userPrompt = "量子计算的原理";
        String expectedAnswer = "量子计算利用量子力学的叠加和纠缠等特性，可以解决经典计算机难以处理的问题。";
        CommandData data = new CommandData("answer_question", "", userPrompt);

        try (MockedStatic<Config> mockedConfig = mockStatic(Config.class)) {
            // 禁用 Mock 模式，并设置配置有效
            mockedConfig.when(Config::isConfigValid).thenReturn(true);

            // 模拟 NLUModule 返回成功内容
            when(mockNluModule.generateTextStream(userPrompt)).thenReturn(expectedAnswer);

            String feedback = command.execute(data);

            // 1. 验证 NLU API 被调用
            verify(mockNluModule, times(1)).generateTextStream(userPrompt);

            // 2. 验证返回的反馈文本
            assertEquals(feedback, expectedAnswer);

            // 3. 验证 TTS Module 的播放方法被调用 (AnswerQuestionCommand 负责播放答案)
            verify(mockTtsModule, times(1)).speak(expectedAnswer);
        }
    }

    /**
     * 测试 API 返回空内容路径
     */
    @Test
    public void testExecute_ApiReturnsEmpty() throws Exception {
        String userPrompt = "一个没人知道的问题";
        CommandData data = new CommandData("answer_question", "", userPrompt);

        try (MockedStatic<Config> mockedConfig = mockStatic(Config.class)) {

            mockedConfig.when(Config::isConfigValid).thenReturn(true);

            // 模拟 NLUModule 返回空内容
            when(mockNluModule.generateTextStream(userPrompt)).thenReturn(null);

            String feedback = command.execute(data);

            // 1. 验证 NLU API 被调用
            verify(mockNluModule, times(1)).generateTextStream(userPrompt);

            // 2. 验证返回的反馈文本
            assertEquals(feedback, "抱歉，问答服务没有返回有效的答案。");

            // 3. 验证 TTS Module 的播放方法未被调用
            verify(mockTtsModule, never()).speak(anyString());
        }
    }
}
