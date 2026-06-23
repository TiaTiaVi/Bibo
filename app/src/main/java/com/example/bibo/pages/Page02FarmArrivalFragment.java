package com.example.bibo.pages;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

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
 * Page 2 — Farm Arrival (advanced).
 *
 * <p>Storybook farm scene: drifting cloud, a pecking chicken, Uncle beside his
 * flowering balsam plant with a speech bubble (and tail) hugging his head, and
 * Bibo on the far left. Uncle's lines are spoken aloud via {@link Narrator}.
 *
 * <p><b>Interaction:</b> the child can <b>drag Bibo</b> along the path with a
 * finger, or simply tap / swipe to send him. Bibo bobs as he walks and stops
 * just left of Uncle — the plant sits on Uncle's far side, so nothing overlaps.
 * On arrival a sparkle pops on the flower, Uncle says a second line, then the
 * story advances to Page 3.
 */
public class Page02FarmArrivalFragment extends Fragment {

    private static final long WALK_DURATION_MS = 2200;
    private static final float STOP_GAP_DP = 10f;

    private PageHost host;
    private AudioHelper audio;
    private Narrator narrator;
    private final List<ObjectAnimator> loops = new ArrayList<>();
    private float density = 1f;
    private int touchSlop = 16;

    private View vBibo, vUncle, vTrail, vSparkle, vHint, vBubble, vTail, vCloud, vCloud2, vCloud3, vChicken, vRoot;
    private View vNext;
    private ObjectAnimator trailPulse, bobAnim;

    private float barrierTransX = 0f;   // max translationX (Bibo's stop point)
    private boolean walking = false;
    private boolean arrived = false;

    // drag state
    private boolean dragging = false;
    private float downRawX, biboStartTrans;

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
        return inflater.inflate(R.layout.fragment_page02_farm, container, false);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AppState.get().currentPageIndex = 2;
        density = getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(requireContext()).getScaledTouchSlop();

        audio = new AudioHelper(requireContext());
        narrator = new Narrator(requireContext());
        narrator.attachDucking(audio, 0.24f, 0.04f);   // dip farm song while Uncle speaks

        vRoot = view.findViewById(R.id.page2_root);
        vBibo = view.findViewById(R.id.bibo_container);
        vUncle = view.findViewById(R.id.uncle_container);
        vTrail = view.findViewById(R.id.img_trail);
        vSparkle = view.findViewById(R.id.img_sparkle);
        vHint = view.findViewById(R.id.tv_walk_hint);
        vBubble = view.findViewById(R.id.tv_uncle_bubble);
        vTail = view.findViewById(R.id.img_bubble_tail);
        vCloud = view.findViewById(R.id.img_cloud);
        vCloud2 = view.findViewById(R.id.img_cloud2);
        vCloud3 = view.findViewById(R.id.img_cloud3);
        vChicken = view.findViewById(R.id.img_chicken);
        vNext = view.findViewById(R.id.btn_next);
        vNext.setOnClickListener(v -> {
            if (narrator != null) narrator.stop();
            AppState.get().farmArrivalComplete = true;
            host.goToPage(3);
        });

        // Ambient life.
        drift(vCloud, 40f, 12000);
        drift(vCloud2, -32f, 14000);
        drift(vCloud3, 26f, 16500);
        peck(vChicken);
        pulseTrail();
        popIn(vBubble, 200);
        popIn(vTail, 200);

        // Compute Bibo's stop point once the scene is laid out.
        vBibo.post(this::computeBarrier);

