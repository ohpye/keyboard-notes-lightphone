package app.clicksnotes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens

/** Types [s] at the cursor, replacing any selected text. */
fun TextFieldValue.inserting(s: String): TextFieldValue {
    val start = minOf(selection.start, selection.end)
    val end = maxOf(selection.start, selection.end)
    return TextFieldValue(text.substring(0, start) + s + text.substring(end), TextRange(start + s.length))
}

/** One-line labelled text box for an external keyboard. Enter or Tab moves to the next box. */
@Composable
fun KeyboardField(
    label: String,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Email,
    focusRequester: FocusRequester? = null,
) {
    val colors = LightThemeTokens.colors
    val focusManager = LocalFocusManager.current
    Column(modifier = modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        LightText(text = label, variant = LightTextVariant.Detail, lighten = true)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = LightThemeTokens.typography.copy.copy(color = colors.content),
            cursorBrush = SolidColor(colors.content),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = if (password) KeyboardType.Password else keyboardType,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
                .onPreviewKeyEvent { e ->
                    ExternalKeyFix.observe(e.nativeKeyEvent)
                    val fixed = ExternalKeyFix.intendedChar(e.nativeKeyEvent)
                    if (fixed != null && !e.isCtrlPressed) {
                        if (e.type == KeyEventType.KeyDown) onValueChange(value.inserting(fixed))
                        return@onPreviewKeyEvent true
                    }
                    if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter)) {
                        focusManager.moveFocus(FocusDirection.Next)
                        true
                    } else {
                        false
                    }
                },
        )
        Spacer(modifier = Modifier.padding(top = 4.dp).fillMaxWidth().height(2.dp).background(colors.content))
    }
}
