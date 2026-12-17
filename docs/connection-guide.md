# 用手机连接 Codex

[English](connection-guide.en.md) · [返回项目首页](../README.md)

让手机和电脑连到同一个可信局域网，**把下文的 `192.168.1.100` 换成电脑的局域网 IP**。Ubuntu、macOS 和 Windows PowerShell 都可以使用以下命令。

## 1. 首次准备

电脑上已能使用 Codex 的用户可以跳过安装。否则，先安装 [Node.js LTS](https://nodejs.org/)，再运行以下命令，按提示登录，确认能对话后退出 Codex。

```sh
npm install -g @openai/codex@latest
codex
```

### 生成连接令牌（只需一次）

只需运行对应系统的命令。复制最后显示的令牌，稍后粘贴到手机。已有令牌会直接显示。

**Ubuntu / macOS**

```bash
token="$HOME/.codex/android-capability-token"
[ -f "$token" ] || (umask 077 && openssl rand -hex 32 > "$token")
cat "$token"
```

**Windows PowerShell** （需要 Node.js）

```powershell
$token = "$HOME/.codex/android-capability-token"
if (!(Test-Path $token)) {
    node -p "require('crypto').randomBytes(32).toString('hex')" | Set-Content $token -Encoding ascii
}
Get-Content $token
```

## 2. 启动服务

每次启动只需运行这一行，保持终端打开。

```sh
codex app-server --listen ws://192.168.1.100:8390 --ws-auth capability-token --ws-token-file "$HOME/.codex/android-capability-token"
```

## 3. 手机连接

1. 打开 Codex Android，在侧栏点「添加服务器」，名称随意填写。
2. WebSocket URL 填 `ws://192.168.1.100:8390`，在「能力令牌」中粘贴令牌。
3. 点「测试连接」，成功后保存。点「新建任务」，选择电脑上的项目目录，即可开始对话。

`ws://` 不加密，请勿将端口直接暴露到公网。想随时随地使用 Codex，可以结合 [Tailscale](https://tailscale.com/download) 或 [frp](https://github.com/fatedier/frp) 等工具，启用加密和访问控制。
