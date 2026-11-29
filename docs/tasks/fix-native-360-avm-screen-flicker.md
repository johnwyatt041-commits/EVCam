# 修复原车 360 / 全景影像显示时屏幕闪烁

最后更新：2026-11-28 23:55:00 +08:00
最后核对：2026-11-28 23:55:00 +08:00
任务/执行者：fix-native-360-avm-screen-flicker / Antigravity
分支/工作树：codex/e5-recording-startup-fix / E:\GPT\EVCam
状态：执行中（build29 实车复测原车 360 仍出现上下分块闪屏，待对照排查与补强诊断）
当前结论：`build29`（`1.6.6-test-11280205` / `056a9f3`）已包含 `build28`（`f8c1ac3`）全量 360/AVM 避让修复且无默认关闭的隐藏防闪屏开关，但 11-28 实车日志 `evcam_log_20261128_190914.txt` 反馈原车 360 仍出现上下四等分分块闪屏。日志已核实：① 无障碍服务未运行（`19:09:00.001 KeepAliveReceiver`）；② 退后台期（`19:08:23.052`–`19:08:29.618`，`DRIVE` / `0~1km/h`）`RecordingFloatingService` 建窗后始终未触发避让卸载；待实车对照测试区分“未避让悬浮窗 HWC 冲突”与“后台 3 路 Camera2 并发硬件冲突”。

## 根因与已落地改动

1. **实时窗口推送与防竞态**：
   - [accessibility_service_config.xml](../../app/src/main/res/xml/accessibility_service_config.xml)：`notificationTimeout` 由 `1000` 降至 `100ms`。
   - [KeepAliveAccessibilityService.java](../../app/src/main/java/com/kooo/evcam/KeepAliveAccessibilityService.java)：新增 `ForegroundWindowListener` 实时推送并在窗口切换时打印 `Foreground window changed` 调试日志。
   - [AvmForegroundDetector.java](../../app/src/main/java/com/kooo/evcam/service/AvmForegroundDetector.java)：修复 `SELF_PACKAGE`（`com.kooo.evcam`）与 `SYSTEM_UI_PACKAGE` 提前 `return false` 跳过 `UsageStatsManager` 的竞态，新增 `onAccessibilityWindowEvent()`。
2. **OEM 360/AVM 多包名识别与持续巡检策略**：
   - [OverlayAvoidancePolicy.java](../../app/src/main/java/com/kooo/evcam/service/OverlayAvoidancePolicy.java)：默认目标兼容 Geely/ECARX/Flyme/LynkCo/Zeekr/Smart 的 `avm`/`panoram`/`surround`/`360`/`.apa` 变体及 SystemUI AVM 弹窗（严格排除普通 SystemUI 与 `com.kooo.evcam`），新增 `shouldWatchAvmForeground()` 支持后台常驻可见期持续巡检。
3. **立即卸载与全主屏浮窗联动**：
   - [OverlayWindowParamsFactory.java](../../app/src/main/java/com/kooo/evcam/ui/OverlayWindowParamsFactory.java)：`AttachedOverlay.detach()` 优先 `removeViewImmediate()` 消除残留帧。
   - [FloatingWindowService.java](../../app/src/main/java/com/kooo/evcam/FloatingWindowService.java)：避让隐藏改为从 `WindowManager` 卸载并停帧刷新，接入实时窗口监听与持续 `1s` AVM 巡检。
   - [RecordingFloatingService.java](../../app/src/main/java/com/kooo/evcam/service/RecordingFloatingService.java)：接入实时窗口监听并将后台显示期纳入持续 `1s` AVM 巡检。
   - [BlindSpotService.java](../../app/src/main/java/com/kooo/evcam/BlindSpotService.java)：`isActivityInForeground` 统一复用 `AvmForegroundDetector` 并接入实时窗口推送立即隐藏主屏补盲（副屏 HUD 与 ESP32 保持联动）。
   - [StandalonePreviewWindow.java](../../app/src/main/java/com/kooo/evcam/ui/StandalonePreviewWindow.java)：接入倒挡与原车 360 避让自动关闭。

## 验证与清理（2026-11-26）

