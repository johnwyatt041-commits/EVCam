<div align="center">
  <img src="assets/logo.png" alt="EVCam Logo" width="120"/>

  # EVCam（银河 E5 定制版）

  **面向吉利银河 E5（龙鹰一号）的四路环视记录仪：日常三路录像、360 全景与 3D 引导线、转向补盲、双路 HUD 与飞书远程控制**

  <p>
    <img src="https://img.shields.io/badge/Android-9.0%2B%20(API%2028%E2%80%9336)-green?style=flat-square&logo=android" alt="Android"/>
    <img src="https://img.shields.io/badge/Java-11%20%7C%20Camera2%20%7C%20GLES2-blue?style=flat-square" alt="Tech"/>
    <img src="https://img.shields.io/badge/License-GPL--3.0-orange?style=flat-square" alt="GPL-3.0"/>
  </p>
</div>

---

## 项目定位

本仓库基于上游 [suyunkai/EVCam](https://github.com/suyunkai/EVCam) 持续改造，专注于 **吉利银河 E5** 实车日常使用与低资源占用：

- 仅维护 **A 版（`independent` 独立分路）**；旧 **B 版（`composite` 合流）** 已停更下线。
- 已物理精简钉钉、Telegram、心跳图推流与鱼眼矫正，不携带原仓库个人赞赏码及私人联系方式。

---

## 核心功能

| 模块 | 说明 |
| --- | --- |
| **日常三路录像** | 左/右/后三路独立分路编码（OpenGL + MediaCodec），支持 `1/3/5` 分钟分段、循环清理、内置存储 / U 盘写速检测、息屏/关机同步封口防 `.mp4.pending` 碎片，以及可选时间/车速/档位/转向灯独立水印 |
| **360 全景（模式 A）** | 内置银河 E5 实车标定（`2025-06-29` 复标）与离线车模，1:1 等比鸟瞰、与路面网格同源的 3D 地面阿克曼动态引导线（APVP/VHAL 转角驱动）、前/后/双轮位视图、`4.3` 实时外参微调及原厂标定目录/ZIP 导入 |
| **多视图与布局编辑** | 支持 `360 A` / `分栏 B` / `三路 C` / `模式 D`（随转向灯或方向盘自动切左右视）/ `左右 E`；支持拖拽调大小、按键透明度设置；主界面实时预览默认关闭以降低日常负载 |
| **转向补盲与双路 HUD** | 接入车机 VHAL 转向灯与档位信号，支持主屏补盲弹窗、Android 副屏 / EVCC 虚拟显示、Wi-Fi / ESP32 与浏览器投屏，支持原车 360/AVM 窗口避让 |
| **飞书远程控制** | 按需启用前/后/左/右四路拍照、录像与回传；支持仅 P 挡启用（非 P 挡彻底断连）；App 凭据仅保存在车机本地 |
| **回放、分享与集成** | 多路同步回放与加锁、局域网扫码传文件、设置页「广播中心」（外部显式广播快捷控制）、GitHub Release 应用内检查更新 |

---

## 下载与使用

1. 前往本仓库 [Releases](https://github.com/johnwyatt041-commits/EVCam/releases) 下载最新 `EVCam-E5-A-Independent-*-release.apk`（Pre-release，使用仓库内置 AOSP 公开测试密钥签名）。
2. 安装后依次授予 **相机、存储/所有文件管理、悬浮窗** 权限（需后台保活及原车 360 避让时，按需开启无障碍与使用情况访问权限）。
3. 在车机「设置」中按需配置存储位置（内置 / U 盘）、360 标定/引导线参数及飞书机器人凭据（飞书配置在应用内完成，无需修改源码）。

---

## 构建与验证

### 环境要求

- **JDK**: 17+（推荐 JDK 21）
- **Android SDK**: `compileSdk 36` / `targetSdk 36` / `minSdk 28`
- **构建工具**: 仓库自带 Gradle Wrapper（`gradlew.bat` / `./gradlew`）

### 常用命令

```powershell
# 一键离线验证（A 版全部 JVM 单元测试 + Debug/Release 双构建）
.\tools\verify.ps1

# 单独构建 A 版 Debug / Release APK
.\gradlew.bat :app:assembleIndependentDebug
.\gradlew.bat :app:assembleIndependentRelease

# 单独运行单元测试与 Lint
.\gradlew.bat :app:testIndependentDebugUnitTest
.\gradlew.bat :app:lintIndependentDebug
```

输出路径：`app/build/outputs/apk/independent/{debug|release}/app-independent-{debug|release}.apk`。

---

## 目录与文档索引

| 路径 | 用途 |
| --- | --- |
| `app/` | Android 主工程源码、资源与单元测试（`com.kooo.evcam`） |
| `docs/` | 项目进度、需求边界、架构、坑表与各任务记录 |
| `tools/` | 离线构建校验脚本（`verify.ps1`）与文档检查脚本（`check_docs.py`） |
| `keystore/` | AOSP 公开测试签名库（仅用于测试打包，非私人生产密钥） |

更多开发与进度说明见：[START_HERE.md](START_HERE.md) · [docs/STATUS.md](docs/STATUS.md) · [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md)。

---

## 开源协议与修改声明

- 本项目继续采用 **GNU General Public License v3.0（GPL-3.0）** 开源，完整协议正文见 [LICENSE](LICENSE)（原文未作改动）。
- 依据 **GPL-3.0 第 5 条** 声明：本仓库衍生自上游开源项目 [suyunkai/EVCam](https://github.com/suyunkai/EVCam)，自 `2026-11` 起针对吉利银河 E5 进行了大量功能重构、精简与实车适配修改；任何基于本仓库的二次分发均须保留本协议与版权归属，并以 GPL-3.0 公开对应源码。

## 安全与免责提示

本软件为实验性开源项目，未经汽车功能安全认证，**不得替代原车后视镜、原厂 360 或任何法定驾驶安全设备，严禁依据本软件画面进行变道、倒车等驾驶决策**。完整风险与责任条款见 [免责声明.md](免责声明.md)。
