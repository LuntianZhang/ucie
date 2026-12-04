package edu.berkeley.cs.uciedigital.logphy

import edu.berkeley.cs.uciedigital.sideband._
import edu.berkeley.cs.uciedigital.interfaces._
import chisel3._
import chisel3.layer.{Layer, LayerConfig, block}
import chisel3.layers.Verification
import chisel3.util._

// 把 LTSM 的训练状态、Adapter 的 RDI 请求和三类握手汇合起来，输出上层看到的 RDI 状态。
class RDIController(sbParams: SidebandParams) extends Module {
  val io = IO(new Bundle {
    val rdi = new Bundle {
      val lpStateReq = Input(RDIStateReq())
      val lpWakeReq = Input(Bool())
      val lpClkAck = Input(Bool())
      val lpStallAck = Input(Bool())
      val plWakeAck = Output(Bool())
      val plClkReq = Output(Bool())
      val plStallReq = Output(Bool())
      val plStateSts = Output(RDIState())
      val plInbandPres = Output(Bool())
    }
    val sbLaneIo = new SidebandLaneIO(sbParams)
    val ltsmState = Input(LTState())
    val doRdiBringup = Input(Bool())
    val doingRdiBringup = Output(Bool())
    val trainingTimeout = Input(Bool())
    val validFramingError = Input(Bool())
    val cfgSidebandActive = Input(Bool())
    val plPhyInRecenter = Input(Bool())
    val clocksUngatedAndStable = Input(Bool())
    val ungateClocks = Output(Bool())
  })

  // Adapter 主动发唤醒请求，等 PHY 报告时钟稳定后再返回唤醒确认。
  val wakeResponder = Module(new RDIWakeHandshakeResponder())
  wakeResponder.io.rdi.lpWakeReq := io.rdi.lpWakeReq
  wakeResponder.io.ctrl.clocksUngatedAndStable := io.clocksUngatedAndStable
  io.rdi.plWakeAck := wakeResponder.io.rdi.plWakeAck
  io.ungateClocks := wakeResponder.io.ctrl.ungateClocks

  val rdiStateMachine = Module(new RDIStateMachine(sbParams))
  val currentState = rdiStateMachine.io.rdi.plStateSts
  // 物理训练到 LINKINIT 时，在 RDI 仍为 Reset 的情况下替换为 Active 请求。
  val shouldForceBringupActive = (currentState === RDIState.reset) &&
    (io.doRdiBringup || (io.ltsmState === LTState.sLINKINIT))
  val effectiveLpStateReq =
    Mux(shouldForceBringupActive, RDIStateReq.active, io.rdi.lpStateReq)

  val currentStateIsResetOrPm =
    (currentState === RDIState.reset) || (currentState === RDIState.activePmNak)
  val localStateTransitionRequested = effectiveLpStateReq =/= RDIStateReq.nop
  val mustHoldClocksUntilStateChanges =
    currentStateIsResetOrPm && localStateTransitionRequested
  val activeLifetimeClockNeed =
    (io.ltsmState === LTState.sACTIVE) && rdiStateMachine.io.sidebandBusy
  // 启动、训练重定心和旁带事务等条件会保持时钟请求，避免交互中途停钟。
  val keepClockRequested =
    io.doRdiBringup ||
      (io.ltsmState === LTState.sLINKINIT) ||
      io.plPhyInRecenter ||
      activeLifetimeClockNeed ||
      mustHoldClocksUntilStateChanges ||
      io.cfgSidebandActive ||
      io.trainingTimeout ||
      rdiStateMachine.io.sidebandBusy

  val clockRequester = Module(new RDIClockHandshakeRequester())
  clockRequester.io.ctrl.startHandshake := keepClockRequested
  clockRequester.io.ctrl.releaseReq := !keepClockRequested
  clockRequester.io.rdi.lpClkAck := io.rdi.lpClkAck
  io.rdi.plClkReq := clockRequester.io.rdi.plClkReq

  val stallRequester = Module(new RDIStallRequester())
  val framingErrorInActive =
    (io.ltsmState === LTState.sACTIVE) && io.validFramingError

  // 向 RDI 状态机提供进入 Active 所需的唤醒和时钟准备条件。
  val activeBringupReady =
    (wakeResponder.io.rdi.plWakeAck || !io.rdi.lpWakeReq) &&
      (clockRequester.io.ctrl.doneHandshake || io.rdi.lpClkAck || !keepClockRequested)

  // ACTIVE 帧错误或部分 RDI 状态请求产生暂停需求，暂停握手单独维护。
  val holdUpperLayerStall =
    framingErrorInActive ||
      ((currentState === RDIState.active) &&
        ((effectiveLpStateReq === RDIStateReq.retrain) ||
          (effectiveLpStateReq === RDIStateReq.linkReset) ||
          (effectiveLpStateReq === RDIStateReq.disabled) ||
          (effectiveLpStateReq === RDIStateReq.l1) ||
          (effectiveLpStateReq === RDIStateReq.l2)))

