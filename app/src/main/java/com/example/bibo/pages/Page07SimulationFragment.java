package com.example.bibo.pages;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;

import com.example.bibo.PageHost;
import com.example.bibo.R;
import com.example.bibo.audio.AudioHelper;
import com.example.bibo.audio.Narrator;
import com.example.bibo.model.GrowthScorer;
import com.example.bibo.state.AppState;

import java.util.ArrayList;
import java.util.List;

/**
 * Page 7 — Plant a seed (planting + germination).
 *
 * <p>Teaches the three things a seed needs to germinate — <b>water, air and a
 * suitable temperature</b> — through play, and tracks them with three little
 * icons (💧 💨 🌡️) that light up as they are met:
 * <ul>
 *   <li>tap soil → seed → soil to cover (loose soil holds <b>air</b>)</li>
 *   <li>tap the watering can, then Done — the right amount of <b>water</b></li>
 *   <li>choose a warm, cozy spot — a suitable <b>temperature</b></li>
 * </ul>
 * Only then does the seed germinate into a tiny sprout (not a whole plant — that
 * is Bibo's dream on Page 8). The active item glows; there is no floating hand.
 * A soft dream-fade bridges into Page 8.
 */
public class Page07SimulationFragment extends Fragment {

    private static final int STEP_SOIL = 0, STEP_SEED = 1, STEP_COVER = 2, STEP_WATER = 3, STEP_TEMP = 4;
    private static final int TEMP_COLD = 0, TEMP_WARM = 1, TEMP_HOT = 2;
    private static final int WATER_PER_TAP = 2;
    private static final int WATER_MIN_OK = 4, WATER_MAX_OK = 8, WATER_MAX = 10;
    private static final long PLACE_MS = 280;

    private PageHost host;
    private AudioHelper audio;
    private Narrator narrator;
    private float density = 1f;

    private ViewGroup root, tools, tempRow;
    private ImageView pot, soil, seed, can;
    private TextView instruction, waterState;
    private View spotCold, spotWarm, spotHot, fade, tempTint;
    private ImageView dreamBibo;
    private View dreamZzz, dreamCloud, dreamStageRow;
    private MaterialButton btnDone, btnTryAgain, btnNext;
    private View outcomeRow;
    private final ImageView[] dots = new ImageView[4];

    private int step = STEP_SOIL;
    private int water = 0;
    private boolean watered, finished, transitioning, navigated;

    private ObjectAnimator cueAnim;
    private View cueTarget;
    private final List<ObjectAnimator> tempPulses = new ArrayList<>();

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
        return inflater.inflate(R.layout.fragment_page07_simulation, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AppState.get().currentPageIndex = 7;
        density = getResources().getDisplayMetrics().density;
        audio = new AudioHelper(requireContext());
        narrator = new Narrator(requireContext());
        narrator.attachDucking(audio, 0.20f, 0.04f);

        root = (ViewGroup) view.findViewById(R.id.page7_root);
        tools = (ViewGroup) view.findViewById(R.id.ll_tools);
        tempRow = (ViewGroup) view.findViewById(R.id.ll_temp);
        pot = view.findViewById(R.id.img_pot);
        soil = view.findViewById(R.id.img_soil);
        seed = view.findViewById(R.id.img_seed);
        can = view.findViewById(R.id.img_can);
        instruction = view.findViewById(R.id.tv_intro);
        waterState = view.findViewById(R.id.tv_water_state);
        spotCold = view.findViewById(R.id.spot_cold);
        spotWarm = view.findViewById(R.id.spot_warm);
        spotHot = view.findViewById(R.id.spot_hot);
        fade = view.findViewById(R.id.v_fade);
        tempTint = view.findViewById(R.id.v_temp_tint);
        dreamBibo = view.findViewById(R.id.dream_sleep_bibo);
        dreamZzz = view.findViewById(R.id.dream_zzz);
        dreamCloud = view.findViewById(R.id.dream_cloud);
        dreamStageRow = view.findViewById(R.id.dream_stage_row);
        btnDone = view.findViewById(R.id.btn_done);
        outcomeRow = view.findViewById(R.id.ll_outcome);
        btnTryAgain = view.findViewById(R.id.btn_try_again);
        btnNext = view.findViewById(R.id.btn_next);
        dots[0] = view.findViewById(R.id.dot0);
        dots[1] = view.findViewById(R.id.dot1);
        dots[2] = view.findViewById(R.id.dot2);
        dots[3] = view.findViewById(R.id.dot3);

        AppState.get().simWater = 0;
        AppState.get().simulationOutcomeTier = null;

        soil.setOnClickListener(v -> { if (step == STEP_SOIL) doSoil(); else if (step == STEP_COVER) doCover(); });
        seed.setOnClickListener(v -> { if (step == STEP_SEED) doSeed(); });
        can.setOnClickListener(v -> { if (step == STEP_WATER) doWater(); });
        btnDone.setOnClickListener(v -> evaluateWater());
        spotCold.setOnClickListener(v -> onSpot(TEMP_COLD));
        spotHot.setOnClickListener(v -> onSpot(TEMP_HOT));
        spotWarm.setOnClickListener(v -> onSpot(TEMP_WARM));
        btnTryAgain.setOnClickListener(v -> tryAgain());
        btnNext.setOnClickListener(v -> dreamTransition());

        instruction.setText(getString(R.string.page7_step_soil));
        goToStep(STEP_SOIL);
    }

