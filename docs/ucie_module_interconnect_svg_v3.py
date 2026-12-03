# -*- coding: utf-8 -*-
"""Vector (SVG) edition of the UCIe module interconnect diagram."""
import re
from html import escape as _esc
from PIL import ImageFont

W, H = 3400, 1950
BG = "#F4F6FA"
INK = "#1B2430"
MUTED = "#4E5C6E"
LINE = "#C7D0DC"

FONT_CN = r"C:\Windows\Fonts\msyh.ttc"
FONT_CN_BD = r"C:\Windows\Fonts\msyhbd.ttc"
FONT_MONO = r"C:\Windows\Fonts\consola.ttf"
FONT_MONO_BD = r"C:\Windows\Fonts\consolab.ttf"

C_MAIN = "#2F6FB0"
C_SB = "#1F9E8F"
C_REG = "#8264B0"
C_CTRL = "#71808F"

CJK = re.compile(r"[\u3000-\u9fff\uff00-\uffef]")
CN_FAMILY = "'Microsoft YaHei UI','Microsoft YaHei','Noto Sans CJK SC','PingFang SC',sans-serif"
MONO_FAMILY = "'Consolas','Cascadia Mono','DejaVu Sans Mono',monospace"
FAMILY = {FONT_CN: (CN_FAMILY, "normal"), FONT_CN_BD: (CN_FAMILY, "bold"),
          FONT_MONO: (MONO_FAMILY, "normal"), FONT_MONO_BD: (MONO_FAMILY, "bold")}
_fonts = {}


def px(v):
    return v


def font(path, size):
    key = (path, size)
    if key not in _fonts:
        _fonts[key] = ImageFont.truetype(path, max(1, int(round(size))))
    return _fonts[key]


def _esc_text(s):
    return _esc(s, quote=False)


class SVG:
    def __init__(self):
        self.el = []

    def add(self, s):
        self.el.append(s)

    def text(self, x, y, s, path, size, fill=INK, anchor="la"):
        if s is None or s == "":
            return
        f = font(path, size)
        a, desc = f.getmetrics()
        fam, weight = FAMILY[path]
        attrs = [f'x="{x:.1f}"', f'font-family="{fam}"', f'font-size="{size:.2f}"',
                 f'fill="{fill}"']
        if anchor == "mm":
            attrs += ['text-anchor="middle"']
            base = y + (a - desc) / 2.0
        elif anchor == "ma":
            attrs += ['text-anchor="middle"']
            base = y + a
        elif anchor == "ra":
            attrs += ['text-anchor="end"']
            base = y + a
        else:
            base = y + a
        if weight != "normal":
            attrs += ['font-weight="700"']
        self.el.append("<text %s y=\"%.1f\" xml:space=\"preserve\">%s</text>" %
                       (" ".join(attrs), base, _esc_text(s)))

    def rect(self, x, y, w, h, fill=None, outline=None, width=1, rx=0):
        a = [f'x="{x:.1f}"', f'y="{y:.1f}"', f'width="{w:.1f}"', f'height="{h:.1f}"']
        if rx:
            a.append(f'rx="{rx}"')
        if fill:
            a.append(f'fill="{fill}"')
        else:
            a.append('fill="none"')
        if outline:
            a.append(f'stroke="{outline}"')
            a.append(f'stroke-width="{width}"')
        self.el.append("<rect %s/>" % " ".join(a))

    def line(self, x1, y1, x2, y2, stroke, width=1, dash=None):
        a = [f'x1="{x1:.1f}"', f'y1="{y1:.1f}"', f'x2="{x2:.1f}"', f'y2="{y2:.1f}"',
             f'stroke="{stroke}"', f'stroke-width="{width}"']
        if dash:
            a.append(f'stroke-dasharray="{dash[0]} {dash[1]}"')
        self.el.append("<line %s/>" % " ".join(a))

    def poly(self, pts, fill):
        p = " ".join(f"{x:.1f},{y:.1f}" for x, y in pts)
        self.el.append(f'<polygon points="{p}" fill="{fill}"/>')

    def save(self, path):
        head = ['<?xml version="1.0" encoding="UTF-8"?>',
                f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" '
                f'viewBox="0 0 {W} {H}" role="img" '
                f'aria-label="UCIe 数字栈模块互联与信号接口">',
                '<title>UCIe 数字栈：模块互联与信号接口</title>',
                '<desc>ProtocolLayer / D2DAdapter / LogicalPhy / UcieTL / PHY 的互联关系与 FDI、RDI、PHY 侧信号接口。</desc>',
                '<g shape-rendering="geometricPrecision" text-rendering="optimizeLegibility">']
        with open(path, "w", encoding="utf-8", newline="\n") as fh:
            fh.write("\n".join(head + self.el + ["</g>", "</svg>", ""]))


