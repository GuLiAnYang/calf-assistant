package com.assistant.test;

import com.assistant.command.impl.OpenAppCommand;
import com.assistant.core.CommandData;
import com.assistant.system.SystemUtil;
import org.mockito.MockedStatic;
import org.testng.annotations.Test;

import static org.mockito.Mockito.*;
import static org.testng.Assert.*;

public class OpenAppCommandTest {

    private final OpenAppCommand command = new OpenAppCommand();

    /**
     * 测试 OpenAppCommand 对 SystemUtil.openApplication 的成功调用
     */
    @Test
    public void testExecute_OpenAppSuccess() {
        String targetApp = "VSCode";
        CommandData data = new CommandData("open_app", targetApp, "");

        // Mock SystemUtil 的静态方法
        try (MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {
            mockedSystem.when(() -> SystemUtil.openApplication(targetApp)).thenReturn(true);

            String feedback = command.execute(data);

            // 验证 SystemUtil.openApplication 被调用
            mockedSystem.verify(() -> SystemUtil.openApplication(targetApp), times(1));

            // 验证返回的反馈文本
            assertTrue(feedback.contains("已为您打开"), "应返回打开成功的反馈");
        }
    }

    /**
     * 测试 OpenAppCommand 对 SystemUtil.openApplication 的失败调用
     */
    @Test
    public void testExecute_OpenAppFailure() {
        String targetApp = "Invalid_App_Name";
        CommandData data = new CommandData("open_app", targetApp, "");

        try (MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {
            mockedSystem.when(() -> SystemUtil.openApplication(targetApp)).thenReturn(false);

            String feedback = command.execute(data);

            mockedSystem.verify(() -> SystemUtil.openApplication(targetApp), times(1));
            assertTrue(feedback.contains("未能成功启动"), "应返回打开失败的反馈");
        }
    }

    /**
     * 测试 target 为空时的处理
     */
    @Test
    public void testExecute_EmptyTarget() {
        CommandData data = new CommandData("open_app", "", "");
        String feedback = command.execute(data);
        assertFalse(feedback.contains("请提供一个应用名称"), "Target为空时应返回提示信息");
    }

    /**
     * 测试 URL 纠错逻辑 - 预设的中文网址 (例如: 百度 -> baidu.com)
     * NLU将“打开百度”识别成了 open_app:百度
     */
    @Test
    public void testExecute_UrlCorrection_KnownChineseUrl() {
        String target = "百度";
        CommandData data = new CommandData("open_app", target, "");

        try (MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {
            // OpenAppCommand 内部会委托给 OpenUrlCommand，OpenUrlCommand 会调用 openUrl
            mockedSystem.when(() -> SystemUtil.openUrl("baidu.com")).thenReturn(true);

            String feedback = command.execute(data);

            // 验证 openUrl 被调用，而不是 openApplication
            mockedSystem.verify(() -> SystemUtil.openApplication(anyString()), never());
            mockedSystem.verify(() -> SystemUtil.openUrl("baidu.com"), times(1));

            assertTrue(feedback.contains("已为您打开网址【baidu.com】"), "应成功纠错并打开网址");
        }
    }

    /**
     * 测试 URL 纠错逻辑 - 默认 .com 拼接 (例如: bilibili -> bilibili.com)
     */
    @Test
    public void testExecute_UrlCorrection_GenericUrl() {
        String target = "b站";
        CommandData data = new CommandData("open_app", target, "");

        try (MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {
            mockedSystem.when(() -> SystemUtil.openUrl("bilibili.com")).thenReturn(true);

            String feedback = command.execute(data);

            mockedSystem.verify(() -> SystemUtil.openUrl("bilibili.com"), times(1));
            assertTrue(feedback.contains("已为您打开网址【bilibili.com】"), "应成功纠错并打开网址");
        }
    }

    /**
     * 测试 URL 纠错逻辑 - 空白/默认目标回退到百度
     */
    @Test
    public void testExecute_UrlCorrection_EmptyFallback() {
        // NLU 识别目标为空，或目标被处理成 ".com"
        String target = " .com ";
        CommandData data = new CommandData("open_app", target, "");

        try (MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {
            mockedSystem.when(() -> SystemUtil.openUrl("baidu.com")).thenReturn(true);

            String feedback = command.execute(data);

            mockedSystem.verify(() -> SystemUtil.openUrl("baidu.com"), times(1));
            assertTrue(feedback.contains("已为您打开网址【baidu.com】"), "空目标应回退到打开 baidu.com");
        }
    }
}
