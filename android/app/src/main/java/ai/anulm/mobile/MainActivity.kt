package ai.anulm.mobile

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import java.util.concurrent.Executors
import kotlinx.coroutines.launch

/**
 * AnuLM on the phone, fully offline: the kid study app (KidShell.kt: onboarding, home, subjects, chapters,
 * progress, animations) over [KidViewModel], with the chat screen (Ui.kt) over [ChatViewModel] as one of its places.
 * The model file (anulm.pte) is not in the APK: a store bundle carries it in an asset pack that
 * ModelStore unpacks on first launch; a developer pushes it with adb to this app's
 * external files folder. Developer modes (bench, dump, script) are in [DevTools].
 */
class MainActivity : ComponentActivity() {
    private val vm: ChatViewModel by viewModels()
    private val kid: KidViewModel by viewModels()
    private val sounds by lazy { Sounds(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Local crash log (CrashLog.kt): stack trace only, in private files; a note on the next start.
        CrashLog.install(applicationContext)
        // On-device event log (:anulm-study): records a crash too, then hands it to CrashLog's handler.
        ai.anulm.study.DeviceEvents.get(applicationContext)
        if (savedInstanceState == null && CrashLog.takePending(this)) android.widget.Toast.makeText(this,
            if (resources.configuration.locales[0].language == "hi") "पिछली बार ऐप अचानक बंद हो गया था। माफ़ करना!"
            else "AnuLM closed unexpectedly last time. Sorry!", android.widget.Toast.LENGTH_LONG).show()
        if (BuildConfig.DEBUG) ChatViewModel.debugNoModel = intent.getBooleanExtra("nomodel", false)
        if (BuildConfig.DEBUG) intent.getStringExtra("chatmodel")?.let { TextModels.setChat(this, it) }   // the test app's chat: gemma or anulm
        if (BuildConfig.DEBUG) intent.getStringExtra("calcsteps")?.let { TextModels.setCalcSteps(this, it) }   // on, off or file
        if (BuildConfig.DEBUG) intent.getStringExtra("reader")?.let { TextModels.setReaderMode(this, it) }   // off, judge or span
        if (BuildConfig.DEBUG && intent.hasExtra("gemmagpu")) TextModels.setGemmaGpu(this, intent.getBooleanExtra("gemmagpu", false))
        // debug: "--ez mute true" opens the animations with their narration off (screenshots at night, a quiet room)
        if (BuildConfig.DEBUG) SceneSound.debugMute = intent.getBooleanExtra("mute", false)
        enableEdgeToEdge()
        // Android throttles a screen-off app to a third of its speed; keep the screen on while open.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Developer modes (adb test runs) exist only in debug builds: a release build ignores the
        // extras, so no other app can start a benchmark or write test files through this activity.
        val dev = BuildConfig.DEBUG
        val bench = if (dev) intent.getStringExtra("bench") else null
        val devRun = dev && (bench != null || intent.hasExtra("dump") || intent.hasExtra("script") || intent.hasExtra("asr") || intent.hasExtra("voiceq") || intent.hasExtra("ttsbench") || intent.hasExtra("ttswords") ||
            intent.hasExtra("look") || intent.hasExtra("copy") || intent.hasExtra("talk") || intent.hasExtra("show") || intent.hasExtra("agent") || intent.hasExtra("fontscale") ||
            intent.hasExtra("remindcheck") || intent.hasExtra("studynote") || intent.hasExtra("study") || intent.hasExtra("ragbench"))
        // adb test runs (bench, dump, script, asr) show over the lock screen, so the screen-on
        // flag above holds and the phone does not throttle or freeze the run. So does
        // `--es open tutorial`, which checks the tutorial by screenshot.
        if (dev) if (devRun || intent.hasExtra(Tutorial.EXTRA_OPEN) || intent.hasExtra("onboarding") || intent.hasExtra("kid")) {
            if (android.os.Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        }
        // Developer runs and `--es open tutorial` start on the chat, exactly as before the kid app, with the old
        // tutorial; on a normal first launch the kid app's onboarding takes the tutorial's place.
        val openTutorial = intent.getStringExtra(Tutorial.EXTRA_OPEN) == Tutorial.EXTRA_TUTORIAL
        val devChat = devRun || openTutorial
        if (savedInstanceState == null && devChat && Tutorial.showOnStart(vm.tutorialSeen, intent.getStringExtra(Tutorial.EXTRA_OPEN), devRun))
            vm.openTutorial()
        // Debug only: `--ez onboarding true` shows the onboarding again without wiping anything.
        kid.start(devChat, forceOnboarding = dev && intent.getBooleanExtra("onboarding", false),
            voice = intent.getBooleanExtra("voice", false))
        // Debug only: `--es kid subject:class6_maths` (home, subject:<pack>, chapter:<pack>:<no>, progress[:<pack>],
        // settings, scene:<pack>:<no>:<i>, chat) opens a kid screen at once, for screenshots.
        // Debug only: `--es lang hi|en` sets the screen language first (screenshots of both).
        if (dev && savedInstanceState == null) intent.getStringExtra("lang")?.takeIf { it == "hi" || it == "en" }?.let { vm.lang = it }
        if (dev && savedInstanceState == null) intent.getStringExtra("kid")?.let { kid.debugOpen(it) }
        if (dev && savedInstanceState == null) intent.getStringExtra("workphoto")?.let { vm.workPhoto = java.io.File(getExternalFilesDir(null), it) }
        // Debug only: `--es readwav <file>` (in the external files folder) is read by the reading meter instead of the mic.
        if (dev) intent.getStringExtra("readwav")?.let { vm.meterWav = java.io.File(getExternalFilesDir(null), it) }
        when {
            bench != null -> Executors.newSingleThreadExecutor().execute {
                DevTools.benchmark(this, bench, intent.getIntExtra("threads", 0)) }
            !dev -> {}
            intent.hasExtra("ttsbench") -> Executors.newSingleThreadExecutor().execute { DevTools.ttsBench(this, intent.getStringExtra("ttsbench") ?: "2", intent.getStringExtra("ttsdir")) }
            intent.hasExtra("ttswords") -> vm.speaker.let { sp -> Executors.newSingleThreadExecutor().execute { DevTools.ttsWords(this, intent.getStringExtra("ttswords")!!, sp) } }
            intent.hasExtra("remindcheck") -> Executors.newSingleThreadExecutor().execute { DevTools.reminderCheck(this) }
            // the study reminder's note now, as its alarm would show it (shown only on a day not studied yet)
            intent.hasExtra("studynote") -> Executors.newSingleThreadExecutor().execute { StudyReminder.fire(this) }
            intent.hasExtra("dump") -> Executors.newSingleThreadExecutor().execute {
                DevTools.dumpLogits(this, intent.getStringExtra("file") ?: "anulm.pte") }
            intent.hasExtra("script") && savedInstanceState == null -> vm.runScript(intent.getStringExtra("script")!!)
            intent.hasExtra("asr") && savedInstanceState == null -> vm.runAsr(intent.getStringExtra("asr")!!)
            intent.hasExtra("voiceq") && savedInstanceState == null -> vm.runVoiceQuestion(intent.getStringExtra("voiceq")!!, intent.getIntExtra("class", 6))
            intent.hasExtra("talk") && savedInstanceState == null -> vm.runTalk(intent.getStringExtra("talk")!!)
            intent.hasExtra("copy") && savedInstanceState == null -> vm.runCopy(intent.getStringExtra("copy")!!)
            intent.hasExtra("look") && savedInstanceState == null -> vm.runLook(intent.getStringExtra("look")!!)
            // the 2 GB memory check: android/tools/phone_check/mem_check.sh
            intent.hasExtra("memcheck") && savedInstanceState == null -> vm.runMemCheck { kid.debugOpen(it) }
            intent.hasExtra("agent") && savedInstanceState == null -> vm.runAgent()
            intent.hasExtra("study") && savedInstanceState == null -> vm.runStudy(intent.getStringExtra("study") ?: "all")
            // AnuLM or Gemma through TextModel (tools/e2e/models.py); with --ez nomodel true
            intent.hasExtra("modelbench") && savedInstanceState == null -> Executors.newSingleThreadExecutor().execute {
                ModelBench.run(this, intent.getStringExtra("modelbench")!!, intent.getStringExtra("model") ?: TextModels.ANULM) }
            intent.hasExtra("ragbench") && savedInstanceState == null -> Executors.newSingleThreadExecutor().execute { DevRagBench.run(this, intent.getStringExtra("ragbench")!!) }
        }
        // The Quick Settings tile and the launcher shortcut open the app listening.
        if (savedInstanceState == null && intent.getBooleanExtra("voice", false)) vm.autoListen = true
        if (savedInstanceState == null) shared(intent)
        // Debug only: --ef fontscale 2.0 draws the app at 200% text, for the accessibility check
        // (some phones do not let adb change the system font size).
        val fontScale = if (dev) intent.getFloatExtra("fontscale", 0f) else 0f
        val small = Lite.deviceIsSmall(this)
        // अनु is on most screens: load it now, so it is there on the first frame
        lifecycleScope.launch { LottieArt.load(applicationContext, LottieArt.ANU) }
        // Debug only: `--ez anugallery true` shows every mood of अनु and the effects, for screenshots.
        val gallery = dev && intent.getBooleanExtra("anugallery", false)
        setContent { AnuTheme(vm.lang, if (kid.devChat) Profile.LOOK_PHONE else kid.profile.look) {
          androidx.compose.runtime.CompositionLocalProvider(LocalLite provides Lite.on(kid.profile.effects, small),
              LocalSounds provides sounds.takeIf { kid.profile.sounds }) {
            if (gallery) androidx.compose.material3.Surface { AnuGallery(vm.lang) }
            else if (fontScale > 0f) androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides
                androidx.compose.ui.unit.Density(androidx.compose.ui.platform.LocalDensity.current.density, fontScale)) { KidApp(vm, kid) }
            else KidApp(vm, kid)
          }
        } }
    }

    /** A PDF or images from "Open with" / "Share" (WhatsApp, Files): becomes a book in मेरी किताबें. */
    private fun shared(intent: android.content.Intent): Boolean {
        val type = intent.type ?: return false
        @Suppress("DEPRECATION") val one = intent.data ?: (intent.getParcelableExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM))
        @Suppress("DEPRECATION") val many = intent.getParcelableArrayListExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM).orEmpty()
        return when {
            intent.action == android.content.Intent.ACTION_VIEW && type == "application/pdf" && one != null -> { kid.importShared(one, emptyList(), vm.lang); true }
            intent.action == android.content.Intent.ACTION_SEND && type == "application/pdf" && one != null -> { kid.importShared(one, emptyList(), vm.lang); true }
            intent.action == android.content.Intent.ACTION_SEND && type.startsWith("image/") && one != null -> { kid.importShared(null, listOf(one), vm.lang); true }
            intent.action == android.content.Intent.ACTION_SEND_MULTIPLE && type.startsWith("image/") && many.isNotEmpty() -> { kid.importShared(null, many, vm.lang); true }
            else -> false
        }
    }

    override fun onDestroy() {
        sounds.release()
        super.onDestroy()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (shared(intent)) return
        if (intent.getBooleanExtra("voice", false)) { vm.autoListen = true; kid.go(Route.Chat) }
        if (intent.getStringExtra(Tutorial.EXTRA_OPEN) == Tutorial.EXTRA_TUTORIAL) { kid.go(Route.Chat); vm.openTutorial() }
        if (BuildConfig.DEBUG && intent.getBooleanExtra("onboarding", false)) kid.redoOnboarding()
    }
}
