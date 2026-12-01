# 项目进度

最后更新/核对：2026-12-01 15:33:17 +08:00（Asia/Hong_Kong）
维护：Antigravity（已下线 `composite(B)` 构建风味并锁定仅在 **`independent(A)`** 迭代；已完成 **360 道路引导线 3D 地面投影与阿克曼转向修复** 提交 `2a3c5d4` 并发布单 A 版 **`build32`** 至 GitHub fork Pre-release，版本 `1.6.6-test-12011504` / `versionCode = 90`）。执行规范：[PROGRESS_RULES.md](PROGRESS_RULES.md)。

## 当前快照

| 项目 | 当前状态 |
| --- | --- |
| 分支与提交 | `codex/e5-recording-startup-fix` 已提交 **`2a3c5d4`**（`build32` / `1.6.6-test-12011504`），已推送至 `johnwyatt041-commits/EVCam` |
| 本地交付 | `outputs/` 顶层保留 **`build31`** + **`build32`** + **`e5_realcar_calibration.json`**（已归档 `build30` 至 `outputs/archive/`） |
| GitHub | `johnwyatt041-commits/EVCam` 最新 Pre-release：[`v1.6.6-test-12011504-build32`](https://github.com/johnwyatt041-commits/EVCam/releases/tag/v1.6.6-test-12011504-build32)（6 资产远端 SHA256 核验一致） |
| 离线与设备验证 | **`build32` 已过单 A 离线验证**（`.\tools\verify.ps1` `420` 测 `0` 败/错/跳 + Debug/Release + `:app:lintIndependentDebug` `0` errors / `2265` warnings）；待实车验证 |
| 实车状态 | 待安装 `build32` 上银河 E5 实车验证新版 360 道路引导线贴地投影与阿克曼转向，并复测 06-29 360 拼接、`mode_b` 冻帧与熄屏封口修复 |

## 当前结论与确认边界

- **360 引导线“翘起”与转向偏差已随 `build32` 发布 GitHub Pre-release（`1.6.6-test-12011504` / `2a3c5d4`，待实车验证）**：详见 [360 引导线 3D 投影修复任务](tasks/fix-360-guidance-projection.md)（道路引导线由 2D 梯形改为与 `buildRoadPatchMesh` 同源的 3D 地面阿克曼投影，鸟瞰对齐 E5 `272 cm` 轴距与后轴坐标，6 资产远端 SHA256 核验一致，过 `420` 测与 Lint `0` errors）。
- **每次上车固定 3 个 `.mp4.pending` 碎片已离线修复并合入（待实车验证）**：详见 [下车熄屏/关机录像碎片修复任务](tasks/fix-shutdown-recording-fragments.md)（息屏 2 秒统一停录封口规则/手动录制、补齐 `ACTION_SHUTDOWN`/`MEDIA_EJECT` 同步有界封口、息屏禁止规则 `START` 防关门反触发、补充车门/挡位诊断日志与「息屏录制」常驻开关/`P 挡 10 秒停录`预设）。
- **四路模式 B 切回左右预览冻帧已离线修复并合入（待实车验证）**：详见 [四路模式左右预览冻帧任务](tasks/fix-mode-b-sides-freeze.md)（动态移除共享 Surface 后补提交 repeating、尺寸变化/同步时重设 `defaultBufferSize`、新增 `onSurfaceTextureUpdated` 2 级冻帧自愈不断录，并合并 `mode_a` 退场掩码与重绑时序）。
- **设置页「6. 广播中心」已发布 `build29`（`056a9f3`，待实车验证）**：详见 [广播中心任务](tasks/add-broadcast-center-ui.md)（收纳 14 项广播，过 `410` 测与 Lint `0` errors）。
- **原车 360/AVM 显示闪屏修复（`build28`/`build29` 实车复测仍分块闪屏，待用户关悬浮按钮对照）**：详见 [原车 360 闪屏修复任务](tasks/fix-native-360-avm-screen-flicker.md)（11-28 实车日志显示无障碍未运行且录制悬浮窗未避让，待用户先关悬浮按钮上车实测）。
- **外部显式广播快捷控制与 `build26` 批次 A/B/C 已离线完成，待实车验证**：详见 [外部广播快捷控制任务](tasks/add-external-broadcast-control.md) 与 [录像与预览性能优化任务](tasks/optimize-recording-preview-perf.md)。
- **用户规则与历史基线保持**：① **鱼眼矫正保持关闭**（`AppFeatures.FISHEYE_CORRECTION = false`）；② **ESP32 与浏览器投屏保持保留**（`AppFeatures.NETWORK_STREAMING = true`）；回放 Wi-Fi 分享已确认正常、手机端 APVP `40007`、双层引导线、模式 D/E、四分栏透明度及 `.mp4.pending` 修复均保持。

## 下一步

1. 安装 `build32`（`EVCam-E5-A-Independent-1.6.6-test-12011504-build32-release.apk`）在银河 E5 实车验证新版 360 道路引导线贴地效果与转向弯曲，并同步复测 `2025-06-29` 360 拼接、`mode_e → mode_a → mode_b` 冻帧修复、熄屏/关机 `.pending` 消除与广播中心/批次 A/B/C。
2. 关掉「录制悬浮按钮」后上车实测原车 360 是否仍分块闪屏（若仍闪再停录对照）。

## 最近更新（最多5条）

- 2026-12-01 15:33:17 +08:00 | 封包发布 build32 并推送 GitHub Pre-release（`1.6.6-test-12011504`） | 源码 `2a3c5d4` 打标 `v1.6.6-test-12011504-build32` 推送，单 A 版 `6` 资产远端 SHA256 核验一致、`build30` 归档，通过 `420` 测与 Lint `0` errors | [360引导线修复](tasks/fix-360-guidance-projection.md)
- 2026-12-01 15:08:17 +08:00 | 修复 360 道路引导线翘起与阿克曼转向投影（`1.6.6-test-12011504`） | 道路引导线改用与 `buildRoadPatchMesh` 同源的 3D 地面阿克曼投影+视口裁剪、鸟瞰对齐 `272cm` 轴距；过 `420` 测、双构建与 Lint `0` errors | [360引导线修复](tasks/fix-360-guidance-projection.md)
- 2026-11-30 14:59:00 +08:00 | 封包发布 build31 并推送 GitHub Pre-release（`1.6.6-test-11301430`） | 源码 `bc5e8d8` 打标 `v1.6.6-test-11301430-build31` 推送，单 A 版 `6` 资产远端 SHA256 核验一致、`build29` 归档，通过 `419` 测与 Lint `0` errors | [E5实车默认标定](tasks/default-e5-realcar-calibration.md)
- 2026-11-30 14:35:00 +08:00 | 修复 E5 实车 360 标定偏差与宽屏拉伸（`1.6.6-test-11301430`） | 升级至 2025-06-29 复标、`AppConfig` rev=2 清旧内置微调与地面尺寸、`BirdWorldBounds` 1:1 等比缩放，过 `419` 测、Lint `0` errors 与双构建 | [E5实车默认标定](tasks/default-e5-realcar-calibration.md)
- 2026-11-30 00:56:55 +08:00 | 封包发布 build30 并推送 GitHub Pre-release（`1.6.6-test-11300040`） | 源码 `a9722de` 打标 `v1.6.6-test-11300040-build30` 推送，单 A 版 `6` 资产远端 SHA256 核验一致、`build28` 归档，通过 `417` 测与 Lint `0` errors | [E5实车默认标定](tasks/default-e5-realcar-calibration.md)

## 归档与按需索引

- **归档全索引**：[2026-11 历史文档与任务全索引](archive/2026-11/INDEX.md)（`T01`–`T10`、`build01`–`build13`、早期报告均已收录）；APK 归档见 `outputs/archive/INDEX.md`
- **按需规范**：[需求](REQUIREMENTS.md) · [坑表](PITFALLS.md) · [协作](COLLABORATION.md) · [开发](DEVELOPMENT.md) · [本机资料](AI_HANDOFF.md)
