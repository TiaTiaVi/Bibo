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

import java.util.ArrayList;
import java.util.List;

/**
 * Page 5 — Why Plants Matter.
 *
 * <p>Bibo (next to Uncle, continuing from Page 2) is tired and asks why plants
 * matter. Four pulsing icons sit by what they stand for; tapping one fills a dot
 * and shows the explanation in a bubble AT the icon (spoken too).
 *
 * <p>Once all four are tapped (or Next is pressed): Uncle walks down to the
 * tomato plants, Bibo follows behind, Uncle picks a tomato and offers it in his
 * speech bubble. The child taps the tomato to reach Page 6.
 */
public class Page05WhyPlantsFragment extends Fragment {

    private static final long POPUP_AUTO_HIDE_MS = 4200;

    private static final int[] LINE = {
            R.string.page5_habitat, R.string.page5_air, R.string.page5_medicine, R.string.page5_food
    };

    private PageHost host;
    private AudioHelper audio;
    private Narrator narrator;
    private float density = 1f;
    private boolean introSpoken = false;
    private boolean leaving = false;

    private ViewGroup root;
    private MaterialButton btnNext;
    private TextView tvPopup, uncleBubble, tapHint, intro;
    private View bubbleTail, tapPrompt, tomato, vBibo, vUncle;
    private View progressRow;
    private final ImageView[] icons = new ImageView[4];
    private final ImageView[] dots = new ImageView[4];
    private final boolean[] iconTapped = new boolean[4];
    private int tappedCount = 0;
    private boolean allIconsDoneTriggered = false;
    private final List<ObjectAnimator> loops = new ArrayList<>();
    private Runnable hidePopup;

