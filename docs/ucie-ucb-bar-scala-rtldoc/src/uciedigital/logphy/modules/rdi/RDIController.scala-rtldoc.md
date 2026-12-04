# RDIController 逻辑 PHY 与 Adapter 的状态协调

LTSM 进入 LINKINIT 时，控制器让仍在 Reset 的 RDI 状态机尝试进入 Active。RDI 同时和 Adapter 交换时钟及唤醒握手，在 `activeBringupReady` 汇总准备条件。RDI 的 `plInbandPres` 在 LTSM 的 LINKINIT 或 ACTIVE 被置位，在 RESET 或 TRAINERROR 清除。这个标志与状态交换完成的 `plStateSts` 有各自的时序。[启动请求](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIController.scala#L46) · [准备条件](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIController.scala#L80) · [主带存在标志](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIController.scala#L197)

| 子模块 | 职责 |
| --- | --- |
| [RDIStateMachine](RDIStateMachine.scala-rtldoc.md) | 用旁带 LinkMgmt 报文完成 RDI 状态交换，向 Adapter 报告当前状态。 |
| [RDIWakeHandshakeResponder](RDIWakeHandshakeResponder.scala-rtldoc.md) | 响应 Adapter 的唤醒请求，等待本端时钟稳定。 |
| [RDIClockHandshakeRequester](RDIClockHandshakeRequester.scala-rtldoc.md) | 在启动、训练调整和旁带事务等场景下向 Adapter 请求时钟。 |
| [RDIStallRequester](RDIStallRequester.scala-rtldoc.md) | 在帧错误或重训等条件下向 Adapter 请求暂停，管理请求与确认的四阶段顺序。 |

暂停握手和状态交换各自推进。当前 `isStalled` 用在暂停请求本身，RDIStateMachine 的状态提交条件由自身报文交换驱动。Requester 和 Responder 共享旁带发送，接收端依据报文匹配选择消费者。[时钟保持](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIController.scala#L59) · [暂停条件](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIController.scala#L85) · [旁带仲裁](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIController.scala#L188)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIController.scala)
