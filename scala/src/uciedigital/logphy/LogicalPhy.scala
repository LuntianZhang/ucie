package edu.berkeley.cs.uciedigital.logphy

import edu.berkeley.cs.uciedigital.interfaces._
import edu.berkeley.cs.uciedigital.sideband._
import chisel3._
import chisel3.layer.{Layer, LayerConfig, block}
import chisel3.layers.Verification
import chisel3.util._

// ============================================================================================
// Bundles
// ============================================================================================
class LogicalPhySidebandStatusIO extends Bundle {
  val sbParityErrSeen = Output(Bool())
  val sbRxPriorityQueuesFullSeen = Output(Bool())
  val sbDeserializerTimedoutSeen = Output(Bool())
  val sbInvalidRouteUpperSeen = Output(Bool())
  val sbInvalidRouteCurrSeen = Output(Bool())
  val sbInvalidRouteLowerSeen = Output(Bool())
  val sbUnhandledCurrentLayerMsgSeen = Output(Bool())
  val sbFirstFaultValid = Output(Bool())
  val sbFirstFaultOpcode = Output(UInt(5.W))
  val sbFirstFaultHeader = Output(UInt(64.W))
}

class LogicalPhyCtrlIO(retryW: Int, afeParams: AfeParams) extends Bundle {
  val pwrGood = Input(Bool())
  val retryTrainingAmt = Input(UInt(retryW.W))
  val localPhyParamSettings = Flipped(Valid(new PHYParamExchangeIO()))
  val linkTrainingParameters = new LinkOperationParameters()
  val swStartLinkTraining = Input(Bool())
  val swRetrainRequest = Input(Bool())
  val linkOpParamOverride = Input(Bool())
  val clockPhaseSelect = Input(UInt(afeParams.clockPhaseSelBitWidth.W))
  val maxErrorThresholdPerLane = Input(UInt(16.W))
  val changeInRuntimeLinkCtrlRegsDetected = Input(Bool())
  val runtimeLinkCtrlBusyBit = Input(Bool())
  val runtimeRequestForRepair = Input(Bool())
}

class LogicalPhyStatusIO extends Bundle {
  val ltState = Output(LTState())
  val currentState = Output(LTSMState())
  val trainingTimedout = Output(Bool())
  val fatalTrainingError = Output(Bool())
  val negotiatedPhyParamSettings = Valid(new PHYParamExchangeIO())
  val linkWidth = Output(LinkWidth())
  val freqSel = Output(SpeedMode())
  val doLaneReversal = Output(Bool())
  val widthDegraded = Output(Bool())
  val txLaneMask = Output(UInt(16.W))
  val rxLaneMask = Output(UInt(16.W))
  val remoteRequestingTrainError = Output(Bool())
  val sideband = new LogicalPhySidebandStatusIO()
}

class LogicalPhyAnalogIO(afeParams: AfeParams, sbParams: SidebandParams)
    extends Bundle {
  val mainband = new MainbandLaneIO(afeParams)
  val sidebandLink = new SidebandPhyLinkIO(sbParams.sbLinkWidth)
  val status = Input(new PhyStatusFromPhyIO())
  val ctrl = Output(new PhyControlToPhyIO(afeParams))
}