svg = SVG()


class D:
    def rectangle(self, box, fill=None, outline=None, width=1):
        x1, y1, x2, y2 = box
        svg.rect(x1, y1, x2 - x1, y2 - y1, fill, outline, width)

    def line(self, pts, fill=None, width=1):
        svg.line(pts[0], pts[1], pts[2], pts[3], fill or INK, width)

    def rounded_rectangle(self, box, radius=0, fill=None, outline=None, width=1):
        x1, y1, x2, y2 = box
        svg.rect(x1, y1, x2 - x1, y2 - y1, fill, outline, width, rx=radius)


d = D()


def text(x, y, s, path, size, fill=INK, anchor="la"):
    svg.text(x, y, s, path, size, fill, anchor)


def text_fit(x, y, s, path, size, fill, maxw, anchor="la", minsize=11):
    fs = size
    while fs > minsize:
        if font(path, fs).getlength(s) <= maxw:
            break
        fs -= 1
    svg.text(x, y, s, path, fs, fill, anchor)
    return fs


def mixed(x, y, s, size, fill, maxw, minsize=11.5):
    path = FONT_CN if CJK.search(s) else FONT_MONO
    return text_fit(x, y, s, path, size, fill, maxw, minsize=minsize)


def rbox(x, y, w, h, fill, outline, r=14, width=2, shadow=True):
    if shadow:
        svg.rect(x + 4, y + 6, w, h, "#E4E8EF", rx=r)
    svg.rect(x, y, w, h, fill, outline, width, rx=r)


def _dash(pts, color, width, dash=10, gap=7):
    for (x1, y1), (x2, y2) in zip(pts[:-1], pts[1:]):
        svg.line(x1, y1, x2, y2, color, width, (dash, gap))


def hline(x1, y1, x2, y2, color, width=2, dash=None, gap=None):
    if dash:
        svg.line(x1, y1, x2, y2, color, width, (dash, gap))
    else:
        svg.line(x1, y1, x2, y2, color, width)


def arrow(x1, y1, x2, y2, color, width=3, dash=None, gap=None, both=False, head=12):
    if dash:
        svg.line(x1, y1, x2, y2, color, width, (dash, gap))
    else:
        svg.line(x1, y1, x2, y2, color, width)
    import math
    ang = math.atan2(y2 - y1, x2 - x1)

    def tri(tx, ty, a):
        p1 = (tx - head * math.cos(a - 0.42), ty - head * math.sin(a - 0.42))
        p2 = (tx - head * math.cos(a + 0.42), ty - head * math.sin(a + 0.42))
        svg.poly([(tx, ty), p1, p2], color)

    tri(x2, y2, ang)
    if both:
        tri(x1, y1, ang + math.pi)


def badge(x, y, w, h, s, fill, outline, fg, size=16, mono=True):
    rbox(x, y, w, h, fill, outline, r=8, width=2, shadow=False)
    text(x + w / 2, y + h / 2 + 1, s, FONT_MONO_BD, size, fg, anchor="mm")


