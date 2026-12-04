package edu.berkeley.cs.uciedigital.logphy

import circt.stage.ChiselStage

// 以默认参数展开独立的 LogicalPhy，并将生成的 SystemVerilog 写入 generatedVerilog/logphy。
object MainLogicalPhy extends App {
  ChiselStage.emitSystemVerilogFile(
    new LogicalPhy(),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}
