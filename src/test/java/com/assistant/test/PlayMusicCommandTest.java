package com.assistant.test;

import com.assistant.command.impl.PlayMusicCommand;
import com.assistant.core.CommandData;
import com.assistant.system.SystemUtil;
import org.mockito.MockedStatic;
import org.testng.annotations.Test;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import static org.testng.Assert.assertTrue;
import static org.testng.Assert.assertEquals;
import static org.mockito.Mockito.*;

public class PlayMusicCommandTest {

    private final PlayMusicCommand command = new PlayMusicCommand();

    /**
     * 测试有歌曲名时的搜索播放逻辑 (orpheus://search/song)
     */
    @Test
    public void testExecute_SearchSongSuccess() throws Exception {
        String songName = "周杰伦-晴天";
        String encodedSongName = URLEncoder.encode(songName, StandardCharsets.UTF_8.name());
        String expectedUri = "orpheus://search/song/?s=" + encodedSongName;
        CommandData data = new CommandData("play_music", songName, "");

        try (MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {
            mockedSystem.when(() -> SystemUtil.openUrl(expectedUri)).thenReturn(true);

            String feedback = command.execute(data);

            // 验证 openUrl 被调用且 URI 正确
            mockedSystem.verify(() -> SystemUtil.openUrl(expectedUri), times(1));
            assertTrue(feedback.contains("搜索并播放"), "应返回搜索播放成功的反馈");
        }
    }

    /**
     * 测试有歌曲名时的搜索播放失败逻辑
     */
    @Test
    public void testExecute_SearchSongFailure() throws Exception {
        String songName = "周杰伦-晴天";
        String expectedUri = "orpheus://search/song/?s=" + URLEncoder.encode(songName, StandardCharsets.UTF_8.name());
        CommandData data = new CommandData("play_music", songName, "");

        try (MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {
            mockedSystem.when(() -> SystemUtil.openUrl(expectedUri)).thenReturn(false);

            String feedback = command.execute(data);

            // 验证 openUrl 被调用
            mockedSystem.verify(() -> SystemUtil.openUrl(expectedUri), times(1));
            assertTrue(feedback.contains("无法通过 URI 协议播放"), "应返回 URI 播放失败的反馈");
        }
    }

    /**
     * 测试无歌曲名时，使用快捷键播放逻辑 (打开应用 -> 激活窗口 -> CTRL+P)
     * (SystemUtil.isAppWindowPresent 和 Thread.sleep 都要被 Mock 或忽略)
     */
    @Test
    public void testExecute_HotkeyPlaySuccess() throws Exception {
        CommandData data = new CommandData("play_music", "", ""); // target 为空

        try (MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {
            // 1. Mock openApplication 成功
            mockedSystem.when(() -> SystemUtil.openApplication("netease_cloud_music")).thenReturn(true);
            // 2. Mock isAppWindowPresent 成功
            mockedSystem.when(() -> SystemUtil.isAppWindowPresent(eq("网易云音乐"), anyLong())).thenReturn(true);

            // 忽略 Thread.sleep
            try (MockedStatic<Thread> mockedThread = mockStatic(Thread.class)) {
                String feedback = command.execute(data);

                // 验证 openApplication 被调用
                mockedSystem.verify(() -> SystemUtil.openApplication("netease_cloud_music"), times(1));
                // 验证窗口查找被调用
                mockedSystem.verify(() -> SystemUtil.isAppWindowPresent(eq("网易云音乐"), anyLong()), times(1));
                // 验证 sendCtrlP 被调用
                mockedSystem.verify(() -> SystemUtil.sendCtrlP(), times(1));

                assertEquals(feedback, "好的，正在为您播放音乐。");
            }
        }
    }

    /**
     * 测试快捷键播放逻辑，应用启动失败
     */
    @Test
    public void testExecute_HotkeyPlayAppFailure() throws Exception {
        CommandData data = new CommandData("play_music", "", "");

        try (MockedStatic<SystemUtil> mockedSystem = mockStatic(SystemUtil.class)) {
            // 1. Mock openApplication 失败
            mockedSystem.when(() -> SystemUtil.openApplication("netease_cloud_music")).thenReturn(false);

            String feedback = command.execute(data);

            // 验证 openApplication 被调用
            mockedSystem.verify(() -> SystemUtil.openApplication("netease_cloud_music"), times(1));
            // 验证 sendCtrlP 未被调用
            mockedSystem.verify(() -> SystemUtil.sendCtrlP(), never());

            assertTrue(feedback.contains("未能成功启动网易云音乐"), "应返回应用启动失败的反馈");
        }
    }
}
