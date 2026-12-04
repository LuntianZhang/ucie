# PhyRetrainSidebandHandshake 双向重训协商

Requester 用旁带发送本端的重训入口编码并等回复。Responder 收到对端请求后把三位编码交给 LTSM。LTSM 依据两端的值生成解析结果，Responder 在该结果有效后发送响应。顶层 `done` 需要自身请求已被应答，并且对端请求也已回复。[双向连接](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/PhyRetrainSidebandHandshake.scala#L17) · [Requester](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/PhyRetrainSidebandHandshake.scala#L59) · [Responder](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/PhyRetrainSidebandHandshake.scala#L146)

真正选择 `SPEEDIDLE`、`TXSELFCAL` 或 `REPAIR` 的逻辑在 LTSM。握手结束后，LTSM 通过 MBTRAIN 的 `goToState` 应用选择。[LinkTrainingSM](LinkTrainingSM.scala-rtldoc.md) · [MBTrainSM](MBTrainSM.scala-rtldoc.md)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/PhyRetrainSidebandHandshake.scala)
