package com.kooo.evcam.camera;

import com.kooo.evcam.AppConfig;
import com.kooo.evcam.AppLog;
import com.kooo.evcam.StorageHelper;
import android.content.Context;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CameraMetadata;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.util.Range;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.util.Size;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.os.Build;
import android.view.Surface;
import android.view.TextureView;

import androidx.annotation.NonNull;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/**
 * 单个摄像头管理类
 */
public class SingleCamera {
    private static final String TAG = "SingleCamera";

    private final Context context;
    private final String cameraId;
    private TextureView textureView;
    private volatile boolean mainPreviewEnabled = true;
    private volatile boolean mainPreviewChanged = false;
    private CameraCallback callback;
    private String cameraPosition;  // 摄像头位置（front/back/left/right）
    private int customRotation = 0;  // 自定义旋转角度（仅用于自定义车型）

    private CameraManager cameraManager;
    private CameraDevice cameraDevice;
    private CameraCaptureSession captureSession;
    private HandlerThread backgroundThread;
    private Handler backgroundHandler;

    private Size previewSize;
    private Surface recordSurface;  // 录制Surface
    private int recordingFrameRate = 25;

    public void setRecordingFrameRate(int fps) {
        recordingFrameRate = Math.max(1, fps);
        lastRecordingSensorNs = maxRecordingSensorGapNs = recordingSensorGapsOver100Ms = 0;
    }
    private Surface mainFloatingSurface; // 主屏悬浮窗Surface
    private android.graphics.SurfaceTexture mainFloatingSurfaceTexture; // 主屏悬浮窗SurfaceTexture（用于设置buffer尺寸）
    private Surface secondaryDisplaySurface; // 副屏预览Surface
    private android.graphics.SurfaceTexture secondaryDisplaySurfaceTexture; // 副屏SurfaceTexture（用于设置buffer尺寸）
    private Surface fullscreenPreviewSurface; // 全屏预览Surface
    private android.graphics.SurfaceTexture fullscreenPreviewSurfaceTexture; // 全屏预览SurfaceTexture（用于设置buffer尺寸）
    // MJPEG 流编码器挂载点（独立 GL 管线读回）
    private Surface streamSurface;
    private Handler streamSurfaceHandler; // StreamGlEncoder 的渲染线程 Handler
    private android.graphics.SurfaceTexture streamSurfaceTexture; // 暂未使用，预留
    // T07: 模式 A 360 GL 按需预览挂载点（仅在模式 A 激活时有效）
    private Surface surroundPreviewSurface;
    private android.graphics.SurfaceTexture surroundPreviewSurfaceTexture;
    private OutputConfiguration activePreviewConfig; // 共享预览配置，用于动态 Surface 增减
    private Surface previewSurface;  // 预览Surface（缓存以避免重复创建）
    private SurfaceTexture previewSurfaceTexture; // 与 previewSurface 绑定的 SurfaceTexture
    private final java.util.Set<Surface> sessionConfiguredSurfaces = new java.util.LinkedHashSet<>();
    private final java.util.Set<Surface> sessionConfiguringSurfaces = new java.util.LinkedHashSet<>();
    private final java.util.List<Surface> pendingReleasePreviewSurfaces = new java.util.ArrayList<>();
    private Surface sessionPreviewSurface;
    private volatile boolean sessionPreviewInRepeating = false;
    private boolean sessionPreviewSurfaceDead = false;
    private Surface activePreviewPrimarySurface;
    private boolean activePreviewPrimaryAbandoned = false;
    private ImageReader imageReader;  // 用于拍照的ImageReader
    private boolean singleOutputMode = false;  // 单一输出模式（用于不支持多路输出的车机平台）
    
    private CaptureRequest.Builder currentRequestBuilder;  // 当前的请求构建器（用于实时更新参数）
    private CameraCharacteristics cameraCharacteristics;  // 摄像头特性（缓存）
    
    // 当前相机实际使用的参数（从 CaptureResult 读取）
    private int actualExposureCompensation = 0;
    private int actualAwbMode = CameraMetadata.CONTROL_AWB_MODE_AUTO;
    private int actualEdgeMode = CameraMetadata.EDGE_MODE_OFF;
    private int actualNoiseReductionMode = CameraMetadata.NOISE_REDUCTION_MODE_OFF;
    private int actualEffectMode = CameraMetadata.CONTROL_EFFECT_MODE_OFF;
    private int actualTonemapMode = CameraMetadata.TONEMAP_MODE_FAST;
    private boolean hasReadActualParams = false;  // 是否已读取过实际参数

    // 调试：帧捕获监控
    private long frameCount = 0;  // 总帧数
    private long lastFrameLogTime = 0;  // 上次输出帧计数的时间
    private long lastRecordingSensorNs;
    private long maxRecordingSensorGapNs;
    private long recordingSensorGapsOver100Ms;
    private static final long FRAME_LOG_INTERVAL_MS = 5000;  // 每5秒输出一次帧计数

    // 实时 FPS（1秒滚动窗口，供调试信息展示）
    private float currentFps = 0f;
    private long fpsWindowFrameCount = 0;
    private long fpsWindowStartTime = 0;

    private long lastFrameTimestampMs = 0;
    private volatile long lastPreviewFrameTimestampMs = 0L;
    private volatile long lastPreviewRenderedTimestampMs = 0L;
    private volatile long previewRepeatingEnabledAtMs = 0L;
    private long lastPreviewFreezeRecoveryMs = 0L;
    private int previewFreezeRecoveryCount = 0;
    static final long PREVIEW_FREEZE_TIMEOUT_MS = 3000L;
    static final long MIN_PREVIEW_FREEZE_RECOVERY_INTERVAL_MS = 3000L;
    static final int MAX_PREVIEW_FREEZE_RECOVERIES = 2;
    private long lastStallRecoveryMs = 0;
    private int stallRecoveryLevel = 0;
    private Runnable healthCheckRunnable;
    private static final long HEALTH_CHECK_INTERVAL_MS = 1000;
    private static final long STALL_TIMEOUT_MS = 2500;
    private static final long MIN_RECOVERY_INTERVAL_MS = 2000;

    private boolean shouldReconnect = false;  // 是否应该重连
    private int reconnectAttempts = 0;  // 重连尝试次数
    private static final int MAX_RECONNECT_ATTEMPTS = 90;  // 最大重连次数（90次 × 2秒 = 3分钟）
    private static final long RECONNECT_DELAY_MS = 2000;  // 重连延迟（毫秒）
    private long reconnectDelayFloorMs = 0;
    private Runnable reconnectRunnable;  // 重连任务
    private boolean isPausedByLifecycle = false;  // 是否因生命周期暂停（用于区分主动关闭和系统剥夺）
    private boolean isReconnecting = false;  // 是否正在重连中（防止多个重连任务同时运行）
    private volatile boolean isOpening = false;  // 是否正在打开中（防止并行触发时重复调用 openCamera）
    private volatile boolean deferSessionCreation = false;  // 延迟 Session 创建（与 Surface 并行打开相机时使用）
    private final Object reconnectLock = new Object();  // 重连锁
    private final Object lifecycleLock = new Object();
    private long lifecycleGeneration = 0L;
    private long activeOpenGeneration = 0L;
    private java.util.concurrent.ExecutorService lifecycleExecutor;
    private java.util.concurrent.Future<?> pendingLifecycleFuture;
    private boolean isPrimaryInstance = true;  // 是否是主实例（用于多实例共享同一个cameraId时，只有主实例负责重连）
    private boolean isConfiguring = false; // 新增：标记是否正在配置中
    private boolean isPendingReconfiguration = false; // 新增：标记是否有待处理的配置请求
    private boolean isSessionClosing = false; // 新增：标记 Session 是否正在关闭中
    private CameraCaptureSession closingSession = null; // 正在关闭中的旧会话，用于剔除过期 onClosed
    static final long DYNAMIC_REMOVE_DRAIN_DELAY_MS = 60L;
    static final long DYNAMIC_REMOVE_RETRY_DELAY_MS = 80L;
    private int configFailRetryCount = 0; // session 配置失败重试计数
    private int configExhaustedReopenCount = 0; // session 重试耗尽后 forceReopen 次数上限保护
    private static final int MAX_CONFIG_FAIL_RETRIES = 3; // 最大重试次数
    private final Object sessionLock = new Object(); // 新增：用于同步 Session 操作

    private void resetSessionFlagsLocked() {
        synchronized (sessionLock) {
            isConfiguring = false;
            isSessionClosing = false;
            closingSession = null;
            isPendingReconfiguration = false;
        }
    }

    private void resetSessionTrackingStateLocked() {
        sessionConfiguredSurfaces.clear();
        sessionConfiguringSurfaces.clear();
        sessionPreviewSurface = null;
        sessionPreviewInRepeating = false;
        previewRepeatingEnabledAtMs = 0L;
        previewFreezeRecoveryCount = 0;
        sessionPreviewSurfaceDead = false;
        activePreviewPrimarySurface = null;
        activePreviewPrimaryAbandoned = false;
        activePreviewConfig = null;
        currentRequestBuilder = null;
    }

    Surface createPreviewSurfaceFromTexture(SurfaceTexture surfaceTexture) {
        return new Surface(surfaceTexture);
    }

    private Surface detachPreviewSurfaceLocked() {
        final Surface old = this.previewSurface;
        this.previewSurface = null;
        this.previewSurfaceTexture = null;
        if (old == null) {
            return null;
        }
        if (old == sessionPreviewSurface) {
            sessionPreviewSurfaceDead = true;
        }
        if (old == activePreviewPrimarySurface) {
            activePreviewPrimaryAbandoned = true;
        }
        boolean heldBySession = (captureSession != null && sessionConfiguredSurfaces.contains(old))
                || (isConfiguring && sessionConfiguringSurfaces.contains(old));
        if (heldBySession) {
            if (!pendingReleasePreviewSurfaces.contains(old)) {
                pendingReleasePreviewSurfaces.add(old);
            }
            return null;
        }
        return old;
    }

