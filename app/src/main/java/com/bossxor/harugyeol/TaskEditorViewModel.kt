package com.bossxor.harugyeol

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bossxor.harugyeol.task.TaskEditorOwner

internal class TaskEditorViewModel : ViewModel() {
    val editor = TaskEditorOwner(viewModelScope)
}
