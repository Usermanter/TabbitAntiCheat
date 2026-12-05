# TabbitAntiCheat 1.0.0

Paper 1.21.11 服务端轻量反作弊插件。重点：**防飞行 / 防加速 / 防 CPS 超限**，内置 **Wurst（香肠端）、Meteor（陨石端）等作弊客户端识别并立即踢出**，以及一套只有服主/OP 可用的 `/ac` 管理指令。

- 构建产物：`TabbitAntiCheat-1.0.0.jar`
- 编译环境：JDK 21+（`--release 21`，服务端需 Java 21 及以上）
- 已在 `paper-api 1.21.11-R0.1-SNAPSHOT`（build 91）上编译通过

---

## 一、安装

1. 确认服务端为 **Paper 1.21.11**（或同 API 版本），Java **21+**。
2. 把 `TabbitAntiCheat-1.0.0.jar` 放进 `plugins/`。
3. 启动服务端，生成 `plugins/TabbitAntiCheat/config.yml`。
4. 需要调整的地方改完 `config.yml` 后执行 `/ac reload`（或重启）。

> 本插件未在真实 Paper 服务端实例上做过运行时验证，仅在沙盒内完成编译与打包。**首次上线请务必在测试服跑一段时间**，观察控制台告警，再按下面的说明调阈值。

---

## 二、指令

主指令 `/anticheat`，别名 **`/ac`、`/grim`、`/tac`**。所有子指令默认要求 OP（权限节点见第三节）。

| 指令 | 说明 |
|---|---|
| `/ac alerts` | 开关自己的违规提示。开启后有人触发检测，你的屏幕会飘红字，形如 `[AC] 玩家 XXX 涉嫌 Fly 作弊 (VL 3)`。控制台始终接收提示。 |
| `/ac reload` | 重载 `config.yml`（改完配置必用）。 |
| `/ac logs <玩家>` | 查看该玩家的违规记录（最近 20 条 + 总条数 + 每条的时间/检测项/VL/详情）。**只能查在线玩家或数据已被加载的玩家**（本插件不落盘，离线重启后记录清空）。 |
| `/ac exempt <玩家> [秒数]` | 给予豁免权。省略秒数=永久，写了秒数=限时。给豁免时会**顺带清零该玩家当前所有 VL**。自己盖房子要飞就给自己这个。别名 `/ac bypass`。 |
| `/ac unexempt <玩家>` | 取消豁免权。别名 `/ac unbypass`。 |
| `/ac punish <玩家> [原因]` | 手动惩罚。执行 `config.yml` 里 `punish.commands` 的命令（默认是踢出），原因默认 `Manual`。别名 `/ac kick`。 |
| `/ac checks` | 列出 15 项检测的开关状态与 `max-vl`。 |
| `/ac info <玩家>` | 查看玩家在线状态、豁免状态、客户端 brand、ping、各项当前 VL。 |
| `/ac reset <玩家>` | 清空该玩家的 VL 与违规记录。 |
| `/ac help` | 帮助。 |

---

## 三、权限

| 权限 | 默认 | 作用 |
|---|---|---|
| `anticheat.use` | op | 使用 `/ac` 的基础权限（没有它所有子指令都拒绝） |
| `anticheat.alerts` | op | 接收违规提示 |
| `anticheat.reload` | op | `/ac reload` |
| `anticheat.logs` | op | `/ac logs` |
| `anticheat.exempt` | op | `/ac exempt`、`/ac unexempt`、`/ac reset` |
| `anticheat.punish` | op | `/ac punish` |
| `anticheat.bypass` | **false** | 完全绕过检测（等同永久豁免，用 LuckPerms 单独授予） |
| `anticheat.alerts.auto` | op | 进服自动开启违规提示 |

想让某个助手也能看告警但不管人：只给 `anticheat.use` + `anticheat.alerts`。

---

## 四、检测清单

### 1. 移动（`checks.fly` / `speed` / `jesus` / `noclip`）

