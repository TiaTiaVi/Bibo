package com.example.bibo.pages;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.Context;
import android.os.Bundle;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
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
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Page 4 — Drag-and-Drop Quiz.
 *
 * <p>The same plant, now unlabeled, with four dashed drop slots over the parts.
 * The child drags shuffled word tiles ("Flower/Stem/Leaf/Root") onto the right
 * spot. Correct: snap + green slot + chime + spoken "Yes! That's the …!".
 * Wrong: the tile gently bounces back with a soft sound (never harsh). When all
 * four are placed: confetti, Uncle's praise, and the Next button appears.
 *
 * <p><b>Why the View drag-and-drop framework:</b> we're dropping discrete items
 * onto fixed targets, which is exactly what {@code startDragAndDrop} +
 * {@code OnDragListener} are for. (ItemTouchHelper only reorders RecyclerView
 * rows, so it doesn't fit arbitrary drop targets.)
 *
 * <p><b>Tweaking slot positions:</b> {@link #PART_X}/{@link #PART_Y} are
 * fractions of the plant container (flower, stem, leaf, root).
 */
public class Page04QuizFragment extends Fragment {

    private static final float[] PART_X = {0.50f, 0.50f, 0.24f, 0.50f};
    private static final float[] PART_Y = {0.12f, 0.58f, 0.35f, 0.82f};
    private static final float SLOT_W_DP = 76f;
    private static final float SLOT_H_DP = 42f;

    private static final int[] PART_LABEL = {
            R.string.part_flower, R.string.part_stem, R.string.part_leaf, R.string.part_root
    };
    private static final int[] CONFETTI_COLORS = {
            0xFFF2A33D, 0xFF5AA23E, 0xFFEF6FA6, 0xFF4F86D6, 0xFFFFD24A, 0xFFE8533B
    };

    private PageHost host;
    private AudioHelper audio;
    private Narrator narrator;
    private float density = 1f;
    private boolean promptSpoken = false;

    private ViewGroup root;
    private FrameLayout flPlant;
    private LinearLayout tray;
    private MaterialButton btnNext;

    private final TextView[] slots = new TextView[4];
    private final TextView[] tiles = new TextView[4];
    private final boolean[] filled = new boolean[4];
    private int correctCount = 0;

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
        return inflater.inflate(R.layout.fragment_page04_quiz, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AppState.get().currentPageIndex = 4;
        density = getResources().getDisplayMetrics().density;

        audio = new AudioHelper(requireContext());
        narrator = new Narrator(requireContext());
        narrator.attachDucking(audio, 0.18f, 0.04f);   // dip music while Uncle speaks

        root = (ViewGroup) view.findViewById(R.id.page4_root);
        flPlant = view.findViewById(R.id.fl_plant);
        tray = view.findViewById(R.id.ll_tray);
        btnNext = view.findViewById(R.id.btn_next);

        btnNext.setOnClickListener(v -> {
            if (narrator != null) narrator.stop();
            host.goToPage(5);
        });

        // Help goes back to Page 3 to review the parts (progress is kept in AppState).
        view.findViewById(R.id.btn_help).setOnClickListener(v -> {
            if (narrator != null) narrator.stop();
            host.goToPage(3);
        });

        // Catch drops that land outside any slot, and bounce tiles back.
        root.setOnDragListener(this::onRootDrag);

        buildTiles();
        flPlant.post(this::buildSlots);
    }

    // ---------------- build slots + tiles ----------------

    private void buildSlots() {
        if (flPlant == null) return;
        int w = flPlant.getWidth();
        int h = flPlant.getHeight();
        if (w == 0 || h == 0) return;
        int sw = (int) (SLOT_W_DP * density);
        int sh = (int) (SLOT_H_DP * density);

        for (int i = 0; i < 4; i++) {
            TextView slot = new TextView(requireContext());
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(sw, sh);
            lp.leftMargin = (int) (w * PART_X[i] - sw / 2f);
            lp.topMargin = (int) (h * PART_Y[i] - sh / 2f);
            slot.setLayoutParams(lp);
            slot.setBackgroundResource(R.drawable.ui_drop_slot);
            slot.setGravity(Gravity.CENTER);
            slot.setTextColor(0xFF2E5018);
            slot.setTextSize(13f);
            slot.setTag(i);
            slot.setOnDragListener(this::onSlotDrag);
            flPlant.addView(slot);
            slots[i] = slot;
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void buildTiles() {
        if (tray == null) return;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < 4; i++) order.add(i);
        Collections.shuffle(order);   // randomize horizontal order each load

        int m = (int) (5 * density);
        for (int idx : order) {
            final TextView tile = new TextView(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(m, m, m, m);
            tile.setLayoutParams(lp);
            tile.setText(getString(PART_LABEL[idx]));
            tile.setBackgroundResource(R.drawable.ui_tile);
            tile.setTextColor(0xFF2E5018);
            tile.setTextSize(16f);
            tile.setTypeface(tile.getTypeface(), android.graphics.Typeface.BOLD);
            int ph = (int) (16 * density), pv = (int) (10 * density);
            tile.setPadding(ph, pv, ph, pv);
            tile.setTag(idx);
            tile.setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN && v.getVisibility() == View.VISIBLE) {
                    ClipData data = ClipData.newPlainText("part", String.valueOf(idx));
                    View.DragShadowBuilder shadow = new View.DragShadowBuilder(v);
                    v.startDragAndDrop(data, shadow, v, 0);
                    v.setVisibility(View.INVISIBLE);
                    return true;
                }
                return false;
            });
            tray.addView(tile);
            tiles[idx] = tile;
        }
    }

    // ---------------- drag listeners ----------------

    private boolean onSlotDrag(View slotView, DragEvent event) {
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED:
                return true;
            case DragEvent.ACTION_DRAG_ENTERED:
                if (!isFilled(slotView)) slotView.animate().scaleX(1.12f).scaleY(1.12f).setDuration(120).start();
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
            case DragEvent.ACTION_DRAG_ENDED:
                slotView.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                return true;
            case DragEvent.ACTION_DROP:
                int slotIdx = (int) slotView.getTag();
                View dragged = (View) event.getLocalState();
                if (dragged == null) return false;
                int tileIdx = (int) dragged.getTag();
                if (!filled[slotIdx] && tileIdx == slotIdx) {
                    placeCorrect(slotIdx, (TextView) slotView, dragged);
                    return true;
                }
                return false; // wrong -> ENDED handler bounces it back
            default:
                return true;
        }
    }

    private boolean onRootDrag(View v, DragEvent event) {
        if (event.getAction() == DragEvent.ACTION_DRAG_ENDED) {
            View dragged = (View) event.getLocalState();
            if (dragged != null && !event.getResult()) {
                // dropped outside a slot, or on the wrong slot -> gentle bounce back
                dragged.setVisibility(View.VISIBLE);
                bounce(dragged);
                if (audio != null) audio.playVoice(R.raw.sfx_wrong_drop);
            }
            return true;
        }
        // accept the drag so we keep receiving events; don't consume drops here
        return event.getAction() == DragEvent.ACTION_DRAG_STARTED;
    }

    private boolean isFilled(View slotView) {
        Object t = slotView.getTag();
        return t instanceof Integer && filled[(int) t];
    }

    // ---------------- correct placement + completion ----------------

    private void placeCorrect(int idx, @NonNull TextView slot, @NonNull View tile) {
        filled[idx] = true;
        correctCount++;

        slot.setText(getString(PART_LABEL[idx]));
        slot.setBackgroundResource(R.drawable.ui_drop_slot_filled);
        slot.setScaleX(0.6f);
        slot.setScaleY(0.6f);
        slot.animate().scaleX(1f).scaleY(1f).setDuration(300)
                .setInterpolator(new OvershootInterpolator(3f)).start();

        // lock the tile away
        tile.setOnTouchListener(null);
        tile.setVisibility(View.GONE);

        if (audio != null) audio.playVoice(R.raw.sfx_correct_drop);
        if (narrator != null) {
            narrator.speakUncle(getString(R.string.page4_correct, getString(PART_LABEL[idx])));
        }

        if (correctCount >= 4) complete();
    }

    private void complete() {
        AppState.get().quizPage4Complete = true;
        if (narrator != null) narrator.speakUncle(getString(R.string.page4_complete));
        confetti();
        if (btnNext != null) {
            btnNext.setVisibility(View.VISIBLE);
            btnNext.setScaleX(0.6f);
            btnNext.setScaleY(0.6f);
            btnNext.animate().scaleX(1f).scaleY(1f).setDuration(360)
                    .setInterpolator(new OvershootInterpolator(3f)).start();
        }
    }

    // ---------------- effects ----------------

    private void bounce(@NonNull View v) {
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, -10f * density, 0f),
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.12f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.12f, 1f));
        a.setDuration(360);
        a.start();
    }

    /** Lightweight confetti: a burst of small colored squares falling + spinning. */
    private void confetti() {
        if (root == null) return;
        int n = 16;
        Random rnd = new Random();
        int sz = (int) (12 * density);
        int startY = (int) (60 * density);
        for (int i = 0; i < n; i++) {
            final View p = new View(requireContext());
            p.setBackgroundColor(CONFETTI_COLORS[i % CONFETTI_COLORS.length]);
            ViewGroup.LayoutParams lp = new ViewGroup.LayoutParams(sz, sz);
            p.setLayoutParams(lp);
            root.addView(p);
            p.setX(root.getWidth() * (0.2f + 0.6f * rnd.nextFloat()));
            p.setY(startY);
            p.setRotation(rnd.nextInt(360));

            float fall = root.getHeight() * (0.6f + 0.4f * rnd.nextFloat());
            p.animate()
                    .translationYBy(fall)
                    .translationXBy((rnd.nextFloat() - 0.5f) * 200f)
                    .rotationBy(360 + rnd.nextInt(360))
                    .alpha(0f)
                    .setStartDelay(rnd.nextInt(250))
                    .setDuration(1100 + rnd.nextInt(700))
                    .withEndAction(() -> { if (root != null) root.removeView(p); })
                    .start();
        }
    }

    // ---------------- lifecycle ----------------

    @Override
    public void onResume() {
        super.onResume();
        // Cheerful music to accompany the quiz (ducked so the voice stays clear).
        if (audio != null) audio.playLoop(R.raw.bgm_quiz, 0.18f);
        if (narrator != null && !promptSpoken) {
            narrator.speakUncle(getString(R.string.page4_prompt));
            promptSpoken = true;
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
        if (audio != null) { audio.release(); audio = null; }
        if (narrator != null) { narrator.shutdown(); narrator = null; }
        root = null;
        flPlant = null;
        tray = null;
        btnNext = null;
    }
}
