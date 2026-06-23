package com.example.bibo.audio;

import android.content.Context;
import android.media.MediaPlayer;

import androidx.annotation.RawRes;

/**
 * Thin wrapper around {@link MediaPlayer} for the app's two audio roles:
 * a looping background track (music or ambience) and a one-shot voice-over.
 *
 * <p>Each instance owns at most one looping player and one voice player, and
 * cleans them up on {@link #release()}. Fragments create one of these and call
 * release() from onDestroyView so audio never leaks across screens.
 *
 * <p>Placeholder audio in res/raw is currently silent; swap the .wav files for
 * real .mp3s (same base name) and this code needs no changes.
 */
public final class AudioHelper {

    private final Context appContext;
    private MediaPlayer loopPlayer;
    private MediaPlayer voicePlayer;
    private float loopVolume = 1f;

    public AudioHelper(Context context) {
        // Use application context so we don't hold an Activity reference.
        this.appContext = context.getApplicationContext();
    }

    /** Start (or restart) a looping background track. */
    public void playLoop(@RawRes int resId) {
        stopLoop();
        try {
            loopPlayer = MediaPlayer.create(appContext, resId);
            if (loopPlayer != null) {
                loopPlayer.setLooping(true);
                loopPlayer.start();
            }
        } catch (Exception e) {
            loopPlayer = null;
        }
    }

    /**
     * Start a looping track at a set volume (0f..1f). Use a low value (e.g. 0.3)
     * for background music so spoken narration stays clearly audible over it.
     */
    public void playLoop(@RawRes int resId, float volume) {
        stopLoop();
        loopVolume = Math.max(0f, Math.min(1f, volume));
        try {
            loopPlayer = MediaPlayer.create(appContext, resId);
            if (loopPlayer != null) {
                loopPlayer.setLooping(true);
                loopPlayer.setVolume(loopVolume, loopVolume);
                loopPlayer.start();
            }
        } catch (Exception e) {
            // Never let a missing/locked audio device crash the screen — just stay quiet.
            loopPlayer = null;
        }
    }

    /**
     * Live-adjust the looping track's volume (used to "duck" music quieter while
     * narration is speaking, then bring it back). Safe to call anytime.
     */
    public void setLoopVolume(float volume) {
        loopVolume = volume;
        if (loopPlayer != null) {
            try { loopPlayer.setVolume(volume, volume); } catch (IllegalStateException ignored) { }
        }
    }

    /** The volume the loop plays at when not ducked. */
    public float getLoopVolume() {
        return loopVolume;
    }

    /** Pause the looping track (e.g. while narration speaks, to avoid audio stutter). */
    public void pauseLoop() {
        if (loopPlayer != null) {
            try { if (loopPlayer.isPlaying()) loopPlayer.pause(); } catch (IllegalStateException ignored) { }
        }
    }

    /** Resume the looping track after a pause. */
    public void resumeLoop() {
        if (loopPlayer != null) {
            try { loopPlayer.start(); } catch (IllegalStateException ignored) { }
        }
    }

    /** Play a one-shot voice-over line. A new VO interrupts any previous one. */
    public void playVoice(@RawRes int resId) {
        stopVoice();
        try {
            voicePlayer = MediaPlayer.create(appContext, resId);
            if (voicePlayer != null) {
                voicePlayer.setOnCompletionListener(mp -> {
                    mp.release();
                    if (voicePlayer == mp) voicePlayer = null;
                });
                voicePlayer.start();
            }
        } catch (Exception e) {
            voicePlayer = null;
        }
    }

    public void stopLoop() {
        if (loopPlayer != null) {
            try { loopPlayer.stop(); } catch (IllegalStateException ignored) { }
            loopPlayer.release();
            loopPlayer = null;
        }
    }

    public void stopVoice() {
        if (voicePlayer != null) {
            try { voicePlayer.stop(); } catch (IllegalStateException ignored) { }
            voicePlayer.release();
            voicePlayer = null;
        }
    }

    /** Release everything. Safe to call multiple times. */
    public void release() {
        stopLoop();
        stopVoice();
    }
}
