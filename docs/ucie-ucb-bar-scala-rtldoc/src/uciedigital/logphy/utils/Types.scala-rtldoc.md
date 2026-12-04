# Types 训练状态、参数与重训编码

- `LinkOperationParameters` 提供相位、data/valid 图样、模式、次数、误差门槛和比较方式。协议字段能进入报文，其中若干次数字段与 writer 当前采用的固定发送长度各自独立。[请求参数](../../../../../../scala/src/uciedigital/logphy/utils/Types.scala#L6) · [实际发送长度](../modules/PatternWriter.scala-rtldoc.md)
- `LTState` 表示训练大阶段，`LTSMState` 为更细的外部调试编码。看后者可以区分参数交换、lane 反转、速率检查等子阶段。[大阶段](../../../../../../scala/src/uciedigital/logphy/utils/Types.scala#L76) · [调试状态](../../../../../../scala/src/uciedigital/logphy/utils/Types.scala#L82)
- `RetrainEncoding` 给出 TXSELFCAL、SPEEDIDLE、REPAIR 的三位编码。双方建议的合并规则在 LTSM。[编码](../../../../../../scala/src/uciedigital/logphy/utils/Types.scala#L112) · [重训解析](../modules/linktraining/LinkTrainingSM.scala-rtldoc.md)
- `AfeParams` 默认每 lane 一拍 32 位、16 根主带 lane、5 位相位选择字段。[默认参数](../../../../../../scala/src/uciedigital/logphy/utils/Types.scala#L119)

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/utils/Types.scala)
