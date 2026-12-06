package com.myvoicejournal.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

class MainActivity : AppCompatActivity() {

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val MAX_RECORD_SECONDS = 600
        private const val PREFS = "settings"
        private const val KEY_MODEL_READY = "model_ready"
        private const val READ_CHUNK = SAMPLE_RATE / 10
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val stopRequested = AtomicBoolean(false)

    private lateinit var statusText: TextView
    private lateinit var lastResultCard: View
    private lateinit var lastResultText: TextView
    private lateinit var waveform: WaveformView
    private lateinit var micButton: FloatingActionButton
    private lateinit var exportButton: ImageButton
    private lateinit var list: RecyclerView
    private lateinit var adapter: EntryAdapter
    private lateinit var store: JournalStore

    private var recordingJob: Job? = null
    private var engineReady = false
    private var recordingStartMs = 0L
    private var pendingStart = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startRecording() else {
                statusText.setText(R.string.status_permission)
            }
        }

    private val micPermission: Boolean
        get() = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        lastResultCard = findViewById(R.id.lastResultCard)
        lastResultText = findViewById(R.id.lastResultText)
        waveform = findViewById(R.id.waveformView)
        micButton = findViewById(R.id.micButton)
        exportButton = findViewById(R.id.exportButton)
        list = findViewById(R.id.entryList)

        store = JournalStore(File(filesDir, "journal.json"))
        adapter = EntryAdapter(
            onCopy = { entry ->
                copyToClipboard(entry.text)
                Toast.makeText(this, R.string.toast_copied, Toast.LENGTH_SHORT).show()
            },
            onShare = { entry -> shareText(entry.text) },
            onDelete = { entry ->
                store.remove(entry.id)
                adapter.submitList(store.all())
            }
        )
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter
        adapter.submitList(store.all())

        micButton.setOnClickListener { toggleRecording() }
        exportButton.setOnClickListener { exportJournal() }
        findViewById<ImageButton>(R.id.settingsButton).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        statusText.setText(R.string.status_loading)
        micButton.isEnabled = false
        pendingStart = intent?.action == VoiceRecorderWidgetProvider.ACTION_START_RECORDING
        scope.launch { prepareEngine() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == VoiceRecorderWidgetProvider.ACTION_START_RECORDING) {
            pendingStart = true
            if (engineReady) {
                if (micPermission) startRecording()
                else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    private suspend fun prepareEngine() {
        val ok = withContext(Dispatchers.IO) {
            val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val model = extractModel(prefs.getBoolean(KEY_MODEL_READY, false))
            val rc = CactusEngine.nativeLoadModel(model.absolutePath)
            rc == 0
        }
        engineReady = ok
        micButton.isEnabled = true
        if (ok) {
            statusText.setText(if (micPermission) R.string.status_ready else R.string.status_permission)
            if (pendingStart) {
                pendingStart = false
                if (micPermission) startRecording()
                else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else {
            statusText.text = getString(R.string.status_engine_error, CactusEngine.nativeLastError())
        }
    }

    @SuppressLint("ApplySharedPref")
    private fun extractModel(alreadyExtracted: Boolean): File {
        val out = File(filesDir, "whistle.cact")
        if (alreadyExtracted && out.exists() && out.length() > 0L) return out
        assets.open("whistle.cact").use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_MODEL_READY, true).commit()
        return out
    }

    private fun toggleRecording() {
        if (recordingJob?.isActive == true) {
            stopRequested.set(true)
            return
        }
        if (!engineReady) {
            Toast.makeText(this, R.string.toast_not_ready, Toast.LENGTH_SHORT).show()
            return
        }
        if (!micPermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        startRecording()
    }

    private fun startRecording() {
        if (!engineReady) {
            Toast.makeText(this, R.string.toast_not_ready, Toast.LENGTH_SHORT).show()
            return
        }
        stopRequested.set(false)
        waveform.reset()
        waveform.visibility = View.VISIBLE
        recordingStartMs = SystemClock.elapsedRealtime()
        statusText.setText(R.string.status_listening)
        micButton.setImageResource(R.drawable.ic_stop)
        VoiceRecorderWidgetProvider.updateRecording(this, true)
        recordingJob = scope.launch {
            val samples = recordSamples { stopRequested.get() }
            waveform.visibility = View.GONE
            micButton.setImageResource(R.drawable.ic_mic)
            VoiceRecorderWidgetProvider.updateRecording(this@MainActivity, false)
            when {
                samples == null -> statusText.setText(R.string.status_mic_error)
                samples.isEmpty() -> statusText.setText(R.string.status_too_short)
                else -> transcribe(samples)
            }
        }
    }

    /** Reads 16 kHz mono PCM until stop is requested or the limit is reached, feeding the level meter. */
    private suspend fun recordSamples(shouldStop: () -> Boolean): FloatArray? =
        withContext(Dispatchers.IO) {
            val minBuffer = AudioRecord.getMinBufferSize(
                SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuffer <= 0) return@withContext null
            val buffer = ShortArray(minBuffer.coerceAtLeast(READ_CHUNK))
            val record = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuffer * 2
                )
            } catch (e: Exception) {
                return@withContext null
            }
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                return@withContext null
            }
            val collected = ArrayList<Float>(SAMPLE_RATE * 30)
            try {
                record.startRecording()
                while (collected.size < SAMPLE_RATE * MAX_RECORD_SECONDS) {
                    if (shouldStop()) break
                    val read = record.read(buffer, 0, buffer.size)
                    if (read <= 0) continue
                    var sum = 0.0
                    for (i in 0 until read) {
                        val v = buffer[i] / 32768.0f
                        collected.add(v)
                        sum += v.toDouble() * v
                    }
                    val rms = sqrt(sum / read).toFloat()
                    postLevel(rms)
                }
            } finally {
                try {
                    record.stop()
                } catch (_: IllegalStateException) {
                }
                record.release()
            }
            if (collected.size < SAMPLE_RATE / 2) FloatArray(0) else collected.toFloatArray()
        }

    private fun postLevel(rms: Float) {
        scope.launch(Dispatchers.Main) {
            if (isDestroyed || isFinishing) return@launch
            val level = (rms * 6f).coerceIn(0f, 1f)
            waveform.addLevel(level)
            val seconds = (SystemClock.elapsedRealtime() - recordingStartMs) / 1000
            statusText.text = getString(R.string.status_recording, seconds)
        }
    }

    private suspend fun transcribe(samples: FloatArray) {
        statusText.setText(R.string.status_transcribing)
        val json = withContext(Dispatchers.IO) {
            CactusEngine.nativeTranscribe(samples, null, null)
        }
        if (json == null) {
            statusText.text = getString(R.string.status_engine_error, CactusEngine.nativeLastError())
            return
        }
        val parsed = try {
            JSONObject(json)
        } catch (e: Exception) {
            null
        }
        val text = parsed?.optString("text", "")?.trim().orEmpty()
        val language = parsed?.optString("language", "")?.takeIf { it.isNotBlank() }
        if (text.isEmpty()) {
            statusText.setText(R.string.status_no_speech)
            return
        }
        val copyOn = Prefs.copyEnabled(this)
        val journalOn = Prefs.journalEnabled(this)
        var copied = false
        var saved = false
        if (copyOn) {
            copyToClipboard(text)
            copied = true
        }
        if (journalOn) {
            store.add(text, language)
            adapter.submitList(store.all())
            list.scrollToPosition(0)
            saved = true
        }
        lastResultText.text = text
        lastResultCard.visibility = View.VISIBLE
        statusText.setText(
            when {
                copied && saved -> R.string.status_saved
                copied -> R.string.status_copied_only
                saved -> R.string.status_saved_only
                else -> R.string.status_transcribed
            }
        )
        if (copied) Toast.makeText(this, R.string.toast_copied, Toast.LENGTH_SHORT).show()
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), text))
    }

    private fun shareText(text: String) {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(intent, getString(R.string.share_title)))
    }

    private fun exportJournal() {
        val entries = store.all()
        if (entries.isEmpty()) {
            Toast.makeText(this, R.string.toast_empty_journal, Toast.LENGTH_SHORT).show()
            return
        }
        val dir = File(filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "voice-journal.txt")
        file.writeText(store.exportText())
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(intent, getString(R.string.export_title)))
    }

    override fun onDestroy() {
        stopRequested.set(true)
        scope.cancel()
        super.onDestroy()
    }
}
