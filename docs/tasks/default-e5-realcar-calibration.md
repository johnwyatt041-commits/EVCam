# default-e5-realcar-calibration

最后更新：2026-11-30 14:35:00 +08:00
最后核对：2026-11-30 14:35:00 +08:00
任务/执行者：default-e5-realcar-calibration / Antigravity
分支/工作树：codex/e5-recording-startup-fix / E:\GPT\EVCam
状态：等待实测（已完成 `2025-06-29` 实车复标升级、内置微调/地面尺寸一次性迁移与 1:1 等比鸟瞰视口修复，版本 `1.6.6-test-11301430` 待上实车验证与封包）
当前结论：实车对比确认 `build30` 存在三处偏差：① 仅取 2025-05-26 EOL 旧标定（`calib.log` 2025-06-29 复标前摄差 `1.7°`、右摄高 `10 cm`）；② 升级后保留了旧星舰7 4.3 负向微调及地面尺寸；③ `birdBox` 宽于默认视场比 `0.515` 时被横向拉伸约 `28.5%`。现已升级内置默认至 `2025-06-29` 实车复标、新增 `CURRENT_SURROUND_BUILTIN_CALIB_REVISION = 2` 自动清理旧内置微调与地面尺寸、并实现 `BirdWorldBounds` 1:1 等比视口缩放。

## 来源与坐标验证

- **来源**：用户实车提取的 `AroundViewCalib.zip`（`/private_gkui/AroundViewCalib/calib.log` + `success_*.jpg` + `ipmErr.jpg`）；车型几何 `4603×1887 mm`、轴距 `2720 mm`、后轴高 `356 mm`、`gndCent=(1.3545m, 0)`。
- **2025-06-29 复标还原与验证**：
  - 由 `calib.log` 第 1005–1008 行名义安装角叠加第 1052–1058 行 `Single euler angel difference` 还原四路旋转矩阵（前摄 ZYX 欧拉角与第 1074 行 `pitch:3.133903 yaw:1.557080` 完全吻合），保持旋转固定对原厂 `ipmErr.jpg`（`349.5, 499.5` 像素中心）拟合 3-DOF 平移，四路非文字区均值误差降至 `front 2.94 / rear 3.18 / left 3.00 / right 2.31 / 255`（`build30` 旧 EOL 参数对照 `ipmErr.jpg` 为 `26.59 / 10.85 / 15.81 / 17.74`）。
  - 保留居中世界坐标（`bird_offset_y_cm = 0.0`），重投 `bird.mesh`（`2,651,904` B，`14,714` 唯一顶点，`flatGroundMaxUvErr=4.11e-08`）与 `front/rear_wheels.mesh`。

## 改动与验证

- **独立交付 JSON**：[e5_realcar_calibration.json](../../outputs/e5_realcar_calibration.json)（`4,043` B，SHA-256 `e460c0c738a8dda09bb471ce2dc7a042cd3096b31dc6b9b895f279d69648b185`）。
- **内置资产更新**（`app/src/main/assets/surround/default/`）：
  - `calibration.json`（与独立交付 JSON 字节一致）、`bird.mesh`（`2,651,904` B，SHA-256 `3437bdf0...`）、`front_wheels.mesh`（`760,320` B，SHA-256 `33fceda6...`）、`rear_wheels.mesh`（`760,320` B，SHA-256 `2933a8fc...`）。
- **Java / 构建修改**（`versionName = 1.6.6-test-11301430` / `versionCode = 90`）：
  - [SurroundCalibrationManager.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundCalibrationManager.java)：更新 `createBuiltInE5Profile` 为 `2025-06-29` 实车四路参数。
  - [AppConfig.java](../../app/src/main/java/com/kooo/evcam/AppConfig.java)：新增 `CURRENT_SURROUND_BUILTIN_CALIB_REVISION = 2` 与 `ensureSurroundBuiltinCalibrationMigrated()`，升级时一次性清空旧内置 `KEY_SURROUND_EXTRINSICS_BUILTIN` 并恢复地面尺寸默认（`206/530/0`），保留自定义槽位。
  - [SurroundCalibrationProfile.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundCalibrationProfile.java)、[SurroundMeshBuilder.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundMeshBuilder.java)、[SurroundGuidanceCalculator.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundGuidanceCalculator.java)、[SurroundGlRenderer.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundGlRenderer.java)：新增 `BirdWorldBounds` 与 `resolveIsotropicBirdBounds(aspectRatio)`，使鸟瞰地面、车模、动态引导线与参考网格严格保持 1:1 物理比例。
  - [SurroundCalibrationAndGuidanceTest.java](../../app/src/test/java/com/kooo/evcam/surround/SurroundCalibrationAndGuidanceTest.java)、[SurroundBuiltinCalibrationMigrationTest.java](../../app/src/test/java/com/kooo/evcam/SurroundBuiltinCalibrationMigrationTest.java)：更新 `refRvecs` 并新增等比视口边界与版本迁移单测。
- **验证与清理**：
  - `.\tools\verify.ps1`：`419` 测 `0` 败/错/跳，`assembleDebug` / `assembleRelease`（single A `independent`）成功（`work/verification/build-20261130-142750-528.log`）。
  - `.\gradlew.bat :app:lintIndependentDebug --offline --no-daemon`：`0` errors / `2265` warnings。
  - 临时目录 `work/tmp/fix-e5-360-calibration-20250629/` 已删除并复核不存在（`Test-Path = False`）。

## 最近记录

- 2026-11-30 14:35:00 +08:00 | 升级 E5 默认标定至 `2025-06-29` 复标、修复宽屏拉伸并补一次性迁移（`1.6.6-test-11301430`） | 还原 06-29 四路内外参并重生成 `.mesh`、`AppConfig` rev=2 清旧星舰7微调、`BirdWorldBounds` 等比缩放；`verify.ps1` `419` 测与双构建通过 | [SurroundGlRenderer.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundGlRenderer.java)
- 2026-11-30 00:56:55 +08:00 | 封包 `build30` 并发布 GitHub Pre-release（`1.6.6-test-11300040`） | 源码 `a9722de` 打标 `v1.6.6-test-11300040-build30` 推送至 fork，`6` 资产远端 SHA256 核验一致、`build28` 归档 | [v1.6.6-test-11300040-build30](https://github.com/johnwyatt041-commits/EVCam/releases/tag/v1.6.6-test-11300040-build30)
- 2026-11-30 00:44:42 +08:00 | 生成 E5 实车标定 JSON 并替换 App 内置默认标定（`1.6.6-test-11300040` / `versionCode = 90`） | 生成 `outputs/e5_realcar_calibration.json` 与重投影 `.mesh` 资产，更新内置标定源码与单测，通过 `417` 测、Debug/Release 构建及 Lint `0` errors | [SurroundCalibrationManager.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundCalibrationManager.java)

## 下一步

1. 用户确认是否封包发布 `build31`（当前改动位于本地工作树未提交/未封包），随后安装上银河 E5 实车复测 360 拼接、1:1 车模比例与前/后/侧视野。
