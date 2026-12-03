# AdapterSM 链路状态机

`AdapterSM` 根据协议层的 FDI 请求、逻辑 PHY 的 RDI 状态和对端的边带消息，决定 Adapter 的链路状态。它把状态报告给协议层和寄存器模块。

## 链路如何进入 Active

1. 等待 RDI 报告 `plInbandPres`，然后请求 RDI 进入 Active。
2. RDI 进入 Active 后，在边带上交换 `ADV_CAP`。本地消息被边带通道接收，并且已收到对端消息时，`param_exch_success` 有效。
3. 拉高 FDI 的 `plInbandPres`，通知协议层可以开始激活握手。FDI 的状态请求从 `nop` 变为 `active` 时，向对端发 `REQ_ACTIVE`。收到对端的 `REQ_ACTIVE` 时，向 FDI 发接收使能请求，等协议层确认接收已开启后再回 `RSP_ACTIVE`。
4. 本地响应被边带通道接收，并且收到对端的 `RSP_ACTIVE` 后，完成初始化并进入 Active。

## Active 之后

- 进入 `Disabled` 或 `LinkReset` 需要边带请求和响应。收到对端响应，或本地给对端的响应已被边带通道接收，就可以继续判断切换条件。
- 从 Active 进入 `Disabled`、`LinkReset` 或 `Retrain` 前，会请求 FDI 暂停发送，同时撤销 FDI 接收使能请求，等暂停握手完成且接收已关闭后再切换。
- RDI 报告 `LinkError` 时优先进入错误状态。处于 `Retrain` 时，等 RDI 回到 Active 且 FDI 请求 Active，Adapter 就回到 Active。
- 同时有多条边带管理消息待发时，优先发送 Disable，其次是 Link Reset，最后是初始化消息。

[查看 Scala 源码](../../../../../scala/src/uciedigital/d2dadapter/AdapterSM.scala)
