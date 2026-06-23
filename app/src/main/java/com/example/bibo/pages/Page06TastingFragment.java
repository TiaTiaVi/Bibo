package com.example.bibo.pages;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.bibo.PageHost;
import com.example.bibo.R;
import com.example.bibo.audio.AudioHelper;
import com.example.bibo.audio.Narrator;
import com.example.bibo.state.AppState;

/**
 * Page 6 — Tomato Tasting.
 *
 * <p>Close-up of Bibo's face with a 3-frame "bite" sequence (whole tomato →
 * bitten tomato → juice splash). Bibo says his excited line; when the spoken
 * line finishes we wait 1s and auto-advance to Page 7. A safety timer covers
 * the case where TTS never reports completion, and tapping anywhere skips ahead.
 */
public class Page06TastingFragment extends Fragment {

    private static final long FRAME_MS = 550;
    private static final long AFTER_VO_MS = 1000;
    private static final long FALLBACK_MS = 8000;   // in case TTS never completes

    private PageHost host;
    private AudioHelper audio;
    private Narrator narrator;
    private boolean advanced = false;
    private View rootView;
    private ImageView tomato, juice;
    private ImageView face, sparkle1, sparkle2;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (context instanceof PageHost) host = (PageHost) context;
        else throw new IllegalStateException("Host must implement PageHost: " + context);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_page06_tasting, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AppState.get().currentPageIndex = 6;
        rootView = view;
        audio    = new AudioHelper(requireContext());
        narrator = new Narrator(requireContext());
        narrator.attachDucking(audio, 0.22f, 0.04f);

        tomato   = view.findViewById(R.id.img_tomato);
        juice    = view.findViewById(R.id.img_juice);
        face     = view.findViewById(R.id.img_face);
        sparkle1 = view.findViewById(R.id.img_yum_sparkle);
        sparkle2 = view.findViewById(R.id.img_yum_sparkle2);

        // tap anywhere to skip ahead
        view.setOnClickListener(v -> advance());

        // 3-frame bite animation
        playBiteSequence(view);

        // safety fallback so we never get stuck if TTS is unavailable
        view.postDelayed(this::advance, FALLBACK_MS);
    }

    private void playBiteSequence(@NonNull View view) {
        // frame 1: whole tomato (already set in layout)
        view.postDelayed(() -> {                          // frame 2: bitten
            if (tomato != null) {
                tomato.setImageResource(R.drawable.tomato_bitten);
                tomato.animate().rotationBy(-8f).setDuration(150).start();
            }
        }, FRAME_MS);
        view.postDelayed(() -> {                          // frame 3: juice splash
            if (juice != null) {
                juice.setVisibility(View.VISIBLE);
                juice.setScaleX(0.3f); juice.setScaleY(0.3f); juice.setAlpha(0f);
                juice.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(280)
                        .setInterpolator(new OvershootInterpolator()).start();
            }
            // Expressive face: happy squash-and-stretch "yum" wiggle.
            if (face != null) {
                face.animate().scaleX(1.12f).scaleY(0.92f).setDuration(140)
                        .withEndAction(() -> face.animate().scaleX(1f).scaleY(1f)
                                .setDuration(220).setInterpolator(new OvershootInterpolator(2f)).start())
                        .start();
            }
            popSparkle(sparkle1, 0);
            popSparkle(sparkle2, 120);
        }, FRAME_MS * 2);
    }

    private void popSparkle(@Nullable ImageView v, long delayMs) {
        if (v == null) return;
        v.setVisibility(View.VISIBLE);
        v.setAlpha(0f);
        v.setScaleX(0.3f); v.setScaleY(0.3f);
        v.setRotation(0f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).rotation(30f)
                .setStartDelay(delayMs).setDuration(260)
                .setInterpolator(new OvershootInterpolator(2.5f))
                .withEndAction(() -> v.animate().alpha(0f).setStartDelay(260).setDuration(300).start())
                .start();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (audio != null) audio.playLoop(R.raw.bgm_farm_ambient, 0.22f);
        // Speak Bibo's excited line; when it finishes, wait 1s then advance.
        if (narrator != null) {
            narrator.speakBiboThen(getString(R.string.page6_line), () -> {
                if (rootView != null) rootView.postDelayed(this::advance, AFTER_VO_MS);
            });
        }
    }

    private void advance() {
        if (advanced || !isAdded()) return;
        advanced = true;
        if (narrator != null) narrator.stop();
        host.goToPage(7);
    }

    @Override
    public void onPause() {
        super.onPause();
        if (audio    != null) audio.release();
        if (narrator != null) narrator.stop();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (audio    != null) { audio.release();    audio    = null; }
        if (narrator != null) { narrator.shutdown(); narrator = null; }
        rootView = null;
        tomato = null; juice = null; face = null; sparkle1 = null; sparkle2 = null;
    }
}
