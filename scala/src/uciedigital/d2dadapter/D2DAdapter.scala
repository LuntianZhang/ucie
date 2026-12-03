package edu.berkeley.cs.uciedigital.d2dadapter

import chisel3._
import circt.stage.ChiselStage
import chisel3.util._
import edu.berkeley.cs.uciedigital.sideband._
import edu.berkeley.cs.uciedigital.interfaces._

// 顶层 FDI 接 ProtocolLayer，RDI 接 LogicalPhy，regs 接 UcieRegBridge。
class D2DAdapterIO(val fdiParams: FdiParams, val rdiParams: RdiParams)
    extends Bundle {
  val fdi = Flipped(new Fdi(fdiParams))
  val rdi = Flipped(new Rdi(rdiParams))
  val regs = new AdapterRegIO()
}

class D2DAdapter(
    val fdiParams: FdiParams,
    val rdiParams: RdiParams,
    val sbParams: SidebandParams
) extends Module {
  val io = IO(new D2DAdapterIO(fdiParams, rdiParams))

  // 主带数据和边带配置直接在两侧之间传递，要求对应位宽一致。
  assert(fdiParams.nBytes == rdiParams.nBytes)
  assert(fdiParams.ncWidth == rdiParams.ncWidth)

  val linkManager = Module(new AdapterSM(fdiParams, rdiParams, sbParams))
  val fdiStallHandler = Module(new FDIStallHandler())
  val rdiStallHandler = Module(new RDIStallHandler())

  val d2dSideband = Module(new D2DSidebandModule(fdiParams, sbParams))
  val d2dMainband = Module(
    new D2DMainbandModule(fdiParams, rdiParams, sbParams)
  )
  // 用寄存器在下一拍回应 RDI 时钟请求和 FDI 唤醒请求。
  val rdiClkAckReg = RegInit(false.B)
  val fdiWakeAckReg = RegInit(false.B)
  // 状态机内部使用 RDI 枚举，FDI 的请求和返回状态按相同编码转换。
  val fdiLpStateReqAsRdi = io.fdi.lpStateReq.asUInt.asTypeOf(RDIStateReq())
  val fdiPlStateSts =
    linkManager.io.fdi_pl_state_sts.asUInt.asTypeOf(FDIState())

  // 当前实现没有使用接口中的 lclk 字段。
  io.fdi.lclk := DontCare
  io.rdi.lclk := DontCare

  // 速率、链路配置等来自 LogicalPhy，Adapter 自己的链路状态由状态机提供。
  io.fdi.plSpeedmode := io.rdi.plSpeedmode
  io.fdi.plMaxSpeedmode := io.rdi.plMaxSpeedmode
  io.fdi.plLnkCfg := io.rdi.plLnkCfg
  io.fdi.plStateSts := fdiPlStateSts
  io.fdi.plInbandPres := linkManager.io.fdi_pl_inband_pres
  io.fdi.plTrainError := io.rdi.plTrainError
  // DVSEC 错误通知使能为高时，才把对应的 RDI 错误送给协议层。
  io.fdi.plNfError := io.rdi.plNfError && io.regs.nonFatalProtoReport
  io.fdi.plError := io.rdi.plError && io.regs.fatalProtoReport
  io.fdi.plCError := io.rdi.plCError && io.regs.corrProtoReport
  io.fdi.plPhyInRecenter := io.rdi.plPhyInRecenter
  // 当前固定使用 Streaming RAW 模式。链路通告就绪、Active 或重训练时报告协议有效。
  io.fdi.plProtocol := FDIProtocol.streamingNoManagementTransport
  io.fdi.plProtocolFlitFmt := FDIFlitFormat.rawFormat
  io.fdi.plProtocolVld :=
    linkManager.io.fdi_pl_inband_pres ||
      (linkManager.io.fdi_pl_state_sts === RDIState.active) ||
      (linkManager.io.fdi_pl_state_sts === RDIState.retrain)
  io.fdi.plRxActiveReq := linkManager.io.fdi_pl_rx_active_req
  io.fdi.plClkReq := true.B

  fdiWakeAckReg := io.fdi.lpWakeReq
  io.fdi.plWakeAck := fdiWakeAckReg

  rdiClkAckReg := io.rdi.plClkReq
  io.rdi.lpClkAck := rdiClkAckReg
  io.rdi.lpWakeReq := true.B

  // FDI 把协议层的状态请求、链路错误和接收就绪确认送入状态机。
  linkManager.io.fdi_lp_state_req := fdiLpStateReqAsRdi
  linkManager.io.fdi_lp_linkerror := io.fdi.lpLinkError
  linkManager.io.fdi_lp_rx_active_sts := io.fdi.lpRxActiveSts

  // 状态机向 LogicalPhy 提交状态请求和链路错误，并读取 RDI 当前状态和就绪指示。
  io.rdi.lpLinkError := linkManager.io.rdi_lp_linkerror
  io.rdi.lpStateReq := linkManager.io.rdi_lp_state_req
  linkManager.io.rdi_pl_state_sts := io.rdi.plStateSts
  linkManager.io.rdi_pl_inband_pres := io.rdi.plInbandPres

  // 状态机送出链路状态和能力交换结果，边带模块送出消息和错误状态。
  io.regs.linkState := linkManager.io.link_state
  io.regs.paramExchSuccess := linkManager.io.param_exch_success
  io.regs.sideband <> d2dSideband.io.regs

  // 状态机通过操作码收发链路管理消息，rdy 表示本拍发送的消息已被边带通道接收。
  d2dSideband.io.sb.snt := linkManager.io.sb_snd
  linkManager.io.sb_rcv := d2dSideband.io.sb.rcv
  linkManager.io.sb_rdy := d2dSideband.io.sb.rdy

  // FDI 边带接协议层。配置数据与有效位同向传递，发送额度由接收方反向归还。
  io.fdi.plCfg := d2dSideband.io.fdi.plCfg
  io.fdi.plCfgVld := d2dSideband.io.fdi.plCfgVld
  d2dSideband.io.fdi.plCfgCrd := io.fdi.plCfgCrd
  d2dSideband.io.fdi.lpCfg := io.fdi.lpCfg
  d2dSideband.io.fdi.lpCfgVld := io.fdi.lpCfgVld
  io.fdi.lpCfgCrd := d2dSideband.io.fdi.lpCfgCrd

  // RDI 边带接 LogicalPhy。和 FDI 一样，每个方向都有配置数据、有效位和反向额度。
  d2dSideband.io.rdi.plCfg := io.rdi.plCfg
  d2dSideband.io.rdi.plCfgVld := io.rdi.plCfgVld
  d2dSideband.io.rdi.plCfgCrd := io.rdi.plCfgCrd
  io.rdi.lpCfg := d2dSideband.io.rdi.lpCfg
  io.rdi.lpCfgVld := d2dSideband.io.rdi.lpCfgVld
  io.rdi.lpCfgCrd := d2dSideband.io.rdi.lpCfgCrd

  // RDI 暂停由 LogicalPhy 发起。主带先发完已缓存的发送数据，处理模块再通过 RDI 确认。
  rdiStallHandler.io.plStallReq := io.rdi.plStallReq
  d2dMainband.io.state.mainbandStallReq := rdiStallHandler.io.mainbandStallReq
  rdiStallHandler.io.mainbandStallDone := d2dMainband.io.state.mainbandStallDone
  io.rdi.lpStallAck := rdiStallHandler.io.lpStallAck

  // FDI 有独立的暂停握手。状态机需要退出 Active 时，通过它请求协议层暂停发送。
  fdiStallHandler.io.linkStallReq := linkManager.io.linkmgmt_stallreq
  linkManager.io.linkmgmt_stalldone := fdiStallHandler.io.linkStallDone
  io.fdi.plStallReq := fdiStallHandler.io.plStallReq
  fdiStallHandler.io.lpStallAck := io.fdi.lpStallAck

  // 主带根据 Adapter 链路状态和 FDI 接收握手，决定何时接收来自 RDI 的数据。
  d2dMainband.io.state.d2dState := linkManager.io.fdi_pl_state_sts
  d2dMainband.io.state.rxActiveReq := linkManager.io.fdi_pl_rx_active_req
  d2dMainband.io.state.rxActiveSts := io.fdi.lpRxActiveSts

  // 协议层通过 FDI 将发送就绪、数据有效和数据送进主带，主带用 plTrdy 告知能否接收。
  d2dMainband.io.fdi.lpIrdy := io.fdi.lpIrdy
  d2dMainband.io.fdi.lpValid := io.fdi.lpValid
  d2dMainband.io.fdi.lpData := io.fdi.lpData
  io.fdi.plTrdy := d2dMainband.io.fdi.plTrdy
  // 从 LogicalPhy 收到并缓存的数据，由主带通过 FDI 交给协议层。
  io.fdi.plValid := d2dMainband.io.fdi.plValid
  io.fdi.plData := d2dMainband.io.fdi.plData.asUInt

  // 发送方向：主带发送缓存 -> Adapter 顶层 RDI -> LogicalPhy 的 RDI 端口。
  // UcieDigitalTop 把两端 RDI 接在一起，LogicalPhy 再把发送数据交给 MainbandLaneController。
  // LogicalPhy 还在 Reset 时，只压低 lpIrdy。lpValid 和 lpData 仍直接来自发送缓存。
  val canPresentLpIrdy = io.rdi.plStateSts =/= RDIState.reset
  io.rdi.lpIrdy := d2dMainband.io.rdi.lpIrdy && canPresentLpIrdy
  io.rdi.lpValid := d2dMainband.io.rdi.lpValid
  io.rdi.lpData := d2dMainband.io.rdi.lpData.asUInt
  // LogicalPhy 用 plTrdy 表示能接收发送数据，主带用它判断当前缓存数据是否已被取走。
  d2dMainband.io.rdi.plTrdy := io.rdi.plTrdy
  // 接收方向：LogicalPhy -> Adapter 顶层 RDI -> 主带接收缓存 -> 协议层 FDI。
  // plValid 标记 LogicalPhy 送来的 plData 有效，是否采样由主带的接收条件决定。
  d2dMainband.io.rdi.plValid := io.rdi.plValid
  d2dMainband.io.rdi.plData := io.rdi.plData

}

// 单独生成 Adapter 的 SystemVerilog，便于检查模块接口。
object MainD2DAdapter extends App {
  ChiselStage.emitSystemVerilogFile(
    new D2DAdapter(
      new FdiParams(64, 32),
      RdiParams(64, 32),
      new SidebandParams()
    ),
    args = Array("-td", "./generatedVerilog/logphy"),
    firtoolOpts = Array(
      "-O=debug",
      "--disable-all-randomization",
      "--strip-debug-info",
      "--lowering-options=disallowLocalVariables"
    )
  )
}
