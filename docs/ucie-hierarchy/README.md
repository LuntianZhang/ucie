# UCIe RTL 分层图

图纸以本仓库 `scala/src` 中的 Chisel 源码为准。可从 SoC 总图沿 `UcieTL → UcieController → UcieDigitalTop → D2DAdapter → D2DMainbandModule → txStallStateReg` 追到主带 TX stall 状态机。

| 图纸 | 主图 SVG | 主图 JSON | 层级与端口明细 |
| --- | --- | --- | --- |
| UCIe · SoC integration and link datapath | [查看](architecture.svg) | [源规格](architecture.json) | [SVG](details/architecture.svg) · [JSON](details/architecture.json) |
| UcieDigitalTop · FDI, RDI and register bridge | [查看](digital-top.svg) | [源规格](digital-top.json) | [SVG](details/digital-top.svg) · [JSON](details/digital-top.json) |
| D2DAdapter · mainband, sideband and stall handshakes | [查看](adapter.svg) | [源规格](adapter.json) | [SVG](details/adapter.svg) · [JSON](details/adapter.json) |
| D2DMainbandTxStallState · TX drain before RDI stall ACK | [查看](tx-stall-state.svg) | [源规格](tx-stall-state.json) | [SVG](details/tx-stall-state.svg) · [JSON](details/tx-stall-state.json) |
| UcieChipletLink · module interconnect | [查看](soc-hierarchy.svg) | [源规格](soc-hierarchy.json) | [SVG](details/soc-hierarchy.svg) · [JSON](details/soc-hierarchy.json) |
| ProtocolLayer · module interconnect | [查看](protocol-hierarchy.svg) | [源规格](protocol-hierarchy.json) | [SVG](details/protocol-hierarchy.svg) · [JSON](details/protocol-hierarchy.json) |
| D2DAdapter · module interconnect | [查看](adapter-hierarchy.svg) | [源规格](adapter-hierarchy.json) | [SVG](details/adapter-hierarchy.svg) · [JSON](details/adapter-hierarchy.json) |
| LogicalPhy · module interconnect | [查看](logical-phy-hierarchy.svg) | [源规格](logical-phy-hierarchy.json) | [SVG](details/logical-phy-hierarchy.svg) · [JSON](details/logical-phy-hierarchy.json) |
| LinkTrainingSM · module interconnect | [查看](link-training-hierarchy.svg) | [源规格](link-training-hierarchy.json) | [SVG](details/link-training-hierarchy.svg) · [JSON](details/link-training-hierarchy.json) |
| LogPhySidebandChannel · module interconnect | [查看](sideband-hierarchy.svg) | [源规格](sideband-hierarchy.json) | [SVG](details/sideband-hierarchy.svg) · [JSON](details/sideband-hierarchy.json) |
| Phy · module interconnect | [查看](phy-hierarchy.svg) | [源规格](phy-hierarchy.json) | [SVG](details/phy-hierarchy.svg) · [JSON](details/phy-hierarchy.json) |

## 阅读说明

- 主图直接在模块之间画出关键数据、控制和握手连线。FDI、RDI 及 req/ack 等接口可以用一条线概括两向信号。虚线框表示父模块或共享功能区域。逐端口接线与源码层级清单保存在表格末列的独立明细图中。
- 层级图按源码静态整理，包含配置分支，重复构造点可能折叠。普通 FIFO、复位同步器、时钟分频和调试走线默认省略。Rust 测试编排和 Verilog 仿真模型属于验证配套。
- IO 接线按仓库现有的 `UcieTL_should_generate_valid_SystemVerilog` 构建产物核对。该构建中的 `UcieDigitalTop` 接线展开在 `UcieController` 中。图中将重复 lane 合并显示，表达式、寄存器或常量连接标为 `Local RTL`。未在该配置展开的源码分支仍列于层级区。
- [RTL 端口接线明细](rtl-io.json)保留图中对应模块的扁平端口名、方向、位宽、Bundle 分组和实例连接表达式。叶级时钟复位与逐位表达式可在明细中查看。
- FSM 中 `request = mainbandStallReq && d2dState == active`。Drain 完成条件为 TX buffer 已空，或其中的 beat 已被 RDI 接收。Drain 阶段优先处理请求撤销。图中省略保持当前状态的自环。

