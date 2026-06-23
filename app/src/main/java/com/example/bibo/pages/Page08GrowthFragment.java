package com.example.bibo.pages;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.VideoView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;

import com.example.bibo.PageHost;
import com.example.bibo.R;
import com.example.bibo.audio.AudioHelper;
import com.example.bibo.audio.Narrator;
import com.example.bibo.state.AppState;

/**
 * Page 8: Bibo's dream — video demo then repeatable life-cycle wheel.
 *
 * <p>Phase 1: {@code video_growth.mp4} plays once from res/raw (tap Skip to jump ahead).
 * Phase 2: An interactive circular wheel of 5 stage cards is revealed. Tap any
 * card or press "Grow" to advance through seed → germination → young plant →
 * flowers → fruit. Each stage shows its needs as icon chips below the wheel.
 *
 * <p>The "Next" button is locked until the child has progressed through the
 * full cycle at least once in order (seed → … → fruit) — either via Grow or
 * by tapping the stages in sequence. After that, "Grow Again" loops freely and
 * Next becomes visible.
 */
public class Page08GrowthFragment extends Fragment {

    private static final int[] STAGE_LABEL = {
            R.string.page8_stage_seed, R.string.page8_stage_germination,
            R.string.page8_stage_seedling, R.string.page8_stage_flowering,
            R.string.page8_stage_fruit
    };
    private static final int[] STAGE_VO = {
            R.string.vo_stage_seed, R.string.vo_stage_germination,
            R.string.vo_stage_seedling, R.string.vo_stage_flowering,
            R.string.vo_stage_fruit
    };
    private static final int FRUIT = 4;

    private PageHost host;
    private AudioHelper audio;
    private Narrator narrator;

    private final View[] nodes = new View[5];
    private TextView caption, centerLabel, stageLine, needsLine;
    private ImageView needWater, needAir, needWarm, needSun, needNutrients;
    private MaterialButton btnGrow, btnNext;
    private View videoOverlay;
    private VideoView videoView;

    private int index = 0;
    private int highestOrderedStage = 0;
    private boolean nextUnlocked, navigated, videoDone, wheelStarted;
    private ObjectAnimator growPulse;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        if (context instanceof PageHost) {
            host = (PageHost) context;
        } else {
            throw new IllegalStateException("Host must implement PageHost: " + context);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_page08_growth, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AppState.get().currentPageIndex = 8;
        AppState.get().growthStageIndex = 0;
        AppState.get().hasCycledOnce = false;

        audio = new AudioHelper(requireContext());
        narrator = new Narrator(requireContext());
        narrator.attachDucking(audio, 0.22f, 0.04f);

        // Fade in from the sleep-transition on Page 7.
        view.setAlpha(0f);
        view.animate().alpha(1f).setDuration(620).start();

        nodes[0] = view.findViewById(R.id.node0);
        nodes[1] = view.findViewById(R.id.node1);
        nodes[2] = view.findViewById(R.id.node2);
        nodes[3] = view.findViewById(R.id.node3);
        nodes[4] = view.findViewById(R.id.node4);
        caption      = view.findViewById(R.id.tv_caption8);
        centerLabel  = view.findViewById(R.id.tv_center);
        stageLine    = view.findViewById(R.id.tv_stage);
        needsLine    = view.findViewById(R.id.tv_needs_line);
        needWater    = view.findViewById(R.id.need_water_icon);
        needAir      = view.findViewById(R.id.need_air_icon);
        needWarm     = view.findViewById(R.id.need_warm_icon);
        needSun      = view.findViewById(R.id.need_sun_icon);
        needNutrients= view.findViewById(R.id.need_nutrients_icon);
        btnGrow      = view.findViewById(R.id.btn_grow);
        btnNext      = view.findViewById(R.id.btn_next8);
        videoOverlay = view.findViewById(R.id.video_overlay);
        videoView    = view.findViewById(R.id.video_view8);

        for (int i = 0; i < nodes.length; i++) {
            final int stage = i;
            nodes[i].setOnClickListener(v -> chooseStage(stage, true));
        }

        chooseStage(0, false);
        btnGrow.setOnClickListener(v -> growNext());
        btnNext.setOnClickListener(v -> {
            if (navigated) return;
            navigated = true;
            if (narrator != null) narrator.stop();
            host.goToPage(9);
        });
        view.findViewById(R.id.btn_skip_video).setOnClickListener(v -> endVideo());

        startGrowPulse();
        playIntroVideo();
    }

