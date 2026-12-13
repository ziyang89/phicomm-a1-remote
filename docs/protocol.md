# A1 局域网接口与复现方法

[项目首页](../README.md) · [踩坑记录](pitfalls.md)

参考 [OpenIoT v1.0.0 源码](https://github.com/phicomm-io/iotcloud-community-firmware/tree/v1.0.0)，对照 A1 `1.0.0-8778fd` 实机回执。接口名称区分大小写。

## 通信流程

1. 通过 Android NSD 解析 `_openiot._udp.`，或手动填写家庭局域网 IPv4 地址。
2. `GET /api/v1/status` 读取设备状态，核对 `code=ok`、`data.model=a1`、12 位十六进制设备编号与 `fan_on`。
3. `POST /api/v1/command` 发送含 `request_id`、`action`、`params` 的 MessagePack 字典。请求和响应的媒体类型均为 `application/msgpack`。每条指令生成新的请求编号。
4. 核对返回的 `request_id` 和 `code`。`accepted` 表示设备已接受，实际执行情况还要看回读。App 前台约每 3.5 秒刷新，离线约每 6.5 秒重连。

下方 JSON 仅用于展示编码前的对象结构。示例是 30 分钟后关机。

```json
{
  "request_id": "a0123456789abcde",
  "action": "schedules.put",
  "params": {
    "enabled": true,
    "trigger": "countdown",
    "seconds": 1800,
    "action": "fan.set",
    "params": {"on": false}
  }
}
```

| 需求 | 指令与字段 | 约束 |
| --- | --- | --- |
| 电源和风速 | `fan.set` 的 `on`、`mode`、`speed` | `auto` 模式控制上限，`manual` 模式设定风速 |
| 灯环颜色 | `light.set` 的 `color` 字典 | `r`、`g`、`b` 各 0–255 |
| 灯效 | `light_effect.get/set` | `effect` 为 0–5，变化速度 1–10 |
| 每周定时 | `schedules.put`，`trigger=weekly` | 周一为最低位，周日为第 7 位，每天为 127。`minute` 为 0–1439 |
| 单次定时 | `trigger=once` | `at` 为 UTC 秒，固件上限 2147483647 |
| 倒计时 | `trigger=countdown` | `seconds` 为 1–86400，App 用整分钟 |
| 夜间 | `night.get/set` | 最多 4 个 `windows`，开始和结束分钟不能相同 |
| 自动调速 | `linkage.get/set` | `mode` 为 0 固定、1 线性、2 PID。`metrics` 的 1、2、4 位值对应 PM2.5、甲醛、CO₂ |
| 按键映射 | `buttons.get/set` | `key` 为 0–2，`clicks` 1–30 和 `seconds` 1–4 只选一项，另一项为 0 |
| 时间 | `time.get/set` | `timezone_minutes` 为 UTC 偏移分钟数，范围 −720 至 840 |

灯效、夜间、时间和自动调速修改要带上刚读到的 `revision`。普通控制和任务操作按各自动作定义传参。二进制备份使用 `GET /api/v1/config/backup` 和 `application/octet-stream`。

## 桌面测试

在项目根目录用 PowerShell 和 JDK 17 执行。测试程序不打包进 Android 应用。

```powershell
$src = 'app\src\main\java\home\air\a1'
javac -encoding UTF-8 -d build\checks "$src\Pack.java" "$src\Automation.java" "$src\AirClient.java" tests\ProtocolCheck.java tests\DeviceCheck.java
java -cp build\checks home.air.a1.ProtocolCheck
```

设备测试工具适用于未启用网页密码的 A1。输入本机网络中的设备地址和编号。`query` 只读状态和配置。

```powershell
$ip = Read-Host 'A1 IPv4'
$id = Read-Host 'Device ID'
java -cp build\checks home.air.a1.DeviceCheck $ip $id query
```

如需验证写入回执，下面的命令读取灯环开关，再发送同一个值并回读。它会实际发送一次写操作。

```powershell
java -cp build\checks home.air.a1.DeviceCheck $ip $id same-light
```

## 手机验收清单

- [ ] 全新安装时出现设备选择框，覆盖安装时沿用已保存的设备。
- [ ] 在同一 Wi-Fi 下手动连接、自动发现和切换设备，核对名称和编号。
- [ ] 手动风速、自动上限、灯环和童锁与设备状态同步。
- [ ] 新建后删除一条定时，确认其他任务不变。新增夜间时段后确认旧时段仍在。
- [ ] 断开家庭 Wi-Fi 后状态变为离线。重连时磁贴的第一次重试不改变电源。
- [ ] 小组件、深色模式、横竖屏和大字号下的长表单可用。
