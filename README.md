# 悟净遥控 · Phicomm A1 Remote

手机和斐讯悟净 A1 在同一个家庭局域网里就能遥控。应用用 Java、Android View 和 Canvas 编写，只声明联网权限。最低支持 Android 8.0。

**[首次联网 · Windows EasyLink 和路由器设置](docs/wifi.md) · [下载 v1.1.1 APK](https://github.com/ziyang89/phicomm-a1-remote/releases/tag/v1.1.1) · [踩坑记录与排障](docs/pitfalls.md) · [协议和测试](docs/protocol.md)**

开发时使用的是 [OpenIoT 社区固件](https://github.com/phicomm-io/iotcloud-community-firmware) `1.0.0-8778fd` 的 A1。原厂固件兼容性未知。APK 是手机应用，请勿当作净化器固件刷入。

## 先让净化器连上 Wi-Fi

这台 A1 最后用 **Windows 版 EasyLink** 配网成功。先去路由器的「在线设备」里按机身 MAC 找 A1，再决定下一步。

| 现在看到的情况 | 下一步 |
| --- | --- |
| 原厂 A1 没有 IP | [准备 2.4 GHz Wi-Fi，在 Windows 上运行 EasyLink](docs/wifi.md) |
| 原厂 A1 已有 IP | 保留配网结果，按[社区 A1 指南](https://phicomm-io.github.io/guides/a1-no-disassembly.html)核对固件和机型 |
| 已装 OpenIoT，出现 `A1-AP-XXXXXX` | [连接设备热点，填入家庭 Wi-Fi，再回路由器查新 IP](docs/wifi.md#openiot) |
| 已能打开 OpenIoT 设备网页 | 直接使用下方遥控器，自动发现失败时手填 A1 的 IP |

## 使用遥控器

1. 从 Releases 下载安装包，让手机和 A1 接入同一家庭局域网。
2. 首次启动时选“发现局域网中的 A1”，也可以手动输入路由器中显示的 A1 IPv4 地址。v1.1.1 去掉了开发时固定的设备地址，覆盖安装会沿用上次成功连接的记录。
3. 确认“设置”页的名称和设备编号。以后可点“切换设备”重新发现或选择已保存的设备。

若设备开启网页管理密码，在“切换设备”里输入，密码仅保留在当前 Activity 内存中。固件使用明文 HTTP，请仅在可信局域网使用。

- **遥控** 显示实际风速、灯环、童锁和滤芯余量。自动模式的滑条调整上限，手动模式的滑条调整设定风速。静音、日常和强劲会开机并切换为对应的手动风速。前台每 3.5 秒刷新状态，离线时暂停控制并尝试重连。
- **灯光** 可单独调节灯环、常亮和亮度，选择六种灯效，预览 RGB 颜色，设置变化速度和分段数据。
- **定时** 支持 1–1440 分钟倒计时关机、每周任务和单次任务，共用 8 个位置。每周任务和夜间时段使用设备时区，单次任务按手机时间选择。可编辑最多 4 个夜间时段，支持跨午夜。
- **设置** 提供显示主题、设备名称、时间、网页密码、Wi-Fi、自动调速、按键映射、滤芯、日志、诊断、备份、固件更新和重启恢复。导出备份要求设备已设置网页密码，备份文件含网络密码，请妥善保存。在线检查和安装更新需要 A1 能访问选定的更新源。

首次连接后，在手机桌面添加“悟净遥控”小组件，点标题打开 App，点下方按钮切换电源、静音或自动模式。下拉快捷设置进入编辑，添加“悟净 A1”磁贴。磁贴离线时点按只会重新连接。快捷控制使用最近一次成功连接的设备并核对编号。设备有网页密码时请在 App 内控制。

应用通过 MessagePack 请求 `GET /api/v1/status` 和 `POST /api/v1/command`，覆盖 A1 的遥控、灯效、定时、夜间、自动调速、滤芯和维护动作。写命令超时后查询状态，不自动重发。无需 NAS、MQTT 或平台账号。

## 构建与维护

可用 Android Studio 打开此目录，使用 JDK 17、Gradle 8.9、AGP 8.7.3 和 Android SDK 35。也可直接用 Windows PowerShell 独立构建，指定 JDK 17 和包含 Android 35 平台与 Build Tools 35.0.0 的 SDK 路径。

```powershell
.\build.ps1 -Jdk 'C:\path\to\jdk17' -Sdk 'C:\path\to\Android\Sdk'
```

独立构建的输出为 `build\package\A1-Remote.apk`。本机签名文件保存在 `%LOCALAPPDATA%\A1RemoteSigning`，口令以 Windows 当前账户 DPAPI 保护。后续覆盖安装时请用同一 Windows 账户和同一签名文件运行 `build.ps1`。自行构建产生的新签名和 Android Studio 的默认调试签名都与 Releases 的签名不同。

`tests/ProtocolCheck.java` 在桌面 JVM 上验证 MessagePack、任务参数、夜间时段保留和边界输入。`tests/DeviceCheck.java` 使用应用的网络代码，传入设备地址和 12 位设备编号，第三个参数 `query` 查询状态和配置，`same-light` 会用刚读到的灯环开关值发送控制指令，再读取状态比对。测试工具不包含在 APK 中。

## 验证范围

已在桌面 JVM 上连接真实 A1，读回设备状态、13 组配置和运行信息，并用灯环开关原值验证一次写入回执。v1.1.1 已通过离线测试、APK v2/v3 签名和对齐校验。尚未在安卓手机或模拟器上完成安装、触控、发现、小组件与磁贴验收。恢复出厂、OTA、修改网络等操作未在测试设备上执行。
