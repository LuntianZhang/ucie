/*
  Description:
    Receiver initiated Data to Clock Point Test modules
    Contains RxD2CPointTestRequester, and RxD2CPointTestResponder

    Requester initiates the test, and Responder will be reactive to the remote Die's messages.
 */

package edu.berkeley.cs.uciedigital.logphy

import edu.berkeley.cs.uciedigital.sideband._

import chisel3._
import chisel3.util._

class RxInitPtTestRequesterInterfaceIO(afeParams: AfeParams) extends Bundle {
  // IOs are in relation to modules using the RX Point Test Requester
  // IN
  val done = Input(Bool())
  val ptTestResults = Flipped(Valid(Vec(afeParams.mbLanes, UInt(1.W))))

  // OUT
  val start = Output(Bool())
  val linkTrainingParameters = Flipped(new LinkOperationParameters)
  val patternType = Output(PatternSelect())
}

// 本端 RX 发起点测并用 reader 比较，图样由对端 TX 发过来。
class RxD2CPointTestRequester(afeParams: AfeParams, sbParams: SidebandParams)
    extends Module {
  val io = IO(new Bundle {
    val start = Input(Bool())
    val done = Output(Bool())
    val sbLaneIo = new SidebandLaneIO(sbParams)
    val patternType = Input(PatternSelect()) // LTSM controls the patternType
    val patternReaderIo = Flipped(new PatternReaderIO(afeParams.mbLanes))
    val usingPatternReader = Output(Bool())
    val linkTrainingParameters = new LinkOperationParameters
    val rxInitPtTestLocalResults =
      Output(Valid(Vec(afeParams.mbLanes, UInt(1.W))))
  })

  // Helper modules
  val sbMsgExchanger = Module(new SidebandMessageExchanger(sbParams))

  val patternTypeReg = RegInit(PatternSelect.VALTRAIN)
  val comparisonModeReg = RegInit(0.U(1.W))
  val maxErrorThresholdReg = RegInit(0.U(16.W))

  val numStates = 4
  val currentState = RegInit(0.U(log2Ceil(numStates).W))
  val nextState = WireInit(currentState)

  sbMsgExchanger.io.req.valid := false.B
  sbMsgExchanger.io.req.bits := 0.U
  sbMsgExchanger.io.rxRefBitPattern.valid := false.B
  sbMsgExchanger.io.rxRefBitPattern.bits := VecInit(
    0.U(5.W),
    0.U(8.W),
    0.U(8.W)
  )
  sbMsgExchanger.io.clear := currentState =/= nextState
  sbMsgExchanger.io.sbLaneIo <> io.sbLaneIo

  // Aggregate result and valid comparison result will be in rxInitPtTestLocalResults(0)
  val rxInitPtTestLocalResults = WireInit(
    VecInit(Seq.fill(afeParams.mbLanes)(false.B))
  )
  switch(comparisonModeReg) {
    // 对端要求清计数时启动 reader，然后确认接收端已经准备好。
    is(1.U) { // Aggregate comparison
      rxInitPtTestLocalResults(
        0
      ) := io.patternReaderIo.resp.bits.aggregateStatus
    }
    // 启动 RX 发起的旁带流程，保存本地比较模式和阈值。
    is(0.U) { // Per-lane comparison
      for (i <- 0 until afeParams.mbLanes) {
        rxInitPtTestLocalResults(i) := io.patternReaderIo.resp.bits
          .perLaneStatusBits(i)
      }
    }
  }

  val resultValid = RegInit(false.B)
  val resultReg = RegInit(VecInit(Seq.fill(afeParams.mbLanes)(0.U(1.W))))

  io.rxInitPtTestLocalResults.valid := resultValid
  io.rxInitPtTestLocalResults.bits := resultReg

  // If start is HIGH, then patternType can either be VALTRAIN or LFSR
  assert(
    ((!io.start) || ((io.patternType === PatternSelect.VALTRAIN) ||
      (io.patternType === PatternSelect.LFSR))),
    "PatternType should only be VALTRAIN or LFSR"
  )

  io.patternReaderIo.req.valid := false.B
  io.patternReaderIo.req.bits.patternType := patternTypeReg // from LTSM
  io.patternReaderIo.req.bits.comparisonMode := comparisonModeReg.asTypeOf(
    ComparisonMode()
  )
  io.patternReaderIo.req.bits.errorThreshold := maxErrorThresholdReg // from LTSM
  io.patternReaderIo.req.bits.doConsecutiveCount := false.B // link ops never consecutive counts
  io.patternReaderIo.done := false.B
  io.patternReaderIo.resp.ready := false.B
  io.patternReaderIo.remoteFuncLanes := "b011".U

  io.done := false.B

  val inProgress = RegInit(false.B)
  io.usingPatternReader := inProgress

  // FSM helpers
  val startReqData = Wire(UInt(64.W))
  startReqData := Cat(
    0.U(4.W),
    io.linkTrainingParameters.comparisonMode,
    io.linkTrainingParameters.iterationCount,
    io.linkTrainingParameters.idleCount,
    io.linkTrainingParameters.patternMode,
    io.linkTrainingParameters.clockPhase,
    io.linkTrainingParameters.validPattern,
    io.linkTrainingParameters.dataPattern
  )
  val maxErrorThreshold = io.linkTrainingParameters.maxErrorThreshold

  currentState := nextState
  switch(currentState) {
    // 记录对端给出的发送相位值，并应答测试起始。
    is(0.U) {
      when(io.start) {
        resultValid := false.B
        patternTypeReg := io.patternType // valtrain vs lfsr
        comparisonModeReg := io.linkTrainingParameters.comparisonMode // aggergate vs perlane
        maxErrorThresholdReg := io.linkTrainingParameters.maxErrorThreshold

        sbMsgExchanger.io.rxRefBitPattern.valid := true.B
        sbMsgExchanger.io.req.bits := SBMsgCreate(
          SBM.START_RX_INIT_D2C_POINT_TEST_REQ,
          "PHY",
          "PHY",
          true,
          msgInfo = maxErrorThreshold,
          data = startReqData
        )
        sbMsgExchanger.io.rxRefBitPattern.valid := true.B
        sbMsgExchanger.io.rxRefBitPattern.bits := SBM.START_RX_INIT_D2C_POINT_TEST_RESP

        when(sbMsgExchanger.io.exchDone) {
          nextState := 1.U
          inProgress := true.B
        }
      }
    }
    // 先发送清计数请求，等对端 reader 应答后再启动 writer。
    is(1.U) {
      sbMsgExchanger.io.rxRefBitPattern.valid := true.B
      sbMsgExchanger.io.rxRefBitPattern.bits := SBM.LFSR_CLEAR_ERROR_REQ

      io.patternReaderIo.req.valid := sbMsgExchanger.io.resp.valid
      sbMsgExchanger.io.req.valid := sbMsgExchanger.io.msgReceived
      sbMsgExchanger.io.req.bits := SBMsgCreate(
        SBM.LFSR_CLEAR_ERROR_RESP,
        "PHY",
        "PHY",
        true
      )

      when(sbMsgExchanger.io.exchDone) {
        nextState := 2.U
      }
    }
    // 收到对端发完图样的通知后停止 reader，保存本地结果并回复。
    is(2.U) {
      assert(
        io.patternReaderIo.req.ready === false.B,
        "Pattern Reader should be running"
      )

      sbMsgExchanger.io.rxRefBitPattern.valid := true.B
      sbMsgExchanger.io.rxRefBitPattern.bits := SBM.RX_INIT_D2C_TX_COUNT_DONE_REQ

      io.patternReaderIo.done := sbMsgExchanger.io.msgReceived // stop the PatternReader

      sbMsgExchanger.io.req.valid := io.patternReaderIo.resp.valid
      sbMsgExchanger.io.req.bits := SBMsgCreate(
        SBM.RX_INIT_D2C_TX_COUNT_DONE_RESP,
        "PHY",
        "PHY",
        true
      )

      when(io.patternReaderIo.resp.valid) {
        resultValid := true.B
        resultReg := rxInitPtTestLocalResults
      }
      io.rxInitPtTestLocalResults.valid := resultValid

      when(sbMsgExchanger.io.exchDone) {
        io.patternReaderIo.resp.ready := true.B
        nextState := 3.U
      }
    }
    // 用结束报文收尾，然后释放 reader。
    is(3.U) {
      sbMsgExchanger.io.req.valid := true.B
      sbMsgExchanger.io.req.bits := SBMsgCreate(
        SBM.END_RX_INIT_D2C_POINT_TEST_REQ,
        "PHY",
        "PHY",
        true
      )
      sbMsgExchanger.io.rxRefBitPattern.valid := true.B
      sbMsgExchanger.io.rxRefBitPattern.bits := SBM.END_RX_INIT_D2C_POINT_TEST_RESP

      when(sbMsgExchanger.io.exchDone) {
        nextState := 0.U
        io.done := true.B
        inProgress := false.B
        resultValid := false.B
      }
    }
  }
}