    private void releasePendingPreviewSurfaces() {
        final java.util.List<Surface> toRelease;
        synchronized (sessionLock) {
            if (pendingReleasePreviewSurfaces.isEmpty()) {
                return;
            }
            toRelease = new java.util.ArrayList<>(pendingReleasePreviewSurfaces);
            pendingReleasePreviewSurfaces.clear();
        }
        for (Surface surface : toRelease) {
            if (surface != null) {
                try {
                    surface.release();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private void cleanupSessionStateBeforeDeviceReset() {
        stopHealthMonitor();
        if (backgroundHandler != null) {
            backgroundHandler.removeCallbacks(recreateSessionRunnable);
            backgroundHandler.removeCallbacks(sessionCloseFallbackRunnable);
            backgroundHandler.removeCallbacks(recordingRepeatingSyncRunnable);
            backgroundHandler.removeCallbacks(dynamicPreviewAttachRunnable);
        }
        final CameraCaptureSession sessionToClose;
        synchronized (sessionLock) {
            sessionToClose = captureSession;
            captureSession = null;
            resetSessionTrackingStateLocked();
            isConfiguring = false;
            isSessionClosing = false;
            closingSession = null;
            isPendingReconfiguration = false;
        }
        if (sessionToClose != null) {
            try {
                sessionToClose.close();
            } catch (Exception e) {
                AppLog.d(TAG, "Camera " + cameraId + " ignored exception during session close: " + e.getMessage());
            }
        }
        releasePendingPreviewSurfaces();
    }

    // 相机打开后的一次性回调（用于副屏等待相机就绪后立即绑定 Surface）
    private final java.util.List<Runnable> onCameraOpenedCallbacks = new java.util.ArrayList<>();

    public SingleCamera(Context context, String cameraId, TextureView textureView) {
        this(context, cameraId, textureView,
                context != null ? (CameraManager) context.getSystemService(Context.CAMERA_SERVICE) : null);
    }

    SingleCamera(Context context, String cameraId, TextureView textureView, CameraManager cameraManager) {
        this.context = context;
        this.cameraId = cameraId;
        this.textureView = textureView;
        this.cameraManager = cameraManager;
    }

    private java.util.concurrent.ExecutorService getLifecycleExecutor() {
        synchronized (lifecycleLock) {
            if (lifecycleExecutor == null || lifecycleExecutor.isShutdown()) {
                lifecycleExecutor = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                    Thread t = new Thread(r, "CamLifecycle-" + cameraId);
                    t.setDaemon(true);
                    return t;
                });
            }
            return lifecycleExecutor;
        }
    }

    private boolean isOpenGenerationActive(long openGen) {
        synchronized (lifecycleLock) {
            return openGen != 0L && lifecycleGeneration == openGen && activeOpenGeneration == openGen;
        }
    }

    private long currentOpenGeneration() {
        synchronized (lifecycleLock) {
            return activeOpenGeneration;
        }
    }

    private boolean isGenerationCurrent(long gen) {
        synchronized (lifecycleLock) {
            return lifecycleGeneration == gen;
        }
    }

    void attachLifecycleStateForTest(CameraDevice device, CameraCaptureSession session, HandlerThread thread) {
        synchronized (reconnectLock) {
            synchronized (lifecycleLock) {
                long gen = ++lifecycleGeneration;
                activeOpenGeneration = gen;
            }
            this.cameraDevice = device;
            this.captureSession = session;
            this.backgroundThread = thread;
            this.backgroundHandler = null;
        }
    }

    void triggerOnOpenedForTest(CameraDevice device) {
        long gen = currentOpenGeneration();
        buildStateCallback(gen).onOpened(device);
    }

    void triggerOnDisconnectedForTest(CameraDevice device) {
        long gen = currentOpenGeneration();
        buildStateCallback(gen).onDisconnected(device);
    }

    void setSessionFlagsForTest(boolean configuring, boolean closing) {
        synchronized (sessionLock) {
            this.isConfiguring = configuring;
            this.isSessionClosing = closing;
            if (!closing) {
                this.closingSession = null;
            }
        }
    }

    void setClosingSessionForTest(CameraCaptureSession session) {
        synchronized (sessionLock) {
            this.closingSession = session;
            this.isSessionClosing = (session != null);
        }
    }

    void setBackgroundHandlerForTest(Handler handler) {
        this.backgroundHandler = handler;
    }

    void setConfiguringSurfacesForTest(Surface... surfaces) {
        synchronized (sessionLock) {
            this.isConfiguring = true;
            this.sessionConfiguringSurfaces.clear();
            if (surfaces != null) {
                for (Surface s : surfaces) {
                    if (s != null) {
                        this.sessionConfiguringSurfaces.add(s);
                    }
                }
            }
        }
    }

    boolean isPendingReconfigurationForTest() {
        synchronized (sessionLock) {
            return isPendingReconfiguration;
        }
    }

    void triggerCreateCameraPreviewSessionForTest() {
        createCameraPreviewSession();
    }

    boolean triggerSessionClosedForTest(CameraCaptureSession session) {
        return handleActiveSessionClosed(session);
    }

    void triggerSessionCloseFallbackForTest() {
        createCameraPreviewSessionIfClosePending();
    }

    boolean isConfiguringOrClosingForTest() {
        synchronized (sessionLock) {
            return isConfiguring || isSessionClosing;
        }
    }

    void attachRecordingSessionStateForTest(
            CameraDevice device,
            CameraCaptureSession session,
            OutputConfiguration sharedPreviewConfig,
            Surface previewSurface,
            SurfaceTexture previewTexture,
            Surface primaryPreviewSurface,
            boolean previewInRepeating,
            Surface... configuredSurfaces) {
        synchronized (reconnectLock) {
            synchronized (lifecycleLock) {
                long gen = ++lifecycleGeneration;
                activeOpenGeneration = gen;
            }
            this.cameraDevice = device;
            this.backgroundHandler = null;
            synchronized (sessionLock) {
                this.captureSession = session;
                this.activePreviewConfig = sharedPreviewConfig;
                this.previewSurface = previewSurface;
                this.previewSurfaceTexture = previewTexture;
                this.sessionPreviewSurface = previewSurface;
                this.sessionPreviewInRepeating = previewInRepeating;
                this.sessionPreviewSurfaceDead = false;
                this.activePreviewPrimarySurface = primaryPreviewSurface;
                this.activePreviewPrimaryAbandoned = false;
                this.sessionConfiguredSurfaces.clear();
                this.sessionConfiguringSurfaces.clear();
                if (configuredSurfaces != null) {
                    for (Surface s : configuredSurfaces) {
                        if (s != null) {
                            this.sessionConfiguredSurfaces.add(s);
                        }
                    }
                }
                this.isConfiguring = false;
                this.isSessionClosing = false;
                this.closingSession = null;
                this.isPendingReconfiguration = false;
            }
        }
    }

    boolean isSessionPreviewInRepeatingForTest() {
        return sessionPreviewInRepeating;
    }

    boolean isSessionPreviewSurfaceDeadForTest() {
        synchronized (sessionLock) {
            return sessionPreviewSurfaceDead;
        }
    }

    boolean isActivePreviewPrimaryAbandonedForTest() {
        synchronized (sessionLock) {
            return activePreviewPrimaryAbandoned;
        }
    }

    int getPendingReleasePreviewSurfaceCountForTest() {
        synchronized (sessionLock) {
            return pendingReleasePreviewSurfaces.size();
        }
    }

    void setPreviewSizeForTest(Size size) {
        this.previewSize = size;
    }

    void setPreviewFreezeStateForTest(long enabledAtMs, long lastRenderedMs) {
        this.previewRepeatingEnabledAtMs = enabledAtMs;
        this.lastPreviewRenderedTimestampMs = lastRenderedMs;
    }

    int getPreviewFreezeRecoveryCountForTest() {
        return previewFreezeRecoveryCount;
    }

    public void onPreviewSurfaceFrameRendered(SurfaceTexture updatedTexture) {
        if (updatedTexture == null) {
            return;
        }
        SurfaceTexture activeSt = this.previewSurfaceTexture;
        if (activeSt != null && activeSt != updatedTexture) {
            return;
        }
        if (activeSt == null) {
            TextureView tv = this.textureView;
            if (tv == null || !tv.isAvailable() || tv.getSurfaceTexture() != updatedTexture) {
                return;
            }
        }
        lastPreviewRenderedTimestampMs = System.currentTimeMillis();
        previewFreezeRecoveryCount = 0;
    }

    private void syncPreviewSurfaceTextureBufferSize() {
        Size size = this.previewSize;
        if (size == null) {
            return;
        }
        SurfaceTexture st = this.previewSurfaceTexture;
        if (st == null) {
            TextureView tv = this.textureView;
            if (tv != null && tv.isAvailable()) {
                st = tv.getSurfaceTexture();
            }
        }
        if (st != null) {
            try {
                st.setDefaultBufferSize(size.getWidth(), size.getHeight());
            } catch (Exception ignored) {
            }
        }
    }

    void triggerOnCaptureCompletedForTest(CameraCaptureSession session, CaptureRequest request, TotalCaptureResult result) {
        activeCaptureCallback.onCaptureCompleted(session, request, result);
    }

    public boolean hasActiveCaptureSession() {
        return captureSession != null;
    }

    public boolean hasActiveRecordSurface() {
        return isValidSurface(recordSurface);
    }

    public boolean isOpeningOrReconnecting() {
        return isOpening || isReconnecting;
    }

    public void setCallback(CameraCallback callback) {
        this.callback = callback;
    }

    public void setCameraPosition(String position) {
        this.cameraPosition = position;

        if (textureView != null) {
            applyMirrorTransform();
        }
    }

    public int getCustomRotation() {
        return customRotation;
    }

    public void setTextureView(TextureView textureView) {
        if (this.textureView == textureView) {
            if (textureView != null && textureView.isAvailable()) {
                SurfaceTexture currentSt = textureView.getSurfaceTexture();
                if (currentSt != null && previewSurface != null && previewSurfaceTexture != currentSt) {
                    clearPreviewSurface();
                }
                applyPreviewTransformIfUnmanaged();
            }
            return;
        }
        this.textureView = textureView;
        clearPreviewSurface();
        if (this.textureView != null) {
            applyPreviewTransformIfUnmanaged();
        }
    }

    public void clearPreviewSurface() {
        final Surface immediateRelease;
        synchronized (sessionLock) {
            immediateRelease = detachPreviewSurfaceLocked();
        }
        if (immediateRelease != null) {
            try {
                immediateRelease.release();
            } catch (Exception ignored) {
            }
        }
    }

    /** 主界面不可见时停用预览；录像、补盲及远程输出独立保留。 */
    public void setMainPreviewEnabled(boolean enabled) {
        if (mainPreviewEnabled == enabled) return;
        mainPreviewEnabled = enabled;
        handleMainPreviewStateChange();
    }

    /** 仅当 TextureView / Surface 状态变化时同步主预览输出（不重复触发整路重建）。 */
    public void syncMainPreviewOutput() {
        handleMainPreviewStateChange();
    }

    public void onPreviewTextureDestroyed() {
        onPreviewTextureDestroyed(null);
    }

    public void onPreviewTextureDestroyed(SurfaceTexture destroyedSurfaceTexture) {
        if (destroyedSurfaceTexture != null) {
            SurfaceTexture activeSt = this.previewSurfaceTexture;
            if (activeSt != null && activeSt != destroyedSurfaceTexture) {
                AppLog.d(TAG, "Camera " + cameraId + " ignoring stale onPreviewTextureDestroyed");
                return;
            }
            TextureView tv = this.textureView;
            if (activeSt == null && tv != null && tv.isAvailable()
                    && tv.getSurfaceTexture() != null
                    && tv.getSurfaceTexture() != destroyedSurfaceTexture) {
                AppLog.d(TAG, "Camera " + cameraId + " ignoring stale onPreviewTextureDestroyed (new TextureView surface)");
                return;
            }
        }
        if (backgroundHandler != null) {
            backgroundHandler.removeCallbacks(recordingRepeatingSyncRunnable);
            backgroundHandler.removeCallbacks(dynamicPreviewAttachRunnable);
        }
        final RecordingPreviewSessionPolicy.SessionSnapshot snapshot = buildSessionSnapshot();
        final RecordingPreviewSessionPolicy.PreviewAction action =
                RecordingPreviewSessionPolicy.decideOnPreviewTextureDestroyed(snapshot);

        this.textureView = null;
        clearPreviewSurface();

        switch (action) {
            case CLOSE_CAMERA:
                closeIfUnused();
                break;
            case UPDATE_REPEATING_TARGETS:
                if (!applyActiveRepeatingTargets("preview-texture-destroyed")) {
                    AppLog.w(TAG, "Camera " + cameraId + " repeating sync on texture destroy failed, rebuilding session");
                    if (!closeIfUnused()) {
                        recreateSession(true);
                    }
                }
                break;
            case RECREATE_SESSION:
                stopRepeatingNow();
                if (!closeIfUnused()) {
                    recreateSession();
                }
                break;
            case NO_OP:
            default:
                break;
        }
    }

    private RecordingPreviewSessionPolicy.SessionSnapshot buildSessionSnapshot() {
        final TextureView tv = this.textureView;
        final Surface rec = this.recordSurface;
        final Surface mainFloat = this.mainFloatingSurface;
        final Surface secDisplay = this.secondaryDisplaySurface;
        final Surface fullScreen = this.fullscreenPreviewSurface;
        final Surface stream = this.streamSurface;
        final Surface surround = this.surroundPreviewSurface;

        final boolean cameraConnected = this.cameraDevice != null;
        final boolean hasActiveRecordSurface = isValidSurface(rec);
        final boolean hasAvailableTexture = tv != null && tv.isAvailable();
        final SurfaceTexture currentSt = hasAvailableTexture ? tv.getSurfaceTexture() : null;
        final boolean hasOtherOutput = isValidSurface(mainFloat)
                || isValidSurface(secDisplay)
                || isValidSurface(fullScreen)
                || isValidSurface(stream)
                || isValidSurface(surround);

        synchronized (sessionLock) {
            final boolean hasActiveSession = this.captureSession != null;
            final boolean sessionBusy = this.isConfiguring || this.isSessionClosing;
            final boolean recordConfigured = hasActiveSession
                    && hasActiveRecordSurface
                    && this.sessionConfiguredSurfaces.contains(rec);
            final boolean configuredPreviewMatches = this.sessionPreviewSurface != null
                    && !this.sessionPreviewSurfaceDead
                    && this.previewSurface == this.sessionPreviewSurface
                    && isValidSurface(this.sessionPreviewSurface)
                    && currentSt != null
                    && this.previewSurfaceTexture == currentSt
                    && this.sessionConfiguredSurfaces.contains(this.sessionPreviewSurface);
            final boolean configuringPreviewMatches = this.isConfiguring
                    && this.previewSurface != null
                    && isValidSurface(this.previewSurface)
                    && currentSt != null
                    && this.previewSurfaceTexture == currentSt
                    && this.sessionConfiguringSurfaces.contains(this.previewSurface);
            final boolean previewMatches = configuredPreviewMatches || configuringPreviewMatches;
            final boolean healthySharedConfig = this.activePreviewConfig != null
                    && !this.sessionPreviewSurfaceDead
                    && !this.activePreviewPrimaryAbandoned;
            return new RecordingPreviewSessionPolicy.SessionSnapshot(
                    cameraConnected,
                    hasActiveSession,
                    sessionBusy,
                    hasActiveRecordSurface,
                    recordConfigured,
                    this.singleOutputMode,
                    this.mainPreviewEnabled,
                    hasAvailableTexture,
                    previewMatches,
                    this.sessionPreviewInRepeating,
                    healthySharedConfig,
                    hasOtherOutput
            );
        }
    }

    private void handleMainPreviewStateChange() {
        final RecordingPreviewSessionPolicy.SessionSnapshot snapshot = buildSessionSnapshot();
        final RecordingPreviewSessionPolicy.PreviewAction action =
                RecordingPreviewSessionPolicy.decideOnMainPreviewChanged(snapshot);
        switch (action) {
            case CLOSE_CAMERA:
                mainPreviewChanged = false;
                closeIfUnused();
                break;
            case OPEN_CAMERA:
                mainPreviewChanged = false;
                openCamera();
                break;
            case UPDATE_REPEATING_TARGETS:
                mainPreviewChanged = false;
                if (backgroundHandler != null) {
                    backgroundHandler.removeCallbacks(recordingRepeatingSyncRunnable);
                    backgroundHandler.removeCallbacks(dynamicPreviewAttachRunnable);
                    backgroundHandler.post(recordingRepeatingSyncRunnable);
                } else {
                    syncRecordingRepeatingTargets();
                }
                break;
            case DYNAMIC_ADD_PREVIEW_OR_RECREATE:
                mainPreviewChanged = false;
                if (backgroundHandler != null) {
                    backgroundHandler.removeCallbacks(recordingRepeatingSyncRunnable);
                    backgroundHandler.removeCallbacks(dynamicPreviewAttachRunnable);
                    backgroundHandler.post(dynamicPreviewAttachRunnable);
                } else {
                    attachMainPreviewSurfaceDynamically();
                }
                break;
            case RECREATE_SESSION:
                mainPreviewChanged = true;
                if (!closeIfUnused()) {
                    recreateSession();
                }
                break;
            case NO_OP:
            default:
                mainPreviewChanged = false;
                if (backgroundHandler != null) {
                    backgroundHandler.removeCallbacks(recordingRepeatingSyncRunnable);
                    backgroundHandler.removeCallbacks(dynamicPreviewAttachRunnable);
                }
                break;
        }
    }

    private void syncRecordingRepeatingTargets() {
        final RecordingPreviewSessionPolicy.SessionSnapshot snapshot = buildSessionSnapshot();
        if (!snapshot.cameraConnected) {
            return;
        }
        if (!snapshot.hasActiveSession) {
            if (!closeIfUnused()) {
                createCameraPreviewSession();
            }
            return;
        }
        if (snapshot.sessionBusy) {
            return;
        }
        if (!applyActiveRepeatingTargets("main-preview-sync")) {
            if (!closeIfUnused()) {
                createCameraPreviewSession();
            }
        }
    }

    private void attachMainPreviewSurfaceDynamically() {
        final TextureView tv = this.textureView;
        if (!mainPreviewEnabled || tv == null || !tv.isAvailable()) {
            return;
        }
        final SurfaceTexture st = tv.getSurfaceTexture();
        if (st == null) {
            return;
        }
        if (previewSize != null) {
            try {
                st.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
            } catch (Exception ignored) {
            }
        }
        applyPreviewTransformIfUnmanaged();

        final Surface candidate;
        final Surface oldImmediate;
        synchronized (sessionLock) {
            if (previewSurface == null || !previewSurface.isValid() || previewSurfaceTexture != st) {
                oldImmediate = detachPreviewSurfaceLocked();
                previewSurface = createPreviewSurfaceFromTexture(st);
                previewSurfaceTexture = st;
            } else {
                oldImmediate = null;
            }
            candidate = previewSurface;
        }
        if (oldImmediate != null) {
            try {
                oldImmediate.release();
            } catch (Exception ignored) {
            }
        }
        if (!isValidSurface(candidate)) {
            return;
        }
        if (!tryDynamicSurfaceAdd(candidate, "main-preview")) {
            AppLog.d(TAG, "Camera " + cameraId + " dynamic main preview add failed, rebuilding session");
            if (!closeIfUnused()) {
                createCameraPreviewSession();
            }
        }
    }

    public boolean isMainPreviewEnabled() {
        return mainPreviewEnabled;
    }

    public boolean hasValidPreviewSurface() {
        return isValidSurface(previewSurface);
    }

    public boolean hasActiveOutputs() {
        return (mainPreviewEnabled && textureView != null && textureView.isAvailable())
                || isValidSurface(recordSurface)
                || isValidSurface(mainFloatingSurface)
                || isValidSurface(secondaryDisplaySurface)
                || isValidSurface(fullscreenPreviewSurface)
                || isValidSurface(streamSurface)
                || isValidSurface(surroundPreviewSurface);
    }

    private static boolean isValidSurface(Surface surface) {
        return surface != null && surface.isValid();
    }

    public boolean closeIfUnused() {
        if (hasActiveOutputs()) return false;
        if (cameraDevice != null || isOpening || backgroundThread != null) {
            closeCamera();
        }
        return true;
    }

    /**
     * 设置自定义旋转角度（仅用于自定义车型）
     * @param rotation 旋转角度（0/90/180/270）
     */
    public void setCustomRotation(int rotation) {
        this.customRotation = rotation;
        AppLog.d(TAG, "Camera " + cameraId + " (" + cameraPosition + ") custom rotation set to " + rotation + "°");

        // 如果TextureView已经可用，立即应用旋转
        if (textureView != null && textureView.isAvailable()) {
            applyCustomRotation();
        }
    }

    /**
     * 设置是否为主实例（用于多实例共享同一个cameraId时）
     * 只有主实例负责打开摄像头和重连，从属实例只负责显示
     */
    public void setPrimaryInstance(boolean isPrimary) {
        this.isPrimaryInstance = isPrimary;
        if (!isPrimary) {
            // 从属实例不需要重连
            synchronized (reconnectLock) {
                shouldReconnect = false;
            }
        }
        AppLog.d(TAG, "Camera " + cameraId + " (" + cameraPosition + ") set as " + (isPrimary ? "PRIMARY" : "SECONDARY") + " instance");
    }

    /**
     * 检查是否是主实例
     */
    public boolean isPrimaryInstance() {
        return isPrimaryInstance;
    }

    /**
     * 应用镜像及旋转变换到 TextureView（由物理镜像 + 输出镜像策略驱动，不再硬编码 back）
     */
    private void applyMirrorTransform() {
        applyPreviewTransformIfUnmanaged();
    }

    public void applyPreviewTransformIfUnmanaged() {
        if (textureView == null) {
            return;
        }
        if (Boolean.TRUE.equals(textureView.getTag(com.kooo.evcam.R.id.tag_main_preview_matrix_managed))) {
            return;
        }
        textureView.post(() -> {
            if (textureView == null
                    || Boolean.TRUE.equals(textureView.getTag(com.kooo.evcam.R.id.tag_main_preview_matrix_managed))) {
                return;
            }
            int width = textureView.getWidth();
            int height = textureView.getHeight();
            if (width <= 0 || height <= 0) {
                return;
            }
            com.kooo.evcam.blindspot.CameraMirrorPolicy.ResolvedMirror mirror =
                    com.kooo.evcam.blindspot.CameraMirrorPolicy.resolve(
                            new AppConfig(context),
                            com.kooo.evcam.blindspot.MirrorTarget.MAIN_PREVIEW,
                            cameraPosition
                    );
            android.graphics.Matrix matrix = com.kooo.evcam.ui.PreviewTransformHelper.buildMatrix(
                    width, height, customRotation, 1f, 1f, 0f, 0f, mirror);
            textureView.setTransform(matrix);
        });
    }

    /**
     * 应用自定义旋转角度（仅用于自定义车型）
     */
    private void applyCustomRotation() {
        applyPreviewTransformIfUnmanaged();
    }

    public String getCameraId() {
        return cameraId;
    }

    /**
     * 摄像头硬件是否已打开
     */
    public boolean isCameraOpened() {
        return cameraDevice != null;
    }

    /**
     * 注册一次性回调：相机打开后立即执行（在 createCameraPreviewSession 之前）。
     * 如果相机已经打开，立即执行。
     */
    public void addOnCameraOpenedCallback(Runnable callback) {
        if (cameraDevice != null) {
            callback.run();
            return;
        }
        synchronized (onCameraOpenedCallbacks) {
            onCameraOpenedCallbacks.add(callback);
        }
    }

    private void fireOnCameraOpenedCallbacks() {
        java.util.List<Runnable> copy;
        synchronized (onCameraOpenedCallbacks) {
            if (onCameraOpenedCallbacks.isEmpty()) return;
            copy = new java.util.ArrayList<>(onCameraOpenedCallbacks);
            onCameraOpenedCallbacks.clear();
        }
        for (Runnable cb : copy) {
            try {
                cb.run();
            } catch (Exception e) {
                AppLog.e(TAG, "Camera " + cameraId + " onCameraOpened callback error: " + e.getMessage());
            }
        }
    }

    /**
     * 获取预览分辨率
     */
    public Size getPreviewSize() {
        return previewSize;
    }

    public boolean isSecondaryDisplaySurfaceBound(Surface surface) {
        return surface != null && secondaryDisplaySurface == surface && secondaryDisplaySurface.isValid();
    }

    /**
     * 设置单一输出模式（用于不支持多路输出的车机平台，如 L6/L7）
     * 在此模式下，录制时只使用 MediaRecorder Surface，不使用 TextureView Surface
     * 这会导致录制期间预览冻结，但能确保录制正常工作
     */
    public void setSingleOutputMode(boolean enabled) {
        this.singleOutputMode = enabled;
        AppLog.d(TAG, "Camera " + cameraId + " single output mode: " + (enabled ? "ENABLED" : "DISABLED"));
    }

    /**
     * 检查是否启用了单一输出模式
     */
    public boolean isSingleOutputMode() {
        return singleOutputMode;
    }

    // 当前录制模式（用于调试模式区分）
    private boolean isCodecRecording = false;
    private boolean recordingPreviewTemplate;

    /**
     * 设置录制Surface
     */
    public void setRecordSurface(Surface surface) {
        this.recordSurface = surface;
        if (surface != null) {
            AppLog.d(TAG, "Record surface set for camera " + cameraId + ": " + surface + ", isValid=" + surface.isValid());
        } else {
            AppLog.w(TAG, "Record surface set to NULL for camera " + cameraId);
        }
    }

    /**
     * 设置录制Surface（带模式标识）
     * @param surface 录制Surface
     * @param isCodec true 表示 Codec 模式，false 表示 MediaRecorder 模式
     */
    public void setRecordSurface(Surface surface, boolean isCodec) {
        if (this.recordSurface != surface) recordingPreviewTemplate=false;
        this.recordSurface = surface;
        this.isCodecRecording = isCodec;
        if (surface != null) {
            AppLog.d(TAG, "Record surface set for camera " + cameraId + ": " + surface + 
                    ", isValid=" + surface.isValid() + ", mode=" + (isCodec ? "Codec" : "MediaRecorder"));
        } else {
            AppLog.w(TAG, "Record surface set to NULL for camera " + cameraId);
        }
    }

    /**
     * 设置主屏悬浮窗Surface
     */
    public void setMainFloatingSurface(Surface surface) {
        setMainFloatingSurface(surface, null);
    }

    /**
     * 设置主屏悬浮窗Surface（带SurfaceTexture引用，用于在创建Session时统一设置buffer尺寸）
     */
    public void setMainFloatingSurface(Surface surface, android.graphics.SurfaceTexture surfaceTexture) {
        this.mainFloatingSurface = surface;
        this.mainFloatingSurfaceTexture = surfaceTexture;
        // 释放 native window 连接，确保新摄像头的 FisheyeCorrector 能成功连接

        if (surface != null) {
            AppLog.d(TAG, "Main floating surface set for camera " + cameraId + ": " + surface + ", isValid=" + surface.isValid());
        } else {
            AppLog.d(TAG, "Main floating surface cleared for camera " + cameraId);
        }
    }

    /**
     * 设置副屏显示Surface
     */
    public void setSecondaryDisplaySurface(Surface surface) {
        setSecondaryDisplaySurface(surface, null);
    }

    /**
     * 设置副屏显示Surface（带SurfaceTexture引用，用于在创建Session时统一设置buffer尺寸）
     */
    public void setSecondaryDisplaySurface(Surface surface, android.graphics.SurfaceTexture surfaceTexture) {
        this.secondaryDisplaySurface = surface;
        this.secondaryDisplaySurfaceTexture = surfaceTexture;
        // 释放 native window 连接，确保新摄像头的 FisheyeCorrector 能成功连接

        if (surface != null) {
            AppLog.d(TAG, "Secondary display surface set for camera " + cameraId + ": " + surface + ", isValid=" + surface.isValid());
        } else {
            AppLog.d(TAG, "Secondary display surface cleared for camera " + cameraId);
        }
    }

    /**
     * 设置副屏预览Surface (保留兼容性)
     * @param surface 副屏预览Surface
     * @deprecated 请使用 setMainFloatingSurface 或 setSecondaryDisplaySurface
     */
    @Deprecated
    public void setSecondarySurface(Surface surface) {
        setSecondaryDisplaySurface(surface);
    }

    /**
     * 设置 MJPEG 流编码器 Surface（独立 GL 管线读回）。
     * <p>
     * 与副屏/主屏悬浮窗不同，这路 Surface 来自 {@link com.kooo.evcam.stream.StreamGlEncoder}，
     * 它内部自带 EGL context + OES 纹理 + 鱼眼/cover/pan shader + PBO 异步读回，
     * 把 Camera2 输出读回为 RGBA 后编码成 JPEG 推 MJPEG HTTP 流。
     * <p>
     * 调用此方法会把 streamSurface 加入当前预览 session（或重建 session 时自动包含）。
     * 传 null 解绑。
     *
     * @param surface  StreamGlEncoder 的 intermediate Surface，null 表示移除
     * @param handler  StreamGlEncoder 的渲染线程 Handler（用于 SurfaceTexture 回调），
     *                 可为 null（仅当 surface 为 null 时）
     */
    public void setStreamSurface(Surface surface, Handler handler) {
        boolean changed = (streamSurface != null) != (surface != null)
                || (streamSurface != null && !streamSurface.equals(surface));
        this.streamSurface = surface;
        this.streamSurfaceHandler = handler;
        if (surface != null) {
            AppLog.d(TAG, "Camera " + cameraId + " stream surface set: " + surface
                    + ", isValid=" + surface.isValid());
            // Main preview and daily front recording may both be disabled.
            // A HUD stream is an independent demand for this camera.
            if (surface.isValid() && !isConnected()) openCamera();
            addStreamSurfaceToSession();
        } else {
            AppLog.d(TAG, "Camera " + cameraId + " stream surface cleared");
            // 重建 session 时不会再包含 streamSurface（字段已清空）
            if (streamSurfaceTexture != null) {
                streamSurfaceTexture = null;
            }
            if (changed && !closeIfUnused()) recreateSession();
        }
    }

    public boolean isStreamSurfaceBound() {
        return streamSurface != null && streamSurface.isValid();
    }

    /**
     * T07: 按需绑定或解绑模式 A 360 OES 预览 Surface。
     * 挂载时优先复用 OutputConfiguration.enableSurfaceSharing() 动态加入当前会话，不打断正在进行的录制；
     * 解绑时先停推帧再动态移除，确保退出模式 A 零残留且不触发 Surface abandoned。
     */
    public void setSurroundPreviewSurface(Surface surface, android.graphics.SurfaceTexture surfaceTexture) {
        setSurroundPreviewSurface(surface, surfaceTexture, false);
    }

    public void setSurroundPreviewSurface(Surface surface,
                                          android.graphics.SurfaceTexture surfaceTexture,
                                          boolean disableMainPreview) {
        final Surface oldSurface = this.surroundPreviewSurface;
        boolean changed = (oldSurface != null) != (surface != null)
                || (oldSurface != null && !oldSurface.equals(surface));
        this.surroundPreviewSurface = surface;
        this.surroundPreviewSurfaceTexture = surfaceTexture;

        if (surface != null) {
            if (!surface.isValid()) {
                AppLog.w(TAG, "Camera " + cameraId + " surround preview surface invalid");
                return;
            }
            boolean disabledMainNow = false;
            if (disableMainPreview && mainPreviewEnabled) {
                mainPreviewEnabled = false;
                disabledMainNow = true;
            }
            if (surfaceTexture != null && previewSize != null) {
                try {
                    surfaceTexture.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
                } catch (Exception ignored) {
                }
            }
            final boolean alreadyConfigured;
            final boolean alreadyInFlightForSameSurface;
            synchronized (sessionLock) {
                alreadyConfigured = captureSession != null
                        && (sessionConfiguredSurfaces.contains(surface)
                        || (activePreviewConfig != null
                        && activePreviewConfig.getSurfaces() != null
                        && activePreviewConfig.getSurfaces().contains(surface)));
                boolean configuringThisSurface = isConfiguring && sessionConfiguringSurfaces.contains(surface);
                boolean alreadyPendingSameSurface = !changed
                        && (isSessionClosing || (isConfiguring && isPendingReconfiguration));
                alreadyInFlightForSameSurface = configuringThisSurface || alreadyPendingSameSurface;
            }
            final RecordingPreviewSessionPolicy.SessionSnapshot snapshot = buildSessionSnapshot();
            final RecordingPreviewSessionPolicy.PreviewAction action =
                    RecordingPreviewSessionPolicy.decideOnSurroundSurfaceAdded(
                            snapshot, alreadyConfigured, alreadyInFlightForSameSurface, disabledMainNow);
            AppLog.d(TAG, "Camera " + cameraId + " surround preview surface set: " + surface
                    + (disabledMainNow ? " (mainPreview disabled atomically)" : "")
                    + ", action=" + action);
            switch (action) {
                case OPEN_CAMERA:
                    mainPreviewChanged = false;
                    openCamera();
                    break;
                case NO_OP:
                    mainPreviewChanged = false;
                    break;
                case UPDATE_REPEATING_TARGETS:
                    mainPreviewChanged = false;
                    if (backgroundHandler != null) {
                        backgroundHandler.removeCallbacks(recreateSessionRunnable);
                        backgroundHandler.removeCallbacks(recordingRepeatingSyncRunnable);
                        backgroundHandler.post(recordingRepeatingSyncRunnable);
                    } else {
                        syncRecordingRepeatingTargets();
                    }
                    break;
                case DYNAMIC_ADD_PREVIEW_OR_RECREATE:
                    mainPreviewChanged = false;
                    Runnable addAction = () -> {
                        if (surroundPreviewSurface == surface && surface.isValid()) {
                            if (!tryDynamicSurfaceAdd(surface, "surround")) {
                                AppLog.d(TAG, "Camera " + cameraId + " surround dynamic add failed, rebuild session");
                                if (!closeIfUnused()) {
                                    createCameraPreviewSession();
                                }
                            }
                        }
                    };
                    if (backgroundHandler != null) {
                        backgroundHandler.removeCallbacks(recreateSessionRunnable);
                        backgroundHandler.removeCallbacks(recordingRepeatingSyncRunnable);
                        backgroundHandler.post(addAction);
                    } else {
                        addAction.run();
                    }
                    break;
                case RECREATE_SESSION:
                default:
                    if (disabledMainNow) {
                        mainPreviewChanged = true;
                    }
                    recreateSession(true);
                    break;
            }
        } else {
            AppLog.d(TAG, "Camera " + cameraId + " surround preview surface cleared");
            if (changed && oldSurface != null) {
                final boolean oldSurfaceWasPrimary;
                synchronized (sessionLock) {
                    oldSurfaceWasPrimary = (oldSurface == activePreviewPrimarySurface);
                }
                final RecordingPreviewSessionPolicy.SessionSnapshot snapshot = buildSessionSnapshot();
                final RecordingPreviewSessionPolicy.SurroundClearAction action =
                        RecordingPreviewSessionPolicy.decideOnSurroundSurfaceCleared(snapshot, oldSurfaceWasPrimary);
                switch (action) {
                    case CLOSE_CAMERA:
                        stopRepeatingNow();
                        closeIfUnused();
                        break;
                    case NO_OP:
                        break;
                    case UPDATE_REPEATING_TARGETS:
                        synchronized (sessionLock) {
                            if (oldSurfaceWasPrimary) {
                                activePreviewPrimaryAbandoned = true;
                            }
                        }
                        Runnable detachPrimaryAction = () -> {
                            if (!applyActiveRepeatingTargets("surround-clear-primary")) {
                                if (!closeIfUnused()) {
                                    createCameraPreviewSession();
                                }
                            } else {
                                closeIfUnused();
                            }
                        };
                        if (backgroundHandler != null) {
                            backgroundHandler.removeCallbacks(recreateSessionRunnable);
                            backgroundHandler.removeCallbacks(recordingRepeatingSyncRunnable);
                            backgroundHandler.removeCallbacks(dynamicPreviewAttachRunnable);
                            backgroundHandler.post(detachPrimaryAction);
                        } else {
                            detachPrimaryAction.run();
                        }
                        break;
                    case DYNAMIC_REMOVE_OR_UPDATE_REPEATING:
                        if (!snapshot.recordSurfaceConfiguredInSession) {
                            stopRepeatingNow();
                        }
                        Runnable dynamicRemoveAction = () -> detachAndScheduleDynamicSurfaceRemove(oldSurface);
                        if (backgroundHandler != null) {
                            backgroundHandler.removeCallbacks(recreateSessionRunnable);
                            backgroundHandler.removeCallbacks(recordingRepeatingSyncRunnable);
                            backgroundHandler.removeCallbacks(dynamicPreviewAttachRunnable);
                            backgroundHandler.post(dynamicRemoveAction);
                        } else {
                            dynamicRemoveAction.run();
                        }
                        break;
                    case RECREATE_SESSION:
                    default:
                        if (!hasActiveRecordSurface()) {
                            stopRepeatingNow();
                        }
                        if (!closeIfUnused()) {
                            recreateSession(false);
                        }
                        break;
                }
            }
        }
    }

    public boolean isSurroundPreviewSurfaceBound() {
        return isValidSurface(surroundPreviewSurface);
    }

    /** 仅当当前绑定的 360 Surface 与调用方持有的一致时才解绑，避免覆盖新挂载的预览实例。 */
    public void clearSurroundPreviewSurfaceIfMatching(Surface expectedSurface) {
        if (expectedSurface == null || this.surroundPreviewSurface != expectedSurface) {
            return;
        }
        setSurroundPreviewSurface(null, null);
    }

    /**
     * 动态把 streamSurface 加入当前预览 session。
     * 复用 OutputConfiguration.addSurface + finalizeOutputConfigurations 机制；
     * 失败时降级到 recreateSession。
     */
    private void addStreamSurfaceToSession() {
        if (streamSurface == null || !streamSurface.isValid()) return;
        if (backgroundHandler != null && captureSession != null && activePreviewConfig != null) {
            backgroundHandler.removeCallbacks(recreateSessionRunnable);
            backgroundHandler.post(() -> {
                if (!tryDynamicSurfaceAdd(streamSurface, false)) {
                    AppLog.d(TAG, "Camera " + cameraId + " stream surface dynamic add failed, rebuild session");
                    createCameraPreviewSession();
                }
            });
        } else {
            // 没有现有 session（相机未打开），走正常创建路径
            recreateSession(true);
        }
    }

    /**
     * 清除录制Surface
     */
    public void clearRecordSurface() {
        this.recordSurface = null;
        AppLog.d(TAG, "Record surface cleared for camera " + cameraId);
    }

    /**
     * 暂停向录制 Surface 发送帧（旧方法，保留兼容性）
     * 注意：此方法会停止整个预览，导致画面卡顿，建议使用 switchToPreviewOnlyMode() 代替
     */
    public void pauseRecordSurface() {
        if (captureSession != null) {
            try {
                // 停止向所有 Surface（包括 recordSurface）发送帧
                captureSession.stopRepeating();
                synchronized (sessionLock) {
                    sessionPreviewInRepeating = false;
                    previewRepeatingEnabledAtMs = 0L;
                    previewFreezeRecoveryCount = 0;
                }
                AppLog.d(TAG, "Camera " + cameraId + " paused recording surface (stopped repeating request)");
            } catch (CameraAccessException e) {
                AppLog.e(TAG, "Camera " + cameraId + " failed to pause recording surface", e);
            } catch (IllegalStateException e) {
                // Session 可能已经关闭
                AppLog.w(TAG, "Camera " + cameraId + " session already closed when trying to pause");
            }
        } else {
            AppLog.w(TAG, "Camera " + cameraId + " captureSession is null, cannot pause recording surface");
        }
    }

    /**
     * 切换到仅预览模式（优化的分段切换方法）
     * 
     * 与 pauseRecordSurface() 不同，此方法不会停止预览，而是：
     * 1. 创建一个只包含预览 Surface 的新请求
     * 2. 继续向预览 Surface 发送帧（预览不卡顿）
     * 3. 停止向录制 Surface 发送帧（安全停止 MediaRecorder）
     * 
     * @return true 如果成功切换，false 如果失败（将回退到 pauseRecordSurface）
     */
    Surface selectPrimaryPreviewSurface() {
        if (mainPreviewEnabled && isValidSurface(previewSurface)) {
            return previewSurface;
        }
        if (isValidSurface(mainFloatingSurface)) return mainFloatingSurface;
        if (isValidSurface(secondaryDisplaySurface)) return secondaryDisplaySurface;
        if (isValidSurface(fullscreenPreviewSurface)) return fullscreenPreviewSurface;
        if (isValidSurface(streamSurface)) return streamSurface;
        if (isValidSurface(surroundPreviewSurface)) return surroundPreviewSurface;
        return null;
    }

    java.util.List<Surface> collectActiveNonRecordSurfaces() {
        java.util.List<Surface> targets = new java.util.ArrayList<>();
        if (mainPreviewEnabled && isValidSurface(previewSurface)) {
            targets.add(previewSurface);
        }
        addUniqueValidSurface(targets, mainFloatingSurface);
        addUniqueValidSurface(targets, secondaryDisplaySurface);
        addUniqueValidSurface(targets, fullscreenPreviewSurface);
        addUniqueValidSurface(targets, streamSurface);
        addUniqueValidSurface(targets, surroundPreviewSurface);
        return targets;
    }

    private static void addUniqueValidSurface(java.util.List<Surface> targets, Surface surface) {
        if (isValidSurface(surface) && !targets.contains(surface)) {
            targets.add(surface);
        }
    }

    public boolean pauseRecordSurfaceDelivery() {
        final CameraCaptureSession session;
        final CameraDevice device;
        final java.util.List<Surface> nonRecordTargets = new java.util.ArrayList<>();
        final boolean includedPreview;

        synchronized (sessionLock) {
            if (isConfiguring || isSessionClosing) {
                return false;
            }
            session = this.captureSession;
            device = this.cameraDevice;
            if (session == null || device == null) {
                return false;
            }
            includedPreview = collectConfiguredNonRecordTargetsLocked(nonRecordTargets);
        }

        if (nonRecordTargets.isEmpty()) {
            stopRepeatingNow();
            return true;
        }

        try {
            CaptureRequest.Builder builder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            for (Surface target : nonRecordTargets) {
                builder.addTarget(target);
            }
            session.setRepeatingRequest(builder.build(), activeCaptureCallback, backgroundHandler);
            synchronized (sessionLock) {
                if (this.captureSession == session) {
                    this.currentRequestBuilder = builder;
                    this.sessionPreviewInRepeating = includedPreview;
                }
            }
            AppLog.d(TAG, "Camera " + cameraId + " paused recordSurface delivery (targets="
                    + nonRecordTargets.size() + ", previewInRepeating=" + includedPreview + ")");
            return true;
        } catch (CameraAccessException | RuntimeException e) {
            AppLog.w(TAG, "Camera " + cameraId + " failed to pause recordSurface delivery via repeating, stopping repeating: "
                    + e.getMessage());
            stopRepeatingNow();
            return false;
        }
    }

    public boolean isDirectCodecInputSizeSupported(int width, int height) {
        if (width <= 0 || height <= 0) {
            return false;
        }
        CameraCharacteristics characteristics = getCameraCharacteristics();
        StreamConfigurationMap map = characteristics != null
                ? characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                : null;
        if (map == null) {
            return false;
        }
        Size[] codecSizes = map.getOutputSizes(android.media.MediaCodec.class);
        if (codecSizes != null && codecSizes.length > 0) {
            return containsMatchingSize(codecSizes, width, height);
        }
        Size[] recorderSizes = map.getOutputSizes(android.media.MediaRecorder.class);
        if (recorderSizes != null && recorderSizes.length > 0) {
            return containsMatchingSize(recorderSizes, width, height);
        }
        return previewSize != null && previewSize.getWidth() == width && previewSize.getHeight() == height;
    }

    private static boolean containsMatchingSize(Size[] sizes, int width, int height) {
        if (sizes == null) {
            return false;
        }
        for (Size size : sizes) {
            if (size != null && size.getWidth() == width && size.getHeight() == height) {
                return true;
            }
        }
        return false;
    }

    public boolean switchToPreviewOnlyMode() {
        java.util.List<Surface> targets = collectActiveNonRecordSurfaces();
        if (captureSession == null || cameraDevice == null || targets.isEmpty()) {
            AppLog.w(TAG, "Camera " + cameraId + " cannot switch to preview-only mode: session/device/surface not ready");
            // 回退到旧方法
            pauseRecordSurface();
            return false;
        }

        try {
            // 创建一个只包含当前有效非录制 Surface 的请求（主预览 / 悬浮 / 副屏 / 全屏 / 推流）
            CaptureRequest.Builder previewOnlyBuilder = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            for (Surface target : targets) {
                previewOnlyBuilder.addTarget(target);
            }
            
            // 应用当前的图像调节参数（如果启用）
            
            // 替换当前的重复请求（预览继续，但不再向录制 Surface 发送帧）
            captureSession.setRepeatingRequest(previewOnlyBuilder.build(), null, backgroundHandler);
            synchronized (sessionLock) {
                sessionPreviewInRepeating = previewSurface != null && targets.contains(previewSurface);
            }
            AppLog.d(TAG, "Camera " + cameraId + " switched to preview-only mode (targets=" + targets.size() + ", recording paused)");
            return true;
            
        } catch (CameraAccessException e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to switch to preview-only mode", e);
            // 回退到旧方法
            pauseRecordSurface();
            return false;
        } catch (IllegalStateException e) {
            AppLog.w(TAG, "Camera " + cameraId + " session closed when switching to preview-only mode");
            return false;
        } catch (IllegalArgumentException e) {
            // 某些设备可能不支持动态切换请求目标
            AppLog.w(TAG, "Camera " + cameraId + " device may not support dynamic request change: " + e.getMessage());
            pauseRecordSurface();
            return false;
        }
    }

    public Surface getSurface() {
        if (textureView != null && textureView.isAvailable()) {
            SurfaceTexture surfaceTexture = textureView.getSurfaceTexture();
            if (surfaceTexture != null) {
                // 缓存 Surface 以避免重复创建和资源泄漏
                if (previewSurface == null || previewSurfaceTexture != surfaceTexture || !previewSurface.isValid()) {
                    clearPreviewSurface();
                    previewSurface = createPreviewSurfaceFromTexture(surfaceTexture);
                    previewSurfaceTexture = surfaceTexture;
                    AppLog.d(TAG, "Camera " + cameraId + " created new preview surface");
                }
                return previewSurface;
            }
        }
        return null;
    }

    /**
     * 选择最优分辨率
     * 根据用户配置的目标分辨率进行匹配：
     * - 默认：优先1280x800，否则最接近的
     * - 指定分辨率：优先精确匹配，否则最接近的
     */
    private Size chooseOptimalSize(Size[] sizes) {
        // 从配置获取目标分辨率
        AppConfig appConfig = new AppConfig(context);
        String targetResolution = appConfig.getTargetResolution();
        
        int targetWidth;
        int targetHeight;
        
        if (AppConfig.RESOLUTION_DEFAULT.equals(targetResolution)) {
            // 默认：1280x800 (guardapp使用的分辨率)
            targetWidth = 1280;
            targetHeight = 800;
            AppLog.d(TAG, "Camera " + cameraId + " using default target resolution: " + targetWidth + "x" + targetHeight);
        } else {
            // 用户指定的分辨率
            int[] parsed = AppConfig.parseResolution(targetResolution);
            if (parsed != null) {
                targetWidth = parsed[0];
                targetHeight = parsed[1];
                AppLog.d(TAG, "Camera " + cameraId + " using user-specified target resolution: " + targetWidth + "x" + targetHeight);
            } else {
                // 解析失败，回退到默认
                targetWidth = 1280;
                targetHeight = 800;
                AppLog.w(TAG, "Camera " + cameraId + " failed to parse resolution '" + targetResolution + "', using default 1280x800");
            }
        }

        // 首先尝试找到精确匹配
        for (Size size : sizes) {
            if (size.getWidth() == targetWidth && size.getHeight() == targetHeight) {
                AppLog.d(TAG, "Camera " + cameraId + " found exact match: " + targetWidth + "x" + targetHeight);
                return size;
            }
        }

        // 找到最接近目标分辨率的
        Size bestSize = null;
        int minDiff = Integer.MAX_VALUE;

        for (Size size : sizes) {
            int width = size.getWidth();
            int height = size.getHeight();

            // 计算与目标分辨率的差距
            int diff = Math.abs(targetWidth - width) + Math.abs(targetHeight - height);
            if (diff < minDiff) {
                minDiff = diff;
                bestSize = size;
            }
        }

        if (bestSize == null) {
            // 如果还是没找到，使用第一个可用分辨率
            bestSize = sizes[0];
            AppLog.d(TAG, "Camera " + cameraId + " using first available size: " + bestSize.getWidth() + "x" + bestSize.getHeight());
        } else {
            AppLog.d(TAG, "Camera " + cameraId + " selected closest match: " + bestSize.getWidth() + "x" + bestSize.getHeight() + 
                    " (target was " + targetWidth + "x" + targetHeight + ")");
        }

        return bestSize;
    }

    /**
     * 启动后台线程
     */
    private synchronized void startBackgroundThread() {
        if (backgroundThread != null && backgroundThread.isAlive()) {
            return;
        }
        backgroundThread = new HandlerThread("Camera-" + cameraId);
        backgroundThread.start();
        backgroundHandler = new Handler(backgroundThread.getLooper());
    }

    /**
     * 停止后台线程
     * 添加超时保护和完善的清理逻辑
     */
    private static final long THREAD_JOIN_TIMEOUT_MS = 2000;  // 2秒超时
    
    private void stopBackgroundThread() {
        final HandlerThread threadToStop;
        synchronized (this) {
            threadToStop = backgroundThread;
            if (threadToStop == null) {
                return;
            }
            // Clear references before quitting/joining so a concurrent startBackgroundThread()
            // never gets clobbered by this cleanup or reuses a quitting looper.
            backgroundThread = null;
            backgroundHandler = null;
        }
        stopBackgroundThreadInstance(threadToStop);
    }

    private void stopBackgroundThreadInstance(HandlerThread threadToStop) {
        if (threadToStop == null) {
            return;
        }
        threadToStop.quitSafely();
        if (Thread.currentThread() == threadToStop) {
            AppLog.d(TAG, "Camera " + cameraId + " stopBackgroundThread called on itself; skipping join");
            return;
        }

        try {
            // 使用超时的 join，避免无限阻塞
            threadToStop.join(THREAD_JOIN_TIMEOUT_MS);

            // 检查线程是否仍在运行
            if (threadToStop.isAlive()) {
                AppLog.w(TAG, "Camera " + cameraId + " background thread did not terminate in time, interrupting");
                threadToStop.interrupt();
                // 再给一次机会（短超时）
                threadToStop.join(500);

                if (threadToStop.isAlive()) {
                    AppLog.e(TAG, "Camera " + cameraId + " background thread still alive after interrupt");
                }
            }
        } catch (InterruptedException e) {
            AppLog.e(TAG, "Camera " + cameraId + " interrupted while stopping background thread", e);
            // 恢复中断标志，让上层知道发生了中断
            Thread.currentThread().interrupt();
        }
    }

    private void startHealthMonitor() {
        stopHealthMonitor();
        if (backgroundHandler == null) {
            return;
        }
        healthCheckRunnable = () -> {
            Handler handler = backgroundHandler;
            if (handler == null) {
                return;
            }
            if (cameraDevice == null || captureSession == null) {
                stopHealthMonitor();
                return;
            }
            if (isPausedByLifecycle) {
                Runnable next = healthCheckRunnable;
                if (next != null) {
                    handler.postDelayed(next, HEALTH_CHECK_INTERVAL_MS);
                }
                return;
            }
            synchronized (sessionLock) {
                if (isConfiguring || isSessionClosing) {
                    Runnable next = healthCheckRunnable;
                    if (next != null) {
                        handler.postDelayed(next, HEALTH_CHECK_INTERVAL_MS);
                    }
                    return;
                }
            }
            long now = System.currentTimeMillis();
            long last = lastFrameTimestampMs;
            boolean isStalled = last > 0 && (now - last) > STALL_TIMEOUT_MS;
            if (isStalled) {
                if (now - lastStallRecoveryMs >= MIN_RECOVERY_INTERVAL_MS) {
                    lastStallRecoveryMs = now;
                    if (stallRecoveryLevel == 0) {
                        stallRecoveryLevel = 1;
                        AppLog.w(TAG, "Camera " + cameraId + " stalled (" + (now - last) + "ms), recreating session");
                        recreateSession();
                    } else {
                        stallRecoveryLevel++;
                        AppLog.w(TAG, "Camera " + cameraId + " stalled (" + (now - last) + "ms), force reopening (level " + stallRecoveryLevel + ")");
                        forceReopen();
                    }
                }
            } else {
                stallRecoveryLevel = 0;
                checkAndRecoverFrozenPreviewIfNeeded(now);
            }
            Runnable next = healthCheckRunnable;
            if (next != null) {
                handler.postDelayed(next, HEALTH_CHECK_INTERVAL_MS);
            }
        };
        backgroundHandler.postDelayed(healthCheckRunnable, HEALTH_CHECK_INTERVAL_MS);
    }

    private void stopHealthMonitor() {
        if (backgroundHandler != null && healthCheckRunnable != null) {
            backgroundHandler.removeCallbacks(healthCheckRunnable);
        }
        healthCheckRunnable = null;
        stallRecoveryLevel = 0;
        previewRepeatingEnabledAtMs = 0L;
        previewFreezeRecoveryCount = 0;
    }

    boolean checkAndRecoverFrozenPreviewIfNeeded(long now) {
        if (!mainPreviewEnabled || !sessionPreviewInRepeating || singleOutputMode) {
            return false;
        }
        TextureView tv = this.textureView;
        if (tv == null || !tv.isAvailable() || !tv.isShown()) {
            return false;
        }
        long enabledAt = this.previewRepeatingEnabledAtMs;
        if (enabledAt <= 0L || (now - enabledAt) < PREVIEW_FREEZE_TIMEOUT_MS) {
            return false;
        }
        long lastRendered = this.lastPreviewRenderedTimestampMs;
        boolean frozen = lastRendered < enabledAt || (now - lastRendered) > PREVIEW_FREEZE_TIMEOUT_MS;
        if (!frozen) {
            previewFreezeRecoveryCount = 0;
            return false;
        }
        if (previewFreezeRecoveryCount >= MAX_PREVIEW_FREEZE_RECOVERIES) {
            return false;
        }
        if (lastPreviewFreezeRecoveryMs != 0L
                && (now - lastPreviewFreezeRecoveryMs) < MIN_PREVIEW_FREEZE_RECOVERY_INTERVAL_MS) {
            return false;
        }
        lastPreviewFreezeRecoveryMs = now;
        if (previewFreezeRecoveryCount == 0) {
            previewFreezeRecoveryCount = 1;
            AppLog.w(TAG, "Camera " + cameraId + " preview surface frozen ("
                    + (now - Math.max(enabledAt, lastRendered))
                    + "ms since last TextureView update), refreshing repeating targets");
            if (!applyActiveRepeatingTargets("preview-freeze-refresh")) {
                previewFreezeRecoveryCount = MAX_PREVIEW_FREEZE_RECOVERIES;
                AppLog.w(TAG, "Camera " + cameraId + " preview freeze repeating refresh failed, rebuilding preview session");
                clearPreviewSurface();
                recreateSession(true);
            }
            return true;
        }
        previewFreezeRecoveryCount++;
        AppLog.w(TAG, "Camera " + cameraId + " preview surface still frozen ("
                + (now - Math.max(enabledAt, lastRendered))
                + "ms), rebuilding preview session with fresh Surface");
        clearPreviewSurface();
        recreateSession(true);
        return true;
    }

    public long getLastFrameTimestampMs() {
        return lastFrameTimestampMs;
    }

    public long getLastPreviewFrameTimestampMs() {
        return lastPreviewFrameTimestampMs;
    }

    /**
     * 获取当前实时 FPS（1秒滚动窗口）
     */
    public float getCurrentFps() {
        return currentFps;
    }

    /**
     * 打开摄像头（在每路专属生命周期队列上串行异步打开，不阻塞 UI 主线程，同时保证先关后开顺序）。
     */
    public void openCamera() {
        // 如果不是主实例，不执行打开操作
        if (!isPrimaryInstance) {
            AppLog.d(TAG, "Camera " + cameraId + " (" + cameraPosition + ") is SECONDARY instance, skipping openCamera");
            return;
        }

        final long openGen;
        synchronized (reconnectLock) {
            // 已经打开，不重复打开
            if (cameraDevice != null) {
                AppLog.d(TAG, "Camera " + cameraId + " already opened, skipping openCamera");
                return;
            }

            // 正在打开中，不重复触发
            if (isOpening) {
                AppLog.d(TAG, "Camera " + cameraId + " already opening, skipping duplicate openCamera");
                return;
            }

            // 安全措施：清理可能残留的录制 Surface 引用（防止 Surface abandoned 错误）
            // 放在同步块内，避免与 setRecordSurface() 的竞态条件
            if (recordSurface != null) {
                AppLog.w(TAG, "Camera " + cameraId + " found stale recordSurface on open, clearing it");
                recordSurface = null;
            }

            // 如果已经在重连中，忽略新的打开请求
            if (isReconnecting) {
                AppLog.d(TAG, "Camera " + cameraId + " already reconnecting, ignoring openCamera call");
                return;
            }

            isOpening = true;
            AppLog.d(TAG, "openCamera: Starting for camera " + cameraId + " (PRIMARY instance)");
            shouldReconnect = true;  // 启用自动重连
            reconnectAttempts = 0;  // 重置重连计数
            synchronized (lifecycleLock) {
                openGen = ++lifecycleGeneration;
                activeOpenGeneration = openGen;
            }
        }

        if (cameraManager == null) {
            AppLog.e(TAG, "Camera " + cameraId + " CameraManager is null");
            synchronized (reconnectLock) {
                if (isOpenGenerationActive(openGen)) {
                    isOpening = false;
                }
            }
            return;
        }

        // 同步确保 previewSize 可用（首次缓存特性后复用，满足 startRecording 同步读尺寸契约）
        if (!ensurePreviewSizeForOpen(openGen)) {
            return;
        }

        try {
            java.util.concurrent.Future<?> future = getLifecycleExecutor().submit(() -> openCameraOnLifecycle(openGen));
            synchronized (lifecycleLock) {
                pendingLifecycleFuture = future;
            }
        } catch (Exception e) {
            synchronized (reconnectLock) {
                if (isOpenGenerationActive(openGen)) {
                    isOpening = false;
                }
            }
            AppLog.e(TAG, "Failed to schedule openCamera for " + cameraId, e);
        }
    }

    private boolean ensurePreviewSizeForOpen(final long openGen) {
        if (previewSize != null) {
            if (callback != null) {
                callback.onPreviewSizeChosen(cameraId, previewSize);
            }
            return true;
        }

        CameraCharacteristics characteristics;
        try {
            characteristics = getCameraCharacteristics();
        } catch (Exception e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to get characteristics - camera may be virtual/invalid", e);
            markInvalidCameraOpenFailed(openGen);
            return false;
        }
        if (characteristics == null) {
            AppLog.e(TAG, "Camera " + cameraId + " characteristics is null - camera may be virtual/invalid");
            markInvalidCameraOpenFailed(openGen);
            return false;
        }

        StreamConfigurationMap map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        if (map == null) {
            AppLog.e(TAG, "Camera " + cameraId + " StreamConfigurationMap is null - camera may be virtual/invalid!");
            markInvalidCameraOpenFailed(openGen);
            return false;
        }

        // 优先使用 SurfaceTexture 的输出尺寸
        Size[] sizes = map.getOutputSizes(ImageFormat.PRIVATE);
        if (sizes == null || sizes.length == 0) {
            sizes = map.getOutputSizes(SurfaceTexture.class);
            if (sizes != null && sizes.length > 0) {
                AppLog.w(TAG, "Camera " + cameraId + " no PRIVATE sizes, fallback to SurfaceTexture sizes");
            }
        }
        if (sizes == null || sizes.length == 0) {
            AppLog.e(TAG, "Camera " + cameraId + " has no output sizes for PRIVATE/SurfaceTexture - camera may be virtual/invalid");
            markInvalidCameraOpenFailed(openGen);
            return false;
        }

        // 打印所有可用分辨率
        AppLog.d(TAG, "Camera " + cameraId + " available sizes:");
        for (int i = 0; i < Math.min(sizes.length, 10); i++) {
            AppLog.d(TAG, "  [" + i + "] " + sizes[i].getWidth() + "x" + sizes[i].getHeight());
        }

        // 选择合适的分辨率
        previewSize = chooseOptimalSize(sizes);
        AppLog.d(TAG, "Camera " + cameraId + " selected preview size: " + previewSize);

        // 不在这里初始化ImageReader，改为拍照时按需创建
        // 这样可以避免占用额外的缓冲区，防止超过系统限制(4个buffer)
        AppLog.d(TAG, "Camera " + cameraId + " ImageReader will be created on demand when taking picture");

        // 通知回调预览尺寸已确定
        if (callback != null && previewSize != null) {
            callback.onPreviewSizeChosen(cameraId, previewSize);
        }
        return true;
    }

    private void markInvalidCameraOpenFailed(final long openGen) {
        synchronized (reconnectLock) {
            if (!isOpenGenerationActive(openGen)) {
                return;
            }
            shouldReconnect = false;  // 无效摄像头不应重连
            isOpening = false;
        }
        if (callback != null) {
            callback.onCameraError(cameraId, CameraDevice.StateCallback.ERROR_CAMERA_DEVICE);
        }
    }

    private void openCameraOnLifecycle(final long openGen) {
        if (!isOpenGenerationActive(openGen)) {
            AppLog.d(TAG, "Camera " + cameraId + " skipping superseded openCamera (gen=" + openGen + ")");
            return;
        }

        try {
            // 验证摄像头ID是否存在
            String[] availableCameraIds = cameraManager.getCameraIdList();
            boolean cameraExists = false;
            for (String id : availableCameraIds) {
                if (id.equals(cameraId)) {
                    cameraExists = true;
                    break;
                }
            }

            if (!cameraExists) {
                AppLog.e(TAG, "Camera ID " + cameraId + " does not exist on this device. Available IDs: " +
                        java.util.Arrays.toString(availableCameraIds));
                synchronized (reconnectLock) {
                    if (isOpenGenerationActive(openGen)) {
                        isOpening = false;
                        if (callback != null) {
                            callback.onCameraError(cameraId, CameraDevice.StateCallback.ERROR_CAMERA_DEVICE);
                        }
                    }
                }
                return;
            }

            if (!isOpenGenerationActive(openGen)) {
                AppLog.d(TAG, "Camera " + cameraId + " open cancelled before thread start (gen=" + openGen + ")");
                return;
            }

            startBackgroundThread();
            final Handler openHandler;
            synchronized (this) {
                openHandler = backgroundHandler;
            }
            if (openHandler == null || !isOpenGenerationActive(openGen)) {
                synchronized (reconnectLock) {
                    if (isOpenGenerationActive(openGen)) {
                        isOpening = false;
                    }
                }
                return;
            }

            boolean textureAvailable = textureView != null && textureView.isAvailable();
            AppLog.d(TAG, "Camera " + cameraId + " TextureView available: " + textureAvailable);
            if (textureView != null && textureView.getSurfaceTexture() != null) {
                AppLog.d(TAG, "Camera " + cameraId + " SurfaceTexture exists");
            }

            // 打开摄像头
            AppLog.d(TAG, "Camera " + cameraId + " calling openCamera (gen=" + openGen + ")...");
            cameraManager.openCamera(cameraId, buildStateCallback(openGen), openHandler);

        } catch (CameraAccessException e) {
            handleOpenFailure(openGen, -1, true, "Failed to open camera " + cameraId, e);
        } catch (SecurityException e) {
            handleOpenFailure(openGen, -2, false, "No camera permission", e);
        } catch (IllegalArgumentException e) {
            // 某些设备在打开无效摄像头时会抛出 IllegalArgumentException
            handleOpenFailure(openGen, CameraDevice.StateCallback.ERROR_CAMERA_DEVICE, false,
                    "Camera " + cameraId + " invalid argument - camera may be virtual/invalid", e);
        } catch (RuntimeException e) {
            // 捕获所有其他运行时异常，防止应用崩溃
            handleOpenFailure(openGen, CameraDevice.StateCallback.ERROR_CAMERA_DEVICE, false,
                    "Camera " + cameraId + " runtime exception - camera may be virtual/invalid", e);
        }
    }

    private void handleOpenFailure(final long openGen, int errorCode, boolean allowReconnect,
                                   String message, Exception e) {
        AppLog.e(TAG, message, e);
        synchronized (reconnectLock) {
            if (!isOpenGenerationActive(openGen)) {
                return;
            }
            isOpening = false;
            if (!allowReconnect) {
                shouldReconnect = false;
            }
            if (callback != null) {
                callback.onCameraError(cameraId, errorCode);
            }
            if (allowReconnect && shouldReconnect && !isReconnecting) {
                scheduleReconnect();
            }
        }
    }

    /**
     * 打开相机，但延迟 Session 创建。
     * 用于与 Surface 创建并行：camera 打开后不立即创建 Session，
     * 等待 setMainFloatingSurface 后再创建，避免没有 floating Surface 的空 Session 需要重建。
     */
    public void openCameraDeferred() {
        if (cameraDevice != null) return; // 已打开，无需延迟
        deferSessionCreation = true;
        openCamera();
    }

    /**
     * 调度重连任务
     */
    private void scheduleReconnect() {
        // 如果不是主实例，不执行重连
        if (!isPrimaryInstance) {
            AppLog.d(TAG, "Camera " + cameraId + " (" + cameraPosition + ") is SECONDARY instance, skipping reconnect");
            return;
        }
        
        synchronized (reconnectLock) {
            // 检查是否允许重连
            if (!shouldReconnect) {
                AppLog.d(TAG, "Camera " + cameraId + " reconnect disabled, skipping");
                return;
            }
            
            // 如果已经在重连中，忽略新的重连请求
            if (isReconnecting) {
                AppLog.d(TAG, "Camera " + cameraId + " already reconnecting, skipping new request");
                return;
            }

            final long reconnectGen = currentOpenGeneration();
            if (reconnectGen == 0L || !isOpenGenerationActive(reconnectGen)) {
                AppLog.d(TAG, "Camera " + cameraId + " reconnect skipped (inactive generation)");
                return;
            }

            reconnectAttempts++;
            isReconnecting = true;
            long delayMs = Math.max(getReconnectDelayMs(reconnectAttempts), reconnectDelayFloorMs);
            AppLog.d(TAG, "Camera " + cameraId + " scheduling reconnect attempt " + reconnectAttempts + " in " + delayMs + "ms");

            // 取消之前的重连任务
            if (reconnectRunnable != null && backgroundHandler != null) {
                backgroundHandler.removeCallbacks(reconnectRunnable);
            }

            // 创建新的重连任务
            reconnectRunnable = () -> {
                synchronized (reconnectLock) {
                    if (!isOpenGenerationActive(reconnectGen) || !shouldReconnect) {
                        isReconnecting = false;
                        return;
                    }
                    try {
                        // 确保之前的资源已清理（捕获并忽略异常）
                        final CameraCaptureSession oldSession;
                        synchronized (sessionLock) {
                            oldSession = captureSession;
                            captureSession = null;
                            resetSessionTrackingStateLocked();
                        }
                        try {
                            if (oldSession != null) {
                                oldSession.close();
                            }
                        } catch (Exception e) {
                            // 忽略关闭session时的异常（车机HAL可能不支持某些操作）
                            AppLog.d(TAG, "Camera " + cameraId + " ignored exception while closing session: " + e.getMessage());
                        }
                        releasePendingPreviewSurfaces();

                        try {
                            if (cameraDevice != null) {
                                cameraDevice.close();
                                cameraDevice = null;
                            }
                        } catch (Exception e) {
                            AppLog.d(TAG, "Camera " + cameraId + " ignored exception while closing device: " + e.getMessage());
                        }
                        Handler handler = backgroundHandler;
                        if (handler == null) {
                            isReconnecting = false;
                            return;
                        }
                        handler.postDelayed(() -> {
                            synchronized (reconnectLock) {
                                if (!isOpenGenerationActive(reconnectGen) || !shouldReconnect) {
                                    isReconnecting = false;
                                    return;
                                }
                                try {
                                    cameraManager.openCamera(cameraId, buildStateCallback(reconnectGen), handler);
                                } catch (CameraAccessException e) {
                                    AppLog.e(TAG, "Failed to reconnect camera " + cameraId + ": " + e.getMessage());
                                    isReconnecting = false;
                                    if (shouldReconnect) {
                                        scheduleReconnect();
                                    }
                                } catch (SecurityException e) {
                                    AppLog.e(TAG, "No camera permission during reconnect", e);
                                    shouldReconnect = false;
                                    isReconnecting = false;
                                } catch (IllegalArgumentException e) {
                                    AppLog.e(TAG, "Camera " + cameraId + " unknown during reconnect (camera service may have restarted): " + e.getMessage());
                                    shouldReconnect = false;
                                    isReconnecting = false;
                                } catch (RuntimeException e) {
                                    AppLog.e(TAG, "Camera " + cameraId + " runtime exception during reconnect: " + e.getMessage());
                                    isReconnecting = false;
                                    if (shouldReconnect) {
                                        scheduleReconnect();
                                    }
                                }
                            }
                        }, 150);
                        
                    } catch (SecurityException e) {
                        AppLog.e(TAG, "No camera permission during reconnect", e);
                        shouldReconnect = false;
                        isReconnecting = false;
                    }
                }
            };

            // 延迟执行重连
            if (backgroundHandler != null) {
                backgroundHandler.postDelayed(reconnectRunnable, delayMs);
            } else {
                isReconnecting = false;
            }
        }
    }

    private long getReconnectDelayMs(int attempt) {
        long baseDelayMs = 500;
        long maxDelayMs = 30000;
        long expMultiplier = 1L << Math.min(attempt - 1, 6);
        long delay = Math.min(baseDelayMs * expMultiplier, maxDelayMs);
        long jitter = (long) (delay * 0.2 * (Math.random() - 0.5) * 2);
        long result = delay + jitter;
        return Math.max(500, result);
    }

    /**
     * 按打开代次构建摄像头状态回调，防止延迟回调污染已关闭或新打开的实例
     */
    private CameraDevice.StateCallback buildStateCallback(final long openGen) {
        return new CameraDevice.StateCallback() {
            @Override
            public void onOpened(@NonNull CameraDevice camera) {
                synchronized (reconnectLock) {
                    if (!isOpenGenerationActive(openGen)) {
                        AppLog.d(TAG, "Camera " + cameraId + " stale onOpened ignored (gen=" + openGen + ")");
                        try {
                            camera.close();
                        } catch (Exception ignored) {
                        }
                        return;
                    }
                    isOpening = false;
                    cameraDevice = camera;
                    reconnectAttempts = 0;  // 重置重连计数
                    isReconnecting = false;  // 重连成功，清除重连标志
                    reconnectDelayFloorMs = 0;
                    AppLog.d(TAG, "Camera " + cameraId + " opened (gen=" + openGen + ")");
                    if (callback != null) {
                        callback.onCameraOpened(cameraId);
                    }
                }
                // 触发一次性回调（副屏绑定等），在 createCameraPreviewSession 之前执行
                // 这样回调中设置的 Surface 能被第一次 Session 包含，避免重建
                fireOnCameraOpenedCallbacks();
                if (!isOpenGenerationActive(openGen)) {
                    return;
                }
                if (deferSessionCreation) {
                    deferSessionCreation = false;
                    if (mainFloatingSurface != null && mainFloatingSurface.isValid()) {
                        // Surface 已先于相机打开就绪，立即创建 Session
                        createCameraPreviewSession();
                    } else {
                        // 相机先于 Surface 打开，等 Surface 到达后由调用方触发 Session 创建
                        AppLog.d(TAG, "Camera " + cameraId + " opened (deferred), waiting for surface");
                    }
                } else {
                    createCameraPreviewSession();
                }
            }

            @Override
            public void onDisconnected(@NonNull CameraDevice camera) {
                synchronized (reconnectLock) {
                    if (!isOpenGenerationActive(openGen) || (cameraDevice != null && cameraDevice != camera)) {
                        AppLog.d(TAG, "Camera " + cameraId + " stale onDisconnected ignored (gen=" + openGen + ")");
                        try {
                            camera.close();
                        } catch (Exception ignored) {
                        }
                        return;
                    }
                    isOpening = false;
                    cleanupSessionStateBeforeDeviceReset();
                    try {
                        camera.close();
                    } catch (Exception e) {
                        // 忽略关闭异常
                        AppLog.d(TAG, "Camera " + cameraId + " ignored exception while closing on disconnect: " + e.getMessage());
                    }
                    cameraDevice = null;
                    AppLog.w(TAG, "Camera " + cameraId + " DISCONNECTED - will attempt to reconnect...");
                    if (callback != null) {
                        callback.onCameraError(cameraId, -4); // 自定义错误码：断开连接
                    }

                    // 断开连接可能发生在重连过程中（openCamera 后但配置 session 前）
                    // 需要重置 isReconnecting 标志以允许继续重试
                    if (isReconnecting) {
                        AppLog.d(TAG, "Camera " + cameraId + " disconnected during reconnect, resetting flag");
                        isReconnecting = false;
                    }

                    // 启动自动重连
                    if (shouldReconnect) {
                        scheduleReconnect();
                    }
                }
            }

            @Override
            public void onError(@NonNull CameraDevice camera, int error) {
                synchronized (reconnectLock) {
                    if (!isOpenGenerationActive(openGen) || (cameraDevice != null && cameraDevice != camera)) {
                        AppLog.d(TAG, "Camera " + cameraId + " stale onError ignored (gen=" + openGen + ", err=" + error + ")");
                        try {
                            camera.close();
                        } catch (Exception ignored) {
                        }
                        return;
                    }
                    isOpening = false;
                    cleanupSessionStateBeforeDeviceReset();
                    try {
                        camera.close();
                    } catch (Exception e) {
                        // 忽略关闭异常
                        AppLog.d(TAG, "Camera " + cameraId + " ignored exception while closing on error: " + e.getMessage());
                    }
                    cameraDevice = null;
                    String errorMsg = "UNKNOWN";
                    boolean shouldRetry = false;
                    boolean shouldStopReconnect = false;

                    switch (error) {
                        case CameraDevice.StateCallback.ERROR_CAMERA_IN_USE:
                            errorMsg = "ERROR_CAMERA_IN_USE (1) - Camera is being used by another app";
                            shouldRetry = true;  // 摄像头被占用，可以重试
                            reconnectDelayFloorMs = 500;
                            break;
                        case CameraDevice.StateCallback.ERROR_MAX_CAMERAS_IN_USE:
                            errorMsg = "ERROR_MAX_CAMERAS_IN_USE (2) - Too many cameras open";
                            shouldRetry = true;  // 摄像头数量超限，可以重试
                            reconnectDelayFloorMs = 1000;
                            break;
                        case CameraDevice.StateCallback.ERROR_CAMERA_DISABLED:
                            errorMsg = "ERROR_CAMERA_DISABLED (3) - Camera disabled by policy (likely background restriction)";
                            shouldRetry = true;
                            // 冷启动时前台服务可能刚启动还未完全建立，1.5秒后重试通常已就绪
                            reconnectDelayFloorMs = 1500;
                            break;
                        case CameraDevice.StateCallback.ERROR_CAMERA_DEVICE:
                            errorMsg = "ERROR_CAMERA_DEVICE (4) - Device error (may be temporary due to resource contention)";
                            reconnectDelayFloorMs = 8000;
                            shouldRetry = true;
                            shouldStopReconnect = false;
                            break;
                        case CameraDevice.StateCallback.ERROR_CAMERA_SERVICE:
                            errorMsg = "ERROR_CAMERA_SERVICE (5) - Camera service error";
                            shouldRetry = true;  // 服务错误，可以重试
                            reconnectDelayFloorMs = 2000;
                            break;
                    }

                    AppLog.e(TAG, "Camera " + cameraId + " error: " + errorMsg);
                    if (callback != null) {
                        callback.onCameraError(cameraId, error);
                    }

                    if (shouldStopReconnect) {
                        shouldReconnect = false;
                        isReconnecting = false;
                        if (reconnectRunnable != null && backgroundHandler != null) {
                            backgroundHandler.removeCallbacks(reconnectRunnable);
                            reconnectRunnable = null;
                        }
                        return;
                    }

                    // 重连过程中收到错误，说明 openCamera 已经执行完毕（通过回调返回了错误）
                    // 需要重置 isReconnecting 标志，以便可以继续下一次重连尝试
                    if (isReconnecting) {
                        AppLog.d(TAG, "Camera " + cameraId + " reconnect attempt completed with error, resetting flag");
                        isReconnecting = false;
                    }

                    // 如果应该重试且允许重连，则启动自动重连
                    if (shouldRetry && shouldReconnect) {
                        scheduleReconnect();
                    }
                }
            }
        };
    }

    private CaptureRequest.Builder createBaseCaptureRequestBuilder(CameraDevice sessionDevice, boolean verboseLog)
            throws CameraAccessException {
        int template = (recordSurface != null && !recordingPreviewTemplate)
                ? CameraDevice.TEMPLATE_RECORD : CameraDevice.TEMPLATE_PREVIEW;
        CaptureRequest.Builder requestBuilder;
        try {
            requestBuilder = sessionDevice.createCaptureRequest(template);
        } catch (IllegalArgumentException unsupported) {
            if (template != CameraDevice.TEMPLATE_RECORD) throw unsupported;
            requestBuilder = sessionDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            if (verboseLog) {
                AppLog.w(TAG, "RECORD template unsupported; retaining PREVIEW template with recording target");
            }
        }
        AppConfig captureAppConfig = context != null ? new AppConfig(context) : null;
        String carModel = captureAppConfig != null ? captureAppConfig.getCarModel() : "";
        if (recordSurface != null && !RecordingDeviceProfile.isE5(carModel)) {
            try {
                CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(cameraId);
                Range<Integer> range = RecordingFpsPolicy.choose(characteristics.get(
                        CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES), recordingFrameRate);
                if (range != null) {
                    requestBuilder.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, range);
                    if (verboseLog) {
                        AppLog.i(TAG, "Recording source camera=" + cameraId + ", requestedFps="
                                + recordingFrameRate + ", supportedRange=" + range);
                    }
                }
            } catch (Exception e) {
                if (verboseLog) {
                    AppLog.w(TAG, "Camera rejected optional FPS range; retaining HAL default: " + e.getMessage());
                }
            }
        } else if (recordSurface != null) {
            if (verboseLog) {
                AppLog.i(TAG, "E5 recording source camera=" + cameraId + ", HAL default FPS (working baseline)");
            }
        } else if (captureAppConfig != null) {
            int previewFpsLimit = captureAppConfig.getPreviewFpsLimit();
            if (previewFpsLimit > 0 && !RecordingDeviceProfile.isE5(carModel)) {
                try {
                    CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(cameraId);
                    Range<Integer> range = RecordingFpsPolicy.choose(characteristics.get(
                            CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES), previewFpsLimit);
                    if (range != null) {
                        requestBuilder.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, range);
                        if (verboseLog) {
                            AppLog.d(TAG, "Preview limit camera=" + cameraId + ", requestedFps="
                                    + previewFpsLimit + ", range=" + range);
                        }
                    }
                } catch (Exception e) {
                    if (verboseLog) {
                        AppLog.w(TAG, "Preview FPS limit unavailable; retaining HAL default: " + e.getMessage());
                    }
                }
            }
        }
        return requestBuilder;
    }

