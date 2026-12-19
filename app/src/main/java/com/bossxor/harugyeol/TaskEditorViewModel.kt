package com.bossxor.harugyeol

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bossxor.harugyeol.task.TaskEditorOwner

internal class TaskEditorViewModel : ViewModel() {
    val editor = TaskEditorOwner(viewModelScope)
    private var started = false

    fun takeInitialTaskIntent(taskId: String?): String? {
        if (started) return null
        started = true
        return taskId
    }
}