def bullets(x, y, w, items, row=36, size=17, color=INK):
    for i, s in enumerate(items):
        yy = y + i * row
        svg.rect(x, yy + 8, 7, 7, color)
        text_fit(x + 18, yy, s, FONT_CN, size, color, w - 18)

# ------------------------------------------------------------------ background
d.rectangle([0, 0, px(W), px(H)], fill=BG)
d.rectangle([0, 0, px(W), px(150)], fill="#EDF1F7")

# ------------------------------------------------------------------ title
text(60, 40, "UCIe 数字栈：模块互联与信号接口", FONT_CN_BD, 48, INK)
text_fit(62, 104,
         "Standard Package · Streaming RAW ｜ FDI / RDI：64 Byte，16 lane × 32 bit ｜ 边带：1 bit ｜ 寄存器：TL-MMIO 64 bit",
         FONT_CN, 22, MUTED, 2000)

# legend
lx, ly = 2140, 46
rbox(lx, ly, 1140, 96, "#FFFFFF", LINE, r=12, width=1, shadow=False)
leg = [(C_MAIN, False, "主带数据"), (C_SB, True, "边带 / cfg"),
       (C_REG, True, "寄存器 / 控制"), (C_CTRL, False, "状态 / 时钟")]
for i, (c, dashed, lab) in enumerate(leg):
    yy = ly + 26 + i * 20
    if dashed:
        _dash([(lx + 20, yy), (lx + 66, yy)], c, 3, 7, 5)
    else:
        d.line([px(lx + 20), px(yy), px(lx + 66), px(yy)], fill=c, width=px(3))
    text(lx + 78, yy - 9, lab, FONT_CN, 17, INK)

# ------------------------------------------------------------------ SoC
sx, sy, sw, sh = 60, 360, 330, 460
rbox(sx, sy, sw, sh, "#E9EFF8", "#6F8FB8")
text(sx + 22, sy + 20, "本地 SoC / 互连", FONT_CN_BD, 26, INK)
hline(sx + 20, sy + 62, sx + sw - 20, sy + 62, "#A9BDD6", 2)
bullets(sx + 22, sy + 84, sw - 40, [
    "TL Master：发起 A → 对端",
    "TL Slave：接收对端 A",
    "控制总线：MMIO",
    "managerRegion 业务窗口",
], row=48, size=18.5)
text_fit(sx + 22, sy + 300, "TL-UL ｜ A/D 通道 ｜ data 256 bit",
         FONT_MONO, 14, MUTED, sw - 40)
text_fit(sx + 22, sy + 390, "pbus.coupleTo { regNode }", FONT_MONO, 14, MUTED, sw - 40)

# ------------------------------------------------------------------ UcieTL
tx, ty, tw, th = 450, 230, 500, 790
rbox(tx, ty, tw, th, "#FDF3E3", "#C08A3E")
text(tx + 22, ty + 18, "UcieTL / UcieChipletLink", FONT_CN_BD, 24, INK)
text(tx + 22, ty + 50, "tilelink/TileLink.scala", FONT_MONO, 13.5, "#8A6A34")
hline(tx + 20, ty + 72, tx + tw - 20, ty + 72, "#DDBA82", 2)

subs = [
    ("TL 成帧与缓冲", ["UcieTXA / UcieTXD + 1b tag", "A/D buffer：63 深"], 92, 126),
    ("Credit 流控", ["CreditCounter × 2", "credit_a / credit_d / credit_valid"], 230, 126),
    ("RX ValidFramer", ["16 lane × 32 bit", "找 valid 起点 → 512b 对齐"], 368, 126),
    ("跨时钟与寄存器", ["AsyncQueue <-> txDiv / rxDiv / sbClk", "UcieTLRegs · UcieClkRegs"], 506, 142),
]
for title, lines, oy, hh in subs:
    rbox(tx + 22, ty + oy, tw - 44, hh, "#FFF9EE", "#D9B273", r=10, width=1, shadow=False)
    text(tx + 36, ty + oy + 12, title, FONT_CN_BD, 18.5, "#6B4E1F")
    for j, ln in enumerate(lines):
        text_fit(tx + 36, ty + oy + 40 + j * 24, ln, FONT_MONO, 15, "#5A4A2E", tw - 72)