        vRoot.setOnTouchListener((v, e) -> handleTouch(e));
    }

    private void computeBarrier() {
        if (vBibo == null || vUncle == null) return;
        float gap = STOP_GAP_DP * density;
        float distance = vUncle.getX() - (vBibo.getX() + vBibo.getWidth()) - gap;
        barrierTransX = Math.max(0f, distance);
    }

    // ---------------- Touch: drag Bibo, or tap / swipe ----------------

    private boolean handleTouch(@NonNull MotionEvent e) {
        if (arrived) return true;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downRawX = e.getRawX();
                dragging = !walking && hitBibo(e);
                if (dragging) {
                    biboStartTrans = vBibo.getTranslationX();
                    onMovementStarted();
                }
                return true;

            case MotionEvent.ACTION_MOVE:
                if (dragging && vBibo != null) {
                    float nx = biboStartTrans + (e.getRawX() - downRawX);
                    nx = clamp(nx, 0f, barrierTransX);
                    vBibo.setTranslationX(nx);
                    if (nx >= barrierTransX - 1f) {
                        dragging = false;
                        finishArrival();
                    }
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    dragging = false;
                    if (vBibo != null && vBibo.getTranslationX() >= barrierTransX - 24f * density) {
                        finishArrival();
                    } else {
                        autoWalk(); // glide the rest of the way
                    }
                } else if (!walking && !arrived) {
                    autoWalk(); // tap or swipe anywhere
                }
                return true;
        }
        return true;
    }

    private boolean hitBibo(@NonNull MotionEvent e) {
        if (vBibo == null) return false;
        int[] loc = new int[2];
        vBibo.getLocationOnScreen(loc);
        float pad = 24f * density; // generous target for small fingers
        float x = e.getRawX(), y = e.getRawY();
        return x >= loc[0] - pad && x <= loc[0] + vBibo.getWidth() + pad
                && y >= loc[1] - pad && y <= loc[1] + vBibo.getHeight() + pad;
    }

    private void autoWalk() {
        if (walking || arrived || vBibo == null) return;
        walking = true;
        onMovementStarted();

        ObjectAnimator walk = ObjectAnimator.ofFloat(vBibo, View.TRANSLATION_X,
                vBibo.getTranslationX(), barrierTransX);
        walk.setDuration(WALK_DURATION_MS);
        walk.setInterpolator(new AccelerateDecelerateInterpolator());

        // little up/down bob while walking
        bobAnim = ObjectAnimator.ofFloat(vBibo, View.TRANSLATION_Y, 0f, -6f * density, 0f);
        bobAnim.setDuration(360);
        bobAnim.setRepeatCount(ObjectAnimator.INFINITE);
        bobAnim.start();

        walk.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                finishArrival();
            }
        });
        walk.start();
    }

    /** Hide the walk prompts once Bibo starts moving. */
    private void onMovementStarted() {
        if (trailPulse != null) { trailPulse.cancel(); trailPulse = null; }
        if (vTrail != null) vTrail.setVisibility(View.GONE);
        if (vHint != null) vHint.setVisibility(View.GONE);
    }

    private void finishArrival() {
        if (arrived) return;
        arrived = true;
        walking = false;
        if (bobAnim != null) { bobAnim.cancel(); bobAnim = null; }
        if (vBibo != null) {
            vBibo.setTranslationX(barrierTransX);
            vBibo.setTranslationY(0f);
        }
        if (vTrail != null) vTrail.setVisibility(View.GONE);
        if (vHint != null) vHint.setVisibility(View.GONE);

        happyHop();      // Bibo bounces with delight on arrival
        showSparkle();   // the balsam flower sparkles

        // Storytelling beat: Uncle reacts to Bibo arriving.
        String line2 = getString(R.string.page2_vo_uncle_arrive);
        if (vBubble instanceof TextView) {
            ((TextView) vBubble).setText(line2);
            popIn(vBubble, 0);
            popIn(vTail, 0);
        }
        if (narrator != null) narrator.speakUncle(line2);

        // Show a Next button so the child controls when to continue (no abrupt jump).
        if (vNext != null) {
            vNext.setVisibility(View.VISIBLE);
            vNext.setScaleX(0.6f);
            vNext.setScaleY(0.6f);
            vNext.animate().scaleX(1f).scaleY(1f).setStartDelay(400).setDuration(380)
                    .setInterpolator(new OvershootInterpolator(3f)).start();
        }
    }

    /** Bibo does a happy little hop when he reaches Uncle. */
    private void happyHop() {
        if (vBibo == null) return;
        ObjectAnimator hop = ObjectAnimator.ofFloat(vBibo, View.TRANSLATION_Y,
                0f, -18f * density, 0f, -8f * density, 0f);
        hop.setDuration(700);
        hop.start();
    }

    private void showSparkle() {
        if (vSparkle == null) return;
        vSparkle.setVisibility(View.VISIBLE);
        vSparkle.setAlpha(0f);
        vSparkle.setScaleX(0.2f);
        vSparkle.setScaleY(0.2f);
        vSparkle.setRotation(0f);
        vSparkle.animate()
                .alpha(1f).scaleX(1f).scaleY(1f).rotation(160f)
                .setDuration(500)
                .setInterpolator(new OvershootInterpolator())
                .withEndAction(() -> {
                    if (vSparkle == null) return;
                    ObjectAnimator twinkle = ObjectAnimator.ofPropertyValuesHolder(vSparkle,
                            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.18f),
                            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.18f),
                            PropertyValuesHolder.ofFloat(View.ALPHA, 1f, 0.7f));
                    twinkle.setDuration(650);
                    twinkle.setRepeatCount(ObjectAnimator.INFINITE);
                    twinkle.setRepeatMode(ObjectAnimator.REVERSE);
                    twinkle.start();
                    loops.add(twinkle);
                })
                .start();
    }

    // ---------------- Ambient animation helpers ----------------

    private void pulseTrail() {
        if (vTrail == null) return;
        trailPulse = ObjectAnimator.ofFloat(vTrail, View.ALPHA, 1f, 0.35f);
        trailPulse.setDuration(700);
        trailPulse.setRepeatCount(ObjectAnimator.INFINITE);
        trailPulse.setRepeatMode(ObjectAnimator.REVERSE);
        trailPulse.start();
    }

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

    private void peck(@Nullable final View v) {
        if (v == null) return;
        v.post(() -> {
            if (v.getHeight() == 0) return;
            v.setPivotX(v.getWidth() * 0.7f);
            v.setPivotY(v.getHeight());
            ObjectAnimator a = ObjectAnimator.ofFloat(v, View.ROTATION, 0f, 13f);
            a.setDuration(520);
            a.setStartDelay(600);
            a.setRepeatCount(ObjectAnimator.INFINITE);
            a.setRepeatMode(ObjectAnimator.REVERSE);
            a.setInterpolator(new AccelerateDecelerateInterpolator());
            a.start();
            loops.add(a);
        });
    }

    private void popIn(@Nullable View v, long delayMs) {
        if (v == null) return;
        v.setAlpha(0f);
        v.setScaleX(0.8f);
        v.setScaleY(0.8f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setStartDelay(delayMs).setDuration(450)
                .setInterpolator(new OvershootInterpolator(2f)).start();
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    // ---------------- Lifecycle ----------------

    @Override
    public void onResume() {
        super.onResume();
        if (audio != null) audio.playLoop(R.raw.bgm_farm_ambient, 0.24f);
        if (narrator != null && !arrived) {
            narrator.speakUncle(getString(R.string.page2_vo_uncle_call));
        }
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
        if (trailPulse != null) { trailPulse.cancel(); trailPulse = null; }
        if (bobAnim != null) { bobAnim.cancel(); bobAnim = null; }
        if (audio != null) { audio.release(); audio = null; }
        if (narrator != null) { narrator.shutdown(); narrator = null; }
        vBibo = vUncle = vTrail = vSparkle = vHint = vBubble = vTail = vCloud = vCloud2 = vCloud3 = vChicken = vRoot = null;
        vNext = null;
    }
}
