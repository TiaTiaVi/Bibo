package com.example.bibo.pages;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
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
import com.example.bibo.state.AppState;

/**
 * Page 3 — Plant Parts (Dynamic Annotation).
 *
 * <p>Each tappable part shows a gentle pulsing glow CUE so the child knows where
 * to tap. Tapping pops a speech bubble (which auto-hides) and the part speaks
 * its line via device TTS. The cue disappears once that part is learned and its
 * progress dot fills. "Next" unlocks only when all four parts are tapped.
 *
 * <p><b>Tweaking tap-zone positions:</b> {@link #PART_X}/{@link #PART_Y} are
 * fractions (0..1) of the plant container, ordered flower, stem, leaf, root.
 */
public class Page03PlantPartsFragment extends Fragment {

    private static final float[] PART_X = {0.50f, 0.50f, 0.24f, 0.50f};
    private static final float[] PART_Y = {0.12f, 0.58f, 0.35f, 0.82f};
    private static final float ZONE_DP = 92f;
    private static final long POPUP_AUTO_HIDE_MS = 4200;

    private static final int[] PART_LINE = {
            R.string.page3_part_flower,
            R.string.page3_part_stem,
            R.string.page3_part_leaf,
            R.string.page3_part_root
    };

    private PageHost host;
    private AudioHelper audio;
    private Narrator narrator;
    private float density = 1f;
    private boolean introSpoken = false;

    private FrameLayout flPlant;
    private TextView tvPopup;
    private MaterialButton btnNext;
    private final ImageView[] dots = new ImageView[4];
    private final View[] zones = new View[4];
    private final View[] cues = new View[4];
    private final ObjectAnimator[] cueAnims = new ObjectAnimator[4];
    private Runnable hidePopup;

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
        return inflater.inflate(R.layout.fragment_page03_plant_parts, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AppState.get().currentPageIndex = 3;
        density = getResources().getDisplayMetrics().density;

        audio = new AudioHelper(requireContext());
        narrator = new Narrator(requireContext());
        narrator.attachDucking(audio, 0.20f, 0.04f);   // dip ambience while speaking

        flPlant = view.findViewById(R.id.fl_plant);
        tvPopup = view.findViewById(R.id.tv_popup);
        btnNext = view.findViewById(R.id.btn_next);
        dots[0] = view.findViewById(R.id.dot0);
        dots[1] = view.findViewById(R.id.dot1);
        dots[2] = view.findViewById(R.id.dot2);
        dots[3] = view.findViewById(R.id.dot3);

        btnNext.setEnabled(false);
        btnNext.setAlpha(0.5f);
        btnNext.setOnClickListener(v -> {
            if (narrator != null) narrator.stop();
            host.goToPage(4);
        });

        flPlant.post(this::buildZones);

        for (int i = 0; i < 4; i++) {
            if (AppState.get().plantPartsLearned[i]) dots[i].setImageResource(R.drawable.ic_dot_done);
        }
        refreshNextState();
    }