    // ---------------- planting steps ----------------

    private void doSoil() { place(R.drawable.pot_with_soil, 0, STEP_SEED, R.string.page7_step_seed, 0xFF7a4a2a); }
    private void doSeed() { place(R.drawable.pot_seed_on_top, 1, STEP_COVER, R.string.page7_step_cover, 0xFFb9874f); }

    private void doCover() {
        // loose soil over the seed traps air — move straight to the watering step
        place(R.drawable.pot_with_soil, 2, STEP_WATER, R.string.page7_step_water, 0xFF7a4a2a);
    }

    private void place(final int potRes, final int dotIndex, final int nextStep,
                       final int nextHint, int particleColor) {
        transitioning = true;
        clearCue();
        View t = activeTool();
        bounce(t);
        spawnParticles(particleColor, 7);
        t.postDelayed(() -> {
            if (!isAdded()) return;
            swapPot(potRes);
            markDot(dotIndex);
            step = nextStep;
            instruction.setText(getString(nextHint));
            if (narrator != null) narrator.speakUncle(getString(nextHint));
            if (nextStep == STEP_WATER) {
                waterState.setVisibility(View.VISIBLE);
                updateWaterLabel();
            }
            transitioning = false;
            goToStep(nextStep);
        }, PLACE_MS);
    }

    // ---------------- water ----------------

    private void doWater() {
        bounce(can);
        spawnParticles(0xCC4f86d6, 5);
        water = Math.min(WATER_MAX, water + WATER_PER_TAP);
        AppState.get().simWater = water;
        updateWaterLabel();
        if (!watered) {
            watered = true;
            btnDone.setVisibility(View.VISIBLE);
            btnDone.setScaleX(0.7f); btnDone.setScaleY(0.7f);
            btnDone.animate().scaleX(1f).scaleY(1f).setDuration(300)
                    .setInterpolator(new OvershootInterpolator(3f))
                    .withEndAction(() -> setCue(btnDone)).start();
        }
    }

    private void updateWaterLabel() {
        int res = water < WATER_MIN_OK ? R.string.page7_water_dry
                : (water > WATER_MAX_OK ? R.string.page7_water_much : R.string.page7_water_good);
        waterState.setText(getString(res));
    }

    private void evaluateWater() {
        clearCue();
        boolean ok = water >= WATER_MIN_OK && water <= WATER_MAX_OK;
        if (!ok) { showWaterFail(); return; }
        // water is good -> tick WATER and move on to choosing a warm spot
        AppState.get().simulationOutcomeTier = GrowthScorer.scoreByWater(water);
        markDot(3);
        btnDone.setVisibility(View.GONE);
        waterState.setVisibility(View.GONE);
        tools.setVisibility(View.GONE);
        startTemperatureStep();
    }

    private void showWaterFail() {
        finished = true;
        btnDone.setVisibility(View.GONE);
        int potRes = water < WATER_MIN_OK ? R.drawable.pot_dry : R.drawable.pot_soggy;
        int reason = water < WATER_MIN_OK ? R.string.page7_reason_dry : R.string.page7_reason_much;
        swapPot(potRes);
        instruction.setText(getString(reason));
        if (narrator != null) narrator.speakUncle(getString(reason));
        if (audio != null) audio.playVoice(R.raw.sfx_wrong_drop);
        outcomeRow.setVisibility(View.VISIBLE);
        outcomeRow.setAlpha(0f);
        outcomeRow.animate().alpha(1f).setDuration(280).start();
        btnNext.setVisibility(View.GONE);
        btnTryAgain.setVisibility(View.VISIBLE);
    }

