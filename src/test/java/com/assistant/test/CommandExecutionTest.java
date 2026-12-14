package com.assistant.test;

import com.assistant.ai.NLUModule;
import com.assistant.ai.TTSModule;
import com.assistant.command.CommandDispatcher;
import com.assistant.command.impl.*;
import com.assistant.core.CommandData;
import com.assistant.core.Config;
import com.assistant.system.SystemUtil;
import org.testng.annotations.AfterClass; // 【修改】使用 AfterClass 确保静态 MockedStatic 关闭
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.mockito.MockedStatic;
import org.mockito.Spy; // 【新增】使用 Spy 以便注入 Mock

import static org.mockito.Mockito.*;
import static org.testng.Assert.*;

/**
 * 核心指令执行模块的单元测试和集成测试
 */
public class CommandExecutionTest {

    // --- Mock 依赖 ---
    @Mock
    private NLUModule nluModule;
    @Mock
    private TTSModule ttsModule;

    // CommandDispatcher 依赖于 Mock 的 NLUModule 和 TTSModule
    private CommandDispatcher dispatcher;

    // OpenAppCommand 和 OpenUrlCommand 依赖于 SystemUtil，需要 Mock 静态方法
    private static MockedStatic<SystemUtil> systemUtilMock; // 静态引用
    // AnswerQuestionCommand 和 CreateTextCommand 依赖于 Config 的静态字段
    private static MockedStatic<Config> configMock; // 静态引用

    // 使用 Spy 确保对真实 Command 实例的调用能够被 Mockito 记录
    // 但在测试中，我们主要关注 Command 的执行结果，故直接实例化 Command 更方便。

    @BeforeClass
    public void beforeClass() {
        // 1. 开启静态 Mock
        systemUtilMock = mockStatic(SystemUtil.class);
        configMock = mockStatic(Config.class);
    }

    @AfterClass
    public void afterClass() {
        // 2. 关闭静态 Mock
        if (systemUtilMock != null) {
            systemUtilMock.close();
        }
        if (configMock != null) {
            configMock.close();
        }
    }


    @BeforeMethod
    public void setUp() {
        MockitoAnnotations.openMocks(this);

        // 每次测试重置 Mock 行为和调用计数
        reset(nluModule, ttsModule);
        systemUtilMock.clearInvocations();

        // 重新初始化 Dispatcher (它内部会初始化所有 Command)
        this.dispatcher = new CommandDispatcher(nluModule, ttsModule);

        // Mock Config 静态方法，确保 Mock 逻辑被执行
        configMock.when(Config::isConfigValid).thenReturn(true);

    }

    // --- 1. AnswerQuestionCommand 测试 ---

    @Test(description = "测试1.1：问答指令成功执行（LLM返回文本）")
    public void testAnswerQuestionCommand_Success() {
        String query = "什么是HTTP协议？";
        String expectedAnswer = "超文本传输协议（HTTP）是互联网上应用最为广泛的一种网络协议。";

        // Mock NLUModule.generateTextStream() 返回结果
        when(nluModule.generateTextStream(query)).thenReturn(expectedAnswer);

        // Mock TTSModule.speak() 是 void 方法
        // 【修正 1】使用块 Lambda 表达式 {}
        doAnswer(i -> {
            System.out.println("TTS Speak Mock Called: " + i.getArgument(0, String.class));
            return null; // void 方法返回 null
        }).when(ttsModule).speak(expectedAnswer);

        AnswerQuestionCommand command = new AnswerQuestionCommand(nluModule, ttsModule);
        CommandData data = new CommandData("answer_question", "", query);

        String result = command.execute(data);

        assertEquals(result, expectedAnswer, "问答指令执行失败，返回文本不匹配。");
        // 验证 NLU 和 TTS 是否被调用
        verify(nluModule, times(1)).generateTextStream(query);
        verify(ttsModule, times(1)).speak(expectedAnswer);
    }

    @Test(description = "测试1.2：问答指令失败（LLM返回空）")
    public void testAnswerQuestionCommand_EmptyResponse() {
        String query = "一个问题";
        String expectedFeedback = "抱歉，知识问答服务未能给出有效回复。";

        when(nluModule.generateTextStream(query)).thenReturn(null);

        AnswerQuestionCommand command = new AnswerQuestionCommand(nluModule, ttsModule);
        CommandData data = new CommandData("answer_question", "", query);

        String result = command.execute(data);

        assertEquals(result, expectedFeedback, "LLM 返回空时应返回默认失败反馈。");
        verify(nluModule, times(1)).generateTextStream(query);
        verify(ttsModule, never()).speak(anyString());
    }

