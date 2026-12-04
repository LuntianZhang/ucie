package edu.berkeley.cs.uciedigital.logphy

import edu.berkeley.cs.uciedigital.sideband._

import chisel3._
import chisel3.util._

/*
  Description:
    Transmitter initiated Data to Clock Eye Width Sweep modules
    Contains TxD2CEyeWidthSweepRequester, and TxD2CEyeWidthSweepResponder

    Requester initiates the test, and Responder will be reactive to the remote Die's messages.

    PHY settings are adjusted by PhyLaneTrainer.
 */

class TxInitEyeWidthSweepRequesterInterfaceIO(afeParams: AfeParams)
    extends Bundle {
  // IOs are in relation to modules using the TX Eye Width Sweep Requester
  // IN
  val done = Input(Bool())
  val eyeSweepTestResults = Flipped(Valid(Vec(afeParams.mbLanes, UInt(1.W))))

  // OUT
  val start = Output(Bool())
  val linkTrainingParameters = Flipped(new LinkOperationParameters)
  val patternType = Output(PatternSelect())
}

// 本端 TX 发图样，远端 RX 比较。每轮得到比较结果后，等待训练控制决定继续扫还是结束。
class TxD2CEyeWidthSweepRequester(
    afeParams: AfeParams,
    sbParams: SidebandParams
) extends Module {
  val io = IO(new Bundle {
    val start = Input(Bool())
    val patternType = Input(PatternSelect()) // LTSM controls the patternType
    val done = Output(Bool())
    val sbLaneIo = new SidebandLaneIO(sbParams)
    val patternWriterIo = Flipped(new PatternWriterIO)
    val usingPatternWriter = Output(Bool())
    val linkTrainingParameters = new LinkOperationParameters
    val txInitEyeWidthSweepResults = Valid(Vec(afeParams.mbLanes, UInt(1.W)))
    val phyTrainIo = new Bundle {
      val waitingForCommand = Output(Bool())
      val step = Input(Bool())
      val doneStepping = Input(Bool())
    }
  })

  // Helper modules
  val sbMsgExchanger = Module(new SidebandMessageExchanger(sbParams))

  // Internal state registers
  val patternTypeReg = RegInit(PatternSelect.VALTRAIN)
  val comparisonModeReg = RegInit(ComparisonMode.PERLANE)

  val numStates = 4
  val currentState = RegInit(0.U(log2Ceil(numStates).W))
  val nextState = WireInit(currentState)

  // SidebandMessageExchanger defaults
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

  // Aggregate result and valid comparison result will be in txInitEyeWidthSweepResults(0)
  val txInitEyeWidthSweepResults = WireInit(
    VecInit(Seq.fill(afeParams.mbLanes)(0.U(1.W)))
  )
  switch(comparisonModeReg) {
    is(ComparisonMode.AGGREGATE) { // Aggregate comparison
      txInitEyeWidthSweepResults(0) := sbMsgExchanger.io.resp.bits(18)
    }
    is(ComparisonMode.PERLANE) { // Per-lane comparison
      switch(patternTypeReg) {
        is(PatternSelect.VALTRAIN) {
          txInitEyeWidthSweepResults(0) := sbMsgExchanger.io.resp.bits(19)
        }
        is(PatternSelect.LFSR) {
          for (i <- 0 until afeParams.mbLanes) {
            txInitEyeWidthSweepResults(i) := sbMsgExchanger.io.resp.bits(64 + i)
          }
        }
      }
    }
  }

  val resultValid = RegInit(false.B)
  val resultsReg = RegInit(VecInit(Seq.fill(afeParams.mbLanes)(0.U(1.W))))

  io.txInitEyeWidthSweepResults.valid := resultValid
  io.txInitEyeWidthSweepResults.bits := resultsReg

  // If start is HIGH, then patternType can either be VALTRAIN or LFSR
  assert(
    ((!io.start) || ((io.patternType === PatternSelect.VALTRAIN) ||
      (io.patternType === PatternSelect.LFSR))),
    "PatternType should only be VALTRAIN or LFSR"
  )

  // IO defaults
  val inProgress = RegInit(false.B)

  io.done := false.B
  io.patternWriterIo.req.valid := false.B
  io.patternWriterIo.req.bits.patternType := patternTypeReg
  io.usingPatternWriter := inProgress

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

  io.phyTrainIo.waitingForCommand := false.B

  // State machine
  currentState := nextState
  switch(currentState) {
    // 发送眼宽扫描开始请求，等对端回复后占用 writer。
    is(0.U) {
      resultValid := false.B
      when(io.start) {
        patternTypeReg := io.patternType
        comparisonModeReg := io.linkTrainingParameters.comparisonMode.asTypeOf(
          ComparisonMode()
        )

        sbMsgExchanger.io.req.valid := true.B
        sbMsgExchanger.io.req.bits := SBMsgCreate(
          SBM.START_TX_INIT_D2C_EYE_SWEEP_REQ,
          "PHY",
          "PHY",
          true,
          msgInfo = maxErrorThreshold,
          data = startReqData
        )
        sbMsgExchanger.io.rxRefBitPattern.valid := true.B
        sbMsgExchanger.io.rxRefBitPattern.bits := SBM.START_TX_INIT_D2C_EYE_SWEEP_RESP

        when(sbMsgExchanger.io.exchDone) {
          nextState := 1.U
          inProgress := true.B
        }
      }
    }
    // 清除对端比较状态，然后发送当前测点的训练图样。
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
    // 取回远端比较结果。step 回到发图样状态，doneStepping 进入结束交换。
    is(2.U) {
      sbMsgExchanger.io.req.valid := true.B
      sbMsgExchanger.io.req.bits := SBMsgCreate(
        SBM.TX_INIT_D2C_RESULTS_REQ,
        "PHY",
        "PHY",
        true
      )
      sbMsgExchanger.io.rxRefBitPattern.valid := true.B
      sbMsgExchanger.io.rxRefBitPattern.bits := SBM.TX_INIT_D2C_RESULTS_RESP

      when(sbMsgExchanger.io.resp.valid) {
        resultValid := true.B
        resultsReg := txInitEyeWidthSweepResults
      }

      when(sbMsgExchanger.io.exchDone) {
        io.phyTrainIo.waitingForCommand := true.B
        when(io.phyTrainIo.doneStepping) { // PhyLaneTrainer signaled to finish test
          nextState := 3.U
          resultValid := false.B
        }.elsewhen(io.phyTrainIo.step) { // PhyLaneTrainer signaled to redo test
          nextState := 1.U
          resultValid := false.B
        }
      }
    }
    // Requester 发送眼宽扫描的 END 请求并等待回复。
    is(3.U) {
      sbMsgExchanger.io.req.valid := true.B
      sbMsgExchanger.io.req.bits := SBMsgCreate(
        SBM.END_TX_INIT_D2C_EYE_SWEEP_REQ,
        "PHY",
        "PHY",
        true
      )
      sbMsgExchanger.io.rxRefBitPattern.valid := true.B
      sbMsgExchanger.io.rxRefBitPattern.bits := SBM.END_TX_INIT_D2C_EYE_SWEEP_RESP

      when(sbMsgExchanger.io.exchDone) {
        nextState := 0.U
        io.done := true.B
        inProgress := false.B
      }
    }
  }
}

