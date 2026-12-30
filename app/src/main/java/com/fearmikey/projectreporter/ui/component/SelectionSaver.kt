package com.fearmikey.projectreporter.ui.component

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver

/** Saves a selection of item ids across rotation and process recreation. */
val StringSetSaver: Saver<Set<String>, Any> = listSaver(
    save = { it.toList() },
    restore = { it.toSet() }
)
