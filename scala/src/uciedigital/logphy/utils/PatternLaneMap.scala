package edu.berkeley.cs.uciedigital.logphy

import chisel3._
import chisel3.util._

// 将三位功能 lane 组编码转为掩码，或计算物理 lane 在有效组中的逻辑位置。
object PatternLaneMap {
  def decodeLaneMap(code: UInt, nLanes: Int): UInt = {
    require(nLanes <= 16, "PatternLaneMap only supports up to 16 lanes")

    // 先按完整 16 位表解码，再按实际 lane 数取低位。未识别编码返回零掩码。
    val fullMask = MuxLookup(code, 0.U(16.W))(
      Seq(
        "b000".U -> "h0000".U(16.W),
        "b001".U -> "h00FF".U(16.W),
        "b010".U -> "hFF00".U(16.W),
        "b011".U -> "hFFFF".U(16.W),
        "b100".U -> "h000F".U(16.W),
        "b101".U -> "h00F0".U(16.W)
      )
    )

    fullMask(nLanes - 1, 0)
  }

  // 上半组需要重新从 0 编号。调用方还需用掩码判断这根 lane 是否参与。
  def activeLaneIndex(code: UInt, physicalLane: Int, nLanes: Int): UInt = {
    val idxWidth = log2Ceil(math.max(2, nLanes))

    MuxLookup(code, 0.U(idxWidth.W))(
      Seq(
        "b001".U -> physicalLane.U(idxWidth.W),
        "b010".U -> math.max(0, physicalLane - 8).U(idxWidth.W),
        "b011".U -> physicalLane.U(idxWidth.W),
        "b100".U -> physicalLane.U(idxWidth.W),
        "b101".U -> math.max(0, physicalLane - 4).U(idxWidth.W)
      )
    )
  }
}
