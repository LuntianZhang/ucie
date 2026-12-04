# LinkTrainingElab 链路训练 RTL 生成

此文件的入口可单独展开训练总状态机、子状态机和链路测试。每个入口使用当前文件中显式传入的参数生成 SystemVerilog，输出到 `scala/generatedVerilog/logphy`。例如从 `scala/` 运行 `./mill runMain edu.berkeley.cs.uciedigital.logphy.MainLinkTrainingSM`。[总状态机入口](../../../../../../scala/src/uciedigital/logphy/elab/LinkTrainingElab.scala#L220)

| 入口组 | 可展开的范围 |
| --- | --- |
| [TrainError](../../../../../../scala/src/uciedigital/logphy/elab/LinkTrainingElab.scala#L7)、[PhyRetrain](../../../../../../scala/src/uciedigital/logphy/elab/LinkTrainingElab.scala#L34) | 错误通知两侧和重训握手 |
| [D2C 点测](../../../../../../scala/src/uciedigital/logphy/elab/LinkTrainingElab.scala#L74)、[D2C 眼扫](../../../../../../scala/src/uciedigital/logphy/elab/LinkTrainingElab.scala#L127) | TX/RX 发起的测试，各有 Requester 和 Responder |
| [MBINIT](../../../../../../scala/src/uciedigital/logphy/elab/LinkTrainingElab.scala#L180)、[SBINIT](../../../../../../scala/src/uciedigital/logphy/elab/LinkTrainingElab.scala#L234)、[MBTRAIN](../../../../../../scala/src/uciedigital/logphy/elab/LinkTrainingElab.scala#L274) | 各阶段的包装模块和单侧状态机 |

独立生成时使用此文件指定的参数。例如 `MainSBInit` 明确传入超时周期参数。追整链路时，以 [LinkTrainingSM](../modules/linktraining/LinkTrainingSM.scala-rtldoc.md) 的实例参数与连接为准。

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/elab/LinkTrainingElab.scala)
