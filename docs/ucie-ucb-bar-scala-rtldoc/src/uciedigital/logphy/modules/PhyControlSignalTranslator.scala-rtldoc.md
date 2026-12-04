# PhyControlSignalTranslator PHY 控制接线

译接模块的主带字段覆盖 TX/RX 的 data、clock、valid、track 使能。旁带字段覆盖 TX/RX 的 data、clock 使能。速率、相位和电气空闲接到统一的 `PhyControlToPhyIO`。反方向的 `PhyStatusFromPhyIO` 整体直通。这些赋值都是组合连线。[端口和使能连线](../../../../../../scala/src/uciedigital/logphy/modules/PhyControlSignalTranslator.scala#L39) · [状态回传](../../../../../../scala/src/uciedigital/logphy/modules/PhyControlSignalTranslator.scala#L70) · [速率与相位](../../../../../../scala/src/uciedigital/logphy/modules/PhyControlSignalTranslator.scala#L87)

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/modules/PhyControlSignalTranslator.scala)