class TxInitEyeWidthSweepResponderInterfaceIO extends Bundle {
  // IOs are in relation to modules using the TX Eye Width Sweep Responder
  // IN
  val done = Input(Bool())

  // OUT
  val start = Output(Bool())
  val patternType = Output(PatternSelect())
}

// 远端发起时由本端 reader 比较图样，并经旁带回传当前测点结果。
class TxD2CEyeWidthSweepResponder(
    afeParams: AfeParams,
    sbParams: SidebandParams
) extends Module {
  val io = IO(new Bundle {
    val start = Input(Bool())
    val done = Output(Bool())
    val sbLaneIo = new SidebandLaneIO(sbParams)
    val patternType = Input(PatternSelect()) // LTSM controls the patternType
    val patternReaderIo = Flipped(new PatternReaderIO(afeParams.mbLanes))
    val usingPatternReader = Output(Bool())
  })

  // Helper modules
  val sbMsgExchanger = Module(new SidebandMessageExchanger(sbParams))

  // Internal state registers
  val numStates = 5
  val currentState = RegInit(0.U(log2Ceil(numStates).W))
  val nextState = WireInit(currentState)
  val gotLFSRClearReq = RegInit(
    false.B
  ) // HIGH if {LFSR clear error req} received in state 3.U

  val patternTypeReg = RegInit(PatternSelect.VALTRAIN) // from LTSM
  val comparisonModeReg = RegInit(ComparisonMode.PERLANE) // from remote die
  val maxErrorThresholdReg = RegInit(0.U(16.W)) // from remote die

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
  sbMsgExchanger.io.sbLaneIo.tx <> io.sbLaneIo.tx
  sbMsgExchanger.io.sbLaneIo.rx.valid := io.sbLaneIo.rx.valid
  sbMsgExchanger.io.sbLaneIo.rx.bits.data := io.sbLaneIo.rx.bits.data

  when(currentState === 3.U) { // need to wait for two messages in state 3.U
    io.sbLaneIo.rx.ready := false.B
  }.otherwise {
    io.sbLaneIo.rx.ready := sbMsgExchanger.io.sbLaneIo.rx.ready
  }

  io.done := false.B

  val inProgress = RegInit(false.B)
  io.usingPatternReader := inProgress

  // If start is HIGH, then patternType can either be VALTRAIN or LFSR
  assert(
    ((!io.start) || ((io.patternType === PatternSelect.VALTRAIN) ||
      (io.patternType === PatternSelect.LFSR))),
    "PatternType should only be VALTRAIN or LFSR"
  )
  io.patternReaderIo.req.valid := false.B
  io.patternReaderIo.req.bits.patternType := patternTypeReg // from LTSM
  io.patternReaderIo.req.bits.comparisonMode := comparisonModeReg // from remote die
  io.patternReaderIo.req.bits.errorThreshold := maxErrorThresholdReg // from remote die
  io.patternReaderIo.req.bits.doConsecutiveCount := false.B // link ops never consecutive counts
  io.patternReaderIo.done := false.B
  io.patternReaderIo.resp.ready := false.B
  io.patternReaderIo.remoteFuncLanes := "b011".U

  val dataField = Wire(UInt(64.W))
  val msgInfoField = Wire(UInt(15.W))
  // Note: Can register the response if combinational path is long, then next cycle
  // drive the sbMsgExchanger.io.req.valid HIGH
  dataField := Cat(
    0.U((64 - afeParams.mbLanes).W),
    io.patternReaderIo.resp.bits.perLaneStatusBits.asUInt
  )
  msgInfoField := Cat(
    0.U(10.W),
    io.patternReaderIo.resp.bits.perLaneStatusBits(0).asUInt, // Valid status
    io.patternReaderIo.resp.bits.aggregateStatus.asUInt,
    0.U(4.W)
  )

  currentState := nextState
  switch(currentState) {
    // 接收扫描起始请求，并保存对端的比较设置。
    is(0.U) {
      when(io.start) {
        patternTypeReg := io.patternType
        gotLFSRClearReq := false.B

        sbMsgExchanger.io.rxRefBitPattern.valid := true.B
        sbMsgExchanger.io.rxRefBitPattern.bits := SBM.START_TX_INIT_D2C_EYE_SWEEP_REQ

        when(sbMsgExchanger.io.resp.valid) {
          maxErrorThresholdReg := sbMsgExchanger.io.resp.bits(21, 14)
          comparisonModeReg := sbMsgExchanger.io.resp
            .bits(123)
            .asTypeOf(ComparisonMode())
          sbMsgExchanger.io.req.valid := true.B
          sbMsgExchanger.io.req.bits := SBMsgCreate(
            SBM.START_TX_INIT_D2C_EYE_SWEEP_RESP,
            "PHY",
            "PHY",
            true
          )
        }
        when(sbMsgExchanger.io.exchDone) {
          nextState := 1.U
          inProgress := true.B
        }
      }
    }
    // 让 reader 准备好再回清计数响应。
    is(1.U) {
      when(!gotLFSRClearReq) {
        sbMsgExchanger.io.rxRefBitPattern.valid := true.B
        sbMsgExchanger.io.rxRefBitPattern.bits := SBM.LFSR_CLEAR_ERROR_REQ
      }

      assert(
        io.patternReaderIo.req.ready === true.B,
        "PatternReader should be ready to accept"
      )
      io.patternReaderIo.req.valid := sbMsgExchanger.io.resp.valid
      sbMsgExchanger.io.req.valid := sbMsgExchanger.io.msgReceived
      sbMsgExchanger.io.req.bits := SBMsgCreate(
        SBM.LFSR_CLEAR_ERROR_RESP,
        "PHY",
        "PHY",
        true
      )

      when(sbMsgExchanger.io.exchDone) {
        gotLFSRClearReq := false.B
        nextState := 2.U
      }
    }
    // 停止当前测点，将 reader 的比较结果发给对端。
    is(2.U) {
      assert(
        io.patternReaderIo.req.ready === false.B,
        "PatternReader should be started"
      )

      // Will only receive this message once Partner die wants local RX to stop comparing
      sbMsgExchanger.io.rxRefBitPattern.valid := true.B
      sbMsgExchanger.io.rxRefBitPattern.bits := SBM.TX_INIT_D2C_RESULTS_REQ

      io.patternReaderIo.done := sbMsgExchanger.io.msgReceived // stop the PatternReader

      sbMsgExchanger.io.req.valid := io.patternReaderIo.resp.valid
      sbMsgExchanger.io.req.bits := SBMsgCreate(
        SBM.TX_INIT_D2C_RESULTS_RESP,
        "PHY",
        "PHY",
        true,
        msgInfo = msgInfoField,
        data = dataField
      )

      when(sbMsgExchanger.io.exchDone) {
        io.patternReaderIo.resp.ready := true.B
        nextState := 3.U
      }
    }
    // 下一轮可从清计数继续。当前分支匹配的是点测的 END 请求编码。
    is(3.U) {
      when(io.sbLaneIo.rx.valid) {
        when(SBMsgCompare(io.sbLaneIo.rx.bits.data, SBM.LFSR_CLEAR_ERROR_REQ)) {
          io.sbLaneIo.rx.ready := true.B
          gotLFSRClearReq := true.B
          nextState := 1.U
        }.elsewhen(
          SBMsgCompare(
            io.sbLaneIo.rx.bits.data,
            SBM.END_TX_INIT_D2C_POINT_TEST_REQ
          )
        ) {
          io.sbLaneIo.rx.ready := true.B
          nextState := 4.U
        }
      }
    }
    // 当前结束应答使用点测的 END RESP 编码。
    is(4.U) {
      assert(
        io.patternReaderIo.req.ready === true.B,
        "PatternReader should be ready to accept"
      )

      sbMsgExchanger.io.req.valid := true.B
      sbMsgExchanger.io.req.bits := SBMsgCreate(
        SBM.END_TX_INIT_D2C_POINT_TEST_RESP,
        "PHY",
        "PHY",
        true
      )
      when(sbMsgExchanger.io.msgSent) {
        nextState := 0.U
        io.done := true.B
        inProgress := false.B
      }
    }
  }
}
