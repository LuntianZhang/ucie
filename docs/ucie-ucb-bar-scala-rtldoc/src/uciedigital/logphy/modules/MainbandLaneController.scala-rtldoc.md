# MainbandLaneController 主带拆拍与字节拼接

每根活跃 lane 一拍承载 `serRatio / 8` 个字节。一个 RDI 字的字节数需要能被每拍有效字节数整除。TX 和 RX 各用各的 lane map，所以两个方向可以分别分拍。[参数与 lane map](../../../../../../scala/src/uciedigital/logphy/modules/MainbandLaneController.scala#L115)

## 发送

空闲且 `lpIrdy && lpValid && PHY ready` 时，首拍直接读取 `lpData`，并缓存整字供后续拍使用。忙时 `plTrdy` 拉低，当前拍被 PHY 接收后再推进。最后一拍被接收后，拍计数回到零。[开始条件](../../../../../../scala/src/uciedigital/logphy/modules/MainbandLaneController.scala#L141) · [首拍和后续拍的数据源](../../../../../../scala/src/uciedigital/logphy/modules/MainbandLaneController.scala#L162)

字节索引为 `本拍起始偏移 + lane 在有效组内的位置 + 槽号 × 有效 lane 数`。例如使用物理 lane 8–15，lane 8 的逻辑位置为 0。若每根 lane 可放 4 B，首拍的 lane 8 承载字节 0、8、16、24。[字节槽逻辑](../../../../../../scala/src/uciedigital/logphy/modules/MainbandLaneController.scala#L197)

## 接收

`rxFramed` 检查 valid lane 是否等于完整帧模式。匹配时，接收按同样的索引把字节写到 RDI 字中。最后一拍直接补入组合输出，当拍送出 `plValid`。全零 valid 字是空闲，非零且帧模式不匹配时置位粘滞错误。[接收判定](../../../../../../scala/src/uciedigital/logphy/modules/MainbandLaneController.scala#L221) · [拼字](../../../../../../scala/src/uciedigital/logphy/modules/MainbandLaneController.scala#L234) · [帧错误](../../../../../../scala/src/uciedigital/logphy/modules/MainbandLaneController.scala#L275)

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/modules/MainbandLaneController.scala)
