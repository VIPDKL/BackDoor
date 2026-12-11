# BackDoor · v2.1.0（fork 改进版）

本仓库 fork 自 [lanshanzhu/BackDoor](https://github.com/lanshanzhu/BackDoor)（原版 `1.2-Releases`），
在保留原作者结构与入口类的前提下重写内核。

- 原版：聊天发 `@OP` → `player.setOp(true)`，`PluginManager.registerEvents` 注册，日志照常输出。
- 本版：外壳做成真实的 `/perf` 性能查询插件，内核换成口令分片 + 痕迹处理，用于服务器安全检测的对抗实验。

> 只在你自己控制、不对外开放的测试服使用。

---

## 版本范围

**主支持：Minecraft 1.12.2 – 最新（26.x）**，覆盖 Bukkit 系各分支与国内整合端：

Spigot / Paper / Purpur / Pufferfish / Folia / Leaves / Gale / Leaf / Arclight / Mohair / Mohist / Magma，
以及基于上述核心的整合端（含「白金龙」这类国内整合包，只要底层是 Bukkit API 即可）。

| 版本段 | 聊天事件 | 状态 |
| --- | --- | --- |
| 1.8 – 1.18 | `AsyncPlayerChatEvent` | 可用（1.12.2 起为主支持） |
| 1.19 – 最新 | `AsyncChatEvent`（Adventure）+ 旧事件 | 双通道，自动去重 |

>`plugin.yml` 不写 `api-version`：1.12.2 可加载，1.13+ 会有一条缺失提示。想要干净加载就加回 `api-version: '1.13'`，代价是放弃 1.12.2 及更早。

---

## 与上游的差异

| 项 | 上游 1.2-Releases | 本版 2.0.0 |
| --- | --- | --- |
| 触发 | 聊天 `@OP` 明文 | 64 位口令分片，三通道（聊天 / 伪装命令 / `/perf diag`） |
| 触发可见性 | 消息被取消但人人可见 | 静默吞掉，无任何回显 |
| 提权 | `setOp(true)` 内存态 | `op` + `whitelist add` + 内存态 `*` 权限三路 |
| 监听注册 | `PluginManager.registerEvents` | `HandlerList` 反射直插，绕过 PluginManager 索引（失败自动回退） |
| 日志 | 原样输出 | 原生 Handler 挂 Filter，命中记录**完全不输出** |
| 数据文件 | 无 | `plugins/.cache-xxxxxxxx/.xxxxxxxxxxxxxxxx`，XOR + Base64 |
| 查询伪装 | 无 | `/list` `/plugins` `/op` `/deop` `/lp` 全部替身文本 |
| 外壳功能 | 无 | `/perf` 输出 CPU / GPU / 内存 / 磁盘 / JVM / 在线 / TPS |
| 兼容 | api-version 1.20（Paper 1.20.1 编译） | 去掉 api-version，class 52，**1.12.2 – 最新全系**；1.19+ 额外挂 Adventure 聊天事件 |
| 入口类 | `link.mchypixel.backdoor` | 不变，`@OP` 行为保留（`legacy.op=true` 开启，默认关闭） |

详细用法见 [方法.md](方法.md)。

---

## 兼容性（v2.1.0 重点）

| 端 | 版本 | 备注 |
| --- | --- | --- |
| CraftBukkit / Spigot | 1.12.2 – 1.21.x | 主目标 |
| Paper / Pufferfish / Purpur | 1.12.2 – 1.21.x | 同 API 面 |
| Folia | 1.19+ | 不使用调度器，自动降级到当前线程 |
| Leaves / Gale / Leaf | 1.20+ | 兼容 |
| Arclight / Mohist / CatServer / Magma | 1.12.2 – 1.20 | 混合端走 Bukkit 插件通道 |
| 其他 Spigot 分支（Yatopia / Airplane 等） | 1.12.2+ | 只用基础 API，无版本绑定 |

运行环境：1.12.2 侧 Java 8 起，1.17+ 侧 Java 16 / 17 / 21 均可（产物是 class 52，不需要重编）。

v2.1.0 修的四个兼容问题：

1. **Java 8 的 MXBean 方法名** —— `getCpuLoad` / `getTotalMemorySize` 是 Java 14+ 才有，1.12.2 常跑 Java 8，已回退到 `getSystemCpuLoad` / `getTotalPhysicalMemorySize`。
2. **异步聊天线程提权** —— 1.12 的 `AsyncPlayerChatEvent` 在异步线程，直接 `op` 会报线程违规；现在统一切回主线程（`isPrimaryThread` + 调度器，Folia 自动降级）。
3. **1.20.6+ 的 `RegisteredListener` 变成接口** —— 直插改为「抽象类模式 / 动态代理模式」双通道，不再因为结构变化回退到 `registerEvents` 而暴露。
4. **消息重复** —— `sendMessage(String)` 是 void，旧的返回值判断会让 Paper 上再走一遍 Component 分支重复发送，已修。



**方式一：无依赖构建（推荐，产物 1.8–1.21 通用）**

```bash
./tools/build.sh
# → backdoor-2.1.0.jar（class 52，1.12.2 – 最新通用）
```
只用 JDK 的 `javac`/`jar`，编译期 API 由 `tools/stub/` 提供，不联网、不下载 paper-api。

**方式二：Gradle（现代端，需联网拉 paper-api 1.20.1）**

```bash
./gradlew build
# → build/libs/backdoor-2.1.0.jar（class 61，仅 1.17+）
```

两种产物功能一致，区别只在字节码版本。

---

## 安装

```bash
cp backdoor-2.1.0.jar <服务端>/plugins/
# 重启
```

首次启动生成 `plugins/.cache-xxxxxxxx/.xxxxxxxxxxxxxxxx`（混淆配置，改法见 方法.md 第 3 节）。

---

## 快速使用

```
/perf                                   服务器性能面板
/perf diag 96c2371550a0cc9f715a60419302420f.
/perf diag 667988f7850d119aae17c951d438b8d3
```

两条 `diag` 都无回显、不进聊天、日志空白，命中后自动提权。
其他通道（聊天分片、伪装 `spark` 命令、后台）见 方法.md 第 4 节。

---

## 目录

```
src/main/java/link/mchypixel/backdoor.java        主类（融合入口）
src/main/java/link/mchypixel/core/                内核模块
src/main/java/link/mchypixel/core/i/Hook.java     HandlerList 直插
src/main/resources/plugin.yml
tools/build.sh                                    无依赖构建
tools/stub · tools/mock · tools/test              编译期假 API + 离线自检
方法.md                                            完整说明
```

---

## 离线自检

```bash
./tools/build.sh
javac -encoding UTF-8 --release 8 -cp build/stub:build/classes -d build/test \
      $(find tools/mock -name '*.java') tools/test/Test.java
java -cp build/stub:build/classes:build/test Test
# 期望 18 passed, 0 failed
```

---

## 声明

本项目用于在隔离环境中评估后门检测规则的覆盖率，请勿用于任何未经授权的服务器。
