/*
  Description:
    Simple that module takes care of conducting the lp_wake_req/pl_wake_ack handshake
    in a centralized place. Interfacing with the module is done through the `ctrl` signals.

    Note: LogPHY is the responder in this handshake.
 */

package edu.berkeley.cs.uciedigital.logphy

import chisel3._
import chisel3.util._

class RDIWakeHsResponderCtrlIO extends Bundle {
  val ungateClocks = Output(Bool()) // To Clock Control Unit
  val clocksUngatedAndStable = Input(Bool()) // From Clock Control Unit
}

// Adapter 先发 lpWakeReq。LogPHY 负责等本端时钟就绪，再给 plWakeAck。
class RDIWakeHandshakeResponder() extends Module {
  val io = IO(new Bundle {
    val ctrl = new RDIWakeHsResponderCtrlIO()
    val rdi = new Bundle {
      val lpWakeReq = Input(Bool()) // From D2D
      val plWakeAck = Output(Bool()) // To D2D
    }
  })

  // Module specific state
  object State extends ChiselEnum {
    val sIDLE, sUNGATE, sACK_ASSERT, sWAKE_ACTIVE, sACK_DEASSERT = Value
  }

  val currentState = RegInit(State.sIDLE)
  val nextState = WireInit(currentState)
  currentState := nextState

  io.rdi.plWakeAck := false.B
  io.ctrl.ungateClocks := false.B

  switch(currentState) {
    is(State.sIDLE) {
      when(io.rdi.lpWakeReq) {
        nextState := State.sUNGATE
      }
    }
    // 提出解门控请求，等待 PHY 状态里的时钟稳定标志。
    is(State.sUNGATE) {
      io.ctrl.ungateClocks := true.B
      // Rule 2: Wait for clocks to be ready + bubble cycle
      when(io.ctrl.clocksUngatedAndStable) {
        nextState := State.sACK_ASSERT
      }
    }
    // 看到时钟稳定后切到下一状态拉高 ACK，回送唤醒已可用。
    is(State.sACK_ASSERT) {
      io.ctrl.ungateClocks := true.B
      io.rdi.plWakeAck := true.B
      nextState := State.sWAKE_ACTIVE
    }
    // 在 Adapter 撤销唤醒请求之前，继续保持时钟请求和 ACK。
    is(State.sWAKE_ACTIVE) {
      io.ctrl.ungateClocks := true.B
      io.rdi.plWakeAck := true.B
      // Rule 3: Wait for Adapter to drop Req first
      when(!io.rdi.lpWakeReq) {
        nextState := State.sACK_DEASSERT
      }
    }
    // 先看到 Adapter 请求下降，再撤 ACK 并回到空闲。
    is(State.sACK_DEASSERT) {
      // Drop ack only after req is low
      io.rdi.plWakeAck := false.B
      nextState := State.sIDLE
    }
  }
}
