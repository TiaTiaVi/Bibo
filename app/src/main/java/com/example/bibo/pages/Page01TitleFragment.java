package com.example.bibo.pages;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.bibo.PageHost;
import com.example.bibo.R;
import com.example.bibo.audio.AudioHelper;
import com.example.bibo.audio.Narrator;
import com.example.bibo.state.AppState;

import java.util.ArrayList;
import java.util.List;

/**
 * Page 1 — Title Screen (advanced).
 *
 * <p>Animated, storybook-style intro: drifting clouds, a title and speech
 * bubble that pop in, Bibo breathing gently and waving when tapped, and a
 * pulsing "Go to Farm" button. Bibo's greeting is spoken aloud by the device
 * Text-To-Speech engine ({@link Narrator}) over quiet background music.
 */
public class Page01TitleFragment extends Fragment {

    private PageHost host;
    private AudioHelper audio;
    private Narrator narrator;
    private final List<ObjectAnimator> loops = new ArrayList<>();
    private float density = 1f;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (context instanceof PageHost) {
            host = (PageHost) context;
        } else {
            throw new IllegalStateException("Host activity must implement PageHost: " + context);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_page01_title, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AppState.get().currentPageIndex = 1;
        density = getResources().getDisplayMetrics().density;

        audio = new AudioHelper(requireContext());
        narrator = new Narrator(requireContext());
        narrator.attachDucking(audio, 0.30f, 0.06f);   // dip music while Bibo speaks

        final View title = view.findViewById(R.id.tv_title);
        final View bubble = view.findViewById(R.id.tv_bibo_bubble);
        final View mascot = view.findViewById(R.id.mascot_container);
        final Button goToFarm = view.findViewById(R.id.btn_go_to_farm);

        popIn(title, 0);
        popIn(bubble, 250);
        breathe(mascot);
        pulse(goToFarm);
        drift(view.findViewById(R.id.img_cloud1), 36f, 9000);
        drift(view.findViewById(R.id.img_cloud2), -28f, 11000);
        drift(view.findViewById(R.id.img_cloud3), 22f, 13500);

        // Tap Bibo for a friendly wave + hello.
        mascot.setOnClickListener(v -> {
            wave(mascot);
            if (narrator != null) narrator.speakBibo("Hi!");
        });

        goToFarm.setOnClickListener(v -> {
            if (audio != null) audio.release();
            if (narrator != null) narrator.stop();
            host.goToPage(2);
        });
    }

    /** Scale + fade entrance with a playful overshoot. */
    private void popIn(@NonNull View v, long delayMs) {
        v.setAlpha(0f);
        v.setScaleX(0.85f);
        v.setScaleY(0.85f);
        v.animate()
                .alpha(1f).scaleX(1f).scaleY(1f)
                .setStartDelay(delayMs)
                .setDuration(500)
                .setInterpolator(new OvershootInterpolator(2.2f))
                .start();
    }

    /** Subtle breathing: scale 1.0 <-> 1.05 every ~2s. */
    private void breathe(@NonNull View v) {
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1.0f, 1.05f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.0f, 1.05f));
        a.setDuration(1000);
        a.setRepeatCount(ObjectAnimator.INFINITE);
        a.setRepeatMode(ObjectAnimator.REVERSE);
        a.setInterpolator(new AccelerateDecelerateInterpolator());
        a.start();
        loops.add(a);
    }

    /** Gentle invite-to-tap pulse on the button. */
    private void pulse(@NonNull View v) {
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1.0f, 1.06f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.0f, 1.06f));
        a.setDuration(700);
        a.setStartDelay(800);
        a.setRepeatCount(ObjectAnimator.INFINITE);
        a.setRepeatMode(ObjectAnimator.REVERSE);
        a.setInterpolator(new AccelerateDecelerateInterpolator());
        a.start();
        loops.add(a);
    }

    /** Slow horizontal drift to give the sky life. Always starts from a known
     *  resting position so an interrupted animator can never leave the view
     *  visually frozen mid-cycle. */
    private void drift(@Nullable View v, float dxDp, long durationMs) {
        if (v == null) return;
        v.setTranslationX(0f);
        ObjectAnimator a = ObjectAnimator.ofFloat(v, View.TRANSLATION_X, 0f, dxDp * density);
        a.setDuration(durationMs);
        a.setRepeatCount(ObjectAnimator.INFINITE);
        a.setRepeatMode(ObjectAnimator.REVERSE);
        a.setInterpolator(new AccelerateDecelerateInterpolator());
        a.start();
        loops.add(a);
    }

    /** Quick happy wave wiggle (one-shot). */
    private void wave(@NonNull View v) {
        ObjectAnimator a = ObjectAnimator.ofFloat(v, View.ROTATION, 0f, -9f, 9f, -6f, 6f, 0f);
        a.setDuration(650);
        a.start();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (audio != null) audio.playLoop(R.raw.bgm_main_song, 0.30f);
        if (narrator != null) narrator.speakBibo(getString(R.string.page1_vo_bibo_intro));
    }

    @Override
    public void onPause() {
        super.onPause();
        if (audio != null) audio.release();
        if (narrator != null) narrator.stop();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (ObjectAnimator a : loops) a.cancel();
        loops.clear();
        if (audio != null) { audio.release(); audio = null; }
        if (narrator != null) { narrator.shutdown(); narrator = null; }
    }
}
