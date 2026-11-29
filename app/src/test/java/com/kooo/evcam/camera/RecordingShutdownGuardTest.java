package com.kooo.evcam.camera;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 覆盖熄屏/关机/存储卸载录制安全封口策略（纯 JVM 单元测试）。
 */
public class RecordingShutdownGuardTest {

    @Test
    public void screenOffStopsLocalAndRuleRecordingUnlessScreenOffRecordingOrRemoteActive() {
        // 规则启动或手动启动的本地录制，未开息屏录制时 -> 息屏必须停止并封口
        assertTrue(RecordingShutdownGuard.shouldStopRecordingOnScreenOff(true, false, false));
        assertFalse(RecordingShutdownGuard.shouldKeepRecordingOnScreenOff(true, false, false));

        // 开启「息屏录制」时 -> 保持录制
        assertFalse(RecordingShutdownGuard.shouldStopRecordingOnScreenOff(true, false, true));
        assertTrue(RecordingShutdownGuard.shouldKeepRecordingOnScreenOff(true, false, true));

        // 飞书远程录制进行中 -> 无论息屏录制开关如何均保持录制
        assertFalse(RecordingShutdownGuard.shouldStopRecordingOnScreenOff(true, true, false));
        assertFalse(RecordingShutdownGuard.shouldStopRecordingOnScreenOff(true, true, true));
        assertTrue(RecordingShutdownGuard.shouldKeepRecordingOnScreenOff(true, true, false));

        // 未在录制 -> 均返回 false
        assertFalse(RecordingShutdownGuard.shouldStopRecordingOnScreenOff(false, false, false));
        assertFalse(RecordingShutdownGuard.shouldKeepRecordingOnScreenOff(false, false, true));
    }

    @Test
    public void automationStartBlockedWhenScreenOffAndScreenOffRecordingDisabled() {
        // 息屏且未开「息屏录制」-> 禁止规则重新开录（防关门/残留 VHAL 信号反触发）
        assertFalse(RecordingShutdownGuard.shouldAllowAutomationStartRecording(false, false));

        // 息屏但已开「息屏录制」-> 允许
        assertTrue(RecordingShutdownGuard.shouldAllowAutomationStartRecording(false, true));

        // 亮屏 -> 允许
        assertTrue(RecordingShutdownGuard.shouldAllowAutomationStartRecording(true, false));
        assertTrue(RecordingShutdownGuard.shouldAllowAutomationStartRecording(true, true));
    }

    @Test
    public void shutdownActionsDetectedAcrossStandardAndQuickbootVariants() {
        assertTrue(RecordingShutdownGuard.isShutdownAction("android.intent.action.ACTION_SHUTDOWN"));
        assertTrue(RecordingShutdownGuard.isShutdownAction("android.intent.action.QUICKBOOT_POWEROFF"));
        assertTrue(RecordingShutdownGuard.isShutdownAction("com.htc.intent.action.QUICKBOOT_POWEROFF"));

        assertFalse(RecordingShutdownGuard.isShutdownAction("android.intent.action.SCREEN_OFF"));
        assertFalse(RecordingShutdownGuard.isShutdownAction(null));
    }

    @Test
    public void storageRemovalMatchesActiveRecordingPathAndProtectsUnrelatedInternalRecording() {
        // file:// 前缀与末尾斜杠归一化
        assertEquals("/storage/6630-3864",
                RecordingShutdownGuard.normalizePath("file:///storage/6630-3864/"));
        assertEquals("", RecordingShutdownGuard.normalizePath(null));

        // 正在直接写 U 盘，拔出对应 U 盘 -> 立即停录封口
        assertTrue(RecordingShutdownGuard.shouldStopRecordingOnStorageEvent(
                "android.intent.action.MEDIA_EJECT",
                "file:///storage/6630-3864",
                "/storage/6630-3864/DCIM/EVCam_Video",
                true));

        assertTrue(RecordingShutdownGuard.shouldStopRecordingOnStorageEvent(
                "android.intent.action.MEDIA_UNMOUNTED",
                "/storage/6630-3864/",
                "/storage/6630-3864/DCIM/EVCam_Video",
                true));

        // 正在录制到手机/车机内部存储时，拔出无关 U 盘 -> 不打断内部录制
        assertFalse(RecordingShutdownGuard.shouldStopRecordingOnStorageEvent(
                "android.intent.action.MEDIA_EJECT",
                "file:///storage/6630-3864",
                "/storage/emulated/0/DCIM/EVCam_Video",
                false));

        // 中转写入模式下临时录在内部缓存，拔出外部 U 盘不立即截断内部写入（但挂载广播已跳过重启）
        assertFalse(RecordingShutdownGuard.shouldStopRecordingOnStorageEvent(
                "android.intent.action.MEDIA_EJECT",
                "file:///storage/6630-3864",
                "/data/user/0/com.kooo.evcam/cache/temp_videos",
                false));

        // 非移除广播（如 MEDIA_MOUNTED）-> 不触发停录
        assertFalse(RecordingShutdownGuard.shouldStopRecordingOnStorageEvent(
                "android.intent.action.MEDIA_MOUNTED",
                "file:///storage/6630-3864",
                "/storage/6630-3864/DCIM/EVCam_Video",
                true));

        // 使用外部存储但事件未带路径 -> 保守触发封口保护
        assertTrue(RecordingShutdownGuard.shouldStopRecordingOnStorageEvent(
                "android.intent.action.MEDIA_REMOVED",
                null,
                "/storage/6630-3864/DCIM/EVCam_Video",
                true));
    }
}
