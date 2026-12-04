/*
  Description:
    Instatiates a Parallel Galois LFSR per lane.

    Note:
    - When resetLfsr and increment is toggled high the update occurs on the following cycle
 */

package edu.berkeley.cs.uciedigital.logphy

import edu.berkeley.cs.uciedigital.utils._
import chisel3._

// 给每根主带 lane 生成与序列化字等宽的伪随机序列，顶层把它用作扰码掩码或训练图样。
class UcieLFSR(afeParams: AfeParams) extends Module {
  val io = IO(new Bundle {
    val increment = Input(Vec(afeParams.mbLanes, Bool()))
    val resetLfsr = Input(Vec(afeParams.mbLanes, Bool()))
    val lfsrOutput =
      Output(Vec(afeParams.mbLanes, UInt(afeParams.mbSerializerRatio.W)))
  })

  // UCIe Spec logPHY LFSR
  // Galois Polynomial: G(X)=X^23 + X^21 + X^16 + X^8 + X^5 + X^2 + 1
  // Polynomial in binary: 1010_0001_0000_0001_0010_0101
  // Need to forgo msb when converting to hex for ParallelGaloisLFSR
  // ==> 010_0001_0000_0001_0010_0101
  val polynomial = 0x210125

  val laneSeeds = List(
    0x1dbfbc, 0x0607bb, 0x1ec760, 0x18c0db, 0x010f12, 0x19cfc9, 0x0277ce,
    0x1bb807
  )

  // 种子按物理 lane 编号轮用 8 项列表。发送和接收是两个独立实例。
  val seeds =
    (for (i <- 0 until afeParams.mbLanes) yield laneSeeds(i % 8)).toList

  val lfsr = seeds.map(seed =>
    Module(
      new ParallelGaloisLFSR(
        seed = seed,
        lfsrWidth = 23,
        dataWidth = afeParams.mbSerializerRatio,
        polynomial = polynomial
      )
    )
  )
  // 对每根 lane 各自连复位、推进和输出。什么时候推进由 LogicalPhy 决定。
  for (i <- 0 until lfsr.length) {
    lfsr(i).io.resetLfsr := io.resetLfsr(i)
    lfsr(i).io.increment := io.increment(i)
    io.lfsrOutput(i) := lfsr(i).io.lfsrOutput
  }
}
