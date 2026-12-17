[简体中文](AGENTS.md)

# Related repositories

- Codex source is in `../codex`. Consult it for details of the `app-server` protocol.
- The Linux desktop client is in `../codex-desktop-linux`.
- Codex and the `app-server` protocol are read-only references. Do not modify them.

# app-server protocol

- For protocol updates, use the JSON Schema exported by the current Codex CLI. Record `codex --version` first, then run `codex app-server generate-json-schema --experimental --out <temporary-directory>`. The temporary directory must be under `/tmp`.
- Use the aggregate schema definitions of `ClientRequest`, `ClientNotification`, `ServerRequest` and `ServerNotification` to verify method names and directions. Check and update request parameters, response and notification mappings, domain models and related tests.

# Development principles

- Prioritize long-term maintainability and evolution. Omit backward compatibility and fallback mechanisms when making changes.
- Choose industry-standard, leading-edge technologies.
- Run tests affected by the change by default. Broaden coverage for cross-module changes and run the full suite when necessary.

# Design principles

- The main AI response area should contain only content that can be persisted and restored. Place transient state outside it.
- As a general guideline, preserve completed historical content on the main page. Prefer appending new changes. This guideline applies to presentation and imposes no data-level constraint.
- For progress bars showing used and remaining amounts, highlight the remaining amount. Any accompanying number should also show what remains.
- Match color emphasis to the attention required. Use subdued colors for routine states and prominent colors only when users need to act or pay attention.
- Size dropdowns and pop-up lists of equal-height rows to fit whole items, including spacing and padding. Avoid clipped edges and small scroll jumps on focus. On small screens or with large fonts, constrain the height to available space and allow internal scrolling.

# Animation design

- When expanding, finish resizing the container before revealing content that only fits in the larger state.
- When collapsing, hide content that will no longer fit before resizing the container.
- Model size progress and content visibility separately. Trigger entry when expansion completes and trigger exit when collapse is requested.
- Preserve spatial continuity. Avoid clipping, squeezing, layout jumps and brief overflow.
