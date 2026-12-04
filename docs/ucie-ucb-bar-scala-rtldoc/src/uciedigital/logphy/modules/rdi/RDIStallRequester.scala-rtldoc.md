# RDIStallRequester RDI 暂停握手

模块将 `startStall` 转换成四阶段握手。空闲时确认 `lpStallAck` 为低，再发 `plStallReq`。收到确认后进入已暂停状态，此时 `isStalled` 为高。外层发出 `releaseStall` 后撤请求，等确认撤销再回空闲。输出从已寄存的状态导出，ACK 到请求之间经过状态寄存器。[开始](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStallRequester.scala#L49) · [等待确认](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStallRequester.scala#L57) · [已暂停](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStallRequester.scala#L66) · [退出](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStallRequester.scala#L77)

Adapter 处理已缓存的待发送数据，再决定何时返回确认。[Adapter StallHandler](../../../d2dadapter/StallHandler.scala-rtldoc.md)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIStallRequester.scala)
