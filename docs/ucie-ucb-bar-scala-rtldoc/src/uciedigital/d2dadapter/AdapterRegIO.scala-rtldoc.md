# AdapterRegIO 寄存器接口

`AdapterRegIO` 定义 D2D Adapter 和寄存器模块之间传哪些信号。状态从 Adapter 送到寄存器模块，错误通知使能从寄存器模块送回 Adapter。

| 信号 | 方向（相对 Adapter） | 用途 |
| --- | --- | --- |
| `linkState` | 输出 | 当前 Adapter 链路状态，由 `AdapterSM` 提供。 |
| `paramExchSuccess` | 输出 | 本地能力消息已交给边带通道，且已收到对端能力消息。 |
| `sideband` | 输出 | 边带接收状态、错误消息和对端能力数据，字段见下表。 |
| `corrProtoReport`、`nonFatalProtoReport`、`fatalProtoReport` | 输入 | 分别控制可纠正、非致命和致命的 RDI 错误是否上报到 FDI。 |

对应的 FDI 错误输出是 `plCError`、`plNfError` 和 `plError`。每一路都要求 RDI 错误信号和对应使能同时有效。

## AdapterSidebandStatusIO 边带状态

这些信号由 `D2DSidebandModule` 输出，供寄存器模块记录。

| 信号 | 何时有效或携带什么 |
| --- | --- |
| `parityErr` | FDI 或 RDI 的边带接收端检测到奇偶校验错误时为高。 |
| `rxQueuesFull` | FDI 或 RDI 收到一条有效边带消息，但对应的接收队列已满，暂时收不进去时为高。 |
| `invalidRoute` | 边带交换模块发现来自 FDI、Adapter 本层或 RDI 的消息路由不合法时为高。 |
| `errMsgFatal` | 本地 Adapter 收到致命错误消息 `ERRMSG_FATAL` 时为高。 |
| `errMsgNonFatal` | 本地 Adapter 收到非致命错误消息 `ERRMSG_NONFATAL` 时为高。 |
| `errMsgCorrectable` | 本地 Adapter 收到可纠正错误消息 `ERRMSG_CORRECTABLE` 时为高。 |
| `advCapAdapter` | 收到对端的能力通告 `ADVCAP_ADAPTER` 时，`valid` 为高，`bits` 携带消息的 `[127:64]`，即 64 位能力数据。 |

[查看 Scala 源码](../../../../../scala/src/uciedigital/d2dadapter/AdapterRegIO.scala)
