package com.kooo.evcam;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import com.kooo.evcam.blindspot.BlindSpotCorrectionMath;
import com.kooo.evcam.blindspot.BlindSpotPlacement;
import com.kooo.evcam.blindspot.CameraMirrorPolicy;
import com.kooo.evcam.blindspot.MirrorTarget;
import com.kooo.evcam.camera.ImageAdjustmentConfig;
import com.kooo.evcam.camera.RecordingSoundPlayer;
import com.kooo.evcam.camera.VehicleStatusWatermark;
import com.kooo.evcam.config.BlindSpotConfig;
import com.kooo.evcam.config.RecordingConfig;
import com.kooo.evcam.ui.PreviewPresentation;
import com.kooo.evcam.vehicle.GearShiftPopupCoordinator;
import com.kooo.evcam.vehicle.VehicleSignalCategory;
import com.kooo.evcam.vehicle.rule.VehicleTriggerRule;

/**
 * 应用配置管理类
 * 管理应用级别的配置项
 */
public class AppConfig implements CameraMirrorPolicy.Store {
    private static final String TAG = "AppConfig";
    private static final String PREF_NAME = "app_config";
    
    // 配置项键名
    private static final String KEY_FIRST_LAUNCH = "first_launch";  // 首次启动标记
    private static final String KEY_MAIN_PREVIEW_ENABLED = "main_preview_enabled";
    private static final String KEY_E5_THREE_CAMERA_PROFILE = "e5_three_camera_profile_applied";
    private static final String KEY_DEVICE_NICKNAME = "device_nickname";  // 设备识别名称（用于日志上传）
    private static final String KEY_AUTO_START_ON_BOOT = "auto_start_on_boot";  // 开机自启动
    private static final String KEY_AUTO_START_RECORDING = "auto_start_recording";  // 启动自动录制
    private static final String KEY_SCREEN_OFF_RECORDING = "screen_off_recording";  // 息屏录制（锁车录制）
    private static final String KEY_KEEP_ALIVE_ENABLED = "keep_alive_enabled";  // 保活服务
    private static final String KEY_PREVENT_SLEEP_ENABLED = "prevent_sleep_enabled";  // 防止休眠（持续WakeLock）
    private static final String KEY_RECORDING_MODE = "recording_mode";  // 录制模式
    
    // 存储位置配置
    private static final String KEY_STORAGE_LOCATION = "storage_location";  // 存储位置
    private static final String KEY_CUSTOM_SD_CARD_PATH = "custom_sd_card_path";  // 手动设置的U盘路径
    private static final String KEY_LAST_DETECTED_SD_PATH = "last_detected_sd_path";  // 上次自动检测到的U盘路径（缓存）
    
    // 存储位置常量
    public static final String STORAGE_INTERNAL = "internal";  // 内部存储（默认）
    public static final String STORAGE_EXTERNAL_SD = "external_sd";  // U盘
    
    // U盘回退提示标志（每次冷启动后重置）
    private static boolean sdFallbackShownThisSession = false;
    
    // 悬浮窗配置
    private static final String KEY_FLOATING_WINDOW_ENABLED = "floating_window_enabled";  // 悬浮窗开关
    private static final String KEY_FLOATING_WINDOW_SIZE = "floating_window_size";  // 悬浮窗大小
    private static final String KEY_FLOATING_WINDOW_ALPHA = "floating_window_alpha";  // 悬浮窗透明度
    private static final String KEY_FLOATING_WINDOW_X = "floating_window_x";  // 悬浮窗X位置
    private static final String KEY_FLOATING_WINDOW_Y = "floating_window_y";  // 悬浮窗Y位置
    
    // 存储清理配置
    private static final String KEY_VIDEO_STORAGE_LIMIT_GB = "video_storage_limit_gb";  // 视频存储限制（GB）
    private static final String KEY_PHOTO_STORAGE_LIMIT_GB = "photo_storage_limit_gb";  // 图片存储限制（GB）
    
    // 分段录制配置
    private static final String KEY_SEGMENT_DURATION_MINUTES = "segment_duration_minutes";  // 分段时长（分钟）
    
    // 录制状态显示配置
    private static final String KEY_RECORDING_STATS_ENABLED = "recording_stats_enabled";  // 录制状态显示开关
    
    // 补盲功能全局开关
    private static final String KEY_BLIND_SPOT_GLOBAL_ENABLED = "blind_spot_global_enabled";  // 补盲功能总开关
    
          // 左视悬浮窗宽度
        // 左视悬浮窗高度
                  // 左视悬浮窗X位置
                  // 左视悬浮窗Y位置
        // 右视悬浮窗宽度
      // 右视悬浮窗高度
                // 右视悬浮窗X位置
                // 右视悬浮窗Y位置

    
    // 补盲选项配置 (原副屏显示)
    private static final String KEY_SECONDARY_DISPLAY_ENABLED = "secondary_display_enabled";  // 副屏显示开关
    private static final String KEY_SECONDARY_DISPLAY_CAMERA = "secondary_display_camera";    // 副屏显示的摄像头位置
    private static final String KEY_SECONDARY_DISPLAY_ID = "secondary_display_id";            // 副屏 Display ID
    private static final String KEY_SECONDARY_DISPLAY_X = "secondary_display_x";              // 副屏位置X
    private static final String KEY_SECONDARY_DISPLAY_Y = "secondary_display_y";              // 副屏位置Y
    private static final String KEY_SECONDARY_DISPLAY_WIDTH = "secondary_display_width";      // 副屏宽度
    private static final String KEY_SECONDARY_DISPLAY_HEIGHT = "secondary_display_height";    // 副屏高度
    private static final String KEY_SECONDARY_DISPLAY_ROTATION = "secondary_display_rotation"; // 副屏旋转角度
    private static final String KEY_SECONDARY_DISPLAY_BORDER = "secondary_display_border";    // 是否显示白边框
    private static final String KEY_SECONDARY_DISPLAY_ORIENTATION = "secondary_display_orientation"; // 屏幕方向（0/90/180/270）
    private static final String KEY_SECONDARY_DISPLAY_ALPHA = "secondary_display_alpha"; // 副屏补盲悬浮窗透明度（0-100）

    // 主屏悬浮窗配置 (补盲选项新增)
    private static final String KEY_MAIN_FLOATING_ENABLED = "main_floating_enabled";          // 主屏悬浮窗开关
    private static final String KEY_MAIN_FLOATING_CAMERA = "main_floating_camera";            // 主屏悬浮窗摄像头
    private static final String KEY_MAIN_FLOATING_X = "main_floating_x";                      // 主屏悬浮窗X位置
    private static final String KEY_MAIN_FLOATING_Y = "main_floating_y";                      // 主屏悬浮窗Y位置
    private static final String KEY_MAIN_FLOATING_WIDTH = "main_floating_width";              // 主屏悬浮窗宽度
    private static final String KEY_MAIN_FLOATING_HEIGHT = "main_floating_height";            // 主屏悬浮窗高度

    private static final String KEY_MJPEG_STREAM_ENABLED = "mjpeg_stream_enabled";            // 总开关
    private static final String KEY_MJPEG_STREAM_CAMERA = "mjpeg_stream_camera";              // 推流摄像头位置 front/back/left/right
    private static final String KEY_MJPEG_STREAM_PORT = "mjpeg_stream_port";                  // 服务端监听端口
    private static final String KEY_MJPEG_STREAM_WIDTH = "mjpeg_stream_width";                // 输出宽度
    private static final String KEY_MJPEG_STREAM_HEIGHT = "mjpeg_stream_height";              // 输出高度
    private static final String KEY_MJPEG_STREAM_QUALITY = "mjpeg_stream_quality";            // JPEG 质量 1-95
    private static final String KEY_MJPEG_STREAM_PAN_X = "mjpeg_stream_pan_x";                // 位置偏移 X [0,1]
    private static final String KEY_MJPEG_STREAM_PAN_Y = "mjpeg_stream_pan_y";                // 位置偏移 Y [0,1]
    private static final String KEY_MJPEG_STREAM_COVER_SCALE = "mjpeg_stream_cover_scale";    // 覆盖缩放倍数 ≥1.0
    private static final String KEY_MJPEG_STREAM_LINKAGE_MODE = "mjpeg_stream_linkage_mode";  // 联动补盲模式（跟随转向灯/车门切换摄像头）
    private static final String KEY_MJPEG_STREAM_PROTOCOL = "mjpeg_stream_protocol";          // 传输协议：HTTP/TCP/UDP/RTP
    private static final String KEY_MJPEG_STREAM_MODE = "mjpeg_stream_mode";                  // 模式：SERVER/CLIENT
    private static final String KEY_MJPEG_STREAM_CLIENT_HOST = "mjpeg_stream_client_host";    // 客户端模式：ESP32 IP
    private static final String KEY_MJPEG_STREAM_CLIENT_PORT = "mjpeg_stream_client_port";    // 客户端模式：ESP32 端口
    private static final String KEY_MJPEG_STREAM_AUTO_DISCOVER = "mjpeg_stream_auto_discover"; // 客户端模式：自动发现

    // 转向灯联动配置 (补盲选项新增)
    private static final String KEY_TURN_SIGNAL_LINKAGE_ENABLED = "turn_signal_linkage_enabled"; // 转向灯联动开关
    private static final String KEY_TURN_SIGNAL_TIMEOUT = "turn_signal_timeout";               // 转向灯熄灭后延迟消失时间 (秒)
    
    private static final String KEY_TURN_SIGNAL_REUSE_MAIN_FLOATING = "turn_signal_reuse_main_floating"; // 是否复用主屏悬浮窗
    private static final String KEY_TURN_SIGNAL_FLOATING_X = "turn_signal_floating_x";          // 独立补盲悬浮窗X
    private static final String KEY_TURN_SIGNAL_FLOATING_Y = "turn_signal_floating_y";          // 独立补盲悬浮窗Y
    private static final String KEY_TURN_SIGNAL_FLOATING_WIDTH = "turn_signal_floating_width";  // 独立补盲悬浮窗宽度
    private static final String KEY_TURN_SIGNAL_FLOATING_HEIGHT = "turn_signal_floating_height"; // 独立补盲悬浮窗高度
    private static final String KEY_TURN_SIGNAL_FLOATING_ROTATION = "turn_signal_floating_rotation"; // 独立补盲悬浮窗旋转
    private static final String KEY_TURN_SIGNAL_CUSTOM_LEFT_TRIGGER_LOG = "turn_signal_custom_left_trigger_log"; // 左转向灯触发log关键字
    private static final String KEY_TURN_SIGNAL_CUSTOM_RIGHT_TRIGGER_LOG = "turn_signal_custom_right_trigger_log"; // 右转向灯触发log关键字
    private static final String KEY_TURN_SIGNAL_TRIGGER_MODE = "turn_signal_trigger_mode"; // 转向灯触发模式
    private static final String KEY_TURN_SIGNAL_PRESET_SELECTION = "turn_signal_preset_selection"; // 用户选择的预设选项（博越L/L6L7等）

    // 转向灯触发模式常量
    public static final String TRIGGER_MODE_LOGCAT = "logcat";            // Logcat 日志触发
    public static final String TRIGGER_MODE_VHAL_GRPC = "vhal_grpc";      // 车辆API 触发（银河E5/26款星舰7，默认）
    public static final String TRIGGER_MODE_CAR_SIGNAL_MANAGER = "car_signal_manager"; // CarSignalManager API 触发（银河L6/L7）
    
    // 兼容性别名（保持向后兼容）
    public static final String TRIGGER_MODE_CAR_API = TRIGGER_MODE_VHAL_GRPC;

    // 全景影像避让配置
    private static final String KEY_AVM_AVOIDANCE_ENABLED = "avm_avoidance_enabled";  // 全景影像避让开关
    private static final String KEY_AVM_AVOIDANCE_ACTIVITY = "avm_avoidance_activity"; // 全景影像避让的Activity名
    
    // 中转写入配置
    private static final String KEY_RELAY_WRITE_ENABLED = "relay_write_enabled";  // 中转写入开关（U盘存储时）


    // 桌面悬浮模拟按钮 (补盲选项新增)
     // 悬浮模拟按钮开关
                 // 悬浮模拟按钮X
                 // 悬浮模拟按钮Y

    // 补盲悬浮窗动效
    private static final String KEY_BLIND_SPOT_USE_SAME_SIDE = "blind_spot_use_same_side_position";
    private static final String KEY_BLIND_SPOT_RAIN_NIGHT = "blind_spot_rain_night_enabled";
    private static final String KEY_BLIND_SPOT_PLACEMENT_PREFIX = "blind_spot_placement_";
    private static final String KEY_BLIND_SPOT_DISPLAY_TARGET = "blind_spot_editor_display_target"; // -1=主屏, >=0/PICK_ID=副屏或EVCC
    private static final String KEY_MAIN_BLIND_SPOT_ENABLED = "main_blind_spot_enabled";
    private static final String KEY_BLIND_SPOT_SCREEN_PREFIX = "blind_spot_screen_";

    public static final String BLIND_SPOT_OUTPUT_MAIN_ONLY = "main_only";
    public static final String BLIND_SPOT_OUTPUT_SECONDARY_ONLY = "secondary_only";
    public static final String BLIND_SPOT_OUTPUT_BOTH = "both";

    // 主屏悬浮窗比例锁定
    private static final String KEY_MAIN_FLOATING_ASPECT_RATIO_LOCKED = "main_floating_aspect_ratio_locked";

    // 主屏悬浮窗长按拖动
    private static final String KEY_MAIN_FLOATING_LONG_PRESS_DRAG = "main_floating_long_press_drag";

    // 补盲画面矫正 (Matrix)
    private static final String KEY_BLIND_SPOT_CORRECTION_ENABLED = "blind_spot_correction_enabled";
    private static final String KEY_BLIND_SPOT_CORRECTION_PREFIX = "blind_spot_correction_";
    
    // 预览画面矫正配置

    // 时间角标配置
    private static final String KEY_TIMESTAMP_WATERMARK_ENABLED = "timestamp_watermark_enabled";  // 时间角标开关
    private static final String KEY_VEHICLE_STATUS_WATERMARK = "vehicle_status_watermark";

    // T05: 3.1 方案 A 帧率与预览限帧
    private static final String KEY_TARGET_RECORDING_FPS = "target_recording_fps";
    private static final String KEY_PREVIEW_FPS_LIMIT = "preview_fps_limit";

    // T05: 3.2 画面调节（独立总开关直通旁路）
    private static final String KEY_VIDEO_IMAGE_ADJUST_ENABLED = "video_image_adjust_enabled";
    private static final String KEY_VIDEO_IMAGE_QUALITY_PERCENT = "video_image_quality_percent";
    private static final String KEY_VIDEO_IMAGE_BRIGHTNESS_PERCENT = "video_image_brightness_percent";
    private static final String KEY_VIDEO_IMAGE_CONTRAST_PERCENT = "video_image_contrast_percent";
    private static final String KEY_VIDEO_IMAGE_SATURATION_PERCENT = "video_image_saturation_percent";
    private static final String KEY_VIDEO_IMAGE_CROP_PREFIX = "video_image_crop_percent_";

    // T05/包D: 3.3 显示（独立水印开关 + 自定义文字 + 位置 + 样式）
    private static final String KEY_WATERMARK_CUSTOM_TEXT_ENABLED = "watermark_custom_text_enabled";
    private static final String KEY_WATERMARK_CUSTOM_TEXT = "watermark_custom_text";
    private static final String KEY_WATERMARK_SPEED_ENABLED = "watermark_speed_enabled";
    private static final String KEY_WATERMARK_GEAR_TURN_ENABLED = "watermark_gear_turn_enabled";
    private static final String KEY_WATERMARK_GEAR_ENABLED = "watermark_gear_enabled";
    private static final String KEY_WATERMARK_TURN_SIGNAL_ENABLED = "watermark_turn_signal_enabled";
    private static final String KEY_WATERMARK_INDEPENDENT_MIGRATED = "watermark_independent_switches_migrated";
    private static final String KEY_VIDEO_WATERMARK_POSITION = "video_watermark_position";
    private static final String KEY_VIDEO_WATERMARK_STYLE = "video_watermark_style";

    // T05: 3.4 提示音（开始/结束录制音效）
    private static final String KEY_RECORD_START_SOUND_MODE = "recording_start_sound_mode";
    private static final String KEY_RECORD_STOP_SOUND_MODE = "recording_stop_sound_mode";
    private static final String KEY_RECORD_START_SOUND_PATH = "recording_start_sound_path";
    private static final String KEY_RECORD_STOP_SOUND_PATH = "recording_stop_sound_path";

    // 视频编码器配置
    private static final String KEY_FORCE_H264_ENCODING = "force_h264_encoding";  // 强制使用 H.264 编码器（关闭默认使用 H.265/HEVC）
    private static final String KEY_DIRECT_CODEC_INPUT_ENABLED = "direct_codec_input_enabled";  // 无水印无调色直连编码跳过 GL 开关
    
    // 录制摄像头选择配置
    private static final String KEY_RECORDING_CAMERA_FRONT_ENABLED = "recording_camera_front_enabled";  // 前摄像头参与录制
    private static final String KEY_RECORDING_CAMERA_BACK_ENABLED = "recording_camera_back_enabled";    // 后摄像头参与录制
    private static final String KEY_RECORDING_CAMERA_LEFT_ENABLED = "recording_camera_left_enabled";    // 左摄像头参与录制
    private static final String KEY_RECORDING_CAMERA_RIGHT_ENABLED = "recording_camera_right_enabled";  // 右摄像头参与录制
    
    // 摄像头画面显示配置（与录制开关分离）
    private static final String KEY_CAMERA_FRONT_VISIBLE = "camera_front_visible";  // 前摄像头画面显示
    private static final String KEY_CAMERA_BACK_VISIBLE = "camera_back_visible";    // 后摄像头画面显示
    private static final String KEY_CAMERA_LEFT_VISIBLE = "camera_left_visible";    // 左摄像头画面显示
    private static final String KEY_CAMERA_RIGHT_VISIBLE = "camera_right_visible";  // 右摄像头画面显示
    
    private static final String KEY_EXPOSURE_COMPENSATION = "exposure_compensation";  // 曝光补偿值
    private static final String KEY_AWB_MODE = "awb_mode";  // 白平衡模式
    private static final String KEY_TONEMAP_MODE = "tonemap_mode";  // 色调映射模式
    private static final String KEY_EDGE_MODE = "edge_mode";  // 边缘增强模式
    private static final String KEY_NOISE_REDUCTION_MODE = "noise_reduction_mode";  // 降噪模式
    private static final String KEY_EFFECT_MODE = "effect_mode";  // 特效模式
    private static final String KEY_SCENE_MODE = "scene_mode";  // 场景模式
    
    // 白平衡模式常量（对应 CameraMetadata.CONTROL_AWB_MODE_*）
    public static final int AWB_MODE_DEFAULT = -1;  // 默认（不设置）
    public static final int AWB_MODE_AUTO = 1;  // 自动
    public static final int AWB_MODE_INCANDESCENT = 2;  // 白炽灯
    public static final int AWB_MODE_FLUORESCENT = 3;  // 荧光灯
    public static final int AWB_MODE_WARM_FLUORESCENT = 4;  // 暖荧光灯
    public static final int AWB_MODE_DAYLIGHT = 5;  // 日光
    public static final int AWB_MODE_CLOUDY_DAYLIGHT = 6;  // 阴天
    public static final int AWB_MODE_TWILIGHT = 7;  // 黄昏
    public static final int AWB_MODE_SHADE = 8;  // 阴影
    
    // 色调映射模式常量（对应 CameraMetadata.TONEMAP_MODE_*）
    public static final int TONEMAP_MODE_DEFAULT = -1;  // 默认（不设置）
    public static final int TONEMAP_MODE_CONTRAST_CURVE = 0;  // 对比度曲线
    public static final int TONEMAP_MODE_FAST = 1;  // 快速
    public static final int TONEMAP_MODE_HIGH_QUALITY = 2;  // 高质量
    
    // 边缘增强模式常量（对应 CameraMetadata.EDGE_MODE_*）
    public static final int EDGE_MODE_DEFAULT = -1;  // 默认（不设置）
    public static final int EDGE_MODE_OFF = 0;  // 关闭
    public static final int EDGE_MODE_FAST = 1;  // 快速
    public static final int EDGE_MODE_HIGH_QUALITY = 2;  // 高质量
    
    // 降噪模式常量（对应 CameraMetadata.NOISE_REDUCTION_MODE_*）
    public static final int NOISE_REDUCTION_DEFAULT = -1;  // 默认（不设置）
    public static final int NOISE_REDUCTION_OFF = 0;  // 关闭
    public static final int NOISE_REDUCTION_FAST = 1;  // 快速
    public static final int NOISE_REDUCTION_HIGH_QUALITY = 2;  // 高质量
    
    // 特效模式常量（对应 CameraMetadata.CONTROL_EFFECT_MODE_*）
    public static final int EFFECT_MODE_DEFAULT = -1;  // 默认（不设置）
    public static final int EFFECT_MODE_OFF = 0;  // 关闭
    public static final int EFFECT_MODE_MONO = 1;  // 黑白
    public static final int EFFECT_MODE_NEGATIVE = 2;  // 负片
    public static final int EFFECT_MODE_SOLARIZE = 3;  // 曝光过度
    public static final int EFFECT_MODE_SEPIA = 4;  // 怀旧
    public static final int EFFECT_MODE_AQUA = 6;  // 水蓝
    
    // 分段时长常量（分钟）
    public static final int SEGMENT_DURATION_1_MIN = 1;
    public static final int SEGMENT_DURATION_3_MIN = 3;
    public static final int SEGMENT_DURATION_5_MIN = 5;
    
    // 悬浮窗大小常量
    public static final int FLOATING_SIZE_TINY = 32;        // 超小
    public static final int FLOATING_SIZE_EXTRA_SMALL = 40; // 特小
    public static final int FLOATING_SIZE_SMALL = 48;       // 小
    public static final int FLOATING_SIZE_MEDIUM = 64;      // 中
    public static final int FLOATING_SIZE_LARGE = 80;       // 大
    public static final int FLOATING_SIZE_EXTRA_LARGE = 96; // 超大
    public static final int FLOATING_SIZE_HUGE = 112;       // 特大
    public static final int FLOATING_SIZE_GIANT = 128;      // 特特大
    public static final int FLOATING_SIZE_PLUS = 144;       // PLUS大
    public static final int FLOATING_SIZE_MAX = 160;        // MAX大
    
    // 录制模式常量
    public static final String RECORDING_MODE_AUTO = "auto";  // 自动（根据车型决定）
    public static final String RECORDING_MODE_MEDIA_RECORDER = "media_recorder";  // MediaRecorder（硬件编码）
    public static final String RECORDING_MODE_CODEC = "codec";  // MediaCodec（软编码）
    
    // 分辨率配置相关键名
    private static final String KEY_TARGET_RESOLUTION = "target_resolution";  // 目标分辨率
    
    // 分辨率常量
    public static final String RESOLUTION_DEFAULT = "default";  // 默认（优先1280x800）
    
    // 码率配置相关键名
    private static final String KEY_BITRATE_LEVEL = "bitrate_level";  // 码率等级
    
    // 码率等级常量
    public static final String BITRATE_LOW = "low";        // 低码率（计算值的50%）
    public static final String BITRATE_MEDIUM = "medium";  // 中码率（计算值，默认）
    public static final String BITRATE_HIGH = "high";      // 高码率（计算值的150%）
    
    // 帧率配置相关键名
    private static final String KEY_FRAMERATE_LEVEL = "framerate_level";  // 帧率等级
    
    // 帧率等级常量
    public static final String FRAMERATE_STANDARD = "standard";  // 标准帧率（默认）
    public static final String FRAMERATE_LOW = "low";            // 低帧率（标准值的一半）
    
    // 车型配置相关键名
    private static final String KEY_CAR_MODEL = "car_model";  // 车型（galaxy_e5 / custom）
    private static final String KEY_CAMERA_COUNT = "camera_count";  // 摄像头数量（4/2/1）
    private static final String KEY_SCREEN_ORIENTATION = "screen_orientation";  // 屏幕方向（landscape/portrait，仅4摄像头时有效）
    private static final String KEY_CAMERA_FRONT_ID = "camera_front_id";  // 前摄像头编号
    private static final String KEY_CAMERA_BACK_ID = "camera_back_id";  // 后摄像头编号
    private static final String KEY_CAMERA_LEFT_ID = "camera_left_id";  // 左摄像头编号
    private static final String KEY_CAMERA_RIGHT_ID = "camera_right_id";  // 右摄像头编号
    private static final String KEY_CAMERA_FRONT_NAME = "camera_front_name";  // 前摄像头名称
    private static final String KEY_CAMERA_BACK_NAME = "camera_back_name";  // 后摄像头名称
    private static final String KEY_CAMERA_LEFT_NAME = "camera_left_name";  // 左摄像头名称
    private static final String KEY_CAMERA_RIGHT_NAME = "camera_right_name";  // 右摄像头名称
    private static final String KEY_CAMERA_FRONT_ROTATION = "camera_front_rotation";  // 前摄像头旋转角度
    private static final String KEY_CAMERA_BACK_ROTATION = "camera_back_rotation";  // 后摄像头旋转角度
    private static final String KEY_CAMERA_LEFT_ROTATION = "camera_left_rotation";  // 左摄像头旋转角度
    private static final String KEY_CAMERA_RIGHT_ROTATION = "camera_right_rotation";  // 右摄像头旋转角度
    private static final String KEY_CAMERA_FRONT_MIRROR = "camera_front_mirror";  // 前摄像头镜像
    private static final String KEY_CAMERA_BACK_MIRROR = "camera_back_mirror";  // 后摄像头镜像
    private static final String KEY_CAMERA_LEFT_MIRROR = "camera_left_mirror";  // 左摄像头镜像
    private static final String KEY_CAMERA_RIGHT_MIRROR = "camera_right_mirror";  // 右摄像头镜像
    
    // 摄像头裁剪配置（每个方向的裁剪像素值）
    private static final String KEY_CAMERA_CROP_PREFIX = "camera_crop_";  // 裁剪配置前缀
    
    // 自定义车型自由操控配置
    private static final String KEY_CUSTOM_FREE_CONTROL_ENABLED = "custom_free_control_enabled";  // 自由操控开关
    private static final String KEY_CUSTOM_BUTTON_STYLE = "custom_button_style";  // 按钮样式（standard/multi）
    private static final String KEY_CUSTOM_BUTTON_ORIENTATION = "custom_button_orientation";  // 按钮布局方向（horizontal/vertical）
    private static final String KEY_CUSTOM_LAYOUT_DATA = "custom_layout_data";  // 布局位置数据（JSON格式）
    private static final String KEY_CUSTOM_LAYOUT_VERSION = "custom_layout_version";

    // 前轮/后轮模式视图配置（用于自定义车型）
    private static final String KEY_FRONT_WHEEL_LEFT_WIDTH = "front_wheel_left_width";
    private static final String KEY_FRONT_WHEEL_LEFT_HEIGHT = "front_wheel_left_height";
    private static final String KEY_FRONT_WHEEL_LEFT_X = "front_wheel_left_x";
    private static final String KEY_FRONT_WHEEL_LEFT_Y = "front_wheel_left_y";
    private static final String KEY_FRONT_WHEEL_LEFT_ROTATION = "front_wheel_left_rotation";
    private static final String KEY_FRONT_WHEEL_RIGHT_WIDTH = "front_wheel_right_width";
    private static final String KEY_FRONT_WHEEL_RIGHT_HEIGHT = "front_wheel_right_height";
    private static final String KEY_FRONT_WHEEL_RIGHT_X = "front_wheel_right_x";
    private static final String KEY_FRONT_WHEEL_RIGHT_Y = "front_wheel_right_y";
    private static final String KEY_FRONT_WHEEL_RIGHT_ROTATION = "front_wheel_right_rotation";

    private static final String KEY_REAR_WHEEL_LEFT_WIDTH = "rear_wheel_left_width";
    private static final String KEY_REAR_WHEEL_LEFT_HEIGHT = "rear_wheel_left_height";
    private static final String KEY_REAR_WHEEL_LEFT_X = "rear_wheel_left_x";
    private static final String KEY_REAR_WHEEL_LEFT_Y = "rear_wheel_left_y";
    private static final String KEY_REAR_WHEEL_LEFT_ROTATION = "rear_wheel_left_rotation";
    private static final String KEY_REAR_WHEEL_RIGHT_WIDTH = "rear_wheel_right_width";
    private static final String KEY_REAR_WHEEL_RIGHT_HEIGHT = "rear_wheel_right_height";
    private static final String KEY_REAR_WHEEL_RIGHT_X = "rear_wheel_right_x";
    private static final String KEY_REAR_WHEEL_RIGHT_Y = "rear_wheel_right_y";
    private static final String KEY_REAR_WHEEL_RIGHT_ROTATION = "rear_wheel_right_rotation";

    // 普通模式（默认模式）的视图配置
    private static final String KEY_NORMAL_LEFT_WIDTH = "normal_left_width";
    private static final String KEY_NORMAL_LEFT_HEIGHT = "normal_left_height";
    private static final String KEY_NORMAL_LEFT_X = "normal_left_x";
    private static final String KEY_NORMAL_LEFT_Y = "normal_left_y";
    private static final String KEY_NORMAL_LEFT_ROTATION = "normal_left_rotation";
    private static final String KEY_NORMAL_RIGHT_WIDTH = "normal_right_width";
    private static final String KEY_NORMAL_RIGHT_HEIGHT = "normal_right_height";
    private static final String KEY_NORMAL_RIGHT_X = "normal_right_x";
    private static final String KEY_NORMAL_RIGHT_Y = "normal_right_y";
    private static final String KEY_NORMAL_RIGHT_ROTATION = "normal_right_rotation";
    
