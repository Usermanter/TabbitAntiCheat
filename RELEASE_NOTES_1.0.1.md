# TabbitAntiCheat 1.0.1 发布说明

构建产物：`TabbitAntiCheat-1.0.1.jar`（133,663 字节，MD5 `b43e5298494cd002ad9f1cd52c288286`）

- 运行环境：Paper 1.21.11（api-version 1.21），Java 21+
- 已在 Paper 1.21.11 build 132 上实际启动加载：`19/19 checks active`，无异常
- 仓库内 `src/` 目前仍是 1.0.0 源码，本文件对应的是 1.0.1 的构建产物（含管理面板）

---

## 一、1.0.1 新增了什么

1.0.0 只有 `/ac` 指令与少量检测。1.0.1 是完整重写：

- **19 个检测模块**，分四类，全部可在 `config.yml` 单独开关、调阈值、改处罚方式
- **箱子菜单管理面板**：`/tabbit` 打开，必须先输密码登录
- **登录会话**：默认 30 分钟，操作时自动续期；再次输入 `/tabbit` 立即退出管理员模式
- **密码只能在 `config.yml` 改**，游戏内没有任何改密码的入口，支持明文或 `sha256:<哈希>`
- **登录锁定**：连续输错 `max-attempts` 次后锁定 `lock-seconds` 秒
- **经济桥接**：Vault / EssentialsX 自动识别，装了哪个用哪个；都没有时安全降级
- **背包镜像**：直接查看并拖动玩家背包物品，关闭界面时写回
- **封禁系统**：`bans.yml` 持久化，重启不丢，支持临时/永久
- **违规日志**：`violations.log` 异步写入并自动截断
- **Webhook**：可选项，把告警推到 Discord 等

---

## 二、检测项（19 个）

| 分类 | 检测 | 默认最大 VL | 默认处罚 |
|---|---|---|---|
| Movement | Speed | 12 | KICK |
| Movement | Fly | 10 | KICK |
| Movement | NoFall | 8 | KICK |
| Movement | NoSlow | 10 | NONE |
| Movement | Jesus | 6 | KICK |
| Movement | Step | 8 | NONE |
| Movement | Timer | 12 | KICK |
| Movement | Phase | 4 | BAN |
| Combat | KillAura | 10 | BAN |
| Combat | Reach | 8 | KICK |
| Combat | AutoClicker | 10 | KICK |
| Combat | Velocity | 10 | NONE |
| World | FastBreak | 10 | KICK |
| World | Nuker | 8 | BAN |
| World | Scaffold | 8 | KICK |
| World | FastPlace | 8 | NONE |
| World | GhostHand | 8 | KICK |
| World | AutoTool | 6 | NONE |
| Player | Inventory | 8 | NONE |

处罚方式：`NONE`（只告警）/ `KICK`（踢出）/ `BAN`（封禁），在 `checks.<名称>.punishment` 里改。

---

## 三、指令

主指令 `/tabbit`，别名 `/tac`、`/sentinelac`。

| 指令 | 说明 |
|---|---|
| `/tabbit` | 未登录：弹出登录界面；已登录：**关闭管理员模式** |
| `/tabbit menu` | 直接打开面板（已登录则进主菜单） |
| `/tabbit info` | 插件版本、检测数、封禁数、经济状态 |
| `/tabbit status` | TPS、在线人数、检测数、处罚数、日志行数 |
| `/tabbit checks [分类]` | 列出检测项，可按 movement/combat/world/player 过滤 |
| `/tabbit check <名称>` | 单个检测的详情（分类、说明、开关、VL 上限、处罚、可调参数） |
| `/tabbit toggle <名称>` | 启用/禁用检测，写回配置文件 |
| `/tabbit set <检测> <选项> <值>` | 修改检测参数，写回配置文件 |
| `/tabbit vl [玩家]` | 查看玩家违规分与各检测明细 |
| `/tabbit top` | 违规排行前 10 |
| `/tabbit reset <玩家> [检测]` | 清零违规分 |
| `/tabbit alerts` / `verbose` | 切换告警 / 详细告警 |
| `/tabbit ban <玩家> [时长] [原因]` | 封禁，时长支持 `30`、`30m`、`2h`、`7d`、`2w`、`perm` |
| `/tabbit unban <玩家>` | 解封 |
| `/tabbit banlist` | 封禁列表（含剩余时间） |
| `/tabbit kick <玩家>` | 踢出 |
| `/tabbit ping [玩家]` | 查看延迟 |
| `/tabbit economy <玩家> give\|take <数量>` | 加减金币（需要经济插件） |
| `/tabbit inv <玩家>` | 打开背包镜像；控制台执行则打印背包内容 |
| `/tabbit test <玩家> <检测> [分值]` | 模拟违规，验证告警与处罚链路 |
| `/tabbit reload` | 重载配置 |
| `/tabbit log` | 显示违规日志路径 |

