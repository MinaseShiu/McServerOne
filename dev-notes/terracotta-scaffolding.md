# 陶瓦联机（Terracotta）接入调研

结论：**可行，且不需要嵌入陶瓦本体。** 只需让 MSO 按 Scaffolding 协议充当「联机中心」（房主端），玩家用任何支持陶瓦的客户端（HMCL、PCL-CE、FCL、ZL2 等）输入房间码即可加入。

## 依据（来源：burningtnt/Terracotta 源码与文档，v0.4.2）

- 陶瓦基于 EasyTier；Android 版以 JNI 静态库发布，并要求 `VpnService`（TUN）。MSO 作为房主端不需要 TUN，所以不走这条路。
- 房主端的实现（`src/controller/rooms/scaffolding/room.rs`）只是启动一个 EasyTier 实例，参数为：
  `--no-tun --compression=zstd --multi-thread --latency-first --enable-kcp-proxy --p2p-only`，
  随机端口的 UDP/TCP listener，`-p <公共节点>`，`--network-name/--network-secret`（由房间码推导），
  `--hostname scaffolding-mc-server-<脚手架端口>`，`--ipv4 10.144.144.1`，
  `--tcp-whitelist <脚手架端口>`、`--tcp-whitelist <MC端口>`、`--udp-whitelist <MC端口>`。
- 公共节点默认：`https://etnode.zkitefly.eu.org/node1`、`.../node2`（直接传给 `-p`）。
- Scaffolding 协议（MIT，规范见 Scaffolding-MC/Scaffolding-MC）很小：
  - 房间码 `U/NNNN-NNNN-SSSS-SSSS`：字符集为 0-9、A-H、J-N、P-Z（去掉 I、O），按顺序映射到 0-33，
    以小端序读出的整数必须能被 7 整除；用密码学安全随机数生成。
  - EasyTier 网络名 `scaffolding-mc-NNNN-NNNN`，密钥 `SSSS-SSSS`。
  - 房主需在 `10.144.144.1:<脚手架端口>`（端口 > 1024）开 TCP 服务，请求格式：
    `u8 类型长度 | 类型 | u32 体长 | 体`，响应：`u8 状态 | u32 体长 | 体`（大端）。
  - 必须实现：`c:ping`（原样返回）、`c:protocols`（\0 分隔的协议列表）、`c:server_port`（MC 端口，u16 大端；未启动返回状态 32）、
    `c:player_ping`（JSON 心跳，每 5 秒）、`c:player_profiles_list`（JSON 玩家列表，含 HOST/GUEST）。
- 房客端在本机用 EasyTier 端口转发把本地端口转到 `10.144.144.1:<MC端口>`，玩家连的是 `127.0.0.1:<本地端口>`。

## 与 MSO 现状的差异

| 项目 | MSO 现在 | 需要的改动 |
| --- | --- | --- |
| 房间 | 自定义网络名/密钥 | 增加「陶瓦房间」：生成房间码并推导网络名/密钥 |
| 主机名 | `mcserverone-host` | `scaffolding-mc-server-<端口>` |
| 虚拟 IP | 默认 10.144.144.1 | 固定 10.144.144.1 |
| 访问控制 | 无 | `--tcp-whitelist`（脚手架端口、MC 端口）；需先用 `--help` 检测是否支持 |
| 公共节点 | 社区节点 | 使用陶瓦公共节点（房客默认连它们，房主必须在同一节点上汇合） |
| 额外参数 | 无 | `--p2p-only`、kcp、zstd、`--multi-thread`、`--latency-first`；listener 端口 0 |
| 脚手架服务 | 无 | Kotlin 实现一个很小的 TCP 服务（上面 5 个协议） |
| 玩家列表 | 无 | 由 `c:player_ping` 汇总，可显示在联机页 |

## 许可

陶瓦本体为 AGPL-3.0+（有 IPC 例外，需显著展示其版权声明）。本方案不链接、不分发陶瓦，只按 MIT 的公开协议实现，不受影响；
仍建议在联机页注明「兼容陶瓦联机（Scaffolding 协议）」。

## 未验证 / 风险

1. 公共节点 `etnode.zkitefly.eu.org` 是否允许 MSO 使用、`-p https://...` 是否被 MSO 当前内置的 easytier-core 版本支持，需实机验证。
2. `--tcp-whitelist`、`--p2p-only`、`--enable-kcp-proxy` 取决于 easytier-core 版本，需要在运行时探测，缺失则降级。
3. 无 TUN 时房主端能否接受房客对 `10.144.144.1:<端口>` 的入站 TCP，陶瓦自己就是这么做的，但仍需真机确认。
4. 房客端的 NAT 类型决定能否 P2P；`--p2p-only` 下打洞失败就连不上，需要在界面给出提示。