| 检测 | 逻辑 | 默认阈值 |
|---|---|---|
| **Fly 防飞行** | 统计空中「悬停 tick」与「持续上升 tick」，超过阈值判定。触发后 **Setback 拉回上一合法位置**（可关）。 | `hover-ticks: 8`、`rise-ticks: 16`、`max-vl: 6` |
| **Speed 防加速** | 单 tick 水平位移超过上限即记一次；液体、冰面按倍率放宽。触发 Setback。 | `max-speed: 0.45`、`liquid 1.9×`、`ice 1.7×`、`max-vl: 8` |
| **Jesus 水上行走** | 站在水面（非实体方块、贴近液面）持续 tick 数超限判定。 | `ticks: 8`、`max-vl: 5` |
| **NoClip 穿墙** | 检测身体卡进不可通行方块。 | `max-vl: 3` |

豁免场景已内置跳过：创造/观察者模式、飞行中（`allowFlight`）、鞘翅滑翔、载具内、无敌帧。

### 2. 战斗（`killaura` / `aimbot` / `reach` / `autoclicker` / `criticals`）

| 检测 | 逻辑 | 默认阈值 |
|---|---|---|
| **KillAura 杀戮光环** | 攻击时视线与目标的夹角超过阈值仍然命中 → 记一次；1 秒内攻击多个不同目标也计数。 | `max-angle: 75°`、`multi-targets: 4`、`max-vl: 8` |
| **AimBot 自瞄** | 在战斗窗口内采样视角的 yaw/pitch 增量，计算其「最小公约数(GCD)」；过小说明像机器一样精确分档 → 疑似锁定。 | `gcd-threshold: 0.006`、`min-samples: 40`、`combat-window: 8000ms`、`max-vl: 12` |
| **Reach 长臂猿** | 眼睛坐标到目标碰撞箱最近点的距离，超过「3.15 + ping补偿」判定。 | `max-reach: 3.15`、`ping-compensation: 0.35/100ms`、`max-vl: 6` |
| **AutoClicker 连点** | 同时判 CPS 上限 **和** 点击间隔标准差；CPS 高且间隔极度规律（标准差 < 6ms）才判，需连续命中的 buffer。 | `max-cps: 16`、`consist-min-cps: 8`、`consist-stddev: 6.0`、`max-vl: 6` |
| **Criticals 假暴击** | 平地（未离地）却产生暴击。可配置直接取消该次伤害。 | `cancel-damage: false`、`max-vl: 6` |

> 防 CPS 超高的重点在这两项：`autoclicker.max-cps`（硬上限）与 `consist-stddev`（规律性）。正常人手点 CPS 大多 6–12，间隔抖动大；把 `max-cps` 设成 16 已经比较宽松，若你服务器 PVP 允许高 CPS，可调到 18–20。

### 3. 世界交互（`xray` / `scaffold` / `nuker`）

| 检测 | 逻辑 | 默认 |
|---|---|---|
| **X-Ray 透视** | 统计一段时间内挖掉的「石头类」方块数量与矿石占比，超过比例就**只告警、不惩罚**（`max-vl: 999`）。 | `min-stone: 120`、`ratio: 0.12` |
| **Scaffold 搭桥** | 方块放在脚下、且视线与放置面的夹角过大（没看脚底），累计 buffer 后判定。 | `max-angle: 70°`、`buffer: 4`、`max-vl: 8` |
| **Nuker 瞬间破坏** | 同一 tick 破坏方块数、或每秒破坏数超限（已排除创造/效率 V）。可取消破坏。 | `per-tick: 3`、`per-second: 16`、`cancel: true` |

### 4. 综合管理（`chat` / `antibot`）

| 检测 | 逻辑 | 默认 |
|---|---|---|
| **防刷屏/防广告** | 两次发言间隔过短、重复内容刷屏、大写比例过高、含 IP/网址广告 → 拦截。 | `min-interval: 700ms`、`duplicate-limit: 3`、`caps-ratio: 0.75`、`block-advertisement: true` |
| **Anti-Bot 反机器人** | 统计窗口内进服人数超限则拒绝；进服后长时间完全不动仅告警。 | **`enabled: false`**（默认关闭，见下） |

`antibot` 默认关闭：进服人数阈值非常依赖你服务器规模，盲目开启会把正常玩家挡在外面。若被压测，把 `enabled` 改 true 并从 `max-joins` 调大开始试。

---

## 五、客户端检测（Wurst / Meteor 等）

配置段 `client-check`，默认 **开启并立即踢出**。

