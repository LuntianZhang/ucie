package edu.berkeley.cs.uciedigital.d2dadapter

import chisel3._
import edu.berkeley.cs.uciedigital.sideband._
import edu.berkeley.cs.uciedigital.interfaces._

object D2DSidebandConstant {
  // 本地能力通告固定置位 RAW 模式（位 0）、Streaming（位 4）和启用 Stack 0（位 7）。
  val ADV_CAP_MESSAGE_DATA =
    "b0000000000000000000000000000000000000000000000000000000010010001".U
}

class D2DSidebandModuleIO() extends Bundle {
  // 与 AdapterSM 交换 6 位链路管理操作码。
  val rcv = Output(
    UInt(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  ) // 接收到的对端操作码，送往 AdapterSM。
  val snt = Input(
    UInt(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH)
  ) // AdapterSM 请求发送的操作码。
  val rdy = Output(Bool()) // 当前操作码对应的消息本拍已被边带通道接收。
}

class D2DSidebandModule(val fdiParams: FdiParams, val sbParams: SidebandParams)
    extends Module {
  val io = IO(new Bundle {
    val sb = new D2DSidebandModuleIO()
    val regs = new AdapterSidebandStatusIO()
    // RDI 边带口接 LogicalPhy。Cfg 携带数据，CfgVld 标记有效，CfgCrd 反向归还发送额度。
    val rdi = new Bundle {
      val plCfg = Input(UInt(fdiParams.ncWidth.W))
      val plCfgVld = Input(Bool())
      val plCfgCrd = Input(Bool())
      val lpCfg = Output(UInt(fdiParams.ncWidth.W))
      val lpCfgVld = Output(Bool())
      val lpCfgCrd = Output(Bool())
    }
    // FDI 边带口接 ProtocolLayer，配置数据和额度的方向与 RDI 侧相反。
    val fdi = new Bundle {
      val plCfg = Output(UInt(fdiParams.ncWidth.W))
      val plCfgVld = Output(Bool())
      val plCfgCrd = Input(Bool())
      val lpCfg = Input(UInt(fdiParams.ncWidth.W))
      val lpCfgVld = Input(Bool())
      val lpCfgCrd = Output(Bool())
    }
  })

  // 通道内部已有 FDI 节点、RDI 节点和 D2D 层交换模块。
  // Adapter 自己的链路管理消息统一从通道的 layer 端口收发。
  val sidebandChannel = Module(
    new D2DSidebandChannel(
      sbMsgWidth = sbParams.sbNodeMsgWidth,
      fdiNcWidth = fdiParams.ncWidth,
      rdiNcWidth = fdiParams.ncWidth,
      numCredits = sbParams.maxCrd,
      queueDepths = SidebandPriorityQueueDepths()
    )
  )

  // FDI 边带接线：协议层发来的 lpCfg 进入通道，通道通过 plCfg 把消息送回协议层。
  sidebandChannel.io.fdi.in.bits := io.fdi.lpCfg
  sidebandChannel.io.fdi.in.valid := io.fdi.lpCfgVld
  io.fdi.lpCfgCrd := sidebandChannel.io.fdi.rxCreditReturn

  io.fdi.plCfg := sidebandChannel.io.fdi.out.bits
  io.fdi.plCfgVld := sidebandChannel.io.fdi.out.valid
  sidebandChannel.io.fdi.txCreditReturn := io.fdi.plCfgCrd

  // RDI 边带接线：LogicalPhy 发来的 plCfg 进入通道，通道通过 lpCfg 给 LogicalPhy 送消息。
  sidebandChannel.io.rdi.in.bits := io.rdi.plCfg
  sidebandChannel.io.rdi.in.valid := io.rdi.plCfgVld
  io.rdi.lpCfgCrd := sidebandChannel.io.rdi.rxCreditReturn

  io.rdi.lpCfg := sidebandChannel.io.rdi.out.bits
  io.rdi.lpCfgVld := sidebandChannel.io.rdi.out.valid
  sidebandChannel.io.rdi.txCreditReturn := io.rdi.plCfgCrd

  // 默认没有有效的本地发送消息，实际报文由下面的操作码分支填入。
  val sbTxMsg = WireDefault(
    SBMsgCreate(
      base = SBM.NOP_CRD,
      src = "D2D",
      dst = "D2D",
      remote = true
    )
  )
  val sbTxValid = WireDefault(false.B)

  // AdapterSM -> 边带通道。valid 和 ready 同时为高时，状态机才记下这条消息已交给通道。
  sidebandChannel.io.layer.in.bits := sbTxMsg
  sidebandChannel.io.layer.in.valid := sbTxValid
  io.sb.rdy := sbTxValid && sidebandChannel.io.layer.in.ready

  // 汇总到寄存器接口。路由错误来自 FDI、Adapter 本层和 RDI 三个入口。
  io.regs.parityErr := sidebandChannel.io.layer.status.sbParityErr
  io.regs.rxQueuesFull := sidebandChannel.io.layer.status.rxPriorityQueuesFull
  io.regs.invalidRoute := sidebandChannel.io.layer.status.invalidRouteUpper ||
    sidebandChannel.io.layer.status.invalidRouteCurr ||
    sidebandChannel.io.layer.status.invalidRouteLower

  // 边带通道 -> AdapterSM。本地接收口始终就绪，默认操作码为 NOP。
  sidebandChannel.io.layer.out.ready := true.B
  io.sb.rcv := SideBandMessage.NOP

  // 收到匹配的消息才置位状态。能力数据取消息高 64 位，寄存器侧只在 valid 时采样。
  io.regs.errMsgFatal := false.B
  io.regs.errMsgNonFatal := false.B
  io.regs.errMsgCorrectable := false.B
  io.regs.advCapAdapter.valid := false.B
  io.regs.advCapAdapter.bits := sidebandChannel.io.layer.out.bits(127, 64)

  when(sidebandChannel.io.layer.out.valid) {
    io.regs.errMsgFatal := SBMsgCompare(
      sidebandChannel.io.layer.out.bits,
      SBM.ERRMSG_FATAL
    )
    io.regs.errMsgNonFatal := SBMsgCompare(
      sidebandChannel.io.layer.out.bits,
      SBM.ERRMSG_NONFATAL
    )
    io.regs.errMsgCorrectable := SBMsgCompare(
      sidebandChannel.io.layer.out.bits,
      SBM.ERRMSG_CORRECTABLE
    )
    io.regs.advCapAdapter.valid := SBMsgCompare(
      sidebandChannel.io.layer.out.bits,
      SBM.ADVCAP_ADAPTER
    )

    // 链路管理消息在这里转换为内部操作码，供 AdapterSM 判断对端请求或响应。
    when(
      SBMsgCompare(
        sidebandChannel.io.layer.out.bits,
        SBM.LINKMGMT_ADAPTER0_REQ_ACTIVE
      )
    ) {
      io.sb.rcv := SideBandMessage.REQ_ACTIVE
    }.elsewhen(
      SBMsgCompare(
        sidebandChannel.io.layer.out.bits,
        SBM.LINKMGMT_ADAPTER0_REQ_L1
      )
    ) {
      io.sb.rcv := SideBandMessage.REQ_L1
    }.elsewhen(
      SBMsgCompare(
        sidebandChannel.io.layer.out.bits,
        SBM.LINKMGMT_ADAPTER0_REQ_L2
      )
    ) {
      io.sb.rcv := SideBandMessage.REQ_L2
    }.elsewhen(
      SBMsgCompare(
        sidebandChannel.io.layer.out.bits,
        SBM.LINKMGMT_ADAPTER0_REQ_LINKRESET
      )
    ) {
      io.sb.rcv := SideBandMessage.REQ_LINKRESET
    }.elsewhen(
      SBMsgCompare(
        sidebandChannel.io.layer.out.bits,
        SBM.LINKMGMT_ADAPTER0_REQ_DISABLE
      )
    ) {
      io.sb.rcv := SideBandMessage.REQ_DISABLED
    }.elsewhen(
      SBMsgCompare(
        sidebandChannel.io.layer.out.bits,
        SBM.LINKMGMT_ADAPTER0_RSP_ACTIVE
      )
    ) {
      io.sb.rcv := SideBandMessage.RSP_ACTIVE
    }.elsewhen(
      SBMsgCompare(
        sidebandChannel.io.layer.out.bits,
        SBM.LINKMGMT_ADAPTER0_RSP_PMNAK
      )
    ) {
      io.sb.rcv := SideBandMessage.RSP_PMNAK
    }.elsewhen(
      SBMsgCompare(
        sidebandChannel.io.layer.out.bits,
        SBM.LINKMGMT_ADAPTER0_RSP_L1
      )
    ) {
      io.sb.rcv := SideBandMessage.RSP_L1
    }.elsewhen(
      SBMsgCompare(
        sidebandChannel.io.layer.out.bits,
        SBM.LINKMGMT_ADAPTER0_RSP_L2
      )
    ) {
      io.sb.rcv := SideBandMessage.RSP_L2
    }.elsewhen(
      SBMsgCompare(
        sidebandChannel.io.layer.out.bits,
        SBM.LINKMGMT_ADAPTER0_RSP_LINKRESET
      )
    ) {
      io.sb.rcv := SideBandMessage.RSP_LINKRESET
    }.elsewhen(
      SBMsgCompare(
        sidebandChannel.io.layer.out.bits,
        SBM.LINKMGMT_ADAPTER0_RSP_DISABLE
      )
    ) {
      io.sb.rcv := SideBandMessage.RSP_DISABLED
    }.elsewhen(
      SBMsgCompare(sidebandChannel.io.layer.out.bits, SBM.ADVCAP_ADAPTER)
    ) {
      io.sb.rcv := SideBandMessage.ADV_CAP
    }
  }

  // 将内部操作码打包成发往对端 D2D 的消息。能力通告额外携带固定的能力数据。
  when(io.sb.snt =/= SideBandMessage.NOP) {
    when(io.sb.snt === SideBandMessage.REQ_ACTIVE) {
      sbTxMsg := SBMsgCreate(
        base = SBM.LINKMGMT_ADAPTER0_REQ_ACTIVE,
        src = "D2D",
        dst = "D2D",
        remote = true
      )
      sbTxValid := true.B
    }.elsewhen(io.sb.snt === SideBandMessage.REQ_L1) {
      sbTxMsg := SBMsgCreate(
        base = SBM.LINKMGMT_ADAPTER0_REQ_L1,
        src = "D2D",
        dst = "D2D",
        remote = true
      )
      sbTxValid := true.B
    }.elsewhen(io.sb.snt === SideBandMessage.REQ_L2) {
      sbTxMsg := SBMsgCreate(
        base = SBM.LINKMGMT_ADAPTER0_REQ_L2,
        src = "D2D",
        dst = "D2D",
        remote = true
      )
      sbTxValid := true.B
    }.elsewhen(io.sb.snt === SideBandMessage.REQ_LINKRESET) {
      sbTxMsg := SBMsgCreate(
        base = SBM.LINKMGMT_ADAPTER0_REQ_LINKRESET,
        src = "D2D",
        dst = "D2D",
        remote = true
      )
      sbTxValid := true.B
    }.elsewhen(io.sb.snt === SideBandMessage.REQ_DISABLED) {
      sbTxMsg := SBMsgCreate(
        base = SBM.LINKMGMT_ADAPTER0_REQ_DISABLE,
        src = "D2D",
        dst = "D2D",
        remote = true
      )
      sbTxValid := true.B
    }.elsewhen(io.sb.snt === SideBandMessage.RSP_ACTIVE) {
      sbTxMsg := SBMsgCreate(
        base = SBM.LINKMGMT_ADAPTER0_RSP_ACTIVE,
        src = "D2D",
        dst = "D2D",
        remote = true
      )
      sbTxValid := true.B
    }.elsewhen(io.sb.snt === SideBandMessage.RSP_PMNAK) {
      sbTxMsg := SBMsgCreate(
        base = SBM.LINKMGMT_ADAPTER0_RSP_PMNAK,
        src = "D2D",
        dst = "D2D",
        remote = true
      )
      sbTxValid := true.B
    }.elsewhen(io.sb.snt === SideBandMessage.RSP_L1) {
      sbTxMsg := SBMsgCreate(
        base = SBM.LINKMGMT_ADAPTER0_RSP_L1,
        src = "D2D",
        dst = "D2D",
        remote = true
      )
      sbTxValid := true.B
    }.elsewhen(io.sb.snt === SideBandMessage.RSP_L2) {
      sbTxMsg := SBMsgCreate(
        base = SBM.LINKMGMT_ADAPTER0_RSP_L2,
        src = "D2D",
        dst = "D2D",
        remote = true
      )
      sbTxValid := true.B
    }.elsewhen(io.sb.snt === SideBandMessage.RSP_LINKRESET) {
      sbTxMsg := SBMsgCreate(
        base = SBM.LINKMGMT_ADAPTER0_RSP_LINKRESET,
        src = "D2D",
        dst = "D2D",
        remote = true
      )
      sbTxValid := true.B
    }.elsewhen(io.sb.snt === SideBandMessage.RSP_DISABLED) {
      sbTxMsg := SBMsgCreate(
        base = SBM.LINKMGMT_ADAPTER0_RSP_DISABLE,
        src = "D2D",
        dst = "D2D",
        remote = true
      )
      sbTxValid := true.B
    }.elsewhen(io.sb.snt === SideBandMessage.ADV_CAP) {
      sbTxMsg := SBMsgCreate(
        base = SBM.ADVCAP_ADAPTER,
        src = "D2D",
        dst = "D2D",
        remote = true,
        data = D2DSidebandConstant.ADV_CAP_MESSAGE_DATA
      )
      sbTxValid := true.B
    }
  }
}
