package edu.berkeley.cs.uciedigital.d2dadapter

import chisel3._
import chisel3.util._
import edu.berkeley.cs.uciedigital.sideband._
import edu.berkeley.cs.uciedigital.interfaces._

// 端口名以信号所在接口为前缀。FDI 接协议层，RDI 接 LogicalPhy。
class AdapterSMIO(val fdiParams: FdiParams, val rdiParams: RdiParams)
    extends Bundle {
  val fdi_lp_state_req = Input(RDIStateReq())
  val fdi_lp_linkerror = Input(Bool())
  val fdi_lp_rx_active_sts = Input(Bool())
  val fdi_pl_state_sts = Output(RDIState())
  val fdi_pl_rx_active_req = Output(Bool())
  val fdi_pl_inband_pres = Output(Bool())

  // 向 LogicalPhy 提出链路请求，并读取其当前状态和主带链路就绪指示。
  val rdi_lp_linkerror = Output(Bool())
  val rdi_lp_state_req = Output(RDIStateReq())
  val rdi_pl_state_sts = Input(RDIState())
  val rdi_pl_inband_pres = Input(Bool())

  // 对接 D2DSidebandModule。sb_rdy 为高表示本拍发送的操作码已被边带通道接收。
  val sb_snd = Output(UInt(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH))
  val sb_rcv = Input(UInt(D2DAdapterSignalSize.SIDEBAND_MESSAGE_OP_WIDTH))
  val sb_rdy = Input(Bool())

  // 对接 FDIStallHandler。离开 Active 前可通过它请求协议层暂停发送。
  val linkmgmt_stallreq = Output(Bool())
  val linkmgmt_stalldone = Input(Bool())

  // 对接 AdapterRegIO，供寄存器模块读取状态。
  val link_state = Output(RDIState())
  val param_exch_success = Output(Bool())
}

/** 统一管理 Adapter 的链路启动、链路复位、禁用、重训练和错误状态。
  * 主状态保存在 linkStateReg 中。处于 Reset 时，另用 linkInitStateReg 记录启动进度。
  */
