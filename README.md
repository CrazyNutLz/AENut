# AENut

独立的服务端 AE2 补丁。配套 [Crucible Nut](https://github.com/CrazyNutLz/Crucible) 和 [GTNut](https://github.com/CrazyNutLz/GTNut)。不分发原始 MOD、游戏文件、存档或运行日志。

## 1.3.0-dev.3

[原生清单、单优先级端口与回归结果](验证1.3-dev.md) · [Crucible Nut 1.9 开发](https://github.com/CrazyNutLz/Crucible/tree/nut/core-1.9)

仅供隔离研究。两条新路径均默认关闭。dev.2、dev.3 只做了离线验证。试运行仍使用下方的 1.2 RC.2 配套组合。

## 1.2.0-rc.2

[小组样板处理、结果与限制](验证1.2-RC2.md) · [Crucible Nut 1.8 RC.2 联合验证](https://github.com/CrazyNutLz/Crucible/blob/nut/rc-1.8.0-2/nut/rc18/验证记录-RC2.md) · [GTNut 1.3 RC.1](https://github.com/CrazyNutLz/GTNut/tree/joint/1.8-rc2)

新增可选的 `-Daenut.smallGroups=true`，减少小组样板重建的散列表开销。原生宽组可能变慢。合成测试中网络首次供电与端口调度的次序会影响第一批搬运时刻，详见联合记录。

## 1.2.0-rc.1

[适用范围、逐项关闭和对照](验证1.2.md) · [Crucible Nut 1.8 联合验证](https://github.com/CrazyNutLz/Crucible/blob/nut/rc-1.8.0-1/nut/rc18/验证记录.md) · [GTNut 1.3](https://github.com/CrazyNutLz/GTNut/tree/rc/1.3.0-1)

加快原生记录合并、部分重复网络快照与多网端口处理。重建时减少单输出列表的拷贝。每次通知仍需同步处理，合网、插拔与跨维度加载仍可能出现长刻。小表和部分单网负载有回退，使用前请看对照和停用方式。

## 1.1.0-rc.1

与 [Crucible Nut 1.7 RC.1](https://github.com/CrazyNutLz/Crucible/tree/nut/rc-1.7.0-1/nut/rc17) 和 [GTNut 1.2 RC.1](https://github.com/CrazyNutLz/GTNut/tree/rc/1.2.0-1) 联测。保留原端口优化及已核验的 AE2 rv3-beta-1095-GTNH、UniMixins 0.3.1、fastutil 8.5.18 整包摘要和 Java 21 门禁。新增两项启动选择，仍由原线程同步执行。

- NetworkSnapshotMixin 只简化单网络、无过滤、原生库存的即时快照。4096 项回放的中位耗时 1.364 → 0.714 ms。
- PatternGroupsMixin 推迟对单个原生样板分组的集合分配。768 个样板、576 组重建为 0.412 → 0.267 ms。上游的网络失效、样板广播及重建次数均不变。
- 停服时放置空文件 `config/aenut-disable-network.flag` 或 `config/aenut-disable-patterns.flag` 分别停用，原端口使用 `config/aenut-disable-port.flag`。主停用标记依然有效。客户端不安装。
- 256 个无人私维的一对固定工业进程中，普通刻平均 56.414 → 53.832 ms，降低 4.58%。保存刻最大值和峰值内存更高。AE 首批相差一刻，电量、物品和速度另行核对。只代表三项一起切换的合成结果。 **仅建议在通过现场预检、有同一停服时点的恢复方案后小范围试用。完整退回旧组合会重现 TST 空槽异常，性能问题优先只关闭新优化。**

[风险、上游和单项验证](验证1.1.md) · [联合验证及首批时序差异](https://github.com/CrazyNutLz/Crucible/blob/nut/rc-1.7.0-1/nut/rc17/验证记录.md)

## 上一版 1.0.0-rc.2

以下数据、启动选择和结果针对 1.6 旧组合。

**仅建议在完成现场预检并准备可恢复的停服副本后小范围试用。** 混合待机组持续段普通 MSPT 降低 2.31%，全供料正反序合并增加 2.88%，固定三核降低 0.47%。结果针对三项联更，不能归为单项收益。 详见[联合验证](验证说明.md)。

针对 ME IO 端口从网络填入存储元件时的优先级枚举。限定为一个原生网络、已识别的原生物品列表及其忽略合成标记的原生包装。原逻辑为每项构造路径并排序。在这样的扁平结构上，每条路径只有一个整数。按相同顺序对优先级桶排序后顺序收集快照，以引用身份去重，保留端口自身第二次按值去重以及所有后续 IO。没有跨刻缓存、异步访问或修改库存实现。

跨网、嵌套、流体、未知包装、未知处理器、非升序或其他不符合条件的请求走 AE 原实现。保留 AE 的权限、模拟、真实提取与插入、余量退回、能量结算、堵塞与休眠逻辑。没有新增方块、物品、世界数据或网络通道。原版客户端不需要安装 AENut。

| 条件 | 已核验的目标 |
|---|---|
| 服务端 | Java 21，GTNH，联合验证使用 Crucible Nut 1.6 RC.1 |
| AE2 | rv3-beta-1095-GTNH |
| UniMixins | 0.3.1 |
| fastutil | 8.5.18 |

运行时校验三个依赖的完整文件 SHA-256。RC.2 同时要求引用集合、哈希工具和原哨兵类的资源指向同一份 fastutil JAR。分散到多个 JAR 或重新打包时停用。版本字符串相同也可能因文件变化停用。成功时启动输出含 `knownAE=true knownLoader=true knownFastutil=true` 和 `WrappedListMixin, PriorityViewMixin, PortMixin`。这说明选择了注入项，不能证明特定网络已命中。兼容性、试验结果与剩余风险见[验证说明](验证说明.md)。

### 停用和更新

- 仅在受控停服维护时在服务端加载一个 AENut JAR。默认针对已识别组合启用。下次启动前放置空文件 `config/aenut-disable-port.flag` 可关闭 IO 优化，`config/aenut-disable.flag` 可关闭整个补丁。也可使用 JVM 属性 `-Daenut.port=false` 或 `-Daenut.enabled=false`。受限启动脚本使用空文件，不追加 JVM 选项。
- 更新整合包前停服、备份、移除补丁。在隔离副本中分别比较三个依赖。差异报告只提示需要审查的类。整包中其他转换器即便没有改变这些原件，也可能改变待注入方法。检查生命周期、调用点数量、优先级、过滤及去重语义，执行真实变换、联合测试、停服读档和回退后再发布。不要只改白名单。
- 移除带 FML 身份的服务端补丁可能出现缺少该 MOD 的提示。若出现缺失物品、方块、注册项、玩家数据或能量异常，停止加载并使用已验证的停服回退点，切勿自动确认。

## 隔离开发

使用 Python 3.11+、JDK 21、已备妥的开发整合包和经校验的核心。命令中的路径为占位符。先确保工作树、缓存和临时目录都位于独立开发区。

```text
python -B build.py --kit KIT --core CORE.jar
python -B test.py --kit KIT --core CORE.jar
python -B tools/review_update.py ae OLD_AE.jar NEW_AE.jar
python -B tools/review_update.py loader OLD_UNI.jar NEW_UNI.jar
python -B tools/review_update.py fastutil OLD_FASTUTIL.jar NEW_FASTUTIL.jar
```

构建只读取指定依赖，输出在 `build/`。差分测试使用隔离进程及临时投影，均不进入分发 JAR。整包测试源码在 `src/test/industrial`，需配套 GTNut 和 Crucible 测试工具，严禁在运营实例运行。
