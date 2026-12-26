# 修改说明 / Modifications Notice

本仓库是 **HAN Root 的非官方修改版（unofficial modification）**。

- 上游项目：https://github.com/Origins-Eternity/HAN-Root
- 上游许可：Apache License 2.0（见本仓库 [LICENSE](LICENSE)）
- 本仓库：https://github.com/ChenDuanDuan/HAN-ROOT_PRO
- 维护者：ChenDuanDuan（个人自用构建，非上游作者）

依据 Apache License 2.0 第 4(b) 条，所有对本仓库代码的修改、增补或删除均在此说明。

## 修改内容

### 1. 提权流程调整

- `app/src/main/java/com/sunday/hanroot/RootEngine.kt`
  - 提权超时由 5 分钟调整为 8 分钟（`extraTimeout` 分支，其余设备保持 4 分钟），
    针对部分设备 5 分钟内常只走到扫描中段、纯超时的情况。
- `app/src/main/java/com/sunday/hanroot/MainActivity.kt`
  - 区分「提权超时」与真正的失败：仅超时（未硬重启、内核未被污染）时不写入
    失败锁存（`setFlowFailed()`），允许用户直接再次点击重试；其他失败行为不变。

### 2. 构建与自签名（CI）

- `.github/workflows/build.yml`
  - 通过 GitHub Actions 构建 debug APK 时，生成固定参数的 keystore 并把
    `gate_hashes.h` 中的 `GATE_CERT_SHA256` 回填为该证书的 SHA-256；
  - 第一遍构建后从 `classes.dex` 计算 `GATE_DEX_SHA256` / `GATE_DEX_CRC32` 并回填，
    随后重新编译 `libnativegate.so`，再执行第二遍构建，使整套完整性基准与实际产物一致。
- `app/build.gradle`
  - `signingConfigs` 增加 `self` 配置（指向 `keystore.properties`），`debug` 与 `release`
    构建在存在 `keystore.properties` 时统一使用该证书签名，避免 debug 签名无法通过
    `native_gate` 的签名校验。

### 3. 界面

- 对底部导航做液态玻璃风格重构（仅视觉层，不改逻辑与文案）。

## 未修改的部分

- 漏洞提权逻辑、CPU/延迟参数表、`KP_BEHIND_SIZE` 等内核相关可调项均保持上游原样。
- `assets/bin/` 中的原生程序、KernelSU 模块二进制、`exploit-src/` 均为上游原文件。

## 声明

- 本仓库与上游作者（Origins-Eternity / HAN Root）无关联，未获其书面背书；
  上游作者不对本仓库的构建产物、行为或任何后果负责。
- 本仓库仅用于个人在自有设备上的技术研究；请遵守当地法律与设备保修条款。
- 本仓库遵循 Apache License 2.0，保留上游 [LICENSE](LICENSE) 与 [NOTICE.md](NOTICE.md)；
  上游的版权与许可声明保持不变。

### 4. 运行注意事项（操作经验）

- **模块卸载与软重启的顺序**：不要在 root 仍挂着、Zygisk Next / LSPosed 模块半失效时卸载模块并立刻软重启。
  KernelSU 的模块删除标记在下次启动的 `post-fs-data` 阶段才生效，软重启会重跑该阶段，
  「删除模块」与「重跑模块脚本」撞在同一窗口，容易让 system_server 启动判定失败，
  rescue-party 把软重启抬成完整重启（`sys.powerctl=reboot,RescueParty`），late-load 的
  KernelSU 内核模块随之丢失。要卸载模块，先完整重启回干净状态再卸，卸完再重新 root。
- **X60 GT 的 Stage A 相位落盘**：X60 GT 上一旦 Stage A 命中后二次采样读回 `0x42` 哨兵，
  隔离进程杀不掉会直接收口要求完整重启，内存里的重试计数会归零，导致每次开机都从同一
  behind 档位（phase 0 = 512）开始。现在把 behind 相位落盘到
  `/data/local/tmp/pwn_behind_phase`，下次开机第一轮扫描接着用下一档。
  只换相位（behind 尺寸档位），不改任何内核参数值。