    private void buildZones() {
        if (flPlant == null) return;
        int w = flPlant.getWidth();
        int h = flPlant.getHeight();
        if (w == 0 || h == 0) {
            // Layout pass hasn't happened yet (can occur on a fast fragment
            // replace, e.g. navigating back from Page 4's Help button) —
            // try again on the next frame instead of silently giving up,
            // so the tap-cue always appears.
            flPlant.post(this::buildZones);
            return;
        }
        int size = (int) (ZONE_DP * density);

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            int left = (int) (w * PART_X[i] - size / 2f);
            int top = (int) (h * PART_Y[i] - size / 2f);

            // 1) glow cue (behind) - shows the child where to tap
            View cue = new View(requireContext());
            FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(size, size);
            clp.leftMargin = left;
            clp.topMargin = top;
            cue.setLayoutParams(clp);
            cue.setBackgroundResource(R.drawable.ui_part_highlight);
            flPlant.addView(cue);
            cues[i] = cue;
            if (AppState.get().plantPartsLearned[i]) {
                cue.setVisibility(View.GONE);
            } else {
                startCuePulse(idx);
            }

            // 2) transparent tap target (on top of the cue)
            View zone = new View(requireContext());
            FrameLayout.LayoutParams zlp = new FrameLayout.LayoutParams(size, size);
            zlp.leftMargin = left;
            zlp.topMargin = top;
            zone.setLayoutParams(zlp);
            zone.setOnClickListener(v -> onPartTapped(idx));
            flPlant.addView(zone);
            zones[i] = zone;
        }
        if (tvPopup != null) tvPopup.bringToFront();
    }

    private void startCuePulse(int i) {
        View cue = cues[i];
        if (cue == null) return;
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(cue,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 0.85f, 1.18f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.85f, 1.18f),
                PropertyValuesHolder.ofFloat(View.ALPHA, 0.35f, 0.85f));
        a.setDuration(800);
        a.setRepeatCount(ObjectAnimator.INFINITE);
        a.setRepeatMode(ObjectAnimator.REVERSE);
        a.start();
        cueAnims[i] = a;
    }

    private void onPartTapped(int i) {
        showPopup(i);
        if (narrator != null) narrator.speakPart(getString(PART_LINE[i]));

        if (!AppState.get().plantPartsLearned[i]) {
            AppState.get().plantPartsLearned[i] = true;
            hideCue(i);
            markDotDone(i);
            refreshNextState();
        } else {
            // re-tap: a quick acknowledging blink on the part
            blinkCueOrZone(i);
        }
    }

    private void hideCue(int i) {
        if (cueAnims[i] != null) { cueAnims[i].cancel(); cueAnims[i] = null; }
        final View cue = cues[i];
        if (cue == null) return;
        cue.animate().alpha(0f).scaleX(1.4f).scaleY(1.4f).setDuration(300)
                .withEndAction(() -> cue.setVisibility(View.GONE)).start();
    }

    private void blinkCueOrZone(int i) {
        final View z = zones[i];
        if (z == null) return;
        z.setBackgroundResource(R.drawable.ui_part_highlight);
        z.setAlpha(0f);
        z.animate().alpha(0.9f).setDuration(160)
                .withEndAction(() -> z.animate().alpha(0f).setDuration(260)
                        .withEndAction(() -> z.setBackground(null)).start()).start();
    }

    private void showPopup(final int i) {
        if (tvPopup == null || flPlant == null) return;
        tvPopup.setText(getString(PART_LINE[i]));
        tvPopup.setVisibility(View.VISIBLE);
        tvPopup.post(() -> positionPopup(i));

        // auto-hide so it never sits on top of the other parts for long
        if (hidePopup != null) tvPopup.removeCallbacks(hidePopup);
        hidePopup = () -> {
            if (tvPopup == null) return;
            tvPopup.animate().alpha(0f).setDuration(250)
                    .withEndAction(() -> { if (tvPopup != null) tvPopup.setVisibility(View.GONE); }).start();
        };
        tvPopup.postDelayed(hidePopup, POPUP_AUTO_HIDE_MS);
    }

    private void positionPopup(int i) {
        if (tvPopup == null || flPlant == null) return;
        float w = flPlant.getWidth();
        float h = flPlant.getHeight();
        float cx = w * PART_X[i];
        float cy = h * PART_Y[i];
        int pw = tvPopup.getWidth();
        int ph = tvPopup.getHeight();
        float zoneHalf = (ZONE_DP * density) / 2f;

        float x = cx - pw / 2f;
        float y = (PART_Y[i] < 0.25f)
                ? cy + zoneHalf + 6 * density
                : cy - ph - zoneHalf - 4 * density;
        x = clamp(x, 0f, Math.max(0f, w - pw));
        y = clamp(y, 0f, Math.max(0f, h - ph));

        tvPopup.setX(x);
        tvPopup.setY(y);
        tvPopup.setPivotX(pw / 2f);
        tvPopup.setPivotY(ph / 2f);
        tvPopup.setScaleX(0.8f);
        tvPopup.setScaleY(0.8f);
        tvPopup.setAlpha(0f);
        tvPopup.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(260).setInterpolator(new OvershootInterpolator(2f)).start();
    }

    private void markDotDone(int i) {
        ImageView dot = dots[i];
        if (dot == null) return;
        dot.setImageResource(R.drawable.ic_dot_done);
        dot.setScaleX(0.4f);
        dot.setScaleY(0.4f);
        dot.animate().scaleX(1f).scaleY(1f)
                .setDuration(320).setInterpolator(new OvershootInterpolator(3f)).start();
    }

    private void refreshNextState() {
        boolean all = AppState.get().allPlantPartsLearned();
        btnNext.setEnabled(all);
        btnNext.animate().alpha(all ? 1f : 0.5f).setDuration(200).start();
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (audio != null) audio.playLoop(R.raw.bgm_learn, 0.20f);
        if (narrator != null && !introSpoken) {
            narrator.speakUncle(getString(R.string.page3_intro));
            introSpoken = true;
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
        for (int i = 0; i < 4; i++) {
            if (cueAnims[i] != null) { cueAnims[i].cancel(); cueAnims[i] = null; }
        }
        if (tvPopup != null && hidePopup != null) tvPopup.removeCallbacks(hidePopup);
        if (audio != null) { audio.release(); audio = null; }
        if (narrator != null) { narrator.shutdown(); narrator = null; }
        flPlant = null;
        tvPopup = null;
        btnNext = null;
    }
}
