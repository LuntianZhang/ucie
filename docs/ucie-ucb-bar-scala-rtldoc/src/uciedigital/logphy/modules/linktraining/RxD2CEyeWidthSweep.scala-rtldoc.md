# RxD2CEyeWidthSweep 接收端发起的眼宽扫描

发起侧 RX 用 reader 比较测点，发送侧 TX 用 writer 送图样。发送侧拿到比较结果后用 `waitingForCommand` 通知训练控制。收到 `step` 后重新清计数并发图样，收到 `doneStepping` 后发送 Sweep Done，接下来双方交换 END。[Requester 比较结果](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CEyeWidthSweep.scala#L209) · [Responder 步进条件](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CEyeWidthSweep.scala#L417) · [结束通知](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CEyeWidthSweep.scala#L436) · [END](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CEyeWidthSweep.scala#L464)

当前 START 编码有一处需要对照。Requester 发送 `START_RX_INIT_D2C_EYE_SWEEP_REQ`，同文件的 Responder 等待 `START_TX_INIT_D2C_EYE_SWEEP_REQ` 并回 TX 版本。另外，当前 Sweep Done 消息未填左右边沿数据，Requester 收到后也未解析这两个字段。[Requester START](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CEyeWidthSweep.scala#L156) · [Responder START](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CEyeWidthSweep.scala#L263) · [Requester 收尾条件](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CEyeWidthSweep.scala#L241)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CEyeWidthSweep.scala)
