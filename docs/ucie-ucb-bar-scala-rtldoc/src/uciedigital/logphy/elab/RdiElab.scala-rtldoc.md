# RdiElab RDI 控制与握手 RTL 生成

本文件的入口生成 RDI 控制 RTL，输出到 `scala/generatedVerilog/logphy`。在 `scala/` 下执行 `./mill runMain edu.berkeley.cs.uciedigital.logphy.MainRDIController` 可看整个控制器。也可通过入口名选择单个握手或状态机。

- [MainRDIWakeHandshakeResponder](../../../../../../scala/src/uciedigital/logphy/elab/RdiElab.scala#L7)、[MainRDIClockHandshakeRequester](../../../../../../scala/src/uciedigital/logphy/elab/RdiElab.scala#L21)、[MainRDIStallRequester](../../../../../../scala/src/uciedigital/logphy/elab/RdiElab.scala#L49) 分别展开唤醒应答、时钟请求和暂停请求。
- [MainRDIController](../../../../../../scala/src/uciedigital/logphy/elab/RdiElab.scala#L35) 展开完整控制器。
- [MainRDIStateMachine](../../../../../../scala/src/uciedigital/logphy/elab/RdiElab.scala#L63)、`MainRDIStateMachineRequester`、`MainRDIStateMachineResponder` 用于观察 RDI 状态及交换报文。

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/elab/RdiElab.scala)
