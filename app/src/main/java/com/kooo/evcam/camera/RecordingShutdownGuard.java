package com.kooo.evcam.camera;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * 息屏、关机及存储卸载时的录制安全封口决策工具（纯 Java，无 Android 依赖，便于单元测试）。
 */
public final class RecordingShutdownGuard {
    public static final long SCREEN_OFF_STOP_DELAY_MS = 2_000L;
    public static final long SCREEN_OFF_BACKGROUND_DELAY_MS = 5_000L;
    public static final long EMERGENCY_STOP_WAIT_TIMEOUT_MS = 2_500L;

    public static final String ACTION_QUICKBOOT_POWEROFF = "android.intent.action.QUICKBOOT_POWEROFF";
    public static final String ACTION_HTC_QUICKBOOT_POWEROFF = "com.htc.intent.action.QUICKBOOT_POWEROFF";

    private static final String ACTION_SHUTDOWN = "android.intent.action.ACTION_SHUTDOWN";
    private static final String ACTION_MEDIA_EJECT = "android.intent.action.MEDIA_EJECT";
    private static final String ACTION_MEDIA_UNMOUNTED = "android.intent.action.MEDIA_UNMOUNTED";
    private static final String ACTION_MEDIA_REMOVED = "android.intent.action.MEDIA_REMOVED";
    private static final String ACTION_MEDIA_BAD_REMOVAL = "android.intent.action.MEDIA_BAD_REMOVAL";

    private RecordingShutdownGuard() {
    }

    /**
     * 息屏时是否应自动停止并封口当前录制。
     * 无论是“离开 P 挡”等车辆规则启动、开机自启还是手动启动的录制，只要未开启“息屏录制”且非飞书远程录制，均应停止封口。
     */
    public static boolean shouldStopRecordingOnScreenOff(boolean isRecordingActive,
                                                         boolean isRemoteRecording,
                                                         boolean screenOffRecordingEnabled) {
        return isRecordingActive && !isRemoteRecording && !screenOffRecordingEnabled;
    }

    /**
     * 息屏时是否应保持录制不中断。
     */
    public static boolean shouldKeepRecordingOnScreenOff(boolean isRecordingActive,
                                                         boolean isRemoteRecording,
                                                         boolean screenOffRecordingEnabled) {
        return isRecordingActive && (isRemoteRecording || screenOffRecordingEnabled);
    }

    /**
     * 车辆规则触发 START 时是否允许自动开录（屏幕关闭且未开启“息屏录制”时禁止，防止关门/残留信号重新拉起录制）。
     */
    public static boolean shouldAllowAutomationStartRecording(boolean screenInteractive,
                                                              boolean screenOffRecordingEnabled) {
        return screenInteractive || screenOffRecordingEnabled;
    }

    public static boolean isShutdownAction(@Nullable String action) {
        if (action == null) {
            return false;
        }
        return ACTION_SHUTDOWN.equals(action)
                || ACTION_QUICKBOOT_POWEROFF.equals(action)
                || ACTION_HTC_QUICKBOOT_POWEROFF.equals(action);
    }

    public static boolean isStorageRemovalAction(@Nullable String action) {
        if (action == null) {
            return false;
        }
        return ACTION_MEDIA_EJECT.equals(action)
                || ACTION_MEDIA_UNMOUNTED.equals(action)
                || ACTION_MEDIA_REMOVED.equals(action)
                || ACTION_MEDIA_BAD_REMOVAL.equals(action);
    }

    @NonNull
    public static String normalizePath(@Nullable String rawPath) {
        if (rawPath == null) {
            return "";
        }
        String path = rawPath.trim();
        if (path.isEmpty()) {
            return "";
        }
        if (path.startsWith("file://")) {
            path = path.substring("file://".length());
        }
        while (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return path;
    }

    /**
     * 判断存储移除/卸载广播是否影响当前正在写入的录像目录。
     */
    public static boolean shouldStopRecordingOnStorageEvent(@Nullable String action,
                                                            @Nullable String eventPath,
                                                            @Nullable String activeStoragePath,
                                                            boolean usingExternalStorage) {
        if (!isStorageRemovalAction(action)) {
            return false;
        }
        String ev = normalizePath(eventPath);
        String active = normalizePath(activeStoragePath);

        if (!ev.isEmpty() && !active.isEmpty()) {
            if (active.equals(ev) || active.startsWith(ev + "/") || ev.startsWith(active + "/")) {
                return true;
            }
        }

        if (!usingExternalStorage && isInternalStoragePath(active)) {
            return false;
        }

        if (usingExternalStorage) {
            if (ev.isEmpty() || active.isEmpty()) {
                return true;
            }
            if (!isInternalStoragePath(active) && !isInternalStoragePath(ev)) {
                String evVol = extractStorageVolumePrefix(ev);
                String activeVol = extractStorageVolumePrefix(active);
                return !evVol.isEmpty() && evVol.equals(activeVol);
            }
        }
        return false;
    }

    private static boolean isInternalStoragePath(@NonNull String normalizedPath) {
        String lower = normalizedPath.toLowerCase(Locale.ROOT);
        return lower.startsWith("/storage/emulated")
                || lower.equals("/sdcard")
                || lower.startsWith("/sdcard/");
    }

    @NonNull
    private static String extractStorageVolumePrefix(@NonNull String normalizedPath) {
        if (!normalizedPath.startsWith("/storage/")) {
            return "";
        }
        int secondSlash = normalizedPath.indexOf('/', "/storage/".length());
        if (secondSlash < 0) {
            return normalizedPath;
        }
        return normalizedPath.substring(0, secondSlash);
    }
}
