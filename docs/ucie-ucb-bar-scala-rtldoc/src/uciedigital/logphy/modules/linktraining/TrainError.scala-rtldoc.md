# TrainError 训练错误旁带通知

本端主动通知时，Requester 受 `sendReq` 控制发送 `TRAINERROR_ENTRY_REQ` 并等待 `TRAINERROR_ENTRY_RESP`。收到对端请求时，Responder 先置 `remoteRequestingTrainError` 通知 LTSM，再在 `sendResp` 允许后发送响应。[Requester](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TrainError.scala#L19) · [Responder](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TrainError.scala#L61) · [请求通知](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TrainError.scala#L98)

进入错误状态、响应超时和旁带排空都由上层控制。遇到错误退出停住时，分开查看旁带收发器是否看到 Entry 消息和 LTSM 是否已看到 `allPacketsSent`。[LinkTrainingSM](LinkTrainingSM.scala-rtldoc.md)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/TrainError.scala)
