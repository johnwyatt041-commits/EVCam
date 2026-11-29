package com.kooo.evcam;

import com.kooo.evcam.AppLog;
import com.kooo.evcam.camera.CameraManagerHolder;
import com.kooo.evcam.camera.MultiCameraManager;
import com.kooo.evcam.camera.RecordingShutdownGuard;
// import android.app.AlarmManager;  // 已移除，使用 TIME_TICK 替代
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
// import android.os.SystemClock;  // 已移除 AlarmManager
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

/**
 * 前台服务，用于在后台使用摄像头
 * Android 11+ 要求后台使用摄像头时必须有前台服务
 * 
 * 增强保活功能：
 * - 当无障碍服务未开启时，此服务会动态注册 TIME_TICK 广播
 * - TIME_TICK 每分钟触发一次，可以保持应用活跃
 * - onTaskRemoved: 用户滑动清除应用时自动重启
 * - onDestroy: 服务被杀时发送延迟重启广播
 * - WakeLock: 防止系统休眠（需用户开启）
 */
public class CameraForegroundService extends Service {
    private static final String TAG = "CameraForegroundService";
    private static final String CHANNEL_ID = "camera_service_channel";
    private static final int NOTIFICATION_ID = 1001;
    
    // 服务重启延迟时间
    private static final long RESTART_DELAY_MS = 1000;

    // 摄像头状态检查间隔（5秒，对齐 3.1 后台 5s×3 重连策略）
    private static final long CAMERA_REPAIR_INTERVAL_MS = 5000;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable cameraRepairRunnable;
    private BroadcastReceiver systemEventReceiver;
    private BroadcastReceiver storageEventReceiver;
    private Runnable bgScreenOffStopRunnable;

    private static volatile boolean isForegroundReady = false;
    private static volatile boolean explicitStopRequested = false;
    private static final java.util.List<Runnable> pendingReadyCallbacks = new java.util.ArrayList<>();

