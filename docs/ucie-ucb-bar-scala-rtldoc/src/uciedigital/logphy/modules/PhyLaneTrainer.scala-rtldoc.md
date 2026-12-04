# PhyLaneTrainer PHY 校准接口

`PhyTrainIO` 预留校准、测试握手和阶段观测接口。当前实现直接转发 PHY 的 `txSelfCalDone`，并在 `rxClkCalStart` 持续达到 64 拍后给出 `rxClkCalDone`。[接口](../../../../../../scala/src/uciedigital/logphy/modules/PhyLaneTrainer.scala#L15) · [等待窗口](../../../../../../scala/src/uciedigital/logphy/modules/PhyLaneTrainer.scala#L102)

可选的自适应测试输出 `req.start = false`、`req.complete = true`，眼宽扫步进和结束控制也固定为低。另一路 `mbInit.selfCalDone` 固定为低。它独立于来自 PHY 的 MBTRAIN TX 自校准返回，排查 MBINIT.CAL 时要跟这一路连线。[当前实现](../../../../../../scala/src/uciedigital/logphy/modules/PhyLaneTrainer.scala#L115) · [MBInitSM](linktraining/MBInitSM.scala-rtldoc.md)

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/modules/PhyLaneTrainer.scala)
