package edu.berkeley.cs.uciedigital.d2dadapter

import chisel3._
import chisel3.util.Valid
import edu.berkeley.cs.uciedigital.interfaces._

// D2DSidebandModule 向寄存器桥上报的边带状态。
class AdapterSidebandStatusIO extends Bundle {
  val parityErr = Output(Bool()) // FDI 或 RDI 端曾检测到边带奇偶校验错误，复位清零。
  val rxQueuesFull = Output(Bool()) // 有有效消息到达，但对应的接收队列暂时无法接收。
  val invalidRoute = Output(Bool()) // 边带交换模块发现消息路由不合法。
  val errMsgFatal = Output(Bool()) // 收到致命错误消息的当拍有效。
  val errMsgNonFatal = Output(Bool()) // 收到非致命错误消息的当拍有效。
  val errMsgCorrectable = Output(Bool()) // 收到可纠正错误消息的当拍有效。
  val advCapAdapter = Valid(UInt(64.W)) // valid 标记收到对端能力通告，bits 是 64 位能力数据。
}

// Adapter 与 UcieRegBridge 的接口，方向以 Adapter 为准。
class AdapterRegIO extends Bundle {
  val linkState = Output(RDIState()) // 状态机当前的链路状态。
  val paramExchSuccess = Output(Bool()) // 本地能力消息已交给边带通道，且已收到对端能力消息。
  val sideband = new AdapterSidebandStatusIO()
  val corrProtoReport = Input(Bool()) // 控制向 FDI 上报可纠正错误 plCError。
  val nonFatalProtoReport = Input(Bool()) // 控制向 FDI 上报非致命错误 plNfError。
  val fatalProtoReport = Input(Bool()) // 控制向 FDI 上报致命错误 plError。
}
