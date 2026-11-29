# 修复每次上车遗留 3 个 `.mp4.pending` 录像碎片

最后更新：2026-11-30 00:56:55 +08:00
最后核对：2026-11-30 00:56:55 +08:00
任务/执行者：fix-shutdown-recording-fragments / Antigravity
分支/工作树：codex/e5-recording-startup-fix / E:\GPT\EVCam
状态：等待实测（已合流 `a9722de` 随 `build30` 发布 GitHub Pre-release，待 E5 实车验证）
当前结论：已完成息屏全类型本地录制封口、关机/存储卸载同步封口、息屏规则防反触发、车门/挡位 VHAL 诊断增强及设置项更新，并随 `build30`（`1.6.6-test-11300040` / `a9722de`）发布 GitHub Pre-release [`v1.6.6-test-11300040-build30`](https://github.com/johnwyatt041-commits/EVCam/releases/tag/v1.6.6-test-11300040-build30)；离线 `417` 测与 `:app:lintIndependentDebug` `0 errors` 通过，待银河 E5 实车验证。

## 根因核实

1. `MainActivity.onScreenOff()` 原先在未开启「启动自动录制」时直接把规则录制/手动录制判定为“手动录制中，不受息屏影响”，导致默认「离开 P 挡自动录制」用户锁车息屏后持续写入 `.mp4.pending` 直至休眠强杀，每次固定残留 3 路碎片。
2. 缺少 `ACTION_SHUTDOWN`/`QUICKBOOT_POWEROFF` 与外部存储卸载（`MEDIA_EJECT`/`UNMOUNTED`/`REMOVED`）时的同步有界停录封口；`KeepAliveReceiver` 收到存储移除广播反而尝试重启服务。
3. 彻底退出（`exitApp`）与 `onStop(isFinishing)` 仅调用异步 `stopRecording()`，可能被 `System.exit(0)` 或进程销毁截断封口。

## 已落地改动

1. [RecordingShutdownGuard.java](../../app/src/main/java/com/kooo/evcam/camera/RecordingShutdownGuard.java)：纯 Java 决策工具，定义息屏停录延迟 `2000ms`、退后台 `5000ms`、紧急封口超时 `2500ms`，统一判定息屏停录/保活、息屏禁止规则 `START`、关机广播及存储卸载路径匹配（保护内部存储不受无关 U 盘拔出打断）。
2. [MultiCameraManager.java](../../app/src/main/java/com/kooo/evcam/camera/MultiCameraManager.java)：新增 `activeRecordingSaveDir`、`getActiveRecordingDirPath()` 与同步有界封口方法 `stopRecordingBlocking(boolean, long)`（在后台 `StopRecording` `finally` 释放 Muxer 后、`mainHandler.post` 前唤醒 latch，避免主线程死锁）。
3. [MainActivity.java](../../app/src/main/java/com/kooo/evcam/MainActivity.java)：重构 `onScreenOff()` 对所有本地录制（规则/自启/手动，排除远程与已开息屏录制）在 2 秒后停录封口；注册关机与独立 `file` scheme 存储卸载接收器并新增 `handleEmergencyRecordingFinalize()`；`buildExitHooks().stopRecordingIfNeeded()` 与 `onStop(isFinishing)` 改为同步封口。
4. [CameraForegroundService.java](../../app/src/main/java/com/kooo/evcam/CameraForegroundService.java)、[KeepAliveReceiver.java](../../app/src/main/java/com/kooo/evcam/KeepAliveReceiver.java)、[AndroidManifest.xml](../../app/src/main/AndroidManifest.xml)：补齐关机/快速关机/存储卸载紧急封口与纯后台无 UI 息屏 2 秒停录兜底，禁止在移除广播里重启录制服务。
5. [VehicleAutomationCoordinator.java](../../app/src/main/java/com/kooo/evcam/vehicle/VehicleAutomationCoordinator.java)、[VhalSignalObserver.java](../../app/src/main/java/com/kooo/evcam/VhalSignalObserver.java)：息屏未开「息屏录制」时拦截规则 `START` 防关门反触发；补充 `doorFl` 变化、挡位时间戳及 VHAL/native 车门诊断日志。
6. [fragment_recorder_settings.xml](../../app/src/main/res/layout/fragment_recorder_settings.xml)、[RecorderSettingsFragment.java](../../app/src/main/java/com/kooo/evcam/RecorderSettingsFragment.java)：常驻显示「息屏录制（锁车录制）」开关并更新说明；新增规则弹窗补充「预设: P挡10秒停录」按钮。

## 验证结果

- **已通过（离线）**：`.\tools\verify.ps1`（`417` 项单测 `0` 失败/`0` 错误/`0` 跳过，含新增 `RecordingShutdownGuardTest`；`assembleIndependentDebug`/`assembleIndependentRelease` 通过，日志 `work/verification/build-20261130-001840-919.log`）；`:app:lintIndependentDebug` 通过（`0 errors / 2265 warnings`）。
- **未执行**：尚未在银河 E5 实车验证锁车息屏、主驾开门与关门、断电关机后的 `.pending` 消除情况。

## 最近记录

- 2026-11-30 00:56:55 +08:00 | 随 `build30` 提交并发布 GitHub Pre-release（`1.6.6-test-11300040` / `a9722de`） | 已推 `codex/e5-recording-startup-fix` 与 `v1.6.6-test-11300040-build30`，`6` 资产远端 SHA256 核验一致，待 E5 实车复测 | [v1.6.6-test-11300040-build30](https://github.com/johnwyatt041-commits/EVCam/releases/tag/v1.6.6-test-11300040-build30)
- 2026-11-30 00:25:23 +08:00 | 完成息屏/关机/卸载录像安全封口修复与离线验证（`1.6.6-test-11300018` / `versionCode = 90`） | `417` 测 `0` 败/错/跳，Debug/Release 与 `:app:lintIndependentDebug` (`0 errors / 2265 warnings`) 全过，待实车复测 | `work/verification/build-20261130-001840-919.log`

## 下一步

1. 安装 `build30` 上银河 E5 实车验证：行车离开 P 挡录制 → 停车挂 P 挡开门下车 → 关门锁车息屏，复查再次上车是否不再提示 `.mp4.pending` 碎片，并观察导出日志中 `主驾车门状态变化` 与 `VHAL 挡位/车门诊断`。
