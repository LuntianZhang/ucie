# PatternWriter 训练图样发生器

`PatternWriter` 接收包含 `patternType` 的请求，按序列化比将训练图样切成并行字。每次 `mbTxLaneIo.fire` 发送一个字，最后一个字握手时给出 `complete`。PHY 拉低 ready 时，当前拍的相位和计数停住。[请求与计数](../../../../../../scala/src/uciedigital/logphy/modules/PatternWriter.scala#L217) · [完成与 LFSR 控制](../../../../../../scala/src/uciedigital/logphy/modules/PatternWriter.scala#L253)

| 图样 | 输出 |
| --- | --- |
| `CLKREPAIR` | 时钟对和 track 共用时钟修复图样。 |
| `VALTRAIN` | valid lane 和转发时钟带固定图样。 |
| `PERLANEID` | 在 VALTRAIN 的基础上给每根 data lane 加入对应的 ID 图样。 |
| `LFSR` | 在 VALTRAIN 的基础上将当前 LFSR 字放到 data lane。 |

一个模式的多个字段可能以不同周期回到首位，因此公共相位使用各字段相位周期的最小公倍数。这样从截断位置继续发送时，各字段依然对齐。[相位计算](../../../../../../scala/src/uciedigital/logphy/modules/PatternWriter.scala#L162) · [图样分配](../../../../../../scala/src/uciedigital/logphy/modules/PatternWriter.scala#L263)

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/modules/PatternWriter.scala)