  stallRequester.io.ctrl.startStall := holdUpperLayerStall && !stallRequester.io.ctrl.isStalled
  stallRequester.io.ctrl.releaseStall := !holdUpperLayerStall && (currentState =/= RDIState.active)
  stallRequester.io.rdi.lpStallAck := io.rdi.lpStallAck
  io.rdi.plStallReq := stallRequester.io.rdi.plStallReq

  rdiStateMachine.io.rdi.lpStateReq := effectiveLpStateReq
  rdiStateMachine.io.rdi.plWakeAck := activeBringupReady
  rdiStateMachine.io.trainingTimeout := io.trainingTimeout

  val requesterSbLane = Wire(new SidebandLaneIO(sbParams))
  val responderSbLane = Wire(new SidebandLaneIO(sbParams))
  val inbandPresent = RegInit(false.B)

  requesterSbLane.rx.valid := io.sbLaneIo.rx.valid
  requesterSbLane.rx.bits := io.sbLaneIo.rx.bits

  responderSbLane.rx.valid := io.sbLaneIo.rx.valid
  responderSbLane.rx.bits := io.sbLaneIo.rx.bits

  rdiStateMachine.io.requesterSbLaneIo <> requesterSbLane
  rdiStateMachine.io.responderSbLaneIo <> responderSbLane

  block(Verification) {
    block(Verification.Assert) {
      val activeReaderClients = PopCount(
        Seq(
          requesterSbLane.rx.ready,
          responderSbLane.rx.ready
        )
      )
      assert(
        activeReaderClients <= 1.U,
        "FATAL: Multiple RDI sideband subclients asserted RX ready in the same cycle"
      )
      // A prerequisite for entering ACTIVE, not an invariant across it.
      when(
        (currentState === RDIState.active) &&
          !RegNext(currentState === RDIState.active, false.B)
      ) {
        assert(
          activeBringupReady,
          "FATAL: RDI ACTIVE requires wake and clock prerequisites to be complete"
        )
      }
      when((currentState === RDIState.reset) && io.rdi.plInbandPres) {
        assert(
          clockRequester.io.rdi.plClkReq || clockRequester.io.ctrl.doneHandshake,
          "FATAL: pl_inband_pres assertion in RESET must be covered by the clock handshake"
        )
      }
      when(
        mustHoldClocksUntilStateChanges && RegNext(
          mustHoldClocksUntilStateChanges,
          false.B
        )
      ) {
        assert(
          clockRequester.io.rdi.plClkReq,
          "FATAL: pl_clk_req must remain asserted while leaving RESET/PM states"
        )
      }
      when(
        rdiStateMachine.io.sidebandBusy && RegNext(
          rdiStateMachine.io.sidebandBusy,
          false.B
        )
      ) {
        assert(
          clockRequester.io.rdi.plClkReq,
          "FATAL: Sideband traffic to the Adapter must be covered by the clock handshake"
        )
      }
      when(io.cfgSidebandActive && RegNext(io.cfgSidebandActive, false.B)) {
        assert(
          clockRequester.io.rdi.plClkReq,
          "FATAL: RDI cfg sideband activity must be covered by the clock handshake"
        )
      }
      when(stallRequester.io.ctrl.startStall && io.validFramingError) {
        assert(
          io.ltsmState === LTState.sACTIVE,
          "FATAL: Framing-error-triggered stall is only valid while LT is ACTIVE"
        )
      }
      assert(
        (currentState =/= RDIState.l1) && (currentState =/= RDIState.l2),
        "FATAL: PM entry is not implemented in the RDI controller"
      )
    }
  }

  io.sbLaneIo.rx.ready := requesterSbLane.rx.ready || responderSbLane.rx.ready

  // Requester 和 Responder 都可发链路管理消息，用轮询仲裁共享一条 TX 路。
  val txArbiter = Module(new RRArbiter(chiselTypeOf(io.sbLaneIo.tx.bits), 2))
  txArbiter.io.in(0) <> requesterSbLane.tx
  txArbiter.io.in(1) <> responderSbLane.tx
  io.sbLaneIo.tx <> txArbiter.io.out

  when(
    (io.ltsmState === LTState.sRESET) || (io.ltsmState === LTState.sTRAINERROR)
  ) {
    // 物理 RESET 或 TRAINERROR 清掉主带存在标志，LINKINIT 或 ACTIVE 将其置位。
    inbandPresent := false.B
  }.elsewhen(
    (io.ltsmState === LTState.sLINKINIT) || (io.ltsmState === LTState.sACTIVE)
  ) {
    inbandPresent := true.B
  }

  io.rdi.plStateSts := currentState
  io.rdi.plInbandPres := inbandPresent
  io.doingRdiBringup := shouldForceBringupActive || (currentState === RDIState.reset &&
    effectiveLpStateReq === RDIStateReq.active)
}
