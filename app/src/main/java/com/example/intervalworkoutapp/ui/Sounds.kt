package com.example.intervalworkoutapp.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.VibrationEffect
import android.os.VibratorManager
import com.example.intervalworkoutapp.R

/**
 * Every cue the app plays, mapped to its file in res/raw and to the buzz that stands in for it
 * while the phone is on silent or vibrate.
 */
enum class Cue(val res: Int, val buzz: LongArray, val strength: IntArray) {
    /** A tap on anything tappable. */
    CLICK(R.raw.button_click, longArrayOf(0, 10), intArrayOf(0, 60)),

    /** An "are you sure?" prompt appearing. */
    PROMPT(R.raw.popup_prompts, longArrayOf(0, 12, 70, 12), intArrayOf(0, 120, 0, 120)),

    /** The editor's + opening the step types: four quick taps in a row. */
    ADD_STEP(
        R.raw.add_edit_screen,
        longArrayOf(0, 12, 45, 12, 45, 12, 45, 12),
        intArrayOf(0, 110, 0, 110, 0, 110, 0, 110)
    ),

    /** The home + starting a new workout. */
    NEW_WORKOUT(R.raw.add_workout, longArrayOf(0, 10, 50, 22), intArrayOf(0, 90, 0, 150)),

    /** Saving a workout from the editor. */
    SAVE_WORKOUT(R.raw.save_workout, longArrayOf(0, 14, 45, 14), intArrayOf(0, 110, 0, 110)),

    /** Leaving a running workout through the close prompt. */
    CLOSE_WORKOUT(R.raw.close_workout, longArrayOf(0, 60), intArrayOf(0, 160)),

    /** Confirming a red-button prompt: Discard in the editor, Delete on the home list. */
    CONFIRM_DESTRUCTIVE(R.raw.confirm_destructive, longArrayOf(0, 35), intArrayOf(0, 210)),

    /** The timer moving on to the next step. */
    STEP_DONE(R.raw.step_completed, longArrayOf(0, 15), intArrayOf(0, 130)),

    /** The workout finishing. */
    WORKOUT_DONE(
        R.raw.workout_complete,
        longArrayOf(0, 25, 90, 25, 90, 25),
        intArrayOf(0, 180, 0, 180, 0, 220)
    )
}

/**
 * Short cues on one preloaded pool, shared by every screen. They play on the media stream, so the
 * volume keys set how loud they are. While the phone is on silent or vibrate the sound is skipped
 * and the cue's own buzz plays instead, so a cue never overrides the phone's sound settings.
 */
object Sounds {

    private const val MAX_STREAMS = 4
    private const val VOLUME = 1f

    private var pool: SoundPool? = null
    private val soundIds = IntArray(Cue.entries.size)

    /** Starts decoding the cues; called as each screen opens so the first tap is not silent. */
    fun warm(context: Context) {
        val pool = ensure() ?: return
        val app = context.applicationContext
        for (cue in Cue.entries) {
            if (soundIds[cue.ordinal] == 0) {
                soundIds[cue.ordinal] = pool.load(app, cue.res, 1)
            }
        }
    }

    fun play(context: Context, cue: Cue) {
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio != null && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            buzz(context, cue)
            return
        }
        warm(context)
        val pool = pool ?: return
        val id = soundIds[cue.ordinal]
        if (id != 0) pool.play(id, VOLUME, VOLUME, 1, 0, 1f)
    }

    /** The cue's own buzz, used in place of its sound while the phone is muted. */
    private fun buzz(context: Context, cue: Cue) {
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            ?: return
        if (!vibrator.hasVibrator()) return
        vibrator.vibrate(VibrationEffect.createWaveform(cue.buzz, cue.strength, -1))
    }

    private fun ensure(): SoundPool? {
        pool?.let { return it }
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val created = SoundPool.Builder()
            .setMaxStreams(MAX_STREAMS)
            .setAudioAttributes(attributes)
            .build()
        pool = created
        return created
    }
}
