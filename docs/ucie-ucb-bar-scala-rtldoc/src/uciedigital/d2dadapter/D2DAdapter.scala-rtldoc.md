# D2DAdapter 适配器顶层

`D2DAdapter` 位于协议层和逻辑 PHY 之间。协议层接 FDI，逻辑 PHY 接 RDI，寄存器模块接 `regs`。FDI 和 RDI 的主带字节数 `nBytes` 和边带接口位宽 `ncWidth` 分别需要一致。

| 子模块 | 职责 |
| --- | --- |
| [AdapterSM](AdapterSM.scala-rtldoc.md) | 启动链路，协调 Active、重训练、复位、禁用和错误状态。 |
| [D2DMainbandModule](D2DMainbandModule.scala-rtldoc.md) | 在 FDI 和 RDI 之间传输业务数据，并在 RDI 请求暂停时发完已缓存的发送数据。 |
| [D2DSidebandModule](D2DSidebandModule.scala-rtldoc.md) | 转发边带配置消息，收发 Adapter 的链路管理消息。 |
| [StallHandler](StallHandler.scala-rtldoc.md) | 分别处理面向协议层的 FDI 暂停握手和面向逻辑 PHY 的 RDI 暂停握手。 |

当前向 FDI 报告的协议为 Streaming，格式为 RAW。协议层看到的链路状态由 `AdapterSM` 决定。速率和链路配置来自 RDI，三类 RDI 错误则按寄存器中的通知使能上报到 FDI。

[查看 Scala 源码](../../../../../scala/src/uciedigital/d2dadapter/D2DAdapter.scala)
