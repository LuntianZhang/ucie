# PatternLaneMap 功能 lane 编码

功能 lane 编码表示一组物理 lane。训练 reader 与顶层业务扰码用这个工具取得掩码。

| 编码 | 对应的物理 lane |
| --- | --- |
| `000` | 空组 |
| `001` | 0–7 |
| `010` | 8–15 |
| `011` | 0–15，再按实际 lane 数截取 |
| `100` | 0–3 |
| `101` | 4–7 |

例如 `010` 时，物理 lane 8 的组内序号是 0。先看该 lane 的掩码位，再使用组内序号。这个工具对未知编码返回零掩码，主带控制器内部的默认解码采用全开掩码，因此排查未预期编码时需确认使用的是哪一处解码器。[掩码表](../../../../../../scala/src/uciedigital/logphy/utils/PatternLaneMap.scala#L12) · [组内序号](../../../../../../scala/src/uciedigital/logphy/utils/PatternLaneMap.scala#L27) · [主带控制器](../modules/MainbandLaneController.scala-rtldoc.md)

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/utils/PatternLaneMap.scala)
