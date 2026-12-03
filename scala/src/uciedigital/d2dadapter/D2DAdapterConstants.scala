package edu.berkeley.cs.uciedigital.d2dadapter

import chisel3._
import edu.berkeley.cs.uciedigital.sideband._
import edu.berkeley.cs.uciedigital.interfaces._

// AdapterSM 启动链路时依次经过的五个阶段。

object LinkInitState extends ChiselEnum {
  val INIT_START = Value(0x0.U(3.W)) // 等待 RDI 报告 plInbandPres。
  val RDI_BRINGUP = Value(0x1.U(3.W)) // 等待 RDI 进入 Active。
  val PARAM_EXCH = Value(0x2.U(3.W)) // 通过边带与对端交换能力通告。
  val FDI_BRINGUP = Value(0x3.U(3.W)) // 协调 FDI 接收就绪和对端 Active 握手。
  val INIT_DONE = Value(0x4.U(3.W)) // 初始化完成，允许 Adapter 进入 Active。
}

// AdapterSM 和 D2DSidebandModule 之间传递的内部操作码宽度。

object D2DAdapterSignalSize {
  val SIDEBAND_MESSAGE_OP_WIDTH = 6.W
}

object SideBandMessage {
  // 00 开头用于请求类编码，01 开头用于响应类编码，1 开头用于其他编码。
  // NOP 表示当前没有链路管理操作。完整的边带消息由 D2DSidebandModule 编解码。
  val NOP: UInt = "b000000".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  val REQ_ACTIVE: UInt =
    "b000001".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  // L1、L2 用于低功耗消息。当前 AdapterSM 没有对应的状态切换流程。
  val REQ_L1: UInt = "b000100".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  val REQ_L2: UInt = "b001000".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  val REQ_LINKRESET: UInt =
    "b001001".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  val REQ_DISABLED: UInt =
    "b001100".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  val RSP_ACTIVE: UInt =
    "b010001".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  // 拒绝电源管理状态请求的响应。
  val RSP_PMNAK: UInt =
    "b010011".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  val RSP_L1: UInt = "b010100".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  val RSP_L2: UInt = "b011000".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  val RSP_LINKRESET: UInt =
    "b011001".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  val RSP_DISABLED: UInt =
    "b011100".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  val ADV_CAP: UInt =
    "b100100".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  // 寄存器访问的内部编码，目前边带模块的编解码分支没有使用它。
  val REGISTER_ACCESS: UInt =
    "b101000".U(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
}

// FDI 和 RDI 的暂停握手共用以下四种状态。

object StallHandlerWidth {
  val STATE_WIDTH = 2.W
}

object StallHandshakeState extends ChiselEnum {
  val IDLE = Value(0x0.U(StallHandlerWidth.STATE_WIDTH)) // 空闲，等待暂停请求。
  val WAIT_ACK_ASSERT = Value(0x1.U(StallHandlerWidth.STATE_WIDTH)) // 已提出暂停，等待确认或发送缓存清空。
  val STALLED = Value(0x2.U(StallHandlerWidth.STATE_WIDTH)) // 暂停已确认。
  val WAIT_ACK_DEASSERT = Value(0x3.U(StallHandlerWidth.STATE_WIDTH)) // 释放握手，准备回到空闲。
}
