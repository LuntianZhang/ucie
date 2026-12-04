# RxD2CPointTest 接收端发起的点测

Requester 是接收端。它通过旁带发起测试并使用本端 PatternReader。Responder 是发送端，它让自己的 PatternWriter 发送指定的训练图样。[Requester](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala#L29) · [Responder](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala#L238)

1. Requester 发 START，Responder 接收请求里的发送相位字段并回复。该相位在本模块形成独立的输出，顶层 PHY 相位连接可查看 `LogicalPhy`。[发起](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala#L77) · [相位解析](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala#L131) · [PHY 控制](../../LogicalPhy.scala-rtldoc.md)
2. Responder 发 `LFSR_CLEAR_ERROR_REQ`。Requester 启动 reader 后回复，Responder 再开始发送。[启动检测](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala#L71) · [发送图样](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala#L157)
3. Responder 发 `RX_INIT_D2C_TX_COUNT_DONE_REQ`。Requester 让 reader 停止，保留比较结果供本地训练使用，再回复对端。[取本地结果](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala#L175) · [发送完成通知](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala#L337)
4. Requester 发 END，Responder 回复，双方释放各自使用的图样模块。[Requester 收尾](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala#L206) · [Responder 收尾](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala#L354)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala)
