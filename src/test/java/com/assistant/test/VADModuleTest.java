package com.assistant.test;

import com.assistant.audio.VADModule;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;

import static org.testng.Assert.*;

/**
 * VADModule 单元测试：重点测试 RMS 计算、帧处理和静音检测逻辑。
 */
public class VADModuleTest {

    private VADModule vadModule;
    // 阈值设置为 100.0，模拟真实应用中的音量界限
    private final double THRESHOLD = 100.0;
    private final int SILENCE_FRAMES = 3;

    @BeforeMethod
    public void setUp() {
        // 每次测试前初始化 VADModule，阈值 100，连续 3 帧静音判定结束
        vadModule = new VADModule(THRESHOLD, SILENCE_FRAMES);
    }

    // --- 辅助方法：生成音频帧 ---

    /**
     * 生成一个所有采样点都具有相同振幅的 short[] 帧，以达到指定的 RMS 能量。
     * @param size 帧大小（采样点数）
     * @param rms 期望的 RMS 值
     */
    private short[] generateFrame(int size, double rms) {
        short[] frame = new short[size];
        // 简化计算：如果所有采样点 s 相同，RMS = s
        // 为了确保 RMS 接近期望值，这里设置一个平均振幅
        // 实际上：RMS = sqrt( sum(s^2) / N )
        // 假设所有 s 相同，s = rms * sqrt(N)
        // 实际应用中，直接用 rms 填充 (会稍微偏离，但足以用于阈值测试)
        short value = (short) Math.max(1, Math.min(Short.MAX_VALUE, (int) rms));

        for (int i = 0; i < size; i++) {
            frame[i] = value;
        }
        return frame;
    }

    // --- VADModuleTest.java: 90, 94, 98, 100, 135 行的 isSpeaking() 错误已修正 ---

    // RMS 能量测试不再需要，因为它是私有方法。

    @Test(description = "测试1.1：持续语音活动")
    public void testProcessFrame_ContinuousSpeech() {
        // 语音帧 (高于阈值)
        short[] speechFrame = generateFrame(1600, THRESHOLD + 50);

        // 1. 初始状态
        assertFalse(vadModule.isSpeaking(), "初始状态应为非说话中。");

        // 2. 处理语音帧，缓冲区应开始累积，但未触发结束
        assertFalse(vadModule.processFrame(speechFrame), "第一帧语音不应触发结束。");
        assertTrue(vadModule.isSpeaking(), "第一帧语音后应标记为说话中。");

        // 3. 连续处理
        assertFalse(vadModule.processFrame(speechFrame), "持续语音不应触发结束。");
        assertTrue(vadModule.isSpeaking(), "持续语音应标记为说话中。");
    }

    @Test(description = "测试1.2：静音帧不足以触发结束")
    public void testProcessFrame_SilenceNotEnough() {
        short[] speechFrame = generateFrame(1600, THRESHOLD + 50);
        short[] silenceFrame = generateFrame(1600, THRESHOLD - 50);

        // 1. 说话开始
        vadModule.processFrame(speechFrame);
        assertTrue(vadModule.isSpeaking(), "开始说话。");

        // 2. 静音帧 1 (SILENCE_FRAMES = 3)
        assertFalse(vadModule.processFrame(silenceFrame), "静音帧 1 不应触发结束。");
        assertTrue(vadModule.isSpeaking(), "静音帧 1 后仍应标记为说话中。");

        // 3. 静音帧 2
        assertFalse(vadModule.processFrame(silenceFrame), "静音帧 2 不应触发结束。");
        assertTrue(vadModule.isSpeaking(), "静音帧 2 后仍应标记为说话中。");

        // 4. 处理一个语音帧，静音计数器应重置
        assertFalse(vadModule.processFrame(speechFrame), "新一轮语音开始。");
        assertTrue(vadModule.isSpeaking(), "新一轮语音开始。");
    }

    @Test(description = "测试1.3：静音帧触发语音结束")
    public void testProcessFrame_SilenceTriggerEnd() {
        short[] speechFrame = generateFrame(1600, THRESHOLD + 50);
        short[] silenceFrame = generateFrame(1600, THRESHOLD - 50);

        // 1. 说话开始
        vadModule.processFrame(speechFrame);

        // 2. 静音帧 1, 2
        assertFalse(vadModule.processFrame(silenceFrame), "静音帧 1 不应触发结束。");
        assertFalse(vadModule.processFrame(silenceFrame), "静音帧 2 不应触发结束。");
        assertTrue(vadModule.isSpeaking(), "静音帧 2 后仍应标记为说话中。");

        // 3. 静音帧 3 (触发结束)
        assertTrue(vadModule.processFrame(silenceFrame), "静音帧 3 应该触发结束。");
        // 注意：VADModule 内部逻辑是 processFrame 返回 true，但 isSpeaking() 只有在 getAndClearAudioBuffer() 后才变为 false。
        assertTrue(vadModule.isSpeaking(), "触发结束时，缓冲区仍有数据，应为说话中。");

        // 4. 清空缓冲区后
        vadModule.getAndClearAudioBuffer();
        assertFalse(vadModule.isSpeaking(), "清空缓冲区后应标记为非说话中。");
    }

    @Test(description = "测试2.1：缓冲区内容提取和清空")
    public void testAudioBuffer_ContentAndClear() {
        short[] frame1 = {1000, 2000};
        short[] frame2 = {3000, 4000};

        // 假设帧大小为 2

        // 1. 处理帧 (模拟语音活动 - 确保高于阈值)
        vadModule.processFrame(generateFrame(2, THRESHOLD + 50));
        vadModule.processFrame(frame1);
        vadModule.processFrame(frame2);

        // 2. 模拟静音并触发结束 (连续 3 帧静音)
        short[] silenceFrame = generateFrame(2, THRESHOLD - 50);
        vadModule.processFrame(silenceFrame); // 静音 1
        vadModule.processFrame(silenceFrame); // 静音 2
        vadModule.processFrame(silenceFrame); // 静音 3 -> 触发结束

        // 总共 6 帧 * 2 采样点 = 12 采样点
        // 12 采样点 * 2 字节/采样点 = 24 字节

        byte[] buffer = vadModule.getAndClearAudioBuffer();

        // 缓冲区应包含所有捕获到的帧（包括静音帧，直到语音结束）
        assertEquals(buffer.length, 24, "缓冲区字节长度不正确。");

        // 验证清空状态
        byte[] emptyBuffer = vadModule.getAndClearAudioBuffer();
        assertEquals(emptyBuffer.length, 0, "缓冲区应已被清空。");
        assertFalse(vadModule.isSpeaking(), "清空后应为非说话中。");
    }
}
