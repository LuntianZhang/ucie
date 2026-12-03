# D2DSidebandModule 边带消息

边带负责传配置和链路管理消息。这个模块接到 `D2DSidebandChannel`，由通道连接 FDI、RDI 和 Adapter 自己的边带端口。FDI 和 RDI 都通过 `Cfg` 传数据、通过 `CfgVld` 标记有效、通过 `CfgCrd` 归还发送额度。

## 与 AdapterSM 的接口

- 发送时，`AdapterSM` 在 `sb.snt` 给出 6 位操作码。模块将支持的操作码打包为发往对端 Adapter 的边带消息。通道接收这条消息的当拍，`sb.rdy` 有效。
- 接收时，模块将发给本地 Adapter 的链路管理消息转成 `sb.rcv` 上的操作码。没有可交给状态机的操作时输出 `NOP`。
- 本地发送的 `ADV_CAP` 通告当前启用的 RAW、Streaming 和 Stack 0 能力。收到对端通告时，模块也把 64 位能力数据送往寄存器接口。

寄存器接口还能看到边带奇偶校验错误、接收队列满、路由错误，以及收到的致命、非致命或可纠正错误消息。

[查看 Scala 源码](../../../../../scala/src/uciedigital/d2dadapter/D2DSidebandModule.scala)