    // 按钮样式常量
    public static final String BUTTON_STYLE_STANDARD = "standard";  // 标准按钮（E5风格）
    public static final String BUTTON_STYLE_MULTI = "multi";        // 多按钮（L7-多按钮风格）
    
    // 按钮方向常量
    public static final String BUTTON_ORIENTATION_HORIZONTAL = "horizontal";  // 横版
    public static final String BUTTON_ORIENTATION_VERTICAL = "vertical";      // 竖版
    
    // 版本更新配置
    private static final String KEY_UPDATE_SERVER_URL = "update_server_url";  // 更新服务器地址
    private static final String DEFAULT_UPDATE_SERVER_URL = "";  // 自定义兼容更新目录默认留空（主更新源已切至 GitHub）
    
    // 车型常量
    public static final String CAR_MODEL_GALAXY_E5 = "galaxy_e5";  // 银河E5
    public static final String CAR_MODEL_GALAXY_A7 = "galaxy_a7";  // 银河A7（沿用E5配置）
    public static final String CAR_MODEL_E5_MULTI = "galaxy_e5_multi";  // 银河E5-多按钮
    public static final String CAR_MODEL_L7 = "galaxy_l7";  // 银河L6/L7
    public static final String CAR_MODEL_L7_MULTI = "galaxy_l7_multi";  // 银河L7-多按钮
    public static final String CAR_MODEL_PHONE = "phone";  // 手机
    public static final String CAR_MODEL_CUSTOM = "custom";  // 自定义车型
    public static final String CAR_MODEL_XINGHAN_7 = "xinghan_7";  // 26款星舰7
    public static final String CAR_MODEL_MULTIVIEW = "multiview";  // 多视角布局
    
    private final SharedPreferences prefs;
    private final Context context;

