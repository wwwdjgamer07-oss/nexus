package org.nexus.app

import android.Manifest
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.nexus.app.calls.CallPhase
import org.nexus.app.calls.WebRtcMedia
import org.nexus.app.core.DeviceViewModel
import org.nexus.app.mesh.MeshService
import org.nexus.app.mesh.askedPermissions
import org.nexus.app.mesh.granted
import org.nexus.app.mesh.requiredPermissions
import org.nexus.app.ui.MeshSwitch
import org.nexus.app.ui.NexusApp
import org.nexus.app.ui.calls.CallActions
import org.nexus.app.ui.calls.showsVideo
import org.nexus.app.ui.chats.ContactDraft
import org.nexus.app.ui.chats.inviteIn
import org.nexus.app.ui.theme.NexusTheme

private val NexusTheme.windowTheme
    get() = if (this == NexusTheme.Dark) R.style.Theme_Nexus_Dark else R.style.Theme_Nexus

class MainActivity : ComponentActivity() {
    private val app get() = application as NexusApplication
    private val core get() = app.core
    private val calls get() = app.calls
    private val deviceVm: DeviceViewModel by viewModels {
        viewModelFactory { initializer { DeviceViewModel(core) } }
    }

    private val prefs by lazy { getSharedPreferences("ui", MODE_PRIVATE) }
    private var mesh by mutableStateOf(MeshSwitch.Off)

    private val askPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (requiredPermissions.all(::granted)) startMesh() else mesh = MeshSwitch.Denied
    }

    /** What to do once the user has decided about microphone and camera. */
    private var afterAsking: ((camera: Boolean) -> Unit)? = null

    private val askForCall = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val action = afterAsking
        afterAsking = null
        when {
            !granted(Manifest.permission.RECORD_AUDIO) -> explain("Calls need the microphone. Allow it for Nexus in the phone's settings.")
            else -> action?.invoke(granted(Manifest.permission.CAMERA))
        }
    }

    private fun explain(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    /** Asks for what is missing, then runs [action]. Without the camera a call still works as a voice call. */
    private fun withCallPermissions(video: Boolean, action: (camera: Boolean) -> Unit) {
        val needed = listOfNotNull(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA.takeIf { video })
        if (needed.all(::granted)) return action(video)
        afterAsking = { camera ->
            if (video && !camera) explain("Nexus may not use the camera, so your video is off.")
            action(video && camera)
        }
        askForCall.launch(needed.toTypedArray())
    }

    private val callActions = object : CallActions {
        override fun start(peerId: String, video: Boolean) = withCallPermissions(video) { calls.start(peerId, it) }
        override fun answer(video: Boolean) = withCallPermissions(video) { calls.answer(it) }
        override fun hangUp() = calls.hangUp()
        override fun setMuted(on: Boolean) = calls.setMuted(on)
        override fun setSpeaker(on: Boolean) = calls.setSpeaker(on)
        override fun setCamera(on: Boolean) = if (on) withCallPermissions(true) { if (it) calls.setCamera(true) } else calls.setCamera(false)
        override fun flipCamera() = calls.flipCamera()
        override fun leave() {
            moveTaskToBack(true)
        }
    }

    /** From the notification. Only it knows the ID, so other apps cannot make this phone answer. */
    private fun answerFrom(intent: Intent) {
        val call = calls.call.value
        if (call?.phase == CallPhase.Ringing && intent.hasExtra(ANSWER) && intent.getLongExtra(ANSWER, 0) == call.id) {
            callActions.answer(call.video)
        }
        intent.removeExtra(ANSWER)
    }

    private var invited by mutableStateOf<ContactDraft?>(null)
    private var copied by mutableStateOf<ContactDraft?>(null)

    /** An invitation link. It adds the friend without asking, as the user wants, so the chat then opens to show it. */
    private fun inviteFrom(intent: Intent) {
        val link = intent.data ?: return
        // From the list of recent apps, Android repeats the old link.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        invited = inviteIn(link.toString())
        if (invited == null) explain("This invitation link is damaged. Ask your friend to send it again.")
    }

    /** Once after installing: the download page may have put a friend's code there. Nothing else is kept. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Android shows the clipboard only to the app in front.
        if (!hasFocus || prefs.getBoolean("clipboard_checked", false)) return
        prefs.edit { putBoolean("clipboard_checked", true) }
        val clipboard = getSystemService(ClipboardManager::class.java)
        val about = clipboard.primaryClipDescription ?: return
        val secret = Build.VERSION.SDK_INT >= 33 && about.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
        if (secret || !about.hasMimeType("text/*")) return
        val text = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString() ?: return
        // The link that opened the app is the same invitation.
        if (invited == null && "nexus:" in text) copied = inviteIn(text)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        answerFrom(intent)
        inviteFrom(intent)
    }

    private fun startMesh() {
        prefs.edit { putBoolean("mesh", true) }
        MeshService.start(this)
        mesh = MeshSwitch.On
    }

    private fun switchMesh(on: Boolean) {
        if (on) {
            if (askedPermissions.all(::granted)) startMesh() else askPermissions.launch(askedPermissions.toTypedArray())
        } else {
            prefs.edit { putBoolean("mesh", false) }
            MeshService.stop(this)
            mesh = MeshSwitch.Off
        }
    }

    override fun onStart() {
        super.onStart()
        app.callEffects.onScreen.value = true
        // Also covers a restart by the system, and permissions changed in the phone's settings.
        if (prefs.getBoolean("mesh", false)) {
            if (requiredPermissions.all(::granted)) startMesh() else mesh = MeshSwitch.Off
        }
    }

    override fun onStop() {
        app.callEffects.onScreen.value = false
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val saved = NexusTheme.entries.find { it.name == prefs.getString("theme", null) } ?: NexusTheme.Light
        setTheme(saved.windowTheme)
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            // The call screen covers everything, so no chats show on a locked phone.
            calls.call.map { it != null }.distinctUntilChanged().collect { inCall ->
                if (Build.VERSION.SDK_INT >= 27) {
                    setShowWhenLocked(inCall)
                    setTurnScreenOn(inCall)
                }
            }
        }
        answerFrom(intent)
        if (savedInstanceState == null) inviteFrom(intent)
        setContent {
            val call by calls.call.collectAsStateWithLifecycle()
            val video = call?.showsVideo == true
            var theme by remember { mutableStateOf(saved) }
            // System bar icons follow the app's theme, not the phone's.
            LaunchedEffect(theme, video) {
                val bars = if (theme == NexusTheme.Dark || video) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(bars, bars)
                // Android 12+ draws a splash screen before our code runs; it remembers this.
                if (Build.VERSION.SDK_INT >= 31) splashScreen.setSplashScreenTheme(theme.windowTheme)
            }
            NexusTheme(theme) {
                NexusApp(core, app.gateway, app.relay, app.meshWifi, deviceVm, mesh, ::switchMesh, call, { calls.media as? WebRtcMedia }, callActions, invited, { invited = null }, copied, { copied = null }, theme) {
                    theme = it
                    prefs.edit { putString("theme", it.name) }
                }
            }
        }
    }

    companion object {
        /** ID of the call to answer. */
        const val ANSWER = "answer"
    }
}
