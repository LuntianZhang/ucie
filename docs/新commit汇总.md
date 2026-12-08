# 未合并

> 这些不加影响其功能吗，加了是优化还是必要功能

**这些提交不全是优化，其中有相当一部分属于必要的功能集成和功能正确性修复。**

不过，要区分你使用这个 UCIe IP 的目的：

- 如果只是研究 UCIe 协议层、D2D Adapter、数字 PHY 状态机，部分更新不影响你的研究。
- 如果要进行完整的 RTL 功能仿真，部分修复是必要的。
- 如果要进行实际芯片集成、综合、流片及 Silicon Bring-up，那么 PHY Macro、时钟和复位相关更新就非常重要。

## 一、逐个判断是否属于必要功能

| PR | 更新内容 | 性质 | 不加的影响 |
|---|---|---|---|
| #238 | RX Clock、Sideband Macro | 硬件集成 | 可能无法适配新版 PHY，影响时钟及边带通信 |
| #233 | Reset 验证及同步修复 | 功能修复＋验证 | 可能存在复位异常、初始化失败 |
| #237 | Testbench Elaboration | 仿真修复 | 测试平台可能无法正常展开，不一定影响实际硬件 |
| #234 | TX、RX、Clocking Macro | 硬件集成 | 无法使用最新的 PHY Macro |
| #232 | Debug MUX 输入更新 | 调试增强 | 部分内部信号无法通过 MUX 观察 |
| #228 | 时序示意图 | 文档完善 | 不影响 RTL 功能 |
| #231 | PHY Test 验证 | 验证＋功能修复 | 可能存在 PHY 测试和初始化问题 |
| #227 | Credit 计数修复 | 核心功能修复 | 可能造成传输阻塞 |
| #219 | PHY Test、时钟架构改进 | 架构调整＋功能修复 | 可能影响时钟控制、复位及 PHY 测试 |
| #224 | Iris Debug MUX | 调试功能新增 | 降低芯片内部信号可观测性 |
| #223 | TX 集成 | 硬件集成 | 无法使用对应的新版 TX 实现 |
| License | 开源许可证 | 非技术更新 | 不影响硬件功能，但影响代码使用授权 |

## 二、哪些属于真正的功能性修改？

### 1. Credit 计数修复（#227）——必须重视

**核心功能 Bug**

这个不是性能优化，而是逻辑正确性问题。

