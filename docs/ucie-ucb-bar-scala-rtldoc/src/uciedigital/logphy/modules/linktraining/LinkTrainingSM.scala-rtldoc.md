# LinkTrainingSM 物理链路训练总状态机

LTSM 用 `ltState` 报告物理训练的大阶段，用 `currentState` 进一步区分 MBINIT 和 MBTRAIN 的子状态。RDI 状态由 RDI 控制器维护。LINKINIT 是两套状态机交接的位置。[状态接口](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L16) · [LINKINIT 交接](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1498)

| 阶段 | 主要动作与条件 |
| --- | --- |
| [RESET](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1311) | 监听旁带 RAW 图样。启动可以来自软件、RDI 的 NOP→Active 或对端图样。退出还要求供电良好、PLL 锁定且最短等待完成。 |
| [SBINIT](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1347) | 旁带交换 Out of Reset 和 Done 后进入 MBINIT。 |
| [MBINIT](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1362) | 连接初始化控制和点测，保存可用 lane 编码，完成后启动 MBTRAIN。 |
| [MBTRAIN](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1412) | 连接四类测试。达到 `sTOLINKINIT` 时复位扰码及解扰序列，达到 `sTOPHYRETRAIN` 时转入 PHYRETRAIN。 |
| [LINKINIT](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1498) | 用 `doRdiBringup` 协调 RDI 建链，等待 RDI Active。 |
| [ACTIVE](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1511) | 开启业务主带并监视重训请求。 |

## 共享资源和错误处理

当前阶段的 requester 和 responder 与 TrainError 客户端共享旁带。初始化与 D2C 测试还按占用信号共用一对图样 reader/writer，验证层断言检查单一占用。训练得到的本端 TX、对端 TX 功能范围分别保存，供数据 lane 使能和顶层 lane map 使用。[旁带仲裁](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1296) · [图样资源](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L742) · [lane 编码](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L730)

重训编码有 TXSELFCAL、REPAIR 和 SPEEDIDLE。组合表按 SPEEDIDLE、REPAIR、TXSELFCAL 的顺序解决双方请求的冲突。交换完成后，经 `goToState` 返回 MBTRAIN 的对应子状态。[编码与选择](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1000) · [重训状态](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1532)

计时按代码中的 800 MHz 换算。常规训练超时为 8 ms，RESET 等待为其一半，开启 `sim` 将训练超时设为 50 µs。本端训练错误等待 TrainError 响应或超时，对端请求也能触发 TRAINERROR。回到 RESET 时按会话预算决定要不要再试。本地启动的会话耗尽额度时，上报 `fatalTrainingError` 并请求 RDI 进入 LinkError。[计数器](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L123) · [错误进入](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1177) · [重试](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1194) · [错误退出](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L1555)

## 子模块入口

- [SBInit](SBInit.scala-rtldoc.md)、[MBInitSM](MBInitSM.scala-rtldoc.md)、[MBTrainSM](MBTrainSM.scala-rtldoc.md)
- [TxD2CPointTest](TxD2CPointTest.scala-rtldoc.md)、[RxD2CPointTest](RxD2CPointTest.scala-rtldoc.md)、[TxD2CEyeWidthSweep](TxD2CEyeWidthSweep.scala-rtldoc.md)、[RxD2CEyeWidthSweep](RxD2CEyeWidthSweep.scala-rtldoc.md)
- [PhyRetrainSidebandHandshake](PhyRetrainSidebandHandshake.scala-rtldoc.md)、[TrainError](TrainError.scala-rtldoc.md)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala)
