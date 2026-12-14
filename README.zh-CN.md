# Calf Assistant · 小牛语音助手

[English](README.md) · 简体中文　·　Windows · Java 17+ · Porcupine · TestNG

**用唤醒词叫醒小牛，问一个问题，或让它把一段文字写进打开的编辑器。** 小牛在电脑上监听唤醒词，检测说话后的停顿，再把识别结果分发给五种 Java 命令处理器。

![音频帧示意图，默认连续静音约 2.4 秒后结束采集](docs/workflow.svg)

[离线测试](#离线测试) · [Windows 配置](#windows-配置) · [新增命令](#新增命令)

## 离线测试

先跑四个合成音频测试。无需麦克风、模型或服务密钥。首次下载 Maven 依赖需要联网。

```sh
git clone https://github.com/GuLiAnYang/calf-assistant.git
cd calf-assistant
mvn -Dtest=VADModuleTest test
```

预期看到 `Tests run: 4, Failures: 0, Errors: 0`。[测试](src/test/java/com/assistant/test/VADModuleTest.java)覆盖连续说话、短暂停顿、静音结束和缓冲区清空。测试用的静音帧数小于桌面默认值。

### 为什么说完后要等一会？

每秒采集 16000 个样本，每帧 512 个样本，折合 32 毫秒。只要一帧的均方根能量超过阈值，静音计数就清零。默认阈值为 2000，连续 75 帧低于或等于阈值后结束采集，即**约 2.4 秒静音**。语音识别和模型响应还需要额外时间。

## Windows 配置

准备带麦克风的 Windows 桌面、JDK 17 或 21 和 Maven。从项目根目录启动，[Config.java](src/main/java/com/assistant/core/Config.java) 按当前工作目录定位模型。

| 自备文件 | 用途 |
| --- | --- |
| `calf_zh_windows_v3_0_0.ppn` | Windows 版 Porcupine v3 唤醒词模型 |
| `porcupine_params_zh.pv` | 配套中文语言参数 |

请自行取得有权使用的文件，放在项目根目录。实际唤醒词由模型决定，修改文件名不会改变唤醒词。

| 进程环境变量 | 用途 |
| --- | --- |
| `PICOVOICE_ACCESS_KEY` | 初始化 Porcupine |
| `BAIDU_API_KEY`、`BAIDU_SECRET_KEY` | 语音识别与合成 |
| `BAIDU_LLM_API_KEY` | 千帆意图解析与文本生成 |

```powershell
mvn -DskipTests package
java -Dfile.encoding=UTF-8 -jar target/ai-voice-assistant-1.0-SNAPSHOT.jar
```

**开口前请注意**：唤醒和静音检测在本地执行，语音与文本可能发送到云服务，提示词也可能写入日志。助手能启动程序、改变窗口焦点、向当前活动窗口粘贴内容。第一次试用请关闭敏感窗口，打开空白文档。

## 五种指令示例

以下是可尝试的说法，实际分发取决于语音识别与意图模型。

| 试着说 | 预期动作 |
| --- | --- |
| 为什么天空是蓝色的？ | 语音回答，适合先验证语音链路。 |
| 打开记事本 | 启动本机应用。 |
| 打开 GitHub 网站 | 用浏览器打开网页。 |
| 写一段春游邀请 | 生成文字并粘贴到当前活动窗口。 |
| 播放音乐 | 尝试调用网易云音乐桌面客户端。 |

## 常见问题

- **唤不醒**：核对麦克风权限、进程工作目录、Windows 模型版本与实际唤醒词。
- **一直监听**：背景声可能不断重置静音计数。先在安静环境复试，再考虑调整阈值。
- **文字贴错位置**：生成完成前，让目标编辑器保持在前台并聚焦输入区域。

## 新增命令

从 [AssistantEngine](src/main/java/com/assistant/core/AssistantEngine.java) 查看唤醒和 [VADModule](src/main/java/com/assistant/audio/VADModule.java) 的衔接。实现 [Command](src/main/java/com/assistant/command/Command.java)，在 [CommandDispatcher](src/main/java/com/assistant/command/CommandDispatcher.java) 注册，并同步调整 Config 中的意图提示。先用模拟目标验证命令选择，再测试真实桌面动作。

## 许可证

项目原创代码采用 [Apache-2.0](LICENSE)。第三方库、模型和素材仍遵循各自的许可条款。
