package com.assistant.test;

import com.assistant.command.impl.OpenUrlCommand;
import com.assistant.core.CommandData;
import com.assistant.system.SystemUtil;
import org.mockito.MockedStatic;
import org.testng.annotations.Test;

import static org.testng.Assert.assertTrue;
import static org.testng.Assert.assertEquals;
import static org.mockito.Mockito.*;

public class OpenUrlCommandTest {

    private final OpenUrlCommand command = new OpenUrlCommand();

    /**
     * 测试 OpenUrlCommand 对 SystemUtil.openUrl 的成功调用
     */
    @Test
    public void testExecute_OpenUrlSuccess() {
        String targetUrl = "https://www.google.com/search?q=test";
        CommandData data = new CommandData("open_url", targetUrl, "");

        try (MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {
            mockedSystem.when(() -> SystemUtil.openUrl(targetUrl)).thenReturn(true);

            String feedback = command.execute(data);

            mockedSystem.verify(() -> SystemUtil.openUrl(targetUrl), times(1));
            assertTrue(feedback.contains("已为您打开网址"), "应返回打开成功的反馈");
            assertTrue(feedback.contains(targetUrl), "反馈文本应包含目标网址");
        }
    }

    /**
     * 测试 OpenUrlCommand 对 SystemUtil.openUrl 的失败调用
     */
    @Test
    public void testExecute_OpenUrlFailure() {
        String targetUrl = "http://bad-url-protocol";
        CommandData data = new CommandData("open_url", targetUrl, "");

        try (MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {
            mockedSystem.when(() -> SystemUtil.openUrl(targetUrl)).thenReturn(false);

            String feedback = command.execute(data);

            mockedSystem.verify(() -> SystemUtil.openUrl(targetUrl), times(1));
            assertTrue(feedback.contains("未能成功打开网址"), "应返回打开失败的反馈");
        }
    }

    /**
     * 测试 target 为空时的处理
     */
    @Test
    public void testExecute_EmptyTarget() {
        CommandData data = new CommandData("open_url", "", "");
        String feedback = command.execute(data);
        assertEquals(feedback, "请提供一个有效的网址，例如 '打开百度首页'。");
    }
}
