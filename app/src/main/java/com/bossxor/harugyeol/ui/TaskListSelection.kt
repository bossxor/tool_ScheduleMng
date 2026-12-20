package com.bossxor.harugyeol.ui

import java.time.LocalDate

/** A restored filter can point at a list/tag removed while the task screen was away. */
internal fun availableFilter(selected: String?, ids: List<String>): String? = selected?.takeIf { it in ids }

/** A historical completion is read-only, even after the live task becomes non-repeating. */
internal fun isMutableTaskOccurrence(
    rowDate: LocalDate?, rowCompleted: Long?, currentDate: LocalDate?, currentCompleted: Long?,
    recurring: Boolean, recordedHistory: Boolean,
): Boolean = !recordedHistory && rowDate == currentDate && rowCompleted == currentCompleted &&
    (!recurring || rowCompleted == null)