    /**
     * 前台服务就绪后执行回调。
     * 如果服务已经运行，立即在主线程执行；否则排队等待 startForeground 完成后执行。
     */
    public static void whenReady(Context context, Runnable callback) {
        if (isForegroundReady) {
            callback.run();
        } else {
            synchronized (pendingReadyCallbacks) {
                pendingReadyCallbacks.add(callback);
            }
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        AppLog.d(TAG, "Service created");
        createNotificationChannel();

        if (!com.kooo.evcam.lifecycle.AppLifecycleState.canRunBackgroundServices(this)) {
            AppLog.d(TAG, "user_exited=true，跳过 CameraForegroundService 后台初始化");
            return;
        }
        
        // 如果无障碍服务未运行，则在此注册 TIME_TICK 广播
        registerTimeTickIfNeeded();
        
        // 获取 WakeLock 防止系统休眠（车机必须）
        acquireWakeLock();
        
        // 这样远程服务不依赖 MainActivity，即使 Activity 被杀也能继续运行
        startRemoteServicesIfNeeded();
        com.kooo.evcam.vehicle.VehicleAutomationCoordinator.getInstance().startOrReload(this);

        registerLifecycleGuards();
        startCameraRepairLoop();
    }

    private void registerLifecycleGuards() {
        if (systemEventReceiver == null) {
            systemEventReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (intent == null || intent.getAction() == null) {
                        return;
                    }
                    String action = intent.getAction();
                    if (RecordingShutdownGuard.isShutdownAction(action)) {
                        finalizeActiveRecordingNow("Service收到关机广播: " + action);
                    } else if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                        scheduleBackgroundScreenOffStopIfNoUi();
                    } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                        cancelBackgroundScreenOffStop();
                    }
                }
            };
            IntentFilter sysFilter = new IntentFilter();
            sysFilter.addAction(Intent.ACTION_SHUTDOWN);
            sysFilter.addAction(RecordingShutdownGuard.ACTION_QUICKBOOT_POWEROFF);
            sysFilter.addAction(RecordingShutdownGuard.ACTION_HTC_QUICKBOOT_POWEROFF);
            sysFilter.addAction(Intent.ACTION_SCREEN_OFF);
            sysFilter.addAction(Intent.ACTION_SCREEN_ON);
            ContextCompat.registerReceiver(this, systemEventReceiver, sysFilter, ContextCompat.RECEIVER_EXPORTED);
        }

        if (storageEventReceiver == null) {
            storageEventReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (intent == null || intent.getAction() == null) {
                        return;
                    }
                    String action = intent.getAction();
                    String eventPath = intent.getData() != null ? intent.getData().getPath() : null;
                    MultiCameraManager manager = CameraManagerHolder.getInstance().getCameraManager();
                    String activePath = manager != null
                            ? manager.getActiveRecordingDirPath()
                            : StorageHelper.getVideoDir(CameraForegroundService.this).getAbsolutePath();
                    boolean usingExternal = new AppConfig(CameraForegroundService.this).isUsingExternalSdCard();
                    if (RecordingShutdownGuard.shouldStopRecordingOnStorageEvent(
                            action, eventPath, activePath, usingExternal)) {
                        finalizeActiveRecordingNow("Service收到存储卸载广播: " + action + " (" + eventPath + ")");
                    }
                }
            };
            IntentFilter storageFilter = new IntentFilter();
            storageFilter.addAction(Intent.ACTION_MEDIA_EJECT);
            storageFilter.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
            storageFilter.addAction(Intent.ACTION_MEDIA_REMOVED);
            storageFilter.addAction(Intent.ACTION_MEDIA_BAD_REMOVAL);
            storageFilter.addDataScheme("file");
            ContextCompat.registerReceiver(this, storageEventReceiver, storageFilter, ContextCompat.RECEIVER_EXPORTED);
        }
    }

    private void unregisterLifecycleGuards() {
        cancelBackgroundScreenOffStop();
        if (systemEventReceiver != null) {
            try {
                unregisterReceiver(systemEventReceiver);
            } catch (Exception e) {
                AppLog.w(TAG, "注销系统事件接收器失败: " + e.getMessage());
            }
            systemEventReceiver = null;
        }
        if (storageEventReceiver != null) {
            try {
                unregisterReceiver(storageEventReceiver);
            } catch (Exception e) {
                AppLog.w(TAG, "注销存储事件接收器失败: " + e.getMessage());
            }
            storageEventReceiver = null;
        }
    }

    private void cancelBackgroundScreenOffStop() {
        if (bgScreenOffStopRunnable != null) {
            mainHandler.removeCallbacks(bgScreenOffStopRunnable);
            bgScreenOffStopRunnable = null;
        }
    }

    private void scheduleBackgroundScreenOffStopIfNoUi() {
        if (MainActivity.getInstance() != null) {
            return;
        }
        AppConfig config = new AppConfig(this);
        if (config.isScreenOffRecordingEnabled()) {
            return;
        }
        MultiCameraManager manager = CameraManagerHolder.getInstance().getCameraManager();
        if (manager == null || (!manager.isRecording() && !manager.isPreparingRecording())) {
            return;
        }
        cancelBackgroundScreenOffStop();
        bgScreenOffStopRunnable = () -> {
            bgScreenOffStopRunnable = null;
            if (MainActivity.getInstance() != null) {
                return;
            }
            if (new AppConfig(CameraForegroundService.this).isScreenOffRecordingEnabled()) {
                return;
            }
            finalizeActiveRecordingNow("后台无界面息屏自动停录封口");
        };
        mainHandler.postDelayed(bgScreenOffStopRunnable, RecordingShutdownGuard.SCREEN_OFF_STOP_DELAY_MS);
    }

    private void finalizeActiveRecordingNow(String reason) {
        cancelBackgroundScreenOffStop();
        MainActivity activity = MainActivity.getInstance();
        if (activity != null) {
            activity.handleEmergencyRecordingFinalize(reason);
            return;
        }
        MultiCameraManager manager = CameraManagerHolder.getInstance().getCameraManager();
        if (manager != null && (manager.isRecording() || manager.isPreparingRecording())) {
            AppLog.w(TAG, "后台直接停录封口: " + reason);
            manager.stopRecordingBlocking(true, RecordingShutdownGuard.EMERGENCY_STOP_WAIT_TIMEOUT_MS);
            manager.closeAllCameras();
            AppLog.saveToPersistentLog(this);
        }
    }
    
    /**
     * 启动远程服务（如果配置了自动启动）
     * 这是轻量优化的核心：远程服务在 Service 中启动，不依赖 MainActivity
     */
    private void startRemoteServicesIfNeeded() {
        try {
            AppConfig appConfig = new AppConfig(this);
            // 仅在飞书明确开启且已配置时才介入远程服务生命周期；未配置/关闭时纯后台录像保持零远程初始化
            if (com.kooo.evcam.feishu.FeishuConfig.isFeatureActive(this)) {
                AppLog.d(TAG, "飞书总开关已启用，从 Service 同步 P 档门控生命周期...");
                RemoteServiceManager.getInstance().syncFeishuLifecycle(this, "service_on_create");
            } else if (RemoteServiceManager.hasInitializedInstance()) {
                RemoteServiceManager.stopAllIfInitialized();
            }

            // 只有开启了开机自启动才拉起悬浮窗/补盲/自录制
            if (appConfig.isAutoStartOnBoot()) {
                // 启动悬浮窗（如果已启用）
                if (appConfig.isFloatingWindowEnabled()) {
                    AppLog.d(TAG, "悬浮窗已启用，从 Service 启动悬浮窗...");
                    FloatingWindowService.start(this);
                }
                
                // 启动补盲选项服务 (副屏/主屏悬浮窗/转向灯联动/模拟按钮)
                if (appConfig.isSecondaryDisplayEnabled() || appConfig.isMainFloatingEnabled()
                        || appConfig.isTurnSignalLinkageEnabled()) {
                    AppLog.d(TAG, "补盲选项已启用，从 Service 启动...");
                    BlindSpotService.update(this);
                }
                
                // 如果启用了自动录制，启动 MainActivity
                // 这确保杀后台重启后也能自动录制（与开机启动行为一致）
                if (appConfig.isAutoStartRecording()) {
                    startMainActivityForAutoRecording();
                }
            } else {
                AppLog.d(TAG, "开机自启动未开启，跳过自启动组件");
            }
        } catch (Exception e) {
            AppLog.e(TAG, "启动后台组件失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 启动 MainActivity 进行自动录制
     * 用于：
     * 1. 杀后台后服务重启时恢复自动录制
     * 2. 与开机启动（TransparentBootActivity）行为保持一致
     */
    private void startMainActivityForAutoRecording() {
        try {
            if (!com.kooo.evcam.lifecycle.AppLifecycleState.shouldAutoLaunchUiFromBackground(this)) {
                AppLog.d(TAG, "当前处于 ui_exited 或 user_exited，跳过自动拉起 MainActivity");
                return;
            }
            // 检查 MainActivity 是否已经在运行
            // 通过检查静态引用判断（避免重复启动）
            if (MainActivity.getInstance() != null) {
                AppLog.d(TAG, "MainActivity 已在运行，跳过启动");
                return;
            }
            
            AppLog.d(TAG, "自动录制已启用，启动 MainActivity（后台模式）...");
            
            Intent mainIntent = new Intent(this, MainActivity.class);
            mainIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            mainIntent.putExtra("auto_start_from_boot", true);  // 复用开机自启动的逻辑
            mainIntent.putExtra("silent_mode", true);
            mainIntent.putExtra("from_service_restart", true);  // 标记来自服务重启
            startActivity(mainIntent);
            
            AppLog.d(TAG, "MainActivity 已启动（用于自动录制）");
        } catch (Exception e) {
            AppLog.e(TAG, "启动 MainActivity 失败: " + e.getMessage(), e);
        }
    }
    
    /**
     * 获取 WakeLock 防止系统休眠
     * 只有开启"开机自启动"时才获取，因为 WakeLock 会阻止 CPU 休眠
     * 用途：
     * 1. 息屏状态下继续录制
     * 2. 保持 WebSocket 连接接收远程命令
     * 3. 执行远程拍照/录制任务
     */
    private void acquireWakeLock() {
        try {
            AppConfig appConfig = new AppConfig(this);
            if (appConfig.isAutoStartOnBoot()) {
                WakeUpHelper.acquirePersistentWakeLock(this);
                AppLog.d(TAG, "WakeLock acquired (开机自启动已开启)");
            } else {
                // 如果开机自启动关闭，释放可能存在的 WakeLock
                WakeUpHelper.releasePersistentWakeLock();
                AppLog.d(TAG, "WakeLock not acquired (开机自启动未开启)");
            }
        } catch (Exception e) {
            AppLog.e(TAG, "Failed to handle WakeLock: " + e.getMessage(), e);
        }
    }
    
    /**
     * 如果无障碍服务未运行，则注册 TIME_TICK 广播
     * 作为备份保活方案（每分钟触发，比 AlarmManager 更频繁更可靠）
     */
    private void registerTimeTickIfNeeded() {
        if (!KeepAliveAccessibilityService.isRunning() && !KeepAliveReceiver.isTimeTickRegistered()) {
            AppLog.d(TAG, "无障碍服务未运行，在前台服务中注册 TIME_TICK");
            KeepAliveReceiver.registerTimeTick(this);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        AppLog.d(TAG, "Service started");

        // 从Intent获取通知内容，如果没有则使用默认内容
        String title = intent != null ? intent.getStringExtra("title") : null;
        String content = intent != null ? intent.getStringExtra("content") : null;

        if (title == null) {
            title = "摄像头服务运行中";
        }
        if (content == null) {
            content = "正在处理远程拍照/录制请求";
        }

        // 先满足 Android 8+ startForegroundService 约束，再判断是否需要立即自停
        Notification notification = createNotification(title, content);
        startForeground(NOTIFICATION_ID, notification);

        if (!com.kooo.evcam.lifecycle.AppLifecycleState.canRunBackgroundServices(this)) {
            AppLog.d(TAG, "user_exited=true，拒绝驻留并立即停止 CameraForegroundService");
            explicitStopRequested = true;
            isForegroundReady = false;
            synchronized (pendingReadyCallbacks) {
                pendingReadyCallbacks.clear();
            }
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        explicitStopRequested = false;

        // 每次启动时检查并注册 TIME_TICK
        registerTimeTickIfNeeded();

        // 确保 WakeLock 已获取
        acquireWakeLock();

        // 确保远程服务和悬浮窗已启动（处理 START_STICKY 自动重启的情况）
        // onCreate 可能不会被调用（服务自动恢复时），所以这里也要检查
        ensureRemoteServicesStarted();
        com.kooo.evcam.vehicle.VehicleAutomationCoordinator.getInstance().startOrReload(this);
        startCameraRepairLoop();

        // 标记就绪，执行所有等待的回调
        isForegroundReady = true;
        synchronized (pendingReadyCallbacks) {
            for (Runnable cb : pendingReadyCallbacks) {
                mainHandler.post(cb);
            }
            pendingReadyCallbacks.clear();
        }

        return START_STICKY;
    }
    
    /**
     * 确保远程服务和悬浮窗已启动
     * 用于处理 START_STICKY 自动重启的情况（此时 onCreate 不会被调用）
     */
    private void ensureRemoteServicesStarted() {
        try {
            if (!com.kooo.evcam.lifecycle.AppLifecycleState.canRunBackgroundServices(this)) {
                return;
            }
            AppConfig appConfig = new AppConfig(this);
            // T10: 仅当飞书总开关开启且凭据有效时同步门控生命周期；未配置/关闭时零远程初始化
            if (com.kooo.evcam.feishu.FeishuConfig.isFeatureActive(this)) {
                RemoteServiceManager.getInstance().syncFeishuLifecycle(this, "service_ensure_started");
            } else if (RemoteServiceManager.hasInitializedInstance()) {
                RemoteServiceManager.stopAllIfInitialized();
            }

            if (!appConfig.isAutoStartOnBoot()) {
                return;  // 未开启开机自启动，跳过其他后台恢复
            }
            
            // 检查并启动悬浮窗
            if (appConfig.isFloatingWindowEnabled() && !FloatingWindowService.isRunning()) {
                AppLog.d(TAG, "悬浮窗未运行，重新启动...");
                FloatingWindowService.start(this);
            }
            
            // 检查并启动 MainActivity（如果启用了自动录制且 Activity 未运行）
            if (appConfig.isAutoStartRecording() && MainActivity.getInstance() == null) {
                startMainActivityForAutoRecording();
            }

            // 自恢复 MJPEG 流（若配置已开启但未运行）
            if (appConfig.isMjpegStreamEnabled()) {
                com.kooo.evcam.stream.MjpegStreamManager.ensureRunning(this);
            }
        } catch (Exception e) {
            AppLog.e(TAG, "确保服务启动失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void onDestroy() {
        isForegroundReady = false;
        stopCameraRepairLoop();
        unregisterLifecycleGuards();

        if (com.kooo.evcam.lifecycle.AppLifecycleState.shouldScheduleServiceRestart(this, explicitStopRequested)) {
            AppLog.d(TAG, "Service destroyed - 调度服务重启...");
            scheduleServiceRestart();
        } else {
            AppLog.d(TAG, "Service destroyed - 显式停止/彻底退出状态，不触发重启");
            com.kooo.evcam.vehicle.VehicleAutomationCoordinator.getInstance().stop();
            RemoteServiceManager.stopAllIfInitialized();
        }
        AppLog.saveToPersistentLog(this);

        super.onDestroy();
    }

    private void startCameraRepairLoop() {
        stopCameraRepairLoop();
        cameraRepairRunnable = new Runnable() {
            @Override
            public void run() {
                try {
                    com.kooo.evcam.vehicle.VehicleAutomationCoordinator.getInstance().onCameraTick();
                } catch (Exception e) {
                    AppLog.e(TAG, "Camera repair loop error: " + e.getMessage(), e);
                }
                mainHandler.postDelayed(this, CAMERA_REPAIR_INTERVAL_MS);
            }
        };
        mainHandler.postDelayed(cameraRepairRunnable, CAMERA_REPAIR_INTERVAL_MS);
    }

    private void stopCameraRepairLoop() {
        if (cameraRepairRunnable != null) {
            mainHandler.removeCallbacks(cameraRepairRunnable);
            cameraRepairRunnable = null;
        }
    }
    
    /**
     * 当用户从最近任务中滑动清除应用时调用
     * 这是保活的关键：在被清除时重新启动服务
     */
    @Override
    public void onTaskRemoved(Intent rootIntent) {
        if (com.kooo.evcam.lifecycle.AppLifecycleState.shouldScheduleServiceRestart(this, explicitStopRequested)) {
            AppLog.d(TAG, "onTaskRemoved - 应用被从最近任务清除，尝试重启服务...");
            scheduleServiceRestart();
        } else {
            AppLog.d(TAG, "onTaskRemoved - 显式停止/彻底退出状态，跳过重启");
        }

        super.onTaskRemoved(rootIntent);
    }
    
    /**
     * 调度服务重启
     * 使用 Handler 延迟重启，避免立即重启被系统拦截
     */
    private void scheduleServiceRestart() {
        if (!com.kooo.evcam.lifecycle.AppLifecycleState.shouldScheduleServiceRestart(this, explicitStopRequested)) {
            return;
        }
        try {
            Context appContext = getApplicationContext();
            // 方案1：使用 Handler 延迟重启
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (!com.kooo.evcam.lifecycle.AppLifecycleState.shouldScheduleServiceRestart(appContext, explicitStopRequested)) {
                    AppLog.d(TAG, "延迟重启前检测到显式退出/停止状态，取消重启");
                    return;
                }
                try {
                    AppLog.d(TAG, "执行延迟重启...");
                    start(appContext, "EVCam", "服务自动重启");
                } catch (Exception e) {
                    AppLog.e(TAG, "延迟重启失败: " + e.getMessage(), e);
                }
            }, RESTART_DELAY_MS);
            
            // 方案2：发送保活广播（备份）
            KeepAliveReceiver.sendKeepAliveCheck(appContext);
            
        } catch (Exception e) {
            AppLog.e(TAG, "调度重启失败: " + e.getMessage(), e);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    /**
     * 创建通知渠道（Android 8.0+）
     */
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "摄像头服务",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("用于后台拍照和录制");
            channel.setShowBadge(false);

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    /**
     * 创建通知
     */
    private Notification createNotification(String title, String content) {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                notificationIntent,
                PendingIntent.FLAG_IMMUTABLE
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(content)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    /**
     * 更新通知内容
     */
    public void updateNotification(String title, String content) {
        Notification notification = createNotification(title, content);
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.notify(NOTIFICATION_ID, notification);
        }
    }

    /**
     * 静态方法：启动前台服务
     * @param context 上下文
     * @param title 通知标题
     * @param content 通知内容
     */
    public static void start(Context context, String title, String content) {
        if (context == null || !com.kooo.evcam.lifecycle.AppLifecycleState.canRunBackgroundServices(context)) {
            AppLog.d(TAG, "user_exited=true，拒绝启动 CameraForegroundService: " + title);
            return;
        }
        explicitStopRequested = false;
        Intent intent = new Intent(context, CameraForegroundService.class);
        intent.putExtra("title", title);
        intent.putExtra("content", content);
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Android 13+ 对前台服务启动有限制，但录制时需要强制启动
            // 使用 startForegroundService 启动，服务必须在 5 秒内调用 startForeground
            try {
                context.startForegroundService(intent);
                AppLog.d(TAG, "Starting foreground service: " + title);
            } catch (Exception e) {
                AppLog.e(TAG, "启动前台服务失败: " + e.getMessage(), e);
                // 如果失败，尝试普通启动
                try {
                    context.startService(intent);
                    AppLog.d(TAG, "尝试普通服务启动");
                } catch (Exception e2) {
                    AppLog.e(TAG, "普通启动也失败: " + e2.getMessage(), e2);
                }
            }
        } else {
            context.startService(intent);
            AppLog.d(TAG, "Starting service: " + title);
        }
    }
    
    /**
     * 检查应用是否在前台
     */
    private static boolean isAppInForeground(Context context) {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                java.util.List<android.app.ActivityManager.RunningAppProcessInfo> processes = am.getRunningAppProcesses();
                if (processes != null) {
                    for (android.app.ActivityManager.RunningAppProcessInfo process : processes) {
                        if (process.processName.equals(context.getPackageName())) {
                            // 优先检查 IMPORTANCE_FOREGROUND 或 IMPORTANCE_VISIBLE
                            return process.importance == android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
                                    || process.importance == android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE;
                        }
                    }
                }
            }
        } catch (Exception e) {
            AppLog.e(TAG, "检查应用前台状态失败: " + e.getMessage(), e);
        }
        return false;
    }

    /**
     * 静态方法：停止前台服务
     * @param context 上下文
     */
    public static void stop(Context context) {
        explicitStopRequested = true;
        isForegroundReady = false;
        synchronized (pendingReadyCallbacks) {
            pendingReadyCallbacks.clear();
        }
        if (context == null) {
            return;
        }
        Intent intent = new Intent(context, CameraForegroundService.class);
        context.stopService(intent);
        AppLog.d(TAG, "Stopping foreground service");
    }
}
