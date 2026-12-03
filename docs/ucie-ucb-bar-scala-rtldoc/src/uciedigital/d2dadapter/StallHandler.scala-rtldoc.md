# StallHandler 暂停握手

这个文件实现两套暂停握手。FDI 一侧由 Adapter 发起，RDI 一侧由逻辑 PHY 发起。

## FDI 暂停

1. 在空闲状态下，`AdapterSM` 发出 `linkStallReq`，且上一次的 `lpStallAck` 已经为低，处理模块就拉高 FDI 的 `plStallReq`，请协议层暂停发送。
2. 协议层拉高 `lpStallAck` 后，处理模块通过 `linkStallDone` 告诉 `AdapterSM` 暂停已确认。
3. `AdapterSM` 撤销请求后，处理模块撤销 `plStallReq` 并等待协议层拉低 `lpStallAck`，然后回到空闲。

## RDI 暂停

1. 逻辑 PHY 拉高 RDI 的 `plStallReq` 后，处理模块向主带发出 `mainbandStallReq`。
2. 主带发完发送缓存里的数据，进入暂停状态并拉高 `mainbandStallDone`。处理模块随后向逻辑 PHY 拉高 `lpStallAck`。
3. 逻辑 PHY 撤销 `plStallReq` 后，处理模块撤销确认和内部暂停请求，再回到空闲。

[查看 Scala 源码](../../../../../scala/src/uciedigital/d2dadapter/StallHandler.scala)
