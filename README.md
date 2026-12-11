# Keyboard Notes

A simple notes tool for the Light Phone III that you type into with a Bluetooth keyboard, such as the Clicks Power Keyboard.

LightOS's own text boxes don't support external keyboards yet. This tool uses its own text box, so a paired keyboard types straight into it.

## Using it

**Notes list**
- **N** starts a new note.
- **Up / Down** picks a note, and **Enter** opens it.
- You can also tap any note.

**Editing a note**
- Just type. Notes save automatically as you go.
- **Esc** or **Ctrl+S** goes back to the list.
- **EMAIL** or **Ctrl+E** emails the note. The first line becomes the subject.
- Tap **DELETE** twice to delete a note.
- Empty notes are removed when you leave them.

Notes are stored only on the phone, inside the tool's private storage.

**Email setup**

Tap **EMAIL SETUP** on the notes list, or tap EMAIL in a note before you've set it up.

1. Enter your email address. For Gmail, iCloud, Yahoo, Outlook and Fastmail, the outgoing server fills in automatically.
2. Enter an **app password**, not your normal password. Gmail, iCloud and Yahoo all let you create one in your account's security settings, and Gmail requires 2-Step Verification for this.
3. "Send notes to" defaults to your own address.
4. Tap **SEND TEST EMAIL** to check that it works.

The password is stored in the tool's private storage on the phone. Email is sent directly from the phone to your provider over an encrypted connection.

The tool also fixes the R, T, N, [ and ] keys. The Light Phone's Android build turns those keys from external keyboards into its own hardware-button codes, so the tool converts them back. LightOS reports R and T as scroll-wheel turns, so turning the phone's own scroll wheel while editing a note may also type r or t.

## Known limitation

While a Bluetooth keyboard is connected, LightOS's own text boxes (Messages, search and so on) crash. That's a bug in LightOS, not in this tool. Turn the keyboard off when you're using other tools.

## Building the APK (Mac)

In Terminal, from this folder:

```
bash build-on-mac.sh
```

The script installs Java 17 and Android's build tools with Homebrew if they're missing. It then downloads the Light SDK, builds the tool, and puts `KeyboardNotes.apk` on your Desktop.

## Installing

The APK is signed with the Light SDK's shared development key, not by Light. To install it, a phone needs Developer Mode turned on in the Light dashboard, and **Settings → Developer → Allowed tools** set to **All tools**. Then install it with either of these:

- `adb install -r KeyboardNotes.apk` over USB, with USB debugging on.
- Upload it through LightOS's Tool Manager over Wi-Fi.

After it's installed, the phone doesn't need USB debugging or a computer to use it.
