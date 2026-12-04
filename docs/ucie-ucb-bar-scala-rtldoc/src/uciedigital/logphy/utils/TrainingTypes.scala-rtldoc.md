# TrainingTypes 点测与眼宽扫描枚举

`PointTest` 表示点测，`EyeWidthSweep` 表示眼宽扫描，`Either` 表示接口允许两者之一。MBTRAIN 用能力字段告诉训练控制当前能做哪类测试，训练控制可通过请求字段返回选择。是否真的启动由 `req.start` 决定。[枚举定义](../../../../../../scala/src/uciedigital/logphy/utils/TrainingTypes.scala#L10) · [训练控制接口](../modules/PhyLaneTrainer.scala-rtldoc.md)

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/utils/TrainingTypes.scala)
