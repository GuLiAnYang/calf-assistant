# Calf Assistant · 小牛语音助手

English · [简体中文](README.zh-CN.md)　·　Windows · Java 17+ · Porcupine · TestNG

**Say a wake word, ask a question, or dictate a paragraph into an open editor.** Calf listens for a wake word on your PC, detects the pause after your command, then routes the result to one of five Java handlers.

![Illustrative audio frames and the 2.4 second silence window](docs/workflow.svg)

[Offline test](#offline-test) · [Windows setup](#windows-setup) · [Add a command](#add-a-command)

## Offline test

Start with four synthetic audio tests. They run without a microphone, model files or service credentials. Maven needs network access to fetch uncached dependencies.

```sh
git clone https://github.com/GuLiAnYang/calf-assistant.git
cd calf-assistant
mvn -Dtest=VADModuleTest test
```

Look for `Tests run: 4, Failures: 0, Errors: 0`. The [tests](src/test/java/com/assistant/test/VADModuleTest.java) cover continuous speech, a short pause, end detection and buffer clearing. They use shorter thresholds than the desktop application.

### Why the pause?

At 16,000 samples per second, 512 samples take 32 ms. Each frame above the RMS threshold resets the quiet-frame count. With the default threshold of 2,000 and 75 consecutive quiet frames, the listening stage ends after about **2.4 seconds of silence**. Recognition and model latency come after that.

## Windows setup

Use a Windows desktop with a microphone, JDK 17 or 21 and Maven. Run from the repository root. The filenames in [Config.java](src/main/java/com/assistant/core/Config.java) resolve against the current working directory.

| Local file to supply | Purpose |
| --- | --- |
| `calf_zh_windows_v3_0_0.ppn` | Your Windows Porcupine v3 wake-word model |
| `porcupine_params_zh.pv` | Matching Chinese language parameters |

Use files you have permission to use. Speak the phrase trained into your model. Renaming the file does not change that phrase.

| Environment variable | Used by |
| --- | --- |
| `PICOVOICE_ACCESS_KEY` | Porcupine initialization |
| `BAIDU_API_KEY`, `BAIDU_SECRET_KEY` | Speech recognition and synthesis |
| `BAIDU_LLM_API_KEY` | Qianfan intent parsing and generation |

```powershell
mvn -DskipTests package
java -Dfile.encoding=UTF-8 -jar target/ai-voice-assistant-1.0-SNAPSHOT.jar
```

**Before speaking:** wake-word and silence detection run locally. Audio and text may be sent to cloud services. Prompts may appear in logs. The assistant can launch programs, change window focus and paste into the active application. Use an empty document for the first trial and close sensitive windows.

## Five commands to try

These are sample phrases. Actual routing depends on speech recognition and the intent model.

| Example | Expected action |
| --- | --- |
| 为什么天空是蓝色的？ | Speak an answer. Start here to test the speech path. |
| 打开记事本 | Launch an installed application. |
| 打开 GitHub 网站 | Open a URL in the browser. |
| 写一段春游邀请 | Generate text and paste it into the focused window. |
| 播放音乐 | Try the NetEase Cloud Music desktop client. |

## Troubleshooting

- **No wake-up** — Check microphone access, the working directory and the Windows model version.
- **Listening never ends** — Background noise may repeatedly reset the silence counter. Try a quieter room before tuning the threshold.
- **Text lands in the wrong place** — Keep the intended editor focused until generation finishes.

## Add a command

Follow [AssistantEngine](src/main/java/com/assistant/core/AssistantEngine.java) from wake-up to [VADModule](src/main/java/com/assistant/audio/VADModule.java). Implement [Command](src/main/java/com/assistant/command/Command.java), register it in [CommandDispatcher](src/main/java/com/assistant/command/CommandDispatcher.java), and update the intent prompt in Config. Test command selection with a fake target before trying real desktop actions.

## License

Original code is licensed under [Apache-2.0](LICENSE). Third-party libraries, models and assets retain their own terms.
