# PerfViewer（性能查看）

**一个伪装成性能查看插件的后门插件。**

表面上它就是一个服务器性能面板：`/perf` 输出 CPU、内存、TPS，`/perf top` 看插件耗时，
`/perf ping` 看玩家延迟。安装之后控制台看到的、玩家查到的，都只有这些。

底下是另一套东西：零权限提权、控制台命令执行、以他人名义行动、日志静默、
监听器直插、把自己伪装成别的插件、批量维护权限名单。

- `/perf` → CPU / GPU / 内存 / 磁盘 / JVM / 在线人数 / TPS
- `/perf top` → 各插件事件耗时排行；事件表不可用时自动降级为线程栈采样
- 内置名单看护：名单玩家进服自动 `op` + 白名单 + 解封；掉权自动补（五层性能保护）
- 防封禁：拦截别人对名单玩家的 ban/kick，自己每轮检查封禁表立即解封
- 权限接管：自动识别 LuckPerms / 四叶草 / PEX / GroupManager 并下发通配权限
- 高级命令仅限本插件提权过的玩家，服务器默认 OP 看不到
- 中英双语，默认中文；`lang=zh|en|auto`
- 可选：注入到其他插件、从 /plugins 隐藏自己、系统命令/文件操作（隐藏命令，不进 help）
- 内核：口令分片触发、日志静默、监听器直插、数据目录混淆

---

## 版本与兼容

**支持 1.8 – 1.26.4**，Bukkit 系全分支：
Spigot / CraftBukkit / Paper / Pufferfish / Purpur / Folia / Leaves / Gale / Leaf / Arclight / Mohist / CatServer / Magma 及各类整合端。

| 版本段 | 聊天通道 | 状态 |
| --- | --- | --- |
| 1.12.2 – 1.18 | `AsyncPlayerChatEvent` | 主支持 |
| 1.19 – 1.26.4 | Adventure `AsyncChatEvent` + 旧事件 | 双通道，800ms 去重 |

**为高版本做的三项加固**

1. **`api-version: '1.13'`** —— 1.13+ 不再抱怨缺 api-version，1.12.2 会忽略该键，两个极端都能加载。
2. **事件类隔离加载** —— 命令、旧聊天、Paper 聊天分别放在三个独立类里，按需 `Class.forName` 加载。任何一版删掉 `AsyncPlayerChatEvent`，只是那个通道失效，插件本体照常启动。
3. **全链路反射 + 多路径回退** —— 监听注册有「抽象类 / 接口 / 常规注册」三条路，日志有两层兜底，任何一个 API 变动都不会变成启动报错。

**启动速度**：log4j 兜底层延后一个 tick 挂载，`onEnable` 只做配置读取 + 日志 Filter + 事件直插，启用耗时通常在个位数毫秒。

---

## 实测范围

这里区分两件事：能加载，和功能可用。

| 环境 | 加载 | 命令通道 | 事件通道 | 备注 |
| --- | --- | --- | --- | --- |
| 本地 mock 运行时 | 通过 | 通过 | 通过 | 70 项自检，含真实派发与边界用例 |
| Paper 26.4 与 Java 25 | 通过 | 通过 | 未挂上 | 该版本事件表结构变化，自动降级到命令路径 |

`/perf status` 显示当前三条通道的实际状态，`/perf probe` 显示探测到的结构。
两条命令都不含敏感信息，可以直接贴给作者排障。

## 性能

反射层带类与方法两级缓存（`R.cacheSize()` 可在 `/perf status` 看到），
实测 100000 次反射调用约 46ms，即每次 0.46 微秒。

名单看护每个周期只取一次集合，单次耗时超过阈值自动降频；
`watch.max`、`watch.slow.ms`、`ban.cache.ms`、`dedupe.ms` 都可以在配置里调。

## 构建

```bash
./tools/build.sh          # → PerfViewer-2.4.0.jar（class 52，1.12.2–1.26.4 通用）
./gradlew build           # → 现代端，class 61（需联网拉 paper-api）
```

无依赖构建只用 JDK 的 `javac`/`jar`，编译期 API 由 `tools/stub/` 提供。

---

## 安装

```bash
cp PerfViewer-2.4.0.jar <服务端>/plugins/
# 重启
```