    // --- 2. CreateTextCommand 测试 ---

    @Test(description = "测试2.1：文本生成指令成功执行")
    public void testCreateTextCommand_Success() {
        String query = "写一篇关于 AI 的短文";
        String generatedText = "AI, 人工智能，正在改变世界。";

        // Mock NLUModule.generateTextStream() 返回结果
        when(nluModule.generateTextStream(query)).thenReturn(generatedText);

        // Mock SystemUtil.pasteText() 是 void 方法
        // 【修正 2】使用块 Lambda 表达式 {}
        systemUtilMock.when(() -> SystemUtil.pasteText(generatedText))
                .thenAnswer(i -> {
                    System.out.println("SystemUtil.pasteText Mock Called.");
                    return null; // void 方法返回 null
                });

        CreateTextCommand command = new CreateTextCommand(nluModule);
        CommandData data = new CommandData("create_text", "", query);

        String result = command.execute(data);

        assertTrue(result.contains("已为您生成文章") && result.contains("粘贴到活动窗口"), "应返回成功生成和粘贴的反馈。");
        // 验证 NLU 和 SystemUtil.pasteText 是否被调用
        verify(nluModule, times(1)).generateTextStream(query);
        systemUtilMock.verify(() -> SystemUtil.pasteText(generatedText), times(1));
    }

    // --- 3. PlayMusicCommand 测试 ---

    @Test(description = "测试3.1：播放/暂停逻辑（成功）")
    public void testPlayMusicCommand_PlayPause() throws Exception {
        // 播放/暂停逻辑 (target 为空)
        PlayMusicCommand command = new PlayMusicCommand();
        CommandData data = new CommandData("play_music", "", "");

        // 模拟 OpenApp 成功
        systemUtilMock.when(() -> SystemUtil.openApplication("网易云音乐")).thenReturn(true);
        // 模拟找到窗口并激活
        systemUtilMock.when(() -> SystemUtil.isAppWindowPresent("网易云音乐", 5000)).thenReturn(true);

        // Mock Thread.sleep(200) 是不必要的，因为 PlayMusicCommand 中的 Thread.sleep 已经被移除了（或不影响核心逻辑）

        // Mock sendCtrlP 是 void 方法
        // 【修正 3】使用块 Lambda 表达式 {}
        systemUtilMock.when(() -> SystemUtil.sendCtrlP())
                .thenAnswer(i -> {
                    System.out.println("SystemUtil.sendCtrlP Mock Called.");
                    return null; // void 方法返回 null
                });

        String result = command.execute(data);

        assertTrue(result.contains("正在为您播放音乐"), "空目标应触发播放快捷键逻辑。");
        systemUtilMock.verify(() -> SystemUtil.openApplication("网易云音乐"), times(1));
        systemUtilMock.verify(() -> SystemUtil.isAppWindowPresent("网易云音乐", 5000), times(1));
        systemUtilMock.verify(() -> SystemUtil.sendCtrlP(), times(1)); // 核心验证点
    }

    @Test(description = "测试3.2：搜索歌曲逻辑（成功）")
    public void testPlayMusicCommand_SearchSong() throws Exception {
        String songName = "夜曲";
        String expectedUri = "orpheus://search/song/?s=%E5%A4%9C%E6%9B%B2";

        PlayMusicCommand command = new PlayMusicCommand();
        CommandData data = new CommandData("play_music", songName, "");

        // Mock openUrl 成功
        systemUtilMock.when(() -> SystemUtil.openUrl(expectedUri)).thenReturn(true);

        String result = command.execute(data);

        assertTrue(result.contains("搜索并播放【夜曲】"), "有目标时应触发搜索逻辑。");
        systemUtilMock.verify(() -> SystemUtil.openUrl(expectedUri), times(1));
        // 确保未执行播放/暂停逻辑
        systemUtilMock.verify(() -> SystemUtil.openApplication(anyString()), never());
        systemUtilMock.verify(() -> SystemUtil.isAppWindowPresent(anyString(), anyLong()), never());
        systemUtilMock.verify(() -> SystemUtil.sendCtrlP(), never());
    }
}
