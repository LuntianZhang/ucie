# TopLevelElab LogicalPhy 顶层 RTL 生成

`MainLogicalPhy` 是单独生成 LogPHY 顶层 RTL 的入口。它调用 `ChiselStage.emitSystemVerilogFile` 展开默认配置，输出到 `scala/generatedVerilog/logphy`。从仓库的 `scala/` 目录运行以下命令。[生成入口与选项](../../../../../../scala/src/uciedigital/logphy/elab/TopLevelElab.scala#L6)

```bash
./mill runMain edu.berkeley.cs.uciedigital.logphy.MainLogicalPhy
```

定向查看子模块时，可使用 [CommonModuleElab](CommonModuleElab.scala-rtldoc.md)、[LinkTrainingElab](LinkTrainingElab.scala-rtldoc.md) 或 [RdiElab](RdiElab.scala-rtldoc.md)。顶层的端口和子模块关系见 [LogicalPhy 架构](../LogicalPhy.scala-rtldoc.md)。

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/elab/TopLevelElab.scala)