## 层级分组的源码位置

- `AdapterSM` — [scala/src/uciedigital/d2dadapter/AdapterSM.scala:36](../../scala/src/uciedigital/d2dadapter/AdapterSM.scala#L36)
- `ClkDistNetwork` — [scala/src/phy/macros/clocking/SingleEnded.scala:102](../../scala/src/phy/macros/clocking/SingleEnded.scala#L102)
- `D2DAdapter` — [scala/src/uciedigital/d2dadapter/D2DAdapter.scala:16](../../scala/src/uciedigital/d2dadapter/D2DAdapter.scala#L16)
- `D2DMainbandModule` — [scala/src/uciedigital/d2dadapter/D2DMainbandModule.scala:24](../../scala/src/uciedigital/d2dadapter/D2DMainbandModule.scala#L24)
- `D2DSidebandChannel` — [scala/src/uciedigital/sideband/D2DSidebandChannel.scala:15](../../scala/src/uciedigital/sideband/D2DSidebandChannel.scala#L15)
- `D2DSidebandModule` — [scala/src/uciedigital/d2dadapter/D2DSidebandModule.scala:23](../../scala/src/uciedigital/d2dadapter/D2DSidebandModule.scala#L23)
- `FDIStallHandler` — [scala/src/uciedigital/d2dadapter/StallHandler.scala:20](../../scala/src/uciedigital/d2dadapter/StallHandler.scala#L20)
- `LinkTrainingSM` — [scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala:15](../../scala/src/uciedigital/logphy/modules/linktraining/LinkTrainingSM.scala#L15)
- `LogPhySidebandChannel` — [scala/src/uciedigital/sideband/LogPhySidebandChannel.scala:15](../../scala/src/uciedigital/sideband/LogPhySidebandChannel.scala#L15)
- `LogicalPhy` — [scala/src/uciedigital/logphy/LogicalPhy.scala:68](../../scala/src/uciedigital/logphy/LogicalPhy.scala#L68)
- `MBInitRequester` — [scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala:215](../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L215)
- `MBInitResponder` — [scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala:926](../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L926)
- `MBInitSM` — [scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala:38](../../scala/src/uciedigital/logphy/modules/linktraining/MBInitSM.scala#L38)
- `MBTrainRequester` — [scala/src/uciedigital/logphy/modules/linktraining/MBTrainSM.scala:147](../../scala/src/uciedigital/logphy/modules/linktraining/MBTrainSM.scala#L147)
- `MBTrainResponder` — [scala/src/uciedigital/logphy/modules/linktraining/MBTrainSM.scala:1756](../../scala/src/uciedigital/logphy/modules/linktraining/MBTrainSM.scala#L1756)
- `MBTrainSM` — [scala/src/uciedigital/logphy/modules/linktraining/MBTrainSM.scala:39](../../scala/src/uciedigital/logphy/modules/linktraining/MBTrainSM.scala#L39)
- `PadDriver` — [scala/src/phy/macros/PadDriver.scala:63](../../scala/src/phy/macros/PadDriver.scala#L63)
- `PatternReader` — [scala/src/uciedigital/logphy/modules/PatternReader.scala:36](../../scala/src/uciedigital/logphy/modules/PatternReader.scala#L36)
- `PatternWriter` — [scala/src/uciedigital/logphy/modules/PatternWriter.scala:29](../../scala/src/uciedigital/logphy/modules/PatternWriter.scala#L29)
- `Phy` — [scala/src/phy/Phy.scala:357](../../scala/src/phy/Phy.scala#L357)
- `PhyRetrainRequester` — [scala/src/uciedigital/logphy/modules/linktraining/PhyRetrainSidebandHandshake.scala:57](../../scala/src/uciedigital/logphy/modules/linktraining/PhyRetrainSidebandHandshake.scala#L57)
- `PhyRetrainResponder` — [scala/src/uciedigital/logphy/modules/linktraining/PhyRetrainSidebandHandshake.scala:143](../../scala/src/uciedigital/logphy/modules/linktraining/PhyRetrainSidebandHandshake.scala#L143)
- `PhyRetrainSidebandHandshake` — [scala/src/uciedigital/logphy/modules/linktraining/PhyRetrainSidebandHandshake.scala:16](../../scala/src/uciedigital/logphy/modules/linktraining/PhyRetrainSidebandHandshake.scala#L16)
- `PhyTest` — [scala/src/phytest/PhyTest.scala:393](../../scala/src/phytest/PhyTest.scala#L393)
- `ProtocolLayer` — [scala/src/uciedigital/protocol/ProtocolLayer.scala:13](../../scala/src/uciedigital/protocol/ProtocolLayer.scala#L13)
- `ProtocolSidebandChannel` — [scala/src/uciedigital/sideband/ProtocolSidebandChannel.scala:15](../../scala/src/uciedigital/sideband/ProtocolSidebandChannel.scala#L15)
- `ProtocolStateController` — [scala/src/uciedigital/protocol/ProtocolStateController.scala:39](../../scala/src/uciedigital/protocol/ProtocolStateController.scala#L39)
- `RDIClockHandshakeRequester` — [scala/src/uciedigital/logphy/modules/rdi/RDIClockHandshakeRequester.scala:23](../../scala/src/uciedigital/logphy/modules/rdi/RDIClockHandshakeRequester.scala#L23)
- `RDIController` — [scala/src/uciedigital/logphy/modules/rdi/RDIController.scala:10](../../scala/src/uciedigital/logphy/modules/rdi/RDIController.scala#L10)
- `RDIStallHandler` — [scala/src/uciedigital/d2dadapter/StallHandler.scala:62](../../scala/src/uciedigital/d2dadapter/StallHandler.scala#L62)
- `RDIStallRequester` — [scala/src/uciedigital/logphy/modules/rdi/RDIStallRequester.scala:20](../../scala/src/uciedigital/logphy/modules/rdi/RDIStallRequester.scala#L20)
- `RDIStateMachine` — [scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala:28](../../scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala#L28)
- `RDIStateMachineRequester` — [scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala:95](../../scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala#L95)
- `RDIStateMachineResponder` — [scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala:328](../../scala/src/uciedigital/logphy/modules/rdi/RDIStateMachine.scala#L328)
- `RDIWakeHandshakeResponder` — [scala/src/uciedigital/logphy/modules/rdi/RDIWakeHandshakeResponder.scala:19](../../scala/src/uciedigital/logphy/modules/rdi/RDIWakeHandshakeResponder.scala#L19)
- `RxAfeCtl` — [scala/src/phy/RxAfeCtl.scala:59](../../scala/src/phy/RxAfeCtl.scala#L59)
- `RxD2CEyeWidthSweepRequester` — [scala/src/uciedigital/logphy/modules/linktraining/RxD2CEyeWidthSweep.scala:28](../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CEyeWidthSweep.scala#L28)
- `RxD2CEyeWidthSweepResponder` — [scala/src/uciedigital/logphy/modules/linktraining/RxD2CEyeWidthSweep.scala:292](../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CEyeWidthSweep.scala#L292)
- `RxD2CPointTestRequester` — [scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala:28](../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala#L28)
- `RxD2CPointTestResponder` — [scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala:230](../../scala/src/uciedigital/logphy/modules/linktraining/RxD2CPointTest.scala#L230)
- `SBInitRequester` — [scala/src/uciedigital/logphy/modules/linktraining/SBInit.scala:38](../../scala/src/uciedigital/logphy/modules/linktraining/SBInit.scala#L38)
- `SBInitSM` — [scala/src/uciedigital/logphy/modules/linktraining/SBInit.scala:12](../../scala/src/uciedigital/logphy/modules/linktraining/SBInit.scala#L12)
- `SbDriver` — [scala/src/phy/macros/SbDriver.scala:61](../../scala/src/phy/macros/SbDriver.scala#L61)
- `SidebandInterfaceNode` — [scala/src/uciedigital/sideband/modules/SidebandInterfaceNode.scala:17](../../scala/src/uciedigital/sideband/modules/SidebandInterfaceNode.scala#L17)
- `SidebandLinkDeserializer` — [scala/src/uciedigital/sideband/modules/SidebandLinkSerdes.scala:232](../../scala/src/uciedigital/sideband/modules/SidebandLinkSerdes.scala#L232)
- `SidebandLinkNode` — [scala/src/uciedigital/sideband/modules/SidebandLinkNode.scala:17](../../scala/src/uciedigital/sideband/modules/SidebandLinkNode.scala#L17)
- `SidebandLinkSerializer` — [scala/src/uciedigital/sideband/modules/SidebandLinkSerdes.scala:20](../../scala/src/uciedigital/sideband/modules/SidebandLinkSerdes.scala#L20)
- `SidebandPriorityQueue` — [scala/src/uciedigital/sideband/modules/SidebandPriorityQueue.scala:32](../../scala/src/uciedigital/sideband/modules/SidebandPriorityQueue.scala#L32)
- `SidebandSerial` — [scala/src/phy/SidebandSerial.scala:69](../../scala/src/phy/SidebandSerial.scala#L69)
- `SidebandSwitch` — [scala/src/uciedigital/sideband/modules/SidebandSwitch.scala:31](../../scala/src/uciedigital/sideband/modules/SidebandSwitch.scala#L31)
- `SidebandTest` — [scala/src/phytest/SidebandTest.scala:70](../../scala/src/phytest/SidebandTest.scala#L70)
- `SidebandTxQueue` — [scala/src/phy/SidebandTxQueue.scala:30](../../scala/src/phy/SidebandTxQueue.scala#L30)
- `TrainErrorRequester` — [scala/src/uciedigital/logphy/modules/linktraining/TrainError.scala:18](../../scala/src/uciedigital/logphy/modules/linktraining/TrainError.scala#L18)
- `TrainErrorResponder` — [scala/src/uciedigital/logphy/modules/linktraining/TrainError.scala:59](../../scala/src/uciedigital/logphy/modules/linktraining/TrainError.scala#L59)
- `TxD2CEyeWidthSweepRequester` — [scala/src/uciedigital/logphy/modules/linktraining/TxD2CEyeWidthSweep.scala:31](../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CEyeWidthSweep.scala#L31)
- `TxD2CEyeWidthSweepResponder` — [scala/src/uciedigital/logphy/modules/linktraining/TxD2CEyeWidthSweep.scala:237](../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CEyeWidthSweep.scala#L237)
- `TxD2CPointTestRequester` — [scala/src/uciedigital/logphy/modules/linktraining/TxD2CPointTest.scala:27](../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CPointTest.scala#L27)
- `TxD2CPointTestResponder` — [scala/src/uciedigital/logphy/modules/linktraining/TxD2CPointTest.scala:213](../../scala/src/uciedigital/logphy/modules/linktraining/TxD2CPointTest.scala#L213)
- `TxLane` — [scala/src/phy/macros/Tx.scala:149](../../scala/src/phy/macros/Tx.scala#L149)
- `UcieChipletLink` — [scala/src/tilelink/TileLink.scala:2434](../../scala/src/tilelink/TileLink.scala#L2434)
- `UcieClkRegs` — [scala/src/tilelink/TileLink.scala:228](../../scala/src/tilelink/TileLink.scala#L228)
- `UcieController` — [scala/src/tilelink/TileLink.scala:1490](../../scala/src/tilelink/TileLink.scala#L1490)
- `UcieDigitalTop` — [scala/src/uciedigital/top/UcieDigitalTop.scala:64](../../scala/src/uciedigital/top/UcieDigitalTop.scala#L64)
- `UcieLFSR` — [scala/src/uciedigital/logphy/modules/UcieLFSR.scala:14](../../scala/src/uciedigital/logphy/modules/UcieLFSR.scala#L14)
- `UcieTL` — [scala/src/tilelink/TileLink.scala:1645](../../scala/src/tilelink/TileLink.scala#L1645)
- `UcieTLRegs` — [scala/src/tilelink/TileLink.scala:1009](../../scala/src/tilelink/TileLink.scala#L1009)