GitHub 子提交明确提到，之前没有正确统计未附带 TileLink Request 的 Returned Credit。([github.com](https://github.com/ucb-bar/ucie/pull/227))

假设发送端初始有 8 个 Credit，发送了 8 个数据包，接收端已经释放了 Buffer 并返回 Credit：

![Credit 返回修复前后的示意图](figures/commit-credit-example.svg)

修复前，发送端可能无法继续发送数据；修复后，返回的 Credit 可被计入，发送端可以继续发送。

*假设全部 Credit 均通过独立返回方式传输；8 为示例值，并非项目实际参数。*

即使旧版本能够跑通基本的数据传输测试，也可能在特定流控场景下卡死。

**这个修复建议必须合入。**

### 2. Reset 修复（#233）——功能正确性修复

该 PR 除了增加 Reset 验证，还包含 Reset Synchronization 和 Models 修复。([github.com](https://github.com/ucb-bar/ucie/pull/233))

如果不修复，潜在风险包括：

- 不同时钟域的复位释放不同步。
- PHY 初始化状态异常。
- 仿真模型与实际硬件行为不一致。
- 多次复位后无法正常恢复工作。

这类问题可能在正常上电测试时没有出现，但在异常复位场景下暴露。

它不是单纯的性能优化，不过究竟涉及实际可综合 RTL 还是仅仿真模型，需要进一步检查代码差异。

### 3. TX、RX、Clocking、Sideband Macro——硬件实现集成

涉及 #223、#234、#238。

需要区分**协议功能**和**物理实现**。

![协议层、Adapter、数字 PHY 与 PHY Macro 更新影响范围](figures/commit-phy-integration.svg)

*更新影响范围示意图。*

旧版本可能已经有 TX、RX、Sideband 的行为模型或旧版硬件实现，所以数字仿真能够正常运行。

新版则进一步集成具体的 PHY Macro。#234 明确是集成最新版 Macro，#238 同时包含 Verilator 仿真修复。([github.com](https://github.com/ucb-bar/ucie/pull/234), [github.com](https://github.com/ucb-bar/ucie/pull/238))

因此：

- **只跑数字协议仿真：** 不一定必须更新。
- **使用他们最新的 PHY Macro：** 需要对应的集成更新。
- **使用自己的 PHY IP：** 不一定需要照搬这些修改。
- **实际流片：** 必须确保 Macro 与数字控制逻辑正确匹配。

但不能仅凭这些提交就认为旧版本完全没有 TX、RX 或 Sideband 功能。

### 4. Clock Gating、Delay Line（#219）——部分优化，部分必要修改

这个 PR 比较特殊，虽然叫 PHY Test Improvements，但实际包含多种修改。([github.com](https://github.com/ucb-bar/ucie/pull/219))

| 修改内容 | 性质 |
|---|---|
| Clock Gating | 功耗优化，也可能涉及功能时序 |
| Clocking Tile 拆分 | 架构调整 |
| Delay Line 架构适配 | 新架构的必要配套修改 |
| Double Gate Design | 电路设计调整 |
| Async Reset | 功能可靠性 |
| Test Mode 修复 | 功能修复 |
| CI 修复 | 工程维护 |
| 文档更新 | 非功能修改 |

如果 Clock Gating 只是为了减少动态功耗，不做可能只是功耗较高。

但如果 Clock Gating 参与 PHY 时钟启动、停止、切换或初始化控制，那么错误的时钟控制就可能直接影响功能。

所以不能把整个 #219 简单归类为优化。

## 三、哪些可以不加？

如果你只关心正常的 UCIe 数据通信功能，以下内容通常不是直接必要的：

| 功能 | 能否暂时不加 |
|---|---|
| Iris Debug MUX | 可以，主要影响调试能力 |
| Debug MUX 输入更新 | 可以 |
| 时序示意图 | 可以 |
| CI 修复 | 可以，但影响工程维护 |
| Testbench 修复 | 不影响实际硬件的前提下可以 |
| License | 不影响硬件功能，但必须关注授权 |

## 四、如果你已经下载了旧版 UCIe 代码

建议按照使用范围决定是否同步。

| PR | Adapter 开发 | Digital PHY 开发 | 完整 PHY 集成 |
|---|---|---|---|
| #227 Credit | 必须关注 | 间接相关 | 必须关注 |
| #233 Reset | 间接相关 | 重点关注 | 重点关注 |
| #219 Clocking | 通常无关 | 重点关注 | 重点关注 |
| #223 TX | 通常无关 | 视接口而定 | 重点关注 |
| #234 Macro | 通常无关 | 视接口而定 | 重点关注 |
| #238 Sideband | 间接相关 | 重点关注 | 重点关注 |
| #224/#232 Debug | 可选 | 可选 | 建议保留 |
| #231 PHY Test | 通常无关 | 建议同步 | 建议同步 |
| #237 Testbench | 视仿真环境而定 | 视仿真环境而定 | 视仿真环境而定 |

## 五、对这个项目成熟度的判断

从这批 Git Log 来看：

- **Protocol / Adapter：** 仍在修复部分功能正确性问题。
- **Digital PHY：** 仍在完善时钟、复位和测试机制。
- **PHY Macro：** 正在持续进行硬件集成。
- **Verification：** 仍在完善验证覆盖和仿真环境。

因此，我倾向于认为这个 UCIe 项目目前仍处于**功能完善及硬件集成阶段，而不是功能全部冻结后单纯进行 PPA 优化的阶段**。

尤其是 Credit 计数修复，直接说明旧版本存在已知的功能性 Bug。

如果你打算基于这个开源项目开发自己的 UCIe IP，建议重点跟踪 Credit、LTSSM、Sideband、Reset、Clocking 相关提交，而不是只关注有没有新增协议功能。

以上必要性分级是结合 PR 子提交和硬件设计原理作出的工程判断，尚未逐行审查全部 RTL Diff，也没有实际运行新旧版本的回归测试，因此不能认定每一个旧版本都必然出现上述故障。