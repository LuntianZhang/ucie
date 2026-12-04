# TxD2CPointTest 发送端发起的点测

发起侧的 TX 用本端 PatternWriter 发训练字，远端 RX 用 PatternReader 比较。数据图样走主带，开始、清计数、查询和结束报文走旁带。[Requester](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CPointTest.scala#L28) · [Responder](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CPointTest.scala#L221)

| 步骤 | 发起端 | 响应端 |
| --- | --- | --- |
| START | 发图样配置与误差门槛。 | 记录设置，回 START。 |
| CLEAR ERROR | 等应答后启动 writer，发一个预定长度的图样。 | 收到请求时启动 reader，回清计数响应。 |
| RESULTS | 训练字发送完后查询结果。 | 停止 reader，把聚合或逐 lane 通过位装入旁带响应。 |
| END | 确认结束，输出 `done`。 | 回复确认并释放 reader。 |

[发图样](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CPointTest.scala#L70) · [查询结果](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CPointTest.scala#L168) · [停止比较与回包](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CPointTest.scala#L343) · [释放 reader](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CPointTest.scala#L370)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CPointTest.scala)