    public AppConfig(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    AppConfig(SharedPreferences prefs) {
        this.context = null;
        this.prefs = prefs;
    }
    
    // ==================== 首次启动相关方法 ====================
    
    /**
     * 检查是否为首次启动
     * @return true 表示首次启动（新安装后第一次打开）
     */
    public boolean isFirstLaunch() {
        return prefs.getBoolean(KEY_FIRST_LAUNCH, true);
    }

    public boolean isMainPreviewEnabled() {
        return prefs.getBoolean(KEY_MAIN_PREVIEW_ENABLED, false);
    }

    public void setMainPreviewEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MAIN_PREVIEW_ENABLED, enabled).apply();
    }
    
    /**
     * 标记首次启动已完成
     */
    public void setFirstLaunchCompleted() {
        prefs.edit().putBoolean(KEY_FIRST_LAUNCH, false).apply();
        AppLog.d(TAG, "首次启动标记已设置为完成");
    }
    
    // ==================== 设备识别名称相关方法 ====================
    
    /**
     * 获取设备识别名称（用于日志上传）
     * @return 设备名称，如果未设置返回 null
     */
    public String getDeviceNickname() {
        return prefs.getString(KEY_DEVICE_NICKNAME, null);
    }
    
    /**
     * 设置设备识别名称
     * @param nickname 设备名称
     */
    public void setDeviceNickname(String nickname) {
        prefs.edit().putString(KEY_DEVICE_NICKNAME, nickname).apply();
        AppLog.d(TAG, "设备识别名称已设置: " + nickname);
    }
    
    /**
     * 检查是否已设置设备识别名称
     * @return true 表示已设置
     */
    public boolean hasDeviceNickname() {
        String nickname = getDeviceNickname();
        return nickname != null && !nickname.trim().isEmpty();
    }
    
    // ==================== 开机自启动相关方法 ====================
    
    /**
     * 设置开机自启动
     * @param enabled true 表示启用开机自启动
     */
    public void setAutoStartOnBoot(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_START_ON_BOOT, enabled).apply();
        AppLog.d(TAG, "开机自启动设置: " + (enabled ? "启用" : "禁用"));
    }
    
    /**
     * 获取开机自启动设置
     * @return true 表示启用开机自启动
     */
    public boolean isAutoStartOnBoot() {
        // 默认启用开机自启动（车机系统场景）
        return prefs.getBoolean(KEY_AUTO_START_ON_BOOT, true);
    }
    
    /**
     * 设置启动自动录制
     * @param enabled true 表示启用启动自动录制
     */
    public void setAutoStartRecording(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_START_RECORDING, enabled).apply();
        AppLog.d(TAG, "启动自动录制设置: " + (enabled ? "启用" : "禁用"));
    }
    
    /**
     * 获取启动自动录制设置
     * @return true 表示启用启动自动录制
     */
    public boolean isAutoStartRecording() {
        // 默认禁用启动自动录制（需要用户主动开启）
        return prefs.getBoolean(KEY_AUTO_START_RECORDING, false);
    }
    
    /**
     * 设置息屏录制（锁车录制）
     * @param enabled true 表示息屏时继续录制
     */
    public void setScreenOffRecordingEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SCREEN_OFF_RECORDING, enabled).apply();
        AppLog.d(TAG, "息屏录制设置: " + (enabled ? "启用" : "禁用"));
    }
    
    /**
     * 获取息屏录制设置
     * @return true 表示息屏时继续录制
     */
    public boolean isScreenOffRecordingEnabled() {
        // 默认禁用息屏录制
        return prefs.getBoolean(KEY_SCREEN_OFF_RECORDING, false);
    }
    
    /**
     * 设置保活服务
     * @param enabled true 表示启用保活服务
     */
    public void setKeepAliveEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_KEEP_ALIVE_ENABLED, enabled).apply();
        AppLog.d(TAG, "保活服务设置: " + (enabled ? "启用" : "禁用"));
    }
    
    /**
     * 获取保活服务设置
     * @return true 表示启用保活服务
     */
    public boolean isKeepAliveEnabled() {
        // 默认启用保活服务
        return prefs.getBoolean(KEY_KEEP_ALIVE_ENABLED, true);
    }
    
    /**
     * 设置防止休眠（持续WakeLock）
     * @param enabled true 表示启用防止休眠
     */
    public void setPreventSleepEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_PREVENT_SLEEP_ENABLED, enabled).apply();
        AppLog.d(TAG, "防止休眠设置: " + (enabled ? "启用" : "禁用"));
    }
    
    /**
     * 获取防止休眠设置
     * @return true 表示启用防止休眠
     */
    public boolean isPreventSleepEnabled() {
        // 车机应用默认启用防止休眠
        // 原因：1. 车机使用车辆供电，不影响电池
        //       2. 摄像头应用需要在息屏时继续录制
        //       3. 远程控制需要后台运行
        return prefs.getBoolean(KEY_PREVENT_SLEEP_ENABLED, true);
    }
    
    /**
     * 设置录制模式
     * @param mode 录制模式（auto/media_recorder/codec）
     */
    public void setRecordingMode(String mode) {
        prefs.edit().putString(KEY_RECORDING_MODE, mode).apply();
        AppLog.d(TAG, "录制模式设置: " + mode);
    }
    
    /**
     * 获取录制模式
     * @return 录制模式，默认为自动
     */
    public String getRecordingMode() {
        return prefs.getString(KEY_RECORDING_MODE, RECORDING_MODE_AUTO);
    }
    
    /**
     * 判断是否应该使用 Codec 录制模式
     * @return true 表示应该使用 CodecVideoRecorder
     */
    public boolean shouldUseCodecRecording() {
        if (BuildConfig.RECORDING_COMPARISON) return true;
        String mode = getRecordingMode();
        if (RECORDING_MODE_CODEC.equals(mode)) {
            // 强制使用 Codec 模式
            return true;
        } else if (RECORDING_MODE_MEDIA_RECORDER.equals(mode)) {
            // 强制使用 MediaRecorder 模式
            return false;
        } else {
            // 自动模式：所有车型默认使用 MediaCodec 模式
            return true;
        }
    }
    
    /**
     * 重置所有配置为默认值
     */
    public void resetToDefault() {
        prefs.edit().clear().apply();
        AppLog.d(TAG, "配置已重置为默认值");
    }
    
    // ==================== 分辨率配置相关方法 ====================
    
    /**
     * 设置目标分辨率
     * @param resolution 分辨率字符串（如 "1280x720"）或 "default"
     */
    public void setTargetResolution(String resolution) {
        prefs.edit().putString(KEY_TARGET_RESOLUTION, resolution).apply();
        AppLog.d(TAG, "目标分辨率设置: " + resolution);
    }
    
    /**
     * 获取目标分辨率
     * @return 分辨率字符串，默认为 "default"
     */
    public String getTargetResolution() {
        return prefs.getString(KEY_TARGET_RESOLUTION, RESOLUTION_DEFAULT);
    }
    
    /**
     * 是否使用默认分辨率
     */
    public boolean isDefaultResolution() {
        return RESOLUTION_DEFAULT.equals(getTargetResolution());
    }
    
    /**
     * 解析分辨率字符串为宽高数组
     * @param resolution 分辨率字符串（如 "1280x720"）
     * @return [width, height]，解析失败返回 null
     */
    public static int[] parseResolution(String resolution) {
        if (resolution == null || RESOLUTION_DEFAULT.equals(resolution)) {
            return null;
        }
        try {
            String[] parts = resolution.split("x");
            if (parts.length == 2) {
                int width = Integer.parseInt(parts[0].trim());
                int height = Integer.parseInt(parts[1].trim());
                return new int[]{width, height};
            }
        } catch (NumberFormatException e) {
            AppLog.w(TAG, "无法解析分辨率: " + resolution);
        }
        return null;
    }
    
    // ==================== 码率配置相关方法 ====================
    
    /**
     * 设置码率等级
     * @param level 码率等级（low/medium/high）
     */
    public void setBitrateLevel(String level) {
        prefs.edit().putString(KEY_BITRATE_LEVEL, level).apply();
        AppLog.d(TAG, "码率等级设置: " + level);
    }
    
    /**
     * 获取码率等级
     * @return 码率等级，默认为 medium
     */
    public String getBitrateLevel() {
        return prefs.getString(KEY_BITRATE_LEVEL, BITRATE_MEDIUM);
    }
    
    /**
     * 根据分辨率和帧率计算码率（bps）
     * 公式：像素数 × 帧率 × 0.1
     * @param width 宽度
     * @param height 高度
     * @param frameRate 帧率
     * @return 计算出的码率（bps）
     */
    public static int calculateBitrate(int width, int height, int frameRate) {
        // 像素数 × 帧率 × 0.1
        long bitrate = (long) width * height * frameRate / 10;
        return (int) bitrate;
    }
    
    /**
     * 根据当前配置获取实际应用的码率（bps）
     * @param width 宽度
     * @param height 高度
     * @param frameRate 帧率
     * @return 实际码率（bps）
     */
    public int getActualBitrate(int width, int height, int frameRate) {
        int baseBitrate = calculateBitrate(width, height, frameRate);
        String level = getBitrateLevel();
        
        switch (level) {
            case BITRATE_LOW:
                // 50%，取整到 0.5Mbps
                return roundToHalfMbps(baseBitrate / 2);
            case BITRATE_HIGH:
                // 150%，取整到 0.5Mbps
                return roundToHalfMbps(baseBitrate * 3 / 2);
            case BITRATE_MEDIUM:
            default:
                // 100%，取整到 0.5Mbps
                return roundToHalfMbps(baseBitrate);
        }
    }
    
    /**
     * 将码率四舍五入到最接近的 0.5Mbps
     * @param bitrate 原始码率（bps）
     * @return 四舍五入后的码率（bps）
     */
    private static int roundToHalfMbps(int bitrate) {
        // 转换为 0.5Mbps 的倍数
        int halfMbps = 500000;
        int rounded = ((bitrate + halfMbps / 2) / halfMbps) * halfMbps;
        // 最小 0.5Mbps，最大 20Mbps
        return Math.max(halfMbps, Math.min(rounded, 20000000));
    }
    
    /**
     * 获取码率等级的显示名称
     */
    public static String getBitrateLevelDisplayName(String level) {
        switch (level) {
            case BITRATE_LOW:
                return "低";
            case BITRATE_HIGH:
                return "高";
            case BITRATE_MEDIUM:
            default:
                return "标准";
        }
    }
    
    /**
     * 格式化码率为可读字符串
     * @param bitrate 码率（bps）
     * @return 格式化字符串，如 "3.0 Mbps"
     */
    public static String formatBitrate(int bitrate) {
        float mbps = bitrate / 1000000f;
        if (mbps >= 1) {
            return String.format(java.util.Locale.getDefault(), "%.1f Mbps", mbps);
        } else {
            return String.format(java.util.Locale.getDefault(), "%d Kbps", bitrate / 1000);
        }
    }
    
    /**
     * 根据硬件最大帧率计算标准帧率（接近30fps的成倍降低值）
     * @param hardwareMaxFps 硬件支持的最大帧率
     * @return 标准帧率
     */
    public static int getStandardFrameRate(int hardwareMaxFps) {
        if (hardwareMaxFps <= 0) {
            return 30;  // 默认30fps
        }
        
        // 如果硬件帧率本身就是30或接近30，直接使用
        if (hardwareMaxFps >= 25 && hardwareMaxFps <= 35) {
            return hardwareMaxFps;
        }
        
        // 如果超过30，降到30或以下的整数倍
        if (hardwareMaxFps > 35) {
            // 60fps -> 30fps, 120fps -> 30fps
            int divisor = (hardwareMaxFps + 29) / 30;  // 向上取整
            int result = hardwareMaxFps / divisor;
            // 确保结果在合理范围内
            return Math.max(15, Math.min(result, 30));
        }
        
        // 如果低于25，直接使用硬件帧率
        return hardwareMaxFps;
    }
    
    // ==================== 帧率配置相关方法 ====================
    
    /**
     * 设置帧率等级
     * @param level 帧率等级（standard/low）
     */
    public void setFramerateLevel(String level) {
        prefs.edit().putString(KEY_FRAMERATE_LEVEL, level).apply();
        AppLog.d(TAG, "帧率等级设置: " + level);
    }
    
    /**
     * 获取帧率等级
     * @return 帧率等级，默认为 standard
     */
    public String getFramerateLevel() {
        return prefs.getString(KEY_FRAMERATE_LEVEL, FRAMERATE_STANDARD);
    }
    
    /**
     * 根据配置的帧率等级获取实际帧率
     * @param hardwareMaxFps 硬件支持的最大帧率
     * @return 实际使用的帧率
     */
    public int getActualFrameRate(int hardwareMaxFps) {
        int explicitTargetFps = getTargetRecordingFps();
        if (explicitTargetFps > 0) {
            return Math.max(10, Math.min(30, explicitTargetFps));
        }
        int standardFps = getStandardFrameRate(hardwareMaxFps);
        String level = getFramerateLevel();

        if (FRAMERATE_LOW.equals(level)) {
            // 低帧率：标准值除以2，最低10fps
            return Math.max(10, standardFps / 2);
        }

        // 标准帧率
        return standardFps;
    }
    
    /**
     * 获取帧率等级的显示名称
     */
    public static String getFramerateLevelDisplayName(String level) {
        if (FRAMERATE_LOW.equals(level)) {
            return "低";
        }
        return "标准";
    }
    
    // ==================== 车型配置相关方法 ====================
    
    /**
     * 设置车型
     * @param carModel 车型标识（galaxy_e5 或 custom）
     */
    public void setCarModel(String carModel) {
        prefs.edit().putString(KEY_CAR_MODEL, carModel).apply();
        AppLog.d(TAG, "车型设置: " + carModel);
    }
    
    /**
     * 获取车型
     * @return 车型标识，默认为银河E5
     */
    public String getCarModel() {
        return prefs.getString(KEY_CAR_MODEL, CAR_MODEL_GALAXY_E5);
    }
    
    /**
     * 是否为自定义车型
     */
    public boolean isCustomCarModel() {
        return CAR_MODEL_CUSTOM.equals(getCarModel());
    }
    
    /**
     * 是否为多视角布局
     */
    public boolean isMultiviewCarModel() {
        return CAR_MODEL_MULTIVIEW.equals(getCarModel());
    }
    
    /**
     * 是否需要自定义布局管理器（自定义车型和多视角都需要）
     */
    public boolean needsCustomLayoutManager() {
        return isCustomCarModel() || isMultiviewCarModel();
    }
    
    /**
     * 设置摄像头数量
     * @param count 摄像头数量（4/2/1）
     */
    public void setCameraCount(int count) {
        prefs.edit().putInt(KEY_CAMERA_COUNT, count).apply();
        AppLog.d(TAG, "摄像头数量设置: " + count);
    }
    
    /**
     * 获取摄像头数量
     * 对于预设车型返回固定数量，对于自定义车型返回用户设置的数量
     * @return 摄像头数量
     */
    public int getCameraCount() {
        String carModel = getCarModel();
        // 预设车型返回固定的摄像头数量
        switch (carModel) {
            case CAR_MODEL_PHONE:
                return 2;  // 手机：2摄
            case CAR_MODEL_GALAXY_E5:
            case CAR_MODEL_GALAXY_A7:
            case CAR_MODEL_E5_MULTI:
            case CAR_MODEL_L7:
            case CAR_MODEL_L7_MULTI:
            case CAR_MODEL_XINGHAN_7:
                return 4;  // 银河E5/L7/26款星舰7：4摄
            case CAR_MODEL_MULTIVIEW:
            case CAR_MODEL_CUSTOM:
            default:
                // 自定义车型使用用户设置的数量
                return prefs.getInt(KEY_CAMERA_COUNT, 4);
        }
    }
    
    /**
     * 获取用户设置的摄像头数量（仅用于自定义车型）
     * @return 用户设置的摄像头数量，默认为4
     */
    public int getCustomCameraCount() {
        return prefs.getInt(KEY_CAMERA_COUNT, 4);
    }
    
    /**
     * 设置屏幕方向（仅4摄像头时有效）
     * @param orientation 屏幕方向（landscape/portrait）
     */
    public void setScreenOrientation(String orientation) {
        prefs.edit().putString(KEY_SCREEN_ORIENTATION, orientation).apply();
        AppLog.d(TAG, "屏幕方向设置: " + orientation);
    }
    
    /**
     * 获取屏幕方向（仅4摄像头时有效）
     * @return 屏幕方向，默认为横屏
     */
    public String getScreenOrientation() {
        return prefs.getString(KEY_SCREEN_ORIENTATION, "landscape");
    }
    
    /**
     * 设置摄像头编号
     * @param position 位置（front/back/left/right）
     * @param cameraId 摄像头编号
     */
    public void setCameraId(String position, String cameraId) {
        String key;
        switch (position) {
            case "front":
                key = KEY_CAMERA_FRONT_ID;
                break;
            case "back":
                key = KEY_CAMERA_BACK_ID;
                break;
            case "left":
                key = KEY_CAMERA_LEFT_ID;
                break;
            case "right":
                key = KEY_CAMERA_RIGHT_ID;
                break;
            default:
                AppLog.w(TAG, "未知的摄像头位置: " + position);
                return;
        }
        prefs.edit().putString(key, cameraId).apply();
        AppLog.d(TAG, "摄像头编号设置: " + position + " = " + cameraId);
    }
    
    /**
     * 获取摄像头编号
     * @param position 位置（front/back/left/right）
     * @return 摄像头编号，默认为 -1 表示自动检测
     */
    public String getCameraId(String position) {
        String key;
        String defaultValue;
        switch (position) {
            case "front":
                key = KEY_CAMERA_FRONT_ID;
                defaultValue = "2";  // 银河E5默认：前=2
                break;
            case "back":
                key = KEY_CAMERA_BACK_ID;
                defaultValue = "1";  // 银河E5默认：后=1
                break;
            case "left":
                key = KEY_CAMERA_LEFT_ID;
                defaultValue = "3";  // 银河E5默认：左=3
                break;
            case "right":
                key = KEY_CAMERA_RIGHT_ID;
                defaultValue = "0";  // 银河E5默认：右=0
                break;
            default:
                return "-1";
        }
        return prefs.getString(key, defaultValue);
    }
    
    /**
     * 设置摄像头名称
     * @param position 位置（front/back/left/right）
     * @param name 摄像头名称
     */
    public void setCameraName(String position, String name) {
        String key;
        switch (position) {
            case "front":
                key = KEY_CAMERA_FRONT_NAME;
                break;
            case "back":
                key = KEY_CAMERA_BACK_NAME;
                break;
            case "left":
                key = KEY_CAMERA_LEFT_NAME;
                break;
            case "right":
                key = KEY_CAMERA_RIGHT_NAME;
                break;
            default:
                AppLog.w(TAG, "未知的摄像头位置: " + position);
                return;
        }
        prefs.edit().putString(key, name).apply();
        AppLog.d(TAG, "摄像头名称设置: " + position + " = " + name);
    }
    
    /**
     * 获取摄像头名称
     * 对于预设车型返回默认名称，对于自定义车型返回用户设置的名称
     * @param position 位置（front/back/left/right）
     * @return 摄像头名称
     */
    public String getCameraName(String position) {
        // 预设车型返回默认名称
        if (!isCustomCarModel()) {
            return getDefaultCameraName(position);
        }
        
        // 自定义车型返回用户设置的名称
        String key;
        String defaultValue = getDefaultCameraName(position);
        switch (position) {
            case "front":
                key = KEY_CAMERA_FRONT_NAME;
                break;
            case "back":
                key = KEY_CAMERA_BACK_NAME;
                break;
            case "left":
                key = KEY_CAMERA_LEFT_NAME;
                break;
            case "right":
                key = KEY_CAMERA_RIGHT_NAME;
                break;
            default:
                return "未知";
        }
        return prefs.getString(key, defaultValue);
    }
    
    /**
     * 获取预设车型的默认摄像头名称
     * 新增预设车型时，如果名称不同于默认值，在此添加
     * @param position 位置（front/back/left/right）
     * @return 默认名称
     */
    public String getDefaultCameraName(String position) {
        // 默认名称（适用于大多数预设车型）
        switch (position) {
            case "front":
                return "前";
            case "back":
                return "后";
            case "left":
                return "左";
            case "right":
                return "右";
            default:
                return "未知";
        }
    }

    /**
     * 设置摄像头旋转角度（仅用于自定义车型）
     * @param position 位置（front/back/left/right）
     * @param rotation 旋转角度（0/90/180/270）
     */
    public void setCameraRotation(String position, int rotation) {
        String key;
        switch (position) {
            case "front":
                key = KEY_CAMERA_FRONT_ROTATION;
                break;
            case "back":
                key = KEY_CAMERA_BACK_ROTATION;
                break;
            case "left":
                key = KEY_CAMERA_LEFT_ROTATION;
                break;
            case "right":
                key = KEY_CAMERA_RIGHT_ROTATION;
                break;
            default:
                AppLog.w(TAG, "未知的摄像头位置: " + position);
                return;
        }
        prefs.edit().putInt(key, rotation).apply();
        AppLog.d(TAG, "摄像头旋转角度设置: " + position + " = " + rotation + "°");
    }

    /**
     * 获取摄像头旋转角度（仅用于自定义车型）
     * @param position 位置（front/back/left/right）
     * @return 旋转角度，默认为0（不旋转）
     */
    public int getCameraRotation(String position) {
        // 如果不是自定义车型，返回0（E5使用代码中的固定旋转）
        if (!isCustomCarModel()) {
            return 0;
        }

        String key;
        switch (position) {
            case "front":
                key = KEY_CAMERA_FRONT_ROTATION;
                break;
            case "back":
                key = KEY_CAMERA_BACK_ROTATION;
                break;
            case "left":
                key = KEY_CAMERA_LEFT_ROTATION;
                break;
            case "right":
                key = KEY_CAMERA_RIGHT_ROTATION;
                break;
            default:
                return 0;
        }
        return prefs.getInt(key, 0);
    }
    
    /**
     * 设置摄像头镜像
     * @param position 摄像头位置（front/back/left/right）
     * @param mirror 是否镜像
     */
    public void setCameraMirror(String position, boolean mirror) {
        String key;
        switch (position) {
            case "front":
                key = KEY_CAMERA_FRONT_MIRROR;
                break;
            case "back":
                key = KEY_CAMERA_BACK_MIRROR;
                break;
            case "left":
                key = KEY_CAMERA_LEFT_MIRROR;
                break;
            case "right":
                key = KEY_CAMERA_RIGHT_MIRROR;
                break;
            default:
                return;
        }
        prefs.edit().putBoolean(key, mirror).apply();
        AppLog.d(TAG, position + " 摄像头镜像设置: " + mirror);
    }

    /**
     * 获取摄像头镜像设置
     * @param position 摄像头位置（front/back/left/right）
     * @return 是否镜像，默认为false（不镜像）
     */
    public boolean getCameraMirror(String position) {
        String key;
        switch (position) {
            case "front":
                key = KEY_CAMERA_FRONT_MIRROR;
                break;
            case "back":
                key = KEY_CAMERA_BACK_MIRROR;
                break;
            case "left":
                key = KEY_CAMERA_LEFT_MIRROR;
                break;
            case "right":
                key = KEY_CAMERA_RIGHT_MIRROR;
                break;
            default:
                return false;
        }
        return prefs.getBoolean(key, false);
    }

    /**
     * 设置摄像头裁剪值
     * @param position 位置（front/back/left/right）
     * @param direction 方向（top/bottom/left/right）
     * @param pixels 裁剪像素值
     */
    public void setCameraCrop(String position, String direction, int pixels) {
        String key = KEY_CAMERA_CROP_PREFIX + position + "_" + direction;
        prefs.edit().putInt(key, Math.max(0, pixels)).apply();
    }

    /**
     * 获取摄像头裁剪值
     * @param position 位置（front/back/left/right）
     * @param direction 方向（top/bottom/left/right）
     * @return 裁剪像素值，默认为0
     */
    public int getCameraCrop(String position, String direction) {
        String key = KEY_CAMERA_CROP_PREFIX + position + "_" + direction;
        return prefs.getInt(key, 0);
    }

    /**
     * 重置摄像头的所有裁剪值
     * @param position 位置（front/back/left/right）
     */
    public void resetCameraCrop(String position) {
        setCameraCrop(position, "top", 0);
        setCameraCrop(position, "bottom", 0);
        setCameraCrop(position, "left", 0);
        setCameraCrop(position, "right", 0);
    }

    /**
     * 获取所有摄像头配置（用于自定义车型）
     * 返回格式：position -> [cameraId, cameraName]
     */
    public String[][] getAllCameraConfig() {
        int count = getCameraCount();
        String[][] config;
        
        if (count == 4) {
            config = new String[][] {
                {"front", getCameraId("front"), getCameraName("front")},
                {"back", getCameraId("back"), getCameraName("back")},
                {"left", getCameraId("left"), getCameraName("left")},
                {"right", getCameraId("right"), getCameraName("right")}
            };
        } else if (count == 2) {
            config = new String[][] {
                {"front", getCameraId("front"), getCameraName("front")},
                {"back", getCameraId("back"), getCameraName("back")}
            };
        } else {
            config = new String[][] {
                {"front", getCameraId("front"), getCameraName("front")}
            };
        }
        
        return config;
    }
    
    // ==================== 存储位置配置相关方法 ====================
    
    /**
     * 设置存储位置
     * @param location 存储位置（internal 或 external_sd）
     */
    public void setStorageLocation(String location) {
        prefs.edit().putString(KEY_STORAGE_LOCATION, location).apply();
        AppLog.d(TAG, "存储位置设置: " + location);
    }
    
    /**
     * 获取存储位置
     * @return 存储位置，默认为内部存储
     */
    public String getStorageLocation() {
        return prefs.getString(KEY_STORAGE_LOCATION, STORAGE_INTERNAL);
    }
    
    /**
     * 是否使用U盘存储
     * @return true 表示使用U盘
     */
    public boolean isUsingExternalSdCard() {
        return STORAGE_EXTERNAL_SD.equals(getStorageLocation());
    }
    
    /**
     * 设置自定义U盘路径
     * @param path U盘路径，设为null或空字符串表示使用自动检测
     */
    public void setCustomSdCardPath(String path) {
        if (path == null || path.trim().isEmpty()) {
            prefs.edit().remove(KEY_CUSTOM_SD_CARD_PATH).apply();
            AppLog.d(TAG, "清除自定义U盘路径，使用自动检测");
        } else {
            prefs.edit().putString(KEY_CUSTOM_SD_CARD_PATH, path.trim()).apply();
            AppLog.d(TAG, "设置自定义U盘路径: " + path.trim());
        }
    }
    
    /**
     * 获取自定义U盘路径
     * @return 自定义路径，如果未设置返回null
     */
    public String getCustomSdCardPath() {
        String path = prefs.getString(KEY_CUSTOM_SD_CARD_PATH, null);
        if (path != null && path.trim().isEmpty()) {
            return null;
        }
        return path;
    }
    
    /**
     * 是否使用自定义U盘路径
     */
    public boolean hasCustomSdCardPath() {
        return getCustomSdCardPath() != null;
    }
    
    /**
     * 设置上次自动检测到的U盘路径（缓存）
     * @param path U盘路径
     */
    public void setLastDetectedSdPath(String path) {
        if (path == null || path.trim().isEmpty()) {
            prefs.edit().remove(KEY_LAST_DETECTED_SD_PATH).apply();
        } else {
            prefs.edit().putString(KEY_LAST_DETECTED_SD_PATH, path.trim()).apply();
            AppLog.d(TAG, "缓存U盘路径: " + path.trim());
        }
    }
    
    /**
     * 获取上次自动检测到的U盘路径（缓存）
     * @return 缓存的路径，如果未设置返回null
     */
    public String getLastDetectedSdPath() {
        return prefs.getString(KEY_LAST_DETECTED_SD_PATH, null);
    }
    
    /**
     * 检查本次启动是否已显示过U盘回退提示
     */
    public static boolean isSdFallbackShownThisSession() {
        return sdFallbackShownThisSession;
    }
    
    /**
     * 标记本次启动已显示过U盘回退提示
     */
    public static void setSdFallbackShownThisSession(boolean shown) {
        sdFallbackShownThisSession = shown;
    }
    
    /**
     * 重置U盘回退提示标志（应用启动时调用）
     */
    public static void resetSdFallbackFlag() {
        sdFallbackShownThisSession = false;
    }
    
    /**
     * 检查当前是否应该使用中转写入
     * 当选择U盘存储且启用了中转写入时，使用中转写入以避免U盘慢速写入导致录制卡顿
     * @return true 表示应该使用中转写入
     */
    public boolean shouldUseRelayWrite() {
        // 只有使用U盘存储时才考虑中转写入
        if (!isUsingExternalSdCard()) {
            return false;
        }
        // 检查用户是否启用了中转写入（默认启用）
        return prefs.getBoolean(KEY_RELAY_WRITE_ENABLED, true);
    }
    
    /**
     * 设置中转写入开关
     * @param enabled true 表示启用中转写入
     */
    public void setRelayWriteEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_RELAY_WRITE_ENABLED, enabled).apply();
        AppLog.d(TAG, "中转写入设置: " + (enabled ? "启用" : "禁用"));
    }
    
    /**
     * 获取中转写入开关状态
     * @return true 表示中转写入已启用
     */
    public boolean isRelayWriteEnabled() {
        return prefs.getBoolean(KEY_RELAY_WRITE_ENABLED, true);
    }
    
    // ==================== 悬浮窗配置相关方法 ====================
    
    /**
     * 设置悬浮窗开关
     * @param enabled true 表示启用悬浮窗
     */
    public void setFloatingWindowEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FLOATING_WINDOW_ENABLED, enabled).apply();
        AppLog.d(TAG, "悬浮窗设置: " + (enabled ? "启用" : "禁用"));
    }
    
    /**
     * 获取悬浮窗开关状态
     * @return true 表示启用悬浮窗
     */
    public boolean isFloatingWindowEnabled() {
        return prefs.getBoolean(KEY_FLOATING_WINDOW_ENABLED, false);
    }
    
    /**
     * 设置悬浮窗大小（dp）
     * @param sizeDp 悬浮窗大小，单位dp
     */
    public void setFloatingWindowSize(int sizeDp) {
        prefs.edit().putInt(KEY_FLOATING_WINDOW_SIZE, sizeDp).apply();
        AppLog.d(TAG, "悬浮窗大小设置: " + sizeDp + "dp");
    }
    
    /**
     * 获取悬浮窗大小（dp）
     * @return 悬浮窗大小，默认为中等大小
     */
    public int getFloatingWindowSize() {
        return prefs.getInt(KEY_FLOATING_WINDOW_SIZE, FLOATING_SIZE_MEDIUM);
    }
    
    /**
     * 设置悬浮窗透明度（0-100）
     * @param alpha 透明度百分比，0为完全透明，100为完全不透明
     */
    public void setFloatingWindowAlpha(int alpha) {
        prefs.edit().putInt(KEY_FLOATING_WINDOW_ALPHA, alpha).apply();
        AppLog.d(TAG, "悬浮窗透明度设置: " + alpha + "%");
    }
    
    /**
     * 获取悬浮窗透明度（0-100）
     * @return 透明度百分比，默认为100（完全不透明）
     */
    public int getFloatingWindowAlpha() {
        return prefs.getInt(KEY_FLOATING_WINDOW_ALPHA, 100);
    }
    
    /**
     * 保存悬浮窗位置
     * @param x X坐标
     * @param y Y坐标
     */
    public void setFloatingWindowPosition(int x, int y) {
        prefs.edit()
            .putInt(KEY_FLOATING_WINDOW_X, x)
            .putInt(KEY_FLOATING_WINDOW_Y, y)
            .apply();
    }
    
    /**
     * 获取悬浮窗X位置
     * @return X坐标，默认-1表示未设置
     */
    public int getFloatingWindowX() {
        return prefs.getInt(KEY_FLOATING_WINDOW_X, -1);
    }
    
    /**
     * 获取悬浮窗Y位置
     * @return Y坐标，默认-1表示未设置
     */
    public int getFloatingWindowY() {
        return prefs.getInt(KEY_FLOATING_WINDOW_Y, -1);
    }
    
    // ==================== 存储清理配置相关方法 ====================
    
    /**
     * 设置视频存储限制（GB）
     * @param limitGb 存储限制，单位GB，0表示不限制
     */
    public void setVideoStorageLimitGb(int limitGb) {
        prefs.edit().putInt(KEY_VIDEO_STORAGE_LIMIT_GB, limitGb).apply();
        AppLog.d(TAG, "视频存储限制设置: " + limitGb + " GB");
    }
    
    /**
     * 获取视频存储限制（GB）
     * @return 存储限制，单位GB，0表示不限制，默认10GB
     */
    public int getVideoStorageLimitGb() {
        return prefs.getInt(KEY_VIDEO_STORAGE_LIMIT_GB, 10);
    }
    
    /**
     * 设置图片存储限制（GB）
     * @param limitGb 存储限制，单位GB，0表示不限制
     */
    public void setPhotoStorageLimitGb(int limitGb) {
        prefs.edit().putInt(KEY_PHOTO_STORAGE_LIMIT_GB, limitGb).apply();
        AppLog.d(TAG, "图片存储限制设置: " + limitGb + " GB");
    }
    
    /**
     * 获取图片存储限制（GB）
     * @return 存储限制，单位GB，0表示不限制，默认10GB
     */
    public int getPhotoStorageLimitGb() {
        return prefs.getInt(KEY_PHOTO_STORAGE_LIMIT_GB, 10);
    }
    
    /**
     * 检查是否启用了存储清理功能
     * @return true 如果至少有一项存储限制设置大于0
     */
    public boolean isStorageCleanupEnabled() {
        return getVideoStorageLimitGb() > 0 || getPhotoStorageLimitGb() > 0;
    }
    
    // ==================== 分段录制配置相关方法 ====================
    
    /**
     * 设置分段时长（分钟）
     * @param minutes 分段时长，单位分钟（1/3/5）
     */
    public void setSegmentDurationMinutes(int minutes) {
        prefs.edit().putInt(KEY_SEGMENT_DURATION_MINUTES, minutes).apply();
        AppLog.d(TAG, "分段时长设置: " + minutes + " 分钟");
    }
    
    /**
     * 获取分段时长（分钟）
     * @return 分段时长，单位分钟，默认为1分钟
     */
    public int getSegmentDurationMinutes() {
        return prefs.getInt(KEY_SEGMENT_DURATION_MINUTES, SEGMENT_DURATION_1_MIN);
    }
    
    /**
     * 获取分段时长（毫秒）
     * @return 分段时长，单位毫秒
     */
    public long getSegmentDurationMs() {
        return getSegmentDurationMinutes() * 60 * 1000L;
    }
    
    // ==================== 录制状态显示配置相关方法 ====================
    
    /**
     * 设置录制状态显示开关
     * @param enabled true 表示显示录制时间和分段数
     */
    public void setRecordingStatsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_RECORDING_STATS_ENABLED, enabled).apply();
        AppLog.d(TAG, "录制状态显示设置: " + (enabled ? "显示" : "隐藏"));
    }
    
    /**
     * 获取录制状态显示开关状态
     * @return true 表示显示录制时间和分段数
     */
    public boolean isRecordingStatsEnabled() {
        // 默认开启录制状态显示
        return prefs.getBoolean(KEY_RECORDING_STATS_ENABLED, true);
    }
    
    // ==================== 补盲功能全局开关 ====================
    
    /**
     * 设置补盲功能全局开关
     * 关闭时，所有补盲子功能（转向灯联动、主屏悬浮窗、副屏显示、模拟按钮、画面矫正）均不生效
     * @param enabled true 表示启用补盲功能
     */
    public void setBlindSpotGlobalEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BLIND_SPOT_GLOBAL_ENABLED, enabled).apply();
        AppLog.d(TAG, "补盲功能全局开关: " + (enabled ? "启用" : "禁用"));
    }
    
    /**
     * 获取补盲功能全局开关状态
     * @return true 表示补盲功能已启用
     */
    public boolean isBlindSpotGlobalEnabled() {
        return prefs.getBoolean(KEY_BLIND_SPOT_GLOBAL_ENABLED, false);
    }
    
    /**
     * 强制将所有待处理的SharedPreferences写入磁盘
     * 用于确保保存操作立即生效
     */
    public void forceSave() {
        // 调用apply()已经将数据写入内存，等待异步写入磁盘
        // 这里可以添加日志确认
        AppLog.i(TAG, "forceSave() called - 数据应该已保存");
    }
    
    // ==================== 补盲选项配置相关方法 (原副屏显示) ====================
    
    /**
     * 设置副屏显示开关
     */
    public void setSecondaryDisplayEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SECONDARY_DISPLAY_ENABLED, enabled).apply();
        AppLog.d(TAG, "副屏显示设置: " + (enabled ? "启用" : "禁用"));
    }
    
    public boolean isSecondaryDisplayEnabled() {
        if (!AppFeatures.SECONDARY_DISPLAY) return false;
        return prefs.getBoolean(KEY_SECONDARY_DISPLAY_ENABLED, false);
    }
    
    /**
     * 设置副屏显示的摄像头位置
     */
    public void setSecondaryDisplayCamera(String position) {
        prefs.edit().putString(KEY_SECONDARY_DISPLAY_CAMERA, position).apply();
    }
    
    public String getSecondaryDisplayCamera() {
        return prefs.getString(KEY_SECONDARY_DISPLAY_CAMERA, "front");
    }
    
    /**
     * 设置副屏 Display ID
     */
    public void setSecondaryDisplayId(int displayId) {
        prefs.edit().putInt(KEY_SECONDARY_DISPLAY_ID, displayId).apply();
    }
    
    public int getSecondaryDisplayId() {
        return prefs.getInt(KEY_SECONDARY_DISPLAY_ID, 0); // 0 为默认主屏，通常副屏从1开始
    }
    
    /**
     * 设置副屏位置和大小
     */
    public void setSecondaryDisplayBounds(int x, int y, int width, int height) {
        prefs.edit()
            .putInt(KEY_SECONDARY_DISPLAY_X, x)
            .putInt(KEY_SECONDARY_DISPLAY_Y, y)
            .putInt(KEY_SECONDARY_DISPLAY_WIDTH, width)
            .putInt(KEY_SECONDARY_DISPLAY_HEIGHT, height)
            .apply();
    }
    
    public int getSecondaryDisplayX() {
        return prefs.getInt(KEY_SECONDARY_DISPLAY_X, 0);
    }
    
    public int getSecondaryDisplayY() {
        return prefs.getInt(KEY_SECONDARY_DISPLAY_Y, 139);
    }
    
    public int getSecondaryDisplayWidth() {
        return prefs.getInt(KEY_SECONDARY_DISPLAY_WIDTH, 318);
    }
    
    public int getSecondaryDisplayHeight() {
        return prefs.getInt(KEY_SECONDARY_DISPLAY_HEIGHT, 236);
    }
    
    /**
     * 设置副屏旋转角度
     */
    public void setSecondaryDisplayRotation(int rotation) {
        prefs.edit().putInt(KEY_SECONDARY_DISPLAY_ROTATION, rotation).apply();
    }
    
    public int getSecondaryDisplayRotation() {
        return prefs.getInt(KEY_SECONDARY_DISPLAY_ROTATION, 0);
    }
    
    /**
     * 设置是否显示白边框
     */
    public void setSecondaryDisplayBorderEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SECONDARY_DISPLAY_BORDER, enabled).apply();
    }
    
    public boolean isSecondaryDisplayBorderEnabled() {
        return prefs.getBoolean(KEY_SECONDARY_DISPLAY_BORDER, false);
    }
    
    /**
     * 设置屏幕方向
     */
    public void setSecondaryDisplayOrientation(int orientation) {
        prefs.edit().putInt(KEY_SECONDARY_DISPLAY_ORIENTATION, orientation).apply();
    }
    
    public int getSecondaryDisplayOrientation() {
        return prefs.getInt(KEY_SECONDARY_DISPLAY_ORIENTATION, 180);
    }

    /**
     * 设置副屏补盲悬浮窗透明度（0-100）
     * @param alpha 透明度百分比，0为完全透明，100为完全不透明
     */
    public void setSecondaryDisplayAlpha(int alpha) {
        prefs.edit().putInt(KEY_SECONDARY_DISPLAY_ALPHA, Math.max(0, Math.min(100, alpha))).apply();
        AppLog.d(TAG, "副屏补盲悬浮窗透明度设置: " + alpha + "%");
    }

    /**
     * 获取副屏补盲悬浮窗透明度（0-100）
     * @return 透明度百分比，默认为100（完全不透明）
     */
    public int getSecondaryDisplayAlpha() {
        return prefs.getInt(KEY_SECONDARY_DISPLAY_ALPHA, 100);
    }

    public void setMainFloatingAspectRatioLocked(boolean locked) {
        prefs.edit().putBoolean(KEY_MAIN_FLOATING_ASPECT_RATIO_LOCKED, locked).apply();
    }

    public boolean isMainFloatingAspectRatioLocked() {
        return prefs.getBoolean(KEY_MAIN_FLOATING_ASPECT_RATIO_LOCKED, false);
    }

    public void setMainFloatingLongPressDragEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MAIN_FLOATING_LONG_PRESS_DRAG, enabled).apply();
    }

    public boolean isMainFloatingLongPressDragEnabled() {
        return prefs.getBoolean(KEY_MAIN_FLOATING_LONG_PRESS_DRAG, false);
    }

    public void setBlindSpotCorrectionEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BLIND_SPOT_CORRECTION_ENABLED, enabled).apply();
    }

    public boolean isBlindSpotCorrectionEnabled() {
        return prefs.getBoolean(KEY_BLIND_SPOT_CORRECTION_ENABLED, false);
    }

    private String getBlindSpotCorrectionKey(String cameraPos, String suffix) {
        return KEY_BLIND_SPOT_CORRECTION_PREFIX + cameraPos + "_" + suffix;
    }

    public void setBlindSpotCorrectionScaleX(String cameraPos, float scaleX) {
        prefs.edit().putFloat(getBlindSpotCorrectionKey(cameraPos, "scale_x"), scaleX).apply();
    }

    public void setBlindSpotCorrectionScaleY(String cameraPos, float scaleY) {
        prefs.edit().putFloat(getBlindSpotCorrectionKey(cameraPos, "scale_y"), scaleY).apply();
    }

    public void setBlindSpotCorrectionTranslateX(String cameraPos, float translateX) {
        prefs.edit().putFloat(getBlindSpotCorrectionKey(cameraPos, "translate_x"), translateX).apply();
    }

    public void setBlindSpotCorrectionTranslateY(String cameraPos, float translateY) {
        prefs.edit().putFloat(getBlindSpotCorrectionKey(cameraPos, "translate_y"), translateY).apply();
    }

    public float getBlindSpotCorrectionScaleX(String cameraPos) {
        return prefs.getFloat(getBlindSpotCorrectionKey(cameraPos, "scale_x"), 1.0f);
    }

    public float getBlindSpotCorrectionScaleY(String cameraPos) {
        return prefs.getFloat(getBlindSpotCorrectionKey(cameraPos, "scale_y"), 1.0f);
    }

    public float getBlindSpotCorrectionTranslateX(String cameraPos) {
        return prefs.getFloat(getBlindSpotCorrectionKey(cameraPos, "translate_x"), 0.0f);
    }

    public float getBlindSpotCorrectionTranslateY(String cameraPos) {
        return prefs.getFloat(getBlindSpotCorrectionKey(cameraPos, "translate_y"), 0.0f);
    }

    public void setBlindSpotCorrectionRotation(String cameraPos, int rotation) {
        prefs.edit().putInt(getBlindSpotCorrectionKey(cameraPos, "rotation"), rotation).apply();
    }

    public int getBlindSpotCorrectionRotation(String cameraPos) {
        // 兼容旧的 float 存储，读取后转换
        try {
            return prefs.getInt(getBlindSpotCorrectionKey(cameraPos, "rotation"), 0);
        } catch (ClassCastException e) {
            // 旧版本存的是 float，读取并转换
            float old = prefs.getFloat(getBlindSpotCorrectionKey(cameraPos, "rotation"), 0.0f);
            int rounded = Math.round(old);
            // 规整到 0/90/180/270
            if (rounded != 0 && rounded != 90 && rounded != 180 && rounded != 270) rounded = 0;
            setBlindSpotCorrectionRotation(cameraPos, rounded);
            return rounded;
        }
    }

    public void setBlindSpotCorrectionMirrorH(String cameraPos, boolean mirror) {
        prefs.edit().putBoolean(getBlindSpotCorrectionKey(cameraPos, "mirror_h"), mirror).apply();
    }

    public boolean getBlindSpotCorrectionMirrorH(String cameraPos) {
        return prefs.getBoolean(getBlindSpotCorrectionKey(cameraPos, "mirror_h"), false);
    }

    public void setBlindSpotCorrectionMirrorV(String cameraPos, boolean mirror) {
        prefs.edit().putBoolean(getBlindSpotCorrectionKey(cameraPos, "mirror_v"), mirror).apply();
    }

    public boolean getBlindSpotCorrectionMirrorV(String cameraPos) {
        return prefs.getBoolean(getBlindSpotCorrectionKey(cameraPos, "mirror_v"), false);
    }

    public void resetBlindSpotCorrection(String cameraPos) {
        prefs.edit()
                .putFloat(getBlindSpotCorrectionKey(cameraPos, "scale_x"), 1.0f)
                .putFloat(getBlindSpotCorrectionKey(cameraPos, "scale_y"), 1.0f)
                .putFloat(getBlindSpotCorrectionKey(cameraPos, "translate_x"), 0.0f)
                .putFloat(getBlindSpotCorrectionKey(cameraPos, "translate_y"), 0.0f)
                .putInt(getBlindSpotCorrectionKey(cameraPos, "rotation"), 0)
                .putFloat(getBlindSpotCorrectionKey(cameraPos, "crop_left"), 0.0f)
                .putFloat(getBlindSpotCorrectionKey(cameraPos, "crop_top"), 0.0f)
                .putFloat(getBlindSpotCorrectionKey(cameraPos, "crop_right"), 0.0f)
                .putFloat(getBlindSpotCorrectionKey(cameraPos, "crop_bottom"), 0.0f)
                .putBoolean(getBlindSpotCorrectionKey(cameraPos, "mirror_h"), false)
                .putBoolean(getBlindSpotCorrectionKey(cameraPos, "mirror_v"), false)
                .apply();
    }

    // ==================== 预览画面矫正配置相关方法 ====================

    // --- K1 (主畸变系数) ---

    // --- K2 (二次畸变系数) ---

    // --- Zoom (矫正后缩放) ---

    // --- CenterX (畸变中心X偏移) ---

    // --- CenterY (畸变中心Y偏移) ---

    // --- Rotation (旋转角度) ---

    // ==================== 全屏预览窗口位置和大小配置 ====================

    private static final String KEY_FULLSCREEN_WINDOW_X = "fullscreen_window_x";
    private static final String KEY_FULLSCREEN_WINDOW_Y = "fullscreen_window_y";
    private static final String KEY_FULLSCREEN_WINDOW_WIDTH = "fullscreen_window_width";
    private static final String KEY_FULLSCREEN_WINDOW_HEIGHT = "fullscreen_window_height";

    public void setFullscreenWindowX(String cameraPos, int x) {
        prefs.edit().putInt(KEY_FULLSCREEN_WINDOW_X + "_" + cameraPos, x).apply();
    }

    public int getFullscreenWindowX(String cameraPos) {
        return prefs.getInt(KEY_FULLSCREEN_WINDOW_X + "_" + cameraPos, -1);
    }

    public void setFullscreenWindowY(String cameraPos, int y) {
        prefs.edit().putInt(KEY_FULLSCREEN_WINDOW_Y + "_" + cameraPos, y).apply();
    }

    public int getFullscreenWindowY(String cameraPos) {
        return prefs.getInt(KEY_FULLSCREEN_WINDOW_Y + "_" + cameraPos, -1);
    }

    public void setFullscreenWindowWidth(String cameraPos, int width) {
        prefs.edit().putInt(KEY_FULLSCREEN_WINDOW_WIDTH + "_" + cameraPos, width).apply();
    }

    public int getFullscreenWindowWidth(String cameraPos) {
        return prefs.getInt(KEY_FULLSCREEN_WINDOW_WIDTH + "_" + cameraPos, -1);
    }

    public void setFullscreenWindowHeight(String cameraPos, int height) {
        prefs.edit().putInt(KEY_FULLSCREEN_WINDOW_HEIGHT + "_" + cameraPos, height).apply();
    }

    public int getFullscreenWindowHeight(String cameraPos) {
        return prefs.getInt(KEY_FULLSCREEN_WINDOW_HEIGHT + "_" + cameraPos, -1);
    }

    public boolean hasFullscreenWindowParams(String cameraPos) {
        return getFullscreenWindowX(cameraPos) != -1 &&
               getFullscreenWindowY(cameraPos) != -1 &&
               getFullscreenWindowWidth(cameraPos) != -1 &&
               getFullscreenWindowHeight(cameraPos) != -1;
    }

    public void clearFullscreenWindowParams(String cameraPos) {
        prefs.edit()
                .remove(KEY_FULLSCREEN_WINDOW_X + "_" + cameraPos)
                .remove(KEY_FULLSCREEN_WINDOW_Y + "_" + cameraPos)
                .remove(KEY_FULLSCREEN_WINDOW_WIDTH + "_" + cameraPos)
                .remove(KEY_FULLSCREEN_WINDOW_HEIGHT + "_" + cameraPos)
                .apply();
    }

    // ==================== 主屏悬浮窗配置相关方法 ====================

    /**
     * 设置主屏悬浮窗开关
     */
    public void setMainFloatingEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MAIN_FLOATING_ENABLED, enabled).apply();
        AppLog.d(TAG, "主屏悬浮窗设置: " + (enabled ? "启用" : "禁用"));
    }

    public boolean isMainFloatingEnabled() {
        return prefs.getBoolean(KEY_MAIN_FLOATING_ENABLED, false);
    }

    /**
     * 设置主屏悬浮窗显示的摄像头位置
     */
    public void setMainFloatingCamera(String position) {
        prefs.edit().putString(KEY_MAIN_FLOATING_CAMERA, position).apply();
    }

    public String getMainFloatingCamera() {
        return prefs.getString(KEY_MAIN_FLOATING_CAMERA, "front");
    }

    /**
     * 设置主屏悬浮窗位置和大小
     */
    public void setMainFloatingBounds(int x, int y, int width, int height) {
        prefs.edit()
            .putInt(KEY_MAIN_FLOATING_X, x)
            .putInt(KEY_MAIN_FLOATING_Y, y)
            .putInt(KEY_MAIN_FLOATING_WIDTH, width)
            .putInt(KEY_MAIN_FLOATING_HEIGHT, height)
            .apply();
    }

    public int getMainFloatingX() {
        return prefs.getInt(KEY_MAIN_FLOATING_X, 100);
    }

    public int getMainFloatingY() {
        return prefs.getInt(KEY_MAIN_FLOATING_Y, 100);
    }

    public int getMainFloatingWidth() {
        return prefs.getInt(KEY_MAIN_FLOATING_WIDTH, 480);
    }

    public int getMainFloatingHeight() {
        return prefs.getInt(KEY_MAIN_FLOATING_HEIGHT, 320);
    }

    /**
     * 重置主屏悬浮窗位置和大小为默认值
     */
    public void resetMainFloatingBounds() {
        prefs.edit()
            .putInt(KEY_MAIN_FLOATING_X, 100)
            .putInt(KEY_MAIN_FLOATING_Y, 100)
            .putInt(KEY_MAIN_FLOATING_WIDTH, 480)
            .putInt(KEY_MAIN_FLOATING_HEIGHT, 320)
            .apply();
    }

    // ==================== 转向灯联动配置相关方法 ====================

    /**
     * 设置转向灯联动开关
     */
    public void setTurnSignalLinkageEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_TURN_SIGNAL_LINKAGE_ENABLED, enabled).apply();
        AppLog.d(TAG, "转向灯联动设置: " + (enabled ? "启用" : "禁用"));
    }

    public boolean isTurnSignalLinkageEnabled() {
        return prefs.getBoolean(KEY_TURN_SIGNAL_LINKAGE_ENABLED, false);
    }

    /**
     * 设置转向灯熄灭后的延迟消失时间（秒）
     */
    public void setTurnSignalTimeout(int seconds) {
        prefs.edit().putInt(KEY_TURN_SIGNAL_TIMEOUT, seconds).apply();
    }

   public int getTurnSignalTimeout() {
        return prefs.getInt(KEY_TURN_SIGNAL_TIMEOUT, 10);
    }

    /**
     * 设置是否复用主屏悬浮窗
     */
    public void setTurnSignalReuseMainFloating(boolean reuse) {
        prefs.edit().putBoolean(KEY_TURN_SIGNAL_REUSE_MAIN_FLOATING, reuse).apply();
    }

    public boolean isTurnSignalReuseMainFloating() {
        return prefs.getBoolean(KEY_TURN_SIGNAL_REUSE_MAIN_FLOATING, true);
    }

    public void setTurnSignalCustomLeftTriggerLog(String keyword) {
        prefs.edit().putString(KEY_TURN_SIGNAL_CUSTOM_LEFT_TRIGGER_LOG, keyword).apply();
    }

    public String getTurnSignalCustomLeftTriggerLog() {
        return prefs.getString(
                KEY_TURN_SIGNAL_CUSTOM_LEFT_TRIGGER_LOG,
                "left front turn signal:1"
        );
    }

    public void setTurnSignalCustomRightTriggerLog(String keyword) {
        prefs.edit().putString(KEY_TURN_SIGNAL_CUSTOM_RIGHT_TRIGGER_LOG, keyword).apply();
    }

    public String getTurnSignalCustomRightTriggerLog() {
        return prefs.getString(
                KEY_TURN_SIGNAL_CUSTOM_RIGHT_TRIGGER_LOG,
                "right front turn signal:1"
        );
    }

    public String getTurnSignalLeftTriggerLog() {
        return getTurnSignalCustomLeftTriggerLog();
    }

    public String getTurnSignalRightTriggerLog() {
        return getTurnSignalCustomRightTriggerLog();
    }

    /**
     * 设置转向灯触发模式
     * @param mode TRIGGER_MODE_LOGCAT 或 TRIGGER_MODE_CAR_API
     */
    public void setTurnSignalTriggerMode(String mode) {
        prefs.edit().putString(KEY_TURN_SIGNAL_TRIGGER_MODE, mode).apply();
        AppLog.d(TAG, "转向灯触发模式: " + mode);
    }

    /**
     * 获取转向灯触发模式
     */
    public String getTurnSignalTriggerMode() {
        return prefs.getString(KEY_TURN_SIGNAL_TRIGGER_MODE, TRIGGER_MODE_VHAL_GRPC);
    }

    /**
     * 是否使用 CarAPI 触发模式（兼容性方法）
     */
    public boolean isCarApiTriggerMode() {
        String mode = getTurnSignalTriggerMode();
        return TRIGGER_MODE_VHAL_GRPC.equals(mode) || TRIGGER_MODE_CAR_API.equals(mode);
    }

    /**
     * 是否使用车辆API 触发模式
     */
    public boolean isVhalGrpcTriggerMode() {
        return TRIGGER_MODE_VHAL_GRPC.equals(getTurnSignalTriggerMode());
    }

    /**
     * 是否使用 CarSignalManager API 触发模式
     */
    public boolean isCarSignalManagerTriggerMode() {
        return TRIGGER_MODE_CAR_SIGNAL_MANAGER.equals(getTurnSignalTriggerMode());
    }

    /**
     * 保存用户选择的转向灯预设选项（用于恢复具体的 RadioButton 选择）
     * @param presetName 预设名称，如 "l6l7" 或 "boyue_l"
     */
    public void setTurnSignalPresetSelection(String presetName) {
        prefs.edit().putString(KEY_TURN_SIGNAL_PRESET_SELECTION, presetName).apply();
        AppLog.d(TAG, "保存转向灯预设选择: " + presetName);
    }

    /**
     * 获取用户选择的转向灯预设选项
     * @return 预设名称，如 "l6l7" 或 "boyue_l"
     */
    public String getTurnSignalPresetSelection() {
        return prefs.getString(KEY_TURN_SIGNAL_PRESET_SELECTION, "l6l7"); // 默认返回 l6l7
    }

    /**
     * 设置独立补盲悬浮窗位置和大小
     */
    public void setTurnSignalFloatingBounds(int x, int y, int width, int height) {
        prefs.edit()
            .putInt(KEY_TURN_SIGNAL_FLOATING_X, x)
            .putInt(KEY_TURN_SIGNAL_FLOATING_Y, y)
            .putInt(KEY_TURN_SIGNAL_FLOATING_WIDTH, width)
            .putInt(KEY_TURN_SIGNAL_FLOATING_HEIGHT, height)
            .apply();
    }

    public int getTurnSignalFloatingX() {
        return prefs.getInt(KEY_TURN_SIGNAL_FLOATING_X, 200);
    }

    public int getTurnSignalFloatingY() {
        return prefs.getInt(KEY_TURN_SIGNAL_FLOATING_Y, 200);
    }

    public int getTurnSignalFloatingWidth() {
        return prefs.getInt(KEY_TURN_SIGNAL_FLOATING_WIDTH, 640);
    }

    public int getTurnSignalFloatingHeight() {
        return prefs.getInt(KEY_TURN_SIGNAL_FLOATING_HEIGHT, 360);
    }

    /**
     * 设置独立补盲悬浮窗旋转
     */
    public void setTurnSignalFloatingRotation(int rotation) {
        prefs.edit().putInt(KEY_TURN_SIGNAL_FLOATING_ROTATION, rotation).apply();
    }

    public int getTurnSignalFloatingRotation() {
        return prefs.getInt(KEY_TURN_SIGNAL_FLOATING_ROTATION, 0);
    }

    public void resetTurnSignalFloatingBounds() {
        prefs.edit()
                .putInt(KEY_TURN_SIGNAL_FLOATING_X, 200)
                .putInt(KEY_TURN_SIGNAL_FLOATING_Y, 200)
                .putInt(KEY_TURN_SIGNAL_FLOATING_WIDTH, 480)
                .putInt(KEY_TURN_SIGNAL_FLOATING_HEIGHT, 320)
                .putInt(KEY_TURN_SIGNAL_FLOATING_ROTATION, 0)
                .apply();
    }

    // ==================== 桌面悬浮模拟按钮配置相关方法 ====================

    // ==================== 补盲可视化位置与分方向四边裁切配置（Package C） ====================

    public static final int BLIND_SPOT_DISPLAY_MAIN = -1;

    public int getBlindSpotEditorDisplayTarget() {
        return prefs.getInt(KEY_BLIND_SPOT_DISPLAY_TARGET, BLIND_SPOT_DISPLAY_MAIN);
    }

    public void setBlindSpotEditorDisplayTarget(int displayId) {
        prefs.edit().putInt(KEY_BLIND_SPOT_DISPLAY_TARGET, displayId).apply();
    }

    // ==================== 时间角标配置相关方法 ====================
    
    /**
     * 设置时间角标开关
     * @param enabled true 表示在保存的视频和图片上添加时间角标
     */
    public void setTimestampWatermarkEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_TIMESTAMP_WATERMARK_ENABLED, enabled).apply();
        AppLog.d(TAG, "时间角标设置: " + (enabled ? "启用" : "禁用"));
    }

    public boolean isVehicleStatusWatermarkEnabled() {
        if (isWatermarkIndependentStorageActive()) {
            return prefs.getBoolean(KEY_WATERMARK_SPEED_ENABLED, false)
                    || prefs.getBoolean(KEY_WATERMARK_GEAR_ENABLED, false)
                    || prefs.getBoolean(KEY_WATERMARK_TURN_SIGNAL_ENABLED, false);
        }
        if (!prefs.getBoolean(KEY_VEHICLE_STATUS_WATERMARK, false)) {
            return false;
        }
        return prefs.getBoolean(KEY_WATERMARK_SPEED_ENABLED, true)
                || prefs.getBoolean(KEY_WATERMARK_GEAR_TURN_ENABLED, true);
    }

    public void setVehicleStatusWatermarkEnabled(boolean enabled) {
        if (!enabled) {
            writeIndependentWatermarkSwitches(false, false, false);
            return;
        }
        if (!isWatermarkSpeedEnabled() && !isWatermarkGearEnabled() && !isWatermarkTurnSignalEnabled()) {
            writeIndependentWatermarkSwitches(true, true, true);
        } else {
            writeIndependentWatermarkSwitches(
                    isWatermarkSpeedEnabled(),
                    isWatermarkGearEnabled(),
                    isWatermarkTurnSignalEnabled()
            );
        }
    }
    
    /**
     * 获取时间角标开关状态
     * @return true 表示启用时间角标
     */
    public boolean isTimestampWatermarkEnabled() {
        // 默认关闭时间角标
        return prefs.getBoolean(KEY_TIMESTAMP_WATERMARK_ENABLED, false);
    }

    // ==================== 视频编码器配置相关方法 ====================

    /**
     * 设置是否强制使用 H.264 编码器
     * @param enabled true 表示强制 H.264（兼容性优先），false 表示优先使用 H.265/HEVC
     */
    public void setForceH264Encoding(boolean enabled) {
        prefs.edit().putBoolean(KEY_FORCE_H264_ENCODING, enabled).apply();
        AppLog.d(TAG, "强制 H.264 编码: " + (enabled ? "启用" : "禁用"));
    }

    /**
     * 获取是否强制使用 H.264 编码器
     * @return true 表示强制 H.264，false 表示优先使用 H.265/HEVC（默认）
     */
    public boolean isForceH264Encoding() {
        return prefs.getBoolean(KEY_FORCE_H264_ENCODING, false);
    }

    /**
     * 设置是否启用无水印无调色直连编码（跳过 GL）
     * @param enabled true 表示满足条件时直接由 Camera2 写入 MediaCodec 输入 Surface；false 表示强制回退 GL 路径
     */
    public void setDirectCodecInputEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_DIRECT_CODEC_INPUT_ENABLED, enabled).apply();
        AppLog.d(TAG, "无水印直连编码（跳过 GL）: " + (enabled ? "启用" : "禁用（强制 GL）"));
    }

    /**
     * 获取是否启用无水印无调色直连编码（默认 true）
     */
    public boolean isDirectCodecInputEnabled() {
        return prefs.getBoolean(KEY_DIRECT_CODEC_INPUT_ENABLED, true);
    }

    // ==================== 录制摄像头选择配置相关方法 ====================
    
    /**
     * 设置某个摄像头是否参与主界面录制
     * @param position 位置（front/back/left/right）
     * @param enabled true 表示参与录制
     */
    public void setRecordingCameraEnabled(String position, boolean enabled) {
        String key;
        switch (position) {
            case "front":
                key = KEY_RECORDING_CAMERA_FRONT_ENABLED;
                break;
            case "back":
                key = KEY_RECORDING_CAMERA_BACK_ENABLED;
                break;
            case "left":
                key = KEY_RECORDING_CAMERA_LEFT_ENABLED;
                break;
            case "right":
                key = KEY_RECORDING_CAMERA_RIGHT_ENABLED;
                break;
            default:
                AppLog.w(TAG, "未知的摄像头位置: " + position);
                return;
        }
        prefs.edit().putBoolean(key, enabled).apply();
        AppLog.d(TAG, "录制摄像头设置: " + position + " = " + (enabled ? "启用" : "禁用"));
    }
    
    /**
     * 获取某个摄像头是否参与主界面录制
     * @param position 位置（front/back/left/right）
     * @return true 表示参与录制，默认为 true
     */
    public boolean isRecordingCameraEnabled(String position) {
        String key;
        switch (position) {
            case "front":
                key = KEY_RECORDING_CAMERA_FRONT_ENABLED;
                break;
            case "back":
                key = KEY_RECORDING_CAMERA_BACK_ENABLED;
                break;
            case "left":
                key = KEY_RECORDING_CAMERA_LEFT_ENABLED;
                break;
            case "right":
                key = KEY_RECORDING_CAMERA_RIGHT_ENABLED;
                break;
            default:
                return true;  // 未知位置默认启用
        }
        // 默认启用（全选）
        return prefs.getBoolean(key, true);
    }
    
    /**
     * 获取所有启用录制的摄像头位置集合
     * 仅返回当前车型配置中存在的摄像头
     * @return 启用的摄像头位置集合（如 ["front", "back"]）
     */
    public java.util.Set<String> getEnabledRecordingCameras() {
        java.util.Set<String> enabled = new java.util.HashSet<>();
        int cameraCount = getCameraCount();
        
        // 根据摄像头数量判断哪些位置存在
        if (cameraCount >= 1 && isRecordingCameraEnabled("front")) {
            enabled.add("front");
        }
        if (cameraCount >= 2 && isRecordingCameraEnabled("back")) {
            enabled.add("back");
        }
        if (cameraCount >= 4) {
            if (isRecordingCameraEnabled("left")) {
                enabled.add("left");
            }
            if (isRecordingCameraEnabled("right")) {
                enabled.add("right");
            }
        }
        
        // 安全检查：如果结果为空，返回所有可用摄像头（防止无法录制）
        if (enabled.isEmpty()) {
            AppLog.w(TAG, "没有启用的录制摄像头，自动启用所有可用摄像头");
            if (cameraCount >= 1) enabled.add("front");
            if (cameraCount >= 2) enabled.add("back");
            if (cameraCount >= 4) {
                enabled.add("left");
                enabled.add("right");
            }
            // 同时重置配置
            resetRecordingCameraSelection();
        }
        
        return enabled;
    }
    
    /**
     * 重置录制摄像头选择为全选
     */
    public void resetRecordingCameraSelection() {
        prefs.edit()
            .putBoolean(KEY_RECORDING_CAMERA_FRONT_ENABLED, true)
            .putBoolean(KEY_RECORDING_CAMERA_BACK_ENABLED, true)
            .putBoolean(KEY_RECORDING_CAMERA_LEFT_ENABLED, true)
            .putBoolean(KEY_RECORDING_CAMERA_RIGHT_ENABLED, true)
            .apply();
        AppLog.d(TAG, "录制摄像头选择已重置为全选");
    }
    
    /**
     * 获取某个摄像头画面是否显示（与录制开关分离）
     * @param position 位置（front/back/left/right）
     * @return true 表示显示画面，默认为 true
     */
    public boolean isCameraVisible(String position) {
        String key;
        switch (position) {
            case "front":
                key = KEY_CAMERA_FRONT_VISIBLE;
                break;
            case "back":
                key = KEY_CAMERA_BACK_VISIBLE;
                break;
            case "left":
                key = KEY_CAMERA_LEFT_VISIBLE;
                break;
            case "right":
                key = KEY_CAMERA_RIGHT_VISIBLE;
                break;
            default:
                return true;  // 未知位置默认显示
        }
        // 默认显示（开启）
        return prefs.getBoolean(key, true);
    }
    
    /**
     * 设置某个摄像头画面是否显示（与录制开关分离）
     * @param position 位置（front/back/left/right）
     * @param visible true 表示显示画面
     */
    public void setCameraVisible(String position, boolean visible) {
        String key;
        switch (position) {
            case "front":
                key = KEY_CAMERA_FRONT_VISIBLE;
                break;
            case "back":
                key = KEY_CAMERA_BACK_VISIBLE;
                break;
            case "left":
                key = KEY_CAMERA_LEFT_VISIBLE;
                break;
            case "right":
                key = KEY_CAMERA_RIGHT_VISIBLE;
                break;
            default:
                return;  // 未知位置不处理
        }
        prefs.edit().putBoolean(key, visible).apply();
    }
    
    /**
     * 获取用于显示的摄像头名称（用于录制摄像头选择等设置界面）
     * 使用配置中的名称，如果为空则返回"位置N"
     * @param position 位置（front/back/left/right）
     * @param index 位置索引（1-4）
     * @return 显示名称
     */
    public String getRecordingCameraDisplayName(String position, int index) {
        String name = getCameraName(position);
        // 如果名称为空或仅为空白，使用位置名称
        if (name == null || name.trim().isEmpty()) {
            return "位置" + index;
        }
        return name;
    }
    
    /**
     * 设置曝光补偿值
     * @param value 曝光补偿值（范围取决于设备，通常 -12 到 +12）
     */
    public void setExposureCompensation(int value) {
        prefs.edit().putInt(KEY_EXPOSURE_COMPENSATION, value).apply();
        AppLog.d(TAG, "曝光补偿设置: " + value);
    }
    
    /**
     * 获取曝光补偿值
     * @return 曝光补偿值，默认为 0
     */
    public int getExposureCompensation() {
        return prefs.getInt(KEY_EXPOSURE_COMPENSATION, 0);
    }
    
    /**
     * 设置白平衡模式
     * @param mode 白平衡模式（AWB_MODE_* 常量）
     */
    public void setAwbMode(int mode) {
        prefs.edit().putInt(KEY_AWB_MODE, mode).apply();
        AppLog.d(TAG, "白平衡模式设置: " + mode);
    }
    
    /**
     * 获取白平衡模式
     * @return 白平衡模式，默认为 AWB_MODE_DEFAULT（不设置）
     */
    public int getAwbMode() {
        return prefs.getInt(KEY_AWB_MODE, AWB_MODE_DEFAULT);
    }
    
    /**
     * 设置色调映射模式
     * @param mode 色调映射模式（TONEMAP_MODE_* 常量）
     */
    public void setTonemapMode(int mode) {
        prefs.edit().putInt(KEY_TONEMAP_MODE, mode).apply();
        AppLog.d(TAG, "色调映射模式设置: " + mode);
    }
    
    /**
     * 获取色调映射模式
     * @return 色调映射模式，默认为 TONEMAP_MODE_DEFAULT（不设置）
     */
    public int getTonemapMode() {
        return prefs.getInt(KEY_TONEMAP_MODE, TONEMAP_MODE_DEFAULT);
    }
    
    /**
     * 设置边缘增强模式
     * @param mode 边缘增强模式（EDGE_MODE_* 常量）
     */
    public void setEdgeMode(int mode) {
        prefs.edit().putInt(KEY_EDGE_MODE, mode).apply();
        AppLog.d(TAG, "边缘增强模式设置: " + mode);
    }
    
    /**
     * 获取边缘增强模式
     * @return 边缘增强模式，默认为 EDGE_MODE_DEFAULT（不设置）
     */
    public int getEdgeMode() {
        return prefs.getInt(KEY_EDGE_MODE, EDGE_MODE_DEFAULT);
    }
    
    /**
     * 设置降噪模式
     * @param mode 降噪模式（NOISE_REDUCTION_* 常量）
     */
    public void setNoiseReductionMode(int mode) {
        prefs.edit().putInt(KEY_NOISE_REDUCTION_MODE, mode).apply();
        AppLog.d(TAG, "降噪模式设置: " + mode);
    }
    
    /**
     * 获取降噪模式
     * @return 降噪模式，默认为 NOISE_REDUCTION_DEFAULT（不设置）
     */
    public int getNoiseReductionMode() {
        return prefs.getInt(KEY_NOISE_REDUCTION_MODE, NOISE_REDUCTION_DEFAULT);
    }
    
    /**
     * 设置特效模式
     * @param mode 特效模式（EFFECT_MODE_* 常量）
     */
    public void setEffectMode(int mode) {
        prefs.edit().putInt(KEY_EFFECT_MODE, mode).apply();
        AppLog.d(TAG, "特效模式设置: " + mode);
    }
    
    /**
     * 获取特效模式
     * @return 特效模式，默认为 EFFECT_MODE_DEFAULT（不设置）
     */
    public int getEffectMode() {
        return prefs.getInt(KEY_EFFECT_MODE, EFFECT_MODE_DEFAULT);
    }
    
    /**
     * 设置场景模式
     * @param mode 场景模式
     */
    public void setSceneMode(int mode) {
        prefs.edit().putInt(KEY_SCENE_MODE, mode).apply();
        AppLog.d(TAG, "场景模式设置: " + mode);
    }
    
    /**
     * 获取场景模式
     * @return 场景模式，默认为 -1（不设置）
     */
    public int getSceneMode() {
        return prefs.getInt(KEY_SCENE_MODE, -1);
    }
    
    /**
     * 获取白平衡模式的显示名称
     */
    public static String getAwbModeDisplayName(int mode) {
        switch (mode) {
            case AWB_MODE_DEFAULT: return "默认";
            case AWB_MODE_AUTO: return "自动";
            case AWB_MODE_INCANDESCENT: return "白炽灯";
            case AWB_MODE_FLUORESCENT: return "荧光灯";
            case AWB_MODE_WARM_FLUORESCENT: return "暖荧光灯";
            case AWB_MODE_DAYLIGHT: return "日光";
            case AWB_MODE_CLOUDY_DAYLIGHT: return "阴天";
            case AWB_MODE_TWILIGHT: return "黄昏";
            case AWB_MODE_SHADE: return "阴影";
            default: return "未知";
        }
    }
    
    /**
     * 获取色调映射模式的显示名称
     */
    public static String getTonemapModeDisplayName(int mode) {
        switch (mode) {
            case TONEMAP_MODE_DEFAULT: return "默认";
            case TONEMAP_MODE_CONTRAST_CURVE: return "对比度曲线";
            case TONEMAP_MODE_FAST: return "快速";
            case TONEMAP_MODE_HIGH_QUALITY: return "高质量";
            default: return "未知";
        }
    }
    
    /**
     * 获取边缘增强模式的显示名称
     */
    public static String getEdgeModeDisplayName(int mode) {
        switch (mode) {
            case EDGE_MODE_DEFAULT: return "默认";
            case EDGE_MODE_OFF: return "关闭";
            case EDGE_MODE_FAST: return "快速";
            case EDGE_MODE_HIGH_QUALITY: return "高质量";
            default: return "未知";
        }
    }
    
    /**
     * 获取降噪模式的显示名称
     */
    public static String getNoiseReductionModeDisplayName(int mode) {
        switch (mode) {
            case NOISE_REDUCTION_DEFAULT: return "默认";
            case NOISE_REDUCTION_OFF: return "关闭";
            case NOISE_REDUCTION_FAST: return "快速";
            case NOISE_REDUCTION_HIGH_QUALITY: return "高质量";
            default: return "未知";
        }
    }
    
    /**
     * 获取特效模式的显示名称
     */
    public static String getEffectModeDisplayName(int mode) {
        switch (mode) {
            case EFFECT_MODE_DEFAULT: return "默认";
            case EFFECT_MODE_OFF: return "关闭";
            case EFFECT_MODE_MONO: return "黑白";
            case EFFECT_MODE_NEGATIVE: return "负片";
            case EFFECT_MODE_SOLARIZE: return "曝光过度";
            case EFFECT_MODE_SEPIA: return "怀旧";
            case EFFECT_MODE_AQUA: return "水蓝";
            default: return "未知";
        }
    }
    
    // ==================== 自定义车型自由操控配置相关方法 ====================
    
    /**
     * 设置自由操控开关
     * @param enabled true 表示启用自由操控
     */
    public void setCustomFreeControlEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_CUSTOM_FREE_CONTROL_ENABLED, enabled).apply();
        AppLog.d(TAG, "自由操控设置: " + (enabled ? "启用" : "禁用"));
    }
    
    /**
     * 获取自由操控开关状态
     * @return true 表示启用自由操控
     */
    public boolean isCustomFreeControlEnabled() {
        return prefs.getBoolean(KEY_CUSTOM_FREE_CONTROL_ENABLED, false);
    }
    
    /**
     * 设置按钮样式
     * @param style 按钮样式（BUTTON_STYLE_STANDARD / BUTTON_STYLE_MULTI）
     */
    public void setCustomButtonStyle(String style) {
        prefs.edit().putString(KEY_CUSTOM_BUTTON_STYLE, style).apply();
        AppLog.d(TAG, "按钮样式设置: " + style);
    }
    
    /**
     * 获取按钮样式
     * @return 按钮样式，默认为标准按钮
     */
    public String getCustomButtonStyle() {
        return prefs.getString(KEY_CUSTOM_BUTTON_STYLE, BUTTON_STYLE_STANDARD);
    }
    
    /**
     * 设置按钮布局方向
     * @param orientation 方向（BUTTON_ORIENTATION_HORIZONTAL / BUTTON_ORIENTATION_VERTICAL）
     */
    public void setCustomButtonOrientation(String orientation) {
        prefs.edit().putString(KEY_CUSTOM_BUTTON_ORIENTATION, orientation).apply();
        AppLog.d(TAG, "按钮布局方向设置: " + orientation);
    }
    
    /**
     * 获取按钮布局方向
     * @return 布局方向，默认为横版
     */
    public String getCustomButtonOrientation() {
        return prefs.getString(KEY_CUSTOM_BUTTON_ORIENTATION, BUTTON_ORIENTATION_HORIZONTAL);
    }
    
    /**
     * 保存自定义布局数据（JSON格式）
     * @param layoutDataJson 布局数据JSON字符串
     */
    public void setCustomLayoutData(String layoutDataJson) {
        prefs.edit().putString(KEY_CUSTOM_LAYOUT_DATA, layoutDataJson).apply();
        AppLog.d(TAG, "自定义布局数据已保存");
    }
    
    /**
     * 获取自定义布局数据
     * @return 布局数据JSON字符串，如果未设置返回null
     */
    public String getCustomLayoutData() {
        return prefs.getString(KEY_CUSTOM_LAYOUT_DATA, null);
    }
    
    /**
     * 清除自定义布局数据
     */
    public void clearCustomLayoutData() {
        prefs.edit().remove(KEY_CUSTOM_LAYOUT_DATA).apply();
        AppLog.d(TAG, "自定义布局数据已清除");
    }

    public int getCustomLayoutVersion() {
        return prefs.getInt(KEY_CUSTOM_LAYOUT_VERSION, 0);
    }

    public void setCustomLayoutVersion(int version) {
        prefs.edit().putInt(KEY_CUSTOM_LAYOUT_VERSION, version).apply();
    }
    
    /**
     * 根据旋转角度计算实际显示比例
     * @param width 原始宽度
     * @param height 原始高度
     * @param rotation 旋转角度 (0/90/180/270)
     * @return [displayWidth, displayHeight]
     */
    public static int[] calculateDisplayRatio(int width, int height, int rotation) {
        if (rotation == 90 || rotation == 270) {
            // 旋转90°或270°时，宽高互换
            return new int[]{height, width};
        }
        return new int[]{width, height};
    }
    
    /**
     * 获取按钮样式的显示名称
     */
    public static String getButtonStyleDisplayName(String style) {
        if (BUTTON_STYLE_MULTI.equals(style)) {
            return "多按钮";
        }
        return "标准";
    }
    
    /**
     * 获取按钮方向的显示名称
     */
    public static String getButtonOrientationDisplayName(String orientation) {
        if (BUTTON_ORIENTATION_VERTICAL.equals(orientation)) {
            return "竖版";
        }
        return "横版";
    }
    
    // ==================== 版本更新配置相关方法 ====================
    
    /**
     * 设置更新服务器地址
     * @param url 服务器地址（如 https://example.com/update/）
     */
    public void setUpdateServerUrl(String url) {
        if (url == null || url.trim().isEmpty()) {
            prefs.edit().remove(KEY_UPDATE_SERVER_URL).apply();
            AppLog.d(TAG, "清除更新服务器地址");
        } else {
            prefs.edit().putString(KEY_UPDATE_SERVER_URL, url.trim()).apply();
            AppLog.d(TAG, "更新服务器地址设置: " + url.trim());
        }
    }
    
    /**
     * 获取更新服务器地址
     * @return 服务器地址，默认为官方更新服务器
     */
    public String getUpdateServerUrl() {
        String url = prefs.getString(KEY_UPDATE_SERVER_URL, DEFAULT_UPDATE_SERVER_URL);
        if (url == null || url.trim().isEmpty()) {
            return null;
        }
        return url.trim();
    }
    
    /**
     * 检查是否已配置更新服务器
     * @return true 表示已配置
     */
    public boolean hasUpdateServerUrl() {
        return getUpdateServerUrl() != null;
    }

    // ==================== 全景影像避让配置相关方法 ====================

    /**
     * 设置全景影像避让开关
     */
    public void setAvmAvoidanceEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_AVM_AVOIDANCE_ENABLED, enabled).apply();
        AppLog.d(TAG, "全景影像避让设置: " + (enabled ? "启用" : "禁用"));
    }

    /**
     * 获取全景影像避让开关状态
     */
    public boolean isAvmAvoidanceEnabled() {
        return prefs.getBoolean(KEY_AVM_AVOIDANCE_ENABLED, false);
    }

    /**
     * 设置全景影像避让的Activity名称
     */
    public void setAvmAvoidanceActivity(String activityName) {
        prefs.edit().putString(KEY_AVM_AVOIDANCE_ACTIVITY, activityName).apply();
        AppLog.d(TAG, "全景影像避让Activity: " + activityName);
    }

    /**
     * 获取全景影像避让的Activity名称
     */
    public String getAvmAvoidanceActivity() {
        return prefs.getString(KEY_AVM_AVOIDANCE_ACTIVITY, "com.geely.avm_app.AvmRenderActivity");
    }

    // ==================== 前轮/后轮模式视图配置相关方法 ====================

    /**
     * 设置前轮模式左视图参数
     */
    public void setFrontWheelLeftViewParams(int width, int height, int x, int y, int rotation) {
        prefs.edit()
                .putInt(KEY_FRONT_WHEEL_LEFT_WIDTH, width)
                .putInt(KEY_FRONT_WHEEL_LEFT_HEIGHT, height)
                .putInt(KEY_FRONT_WHEEL_LEFT_X, x)
                .putInt(KEY_FRONT_WHEEL_LEFT_Y, y)
                .putInt(KEY_FRONT_WHEEL_LEFT_ROTATION, rotation)
                .apply();
        AppLog.d(TAG, "前轮模式左视图参数已保存: " + width + "x" + height + " @(" + x + "," + y + ") 旋转" + rotation + "°");
    }

    /**
     * 获取前轮模式左视图宽度
     */
    public int getFrontWheelLeftWidth(int defaultValue) {
        return prefs.getInt(KEY_FRONT_WHEEL_LEFT_WIDTH, defaultValue);
    }

    /**
     * 获取前轮模式左视图高度
     */
    public int getFrontWheelLeftHeight(int defaultValue) {
        return prefs.getInt(KEY_FRONT_WHEEL_LEFT_HEIGHT, defaultValue);
    }

    /**
     * 获取前轮模式左视图X位置
     */
    public int getFrontWheelLeftX(int defaultValue) {
        return prefs.getInt(KEY_FRONT_WHEEL_LEFT_X, defaultValue);
    }

    /**
     * 获取前轮模式左视图Y位置
     */
    public int getFrontWheelLeftY(int defaultValue) {
        return prefs.getInt(KEY_FRONT_WHEEL_LEFT_Y, defaultValue);
    }

    /**
     * 获取前轮模式左视图旋转角度
     */
    public int getFrontWheelLeftRotation(int defaultValue) {
        return prefs.getInt(KEY_FRONT_WHEEL_LEFT_ROTATION, defaultValue);
    }

    /**
     * 设置前轮模式右视图参数
     */
    public void setFrontWheelRightViewParams(int width, int height, int x, int y, int rotation) {
        prefs.edit()
                .putInt(KEY_FRONT_WHEEL_RIGHT_WIDTH, width)
                .putInt(KEY_FRONT_WHEEL_RIGHT_HEIGHT, height)
                .putInt(KEY_FRONT_WHEEL_RIGHT_X, x)
                .putInt(KEY_FRONT_WHEEL_RIGHT_Y, y)
                .putInt(KEY_FRONT_WHEEL_RIGHT_ROTATION, rotation)
                .apply();
        AppLog.d(TAG, "前轮模式右视图参数已保存: " + width + "x" + height + " @(" + x + "," + y + ") 旋转" + rotation + "°");
    }

    /**
     * 获取前轮模式右视图宽度
     */
    public int getFrontWheelRightWidth(int defaultValue) {
        return prefs.getInt(KEY_FRONT_WHEEL_RIGHT_WIDTH, defaultValue);
    }

    /**
     * 获取前轮模式右视图高度
     */
    public int getFrontWheelRightHeight(int defaultValue) {
        return prefs.getInt(KEY_FRONT_WHEEL_RIGHT_HEIGHT, defaultValue);
    }

    /**
     * 获取前轮模式右视图X位置
     */
    public int getFrontWheelRightX(int defaultValue) {
        return prefs.getInt(KEY_FRONT_WHEEL_RIGHT_X, defaultValue);
    }

    /**
     * 获取前轮模式右视图Y位置
     */
    public int getFrontWheelRightY(int defaultValue) {
        return prefs.getInt(KEY_FRONT_WHEEL_RIGHT_Y, defaultValue);
    }

    /**
     * 获取前轮模式右视图旋转角度
     */
    public int getFrontWheelRightRotation(int defaultValue) {
        return prefs.getInt(KEY_FRONT_WHEEL_RIGHT_ROTATION, defaultValue);
    }

    /**
     * 设置后轮模式左视图参数
     */
    public void setRearWheelLeftViewParams(int width, int height, int x, int y, int rotation) {
        prefs.edit()
                .putInt(KEY_REAR_WHEEL_LEFT_WIDTH, width)
                .putInt(KEY_REAR_WHEEL_LEFT_HEIGHT, height)
                .putInt(KEY_REAR_WHEEL_LEFT_X, x)
                .putInt(KEY_REAR_WHEEL_LEFT_Y, y)
                .putInt(KEY_REAR_WHEEL_LEFT_ROTATION, rotation)
                .apply();
        AppLog.d(TAG, "后轮模式左视图参数已保存: " + width + "x" + height + " @(" + x + "," + y + ") 旋转" + rotation + "°");
    }

    /**
     * 获取后轮模式左视图宽度
     */
    public int getRearWheelLeftWidth(int defaultValue) {
        return prefs.getInt(KEY_REAR_WHEEL_LEFT_WIDTH, defaultValue);
    }

    /**
     * 获取后轮模式左视图高度
     */
    public int getRearWheelLeftHeight(int defaultValue) {
        return prefs.getInt(KEY_REAR_WHEEL_LEFT_HEIGHT, defaultValue);
    }

    /**
     * 获取后轮模式左视图X位置
     */
    public int getRearWheelLeftX(int defaultValue) {
        return prefs.getInt(KEY_REAR_WHEEL_LEFT_X, defaultValue);
    }

    /**
     * 获取后轮模式左视图Y位置
     */
    public int getRearWheelLeftY(int defaultValue) {
        return prefs.getInt(KEY_REAR_WHEEL_LEFT_Y, defaultValue);
    }

    /**
     * 获取后轮模式左视图旋转角度
     */
    public int getRearWheelLeftRotation(int defaultValue) {
        return prefs.getInt(KEY_REAR_WHEEL_LEFT_ROTATION, defaultValue);
    }

    /**
     * 设置后轮模式右视图参数
     */
    public void setRearWheelRightViewParams(int width, int height, int x, int y, int rotation) {
        prefs.edit()
                .putInt(KEY_REAR_WHEEL_RIGHT_WIDTH, width)
                .putInt(KEY_REAR_WHEEL_RIGHT_HEIGHT, height)
                .putInt(KEY_REAR_WHEEL_RIGHT_X, x)
                .putInt(KEY_REAR_WHEEL_RIGHT_Y, y)
                .putInt(KEY_REAR_WHEEL_RIGHT_ROTATION, rotation)
                .apply();
        AppLog.d(TAG, "后轮模式右视图参数已保存: " + width + "x" + height + " @(" + x + "," + y + ") 旋转" + rotation + "°");
    }

    /**
     * 获取后轮模式右视图宽度
     */
    public int getRearWheelRightWidth(int defaultValue) {
        return prefs.getInt(KEY_REAR_WHEEL_RIGHT_WIDTH, defaultValue);
    }

    /**
     * 获取后轮模式右视图高度
     */
    public int getRearWheelRightHeight(int defaultValue) {
        return prefs.getInt(KEY_REAR_WHEEL_RIGHT_HEIGHT, defaultValue);
    }

    /**
     * 获取后轮模式右视图X位置
     */
    public int getRearWheelRightX(int defaultValue) {
        return prefs.getInt(KEY_REAR_WHEEL_RIGHT_X, defaultValue);
    }

    /**
     * 获取后轮模式右视图Y位置
     */
    public int getRearWheelRightY(int defaultValue) {
        return prefs.getInt(KEY_REAR_WHEEL_RIGHT_Y, defaultValue);
    }

    /**
     * 获取后轮模式右视图旋转角度
     */
    public int getRearWheelRightRotation(int defaultValue) {
        return prefs.getInt(KEY_REAR_WHEEL_RIGHT_ROTATION, defaultValue);
    }

    /**
     * 设置普通模式左视图参数
     */
    public void setNormalLeftViewParams(int width, int height, int x, int y, int rotation) {
        prefs.edit()
                .putInt(KEY_NORMAL_LEFT_WIDTH, width)
                .putInt(KEY_NORMAL_LEFT_HEIGHT, height)
                .putInt(KEY_NORMAL_LEFT_X, x)
                .putInt(KEY_NORMAL_LEFT_Y, y)
                .putInt(KEY_NORMAL_LEFT_ROTATION, rotation)
                .apply();
        AppLog.d(TAG, "普通模式左视图参数已保存: " + width + "x" + height + " @(" + x + "," + y + ") 旋转" + rotation + "°");
    }

    /**
     * 获取普通模式左视图宽度
     */
    public int getNormalLeftWidth(int defaultValue) {
        return prefs.getInt(KEY_NORMAL_LEFT_WIDTH, defaultValue);
    }

    /**
     * 获取普通模式左视图高度
     */
    public int getNormalLeftHeight(int defaultValue) {
        return prefs.getInt(KEY_NORMAL_LEFT_HEIGHT, defaultValue);
    }

    /**
     * 获取普通模式左视图X位置
     */
    public int getNormalLeftX(int defaultValue) {
        return prefs.getInt(KEY_NORMAL_LEFT_X, defaultValue);
    }

    /**
     * 获取普通模式左视图Y位置
     */
    public int getNormalLeftY(int defaultValue) {
        return prefs.getInt(KEY_NORMAL_LEFT_Y, defaultValue);
    }

    /**
     * 获取普通模式左视图旋转角度
     */
    public int getNormalLeftRotation(int defaultValue) {
        return prefs.getInt(KEY_NORMAL_LEFT_ROTATION, defaultValue);
    }

    /**
     * 设置普通模式右视图参数
     */
    public void setNormalRightViewParams(int width, int height, int x, int y, int rotation) {
        prefs.edit()
                .putInt(KEY_NORMAL_RIGHT_WIDTH, width)
                .putInt(KEY_NORMAL_RIGHT_HEIGHT, height)
                .putInt(KEY_NORMAL_RIGHT_X, x)
                .putInt(KEY_NORMAL_RIGHT_Y, y)
                .putInt(KEY_NORMAL_RIGHT_ROTATION, rotation)
                .apply();
        AppLog.d(TAG, "普通模式右视图参数已保存: " + width + "x" + height + " @(" + x + "," + y + ") 旋转" + rotation + "°");
    }

    /**
     * 获取普通模式右视图宽度
     */
    public int getNormalRightWidth(int defaultValue) {
        return prefs.getInt(KEY_NORMAL_RIGHT_WIDTH, defaultValue);
    }

    /**
     * 获取普通模式右视图高度
     */
    public int getNormalRightHeight(int defaultValue) {
        return prefs.getInt(KEY_NORMAL_RIGHT_HEIGHT, defaultValue);
    }

    /**
     * 获取普通模式右视图X位置
     */
    public int getNormalRightX(int defaultValue) {
        return prefs.getInt(KEY_NORMAL_RIGHT_X, defaultValue);
    }

    /**
     * 获取普通模式右视图Y位置
     */
    public int getNormalRightY(int defaultValue) {
        return prefs.getInt(KEY_NORMAL_RIGHT_Y, defaultValue);
    }

    /**
     * 获取普通模式右视图旋转角度
     */
    public int getNormalRightRotation(int defaultValue) {
        return prefs.getInt(KEY_NORMAL_RIGHT_ROTATION, defaultValue);
    }

    /**
     * 重置前轮模式视图参数为默认值
     */
    public void resetFrontWheelViewParams() {
        setFrontWheelLeftViewParams(1120, 662, 10, 397, 270);
        setFrontWheelRightViewParams(1211, 662, -76, 502, 90);
        AppLog.d(TAG, "前轮模式视图参数已重置为默认值");
    }

    /**
     * 重置后轮模式视图参数为默认值
     */
    public void resetRearWheelViewParams() {
        setRearWheelLeftViewParams(1120, 662, 10, -624, 270);
        setRearWheelRightViewParams(1298, 662, -164, -702, 90);
        AppLog.d(TAG, "后轮模式视图参数已重置为默认值");
    }

    /**
     * 重置普通模式视图参数为默认值
     * 普通模式下保持车辆控制区域可见，左右视图宽度相等
     */
    public void resetNormalViewParams(int defaultLeftWidth, int defaultLeftHeight, int defaultRightWidth, int defaultRightHeight, int containerHeight) {
        int halfHeight = (containerHeight - 20) / 2;
        int padding = 10;
        int vehicleControlWidth = 280;
        
        // 计算左右视图宽度，使其相等且右视图右边缘与后视图对齐
        int totalViewWidth = defaultLeftWidth + defaultRightWidth + vehicleControlWidth + padding * 4;
        // 从传入的宽度反推容器宽度，这里简化处理
        int leftViewWidth = defaultLeftWidth;
        int rightViewWidth = defaultRightWidth;

        setNormalLeftViewParams(leftViewWidth, halfHeight, padding, padding * 2 + halfHeight, 0);
        setNormalRightViewParams(rightViewWidth, halfHeight, padding * 2 + leftViewWidth + vehicleControlWidth, padding * 2 + halfHeight, 0);
        AppLog.d(TAG, "普通模式视图参数已重置为默认值");
    }

    // ==================== 录制配置访问方法 (D:\yuan重构新增) ====================

    /**
     * 获取录制配置实例
     */
    public RecordingConfig getRecordingConfig() {
        return new RecordingConfig(
                context.getSharedPreferences("recording_config", Context.MODE_PRIVATE),
                new RecordingConfig.CarModelProvider() {
                    @Override
                    public String getCarModel() {
                        return getCarModel();
                    }

                    @Override
                    public boolean isPanoramicMode() {
                        return getCameraCount() >= 4;
                    }
                }
        );
    }

    /**
     * 获取补盲配置实例
     */
    public BlindSpotConfig getBlindSpotConfig() {
        return new BlindSpotConfig(
                context.getSharedPreferences("blind_spot_config", Context.MODE_PRIVATE)
        );
    }

    /**
     * 检查是否使用新的录制架构（D:\yuan方案）
     */
    public boolean useNewRecordingArchitecture() {
        // 默认启用新的录制架构
        return prefs.getBoolean("use_new_recording_architecture", true);
    }

    /**
     * 设置是否使用新的录制架构
     */
    public void setUseNewRecordingArchitecture(boolean enabled) {
        prefs.edit().putBoolean("use_new_recording_architecture", enabled).apply();
        AppLog.d(TAG, "新录制架构设置: " + (enabled ? "启用" : "禁用"));
    }

    // ==================== 录制悬浮按钮配置 ====================

    private static final String KEY_RECORDING_FLOATING_ENABLED = "recording_floating_enabled";
    private static final String KEY_RECORDING_FLOATING_BUTTON_SIZE = "recording_floating_button_size";
    private static final String KEY_RECORDING_FLOATING_TIME_TEXT_SIZE = "recording_floating_time_text_size";
    private static final boolean DEFAULT_RECORDING_FLOATING_ENABLED = true;  // 默认开启
    private static final int DEFAULT_BUTTON_SIZE_DP = 64;
    private static final int DEFAULT_TIME_TEXT_SIZE_SP = 14;

    /**
     * 是否启用录制悬浮按钮
     */
    public boolean isRecordingFloatingEnabled() {
        return prefs.getBoolean(KEY_RECORDING_FLOATING_ENABLED, DEFAULT_RECORDING_FLOATING_ENABLED);
    }

    /**
     * 设置录制悬浮按钮启用状态
     */
    public void setRecordingFloatingEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_RECORDING_FLOATING_ENABLED, enabled).apply();
        AppLog.d(TAG, "录制悬浮按钮设置: " + (enabled ? "启用" : "禁用"));
    }

    /**
     * 获取录制悬浮按钮大小（dp）
     */
    public int getRecordingFloatingButtonSizeDp() {
        return prefs.getInt(KEY_RECORDING_FLOATING_BUTTON_SIZE, DEFAULT_BUTTON_SIZE_DP);
    }

    /**
     * 设置录制悬浮按钮大小（dp）
     */
    public void setRecordingFloatingButtonSizeDp(int sizeDp) {
        prefs.edit().putInt(KEY_RECORDING_FLOATING_BUTTON_SIZE, sizeDp).apply();
        AppLog.d(TAG, "录制悬浮按钮大小设置: " + sizeDp + "dp");
    }

    /**
     * 获取录制悬浮按钮时间文字大小（sp）
     */
    public int getRecordingFloatingTimeTextSizeSp() {
        return prefs.getInt(KEY_RECORDING_FLOATING_TIME_TEXT_SIZE, DEFAULT_TIME_TEXT_SIZE_SP);
    }

    /**
     * 设置录制悬浮按钮时间文字大小（sp）
     */
    public void setRecordingFloatingTimeTextSizeSp(int sizeSp) {
        prefs.edit().putInt(KEY_RECORDING_FLOATING_TIME_TEXT_SIZE, sizeSp).apply();
        AppLog.d(TAG, "录制悬浮按钮时间文字大小设置: " + sizeSp + "sp");
    }

    // ==================== MJPEG 流配置 ====================
    // 默认值：820×320 横屏 / 端口 8080 / 质量 30 / pan 居中 / cover 1.0

    public boolean isMjpegStreamEnabled() {
        return AppFeatures.NETWORK_STREAMING && prefs.getBoolean(KEY_MJPEG_STREAM_ENABLED, false);
    }

    /** Apply the requested daily recording profile once; Feishu still requests all cameras. */
    public void applyE5RecordingProfile() {
        if ((!CAR_MODEL_GALAXY_E5.equals(getCarModel()) && !CAR_MODEL_E5_MULTI.equals(getCarModel()))
                || prefs.getBoolean(KEY_E5_THREE_CAMERA_PROFILE, false)) return;
        prefs.edit()
                .putBoolean(KEY_RECORDING_CAMERA_FRONT_ENABLED, false)
                .putBoolean(KEY_RECORDING_CAMERA_BACK_ENABLED, true)
                .putBoolean(KEY_RECORDING_CAMERA_LEFT_ENABLED, true)
                .putBoolean(KEY_RECORDING_CAMERA_RIGHT_ENABLED, true)
                .putBoolean(KEY_E5_THREE_CAMERA_PROFILE, true)
                .apply();
    }

    public void setMjpegStreamEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MJPEG_STREAM_ENABLED, enabled).apply();
        AppLog.d(TAG, "MJPEG流总开关: " + enabled);
    }

    public String getMjpegStreamCamera() {
        return prefs.getString(KEY_MJPEG_STREAM_CAMERA, "left");
    }

    public void setMjpegStreamCamera(String position) {
        prefs.edit().putString(KEY_MJPEG_STREAM_CAMERA, position).apply();
    }

    public int getMjpegStreamPort() {
        return prefs.getInt(KEY_MJPEG_STREAM_PORT, 29543);
    }

    public void setMjpegStreamPort(int port) {
        prefs.edit().putInt(KEY_MJPEG_STREAM_PORT, Math.max(1024, Math.min(65535, port))).apply();
    }

    public int getMjpegStreamWidth() {
        return prefs.getInt(KEY_MJPEG_STREAM_WIDTH, 820);
    }

    public void setMjpegStreamWidth(int w) {
        prefs.edit().putInt(KEY_MJPEG_STREAM_WIDTH, Math.max(80, Math.min(1920, w))).apply();
    }

    public int getMjpegStreamHeight() {
        return prefs.getInt(KEY_MJPEG_STREAM_HEIGHT, 320);
    }

    public void setMjpegStreamHeight(int h) {
        prefs.edit().putInt(KEY_MJPEG_STREAM_HEIGHT, Math.max(80, Math.min(1920, h))).apply();
    }

    public int getMjpegStreamQuality() {
        return prefs.getInt(KEY_MJPEG_STREAM_QUALITY, 30);
    }

    public void setMjpegStreamQuality(int q) {
        prefs.edit().putInt(KEY_MJPEG_STREAM_QUALITY, Math.max(1, Math.min(95, q))).apply();
    }

    public float getMjpegStreamPanX() {
        return prefs.getFloat(KEY_MJPEG_STREAM_PAN_X, 0.5f);
    }

    public void setMjpegStreamPanX(float v) {
        prefs.edit().putFloat(KEY_MJPEG_STREAM_PAN_X, Math.max(0f, Math.min(1f, v))).apply();
    }

    public float getMjpegStreamPanY() {
        return prefs.getFloat(KEY_MJPEG_STREAM_PAN_Y, 0.5f);
    }

    public void setMjpegStreamPanY(float v) {
        prefs.edit().putFloat(KEY_MJPEG_STREAM_PAN_Y, Math.max(0f, Math.min(1f, v))).apply();
    }

    public float getMjpegStreamCoverScale() {
        return prefs.getFloat(KEY_MJPEG_STREAM_COVER_SCALE, 1.0f);
    }

    public void setMjpegStreamCoverScale(float s) {
        prefs.edit().putFloat(KEY_MJPEG_STREAM_COVER_SCALE, Math.max(1.0f, Math.min(4.0f, s))).apply();
    }

    public boolean isMjpegStreamLinkageMode() {
        return prefs.getBoolean(KEY_MJPEG_STREAM_LINKAGE_MODE, false);
    }

    public void setMjpegStreamLinkageMode(boolean enabled) {
        prefs.edit().putBoolean(KEY_MJPEG_STREAM_LINKAGE_MODE, enabled).apply();
        AppLog.d(TAG, "MJPEG流联动模式: " + enabled);
    }

    /** 传输协议：HTTP（MJPEG over HTTP）/ TCP（裸 TCP）/ UDP（分片）/ RTP（RTP/JPEG）。 */
    public String getMjpegStreamProtocol() {
        String proto = prefs.getString(KEY_MJPEG_STREAM_PROTOCOL, "HTTP");
        if ("TCP".equalsIgnoreCase(proto)) return "TCP";
        if ("UDP".equalsIgnoreCase(proto)) return "UDP";
        if ("RTP".equalsIgnoreCase(proto)) return "RTP";
        return "HTTP";
    }

    public void setMjpegStreamProtocol(String proto) {
        String normalized;
        if ("TCP".equalsIgnoreCase(proto)) normalized = "TCP";
        else if ("UDP".equalsIgnoreCase(proto)) normalized = "UDP";
        else if ("RTP".equalsIgnoreCase(proto)) normalized = "RTP";
        else normalized = "HTTP";
        prefs.edit().putString(KEY_MJPEG_STREAM_PROTOCOL, normalized).apply();
        AppLog.d(TAG, "MJPEG流协议: " + normalized);
    }

    // ==================== 客户端推流模式配置 ====================

    /** 流模式：SERVER（服务器，监听端口等连接）或 CLIENT（客户端，主动连 ESP32）。 */
    public String getMjpegStreamMode() {
        String mode = prefs.getString(KEY_MJPEG_STREAM_MODE, "SERVER");
        return "CLIENT".equalsIgnoreCase(mode) ? "CLIENT" : "SERVER";
    }

    public void setMjpegStreamMode(String mode) {
        String normalized = "CLIENT".equalsIgnoreCase(mode) ? "CLIENT" : "SERVER";
        prefs.edit().putString(KEY_MJPEG_STREAM_MODE, normalized).apply();
        AppLog.d(TAG, "MJPEG流模式: " + normalized);
    }

    public String getMjpegStreamClientHost() {
        return prefs.getString(KEY_MJPEG_STREAM_CLIENT_HOST, "");
    }

    public void setMjpegStreamClientHost(String host) {
        prefs.edit().putString(KEY_MJPEG_STREAM_CLIENT_HOST,
                host != null ? host.trim() : "").apply();
    }

    public int getMjpegStreamClientPort() {
        return prefs.getInt(KEY_MJPEG_STREAM_CLIENT_PORT, 8080);
    }

    public void setMjpegStreamClientPort(int port) {
        prefs.edit().putInt(KEY_MJPEG_STREAM_CLIENT_PORT, Math.max(1, Math.min(65535, port))).apply();
    }

    public boolean isMjpegStreamAutoDiscover() {
        return prefs.getBoolean(KEY_MJPEG_STREAM_AUTO_DISCOVER, true);
    }

    public void setMjpegStreamAutoDiscover(boolean enabled) {
        prefs.edit().putBoolean(KEY_MJPEG_STREAM_AUTO_DISCOVER, enabled).apply();
    }

    // Legacy keys are still used by Wi-Fi HUD rotation/settings; no camera correction pipeline.
    private static final String KEY_FISHEYE_CORRECTION_PREFIX = "fisheye_correction_";
    private String getFisheyeCorrectionKey(String cameraPos, String suffix) {
        return KEY_FISHEYE_CORRECTION_PREFIX + cameraPos + "_" + suffix;
    }

    // --- K1 (主畸变系数) ---
    public void setFisheyeCorrectionK1(String cameraPos, float k1) {
        prefs.edit().putFloat(getFisheyeCorrectionKey(cameraPos, "k1"), k1).apply();
    }

    public float getFisheyeCorrectionK1(String cameraPos) {
        return prefs.getFloat(getFisheyeCorrectionKey(cameraPos, "k1"), 0.0f);
    }

    // --- K2 (二次畸变系数) ---
    public void setFisheyeCorrectionK2(String cameraPos, float k2) {
        prefs.edit().putFloat(getFisheyeCorrectionKey(cameraPos, "k2"), k2).apply();
    }

    public float getFisheyeCorrectionK2(String cameraPos) {
        return prefs.getFloat(getFisheyeCorrectionKey(cameraPos, "k2"), 0.0f);
    }

    // --- Zoom (矫正后缩放) ---
    public void setFisheyeCorrectionZoom(String cameraPos, float zoom) {
        prefs.edit().putFloat(getFisheyeCorrectionKey(cameraPos, "zoom"), zoom).apply();
    }

    public float getFisheyeCorrectionZoom(String cameraPos) {
        return prefs.getFloat(getFisheyeCorrectionKey(cameraPos, "zoom"), 1.0f);
    }

    // --- CenterX (畸变中心X偏移) ---
    public void setFisheyeCorrectionCenterX(String cameraPos, float cx) {
        prefs.edit().putFloat(getFisheyeCorrectionKey(cameraPos, "center_x"), cx).apply();
    }

    public float getFisheyeCorrectionCenterX(String cameraPos) {
        return prefs.getFloat(getFisheyeCorrectionKey(cameraPos, "center_x"), 0.5f);
    }

    // --- CenterY (畸变中心Y偏移) ---
    public void setFisheyeCorrectionCenterY(String cameraPos, float cy) {
        prefs.edit().putFloat(getFisheyeCorrectionKey(cameraPos, "center_y"), cy).apply();
    }

    public float getFisheyeCorrectionCenterY(String cameraPos) {
        return prefs.getFloat(getFisheyeCorrectionKey(cameraPos, "center_y"), 0.5f);
    }

    // --- Rotation (旋转角度) ---
    public void setFisheyeCorrectionRotation(String cameraPos, int rotation) {
        prefs.edit().putInt(getFisheyeCorrectionKey(cameraPos, "rotation"), rotation).apply();
    }

    public int getFisheyeCorrectionRotation(String cameraPos) {
        return prefs.getInt(getFisheyeCorrectionKey(cameraPos, "rotation"), 0);
    }

    // ==================== 外观与交互配置 ====================

    public static final String START_PAGE_RECORDING = "recording";
    public static final String START_PAGE_PLAYBACK = "playback";
    public static final String START_PAGE_SETTINGS = "settings";

    public static final String UI_SCALE_STANDARD = "standard";
    public static final String UI_SCALE_LARGE = "large";
    public static final float UI_SCALE_LARGE_MULTIPLIER = 1.16f;

    private static final String KEY_DEFAULT_START_PAGE = "default_start_page";
    private static final String KEY_CONFIRM_DOOR_EXIT = "confirm_door_exit";
    private static final String KEY_DOOR_EXIT_DELAY_SECONDS = "door_exit_delay_seconds";
    private static final String KEY_UI_SCALE_MODE = "ui_scale_mode";
    public static final int DEFAULT_DOOR_EXIT_DELAY_SECONDS = 5;

    /** 规范化启动页标识，未知值回退到默认「记录仪」。 */
    public static String normalizeDefaultStartPage(String page) {
        if (START_PAGE_PLAYBACK.equals(page)) return START_PAGE_PLAYBACK;
        if (START_PAGE_SETTINGS.equals(page)) return START_PAGE_SETTINGS;
        return START_PAGE_RECORDING;
    }

    /** 规范化开门退出确认倒计时秒数（仅允许 3/5/10/15/30 秒，其他值回退到默认 5 秒）。 */
    public static int normalizeDoorExitDelaySeconds(int seconds) {
        if (seconds == 3 || seconds == 5 || seconds == 10 || seconds == 15 || seconds == 30) {
            return seconds;
        }
        return DEFAULT_DOOR_EXIT_DELAY_SECONDS;
    }

    public String getDefaultStartPage() {
        return normalizeDefaultStartPage(prefs.getString(KEY_DEFAULT_START_PAGE, START_PAGE_RECORDING));
    }

    public void setDefaultStartPage(String page) {
        String normalized = normalizeDefaultStartPage(page);
        prefs.edit().putString(KEY_DEFAULT_START_PAGE, normalized).apply();
        AppLog.d(TAG, "默认启动页已设置: " + normalized);
    }

    /** 车门打开确认退出开关持久化（T02 预留，T06 接入 VehicleSignalHub 自动触发）。 */
    public boolean isConfirmDoorExitEnabled() {
        return prefs.getBoolean(KEY_CONFIRM_DOOR_EXIT, false);
    }

    public void setConfirmDoorExitEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_CONFIRM_DOOR_EXIT, enabled).apply();
        AppLog.d(TAG, "下车退出确认开关已设置: " + enabled);
    }

    /** 开门退出确认弹窗倒计时秒数（3/5/10/15/30 秒，T06 复用）。 */
    public int getDoorExitDelaySeconds() {
        return normalizeDoorExitDelaySeconds(
                prefs.getInt(KEY_DOOR_EXIT_DELAY_SECONDS, DEFAULT_DOOR_EXIT_DELAY_SECONDS));
    }

    public void setDoorExitDelaySeconds(int seconds) {
        int normalized = normalizeDoorExitDelaySeconds(seconds);
        prefs.edit().putInt(KEY_DOOR_EXIT_DELAY_SECONDS, normalized).apply();
        AppLog.d(TAG, "下车退出确认倒计时已设置: " + normalized + "s");
    }

    /** 菜单与按钮缩放档位：standard（标准自适应）或 large（车机大号）。 */
    public static String normalizeUiScaleMode(@Nullable String mode) {
        return UI_SCALE_LARGE.equals(mode) ? UI_SCALE_LARGE : UI_SCALE_STANDARD;
    }

    /** 菜单与按钮缩放倍率。 */
    public static float getUiScaleMultiplier(@Nullable String mode) {
        return UI_SCALE_LARGE.equals(normalizeUiScaleMode(mode)) ? UI_SCALE_LARGE_MULTIPLIER : 1.0f;
    }

    public String getUiScaleMode() {
        return normalizeUiScaleMode(prefs.getString(KEY_UI_SCALE_MODE, UI_SCALE_STANDARD));
    }

    public void setUiScaleMode(@Nullable String mode) {
        String normalized = normalizeUiScaleMode(mode);
        prefs.edit().putString(KEY_UI_SCALE_MODE, normalized).apply();
        AppLog.d(TAG, "菜单与按钮缩放档位已设置: " + normalized);
    }

    public float getUiScaleMultiplier() {
        return getUiScaleMultiplier(getUiScaleMode());
    }

    // ==================== T03 多模式主预览与快捷键配置 ====================

    public static final String PREVIEW_MODE_B = "mode_b";
    public static final String PREVIEW_MODE_C = "mode_c";
    public static final String PREVIEW_MODE_A = "mode_a"; // T07：360 全景 + 分视角模式
    public static final String PREVIEW_MODE_D = "mode_d"; // Pack B：双视角（左前/后手动 + 右侧视角随转向灯/方向盘/手动）
    public static final String PREVIEW_MODE_E = "mode_e"; // 左右双摄视图（左侧左摄 + 右侧右摄）

    public static final String MODE_D_SIDE_LINKAGE_STEERING = "steering";       // 随方向盘转角切换左/右视
    public static final String MODE_D_SIDE_LINKAGE_TURN_SIGNAL = "turn_signal"; // 随左右转向灯切换左/右视
    public static final String MODE_D_SIDE_LINKAGE_MANUAL = "manual";           // 仅画内按钮手动切换左/右视

    public static final String CORNER_NAV_AUTO = "auto";     // 仅沉浸全屏显示
    public static final String CORNER_NAV_ALWAYS = "always"; // 始终显示
    public static final String CORNER_NAV_HIDDEN = "hidden"; // 隐藏

    private static final String KEY_PREVIEW_MODE = "t03_preview_mode";
    private static final String KEY_MODE_D_SIDE_LINKAGE_MODE = "mode_d_side_linkage_mode";
    private static final String KEY_CORNER_NAV_MODE = "t03_corner_nav_mode";
    private static final String KEY_VIEW_SHORTCUTS_ENABLED = "t03_view_shortcuts_enabled";
    private static final String KEY_PREVIEW_SLOT_FILL_PREFIX = "preview_slot_fill_";
    private static final String KEY_PREVIEW_SLOT_ZOOM_PREFIX = "preview_slot_zoom_";
    private static final String KEY_PREVIEW_SLOT_PAN_X_PREFIX = "preview_slot_pan_x_";
    private static final String KEY_PREVIEW_SLOT_PAN_Y_PREFIX = "preview_slot_pan_y_";

    /** 规范化主预览模式；与模式 A/B/C/D/E 并列可选。 */
    public static String normalizePreviewMode(String mode) {
        if (PREVIEW_MODE_A.equals(mode)) {
            return PREVIEW_MODE_A;
        }
        if (PREVIEW_MODE_C.equals(mode)) {
            return PREVIEW_MODE_C;
        }
        if (PREVIEW_MODE_D.equals(mode)) {
            return PREVIEW_MODE_D;
        }
        if (PREVIEW_MODE_E.equals(mode)) {
            return PREVIEW_MODE_E;
        }
        return PREVIEW_MODE_B;
    }

    public String getPreviewMode() {
        return normalizePreviewMode(prefs.getString(KEY_PREVIEW_MODE, PREVIEW_MODE_B));
    }

    public void setPreviewMode(String mode) {
        String normalized = normalizePreviewMode(mode);
        prefs.edit().putString(KEY_PREVIEW_MODE, normalized).apply();
        AppLog.d(TAG, "主预览模式已设置: " + normalized);
    }

    /** 规范化模式 D 右侧画面（左/右视）自动联动方式，默认随方向盘转向。 */
    public static String normalizeModeDSideLinkageMode(String mode) {
        if (MODE_D_SIDE_LINKAGE_TURN_SIGNAL.equals(mode)) {
            return MODE_D_SIDE_LINKAGE_TURN_SIGNAL;
        }
        if (MODE_D_SIDE_LINKAGE_MANUAL.equals(mode)) {
            return MODE_D_SIDE_LINKAGE_MANUAL;
        }
        return MODE_D_SIDE_LINKAGE_STEERING;
    }

    public String getModeDSideLinkageMode() {
        return normalizeModeDSideLinkageMode(
                prefs.getString(KEY_MODE_D_SIDE_LINKAGE_MODE, MODE_D_SIDE_LINKAGE_STEERING));
    }

    public void setModeDSideLinkageMode(String mode) {
        String normalized = normalizeModeDSideLinkageMode(mode);
        prefs.edit().putString(KEY_MODE_D_SIDE_LINKAGE_MODE, normalized).apply();
        AppLog.d(TAG, "模式 D 右侧联动方式已设置: " + normalized);
    }

    private static String slotTransformKey(String prefix, String modeKey, String cameraKey) {
        String safeMode = normalizePreviewMode(modeKey);
        String safeCam = cameraKey != null ? cameraKey : "front";
        return prefix + safeMode + "_" + safeCam;
    }

    public boolean isPreviewSlotFillContainer(String modeKey, String cameraKey) {
        return prefs.getBoolean(slotTransformKey(KEY_PREVIEW_SLOT_FILL_PREFIX, modeKey, cameraKey), true);
    }

    public void setPreviewSlotFillContainer(String modeKey, String cameraKey, boolean fillContainer) {
        prefs.edit().putBoolean(slotTransformKey(KEY_PREVIEW_SLOT_FILL_PREFIX, modeKey, cameraKey), fillContainer).apply();
    }

    public float getPreviewSlotZoom(String modeKey, String cameraKey) {
        float val = prefs.getFloat(slotTransformKey(KEY_PREVIEW_SLOT_ZOOM_PREFIX, modeKey, cameraKey), 1.0f);
        if (!Float.isFinite(val)) return 1.0f;
        return Math.max(0.5f, Math.min(3.0f, val));
    }

    public void setPreviewSlotZoom(String modeKey, String cameraKey, float zoom) {
        float safe = Float.isFinite(zoom) ? Math.max(0.5f, Math.min(3.0f, zoom)) : 1.0f;
        prefs.edit().putFloat(slotTransformKey(KEY_PREVIEW_SLOT_ZOOM_PREFIX, modeKey, cameraKey), safe).apply();
    }

    public float getPreviewSlotPanX(String modeKey, String cameraKey) {
        float val = prefs.getFloat(slotTransformKey(KEY_PREVIEW_SLOT_PAN_X_PREFIX, modeKey, cameraKey), 0f);
        return Float.isFinite(val) ? Math.max(-0.5f, Math.min(0.5f, val)) : 0f;
    }

    public float getPreviewSlotPanY(String modeKey, String cameraKey) {
        float val = prefs.getFloat(slotTransformKey(KEY_PREVIEW_SLOT_PAN_Y_PREFIX, modeKey, cameraKey), 0f);
        return Float.isFinite(val) ? Math.max(-0.5f, Math.min(0.5f, val)) : 0f;
    }

    public void setPreviewSlotPan(String modeKey, String cameraKey, float panX, float panY) {
        float sx = Float.isFinite(panX) ? Math.max(-0.5f, Math.min(0.5f, panX)) : 0f;
        float sy = Float.isFinite(panY) ? Math.max(-0.5f, Math.min(0.5f, panY)) : 0f;
        prefs.edit()
                .putFloat(slotTransformKey(KEY_PREVIEW_SLOT_PAN_X_PREFIX, modeKey, cameraKey), sx)
                .putFloat(slotTransformKey(KEY_PREVIEW_SLOT_PAN_Y_PREFIX, modeKey, cameraKey), sy)
                .apply();
    }

    public void resetPreviewSlotTransform(String modeKey, String cameraKey) {
        prefs.edit()
                .remove(slotTransformKey(KEY_PREVIEW_SLOT_FILL_PREFIX, modeKey, cameraKey))
                .remove(slotTransformKey(KEY_PREVIEW_SLOT_ZOOM_PREFIX, modeKey, cameraKey))
                .remove(slotTransformKey(KEY_PREVIEW_SLOT_PAN_X_PREFIX, modeKey, cameraKey))
                .remove(slotTransformKey(KEY_PREVIEW_SLOT_PAN_Y_PREFIX, modeKey, cameraKey))
                .apply();
    }

    /** 规范化左上角「返回 / 设置」悬浮快捷键显示策略，未知值回退到「仅全屏显示」。 */
    public static String normalizePreviewCornerNavMode(String mode) {
        if (CORNER_NAV_ALWAYS.equals(mode)) return CORNER_NAV_ALWAYS;
        if (CORNER_NAV_HIDDEN.equals(mode)) return CORNER_NAV_HIDDEN;
        return CORNER_NAV_AUTO;
    }

    public String getPreviewCornerNavMode() {
        return normalizePreviewCornerNavMode(prefs.getString(KEY_CORNER_NAV_MODE, CORNER_NAV_AUTO));
    }

    public void setPreviewCornerNavMode(String mode) {
        String normalized = normalizePreviewCornerNavMode(mode);
        prefs.edit().putString(KEY_CORNER_NAV_MODE, normalized).apply();
        AppLog.d(TAG, "左上角返回/设置快捷键策略已设置: " + normalized);
    }

    private static final String KEY_PREVIEW_ROUNDED_CLIP_ENABLED = "preview_rounded_clip_enabled";

    public boolean isPreviewViewShortcutsEnabled() {
        return prefs.getBoolean(KEY_VIEW_SHORTCUTS_ENABLED, true);
    }

    public void setPreviewViewShortcutsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_VIEW_SHORTCUTS_ENABLED, enabled).apply();
        AppLog.d(TAG, "画面内视图切换快捷键显隐已设置: " + enabled);
    }

    /**
     * 主预览窗格是否启用 16dp 硬件圆角裁剪。
     * 默认关闭以减少多路 TextureView 在车机 RenderThread 上的圆角裁剪合成开销；用户可在外观设置随时开启。
     */
    public boolean isPreviewRoundedClipEnabled() {
        return prefs.getBoolean(KEY_PREVIEW_ROUNDED_CLIP_ENABLED, false);
    }

    public void setPreviewRoundedClipEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_PREVIEW_ROUNDED_CLIP_ENABLED, enabled).apply();
        AppLog.d(TAG, "预览窗格圆角裁剪已设置: " + enabled);
    }

    // ==================== T04 悬浮小窗与双镜像配置 ====================

    private static final String KEY_PREVIEW_PRESENTATION = "t04_preview_presentation";
    private static final String KEY_STANDALONE_WINDOW_X = "t04_standalone_window_x";
    private static final String KEY_STANDALONE_WINDOW_Y = "t04_standalone_window_y";
    private static final String KEY_STANDALONE_WINDOW_WIDTH = "t04_standalone_window_width";
    private static final String KEY_STANDALONE_WINDOW_HEIGHT = "t04_standalone_window_height";
    private static final String KEY_STANDALONE_WINDOW_CAMERA = "t04_standalone_window_camera";
    private static final String KEY_ACCESSIBILITY_OVERLAY_ENABLED = "t04_accessibility_overlay_enabled";
    private static final String KEY_BLIND_SPOT_SUPPRESS_ON_360 = "t04_blind_spot_suppress_on_360";
    private static final String KEY_T04_MIRROR_MIGRATED_V1 = "t04_mirror_migrated_v1";

    public static final int DEFAULT_STANDALONE_WINDOW_X = 60;
    public static final int DEFAULT_STANDALONE_WINDOW_Y = 90;
    public static final int DEFAULT_STANDALONE_WINDOW_WIDTH = 720;
    public static final int DEFAULT_STANDALONE_WINDOW_HEIGHT = 440;

    public PreviewPresentation getPreviewPresentation() {
        return PreviewPresentation.fromKey(prefs.getString(KEY_PREVIEW_PRESENTATION, PreviewPresentation.SIDEBAR.getKey()));
    }

    public String getPreviewPresentationKey() {
        return getPreviewPresentation().getKey();
    }

    public void setPreviewPresentation(PreviewPresentation presentation) {
        PreviewPresentation safe = presentation != null ? presentation : PreviewPresentation.SIDEBAR;
        prefs.edit().putString(KEY_PREVIEW_PRESENTATION, safe.getKey()).apply();
    }

    public void setPreviewPresentationKey(String rawKey) {
        setPreviewPresentation(PreviewPresentation.fromKey(rawKey));
    }

    public int getStandaloneWindowX() {
        return prefs.getInt(KEY_STANDALONE_WINDOW_X, DEFAULT_STANDALONE_WINDOW_X);
    }

    public int getStandaloneWindowY() {
        return prefs.getInt(KEY_STANDALONE_WINDOW_Y, DEFAULT_STANDALONE_WINDOW_Y);
    }

    public void setStandaloneWindowPosition(int x, int y) {
        prefs.edit()
                .putInt(KEY_STANDALONE_WINDOW_X, x)
                .putInt(KEY_STANDALONE_WINDOW_Y, y)
                .apply();
    }

    public int getStandaloneWindowWidth() {
        return prefs.getInt(KEY_STANDALONE_WINDOW_WIDTH, DEFAULT_STANDALONE_WINDOW_WIDTH);
    }

    public int getStandaloneWindowHeight() {
        return prefs.getInt(KEY_STANDALONE_WINDOW_HEIGHT, DEFAULT_STANDALONE_WINDOW_HEIGHT);
    }

    public void setStandaloneWindowSize(int width, int height) {
        prefs.edit()
                .putInt(KEY_STANDALONE_WINDOW_WIDTH, width)
                .putInt(KEY_STANDALONE_WINDOW_HEIGHT, height)
                .apply();
    }

    public void resetStandaloneWindowBounds() {
        prefs.edit()
                .remove(KEY_STANDALONE_WINDOW_X)
                .remove(KEY_STANDALONE_WINDOW_Y)
                .remove(KEY_STANDALONE_WINDOW_WIDTH)
                .remove(KEY_STANDALONE_WINDOW_HEIGHT)
                .apply();
    }

    public String getStandaloneWindowCamera() {
        return prefs.getString(KEY_STANDALONE_WINDOW_CAMERA, "front");
    }

    public void setStandaloneWindowCamera(String cameraPosition) {
        if (cameraPosition == null || cameraPosition.trim().isEmpty()) {
            return;
        }
        prefs.edit().putString(KEY_STANDALONE_WINDOW_CAMERA, cameraPosition).apply();
    }

    public boolean isAccessibilityOverlayEnabled() {
        return prefs.getBoolean(KEY_ACCESSIBILITY_OVERLAY_ENABLED, true);
    }

    public void setAccessibilityOverlayEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ACCESSIBILITY_OVERLAY_ENABLED, enabled).apply();
    }

    public boolean isBlindSpotSuppressOn360() {
        return prefs.getBoolean(KEY_BLIND_SPOT_SUPPRESS_ON_360, true);
    }

    public void setBlindSpotSuppressOn360(boolean enabled) {
        prefs.edit().putBoolean(KEY_BLIND_SPOT_SUPPRESS_ON_360, enabled).apply();
    }

    private static String physicalMirrorKey(String cameraPosition, boolean vertical) {
        return (vertical ? "phys_mirror_v_" : "phys_mirror_h_") + normalizeCameraPos(cameraPosition);
    }

    private static String outputMirrorKey(MirrorTarget target, String cameraPosition, boolean vertical) {
        MirrorTarget safeTarget = target != null ? target : MirrorTarget.BLIND_SPOT;
        return "out_mirror_" + safeTarget.getKey() + "_" + normalizeCameraPos(cameraPosition)
                + (vertical ? "_v" : "_h");
    }

    private static String normalizeCameraPos(String cameraPosition) {
        if ("front".equals(cameraPosition) || "back".equals(cameraPosition)
                || "left".equals(cameraPosition) || "right".equals(cameraPosition)) {
            return cameraPosition;
        }
        return "front";
    }

    private void ensureT04MirrorMigrated() {
        if (prefs.getBoolean(KEY_T04_MIRROR_MIGRATED_V1, false)) {
            return;
        }
        SharedPreferences.Editor editor = prefs.edit();
        String[] positions = new String[]{"front", "back", "left", "right"};
        for (String pos : positions) {
            String legacyBlindH = "blind_spot_correction_" + pos + "_mirror_h";
            String legacyBlindV = "blind_spot_correction_" + pos + "_mirror_v";
            if (prefs.contains(legacyBlindH)) {
                boolean h = prefs.getBoolean(legacyBlindH, false);
                String blindOutH = outputMirrorKey(MirrorTarget.BLIND_SPOT, pos, false);
                String secOutH = outputMirrorKey(MirrorTarget.SECONDARY_HUD, pos, false);
                if (!prefs.contains(blindOutH)) {
                    editor.putBoolean(blindOutH, h);
                }
                if (!prefs.contains(secOutH)) {
                    editor.putBoolean(secOutH, h);
                }
            }
            if (prefs.contains(legacyBlindV)) {
                boolean v = prefs.getBoolean(legacyBlindV, false);
                String blindOutV = outputMirrorKey(MirrorTarget.BLIND_SPOT, pos, true);
                String secOutV = outputMirrorKey(MirrorTarget.SECONDARY_HUD, pos, true);
                if (!prefs.contains(blindOutV)) {
                    editor.putBoolean(blindOutV, v);
                }
                if (!prefs.contains(secOutV)) {
                    editor.putBoolean(secOutV, v);
                }
            }
        }
        editor.putBoolean(KEY_T04_MIRROR_MIGRATED_V1, true);
        editor.apply();
    }

    @Override
    public boolean isPhysicalMirrorH(String cameraPosition) {
        ensureT04MirrorMigrated();
        return prefs.getBoolean(physicalMirrorKey(cameraPosition, false), false);
    }

    @Override
    public boolean isPhysicalMirrorV(String cameraPosition) {
        ensureT04MirrorMigrated();
        return prefs.getBoolean(physicalMirrorKey(cameraPosition, true), false);
    }

    public void setPhysicalMirrorH(String cameraPosition, boolean mirror) {
        ensureT04MirrorMigrated();
        prefs.edit().putBoolean(physicalMirrorKey(cameraPosition, false), mirror).apply();
    }

    public void setPhysicalMirrorV(String cameraPosition, boolean mirror) {
        ensureT04MirrorMigrated();
        prefs.edit().putBoolean(physicalMirrorKey(cameraPosition, true), mirror).apply();
    }

    @Override
    public boolean isOutputMirrorH(MirrorTarget target, String cameraPosition) {
        ensureT04MirrorMigrated();
        MirrorTarget safeTarget = target != null ? target : MirrorTarget.BLIND_SPOT;
        String pos = normalizeCameraPos(cameraPosition);
        String key = outputMirrorKey(safeTarget, pos, false);
        if (prefs.contains(key)) {
            return prefs.getBoolean(key, false);
        }
        if (safeTarget == MirrorTarget.BLIND_SPOT || safeTarget == MirrorTarget.SECONDARY_HUD) {
            String legacyKey = "blind_spot_correction_" + pos + "_mirror_h";
            if (prefs.contains(legacyKey)) {
                return prefs.getBoolean(legacyKey, false);
            }
        }
        return CameraMirrorPolicy.defaultOutputMirrorH(safeTarget, pos);
    }

    @Override
    public boolean isOutputMirrorV(MirrorTarget target, String cameraPosition) {
        ensureT04MirrorMigrated();
        MirrorTarget safeTarget = target != null ? target : MirrorTarget.BLIND_SPOT;
        String pos = normalizeCameraPos(cameraPosition);
        String key = outputMirrorKey(safeTarget, pos, true);
        if (prefs.contains(key)) {
            return prefs.getBoolean(key, false);
        }
        if (safeTarget == MirrorTarget.BLIND_SPOT || safeTarget == MirrorTarget.SECONDARY_HUD) {
            String legacyKey = "blind_spot_correction_" + pos + "_mirror_v";
            if (prefs.contains(legacyKey)) {
                return prefs.getBoolean(legacyKey, false);
            }
        }
        return false;
    }

    public void setOutputMirrorH(MirrorTarget target, String cameraPosition, boolean mirror) {
        ensureT04MirrorMigrated();
        MirrorTarget safeTarget = target != null ? target : MirrorTarget.BLIND_SPOT;
        String pos = normalizeCameraPos(cameraPosition);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(outputMirrorKey(safeTarget, pos, false), mirror);
        if (safeTarget == MirrorTarget.BLIND_SPOT) {
            editor.putBoolean("blind_spot_correction_" + pos + "_mirror_h", mirror);
        }
        editor.apply();
    }

    public void setOutputMirrorV(MirrorTarget target, String cameraPosition, boolean mirror) {
        ensureT04MirrorMigrated();
        MirrorTarget safeTarget = target != null ? target : MirrorTarget.BLIND_SPOT;
        String pos = normalizeCameraPos(cameraPosition);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(outputMirrorKey(safeTarget, pos, true), mirror);
        if (safeTarget == MirrorTarget.BLIND_SPOT) {
            editor.putBoolean("blind_spot_correction_" + pos + "_mirror_v", mirror);
        }
        editor.apply();
    }

    public CameraMirrorPolicy.ResolvedMirror resolveMirror(MirrorTarget target, String cameraPosition) {
        return CameraMirrorPolicy.resolve(this, target, cameraPosition);
    }

    public void resetMirrorForTarget(MirrorTarget target, String cameraPosition) {
        ensureT04MirrorMigrated();
        MirrorTarget safeTarget = target != null ? target : MirrorTarget.BLIND_SPOT;
        String pos = normalizeCameraPos(cameraPosition);
        SharedPreferences.Editor editor = prefs.edit();
        editor.remove(outputMirrorKey(safeTarget, pos, false));
        editor.remove(outputMirrorKey(safeTarget, pos, true));
        if (safeTarget == MirrorTarget.BLIND_SPOT) {
            editor.remove("blind_spot_correction_" + pos + "_mirror_h");
            editor.remove("blind_spot_correction_" + pos + "_mirror_v");
        }
        editor.apply();
    }

    // ==================== T05: 3.1 方案 A（录像目标帧率 + 预览限帧） ====================

    /** 0 表示自动（E5 默认 25fps），其余合法档位为 15 / 20 / 25 / 30。 */
    public int getTargetRecordingFps() {
        return prefs.getInt(KEY_TARGET_RECORDING_FPS, 0);
    }

    public void setTargetRecordingFps(int fps) {
        int normalized = (fps <= 0) ? 0 : Math.max(10, Math.min(30, fps));
        prefs.edit().putInt(KEY_TARGET_RECORDING_FPS, normalized).apply();
    }

    /** 0 表示不限帧/流畅，其余档位 25 / 15。 */
    public int getPreviewFpsLimit() {
        return prefs.getInt(KEY_PREVIEW_FPS_LIMIT, 0);
    }

    public void setPreviewFpsLimit(int fpsLimit) {
        int normalized = (fpsLimit <= 0) ? 0 : Math.max(10, Math.min(30, fpsLimit));
        prefs.edit().putInt(KEY_PREVIEW_FPS_LIMIT, normalized).apply();
    }

    // ==================== T05: 3.2 画面（独立总开关直通旁路 + 调色/镜像/裁剪） ====================

    public boolean isVideoImageAdjustEnabled() {
        return prefs.getBoolean(KEY_VIDEO_IMAGE_ADJUST_ENABLED, false);
    }

    public void setVideoImageAdjustEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_VIDEO_IMAGE_ADJUST_ENABLED, enabled).apply();
    }

    public int getVideoImageQualityPercent() {
        int raw = prefs.getInt(KEY_VIDEO_IMAGE_QUALITY_PERCENT, ImageAdjustmentConfig.DEFAULT_QUALITY_PERCENT);
        return ImageAdjustmentConfig.clamp(raw, ImageAdjustmentConfig.MIN_QUALITY_PERCENT, ImageAdjustmentConfig.MAX_QUALITY_PERCENT);
    }

    public void setVideoImageQualityPercent(int percent) {
        int clamped = ImageAdjustmentConfig.clamp(percent, ImageAdjustmentConfig.MIN_QUALITY_PERCENT, ImageAdjustmentConfig.MAX_QUALITY_PERCENT);
        prefs.edit().putInt(KEY_VIDEO_IMAGE_QUALITY_PERCENT, clamped).apply();
    }

    public int getVideoImageBrightnessPercent() {
        int raw = prefs.getInt(KEY_VIDEO_IMAGE_BRIGHTNESS_PERCENT, ImageAdjustmentConfig.DEFAULT_BRIGHTNESS_PERCENT);
        return ImageAdjustmentConfig.clamp(raw, ImageAdjustmentConfig.MIN_BRIGHTNESS_PERCENT, ImageAdjustmentConfig.MAX_BRIGHTNESS_PERCENT);
    }

    public void setVideoImageBrightnessPercent(int percent) {
        int clamped = ImageAdjustmentConfig.clamp(percent, ImageAdjustmentConfig.MIN_BRIGHTNESS_PERCENT, ImageAdjustmentConfig.MAX_BRIGHTNESS_PERCENT);
        prefs.edit().putInt(KEY_VIDEO_IMAGE_BRIGHTNESS_PERCENT, clamped).apply();
    }

    public int getVideoImageContrastPercent() {
        int raw = prefs.getInt(KEY_VIDEO_IMAGE_CONTRAST_PERCENT, ImageAdjustmentConfig.DEFAULT_CONTRAST_PERCENT);
        return ImageAdjustmentConfig.clamp(raw, ImageAdjustmentConfig.MIN_CONTRAST_PERCENT, ImageAdjustmentConfig.MAX_CONTRAST_PERCENT);
    }

    public void setVideoImageContrastPercent(int percent) {
        int clamped = ImageAdjustmentConfig.clamp(percent, ImageAdjustmentConfig.MIN_CONTRAST_PERCENT, ImageAdjustmentConfig.MAX_CONTRAST_PERCENT);
        prefs.edit().putInt(KEY_VIDEO_IMAGE_CONTRAST_PERCENT, clamped).apply();
    }

    public int getVideoImageSaturationPercent() {
        int raw = prefs.getInt(KEY_VIDEO_IMAGE_SATURATION_PERCENT, ImageAdjustmentConfig.DEFAULT_SATURATION_PERCENT);
        return ImageAdjustmentConfig.clamp(raw, ImageAdjustmentConfig.MIN_SATURATION_PERCENT, ImageAdjustmentConfig.MAX_SATURATION_PERCENT);
    }

    public void setVideoImageSaturationPercent(int percent) {
        int clamped = ImageAdjustmentConfig.clamp(percent, ImageAdjustmentConfig.MIN_SATURATION_PERCENT, ImageAdjustmentConfig.MAX_SATURATION_PERCENT);
        prefs.edit().putInt(KEY_VIDEO_IMAGE_SATURATION_PERCENT, clamped).apply();
    }

    public int getVideoImageCropPercent(String cameraPosition) {
        String key = KEY_VIDEO_IMAGE_CROP_PREFIX + normalizeCameraPos(cameraPosition);
        int raw = prefs.getInt(key, ImageAdjustmentConfig.DEFAULT_CROP_PERCENT);
        return ImageAdjustmentConfig.clamp(raw, ImageAdjustmentConfig.MIN_CROP_PERCENT, ImageAdjustmentConfig.MAX_CROP_PERCENT);
    }

    public void setVideoImageCropPercent(String cameraPosition, int percent) {
        String key = KEY_VIDEO_IMAGE_CROP_PREFIX + normalizeCameraPos(cameraPosition);
        int clamped = ImageAdjustmentConfig.clamp(percent, ImageAdjustmentConfig.MIN_CROP_PERCENT, ImageAdjustmentConfig.MAX_CROP_PERCENT);
        prefs.edit().putInt(key, clamped).apply();
    }

    public ImageAdjustmentConfig getImageAdjustmentConfig(String cameraPosition) {
        boolean enabled = isVideoImageAdjustEnabled();
        if (!enabled) {
            return ImageAdjustmentConfig.disabled();
        }
        return new ImageAdjustmentConfig(
                true,
                getVideoImageQualityPercent(),
                getVideoImageBrightnessPercent(),
                getVideoImageContrastPercent(),
                getVideoImageSaturationPercent(),
                getVideoImageCropPercent(cameraPosition),
                isPhysicalMirrorH(cameraPosition)
        );
    }

    public void resetVideoImageAdjustments() {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt(KEY_VIDEO_IMAGE_QUALITY_PERCENT, ImageAdjustmentConfig.DEFAULT_QUALITY_PERCENT);
        editor.putInt(KEY_VIDEO_IMAGE_BRIGHTNESS_PERCENT, ImageAdjustmentConfig.DEFAULT_BRIGHTNESS_PERCENT);
        editor.putInt(KEY_VIDEO_IMAGE_CONTRAST_PERCENT, ImageAdjustmentConfig.DEFAULT_CONTRAST_PERCENT);
        editor.putInt(KEY_VIDEO_IMAGE_SATURATION_PERCENT, ImageAdjustmentConfig.DEFAULT_SATURATION_PERCENT);
        for (String pos : new String[]{"front", "back", "left", "right"}) {
            editor.putInt(KEY_VIDEO_IMAGE_CROP_PREFIX + pos, ImageAdjustmentConfig.DEFAULT_CROP_PERCENT);
        }
        editor.apply();
    }

    // ==================== T05/包D: 3.3 显示（4项独立水印 + 自定义文字 + 位置 + 样式） ====================

    private boolean isWatermarkIndependentStorageActive() {
        return prefs.getBoolean(KEY_WATERMARK_INDEPENDENT_MIGRATED, false)
                || prefs.contains(KEY_WATERMARK_GEAR_ENABLED)
                || prefs.contains(KEY_WATERMARK_TURN_SIGNAL_ENABLED);
    }

    private void writeIndependentWatermarkSwitches(boolean speed, boolean gear, boolean turnSignal) {
        SharedPreferences.Editor editor = prefs.edit();
        if (editor == null) {
            return;
        }
        editor.putBoolean(KEY_WATERMARK_INDEPENDENT_MIGRATED, true)
                .putBoolean(KEY_WATERMARK_SPEED_ENABLED, speed)
                .putBoolean(KEY_WATERMARK_GEAR_ENABLED, gear)
                .putBoolean(KEY_WATERMARK_TURN_SIGNAL_ENABLED, turnSignal)
                .putBoolean(KEY_WATERMARK_GEAR_TURN_ENABLED, gear || turnSignal)
                .putBoolean(KEY_VEHICLE_STATUS_WATERMARK, speed || gear || turnSignal)
                .apply();
    }

    public boolean isWatermarkCustomTextEnabled() {
        return prefs.getBoolean(KEY_WATERMARK_CUSTOM_TEXT_ENABLED, false);
    }

    public void setWatermarkCustomTextEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_WATERMARK_CUSTOM_TEXT_ENABLED, enabled).apply();
    }

    public String getWatermarkCustomText() {
        return VehicleStatusWatermark.normalizeCustomText(prefs.getString(KEY_WATERMARK_CUSTOM_TEXT, ""));
    }

    public void setWatermarkCustomText(String text) {
        prefs.edit().putString(KEY_WATERMARK_CUSTOM_TEXT, VehicleStatusWatermark.normalizeCustomText(text)).apply();
    }

    public boolean isWatermarkSpeedEnabled() {
        if (isWatermarkIndependentStorageActive()) {
            return prefs.getBoolean(KEY_WATERMARK_SPEED_ENABLED, false);
        }
        return prefs.getBoolean(KEY_VEHICLE_STATUS_WATERMARK, false)
                && prefs.getBoolean(KEY_WATERMARK_SPEED_ENABLED, true);
    }

    public void setWatermarkSpeedEnabled(boolean enabled) {
        writeIndependentWatermarkSwitches(enabled, isWatermarkGearEnabled(), isWatermarkTurnSignalEnabled());
    }

    public boolean isWatermarkGearEnabled() {
        if (isWatermarkIndependentStorageActive()) {
            return prefs.getBoolean(KEY_WATERMARK_GEAR_ENABLED, false);
        }
        return prefs.getBoolean(KEY_VEHICLE_STATUS_WATERMARK, false)
                && prefs.getBoolean(KEY_WATERMARK_GEAR_TURN_ENABLED, true);
    }

    public void setWatermarkGearEnabled(boolean enabled) {
        writeIndependentWatermarkSwitches(isWatermarkSpeedEnabled(), enabled, isWatermarkTurnSignalEnabled());
    }

    public boolean isWatermarkTurnSignalEnabled() {
        if (isWatermarkIndependentStorageActive()) {
            return prefs.getBoolean(KEY_WATERMARK_TURN_SIGNAL_ENABLED, false);
        }
        return prefs.getBoolean(KEY_VEHICLE_STATUS_WATERMARK, false)
                && prefs.getBoolean(KEY_WATERMARK_GEAR_TURN_ENABLED, true);
    }

    public void setWatermarkTurnSignalEnabled(boolean enabled) {
        writeIndependentWatermarkSwitches(isWatermarkSpeedEnabled(), isWatermarkGearEnabled(), enabled);
    }

    public boolean isWatermarkGearTurnEnabled() {
        return isWatermarkGearEnabled() || isWatermarkTurnSignalEnabled();
    }

    public void setWatermarkGearTurnEnabled(boolean enabled) {
        writeIndependentWatermarkSwitches(isWatermarkSpeedEnabled(), enabled, enabled);
    }

    public String getWatermarkPosition() {
        return prefs.getString(KEY_VIDEO_WATERMARK_POSITION, VehicleStatusWatermark.Position.BOTTOM_RIGHT.name());
    }

    public void setWatermarkPosition(String positionKey) {
        VehicleStatusWatermark.Position pos = VehicleStatusWatermark.Position.fromKey(positionKey);
        prefs.edit().putString(KEY_VIDEO_WATERMARK_POSITION, pos.name()).apply();
    }

    public String getWatermarkStyle() {
        return prefs.getString(KEY_VIDEO_WATERMARK_STYLE, VehicleStatusWatermark.Style.CARD.name());
    }

    public void setWatermarkStyle(String styleKey) {
        VehicleStatusWatermark.Style style = VehicleStatusWatermark.Style.fromKey(styleKey);
        prefs.edit().putString(KEY_VIDEO_WATERMARK_STYLE, style.name()).apply();
    }

    public VehicleStatusWatermark.WatermarkOptions getWatermarkOptions() {
        return new VehicleStatusWatermark.WatermarkOptions(
                isTimestampWatermarkEnabled(),
                isWatermarkCustomTextEnabled(),
                getWatermarkCustomText(),
                isWatermarkSpeedEnabled(),
                isWatermarkGearEnabled(),
                isWatermarkTurnSignalEnabled(),
                VehicleStatusWatermark.Position.fromKey(getWatermarkPosition()),
                VehicleStatusWatermark.Style.fromKey(getWatermarkStyle())
        );
    }

    // ==================== T05: 3.4 提示音 ====================

    public String getRecordStartSoundMode() {
        return prefs.getString(KEY_RECORD_START_SOUND_MODE, RecordingSoundPlayer.MODE_NONE);
    }

    public void setRecordStartSoundMode(String mode) {
        prefs.edit().putString(KEY_RECORD_START_SOUND_MODE, normalizeSoundMode(mode)).apply();
    }

    public String getRecordStopSoundMode() {
        return prefs.getString(KEY_RECORD_STOP_SOUND_MODE, RecordingSoundPlayer.MODE_NONE);
    }

    public void setRecordStopSoundMode(String mode) {
        prefs.edit().putString(KEY_RECORD_STOP_SOUND_MODE, normalizeSoundMode(mode)).apply();
    }

    public String getRecordStartSoundPath() {
        String p = prefs.getString(KEY_RECORD_START_SOUND_PATH, "");
        return p != null ? p : "";
    }

    public void setRecordStartSoundPath(String path) {
        prefs.edit().putString(KEY_RECORD_START_SOUND_PATH, path != null ? path : "").apply();
    }

    public String getRecordStopSoundPath() {
        String p = prefs.getString(KEY_RECORD_STOP_SOUND_PATH, "");
        return p != null ? p : "";
    }

    public void setRecordStopSoundPath(String path) {
        prefs.edit().putString(KEY_RECORD_STOP_SOUND_PATH, path != null ? path : "").apply();
    }

    private static String normalizeSoundMode(String mode) {
        if (RecordingSoundPlayer.MODE_SYSTEM.equals(mode)) {
            return RecordingSoundPlayer.MODE_SYSTEM;
        }
        if (RecordingSoundPlayer.MODE_CUSTOM.equals(mode)) {
            return RecordingSoundPlayer.MODE_CUSTOM;
        }
        return RecordingSoundPlayer.MODE_NONE;
    }

    // ==================== T06/包D: 3.1 车辆状态规则 / 保摄像头恢复 / 前进档（D 档）自动弹出 & 10. E5 信号预设 ====================

    private static final String KEY_KEEP_CAMERA_CONNECTED = "keep_camera_connected";
    private static final String KEY_CAMERA_RECOVERY_ENABLED = "camera_recovery_page_enabled";
    // 保留旧 key 名称以兼容已有用户偏好与 E5 配置广场快照，语义已收敛为仅前进档（D 档）触发
    private static final String KEY_RD_SHIFT_AUTO_POPUP_ENABLED = "rd_shift_auto_popup_enabled";
    private static final String KEY_RD_SHIFT_POPUP_SECONDS = "rd_shift_popup_seconds";
    private static final String KEY_VEHICLE_TRIGGER_RULES_JSON = "vehicle_trigger_rules_json";
    private static final String KEY_VHAL_PROP_GEAR_SELECTION = "t06_vhal_prop_gear_selection";
    private static final String KEY_VHAL_PROP_CURRENT_GEAR = "t06_vhal_prop_current_gear";
    private static final String KEY_VHAL_PROP_SPEED = "t06_vhal_prop_speed";
    private static final String KEY_VHAL_PROP_DOOR_POS = "t06_vhal_prop_door_pos";
    private static final String KEY_VHAL_PROP_TURN_SIGNAL = "t06_vhal_prop_turn_signal";

    public boolean isKeepCameraConnectedEnabled() {
        return prefs.getBoolean(KEY_KEEP_CAMERA_CONNECTED, false);
    }

    public void setKeepCameraConnectedEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_KEEP_CAMERA_CONNECTED, enabled).apply();
        AppLog.d(TAG, "后台保持摄像头连接开关: " + enabled);
    }

    public boolean isCameraRecoveryEnabled() {
        return prefs.getBoolean(KEY_CAMERA_RECOVERY_ENABLED, false);
    }

    public void setCameraRecoveryEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_CAMERA_RECOVERY_ENABLED, enabled).apply();
        AppLog.d(TAG, "摄像头掉线有门槛前台拉起恢复开关: " + enabled);
    }

    public boolean isRdShiftAutoPopupEnabled() {
        return prefs.getBoolean(KEY_RD_SHIFT_AUTO_POPUP_ENABLED, false);
    }

    public void setRdShiftAutoPopupEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_RD_SHIFT_AUTO_POPUP_ENABLED, enabled).apply();
        AppLog.d(TAG, "前进档（D 档）自动弹出记录仪开关: " + enabled);
    }

    public int getRdShiftPopupSeconds() {
        return GearShiftPopupCoordinator.normalizePopupSeconds(
                prefs.getInt(KEY_RD_SHIFT_POPUP_SECONDS, GearShiftPopupCoordinator.DEFAULT_POPUP_SECONDS));
    }

    public void setRdShiftPopupSeconds(int seconds) {
        int normalized = GearShiftPopupCoordinator.normalizePopupSeconds(seconds);
        prefs.edit().putInt(KEY_RD_SHIFT_POPUP_SECONDS, normalized).apply();
        AppLog.d(TAG, "前进档（D 档）弹出自动退后台秒数: " + normalized + "s");
    }

    public java.util.List<VehicleTriggerRule> getVehicleTriggerRules() {
        String raw = prefs.getString(KEY_VEHICLE_TRIGGER_RULES_JSON, null);
        return VehicleTriggerRule.fromJsonArray(raw);
    }

    public void setVehicleTriggerRules(java.util.List<VehicleTriggerRule> rules) {
        String json = VehicleTriggerRule.toJsonArray(rules);
        prefs.edit().putString(KEY_VEHICLE_TRIGGER_RULES_JSON, json).apply();
        AppLog.d(TAG, "已保存车辆触发规则，数量: " + (rules != null ? rules.size() : 0));
    }

    public void resetVehicleTriggerRulesToDefault() {
        setVehicleTriggerRules(VehicleTriggerRule.createDefaultRules());
    }

    public boolean hasActiveVehicleTriggerRules() {
        for (VehicleTriggerRule rule : getVehicleTriggerRules()) {
            if (rule != null && rule.enabled) {
                return true;
            }
        }
        return false;
    }

    public int getCustomGearSelectionPropId() {
        int raw = prefs.getInt(KEY_VHAL_PROP_GEAR_SELECTION, 0);
        return raw != 0 ? raw : VehicleSignalCategory.PROP_GEAR_SELECTION;
    }

    public int getCustomCurrentGearPropId() {
        int raw = prefs.getInt(KEY_VHAL_PROP_CURRENT_GEAR, 0);
        return raw != 0 ? raw : VehicleSignalCategory.PROP_CURRENT_GEAR;
    }

    public int getCustomSpeedPropId() {
        int raw = prefs.getInt(KEY_VHAL_PROP_SPEED, 0);
        return raw != 0 ? raw : VehicleSignalCategory.PROP_PERF_VEHICLE_SPEED;
    }

    public int getCustomDoorPosPropId() {
        int raw = prefs.getInt(KEY_VHAL_PROP_DOOR_POS, 0);
        return raw != 0 ? raw : VehicleSignalCategory.PROP_DOOR_POS;
    }

    public int getCustomTurnSignalPropId() {
        int raw = prefs.getInt(KEY_VHAL_PROP_TURN_SIGNAL, 0);
        return raw != 0 ? raw : VehicleSignalCategory.PROP_TURN_SIGNAL_STATE;
    }

    public void setCustomVhalPropertyIds(int gearSelectionId, int currentGearId,
                                         int speedId, int doorPosId, int turnSignalId) {
        prefs.edit()
                .putInt(KEY_VHAL_PROP_GEAR_SELECTION, gearSelectionId)
                .putInt(KEY_VHAL_PROP_CURRENT_GEAR, currentGearId)
                .putInt(KEY_VHAL_PROP_SPEED, speedId)
                .putInt(KEY_VHAL_PROP_DOOR_POS, doorPosId)
                .putInt(KEY_VHAL_PROP_TURN_SIGNAL, turnSignalId)
                .apply();
        syncVehicleSignalCategoryFromConfig();
    }

    public void resetCustomVhalPropertyIds() {
        prefs.edit()
                .putInt(KEY_VHAL_PROP_GEAR_SELECTION, 0)
                .putInt(KEY_VHAL_PROP_CURRENT_GEAR, 0)
                .putInt(KEY_VHAL_PROP_SPEED, 0)
                .putInt(KEY_VHAL_PROP_DOOR_POS, 0)
                .putInt(KEY_VHAL_PROP_TURN_SIGNAL, 0)
                .apply();
        VehicleSignalCategory.resetCustomPropertyIds();
    }

    /** 将持久化的 4 类白名单属性 ID 同步到核心信号分类白名单。 */
    public void syncVehicleSignalCategoryFromConfig() {
        VehicleSignalCategory.setCustomPropertyIds(
                getCustomGearSelectionPropId(),
                getCustomCurrentGearPropId(),
                getCustomSpeedPropId(),
                getCustomDoorPosPropId(),
                getCustomTurnSignalPropId()
        );
    }

    // ==================== T07: 360 全景模式 A 与 4.1–4.3 设置 ====================

    public static final String SURROUND_CALIBRATION_E5_BUILTIN = "E5_BUILTIN";
    public static final String SURROUND_CALIBRATION_E5_CUSTOM = "E5_CUSTOM";
    public static final String SURROUND_CAR_MODEL_E5_BUILTIN = "E5_BUILTIN";
    public static final String SURROUND_CAR_MODEL_CUSTOM_PNG = "CUSTOM_PNG";

    public static final int MIN_REVERSE_PREVIEW_DELAY_MS = 0;
    public static final int MAX_REVERSE_PREVIEW_DELAY_MS = 5000;
    public static final int STEP_REVERSE_PREVIEW_DELAY_MS = 50;
    public static final int DEFAULT_REVERSE_PREVIEW_DELAY_MS = 200;

    public static final int MIN_SPEED_CLOSE_KMH = 15;
    public static final int MAX_SPEED_CLOSE_KMH = 50;
    public static final int DEFAULT_SPEED_CLOSE_KMH = 20;

    public static final int MIN_PARK_CLOSE_SECONDS = 1;
    public static final int MAX_PARK_CLOSE_SECONDS = 60;
    public static final int DEFAULT_PARK_CLOSE_SECONDS = 3;

    public static final int MIN_SURROUND_GROUND_WIDTH_CM = 160;
    public static final int MAX_SURROUND_GROUND_WIDTH_CM = 260;
    public static final int DEFAULT_SURROUND_GROUND_WIDTH_CM = 206;

    public static final int MIN_SURROUND_GROUND_LENGTH_CM = 420;
    public static final int MAX_SURROUND_GROUND_LENGTH_CM = 600;
    public static final int DEFAULT_SURROUND_GROUND_LENGTH_CM = 530;

    public static final int MIN_SURROUND_GROUND_FRONT_EXT_CM = 0;
    public static final int MAX_SURROUND_GROUND_FRONT_EXT_CM = 100;
    public static final int DEFAULT_SURROUND_GROUND_FRONT_EXT_CM = 0;
    public static final int MIN_SURROUND_ROAD_GUIDANCE_WIDTH_PERCENT = 50;
    public static final int MAX_SURROUND_ROAD_GUIDANCE_WIDTH_PERCENT = 150;
    public static final int DEFAULT_SURROUND_ROAD_GUIDANCE_WIDTH_PERCENT = 100;
    public static final int MIN_PREVIEW_OVERLAY_BG_ALPHA_PERCENT = 0;
    public static final int MAX_PREVIEW_OVERLAY_BG_ALPHA_PERCENT = 100;
    public static final int DEFAULT_PREVIEW_OVERLAY_BG_ALPHA_PERCENT = 80;

    private static final String KEY_SURROUND_TOP_VIEW = "surround_top_view";
    private static final String KEY_SURROUND_BOTTOM_VIEW = "surround_bottom_view";
    private static final String KEY_SURROUND_WHEELS_COLLAPSED = "surround_wheels_collapsed";
    private static final String KEY_SURROUND_STRETCH_ROAD_VIEWS = "surround_stretch_road_views";
    private static final String KEY_SURROUND_OVERLAY_BUTTONS_VISIBLE = "surround_overlay_buttons_visible";
    private static final String KEY_SURROUND_ROAD_GUIDANCE_WIDTH_PERCENT = "surround_road_guidance_width_percent";
    private static final String KEY_PREVIEW_OVERLAY_BG_ALPHA_PERCENT = "preview_overlay_bg_alpha_percent";

    private static final String KEY_REVERSE_PREVIEW_ENABLED = "reverse_preview_enabled";
    private static final String KEY_REVERSE_PREVIEW_DELAY_MS = "reverse_preview_delay_ms";
    private static final String KEY_PREVIEW_SPEED_CLOSE_ENABLED = "preview_speed_close_enabled";
    private static final String KEY_PREVIEW_SPEED_THRESHOLD_KMH = "preview_speed_threshold_kmh";
    private static final String KEY_PARK_PREVIEW_CLOSE_ENABLED = "park_preview_close_enabled";
    private static final String KEY_PARK_PREVIEW_CLOSE_DELAY_SECONDS = "park_preview_close_delay_seconds";

    public static final int CURRENT_SURROUND_BUILTIN_CALIB_REVISION = 2;
    private static final String KEY_SURROUND_BUILTIN_CALIB_REVISION = "surround_builtin_calib_revision";
    private static final String KEY_SURROUND_CALIBRATION_SOURCE = "surround_calibration_source";
    private static final String KEY_SURROUND_CUSTOM_CALIBRATION_PATH = "surround_custom_calibration_path";
    private static final String KEY_SURROUND_EXTRINSICS_BUILTIN = "surround_extrinsics_builtin_json";
    private static final String KEY_SURROUND_EXTRINSICS_CUSTOM = "surround_extrinsics_custom_json";
    private static final String KEY_SURROUND_GROUND_WIDTH_CM = "surround_ground_width_cm";
    private static final String KEY_SURROUND_GROUND_LENGTH_CM = "surround_ground_length_cm";
    private static final String KEY_SURROUND_GROUND_FRONT_EXT_CM = "surround_ground_front_ext_cm";
    private static final String KEY_PREVIEW_GUIDANCE_ENABLED = "preview_guidance_enabled";
    private static final String KEY_PREVIEW_GUIDANCE_LAST_ANGLE = "preview_guidance_last_valid_angle";
    private static final String KEY_SURROUND_CAR_MODEL_SOURCE = "surround_car_model_source";
    private static final String KEY_SURROUND_CUSTOM_CAR_MODEL_PATH = "surround_custom_car_model_path";

    public com.kooo.evcam.surround.SurroundViewMode getSurroundTopView() {
        com.kooo.evcam.surround.SurroundViewMode top =
                com.kooo.evcam.surround.SurroundViewMode.fromKey(prefs.getString(KEY_SURROUND_TOP_VIEW, "DRIVE"));
        com.kooo.evcam.surround.SurroundViewMode bottom =
                com.kooo.evcam.surround.SurroundViewMode.fromKey(prefs.getString(KEY_SURROUND_BOTTOM_VIEW, "FRONT_WHEELS"));
        return com.kooo.evcam.surround.SurroundViewMode.normalizeDetailViews(top, bottom)[0];
    }

    public com.kooo.evcam.surround.SurroundViewMode getSurroundBottomView() {
        com.kooo.evcam.surround.SurroundViewMode top =
                com.kooo.evcam.surround.SurroundViewMode.fromKey(prefs.getString(KEY_SURROUND_TOP_VIEW, "DRIVE"));
        com.kooo.evcam.surround.SurroundViewMode bottom =
                com.kooo.evcam.surround.SurroundViewMode.fromKey(prefs.getString(KEY_SURROUND_BOTTOM_VIEW, "FRONT_WHEELS"));
        return com.kooo.evcam.surround.SurroundViewMode.normalizeDetailViews(top, bottom)[1];
    }

    public void setSurroundDetailViews(com.kooo.evcam.surround.SurroundViewMode top,
                                       com.kooo.evcam.surround.SurroundViewMode bottom) {
        com.kooo.evcam.surround.SurroundViewMode[] normalized =
                com.kooo.evcam.surround.SurroundViewMode.normalizeDetailViews(top, bottom);
        prefs.edit()
                .putString(KEY_SURROUND_TOP_VIEW, normalized[0].name())
                .putString(KEY_SURROUND_BOTTOM_VIEW, normalized[1].name())
                .apply();
    }

    public boolean isSurroundWheelsCollapsed() {
        return prefs.getBoolean(KEY_SURROUND_WHEELS_COLLAPSED, false);
    }

    public void setSurroundWheelsCollapsed(boolean collapsed) {
        prefs.edit().putBoolean(KEY_SURROUND_WHEELS_COLLAPSED, collapsed).apply();
    }

    public boolean isSurroundStretchRoadViews() {
        return prefs.getBoolean(KEY_SURROUND_STRETCH_ROAD_VIEWS, false);
    }

    public void setSurroundStretchRoadViews(boolean stretch) {
        prefs.edit().putBoolean(KEY_SURROUND_STRETCH_ROAD_VIEWS, stretch).apply();
    }

    /** 控制右上角「前视 / 后视 / 随档位」等画面内操作按键的显隐。 */
    public boolean isSurroundOverlayButtonsVisible() {
        return prefs.getBoolean(KEY_SURROUND_OVERLAY_BUTTONS_VISIBLE, true);
    }

    public void setSurroundOverlayButtonsVisible(boolean visible) {
        prefs.edit().putBoolean(KEY_SURROUND_OVERLAY_BUTTONS_VISIBLE, visible).apply();
    }

    public boolean isReversePreviewEnabled() {
        return prefs.getBoolean(KEY_REVERSE_PREVIEW_ENABLED, false);
    }

    public void setReversePreviewEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_REVERSE_PREVIEW_ENABLED, enabled).apply();
    }

    public static int normalizeReversePreviewDelayMs(int delayMs) {
        int clamped = Math.max(MIN_REVERSE_PREVIEW_DELAY_MS, Math.min(MAX_REVERSE_PREVIEW_DELAY_MS, delayMs));
        return Math.round(clamped / (float) STEP_REVERSE_PREVIEW_DELAY_MS) * STEP_REVERSE_PREVIEW_DELAY_MS;
    }

    public int getReversePreviewDelayMs() {
        return normalizeReversePreviewDelayMs(
                prefs.getInt(KEY_REVERSE_PREVIEW_DELAY_MS, DEFAULT_REVERSE_PREVIEW_DELAY_MS));
    }

    public void setReversePreviewDelayMs(int delayMs) {
        prefs.edit().putInt(KEY_REVERSE_PREVIEW_DELAY_MS, normalizeReversePreviewDelayMs(delayMs)).apply();
    }

    public boolean isPreviewSpeedCloseEnabled() {
        return prefs.getBoolean(KEY_PREVIEW_SPEED_CLOSE_ENABLED, false);
    }

    public void setPreviewSpeedCloseEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_PREVIEW_SPEED_CLOSE_ENABLED, enabled).apply();
    }

    public static int normalizePreviewSpeedThresholdKmh(int kmh) {
        return Math.max(MIN_SPEED_CLOSE_KMH, Math.min(MAX_SPEED_CLOSE_KMH, kmh));
    }

    public int getPreviewSpeedThresholdKmh() {
        return normalizePreviewSpeedThresholdKmh(
                prefs.getInt(KEY_PREVIEW_SPEED_THRESHOLD_KMH, DEFAULT_SPEED_CLOSE_KMH));
    }

    public void setPreviewSpeedThresholdKmh(int kmh) {
        prefs.edit().putInt(KEY_PREVIEW_SPEED_THRESHOLD_KMH, normalizePreviewSpeedThresholdKmh(kmh)).apply();
    }

    public boolean isParkPreviewCloseEnabled() {
        return prefs.getBoolean(KEY_PARK_PREVIEW_CLOSE_ENABLED, false);
    }

    public void setParkPreviewCloseEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_PARK_PREVIEW_CLOSE_ENABLED, enabled).apply();
    }

    public static int normalizeParkPreviewCloseDelaySeconds(int seconds) {
        return Math.max(MIN_PARK_CLOSE_SECONDS, Math.min(MAX_PARK_CLOSE_SECONDS, seconds));
    }

    public int getParkPreviewCloseDelaySeconds() {
        return normalizeParkPreviewCloseDelaySeconds(
                prefs.getInt(KEY_PARK_PREVIEW_CLOSE_DELAY_SECONDS, DEFAULT_PARK_CLOSE_SECONDS));
    }

    public void setParkPreviewCloseDelaySeconds(int seconds) {
        prefs.edit().putInt(KEY_PARK_PREVIEW_CLOSE_DELAY_SECONDS,
                normalizeParkPreviewCloseDelaySeconds(seconds)).apply();
    }

    private void ensureSurroundBuiltinCalibrationMigrated() {
        if (prefs.getInt(KEY_SURROUND_BUILTIN_CALIB_REVISION, 0) >= CURRENT_SURROUND_BUILTIN_CALIB_REVISION) {
            return;
        }
        String staleExtrinsics = prefs.getString(KEY_SURROUND_EXTRINSICS_BUILTIN, "");
        boolean hasStaleExtrinsics = staleExtrinsics != null && !staleExtrinsics.trim().isEmpty();
        boolean hasLegacyGround = prefs.contains(KEY_SURROUND_GROUND_WIDTH_CM)
                || prefs.contains(KEY_SURROUND_GROUND_LENGTH_CM)
                || prefs.contains(KEY_SURROUND_GROUND_FRONT_EXT_CM);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putInt(KEY_SURROUND_BUILTIN_CALIB_REVISION, CURRENT_SURROUND_BUILTIN_CALIB_REVISION);
        if (hasStaleExtrinsics) {
            editor.putString(KEY_SURROUND_EXTRINSICS_BUILTIN, "");
        }
        if (hasLegacyGround) {
            editor.putInt(KEY_SURROUND_GROUND_WIDTH_CM, DEFAULT_SURROUND_GROUND_WIDTH_CM);
            editor.putInt(KEY_SURROUND_GROUND_LENGTH_CM, DEFAULT_SURROUND_GROUND_LENGTH_CM);
            editor.putInt(KEY_SURROUND_GROUND_FRONT_EXT_CM, DEFAULT_SURROUND_GROUND_FRONT_EXT_CM);
        }
        editor.apply();
        if (hasStaleExtrinsics || hasLegacyGround) {
            AppLog.i(TAG, "Migrated surround built-in calibration to rev="
                    + CURRENT_SURROUND_BUILTIN_CALIB_REVISION
                    + " (clearedExtrinsics=" + hasStaleExtrinsics
                    + ", resetGround=" + hasLegacyGround + ")");
        }
    }

    public static String normalizeSurroundCalibrationSource(String source) {
        return SURROUND_CALIBRATION_E5_CUSTOM.equals(source)
                ? SURROUND_CALIBRATION_E5_CUSTOM
                : SURROUND_CALIBRATION_E5_BUILTIN;
    }

    public String getSurroundCalibrationSource() {
        ensureSurroundBuiltinCalibrationMigrated();
        return normalizeSurroundCalibrationSource(
                prefs.getString(KEY_SURROUND_CALIBRATION_SOURCE, SURROUND_CALIBRATION_E5_BUILTIN));
    }

    public void setSurroundCalibrationSource(String source) {
        prefs.edit().putString(KEY_SURROUND_CALIBRATION_SOURCE,
                normalizeSurroundCalibrationSource(source)).apply();
    }

    public String getSurroundCustomCalibrationPath() {
        String p = prefs.getString(KEY_SURROUND_CUSTOM_CALIBRATION_PATH, "");
        return p != null ? p : "";
    }

    public void setSurroundCustomCalibrationPath(String path) {
        prefs.edit().putString(KEY_SURROUND_CUSTOM_CALIBRATION_PATH, path != null ? path : "").apply();
    }

    public static String normalizeSurroundCalibrationSlot(String source) {
        return normalizeSurroundCalibrationSource(source);
    }

    private static String extrinsicsKeyForSlot(String source) {
        return SURROUND_CALIBRATION_E5_CUSTOM.equals(normalizeSurroundCalibrationSlot(source))
                ? KEY_SURROUND_EXTRINSICS_CUSTOM
                : KEY_SURROUND_EXTRINSICS_BUILTIN;
    }

    public com.kooo.evcam.surround.SurroundExtrinsicAdjustment getSurroundExtrinsicAdjustmentForSlot(String source) {
        ensureSurroundBuiltinCalibrationMigrated();
        String raw = prefs.getString(extrinsicsKeyForSlot(source), "");
        return com.kooo.evcam.surround.SurroundExtrinsicAdjustment.fromJson(raw);
    }

    public void setSurroundExtrinsicAdjustmentForSlot(
            String source,
            com.kooo.evcam.surround.SurroundExtrinsicAdjustment adjustment) {
        ensureSurroundBuiltinCalibrationMigrated();
        String serialized = (adjustment == null || adjustment.isIdentity()) ? "" : adjustment.toJson();
        prefs.edit().putString(extrinsicsKeyForSlot(source), serialized).apply();
    }

    public void resetSurroundExtrinsicAdjustmentForSlot(String source) {
        prefs.edit().putString(extrinsicsKeyForSlot(source), "").apply();
    }

    public com.kooo.evcam.surround.SurroundExtrinsicAdjustment getActiveSurroundExtrinsicAdjustment() {
        return getSurroundExtrinsicAdjustmentForSlot(getSurroundCalibrationSource());
    }

    public void setActiveSurroundExtrinsicAdjustment(
            com.kooo.evcam.surround.SurroundExtrinsicAdjustment adjustment) {
        setSurroundExtrinsicAdjustmentForSlot(getSurroundCalibrationSource(), adjustment);
    }

    public String getActiveSurroundExtrinsicSignature() {
        return getActiveSurroundExtrinsicAdjustment().toCompactSignature();
    }

    public static int normalizeSurroundGroundWidthCm(int widthCm) {
        return Math.max(MIN_SURROUND_GROUND_WIDTH_CM, Math.min(MAX_SURROUND_GROUND_WIDTH_CM, widthCm));
    }

    public int getSurroundGroundWidthCm() {
        ensureSurroundBuiltinCalibrationMigrated();
        return normalizeSurroundGroundWidthCm(
                prefs.getInt(KEY_SURROUND_GROUND_WIDTH_CM, DEFAULT_SURROUND_GROUND_WIDTH_CM));
    }

    public void setSurroundGroundWidthCm(int widthCm) {
        ensureSurroundBuiltinCalibrationMigrated();
        prefs.edit().putInt(KEY_SURROUND_GROUND_WIDTH_CM, normalizeSurroundGroundWidthCm(widthCm)).apply();
    }

    public static int normalizeSurroundGroundLengthCm(int lengthCm) {
        return Math.max(MIN_SURROUND_GROUND_LENGTH_CM, Math.min(MAX_SURROUND_GROUND_LENGTH_CM, lengthCm));
    }

    public int getSurroundGroundLengthCm() {
        ensureSurroundBuiltinCalibrationMigrated();
        return normalizeSurroundGroundLengthCm(
                prefs.getInt(KEY_SURROUND_GROUND_LENGTH_CM, DEFAULT_SURROUND_GROUND_LENGTH_CM));
    }

    public void setSurroundGroundLengthCm(int lengthCm) {
        ensureSurroundBuiltinCalibrationMigrated();
        prefs.edit().putInt(KEY_SURROUND_GROUND_LENGTH_CM, normalizeSurroundGroundLengthCm(lengthCm)).apply();
    }

    public static int normalizeSurroundGroundFrontExtensionCm(int extCm) {
        return Math.max(MIN_SURROUND_GROUND_FRONT_EXT_CM, Math.min(MAX_SURROUND_GROUND_FRONT_EXT_CM, extCm));
    }

    public int getSurroundGroundFrontExtensionCm() {
        ensureSurroundBuiltinCalibrationMigrated();
        return normalizeSurroundGroundFrontExtensionCm(
                prefs.getInt(KEY_SURROUND_GROUND_FRONT_EXT_CM, DEFAULT_SURROUND_GROUND_FRONT_EXT_CM));
    }

    public void setSurroundGroundFrontExtensionCm(int extCm) {
        ensureSurroundBuiltinCalibrationMigrated();
        prefs.edit().putInt(KEY_SURROUND_GROUND_FRONT_EXT_CM,
                normalizeSurroundGroundFrontExtensionCm(extCm)).apply();
    }

    public void resetSurroundGroundDimensions() {
        prefs.edit()
                .putInt(KEY_SURROUND_GROUND_WIDTH_CM, DEFAULT_SURROUND_GROUND_WIDTH_CM)
                .putInt(KEY_SURROUND_GROUND_LENGTH_CM, DEFAULT_SURROUND_GROUND_LENGTH_CM)
                .putInt(KEY_SURROUND_GROUND_FRONT_EXT_CM, DEFAULT_SURROUND_GROUND_FRONT_EXT_CM)
                .apply();
    }

    public boolean isPreviewGuidanceEnabled() {
        return prefs.getBoolean(KEY_PREVIEW_GUIDANCE_ENABLED, true);
    }

    public void setPreviewGuidanceEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_PREVIEW_GUIDANCE_ENABLED, enabled).apply();
    }

    public float getPreviewGuidanceLastAngleDeg() {
        float raw = prefs.getFloat(KEY_PREVIEW_GUIDANCE_LAST_ANGLE, 0f);
        if (!Float.isFinite(raw) || raw < -45f || raw > 45f) {
            return 0f;
        }
        return raw;
    }

    public void setPreviewGuidanceLastAngleDeg(float angleDeg) {
        if (!Float.isFinite(angleDeg)) return;
        float clamped = Math.max(-45f, Math.min(45f, angleDeg));
        prefs.edit().putFloat(KEY_PREVIEW_GUIDANCE_LAST_ANGLE, clamped).apply();
    }

    public static int normalizeSurroundRoadGuidanceWidthPercent(int percent) {
        return Math.max(MIN_SURROUND_ROAD_GUIDANCE_WIDTH_PERCENT,
                Math.min(MAX_SURROUND_ROAD_GUIDANCE_WIDTH_PERCENT, percent));
    }

    public int getSurroundRoadGuidanceWidthPercent() {
        return normalizeSurroundRoadGuidanceWidthPercent(
                prefs.getInt(KEY_SURROUND_ROAD_GUIDANCE_WIDTH_PERCENT, DEFAULT_SURROUND_ROAD_GUIDANCE_WIDTH_PERCENT));
    }

    public void setSurroundRoadGuidanceWidthPercent(int percent) {
        prefs.edit().putInt(KEY_SURROUND_ROAD_GUIDANCE_WIDTH_PERCENT,
                normalizeSurroundRoadGuidanceWidthPercent(percent)).apply();
    }

    public float getSurroundRoadGuidanceWidthScale() {
        return getSurroundRoadGuidanceWidthPercent() / 100.0f;
    }

    public static int normalizePreviewOverlayBgAlphaPercent(int percent) {
        return Math.max(MIN_PREVIEW_OVERLAY_BG_ALPHA_PERCENT,
                Math.min(MAX_PREVIEW_OVERLAY_BG_ALPHA_PERCENT, percent));
    }

    /** 根据全局按键底色透明度百分比（0~100）等比缩放 ARGB 颜色的 Alpha 通道。 */
    public static int applyColorAlphaPercent(int baseArgbColor, int alphaPercent) {
        int baseAlpha = (baseArgbColor >>> 24) & 0xFF;
        float scale = normalizePreviewOverlayBgAlphaPercent(alphaPercent) / 100.0f;
        int scaledAlpha = Math.max(0, Math.min(255, Math.round(baseAlpha * scale)));
        return (scaledAlpha << 24) | (baseArgbColor & 0x00FFFFFF);
    }

    public int getPreviewOverlayBgAlphaPercent() {
        return normalizePreviewOverlayBgAlphaPercent(
                prefs.getInt(KEY_PREVIEW_OVERLAY_BG_ALPHA_PERCENT, DEFAULT_PREVIEW_OVERLAY_BG_ALPHA_PERCENT));
    }

    public void setPreviewOverlayBgAlphaPercent(int percent) {
        prefs.edit().putInt(KEY_PREVIEW_OVERLAY_BG_ALPHA_PERCENT,
                normalizePreviewOverlayBgAlphaPercent(percent)).apply();
    }

    public static String normalizeSurroundCarModelSource(String source) {
        return SURROUND_CAR_MODEL_CUSTOM_PNG.equals(source)
                ? SURROUND_CAR_MODEL_CUSTOM_PNG
                : SURROUND_CAR_MODEL_E5_BUILTIN;
    }

    public String getSurroundCarModelSource() {
        return normalizeSurroundCarModelSource(
                prefs.getString(KEY_SURROUND_CAR_MODEL_SOURCE, SURROUND_CAR_MODEL_E5_BUILTIN));
    }

    public void setSurroundCarModelSource(String source) {
        prefs.edit().putString(KEY_SURROUND_CAR_MODEL_SOURCE,
                normalizeSurroundCarModelSource(source)).apply();
    }

    public String getSurroundCustomCarModelPath() {
        String p = prefs.getString(KEY_SURROUND_CUSTOM_CAR_MODEL_PATH, "");
        return p != null ? p : "";
    }

    public void setSurroundCustomCarModelPath(String path) {
        prefs.edit().putString(KEY_SURROUND_CUSTOM_CAR_MODEL_PATH, path != null ? path : "").apply();
    }

    // ==================== 补盲可视化拖拽位置 & 分方向四边裁切（Package C） ====================

    public boolean isBlindSpotUseSameSidePosition() {
        return prefs.getBoolean(KEY_BLIND_SPOT_USE_SAME_SIDE, false);
    }

    public void setBlindSpotUseSameSidePosition(boolean useSame) {
        setBlindSpotUseSameSidePosition(useSame, BlindSpotPlacement.SLOT_LEFT);
    }

    public void setBlindSpotUseSameSidePosition(boolean useSame, String activeSlot) {
        prefs.edit().putBoolean(KEY_BLIND_SPOT_USE_SAME_SIDE, useSame).apply();
        if (useSame) {
            String sourceSlot = BlindSpotPlacement.isNormalSideSlot(activeSlot)
                    ? BlindSpotPlacement.normalizeSlot(activeSlot)
                    : BlindSpotPlacement.SLOT_LEFT;
            String opposite = BlindSpotPlacement.oppositeNormalSideSlot(sourceSlot);
            if (opposite != null) {
                saveBlindSpotPlacementRaw(opposite, getBlindSpotPlacement(sourceSlot));
            }
        }
    }

    public boolean isRainNightBlindSpotEnabled() {
        return prefs.getBoolean(KEY_BLIND_SPOT_RAIN_NIGHT, false);
    }

    public void setRainNightBlindSpotEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BLIND_SPOT_RAIN_NIGHT, enabled).apply();
    }

    private String placementKey(String slot, String field) {
        return KEY_BLIND_SPOT_PLACEMENT_PREFIX + BlindSpotPlacement.normalizeSlot(slot) + "_" + field;
    }

    private void saveBlindSpotPlacementRaw(String slot, BlindSpotPlacement.RectRatio rect) {
        BlindSpotPlacement.RectRatio def = BlindSpotPlacement.defaultForSlot(slot);
        BlindSpotPlacement.RectRatio safe = rect != null ? rect : def;
        prefs.edit()
                .putFloat(placementKey(slot, "x"), safe.x)
                .putFloat(placementKey(slot, "y"), safe.y)
                .putFloat(placementKey(slot, "w"), safe.width)
                .putFloat(placementKey(slot, "h"), safe.height)
                .apply();
    }

    public BlindSpotPlacement.RectRatio getBlindSpotPlacement(String slot) {
        String normSlot = BlindSpotPlacement.normalizeSlot(slot);
        BlindSpotPlacement.RectRatio def = BlindSpotPlacement.defaultForSlot(normSlot);
        float x = prefs.getFloat(placementKey(normSlot, "x"), def.x);
        float y = prefs.getFloat(placementKey(normSlot, "y"), def.y);
        float w = prefs.getFloat(placementKey(normSlot, "w"), def.width);
        float h = prefs.getFloat(placementKey(normSlot, "h"), def.height);
        return new BlindSpotPlacement.RectRatio(x, y, w, h);
    }

    public void setBlindSpotPlacement(String slot, BlindSpotPlacement.RectRatio rect) {
        String normSlot = BlindSpotPlacement.normalizeSlot(slot);
        BlindSpotPlacement.RectRatio safe = rect != null ? rect : BlindSpotPlacement.defaultForSlot(normSlot);
        saveBlindSpotPlacementRaw(normSlot, safe);
        if (isBlindSpotSyncAllFourPositions(BlindSpotPlacement.SCREEN_MAIN)
                && BlindSpotPlacement.isStandardCameraSlot(normSlot)) {
            for (String s : BlindSpotPlacement.STANDARD_FOUR_SLOTS) {
                saveBlindSpotPlacementRaw(s, safe);
            }
        } else if (isBlindSpotUseSameSidePosition() && BlindSpotPlacement.isNormalSideSlot(normSlot)) {
            String opposite = BlindSpotPlacement.oppositeNormalSideSlot(normSlot);
            if (opposite != null) {
                saveBlindSpotPlacementRaw(opposite, safe);
            }
        }
    }

    public void resetBlindSpotPlacement(String slot) {
        String normSlot = BlindSpotPlacement.normalizeSlot(slot);
        BlindSpotPlacement.RectRatio def = BlindSpotPlacement.defaultForSlot(normSlot);
        saveBlindSpotPlacementRaw(normSlot, def);
        if (isBlindSpotSyncAllFourPositions(BlindSpotPlacement.SCREEN_MAIN)
                && BlindSpotPlacement.isStandardCameraSlot(normSlot)) {
            for (String s : BlindSpotPlacement.STANDARD_FOUR_SLOTS) {
                saveBlindSpotPlacementRaw(s, BlindSpotPlacement.defaultForSlot(s));
            }
        } else if (isBlindSpotUseSameSidePosition() && BlindSpotPlacement.isNormalSideSlot(normSlot)) {
            String opposite = BlindSpotPlacement.oppositeNormalSideSlot(normSlot);
            if (opposite != null) {
                saveBlindSpotPlacementRaw(opposite, def);
            }
        }
    }

    public void resetAllBlindSpotPlacements() {
        for (String slot : BlindSpotPlacement.ALL_SLOTS) {
            saveBlindSpotPlacementRaw(slot, BlindSpotPlacement.defaultForSlot(slot));
        }
    }

    /** 解析主屏对应方向/槽位在目标像素分辨率下的 [x, y, width, height]。 */
    public int[] getBlindSpotPlacementPixels(String slotOrCameraPos, int displayWidthPx, int displayHeightPx) {
        String resolvedSlot = BlindSpotPlacement.resolveSlotForCamera(
                slotOrCameraPos, isRainNightBlindSpotEnabled());
        return getBlindSpotPlacement(resolvedSlot).toPixelBounds(displayWidthPx, displayHeightPx);
    }

    // ==================== 补盲输出模式（仅主屏 / 仅副屏 / 主副屏同时）与分屏独立配置 ====================

    public boolean isMainBlindSpotEnabled() {
        return prefs.getBoolean(KEY_MAIN_BLIND_SPOT_ENABLED, true);
    }

    public void setMainBlindSpotEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MAIN_BLIND_SPOT_ENABLED, enabled).apply();
    }

    public String getBlindSpotOutputMode() {
        if (!AppFeatures.SECONDARY_DISPLAY) {
            return BLIND_SPOT_OUTPUT_MAIN_ONLY;
        }
        boolean main = isMainBlindSpotEnabled();
        boolean secondary = isSecondaryDisplayEnabled();
        if (main && secondary) {
            return BLIND_SPOT_OUTPUT_BOTH;
        }
        if (secondary) {
            return BLIND_SPOT_OUTPUT_SECONDARY_ONLY;
        }
        return BLIND_SPOT_OUTPUT_MAIN_ONLY;
    }

    public void setBlindSpotOutputMode(String mode) {
        if (!AppFeatures.SECONDARY_DISPLAY || BLIND_SPOT_OUTPUT_MAIN_ONLY.equals(mode)) {
            setMainBlindSpotEnabled(true);
            setSecondaryDisplayEnabled(false);
        } else if (BLIND_SPOT_OUTPUT_SECONDARY_ONLY.equals(mode)) {
            setMainBlindSpotEnabled(false);
            setSecondaryDisplayEnabled(true);
        } else if (BLIND_SPOT_OUTPUT_BOTH.equals(mode)) {
            setMainBlindSpotEnabled(true);
            setSecondaryDisplayEnabled(true);
        } else {
            setMainBlindSpotEnabled(true);
            setSecondaryDisplayEnabled(false);
        }
    }

    private static String normalizeBlindSpotScreenKey(String screenKey) {
        if (BlindSpotPlacement.isMainScreenKey(screenKey)) {
            return BlindSpotPlacement.SCREEN_MAIN;
        }
        return screenKey.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private String screenPlacementKey(String normScreenKey, String normSlot, String field) {
        return KEY_BLIND_SPOT_SCREEN_PREFIX + normScreenKey + "_" + normSlot + "_" + field;
    }

    private String screenCameraKey(String normScreenKey, String normCameraPos, String suffix) {
        return KEY_BLIND_SPOT_SCREEN_PREFIX + normScreenKey + "_" + normCameraPos + "_" + suffix;
    }

    public boolean isBlindSpotSyncAllFourPositions(String screenKey) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        boolean defaultSync = !BlindSpotPlacement.isMainScreenKey(normScreen);
        return prefs.getBoolean(KEY_BLIND_SPOT_SCREEN_PREFIX + normScreen + "_sync_all_four", defaultSync);
    }

    public void setBlindSpotSyncAllFourPositions(
            String screenKey,
            boolean enabled,
            String sourceSlot,
            int displayW,
            int displayH) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        prefs.edit().putBoolean(KEY_BLIND_SPOT_SCREEN_PREFIX + normScreen + "_sync_all_four", enabled).apply();
        if (enabled) {
            String resolvedSource = BlindSpotPlacement.isStandardCameraSlot(sourceSlot)
                    ? BlindSpotPlacement.normalizeSlot(sourceSlot)
                    : BlindSpotPlacement.SLOT_LEFT;
            BlindSpotPlacement.RectRatio rect = getBlindSpotScreenPlacement(
                    normScreen, resolvedSource, displayW, displayH);
            writeFourStandardPlacements(normScreen, rect, displayW, displayH);
        }
    }

    private void saveSecondaryScreenPlacementRaw(
            String normScreen,
            String normSlot,
            BlindSpotPlacement.RectRatio rect) {
        BlindSpotPlacement.RectRatio safe = rect != null ? rect : BlindSpotPlacement.defaultForSecondary();
        prefs.edit()
                .putFloat(screenPlacementKey(normScreen, normSlot, "x"), safe.x)
                .putFloat(screenPlacementKey(normScreen, normSlot, "y"), safe.y)
                .putFloat(screenPlacementKey(normScreen, normSlot, "w"), safe.width)
                .putFloat(screenPlacementKey(normScreen, normSlot, "h"), safe.height)
                .apply();
    }

    private void writeFourStandardPlacements(
            String normScreen,
            BlindSpotPlacement.RectRatio rect,
            int displayW,
            int displayH) {
        if (BlindSpotPlacement.isMainScreenKey(normScreen)) {
            for (String slot : BlindSpotPlacement.STANDARD_FOUR_SLOTS) {
                saveBlindSpotPlacementRaw(slot, rect);
            }
            return;
        }
        for (String slot : BlindSpotPlacement.STANDARD_FOUR_SLOTS) {
            saveSecondaryScreenPlacementRaw(normScreen, slot, rect);
        }
        syncLegacySecondaryBoundsIfActive(normScreen, rect, displayW, displayH);
    }

    private void syncLegacySecondaryBoundsIfActive(
            String normScreen,
            BlindSpotPlacement.RectRatio rect,
            int displayW,
            int displayH) {
        if (BlindSpotPlacement.isMainScreenKey(normScreen)) {
            return;
        }
        String activeKey = BlindSpotPlacement.screenKeyForDisplay(getSecondaryDisplayId());
        if (normScreen.equals(activeKey)) {
            int orient = getBlindSpotScreenOrientation(normScreen);
            int[] logical = BlindSpotPlacement.visualToLogicalPixels(rect, displayW, displayH, orient);
            setSecondaryDisplayBounds(logical[0], logical[1], logical[2], logical[3]);
        }
    }

    /** 读取指定屏幕与槽位的视觉坐标归一化矩形；副屏首次读取会自动从历史逻辑像素坐标无损迁移。 */
    public BlindSpotPlacement.RectRatio getBlindSpotScreenPlacement(
            String screenKey,
            String slot,
            int displayW,
            int displayH) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        String normSlot = BlindSpotPlacement.normalizeSlot(slot);
        if (BlindSpotPlacement.isMainScreenKey(normScreen)) {
            return getBlindSpotPlacement(normSlot);
        }
        String xKey = screenPlacementKey(normScreen, normSlot, "x");
        if (prefs.contains(xKey)) {
            BlindSpotPlacement.RectRatio def = BlindSpotPlacement.defaultForSecondary();
            float x = prefs.getFloat(xKey, def.x);
            float y = prefs.getFloat(screenPlacementKey(normScreen, normSlot, "y"), def.y);
            float w = prefs.getFloat(screenPlacementKey(normScreen, normSlot, "w"), def.width);
            float h = prefs.getFloat(screenPlacementKey(normScreen, normSlot, "h"), def.height);
            return new BlindSpotPlacement.RectRatio(x, y, w, h);
        }
        int safeW = displayW > 0 ? displayW : 1920;
        int safeH = displayH > 0 ? displayH : 720;
        return BlindSpotPlacement.logicalToVisualRect(
                getSecondaryDisplayX(),
                getSecondaryDisplayY(),
                getSecondaryDisplayWidth(),
                getSecondaryDisplayHeight(),
                safeW,
                safeH,
                getBlindSpotScreenOrientation(normScreen)
        );
    }

    /** 保存指定屏幕与槽位的视觉坐标；勾选「四路同步」时自动同步前/后/左/右四路。 */
    public void setBlindSpotScreenPlacement(
            String screenKey,
            String slot,
            BlindSpotPlacement.RectRatio rect,
            int displayW,
            int displayH) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        String normSlot = BlindSpotPlacement.normalizeSlot(slot);
        if (BlindSpotPlacement.isMainScreenKey(normScreen)) {
            setBlindSpotPlacement(normSlot, rect);
            return;
        }
        BlindSpotPlacement.RectRatio safe = rect != null ? rect : BlindSpotPlacement.defaultForSecondary();
        if (isBlindSpotSyncAllFourPositions(normScreen) && BlindSpotPlacement.isStandardCameraSlot(normSlot)) {
            writeFourStandardPlacements(normScreen, safe, displayW, displayH);
        } else {
            saveSecondaryScreenPlacementRaw(normScreen, normSlot, safe);
            syncLegacySecondaryBoundsIfActive(normScreen, safe, displayW, displayH);
        }
    }

    public void resetBlindSpotScreenPlacement(
            String screenKey,
            String slot,
            int displayW,
            int displayH) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        String normSlot = BlindSpotPlacement.normalizeSlot(slot);
        if (BlindSpotPlacement.isMainScreenKey(normScreen)) {
            resetBlindSpotPlacement(normSlot);
            return;
        }
        BlindSpotPlacement.RectRatio def = BlindSpotPlacement.defaultForSecondary();
        if (isBlindSpotSyncAllFourPositions(normScreen) && BlindSpotPlacement.isStandardCameraSlot(normSlot)) {
            writeFourStandardPlacements(normScreen, def, displayW, displayH);
        } else {
            saveSecondaryScreenPlacementRaw(normScreen, normSlot, def);
            syncLegacySecondaryBoundsIfActive(normScreen, def, displayW, displayH);
        }
    }

    public int getBlindSpotScreenOrientation(String screenKey) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        if (BlindSpotPlacement.isMainScreenKey(normScreen)) {
            return 0;
        }
        String key = KEY_BLIND_SPOT_SCREEN_PREFIX + normScreen + "_orientation";
        if (prefs.contains(key)) {
            return BlindSpotPlacement.normalizeScreenOrientation(prefs.getInt(key, 0));
        }
        if (BlindSpotPlacement.SCREEN_EVCC.equals(normScreen)) {
            if (getSecondaryDisplayId() == EvccDashcastDisplayResolver.PICK_ID
                    && prefs.contains(KEY_SECONDARY_DISPLAY_ORIENTATION)) {
                return BlindSpotPlacement.normalizeScreenOrientation(getSecondaryDisplayOrientation());
            }
            return 0;
        }
        return BlindSpotPlacement.normalizeScreenOrientation(getSecondaryDisplayOrientation());
    }

    public void setBlindSpotScreenOrientation(String screenKey, int orientation) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        if (BlindSpotPlacement.isMainScreenKey(normScreen)) {
            return;
        }
        int safeOrient = BlindSpotPlacement.normalizeScreenOrientation(orientation);
        prefs.edit().putInt(KEY_BLIND_SPOT_SCREEN_PREFIX + normScreen + "_orientation", safeOrient).apply();
        if (normScreen.equals(BlindSpotPlacement.screenKeyForDisplay(getSecondaryDisplayId()))) {
            setSecondaryDisplayOrientation(safeOrient);
        }
    }

    public int getBlindSpotScreenAlpha(String screenKey) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        if (BlindSpotPlacement.isMainScreenKey(normScreen)) {
            return 100;
        }
        String key = KEY_BLIND_SPOT_SCREEN_PREFIX + normScreen + "_alpha";
        if (prefs.contains(key)) {
            return Math.max(0, Math.min(100, prefs.getInt(key, 100)));
        }
        return getSecondaryDisplayAlpha();
    }

    public void setBlindSpotScreenAlpha(String screenKey, int alpha) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        if (BlindSpotPlacement.isMainScreenKey(normScreen)) {
            return;
        }
        int clamped = Math.max(0, Math.min(100, alpha));
        prefs.edit().putInt(KEY_BLIND_SPOT_SCREEN_PREFIX + normScreen + "_alpha", clamped).apply();
        if (normScreen.equals(BlindSpotPlacement.screenKeyForDisplay(getSecondaryDisplayId()))) {
            setSecondaryDisplayAlpha(clamped);
        }
    }

    public boolean isBlindSpotScreenBorderEnabled(String screenKey) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        if (BlindSpotPlacement.isMainScreenKey(normScreen)) {
            return false;
        }
        String key = KEY_BLIND_SPOT_SCREEN_PREFIX + normScreen + "_border";
        if (prefs.contains(key)) {
            return prefs.getBoolean(key, false);
        }
        return isSecondaryDisplayBorderEnabled();
    }

    public void setBlindSpotScreenBorderEnabled(String screenKey, boolean enabled) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        if (BlindSpotPlacement.isMainScreenKey(normScreen)) {
            return;
        }
        prefs.edit().putBoolean(KEY_BLIND_SPOT_SCREEN_PREFIX + normScreen + "_border", enabled).apply();
        if (normScreen.equals(BlindSpotPlacement.screenKeyForDisplay(getSecondaryDisplayId()))) {
            setSecondaryDisplayBorderEnabled(enabled);
        }
    }

    public int getBlindSpotScreenCameraRotation(String screenKey, String cameraPos) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        String normCam = BlindSpotPlacement.slotToCameraPos(cameraPos);
        String key = screenCameraKey(normScreen, normCam, "rotation");
        if (prefs.contains(key)) {
            return BlindSpotCorrectionMath.normalizeAngle(prefs.getInt(key, 0));
        }
        int baseRot = BlindSpotPlacement.isMainScreenKey(normScreen)
                ? getTurnSignalFloatingRotation()
                : getSecondaryDisplayRotation();
        int corrRot = isBlindSpotCorrectionEnabled() ? getBlindSpotCorrectionRotation(normCam) : 0;
        return BlindSpotCorrectionMath.normalizeAngle(baseRot + corrRot);
    }

    public void setBlindSpotScreenCameraRotation(String screenKey, String cameraPos, int degrees) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        String normCam = BlindSpotPlacement.slotToCameraPos(cameraPos);
        int safe = BlindSpotCorrectionMath.normalizeAngle(degrees);
        prefs.edit().putInt(screenCameraKey(normScreen, normCam, "rotation"), safe).apply();
    }

    public boolean hasBlindSpotScreenCameraEdgeCrop(String screenKey, String cameraPos) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        String normCam = BlindSpotPlacement.slotToCameraPos(cameraPos);
        return prefs.contains(screenCameraKey(normScreen, normCam, "crop_left"))
                || prefs.contains(screenCameraKey(normScreen, normCam, "crop_top"))
                || prefs.contains(screenCameraKey(normScreen, normCam, "crop_right"))
                || prefs.contains(screenCameraKey(normScreen, normCam, "crop_bottom"));
    }

    public BlindSpotCorrectionMath.EdgeCrop getBlindSpotScreenCameraEdgeCrop(String screenKey, String cameraPos) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        String normCam = BlindSpotPlacement.slotToCameraPos(cameraPos);
        if (hasBlindSpotScreenCameraEdgeCrop(normScreen, normCam)) {
            float l = prefs.getFloat(screenCameraKey(normScreen, normCam, "crop_left"), 0f);
            float t = prefs.getFloat(screenCameraKey(normScreen, normCam, "crop_top"), 0f);
            float r = prefs.getFloat(screenCameraKey(normScreen, normCam, "crop_right"), 0f);
            float b = prefs.getFloat(screenCameraKey(normScreen, normCam, "crop_bottom"), 0f);
            return new BlindSpotCorrectionMath.EdgeCrop(l, t, r, b);
        }
        if (isBlindSpotCorrectionEnabled()) {
            return getBlindSpotCorrectionEdgeCrop(normCam);
        }
        return new BlindSpotCorrectionMath.EdgeCrop(0f, 0f, 0f, 0f);
    }

    public void setBlindSpotScreenCameraEdgeCrop(
            String screenKey,
            String cameraPos,
            BlindSpotCorrectionMath.EdgeCrop crop) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        String normCam = BlindSpotPlacement.slotToCameraPos(cameraPos);
        BlindSpotCorrectionMath.EdgeCrop safe = crop != null
                ? crop
                : new BlindSpotCorrectionMath.EdgeCrop(0f, 0f, 0f, 0f);
        prefs.edit()
                .putFloat(screenCameraKey(normScreen, normCam, "crop_left"), safe.left)
                .putFloat(screenCameraKey(normScreen, normCam, "crop_top"), safe.top)
                .putFloat(screenCameraKey(normScreen, normCam, "crop_right"), safe.right)
                .putFloat(screenCameraKey(normScreen, normCam, "crop_bottom"), safe.bottom)
                .apply();
    }

    public void resetBlindSpotScreenCameraTransform(String screenKey, String cameraPos) {
        String normScreen = normalizeBlindSpotScreenKey(screenKey);
        String normCam = BlindSpotPlacement.slotToCameraPos(cameraPos);
        setBlindSpotScreenCameraRotation(normScreen, normCam, 0);
        setBlindSpotScreenCameraEdgeCrop(normScreen, normCam,
                new BlindSpotCorrectionMath.EdgeCrop(0f, 0f, 0f, 0f));
        MirrorTarget target = BlindSpotPlacement.isMainScreenKey(normScreen)
                ? MirrorTarget.BLIND_SPOT
                : MirrorTarget.SECONDARY_HUD;
        resetMirrorForTarget(target, normCam);
    }

    public float getBlindSpotCorrectionCropLeft(String cameraPos) {
        return getBlindSpotCorrectionEdgeCrop(cameraPos).left;
    }

    public float getBlindSpotCorrectionCropTop(String cameraPos) {
        return getBlindSpotCorrectionEdgeCrop(cameraPos).top;
    }

    public float getBlindSpotCorrectionCropRight(String cameraPos) {
        return getBlindSpotCorrectionEdgeCrop(cameraPos).right;
    }

    public float getBlindSpotCorrectionCropBottom(String cameraPos) {
        return getBlindSpotCorrectionEdgeCrop(cameraPos).bottom;
    }

    public BlindSpotCorrectionMath.EdgeCrop getBlindSpotCorrectionEdgeCrop(String cameraPos) {
        float l = prefs.getFloat(getBlindSpotCorrectionKey(cameraPos, "crop_left"), 0f);
        float t = prefs.getFloat(getBlindSpotCorrectionKey(cameraPos, "crop_top"), 0f);
        float r = prefs.getFloat(getBlindSpotCorrectionKey(cameraPos, "crop_right"), 0f);
        float b = prefs.getFloat(getBlindSpotCorrectionKey(cameraPos, "crop_bottom"), 0f);
        return new BlindSpotCorrectionMath.EdgeCrop(l, t, r, b);
    }

    public void setBlindSpotCorrectionEdgeCrop(String cameraPos, BlindSpotCorrectionMath.EdgeCrop crop) {
        BlindSpotCorrectionMath.EdgeCrop safe = crop != null
                ? crop
                : new BlindSpotCorrectionMath.EdgeCrop(0f, 0f, 0f, 0f);
        prefs.edit()
                .putFloat(getBlindSpotCorrectionKey(cameraPos, "crop_left"), safe.left)
                .putFloat(getBlindSpotCorrectionKey(cameraPos, "crop_top"), safe.top)
                .putFloat(getBlindSpotCorrectionKey(cameraPos, "crop_right"), safe.right)
                .putFloat(getBlindSpotCorrectionKey(cameraPos, "crop_bottom"), safe.bottom)
                .apply();
    }

    public void setBlindSpotCorrectionCropLeft(String cameraPos, float ratio) {
        BlindSpotCorrectionMath.EdgeCrop cur = getBlindSpotCorrectionEdgeCrop(cameraPos);
        setBlindSpotCorrectionEdgeCrop(cameraPos,
                new BlindSpotCorrectionMath.EdgeCrop(ratio, cur.top, cur.right, cur.bottom));
    }

    public void setBlindSpotCorrectionCropTop(String cameraPos, float ratio) {
        BlindSpotCorrectionMath.EdgeCrop cur = getBlindSpotCorrectionEdgeCrop(cameraPos);
        setBlindSpotCorrectionEdgeCrop(cameraPos,
                new BlindSpotCorrectionMath.EdgeCrop(cur.left, ratio, cur.right, cur.bottom));
    }

    public void setBlindSpotCorrectionCropRight(String cameraPos, float ratio) {
        BlindSpotCorrectionMath.EdgeCrop cur = getBlindSpotCorrectionEdgeCrop(cameraPos);
        setBlindSpotCorrectionEdgeCrop(cameraPos,
                new BlindSpotCorrectionMath.EdgeCrop(cur.left, cur.top, ratio, cur.bottom));
    }

    public void setBlindSpotCorrectionCropBottom(String cameraPos, float ratio) {
        BlindSpotCorrectionMath.EdgeCrop cur = getBlindSpotCorrectionEdgeCrop(cameraPos);
        setBlindSpotCorrectionEdgeCrop(cameraPos,
                new BlindSpotCorrectionMath.EdgeCrop(cur.left, cur.top, cur.right, ratio));
    }

}
