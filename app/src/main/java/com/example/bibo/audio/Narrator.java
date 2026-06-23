package com.example.bibo.audio;

import android.content.Context;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import androidx.annotation.NonNull;

import java.util.Locale;

/**
 * Speaks narration out loud using the device's built-in Text-To-Speech engine
 * (Google TTS on most phones/emulators). This is what gives Bibo and Uncle a
 * real spoken voice at runtime — no pre-recorded files or setup needed.
 *
 * <p>Character "voices" are simulated with pitch. Pitches are kept close to
 * natural (roughly 0.9–1.2) on purpose: pushing pitch too high makes the engine
 * sound robotic and "crackly", so we stay in a clean range.
 *
 * <p>To stop background music fighting the voice (which can crackle on small
 * speakers), call {@link #attachDucking}: the music is dipped to a low volume
 * whenever a line is spoken and restored when it finishes.
 *
 * <p>TTS initialises asynchronously, so a line requested before the engine is
 * ready is stored and spoken on init. Everything is null-safe: with no TTS
 * engine the app simply stays silent (the speech bubbles remain), never crashing.
 */
public final class Narrator implements TextToSpeech.OnInitListener {

    private final TextToSpeech tts;
    private boolean ready = false;

    private String pendingText;
    private float pendingPitch = 1f;
    private float pendingRate = 1f;

    // One-shot callback fired when the current line finishes (used for auto-advance).
    private Runnable onLineDone;

    // Optional music ducking.
    private AudioHelper duckAudio;
    private float duckNormal = 0.5f;
    private float duckLow = 0.06f;
    private final Handler main = new Handler(Looper.getMainLooper());

    public Narrator(@NonNull Context context) {
        tts = new TextToSpeech(context.getApplicationContext(), this);
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            ready = true;
            try {
                tts.setLanguage(Locale.US);
            } catch (Exception ignored) { }
            installDuckingListener();
            if (pendingText != null) {
                String t = pendingText;
                pendingText = null;
                speak(t, pendingPitch, pendingRate);
            }
        }
    }

    /**
     * Dip {@code audio}'s music to {@code low} while speaking, restoring it to
     * {@code normal} afterward. Call once after creating the Narrator.
     */
    public void attachDucking(AudioHelper audio, float normal, float low) {
        this.duckAudio = audio;
        this.duckNormal = normal;
        this.duckLow = low;
        installDuckingListener();
    }

    private void installDuckingListener() {
        if (tts == null || !ready) return;
        try {
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { duckMusic(); }
                @Override public void onDone(String id) { restoreMusic(); fireLineDone(); }
                @Override public void onError(String id) { restoreMusic(); fireLineDone(); }
            });
        } catch (Exception ignored) { }
    }

    /** Bibo: bright child-ish voice (kept in a clean, non-crackly range). */
    public void speakBibo(String text) {
        speak(text, 1.12f, 0.92f);
    }

    /** Uncle: warm, clearly male voice — pitch pushed well below default to avoid sounding feminine. */
    public void speakUncle(String text) {
        speak(text, 0.72f, 0.88f);
    }

    /** A talking plant part: gently playful mid voice. */
    public void speakPart(String text) {
        speak(text, 1.10f, 0.98f);
    }

    /**
     * Speak Bibo's line and run {@code onDone} once it finishes (one-shot).
     * If the TTS engine never reports completion, the caller should also keep a
     * fallback timer.
     */
    public void speakBiboThen(String text, Runnable onDone) {
        this.onLineDone = onDone;
        speakBibo(text);
    }

    /**
     * Speak Uncle's line and run {@code onDone} once it finishes (one-shot).
     * If the TTS engine never reports completion, the caller should keep a
     * fallback timer as a safety net.
     */
    public void speakUncleThen(String text, Runnable onDone) {
        this.onLineDone = onDone;
        speakUncle(text);
    }

    /**
     * Convenience overload: speak Uncle's line; the extra View parameter is
     * accepted for call-site compatibility but is otherwise unused here.
     */
    public void speakUncle(String text, android.view.View attachedView) {
        speakUncle(text);
    }

    private void fireLineDone() {
        Runnable r = onLineDone;
        onLineDone = null;
        if (r != null) main.post(r);
    }

    /** Speak a line with explicit pitch/rate, replacing anything currently speaking. */
    public void speak(String text, float pitch, float rate) {
        if (text == null) return;
        if (!ready) {
            pendingText = text;
            pendingPitch = pitch;
            pendingRate = rate;
            return;
        }
        try {
            tts.setPitch(pitch);
            tts.setSpeechRate(rate);
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, speakParams(), "bibo_vo");
        } catch (Exception ignored) { }
    }

    /** Route TTS through the media stream at full voice volume, so the volume
     *  rocker controls it and it stays clearly audible over the music. */
    private Bundle speakParams() {
        Bundle b = new Bundle();
        b.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC);
        b.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.85f);
        return b;
    }

    /**
     * Speak several lines back-to-back in the plant-part voice. Best-effort:
     * if the engine isn't ready yet it simply does nothing.
     */
    public void speakSequence(String[] lines) {
        if (lines == null || tts == null || !ready) return;
        try {
            tts.setPitch(1.10f);
            tts.setSpeechRate(0.98f);
            for (int i = 0; i < lines.length; i++) {
                int mode = (i == 0) ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD;
                tts.speak(lines[i], mode, speakParams(), "seq" + i);
            }
        } catch (Exception ignored) { }
    }

    /** Stop any current speech (e.g. when leaving a page). Restores music volume. */
    public void stop() {
        try {
            if (tts != null) tts.stop();
        } catch (Exception ignored) { }
        restoreMusic();
    }

    /** Release the engine. Call from onDestroy/onDestroyView. */
    public void shutdown() {
        try {
            if (tts != null) {
                tts.stop();
                tts.shutdown();
            }
        } catch (Exception ignored) { }
        duckAudio = null;
    }

    private void duckMusic() {
        if (duckAudio == null) return;
        main.post(() -> {
            if (duckAudio != null) duckAudio.setLoopVolume(duckLow);
        });
    }

    private void restoreMusic() {
        if (duckAudio == null) return;
        main.post(() -> {
            if (duckAudio != null) duckAudio.setLoopVolume(duckNormal);
        });
    }
}
