# D2DAdapterConstants 状态和消息常量

这个文件为链路初始化、边带消息和暂停握手定义了可读的名字。

| 名字 | 用途 |
| --- | --- |
| `LinkInitState` | 3 位初始化阶段。依次是 `INIT_START`、`RDI_BRINGUP`、`PARAM_EXCH`、`FDI_BRINGUP`、`INIT_DONE`。 |
| `D2DAdapterSignalSize` | 将 Adapter 内部的边带操作码宽度定义为 6 位。 |
| `SideBandMessage` | 定义内部操作码。`REQ_*` 是请求，`RSP_*` 是响应，`ADV_CAP` 是能力通告，`NOP` 表示当前没有要处理的操作。 |
| `StallHandlerWidth`、`StallHandshakeState` | 定义 2 位暂停握手状态，依次表示空闲、等确认、已暂停、等握手释放。 |

`D2DSidebandModule` 负责把内部操作码和实际边带消息相互转换。L1、L2 和 `RSP_PMNAK` 已有消息编解码。当前 `AdapterSM` 的状态切换只处理 Active、链路复位、禁用、重训练和链路错误。

[查看 Scala 源码](../../../../../scala/src/uciedigital/d2dadapter/D2DAdapterConstants.scala)
