# RDIClockHandshakeRequester RDI 时钟请求

LogPHY 拉高 `plClkReq`，等待 Adapter 拉高 `lpClkAck`。随后 `doneHandshake` 在保持阶段为高，`plClkReq` 也跟着保持。撤销时先降请求、再等确认降下。已经请求但尚未确认时，如果需求消失可以回空闲。[发请求](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIClockHandshakeRequester.scala#L61) · [保持](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIClockHandshakeRequester.scala#L70) · [释放](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIClockHandshakeRequester.scala#L86)

`inIdle` 以状态回到空闲为准。`doneHandshake` 表示进入可用的保持阶段。如果 Adapter 一直不撤确认，当前释放状态没有本地超时出口。[控制判断](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIClockHandshakeRequester.scala#L52) · [释放状态](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIClockHandshakeRequester.scala#L86)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIClockHandshakeRequester.scala)
