# RDIStateMachine Adapter 可见的链路状态

该状态机保存 `plStateSts`。Requester 将本端的 Active、Retrain、LinkReset、Disable 或错误条件映射成旁带请求，收到匹配的响应后提交目标。Responder 处理对端发来的请求，发出响应后也会提交目标。双方同拍完成时，断言核对两者提交的状态一致。[状态寄存器](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala#L29) · [Requester](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala#L99) · [提交和冲突检查](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala#L77) · [Responder](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala#L335)

从 Reset 到 Active 时，需要先观察过 NOP，并等有效 Active 请求和唤醒/时钟准备。对端先到的 Active 请求可以先被接收，Responder 会等本端条件满足再发回复。[NOP 记录](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala#L46) · [主动进入](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala#L146) · [被动进入](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala#L395)

低功耗 L1/L2 请求走 PMNAK 流程。Active 状态下可暂时报告 `activePmNak`，本端移除 PM 请求时恢复 Active。实际 L1/L2 进入尚未实现，状态机断言防止落到这两个状态。[PM 与状态提交](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala#L77)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala)
