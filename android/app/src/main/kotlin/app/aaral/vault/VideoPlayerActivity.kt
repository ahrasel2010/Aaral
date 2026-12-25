package app.aaral.vault

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.MediaController
import android.widget.TextView
import android.widget.VideoView
import java.io.File

/**
 * In-vault video/audio player. Plays the app-private decrypted temp file
 * prepared by MainActivity (chunked decryption, never shared storage).
 * FLAG_SECURE is on unless the user turned screenshot blocking off in
 * the real vault (MainActivity passes the decision in; the decoy
 * vault always blocks). The temp
 * file is deleted when this screen closes; MainActivity also deletes it
 * on vault lock and app start.
 *
 * Leaving the player: the ✕ button (always visible, even when the
 * MediaController has hidden itself — tapping the video brings the
 * controls back) or the system back button. Both only finish this
 * activity and return to the grid; MainActivity keeps the Dart
 * auto-lock guard up for the whole playback (the playMedia channel
 * call completes only when this screen closes), so returning from
 * the player never locks the vault.
 */
class VideoPlayerActivity : Activity() {

    private var tempFile: File? = null
    private var videoView: VideoView? = null
    private var positionMs: Int = 0
    private var wasPlaying: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Default blocked; only an explicit extra from MainActivity
        // (user turned blocking off in the real vault) relaxes it.
        if (intent.getBooleanExtra(EXTRA_BLOCK_SCREENSHOTS, true)) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }
        val path = intent.getStringExtra(EXTRA_PATH)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Aaral"
        val isAudio = intent.getBooleanExtra(EXTRA_IS_AUDIO, false)
        if (path == null) {
            finishWithPlaybackError()
            return
        }
        tempFile = File(path)

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0B0F1A"))
        }
        val video = VideoView(this)
        videoView = video
        root.addView(
            video,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        )
        if (isAudio) {
            val label = TextView(this).apply {
                text = "🎵\n$title"
                setTextColor(Color.parseColor("#F2F4FA"))
                textSize = 18f
                gravity = Gravity.CENTER
            }
            root.addView(
                label,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER
                )
            )
        } else {
            val titleView = TextView(this).apply {
                text = title
                setTextColor(Color.parseColor("#F2F4FA"))
                textSize = 15f
                setPadding(dp(76), dp(20), dp(20), dp(16))
                maxLines = 1
            }
            root.addView(
                titleView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP
                )
            )
        }
        // Always-visible close button, top-left, above the video and
        // independent of the MediaController's show/hide cycle.
        val closeButton = TextView(this).apply {
            text = "\u2715"
            contentDescription = "Close player"
            setTextColor(Color.WHITE)
            textSize = 20f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#8A000000"))
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { finish() }
        }
        root.addView(
            closeButton,
            FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.START)
                .apply {
                    topMargin = dp(14)
                    leftMargin = dp(14)
                }
        )
        setContentView(root)

        val controller = MediaController(this)
        controller.setAnchorView(video)
        video.setMediaController(controller)
        video.setVideoURI(Uri.fromFile(tempFile))
        video.setOnPreparedListener { player ->
            if (positionMs > 0) video.seekTo(positionMs)
            if (wasPlaying) video.start()
            player.setOnVideoSizeChangedListener { _, _, _ -> }
        }
        video.setOnCompletionListener {
            // Keep the screen (and seek bar) so the user can replay.
            video.seekTo(0)
            video.pause()
        }
        video.setOnErrorListener { _, _, _ ->
            // Report the failure to MainActivity/Dart (v0.6.6) so
            // the UI says the file could not be played, instead of
            // the player just vanishing.
            finishWithPlaybackError()
            true
        }
        // Show controls briefly so play/pause/seek are discoverable.
        video.postDelayed({ controller.show(3000) }, 400)
    }

    override fun onPause() {
        super.onPause()
        videoView?.let {
            positionMs = it.currentPosition
            wasPlaying = it.isPlaying
            it.pause()
        }
    }

    override fun onResume() {
        super.onResume()
        videoView?.let {
            if (positionMs > 0) it.seekTo(positionMs)
            if (wasPlaying) it.start()
        }
    }

    override fun onDestroy() {
        videoView?.stopPlayback()
        // The decrypted temp copy must not outlive the player.
        tempFile?.delete()
        super.onDestroy()
    }

    private fun finishWithPlaybackError() {
        setResult(RESULT_OK,
            Intent().putExtra(EXTRA_PLAYBACK_ERROR, true))
        finish()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_PATH = "path"
        const val EXTRA_TITLE = "title"
        const val EXTRA_IS_AUDIO = "isAudio"
        const val EXTRA_BLOCK_SCREENSHOTS = "blockScreenshots"
        const val EXTRA_PLAYBACK_ERROR = "playbackError"
    }
}