text_fit(tx + 22, ty + 672, "UcieController = UcieDigitalTop + TLRegisterNode", FONT_MONO, 14, "#6B4E1F", tw - 44)
text_fit(tx + 22, ty + 694, "regNode → regXbar → UcieTLRegs / UcieClkRegs / UcieController", FONT_MONO, 13, "#8A6A34", tw - 44)
text_fit(tx + 22, ty + 714, "PhyTest / TL 直通路径由 controllerSel 选择", FONT_CN, 14.5, MUTED, tw - 44)

# ------------------------------------------------------------------ UcieDigitalTop
dx, dy, dw, dh = 1060, 200, 1430, 900
rbox(dx, dy, dw, dh, "#EEF7F1", "#5E9B74")
text(dx + 22, dy + 16, "UcieDigitalTop", FONT_CN_BD, 30, "#1F5A3C")
text(dx + 250, dy + 24, "uciedigital/top/UcieDigitalTop.scala", FONT_MONO, 13.5, "#4C7A60")

mods = [
    (1100, "ProtocolLayer", "protocol/ProtocolLayer.scala", "#E4F0FB", "#4C84B8", "#1F4E75", [
        "ProtocolStateController",
        "主带 TX / RX FIFO（深度 2）",
        "ProtocolSidebandChannel",
        "FDI 状态 / 协商状态",
    ], "SB：ProtocolSidebandChannel", "上层边带口暂接 0（TODO）",
     ["io.chipFacingIo: mainbandTx / mainbandRx", "io.fdi <-> D2DAdapter"]),
    (1550, "D2DAdapter", "d2dadapter/D2DAdapter.scala", "#FBEAE4", "#C0705A", "#7A382A", [
        "AdapterSM（链路管理）",
        "D2DMainbandModule（1 拍）",
        "D2DSidebandModule",
        "FDI / RDI StallHandler",
    ], "SB：D2DSidebandChannel <-> AdapterSM", "plProtocol 固定 Streaming RAW",
     ["io.fdi <-> ProtocolLayer", "io.rdi <-> LogicalPhy"]),
    (2000, "LogicalPhy", "logphy/LogicalPhy.scala", "#EEE9FA", "#7A63B8", "#43306F", [
        "LinkTrainingSM（LTSM）",
        "RDIController",
        "MainbandLaneController",
        "PatternWriter/Reader + LFSR",
        "LogPhySidebandChannel",
    ], "SB：LogPhySidebandChannel <-> LTSM / RDI", "SBINIT → MBINIT → MBTRAIN → … → ACTIVE",
     ["io.rdi <-> D2DAdapter", "io.analog <-> PHY"]),
]
for mx, name, fn, fill, out, dark, items, sbline, note, ios in mods:
    mw = 460 if name == "LogicalPhy" else 390
    rbox(mx, 310, mw, 530, fill, out)
    text(mx + 18, 324, name, FONT_CN_BD, 28, dark)
    text_fit(mx + 18, 366, fn, FONT_MONO, 13, MUTED, mw - 36)
    hline(mx + 16, 388, mx + mw - 16, 388, out, 1)
    bullets(mx + 18, 404, mw - 36, items, row=36, size=20, color=dark)
    for j, io in enumerate(ios):
        text_fit(mx + 20, 606 + j * 23, io, FONT_MONO, 13.2, "#2F3B4C", mw - 40)
    d.rectangle([px(mx + 16), px(742), px(mx + mw - 16), px(790)], fill="#DFF2EF")
    text_fit(mx + 24, 753, sbline, FONT_CN, 15, "#146B60", mw - 48)
    text_fit(mx + 18, 802, note, FONT_CN, 13.5, MUTED, mw - 36)