    /** Start the whole planting over from the beginning (soil → seed → cover → water → warm spot). */
    private void tryAgain() {
        finished = false;
        watered = false;
        water = 0;
        AppState.get().simWater = 0;
        AppState.get().simulationOutcomeTier = null;

        // reset the scene
        outcomeRow.setVisibility(View.GONE);
        tempRow.setVisibility(View.GONE);
        btnDone.setVisibility(View.GONE);
        waterState.setVisibility(View.GONE);
        tools.setVisibility(View.VISIBLE);
        swapPot(R.drawable.pot_empty);

        // reset progress dots
        for (int i = 0; i < dots.length; i++) markDotEmpty(i);

        step = STEP_SOIL;
        instruction.setText(getString(R.string.page7_step_soil));
        goToStep(STEP_SOIL);
    }

    private void markDotEmpty(int i) {
        if (dots[i] != null) dots[i].setImageResource(R.drawable.ic_dot_empty);
    }

    // ---------------- temperature (suitable temperature) ----------------

    private void startTemperatureStep() {
        step = STEP_TEMP;
        instruction.setText(getString(R.string.page7_temp_prompt));
        if (narrator != null) narrator.speakUncle(getString(R.string.page7_temp_prompt));
        tempRow.setVisibility(View.VISIBLE);
        tempRow.setAlpha(0f);
        tempRow.animate().alpha(1f).setDuration(260).start();
        pulseTempSpots();
    }

    private void onSpot(int kind) {
        if (finished) return;

        if (kind == TEMP_COLD) {
            flashTint(R.color.temp_tint_cold, 700);
            shiverScreen();
            instruction.setText(getString(R.string.page7_temp_cold));
            if (narrator != null) narrator.speakUncle(getString(R.string.page7_temp_cold));
            wiggle(spotCold);
            return;
        }
        if (kind == TEMP_HOT) {
            flashTint(R.color.temp_tint_hot, 500);
            instruction.setText(getString(R.string.page7_temp_hot));
            if (narrator != null) narrator.speakUncle(getString(R.string.page7_temp_hot));
            wiggle(spotHot);
            return;
        }

        // correct warm spot -> golden "just right" tint, then TEMP met -> germinate
        flashTint(R.color.temp_tint_warm, 500);
        finished = true;
        stopTempPulses();
        tempRow.animate().alpha(0f).setDuration(220)
                .withEndAction(() -> { if (tempRow != null) tempRow.setVisibility(View.GONE); }).start();
        swapPot(R.drawable.pot_sprout);
        spawnParticles(0xFFFFE36E, 14);
        if (AppState.get().simulationOutcomeTier == null) {
            AppState.get().simulationOutcomeTier = GrowthScorer.scoreByWater(water);
        }
        instruction.setText(getString(R.string.page7_germinate_summary));
        if (narrator != null) narrator.speakUncle(getString(R.string.page7_germinate_summary));
        if (audio != null) audio.playVoice(R.raw.sfx_correct_drop);
        outcomeRow.setVisibility(View.VISIBLE);
        outcomeRow.setAlpha(0f);
        outcomeRow.animate().alpha(1f).setDuration(300).start();
        btnTryAgain.setVisibility(View.GONE);
        btnNext.setVisibility(View.VISIBLE);
        setCue(btnNext);
    }

    /** Briefly washes the whole screen in a color so the child visually registers
     *  cold/hot/just-right, not just a small icon-level cue. */
    private void flashTint(int colorRes, long holdMs) {
        if (tempTint == null) return;
        tempTint.setBackgroundResource(colorRes);
        tempTint.setVisibility(View.VISIBLE);
        tempTint.animate().alpha(1f).setDuration(160)
                .withEndAction(() -> tempTint.animate().alpha(0f).setStartDelay(holdMs).setDuration(300)
                        .withEndAction(() -> { if (tempTint != null) tempTint.setVisibility(View.GONE); })
                        .start())
                .start();
    }

