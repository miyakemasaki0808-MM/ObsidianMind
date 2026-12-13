package com.example.newproject.ui

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import com.example.newproject.ui.component.foldStateLabel

/** 閉じている開閉の行。 */
internal fun folded(label: String): SemanticsMatcher = hasText(label) and hasStateDescription(foldStateLabel(expanded = false))

/** 開いている開閉の行。 */
internal fun unfolded(label: String): SemanticsMatcher = hasText(label) and hasStateDescription(foldStateLabel(expanded = true))
