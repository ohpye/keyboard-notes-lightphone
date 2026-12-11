# Keyboard Notes for Light Phone III

Write notes on your Light Phone III with a Bluetooth keyboard, such as the Clicks Power Keyboard, and email them to yourself.

LightOS's own text boxes don't support external keyboards yet. Keyboard Notes uses its own text box, so a paired keyboard types straight into it.

> **Unofficial.** This is a community tool, not made, approved or supported by Light or Clicks. It's installed with developer tools. Use it at your own risk.

**[Download the latest APK from Releases →](../../releases/latest)**

---

## What you need

- A Light Phone III
- A Bluetooth keyboard (tested with the Clicks Power Keyboard)
- A Mac or Windows computer, for setup only
- A USB-C cable that carries data (some cables only charge)
- `KeyboardNotes-x.y.apk` from [Releases](../../releases/latest)

---

## Step 1: Turn on Developer Mode and USB debugging

1. On a computer, sign in to your Light dashboard at [dashboard.thelightphone.com](https://dashboard.thelightphone.com). Open your phone's settings page and turn on **Developer Mode**.
2. On the phone, restart, then open **Settings → Developer**. Set **Allowed tools** to **All tools**. Without this, the phone installs the tool but hides it.
3. Open the **Phone** tool, dial `*7412369#`, and press call. A **Debug** section now appears in Settings.
4. Go to **Settings → Debug** and turn on **Android Dev Mode**. This is what lets your computer connect to the phone.
   Don't touch Beta OS, Beta Firmware, Change Launcher or Service Menu.

## Step 2: Install adb and connect the phone

adb is Google's free tool for talking to Android devices, which the Light Phone is underneath.

**Mac:** install [Homebrew](https://brew.sh), then run:
```
brew install android-platform-tools
```

**Windows:** download *SDK Platform-Tools for Windows* from Google's Android developer site, unzip it, and open Command Prompt in that folder.

**Then:**
1. Plug the phone into the computer and unlock it.
2. Run:
   ```
   adb devices
   ```
3. Tap **Allow** on the phone when it asks. Check "Always allow" if it's offered.
4. Run `adb devices` again. You should see a line ending in `device`.

If nothing is listed:
- Try another cable, plugged straight into the computer (not a hub).
- Double-check that Android Dev Mode is on.
- Run `adb kill-server`, then `adb devices` again.

## Step 3: Install Keyboard Notes

Put the APK in your Downloads folder and run the command for your computer, replacing `x.y` with the version number in the file name.

**Mac:**
```
adb install -r ~/Downloads/KeyboardNotes-x.y.apk
```

**Windows:**
```
adb install -r %USERPROFILE%\Downloads\KeyboardNotes-x.y.apk
```

When it says `Success`, Keyboard Notes appears in your Tools.

## Step 4: Pair your keyboard

LightOS normally blocks keyboards from pairing, so you pair through Android's own Bluetooth screen. You only do this once, and the pairing survives restarts.

1. Turn Bluetooth on in the phone's Settings.
2. Run:
   ```
   adb shell settings put global light_mode 0 && adb shell am start -a android.settings.BLUETOOTH_SETTINGS
   ```
   A plain Android Bluetooth screen opens. The phone may restart once. That's normal, and you can just run the command again.
3. Put the keyboard in pairing mode. On the Clicks, hold the power key, then press **1**, **2** or **3** to pick a slot.
4. Tap **Pair new device**, then tap your keyboard.
   Clicks keyboards show up with a name ending in the slot number, such as `Power Keyboard-XXXX-2`. Pick the one matching the slot you chose. If you pick the wrong one, it greys out for about 30 seconds and then fails.
5. If a PIN or "Pair" box appears, accept it, or type the number on the keyboard and press Enter.

You can unplug the phone now. You don't need the computer for everyday use.

---

## Using Keyboard Notes

**Notes list**

| Key | Action |
| --- | --- |
| N | New note |
| Up / Down | Pick a note |
| Enter | Open it |

You can also tap any note.

**Writing**

| Key | Action |
| --- | --- |
| *(just type)* | Notes save automatically |
| Esc or Ctrl+S | Back to the list |
| Ctrl+E or tap EMAIL | Email the note (the first line becomes the subject) |
| Tap DELETE twice | Delete the note |

Empty notes are removed automatically.

**Email setup (one time)**

1. Tap **EMAIL SETUP** on the notes list.
2. Enter your email address. For Gmail, iCloud, Yahoo, Outlook and Fastmail, the server fills in by itself.
3. Enter an **app password**, not your normal password. You create one in your email account's security settings. Gmail requires 2-Step Verification for this.
4. **Send notes to** defaults to your own address.
5. Tap **SEND TEST EMAIL** to check it works.

Your notes and email settings are stored only on the phone, inside the tool's private storage. Email goes directly from the phone to your email provider over an encrypted connection.

---

## Known issues

- **Turn the keyboard off when you leave Keyboard Notes.** While a keyboard is connected, LightOS's own text boxes (Messages, search and so on) crash. That's a LightOS bug, and this tool can't fix it.
- **The scroll wheel may type "r" or "t"** while you're editing a note. LightOS reports the R and T keys as scroll-wheel turns, and the tool converts them back to letters.
- **If the phone forgets the keyboard,** repeat Step 4. That needs the computer again.

## Troubleshooting

- **The email or app password was rejected:** you need an app password, not your normal one.
- **Connection or certificate errors when emailing:** check the server and port. Use 465, or 587 for iCloud and Outlook.
- **"no matches found" on a Mac:** put single quotes around anything containing a `*`.
- **Pairing greys out, then fails:** you picked the keyboard entry for a different slot. Pick the one ending in the slot number you chose.

## Updating

Install a newer APK the same way as in Step 3. Your notes are kept. Android Dev Mode has to be on, and the phone plugged in.

---

## Building it yourself

The APKs in Releases are built from this repo's source with Light's open-source [Light SDK](https://github.com/lightphone/light-sdk). They're signed with the SDK's shared development key, not by Light.

To build your own on a Mac:
```
bash build-on-mac.sh
```

The script installs Java 17 and Android's build tools with Homebrew if they're missing. It then downloads the Light SDK, builds the tool, and puts `KeyboardNotes.apk` on your Desktop.

## License

MIT. See [LICENSE](LICENSE).
