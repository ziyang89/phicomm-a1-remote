# 斐讯悟净 A1 首次联网与路由器排障

[项目首页](../README.md) · [后续踩坑记录](pitfalls.md) · [遥控器下载](https://github.com/ziyang89/phicomm-a1-remote/releases/tag/v1.1.1)

我们这台 A1 **最后用 Windows 版 EasyLink 配网成功**。后来在家庭局域网里读到了 OpenIoT `1.0.0-8778fd` 的设备状态，也验证了灯环指令。日常控制时可以关掉配网电脑。

最省时间的第一步是打开路由器的「在线设备」，对照 A1 机身标签上的 MAC。**如果已经在线并拿到 IPv4，先记下地址，跳到[联网后核对固件](#online)**。原厂配网、OpenIoT 首次设置和手机发现设备是三个不同环节。

## 配网要用哪些软件

| 软件或文件 | 用在什么时候 | 获取方式 |
| --- | --- | --- |
| Windows 版 EasyLink | 本次成功配网用的平台。下文按当时留存的社区 Windows 可用工具包演示 | [下载 a1-easylink.zip](https://phicomm-io.github.io/guides/assets/tools/a1-easylink.zip) · [校验清单](https://phicomm-io.github.io/guides/assets/SHA256SUMS) |
| Python 3.9 或更新版本、浏览器 | 启动工具包内的 `a1_easylink_web.py`，在电脑本机填写配网信息 | [Python Windows 下载页](https://www.python.org/downloads/windows/) |
| Windows 自带的终端、`ipconfig`、`netsh` | 查正在使用的无线网卡、IPv4 和频段 | 开始菜单打开 PowerShell 或终端 |
| 路由器管理 App 或网页 | 查看 2.4 GHz 无线设置、在线设备、DHCP 租约和地址保留 | 按路由器机身说明或厂商 App 登录 |
| 安卓 `EasyLink3.1.apk` | 当时准备过的手机配网工具。这次成功用的是 Windows 版 | 留存文件的包名为 `com.easylink.android`，应用内版本为 `3.2` |
| OpenIoT 社区固件 | 让兼容的 A1 提供本地网页和遥控 API | [社区 A1 机型与安装说明](https://phicomm-io.github.io/guides/a1-no-disassembly.html) |
| 悟净遥控 `A1-Remote.apk` | 设备运行 OpenIoT 并接入家庭网络后，用安卓手机控制 | [GitHub Releases](https://github.com/ziyang89/phicomm-a1-remote/releases/tag/v1.1.1) |

留存的 `a1-easylink.zip` 内有 Python 脚本和本地网页。社区[工具来源页](https://phicomm-io.github.io/guides/sources.html)目前把这个 UDP 版本列为实验工具。Windows 配网成功是本机经验，具体成功时的工具版本没有记录。当前下载包已更新，核对下载时配套的 `SHA256SUMS` 即可。

## 第一步　准备路由器和电脑

下表是兼容性排查建议。当时的路由器型号和每项改动没有完整记录。已经能用的设置可以保留，遇到问题再逐项排查。

| 在路由器里找什么 | 怎么检查 |
| --- | --- |
| 2.4 GHz、双频合一、智能选频 | 确认 2.4 GHz 已开启。双频同名时电脑可能被分到 5 GHz。可以临时给 2.4 GHz 单独取名，让电脑明确连到它。配网后 A1 仍需要这个名称和密码 |
| 加密方式 | 兼容性排查可使用单独的 2.4 GHz WPA2-Personal（AES）网络。仅开启 WPA3 时，老设备可能无法接入 |
| 信道和带宽 | 先用自动。若一直配不上，可逐次尝试 20 MHz 带宽和当地允许的 1、6、11 等信道，每次只改一项。没有证据表明必须固定在某个信道 |
| 访客网络、AP 隔离、客户端隔离 | 确认电脑、手机和 A1 在允许设备互访的家庭网络里。访客网络可能允许上网，却禁止访问另一台设备 |
| DHCP 和设备接入限制 | 检查主路由的 DHCP 地址池还有空位，确认接入控制允许自己的 A1 加入。使用 Mesh 或独立 AP 时，租约通常在负责分配地址的主路由上 |

电脑用无线网卡连到目标 **2.4 GHz Wi-Fi**。用网线能打开路由器后台，只能说明电脑能管理路由器。这里的 EasyLink 网页工具还需要从无线网卡发送配网信息。

```powershell
netsh wlan show interfaces
ipconfig
```

先看当前连接的 Wi-Fi 名称和频段。再从 `ipconfig` 找到同一个无线局域网适配器的 **IPv4 地址**。如果有多块网卡，按名称对应，跳过以太网、VPN 和虚拟网卡。

| 示例地址 | 属于谁 | 填在哪里 |
| --- | --- | --- |
| `192.168.1.1` | 路由器，通常也是默认网关 | 用于管理家庭网络 |
| `192.168.1.23` | Windows 电脑的 WLAN 网卡 | EasyLink 的「电脑无线网卡 IPv4 地址」 |
| `192.168.1.100` | A1 联网后获得的地址 | 悟净遥控的「局域网 IPv4 地址」 |

这些地址仅作示例。配网前还不知道 A1 的地址很正常。

## 第二步　在 Windows 上给原厂 A1 配网

1. 下载上表的 `a1-easylink.zip`，在下载目录用 PowerShell 执行 `Get-FileHash .\a1-easylink.zip -Algorithm SHA256`，和校验清单中 `tools/a1-easylink.zip` 那一行对照。
2. 完整解压，进入能看到 `a1_easylink_web.py` 和 `a1_easylink.py` 的文件夹。保留旁边的网页资源目录。在文件夹地址栏输入 `powershell`，回车。
3. 执行 `py -3 .\a1_easylink_web.py`。如果 Windows 没有 `py` 命令，但已安装 Python 3，可用 `python .\a1_easylink_web.py`。保持终端开启。浏览器没有自动打开时，按终端提示访问本机页面，默认是 `http://127.0.0.1:8765/`。
4. 填入电脑当前连接的 **2.4 GHz Wi-Fi 名称、该 Wi-Fi 的密码、电脑 WLAN 的 IPv4**。Wi-Fi 密码和路由器后台登录密码用途不同。只在本机页面填写。
5. 点击「开始发送」，随即**单独按住 A1 面板上的 Wi-Fi 图标键 1–2 秒，再松开**。按社区原厂 A1 指南，接收窗口约 60 秒。电脑保持连接家庭 Wi-Fi。此时无需等待 A1 发出热点。
6. 等待发送结束，刷新路由器的在线设备列表。按机身 MAC 核对当前在线的 A1 和已分配的 IPv4。只看到进度条走完，还不能确认设备收到了信息。结束后用 `Ctrl+C` 退出本机服务。

<a id="online"></a>

## 第三步　联网后核对固件

- **仍是原厂固件**。拿到 IP 表示首次配网已完成。兼容机型可按[原厂 A1 指南](https://phicomm-io.github.io/guides/a1-no-disassembly.html)核对 `http://设备IP:8000/config-read` 的机型与 MAC。原厂接口与本项目依赖的 OpenIoT API 不同。确认硬件和固件版本后再决定是否迁移。配网工具、安卓 APK、净化器固件各有用途。
- **已运行 OpenIoT**。在同一家庭网络中打开 `http://设备IP/`，确认页面显示 A1 和固件版本。打开悟净遥控，点「切换设备」，选择自动发现或直接填写路由器里查到的新 IP。手动输入只填地址，不带 `http://` 或端口。

<a id="openiot"></a>

### OpenIoT 首次启动时出现 `A1-AP-XXXXXX`

如果迁移后旧 IP 不通，查找与机身 MAC 后缀对应的 `A1-AP-XXXXXX`。连上该热点，即使系统提示没有互联网也保持连接。打开 `http://192.168.0.1/` 填写家庭 2.4 GHz Wi-Fi，保存后让手机或电脑连回家中路由器，按 MAC 重新查询 A1 地址。`192.168.0.1` 只用于这个热点的设置阶段。

## 路由器排障速查

| 卡在哪一步 | 下一项检查 |
| --- | --- |
| 原厂 A1 按了 Wi-Fi 键，找不到 `EasyLink_XXXXXX` | A1 这条配网流程在接收无线信息。不要照着悟空 M1 的热点操作等下去 |
| 发送结束，路由器没有新设备 | 核对电脑实际频段、WLAN 地址、Wi-Fi 名称和密码、按键时机。先查有没有旧名称下的同一 MAC，再决定是否重试 |
| 路由器显示已关联，却没有 IPv4 | 检查 DHCP 地址池和接入限制。旧租约或离线历史记录不能证明设备现在在线 |
| 有 IP，手机却打不开 OpenIoT 网页 | 核对最新 IP、固件阶段、手机所连网络和客户端隔离。手机连 5 GHz 也可以，只要能与 2.4 GHz 上的 A1 互访 |
| 网页能打开，App 自动发现为空 | 先手动填写 A1 的 IPv4。若手动可用，检查路由器或 Mesh 节点是否限制局域网 mDNS 组播，无需重新配网 |
| 换路由器或重启后 App 找不到 A1 | 查当前 IP，在 App 编辑已有设备地址。可在主路由的「地址保留 / 静态租约」按 MAC 保留这个 IP。若 Wi-Fi 名称或密码也变了，按当前固件的配网方式重新接入 |
| 网页能控制，仍显示 MQTT 断开 | Wi-Fi 和局域网控制已经可用。需要 NAS 联动时再查 [MQTT 端口和服务状态](pitfalls.md) |