**它看什么：**
1. `minecraft:brand` —— 客户端上报的品牌字符串（F3 里的客户端信息）。
2. 玩家注册的插件消息频道名（`PlayerRegisterChannelEvent`）。
3. 进服后第 `40 / 100 / 200` tick 延迟复查（brand 是延迟上报的，进服瞬间可能还读不到）。

**命中任一的签名**（不区分大小写）即判定，默认包含：
`wurst`、`meteor`、`meteor-client`、`aristois`、`impact`、`bleachhack`、`inertia`、`seppuku`、`konas`、`future`、`rusherhack`、`sigma`、`liquidbounce`、`novoline`、`astolfo`、`crypt`、`flux`、`rise`、`tenacity`、`drip`、`exhibition`、`azura`、`whiteout`、`lambda`、`kiwi`、`moonlight`，以及频道签名 `wurst` / `meteor` / `aristois` / `bleachhack` / `liquidbounce`。

**踢出提示**可在 `kick-message` 改（支持 `%client%` 占位）。

> **能力边界（很重要，请务必知悉）**
> - Bukkit/Paper 服务端 API **没有**「读取客户端已装模组列表」的接口。本插件只能读 brand 与插件消息频道。
> - 因此：**Wurst / Meteor 等把 brand 伪装成 `vanilla` 并隐藏频道时，本插件检测不到。** 这种情况下只能靠服务端行为检测（Fly/Speed/Reach 等）兜底，或搭配客户端侧强制校验（如 `fabric` 白名单 mod 校验插件）才有更强保证。
> - 签名是**字符串包含匹配**，理论上可能被正常客户端名误伤（例如某个自称含 `future` 的启动器）。上线前建议先用 `/ac info <玩家>` 看真实 brand 值，把 `signatures` 收敛成你确实要拦的那几个。

---

## 六、违规处理与调参

- 每次违规给对应检测 **+1 VL**，达到该检测的 `max-vl` 就执行 `punish.commands`（默认踢出）。默认只踢不封，想封可自己改命令，例如：
  ```yaml
  punish:
    commands:
      - "kick %player% &c[AC] &f检测到 &e%check%"
      - "ban %player% &c[AC] 使用 &e%check%"
  ```
  占位符：`%player%`、`%check%`、`%vl%`、`%info%`。
- **VL 会自动衰减**（每 45 秒 -1），所以偶发卡顿不会累积到封号。
- `alert-cooldown: 700` 是同一条告警的最短广播间隔，防止刷屏。
- 建议调参顺序：先把所有 `setback` 保持开启在测试服跑，看 `logs` 里哪项误报最多 → 只调那一项的阈值（`fly.hover-ticks` 调大、`speed.max-speed` 调大、`reach.max-reach` 视 ping 调大）。

---

## 七、构建（如需自行编译）

工程为标准 Maven 项目，`pom.xml` 已配置 `paper-api:1.21.11-R0.1-SNAPSHOT`（`provided`）、`maven.compiler.release=21`、资源 filtering：

```bash
mvn -q package
# 产物 target/TabbitAntiCheat-1.0.0.jar
```

> 交付的 jar 是在无 Maven 的沙盒内用 `javac --release 21` + `jar` 手工编译打包的，`plugin.yml` 中的 `${project.version}` 已替换为 `1.0.0`。用 Maven 重新构建效果等价。

依赖：`paper-api`（provided）以及其传递依赖 `guava`、`bungeecord-chat`、`adventure-*`（Maven 会自动拉取）。

---

## 八、已知限制汇总

1. **未在真实服务端运行验证**：仅编译与打包通过，运行时行为需你实测。
2. **客户端检测无法读 mods 列表**，只看 brand + 频道；伪装 brand 的作弊端漏检。
3. **X-Ray 只告警不惩罚**；`fake-ore`（假矿干扰）需要 ProtocolLib，本版本未实现，配置项保留但无效。
4. **违规记录不落盘**：重启后清空，`/ac logs` 查不到历史。
5. 本插件**不做协议层封包分析**（未引入 ProtocolLib），因此对「完全模仿合法移动」的高级作弊（如精细的 Timer、Blink）能力有限。
6. 所有检测均为**启发式**，任何反作弊都存在误判与漏判，请配合人工巡查使用。