- **已通过（离线与发布核验）**：[OverlayAvoidancePolicyTest.java](../../app/src/test/java/com/kooo/evcam/service/OverlayAvoidancePolicyTest.java) 新增 OEM 变体识别、`shouldWatchAvmForeground` 与 `AvmForegroundDetector` 事件流测试；`.\tools\verify.ps1` `407` 测全过（`0` 败/错/跳，`work/verification/build-20261126-005147-518.log`），单 A Debug/Release 构建通过，`:app:lintIndependentDebug` `0` errors（`2244` warnings），Release APK（`8,058,700` B，SHA256 `79041e2910833a819d0caf3fdf8909ef072ef7284501bf0a05f9b16a05686fda`）通过 V2 签名与原生/标定资产核验；源码 `f8c1ac3` 与附注标签 `v1.6.6-test-11260052-build28` 已推至 `johnwyatt041-commits/EVCam`，GitHub Pre-release 已发布且 5 个资产远端大小与 `sha256:` 摘要核验一致。
- **未执行 / 临时文件**：尚未在银河 E5 实车验证原生 360 界面叠加表现；发布临时目录 `work/tmp/fix-native-360-avm-screen-flicker/` 已清理，无残留后台进程。

## build29 实车复测核查（2026-11-28）

- **已核实版本与开关**：`build29`（`1.6.6-test-11280205`）已包含 `f8c1ac3` 全量避让修复，无遗漏未开的防闪屏开关；本轮 `blindSpot=false`，仅默认启用 `RecordingFloatingService`。
- **已实测日志事实（`work/fix-native-360-avm-screen-flicker/evcam_log_20261128_190914.txt`）**：① `19:09:00.001 KeepAliveReceiver` 报告“无障碍服务未运行”，实时窗口推送未工作；② `19:08:23.052`–`19:08:29.618` 退后台期（`DRIVE` / `0~1km/h`、`DebugToInfo=true`），`RecordingFloatingService` 于 `19:08:23.624` 建窗后全程无避让卸载日志（`UsageStats` 可能未授权或原车 360 包名未命中，当前代码静默吞异常无诊断日志）。
- **候选根因（推断，待对照实测）**：**假设 A** = 未卸载录制悬浮窗每秒重绘引发 E5 HWC 局部脏区上下分块闪屏；**假设 B** = 若关掉全部悬浮窗仍闪屏，则为后台 3 路 Camera2 并发录制与原车 360 的 ISP/HWC 底层冲突。

## 最近记录

- 2026-11-28 23:55:00 +08:00 | 记录 build29 实车 360 分块闪屏复测与日志核查 | 确认含 build28 修复但无障碍未运行且录制悬浮窗未触发避让卸载，制定两步对照排查方案 | [STATUS.md](../STATUS.md)
- 2026-11-26 01:08:30 +08:00 | 封包发布 build28 并推送 GitHub Pre-release（`1.6.6-test-11260052`） | 源码 `f8c1ac3` 打标 `v1.6.6-test-11260052-build28` 推送 `johnwyatt041-commits/EVCam`，单 A 版 `5` 资产远端 SHA256 核验一致、`build26` 已归档至 `outputs/archive/`，临时目录已清理 | [STATUS.md](../STATUS.md)
- 2026-11-26 00:57:10 +08:00 | 完成原车 360/AVM 显示闪屏修复并过离线验证（`1.6.6-test-11260052` / `versionCode = 88`） | 补齐实时窗口推送、后台持续巡检、浮窗立即卸载、OEM 多包名识别与独立预览避让，`verify.ps1` `407` 测、Lint `0` errors 与 APK 签名资产校验通过，准备封包发布 `build28` | [OverlayAvoidancePolicy.java](../../app/src/main/java/com/kooo/evcam/service/OverlayAvoidancePolicy.java)

## 下一步

1. 实车两步对照：① 暂时关闭「录制悬浮按钮」（或开启无障碍+使用情况权限）后再开原车 360；② 若无任何悬浮窗仍分块闪屏，则在停录状态下开原车 360 验证是否 3 路 Camera2 并发冲突。
2. 补强 `AvmForegroundDetector` / `RecordingFloatingService` 权限状态与前台包名诊断日志，减少静默退化。
