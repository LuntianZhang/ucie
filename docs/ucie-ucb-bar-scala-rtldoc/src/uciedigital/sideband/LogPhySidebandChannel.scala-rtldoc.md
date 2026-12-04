# LogPhySidebandChannel 逻辑 PHY 旁带通道

本模块把 Adapter 的 RDI 配置片段、LogPHY 本层整包消息和物理旁带接起来。接口节点做 RDI 宽度适配和 credit 管理，交换机做报文路由，链路节点接实际的串并转换。[三类端口](../../../../../scala/src/uciedigital/sideband/LogPhySidebandChannel.scala#L16) · [节点连接](../../../../../scala/src/uciedigital/sideband/LogPhySidebandChannel.scala#L71)

- **PACKET 接收**。交换机根据目的层把消息交给本层缓冲或 RDI 接口节点。本层用 `valid/ready` 接收整包，RDI 用配置片段和 credit。[包路由](../../../../../scala/src/uciedigital/sideband/LogPhySidebandChannel.scala#L126)
- **RAW 接收**。启动图样没有包头。有效 RX 字带 `isRaw` 时，数据直达本层缓冲，`ready` 也返回链路节点。[RAW 判定](../../../../../scala/src/uciedigital/sideband/LogPhySidebandChannel.scala#L92) · [反向握手](../../../../../scala/src/uciedigital/sideband/LogPhySidebandChannel.scala#L142)
- **诊断与排空**。奇偶校验、队列满、解串超时与路由错误向顶层报告。LTSM 借助 `freezeAcceptingPackets` 和 `allPacketsSent` 控制训练错误后何时结束发送并回到 RESET。[状态接线](../../../../../scala/src/uciedigital/sideband/LogPhySidebandChannel.scala#L96) · [LogicalPhy](../logphy/LogicalPhy.scala-rtldoc.md)

[查看 Scala 源码](../../../../../scala/src/uciedigital/sideband/LogPhySidebandChannel.scala)
