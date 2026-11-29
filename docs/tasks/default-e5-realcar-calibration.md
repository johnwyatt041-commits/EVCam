# default-e5-realcar-calibration

最后更新：2026-11-30 00:56:55 +08:00
最后核对：2026-11-30 00:56:55 +08:00
任务/执行者：default-e5-realcar-calibration / Antigravity
分支/工作树：codex/e5-recording-startup-fix / E:\GPT\EVCam
状态：等待实测（已完成 `build30` 封包与 GitHub Pre-release 发布，待上 E5 实车验证）
当前结论：已从实车 `/private_gkui/AroundViewCalib/calib.log`（2025-05-26 EOL 标定）提取并验证银河 E5（`E245`）四路内外参，替换默认 360 标定及 `.mesh` 资产并随 `build30`（`1.6.6-test-11300040`、`a9722de`）发布 GitHub Pre-release [`v1.6.6-test-11300040-build30`](https://github.com/johnwyatt041-commits/EVCam/releases/tag/v1.6.6-test-11300040-build30)，6 资产 SHA256 核验一致。

## 来源与坐标验证

- **来源**：用户实车提取的 `AroundViewCalib.zip`（`/private_gkui/AroundViewCalib/calib.log` + `success_*.jpg` + `ipmErr.jpg`）；车型几何 `4603×1887 mm`、轴距 `2720 mm`、后轴高 `356 mm`、`gndCent=(1.3545m, 0)`。
- **坐标变换与验证**：将 `PCP_CALIB`（`X前/Y左/Z上`、后轴原点、`ZYX` 欧拉角）转至 EVCam 车体中心世界系（`X右/Y前/Z上`，`bird_offset_y_cm = 0.0`），结合 `success_*.jpg` 重投鸟瞰与原厂 `ipmErr.jpg` 对比，四路棋盘格与接缝吻合（非车身区中位像素差 `7/255`）。

## 改动与验证

- **独立交付 JSON**：[e5_realcar_calibration.json](../../outputs/e5_realcar_calibration.json)（`4,031` B，SHA-256 `d551abe3566595e1e4e5dc645bdb4f274ff063646dda88d1d76f76572515cda3`）。
- **内置资产更新**（`app/src/main/assets/surround/default/`）：
  - `calibration.json`（与独立交付 JSON 字节一致）、`bird.mesh`（`2,651,904` B，重投影唯一顶点数 `14,718`、`maxUvErr=7.40e-08`，SHA-256 `31099569...`）、`front_wheels.mesh`（`760,320` B，SHA-256 `dfc6dde9...`）、`rear_wheels.mesh`（`760,320` B，SHA-256 `8025fd7a...`）。
- **Java / 构建修改**（`versionName = 1.6.6-test-11300040` / `versionCode = 90`）：
  - [SurroundCalibrationManager.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundCalibrationManager.java)：更新 `createBuiltInE5Profile` 为 E5 实车四路独立内参、畸变与居中外参（`birdCenterOffsetYCm = 0.0`）。
  - [SurroundMeshBuilder.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundMeshBuilder.java)、[SurroundCalibrationLiveFragment.java](../../app/src/main/java/com/kooo/evcam/ui/SurroundCalibrationLiveFragment.java)、[SurroundAssetImportHelper.java](../../app/src/main/java/com/kooo/evcam/ui/SurroundAssetImportHelper.java)：更新默认畸变回退及界面“内置方案（银河 E5 实车）”文案。
  - [SurroundCalibrationAndGuidanceTest.java](../../app/src/test/java/com/kooo/evcam/surround/SurroundCalibrationAndGuidanceTest.java)：更新 `birdCenterOffsetYCm == 0.0`、非居中历史 JSON 回退、动态 `uniqueVerts` 与 E5 旋转向量单测。
- **验证与清理**：
  - `.\tools\verify.ps1`：`417` 测 `0` 败/错/跳，`assembleDebug` / `assembleRelease`（single A `independent`）成功（`work/verification/build-20261130-004040-433.log`）。
  - `.\gradlew.bat :app:lintIndependentDebug --offline --no-daemon`：`0` errors / `2265` warnings。
  - 临时目录 `work/tmp/e5-realcar-default-calibration/` 已删除并复核不存在（`Test-Path = False`）。

## 最近记录

- 2026-11-30 00:56:55 +08:00 | 封包 `build30` 并发布 GitHub Pre-release（`1.6.6-test-11300040`） | 源码 `a9722de` 打标 `v1.6.6-test-11300040-build30` 推送至 fork，`6` 资产远端 SHA256 核验一致、`build28` 归档 | [v1.6.6-test-11300040-build30](https://github.com/johnwyatt041-commits/EVCam/releases/tag/v1.6.6-test-11300040-build30)
- 2026-11-30 00:44:42 +08:00 | 生成 E5 实车标定 JSON 并替换 App 内置默认标定（`1.6.6-test-11300040` / `versionCode = 90`） | 生成 `outputs/e5_realcar_calibration.json` 与重投影 `.mesh` 资产，更新内置标定源码与单测，通过 `417` 测、Debug/Release 构建及 Lint `0` errors | [SurroundCalibrationManager.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundCalibrationManager.java)

## 下一步

1. 下载安装 `build30` 上银河 E5 实车验证默认内置 360 拼接、前后/轮位视口与动态引导线（若前摄与 2025-06-29 复标存在约 `1.7°` 差异，可在 4.3 微调或进一步提取复标后参数）。
