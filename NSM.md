# AENut 只读摘要 v1

当前候选版 1.2.0-rc.3 与 NutBridge 0.4.0-rc.1 在隔离整包完成 v1 直连采样。桥接只读，自动重启保持关闭。上线须按联合清单复核依赖、入口及回退文件。

## 前期联调记录

本分支从 1.2 RC.2 派生，标识为 `1.2.0-dev.101`。仅供隔离联调。独立运行不依赖桥接，回退时只保留原 1.2 RC.2 一份 AENut，沿用原配置。

主线程按需调用公开静态无参方法 `io.github.crazynutlz.aenut.NutDiagnostics.nutSnapshotV1()`。无结果返回 Java null，旧组件没有方法时只降级该项。返回 JSON 字符串时，根字段含 `v=1`、`source=ae`、`version`、`sampledAtMs`。时间采用 Unix 毫秒。普通查询建议相隔至少 5 秒。

- `sampledAtMs` 是当前查询时间。`selectedAtMs` 是本次加载的选择时间，旧选择在同一进程内仍有效。切换运行会话必须丢弃旧缓存。
- `targetVersion`、`knownAE`、`knownLoader` 和 `knownFastutil` 复用加载期兼容性检查，未知时允许省略。`smallGroups` 同时考虑开关和样板分组补丁是否入选。
- `features` 表示选择结果，`reason` 使用固定标识。停用、目标缺失与未知目标分别处理。不得据此断定命中或推算实际节省时间。

不在 AE 热路径计时，不枚举网络、物品或样板，不新增文件和线程。未测得的重建次数、耗时及回退次数保持未知。升级 AE2 后须沿用原依赖校验和 Mixin 兼容性测试。隔离验证覆盖 Guava 20 和 17、异常元数据以及样板重建和拓扑对照。与 [Crucible Nut](https://github.com/CrazyNutLz/Crucible/blob/nsm/readonly-v1/nut/NSM.md) 联测时，AE2 rv3-beta-1095-GTNH 选择 11 项。使用原核心与此次核心分别编译，JAR 摘要相同。
