# D2DMainbandModule 主带数据传输

主带负责传业务数据。发送方向从 FDI 到 RDI，接收方向从 RDI 到 FDI，两边各有一个数据寄存器。

## 发送

FDI 的 `lpIrdy`、`lpValid` 和 `plTrdy` 同时有效时，模块接收一拍数据。模块把缓存的数据送到 RDI，等 RDI 的 `plTrdy` 确认接收。正常发送时，上一拍数据被 RDI 取走的同一周期，缓存可以接收下一拍。

## 暂停

链路处于 Active 时，`mainbandStallReq` 一有效，模块就停止接收新的 FDI 数据。已经缓存的数据继续发往 RDI，直到发送缓存空了才进入暂停状态并置位 `mainbandStallDone`。随后由 RDI 暂停握手模块向逻辑 PHY 回应。

## 接收

只有链路处于 Active，且 FDI 的接收请求 `rxActiveReq` 和确认 `rxActiveSts` 都有效时，才接收 RDI 上由 `plValid` 标记的数据。接收的数据和有效信号经寄存器送到 FDI。

[查看 Scala 源码](../../../../../scala/src/uciedigital/d2dadapter/D2DMainbandModule.scala)
