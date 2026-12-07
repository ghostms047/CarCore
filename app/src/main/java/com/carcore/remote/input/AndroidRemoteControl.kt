package com.carcore.remote.input

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import com.carcore.commands.CommandId
import com.carcore.commands.CommandOutcome
import com.carcore.commands.CommandRegistry
import com.carcore.commands.DevicePermissions
import com.carcore.commands.PermissionScope
import com.carcore.remote.KeyboardEvent
import com.carcore.remote.KeyboardKey
import com.carcore.remote.KeyboardModifier
import com.carcore.remote.MouseEvent
import com.carcore.remote.RemoteControl
import com.carcore.service.CarCoreAccessibilityService
import com.carcore.service.CarCoreImeService
import com.carcore.storage.Prefs
import com.carcore.ui.AppNavigation
import org.json.JSONObject

/**
 * Executes authorised commands on the head unit.
 *
 * Every branch either performs a real Android action or returns a precise
 * [CommandOutcome.Unsupported] / [CommandOutcome.Failed]. Nothing is faked.
 */
class AndroidRemoteControl(
    private val context: Context,
    private val prefs: Prefs,
    private val onCommand: (String, String, String?) -> Unit = { _, _, _ -> },
) : RemoteControl {

    private val audio: AudioManager
        get() = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    override fun dispatch(command: CommandId, permissions: DevicePermissions): CommandOutcome {
        CommandRegistry.authorize(command, permissions)?.let { return finish(command, it) }

        val outcome = when (command) {
            // --- volume / channel ------------------------------------------
            CommandId.VOL_UP -> adjustVolume(AudioManager.ADJUST_RAISE)
            CommandId.VOL_DOWN -> adjustVolume(AudioManager.ADJUST_LOWER)
            CommandId.MUTE -> toggleMute()
            CommandId.CH_UP -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            CommandId.CH_DOWN -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            CommandId.CH_LAST -> restartTrack()

            // --- media ------------------------------------------------------
            CommandId.MEDIA_PLAY -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            CommandId.MEDIA_PAUSE -> mediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
            CommandId.MEDIA_STOP -> mediaKey(KeyEvent.KEYCODE_MEDIA_STOP)
            CommandId.MEDIA_NEXT -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            CommandId.MEDIA_PREVIOUS -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            CommandId.MEDIA_SEEK_FORWARD -> mediaKey(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
            CommandId.MEDIA_SEEK_REWIND -> mediaKey(KeyEvent.KEYCODE_MEDIA_REWIND)
            CommandId.MEDIA_PLAY_PAUSE -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)

            // --- navigation / d-pad + numeric through the keyboard ----------
            CommandId.DPAD_UP -> imeKey(KeyEvent.KEYCODE_DPAD_UP)
            CommandId.DPAD_DOWN -> imeKey(KeyEvent.KEYCODE_DPAD_DOWN)
            CommandId.DPAD_LEFT -> imeKey(KeyEvent.KEYCODE_DPAD_LEFT)
            CommandId.DPAD_RIGHT -> imeKey(KeyEvent.KEYCODE_DPAD_RIGHT)
            CommandId.ENTER -> imeKey(KeyEvent.KEYCODE_ENTER)
            CommandId.MENU -> imeKey(KeyEvent.KEYCODE_MENU)

            CommandId.KEY_0 -> imeKey(KeyEvent.KEYCODE_0)
            CommandId.KEY_1 -> imeKey(KeyEvent.KEYCODE_1)
            CommandId.KEY_2 -> imeKey(KeyEvent.KEYCODE_2)
            CommandId.KEY_3 -> imeKey(KeyEvent.KEYCODE_3)
            CommandId.KEY_4 -> imeKey(KeyEvent.KEYCODE_4)
            CommandId.KEY_5 -> imeKey(KeyEvent.KEYCODE_5)
            CommandId.KEY_6 -> imeKey(KeyEvent.KEYCODE_6)
            CommandId.KEY_7 -> imeKey(KeyEvent.KEYCODE_7)
            CommandId.KEY_8 -> imeKey(KeyEvent.KEYCODE_8)
            CommandId.KEY_9 -> imeKey(KeyEvent.KEYCODE_9)

            // --- system -----------------------------------------------------
            CommandId.HOME -> global(
                CarCoreAccessibilityService.GLOBAL_HOME,
                fallback = {
                    AppNavigation.openHome()
                    CommandOutcome.Ok("CarCore home")
                },
            )

            CommandId.BACK -> if (AppNavigation.back()) {
                CommandOutcome.Ok("CarCore back")
            } else {
                global(CarCoreAccessibilityService.GLOBAL_BACK)
            }

            CommandId.EXIT -> {
                AppNavigation.openHome()
                CommandOutcome.Ok("Returned to CarCore home")
            }

            CommandId.SETTINGS -> launch(
                Intent(Settings.ACTION_SETTINGS),
                "Opened Android settings",
            )

            CommandId.OPTIONS -> {
                AppNavigation.openSettings()
                CommandOutcome.Ok("Opened CarCore settings")
            }

            CommandId.INFO -> {
                AppNavigation.openDiagnostics()
                CommandOutcome.Ok("Opened diagnostics")
            }

            CommandId.NOTIFICATIONS -> global(CarCoreAccessibilityService.GLOBAL_NOTIFICATIONS)

            CommandId.POWER -> if (isDeviceOwner()) {
                val policy = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                try {
                    policy.lockNow()
                    CommandOutcome.Ok("Screen locked")
                } catch (e: Exception) {
                    CommandOutcome.Failed(e.message ?: "lockNow failed")
                }
            } else {
                CommandOutcome.Unsupported("Power requires device-owner privileges")
            }

            CommandId.SOURCE -> CommandOutcome.Unsupported(
                "Input source switching needs system privileges on this head unit",
            )

            CommandId.GUIDE -> CommandOutcome.Unsupported("No guide application is configured")

            // --- apps / automotive -----------------------------------------
            CommandId.APPS -> {
                AppNavigation.openApps()
                CommandOutcome.Ok("Opened apps")
            }

            CommandId.NAVIGATION -> openNavigation()
            CommandId.PHONE -> launch(Intent(Intent.ACTION_DIAL), "Opened dialer")
            CommandId.VOICE -> launch(
                Intent(Intent.ACTION_VOICE_COMMAND),
                "Started voice assistant",
            )
        }
        return finish(command, outcome)
    }

    override fun mouse(event: MouseEvent): CommandOutcome {
        if (!RemoteInputBridge.hasAccessibility()) {
            return CommandOutcome.Unsupported(
                "Enable CarCore Remote Input in Android accessibility settings",
            )
        }
        val handled = RemoteInputBridge.handleMouse(event)
        return if (handled) {
            CommandOutcome.Ok()
        } else {
            CommandOutcome.Unsupported("Gesture was rejected by this Android build")
        }
    }

    override fun keyboard(event: KeyboardEvent): CommandOutcome {
        if (!RemoteInputBridge.hasIme()) {
            return CommandOutcome.Unsupported("Enable CarCore Keyboard in input settings")
        }
        if (event.key == null && event.text != null) {
            return if (RemoteInputBridge.handleKeyboard(event)) {
                CommandOutcome.Ok()
            } else {
                CommandOutcome.Failed("No input field is focused")
            }
        }
        return if (RemoteInputBridge.handleKeyboard(event)) {
            CommandOutcome.Ok()
        } else {
            CommandOutcome.Unsupported("No focused editor accepted the key")
        }
    }

    // --- helpers ------------------------------------------------------------

    private fun finish(command: CommandId, outcome: CommandOutcome): CommandOutcome {
        onCommand(command.wire, outcome.wireStatus, outcome.message)
        return outcome
    }

    private fun adjustVolume(direction: Int): CommandOutcome = try {
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        CommandOutcome.Ok()
    } catch (e: Exception) {
        CommandOutcome.Failed(e.message ?: "Volume unavailable")
    }

    private fun toggleMute(): CommandOutcome = if (android.os.Build.VERSION.SDK_INT >= 23) {
        try {
            audio.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_TOGGLE_MUTE,
                0,
            )
            CommandOutcome.Ok()
        } catch (e: Exception) {
            CommandOutcome.Failed(e.message ?: "Mute unavailable")
        }
    } else {
        CommandOutcome.Unsupported("Mute needs Android 6 or newer")
    }

    private fun mediaKey(keyCode: Int): CommandOutcome = try {
        val now = android.os.SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        CommandOutcome.Ok()
    } catch (e: Exception) {
        CommandOutcome.Failed(e.message ?: "Media key rejected")
    }

    private fun restartTrack(): CommandOutcome {
        mediaKey(KeyEvent.KEYCODE_MEDIA_STOP)
        return mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
    }

    private fun imeKey(keyCode: Int): CommandOutcome {
        val ime = RemoteInputBridge
        if (!ime.hasIme()) {
            return CommandOutcome.Unsupported("Enable CarCore Keyboard in input settings")
        }
        return if (RemoteInputBridge.sendKeyCode(keyCode)) {
            CommandOutcome.Ok()
        } else {
            CommandOutcome.Unsupported("No app accepts key input")
        }
    }

    private fun global(action: Int, fallback: (() -> CommandOutcome)? = null): CommandOutcome {
        if (RemoteInputBridge.hasAccessibility()) {
            if (RemoteInputBridge.globalAction(action)) return CommandOutcome.Ok()
        }
        return fallback?.invoke()
            ?: CommandOutcome.Unsupported(
                "Enable CarCore Remote Input in Android accessibility settings",
            )
    }

    private fun openNavigation(): CommandOutcome {
        val configured = prefs.navigationPackage
        if (configured.isNotEmpty()) {
            val intent = context.packageManager.getLaunchIntentForPackage(configured)
            if (intent != null) {
                try {
                    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return CommandOutcome.Ok("Opened $configured")
                } catch (e: Exception) {
                    Log.w(TAG, "Navigation launch failed: ${e.message}")
                }
            }
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launch(intent, "Opened navigation", chooser = true)
    }

    private fun launch(intent: Intent, okMessage: String, chooser: Boolean = false): CommandOutcome =
        try {
            if (!intent.resolveActivity(context.packageManager).let { it != null }) {
                CommandOutcome.Unsupported("No app handles this action on the head unit")
            } else {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                CommandOutcome.Ok(okMessage)
            }
        } catch (e: Exception) {
            CommandOutcome.Failed(e.message ?: "Could not start activity")
        }

    private fun isDeviceOwner(): Boolean {
        val policy = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        return policy.isDeviceOwnerApp(context.packageName)
    }

    fun statusSnapshot(): JSONObject = JSONObject()
        .put("accessibility", RemoteInputBridge.hasAccessibility())
        .put("ime", RemoteInputBridge.hasIme())
        .put("imeSelected", CarCoreImeService.isActive(context))
        .put("permissions", DevicePermissions.ALL.toWireList())

    companion object {
        private const val TAG = "CarCoreRemote"
        val MOUSE_SCOPES = setOf(PermissionScope.REMOTE)
    }
}
