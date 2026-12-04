package edu.berkeley.cs.uciedigital.logphy

import edu.berkeley.cs.uciedigital.interfaces._
import edu.berkeley.cs.uciedigital.sideband._
import edu.berkeley.cs.uciedigital.utils._
import circt.stage.ChiselStage

// 独立展开单次旁带消息收发器，便于查看收发标志与 ready 的关系。
object MainSidebandMessageExchanger extends App {
  ChiselStage.emitSystemVerilogFile(
    new SidebandMessageExchanger(new SidebandParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--lowering-options=disallowLocalVariables",
      "--lowering-options=locationInfoStyle=wrapInAtSquareBracket"
    )
  )
}

// 生成封装了多根 lane 的 UcieLFSR，观察逐 lane 的种子和端口。
object MainUCIeLFSR extends App {
  ChiselStage.emitSystemVerilogFile(
    new UcieLFSR(new AfeParams()),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--lowering-options=disallowLocalVariables",
      "--lowering-options=locationInfoStyle=wrapInAtSquareBracket"
    )
  )
}

// 使用一组显式种子、宽度和多项式单独展开单路 LFSR。
object MainParallelGaloisLFSR extends App {
  ChiselStage.emitSystemVerilogFile(
    new ParallelGaloisLFSR(0x1dbfbc, 23, 32, 0x210125),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--lowering-options=disallowLocalVariables",
      "--lowering-options=locationInfoStyle=wrapInAtSquareBracket"
    )
  )
}

// 用默认 PHY 参数和 64 B RDI 展开主带字节映射模块。
object MainMainbandLaneController extends App {
  ChiselStage.emitSystemVerilogFile(
    new MainbandLaneController(new AfeParams(), RdiParams(64, 32)),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--lowering-options=disallowLocalVariables",
      "--lowering-options=locationInfoStyle=wrapInAtSquareBracket"
    )
  )
}

// 独立生成训练图样发送器。
object MainPatternWriter extends App {
  ChiselStage.emitSystemVerilogFile(
    new PatternWriter(new AfeParams),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--lowering-options=disallowLocalVariables",
      "--lowering-options=locationInfoStyle=wrapInAtSquareBracket"
    )
  )
}

// 独立生成训练图样比较器。
object MainPatternReader extends App {
  ChiselStage.emitSystemVerilogFile(
    new PatternReader(new AfeParams),
    args = Array("-td", "./generatedVerilog/logphy/"),
    firtoolOpts = Array(
      "-O=debug",
      "--lowering-options=disallowLocalVariables",
      "--lowering-options=locationInfoStyle=wrapInAtSquareBracket"
    )
  )
}
