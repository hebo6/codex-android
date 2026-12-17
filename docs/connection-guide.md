# 用 Codex Android 连接电脑

适用于 Ubuntu、Windows 原生 PowerShell 和 macOS。电脑运行 Codex App Server，安卓手机通过 WebSocket 创建会话。模型请求和文件操作都在电脑端执行。电脑需要联网并保持唤醒。首次使用建议选一个不包含敏感数据的测试目录。

## 1. 在电脑上准备 Codex

先在日常使用项目的同一个用户账号下执行以下命令。已能用 Codex 对话的用户可直接检查版本和参数。

```text
codex --version
codex app-server --help
```

帮助中需要有 `--listen`、`--ws-auth capability-token` 和 `--ws-token-file` 相关选项。若未安装，可参考 [Codex CLI 安装说明](https://developers.openai.com/codex/cli/)。已安装 Node.js LTS 且使用 npm 管理 Codex 时，可运行 `npm install -g @openai/codex@latest`。Windows 如遇 PowerShell 脚本执行限制，用 `npm.cmd` 和 `codex.cmd`。

先运行 `codex`，发一条只读消息确认模型能回复。首次使用可按 CLI 提示登录。已有 API 或 CRS 用户继续使用原有配置和环境变量。关闭交互界面后，在同一终端启动下文服务。个人配置在不同 Windows、WSL、Linux 用户之间不会自动共享。

## 2. 让手机安全访问电脑

推荐在[电脑和安卓手机安装 Tailscale](https://tailscale.com/download)，登录同一个私有网络，限制为自己的设备可访问。下文只监听电脑的 Tailscale IPv4，端口统一用 4500。示例地址 `100.88.66.123` 必须换成电脑的实际地址。手机使用流量也可以连接。

已有其他加密私网时，可以把对应地址赋给下面的 ip 变量。在仅用于本地测试或已配置 SSH 本地端口转发的环境中可绑定 `127.0.0.1`。直接在手机填这个回环地址会连接手机自身。普通 `ws://` 没有传输加密，必须配合可信加密网络或隧道，已有 TLS 反向代理可用 `wss://`。不要把端口映射到公网。

**只选择下面与你电脑系统对应的一节。** 命令会在首次运行时生成独立的随机能力令牌，重复启动复用同一文件。稍后把令牌通过安全渠道传到手机。不要公开截图或提交到 Git。

### Ubuntu

在 Bash 终端运行。若缺少 openssl，可用 `sudo apt install openssl`。Tailscale 连接后使用以下命令。

```bash
ip="$(tailscale ip -4 | head -n 1)"
token="$HOME/.codex/android-capability-token"
mkdir -p "$HOME/.codex"
if [ ! -s "$token" ]; then
  (umask 077 && openssl rand -hex 32 > "$token")
fi
chmod 600 "$token"
if [ -n "$ip" ] && [ -s "$token" ]; then
  printf 'Android URL: ws://%s:4500\n' "$ip"
  codex app-server --listen "ws://$ip:4500" --ws-auth capability-token --ws-token-file "$token"
else
  echo "Check Tailscale and the token file"
fi
```

在另一个终端用 `cat "$HOME/.codex/android-capability-token"` 查看令牌。用 `ss -lnt | grep ':4500'` 检查监听地址。项目目录示例为 `/home/leo/projects/demo`，可在项目里用 `pwd` 查看实际路径。

### Windows

在原生 PowerShell 运行。Tailscale CLI 通常随 Windows 客户端安装。若找不到命令，重开 PowerShell 或从 Tailscale 界面复制电脑的 IPv4，直接把第一行改成 `$ip = '100.88.66.123'` 并填入实际地址。使用 WSL 运行 Codex 时，须在 WSL 内按 Ubuntu 说明设置可达的网络和令牌。

```powershell
$ip = tailscale ip -4 | Select-Object -First 1
if (-not $ip) { throw 'Connect Tailscale first' }
$dir = Join-Path $HOME '.codex'
New-Item -ItemType Directory -Path $dir -Force | Out-Null
$token = Join-Path $dir 'android-capability-token'
if (-not (Test-Path -LiteralPath $token)) {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    $secret = [BitConverter]::ToString($bytes).Replace('-', '').ToLowerInvariant()
    [IO.File]::WriteAllText($token, $secret, [Text.Encoding]::ASCII)
}
if ((Get-Item -LiteralPath $token).Length -eq 0) { throw 'Empty token file' }
Write-Output "Android URL: ws://${ip}:4500"
codex app-server --listen "ws://${ip}:4500" --ws-auth capability-token --ws-token-file "$token"
```

另开 PowerShell，用 `Get-Content -LiteralPath "$HOME\.codex\android-capability-token"` 查看令牌。确保令牌文件只有受信任的用户能读取。用 `Get-NetTCPConnection -LocalPort 4500 -State Listen` 检查服务。防火墙如需放行，只允许手机私网地址访问该 TCP 端口。项目目录示例为 `D:\work\code\demo`，在项目里执行 `(Get-Location).Path` 确认。

### macOS

在终端中运行。示例优先使用命令行里的 tailscale，其次尝试 Applications 中的客户端。如果两种方式都不可用，在菜单栏复制 Mac 的 Tailscale IPv4，用 `ip="实际地址"` 代替第一段 if。

```bash
if command -v tailscale >/dev/null 2>&1; then
  ip="$(tailscale ip -4 | head -n 1)"
else
  ip="$(/Applications/Tailscale.app/Contents/MacOS/Tailscale ip -4 | head -n 1)"
fi
token="$HOME/.codex/android-capability-token"
mkdir -p "$HOME/.codex"
if [ ! -s "$token" ]; then
  (umask 077 && openssl rand -hex 32 > "$token")
fi
chmod 600 "$token"
if [ -n "$ip" ] && [ -s "$token" ]; then
  printf 'Android URL: ws://%s:4500\n' "$ip"
  codex app-server --listen "ws://$ip:4500" --ws-auth capability-token --ws-token-file "$token"
else
  echo "Check Tailscale and the token file"
fi
```

另开终端运行 `cat "$HOME/.codex/android-capability-token"` 查看令牌。用 `lsof -nP -iTCP:4500 -sTCP:LISTEN` 检查服务。项目目录示例为 `/Users/leo/projects/demo`，用 `pwd` 确认。合盖或休眠可能中断连接。

## 3. 在 Codex Android 添加服务器

打开应用，从侧栏选择「添加服务器」。有已有连接时打开服务器选择菜单。中文和英文界面的字段如下。

| 字段 | 填写方式 |
|---|---|
| 服务器名称 / Server name | 自定义备注，例如「家用开发机」 |
| WebSocket URL | 电脑终端打印的完整地址，例如 `ws://100.88.66.123:4500` |
| 认证方式 / Authentication | 能力令牌 / Capability token |
| 能力令牌 / Capability token | 粘贴刚生成的原始令牌，不加引号、路径或 Bearer 前缀 |
| 代理 / Proxy | 使用 Tailscale 时选直连 / Direct |

点「测试连接」，成功后点「保存」。**手机不需要 OpenAI API Key、CRS 密钥或电脑账号密码。** 能力令牌持有者可按服务端权限执行操作，建议保留审批并限制工作目录。

## 4. 开始并恢复会话

1. 在侧栏选中已保存的服务器，点「新建任务」。选择最近项目或输入电脑上的项目绝对路径。
2. 打开「任务选项」，选模型和思考深度，保存。输入框旁应显示所选值。新建任务偏好按服务器分别保存在手机上。
3. 发送“请只读查看当前工作目录，告诉我路径和三个文件名，不要修改任何文件。”核对路径与电脑一致。
4. 回到侧栏的最近会话，点同一会话继续。右上角更多菜单支持「按项目分组」与「按列表显示」。如果提示其他客户端正在使用，请先在另一端结束占用，再重试。
5. 停止服务时回到启动终端按 Ctrl+C。重启时重跑相应系统的命令，复用现有令牌。如果令牌泄露，先停服务，生成新的独立令牌并更新手机连接。

## 5. 常见故障

| 现象 | 如何定位 |
|---|---|
| 连接被拒绝或超时 | 先检查电脑监听地址、两端 Tailscale 状态和防火墙。服务只监听回环时，手机无法直连。 |
| 端口被占用 | 不要终止不明进程。将启动命令和手机地址同时换为未占用的端口。 |
| 401、403 或令牌错误 | 检查启动时指向的文件与复制的内容是否相同。令牌轮换后重启服务并编辑连接。 |
| 测试连接成功，但没有模型回复 | 在启动服务的同一用户、终端和项目目录测试 Codex CLI，核对模型 ID、额度、中转配置与环境变量。 |
| 指令参数无法识别 | 检查实际调用的 Codex CLI 版本和帮助，更新后再试，保留令牌认证。 |
| 连接后看不到预期会话 | 核对电脑用户、项目目录和 CODEX_HOME。不同用户或独立服务的历史和写入权限可能不同。 |
| 只在手机切换网络后失联 | 检查安卓是否限制了 Tailscale 后台运行，确认私网连接恢复后再重连。 |