    // ── Phase 1: video ──────────────────────────────────────────────

    private void playIntroVideo() {
        int resId = getResources().getIdentifier("video_growth", "raw", requireContext().getPackageName());
        if (resId == 0 || videoView == null) {
            endVideo();
            return;
        }
        try {
            Uri uri = Uri.parse("android.resource://" + requireContext().getPackageName() + "/" + resId);
            videoView.setVideoURI(uri);
            videoView.setOnPreparedListener(mp -> {
                mp.setLooping(false);
                try { videoView.start(); } catch (Exception ignored) { }
            });
            videoView.setOnCompletionListener(mp -> endVideo());
            videoView.setOnErrorListener((mp, what, extra) -> { endVideo(); return true; });
        } catch (Exception ignored) {
            endVideo();
        }
    }

    private void endVideo() {
        if (videoDone) return;
        videoDone = true;
        if (videoView != null) {
            try { videoView.stopPlayback(); } catch (Exception ignored) { }
        }
        if (videoOverlay != null) {
            videoOverlay.animate().alpha(0f).setDuration(420)
                    .withEndAction(() -> {
                        if (videoOverlay != null) videoOverlay.setVisibility(View.GONE);
                    }).start();
        }
        startWheel();
    }

    private void startWheel() {
        if (wheelStarted) return;
        wheelStarted = true;
        if (audio != null) audio.playLoop(R.raw.bgm_learn, 0.22f);
        // Show the needs line now that the wheel is active.
        if (needsLine != null) needsLine.setVisibility(View.VISIBLE);
        if (narrator != null && caption != null) {
            narrator.speakUncle(getString(R.string.page8_intro), caption);
        }
    }

    // ── Phase 2: circular wheel ──────────────────────────────────────

    /** Advance one step forward around the cycle (wrap seed→fruit→seed). */
    private void growNext() {
        boolean wrappedToSeed = (index == FRUIT);
        int next = (index + 1) % nodes.length;
        chooseStage(next, false);
        countOrderedProgress(next);
        if (wrappedToSeed) {
            // Completed a loop — announce the cycle and reset progress counter.
            stageLine.setText(getString(R.string.vo_stage_cycle));
            if (narrator != null) narrator.speakUncle(getString(R.string.vo_stage_cycle), stageLine);
        } else {
            if (narrator != null) narrator.speakUncle(getString(STAGE_VO[index]), stageLine);
        }
        if (audio != null) audio.playVoice(R.raw.sfx_correct_drop);
    }

    /** Tap a node directly to jump to that stage. */
    private void chooseStage(int stage, boolean speak) {
        index = stage;
        AppState.get().growthStageIndex = stage;
        centerLabel.setText(getString(STAGE_LABEL[stage]));
        stageLine.setText(getString(STAGE_VO[stage]));
        updateNeedsForStage(stage);
        highlight();
        if (speak && narrator != null) narrator.speakUncle(getString(STAGE_VO[stage]), stageLine);
        if (speak) countOrderedProgress(stage);
    }

    /**
     * Track whether the child has advanced through all stages in order.
     * Tapping backwards (e.g. fruit → seed) doesn't reset progress — we only
     * increment when the child moves forward by one, so they must use Grow (or
     * tap in sequence) to complete a cycle.
     */
    private void countOrderedProgress(int stage) {
        if (nextUnlocked) return;
        if (stage == highestOrderedStage + 1) {
            highestOrderedStage = stage;
        }
        if (highestOrderedStage >= FRUIT) {
            unlockNext();
        }
    }

