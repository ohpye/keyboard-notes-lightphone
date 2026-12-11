package app.clicksnotes

import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent

/**
 * The Light Phone III's Android build mistakes some ordinary keyboard keys for its own
 * hardware buttons, so text boxes never see them as letters:
 *
 *  - N, [ and ] arrive with the wrong key code, but the scan code (which physical key was
 *    pressed) is intact, so we recover the key from that.
 *  - R and T are taken by LightOS as scroll-wheel turns. The tool then gets a synthetic
 *    KEYCODE_WHEEL event (scan code 0, no device), so we turn those back into letters.
 *    This follows Light's own keyboard library: wheel 317 = R, wheel 318 = T.
 *
 * Shift is tracked from the real Shift key presses, since the synthetic wheel events carry
 * no modifier state.
 */
object ExternalKeyFix {
    private const val WHEEL_R = 317
    private const val WHEEL_T = 318

    // Linux scan code -> the Android key code it should have produced
    private val byScanCode = mapOf(
        19 to KeyEvent.KEYCODE_R,
        20 to KeyEvent.KEYCODE_T,
        49 to KeyEvent.KEYCODE_N,
        26 to KeyEvent.KEYCODE_LEFT_BRACKET,
        27 to KeyEvent.KEYCODE_RIGHT_BRACKET,
    )

    private var shiftHeld = false
    private var capsLock = false

    private fun isExternal(event: KeyEvent): Boolean =
        InputDevice.getDevice(event.deviceId)?.isExternal == true

    private fun isSyntheticWheel(event: KeyEvent): Boolean =
        (event.keyCode == WHEEL_R || event.keyCode == WHEEL_T) &&
            (event.scanCode == 0 || event.deviceId == KeyCharacterMap.VIRTUAL_KEYBOARD)

    /** Call for every key event so Shift and Caps Lock are known. */
    fun observe(event: KeyEvent) {
        if (event.keyCode == KeyEvent.KEYCODE_SHIFT_LEFT || event.keyCode == KeyEvent.KEYCODE_SHIFT_RIGHT) {
            shiftHeld = event.action == KeyEvent.ACTION_DOWN
        } else if (!isSyntheticWheel(event) && event.action == KeyEvent.ACTION_DOWN) {
            shiftHeld = event.isShiftPressed
            capsLock = event.isCapsLockOn
        }
    }

    /** The key code this event should have had, or null if it wasn't mangled. */
    fun intendedKeyCode(event: KeyEvent): Int? {
        if (isSyntheticWheel(event)) {
            return if (event.keyCode == WHEEL_R) KeyEvent.KEYCODE_R else KeyEvent.KEYCODE_T
        }
        if (!isExternal(event)) return null
        val intended = byScanCode[event.scanCode] ?: return null
        return intended.takeIf { it != event.keyCode }
    }

    /** The character a mangled key should type (respecting Shift/Caps Lock), or null. */
    fun intendedChar(event: KeyEvent): String? {
        val keyCode = intendedKeyCode(event) ?: return null
        if (isSyntheticWheel(event)) {
            val upper = shiftHeld != capsLock
            return if (keyCode == KeyEvent.KEYCODE_R) (if (upper) "R" else "r") else (if (upper) "T" else "t")
        }
        val cp = runCatching {
            KeyCharacterMap.load(event.deviceId).get(keyCode, event.metaState)
        }.getOrDefault(0).takeIf { it != 0 }
            ?: KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD).get(keyCode, event.metaState)
        if (cp == 0) return null
        return String(Character.toChars(cp))
    }
}
