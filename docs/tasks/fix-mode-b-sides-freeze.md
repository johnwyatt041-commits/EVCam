# 修复模式 E 切 A 再切回四路模式 B 后左右画面卡住

最后更新：2026-11-30 00:56:55 +08:00
最后核对：2026-11-30 00:56:55 +08:00
任务/执行者：fix-mode-b-sides-freeze / Antigravity
分支/工作树：codex/e5-recording-startup-fix / E:\GPT\EVCam
状态：等待实测（已合流 `a9722de` 随 `build30` 发布 GitHub Pre-release，待上车实测）
当前结论：已完成 `1.6.6-test-11290008`（`versionCode = 90`）离线修复与验证：在 [SingleCamera.java](../../app/src/main/java/com/kooo/evcam/camera/SingleCamera.java) 动态移除共享 Surface 后重提交 repeating 并同步 `defaultBufferSize`、清理 `dynamicPreviewAttachRunnable` 竞态，接入 `TextureView.onSurfaceTextureUpdated` 预览冻帧 2 级自愈（不断录）；并在 [PreviewModeController.java](../../app/src/main/java/com/kooo/evcam/ui/PreviewModeController.java) 合并延后掩码与退 `mode_a` 解绑时序以消除双次重绑。**尚未在银河 E5 实车验证**。

## 实测事实与已落地改动

1. **实测事实（`work/fix-native-360-avm-screen-flicker/evcam_log_20261128_190914.txt`）**：Cam 0/3 MP4 录像全程正常（17~24fps，分段 1 验证通过）；仅 `mode_e -> mode_a -> mode_b` 切回时走共享 `OutputConfiguration` 动态增删的左/右 `TextureView`（`1112x1049 -> 662x1049`）出现冻帧，而重建会话的 Cam 1/2 正常。
2. **相机与主界面修复**：[SingleCamera.java](../../app/src/main/java/com/kooo/evcam/camera/SingleCamera.java) 在 `attemptDeferredOutputConfigRemove` / `tryDynamicSurfaceRemove` 成功后调用 `applyActiveRepeatingTargets("dynamic-remove-post-update")`、`applyActiveRepeatingTargets` 同步 `SurfaceTexture.setDefaultBufferSize`、解绑 `surroundPreviewSurface` 时取消 `dynamicPreviewAttachRunnable`，并新增 `onPreviewSurfaceFrameRendered` + `checkAndRecoverFrozenPreviewIfNeeded`（1 级刷新 repeating、2 级清旧 previewSurface 重建且保活 `recordSurface`）；经 [MultiCameraManager.java](../../app/src/main/java/com/kooo/evcam/camera/MultiCameraManager.java) 与 [MainActivity.java](../../app/src/main/java/com/kooo/evcam/MainActivity.java) 在 `onSurfaceTextureSizeChanged` 同步 buffer 尺寸并在 `onSurfaceTextureUpdated` 上报出帧。
3. **Mode A 退出时序修复**：[PreviewModeController.java](../../app/src/main/java/com/kooo/evcam/ui/PreviewModeController.java) 在 `waitForOrdinaryTextureAttach` 期间延后下发可见掩码，并在同一 `teardownAction` 中按序完成可见掩码、`deactivateModeA` 解绑和 `onRebindVisibleTextureViews`，消除重复重绑与 Cam 1 并发重建竞态。
4. **验证结果（2026-11-29，仅离线）**：扩充 [SingleCameraRecordingPreviewIsolationTest.java](../../app/src/test/java/com/kooo/evcam/camera/SingleCameraRecordingPreviewIsolationTest.java)（+2 测及 post-update 断言）与 [PreviewModeControllerTest.java](../../app/src/test/java/com/kooo/evcam/ui/PreviewModeControllerTest.java)（+1 测）；`.\tools\verify.ps1` `413` 测全过（`0` 败/错/跳，`work/verification/build-20261129-000943-673.log`），单 A Debug/Release 编译通过，`:app:lintIndependentDebug` `0` errors（`2263` warnings）。待实车复测 `mode_e -> mode_a -> mode_b`。

## 最近记录

- 2026-11-30 00:56:55 +08:00 | 随 `build30` 提交并发布 GitHub Pre-release（`1.6.6-test-11300040` / `a9722de`） | 已推 `codex/e5-recording-startup-fix` 与 `v1.6.6-test-11300040-build30`，`6` 资产 SHA256 核验一致，待 E5 实车复测 | [v1.6.6-test-11300040-build30](https://github.com/johnwyatt041-commits/EVCam/releases/tag/v1.6.6-test-11300040-build30)
- 2026-11-29 00:15:00 +08:00 | 完成 mode_b 左右预览冻帧离线修复与验证（`1.6.6-test-11290008` / `versionCode = 90`） | 修动态移除重提交 repeating、`defaultBufferSize` 同步、`onSurfaceTextureUpdated` 2 级冻帧自愈及 Mode A 退场时序；`verify.ps1` `413` 测与 Lint `0` errors 通过，待实车验证 | [SingleCamera.java](../../app/src/main/java/com/kooo/evcam/camera/SingleCamera.java)
- 2026-11-28 23:55:00 +08:00 | 新建任务并完成 build29 实车日志分析 | 确认左/右仅预览冻帧而录像正常，定位 `mode_a -> mode_b` 仅左/右走动态共享 Surface 增删路径差异及 3 项候选根因 | [SingleCamera.java](../../app/src/main/java/com/kooo/evcam/camera/SingleCamera.java)

## 下一步

1. 安装 `build30` 结合原车 360 关悬浮按钮实测结果，在银河 E5 实车验证 `mode_e -> mode_a -> mode_b` 切回后左/右预览画面流畅出图及退 `mode_a` 无冗余重建。
