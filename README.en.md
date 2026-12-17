# Codex Android

[简体中文](README.md) · [Connection guide](docs/connection-guide.en.md)

Codex Android is an unofficial native Android client. Connect to Codex App Server on your computer to start tasks, resume conversations, approve actions and review diffs from your phone. Commands and file operations run on the computer.

> [!WARNING]
> This project is independent of OpenAI and has no OpenAI endorsement.
>
> Development is at an early stage. Features and compatibility may change as Codex App Server evolves.

## Screenshots

| Screen | Dark mode | Light mode |
| --- | --- | --- |
| Conversation and live activity | <img src="docs/images/conversation.png" alt="Conversation and live activity in dark mode" width="300"> | <img src="docs/images/conversation-light.png" alt="Conversation and live activity in light mode" width="300"> |
| Recent conversations | <img src="docs/images/recent-conversations.png" alt="Recent conversations in dark mode" width="300"> | <img src="docs/images/recent-conversations-light.png" alt="Recent conversations in light mode" width="300"> |
| Rate limit details | <img src="docs/images/rate-limit-details.png" alt="Rate limit details in dark mode" width="300"> | <img src="docs/images/rate-limit-details-light.png" alt="Rate limit details in light mode" width="300"> |

## Project status

- Requires Android 8.0 (API 26) or later.
- Check [this fork’s releases](https://github.com/ligb888/codex-android/releases) for APKs. If no build is available, [build from source](#build).
- The WebSocket transport is experimental. Avoid production use.

## Features

- Add, edit, remove and switch between Codex servers.
- Encrypt capability tokens with Android Keystore.
- Group conversations by project or use a flat list. The app remembers your view. Search, resume, rename, fork, archive or delete conversations.
- Save drafts and choose a project directory on the server.
- Follow streaming replies, reasoning, plans, commands, file changes and tool activity.
- Answer questions inline and receive notifications while the app is in the background.
- Queue messages for the next turn, cancel them or return them to the draft editor.
- Review each turn’s changes by file and distinguish terminal input from command output.
- Inspect subagent tasks, status and results. Open child conversations and return to the parent.
- Handle command, file and permission approvals, questions and MCP confirmations.
- Configure the model, reasoning effort, personality, approvals, reviewer and sandbox permissions. New tasks remember the model and effort for each server.
- Use local images, image URLs, Skills, Apps, Plugins, quick phrases and shell input.
- Preview, save and share remote files and images.
- View account details, limits and token usage. Manage Skills, Plugins and MCP servers.
- Receive task completion and approval notifications.
- Choose Chinese or English and a light or dark theme. The first launch uses your system settings. Change them later under **⋮ → Settings** in the sidebar.

## Requirements

- Android 8.0 or later.
- A compatible Codex App Server with a WebSocket address your phone can reach.
- A shared trusted local network or an encrypted connection.

## Connect to a server

1. Confirm that Codex CLI responds on your computer. Follow the [connection guide](docs/connection-guide.en.md) to generate a token and start the server.
2. In the phone’s sidebar, choose **Add server**. Enter the computer’s WebSocket URL and the capability token. Test the connection and save it.
3. Tap **New task**, choose a project directory on the computer and send a read-only request to verify the path.

## Security

- Plain `ws://` leaves tokens and messages exposed to interception.
- Use `wss://`, SSH port forwarding or an encrypted private network.
- Keep the server off the public internet and untrusted shared networks.
- Generate a separate capability token for client authentication. Keep Codex credentials and OpenAI API keys separate.
- The app encrypts capability tokens with AES-GCM using Android Keystore.

## Build

Use JDK 26, Android SDK 37 and the included Gradle Wrapper. In Windows PowerShell, replace `./gradlew` with `.\gradlew.bat`.

Build a debug APK.

```bash
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Install it with Android SDK Platform Tools.

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Run unit tests.

```bash
./gradlew :app:testDebugUnitTest
```

## Troubleshoot connections

Release builds log connection failures, unexpected disconnects, request timeouts and failed conversation resumes under the `CodexConnection` tag. Routine connections, messages and intentional cancellations are omitted.

```bash
adb logcat -d -v threadtime 'CodexConnection:W' '*:S'
```

Logs include connection and internal server IDs, failure stage, elapsed time, recovery progress, pending request counts and event processing status. Terminal failures appear once per connection. Repeated timeouts and resume failures are limited to one entry per minute per connection and operation. Addresses, tokens, message bodies, request parameters and raw exception messages are omitted.

## Protocol

The client uses JSON-RPC 2.0 messages without the `jsonrpc` field. Each connection starts with `initialize` and `initialized`. Upstream marks the WebSocket transport as experimental and unsupported.

See the [Codex App Server documentation](https://learn.chatgpt.com/docs/app-server) and [source code](https://github.com/openai/codex/tree/main/codex-rs/app-server).

## Technology

- Kotlin 2.3 with Android Gradle Plugin 9 built-in Kotlin
- Jetpack Compose and Material 3
- Type-safe Navigation Compose routes
- Coroutines and StateFlow
- Room and DataStore Preferences
- Android Keystore and AES-GCM
- Java-WebSocket
- kotlinx.serialization JSON

## Project layout

```text
app/src/main/java/com/hebo/codex
├── data/local     Local database, server settings and token encryption
├── data/remote    WebSocket, JSON-RPC and protocol mapping
├── domain         Repositories, conversation state and domain models
└── ui             Compose screens, components and themes
```

## Contributing

Report bugs and suggestions in issues or submit a pull request. For major features or architectural changes, please discuss the approach in an issue first.

## License

Released under the [Apache License 2.0](LICENSE).
