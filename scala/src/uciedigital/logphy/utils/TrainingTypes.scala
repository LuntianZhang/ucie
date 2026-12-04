/*
  Description:
    Shared training-control enums for LogPHY modules.
 */
package edu.berkeley.cs.uciedigital.logphy

import chisel3._

// 训练控制用这个枚举描述可选的测试种类，也用它指定实际请求的测试。
object TrainingTestType extends ChiselEnum {
  val PointTest, EyeWidthSweep, Either = Value
}
