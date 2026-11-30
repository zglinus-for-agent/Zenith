package com.etrisad.zenith.data.model

import androidx.annotation.Keep

@Keep
data class AppCategory(
    val id: String,
    val label: String,
    val description: String,
    val iconKey: String,
    val colorArgb: Int? = null,
    val isCustom: Boolean = false
) {
    companion object {
        val PRODUCTIVE = AppCategory(
            id = "PRODUCTIVE",
            label = "高效",
            description = "工作、学习，以及帮你向前走的工具",
            iconKey = "productive"
        )
        val SOCIAL = AppCategory(
            id = "SOCIAL",
            label = "社交",
            description = "聊天、社交信息流和社区",
            iconKey = "social"
        )
        val LEISURE = AppCategory(
            id = "LEISURE",
            label = "娱乐",
            description = "游戏、视频和无谓的刷屏",
            iconKey = "leisure"
        )
        val UTILITIES = AppCategory(
            id = "UTILITIES",
            label = "工具",
            description = "系统工具与日常必备",
            iconKey = "utilities"
        )
        val UNCATEGORIZED = AppCategory(
            id = "UNCATEGORIZED",
            label = "未分类",
            description = "尚未分配分类",
            iconKey = "uncategorized"
        )

        val assignable: List<AppCategory> = listOf(PRODUCTIVE, SOCIAL, LEISURE, UTILITIES)
        val builtIns: List<AppCategory> = assignable + UNCATEGORIZED

        fun fromStorage(raw: String?): AppCategory =
            builtIns.firstOrNull { it.id == raw } ?: UNCATEGORIZED
    }
}
