package edu.berkeley.cs.uciedigital.logphy

import edu.berkeley.cs.uciedigital.sideband._
import circt.stage.ChiselStage

// 训练错误 Requester 和 Responder 都可单独展开，用来查旁带请求与响应。
object MainTrainErrorRequester extends App {
  ChiselStage.emitSystemVerilogFile(
    new TrainErrorRequester(new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainTrainErrorResponder extends App {
  ChiselStage.emitSystemVerilogFile(
    new TrainErrorResponder(new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

// 可展开完整重训握手，也可展开其中的 Requester 或 Responder。
object MainPhyRetrainSidebandHandshake extends App {
  ChiselStage.emitSystemVerilogFile(
    new PhyRetrainSidebandHandshake(new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainPhyRetrainRequester extends App {
  ChiselStage.emitSystemVerilogFile(
    new PhyRetrainRequester(new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainPhyRetrainResponder extends App {
  ChiselStage.emitSystemVerilogFile(
    new PhyRetrainResponder(new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

// 点测的两个方向各有独立的 Requester 和 Responder 生成入口。
object MainTxD2CPointTestRequester extends App {
  ChiselStage.emitSystemVerilogFile(
    new TxD2CPointTestRequester(new AfeParams, new SidebandParams),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainTxD2CPointTestResponder extends App {
  ChiselStage.emitSystemVerilogFile(
    new TxD2CPointTestResponder(new AfeParams, new SidebandParams),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainRxD2CPointTestRequester extends App {
  ChiselStage.emitSystemVerilogFile(
    new RxD2CPointTestRequester(new AfeParams, new SidebandParams),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainRxD2CPointTestResponder extends App {
  ChiselStage.emitSystemVerilogFile(
    new RxD2CPointTestResponder(new AfeParams, new SidebandParams),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

// 每种眼扫发起方向都有独立的 Requester 和 Responder RTL 入口。
object MainTxD2CEyeWidthSweepRequester extends App {
  ChiselStage.emitSystemVerilogFile(
    new TxD2CEyeWidthSweepRequester(new AfeParams, new SidebandParams),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainTxD2CEyeWidthSweepResponder extends App {
  ChiselStage.emitSystemVerilogFile(
    new TxD2CEyeWidthSweepResponder(new AfeParams, new SidebandParams),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainRxD2CEyeWidthSweepRequester extends App {
  ChiselStage.emitSystemVerilogFile(
    new RxD2CEyeWidthSweepRequester(new AfeParams, new SidebandParams),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainRxD2CEyeWidthSweepResponder extends App {
  ChiselStage.emitSystemVerilogFile(
    new RxD2CEyeWidthSweepResponder(new AfeParams, new SidebandParams),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

// 主带初始化可展开双向包装模块，也可独立展开本端请求侧和对端响应侧。
object MainMBInitSM extends App {
  ChiselStage.emitSystemVerilogFile(
    new MBInitSM(new AfeParams(), new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainMBInitRequester extends App {
  ChiselStage.emitSystemVerilogFile(
    new MBInitRequester(new AfeParams(), new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainMBInitResponder extends App {
  ChiselStage.emitSystemVerilogFile(
    new MBInitResponder(new AfeParams(), new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

// 展开完整训练状态机，使用默认主带与旁带参数以及 10 位重试字段。
object MainLinkTrainingSM extends App {
  ChiselStage.emitSystemVerilogFile(
    new LinkTrainingSM(new SidebandParams(), new AfeParams(), retryW = 10),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

// 可独立查看旁带初始化包装及两侧状态机。
object MainSBInit extends App {
  ChiselStage.emitSystemVerilogFile(
    new SBInitSM(new SidebandParams, 8000000),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainSBInitRequester extends App {
  ChiselStage.emitSystemVerilogFile(
    new SBInitRequester(new SidebandParams, 8000000),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainSBInitResponder extends App {
  ChiselStage.emitSystemVerilogFile(
    new SBInitResponder(new SidebandParams),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

// 可独立查看主带训练包装及两侧状态机。
object MainMBTrainSM extends App {
  ChiselStage.emitSystemVerilogFile(
    new MBTrainSM(new AfeParams(), new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainMBTrainRequester extends App {
  ChiselStage.emitSystemVerilogFile(
    new MBTrainRequester(new AfeParams(), new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainMBTrainResponder extends App {
  ChiselStage.emitSystemVerilogFile(
    new MBTrainResponder(new AfeParams(), new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}
