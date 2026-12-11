package app.clicksnotes

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.InitialScreen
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow

class NotesListViewModel : LightViewModel<Unit>() {
    val notes = MutableStateFlow<List<Note>>(emptyList())

    /** Index of the row picked with the arrow keys; -1 means "New note". */
    val selected = MutableStateFlow(-1)

    /** Set by the screen so key presses can open notes. */
    var openNote: (String) -> Unit = {}

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        super.onScreenShow(screen)
        NotesStore.removeEmpty()
        notes.value = NotesStore.all()
        selected.value = selected.value.coerceIn(-1, notes.value.lastIndex)
    }

    fun newNote() = openNote(NotesStore.create().id)

    fun openSelected() {
        val i = selected.value
        if (i < 0) newNote() else notes.value.getOrNull(i)?.let { openNote(it.id) }
    }

    // On this screen nothing has text focus, so Clicks key presses arrive here.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        when (ExternalKeyFix.intendedKeyCode(event) ?: keyCode) {
        KeyEvent.KEYCODE_N -> { newNote(); true }
        KeyEvent.KEYCODE_DPAD_DOWN -> {
            selected.value = (selected.value + 1).coerceAtMost(notes.value.lastIndex); true
        }
        KeyEvent.KEYCODE_DPAD_UP -> {
            selected.value = (selected.value - 1).coerceAtLeast(-1); true
        }
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> { openSelected(); true }
        else -> false
    }
}

@InitialScreen
class NotesListScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, NotesListViewModel>(sealedActivity) {

    override val viewModelClass: Class<NotesListViewModel>
        get() = NotesListViewModel::class.java

    override fun createViewModel(): NotesListViewModel {
        NotesStore.init(lightContext.filesDir)
        EmailSettingsStore.init(lightContext.filesDir)
        return NotesListViewModel()
    }

    @Composable
    override fun Content() {
        viewModel.openNote = { id -> navigateTo<Unit>({ NoteEditorScreen(it, id) }) }

        val notes by viewModel.notes.collectAsState()
        val selected by viewModel.selected.collectAsState()
        val themeColors by LightThemeController.colors.collectAsState()
        val listState = rememberLazyListState()

        // keep the arrow-key selection on screen (row 0 is "New note")
        LaunchedEffect(selected) { listState.animateScrollToItem(selected + 1) }

        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background)
                    .padding(horizontal = 32.dp, vertical = 24.dp)
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Column {
                        LightText(text = "Notes", variant = LightTextVariant.Heading)
                        LightText(text = "v1.2", variant = LightTextVariant.Detail, lighten = true)
                    }
                    LightText(
                        text = "EMAIL SETUP",
                        variant = LightTextVariant.Detail,
                        lighten = true,
                        modifier = Modifier.lightClickable {
                            navigateTo<Unit>({ EmailSettingsScreen(it) })
                        },
                    )
                }

                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    item {
                        NoteRow(
                            text = "+ New note",
                            detail = if (notes.isEmpty()) "Press N on your keyboard" else null,
                            isSelected = selected == -1,
                            onClick = { viewModel.newNote() },
                        )
                    }
                    itemsIndexed(notes, key = { _, n -> n.id }) { index, note ->
                        NoteRow(
                            text = note.text.lineSequence().firstOrNull { it.isNotBlank() }
                                ?.trim() ?: "(empty)",
                            detail = formatDate(note.updatedAt),
                            isSelected = selected == index,
                            onClick = { viewModel.openNote(note.id) },
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun NoteRow(text: String, detail: String?, isSelected: Boolean, onClick: () -> Unit) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .lightClickable(onClick = onClick)
                .padding(vertical = 12.dp)
        ) {
            LightText(
                text = if (isSelected) "› $text" else text,
                variant = LightTextVariant.Copy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
                LightText(text = detail, variant = LightTextVariant.Detail, lighten = true)
            }
        }
    }

    private fun formatDate(millis: Long): String =
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(millis))
}
