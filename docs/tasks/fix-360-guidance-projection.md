# fix-360-guidance-projection

最后更新：2026-12-01 15:33:17 +08:00
最后核对：2026-12-01 15:33:17 +08:00
任务/执行者：fix-360-guidance-projection / Antigravity
分支/工作树：codex/e5-recording-startup-fix / E:\GPT\EVCam
状态：等待实测（已完成 `build32` 封包与 GitHub Pre-release 发布，待 E5 实车验证）
当前结论：实车图 1 vs 原车图 2 对照确认 APVP 转角信号方向与幅度正确；原右上道路引导线“翘起+横移”源于 2D 屏幕梯形（灭点高达 `+0.64` 且忽略 `isRear`/相机外参/阿克曼转轴），现已改为与去畸变网格同源的 3D 地面阿克曼投影并补齐视口裁剪与鸟瞰几何对齐，已随 `build32`（`1.6.6-test-12011504`、`2a3c5d4`）发布 GitHub Pre-release [`v1.6.6-test-12011504-build32`](https://github.com/johnwyatt041-commits/EVCam/releases/tag/v1.6.6-test-12011504-build32)，6 资产远端 SHA256 核验一致（待上 E5 实车复测）。

## 根因与改动

1. **图 1 vs 图 2 诊断**：图 1 小左转时鸟瞰弧线向左偏约 `4°~5°`（与原车图 2 车轮/轨迹方向一致），确认 [SurroundSteeringAngleSource.java](../../app/src/main/java/com/kooo/evcam/vehicle/SurroundSteeringAngleSource.java) 未改动；问题在于右上道路视图使用硬编码 2D 梯形（`ndcY=-0.86..+0.10`、灭点 `+0.64` 高于前视地平线 `+0.174`）及纯 2D 水平剪切，无前后车距/透视缩短/内外轮差。
2. **同源地面 3D 投影与鸟瞰对齐**：
   - [SurroundMeshBuilder.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundMeshBuilder.java)：提取共享 `computeRoadEffectiveAspect(viewportAspect, stretchFill)` 确保道路网格与引导线同比例。
   - [SurroundGuidanceCalculator.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundGuidanceCalculator.java)：轴距与后轴对齐 `calibration.json`（`272.0 cm`、`rearAxleY=-135.45 cm`），鸟瞰起笔收进车底倒角 `-224/+224 cm` 并限最大扫掠角；右上道路新增 7 参 `buildRoadGuidanceStrips(...)`，将 3D 地面阿克曼双层黄轨（`25..300 cm` 前视 / `12..300 cm` 后视，满舵限 `36°` 防 `camZ <= 0`）按 `buildRoadPatchMesh` 逆向射线投影至道路 NDC，保留纯两侧双轨与宽屏拉伸同步。
   - [SurroundGlRenderer.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundGlRenderer.java)：拆分 `birdGuidanceDirty`/`roadGuidanceDirty`，传入 `(profile, isRear, aspect, stretchFill, angle, widthScale)` 并为右上视口启用 `GL_SCISSOR_TEST`。
3. **单测与版本**：更新并新增 `roadGuidanceProjectsOntoCalibratedGroundPlaneAndCurvesWithAckermannSteering` 至 [SurroundCalibrationAndGuidanceTest.java](../../app/src/test/java/com/kooo/evcam/surround/SurroundCalibrationAndGuidanceTest.java)；[build.gradle.kts](../../app/build.gradle.kts) `versionName` 升至 `1.6.6-test-12011504`。

## 验证结果

- `.\tools\verify.ps1`：`420` 测 `0` 败/错/跳，`assembleDebug` + `assembleRelease`（single A `independent`）成功（`work/verification/build-20261201-150412-022.log`）。
- `.\gradlew.bat :app:lintIndependentDebug --offline --no-daemon`：`0` errors / `2265` warnings。
- `apksigner verify`（v2 签名，证书 `a40da80a...`）、`libvhal_decoder.so` 与默认标定资产核验通过；`build30` 5 文件归档至 `outputs/archive/`，`work/tmp/publish-build32/` 已清理（`Test-Path = False`）。

## 最近记录

- 2026-12-01 15:33:17 +08:00 | 封包 `build32` 并发布 GitHub Pre-release（`1.6.6-test-12011504`） | 源码 `2a3c5d4` 打标 `v1.6.6-test-12011504-build32` 推至 fork，6 资产远端 SHA256 核验一致、`build30` 归档，待 E5 实测 | [v1.6.6-test-12011504-build32](https://github.com/johnwyatt041-commits/EVCam/releases/tag/v1.6.6-test-12011504-build32)
- 2026-12-01 15:08:17 +08:00 | 完成 360 道路引导线 3D 地面投影与阿克曼几何修复（`1.6.6-test-12011504`） | 对齐 E5 272cm 轴距与后轴坐标、道路引导线改用同源 3D 地面投影+视口裁剪；`verify.ps1` `420` 测、双构建与 Lint `0` errors 通过，待实车测试 | [SurroundGuidanceCalculator.java](../../app/src/main/java/com/kooo/evcam/surround/SurroundGuidanceCalculator.java)

## 下一步

1. 下载安装 `build32`（`EVCam-E5-A-Independent-1.6.6-test-12011504-build32-release.apk`）上银河 E5 实车验证前/后视静态引导线贴地高度、左右满舵转向弯曲及鸟瞰弧线衔接。
