# AENut

面向 GTNH 的独立服务端 AE2 Mixin 补丁。配套项目为 [Crucible Nut](https://github.com/CrazyNutLz/Crucible) 与 [GTNut](https://github.com/CrazyNutLz/GTNut)。

## 1.0 研发中

先研究 ME IO 端口、库存合并和 GT 机器通过 ME 输入仓查询物品的成本。目标版本为 AE2 rv3-beta-1095-GTNH、UniMixins 0.3.1。当前没有可用于生产的发行版。

- 只在经验证的服务端依赖组合加载补丁。更新整合包前先移除补丁，并复核目标类和实际变换结果。
- 不改变原 MOD 文件、存档、网络权限、物品优先级、模拟与实际提取次序、合成任务或能量结算。
- 使用合成网络进行隔离验证。仓库不分发游戏文件、第三方 MOD、玩家数据或运行日志。
