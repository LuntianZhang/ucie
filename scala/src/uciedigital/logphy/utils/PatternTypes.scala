/*
  Description:
    Shared pattern-generation enums for LogPHY training flows.
 */
package edu.berkeley.cs.uciedigital.logphy

import chisel3._

// 选择要发送或检测的训练图样。Writer 与 Reader 使用同一套枚举。
object PatternSelect extends ChiselEnum {
  val CLKREPAIR, VALTRAIN, PERLANEID, LFSR = Value
}