class AdapterSM(
    val fdiParams: FdiParams,
    val rdiParams: RdiParams,
    val sbParams: SidebandParams
) extends Module {
  val io = IO(new AdapterSMIO(fdiParams, rdiParams))

  // 主状态和对外控制信号。保存上一拍的 FDI 请求，用于识别从 nop 到新请求的变化。
  val linkStateReg = RegInit(RDIState.reset)
  val fdiLpStateReqPrevReg = RegNext(io.fdi_lp_state_req)

  val rdiLpLinkErrorReg = RegInit(false.B)
  val rdiLpStateReqReg = RegInit(RDIStateReq.nop)
  val fdiPlRxActiveReqReg = RegInit(false.B)
  val fdiPlInbandPresReg = RegInit(false.B)
  val linkMgmtStallReqReg = RegInit(false.B)

  // 初始化阶段，以及能力通告和 Active 请求、响应的收发进度。
  val linkInitStateReg = RegInit(LinkInitState.INIT_START)
  val paramExchSbMsgRcvFlag = RegInit(false.B)
  val paramExchSbMsgSntFlag = RegInit(false.B)
  val activeSbMsgReqRcvFlag = RegInit(false.B)
  val activeSbMsgRspRcvFlag = RegInit(false.B)
  val activeSbMsgExtRspReg = RegInit(false.B)
  val activeSbMsgExtReqReg = RegInit(false.B)
  val transitionToActiveReg = RegInit(false.B)

  // Link Reset 握手进度：本地 FDI 请求、收到的对端消息、已交给边带通道的本地消息。
  val linkResetFdiReqReg = RegInit(false.B)
  val linkResetSbMsgReqRcvFlag = RegInit(false.B)
  val linkResetSbMsgRspRcvFlag = RegInit(false.B)
  val linkResetSbMsgExtRspReg = RegInit(false.B)
  val linkResetSbMsgExtReqReg = RegInit(false.B)

  // Disable 握手进度，分别记录本地请求和两端请求、响应的收发情况。
  val disabledFdiReqReg = RegInit(false.B)
  val disabledSbMsgReqRcvReg = RegInit(false.B)
  val disabledSbMsgRspRcvReg = RegInit(false.B)
  val disabledSbMsgExtRspReg = RegInit(false.B)
  val disabledSbMsgExtReqReg = RegInit(false.B)

  // FDI 和寄存器看到同一个 Adapter 链路状态。能力通告已发送且已收到对端通告才报告成功。
  io.rdi_lp_linkerror := rdiLpLinkErrorReg
  io.rdi_lp_state_req := rdiLpStateReqReg
  io.fdi_pl_state_sts := linkStateReg
  io.fdi_pl_rx_active_req := fdiPlRxActiveReqReg
  io.fdi_pl_inband_pres := fdiPlInbandPresReg
  io.linkmgmt_stallreq := linkMgmtStallReqReg
  io.link_state := linkStateReg
  io.param_exch_success := paramExchSbMsgSntFlag && paramExchSbMsgRcvFlag

  // 退出 Active 时检查 FDI 发送是否暂停，以及接收请求和接收确认是否都已撤销。
  val linkErrorPhySts = io.rdi_pl_state_sts === RDIState.linkError
  val stallHandshakeDone = linkMgmtStallReqReg && io.linkmgmt_stalldone
  val rxDeactive = !io.fdi_lp_rx_active_sts && !fdiPlRxActiveReqReg
  val retrainPhySts = io.rdi_pl_state_sts === RDIState.retrain
  // LogicalPhy 完成重训练并回到 Active，而且协议层请求 Active 时，可以恢复链路。
  val retrainResumeActive = (io.rdi_pl_state_sts === RDIState.active) &&
    (io.fdi_lp_state_req === RDIStateReq.active)

  // 启动流程按阶段决定 RDI 状态请求、FDI 就绪信号和待发的边带操作码。
  val activeEntry = WireDefault(false.B)
  val linkInitFdiPlInbandPres = WireDefault(false.B)
  val linkInitFdiPlRxActiveReq = WireDefault(false.B)
  val linkInitRdiLpStateReq = WireDefault(RDIStateReq.nop)
  val linkInitSbSnd = WireDefault(SideBandMessage.NOP)

  when(linkStateReg === RDIState.reset) {
    switch(linkInitStateReg) {
      is(LinkInitState.INIT_START) {
        when(io.rdi_pl_inband_pres) {
          linkInitRdiLpStateReq := RDIStateReq.nop
        }
      }
      is(LinkInitState.RDI_BRINGUP) {
        // RDI 先进入 Active，随后才能交换 Adapter 能力。
        linkInitRdiLpStateReq := RDIStateReq.active
      }
      is(LinkInitState.PARAM_EXCH) {
        linkInitRdiLpStateReq := RDIStateReq.active
        when(!paramExchSbMsgSntFlag) {
          linkInitSbSnd := SideBandMessage.ADV_CAP
        }
      }
      is(LinkInitState.FDI_BRINGUP) {
        // 收到远端 Active 请求后，先请本地协议层开启接收，再向远端回复。
        linkInitFdiPlInbandPres := true.B
        linkInitRdiLpStateReq := RDIStateReq.active
        linkInitFdiPlRxActiveReq := activeSbMsgReqRcvFlag

        when(
          io.fdi_lp_rx_active_sts && linkInitFdiPlRxActiveReq && !activeSbMsgExtRspReg
        ) {
          linkInitSbSnd := SideBandMessage.RSP_ACTIVE
        }.elsewhen(transitionToActiveReg && !activeSbMsgExtReqReg) {
          linkInitSbSnd := SideBandMessage.REQ_ACTIVE
        }
      }
      is(LinkInitState.INIT_DONE) {
        activeEntry := true.B
        linkInitFdiPlInbandPres := true.B
        linkInitFdiPlRxActiveReq := true.B
        linkInitRdiLpStateReq := RDIStateReq.active
      }
    }
  }.elsewhen(linkStateReg === RDIState.active) {
    activeEntry := true.B
    linkInitFdiPlInbandPres := true.B
    linkInitFdiPlRxActiveReq := true.B
    linkInitRdiLpStateReq := RDIStateReq.active
  }

  // 收到对端 Link Reset 响应，或发给对端的响应已被通道接收，表示边带握手达到切换条件。
  val linkResetEntry = WireDefault(false.B)
  val linkResetSbSnd = WireDefault(SideBandMessage.NOP)
  when(
    linkStateReg === RDIState.reset ||
      linkStateReg === RDIState.active ||
      linkStateReg === RDIState.retrain
  ) {
    linkResetEntry := linkResetSbMsgExtRspReg || linkResetSbMsgRspRcvFlag

    when(
      linkResetFdiReqReg && !linkResetSbMsgReqRcvFlag && !linkResetSbMsgExtReqReg
    ) {
      linkResetSbSnd := SideBandMessage.REQ_LINKRESET
    }.elsewhen(linkResetSbMsgReqRcvFlag && !linkResetSbMsgExtRspReg) {
      linkResetSbSnd := SideBandMessage.RSP_LINKRESET
    }
  }

  // Disable 与 Link Reset 各自跟踪握手。处于 Link Reset 时仍可发起或响应 Disable。
  val disabledEntry = WireDefault(false.B)
  val disabledSbSnd = WireDefault(SideBandMessage.NOP)
  when(
    linkStateReg === RDIState.reset ||
      linkStateReg === RDIState.active ||
      linkStateReg === RDIState.retrain ||
      linkStateReg === RDIState.linkReset
  ) {
    disabledEntry := disabledSbMsgExtRspReg || disabledSbMsgRspRcvReg

    when(
      disabledFdiReqReg && !disabledSbMsgReqRcvReg && !disabledSbMsgExtReqReg
    ) {
      disabledSbSnd := SideBandMessage.REQ_DISABLED
    }.elsewhen(disabledSbMsgReqRcvReg && !disabledSbMsgExtRspReg) {
      disabledSbSnd := SideBandMessage.RSP_DISABLED
    }
  }

  // 多条管理消息同时待发时，优先选 Disable，其次 Link Reset，最后是初始化消息。
  // 初始化消息只在 Reset 发送。进入 Link Reset 后，这里只选择 Disable 消息。
  val disabledSbSelected = WireDefault(false.B)
  val linkResetSbSelected = WireDefault(false.B)
  val linkInitSbSelected = WireDefault(false.B)

  io.sb_snd := SideBandMessage.NOP
  when(linkStateReg === RDIState.reset) {
    when(disabledSbSnd =/= SideBandMessage.NOP) {
      io.sb_snd := disabledSbSnd
      disabledSbSelected := true.B
    }.elsewhen(linkResetSbSnd =/= SideBandMessage.NOP) {
      io.sb_snd := linkResetSbSnd
      linkResetSbSelected := true.B
    }.elsewhen(linkInitSbSnd =/= SideBandMessage.NOP) {
      io.sb_snd := linkInitSbSnd
      linkInitSbSelected := true.B
    }
  }.elsewhen(linkStateReg === RDIState.active) {
    when(disabledSbSnd =/= SideBandMessage.NOP) {
      io.sb_snd := disabledSbSnd
      disabledSbSelected := true.B
    }.elsewhen(linkResetSbSnd =/= SideBandMessage.NOP) {
      io.sb_snd := linkResetSbSnd
      linkResetSbSelected := true.B
    }
  }.elsewhen(linkStateReg === RDIState.retrain) {
    when(disabledSbSnd =/= SideBandMessage.NOP) {
      io.sb_snd := disabledSbSnd
      disabledSbSelected := true.B
    }.elsewhen(linkResetSbSnd =/= SideBandMessage.NOP) {
      io.sb_snd := linkResetSbSnd
      linkResetSbSelected := true.B
    }
  }.elsewhen(linkStateReg === RDIState.linkReset) {
    when(disabledSbSnd =/= SideBandMessage.NOP) {
      io.sb_snd := disabledSbSnd
      disabledSbSelected := true.B
    }
  }

  // 消息被选中且通道确认后，才更新相应的发送记录。
  val disabledSbAccepted = disabledSbSelected && io.sb_rdy
  val linkResetSbAccepted = linkResetSbSelected && io.sb_rdy
  val linkInitSbAccepted = linkInitSbSelected && io.sb_rdy

  // 协议层报告的链路错误打一拍后通过 RDI 转给 LogicalPhy。
  rdiLpLinkErrorReg := io.fdi_lp_linkerror

  // Reset 期间按顺序完成 RDI 启动、能力交换、FDI 和对端的 Active 握手。
  when(linkStateReg === RDIState.reset) {
    paramExchSbMsgRcvFlag := false.B
    paramExchSbMsgSntFlag := false.B
    activeSbMsgReqRcvFlag := false.B
    activeSbMsgRspRcvFlag := false.B
    activeSbMsgExtRspReg := false.B
    activeSbMsgExtReqReg := false.B
    transitionToActiveReg := false.B

    switch(linkInitStateReg) {
      is(LinkInitState.INIT_START) {
        when(io.rdi_pl_inband_pres) {
          linkInitStateReg := LinkInitState.RDI_BRINGUP
        }
      }
      is(LinkInitState.RDI_BRINGUP) {
        when(io.rdi_pl_state_sts === RDIState.active) {
          linkInitStateReg := LinkInitState.PARAM_EXCH
        }
      }
      is(LinkInitState.PARAM_EXCH) {
        // 分别记录本地 ADV_CAP 已交给通道和已收到对端 ADV_CAP，两者齐备才进入下一阶段。
        when(io.sb_rcv === SideBandMessage.ADV_CAP) {
          paramExchSbMsgRcvFlag := true.B
        }.otherwise {
          paramExchSbMsgRcvFlag := paramExchSbMsgRcvFlag
        }

        when(linkInitSbAccepted && linkInitSbSnd === SideBandMessage.ADV_CAP) {
          paramExchSbMsgSntFlag := true.B
        }.otherwise {
          paramExchSbMsgSntFlag := paramExchSbMsgSntFlag
        }

        when(paramExchSbMsgSntFlag && paramExchSbMsgRcvFlag) {
          linkInitStateReg := LinkInitState.FDI_BRINGUP
        }
      }
      is(LinkInitState.FDI_BRINGUP) {
        when(io.sb_rcv === SideBandMessage.RSP_ACTIVE) {
          activeSbMsgRspRcvFlag := true.B
        }.otherwise {
          activeSbMsgRspRcvFlag := activeSbMsgRspRcvFlag
        }

        when(io.sb_rcv === SideBandMessage.REQ_ACTIVE) {
          activeSbMsgReqRcvFlag := true.B
        }.otherwise {
          activeSbMsgReqRcvFlag := activeSbMsgReqRcvFlag
        }

        when(
          linkInitSbAccepted && linkInitSbSnd === SideBandMessage.RSP_ACTIVE
        ) {
          activeSbMsgExtRspReg := true.B
        }.otherwise {
          activeSbMsgExtRspReg := activeSbMsgExtRspReg
        }

        when(
          linkInitSbAccepted && linkInitSbSnd === SideBandMessage.REQ_ACTIVE
        ) {
          activeSbMsgExtReqReg := true.B
        }.otherwise {
          activeSbMsgExtReqReg := activeSbMsgExtReqReg
        }

        // FDI 请求从 nop 变为 active 时，记下本地需要向对端发 Active 请求。
        when(
          io.fdi_lp_state_req === RDIStateReq.active &&
            fdiLpStateReqPrevReg === RDIStateReq.nop
        ) {
          transitionToActiveReg := true.B
        }.otherwise {
          transitionToActiveReg := transitionToActiveReg
        }

        // 本地 Active 响应已交给通道，并收到对端 Active 响应后，初始化完成。
        when(activeSbMsgExtRspReg && activeSbMsgRspRcvFlag) {
          linkInitStateReg := LinkInitState.INIT_DONE
        }
      }
      is(LinkInitState.INIT_DONE) {
        linkInitStateReg := LinkInitState.INIT_DONE
      }
    }
  }.elsewhen(linkStateReg === RDIState.active) {
    linkInitStateReg := LinkInitState.INIT_DONE
  }.otherwise {
    linkInitStateReg := LinkInitState.INIT_START
    paramExchSbMsgRcvFlag := false.B
    paramExchSbMsgSntFlag := false.B
    activeSbMsgReqRcvFlag := false.B
    activeSbMsgRspRcvFlag := false.B
    activeSbMsgExtRspReg := false.B
    activeSbMsgExtReqReg := false.B
    transitionToActiveReg := false.B
  }

  // 在 Reset 中，只把 FDI 从 nop 转到 linkReset 当作新请求。
  // 在 Active 或 Retrain 中，看到 FDI 请求 linkReset 就记录下来并进行边带握手。
  when(
    linkStateReg === RDIState.reset ||
      linkStateReg === RDIState.active ||
      linkStateReg === RDIState.retrain
  ) {
    when(
      linkStateReg === RDIState.reset &&
        io.fdi_lp_state_req === RDIStateReq.linkReset &&
        fdiLpStateReqPrevReg === RDIStateReq.nop
    ) {
      linkResetFdiReqReg := true.B
    }.elsewhen(
      io.fdi_lp_state_req === RDIStateReq.linkReset &&
        linkStateReg =/= RDIState.reset
    ) {
      linkResetFdiReqReg := true.B
    }.otherwise {
      linkResetFdiReqReg := linkResetFdiReqReg
    }

    when(
      linkResetSbAccepted && linkResetSbSnd === SideBandMessage.REQ_LINKRESET
    ) {
      linkResetSbMsgExtReqReg := true.B
    }.otherwise {
      linkResetSbMsgExtReqReg := linkResetSbMsgExtReqReg
    }

    when(
      linkResetSbAccepted && linkResetSbSnd === SideBandMessage.RSP_LINKRESET
    ) {
      linkResetSbMsgExtRspReg := true.B
    }.otherwise {
      linkResetSbMsgExtRspReg := linkResetSbMsgExtRspReg
    }

    when(io.sb_rcv === SideBandMessage.REQ_LINKRESET) {
      linkResetSbMsgReqRcvFlag := true.B
    }.otherwise {
      linkResetSbMsgReqRcvFlag := linkResetSbMsgReqRcvFlag
    }

    when(io.sb_rcv === SideBandMessage.RSP_LINKRESET) {
      linkResetSbMsgRspRcvFlag := true.B
    }.otherwise {
      linkResetSbMsgRspRcvFlag := linkResetSbMsgRspRcvFlag
    }
  }.otherwise {
    linkResetFdiReqReg := false.B
    linkResetSbMsgReqRcvFlag := false.B
    linkResetSbMsgRspRcvFlag := false.B
    linkResetSbMsgExtRspReg := false.B
    linkResetSbMsgExtReqReg := false.B
  }

  // Reset 中同样检查 FDI 请求从 nop 变为 disabled。其他允许的状态直接记录 disabled 请求。
  when(
    linkStateReg === RDIState.reset ||
      linkStateReg === RDIState.active ||
      linkStateReg === RDIState.retrain ||
      linkStateReg === RDIState.linkReset
  ) {
    when(
      linkStateReg === RDIState.reset &&
        io.fdi_lp_state_req === RDIStateReq.disabled &&
        fdiLpStateReqPrevReg === RDIStateReq.nop
    ) {
      disabledFdiReqReg := true.B
    }.elsewhen(
      io.fdi_lp_state_req === RDIStateReq.disabled &&
        linkStateReg =/= RDIState.reset
    ) {
      disabledFdiReqReg := true.B
    }.otherwise {
      disabledFdiReqReg := disabledFdiReqReg
    }

    when(disabledSbAccepted && disabledSbSnd === SideBandMessage.REQ_DISABLED) {
      disabledSbMsgExtReqReg := true.B
    }.otherwise {
      disabledSbMsgExtReqReg := disabledSbMsgExtReqReg
    }

    when(disabledSbAccepted && disabledSbSnd === SideBandMessage.RSP_DISABLED) {
      disabledSbMsgExtRspReg := true.B
    }.otherwise {
      disabledSbMsgExtRspReg := disabledSbMsgExtRspReg
    }

    when(io.sb_rcv === SideBandMessage.REQ_DISABLED) {
      disabledSbMsgReqRcvReg := true.B
    }.otherwise {
      disabledSbMsgReqRcvReg := disabledSbMsgReqRcvReg
    }

    when(io.sb_rcv === SideBandMessage.RSP_DISABLED) {
      disabledSbMsgRspRcvReg := true.B
    }.otherwise {
      disabledSbMsgRspRcvReg := disabledSbMsgRspRcvReg
    }
  }.otherwise {
    disabledFdiReqReg := false.B
    disabledSbMsgReqRcvReg := false.B
    disabledSbMsgRspRcvReg := false.B
    disabledSbMsgExtReqReg := false.B
    disabledSbMsgExtRspReg := false.B
  }

  // 从 Active 转入 Link Reset、Disabled 或 Retrain 前，请求协议层暂停发送。
  when(linkStateReg === RDIState.active) {
    linkMgmtStallReqReg := linkResetEntry || disabledEntry || retrainPhySts
  }.otherwise {
    linkMgmtStallReqReg := false.B
  }

  // 正常 Active 时保持接收开启。准备退出或遇到链路错误时，撤销接收请求。
  when(linkStateReg === RDIState.active) {
    when(linkResetEntry || disabledEntry || retrainPhySts || linkErrorPhySts) {
      fdiPlRxActiveReqReg := false.B
    }.otherwise {
      fdiPlRxActiveReqReg := true.B
    }
  }.otherwise {
    when(linkResetEntry || disabledEntry || linkErrorPhySts) {
      fdiPlRxActiveReqReg := false.B
    }.otherwise {
      fdiPlRxActiveReqReg := linkInitFdiPlRxActiveReq
    }
  }

  // 根据初始化进度、主状态和 PHY 错误生成给 FDI 的主带链路就绪指示。
  when(linkStateReg === RDIState.reset) {
    when(linkErrorPhySts) {
      fdiPlInbandPresReg := false.B
    }.otherwise {
      fdiPlInbandPresReg := linkInitFdiPlInbandPres
    }
  }.elsewhen(
    linkStateReg === RDIState.linkError ||
      linkStateReg === RDIState.disabled ||
      linkStateReg === RDIState.linkReset
  ) {
    fdiPlInbandPresReg := false.B
  }.otherwise {
    when(linkErrorPhySts) {
      fdiPlInbandPresReg := false.B
    }.otherwise {
      fdiPlInbandPresReg := true.B
    }
  }

  // 根据 Adapter 当前状态和协议层的请求，生成送给 LogicalPhy 的 RDI 状态请求。
  rdiLpStateReqReg := rdiLpStateReqReg
  when(linkStateReg === RDIState.reset) {
    rdiLpStateReqReg := linkInitRdiLpStateReq
  }.elsewhen(linkStateReg === RDIState.active) {
    when(retrainPhySts) {
      rdiLpStateReqReg := RDIStateReq.retrain
    }.otherwise {
      rdiLpStateReqReg := RDIStateReq.active
    }
  }.elsewhen(linkStateReg === RDIState.retrain) {
    when(retrainResumeActive) {
      rdiLpStateReqReg := RDIStateReq.active
    }.otherwise {
      rdiLpStateReqReg := RDIStateReq.nop
    }
  }.elsewhen(linkStateReg === RDIState.linkError) {
    when(
      io.fdi_lp_state_req === RDIStateReq.active &&
        io.rdi_pl_state_sts === RDIState.linkError
    ) {
      rdiLpStateReqReg := RDIStateReq.active
    }.otherwise {
      rdiLpStateReqReg := RDIStateReq.nop
    }
  }.elsewhen(linkStateReg === RDIState.disabled) {
    when(io.fdi_lp_state_req === RDIStateReq.active) {
      rdiLpStateReqReg := RDIStateReq.active
    }.otherwise {
      rdiLpStateReqReg := RDIStateReq.disabled
    }
  }.elsewhen(linkStateReg === RDIState.linkReset) {
    when(io.fdi_lp_state_req === RDIStateReq.active) {
      rdiLpStateReqReg := RDIStateReq.active
    }.otherwise {
      rdiLpStateReqReg := RDIStateReq.linkReset
    }
  }

  // 更新 Adapter 主状态。RDI 链路错误优先，正常退出 Active 还要等 FDI 停发且接收关闭。
  switch(linkStateReg) {
    is(RDIState.reset) {
      when(linkErrorPhySts) {
        linkStateReg := RDIState.linkError
      }.elsewhen(disabledEntry && rxDeactive) {
        linkStateReg := RDIState.disabled
      }.elsewhen(linkResetEntry && rxDeactive) {
        linkStateReg := RDIState.linkReset
      }.elsewhen(activeEntry) {
        linkStateReg := RDIState.active
      }
    }
    is(RDIState.active) {
      when(linkErrorPhySts) {
        linkStateReg := RDIState.linkError
      }.elsewhen(disabledEntry && rxDeactive && stallHandshakeDone) {
        linkStateReg := RDIState.disabled
      }.elsewhen(linkResetEntry && rxDeactive && stallHandshakeDone) {
        linkStateReg := RDIState.linkReset
      }.elsewhen(retrainPhySts && rxDeactive && stallHandshakeDone) {
        linkStateReg := RDIState.retrain
      }
    }
    is(RDIState.retrain) {
      when(linkErrorPhySts) {
        linkStateReg := RDIState.linkError
      }.elsewhen(disabledEntry) {
        linkStateReg := RDIState.disabled
      }.elsewhen(linkResetEntry) {
        linkStateReg := RDIState.linkReset
      }.elsewhen(retrainResumeActive) {
        // UCIe 图 10-6 允许 Retrain 和 Active 双向切换。
        // LogicalPhy 完成重训练且协议层重新请求 Active 时，直接恢复 Active。
        linkStateReg := RDIState.active
      }
    }
    is(RDIState.linkError) {
      // FDI 接收关闭后，协议层请求 Active 或 RDI 报告 LinkError 都可触发回到 Reset。
      when(
        (io.fdi_lp_state_req === RDIStateReq.active ||
          io.rdi_pl_state_sts === RDIState.linkError) && rxDeactive
      ) {
        linkStateReg := RDIState.reset
      }
    }
    is(RDIState.disabled) {
      // 协议层请求重新启链，或 LogicalPhy 回到 Reset 时，重新走初始化流程。
      when(linkErrorPhySts) {
        linkStateReg := RDIState.linkError
      }.elsewhen(
        io.fdi_lp_state_req === RDIStateReq.active ||
          io.rdi_pl_state_sts === RDIState.reset
      ) {
        linkStateReg := RDIState.reset
      }
    }
    is(RDIState.linkReset) {
      when(linkErrorPhySts) {
        linkStateReg := RDIState.linkError
      }.elsewhen(disabledEntry && rxDeactive) {
        linkStateReg := RDIState.disabled
      }.elsewhen(
        io.fdi_lp_state_req === RDIStateReq.active ||
          io.rdi_pl_state_sts === RDIState.reset
      ) {
        linkStateReg := RDIState.reset
      }
    }
  }
}
