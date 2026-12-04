# SBInit 旁带启动

启动先用 RAW 模式发送和识别交替位图样 `0x5555555555555555`。Requester 计到两次匹配后继续发送，发送计数达到 3 时切到 PACKET。这一段的超时由上层 LTSM 管理。[RAW 图样和计数](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/SBInit.scala#L50) · [子状态机接口](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/SBInit.scala#L13)

包模式先交换 `SBINIT_OUT_OF_RESET`，再进入 Done 交换。Requester 发送 `SBINIT_DONE_REQ` 并等待响应。Responder 同时消耗残留的 Out of Reset，识别对端真正的 Done Req 后发送 Done Resp。两边都完成时，`fsmCtrl.done` 才变高。[Out of Reset](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/SBInit.scala#L131) · [Requester Done](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/SBInit.scala#L157) · [Responder Done](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/SBInit.scala#L183)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/linktraining/SBInit.scala)
