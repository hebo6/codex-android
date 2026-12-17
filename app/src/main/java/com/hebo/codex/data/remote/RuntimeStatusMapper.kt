package com.hebo.codex.data.remote

import com.hebo.codex.R
import com.hebo.codex.appText

import com.hebo.codex.domain.RuntimeActivity
import com.hebo.codex.domain.RuntimeActivityStatus
import com.hebo.codex.domain.RuntimeDiff
import com.hebo.codex.domain.RuntimeQueuedInput
import com.hebo.codex.domain.RuntimeStatusEvent
import com.hebo.codex.domain.RuntimeTerminalInput
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class RuntimeQueuePage(
    val data: List<RuntimeQueuedInput>,
    val nextCursor: String?,
)

object RuntimeStatusMapper {
    private const val MAX_TEXT_LENGTH = 32_768

    fun notification(method: String, params: JsonObject): RuntimeStatusEvent? = when (method) {
        "thread/queue/changed" -> RuntimeStatusEvent.QueueChanged
        "item/commandExecution/terminalInteraction" -> {
            val stdin = params.requiredString("stdin")
            if (stdin.isEmpty()) {
                null
            } else {
                RuntimeStatusEvent.TerminalInputReceived(
                    turnId = params.requiredString("turnId"),
                    input = RuntimeTerminalInput(
                        itemId = params.requiredString("itemId"),
                        processId = params.requiredString("processId"),
                        stdin = stdin,
                    ),
                )
            }
        }
        "turn/completed" -> RuntimeStatusEvent.TurnCompleted(params.requiredObject("turn").requiredString("id"))
        "turn/diff/updated" -> {
            val diff = params.requiredString("diff")
            RuntimeStatusEvent.DiffChanged(
                RuntimeDiff(
                    turnId = params.requiredString("turnId"),
                    diff = diff.take(MAX_TEXT_LENGTH),
                    truncated = diff.length > MAX_TEXT_LENGTH,
                ),
            )
        }
        "hook/started", "hook/completed" -> hook(params)
        "item/autoApprovalReview/started", "item/autoApprovalReview/completed" -> approvalReview(params)
        "item/mcpToolCall/progress" -> RuntimeStatusEvent.ActivityChanged(
            RuntimeActivity(
                id = "mcp:${params.requiredString("turnId")}:${params.requiredString("itemId")}",
                title = appText(R.string.label_tool_call),
                detail = params.requiredString("message").take(MAX_TEXT_LENGTH),
                status = RuntimeActivityStatus.RUNNING,
                turnId = params.requiredString("turnId"),
                truncated = params.requiredString("message").length > MAX_TEXT_LENGTH,
            ),
        )
        "item/completed" -> {
            val item = params.requiredObject("item")
            if (item.requiredString("type") == "mcpToolCall") {
                RuntimeStatusEvent.ActivityCompleted("mcp:${params.requiredString("turnId")}:${item.requiredString("id")}")
            } else {
                null
            }
        }
        "model/safetyBuffering/updated" -> RuntimeStatusEvent.ActivityChanged(
            RuntimeActivity(
                id = "safety:${params.requiredString("turnId")}",
                title = appText(R.string.label_model_safety_check),
                detail = (listOf(params.requiredString("model")) +
                    params.requiredArray("reasons").map { it.jsonPrimitive.content }).joinToString(" · "),
                status = if (params.requiredBoolean("showBufferingUi")) {
                    RuntimeActivityStatus.RUNNING
                } else {
                    RuntimeActivityStatus.COMPLETED
                },
                turnId = params.requiredString("turnId"),
            ),
        )
        "modelProvider/authRecoveryStarted", "modelProvider/authRecoveryCompleted" ->
            RuntimeStatusEvent.ActivityChanged(
                RuntimeActivity(
                    id = "auth:${params.requiredString("turnId")}:${params.requiredString("provider")}",
                    title = appText(R.string.format_account_verification, params.requiredString("provider")),
                    detail = params.requiredString("message"),
                    status = if (method == "modelProvider/authRecoveryStarted") {
                        RuntimeActivityStatus.RUNNING
                    } else {
                        RuntimeActivityStatus.COMPLETED
                    },
                    turnId = params.requiredString("turnId"),
                ),
            )
        else -> null
    }

