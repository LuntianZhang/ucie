# Bundles LogPHY 接口方向与信号含义

| 接口 | 数据和方向 |
| --- | --- |
| [SidebandCtrlIO](../../../../../../scala/src/uciedigital/logphy/utils/Bundles.scala#L13) | LTSM 输出旁带使能、RAW/PACKET 模式、复位和冻结发送设置，从旁带接收排空状态。 |
| [MainbandLaneCtrlIO](../../../../../../scala/src/uciedigital/logphy/utils/Bundles.scala#L25)、[PhyCtrlIO](../../../../../../scala/src/uciedigital/logphy/utils/Bundles.scala#L36) | LTSM 设置主带收发使能、速率和电气空闲，PHY 返回 PLL 锁定。 |
| [SidebandLaneIO](../../../../../../scala/src/uciedigital/logphy/utils/Bundles.scala#L52) | LogPHY 内部以 `Decoupled` 收发完整旁带消息。 |
| [MainbandLanes 与 MainbandLaneIO](../../../../../../scala/src/uciedigital/logphy/utils/Bundles.scala#L58) | 并行 data lane、valid、clkP/clkN 和 track 按序列化比组成一个字，外层用双向 `Decoupled` 端口承载。 |
| [SidebandPhyLinkIO](../../../../../../scala/src/uciedigital/logphy/utils/Bundles.scala#L79) | PHY 边界的 TX 提供半速率两相数据及前向时钟位，RX 提供返回的采样与前向时钟。 |
| [PhyStatusFromPhyIO](../../../../../../scala/src/uciedigital/logphy/utils/Bundles.scala#L94)、[PhyControlToPhyIO](../../../../../../scala/src/uciedigital/logphy/utils/Bundles.scala#L102) | PHY 与数字侧的状态返回和控制下发。 |
| [SubFsmControlIO](../../../../../../scala/src/uciedigital/logphy/utils/Bundles.scala#L124)、[PHYParamExchangeIO](../../../../../../scala/src/uciedigital/logphy/utils/Bundles.scala#L132) | 前者连接父子训练状态机，后者描述 MBINIT 参数载荷。 |

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/utils/Bundles.scala)
