# CommonModuleElab 公共模块 RTL 生成

以下入口都调用 `ChiselStage.emitSystemVerilogFile`，输出到 `scala/generatedVerilog/logphy`。在 `scala/` 目录执行 `./mill runMain edu.berkeley.cs.uciedigital.logphy.<入口名>`。

| 入口 | 展开的模块 |
| --- | --- |
| [MainSidebandMessageExchanger](../../../../../../scala/src/uciedigital/logphy/elab/CommonModuleElab.scala#L9) | 单次旁带消息收发器 |
| [MainUCIeLFSR](../../../../../../scala/src/uciedigital/logphy/elab/CommonModuleElab.scala#L22) / [MainParallelGaloisLFSR](../../../../../../scala/src/uciedigital/logphy/elab/CommonModuleElab.scala#L35) | 逐 lane 扰码器组 / 单路 Galois LFSR |
| [MainMainbandLaneController](../../../../../../scala/src/uciedigital/logphy/elab/CommonModuleElab.scala#L48) | RDI 字节到主带 lane 的拆拍和拼字 |
| [MainPatternWriter](../../../../../../scala/src/uciedigital/logphy/elab/CommonModuleElab.scala#L61) / [MainPatternReader](../../../../../../scala/src/uciedigital/logphy/elab/CommonModuleElab.scala#L74) | 模式发送 / 模式检测 |

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/elab/CommonModuleElab.scala)