# register bus and blocks
bus_y = 890
hline(1150, bus_y, 2250, bus_y, C_REG, 2, dash=9, gap=6)
for tap in (1150, 1600, 2050):
    arrow(tap, bus_y, tap, 842, C_REG, 2, dash=7, gap=5, head=8)
arrow(1455, 925, 1455, bus_y, C_REG, 2, dash=7, gap=5, head=8)

rbox(1240, 925, 430, 135, "#F1F2F5", "#8C93A3")
text(1256, 938, "UcieRegBridge", FONT_CN_BD, 21, "#3B4250")
text(1256, 964, "top/UcieRegBridge.scala", FONT_MONO, 12, MUTED)
text_fit(1256, 988, "regsToPhy / regsToLink / regsToAdapter", FONT_MONO, 14, "#3B4250", 400)
text_fit(1256, 1008, "status 回读 · 边沿检测 · linkEventIrq / linkErrorIrq", FONT_CN, 14, MUTED, 400)
text_fit(1256, 1030, "UcieRegBridgeCtrlIO: linkReset · pwrGood · retryTrainingAmt", FONT_CN, 13, MUTED, 400)

rbox(1770, 925, 400, 135, "#F1F2F5", "#8C93A3")
text(1786, 938, "UcieRegTop / regBlockIo", FONT_CN_BD, 21, "#3B4250")
text_fit(1786, 966, "DVSEC · PHY · Link · Mailbox 寄存器", FONT_CN, 14.5, "#3B4250", 370)
text_fit(1786, 990, "includeRegNode=false 时，由 UcieController", FONT_CN, 13.5, MUTED, 370)
text_fit(1786, 1008, "的 TLRegisterNode 拼接同一张寄存器表", FONT_CN, 13.5, MUTED, 370)

arrow(1670, 992, 1770, 992, C_REG, 2, dash=7, gap=5, both=True, head=8)
text(1700, 968, "regs", FONT_MONO, 13, C_REG, anchor="ma")
text_fit(1080, 1066,
         "regsToPhy / regsToLink / regsToAdapter  ↑      status 回读  ↓",
         FONT_MONO, 14, C_REG, 620)

# SoC -> TL
arrow(390, 500, 450, 500, C_MAIN, 4, both=True, head=11)
arrow(390, 600, 450, 600, C_REG, 2, dash=7, gap=5, head=8)
text(392, 462, "TL A/D", FONT_MONO_BD, 14, C_MAIN)
text(392, 612, "MMIO", FONT_MONO_BD, 13, C_REG)

# TL -> Protocol chip-facing
arrow(950, 470, 1100, 470, C_MAIN, 4)
arrow(1100, 545, 950, 545, C_MAIN, 3)
text_fit(966, 422, "chipFacingIo", FONT_MONO, 13, C_MAIN, 94)
text_fit(966, 438, "mainbandTx", FONT_MONO_BD, 13, C_MAIN, 94)
text_fit(966, 454, "512b", FONT_MONO, 12, MUTED, 94)
text_fit(966, 560, "mainbandRx", FONT_MONO_BD, 13, C_MAIN, 94)
text_fit(966, 576, "512b", FONT_MONO, 12, MUTED, 94)

# TL <-> reg bridge
arrow(950, 1000, 1240, 1000, C_REG, 2, dash=7, gap=5, head=9)
text_fit(958, 972, "regNode / TL-MMIO → regBlockIo", FONT_MONO, 13, C_REG, 280)