    private float walkDx, walkDy;   // how far Uncle/Bibo walk to the tomato plants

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
        return inflater.inflate(R.layout.fragment_page05_why, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AppState.get().currentPageIndex = 5;
        density = getResources().getDisplayMetrics().density;
        walkDx = -40 * density;
        walkDy = 96 * density;

        audio = new AudioHelper(requireContext());
        narrator = new Narrator(requireContext());
        narrator.attachDucking(audio, 0.22f, 0.04f);

        root = (ViewGroup) view.findViewById(R.id.page5_root);
        btnNext = view.findViewById(R.id.btn_next);
        tvPopup = view.findViewById(R.id.tv_popup);
        uncleBubble = view.findViewById(R.id.tv_uncle_bubble);
        tapHint = view.findViewById(R.id.tv_tap_hint);
        intro = view.findViewById(R.id.tv_intro);
        progressRow = view.findViewById(R.id.ll_progress);
        bubbleTail = view.findViewById(R.id.img_bubble_tail);
        tapPrompt = view.findViewById(R.id.tv_tap_tomato);
        tomato = view.findViewById(R.id.img_tomato);
        vBibo = view.findViewById(R.id.img_bibo);
        vUncle = view.findViewById(R.id.img_uncle);
        icons[0] = view.findViewById(R.id.ic_btn_habitat);
        icons[1] = view.findViewById(R.id.ic_btn_air);
        icons[2] = view.findViewById(R.id.ic_btn_medicine);
        icons[3] = view.findViewById(R.id.ic_btn_food);
        dots[0] = view.findViewById(R.id.dot0);
        dots[1] = view.findViewById(R.id.dot1);
        dots[2] = view.findViewById(R.id.dot2);
        dots[3] = view.findViewById(R.id.dot3);

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            pulse(icons[i]);
            icons[i].setOnClickListener(v -> onIconTapped(idx));
        }
        breathe(vBibo);
        breathe(vUncle);
        btnNext.setOnClickListener(v -> handOff());
    }

    /** Subtle ambient idle so the scene never feels static while the child reads/taps. */
    private void breathe(@Nullable View v) {
        if (v == null) return;
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1.0f, 1.03f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.0f, 1.03f));
        a.setDuration(1400);
        a.setRepeatCount(ObjectAnimator.INFINITE);
        a.setRepeatMode(ObjectAnimator.REVERSE);
        a.setInterpolator(new AccelerateDecelerateInterpolator());
        a.start();
        loops.add(a);
    }

    private void pulse(@NonNull View v) {
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.16f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.16f));
        a.setDuration(750);
        a.setRepeatCount(ObjectAnimator.INFINITE);
        a.setRepeatMode(ObjectAnimator.REVERSE);
        a.start();
        loops.add(a);
    }

    private void onIconTapped(int i) {
        icons[i].animate().scaleX(1.3f).scaleY(1.3f).setDuration(120)
                .withEndAction(() -> icons[i].animate().scaleX(1f).scaleY(1f).setDuration(120).start()).start();
        markDot(i);
        showIconPopup(i);

        boolean firstTime = !iconTapped[i];
        if (firstTime) {
            iconTapped[i] = true;
            tappedCount++;
        }

        if (firstTime && tappedCount == 4) {
            // Final new tap — let this explanation finish before revealing next step.
            // speakUncleThen will call the callback only after TTS finishes.
            if (narrator != null) {
                narrator.speakUncleThen(getString(LINE[i]), this::onAllIconsDone);
            } else {
                onAllIconsDone();
            }
            // Safety fallback in case TTS callback never fires (e.g. TTS engine error).
            View v = getView();
            if (v != null) v.postDelayed(() -> { if (isAdded()) onAllIconsDone(); }, 8000);
        } else {
            // Normal tap — speak immediately (ok to flush previous non-final speech).
            if (narrator != null) narrator.speakUncle(getString(LINE[i]));
        }
    }

    /** Called exactly once, after the 4th explanation finishes (or fallback fires). */
    private void onAllIconsDone() {
        if (allIconsDoneTriggered || !isAdded() || leaving) return;
        allIconsDoneTriggered = true;
        revealTomatoStep();
    }

    private void revealTomatoStep() {
        if (!isAdded() || leaving || btnNext == null) return;
        if (tvPopup != null) {
            if (hidePopup != null) tvPopup.removeCallbacks(hidePopup);
            hidePopup = null;
            fadeOut(tvPopup);
        }
        for (ImageView icon : icons) fadeOut(icon);
        if (tapHint != null) {
            tapHint.setText(getString(R.string.page5_ready_to_taste));
            tapHint.animate().scaleX(1.05f).scaleY(1.05f).setDuration(160)
                    .withEndAction(() -> { if (tapHint != null) tapHint.animate().scaleX(1f).scaleY(1f).setDuration(160).start(); })
                    .start();
        }
        // Speak the line, then show Next only when speech is done so the user
        // hears all explanations before the walk begins. A 5-second safety
        // timer fires in case the TTS callback never arrives.
        if (narrator != null) {
            narrator.speakUncleThen(getString(R.string.page5_ready_to_taste), this::showNextButton);
        } else {
            showNextButton();
        }
        // Safety fallback — show the button even if TTS never calls back.
        View v = getView();
        if (v != null) v.postDelayed(() -> { if (isAdded() && btnNext != null && btnNext.getVisibility() != View.VISIBLE) showNextButton(); }, 5000);
    }

    private void showNextButton() {
        if (!isAdded() || leaving || btnNext == null) return;
        btnNext.setVisibility(View.VISIBLE);
        btnNext.setScaleX(0.65f);
        btnNext.setScaleY(0.65f);
        btnNext.animate().scaleX(1f).scaleY(1f).setDuration(360)
                .setInterpolator(new OvershootInterpolator(3f)).start();
    }

    private void markDot(int i) {
        ImageView dot = dots[i];
        if (dot == null) return;
        dot.setImageResource(R.drawable.ic_dot_done);
        dot.setScaleX(0.4f); dot.setScaleY(0.4f);
        dot.animate().scaleX(1f).scaleY(1f).setDuration(300)
                .setInterpolator(new OvershootInterpolator(3f)).start();
    }

    private void showIconPopup(final int i) {
        if (tvPopup == null || root == null) return;
        tvPopup.setText(getString(LINE[i]));
        tvPopup.setVisibility(View.VISIBLE);
        final View icon = icons[i];
        tvPopup.post(() -> {
            int pw = tvPopup.getWidth(), ph = tvPopup.getHeight();
            float cx = icon.getX() + icon.getWidth() / 2f;
            float cy = icon.getY() + icon.getHeight() / 2f;
            float x = cx - pw / 2f;
            float y = cy - ph - 14 * density;
            if (y < 8 * density) y = cy + icon.getHeight() / 2f + 14 * density;
            x = clamp(x, 8 * density, Math.max(8 * density, root.getWidth() - pw - 8 * density));
            y = clamp(y, 8 * density, Math.max(8 * density, root.getHeight() - ph - 8 * density));
            tvPopup.setX(x); tvPopup.setY(y);
            tvPopup.setPivotX(pw / 2f); tvPopup.setPivotY(ph / 2f);
            tvPopup.setScaleX(0.8f); tvPopup.setScaleY(0.8f); tvPopup.setAlpha(0f);
            tvPopup.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240)
                    .setInterpolator(new OvershootInterpolator(2f)).start();
        });
        if (hidePopup != null) tvPopup.removeCallbacks(hidePopup);
        hidePopup = () -> {
            if (tvPopup == null) return;
            tvPopup.animate().alpha(0f).setDuration(220)
                    .withEndAction(() -> { if (tvPopup != null) tvPopup.setVisibility(View.GONE); }).start();
        };
        tvPopup.postDelayed(hidePopup, POPUP_AUTO_HIDE_MS);
    }

    /** Uncle walks to the tomato plants, Bibo follows behind, Uncle picks a tomato. */
    private void handOff() {
        if (leaving) return;
        leaving = true;
        // Hide the controls so nothing overlaps the tomato prompt.
        if (btnNext != null) btnNext.setVisibility(View.GONE);
        if (tapHint != null) tapHint.setVisibility(View.GONE);
        if (intro != null) intro.setVisibility(View.GONE);
        if (progressRow != null) progressRow.setVisibility(View.GONE);
        if (tvPopup != null) tvPopup.setVisibility(View.GONE);
        for (ImageView icon : icons) fadeOut(icon);
        for (ImageView dot : dots) fadeOut(dot);

        // Uncle walks down toward the tomato plants — unhurried pace.
        if (vUncle != null) {
            vUncle.animate().translationX(walkDx).translationY(walkDy)
                    .setDuration(2000).setInterpolator(new AccelerateDecelerateInterpolator()).start();
        }
        // Bibo follows behind (a moment later).
        if (vBibo != null) {
            vBibo.animate().translationX(walkDx).translationY(walkDy)
                    .setStartDelay(380).setDuration(2000)
                    .setInterpolator(new AccelerateDecelerateInterpolator()).start();
        }

        View v = getView();
        if (v != null) v.postDelayed(this::pickTomato, 2600);
    }

    /** Uncle picks the tomato and offers it; the child taps it to continue. */
    private void pickTomato() {
        if (!isAdded()) return;

        // Uncle's offer bubble + tail follow him to his new spot.
        offset(uncleBubble);
        offset(bubbleTail);
        showView(uncleBubble);
        showView(bubbleTail);
        if (narrator != null) narrator.speakUncle(getString(R.string.page5_uncle_hand));

        if (tomato != null) {
            tomato.setTranslationX(walkDx);
            tomato.setTranslationY(walkDy);
            tomato.setVisibility(View.VISIBLE);
            tomato.setScaleX(0.4f); tomato.setScaleY(0.4f);
            tomato.setClickable(false);
            tomato.animate().scaleX(1.02f).scaleY(1.02f).setDuration(450)
                    .setInterpolator(new OvershootInterpolator(1.5f))
                    .withEndAction(() -> {
                        pulseTomato();
                        // Only becomes tappable once it has actually arrived,
                        // so an eager tap can't fire mid pop-in.
                        if (tomato != null) {
                            tomato.setClickable(true);
                            tomato.setOnClickListener(c -> goToTasting());
                        }
                    }).start();
        }
        if (tapPrompt != null) {
            tapPrompt.setVisibility(View.VISIBLE);
            tapPrompt.setAlpha(0f);
            tapPrompt.animate().alpha(1f).setStartDelay(650).setDuration(300).start();
            // The prompt itself is also tappable, so a child who taps the words
            // (not the tomato up by Uncle) still moves on.
            tapPrompt.setOnClickListener(c -> goToTasting());
        }
    }

    private boolean advancing = false;

    /** Advance to Page 6 (the tasting). Guarded so a double-tap can't fire twice. */
    private void goToTasting() {
        if (advancing) return;
        advancing = true;
        if (narrator != null) narrator.stop();
        host.goToPage(6);
    }

    /** Shift a view by the same amount Uncle walked, so it stays with him. */
    private void offset(@Nullable View v) {
        if (v == null) return;
        v.setTranslationX(walkDx);
        v.setTranslationY(walkDy);
    }

    private void showView(@Nullable View v) {
        if (v == null) return;
        v.setVisibility(View.VISIBLE);
        v.setAlpha(0f);
        v.animate().alpha(1f).setDuration(260).start();
    }

    private void fadeOut(@Nullable View v) {
        if (v == null) return;
        v.animate().alpha(0f).setDuration(220)
                .withEndAction(() -> { if (v != null) v.setVisibility(View.GONE); }).start();
    }

    private void pulseTomato() {
        if (tomato == null) return;
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(tomato,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1.02f, 1.12f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.02f, 1.12f));
        a.setDuration(550);
        a.setRepeatCount(ObjectAnimator.INFINITE);
        a.setRepeatMode(ObjectAnimator.REVERSE);
        a.start();
        loops.add(a);
    }

    private static float clamp(float v, float lo, float hi) { return v < lo ? lo : (v > hi ? hi : v); }

    @Override
    public void onResume() {
        super.onResume();
        if (audio != null) audio.playLoop(R.raw.bgm_farm_ambient, 0.22f);
        if (narrator != null && !introSpoken) {
            narrator.speakBibo(getString(R.string.page5_intro));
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
        for (ObjectAnimator a : loops) a.cancel();
        loops.clear();
        if (tvPopup != null && hidePopup != null) tvPopup.removeCallbacks(hidePopup);
        if (audio != null) { audio.release(); audio = null; }
        if (narrator != null) { narrator.shutdown(); narrator = null; }
        root = null; btnNext = null; tvPopup = null; uncleBubble = null; tapHint = null; intro = null;
        progressRow = null;
        bubbleTail = null; tapPrompt = null; tomato = null; vBibo = null; vUncle = null;
    }
}
