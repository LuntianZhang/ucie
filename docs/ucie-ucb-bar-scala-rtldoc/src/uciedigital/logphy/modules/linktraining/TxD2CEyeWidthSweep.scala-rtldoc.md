# TxD2CEyeWidthSweep 发送端发起的眼宽扫描

发起端 TX 通过 writer 发训练图样，对端 RX 用 reader 比较。单点测试完成后，Requester 把测点结果提供给训练控制。`step` 触发下一轮，`doneStepping` 触发结束交换。[Requester](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CEyeWidthSweep.scala#L32) · [发送测点图样](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CEyeWidthSweep.scala#L165) · [推进条件](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CEyeWidthSweep.scala#L184) · [Responder 回传结果](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CEyeWidthSweep.scala#L382)

当前源码的结束编码需要区分。Requester 发送并等待 `END_TX_INIT_D2C_EYE_SWEEP_*`，Responder 匹配并发送 `END_TX_INIT_D2C_POINT_TEST_*`。排查结束握手停滞时，可以对照两边实际使用的消息字段。[Requester 结束](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CEyeWidthSweep.scala#L212) · [Responder 匹配](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CEyeWidthSweep.scala#L410) · [Responder 应答](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CEyeWidthSweep.scala#L428)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CEyeWidthSweep.scala)
