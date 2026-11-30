# 项目进度

最后更新/核对：2026-11-30 14:32:00 +08:00（Asia/Hong_Kong）
维护：Antigravity（已下线 `composite(B)` 构建风味并锁定仅在 **`independent(A)`** 迭代；`build30` `a9722de` 已发布 GitHub Pre-release；**本地工作树已完成 E5 `2025-06-29` 复标升级 + 旧内置微调自动迁移 + 鸟瞰 1:1 等比缩放修复 `1.6.6-test-11301430`**，待确认封包后实车验证）。执行规范：[PROGRESS_RULES.md](PROGRESS_RULES.md)。

## 当前快照

| 项目 | 当前状态 |
| --- | --- |
| 分支与提交 | `codex/e5-recording-startup-fix` 最新提交 `e68a05f`（含 `a9722de`）；**工作树未提交改动**：E5 `2025-06-29` 360 标定升级、rev=2 迁移与 1:1 等比视口（`1.6.6-test-11301430` / `versionCode = 90`） |
| 本地交付 | `outputs/` 顶层保留 **`build29`** + **`build30`** + **`e5_realcar_calibration.json`**（已更新为 06-29 标定；已归档 `build28` 至 `outputs/archive/`） |
| GitHub | `johnwyatt041-commits/EVCam` 最新 Pre-release：[`v1.6.6-test-11300040-build30`](https://github.com/johnwyatt041-commits/EVCam/releases/tag/v1.6.6-test-11300040-build30)（未含本次 14:32 本地工作树修复） |
| 离线与设备验证 | **本地 `1.6.6-test-11301430` 已过单 A 离线验证**（`.\tools\verify.ps1` `419` 测 `0` 败/错/跳 + Debug/Release + `:app:lintIndependentDebug` `0` errors / `2265` warnings）；待封包及实车验证 |
| 实车状态 | 实车 `build30` 反馈 360 前后距与横向比例偏差已定位并离线修复；待确认是否封包 `build31` 上车复测（并同步关悬浮按钮测原车 360） |

## 当前结论与确认边界

- **银河 E5 实车 360 `2025-06-29` 标定升级、旧微调迁移与 1:1 等比缩放已离线完成（`1.6.6-test-11301430`，工作树未提交，待封包与实车验证）**：详见 [E5 实车默认标定任务](tasks/default-e5-realcar-calibration.md)（升级至 06-29 复标、`AppConfig` rev=2 一次性清旧星舰7微调与地面尺寸、`BirdWorldBounds` 消除宽屏 `28.5%` 横向拉伸，过 `419` 测与双构建）。
- **每次上车固定 3 个 `.mp4.pending` 碎片已离线修复并随 `build30` 发布（待实车验证）**：详见 [下车熄屏/关机录像碎片修复任务](tasks/fix-shutdown-recording-fragments.md)（息屏 2 秒统一停录封口规则/手动录制、补齐 `ACTION_SHUTDOWN`/`MEDIA_EJECT` 同步有界封口、息屏禁止规则 `START` 防关门反触发、补充车门/挡位诊断日志与「息屏录制」常驻开关/`P 挡 10 秒停录`预设）。
- **四路模式 B 切回左右预览冻帧已离线修复并随 `build30` 发布（待实车验证）**：详见 [四路模式左右预览冻帧任务](tasks/fix-mode-b-sides-freeze.md)（动态移除共享 Surface 后补提交 repeating、尺寸变化/同步时重设 `defaultBufferSize`、新增 `onSurfaceTextureUpdated` 2 级冻帧自愈不断录，并合并 `mode_a` 退场掩码与重绑时序）。
- **设置页「6. 广播中心」已发布 `build29` GitHub Pre-release（`1.6.6-test-11280205` / `056a9f3`，待实车验证）**：详见 [广播中心任务](tasks/add-broadcast-center-ui.md)（收纳 14 项广播，5 资产 SHA256 一致，`410` 测与 Lint `0` errors）。

- **原车 360/AVM 显示闪屏修复（`build28`/`build29` 实车复测仍分块闪屏，待用户关悬浮按钮对照）**：详见 [原车 360 闪屏修复任务](tasks/fix-native-360-avm-screen-flicker.md)（`build29` 已含 `f8c1ac3` 全量避让修复；11-28 实车日志显示无障碍未运行且录制悬浮窗未避让，待用户先关悬浮按钮上车实测后再决定是否补诊断或处理底层冲突）。
- **回放局域网分享已确认正常并划除待办**：详见 [回放分享网卡修复任务](tasks/fix-lan-share-nic-detection.md)（用户确认 SmartCam 同样需手动开 Wi-Fi/热点，当前 EVCam 分享功能无问题）。
- **外部显式广播快捷控制已发布 `build27` GitHub Pre-release（`1.6.6-test-11231552` / `0bb9b04`），待实车验证**：详见 [外部广播快捷控制任务](tasks/add-external-broadcast-control.md)（13 个显式广播，包名 `com.kooo.evcam`，零常驻后台占用；APK `EVCam-E5-A-Independent-1.6.6-test-11231552-build27-release.apk` 与 5 资产远端 SHA256 核验一致，通过 `405` 测与 Lint `0` errors）。
- **`build26`（批次 A/B/C）已封包发布并推送 GitHub Pre-release，待实车验证**：详见 [录像与预览性能优化任务](tasks/optimize-recording-preview-perf.md)（源码 `2d99f75` 打标 `v1.6.6-test-11230919-build26`，单 A 版 `5` 资产远端 SHA256 一致；通过 `395` 测与 Lint `0` errors）。
- **U 盘手动写入速度检测已离线完成**：详见 [U 盘速度检测任务](tasks/add-usb-speed-test.md)（通过 `FileChannel.force(true)` 测算均速与最低分块速度，评估直写或中转写入要求）。
- **多路录像启动、U 盘中转/遗留 `.pending`/动态清理、模式 A 断联与压制规则忙等 6 项问题已离线修复**：详见 [多路录制与系统可靠性修复](tasks/fix-recording-storage-modea-rule-reliability.md)（全 6 项均在源码核实存在）。
- **主预览视图「左右 E」已离线完成**：详见 [新增视图 E 任务](tasks/add-preview-mode-e-sides.md)（左摄居左、右摄居右，实车稳态 `24.82fps`）。
- **补盲三模式输出、副屏坐标校正、单卡统一调校与飞书测试连接已离线完成**：详见 [补盲与飞书测试连接任务](tasks/fix-blindspot-screens-and-feishu-test.md)。
- **`build21` 已合并发布方案 B 修复与原厂 `avm_calib_res` 格式直导**：详见 [实车修复与 4.3 外参微调](tasks/fix-e5-realcar-360-guidance-mode-d-ui.md)。
- **用户规则与历史基线保持**：① **鱼眼矫正保持关闭**（`AppFeatures.FISHEYE_CORRECTION = false`）；② **ESP32 与浏览器投屏保持保留**（`AppFeatures.NETWORK_STREAMING = true`）；手机端 APVP `40007`、双层引导线、模式 D/E、四分栏透明度及 `.mp4.pending` 修复均保持。

## 下一步

1. 确认是否提交并封包发布 `build31`（含 `1.6.6-test-11301430` 06-29 360 标定升级与 1:1 等比修复），安装上银河 E5 实车复测 360 拼接及 `mode_b` 冻帧/熄屏封口修复。
2. 等待用户关掉「录制悬浮按钮」后上车实测原车 360 是否仍分块闪屏（若仍闪再停录对照）。

## 最近更新（最多5条）

- 2026-11-30 14:32:00 +08:00 | 修复 E5 实车 360 标定偏差与宽屏拉伸（`1.6.6-test-11301430`，工作树未提交） | 升级至 2025-06-29 复标、`AppConfig` rev=2 清旧内置微调与地面尺寸、`BirdWorldBounds` 1:1 等比缩放，过 `419` 测与双构建 | [E5实车默认标定](tasks/default-e5-realcar-calibration.md)
- 2026-11-30 00:56:55 +08:00 | 封包发布 build30 并推送 GitHub Pre-release（`1.6.6-test-11300040`） | 源码 `a9722de` 打标 `v1.6.6-test-11300040-build30` 推送，单 A 版 `6` 资产远端 SHA256 核验一致、`build28` 归档，通过 `417` 测与 Lint `0` errors | [E5实车默认标定](tasks/default-e5-realcar-calibration.md)
- 2026-11-30 00:44:42 +08:00 | 更新银河 E5 实车 360 默认标定（`1.6.6-test-11300040` / `versionCode = 90`） | 从实车 `calib.log` 生成 `outputs/e5_realcar_calibration.json` 与重投影 `.mesh` 资产替换星舰7默认；过 `417` 测与 Lint `0` errors，待实车复测 | [E5实车默认标定](tasks/default-e5-realcar-calibration.md)
- 2026-11-30 00:25:23 +08:00 | 完成熄屏/关机录像碎片封口修复并过离线验证（`1.6.6-test-11300018` / `versionCode = 90`） | 息屏 2s 统一停录封口、关机/卸载同步封口、息屏防规则重录、VHAL 门/挡诊断及常驻开关/`P 挡 10s` 预设；`417` 测与 Lint `0` errors 通过，待实车复测 | [碎片封口](tasks/fix-shutdown-recording-fragments.md)
- 2026-11-29 00:15:00 +08:00 | 完成 mode_b 左右预览冻帧离线修复并过验证（`1.6.6-test-11290008` / `versionCode = 90`） | 修动态移除重提交 repeating、`defaultBufferSize` 同步、`onSurfaceTextureUpdated` 2 级冻帧自愈及 Mode A 退场时序；`413` 测与 Lint `0` errors 通过，待实车复测 | [左右冻帧](tasks/fix-mode-b-sides-freeze.md)

## 归档与按需索引

- **归档全索引**：[2026-11 历史文档与任务全索引](archive/2026-11/INDEX.md)（`T01`–`T10`、`build01`–`build13`、早期报告均已收录）；APK 归档见 `outputs/archive/INDEX.md`
- **按需规范**：[需求](REQUIREMENTS.md) · [坑表](PITFALLS.md) · [协作](COLLABORATION.md) · [开发](DEVELOPMENT.md) · [本机资料](AI_HANDOFF.md)