    fun queuePage(response: JsonObject): RuntimeQueuePage = RuntimeQueuePage(
        data = response.requiredArray("data").map { value ->
            val entry = value.jsonObject
            val description = entry.requiredArray("input").joinToString("\n") { input ->
                val part = input.jsonObject
                when (part.requiredString("type")) {
                    "text" -> part.requiredString("text")
                    "image" -> appText(R.string.label_image_attached)
                    "localImage" -> appText(R.string.format_local_image, part.requiredString("path"))
                    "audio" -> appText(R.string.label_audio_attached)
                    "localAudio" -> appText(R.string.format_local_audio, part.requiredString("path"))
                    "skill" -> appText(R.string.format_queue_skill, part.requiredString("name"), part.requiredString("path"))
                    "mention" -> appText(R.string.format_queue_mention, part.requiredString("name"), part.requiredString("path"))
                    else -> throw ProtocolException(appText(R.string.format_unknown_queue_content, part.requiredString("type")))
                }
            }
            RuntimeQueuedInput(
                id = entry.requiredString("id"),
                description = description.take(MAX_TEXT_LENGTH),
                truncated = description.length > MAX_TEXT_LENGTH,
                input = entry.requiredArray("input").map { userInputPart(it.jsonObject) },
            )
        },
        nextCursor = response.optionalString("nextCursor"),
    )

    private fun hook(params: JsonObject): RuntimeStatusEvent {
        val run = params.requiredObject("run")
        val entries = run.requiredArray("entries").map { it.jsonObject }
        val text = entries.joinToString("\n") { it.requiredString("text") }
        val status = when (run.requiredString("status")) {
            "running" -> RuntimeActivityStatus.RUNNING
            "failed" -> RuntimeActivityStatus.FAILED
            "blocked", "stopped" -> RuntimeActivityStatus.WARNING
            "completed" -> if (entries.any { it.requiredString("kind") in setOf("warning", "error", "stop") }) {
                RuntimeActivityStatus.WARNING
            } else {
                RuntimeActivityStatus.COMPLETED
            }
            else -> throw ProtocolException(appText(R.string.format_unknown_hook_status, run.requiredString("status")))
        }
        return RuntimeStatusEvent.ActivityChanged(
            RuntimeActivity(
                id = "hook:${run.requiredString("id")}",
                title = "Hook · ${hookEventLabel(run.requiredString("eventName"))}",
                detail = run.optionalString("statusMessage").orEmpty(),
                status = status,
                turnId = params.optionalString("turnId"),
                text = text.take(MAX_TEXT_LENGTH).ifEmpty { null },
                truncated = text.length > MAX_TEXT_LENGTH,
            ),
        )
    }

    private fun approvalReview(params: JsonObject): RuntimeStatusEvent {
        val review = params.requiredObject("review")
        val (status, result) = when (review.requiredString("status")) {
            "inProgress" -> RuntimeActivityStatus.RUNNING to appText(R.string.label_reviewing_action)
            "approved" -> RuntimeActivityStatus.COMPLETED to appText(R.string.label_approved)
            "denied" -> RuntimeActivityStatus.FAILED to appText(R.string.label_action_denied)
            "timedOut" -> RuntimeActivityStatus.WARNING to appText(R.string.label_review_timed_out)
            "aborted" -> RuntimeActivityStatus.WARNING to appText(R.string.label_review_aborted)
            else -> throw ProtocolException(appText(R.string.format_unknown_review_status, review.requiredString("status")))
        }
        return RuntimeStatusEvent.ActivityChanged(
            RuntimeActivity(
                id = "review:${params.requiredString("reviewId")}",
                title = appText(R.string.label_automatic_approval_review),
                detail = listOfNotNull(result, review.optionalString("rationale")).joinToString(" · "),
                status = status,
                turnId = params.requiredString("turnId"),
            ),
        )
    }

    private fun hookEventLabel(event: String): String = when (event) {
        "preToolUse" -> appText(R.string.label_before_tool_call)
        "permissionRequest" -> appText(R.string.label_on_permission_request)
        "postToolUse" -> appText(R.string.label_after_tool_call)
        "preCompact" -> appText(R.string.label_before_compaction)
        "postCompact" -> appText(R.string.label_after_compaction)
        "sessionStart" -> appText(R.string.label_at_session_start)
        "sessionEnd" -> appText(R.string.label_at_session_end)
        "userPromptSubmit" -> appText(R.string.label_on_user_submission)
        "subagentStart" -> appText(R.string.label_at_subagent_start_alt)
        "subagentStop" -> appText(R.string.label_at_subagent_end)
        "stop" -> appText(R.string.label_on_task_stop)
        "interrupt" -> appText(R.string.label_on_interruption)
        else -> throw ProtocolException(appText(R.string.format_unknown_hook_event, event))
    }
}
