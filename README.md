# Calf Assistant

A Windows voice assistant written in Java. A local wake word starts a recording. Voice activity detection finds the end of the utterance, and the assistant routes the recognized intent to a command such as opening an app or creating text.

[中文使用说明](README.zh-CN.md)

## Try the audio logic first

With JDK 17 or 21 and Maven, run `mvn -Dtest=VADModuleTest test`. Four synthetic audio checks exercise speech, silence, end-of-speech detection and buffer clearing. No microphone, model files or service keys are needed for these checks.

## Run the desktop assistant

1. Obtain a compatible Porcupine v3 Windows wake word and Chinese language model from your provider. Place them in the project root as `calf_zh_windows_v3_0_0.ppn` and `porcupine_params_zh.pv`. Use your own licensed files.
2. Set `PICOVOICE_ACCESS_KEY`, `BAIDU_API_KEY`, `BAIDU_SECRET_KEY` and `BAIDU_LLM_API_KEY` in the process environment.
3. Run from the project root with a microphone available.

```sh
mvn -DskipTests package
java -Dfile.encoding=UTF-8 -jar target/ai-voice-assistant-1.0-SNAPSHOT.jar
```

Audio and text can be sent to cloud services. The application can write recordings in its working directory and perform desktop actions. Use a test session without sensitive documents. Start with a simple spoken question.

## License

The original code in this project is licensed under the [Apache License, Version 2.0](LICENSE). Third-party dependencies, models and assets remain subject to their own licenses.
