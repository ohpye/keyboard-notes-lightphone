package app.clicksnotes

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.lightClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class NoteEditorViewModel(private val noteId: String) : LightViewModel<Unit>() {
    val text = MutableStateFlow(TextFieldValue(""))
    val confirmingDelete = MutableStateFlow(false)
    val emailStatus = MutableStateFlow<String?>(null)
    private var sending = false
    private var loaded = false
    private var saveJob: Job? = null

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        super.onScreenShow(screen)
        if (!loaded) {
            val body = NotesStore.get(noteId)?.text.orEmpty()
            // start with the cursor at the end so you can keep typing
            text.value = TextFieldValue(body, selection = TextRange(body.length))
            loaded = true
        }
    }

    fun onTextChange(value: TextFieldValue) {
        text.value = value
        confirmingDelete.value = false
        // save shortly after typing pauses
        saveJob?.cancel()
        saveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(400)
            NotesStore.save(noteId, value.text)
        }
    }

    /** Types [s] at the cursor, replacing any selected text. */
    fun insert(s: String) = onTextChange(text.value.inserting(s))

    /** Emails the note. Returns false if email isn't set up yet. */
    fun email(): Boolean {
        val settings = EmailSettingsStore.load()
        if (!settings.isComplete) return false
        val body = text.value.text
        if (body.isBlank()) {
            emailStatus.value = "This note is empty."
            return true
        }
        if (sending) return true
        sending = true
        saveNow()
        val subject = body.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(60) ?: "Note"
        emailStatus.value = "Sending…"
        viewModelScope.launch(Dispatchers.IO) {
            emailStatus.value = try {
                Mailer.send(settings, subject, body)
                "Sent to ${settings.sendTo}"
            } catch (e: Exception) {
                "Couldn't send: ${e.message ?: e.javaClass.simpleName}"
            }
            sending = false
        }
        return true
    }

    fun saveNow() {
        saveJob?.cancel()
        NotesStore.save(noteId, text.value.text)
    }

    fun delete() {
        saveJob?.cancel()
        NotesStore.delete(noteId)
    }

    override fun onScreenHide(screen: SimpleLightScreen<Unit>) {
        saveNow()
        super.onScreenHide(screen)
    }

    override fun onAppPause() {
        saveNow()
        super.onAppPause()
    }
}

class NoteEditorScreen(
    sealedActivity: SealedLightActivity,
    private val noteId: String,
) : LightScreen<Unit, NoteEditorViewModel>(sealedActivity) {

    override val viewModelClass: Class<NoteEditorViewModel>
        get() = NoteEditorViewModel::class.java

    override fun createViewModel() = NoteEditorViewModel(noteId)

    private fun sendEmail() {
        if (!viewModel.email()) {
            // not set up yet: go to email setup first
            navigateTo<Unit>({ EmailSettingsScreen(it) })
        }
    }

    private fun done() {
        viewModel.saveNow()
        goBack()
    }

    @Composable
    override fun Content() {
        val value by viewModel.text.collectAsState()
        val confirmingDelete by viewModel.confirmingDelete.collectAsState()
        val emailStatus by viewModel.emailStatus.collectAsState()
        val themeColors by LightThemeController.colors.collectAsState()
        val focus = remember { FocusRequester() }

        // put the cursor in the note right away so the keyboard types straight into it
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

        LightTheme(colors = themeColors) {
            val colors = LightThemeTokens.colors
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .padding(horizontal = 32.dp, vertical = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LightText(
                        text = "‹ DONE",
                        variant = LightTextVariant.Button,
                        modifier = Modifier.lightClickable { done() },
                    )
                    LightText(
                        text = "EMAIL",
                        variant = LightTextVariant.Button,
                        modifier = Modifier.lightClickable { sendEmail() },
                    )
                    LightText(
                        text = if (confirmingDelete) "TAP AGAIN" else "DELETE",
                        variant = LightTextVariant.Button,
                        lighten = !confirmingDelete,
                        modifier = Modifier.lightClickable {
                            if (confirmingDelete) {
                                viewModel.delete()
                                goBack()
                            } else {
                                viewModel.confirmingDelete.value = true
                            }
                        },
                    )
                }

                emailStatus?.let {
                    LightText(
                        text = it,
                        variant = LightTextVariant.Detail,
                        lighten = true,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }

                BasicTextField(
                    value = value,
                    onValueChange = viewModel::onTextChange,
                    textStyle = LightThemeTokens.typography.paragraph.copy(color = colors.content),
                    cursorBrush = SolidColor(colors.content),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(focus)
                        .onPreviewKeyEvent { e ->
                            // R, T, N, [ and ] from an external keyboard arrive as Light
                            // hardware-button codes; type the intended character instead
                            ExternalKeyFix.observe(e.nativeKeyEvent)
                            val fixed = ExternalKeyFix.intendedChar(e.nativeKeyEvent)
                            if (fixed != null && !e.isCtrlPressed) {
                                if (e.type == KeyEventType.KeyDown) viewModel.insert(fixed)
                                return@onPreviewKeyEvent true
                            }
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when {
                                // Esc or Ctrl+S: save and go back to the list
                                e.key == Key.Escape -> { done(); true }
                                e.isCtrlPressed && e.key == Key.S -> { done(); true }
                                // Ctrl+E: email the note
                                e.isCtrlPressed && e.key == Key.E -> { sendEmail(); true }
                                else -> false
                            }
                        },
                )
            }
        }
    }

    // Esc can also arrive here if the text box has lost focus
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        if (keyCode == KeyEvent.KEYCODE_ESCAPE) { done(); true } else super.onKeyDown(keyCode, event)
}
