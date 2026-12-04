# LogicalPhy 逻辑物理层架构

LogPHY 位于 D2D Adapter 与 PHY 之间。上层通过 RDI 交付业务数据和配置消息，下层通过主带、旁带和控制信号与 PHY 相连。寄存器桥配置软件启动、重训、误码阈值和相位等参数，并读取训练、速率、宽度和故障状态。当前集成目标是 Standard Package 的 Streaming RAW 模式。[顶层接口与实例](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L69) · [寄存器侧连线](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L118)

```mermaid
flowchart LR
    A["D2D Adapter"] <-->|"RDI 主带"| M["MainbandLaneController"]
    M <-->|"字节映射与扰码"| X["主带数据选择"]
    X <-->|"并行 lane 字"| P["PHY"]
    A <-->|"RDI 配置片段"| S["LogPhySidebandChannel"]
    S <-->|"物理旁带"| P
    C["RDIController"] <-->|"状态与握手"| A
    T["LinkTrainingSM"] <-->|"LINKINIT / RDI 状态"| C
    T <-->|"训练报文"| S
    C <-->|"链路管理报文"| S
    T <-->|"训练模式请求和结果"| W["PatternWriter / PatternReader"]
    W <-->|"发训练模式 / 读原始 lane 字"| X
```

## 业务主带

- **发送**。Adapter 用 `lpData`、`lpValid` 和 `lpIrdy` 提交一个 RDI 字。主带控制器按可用 lane 把字节分到多拍。顶层对每根有效 data lane 做扰码，必要时翻转发送 lane 的顺序。ACTIVE 没有业务拍时也发送时钟和 track，valid lane 输出空闲值。[RDI 接入](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L399) · [扰码](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L430) · [发送选择](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L542)
- **接收**。PHY 交来并行 lane 字。业务接收先逐 lane 解扰，再按 valid lane 的帧模式筛选有效拍，最后拼成完整 RDI 字交给 Adapter。训练 reader 同时可以读取未解扰的原始 lane 字。[原始输入与业务接收](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L399) · [RDI 输出](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L595)
- **分拍例子**。默认 RDI 为 64 B，序列化比为 32，每根有效 data lane 每拍装 4 B。16 根有效 lane 一拍可装完，8 根时需要两拍，4 根时需要四拍。缩窄链路后，RDI 字仍是 64 B。[主带字节映射](modules/MainbandLaneController.scala-rtldoc.md) · [默认参数](utils/Types.scala-rtldoc.md)

## 旁带

`LogPhySidebandChannel` 连接 RDI 配置片段、本层完整消息和物理旁带。LTSM 和 RDI 控制器的发送报文经过轮询仲裁。接收时两者各自匹配报文，RESET 下队列的 ready 逻辑为 RDI 可接收的报文保留出队路径。两边都不接收的报文出队并置位错误。首次故障记录的 opcode 和 header 取自未处理的 RX 报文或本层路由失败的 TX 报文，其余来源可能留零。[配置连线](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L170) · [本层 RX](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L182) · [本层 TX](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L255) · [故障记录](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L273) · [旁带通道](../sideband/LogPhySidebandChannel.scala-rtldoc.md)

## 链路怎么从 RESET 到 ACTIVE

| 阶段 | 这一步做什么 |
| --- | --- |
| `RESET` | 等供电、PLL 和最短等待条件满足，再响应启动或重试。 |
| `SBINIT` | 用 RAW 时钟图样建立旁带通信，再切到 PACKET 交换 Out of Reset 和 Done。 |
| `MBINIT` | 交换两端 PHY 参数，通过 Valid 和 Data 测试判定 lane 方向及宽度。 |
| `MBTRAIN` | 协调换速、时钟准备和测试，最后在 LINKSPEED 用 LFSR 点测验证 lane。 |
| `LINKINIT` | LTSM 通知 RDI 控制器启动状态交换，等 RDI 报告 Active。 |
| `ACTIVE` | 主带传业务数据，旁带仍承载管理消息。 |

LTSM 管物理训练进度，RDI 状态机管 Adapter 看到的链路状态。遇到重训请求，LTSM 可经 `PHYRETRAIN` 用旁带协商从哪个 MBTRAIN 子状态继续。发生训练错误时，`TRAINERROR` 处理错误通知和旁带排空。回到 RESET 后是否重试，由训练会话的计数决定。[训练总状态机](modules/linktraining/LinkTrainingSM.scala-rtldoc.md) · [RDI 控制器](modules/rdi/RDIController.scala-rtldoc.md)

## 阅读与排查

1. 从 `isActive` 和 `selectedTxBits` 找训练与业务主带的分界。RX 时钟校准图样优先于训练 writer。[LFSR 推进](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L357) · [校准图样](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L493) · [发送复用](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L542)
2. 遇到训练卡住，先读 `ltState` 确定大阶段，再读 `currentState` 定位 MBINIT 或 MBTRAIN 子状态。调试 LINKINIT 时同时看 `plInbandPres`、`plStateSts` 和时钟、唤醒握手。[训练输出](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L118) · [RDI 输出](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L595)
3. 遇到业务接收无有效字，检查 `plValid` 和 `validFramingError`。主带帧错误带粘滞寄存器，所以顶层的 `plErrorPulse` 也可能持续为高。[错误门控](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala#L469) · [主带错误检测](modules/MainbandLaneController.scala-rtldoc.md)

| 主题 | rtldoc |
| --- | --- |
| 数据和模式 | [MainbandLaneController](modules/MainbandLaneController.scala-rtldoc.md)、[PatternWriter](modules/PatternWriter.scala-rtldoc.md)、[PatternReader](modules/PatternReader.scala-rtldoc.md)、[UcieLFSR](modules/UcieLFSR.scala-rtldoc.md) |
| 旁带和管理 | [LogPhySidebandChannel](../sideband/LogPhySidebandChannel.scala-rtldoc.md)、[SidebandMessageExchanger](modules/SidebandMessageExchanger.scala-rtldoc.md)、[RDIController](modules/rdi/RDIController.scala-rtldoc.md) |
| PHY 控制和校准 | [PhyControlSignalTranslator](modules/PhyControlSignalTranslator.scala-rtldoc.md)、[PhyLaneTrainer](modules/PhyLaneTrainer.scala-rtldoc.md) |
| 接口、编码和生成 | [Bundles](utils/Bundles.scala-rtldoc.md)、[Types](utils/Types.scala-rtldoc.md)、[PatternLaneMap](utils/PatternLaneMap.scala-rtldoc.md)、[PatternTypes](utils/PatternTypes.scala-rtldoc.md)、[TrainingTypes](utils/TrainingTypes.scala-rtldoc.md)、[RTL 生成](elab/TopLevelElab.scala-rtldoc.md) |

阅读基线为 `6af3e70825dfd724a0be9b7ca477ccdd7821b481`。源码链接定位到补注释后的行号。

[查看 Scala 源码](../../../../../scala/src/uciedigital/logphy/LogicalPhy.scala)
