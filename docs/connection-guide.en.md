# Connect to Codex from your phone

[简体中文](connection-guide.md) · [Back to the project](../README.en.md)

Connect both devices to the same trusted local network. **Replace `192.168.1.100` below with your computer’s LAN IP address.** The commands work on Ubuntu, macOS and Windows PowerShell.

## 1. Set up once

Skip installation if Codex already works on your computer. Otherwise, install [Node.js LTS](https://nodejs.org/), run these commands, sign in and exit Codex after confirming it responds.

```sh
npm install -g @openai/codex@latest
codex
```

### Generate a connection token once

Run only the block for your system. Copy the displayed token for your phone. If the file already exists, the command shows your existing token.

**Ubuntu / macOS**

```bash
token="$HOME/.codex/android-capability-token"
[ -f "$token" ] || (umask 077 && openssl rand -hex 32 > "$token")
cat "$token"
```

**Windows PowerShell** (requires Node.js)

```powershell
$token = "$HOME/.codex/android-capability-token"
if (!(Test-Path $token)) {
    node -p "require('crypto').randomBytes(32).toString('hex')" | Set-Content $token -Encoding ascii
}
Get-Content $token
```

## 2. Start the server

Run this one command each time you start the server. Leave the terminal open.

```sh
codex app-server --listen ws://192.168.1.100:8390 --ws-auth capability-token --ws-token-file "$HOME/.codex/android-capability-token"
```

## 3. Connect your phone

1. Open the sidebar in Codex Android, tap **Add server** and enter a name.
2. Set **WebSocket URL** to `ws://192.168.1.100:8390` and paste the token into **Capability token**.
3. Tap **Test connection**. Once it succeeds, save the server, tap **New task** and choose a project folder on the computer to start chatting.

Plain `ws://` is unencrypted. Keep the port off the public internet. For access on the go, use [Tailscale](https://tailscale.com/download) or [frp](https://github.com/fatedier/frp) with encryption and access controls enabled.
