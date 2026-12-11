package app.clicksnotes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private fun tfv(s: String) = TextFieldValue(s, TextRange(s.length))

class EmailSettingsViewModel : LightViewModel<Unit>() {
    val address = MutableStateFlow(tfv(""))
    val password = MutableStateFlow(tfv(""))
    val sendTo = MutableStateFlow(tfv(""))
    val server = MutableStateFlow(tfv(""))
    val port = MutableStateFlow(tfv(""))
    val status = MutableStateFlow<String?>(null)
    val busy = MutableStateFlow(false)
    private var loaded = false

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        super.onScreenShow(screen)
        if (loaded) return
        val s = EmailSettingsStore.load()
        address.value = tfv(s.address)
        password.value = tfv(s.password)
        sendTo.value = tfv(s.sendTo)
        server.value = tfv(s.server)
        port.value = tfv(if (s.server.isBlank()) "" else s.port.toString())
        sendToEdited = s.sendTo.isNotBlank() && s.sendTo != s.address
        loaded = true
    }

    fun onAddressChange(v: TextFieldValue) {
        address.value = v
        // fill in the server for well-known providers, unless it was typed by hand
        val guess = EmailSettingsStore.guessServer(v.text)
        if (guess != null && (server.value.text.isBlank() || isGuess(server.value.text))) {
            server.value = tfv(guess.first)
            port.value = tfv(guess.second.toString())
        }
        // until "Send notes to" is edited by hand, send notes to yourself
        if (!sendToEdited) sendTo.value = tfv(v.text)
    }

    private var sendToEdited = false

    fun onSendToChange(v: TextFieldValue) {
        sendToEdited = true
        sendTo.value = v
    }

    private fun isGuess(server: String) = server in setOf(
        "smtp.gmail.com", "smtp.mail.me.com", "smtp.mail.yahoo.com",
        "smtp-mail.outlook.com", "smtp.fastmail.com",
    )

    private fun current() = EmailSettings(
        address = address.value.text.trim(),
        password = password.value.text.replace(" ", ""), // Gmail shows app passwords with spaces
        sendTo = sendTo.value.text.trim(),
        server = server.value.text.trim(),
        port = port.value.text.trim().toIntOrNull() ?: 465,
    )

    fun save(): Boolean {
        val s = current()
        if (!s.isComplete) {
            status.value = "Fill in every box first."
            return false
        }
        EmailSettingsStore.save(s)
        status.value = "Saved."
        return true
    }

    fun sendTest() {
        if (!save() || busy.value) return
        busy.value = true
        status.value = "Sending a test email…"
        viewModelScope.launch(Dispatchers.IO) {
            status.value = try {
                Mailer.send(current(), "Keyboard Notes test", "Email from your Light Phone works.")
                "Test sent to ${current().sendTo}."
            } catch (e: Exception) {
                "Couldn't send: ${e.message ?: e.javaClass.simpleName}"
            }
            busy.value = false
        }
    }
}

class EmailSettingsScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, EmailSettingsViewModel>(sealedActivity) {

    override val viewModelClass: Class<EmailSettingsViewModel>
        get() = EmailSettingsViewModel::class.java

    override fun createViewModel(): EmailSettingsViewModel {
        EmailSettingsStore.init(lightContext.filesDir)
        return EmailSettingsViewModel()
    }

    @Composable
    override fun Content() {
        val address by viewModel.address.collectAsState()
        val password by viewModel.password.collectAsState()
        val sendTo by viewModel.sendTo.collectAsState()
        val server by viewModel.server.collectAsState()
        val port by viewModel.port.collectAsState()
        val status by viewModel.status.collectAsState()
        val themeColors by LightThemeController.colors.collectAsState()
        val first = remember { FocusRequester() }

        LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background)
                    .padding(horizontal = 32.dp, vertical = 24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LightText(
                        text = "‹ BACK",
                        variant = LightTextVariant.Button,
                        modifier = Modifier.lightClickable { goBack() },
                    )
                    LightText(
                        text = "SAVE",
                        variant = LightTextVariant.Button,
                        modifier = Modifier.lightClickable { if (viewModel.save()) goBack() },
                    )
                }

                LightText(
                    text = "Email setup",
                    variant = LightTextVariant.Heading,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                LightText(
                    text = "Notes are sent from your own email account. Use an app password " +
                        "from your email provider, not your normal password.",
                    variant = LightTextVariant.Detail,
                    lighten = true,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                KeyboardField("Your email", address, viewModel::onAddressChange, focusRequester = first)
                KeyboardField("App password", password, { viewModel.password.value = it }, password = true)
                KeyboardField("Send notes to", sendTo, viewModel::onSendToChange)
                KeyboardField("Outgoing (SMTP) server", server, { viewModel.server.value = it },
                    keyboardType = KeyboardType.Uri)
                KeyboardField("Port (465 or 587)", port, { viewModel.port.value = it },
                    keyboardType = KeyboardType.Number)

                LightText(
                    text = "SEND TEST EMAIL",
                    variant = LightTextVariant.Button,
                    modifier = Modifier.padding(top = 8.dp).lightClickable { viewModel.sendTest() },
                )
                status?.let {
                    LightText(
                        text = it,
                        variant = LightTextVariant.Detail,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
    }
}
