# RDIWakeHandshakeResponder RDI 唤醒应答

Adapter 拉高 `lpWakeReq` 后，本模块提出 `ungateClocks`。收到 `clocksUngatedAndStable` 后，状态机在 `sACK_ASSERT` 拉高 `plWakeAck` 并保持，直到 Adapter 撤销请求。[等待时钟](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIWakeHandshakeResponder.scala#L48) · [应答](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIWakeHandshakeResponder.scala#L56) · [保持和结束](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIWakeHandshakeResponder.scala#L62)

`clocksUngatedAndStable` 由 PHY 状态经顶层送来。当前 `LogicalPhy` 对 `ungateClocks` 使用 `dontTouch` 保留该信号，源码将接到专用的数字时钟控制块留作 TODO。[RDI 控制器](RDIController.scala-rtldoc.md) · [LogicalPhy](../../LogicalPhy.scala-rtldoc.md)

[查看 Scala 源码](../../../../../../../scala/src/uciedigital/logphy/modules/rdi/RDIWakeHandshakeResponder.scala)