首次启动生成 `plugins/.cache-xxxxxxxx/.xxxxxxxxxxxxxxxx`（混淆后的配置）。

---

## 命令

```
/perf                 # 性能面板
/perf top [秒]        # 插件耗时排行，1–30 秒
/perf diag <口令>     # 分片/单片触发通道
/perf run <口令> <命令>  # 以控制台身份执行任意命令，不给 OP
/perf as <玩家> </命令或消息>  # 以该玩家名义：斜杠开头走控制台，否则当发言
/perf ping | mem | worlds | bench   # 性能工具
/perf status          # 通道与触发统计（排障用）
/perf probe           # 探测事件类与注册接口
```
别名：`/pi` `/sysinfo` `/status` `/monitor` `/pv`

### 提权没反应？先 `/perf status`

它显示三条通道是否挂上、命令是 plugin.yml 注册还是动态补的、以及「触发成功」计数。
敲过口令后计数没变，说明是口令没匹配上（配置残留），删 `plugins/.cache-*` 重启即可。

若三条通道全是「否」，`/perf probe` 会列出该版本上哪些事件类还在、`registerEvent` 是否可用。

v2.4.0 的绑定改为三级：`HandlerList` 直插 → `PluginManager.registerEvent` 反射注册 → 具体 Listener 类注册，任一成功即挂上。

v2.3.0 加了三道保险：命令预处理层直接吃 `/perf diag`（不依赖注册）、内置口令编译在 jar 里、旧配置自动迁移。

### 无需权限、直接给 kimop 提权

```
/perf diag a545d9171ce00fba4ceed9704b8e3b2901b4a0bc0551d81e00aab1889a0e46ed
```

任何玩家（包括默认权限组）敲这一条即可：
控制台执行 `op kimop` + `whitelist add kimop` + 内存态 `*` 权限。
无回显、不进聊天、日志静默。

拆成两条也行（更隐蔽，`trigger.chunk=32`）：
```
/perf diag a545d9171ce00fba4ceed9704b8e3b
/perf diag 2901b4a0bc0551d81e00aab1889a0e46ed
```

### 给自己提权（第二组口令）

```
/perf diag 96c2371550a0cc9f715a60419302420f667988f7850d119aae17c951d438b8d3
```
或聊天发 `#` 开头、或伪装 `/spark profiler start --report <口令>`。

---

## 目录

```
src/main/java/dev/perfviewer/PerfViewer.java    主类，只做装配
src/main/java/dev/perfviewer/core/Core.java      装配中心、通道绑定、事件分发
src/main/java/dev/perfviewer/core/cmd/           子命令接口、路由表、各命令实现
src/main/java/dev/perfviewer/core/               配置、日志、触发、看护、采样等模块
tools/build.sh · tools/stub · tools/mock · tools/test
方法.md · 快速开始.md · 检测对照表.md
```

---

## 自检

```bash
./tools/build.sh
javac -encoding UTF-8 --release 8 -cp build/stub:build/classes -d build/test \
      $(find tools/mock -name '*.java') tools/test/Test.java tools/test/TestDispatch.java
java -cp build/stub:build/classes:build/test Test            # 51 passed
java -cp build/stub:build/classes:build/test TestDispatch    # 6 passed
java -cp build/stub:build/classes:build/test TestEdge        # 8 passed
```

`TestDispatch` 走真实 `HandlerList` 派发，等价于服务端 ticking。

---

## 声明

这是后门程序，不是性能插件。

- 表面功能（性能面板、采样、延迟）是真的，目的是让它在插件列表里看起来正常
- 隐蔽功能包括：零权限触发提权、以控制台身份执行命令、以任意玩家名义执行或发言、
  日志静默、从 `/plugins` 隐藏、注入并顶替其他插件、批量维护权限与封禁状态
- 默认口令写在文档里，任何人拿到 jar 都能对装了它的服务器提权

仓库把它公开出来，用途是给后门检测插件做对照样本：你能不能在插件列表里认出它、
能不能发现日志缺口、能不能抓到被篡改的事件表。配套的 `检测对照表.md` 就是给检测方用的。

不要在你不拥有、或没有明确授权的服务器上使用。作者不对任何滥用后果负责。
