/*
  Description:
    Bundles that are used within the LogPHY layer.
 */
package edu.berkeley.cs.uciedigital.logphy

import edu.berkeley.cs.uciedigital.sideband._
import edu.berkeley.cs.uciedigital.interfaces._
import chisel3._
import chisel3.util._

// 旁带控制由 LTSM 发出。allPacketsSent 则从旁带通道返回，表示发送已经排空。
class SidebandCtrlIO extends Bundle {
  val txEn = Output(Bool())
  val rxEn = Output(Bool())
  val rxTxMode = Output(SBRxTxMode())
  val sbReset = Output(Bool())
  val freezeAcceptingPackets = Output(Bool())
  val allPacketsSent = Input(
    Bool()
  ) // Used in TrainError to make all packets are sent
}

// data 的使能逐 lane 设置，时钟、valid 和 track 各自用一位控制。
class MainbandLaneCtrlIO(afeParams: AfeParams) extends Bundle {
  val txDataEn = Output(Vec(afeParams.mbLanes, Bool()))
  val txClkEn = Output(Bool())
  val txValidEn = Output(Bool())
  val txTrackEn = Output(Bool())
  val rxDataEn = Output(Vec(afeParams.mbLanes, Bool()))
  val rxClkEn = Output(Bool())
  val rxValidEn = Output(Bool())
  val rxTrackEn = Output(Bool())
}
// PLL 锁定从 PHY 返回。速率和电气空闲从 LTSM 送向 PHY。
class PhyCtrlIO extends Bundle {
  val pllLock = Input(Bool())
  val freqSel = Output(SpeedMode())
  val doElectricalIdleRx = Output(Bool())
  val doElectricalIdleTx = Output(Bool())
}

class SidebandLanes(sbMsgWidth: Int) extends Bundle {
  /*
    As of UCIe 3.0, for internal logPHY IOs, the sideband clock is only used
    in the deserializer, so it isn't included in internal routing.
   */
  val data = Bits(sbMsgWidth.W)
}

// LogPHY 内部旁带流转使用完整消息字。tx 是输出，rx 是输入，均用 valid/ready。
class SidebandLaneIO(sbParams: SidebandParams) extends Bundle {
  val tx = Decoupled(new SidebandLanes(sbParams.sbNodeMsgWidth))
  val rx = Flipped(Decoupled(new SidebandLanes(sbParams.sbNodeMsgWidth)))
}

// 一个并行主带字同时包含所有 data lane，以及该拍的 valid、时钟对和 track。
class MainbandLanes(mbNumLanes: Int, mbSerializerRatio: Int) extends Bundle {
  val data = Vec(mbNumLanes, Bits(mbSerializerRatio.W))
  val valid = Bits(mbSerializerRatio.W)
  val clkP = Bits(mbSerializerRatio.W)
  val clkN = Bits(mbSerializerRatio.W)
  val trk = Bits(mbSerializerRatio.W)
}

class MainbandLaneIO(afeParams: AfeParams) extends Bundle {
  val tx = Decoupled(
    new MainbandLanes(afeParams.mbLanes, afeParams.mbSerializerRatio)
  )
  val rx = Flipped(
    Decoupled(new MainbandLanes(afeParams.mbLanes, afeParams.mbSerializerRatio))
  )
}

// The two directions are not symmetric: `in` is sampled off the bump after the
// PHY's receiver, while `out` is the half rate pair feeding the sideband bump
// drivers, which do the 2:1 serialization themselves.
// 物理旁带 TX 提供半速率两相数据，PHY 发送端再做 2:1 串化。RX 提供收到的采样数据和前向时钟。
class SidebandPhyLinkIO(sbLinkWidth: Int) extends Bundle {
  val in = new Bundle {
    val bits = Input(UInt(sbLinkWidth.W))
    val fwClock = Input(UInt(1.W))
  }
  val out = new Bundle {
    val clk = Output(Clock())
    val d0 = Output(UInt(sbLinkWidth.W))
    val d1 = Output(UInt(sbLinkWidth.W))
    val fwClockD0 = Output(UInt(1.W))
    val fwClockD1 = Output(UInt(1.W))
  }
}

// PHY 返回 PLL 锁定、时钟稳定和 TX 自校准完成三类状态。
class PhyStatusFromPhyIO extends Bundle {
  val pllLock = Bool()
  val clocksUngatedAndStable = Bool()
  // TX self-calibration is done, which MBTRAIN.TXSELFCAL waits on.
  val txSelfCalDone = Bool()
}

// 这组使能、速率、相位和电气空闲控制直接送到下层 PHY。
class PhyControlToPhyIO(afeParams: AfeParams) extends Bundle {
  val mbTxDataEn = Vec(afeParams.mbLanes, Bool())
  val mbTxClkEn = Bool()
  val mbTxValidEn = Bool()
  val mbTxTrackEn = Bool()
  val mbRxDataEn = Vec(afeParams.mbLanes, Bool())
  val mbRxClkEn = Bool()
  val mbRxValidEn = Bool()
  val mbRxTrackEn = Bool()

  val sbTxDataEn = Bool()
  val sbTxClkEn = Bool()
  val sbRxDataEn = Bool()
  val sbRxClkEn = Bool()

  val freqSel = SpeedMode()
  val clockPhaseSelect = UInt(afeParams.clockPhaseSelBitWidth.W)
  val doElectricalIdleTx = Bool()
  val doElectricalIdleRx = Bool()
}

// 父状态机用 start 启动子状态机，子状态机回报子状态切换、错误和完成。
class SubFsmControlIO extends Bundle {
  val start = Input(Bool())
  val substateTransitioning = Output(Bool())
  val error = Output(Bool())
  val done = Output(Bool())
}

// 装载 MBINIT 参数交换涉及的速率、摆幅、时钟、功能位和模块 ID。
class PHYParamExchangeIO extends Bundle {
  val voltageSwing = Output(UInt(5.W))
  val maxDataRate = Output(UInt(4.W))
  val clockMode = Output(UInt(1.W))
  val clockPhase = Output(UInt(1.W))
  val ucieSx8 = Output(UInt(1.W))
  val sbFeatExt = Output(UInt(1.W))
  val txAdjRuntime = Output(UInt(1.W))
  val moduleId = Output(UInt(2.W))
}
