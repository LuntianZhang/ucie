# MBInitSM 主带初始化

Requester 发起本端的测试，Responder 响应对端请求。两者用各自的 ready 同步阶段。`fsmCtrl.done` 要求双方都结束，`fsmCtrl.error` 汇总双方及参数一致性错误。[模块与握手](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L39)

| 阶段 | 当前 RTL 的动作 |
| --- | --- |
| PARAM | 分别保存对端请求与响应，按字段计算共同配置，再比较对端回复和本端计算值。 |
| CAL | 等本端校准完成并交换 Done。当前 CAL 直接进入 REPAIRVAL，源码中还保留 REPAIRCLK 的实现。 |
| REPAIRVAL | 传输 valid 图样，查询接收端比较结果。 |
| REVERSALMB | 用逐 lane ID 检查方向，必要时设置本端 TX 翻转标志。 |
| REPAIRMB | 点测得到 lane 通过情况，决定保持宽度或留下可用子组，并交换 lane 编码。 |

[参数计算](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L110) · [一致性](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L138) · [CAL](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L540) · [Valid 测试](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L631) · [方向测试](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L706) · [宽度测试](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L803)

`localFunctionalLanes` 给本端 TX 使用，`remoteFunctionalLanes` 描述对端 TX，也就是本端 RX 应收到的数据 lane。任一端声明 x8 时，宽度判断切换至 x8 解释。Responder 收到对端应用的编码后会通知本端 RX 映射更新。[x8 选择](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L155) · [TX lane 组](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L396) · [RX lane 组](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L1091)

若卡在 CAL，先看 Requester 的 `mbInitCalDoneReg`。它收到 `mbInitCalDone` 后才发送 CAL Done。当前顶层经 LTSM 将该信号接到 `PhyLaneTrainer.mbInit.selfCalDone`，该输出固定为低。[校准请求条件](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L540) · [PhyLaneTrainer](../PhyLaneTrainer.scala-rtldoc.md)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala)
