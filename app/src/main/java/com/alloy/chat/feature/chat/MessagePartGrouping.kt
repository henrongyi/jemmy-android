package com.alloy.chat.feature.chat

import com.alloy.chat.domain.model.MessagePart

/**
 * 思考步骤类型，用于分组 Reasoning、Search 和 Tool
 */
sealed interface ThinkingStep {
    data class ReasoningStep(
        val reasoning: MessagePart.Reasoning,
    ) : ThinkingStep

    data class ToolStep(
        val tool: MessagePart.Tool,
    ) : ThinkingStep

    data class SearchStep(
        val search: MessagePart.Search,
    ) : ThinkingStep
}

/**
 * 消息部分块类型，用于保持渲染顺序
 */
sealed interface MessagePartBlock {
    data class ThinkingBlock(val steps: List<ThinkingStep>) : MessagePartBlock
    data class ContentBlock(val part: MessagePart, val index: Int) : MessagePartBlock
}

/**
 * 将 parts 分组成 ThinkingBlock 和 ContentBlock
 * 连续的 Reasoning、Search 和 Tool 会被分组到一个 ThinkingBlock 中
 */
fun List<MessagePart>.groupMessageParts(): List<MessagePartBlock> {
    val result = mutableListOf<MessagePartBlock>()
    var currentThinkingSteps = mutableListOf<ThinkingStep>()

    fun flushThinkingSteps() {
        if (currentThinkingSteps.isNotEmpty()) {
            result.add(MessagePartBlock.ThinkingBlock(currentThinkingSteps.toList()))
            currentThinkingSteps = mutableListOf()
        }
    }

    this.forEachIndexed { index, part ->
        when (part) {
            is MessagePart.Reasoning -> {
                currentThinkingSteps.add(ThinkingStep.ReasoningStep(part))
            }

            is MessagePart.Tool -> {
                currentThinkingSteps.add(ThinkingStep.ToolStep(part))
            }

            is MessagePart.Search -> {
                currentThinkingSteps.add(ThinkingStep.SearchStep(part))
            }

            else -> {
                flushThinkingSteps()
                result.add(MessagePartBlock.ContentBlock(part, index))
            }
        }
    }
    flushThinkingSteps()
    return result
}
