# UcieLFSR 每 lane 并行扰码序列

模块为每根 lane 实例化一个 23 位并行 Galois LFSR，输出每拍一个与 `mbSerializerRatio` 等宽的随机序列字。主带业务在发送端与序列异或，在接收端用同步序列再次异或以恢复数据。训练时同一资源可以提供 LFSR 图样及比较参考。[参数与种子](../../../../../../scala/src/uciedigital/logphy/modules/UcieLFSR.scala#L36) · [逐 lane 接口](../../../../../../scala/src/uciedigital/logphy/modules/UcieLFSR.scala#L50) · [顶层数据选择](../LogicalPhy.scala-rtldoc.md)

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/modules/UcieLFSR.scala)
