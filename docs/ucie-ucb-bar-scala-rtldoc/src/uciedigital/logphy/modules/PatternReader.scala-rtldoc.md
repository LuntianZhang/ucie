# PatternReader 训练图样检测

收到 `req.fire` 后，reader 保存图样类型、比较方式和误差阈值，清空计数与图样相位。只有在检测阶段收到有效 PHY 字时才推进相位。控制器给出 `done` 后，结果通过 `resp.valid/ready` 交付。[检测生命周期](../../../../../../scala/src/uciedigital/logphy/modules/PatternReader.scala#L283) · [结果接口](../../../../../../scala/src/uciedigital/logphy/modules/PatternReader.scala#L605)

比较流水线先对接收字和参考字做异或，再根据模式累计错误位或计算连续通过次数。每根 lane 可以单独出结果，聚合模式把各参与 lane 的差异合在一起，状态放在索引 0。功能 lane map 决定哪些 data lane 参与检测。[模式与结果](../../../../../../scala/src/uciedigital/logphy/modules/PatternReader.scala#L283) · [结果出口](../../../../../../scala/src/uciedigital/logphy/modules/PatternReader.scala#L605)

连续模式按完整图样迭代计数。一个 PHY 字可能跨过图样边界，代码会在边界处提交计数，有错误的迭代打断连续记录。达到目标后保持通过。错误计数模式则累计异或结果中为 1 的位数，在阈值以内报告通过。[图样边界](../../../../../../scala/src/uciedigital/logphy/modules/PatternReader.scala#L74) · [误差更新](../../../../../../scala/src/uciedigital/logphy/modules/PatternReader.scala#L587)

业务 LFSR 解扰与训练共享顶层的 LFSR 资源。训练 LFSR 遇到 valid 帧不匹配时跳过这拍。[帧条件](../../../../../../scala/src/uciedigital/logphy/modules/PatternReader.scala#L397) · [LogicalPhy](../LogicalPhy.scala-rtldoc.md)

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/modules/PatternReader.scala)