    private void submitRepeatingRequest(CameraCaptureSession session, CaptureRequest.Builder requestBuilder)
            throws CameraAccessException {
        try {
            session.setRepeatingRequest(requestBuilder.build(), activeCaptureCallback, backgroundHandler);
        } catch (IllegalArgumentException rejectedRange) {
            if (requestBuilder.get(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE) == null) {
                throw rejectedRange;
            }
            requestBuilder.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, null);
            session.setRepeatingRequest(requestBuilder.build(), activeCaptureCallback, backgroundHandler);
            AppLog.w(TAG, "FPS range rejected by active stream combination; using HAL default");
        }
    }

    private void addConfiguredValidTargetLocked(java.util.List<Surface> targets, Surface candidate) {
        if (isValidSurface(candidate)
                && sessionConfiguredSurfaces.contains(candidate)
                && !targets.contains(candidate)) {
            targets.add(candidate);
        }
    }

    private boolean collectConfiguredNonRecordTargetsLocked(java.util.List<Surface> targets) {
        boolean previewAdded = false;
        if (!singleOutputMode) {
            final Surface sessionPrev = this.sessionPreviewSurface;
            if (mainPreviewEnabled
                    && !sessionPreviewSurfaceDead
                    && sessionPrev != null
                    && this.previewSurface == sessionPrev
                    && isValidSurface(sessionPrev)
                    && sessionConfiguredSurfaces.contains(sessionPrev)
                    && !targets.contains(sessionPrev)) {
                targets.add(sessionPrev);
                previewAdded = true;
            }
            addConfiguredValidTargetLocked(targets, mainFloatingSurface);
            addConfiguredValidTargetLocked(targets, secondaryDisplaySurface);
            addConfiguredValidTargetLocked(targets, fullscreenPreviewSurface);
            addConfiguredValidTargetLocked(targets, streamSurface);
            addConfiguredValidTargetLocked(targets, surroundPreviewSurface);
        }
        return previewAdded;
    }

    private boolean applyActiveRepeatingTargets(String reason) {
        final CameraCaptureSession session;
        final CameraDevice device;
        final java.util.List<Surface> targets = new java.util.ArrayList<>();
        final boolean includedPreview;
        final boolean expectingRecord;
        final Surface expectedRecordSurface;

        synchronized (sessionLock) {
            if (isConfiguring || isSessionClosing) {
                AppLog.d(TAG, "Camera " + cameraId + " skipping repeating target update (" + reason + "): session busy");
                return false;
            }
            session = this.captureSession;
            device = this.cameraDevice;
            if (session == null || device == null) {
                return false;
            }

            expectedRecordSurface = this.recordSurface;
            expectingRecord = isValidSurface(expectedRecordSurface);
            if (expectingRecord) {
                if (!sessionConfiguredSurfaces.contains(expectedRecordSurface)) {
                    AppLog.w(TAG, "Camera " + cameraId + " recordSurface not configured in active session (" + reason + ")");
                    return false;
                }
                targets.add(expectedRecordSurface);
            }

            includedPreview = collectConfiguredNonRecordTargetsLocked(targets);
        }

        if (expectingRecord && !targets.contains(expectedRecordSurface)) {
            return false;
        }
        if (targets.isEmpty()) {
            AppLog.w(TAG, "Camera " + cameraId + " no configured active targets for repeating update (" + reason + ")");
            return false;
        }

        try {
            if (includedPreview) {
                syncPreviewSurfaceTextureBufferSize();
            }
            CaptureRequest.Builder builder = createBaseCaptureRequestBuilder(device, false);
            for (Surface target : targets) {
                builder.addTarget(target);
            }
            submitRepeatingRequest(session, builder);
            synchronized (sessionLock) {
                if (this.captureSession != session) {
                    return false;
                }
                boolean wasPreviewInRepeating = this.sessionPreviewInRepeating;
                this.currentRequestBuilder = builder;
                this.sessionPreviewInRepeating = includedPreview;
                if (includedPreview) {
                    if (!wasPreviewInRepeating
                            || "dynamic-remove-post-update".equals(reason)
                            || "preview-freeze-refresh".equals(reason)) {
                        this.previewRepeatingEnabledAtMs = System.currentTimeMillis();
                    }
                    if (!wasPreviewInRepeating) {
                        this.previewFreezeRecoveryCount = 0;
                    }
                } else {
                    this.previewRepeatingEnabledAtMs = 0L;
                    this.previewFreezeRecoveryCount = 0;
                }
            }
            AppLog.d(TAG, "Camera " + cameraId + " updated repeating targets (" + reason
                    + "): targets=" + targets.size() + ", previewInRepeating=" + includedPreview);
            return true;
        } catch (CameraAccessException | RuntimeException e) {
            AppLog.w(TAG, "Camera " + cameraId + " failed to update repeating targets (" + reason
                    + "): " + e.getMessage());
            return false;
        }
    }

    /**
     * 创建预览会话
     */
    private void createCameraPreviewSession() {
        final CameraDevice sessionDevice = cameraDevice;
        final long sessionGen = currentOpenGeneration();
        if (sessionDevice == null) {
            AppLog.e(TAG, "createCameraPreviewSession: cameraDevice is null for camera " + cameraId);
            return;
        }
        if (sessionGen != 0L && !isOpenGenerationActive(sessionGen)) {
            AppLog.d(TAG, "createCameraPreviewSession: superseded generation for camera " + cameraId);
            return;
        }

        synchronized (sessionLock) {
            if (isConfiguring) {
                AppLog.d(TAG, "Camera " + cameraId + " is already configuring, marking as pending");
                isPendingReconfiguration = true;
                return;
            }
            if (isSessionClosing) {
                AppLog.d(TAG, "Camera " + cameraId + " is closing old session, waiting for onClosed/fallback");
                isPendingReconfiguration = true;
                return;
            }
            isConfiguring = true;
            isPendingReconfiguration = false;
        }

        try {
            AppLog.d(TAG, "createCameraPreviewSession: Starting for camera " + cameraId);

            // 【关键】如果旧会话仍在运行，必须先关闭它再创建新 session。
            // HAL 不允许 Surface 同时绑定到多个 stream（"Surface already has a stream created for it"）
            if (captureSession != null) {
                final CameraCaptureSession oldSession;
                synchronized (sessionLock) {
                    oldSession = captureSession;
                    captureSession = null;
                    resetSessionTrackingStateLocked();
                    closingSession = oldSession;
                    isSessionClosing = true;
                }
                try {
                    oldSession.stopRepeating();
                    oldSession.close();
                    AppLog.d(TAG, "Camera " + cameraId + " initiated session close (early, before surface prep)");
                } catch (Exception e) {
                    AppLog.e(TAG, "Camera " + cameraId + " error closing old session: " + e.getMessage());
                    synchronized (sessionLock) {
                        if (closingSession == oldSession) {
                            closingSession = null;
                            isSessionClosing = false;
                        }
                    }
                }

                // 通过 onClosed 回调触发重建；设置 400ms 安全兜底（移除旧回调防重复排队）
                if (backgroundHandler != null) {
                    backgroundHandler.removeCallbacks(sessionCloseFallbackRunnable);
                    backgroundHandler.postDelayed(sessionCloseFallbackRunnable, 400);
                }
                synchronized (sessionLock) {
                    isConfiguring = false;
                }
                return;
            }

            // 旧会话已关闭，此时可以安全释放上一会话期间滞留的旧 previewSurface。
            releasePendingPreviewSurfaces();
            mainPreviewChanged = false;

            SurfaceTexture surfaceTexture = null;
            if (mainPreviewEnabled && textureView != null && textureView.isAvailable()) {
                surfaceTexture = textureView.getSurfaceTexture();
            }
            if (surfaceTexture != null) {
                if (previewSize != null) {
                    surfaceTexture.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
                    AppLog.d(TAG, "Camera " + cameraId + " buffer size set to: " + previewSize);
                } else {
                    AppLog.e(TAG, "Camera " + cameraId + " Cannot set buffer size - previewSize: " + previewSize + ", SurfaceTexture: " + surfaceTexture);
                }

                if ("back".equals(cameraPosition)) {
                    applyMirrorTransform();
                }

                if (customRotation != 0) {
                    applyCustomRotation();
                }

                if (cameraDevice != sessionDevice || (sessionGen != 0L && !isOpenGenerationActive(sessionGen))) {
                    synchronized (sessionLock) {
                        isConfiguring = false;
                    }
                    return;
                }
                if (previewSurface == null || !previewSurface.isValid() || previewSurfaceTexture != surfaceTexture) {
                    clearPreviewSurface();
                    previewSurface = createPreviewSurfaceFromTexture(surfaceTexture);
                    previewSurfaceTexture = surfaceTexture;
                    AppLog.d(TAG, "Camera " + cameraId + " Created NEW preview surface: " + previewSurface);
                }
            } else {
                clearPreviewSurface();
            }

            Surface surface = selectPrimaryPreviewSurface();
            
            // 检查是否有可用的输出 Surface（后台初始化时可能全部为 null）
            boolean hasAnySurface = (surface != null && surface.isValid())
                    || (mainFloatingSurface != null && mainFloatingSurface.isValid())
                    || (secondaryDisplaySurface != null && secondaryDisplaySurface.isValid())
                    || (fullscreenPreviewSurface != null && fullscreenPreviewSurface.isValid())
                    || (recordSurface != null && recordSurface.isValid())
                    || (streamSurface != null && streamSurface.isValid())
                    || (surroundPreviewSurface != null && surroundPreviewSurface.isValid());
            if (!hasAnySurface) {
                AppLog.d(TAG, "Camera " + cameraId + " no available surfaces, skipping session creation (waiting for surface)");
                final CameraCaptureSession sessionToClose;
                synchronized (sessionLock) {
                    sessionToClose = captureSession;
                    captureSession = null;
                    resetSessionTrackingStateLocked();
                    isConfiguring = false;
                }
                if (sessionToClose != null) {
                    try {
                        sessionToClose.close();
                    } catch (Exception ignored) {
                    }
                    AppLog.d(TAG, "Camera " + cameraId + " closed old session (no surfaces)");
                }
                releasePendingPreviewSurfaces();
                return;
            }

            AppLog.d(TAG, "Camera " + cameraId + " Creating capture request...");
            final CaptureRequest.Builder previewRequestBuilder = createBaseCaptureRequestBuilder(sessionDevice, true);
            
            // 准备所有输出Surface
            java.util.List<Surface> surfaces = new java.util.ArrayList<>();
            java.util.List<OutputConfiguration> outputConfigs = new java.util.ArrayList<>();
            OutputConfiguration previewSharedConfigLocal = null;

            // 单一输出模式处理（用于 L6/L7 等不支持多路输出的车机平台）
            if (singleOutputMode && recordSurface != null && recordSurface.isValid()) {
                AppLog.d(TAG, "Camera " + cameraId + " SINGLE OUTPUT MODE: Using ONLY record surface");
                surfaces.add(recordSurface);
                previewRequestBuilder.addTarget(recordSurface);
                outputConfigs.add(new OutputConfiguration(recordSurface));
            } else {
                // 正常模式：使用 OutputConfiguration 实现 Surface Sharing (API 28+)
                // 将所有预览性质的 Surface (主预览、主悬浮、副悬浮) 组合成一个硬件流

                {
                    AppLog.d(TAG, "Camera " + cameraId + " Using Surface Sharing for preview streams");

                    // 统一设置所有共享 Surface 的 buffer 尺寸，确保与相机输出一致
                    // 避免悬浮窗/副屏 TextureView 使用物理布局尺寸导致 OutputConfiguration 尺寸不匹配
                    if (previewSize != null) {
                        if (mainFloatingSurfaceTexture != null) {
                            mainFloatingSurfaceTexture.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
                        }
                        if (secondaryDisplaySurfaceTexture != null) {
                            secondaryDisplaySurfaceTexture.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
                        }
                        if (fullscreenPreviewSurfaceTexture != null) {
                            fullscreenPreviewSurfaceTexture.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
                        }
                        if (surroundPreviewSurfaceTexture != null) {
                            surroundPreviewSurfaceTexture.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
                        }
                    }

                    if (surface != null && surface.isValid()) {
                        OutputConfiguration previewSharedConfig = new OutputConfiguration(surface);
                        previewSharedConfig.enableSurfaceSharing();
                        previewSharedConfigLocal = previewSharedConfig;
                        surfaces.add(surface);
                        previewRequestBuilder.addTarget(surface);

                        if (previewSurface != null && previewSurface.isValid() && previewSurface != surface &&
                            previewSurface != mainFloatingSurface && previewSurface != secondaryDisplaySurface) {
                            previewSharedConfig.addSurface(previewSurface);
                            surfaces.add(previewSurface);
                            previewRequestBuilder.addTarget(previewSurface);
                            AppLog.d(TAG, "Added preview surface to SHARED preview stream");
                        }

                        if (mainFloatingSurface != null && mainFloatingSurface.isValid() && mainFloatingSurface != surface) {
                            previewSharedConfig.addSurface(mainFloatingSurface);
                            surfaces.add(mainFloatingSurface);
                            previewRequestBuilder.addTarget(mainFloatingSurface);
                            AppLog.d(TAG, "Added main floating surface to SHARED preview stream");
                        }

                        if (secondaryDisplaySurface != null && secondaryDisplaySurface.isValid() &&
                            secondaryDisplaySurface != surface && secondaryDisplaySurface != mainFloatingSurface) {
                            previewSharedConfig.addSurface(secondaryDisplaySurface);
                            surfaces.add(secondaryDisplaySurface);
                            previewRequestBuilder.addTarget(secondaryDisplaySurface);
                            AppLog.d(TAG, "Added secondary display surface to SHARED preview stream");
                        }

                        AppLog.d(TAG, "Camera " + cameraId + " Checking fullscreenPreviewSurface: " + 
                                fullscreenPreviewSurface + ", isValid=" + (fullscreenPreviewSurface != null && fullscreenPreviewSurface.isValid()) +
                                ", surface=" + surface + ", mainFloating=" + mainFloatingSurface + ", secondary=" + secondaryDisplaySurface);

                        if (fullscreenPreviewSurface != null && fullscreenPreviewSurface.isValid() &&
                            fullscreenPreviewSurface != surface && fullscreenPreviewSurface != mainFloatingSurface &&
                            fullscreenPreviewSurface != secondaryDisplaySurface) {
                            previewSharedConfig.addSurface(fullscreenPreviewSurface);
                            surfaces.add(fullscreenPreviewSurface);
                            previewRequestBuilder.addTarget(fullscreenPreviewSurface);
                            AppLog.d(TAG, "Added fullscreen preview surface to SHARED preview stream");
                        } else if (fullscreenPreviewSurface != null) {
                            AppLog.w(TAG, "Camera " + cameraId + " fullscreenPreviewSurface NOT added: " +
                                    "valid=" + fullscreenPreviewSurface.isValid() +
                                    ", sameAsSurface=" + (fullscreenPreviewSurface == surface) +
                                    ", sameAsMainFloating=" + (fullscreenPreviewSurface == mainFloatingSurface) +
                                    ", sameAsSecondary=" + (fullscreenPreviewSurface == secondaryDisplaySurface));
                        }

                        // MJPEG 流 Surface（独立 GL 管线，加入共享预览流）
                        if (streamSurface != null && streamSurface.isValid() &&
                            streamSurface != surface && streamSurface != mainFloatingSurface &&
                            streamSurface != secondaryDisplaySurface && streamSurface != fullscreenPreviewSurface) {
                            previewSharedConfig.addSurface(streamSurface);
                            surfaces.add(streamSurface);
                            previewRequestBuilder.addTarget(streamSurface);
                            AppLog.d(TAG, "Added stream surface to SHARED preview stream");
                        }

                        // T07: 360 模式 A OES 预览 Surface（仅激活模式 A 时加入共享预览流）
                        if (surroundPreviewSurface != null && surroundPreviewSurface.isValid() &&
                            surroundPreviewSurface != surface && surroundPreviewSurface != mainFloatingSurface &&
                            surroundPreviewSurface != secondaryDisplaySurface && surroundPreviewSurface != fullscreenPreviewSurface &&
                            surroundPreviewSurface != streamSurface) {
                            previewSharedConfig.addSurface(surroundPreviewSurface);
                            surfaces.add(surroundPreviewSurface);
                            previewRequestBuilder.addTarget(surroundPreviewSurface);
                            AppLog.d(TAG, "Added surround 360 surface to SHARED preview stream");
                        }

                        outputConfigs.add(previewSharedConfig);
                    }
                }

                // 录制 Surface 作为一个独立的硬件流
                if (recordSurface != null && recordSurface.isValid()) {
                    outputConfigs.add(new OutputConfiguration(recordSurface));
                    surfaces.add(recordSurface);
                    previewRequestBuilder.addTarget(recordSurface);
                    AppLog.d(TAG, "Added record surface as SEPARATE stream");
                }
            }

            if (outputConfigs.isEmpty()) {
                AppLog.w(TAG, "Camera " + cameraId + " No valid surfaces for session, skipping configuration");
                final CameraCaptureSession sessionToClose;
                synchronized (sessionLock) {
                    sessionToClose = captureSession;
                    captureSession = null;
                    resetSessionTrackingStateLocked();
                    isConfiguring = false;
                    isSessionClosing = false;
                    closingSession = null;
                }
                if (sessionToClose != null) {
                    try {
                        sessionToClose.close();
                    } catch (Exception ignored) {
                    }
                }
                releasePendingPreviewSurfaces();
                return;
            }

            final java.util.List<Surface> configuredSurfacesForThisSession = new java.util.ArrayList<>(surfaces);
            final Surface primaryPreviewForThisSession =
                    (!singleOutputMode && surface != null && surface.isValid()) ? surface : null;
            final OutputConfiguration previewConfigForThisSession =
                    primaryPreviewForThisSession != null ? previewSharedConfigLocal : null;
            final Surface previewSurfaceForThisSession =
                    (!singleOutputMode && mainPreviewEnabled && previewSurface != null
                            && previewSurface.isValid() && configuredSurfacesForThisSession.contains(previewSurface))
                            ? previewSurface : null;

            synchronized (sessionLock) {
                sessionConfiguringSurfaces.clear();
                sessionConfiguringSurfaces.addAll(configuredSurfacesForThisSession);
                currentRequestBuilder = previewRequestBuilder;
            }

            AppLog.d(TAG, "Camera " + cameraId + " Total physical streams (OutputConfigs): " + outputConfigs.size() + 
                    ", Total Surfaces: " + surfaces.size());
            
            // 诊断：列出所有 surfaces
            for (int i = 0; i < surfaces.size(); i++) {
                Surface s = surfaces.get(i);
                AppLog.d(TAG, "Camera " + cameraId + " Surface[" + i + "]: " + s + ", isValid=" + s.isValid());
            }

            // 注：旧会话关闭已提前到方法开头处理（确保 SurfaceTexture 断开连接后再创建 EGL Surface）

            // 创建会话 (使用 OutputConfiguration)
            AppLog.d(TAG, "Camera " + cameraId + " Creating capture session with " + outputConfigs.size() + " streams...");
            
            CameraCaptureSession.StateCallback sessionCallback = new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(@NonNull CameraCaptureSession session) {
                    if (cameraDevice != sessionDevice || (sessionGen != 0L && !isOpenGenerationActive(sessionGen))) {
                        AppLog.d(TAG, "Camera " + cameraId + " stale session onConfigured ignored (gen=" + sessionGen + ")");
                        synchronized (sessionLock) {
                            resetSessionTrackingStateLocked();
                            isConfiguring = false;
                            isSessionClosing = false;
                            closingSession = null;
                        }
                        try { session.close(); } catch (Exception ignored) {}
                        releasePendingPreviewSurfaces();
                        return;
                    }
                    AppLog.d(TAG, "Camera " + cameraId + " Session configured!");
                    configFailRetryCount = 0; // 成功，重置重试计数
                    configExhaustedReopenCount = 0;
                    
                    boolean pending;
                    synchronized (sessionLock) {
                        isConfiguring = false;
                        isSessionClosing = false;
                        closingSession = null;
                        pending = isPendingReconfiguration;
                        sessionConfiguringSurfaces.clear();
                    }

                    if (pending) {
                        AppLog.d(TAG, "Camera " + cameraId + " found pending configuration request, restarting...");
                        synchronized (sessionLock) {
                            captureSession = session;
                            activePreviewConfig = previewConfigForThisSession;
                            activePreviewPrimarySurface = primaryPreviewForThisSession;
                            sessionConfiguredSurfaces.clear();
                            sessionConfiguredSurfaces.addAll(configuredSurfacesForThisSession);
                            sessionPreviewSurface = previewSurfaceForThisSession;
                        }
                        createCameraPreviewSession();
                        return;
                    }

                    if (cameraDevice == null) {
                        AppLog.e(TAG, "Camera " + cameraId + " cameraDevice is null in onConfigured");
                        synchronized (sessionLock) {
                            resetSessionTrackingStateLocked();
                        }
                        try { session.close(); } catch (Exception ignored) {}
                        releasePendingPreviewSurfaces();
                        return;
                    }

                    if (captureSession != null && captureSession != session) {
                        AppLog.w(TAG, "Camera " + cameraId + " Session already replaced by newer session, ignoring this callback");
                        try { session.close(); } catch (Exception e) {}
                        return;
                    }

                    final int keptTargetCount;
                    synchronized (sessionLock) {
                        captureSession = session;
                        activePreviewConfig = previewConfigForThisSession;
                        activePreviewPrimarySurface = primaryPreviewForThisSession;
                        activePreviewPrimaryAbandoned = false;
                        sessionConfiguredSurfaces.clear();
                        sessionConfiguredSurfaces.addAll(configuredSurfacesForThisSession);
                        sessionPreviewSurface = previewSurfaceForThisSession;

                        int kept = 0;
                        boolean previewActive = false;
                        boolean previewDead = false;
                        for (Surface configured : configuredSurfacesForThisSession) {
                            boolean keep = false;
                            if (configured == recordSurface && isValidSurface(configured)) {
                                keep = true;
                            } else if (!singleOutputMode) {
                                if (configured == previewSurfaceForThisSession
                                        && mainPreviewEnabled
                                        && previewSurface == previewSurfaceForThisSession
                                        && isValidSurface(configured)) {
                                    keep = true;
                                    previewActive = true;
                                } else if ((configured == mainFloatingSurface
                                        || configured == secondaryDisplaySurface
                                        || configured == fullscreenPreviewSurface
                                        || configured == streamSurface
                                        || configured == surroundPreviewSurface)
                                        && isValidSurface(configured)) {
                                    keep = true;
                                }
                            }
                            if (keep) {
                                kept++;
                            } else {
                                previewRequestBuilder.removeTarget(configured);
                                boolean isDetachedOrDeadPreview = (configured == previewSurfaceForThisSession)
                                        && (previewSurface != previewSurfaceForThisSession || !isValidSurface(configured));
                                if (isDetachedOrDeadPreview) {
                                    previewDead = true;
                                }
                                if (configured == primaryPreviewForThisSession
                                        && (configured != previewSurfaceForThisSession || isDetachedOrDeadPreview)) {
                                    activePreviewPrimaryAbandoned = true;
                                }
                            }
                        }
                        sessionPreviewSurfaceDead = previewDead;
                        sessionPreviewInRepeating = previewActive;
                        previewRepeatingEnabledAtMs = previewActive ? System.currentTimeMillis() : 0L;
                        previewFreezeRecoveryCount = 0;
                        currentRequestBuilder = previewRequestBuilder;
                        keptTargetCount = kept;
                    }

                    if (keptTargetCount == 0) {
                        AppLog.w(TAG, "Camera " + cameraId + " all targets became inactive during session config, closing session");
                        synchronized (sessionLock) {
                            captureSession = null;
                            resetSessionTrackingStateLocked();
                        }
                        try { session.close(); } catch (Exception ignored) {}
                        releasePendingPreviewSurfaces();
                        closeIfUnused();
                        return;
                    }

                    try {
                        frameCount = 0;
                        lastFrameLogTime = System.currentTimeMillis();

                        if (captureSession != session) return;
                        submitRepeatingRequest(session, previewRequestBuilder);
                        AppLog.d(TAG, "Camera " + cameraId + " preview started!");
                        lastFrameTimestampMs = System.currentTimeMillis();
                        stallRecoveryLevel = 0;
                        lastStallRecoveryMs = 0;
                        startHealthMonitor();
                        if (callback != null) callback.onCameraConfigured(cameraId);
                    } catch (CameraAccessException e) {
                        AppLog.e(TAG, "Failed to start preview", e);
                        synchronized (sessionLock) {
                            captureSession = null;
                            resetSessionTrackingStateLocked();
                        }
                        try { session.close(); } catch (Exception ignored) {}
                        releasePendingPreviewSurfaces();
                        if (cameraDevice != null && hasActiveOutputs()) {
                            recreateSession(true);
                        }
                    } catch (IllegalStateException e) {
                        AppLog.w(TAG, "Session closed: " + e.getMessage());
                        synchronized (sessionLock) {
                            captureSession = null;
                            resetSessionTrackingStateLocked();
                        }
                        try { session.close(); } catch (Exception ignored) {}
                        releasePendingPreviewSurfaces();
                        if (cameraDevice != null && hasActiveOutputs()) {
                            recreateSession(true);
                        }
                    } catch (IllegalArgumentException e) {
                        AppLog.e(TAG, "Capture request rejected for camera " + cameraId, e);
                        if (callback != null) callback.onCameraError(cameraId,-3);
                    }
                }

                @Override
                public void onConfigureFailed(@NonNull CameraCaptureSession session) {
                    if (cameraDevice != sessionDevice || (sessionGen != 0L && !isOpenGenerationActive(sessionGen))) {
                        AppLog.d(TAG, "Camera " + cameraId + " stale session onConfigureFailed ignored (gen=" + sessionGen + ")");
                        try { session.close(); } catch (Exception ignored) {}
                        synchronized (sessionLock) {
                            resetSessionTrackingStateLocked();
                            isConfiguring = false;
                            isSessionClosing = false;
                            closingSession = null;
                        }
                        releasePendingPreviewSurfaces();
                        return;
                    }
                    AppLog.e(TAG, "Failed to configure camera " + cameraId + " session!");
                    // 关闭失败的 session，释放 Surface 绑定（否则重试会遇到 "Surface already has a stream"）
                    try {
                        session.close();
                    } catch (Exception ignored) {}
                    boolean pending;
                    synchronized (sessionLock) {
                        resetSessionTrackingStateLocked();
                        isConfiguring = false;
                        isSessionClosing = false;
                        closingSession = null;
                        pending = isPendingReconfiguration;
                    }
                    releasePendingPreviewSurfaces();

                    if (pending) {
                        AppLog.d(TAG, "Camera " + cameraId + " found pending configuration request after failure, retrying...");
                        createCameraPreviewSession();
                        return;
                    }
                    
                    // 重试逻辑

                    if (recordSurface != null) {
                        // Never turn a failed recording session into a successful preview-only
                        // session, or silently discard HUD/blind-spot surfaces.
                        recordingPreviewTemplate=true;
                        configFailRetryCount++;
                        AppLog.w(TAG,"Retry recording with PREVIEW template, keeping all outputs; attempt="+configFailRetryCount);
                        if (backgroundHandler != null && configFailRetryCount<=MAX_CONFIG_FAIL_RETRIES) {
                            backgroundHandler.postDelayed(() -> {
                                if (cameraDevice != null) createCameraPreviewSession();
                            }, 500);
                        } else if (callback!=null) {
                            callback.onCameraError(cameraId,-3);
                        }
                    } else {
                        configFailRetryCount++;
                        if (configFailRetryCount <= MAX_CONFIG_FAIL_RETRIES) {
                            // 可能是 Surface 正在从其他摄像头转移（connect: already connected），
                            // 短暂延迟后重试，等待旧 session 释放 Surface
                            AppLog.w(TAG, "Camera " + cameraId + " session config failed, retry " + configFailRetryCount + "/" + MAX_CONFIG_FAIL_RETRIES + " in 200ms...");
                            if (backgroundHandler != null) {
                                backgroundHandler.postDelayed(() -> {
                                    if (cameraDevice != null) {
                                        AppLog.d(TAG, "Camera " + cameraId + " retrying session after config failure");
                                        createCameraPreviewSession();
                                    }
                                }, 200);
                            }
                        } else {
                            // 重试耗尽，丢弃副屏 Surface 后尝试只用主 Surface；无副屏时触发延迟 forceReopen 恢复 HAL
                            AppLog.e(TAG, "Camera " + cameraId + " config retries exhausted (" + configFailRetryCount + "), handling fallback");
                            configFailRetryCount = 0;
                            if (secondaryDisplaySurface != null) {
                                secondaryDisplaySurface = null;
                                if (backgroundHandler != null) {
                                    backgroundHandler.postDelayed(() -> {
                                        if (cameraDevice != null) createCameraPreviewSession();
                                    }, 100);
                                }
                            } else if (hasActiveOutputs() && configExhaustedReopenCount < 3 && backgroundHandler != null) {
                                configExhaustedReopenCount++;
                                AppLog.w(TAG, "Camera " + cameraId + " config retries exhausted with active outputs, scheduling forceReopen (" + configExhaustedReopenCount + "/3)");
                                backgroundHandler.postDelayed(() -> {
                                    if (hasActiveOutputs() && (cameraDevice != null || shouldReconnect)) {
                                        forceReopen();
                                    }
                                }, 800);
                            }
                        }
                        if (callback != null) {
                            callback.onCameraError(cameraId, -3);
                        }
                    }
                }
                @Override
                public void onClosed(@NonNull CameraCaptureSession session) {
                    if (cameraDevice != sessionDevice || (sessionGen != 0L && !isOpenGenerationActive(sessionGen))) {
                        synchronized (sessionLock) {
                            if (closingSession == null || closingSession == session) {
                                isSessionClosing = false;
                                closingSession = null;
                            }
                        }
                        return;
                    }
                    handleActiveSessionClosed(session);
                }
            };

            if (cameraDevice != sessionDevice || (sessionGen != 0L && !isOpenGenerationActive(sessionGen))) {
                synchronized (sessionLock) {
                    isConfiguring = false;
                    isSessionClosing = false;
                    closingSession = null;
                }
                return;
            }

            // 使用 API 28 的 createCaptureSession (通过 OutputConfiguration)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                sessionDevice.createCaptureSessionByOutputConfigurations(outputConfigs, sessionCallback, backgroundHandler);
            } else {
                // 降级处理 (虽然 minSdk 是 28，但为了健壮性保留)
                sessionDevice.createCaptureSession(surfaces, sessionCallback, backgroundHandler);
            }

        } catch (CameraAccessException e) {
            synchronized (sessionLock) {
                resetSessionTrackingStateLocked();
                isConfiguring = false;
                isSessionClosing = false;
                closingSession = null;
            }
            AppLog.e(TAG, "Failed to create preview session for camera " + cameraId, e);
            AppLog.e(TAG, "Exception details: " + e.getMessage());
            e.printStackTrace();
        } catch (IllegalArgumentException e) {
            synchronized (sessionLock) {
                resetSessionTrackingStateLocked();
                isConfiguring = false;
                isSessionClosing = false;
                closingSession = null;
            }
            // 特殊处理 "Surface was abandoned" 错误
            String message = e.getMessage();
            if (message != null && message.contains("abandoned")) {
                AppLog.e(TAG, "Camera " + cameraId + " detected abandoned Surface, attempting recovery...");

                RecordingPreviewSessionPolicy.AbandonedSurfaceTarget targetToClear =
                        RecordingPreviewSessionPolicy.chooseAbandonedSurfaceToClear(
                                previewSurface != null, isValidSurface(previewSurface),
                                secondaryDisplaySurface != null, isValidSurface(secondaryDisplaySurface),
                                mainFloatingSurface != null, isValidSurface(mainFloatingSurface),
                                fullscreenPreviewSurface != null, isValidSurface(fullscreenPreviewSurface),
                                surroundPreviewSurface != null, isValidSurface(surroundPreviewSurface),
                                streamSurface != null, isValidSurface(streamSurface),
                                recordSurface != null, isValidSurface(recordSurface)
                        );
                boolean cleared = clearAbandonedSurfaceByTarget(targetToClear);
                if (cleared && backgroundHandler != null) {
                    backgroundHandler.postDelayed(() -> {
                        if (cameraDevice != null) {
                            AppLog.d(TAG, "Camera " + cameraId + " retrying session creation after abandoning surface cleanup");
                            createCameraPreviewSession();
                        }
                    }, 100);
                    return;
                }
            }
            AppLog.e(TAG, "Unexpected IllegalArgumentException creating session for camera " + cameraId, e);
            e.printStackTrace();
        } catch (Exception e) {
            synchronized (sessionLock) {
                resetSessionTrackingStateLocked();
                isConfiguring = false;
                isSessionClosing = false;
                closingSession = null;
            }
            AppLog.e(TAG, "Unexpected exception creating session for camera " + cameraId, e);
            AppLog.e(TAG, "Exception details: " + e.getMessage());
            e.printStackTrace();
        }
    }

    boolean consumeClosingSessionOnClosed(@NonNull CameraCaptureSession session) {
        synchronized (sessionLock) {
            boolean matches = isSessionClosing && (closingSession == null || closingSession == session);
            if (matches) {
                isSessionClosing = false;
                closingSession = null;
            }
            return matches;
        }
    }

    boolean handleActiveSessionClosed(@NonNull CameraCaptureSession session) {
        if (!consumeClosingSessionOnClosed(session)) {
            AppLog.d(TAG, "Camera " + cameraId + " ignoring stale/untracked Session CLOSED callback");
            return false;
        }
        AppLog.d(TAG, "Camera " + cameraId + " Session CLOSED callback received");
        // CLOSED 回调后 HAL 仍需少量时间释放 Surface 绑定
        // 延迟 50ms 重建（0ms 会触发 "Surface already has a stream" 错误）
        if (backgroundHandler != null) {
            backgroundHandler.removeCallbacks(sessionCloseFallbackRunnable);
            backgroundHandler.removeCallbacks(recreateSessionRunnable);
            backgroundHandler.postDelayed(recreateSessionRunnable, 50);
        }
        return true;
    }

    private boolean clearAbandonedSurfaceByTarget(RecordingPreviewSessionPolicy.AbandonedSurfaceTarget target) {
        if (target == null) {
            return false;
        }
        switch (target) {
            case PREVIEW:
                clearPreviewSurface();
                AppLog.w(TAG, "Camera " + cameraId + " cleared abandoned previewSurface and retrying");
                return true;
            case SECONDARY_DISPLAY:
                secondaryDisplaySurface = null;
                secondaryDisplaySurfaceTexture = null;
                AppLog.w(TAG, "Camera " + cameraId + " cleared abandoned secondaryDisplaySurface and retrying");
                return true;
            case MAIN_FLOATING:
                mainFloatingSurface = null;
                mainFloatingSurfaceTexture = null;
                AppLog.w(TAG, "Camera " + cameraId + " cleared abandoned mainFloatingSurface and retrying");
                return true;
            case FULLSCREEN_PREVIEW:
                fullscreenPreviewSurface = null;
                fullscreenPreviewSurfaceTexture = null;
                AppLog.w(TAG, "Camera " + cameraId + " cleared abandoned fullscreenPreviewSurface and retrying");
                return true;
            case SURROUND_PREVIEW:
                surroundPreviewSurface = null;
                surroundPreviewSurfaceTexture = null;
                AppLog.w(TAG, "Camera " + cameraId + " cleared abandoned surroundPreviewSurface and retrying");
                return true;
            case STREAM:
                streamSurface = null;
                streamSurfaceHandler = null;
                streamSurfaceTexture = null;
                AppLog.w(TAG, "Camera " + cameraId + " cleared abandoned streamSurface and retrying");
                return true;
            case RECORD:
                recordSurface = null;
                AppLog.w(TAG, "Camera " + cameraId + " cleared abandoned recordSurface and retrying");
                return true;
            case NONE:
            default:
                return false;
        }
    }

    /**
     * 安全兜底：如果 CLOSED 回调超时未到达，清除卡死的关闭标志并尝试重建
     */
    private void createCameraPreviewSessionIfClosePending() {
        boolean timedOutClosing;
        synchronized (sessionLock) {
            timedOutClosing = isSessionClosing;
            if (timedOutClosing) {
                isSessionClosing = false;
                closingSession = null;
                isConfiguring = false;
            }
        }
        if (timedOutClosing) {
            AppLog.w(TAG, "Camera " + cameraId + " session onClosed timed out, forcing session rebuild");
        }
        if (cameraDevice != null && captureSession == null && hasActiveOutputs()) {
            AppLog.d(TAG, "Camera " + cameraId + " session close fallback triggered");
            createCameraPreviewSession();
        }
    }

    /**
     * 重新创建会话（用于开始/停止录制时，或者悬浮窗切换时）
     * 增加防抖处理，避免频繁重建导致黑屏
     */
    private final Runnable recreateSessionRunnable = this::createCameraPreviewSession;
    private final Runnable sessionCloseFallbackRunnable = this::createCameraPreviewSessionIfClosePending;
    private final Runnable recordingRepeatingSyncRunnable = this::syncRecordingRepeatingTargets;
    private final Runnable dynamicPreviewAttachRunnable = this::attachMainPreviewSurfaceDynamically;

    /** 帧捕获回调（复用实例，供动态 Surface 更新时 setRepeatingRequest 使用） */
    private final CameraCaptureSession.CaptureCallback activeCaptureCallback = new CameraCaptureSession.CaptureCallback() {
        @Override
        public void onCaptureCompleted(@NonNull CameraCaptureSession session,
                                      @NonNull CaptureRequest request,
                                      @NonNull TotalCaptureResult result) {
            if (recordSurface != null) {
                Long sensor = result.get(TotalCaptureResult.SENSOR_TIMESTAMP);
                if (sensor != null) {
                    long gap = sensor - lastRecordingSensorNs;
                    if (lastRecordingSensorNs > 0 && gap > 0) {
                        maxRecordingSensorGapNs = Math.max(maxRecordingSensorGapNs,gap);
                        if (gap > 100_000_000L) recordingSensorGapsOver100Ms++;
                    }
                    lastRecordingSensorNs = sensor;
                }
            }
            frameCount++;
            long now = System.currentTimeMillis();
            lastFrameTimestampMs = now;
            if (sessionPreviewInRepeating) {
                lastPreviewFrameTimestampMs = now;
            }
            if (!hasReadActualParams || frameCount == 1) {
                readActualParamsFromResult(result);
                hasReadActualParams = true;
            }
            fpsWindowFrameCount++;
            if (fpsWindowStartTime == 0) fpsWindowStartTime = now;
            long fpsElapsed = now - fpsWindowStartTime;
            if (fpsElapsed >= 1000) {
                currentFps = fpsWindowFrameCount * 1000f / fpsElapsed;
                fpsWindowFrameCount = 0;
                fpsWindowStartTime = now;
            }
            if (now - lastFrameLogTime >= FRAME_LOG_INTERVAL_MS) {
                long elapsed = now - lastFrameLogTime;
                float fps = frameCount * 1000f / elapsed;
                AppLog.d(TAG, "Camera " + cameraId + " FPS: " + String.format("%.1f", fps));
                if (recordSurface != null) AppLog.i(TAG, "Camera source stats id=" + cameraId
                        + ", captureFps=" + String.format(Locale.US,"%.2f",fps)
                        + ", sensorMaxGapMs=" + maxRecordingSensorGapNs / 1_000_000
                        + ", sensorGapsOver100Ms=" + recordingSensorGapsOver100Ms);
                frameCount = 0;
                lastFrameLogTime = now;
            }
        }
    };

    /**
     * 立即停止当前会话的 repeating request，防止帧继续推到即将销毁的 Surface。
     * 用于悬浮窗 dismiss 前调用，避免 queueBuffer: BufferQueue has been abandoned 刷屏。
     */
    public void stopRepeatingNow() {
        if (captureSession != null) {
            try {
                captureSession.stopRepeating();
                synchronized (sessionLock) {
                    sessionPreviewInRepeating = false;
                    previewRepeatingEnabledAtMs = 0L;
                    previewFreezeRecoveryCount = 0;
                }
                AppLog.d(TAG, "Camera " + cameraId + " stopRepeating (surface about to be removed)");
            } catch (Exception e) {
                // 忽略
            }
        }
    }

    // ===== 动态 Surface 管理（补盲优化：避免 ~300ms Session 关闭等待） =====

    /**
     * 动态添加 Surface 到当前预览 Session。
     * 利用 OutputConfiguration.addSurface() + finalizeOutputConfigurations() 实现
     * 在不关闭旧 Session 的情况下添加新输出，跳过 ~300ms 的 HAL 关闭等待。
     * 失败时自动降级到 recreateSession。
     *
     * @param surface 要添加的 Surface
     * @param isMainFloating true=主屏悬浮窗, false=副屏
     */
    public void addDynamicSurface(Surface surface, boolean isMainFloating) {
        // 1. 存储引用（无论动态是否成功，后续 createCameraPreviewSession 都能拿到）
        if (isMainFloating) {
            this.mainFloatingSurface = surface;
            AppLog.d(TAG, "Main floating surface set for camera " + cameraId +
                    ": " + surface + ", isValid=" + (surface != null && surface.isValid()));
        } else {
            this.secondaryDisplaySurface = surface;
            AppLog.d(TAG, "Secondary display surface set for camera " + cameraId +
                    ": " + surface + ", isValid=" + (surface != null && surface.isValid()));
        }

        if (surface == null || !surface.isValid()) return;

        // 2. 如果 Session 正忙，新 Surface 会被进行中的 createCameraPreviewSession 自动包含
        synchronized (sessionLock) {
            if (isConfiguring || isSessionClosing) {
                AppLog.d(TAG, "Camera " + cameraId + " session busy, dynamic surface will be included in pending session");
                return;
            }
        }

        // 3. 尝试动态添加（在后台线程执行）
        if (backgroundHandler != null && captureSession != null && activePreviewConfig != null) {
            backgroundHandler.removeCallbacks(recreateSessionRunnable);
            backgroundHandler.post(() -> {
                if (!tryDynamicSurfaceAdd(surface, isMainFloating)) {
                    AppLog.d(TAG, "Camera " + cameraId + " dynamic add failed, falling back to full session rebuild");
                    createCameraPreviewSession();
                }
            });
        } else {
            // 没有现有 Session（如摄像头刚打开），走正常创建路径
            recreateSession(true);
        }
    }

    /**
     * 动态移除 Surface（补盲隐藏优化）。
     * 利用 OutputConfiguration.removeSurface() + finalizeOutputConfigurations() 实现
     * 在不关闭 Session 的情况下移除输出。
     * 失败时自动降级到 recreateSession。
     *
     * @param isMainFloating true=主屏悬浮窗, false=副屏
     */
    public void removeDynamicSurface(boolean isMainFloating) {
        // 1. 取出并清除引用
        final Surface surfaceToRemove;
        if (isMainFloating) {
            surfaceToRemove = this.mainFloatingSurface;
            this.mainFloatingSurface = null;
            AppLog.d(TAG, "Main floating surface cleared for camera " + cameraId);
        } else {
            surfaceToRemove = this.secondaryDisplaySurface;
            this.secondaryDisplaySurface = null;
            AppLog.d(TAG, "Secondary display surface cleared for camera " + cameraId);
        }

        // 2. 立即停止推帧，防止 Surface 销毁后 queueBuffer abandoned
        stopRepeatingNow();

        // 3. 尝试动态移除（在后台线程执行）
        if (surfaceToRemove != null && backgroundHandler != null
                && captureSession != null && activePreviewConfig != null) {
            backgroundHandler.removeCallbacks(recreateSessionRunnable);
            backgroundHandler.post(() -> {
                if (!tryDynamicSurfaceRemove(surfaceToRemove)) {
                    AppLog.d(TAG, "Camera " + cameraId + " dynamic remove failed, falling back to full session rebuild");
                    createCameraPreviewSession();
                }
            });
        } else {
            recreateSession(false);
        }
    }

    private boolean tryDynamicSurfaceAdd(Surface surface, boolean isMainFloating) {
        return tryDynamicSurfaceAdd(surface, isMainFloating ? "main floating" : "secondary display");
    }

    private boolean tryDynamicSurfaceAdd(Surface surface, String sourceLabel) {
        final CameraCaptureSession session;
        final OutputConfiguration previewConfig;
        final boolean alreadyConfigured;
        final boolean isPreviewSurface;
        synchronized (sessionLock) {
            if (isConfiguring || isSessionClosing
                    || sessionPreviewSurfaceDead || activePreviewPrimaryAbandoned) {
                return false;
            }
            session = this.captureSession;
            previewConfig = this.activePreviewConfig;
            if (session == null || previewConfig == null || this.cameraDevice == null) {
                return false;
            }
            if (surface == null || !surface.isValid()) {
                return false;
            }
            alreadyConfigured = sessionConfiguredSurfaces.contains(surface);
            isPreviewSurface = (surface == this.previewSurface);
        }

        if (!alreadyConfigured) {
            java.util.List<Surface> configuredSurfaces = previewConfig.getSurfaces();
            if (configuredSurfaces != null && configuredSurfaces.contains(surface)) {
                synchronized (sessionLock) {
                    sessionConfiguredSurfaces.add(surface);
                    if (isPreviewSurface) {
                        this.sessionPreviewSurface = surface;
                        this.sessionPreviewSurfaceDead = false;
                    }
                }
            } else {
                try {
                    // 1. 添加到共享 OutputConfiguration
                    previewConfig.addSurface(surface);

                    // 2. 通知已配置的 Session 动态更新 OutputConfiguration (API 28+)
                    session.updateOutputConfiguration(previewConfig);

                    synchronized (sessionLock) {
                        if (this.captureSession != session || this.activePreviewConfig != previewConfig) {
                            try { previewConfig.removeSurface(surface); } catch (Exception ignored) {}
                            return false;
                        }
                        sessionConfiguredSurfaces.add(surface);
                        if (isPreviewSurface) {
                            this.sessionPreviewSurface = surface;
                            this.sessionPreviewSurfaceDead = false;
                        }
                    }
                } catch (Exception e) {
                    AppLog.w(TAG, "Camera " + cameraId + " dynamic surface add failed (" + sourceLabel + "): " + e.getMessage());
                    // 回滚：尽力恢复状态
                    try { previewConfig.removeSurface(surface); } catch (Exception ignored) {}
                    return false;
                }
            }
        }

        if (applyActiveRepeatingTargets("dynamic-add-" + sourceLabel)) {
            AppLog.d(TAG, "Camera " + cameraId + " dynamic surface ADD succeeded (" + sourceLabel + ")");
            return true;
        }
        return false;
    }

    static boolean isRetryableDynamicRemoveError(Throwable error) {
        if (error instanceof CameraAccessException) {
            int reason = ((CameraAccessException) error).getReason();
            if (reason == CameraAccessException.CAMERA_IN_USE) {
                return true;
            }
        }
        String msg = error != null ? error.getMessage() : null;
        if (msg == null) {
            return false;
        }
        String lower = msg.toLowerCase(Locale.US);
        return lower.contains("-16") || lower.contains("ebusy") || lower.contains("busy");
    }

    private void detachAndScheduleDynamicSurfaceRemove(Surface surface) {
        final CameraCaptureSession expectedSession;
        final OutputConfiguration expectedConfig;
        final boolean canDynamicRemove;
        final boolean targetWasPrimary;
        synchronized (sessionLock) {
            expectedSession = this.captureSession;
            expectedConfig = this.activePreviewConfig;
            targetWasPrimary = (surface != null && surface == this.activePreviewPrimarySurface);
            canDynamicRemove = !isConfiguring
                    && !isSessionClosing
                    && !sessionPreviewSurfaceDead
                    && !activePreviewPrimaryAbandoned
                    && expectedSession != null
                    && expectedConfig != null
                    && surface != null
                    && !targetWasPrimary;
        }
        if (!canDynamicRemove) {
            boolean detachedByRepeating = false;
            if (hasActiveRecordSurface()) {
                if (targetWasPrimary) {
                    synchronized (sessionLock) {
                        activePreviewPrimaryAbandoned = true;
                    }
                }
                detachedByRepeating = applyActiveRepeatingTargets("surround-clear-dynamic-fallback");
            }
            if (!detachedByRepeating && !closeIfUnused()) {
                createCameraPreviewSession();
            } else {
                closeIfUnused();
            }
            return;
        }

        // 先切换 repeating request 停止向目标 Surface 推帧，待 HAL 在途请求排空后再动态移除 OutputConfiguration
        if (!applyActiveRepeatingTargets("dynamic-remove-detach")) {
            if (!closeIfUnused()) {
                createCameraPreviewSession();
            }
            return;
        }

        if (closeIfUnused()) {
            return;
        }

        if (backgroundHandler != null) {
            backgroundHandler.postDelayed(
                    () -> attemptDeferredOutputConfigRemove(expectedSession, expectedConfig, surface, true),
                    DYNAMIC_REMOVE_DRAIN_DELAY_MS);
        } else {
            attemptDeferredOutputConfigRemove(expectedSession, expectedConfig, surface, false);
        }
    }

    private boolean attemptDeferredOutputConfigRemove(CameraCaptureSession expectedSession,
                                                      OutputConfiguration expectedConfig,
                                                      Surface surface,
                                                      boolean allowRetry) {
        synchronized (sessionLock) {
            if (this.captureSession != expectedSession || this.activePreviewConfig != expectedConfig) {
                return true;
            }
            if (isConfiguring || isSessionClosing
                    || sessionPreviewSurfaceDead || activePreviewPrimaryAbandoned) {
                return false;
            }
            if (surface == null || surface == this.activePreviewPrimarySurface) {
                return false;
            }
            if (surface == this.surroundPreviewSurface
                    || surface == this.previewSurface
                    || surface == this.mainFloatingSurface
                    || surface == this.secondaryDisplaySurface
                    || surface == this.fullscreenPreviewSurface
                    || surface == this.streamSurface) {
                return true;
            }
            java.util.List<Surface> configSurfaces = expectedConfig.getSurfaces();
            boolean tracked = sessionConfiguredSurfaces.contains(surface)
                    || (configSurfaces != null && configSurfaces.contains(surface));
            if (!tracked) {
                return true;
            }
        }

        boolean removedLocally = false;
        try {
            expectedConfig.removeSurface(surface);
            removedLocally = true;
            expectedSession.updateOutputConfiguration(expectedConfig);
            final boolean refreshRepeating;
            synchronized (sessionLock) {
                if (this.captureSession == expectedSession && this.activePreviewConfig == expectedConfig) {
                    sessionConfiguredSurfaces.remove(surface);
                    refreshRepeating = !isConfiguring && !isSessionClosing;
                } else {
                    refreshRepeating = false;
                }
            }
            AppLog.d(TAG, "Camera " + cameraId + " dynamic surface REMOVE succeeded");
            if (refreshRepeating && !applyActiveRepeatingTargets("dynamic-remove-post-update")) {
                AppLog.w(TAG, "Camera " + cameraId + " failed to refresh repeating targets after dynamic surface remove");
            }
            return true;
        } catch (Exception e) {
            if (removedLocally) {
                try {
                    expectedConfig.addSurface(surface);
                } catch (Exception ignored) {
                }
            }
            if (allowRetry && backgroundHandler != null && isRetryableDynamicRemoveError(e)) {
                AppLog.d(TAG, "Camera " + cameraId + " dynamic surface remove busy, retrying in "
                        + DYNAMIC_REMOVE_RETRY_DELAY_MS + "ms: " + e.getMessage());
                backgroundHandler.postDelayed(
                        () -> attemptDeferredOutputConfigRemove(expectedSession, expectedConfig, surface, false),
                        DYNAMIC_REMOVE_RETRY_DELAY_MS);
                return false;
            }
            AppLog.w(TAG, "Camera " + cameraId + " dynamic surface remove failed: " + e.getMessage());
            handleDynamicRemoveExhaustedFailure(expectedSession, surface);
            return false;
        }
    }

    private void handleDynamicRemoveExhaustedFailure(CameraCaptureSession expectedSession, Surface surface) {
        synchronized (sessionLock) {
            if (this.captureSession != expectedSession) {
                return;
            }
            if (surface != null && surface == this.activePreviewPrimarySurface) {
                activePreviewPrimaryAbandoned = true;
            }
        }
        if (hasActiveRecordSurface()) {
            // 录制期间已先切走 repeating targets，非主 Surface 移除失败不打断/重建录制会话 (P002)
            closeIfUnused();
        } else if (!closeIfUnused()) {
            createCameraPreviewSession();
        }
    }

    private boolean tryDynamicSurfaceRemove(Surface surface) {
        final CameraCaptureSession session;
        final OutputConfiguration previewConfig;
        synchronized (sessionLock) {
            if (isConfiguring || isSessionClosing
                    || sessionPreviewSurfaceDead || activePreviewPrimaryAbandoned) {
                return false;
            }
            session = this.captureSession;
            previewConfig = this.activePreviewConfig;
            if (session == null || previewConfig == null || surface == null) {
                return false;
            }
            if (surface == this.activePreviewPrimarySurface) {
                return false;
            }
        }

        // 先切换 repeating request 停止向目标 Surface 推帧，录制期间不会中断 recordSurface
        if (!applyActiveRepeatingTargets("dynamic-remove")) {
            return false;
        }

        boolean removedLocally = false;
        try {
            previewConfig.removeSurface(surface);
            removedLocally = true;
            session.updateOutputConfiguration(previewConfig);
            final boolean refreshRepeating;
            synchronized (sessionLock) {
                if (this.captureSession == session && this.activePreviewConfig == previewConfig) {
                    sessionConfiguredSurfaces.remove(surface);
                    refreshRepeating = !isConfiguring && !isSessionClosing;
                } else {
                    refreshRepeating = false;
                }
            }
            AppLog.d(TAG, "Camera " + cameraId + " dynamic surface REMOVE succeeded");
            if (refreshRepeating && !applyActiveRepeatingTargets("dynamic-remove-post-update")) {
                AppLog.w(TAG, "Camera " + cameraId + " failed to refresh repeating targets after dynamic surface remove");
            }
            return true;
        } catch (Exception e) {
            if (removedLocally) {
                try {
                    previewConfig.addSurface(surface);
                } catch (Exception ignored) {
                }
            }
            AppLog.w(TAG, "Camera " + cameraId + " dynamic surface remove failed: " + e.getMessage());
            return false;
        }
    }

    public void recreateSession() {
        recreateSession(false);
    }

    /**
     * 重新创建会话
     * @param urgent 紧急模式（如补盲悬浮窗），跳过防抖延迟以最快速度重建
     */
    public void recreateSession(boolean urgent) {
        if (cameraDevice != null) {
            if (backgroundHandler != null) {
                // 移除待执行的任务，实现防抖
                backgroundHandler.removeCallbacks(recordingRepeatingSyncRunnable);
                backgroundHandler.removeCallbacks(dynamicPreviewAttachRunnable);
                backgroundHandler.removeCallbacks(recreateSessionRunnable);
                
                int delay;
                if (urgent) {
                    // 紧急模式：最小延迟，用于补盲悬浮窗等需要快速响应的场景
                    delay = isConfiguring ? 50 : 0;
                } else {
                    // 普通模式：保持防抖延迟
                    delay = isConfiguring ? 500 : 100;
                }

                if (delay == 0) {
                    backgroundHandler.post(recreateSessionRunnable);
                } else {
                    backgroundHandler.postDelayed(recreateSessionRunnable, delay);
                }
                AppLog.d(TAG, "Camera " + cameraId + " recreateSession scheduled (delay=" + delay + "ms, isConfiguring=" + isConfiguring + ", urgent=" + urgent + ")");
            } else {
                createCameraPreviewSession();
            }
        }
    }

    /**
     * 获取当前 TextureView（用于心跳推图等功能）
     */
    public TextureView getTextureView() {
        return textureView;
    }

    /**
     * 实时捕获当前画面（不保存文件）
     * 用于心跳推图等需要实时获取图片的功能
     * 注意：必须在主线程调用
     * 
     * @return 当前画面的 Bitmap，失败返回 null（调用方负责回收）
     */
    public android.graphics.Bitmap captureBitmap() {
        if (textureView == null || !textureView.isAvailable()) {
            AppLog.w(TAG, "Camera " + cameraId + " TextureView not available for capture");
            return null;
        }

        if (previewSize == null) {
            AppLog.w(TAG, "Camera " + cameraId + " preview size not available for capture");
            return null;
        }

        try {
            android.graphics.Bitmap bitmap = textureView.getBitmap(
                    previewSize.getWidth(),
                    previewSize.getHeight()
            );
            
            if (bitmap != null) {
                AppLog.d(TAG, "Camera " + cameraId + " captured bitmap: " + 
                        bitmap.getWidth() + "x" + bitmap.getHeight());
            }
            return bitmap;
        } catch (Exception e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to capture bitmap", e);
            return null;
        }
    }

    /**
     * 拍照（自动生成时间戳）
     */
    public void takePicture() {
        // 生成时间戳
        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        takePicture(timestamp);
    }

    /**
     * 拍照（使用指定的时间戳）
     * @param timestamp 文件命名用的时间戳
     */
    public void takePicture(String timestamp) {
        takePicture(timestamp, 0);  // 默认无延迟
    }

    /**
     * 拍照（使用指定的时间戳和保存延迟）
     * @param timestamp 文件命名用的时间戳
     * @param saveDelayMs 保存文件前的延迟时间（毫秒）
     */
    public void takePicture(String timestamp, int saveDelayMs) {
        takePicture(timestamp, saveDelayMs, null);
    }

    public void takePicture(String timestamp, int saveDelayMs, Runnable onCompleted) {
        if (textureView == null || !textureView.isAvailable()) {
            AppLog.e(TAG, "Camera " + cameraId + " TextureView not available");
            if (onCompleted != null) onCompleted.run();
            return;
        }

        if (previewSize == null) {
            AppLog.e(TAG, "Camera " + cameraId + " preview size not available");
            if (onCompleted != null) onCompleted.run();
            return;
        }

        // 在后台线程中处理截图和保存
        Handler photoHandler = backgroundHandler;
        if (photoHandler != null && photoHandler.post(() -> {
                try {
                    // 1. 立即从TextureView获取Bitmap（快速抓拍）
                    android.graphics.Bitmap bitmap = textureView.getBitmap(
                            previewSize.getWidth(),
                            previewSize.getHeight()
                    );
                    
                    if (bitmap != null) {
                        AppLog.d(TAG, "Camera " + cameraId + " picture captured (" +
                              bitmap.getWidth() + "x" + bitmap.getHeight() + "), will save in " + saveDelayMs + "ms");
                        
                        // Delay the save without blocking camera callbacks or health checks.
                        if (photoHandler.postDelayed(() -> {
                            try {
                                saveBitmapAsJPEG(bitmap, timestamp);
                                AppLog.d(TAG, "Camera " + cameraId + " picture saved");
                            } catch (Exception e) {
                                AppLog.e(TAG, "Camera " + cameraId + " error saving picture", e);
                            } finally {
                                bitmap.recycle();
                                if (onCompleted != null) onCompleted.run();
                            }
                        }, Math.max(0, saveDelayMs))) return;
                        bitmap.recycle();
                    } else {
                        AppLog.e(TAG, "Camera " + cameraId + " failed to get bitmap from TextureView");
                    }
                } catch (Exception e) {
                    AppLog.e(TAG, "Camera " + cameraId + " error capturing picture", e);
                }
                if (onCompleted != null) onCompleted.run();
            })) return;
        if (onCompleted != null) onCompleted.run();
    }

    /**
     * 将Bitmap保存为JPEG文件
     */
    private void saveBitmapAsJPEG(android.graphics.Bitmap bitmap) {
        // 生成时间戳
        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        saveBitmapAsJPEG(bitmap, timestamp);
    }

    /**
     * 将Bitmap保存为JPEG文件（使用指定的时间戳）
     */
    private void saveBitmapAsJPEG(android.graphics.Bitmap bitmap, String timestamp) {
        File photoDir = StorageHelper.getPhotoDir(context);
        if (!photoDir.exists()) {
            photoDir.mkdirs();
        }

        // 检查存储空间是否充足（至少需要 5MB）
        long availableSpace = StorageHelper.getAvailableSpace(photoDir);
        if (availableSpace >= 0 && availableSpace < 5 * 1024 * 1024) {
            AppLog.w(TAG, "Camera " + cameraId + " 存储空间不足，剩余: " + StorageHelper.formatSize(availableSpace));
            // 仍然尝试保存，因为照片通常只有几百KB
        }

        // 使用传入的时间戳命名：yyyyMMdd_HHmmss_摄像头位置.jpg
        String position = (cameraPosition != null) ? cameraPosition : cameraId;
        File photoFile = new File(photoDir, timestamp + "_" + position + ".jpg");

        // 检查是否需要添加时间角标
        android.graphics.Bitmap finalBitmap = bitmap;
        AppConfig appConfig = new AppConfig(context);
        if (appConfig.isTimestampWatermarkEnabled()) {
            finalBitmap = addTimestampWatermark(bitmap, timestamp);
        }

        FileOutputStream output = null;
        try {
            output = new FileOutputStream(photoFile);
            finalBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, output);
            output.flush();
            AppLog.i(TAG, "Photo saved: " + photoFile.getAbsolutePath());
        } catch (IOException e) {
            if (e.getMessage() != null && e.getMessage().contains("ENOSPC")) {
                AppLog.e(TAG, "Camera " + cameraId + " 保存照片失败：存储空间已满");
            } else {
                AppLog.e(TAG, "Failed to save photo", e);
            }
        } finally {
            if (output != null) {
                try {
                    output.close();
                } catch (IOException e) {
                    // 关闭流时的 ENOSPC 错误通常表示文件已保存，但空间紧张
                    // 降低日志级别，避免误导用户以为保存失败
                    if (e.getMessage() != null && e.getMessage().contains("ENOSPC")) {
                        AppLog.w(TAG, "Camera " + cameraId + " 存储空间已满，请清理存储");
                    } else {
                        AppLog.e(TAG, "Failed to close output stream", e);
                    }
                }
            }
            // 如果创建了新的bitmap用于水印，需要回收
            if (finalBitmap != bitmap && finalBitmap != null) {
                finalBitmap.recycle();
            }
        }
    }

    /**
     * 在Bitmap上添加时间角标
     * @param originalBitmap 原始图片
     * @param timestamp 时间戳字符串（格式：yyyyMMdd_HHmmss）
     * @return 带有时间角标的新Bitmap
     */
    private android.graphics.Bitmap addTimestampWatermark(android.graphics.Bitmap originalBitmap, String timestamp) {
        try {
            // 创建可编辑的副本
            android.graphics.Bitmap mutableBitmap = originalBitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, true);
            android.graphics.Canvas canvas = new android.graphics.Canvas(mutableBitmap);

            // 将时间戳转换为可读格式：yyyyMMdd_HHmmss -> yyyy-MM-dd HH:mm:ss
            String displayTime;
            try {
                java.text.SimpleDateFormat inputFormat = new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault());
                java.text.SimpleDateFormat outputFormat = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
                java.util.Date date = inputFormat.parse(timestamp);
                displayTime = outputFormat.format(date);
            } catch (Exception e) {
                // 解析失败，使用当前时间
                displayTime = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new java.util.Date());
            }

            // 根据图片宽度动态计算字体大小（约为图片宽度的3%）
            float textSize = mutableBitmap.getWidth() * 0.03f;
            if (textSize < 16) textSize = 16;  // 最小16像素
            if (textSize > 48) textSize = 48;  // 最大48像素

            // 设置画笔 - 阴影效果
            android.graphics.Paint shadowPaint = new android.graphics.Paint();
            shadowPaint.setColor(android.graphics.Color.BLACK);
            shadowPaint.setTextSize(textSize);
            shadowPaint.setAntiAlias(true);
            shadowPaint.setTypeface(android.graphics.Typeface.MONOSPACE);

            // 设置画笔 - 主文字
            android.graphics.Paint textPaint = new android.graphics.Paint();
            textPaint.setColor(android.graphics.Color.WHITE);
            textPaint.setTextSize(textSize);
            textPaint.setAntiAlias(true);
            textPaint.setTypeface(android.graphics.Typeface.MONOSPACE);

            // 计算位置（左上角，留一定边距）
            float x = textSize * 0.5f;
            float y = textSize * 1.2f;

            // 绘制阴影（偏移2像素）
            canvas.drawText(displayTime, x + 2, y + 2, shadowPaint);
            // 绘制主文字
            canvas.drawText(displayTime, x, y, textPaint);

            AppLog.d(TAG, "Camera " + cameraId + " added timestamp watermark: " + displayTime);
            return mutableBitmap;

        } catch (Exception e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to add timestamp watermark", e);
            return originalBitmap;  // 失败时返回原图
        }
    }

    /**
     * 异步安全关闭摄像头（在每路专属生命周期队列上串行释放会话/设备/后台线程，不阻塞 UI 主线程）。
     */
    public void closeCamera() {
        closeCameraInternal(false, 0L);
    }

    /**
     * 关闭摄像头并在给定超时内等待底层释放完成（仅用于退出/销毁等需要同步收尾的路径）。
     */
    public void closeCameraAndAwait(long timeoutMs) {
        closeCameraInternal(true, timeoutMs);
    }

    void awaitPendingLifecycle(long timeoutMs) {
        final java.util.concurrent.Future<?> future;
        synchronized (lifecycleLock) {
            future = pendingLifecycleFuture;
        }
        if (future != null && !future.isDone()) {
            try {
                future.get(Math.max(1L, timeoutMs), java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception ignored) {
            }
        }
    }

    void shutdownLifecycleExecutor(long timeoutMs) {
        final java.util.concurrent.ExecutorService executorToStop;
        synchronized (lifecycleLock) {
            executorToStop = lifecycleExecutor;
            lifecycleExecutor = null;
            pendingLifecycleFuture = null;
        }
        if (executorToStop != null && !executorToStop.isShutdown()) {
            executorToStop.shutdown();
            if (timeoutMs > 0L) {
                try {
                    executorToStop.awaitTermination(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    private void closeCameraInternal(boolean await, long timeoutMs) {
        // 如果不是主实例，不执行关闭操作
        if (!isPrimaryInstance) {
            AppLog.d(TAG, "Camera " + cameraId + " (" + cameraPosition + ") is SECONDARY instance, skipping closeCamera");
            return;
        }

        final long closeGen;
        final CameraCaptureSession sessionToClose;
        final CameraDevice deviceToClose;
        final Surface previewSurfaceToRelease;
        final java.util.List<Surface> pendingPreviewSurfacesToRelease;
        final ImageReader imageReaderToClose;
        final HandlerThread threadToStop;
        final boolean hadActiveResources;
        final java.util.concurrent.Future<?> priorFuture;

        synchronized (reconnectLock) {
            synchronized (lifecycleLock) {
                closeGen = ++lifecycleGeneration;
                activeOpenGeneration = 0L;
                priorFuture = pendingLifecycleFuture;
            }
            shouldReconnect = false;  // 禁用自动重连
            reconnectAttempts = 0;  // 重置重连计数
            isReconnecting = false;  // 清除重连状态
            isOpening = false;  // 清除打开中状态
            deferSessionCreation = false;  // 清除延迟标志
            stopHealthMonitor();

            // 取消待处理的重连任务
            if (reconnectRunnable != null && backgroundHandler != null) {
                backgroundHandler.removeCallbacks(reconnectRunnable);
                reconnectRunnable = null;
            }

            // 取消待处理的 session 重建任务（防止 closeCamera 后仍尝试 createCaptureSession）
            if (backgroundHandler != null) {
                backgroundHandler.removeCallbacks(recreateSessionRunnable);
                backgroundHandler.removeCallbacks(sessionCloseFallbackRunnable);
                backgroundHandler.removeCallbacks(recordingRepeatingSyncRunnable);
                backgroundHandler.removeCallbacks(dynamicPreviewAttachRunnable);
            }

            // 重置 Session 状态标志（防止重新打开时残留状态导致死循环）
            synchronized (sessionLock) {
                sessionToClose = captureSession;
                captureSession = null;
                resetSessionTrackingStateLocked();
                isSessionClosing = false;
                isConfiguring = false;
                isPendingReconfiguration = false;

                previewSurfaceToRelease = previewSurface;
                previewSurface = null;
                previewSurfaceTexture = null;

                if (pendingReleasePreviewSurfaces.isEmpty()) {
                    pendingPreviewSurfacesToRelease = java.util.Collections.emptyList();
                } else {
                    pendingPreviewSurfacesToRelease = new java.util.ArrayList<>(pendingReleasePreviewSurfaces);
                    pendingReleasePreviewSurfaces.clear();
                }
            }

            // 清除未触发的回调
            synchronized (onCameraOpenedCallbacks) {
                onCameraOpenedCallbacks.clear();
            }

            deviceToClose = cameraDevice;
            cameraDevice = null;

            // 立即清理外部 Surface 引用，保证 closeCamera 返回后新注册的 Surface 不会被异步释放任务误清
            if (recordSurface != null) {
                AppLog.d(TAG, "Camera " + cameraId + " clearing record surface reference");
                recordSurface = null;
            }
            if (mainFloatingSurface != null) {
                AppLog.d(TAG, "Camera " + cameraId + " clearing main floating surface reference");
                mainFloatingSurface = null;
                mainFloatingSurfaceTexture = null;
            }
            if (secondaryDisplaySurface != null) {
                AppLog.d(TAG, "Camera " + cameraId + " clearing secondary display surface reference");
                secondaryDisplaySurface = null;
                secondaryDisplaySurfaceTexture = null;
            }
            if (fullscreenPreviewSurface != null) {
                fullscreenPreviewSurface = null;
                fullscreenPreviewSurfaceTexture = null;
            }
            if (streamSurface != null) {
                AppLog.d(TAG, "Camera " + cameraId + " clearing stream surface reference");
                streamSurface = null;
                streamSurfaceHandler = null;
                streamSurfaceTexture = null;
            }
            if (surroundPreviewSurface != null) {
                AppLog.d(TAG, "Camera " + cameraId + " clearing surround 360 surface reference");
                surroundPreviewSurface = null;
                surroundPreviewSurfaceTexture = null;
            }

            imageReaderToClose = imageReader;
            imageReader = null;

            synchronized (this) {
                threadToStop = backgroundThread;
                backgroundThread = null;
                backgroundHandler = null;
            }

            hadActiveResources = sessionToClose != null
                    || deviceToClose != null
                    || previewSurfaceToRelease != null
                    || !pendingPreviewSurfacesToRelease.isEmpty()
                    || imageReaderToClose != null
                    || threadToStop != null;
        }

        if (!hadActiveResources) {
            if (await && priorFuture != null && !priorFuture.isDone()) {
                try {
                    priorFuture.get(Math.max(1L, timeoutMs), java.util.concurrent.TimeUnit.MILLISECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (Exception ignored) {
                }
            }
            AppLog.d(TAG, "Camera " + cameraId + " closed");
            if (callback != null) {
                callback.onCameraClosed(cameraId);
            }
            return;
        }

        java.util.concurrent.Future<?> closeFuture = null;
        try {
            closeFuture = getLifecycleExecutor().submit(() -> {
                if (sessionToClose != null) {
                    try {
                        sessionToClose.close();
                    } catch (Exception e) {
                        AppLog.d(TAG, "Camera " + cameraId + " ignored exception while closing session: " + e.getMessage());
                    }
                }
                if (deviceToClose != null) {
                    try {
                        deviceToClose.close();
                    } catch (Exception e) {
                        AppLog.d(TAG, "Camera " + cameraId + " ignored exception while closing device: " + e.getMessage());
                    }
                }
                if (threadToStop != null) {
                    stopBackgroundThreadInstance(threadToStop);
                }
                if (previewSurfaceToRelease != null) {
                    try {
                        previewSurfaceToRelease.release();
                        AppLog.d(TAG, "Camera " + cameraId + " released preview surface");
                    } catch (Exception e) {
                        AppLog.d(TAG, "Camera " + cameraId + " ignored exception while releasing preview surface: " + e.getMessage());
                    }
                }
                for (Surface pendingPreview : pendingPreviewSurfacesToRelease) {
                    if (pendingPreview != null && pendingPreview != previewSurfaceToRelease) {
                        try {
                            pendingPreview.release();
                        } catch (Exception ignored) {
                        }
                    }
                }
                // 兜底释放并发 createCameraPreviewSession 在退场瞬间新建的 previewSurface
                Surface strayPreviewSurface = null;
                synchronized (reconnectLock) {
                    if (isGenerationCurrent(closeGen) && previewSurface != null) {
                        strayPreviewSurface = previewSurface;
                        previewSurface = null;
                        previewSurfaceTexture = null;
                    }
                }
                if (strayPreviewSurface != null) {
                    try {
                        strayPreviewSurface.release();
                    } catch (Exception ignored) {
                    }
                }
                if (imageReaderToClose != null) {
                    try {
                        imageReaderToClose.close();
                        AppLog.d(TAG, "Camera " + cameraId + " released image reader");
                    } catch (Exception e) {
                        AppLog.d(TAG, "Camera " + cameraId + " ignored exception while closing image reader: " + e.getMessage());
                    }
                }
                AppLog.d(TAG, "Camera " + cameraId + " closed");
                if (callback != null) {
                    callback.onCameraClosed(cameraId);
                }
            });
            synchronized (lifecycleLock) {
                pendingLifecycleFuture = closeFuture;
            }
        } catch (Exception e) {
            AppLog.w(TAG, "Camera " + cameraId + " failed to schedule async close, releasing directly: " + e.getMessage());
            if (sessionToClose != null) {
                try { sessionToClose.close(); } catch (Exception ignored) {}
            }
            if (deviceToClose != null) {
                try { deviceToClose.close(); } catch (Exception ignored) {}
            }
            if (threadToStop != null) {
                stopBackgroundThreadInstance(threadToStop);
            }
            if (previewSurfaceToRelease != null) {
                try { previewSurfaceToRelease.release(); } catch (Exception ignored) {}
            }
            for (Surface pendingPreview : pendingPreviewSurfacesToRelease) {
                if (pendingPreview != null && pendingPreview != previewSurfaceToRelease) {
                    try { pendingPreview.release(); } catch (Exception ignored) {}
                }
            }
            if (imageReaderToClose != null) {
                try { imageReaderToClose.close(); } catch (Exception ignored) {}
            }
            if (callback != null) {
                callback.onCameraClosed(cameraId);
            }
            return;
        }

        if (await && closeFuture != null) {
            try {
                closeFuture.get(Math.max(1L, timeoutMs), java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                AppLog.w(TAG, "Camera " + cameraId + " interrupted while awaiting close");
            } catch (Exception e) {
                AppLog.w(TAG, "Camera " + cameraId + " timed out or failed awaiting close: " + e.getMessage());
            }
        }
    }

    /**
     * 获取预览的 SurfaceTexture（用于全屏预览对话框）
     */
    public android.graphics.SurfaceTexture getPreviewSurfaceTexture() {

        if (textureView != null && textureView.isAvailable()) {
            return textureView.getSurfaceTexture();
        }
        return null;
    }

    /**
     * 恢复主界面预览的 SurfaceTexture（全屏预览关闭时调用）
     */
    public void restoreMainPreviewSurfaceTexture() {

        if (textureView != null && textureView.isAvailable()) {
            android.graphics.SurfaceTexture st = textureView.getSurfaceTexture();
            if (st != null) {
                android.util.Size previewSize = this.previewSize;
                if (previewSize != null) {
                    st.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
                }
                textureView.setSurfaceTexture(st);
                AppLog.d(TAG, "Camera " + cameraId + " restored main preview SurfaceTexture");
            }
        }
    }

    /**
     * 设置全屏预览的 Surface（用于全屏预览对话框）
     * 在鱼眼模式下，将 Surface 添加到 FisheyeCorrector 的附加输出
     * 在非鱼眼模式下，需要重建 session 来添加新的 Surface
     */
    public void setFullscreenPreviewSurface(Surface surface) {
        setFullscreenPreviewSurface(surface, null);
    }

    /**
     * 设置全屏预览的 Surface 和 SurfaceTexture（用于全屏预览对话框）
     * 在鱼眼模式下，将 Surface 添加到 FisheyeCorrector 的附加输出
     * 在非鱼眼模式下，需要重建 session 来添加新的 Surface
     */
    public void setFullscreenPreviewSurface(Surface surface, android.graphics.SurfaceTexture surfaceTexture) {
        AppLog.d(TAG, "Camera " + cameraId + " setFullscreenPreviewSurface called, surface=" + surface +
                ", isValid=" + (surface != null && surface.isValid()) +
                ", fisheyeMode=" + (false));

        this.fullscreenPreviewSurface = surface;
        this.fullscreenPreviewSurfaceTexture = surfaceTexture;

        if (surface == null) {
            AppLog.d(TAG, "Fullscreen preview surface is null for camera " + cameraId);
            return;
        }

        if (!surface.isValid()) {
            AppLog.e(TAG, "Camera " + cameraId + " fullscreen preview surface is NOT valid!");
            return;
        }

        {
            AppLog.d(TAG, "Camera " + cameraId + " recreating session for fullscreen preview surface");
            recreateSession(true);
        }
    }

    private boolean tryDynamicSurfaceAddFullscreen(Surface surface) {
        synchronized (sessionLock) {
            if (isConfiguring || isSessionClosing) return false;
        }
        if (captureSession == null || activePreviewConfig == null || currentRequestBuilder == null) {
            return false;
        }
        if (surface == null || !surface.isValid()) return false;
        java.util.List<Surface> configuredSurfaces = activePreviewConfig.getSurfaces();
        if (configuredSurfaces != null && configuredSurfaces.contains(surface)) {
            AppLog.d(TAG, "Camera " + cameraId + " surface already in OutputConfiguration, skip dynamic add");
            return true;
        }

        try {
            activePreviewConfig.addSurface(surface);
            captureSession.finalizeOutputConfigurations(
                    java.util.Collections.singletonList(activePreviewConfig));
            currentRequestBuilder.addTarget(surface);
            captureSession.setRepeatingRequest(
                    currentRequestBuilder.build(), activeCaptureCallback, backgroundHandler);
            AppLog.d(TAG, "Camera " + cameraId + " dynamic fullscreen surface ADD succeeded");
            return true;
        } catch (Exception e) {
            AppLog.w(TAG, "Camera " + cameraId + " dynamic fullscreen surface add failed: " + e.getMessage());
            try { activePreviewConfig.removeSurface(surface); } catch (Exception ignored) {}
            try { currentRequestBuilder.removeTarget(surface); } catch (Exception ignored) {}
            return false;
        }
    }

    private boolean tryDynamicSurfaceRemoveFullscreen(Surface surface) {
        synchronized (sessionLock) {
            if (isConfiguring || isSessionClosing) return false;
        }
        if (captureSession == null || activePreviewConfig == null || currentRequestBuilder == null) {
            return false;
        }
        if (surface == null) return false;

        try {
            currentRequestBuilder.removeTarget(surface);
            activePreviewConfig.removeSurface(surface);
            captureSession.finalizeOutputConfigurations(
                    java.util.Collections.singletonList(activePreviewConfig));
            captureSession.setRepeatingRequest(
                    currentRequestBuilder.build(), activeCaptureCallback, backgroundHandler);
            AppLog.d(TAG, "Camera " + cameraId + " dynamic fullscreen surface REMOVE succeeded");
            return true;
        } catch (Exception e) {
            AppLog.w(TAG, "Camera " + cameraId + " dynamic fullscreen surface remove failed: " + e.getMessage());
            return false;
        }
    }

    /**
     * 清除全屏预览的 Surface
     */
    public void clearFullscreenPreviewSurface() {
        final Surface surfaceToRemove = this.fullscreenPreviewSurface;
        if (surfaceToRemove == null) {
            AppLog.d(TAG, "Fullscreen preview surface already null for camera " + cameraId);
            return;
        }
        this.fullscreenPreviewSurface = null;
        this.fullscreenPreviewSurfaceTexture = null;

        {
            AppLog.d(TAG, "Camera " + cameraId + " recreating session to remove fullscreen preview surface");
            if (backgroundHandler != null) {
                backgroundHandler.postDelayed(() -> recreateSession(true), 100);
            } else {
                recreateSession(true);
            }
        }
        AppLog.d(TAG, "Camera " + cameraId + " fullscreen preview surface cleared");
    }

    /**
     * 手动触发重连（重置重连计数）
     */
    public void reconnect() {
        // 如果不是主实例，不执行重连操作
        if (!isPrimaryInstance) {
            AppLog.d(TAG, "Camera " + cameraId + " (" + cameraPosition + ") is SECONDARY instance, skipping reconnect");
            return;
        }
        
        synchronized (reconnectLock) {
            AppLog.d(TAG, "Camera " + cameraId + " manual reconnect requested (PRIMARY instance)");
            
            // 取消所有待执行的重连任务
            if (reconnectRunnable != null && backgroundHandler != null) {
                backgroundHandler.removeCallbacks(reconnectRunnable);
                reconnectRunnable = null;
            }
            
            reconnectAttempts = 0;
            shouldReconnect = true;
            isReconnecting = false;
        }
        closeCamera();
        openCamera();
    }

    /**
     * 检查摄像头是否已连接
     */
    public boolean isConnected() {
        return cameraDevice != null;
    }

    /**
     * 生命周期：暂停摄像头（App退到后台时调用）
     * 暂停时不会触发自动重连，因为是主动暂停
     */
    public void pauseByLifecycle() {
        // 如果不是主实例，不执行暂停操作
        if (!isPrimaryInstance) {
            AppLog.d(TAG, "Camera " + cameraId + " (" + cameraPosition + ") is SECONDARY instance, skipping pauseByLifecycle");
            return;
        }
        
        synchronized (reconnectLock) {
            AppLog.d(TAG, "Camera " + cameraId + " paused by lifecycle (PRIMARY instance)");
            isPausedByLifecycle = true;
            shouldReconnect = false;  // 禁用自动重连，因为是主动暂停
            isReconnecting = false;  // 清除重连状态
            
            // 取消所有待执行的重连任务
            if (reconnectRunnable != null && backgroundHandler != null) {
                backgroundHandler.removeCallbacks(reconnectRunnable);
                reconnectRunnable = null;
            }
        }
        closeCamera();
    }

    /**
     * 生命周期：恢复摄像头（App返回前台时调用）
     * 如果摄像头之前是暂停状态，会自动重新打开
     */
    public void resumeByLifecycle() {
        // 如果不是主实例，不执行恢复操作
        if (!isPrimaryInstance) {
            AppLog.d(TAG, "Camera " + cameraId + " (" + cameraPosition + ") is SECONDARY instance, skipping resumeByLifecycle");
            return;
        }
        
        boolean shouldOpen = false;
        synchronized (reconnectLock) {
            AppLog.d(TAG, "Camera " + cameraId + " resume by lifecycle (PRIMARY instance)");
            if (isPausedByLifecycle) {
                isPausedByLifecycle = false;
                reconnectAttempts = 0;  // 重置重连计数
                shouldReconnect = true;  // 启用自动重连
                isReconnecting = false;  // 清除重连状态
                shouldOpen = true;
                
                // 取消所有待执行的重连任务
                if (reconnectRunnable != null && backgroundHandler != null) {
                    backgroundHandler.removeCallbacks(reconnectRunnable);
                    reconnectRunnable = null;
                }
            }
        }
        if (shouldOpen) {
            openCamera();
        }
    }

    /**
     * 强制重新打开摄像头（用于从后台返回前台时）
     * 即使摄像头当前是连接状态，也会重新打开
     */
    public void forceReopen() {
        // 如果不是主实例，不执行重开操作
        if (!isPrimaryInstance) {
            AppLog.d(TAG, "Camera " + cameraId + " (" + cameraPosition + ") is SECONDARY instance, skipping forceReopen");
            return;
        }
        
        synchronized (reconnectLock) {
            AppLog.d(TAG, "Camera " + cameraId + " force reopen requested (PRIMARY instance)");
            
            // 取消所有待执行的重连任务
            if (reconnectRunnable != null && backgroundHandler != null) {
                backgroundHandler.removeCallbacks(reconnectRunnable);
                reconnectRunnable = null;
            }
            
            // 重置状态
            reconnectAttempts = 0;
            configFailRetryCount = 0;
            shouldReconnect = true;
            isReconnecting = false;
            isOpening = true;
            final long openGen;
            synchronized (lifecycleLock) {
                openGen = ++lifecycleGeneration;
                activeOpenGeneration = openGen;
            }
            
            cleanupSessionStateBeforeDeviceReset();

            // 关闭现有连接
            if (cameraDevice != null) {
                try {
                    cameraDevice.close();
                    cameraDevice = null;
                } catch (Exception e) {
                    AppLog.d(TAG, "Camera " + cameraId + " ignored exception during device close: " + e.getMessage());
                }
            }
            
            // 延迟重新打开，避免立即操作
            if (backgroundHandler != null) {
                backgroundHandler.postDelayed(() -> {
                    synchronized (reconnectLock) {
                        if (!isOpenGenerationActive(openGen) || !shouldReconnect) {
                            isOpening = false;
                            return;
                        }
                        try {
                            // 验证摄像头ID是否存在
                            String[] availableCameraIds = cameraManager.getCameraIdList();
                            boolean cameraExists = false;
                            for (String id : availableCameraIds) {
                                if (id.equals(cameraId)) {
                                    cameraExists = true;
                                    break;
                                }
                            }
                            
                            if (!cameraExists) {
                                AppLog.e(TAG, "Camera ID " + cameraId + " does not exist anymore. Available IDs: " +
                                         java.util.Arrays.toString(availableCameraIds));
                                shouldReconnect = false;
                                isOpening = false;
                                return;
                            }
                            
                            // 验证摄像头是否真正可用
                            try {
                                getCameraCharacteristics();
                            } catch (Exception e) {
                                AppLog.e(TAG, "Camera " + cameraId + " failed to get characteristics - camera may be invalid", e);
                                shouldReconnect = false;
                                isOpening = false;
                                return;
                            }
                            
                            cameraManager.openCamera(cameraId, buildStateCallback(openGen), backgroundHandler);
                            AppLog.d(TAG, "Camera " + cameraId + " force reopen initiated");
                        } catch (CameraAccessException e) {
                            isOpening = false;
                            AppLog.e(TAG, "Failed to force reopen camera " + cameraId, e);
                            if (shouldReconnect) {
                                scheduleReconnect();
                            }
                        } catch (SecurityException e) {
                            isOpening = false;
                            AppLog.e(TAG, "No camera permission during force reopen", e);
                        } catch (IllegalArgumentException e) {
                            isOpening = false;
                            AppLog.e(TAG, "Camera " + cameraId + " invalid argument - camera may be virtual/invalid", e);
                            shouldReconnect = false;
                        } catch (RuntimeException e) {
                            isOpening = false;
                            AppLog.e(TAG, "Camera " + cameraId + " runtime exception - camera may be virtual/invalid", e);
                            shouldReconnect = false;
                        }
                    }
                }, 300);  // 延迟300ms，给系统时间释放资源
            } else {
                isOpening = false;
                // 如果后台线程不存在，重新启动
                startBackgroundThread();
                if (backgroundHandler != null) {
                    backgroundHandler.postDelayed(() -> {
                        if (isGenerationCurrent(openGen)) {
                            openCamera();
                        }
                    }, 300);
                }
            }
        }
    }
    
    /**
     * 获取曝光补偿范围
     * @return 曝光补偿范围 [min, max]，如果不支持返回 null
     */
    public Range<Integer> getExposureCompensationRange() {
        try {
            CameraCharacteristics chars = getCameraCharacteristics();
            if (chars != null) {
                return chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE);
            }
        } catch (Exception e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to get exposure compensation range", e);
        }
        return null;
    }
    
    /**
     * 获取曝光补偿步长
     * @return 曝光补偿步长（EV 单位），如果不支持返回 null
     */
    public android.util.Rational getExposureCompensationStep() {
        try {
            CameraCharacteristics chars = getCameraCharacteristics();
            if (chars != null) {
                return chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP);
            }
        } catch (Exception e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to get exposure compensation step", e);
        }
        return null;
    }
    
    /**
     * 获取支持的白平衡模式
     * @return 支持的白平衡模式数组，如果不支持返回 null
     */
    public int[] getSupportedAwbModes() {
        try {
            CameraCharacteristics chars = getCameraCharacteristics();
            if (chars != null) {
                return chars.get(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES);
            }
        } catch (Exception e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to get supported AWB modes", e);
        }
        return null;
    }
    
    /**
     * 获取支持的色调映射模式
     * @return 支持的色调映射模式数组，如果不支持返回 null
     */
    public int[] getSupportedTonemapModes() {
        try {
            CameraCharacteristics chars = getCameraCharacteristics();
            if (chars != null) {
                return chars.get(CameraCharacteristics.TONEMAP_AVAILABLE_TONE_MAP_MODES);
            }
        } catch (Exception e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to get supported tonemap modes", e);
        }
        return null;
    }
    
    /**
     * 获取支持的边缘增强模式
     * @return 支持的边缘增强模式数组，如果不支持返回 null
     */
    public int[] getSupportedEdgeModes() {
        try {
            CameraCharacteristics chars = getCameraCharacteristics();
            if (chars != null) {
                return chars.get(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES);
            }
        } catch (Exception e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to get supported edge modes", e);
        }
        return null;
    }
    
    /**
     * 获取支持的降噪模式
     * @return 支持的降噪模式数组，如果不支持返回 null
     */
    public int[] getSupportedNoiseReductionModes() {
        try {
            CameraCharacteristics chars = getCameraCharacteristics();
            if (chars != null) {
                return chars.get(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES);
            }
        } catch (Exception e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to get supported noise reduction modes", e);
        }
        return null;
    }
    
    /**
     * 获取支持的特效模式
     * @return 支持的特效模式数组，如果不支持返回 null
     */
    public int[] getSupportedEffectModes() {
        try {
            CameraCharacteristics chars = getCameraCharacteristics();
            if (chars != null) {
                return chars.get(CameraCharacteristics.CONTROL_AVAILABLE_EFFECTS);
            }
        } catch (Exception e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to get supported effect modes", e);
        }
        return null;
    }
    
    /**
     * 获取摄像头特性（带缓存）
     */
    private CameraCharacteristics getCameraCharacteristics() {
        if (cameraCharacteristics != null) {
            return cameraCharacteristics;
        }
        
        try {
            cameraCharacteristics = cameraManager.getCameraCharacteristics(cameraId);
            return cameraCharacteristics;
        } catch (CameraAccessException e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to get characteristics", e);
            return null;
        }
    }
    
    /**
     * 检查模式是否在支持列表中
     */
    private boolean isModeSupported(int[] supportedModes, int mode) {
        if (supportedModes == null) {
            return false;
        }
        for (int supported : supportedModes) {
            if (supported == mode) {
                return true;
            }
        }
        return false;
    }
    
    /**
     * 获取当前请求构建器（用于外部调试）
     */
    public CaptureRequest.Builder getCurrentRequestBuilder() {
        return currentRequestBuilder;
    }
    
    /**
     * 从 CaptureResult 读取相机实际使用的参数
     */
    private void readActualParamsFromResult(TotalCaptureResult result) {
        try {
            // 曝光补偿
            Integer exposure = result.get(TotalCaptureResult.CONTROL_AE_EXPOSURE_COMPENSATION);
            if (exposure != null) {
                actualExposureCompensation = exposure;
            }
            
            // 白平衡模式
            Integer awb = result.get(TotalCaptureResult.CONTROL_AWB_MODE);
            if (awb != null) {
                actualAwbMode = awb;
            }
            
            // 边缘增强模式
            Integer edge = result.get(TotalCaptureResult.EDGE_MODE);
            if (edge != null) {
                actualEdgeMode = edge;
            }
            
            // 降噪模式
            Integer noise = result.get(TotalCaptureResult.NOISE_REDUCTION_MODE);
            if (noise != null) {
                actualNoiseReductionMode = noise;
            }
            
            // 特效模式
            Integer effect = result.get(TotalCaptureResult.CONTROL_EFFECT_MODE);
            if (effect != null) {
                actualEffectMode = effect;
            }
            
            // 色调映射模式
            Integer tonemap = result.get(TotalCaptureResult.TONEMAP_MODE);
            if (tonemap != null) {
                actualTonemapMode = tonemap;
            }
            
            AppLog.d(TAG, "Camera " + cameraId + " actual params: exposure=" + actualExposureCompensation +
                    ", awb=" + actualAwbMode + ", edge=" + actualEdgeMode + 
                    ", noise=" + actualNoiseReductionMode + ", effect=" + actualEffectMode +
                    ", tonemap=" + actualTonemapMode);
        } catch (Exception e) {
            AppLog.e(TAG, "Camera " + cameraId + " failed to read actual params", e);
        }
    }
    
    // ==================== 获取实际参数的方法 ====================
    
    /**
     * 获取相机实际使用的曝光补偿值
     */
    public int getActualExposureCompensation() {
        return actualExposureCompensation;
    }
    
    /**
     * 获取相机实际使用的白平衡模式
     */
    public int getActualAwbMode() {
        return actualAwbMode;
    }
    
    /**
     * 获取相机实际使用的边缘增强模式
     */
    public int getActualEdgeMode() {
        return actualEdgeMode;
    }
    
    /**
     * 获取相机实际使用的降噪模式
     */
    public int getActualNoiseReductionMode() {
        return actualNoiseReductionMode;
    }
    
    /**
     * 获取相机实际使用的特效模式
     */
    public int getActualEffectMode() {
        return actualEffectMode;
    }
    
    /**
     * 获取相机实际使用的色调映射模式
     */
    public int getActualTonemapMode() {
        return actualTonemapMode;
    }
    
    /**
     * 是否已读取过实际参数
     */
    public boolean hasActualParams() {
        return hasReadActualParams;
    }
}