class RxInitPtTestResponderInterfaceIO extends Bundle {
  // IOs are in relation to modules using the RX Point Test Responder
  // IN
  val done = Input(Bool())

  // OUT
  val start = Output(Bool())
  val patternType = Output(PatternSelect())
}

// 接收对端 RX 发来的开始请求，在本端启动 writer 发送图样。
class RxD2CPointTestResponder(afeParams: AfeParams, sbParams: SidebandParams)
    extends Module {
  val io = IO(new Bundle {
    val start = Input(Bool())
    val done = Output(Bool())
    val sbLaneIo = new SidebandLaneIO(sbParams)
    val patternType = Input(PatternSelect()) // LTSM controls the patternType
    val patternWriterIo = Flipped(new PatternWriterIO)
    val usingPatternWriter = Output(Bool())

    // h0: Center, h1: Left, h2: Right
    val clockPhaseSelect = Valid(Output(UInt(4.W)))
  })

  // Helper modules
  val sbMsgExchanger = Module(new SidebandMessageExchanger(sbParams))

  // State registers
  val patternTypeReg = RegInit(PatternSelect.VALTRAIN)
  val clockPhaseSelectReg = RegInit(0.U(4.W))
  val clockPhaseSelectValidReg = RegInit(false.B)

  val numStates = 4
  val currentState = RegInit(0.U(log2Ceil(numStates).W))
  val nextState = WireInit(currentState)

  // Defaults
  sbMsgExchanger.io.req.valid := false.B
  sbMsgExchanger.io.req.bits := 0.U
  sbMsgExchanger.io.rxRefBitPattern.valid := false.B
  sbMsgExchanger.io.rxRefBitPattern.bits := VecInit(
    0.U(5.W),
    0.U(8.W),
    0.U(8.W)
  )
  sbMsgExchanger.io.clear := currentState =/= nextState
  sbMsgExchanger.io.sbLaneIo <> io.sbLaneIo

  assert(
    ((!io.start) || ((io.patternType === PatternSelect.VALTRAIN) ||
      (io.patternType === PatternSelect.LFSR))),
    "PatternType should only be VALTRAIN or LFSR"
  )
  io.patternWriterIo.req.bits.patternType := patternTypeReg
  io.patternWriterIo.req.valid := false.B
  io.done := false.B

  io.clockPhaseSelect.bits := clockPhaseSelectReg
  io.clockPhaseSelect.valid := clockPhaseSelectValidReg // Pulses HIGH to request phase change

  val inProgress = RegInit(false.B)
  io.usingPatternWriter := inProgress

  currentState := nextState
  switch(currentState) {
    is(0.U) {
      when(io.start) {
        sbMsgExchanger.io.rxRefBitPattern.valid := true.B
        sbMsgExchanger.io.rxRefBitPattern.bits := SBM.START_RX_INIT_D2C_POINT_TEST_REQ
        patternTypeReg := io.patternType

        when(sbMsgExchanger.io.resp.valid) {
          clockPhaseSelectReg := sbMsgExchanger.io.resp.bits(73, 70)
          clockPhaseSelectValidReg := true.B

          sbMsgExchanger.io.req.valid := true.B
          sbMsgExchanger.io.req.bits := SBMsgCreate(
            SBM.START_RX_INIT_D2C_POINT_TEST_RESP,
            "PHY",
            "PHY",
            true
          )
        }
        when(sbMsgExchanger.io.exchDone) {
          nextState := 1.U
          inProgress := true.B
          clockPhaseSelectValidReg := false.B
        }
      }
    }
    is(1.U) {
      sbMsgExchanger.io.req.valid := true.B
      sbMsgExchanger.io.req.bits := SBMsgCreate(
        SBM.LFSR_CLEAR_ERROR_REQ,
        "PHY",
        "PHY",
        true
      )
      sbMsgExchanger.io.rxRefBitPattern.valid := true.B
      sbMsgExchanger.io.rxRefBitPattern.bits := SBM.LFSR_CLEAR_ERROR_RESP

      io.patternWriterIo.req.valid := sbMsgExchanger.io.exchDone && io.patternWriterIo.req.ready

      // Change states once transmission of selected pattern is done
      when(io.patternWriterIo.resp.complete) {
        nextState := 2.U
      }
    }
    // 图样发完后告诉对端 TX Count Done，让它可以结束比较。
    is(2.U) {
      sbMsgExchanger.io.req.valid := true.B
      sbMsgExchanger.io.req.bits := SBMsgCreate(
        SBM.RX_INIT_D2C_TX_COUNT_DONE_REQ,
        "PHY",
        "PHY",
        true
      )
      sbMsgExchanger.io.rxRefBitPattern.valid := true.B
      sbMsgExchanger.io.rxRefBitPattern.bits := SBM.RX_INIT_D2C_TX_COUNT_DONE_RESP

      when(sbMsgExchanger.io.exchDone) {
        nextState := 3.U
      }

    }
    // 收到结束请求后回复并释放 writer。
    is(3.U) {
      sbMsgExchanger.io.rxRefBitPattern.valid := true.B
      sbMsgExchanger.io.rxRefBitPattern.bits := SBM.END_RX_INIT_D2C_POINT_TEST_REQ

      sbMsgExchanger.io.req.valid := sbMsgExchanger.io.msgReceived
      sbMsgExchanger.io.req.bits := SBMsgCreate(
        SBM.END_RX_INIT_D2C_POINT_TEST_RESP,
        "PHY",
        "PHY",
        true
      )

      when(sbMsgExchanger.io.exchDone) {
        nextState := 0.U
        io.done := true.B
        inProgress := false.B
      }
    }
  }
}
