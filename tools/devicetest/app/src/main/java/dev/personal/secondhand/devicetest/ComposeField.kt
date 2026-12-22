package dev.personal.secondhand.devicetest

import android.content.Context
import android.view.View
import android.webkit.ValueCallback
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Stage 124: a text field of Jetpack Compose, as many newer apps use it. */
fun composeField(context: Context, changed: ValueCallback<String>): View = ComposeView(context).apply {
    setContent {
        var text by remember { mutableStateOf("") }
        BasicTextField(
            value = text,
            onValueChange = {
                text = it
                changed.onReceiveValue(it)
            },
            modifier = Modifier.fillMaxSize().border(1.dp, Color.Gray),
            textStyle = TextStyle(fontSize = 15.sp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = true),
        )
    }
}
