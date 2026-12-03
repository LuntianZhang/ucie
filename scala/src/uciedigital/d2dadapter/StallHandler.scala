package edu.berkeley.cs.uciedigital.d2dadapter

// 基础库提供 Bool、IO 和 RegInit，工具库提供 switch 和 is 等状态机写法。
import chisel3._
import chisel3.util._

// FDI 暂停由 AdapterSM 发起，由协议层确认。
class FDIStallHandlerIO() extends Bundle {
  val linkStallReq = Input(Bool()) // AdapterSM 请求暂停。
  val linkStallDone = Output(Bool()) // 向 AdapterSM 报告协议层已确认。
  val plStallReq = Output(Bool()) // 通过 FDI 通知协议层暂停。
  val lpStallAck = Input(Bool()) // 协议层通过 FDI 返回的确认。
}

// RDI 暂停由 LogicalPhy 发起，主带发完已有发送数据后再确认。
class RDIStallHandlerIO() extends Bundle {
  val mainbandStallReq = Output(Bool()) // 请求主带发完缓存并暂停发送。
  val mainbandStallDone = Input(Bool()) // 主带确认已进入暂停状态。
  val plStallReq = Input(Bool()) // LogicalPhy 通过 RDI 发来的暂停请求。
  val lpStallAck = Output(Bool()) // 通过 RDI 向 LogicalPhy 返回确认。
}

// 把 AdapterSM 的暂停请求转成发给协议层的 FDI 握手。
class FDIStallHandler() extends Module {
  // 创建上面定义的 FDI 暂停端口。
  val io = IO(new FDIStallHandlerIO())
  // 用寄存器保存当前握手状态，复位后从空闲开始。
  val stallHandshakeStateReg = RegInit(StallHandshakeState.IDLE)
  // 默认下一拍保持当前状态，下面满足切换条件时才改写这个值。
  val nextState = WireDefault(stallHandshakeStateReg)
  // 正在等协议层确认暂停，并且本拍收到确认时，ackSeen 为高。
  val ackSeen =
    (stallHandshakeStateReg === StallHandshakeState.WAIT_ACK_ASSERT) &&
      io.lpStallAck

  // 正在等协议层确认暂停，或者已经暂停且 AdapterSM 仍要求暂停时，向协议层保持暂停请求。
  io.plStallReq := stallHandshakeStateReg === StallHandshakeState.WAIT_ACK_ASSERT ||
    (stallHandshakeStateReg === StallHandshakeState.STALLED && io.linkStallReq)
  // 本拍刚收到确认，或者已暂停且 AdapterSM 仍要求暂停时，向 AdapterSM 报告暂停完成。
  io.linkStallDone := ackSeen ||
    (stallHandshakeStateReg === StallHandshakeState.STALLED && io.linkStallReq)

  // 按当前状态判断下一拍要去哪里。
  switch(stallHandshakeStateReg) {
    // 空闲：可以处理一次新的暂停握手。
    is(StallHandshakeState.IDLE) {
      // AdapterSM 要求暂停，并且协议层的确认已经是低电平，才开始新握手。
      when(io.linkStallReq && !io.lpStallAck) {
        // 下一拍进入等待确认状态，并拉高发给协议层的暂停请求。
        nextState := StallHandshakeState.WAIT_ACK_ASSERT
      }
    }
    // 已发出暂停请求，等待协议层确认。
    is(StallHandshakeState.WAIT_ACK_ASSERT) {
      // 协议层拉高暂停确认时，说明这一侧的暂停握手已确认。
      when(io.lpStallAck) {
        // 下一拍进入已暂停状态。
        nextState := StallHandshakeState.STALLED
      }
    }
    // 已暂停，等待 AdapterSM 释放请求。
    is(StallHandshakeState.STALLED) {
      // AdapterSM 拉低请求时，发给协议层的暂停请求也会拉低。
      when(!io.linkStallReq) {
        // 下一拍进入等待协议层撤销确认的状态。
        nextState := StallHandshakeState.WAIT_ACK_DEASSERT
      }
    }
    // 请求已经撤销，等待协议层把确认拉低。
    is(StallHandshakeState.WAIT_ACK_DEASSERT) {
      // 协议层的确认变低时，这次握手结束。
      when(!io.lpStallAck) {
        // 下一拍回到空闲，可以开始下一次握手。
        nextState := StallHandshakeState.IDLE
      }
    }
  }

  // 时钟上升沿把 nextState 写入状态寄存器，作为下一拍的当前状态。
  stallHandshakeStateReg := nextState
}

// 把 LogicalPhy 的 RDI 暂停请求交给主带，主带确认后再回复 LogicalPhy。
class RDIStallHandler() extends Module {
  // 创建上面定义的 RDI 暂停端口。
  val io = IO(new RDIStallHandlerIO())
  // 用寄存器保存当前握手状态，复位后从空闲开始。
  val stallHandshakeStateReg = RegInit(StallHandshakeState.IDLE)
  // 默认保持当前状态，只有下面的跳转条件成立才改变。
  val nextState = WireDefault(stallHandshakeStateReg)

  // 正在等主带发完发送缓存，或者主带已经暂停时，向主带保持暂停请求。
  io.mainbandStallReq := stallHandshakeStateReg === StallHandshakeState.WAIT_ACK_ASSERT ||
    stallHandshakeStateReg === StallHandshakeState.STALLED
  // 只有当前状态是已暂停，才通过 RDI 向 LogicalPhy 拉高暂停确认。
  io.lpStallAck := stallHandshakeStateReg === StallHandshakeState.STALLED

  // 按当前状态判断下一拍要去哪里。
  switch(stallHandshakeStateReg) {
    // 空闲：等 LogicalPhy 通过 RDI 提出暂停请求。
    is(StallHandshakeState.IDLE) {
      // LogicalPhy 拉高暂停请求时，启动握手。
      when(io.plStallReq) {
        // 下一拍开始请求主带发完缓存，并等待主带确认。
        nextState := StallHandshakeState.WAIT_ACK_ASSERT
      }
    }
    // 已请求主带暂停，等待主带把已有数据发完。
    is(StallHandshakeState.WAIT_ACK_ASSERT) {
      // 主带拉高完成信号时，说明已进入暂停状态。
      when(io.mainbandStallDone) {
        // 下一拍进入已暂停状态，并拉高对 LogicalPhy 的确认。
        nextState := StallHandshakeState.STALLED
      }
    }
    // 已向 LogicalPhy 确认暂停，等它撤销请求。
    is(StallHandshakeState.STALLED) {
      // LogicalPhy 拉低暂停请求时，可以释放主带。
      when(!io.plStallReq) {
        // 下一拍进入释放状态，对主带的请求和对 LogicalPhy 的确认都会拉低。
        nextState := StallHandshakeState.WAIT_ACK_DEASSERT
      }
    }
    // 释放状态：对主带的请求和对 LogicalPhy 的确认都已经拉低。
    is(StallHandshakeState.WAIT_ACK_DEASSERT) {
      // 这个状态只停一拍，下一拍直接回到空闲。
      nextState := StallHandshakeState.IDLE
    }
  }

  // 时钟上升沿把 nextState 写入状态寄存器，作为下一拍的当前状态。
  stallHandshakeStateReg := nextState
}
