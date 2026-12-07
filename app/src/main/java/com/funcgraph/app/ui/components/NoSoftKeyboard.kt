package com.funcgraph.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import kotlinx.coroutines.awaitCancellation

/**
 * disable=true 时，里面的输入框获得焦点（有光标、能选中）但不弹出系统键盘，
 * 改用应用自己的数学键盘输入。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun NoSoftKeyboard(disable: Boolean, content: @Composable () -> Unit) {
    val latest by rememberUpdatedState(disable)
    InterceptPlatformTextInput(
        interceptor = { request, nextHandler ->
            if (!latest) nextHandler.startInputMethod(request) else awaitCancellation()
        },
        content = content
    )
}