# FDI
fx = 1490
arrow(fx, 455, fx + 60, 455, C_MAIN, 3)
arrow(fx + 60, 525, fx, 525, C_MAIN, 3)
badge(fx + 4, 398, 52, 26, "FDI", "#FFF6D6", "#C9A227", "#6B5210", 14)
text_fit(fx + 4, 536, "512b", FONT_MONO, 13, MUTED, 56)
text_fit(fx + 4, 552, "cfg 32b", FONT_MONO, 12, C_SB, 56)

# RDI
rx0 = 1940
arrow(rx0, 455, rx0 + 60, 455, C_MAIN, 3)
arrow(rx0 + 60, 525, rx0, 525, C_MAIN, 3)
badge(rx0 + 4, 398, 52, 26, "RDI", "#FFF6D6", "#C9A227", "#6B5210", 14)
text_fit(rx0 + 4, 536, "512b", FONT_MONO, 13, MUTED, 56)
text_fit(rx0 + 4, 552, "cfg 32b", FONT_MONO, 12, C_SB, 56)

# LogPhy -> PHY
arrow(2460, 470, 2640, 470, C_MAIN, 5)
text_fit(2496, 424, "mainbandLink", FONT_MONO_BD, 14, C_MAIN, 140)
text_fit(2496, 444, "16 lane × 32b", FONT_MONO, 13, C_MAIN, 140)
arrow(2460, 640, 2640, 640, C_SB, 2, dash=9, gap=6, both=True)
text_fit(2496, 598, "sidebandLink", FONT_MONO_BD, 14, C_SB, 140)
text_fit(2496, 617, "1b + fwClock", FONT_MONO, 13, C_SB, 140)
arrow(2460, 735, 2640, 735, C_CTRL, 2, both=True, head=9)
text_fit(2496, 745, "ctrl / status", FONT_MONO, 13, C_CTRL, 140)

# ------------------------------------------------------------------ PHY
px0, py0, pw0, ph0 = 2640, 310, 480, 530
rbox(px0, py0, pw0, ph0, "#E3F5F3", "#3E9C93")
text(px0 + 20, py0 + 16, "PHY 模拟 / 混合信号宏", FONT_CN_BD, 25, "#155B55")
text(px0 + 20, py0 + 48, "UcieDigitalTopPhyIO 外侧", FONT_CN, 15, "#2E6F69")
hline(px0 + 18, py0 + 74, px0 + pw0 - 18, py0 + 74, "#8CC9C2", 2)
bullets(px0 + 20, py0 + 96, pw0 - 40, [
    "主带 16 lane SerDes",
    "边带 2:1 串化 / 解串",
    "PLL / 时钟门控 / 相位",
    "AFE 控制与状态",
], row=48, size=18.5, color="#155B55")
for j, ln in enumerate([
    "mainband: 16 x 32b = 512b / beat",
    "sideband: 1b DDR + fwClock",
    "ctrl/status: see PHY panel",
]):
    text_fit(px0 + 22, 606 + j * 23, ln, FONT_MONO, 13.5, "#2F5B56", pw0 - 44)
d.rectangle([px(px0 + 18), px(742), px(px0 + pw0 - 18), px(790)], fill="#D3EFEA")
text_fit(px0 + 26, 753, "SB：边带 bump（1 bit DDR）", FONT_CN, 15, "#146B60", pw0 - 52)
text_fit(px0 + 20, 802, "mainbandLink · sidebandLink · ctrl / status", FONT_CN, 14, MUTED, pw0 - 40)

# bump
arrow(3120, 500, 3172, 500, C_MAIN, 4)
rbox(3178, 446, 150, 108, "#E8ECF3", "#8A97A8", r=12)
text(3253, 476, "对端芯粒", FONT_CN_BD, 20, "#33404F", anchor="mm")
text(3253, 506, "Bump / PHY", FONT_MONO, 13, MUTED, anchor="mm")
text(3253, 528, "tx / rx", FONT_MONO, 13, MUTED, anchor="mm")

