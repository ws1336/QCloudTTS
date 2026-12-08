# QCloudTTS · 腾讯云系统级 TTS 引擎

一个 Android **系统级文字转语音（TTS）引擎**应用：继承 `TextToSpeechService`，内部集成**腾讯云流式语音合成 SDK**（WebSocket），把任何应用的朗读请求实时转发给腾讯云，并将云端返回的 **PCM 音频流**逐块回传给系统播放。

装上它，你的手机上所有依赖 `TextToSpeech` 的应用（无障碍朗读、电子书、导航、翻译…）都能使用腾讯云的大模型音色发声。

<p align="center">
  <img src="docs/screenshots/config.png" width="270" alt="配置界面" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/voice-picker.png" width="270" alt="音色选择" />
</p>

## ✨ 功能特性

- **系统引擎接入**：标准 `android.intent.action.TTS_SERVICE` Intent Filter + `BIND_TTS_SERVICE` 权限，系统设置中即装即选
- **真·流式合成**：腾讯云「流式文本语音合成」WebSocket API，边合成边回传，长文本不等待
- **73 种官方音色**：超自然大模型 2.0 / 超自然大模型 / 大模型 / 精品音色全收录，分组 + 搜索弹窗选择，也支持自定义音色 ID
- **内置验证工具**：
  - 🔊 试听测试 —— 直连 SDK 经 `AudioTrack` 播放，验证密钥与连通性
  - ⚙️ 系统链路测试 —— 以第三方应用身份走 `TextToSpeech.speak()`，验证框架 → 引擎 → 云端 → 播放的完整闭环
- **健壮性处理**：
  - 大模型音色大帧 PCM（约 300ms/帧）自动按框架 `maxBufferSize` 分片回传
  - 弱网下发送失败自动重试；采样率与音色能力自动匹配（精品音色仅 8k/16k，选中自动降档）
  - 兼容 framework 传入的 ISO3 语言代码（`eng-USA` / `zho-CHN`）
  - 标准 `CHECK_TTS_DATA` / `GET_SAMPLE_TEXT` 引擎契约，系统设置页正确显示语言列表

## 🔧 工作原理

```
第三方应用                         本应用                                腾讯云
┌──────────────┐   Binder    ┌──────────────────────┐   WebSocket   ┌──────────┐
│ TextToSpeech │──speak()──▶ │  TtsService           │──▶ 发送文本 ──▶│ 流式合成  │
│  .speak()    │             │  (TextToSpeechService)│               │ (wss://) │
│              │◀──播放──────│  onSynthesizeText     │◀── PCM 流 ────│          │
└──────────────┘  SynthesisCallback.audioAvailable()（按 maxBufferSize 分片）
```

核心实现在 [`TtsService`](app/src/main/java/com/qcloudtts/engine/TtsService.kt)：
`onSynthesizeText` 中启动 [`TencentTtsSession`](app/src/main/java/com/qcloudtts/engine/TencentTtsSession.kt)（封装 SDK 的 `FlowingSpeechSynthesizer`），主循环轮询 PCM 数据块并实时喂给 `SynthesisCallback`；`onStop` 时取消云端任务。

## 🚀 快速开始

### 环境要求

- Android 8.0+（minSdk 26），需可访问外网（`wss://tts.cloud.tencent.com`）
- 腾讯云账号，已在[语音合成控制台](https://console.cloud.tencent.com/tts)开通服务
- 三元组信息：[APPID](https://console.cloud.tencent.com/developer)、[API 密钥](https://console.cloud.tencent.com/cam/capi)（SecretId / SecretKey）

### 构建与安装

```bash
git clone git@github.com:ws1336/QCloudTTS.git
cd QCloudTTS
./gradlew assembleDebug     # 调试包
./gradlew assembleRelease   # 发布包（需自备签名，见下方「签名说明」）
```

### 配置步骤

1. 安装并打开应用
2. 填写 **APPID / SecretId / SecretKey** 并保存（粘贴长密钥时误带的换行会自动剔除）
3. 点击 **🔊 试听测试** 验证连通性
4. 点击 **打开系统 TTS 设置**，将「文字转语音输出」引擎切换为 **腾讯云TTS**
5. 完成 —— 此后任意应用的朗读请求都由本引擎实时合成

## 🎙 音色列表

内置 73 种实时语音合成音色（[官方音色列表](https://cloud.tencent.com/document/product/1073/92668)）：

| 分组 | 数量 | 示例 |
|---|---|---|
| 超自然大模型2.0音色 | 21 | 云晓芙（402000）· 聊天女声 |
| 超自然大模型音色 | 17 | 智小虎（502007）· 聊天童声 |
| 大模型音色 | 17 | 智斌（501000）· 阅读男声 |
| 精品音色（8k/16k） | 14 | 智瑜（101001）· 情感女声 |
| 常用基础音色（8k/16k） | 4 | 智臻（101002）· 情感女声 |

音色 ID 亦可在弹窗底部「自定义音色 ID」直接输入；各音色能力（情感、多语言、SSML 等）以官方文档为准。

## ❓ 常见问题

| 现象 | 原因与处理 |
|---|---|
| `10003 鉴权失败` | 密钥错误或设备时间偏差过大。核对三元组（长 SecretId 建议粘贴而非手输），检查系统时间自动同步 |
| `can't send` / 连接超时 | 网络拦截了 wss 长连接。切换流量 / 关闭 VPN 代理；应用内置 3 次自动重试 |
| `buffer is too large` | 大模型音色单帧约 300ms（9600B）超出框架单次回传上限——**v1.1 起已内置自动分片修复** |

## 🔏 签名说明

`release.keystore` 不入库。本机存在该文件时会自动启用签名，密码从 `local.properties`（同样不入库）读取：

```properties
qcloud.keystore.storePassword=xxx
qcloud.keystore.keyAlias=xxx
qcloud.keystore.keyPassword=xxx
```

无 keystore 的环境构建 release 产出未签名包；正式发布请替换为你自己的签名配置。

## 📁 项目结构

```
app/src/main/java/com/qcloudtts/engine/
├── TtsService.kt           # 系统引擎服务：onSynthesizeText / 语言与音色契约 / PCM 分片回传
├── TencentTtsSession.kt    # SDK 封装：WebSocket 会话 → 可轮询 PCM 流（含发送重试）
├── VoicePresets.kt         # 73 种音色预设数据（分组 / 场景 / 语言 / 采样率上限）
├── EngineActivities.kt     # CHECK_TTS_DATA / GET_SAMPLE_TEXT 引擎契约
├── TtsConfig.kt            # 配置模型与 SharedPreferences 存取
└── MainActivity.kt         # Compose 配置界面 + 试听 / 系统链路测试
```

## 📄 许可

仅供学习与个人使用。腾讯云语音合成服务及音色的计费、配额与使用条款以腾讯云官方为准。
