package edu.berkeley.cs.uciedigital.logphy

import edu.berkeley.cs.uciedigital.sideband._
import circt.stage.ChiselStage

// 单独展开 Adapter 唤醒应答模块。
object MainRDIWakeHandshakeResponder extends App {
  ChiselStage.emitSystemVerilogFile(
    new RDIWakeHandshakeResponder(),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

// 单独展开 PHY 发起的 RDI 时钟握手。
object MainRDIClockHandshakeRequester extends App {
  ChiselStage.emitSystemVerilogFile(
    new RDIClockHandshakeRequester(),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

// 展开完整 RDI 控制器，包含状态机和各类握手。
object MainRDIController extends App {
  ChiselStage.emitSystemVerilogFile(
    new RDIController(new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

// 单独展开 RDI 暂停握手。
object MainRDIStallRequester extends App {
  ChiselStage.emitSystemVerilogFile(
    new RDIStallRequester(),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

// 可展开共享状态、Requester 和 Responder，也可单独生成后两者。
object MainRDIStateMachine extends App {
  ChiselStage.emitSystemVerilogFile(
    new RDIStateMachine(new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainRDIStateMachineRequester extends App {
  ChiselStage.emitSystemVerilogFile(
    new RDIStateMachineRequester(new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}

object MainRDIStateMachineResponder extends App {
  ChiselStage.emitSystemVerilogFile(
    new RDIStateMachineResponder(new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}