// ============================================================================================
// Module
// ============================================================================================
// LogPHY 位于 D2D Adapter 与 PHY 之间。RDI 给上层传数据和状态，analog 接 PHY 的主带、旁带和控制信号。
class LogicalPhy(
    afeParams: AfeParams = new AfeParams(),
    sbParams: SidebandParams = new SidebandParams(),
    rdiParams: RdiParams = RdiParams(64, 32),
    retryW: Int = 10,
    desTimeoutCycles: Int = 512,
    queueDepths: SidebandPriorityQueueDepths = SidebandPriorityQueueDepths()
)(implicit sim: Boolean = false)
    extends Module {
  // Current integration target is Standard Package operation in Streaming RAW mode only.
  val io = IO(new Bundle {
    val rdi = new Rdi(rdiParams)
    val ctrl = new LogicalPhyCtrlIO(retryW, afeParams)
    val status = new LogicalPhyStatusIO()
    val analog = new LogicalPhyAnalogIO(afeParams, sbParams)
  })

  // LTSM 决定训练阶段，RDI 控制器协调 Adapter 状态，主带控制器负责业务数据的拆拍和拼接。
  val ltsm = Module(
    new LinkTrainingSM(sbParams, afeParams, retryW)(sim)
  )
  val rdiController = Module(new RDIController(sbParams))
  val mainbandLaneController = Module(
    new MainbandLaneController(afeParams, rdiParams)
  )
  val patternReader = Module(new PatternReader(afeParams))
  val patternWriter = Module(new PatternWriter(afeParams))
  val phyControlTranslator = Module(new PhyControlSignalTranslator(afeParams))
  val phyLaneTrainer = Module(new PhyLaneTrainer(afeParams))
  val scrambler = Module(new UcieLFSR(afeParams))
  val descrambler = Module(new UcieLFSR(afeParams))
  val logPhySidebandChannel =
    withReset(reset.asBool || ltsm.io.sbCtrlIo.sbReset) {
      Module(
        new LogPhySidebandChannel(
          sbMsgWidth = sbParams.sbNodeMsgWidth,
          sbLinkWidth = sbParams.sbLinkWidth,
          rdiNcWidth = rdiParams.ncWidth,
          numCredits = sbParams.maxCrd,
          desTimeoutCycles = desTimeoutCycles,
          queueDepths = queueDepths
        )
      )
    }

  // ============================================================================================
  // Control/status wiring
  // ============================================================================================
  // 寄存器侧提供训练条件和软件请求，状态侧回报训练阶段、协商结果及两个方向的可用 lane。
  ltsm.io.pwrGood := io.ctrl.pwrGood
  ltsm.io.retryTrainingAmt := io.ctrl.retryTrainingAmt
  ltsm.io.localPhyParamSettings <> io.ctrl.localPhyParamSettings
  ltsm.io.linkTrainingParameters <> io.ctrl.linkTrainingParameters
  ltsm.io.swStartLinkTraining := io.ctrl.swStartLinkTraining
  ltsm.io.swRetrainRequest := io.ctrl.swRetrainRequest
  ltsm.io.linkOpParamOverride := io.ctrl.linkOpParamOverride
  ltsm.io.maxErrorThresholdPerLane := io.ctrl.maxErrorThresholdPerLane
  ltsm.io.changeInRuntimeLinkCtrlRegsDetected := io.ctrl.changeInRuntimeLinkCtrlRegsDetected
  ltsm.io.runtimeLinkCtrlBusyBit := io.ctrl.runtimeLinkCtrlBusyBit
  ltsm.io.runtimeRequestForRepair := io.ctrl.runtimeRequestForRepair

  io.status.ltState := ltsm.io.ltState
  io.status.currentState := ltsm.io.currentState
  io.status.trainingTimedout := ltsm.io.trainingTimedout
  io.status.fatalTrainingError := ltsm.io.fatalTrainingError
  io.status.negotiatedPhyParamSettings := ltsm.io.negotiatedPhyParamSettings
  io.status.freqSel := ltsm.io.phyCtrlIo.freqSel
  io.status.doLaneReversal := ltsm.io.doLaneReversal
  io.status.widthDegraded := ltsm.io.widthDegraded
  io.status.txLaneMask := ltsm.io.txLaneMask
  io.status.rxLaneMask := ltsm.io.rxLaneMask
  io.status.remoteRequestingTrainError := ltsm.io.remoteRequestingTrainError

  phyLaneTrainer.io.phyTrainIo <> ltsm.io.phyTrainIo

  // ============================================================================================
  // RDI control and sideband cfg path
  // ============================================================================================
  // 训练或重训期间向 Adapter 报告 PHY 正在调整。LINKINIT 单独通过 doRdiBringup 启动 RDI 状态交换。
  val phyInRecenter =
    (ltsm.io.ltState === LTState.sSBINIT) ||
      (ltsm.io.ltState === LTState.sMBINIT) ||
      (ltsm.io.ltState === LTState.sMBTRAIN) ||
      (ltsm.io.ltState === LTState.sPHYRETRAIN)

  rdiController.io.rdi.lpStateReq := io.rdi.lpStateReq
  rdiController.io.rdi.lpWakeReq := io.rdi.lpWakeReq
  rdiController.io.rdi.lpClkAck := io.rdi.lpClkAck
  rdiController.io.rdi.lpStallAck := io.rdi.lpStallAck
  rdiController.io.ltsmState := ltsm.io.ltState
  rdiController.io.doRdiBringup := ltsm.io.rdi.doRdiBringup
  ltsm.io.rdi.doingRdiBringUp := rdiController.io.doingRdiBringup
  rdiController.io.trainingTimeout := ltsm.io.trainingTimedout || ltsm.io.forceRdiLinkError
  rdiController.io.plPhyInRecenter := phyInRecenter
  rdiController.io.cfgSidebandActive := logPhySidebandChannel.io.rdi.activity
  rdiController.io.clocksUngatedAndStable := phyControlTranslator.io.toDigital.clocksUngatedAndStable

  ltsm.io.rdi.plStateSts := rdiController.io.rdi.plStateSts
  ltsm.io.rdi.lpStateReq := io.rdi.lpStateReq

  // RDI 配置片段与 valid 同向传输，credit 沿反方向归还。本层训练报文走 layer 端口。
  logPhySidebandChannel.io.rdi.in.valid := io.rdi.lpCfgVld
  logPhySidebandChannel.io.rdi.in.bits := io.rdi.lpCfg
  logPhySidebandChannel.io.rdi.txCreditReturn := io.rdi.lpCfgCrd

  io.rdi.plCfg := logPhySidebandChannel.io.rdi.out.bits
  io.rdi.plCfgVld := logPhySidebandChannel.io.rdi.out.valid
  io.rdi.plCfgCrd := logPhySidebandChannel.io.rdi.rxCreditReturn

  // ============================================================================================
  // Sideband packet arbitration
  // ============================================================================================
  // 本层报文先经过一级队列，再由训练状态机和 RDI 控制器各自匹配。两边都不接收时，仍出队并记下错误。
  val sidebandRxQueue = Module(
    new Queue(UInt(sbParams.sbNodeMsgWidth.W), 1, pipe = true, flow = false)
  )
  sidebandRxQueue.io.enq <> logPhySidebandChannel.io.layer.out

  val sidebandRxReadyLtsm = WireDefault(false.B)
  val sidebandRxReadyRdi = WireDefault(false.B)
  val sidebandRxUnhandled = WireDefault(false.B)

  ltsm.io.sbLaneIo.rx.valid := sidebandRxQueue.io.deq.valid
  ltsm.io.sbLaneIo.rx.bits.data := sidebandRxQueue.io.deq.bits
  // In RESET the LTSM takes every word, listening for the SBINIT clock
  // pattern. A link management request for the RDI is still the RDI's: the
  // remote reports a link error to a die that has gone back to RESET, or never
  // left it. So there, and only there, the RDI controller goes first.
  sidebandRxReadyLtsm := ltsm.io.sbLaneIo.rx.ready &&
    !((ltsm.io.ltState === LTState.sRESET) &&
      rdiController.io.sbLaneIo.rx.ready)

  rdiController.io.sbLaneIo.rx.valid := sidebandRxQueue.io.deq.valid
  rdiController.io.sbLaneIo.rx.bits.data := sidebandRxQueue.io.deq.bits
  sidebandRxReadyRdi := rdiController.io.sbLaneIo.rx.ready

  sidebandRxUnhandled := sidebandRxQueue.io.deq.valid && !sidebandRxReadyLtsm && !sidebandRxReadyRdi

  val sbParityErrSeen = RegInit(false.B)
  val sbRxPriorityQueuesFullSeen = RegInit(false.B)
  val sbDeserializerTimedoutSeen = RegInit(false.B)
  val sbInvalidRouteUpperSeen = RegInit(false.B)
  val sbInvalidRouteCurrSeen = RegInit(false.B)
  val sbInvalidRouteLowerSeen = RegInit(false.B)
  val sbUnhandledCurrentLayerMsgSeen = RegInit(false.B)
  val sbFirstFaultValid = RegInit(false.B)
  val sbFirstFaultOpcode = RegInit(0.U(5.W))
  val sbFirstFaultHeader = RegInit(0.U(64.W))

  when(logPhySidebandChannel.io.layer.status.sbParityErr) {
    sbParityErrSeen := true.B
  }
  when(logPhySidebandChannel.io.layer.status.rxPriorityQueuesFull) {
    sbRxPriorityQueuesFullSeen := true.B
  }
  when(logPhySidebandChannel.io.layer.status.desTimedout) {
    sbDeserializerTimedoutSeen := true.B
  }
  when(logPhySidebandChannel.io.layer.status.invalidRouteUpper) {
    sbInvalidRouteUpperSeen := true.B
  }
  when(logPhySidebandChannel.io.layer.status.invalidRouteCurr) {
    sbInvalidRouteCurrSeen := true.B
  }
  when(logPhySidebandChannel.io.layer.status.invalidRouteLower) {
    sbInvalidRouteLowerSeen := true.B
  }
  when(sidebandRxUnhandled) {
    sbUnhandledCurrentLayerMsgSeen := true.B
  }

  block(Verification) {
    block(Verification.Assert) {
      assert(
        PopCount(Seq(sidebandRxReadyLtsm, sidebandRxReadyRdi)) <= 1.U,
        "FATAL: Multiple LogicalPhy sideband consumers asserted RX ready in the same cycle"
      )
    }
    block(Verification.Cover) {
      cover(sidebandRxUnhandled)
    }
  }

  sidebandRxQueue.io.deq.ready := sidebandRxReadyLtsm || sidebandRxReadyRdi || sidebandRxUnhandled

  // 训练报文和 RDI 链路管理报文轮询仲裁，进入一级队列后再交给旁带通道。
  val sidebandTxArbiter = Module(
    new RRArbiter(UInt(sbParams.sbNodeMsgWidth.W), 2)
  )
  sidebandTxArbiter.io.in(0).valid := ltsm.io.sbLaneIo.tx.valid
  sidebandTxArbiter.io.in(0).bits := ltsm.io.sbLaneIo.tx.bits.data
  ltsm.io.sbLaneIo.tx.ready := sidebandTxArbiter.io.in(0).ready

  sidebandTxArbiter.io.in(1).valid := rdiController.io.sbLaneIo.tx.valid
  sidebandTxArbiter.io.in(1).bits := rdiController.io.sbLaneIo.tx.bits.data
  rdiController.io.sbLaneIo.tx.ready := sidebandTxArbiter.io.in(1).ready

  val sidebandTxQueue = Module(
    new Queue(UInt(sbParams.sbNodeMsgWidth.W), 1, pipe = true, flow = false)
  )
  sidebandTxQueue.io.enq <> sidebandTxArbiter.io.out
  logPhySidebandChannel.io.layer.in <> sidebandTxQueue.io.deq

  // 首次故障只锁存一次。未处理的 RX 报文和本层 TX 路由错误可以提供报文头。
  val firstFaultSeen = WireDefault(
    sidebandRxUnhandled ||
      logPhySidebandChannel.io.layer.status.invalidRouteCurr ||
      logPhySidebandChannel.io.layer.status.invalidRouteUpper ||
      logPhySidebandChannel.io.layer.status.invalidRouteLower ||
      logPhySidebandChannel.io.layer.status.sbParityErr ||
      logPhySidebandChannel.io.layer.status.rxPriorityQueuesFull ||
      logPhySidebandChannel.io.layer.status.desTimedout
  )
  val firstFaultPacket = WireDefault(0.U(sbParams.sbNodeMsgWidth.W))
  when(sidebandRxUnhandled) {
    firstFaultPacket := sidebandRxQueue.io.deq.bits
  }.elsewhen(logPhySidebandChannel.io.layer.status.invalidRouteCurr) {
    firstFaultPacket := sidebandTxQueue.io.deq.bits
  }

  when(!sbFirstFaultValid && firstFaultSeen) {
    sbFirstFaultValid := true.B
    sbFirstFaultOpcode := firstFaultPacket(4, 0)
    sbFirstFaultHeader := firstFaultPacket(63, 0)
  }

  logPhySidebandChannel.io.link.ctrl.txMode := ltsm.io.sbCtrlIo.rxTxMode
  logPhySidebandChannel.io.link.ctrl.rxMode := ltsm.io.sbCtrlIo.rxTxMode
  logPhySidebandChannel.io.link.ctrl.freezeAcceptingPackets := ltsm.io.sbCtrlIo.freezeAcceptingPackets
  ltsm.io.sbCtrlIo.allPacketsSent := logPhySidebandChannel.io.link.ctrl.allPacketsSent

  io.analog.sidebandLink.out.clk := logPhySidebandChannel.io.link.out.clk
  io.analog.sidebandLink.out.d0 := logPhySidebandChannel.io.link.out.d0
  io.analog.sidebandLink.out.d1 := logPhySidebandChannel.io.link.out.d1
  io.analog.sidebandLink.out.fwClockD0 :=
    logPhySidebandChannel.io.link.out.fwClockD0
  io.analog.sidebandLink.out.fwClockD1 :=
    logPhySidebandChannel.io.link.out.fwClockD1
  logPhySidebandChannel.io.link.in.bits := io.analog.sidebandLink.in.bits
  logPhySidebandChannel.io.link.in.fwClock := io.analog.sidebandLink.in.fwClock

  io.status.sideband.sbParityErrSeen := sbParityErrSeen
  io.status.sideband.sbRxPriorityQueuesFullSeen := sbRxPriorityQueuesFullSeen
  io.status.sideband.sbDeserializerTimedoutSeen := sbDeserializerTimedoutSeen
  io.status.sideband.sbInvalidRouteUpperSeen := sbInvalidRouteUpperSeen
  io.status.sideband.sbInvalidRouteCurrSeen := sbInvalidRouteCurrSeen
  io.status.sideband.sbInvalidRouteLowerSeen := sbInvalidRouteLowerSeen
  io.status.sideband.sbUnhandledCurrentLayerMsgSeen := sbUnhandledCurrentLayerMsgSeen
  io.status.sideband.sbFirstFaultValid := sbFirstFaultValid
  io.status.sideband.sbFirstFaultOpcode := sbFirstFaultOpcode
  io.status.sideband.sbFirstFaultHeader := sbFirstFaultHeader

  // ============================================================================================
  // PHY control translation
  // ============================================================================================
  // 把 lane 使能、速率、电气空闲和软件相位设置接到 PHY，再把 PHY 状态送回数字侧。
  phyControlTranslator.io.fromDigital.mbCtrlIo.txDataEn := ltsm.io.mbCtrlIo.txDataEn
  phyControlTranslator.io.fromDigital.mbCtrlIo.txClkEn := ltsm.io.mbCtrlIo.txClkEn
  phyControlTranslator.io.fromDigital.mbCtrlIo.txValidEn := ltsm.io.mbCtrlIo.txValidEn
  phyControlTranslator.io.fromDigital.mbCtrlIo.txTrackEn := ltsm.io.mbCtrlIo.txTrackEn
  phyControlTranslator.io.fromDigital.mbCtrlIo.rxDataEn := ltsm.io.mbCtrlIo.rxDataEn
  phyControlTranslator.io.fromDigital.mbCtrlIo.rxClkEn := ltsm.io.mbCtrlIo.rxClkEn
  phyControlTranslator.io.fromDigital.mbCtrlIo.rxValidEn := ltsm.io.mbCtrlIo.rxValidEn
  phyControlTranslator.io.fromDigital.mbCtrlIo.rxTrackEn := ltsm.io.mbCtrlIo.rxTrackEn
  phyControlTranslator.io.fromDigital.sbCtrlIo.txDataEn := ltsm.io.sbCtrlIo.txEn
  phyControlTranslator.io.fromDigital.sbCtrlIo.txClkEn := ltsm.io.sbCtrlIo.txEn
  phyControlTranslator.io.fromDigital.sbCtrlIo.rxDataEn := ltsm.io.sbCtrlIo.rxEn
  phyControlTranslator.io.fromDigital.sbCtrlIo.rxClkEn := ltsm.io.sbCtrlIo.rxEn
  phyControlTranslator.io.fromDigital.freqSel := ltsm.io.phyCtrlIo.freqSel
  phyControlTranslator.io.fromDigital.clockPhaseSelect := io.ctrl.clockPhaseSelect
  phyControlTranslator.io.fromDigital.doElectricalIdleTx := ltsm.io.phyCtrlIo.doElectricalIdleTx
  phyControlTranslator.io.fromDigital.doElectricalIdleRx := ltsm.io.phyCtrlIo.doElectricalIdleRx
  phyControlTranslator.io.fromPhy := io.analog.status
  io.analog.ctrl := phyControlTranslator.io.toPhy

  ltsm.io.phyCtrlIo.pllLock := phyControlTranslator.io.toDigital.pllLock
  phyLaneTrainer.io.txSelfCalDone := phyControlTranslator.io.toDigital.txSelfCalDone

  // TODO: Route this to a future digital power-management / clock-control block.
  dontTouch(rdiController.io.ungateClocks)

  // ============================================================================================
  // Scramblers/Descrambler
  // ============================================================================================
  patternWriter.io.txLfsrCtrl.pattern := scrambler.io.lfsrOutput
  patternReader.io.rxLfsrCtrl.pattern := descrambler.io.lfsrOutput

  // 训练时由 pattern 模块控制 LFSR。业务阶段只在实际发送或接收有效 lane 字时推进，空闲拍跳过。
  val isActive = ltsm.io.ltState === LTState.sACTIVE
  val txTrainingLfsrActive = patternWriter.io.txLfsrCtrl.valid
  val txRuntimeIncrement =
    mainbandLaneController.io.mbLanes.tx.valid &&
      mainbandLaneController.io.mbLanes.tx.ready && isActive
  val scramblerIncrement = Mux(
    txTrainingLfsrActive,
    patternWriter.io.txLfsrCtrl.increment,
    txRuntimeIncrement
  )
  val scramblerReset =
    ltsm.io.scramblerReset || patternWriter.io.txLfsrCtrl.resetLfsr

  scrambler.io.increment := VecInit(
    Seq.fill(afeParams.mbLanes)(scramblerIncrement)
  )
  scrambler.io.resetLfsr := VecInit(Seq.fill(afeParams.mbLanes)(scramblerReset))

  val rxRuntimeIncrement =
    mainbandLaneController.io.ctrl.rxWordAccepted && isActive
  val descramblerIncrement = Mux(
    isActive,
    rxRuntimeIncrement,
    patternReader.io.rxLfsrCtrl.increment
  )
  val descramblerReset =
    ltsm.io.scramblerReset || patternReader.io.rxLfsrCtrl.resetLfsr

  descrambler.io.increment := VecInit(
    Seq.fill(afeParams.mbLanes)(descramblerIncrement)
  )
  descrambler.io.resetLfsr := VecInit(
    Seq.fill(afeParams.mbLanes)(descramblerReset)
  )

  // ============================================================================================
  // Pattern engine and runtime mainband path
  // ============================================================================================
  patternWriter.io.interfaceIo <> ltsm.io.patternWriterIo
  patternReader.io.interfaceIo <> ltsm.io.patternReaderIo

  // 训练 reader 直接观察 PHY 的原始 lane 字，业务接收单独做解扰和 RDI 字节拼接。
  val rawRxLaneBits = Wire(
    new MainbandLanes(afeParams.mbLanes, afeParams.mbSerializerRatio)
  )
  rawRxLaneBits := Mux(
    io.analog.mainband.rx.valid,
    io.analog.mainband.rx.bits,
    0.U.asTypeOf(chiselTypeOf(io.analog.mainband.rx.bits))
  )
  patternReader.io.mbRxLaneIo := rawRxLaneBits
  patternReader.io.mbRxValid := io.analog.mainband.rx.valid

  val rdiStateSts = rdiController.io.rdi.plStateSts
  val canAcceptLpIrdy = rdiStateSts =/= RDIState.reset

  mainbandLaneController.io.rdi.tx.lpIrdy := io.rdi.lpIrdy && isActive && canAcceptLpIrdy
  mainbandLaneController.io.rdi.tx.lpValid := io.rdi.lpValid && isActive
  mainbandLaneController.io.rdi.tx.lpData := io.rdi.lpData
  mainbandLaneController.io.ctrl.localTxFunctionalLanes := ltsm.io.localTxFunctionalLanes
  mainbandLaneController.io.ctrl.localRxFunctionalLanes := ltsm.io.remoteTxFunctionalLanes
  mainbandLaneController.io.mbLanes.tx.ready := io.analog.mainband.tx.ready && isActive

  val activeTxLaneMask = PatternLaneMap.decodeLaneMap(
    ltsm.io.localTxFunctionalLanes,
    afeParams.mbLanes
  )
  val activeRxLaneMask = PatternLaneMap.decodeLaneMap(
    ltsm.io.remoteTxFunctionalLanes,
    afeParams.mbLanes
  )

  // 逐 lane 对业务数据做异或扰码，屏蔽不可用 lane。时钟、valid 和 track 字段沿用主带控制器的值。
  val scrambledTxBits = Wire(
    chiselTypeOf(mainbandLaneController.io.mbLanes.tx.bits)
  )
  scrambledTxBits := mainbandLaneController.io.mbLanes.tx.bits
  for (lane <- 0 until afeParams.mbLanes) {
    scrambledTxBits.data(lane) := Mux(
      activeTxLaneMask(lane),
      mainbandLaneController.io.mbLanes.tx.bits.data(lane) ^ scrambler.io
        .lfsrOutput(lane),
      0.U
    )
  }

  val txLaneReversalEnabled = ltsm.io.doLaneReversal

  val descrambledRxBits = Wire(
    new MainbandLanes(afeParams.mbLanes, afeParams.mbSerializerRatio)
  )
  descrambledRxBits := io.analog.mainband.rx.bits
  for (lane <- 0 until afeParams.mbLanes) {
    descrambledRxBits.data(lane) := Mux(
      activeRxLaneMask(lane),
      io.analog.mainband.rx.bits.data(lane) ^ descrambler.io.lfsrOutput(lane),
      0.U
    )
  }
  mainbandLaneController.io.mbLanes.rx.valid := io.analog.mainband.rx.valid && isActive
  mainbandLaneController.io.mbLanes.rx.bits := descrambledRxBits
  io.analog.mainband.rx.ready := Mux(
    isActive,
    mainbandLaneController.io.mbLanes.rx.ready,
    true.B
  )

  rdiController.io.validFramingError := mainbandLaneController.io.ctrl.validFramingError

  // In Streaming RAW mode, framing corruption in ACTIVE triggers pl_error and
  // the data path is stalled until retrain completes and LTSM returns to ACTIVE.
  // ACTIVE 中的错误帧会触发 RDI 错误并锁住 plValid。主带的 validFramingError 自带粘滞状态。
  val plErrorPulse =
    isActive && mainbandLaneController.io.ctrl.validFramingError
  val suppressPlValidAfterError = RegInit(false.B)
  val prevIsActive = RegNext(isActive, false.B)

  when(plErrorPulse) {
    suppressPlValidAfterError := true.B
  }.elsewhen(suppressPlValidAfterError && !prevIsActive && isActive) {
    suppressPlValidAfterError := false.B
  }

  // Clk Calibrate pattern for training, constant pattern so put here
  val fwClkPPattern = "b01010101".U(8.W)
  val fwClkNPattern = "b10101010".U(8.W)
  val fwClkPBits = Wire(UInt(afeParams.mbSerializerRatio.W))
  val fwClkNBits = Wire(UInt(afeParams.mbSerializerRatio.W))
  fwClkPBits := VecInit(
    Seq.tabulate(afeParams.mbSerializerRatio)(i => fwClkPPattern(i % 8))
  ).asUInt
  fwClkNBits := VecInit(
    Seq.tabulate(afeParams.mbSerializerRatio)(i => fwClkNPattern(i % 8))
  ).asUInt

  // RX 时钟校准的常量模式优先于 PatternWriter。只有 PatternWriter 接管发送时才把 PHY 的 ready 返给它。
  val rxClkCalOverride =
    ltsm.io.rxClkCalSendFwClkPattern && ltsm.io.rxClkCalSendTrkPattern
  val patternWriterSelectedForTx =
    ((ltsm.io.ltState === LTState.sMBINIT) || (ltsm.io.ltState === LTState.sMBTRAIN)) &&
      !rxClkCalOverride &&
      !isActive
  patternWriter.io.mbTxLaneIo.ready := patternWriterSelectedForTx && io.analog.mainband.tx.ready

  val rxClkCalTxBits = Wire(
    new MainbandLanes(afeParams.mbLanes, afeParams.mbSerializerRatio)
  )
  rxClkCalTxBits.data.foreach(_ := 0.U)
  rxClkCalTxBits.valid := 0.U
  rxClkCalTxBits.clkP := Mux(ltsm.io.rxClkCalSendFwClkPattern, fwClkPBits, 0.U)
  rxClkCalTxBits.clkN := Mux(ltsm.io.rxClkCalSendFwClkPattern, fwClkNBits, 0.U)
  rxClkCalTxBits.trk := Mux(ltsm.io.rxClkCalSendTrkPattern, fwClkPBits, 0.U)

  // Lane reversal
  val selectedTxBits = Wire(
    new MainbandLanes(afeParams.mbLanes, afeParams.mbSerializerRatio)
  )
  selectedTxBits := 0.U.asTypeOf(chiselTypeOf(selectedTxBits))
  // 先选出本拍要发送的模式或业务数据，再按训练结果翻转发送 data lane 的顺序。
  val reversedSelectedTxBits = Wire(chiselTypeOf(selectedTxBits))
  reversedSelectedTxBits := selectedTxBits
  for (lane <- 0 until afeParams.mbLanes) {
    reversedSelectedTxBits.data(lane) := selectedTxBits.data(
      (afeParams.mbLanes - 1) - lane
    )
  }

  io.analog.mainband.tx.bits := 0.U.asTypeOf(
    new MainbandLanes(
      afeParams.mbLanes,
      afeParams.mbSerializerRatio
    )
  )
  io.analog.mainband.tx.valid := false.B

  val idleTxBits = Wire(
    new MainbandLanes(afeParams.mbLanes, afeParams.mbSerializerRatio)
  )
  idleTxBits.data.foreach(_ := 0.U)
  idleTxBits.valid := 0.U
  idleTxBits.clkP := fwClkPBits
  idleTxBits.clkN := fwClkNBits
  idleTxBits.trk := fwClkPBits

  // ACTIVE 空闲拍继续供时。训练拍由校准常量或 PatternWriter 驱动。
  when(isActive) {
    // Keep the lanes up between beats
    selectedTxBits := Mux(
      mainbandLaneController.io.mbLanes.tx.valid,
      scrambledTxBits,
      idleTxBits
    )
    io.analog.mainband.tx.valid := true.B
  }.elsewhen(rxClkCalOverride) {
    // A constant pattern, so it needs no flow control: a cycle the PHY does
    // not take it is a cycle it goes out again unchanged. That matters when
    // the PHY sits behind a clock crossing rather than on this module's
    // clock, where it pushes back whenever this side runs faster.
    selectedTxBits := rxClkCalTxBits
    io.analog.mainband.tx.valid := true.B
  }.elsewhen(patternWriterSelectedForTx) {
    selectedTxBits := patternWriter.io.mbTxLaneIo.bits
    io.analog.mainband.tx.valid := patternWriter.io.mbTxLaneIo.valid
  }.elsewhen(ltsm.io.ltState === LTState.sLINKINIT) {
    selectedTxBits := idleTxBits
    io.analog.mainband.tx.valid := true.B
  }

  io.analog.mainband.tx.bits := Mux(
    txLaneReversalEnabled,
    reversedSelectedTxBits,
    selectedTxBits
  )

  // ============================================================================================
  // RDI outputs
  // ============================================================================================
  // 上报宽度由本端 TX lane map 决定。全宽编码结合协商得到的 x8 标志解释。
  val negotiatedBy8 =
    ltsm.io.negotiatedPhyParamSettings.valid &&
      ltsm.io.negotiatedPhyParamSettings.bits.ucieSx8.asBool

  val linkWidth = Wire(LinkWidth())
  linkWidth := LinkWidth.x16
  switch(ltsm.io.localTxFunctionalLanes) {
    is("b001".U) { linkWidth := LinkWidth.x8 }
    is("b010".U) { linkWidth := LinkWidth.x8 }
    is("b100".U) { linkWidth := LinkWidth.x4 }
    is("b101".U) { linkWidth := LinkWidth.x4 }
    is("b011".U) {
      linkWidth := Mux(negotiatedBy8, LinkWidth.x8, LinkWidth.x16)
    }
  }
  io.status.linkWidth := linkWidth

  // TODO: Allow plTrdy during the LinkError pl_stallreq/lp_stallack handshake
  // after checking the exact condition in the RDI handshake and signals section.
  // 发送就绪由 RDI Active 门控，接收有效由 LTSM ACTIVE 和错误抑制门控。调试时要同时观察两套状态。
  io.rdi.plTrdy := Mux(
    rdiStateSts === RDIState.active,
    mainbandLaneController.io.rdi.tx.plTrdy,
    false.B
  )
  io.rdi.plValid := Mux(
    isActive && !suppressPlValidAfterError,
    mainbandLaneController.io.rdi.rx.plValid,
    false.B
  )
  io.rdi.plData := Mux(isActive, mainbandLaneController.io.rdi.rx.plData, 0.U)
  io.rdi.plStateSts := rdiStateSts
  io.rdi.plInbandPres := rdiController.io.rdi.plInbandPres
  io.rdi.plStallReq := rdiController.io.rdi.plStallReq
  io.rdi.plClkReq := rdiController.io.rdi.plClkReq
  io.rdi.plWakeAck := rdiController.io.rdi.plWakeAck
  io.rdi.plSpeedmode := ltsm.io.phyCtrlIo.freqSel
  io.rdi.plLnkCfg := linkWidth
  io.rdi.plNfError := false.B
  io.rdi.plTrainError := ltsm.io.fatalTrainingError
  io.rdi.plPhyInRecenter := phyInRecenter
  io.rdi.plError := plErrorPulse
  io.rdi.plCError := false.B
  io.rdi.plMaxSpeedmode := false.B
}
