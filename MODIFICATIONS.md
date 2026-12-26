# 修改说明 / Modifications Notice

本仓库是 **HAN Root 的非官方修改版（unofficial modification）**。

- 上游项目：https://github.com/Origins-Eternity/HAN-Root
- 上游许可：Apache License 2.0（见本仓库 [LICENSE](LICENSE)）
- 本仓库：https://github.com/ChenDuanDuan/X60GT-dedicated
- 维护者：ChenDuanDuan（个人自用构建，非上游作者）

依据 Apache License 2.0 第 4(b) 条，所有对本仓库代码的修改、增补或删除均在此说明。

## 修改内容

### 1. 面向荣耀 X60 GT（AGI-AN00）的流程调整

- `app/src/main/java/com/sunday/hanroot/RootEngine.kt`
  - 提权超时由 5 分钟调整为 8 分钟（`extraTimeout` 分支，其余设备保持 4 分钟），
    针对 AGI-AN00 在 5 分钟内常只走到扫描中段、纯超时的情况。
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
