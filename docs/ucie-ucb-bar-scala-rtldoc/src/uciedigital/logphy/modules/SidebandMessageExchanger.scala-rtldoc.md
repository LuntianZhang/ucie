# SidebandMessageExchanger 单次旁带收发

模块允许独立发出一条消息和匹配一条收到的消息。调用方通过 `req` 提供待发报文，通过 `rxRefBitPattern` 提供待匹配字段。发送握手完成之后，`msgSent` 阻止同一条消息重复发送。[接口和发送](../../../../../../scala/src/uciedigital/logphy/modules/SidebandMessageExchanger.scala#L16) · [发送握手](../../../../../../scala/src/uciedigital/logphy/modules/SidebandMessageExchanger.scala#L38)

收到匹配消息时，模块在同一拍拉高 RX ready 和 `resp.valid`，随后将 `msgReceived` 保持到清除。读取响应字段要看 `resp.valid` 的当拍，判断交换完成要看粘滞标志。只发看 `msgSent`，只收看 `msgReceived`，收发均完成看 `exchDone`。不同训练子状态会用 `clear` 开启新一轮。[接收匹配](../../../../../../scala/src/uciedigital/logphy/modules/SidebandMessageExchanger.scala#L48) · [完成与清除](../../../../../../scala/src/uciedigital/logphy/modules/SidebandMessageExchanger.scala#L61)

[查看 Scala 源码](../../../../../../scala/src/uciedigital/logphy/modules/SidebandMessageExchanger.scala)