    /** Called once: the child has gone through the whole cycle in order. */
    private void unlockNext() {
        if (nextUnlocked) return;
        nextUnlocked = true;
        if (growPulse != null) growPulse.cancel();
        if (btnGrow != null) {
            btnGrow.setText(R.string.page8_grow_again_btn);
            btnGrow.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(180).start();
        }
        // Short celebration line, then reveal the Next button.
        if (stageLine != null) {
            stageLine.postDelayed(() -> {
                if (!isAdded() || stageLine == null) return;
                stageLine.setText(getString(R.string.page8_new_life_seed));
                if (narrator != null) narrator.speakUncle(getString(R.string.page8_new_life_seed), stageLine);
            }, 1500);
            stageLine.postDelayed(() -> {
                if (!isAdded() || btnNext == null) return;
                btnNext.setVisibility(View.VISIBLE);
                btnNext.setScaleX(0.6f);
                btnNext.setScaleY(0.6f);
                btnNext.animate().scaleX(1f).scaleY(1f).setDuration(320)
                        .setInterpolator(new OvershootInterpolator(3f)).start();
            }, 2600);
        }
        AppState.get().hasCycledOnce = true;
    }

    private void updateNeedsForStage(int stage) {
        if (needsLine == null) return;
        boolean seedPhase = stage <= 1;   // seed & germination need water+air+warmth
        needsLine.setText(getString(seedPhase ? R.string.page8_seed_need_line : R.string.page8_plant_need_line));
        if (needWater != null) needWater.setVisibility(View.VISIBLE);
        if (needAir   != null) needAir.setVisibility(View.VISIBLE);
        if (needWarm  != null) needWarm.setVisibility(seedPhase ? View.VISIBLE : View.GONE);
        if (needSun   != null) needSun.setVisibility(seedPhase ? View.GONE : View.VISIBLE);
        if (needNutrients != null) needNutrients.setVisibility(seedPhase ? View.GONE : View.VISIBLE);

        // Small bounce on visible icons.
        for (View icon : new View[]{needWater, needAir, needWarm, needSun, needNutrients}) {
            if (icon == null || icon.getVisibility() != View.VISIBLE) continue;
            icon.setScaleX(0.86f);
            icon.setScaleY(0.86f);
            icon.animate().scaleX(1f).scaleY(1f).setDuration(220)
                    .setInterpolator(new OvershootInterpolator(2f)).start();
        }
    }

    private void highlight() {
        for (int i = 0; i < nodes.length; i++) {
            boolean on = i == index;
            nodes[i].setBackgroundResource(on ? R.drawable.ui_stage_card_active : R.drawable.ui_stage_card);
            nodes[i].animate()
                    .alpha(on ? 1f : 0.55f)
                    .scaleX(on ? 1.18f : 0.95f)
                    .scaleY(on ? 1.18f : 0.95f)
                    .setDuration(280)
                    .setInterpolator(new OvershootInterpolator(2f))
                    .start();
        }
    }

    private void startGrowPulse() {
        if (btnGrow == null) return;
        if (growPulse != null) growPulse.cancel();
        growPulse = ObjectAnimator.ofPropertyValuesHolder(btnGrow,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.07f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.07f));
        growPulse.setDuration(720);
        growPulse.setRepeatCount(ObjectAnimator.INFINITE);
        growPulse.setRepeatMode(ObjectAnimator.REVERSE);
        growPulse.start();
    }

    // ── Lifecycle ────────────────────────────────────────────────────

    @Override
    public void onResume() {
        super.onResume();
        if (videoDone) {
            if (audio != null) audio.playLoop(R.raw.bgm_learn, 0.22f);
        } else if (videoView != null && videoOverlay != null
                && videoOverlay.getVisibility() == View.VISIBLE) {
            try { videoView.start(); } catch (Exception ignored) { }
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (videoView != null) {
            try { if (videoView.isPlaying()) videoView.pause(); } catch (Exception ignored) { }
        }
        if (audio != null) audio.release();
        if (narrator != null) narrator.stop();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (growPulse != null) { growPulse.cancel(); growPulse = null; }
        if (audio != null) { audio.release(); audio = null; }
        if (narrator != null) { narrator.shutdown(); narrator = null; }
        if (videoView != null) {
            try { videoView.stopPlayback(); } catch (Exception ignored) { }
            videoView = null;
        }
        videoOverlay = null;
        for (int i = 0; i < nodes.length; i++) nodes[i] = null;
        caption = null; centerLabel = null; stageLine = null; needsLine = null;
        needWater = null; needAir = null; needWarm = null; needSun = null; needNutrients = null;
        btnGrow = null; btnNext = null;
    }
}
