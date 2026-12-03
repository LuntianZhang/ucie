package edu.berkeley.cs.uciedigital.d2dadapter

import chisel3._
import chisel3.util._
import edu.berkeley.cs.uciedigital.interfaces._
import edu.berkeley.cs.uciedigital.sideband._

// 从链路状态机、FDI 接收握手和 RDI 暂停模块取得主带控制信号。
class D2DMainbandStateIO(
    val fdiParams: FdiParams,
    val rdiParams: RdiParams,
    val sbParams: SidebandParams
) extends Bundle {
  val d2dState = Input(RDIState()) // AdapterSM 提供的链路状态。
  val rxActiveReq = Input(Bool()) // AdapterSM 请求协议层开启接收。
  val rxActiveSts = Input(Bool()) // 协议层通过 FDI 确认接收已开启。
  val mainbandStallReq = Input(Bool()) // RDIStallHandler 请求主带发完缓存后暂停。
  val mainbandStallDone = Output(Bool()) // 回给 RDIStallHandler 的暂停完成信号。
}

object D2DMainbandTxStallState extends ChiselEnum {
  val running, draining, stalled = Value
}

class D2DMainbandModule(
    val fdiParams: FdiParams,
    val rdiParams: RdiParams,
    val sbParams: SidebandParams
) extends Module {
  val io = IO(new Bundle {
    val state = new D2DMainbandStateIO(fdiParams, rdiParams, sbParams)
    val rdi = new Bundle {
      // 发送方向：主带缓存将 lpIrdy、lpValid、lpData 送给 LogicalPhy，plTrdy 从 LogicalPhy 返回。
      val lpIrdy = Output(Bool())
      val lpValid = Output(Bool())
      val lpData = Output(Bits((8 * rdiParams.nBytes).W))
      val plTrdy = Input(Bool())

      // 接收方向：LogicalPhy 将 plValid 和 plData 送入主带。
      val plValid = Input(Bool())
      val plData = Input(Bits((8 * rdiParams.nBytes).W))
    }
    val fdi = new Bundle {
      // 发送方向：协议层将 lpIrdy、lpValid、lpData 送入主带，主带用 plTrdy 回复接收就绪。
      val lpIrdy = Input(Bool())
      val lpValid = Input(Bool())
      val lpData = Input(Bits((8 * fdiParams.nBytes).W))
      val plTrdy = Output(Bool())

      // 接收方向：主带将上一拍采样的 plValid 和 plData 送给协议层。
      val plValid = Output(Bool())
      val plData = Output(Bits((8 * fdiParams.nBytes).W))
    }
  })

  // 发送和接收各缓存一拍数据，对应的 FillReg 标记缓存内容是否有效。
  val dataBuffSntReg = Reg(Bits((8 * fdiParams.nBytes).W))
  val dataBuffSntFillReg = RegInit(false.B)
  val dataBuffRcvReg = Reg(Bits((8 * rdiParams.nBytes).W))
  val dataBuffRcvFillReg = RegInit(false.B)

  // 只有 Active 状态才处理 RDI 的暂停请求。
  val txStallStateReg = RegInit(D2DMainbandTxStallState.running)
  val txStallRequested =
    io.state.mainbandStallReq && (io.state.d2dState === RDIState.active)
  val txBufferEmpty = !dataBuffSntFillReg

  // 请求到达就停止接收新的 FDI 数据。发完已有数据并进入 stalled 后，才停止 RDI 发送。
  val stallBlocksFdiIngress =
    (txStallStateReg =/= D2DMainbandTxStallState.running) || txStallRequested
  val stallBlocksRdiTx = txStallStateReg === D2DMainbandTxStallState.stalled

  val txBeatSentToRdi =
    io.rdi.plTrdy && dataBuffSntFillReg && !stallBlocksRdiTx
  val txDrainComplete = txBufferEmpty || txBeatSentToRdi

  // 正常发送 -> 发完缓存 -> 暂停。撤销请求后恢复正常发送。
  switch(txStallStateReg) {
    is(D2DMainbandTxStallState.running) {
      when(txStallRequested) {
        txStallStateReg := D2DMainbandTxStallState.draining
      }
    }
    is(D2DMainbandTxStallState.draining) {
      when(!txStallRequested) {
        txStallStateReg := D2DMainbandTxStallState.running
      }.elsewhen(txDrainComplete) {
        txStallStateReg := D2DMainbandTxStallState.stalled
      }
    }
    is(D2DMainbandTxStallState.stalled) {
      when(!txStallRequested) {
        txStallStateReg := D2DMainbandTxStallState.running
      }
    }
  }

  // RDI 发送数据来自缓存。缓存有数据且尚未停发时，才拉高有效和发送就绪。
  io.rdi.lpData := dataBuffSntReg
  io.rdi.lpIrdy := dataBuffSntFillReg && !stallBlocksRdiTx
  io.rdi.lpValid := dataBuffSntFillReg && !stallBlocksRdiTx

  // 缓存为空，或 RDI 本拍取走旧数据时，可以接收 FDI 的下一拍数据。
  val canAcceptFdi =
    (!dataBuffSntFillReg || txBeatSentToRdi) && !stallBlocksFdiIngress
  val txBeatAcceptedFromFdi = canAcceptFdi && io.fdi.lpValid && io.fdi.lpIrdy
  io.fdi.plTrdy := canAcceptFdi

  io.state.mainbandStallDone := txStallStateReg === D2DMainbandTxStallState.stalled

  // 下游尚未取走的数据留在原处。旧数据出缓存和新数据入缓存可以同拍发生。
  dataBuffSntReg := dataBuffSntReg
  dataBuffSntFillReg := dataBuffSntFillReg
  when(!dataBuffSntFillReg) {
    when(txBeatAcceptedFromFdi) {
      dataBuffSntFillReg := true.B
      dataBuffSntReg := io.fdi.lpData
    }.otherwise {
      dataBuffSntFillReg := false.B
    }
  }.elsewhen(txBeatSentToRdi) {
    when(txBeatAcceptedFromFdi) {
      dataBuffSntFillReg := true.B
      dataBuffSntReg := io.fdi.lpData
    }.otherwise {
      dataBuffSntFillReg := false.B
    }
  }

  // Adapter 处于 Active，且 FDI 的接收请求和确认都为高时，才采样有效的 RDI 数据。
  val rxCaptureEnabled =
    (io.state.d2dState === RDIState.active) &&
      io.state.rxActiveReq &&
      io.state.rxActiveSts
  val rxBeatAcceptedFromRdi = io.rdi.plValid && rxCaptureEnabled

  // LogicalPhy -> 主带接收寄存器 -> 协议层。数据和有效位在下一拍从 FDI 输出。
  io.fdi.plData := dataBuffRcvReg
  io.fdi.plValid := dataBuffRcvFillReg

  dataBuffRcvReg := dataBuffRcvReg
  when(rxBeatAcceptedFromRdi) {
    dataBuffRcvReg := io.rdi.plData
  }

  dataBuffRcvFillReg := rxBeatAcceptedFromRdi
}