# ------------------------------------------------------------------ interface panels
panels = [
    (60, "FDI — Flit-Aware Die-to-Die",
     ["interfaces/FDIInterfaceBundle.scala · 方向相对 ProtocolLayer", "lp = Protocol→Adapter，pl = Adapter→Protocol"],
     [
         ("主带数据 / 流控", ["lpIrdy · lpValid · lpData[511:0]   →", "plTrdy · plValid · plData[511:0]   ←"], C_MAIN),
         ("链路状态 / 错误", ["lpStateReq → · plStateSts ← · lpLinkError →", "plError · plCError · plNfError · plTrainError · plPhyInRecenter ←"], "#B4543E"),
         ("初始化 / 协商", ["plInbandPres · plProtocol · plProtocolFlitFmt · plProtocolVld ←", "plSpeedmode · plMaxSpeedmode · plLnkCfg · plRxActiveReq ← · lpRxActiveSts →"], "#8A6D2F"),
         ("时钟 / 唤醒 / Stall", ["lclk · plClkReq ← · lpClkAck → · lpWakeReq → · plWakeAck ←", "plStallReq ← · lpStallAck →"], C_CTRL),
         ("边带配置 (cfg)", ["plCfg[31:0] · plCfgVld · plCfgCrd  ←", "lpCfg[31:0] · lpCfgVld · lpCfgCrd  →"], C_SB),
         ("握手 / 使用约束", ["lpIrdy & lpValid → plTrdy：单拍 flit 握手", "plStateSts=ACTIVE 才放行业务；plStallReq 排空 TX"], "#5B6B7E"),
     ]),
    (900, "RDI — Raw Die-to-Die",
     ["interfaces/RDIInterfaceBundle.scala · 方向相对 LogicalPhy", "pl = PHY→Adapter，lp = Adapter→PHY"],
     [
         ("主带数据 / 流控", ["lpIrdy · lpValid · lpData[511:0]   (Adapter → PHY)", "plTrdy · plValid · plData[511:0]   (PHY → Adapter)"], C_MAIN),
         ("链路状态 / 错误", ["lpStateReq → · plStateSts ← · plInbandPres ← · lpLinkError →", "plError · plCError · plNfError · plTrainError · plPhyInRecenter ←"], "#B4543E"),
         ("速率 / 宽度 / Stall", ["plSpeedmode · plMaxSpeedmode · plLnkCfg ←", "plStallReq ← · lpStallAck →；无 plProtocol / plRxActiveReq"], "#8A6D2F"),
         ("时钟 / 唤醒", ["lclk · plClkReq ← · lpClkAck → · lpWakeReq → · plWakeAck ←"], C_CTRL),
         ("边带配置 (cfg)", ["plCfg[31:0] · plCfgVld · plCfgCrd   (PHY → Adapter)", "lpCfg[31:0] · lpCfgVld · lpCfgCrd   (Adapter → PHY)"], C_SB),
         ("RDI 状态", ["plStateSts：RESET / ACTIVE / RETRAIN / L1 / L2", "lpStateReq 发起；低功耗入口尚未实现"], "#5B6B7E"),
     ]),
    (1740, "芯片侧 / 寄存器 / TileLink",
     ["UcieDigitalTopChipIO · UcieDigitalTopIO · UcieChipletLink"],
     [
         ("芯片侧主带", ["mainbandTx / mainbandRx : Decoupled[ProtocolRawBeat]", "ProtocolRawBeat.data = UInt(8 × nBytes) = 512 bit"], C_MAIN),
         ("寄存器 / 控制", ["regNode: TL-MMIO (64 bit)   intNode: linkEventIrq / linkErrorIrq", "ctrl: linkReset · pwrGood · retryTrainingAmt[retryW-1:0]"], C_REG),
         ("TileLink 端口", ["managerNode: A → / D ← (local init, managerRegion)", "clientNode: A ← / D → (peer init)   regNode: MMIO"], "#A06A2C"),
         ("中断 / Mailbox", ["linkEventIrq / linkErrorIrq（UcieRegTop 输出）", "Mailbox 有寄存器接口，当前触发返回 Unsupported Request"], "#B4543E"),
         ("时钟域", ["childClock: TL 成帧 / regXbar / UcieClkRegs", "sbClk: UcieController + UcieDigitalTop", "phyTestClk: PhyTest   txDivClk / rxDivClk: 主带收发", "跨域：AsyncQueue（默认 32 深）"], C_CTRL),
     ]),
    (2580, "PHY 侧接口 (UcieDigitalTopPhyIO)",
     ["logphy/utils/Bundles.scala · 16 lane，SerdesRatio = 32"],
     [
         ("主带 mainbandLink", ["tx / rx : Decoupled[MainbandLanes]  16 lane × 32 bit", "data[16][31:0] · valid[31:0] · clkP[31:0]", "clkN[31:0] · trk[31:0]"], C_MAIN),
         ("边带 sidebandLink", ["in: bits[0:0] · fwClock", "out: clk · d0[0:0] · d1[0:0] · fwClockD0/D1"], C_SB),
         ("控制 ctrl（→ PHY）", ["mbTxDataEn[15:0] · mbTxClkEn · mbTxValidEn · mbTxTrackEn", "mbRxDataEn[15:0] · mbRxClkEn · mbRxValidEn · mbRxTrackEn", "sbTx/RxDataEn · sbTx/RxClkEn · freqSel", "clockPhaseSelect[4:0] · doElectricalIdleTx/Rx"], C_CTRL),
         ("状态 status（← PHY）", ["pllLock · clocksUngatedAndStable · txSelfCalDone"], "#B4543E"),
         ("Bump (UcieBumpsIO)", ["phy.txData / txValid / txTrack / txClkP / txClkN", "phy.sbTxData / sbTxClk  → 对端芯粒"], "#A06A2C"),
         ("时序 / 宽度", ["FDI/RDI 一拍 512 bit；主带 16 × 32 bit 同宽", "PHY 侧 Decoupled 单拍；每 lane 32 bit 串行"], "#5B6B7E"),
     ]),
]