另有 `/tabbitban <玩家> [原因]`、`/tabbitunban <玩家>`。

---

## 四、管理面板怎么用

1. 游戏内输入 `/tabbit`，弹出登录箱子界面。
2. 点「输入管理密码」→ 界面关闭 → 在聊天栏输入密码（不会广播，输入 `cancel` 取消）。
3. 登录成功后自动进入主菜单：

| 槽位 | 功能 |
|---|---|
| 在线玩家 | 玩家列表，点头颅进入单个玩家面板 |
| 服务器状态 | TPS（1/5/15 分钟）、内存、在线人数、每个玩家延迟与违规分 |
| 检测项 | 聊天栏列出全部检测及开关状态 |
| 封禁列表 | 查看并点击解封 |
| 重载配置 | 从 `config.yml` 重新载入 |
| 经济状态 | 显示当前经济提供者与是否可用 |
| 当前会话 | 提示再次输入 `/tabbit` 退出 |

单个玩家面板：传送到该玩家、拉玩家过来、查看背包、经济操作、执行命令、封禁（1 小时 / 1 天 / 7 天 / 30 天 / 永久）、踢出、治疗、清空背包。

背包镜像界面里可以自由拖动物品（包括护甲、副手），关闭界面时自动写回目标玩家；鼠标上拿着的物品也会在关闭时放回，不会丢。

---

## 五、经济插件

按以下顺序自动探测，装哪个用哪个：

1. **Vault** + 任意 Vault 经济实现（EssentialsX、CMI、PlayerPoints 等绝大多数经济插件）
2. **EssentialsX** 自带 Economy API
3. 都没有 → `economy=internal`，面板里点加减金币会提示未安装，不会报错

`softdepend: [Vault, Essentials, CMI, PlayerPoints]`，可以放心和经济插件一起加载，加载顺序不影响。

---

## 六、配置要点

`plugins/TabbitAntiCheat/config.yml`：

```yaml
gui:
  enabled: true
  password: "admin123"     # 只能在这里改
  session-minutes: 30
  max-attempts: 3          # 连续输错几次锁定
  lock-seconds: 60
  economy:
    amounts: ["100", "1000", "10000", "100000"]
  command-presets:
    - "gamemode survival %player%"
    - "heal %player%"
    # %player% 会替换成目标玩家名
```

改完执行 `/tabbit reload`。

密码也可以写成哈希：`password: "sha256:<64位hex>"`，游戏内无法反推。

---

## 七、权限

| 权限 | 说明 | 默认 |
|---|---|---|
| `tabbitac.admin` | 全部指令与面板 | op |
| `tabbitac.gui` | 打开面板 | op |
| `tabbitac.ban` | 封禁/解封 | op |
| `tabbitac.economy` | 面板内经济操作 | op |
| `tabbitac.alerts` | 接收告警 | op |
| `tabbitac.bypass` | 跳过所有检测 | false |

---

## 八、验证情况（如实说明）

已验证：

- Maven 编译 0 error，产物名精确为 `TabbitAntiCheat-1.0.1.jar`
- 在真实 Paper 1.21.11（build 132）启动：插件正常 enable，`19/19 checks active`，关服正常 disable，无异常堆栈
- `bans.yml` 持久化：重启后正确读回 3 条封禁记录
- 通过 RCON 实测：`info`、`status`、`checks`、`help`、`ban`（30 / 2h / perm 三种时长解析正确）、`banlist`、`unban`、`toggle`、`set`、`reload`、`log`、`economy`（无经济插件时安全失败）

未验证 / 需要注意：

- **GUI 未用真实游戏客户端点击测试**（构建环境没有可用的客户端）。菜单结构、槽位映射、登录流程均按 Bukkit/Paper API 编写并做过静态检查，但首次上线仍建议在测试服点一遍
- 检测模块已在服务端加载运行，但没有用真实作弊客户端做过对抗测试，阈值可能需要按你的服务器情况微调
- 仓库内源码仍是 1.0.0，与 1.0.1 的 jar 不完全一致