    /** A quick full-screen shiver so "too cold" reads physically, not just visually. */
    private void shiverScreen() {
        if (root == null) return;
        ObjectAnimator a = ObjectAnimator.ofFloat(root, View.TRANSLATION_X,
                0f, -10f * density, 10f * density, -7f * density, 7f * density, -3f * density, 3f * density, 0f);
        a.setDuration(420);
        a.start();
    }

    private void pulseTempSpots() {
        for (View v : new View[]{spotCold, spotWarm, spotHot}) {
            ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v,
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.08f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.08f));
            a.setDuration(700);
            a.setRepeatCount(ObjectAnimator.INFINITE);
            a.setRepeatMode(ObjectAnimator.REVERSE);
            a.start();
            tempPulses.add(a);
        }
    }

    private void stopTempPulses() {
        for (ObjectAnimator a : tempPulses) a.cancel();
        tempPulses.clear();
        spotCold.setScaleX(1f); spotCold.setScaleY(1f);
        spotWarm.setScaleX(1f); spotWarm.setScaleY(1f);
        spotHot.setScaleX(1f); spotHot.setScaleY(1f);
    }

    // ---------------- dream transition to Page 8 ----------------

    private void dreamTransition() {
        if (navigated) return;
        navigated = true;
        if (narrator != null) {
            narrator.stop();
            narrator.speakBibo(getString(R.string.page7_dream_line));
        }
        clearCue();
        fade.setVisibility(View.VISIBLE);
        fade.setAlpha(0f);
        fade.animate().alpha(1f).setDuration(500).withEndAction(this::playSleepSequence).start();
    }

    /** Sleepy eyes -> yawn -> sleep -> slide to the corner, then the dream
     *  cloud fades in around him so the handoff to Page 8 feels like one
     *  continuous breath rather than a hard cut. */
    private void playSleepSequence() {
        if (!isAdded() || dreamBibo == null) return;

        // 1) Sleepy eyes: a slow droopy squash, as if eyelids are sinking.
        dreamBibo.setScaleX(1f); dreamBibo.setScaleY(1f);
        dreamBibo.animate().scaleY(0.88f).setDuration(900)
                .withEndAction(() -> {
                    // 2) Yawn: a quick stretch-and-release on the way to sleep.
                    if (dreamBibo == null) return;
                    dreamBibo.animate().scaleX(1.1f).scaleY(0.78f).setDuration(260)
                            .withEndAction(this::settleIntoSleep).start();
                }).start();
    }

    private void settleIntoSleep() {
        if (!isAdded() || dreamBibo == null) return;
        // 3) Sleep: cross-fade the awake art to the sleeping art and pop a Zzz.
        dreamBibo.setImageResource(R.drawable.bibo_sleeping);
        dreamBibo.animate().scaleX(1f).scaleY(1f).setDuration(280)
                .setInterpolator(new OvershootInterpolator(1.2f))
                .withEndAction(() -> {
                    if (dreamZzz != null) {
                        dreamZzz.setAlpha(0f);
                        dreamZzz.animate().alpha(1f).setDuration(260).start();
                    }
                    if (dreamBibo != null) dreamBibo.postDelayed(this::slideToCorner, 650);
                }).start();
    }

    private void slideToCorner() {
        if (!isAdded() || dreamBibo == null) return;
        // 4) Slide to corner: Bibo settles into the spot he'll rest in for
        //    the whole dream sequence, shrinking down out of the way.
        float dx = -dreamBibo.getWidth() * 0.62f;
        float dy = dreamBibo.getHeight() * 0.78f;
        dreamBibo.animate()
                .translationX(dx).translationY(dy)
                .scaleX(0.66f).scaleY(0.66f)
                .setDuration(620)
                .withEndAction(this::revealDreamCloud)
                .start();
        if (dreamZzz != null) {
            dreamZzz.animate().translationX(dx).translationY(dy).setDuration(620).start();
        }
    }

    private void revealDreamCloud() {
        if (!isAdded()) return;
        if (dreamCloud != null) {
            dreamCloud.animate().alpha(1f).setDuration(420).start();
        }
        if (dreamStageRow != null) {
            dreamStageRow.setAlpha(0f);
            dreamStageRow.animate().alpha(1f).setStartDelay(150).setDuration(420)
                    .withEndAction(() -> {
                        if (fade != null) {
                            fade.postDelayed(() -> { if (isAdded()) host.goToPage(8); }, 1100);
                        }
                    }).start();
        } else if (fade != null) {
            fade.postDelayed(() -> { if (isAdded()) host.goToPage(8); }, 1100);
        }
    }

    // ---------------- cue (glow active item) ----------------

    private View activeTool() {
        switch (step) {
            case STEP_SOIL:  return soil;
            case STEP_SEED:  return seed;
            case STEP_COVER: return soil;
            default:         return can;
        }
    }

    private void goToStep(int s) {
        if (finished || s == STEP_TEMP) return;
        View active = activeTool();
        soil.setAlpha(active == soil ? 1f : 0.55f);
        seed.setAlpha(active == seed ? 1f : 0.55f);
        can.setAlpha(active == can ? 1f : 0.55f);
        setCue(active);
    }

    private void setCue(View v) {
        clearCue();
        cueTarget = v;
        if (v == null) return;
        cueAnim = ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.14f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.14f));
        cueAnim.setDuration(620);
        cueAnim.setRepeatCount(ObjectAnimator.INFINITE);
        cueAnim.setRepeatMode(ObjectAnimator.REVERSE);
        cueAnim.start();
    }

    private void clearCue() {
        if (cueAnim != null) { cueAnim.cancel(); cueAnim = null; }
        if (cueTarget != null) { cueTarget.setScaleX(1f); cueTarget.setScaleY(1f); cueTarget = null; }
    }

    // ---------------- helpers ----------------

    private void spawnParticles(int color, int count) {
        if (root == null || pot == null) return;
        int sz = (int) (12 * density);
        float cx = pot.getX() + pot.getWidth() / 2f;
        float topY = pot.getY() + pot.getHeight() * 0.32f;
        for (int i = 0; i < count; i++) {
            final View p = new View(requireContext());
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(color);
            p.setBackground(g);
            p.setLayoutParams(new ViewGroup.LayoutParams(sz, sz));
            root.addView(p);
            float ox = (float) (Math.random() - 0.5) * pot.getWidth() * 0.5f;
            p.setX(cx + ox - sz / 2f);
            p.setY(topY - (float) (40 + Math.random() * 40) * density);
            p.animate().translationYBy((float) (70 + Math.random() * 30) * density)
                    .alpha(0f).setDuration(440 + (long) (Math.random() * 200))
                    .withEndAction(() -> { if (root != null) root.removeView(p); }).start();
        }
    }

    private void markDot(int i) {
        ImageView d = dots[i];
        if (d == null) return;
        d.setImageResource(R.drawable.ic_dot_done);
        d.setScaleX(0.4f); d.setScaleY(0.4f);
        d.animate().scaleX(1f).scaleY(1f).setDuration(280).setInterpolator(new OvershootInterpolator(3f)).start();
    }

    private void swapPot(int resId) {
        pot.setImageResource(resId);
        pot.setScaleX(0.85f); pot.setScaleY(0.85f);
        pot.animate().scaleX(1f).scaleY(1f).setDuration(300).setInterpolator(new OvershootInterpolator(2.5f)).start();
    }

    private void bounce(View v) {
        v.animate().rotation(-14f).scaleX(1.12f).scaleY(1.12f).setDuration(140)
                .withEndAction(() -> v.animate().rotation(0f).scaleX(1f).scaleY(1f).setDuration(200).start()).start();
    }

    private void wiggle(View v) {
        v.animate().translationX(-8 * density).setDuration(70)
                .withEndAction(() -> v.animate().translationX(8 * density).setDuration(70)
                        .withEndAction(() -> v.animate().translationX(0f).setDuration(70).start()).start()).start();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (audio != null) audio.playLoop(R.raw.bgm_garden, 0.20f);
        if (narrator != null) narrator.speakUncle(getString(R.string.page7_intro));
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
        clearCue();
        stopTempPulses();
        if (audio != null) { audio.release(); audio = null; }
        if (narrator != null) { narrator.shutdown(); narrator = null; }
        root = tools = tempRow = null;
        pot = soil = seed = can = null;
        instruction = waterState = null;
        spotCold = spotWarm = spotHot = fade = tempTint = null;
        dreamBibo = null;
        dreamZzz = dreamCloud = dreamStageRow = null;
        btnDone = btnTryAgain = btnNext = null;
        outcomeRow = null;
    }
}