panel_y, panel_h = 1188, 700
for px0, title, subtitle, groups in panels:
    panel_w = 800
    rbox(px0, panel_y, panel_w, panel_h, "#FFFFFF", "#C9D2DF", r=14, width=1, shadow=True)
    d.rectangle([px(px0), px(panel_y), px(px0 + 6), px(panel_y + panel_h)], fill="#8899AE")
    text_fit(px0 + 22, panel_y + 14, title, FONT_CN_BD, 24, INK, panel_w - 44)
    for si, sub in enumerate(subtitle):
        text_fit(px0 + 22, panel_y + 48 + si * 18, sub, FONT_CN, 14, MUTED, panel_w - 44)
    hline(px0 + 20, panel_y + 88, px0 + panel_w - 20, panel_y + 88, "#DCE2EA", 1)
    gy = panel_y + 100
    for label, lines, color in groups:
        text_fit(px0 + 22, gy, label, FONT_CN_BD, 18, color, panel_w - 44)
        gy += 28
        for ln in lines:
            mixed(px0 + 24, gy, ln, 19.5, INK, panel_w - 48)
            gy += 27
        gy += 10

# footnote
text_fit(60, 1902,
         "实现范围：Standard Package / Streaming RAW。Adapter 将 plProtocol 固定为 streamingNoManagementTransport、plProtocolFlitFmt 固定为 rawFormat；ProtocolLayer 的上层边带口暂接 0；RDI 低功耗入口、Mailbox 触发等仍有实现缺口。",
         FONT_CN, 16, MUTED, 3200)


svg.save("docs/ucie_module_interconnect.svg")
print("saved docs/ucie_module_interconnect.svg", W, H)