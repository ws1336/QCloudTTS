# 腾讯云流式 TTS SDK 混淆保留规则（官方文档要求）
-keep class com.tencent.cloud.stream.tts.FlowingSpeechSynthesizer { *; }
-keep class com.tencent.cloud.stream.tts.FlowingSpeechSynthesizerRequest { *; }
-keep class com.tencent.cloud.stream.tts.FlowingSpeechSynthesizerListener { *; }
-keep class com.tencent.cloud.stream.tts.SpeechSynthesizer** { *; }
-keep class com.tencent.cloud.stream.tts.FlowingSpeechSynthesizerResponse { *; }
-keep class com.tencent.cloud.stream.tts.core.ws.CommonRequest { *; }
-keepclassmembers class * extends com.tencent.cloud.stream.tts.core.ws.CommonRequest { *; }
# SDK 内部通过 Gson 反射序列化请求字段
-keep class com.tencent.cloud.stream.tts.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
