package com.example.bibo.pages;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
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

/**
 * Page 9 — Fun Quiz (three rounds).
 *
 * Round 1  "Life cycle order": tap five shuffled stage pictures in order.
 * Round 1.5 "What does a seed need to germinate?": tap warmth, air, water.
 * Round 2  "What does a plant need?": tap the four real needs.
 *
 * (Class name kept as Page09VideoFragment so MainActivity wiring is unchanged.)
 */
public class Page09VideoFragment extends Fragment {

    // ── Round 1 ──────────────────────────────────────────────────────

    private static final int[] STAGE_ART = {
            R.drawable.plant_stage_seed_visible, R.drawable.plant_stage_germination,
            R.drawable.plant_stage_seedling,     R.drawable.plant_stage_flowering,
            R.drawable.plant_stage_fruit
    };
    private static final int[] STAGE_LABEL = {
            R.string.stage_seed_label, R.string.stage_germination_label,
            R.string.stage_young_label, R.string.stage_flower_label, R.string.stage_fruit_label
    };

    // ── Round 1.5: germination needs ────────────────────────────────
    // 3 correct (warmth, air, water) + 3 distractors = 6 cards, 3×2 grid
    // Correct cards use drawable icons for visual consistency with Pages 7/8.
    // Sunlight is a deliberate "wrong" answer — seeds germinate underground without light.
    private static final String[] GERM_EMOJI = { "",    "",   "",    "🍫", "🎵", ""   };
    private static final int[]    GERM_ICON  = {
            R.drawable.ic_need_warmth, R.drawable.ic_need_air, R.drawable.ic_need_water,
            0, 0, R.drawable.ic_need_sun
    };
    private static final boolean[] GERM_USES_ICON = { true, true, true, false, false, true };
    private static final int[]    GERM_LABEL = {
            R.string.card_warmth, R.string.card_air,       R.string.card_water,
            R.string.card_chocolate, R.string.card_music,  R.string.card_sun
    };
    private static final boolean[] GERM_NEED = { true, true, true, false, false, false };
    private static final int GERM_TOTAL = 3;

    // ── Round 2: plant needs ─────────────────────────────────────────
    // 4 correct (water, air, sun, nutrients) + 2 distractors = 6 cards, 3×2 grid
    // All 4 need cards use the same drawables as Pages 7/8 for icon continuity.
    private static final String[] CARD_EMOJI = { "",    "",    "",    "",    "🍬", "🧸" };
    private static final int[]    CARD_ICON  = {
            R.drawable.ic_need_water, R.drawable.ic_need_air,
            R.drawable.ic_need_sun,   R.drawable.ic_nutrients,
            0, 0
    };
    private static final boolean[] CARD_USES_ICON = { true, true, true, true, false, false };
    private static final int[] CARD_LABEL = {
            R.string.card_water, R.string.card_air, R.string.card_sun, R.string.card_nutrients,
            R.string.card_candy, R.string.card_toy
    };
    private static final boolean[] CARD_NEED = { true, true, true, true, false, false };
    private static final int NEEDS_TOTAL = 4;

    // ── Fields ───────────────────────────────────────────────────────

    private PageHost host;
    private AudioHelper audio;
    private Narrator narrator;
    private float density = 1f;

    private TextView    question, feedback;
    private LinearLayout slotsRow, tray, roundGerm, round2;
    private GridLayout  germCards, cards;
    private MaterialButton btnNext;

    private final FrameLayout[] slots   = new FrameLayout[5];
    private final ImageView[]   slotImg = new ImageView[5];
    private final TextView[]    slotNum = new TextView[5];

    private int  nextSlot   = 0;
    private int  germFound  = 0;
    private int  needsFound = 0;
    private boolean navigated;
    // Guards so transition callbacks only fire once even if both TTS and safety timer fire
    private boolean germStarted    = false;
    private boolean round2Started  = false;
    private boolean quizAdvanced   = false;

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
        return inflater.inflate(R.layout.fragment_page09_quiz, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AppState.get().currentPageIndex = 9;
        density  = getResources().getDisplayMetrics().density;
        audio    = new AudioHelper(requireContext());
        narrator = new Narrator(requireContext());
        narrator.attachDucking(audio, 0.18f, 0.04f);

        question  = view.findViewById(R.id.tv_q);
        feedback  = view.findViewById(R.id.tv_feedback);
        slotsRow  = view.findViewById(R.id.ll_slots);
        tray      = view.findViewById(R.id.ll_tray);
        roundGerm = view.findViewById(R.id.ll_round_germ);
        germCards = view.findViewById(R.id.gl_germ_cards);
        round2    = view.findViewById(R.id.ll_round2);
        cards     = view.findViewById(R.id.gl_cards);
        btnNext   = view.findViewById(R.id.btn_next);

        btnNext.setOnClickListener(v -> {
            if (navigated) return;
            navigated = true;
            if (narrator != null) narrator.stop();
            host.goToPage(10);
        });

        buildRound1();
    }

    // ── Round 1: order the life cycle ────────────────────────────────

    private void buildRound1() {
        int slotSz = dp(56);
        int m = dp(4), pad = dp(6);
        for (int i = 0; i < 5; i++) {
            FrameLayout slot = new FrameLayout(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(slotSz, slotSz);
            lp.setMargins(m, m, m, m);
            slot.setLayoutParams(lp);
            slot.setBackgroundResource(R.drawable.ui_quiz_slot);

            ImageView img = new ImageView(requireContext());
            img.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            img.setPadding(pad, pad, pad, pad);
            img.setVisibility(View.GONE);
            slot.addView(img);

            TextView num = new TextView(requireContext());
            FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.gravity = Gravity.CENTER;
            num.setLayoutParams(nlp);
            num.setText(String.valueOf(i + 1));
            num.setTextColor(0xFF7A8A6A);
            num.setTextSize(20f);
            num.setTypeface(num.getTypeface(), Typeface.BOLD);
            slot.addView(num);

            slotsRow.addView(slot);
            slots[i] = slot; slotImg[i] = img; slotNum[i] = num;
        }

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < 5; i++) order.add(i);
        Collections.shuffle(order);

        int tileW = dp(66), tileImg = dp(48), tm = dp(4), tpad = dp(5);
        for (final int idx : order) {
            LinearLayout tile = new LinearLayout(requireContext());
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(tileW,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(tm, tm, tm, tm);
            tile.setLayoutParams(lp);
            tile.setBackgroundResource(R.drawable.ui_quiz_card);
            tile.setPadding(tpad, tpad, tpad, tpad);
            tile.setContentDescription(getString(STAGE_LABEL[idx]));
            tile.setTag(idx);

            ImageView img = new ImageView(requireContext());
            img.setLayoutParams(new LinearLayout.LayoutParams(tileImg, tileImg));
            img.setImageResource(STAGE_ART[idx]);
            img.setAdjustViewBounds(true);
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            tile.addView(img);

            TextView label = new TextView(requireContext());
            label.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            label.setText(getString(STAGE_LABEL[idx]));
            label.setTextColor(0xFF2E5018);
            label.setTextSize(10f);
            label.setTypeface(label.getTypeface(), Typeface.BOLD);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(2);
            tile.addView(label);

            tile.setOnClickListener(v -> onTileTap(v, idx));
            tray.addView(tile);
        }
    }

    private void onTileTap(View tile, int idx) {
        if (idx == nextSlot) {
            slotNum[nextSlot].setVisibility(View.GONE);
            slotImg[nextSlot].setImageResource(STAGE_ART[idx]);
            slotImg[nextSlot].setVisibility(View.VISIBLE);
            slots[nextSlot].setBackgroundResource(R.drawable.ui_quiz_card_ok);
            popIn(slotImg[nextSlot]);
            tile.setOnClickListener(null);
            tile.animate().alpha(0f).scaleX(0.4f).scaleY(0.4f).setDuration(220)
                    .withEndAction(() -> tile.setVisibility(View.INVISIBLE)).start();
            if (audio != null) audio.playVoice(R.raw.sfx_correct_drop);
            nextSlot++;
            if (nextSlot >= 5) finishRound1();
        } else {
            wiggle(tile);
            if (audio != null) audio.playVoice(R.raw.sfx_wrong_drop);
            flash(R.string.page9_q1_hint);
        }
    }

    private void finishRound1() {
        flash(R.string.page9_q1_done);
        if (narrator != null) {
            narrator.speakUncleThen(getString(R.string.page9_q1_done), this::doStartRoundGerm);
        }
        // Safety: if TTS callback never fires, transition after 4 s
        slotsRow.postDelayed(this::doStartRoundGerm, 4000);
    }

    private void doStartRoundGerm() {
        if (germStarted || !isAdded()) return;
        germStarted = true;
        startRoundGerm();
    }

    // ── Round 1.5: what does a seed need to germinate? ───────────────

    private void startRoundGerm() {
        if (!isAdded()) return;
        slotsRow.setVisibility(View.GONE);
        tray.setVisibility(View.GONE);
        feedback.setVisibility(View.GONE);

        question.setText(getString(R.string.page9_q_germinate));
        if (narrator != null) narrator.speakUncle(getString(R.string.page9_q_germinate));

        buildGermCards();

        roundGerm.setVisibility(View.VISIBLE);
        roundGerm.setAlpha(0f);
        roundGerm.animate().alpha(1f).setDuration(280).start();
    }

    private void buildGermCards() {
        if (germCards == null) return;
        germCards.removeAllViews();

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < GERM_EMOJI.length; i++) order.add(i);
        Collections.shuffle(order);

        int cardW = dp(96), cm = dp(6), pad = dp(10);
        for (final int i : order) {
            LinearLayout card = new LinearLayout(requireContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(pad, pad, pad, pad);
            card.setBackgroundResource(R.drawable.ui_tile);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cardW;
            lp.setMargins(cm, cm, cm, cm);
            card.setLayoutParams(lp);

            if (GERM_USES_ICON[i]) {
                ImageView icon = new ImageView(requireContext());
                int iconSz = dp(40);
                icon.setLayoutParams(new LinearLayout.LayoutParams(iconSz, iconSz));
                icon.setImageResource(GERM_ICON[i]);
                icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                card.addView(icon);
            } else {
                TextView emo = new TextView(requireContext());
                emo.setText(GERM_EMOJI[i]);
                emo.setTextSize(34f);
                emo.setGravity(Gravity.CENTER);
                card.addView(emo);
            }

            TextView lab = new TextView(requireContext());
            lab.setText(getString(GERM_LABEL[i]));
            lab.setTextColor(0xFF2E5018);
            lab.setTextSize(14f);
            lab.setTypeface(lab.getTypeface(), Typeface.BOLD);
            lab.setGravity(Gravity.CENTER);
            card.addView(lab);

            final boolean need = GERM_NEED[i];
            card.setOnClickListener(v -> onGermCardTap(card, need));
            germCards.addView(card);
        }
    }

    private void onGermCardTap(LinearLayout card, boolean need) {
        if (need) {
            card.setOnClickListener(null);
            card.setBackgroundResource(R.drawable.ui_quiz_card_ok);
            popIn(card);
            if (audio != null) audio.playVoice(R.raw.sfx_correct_drop);
            germFound++;
            if (germFound >= GERM_TOTAL) finishRoundGerm();
        } else {
            wiggle(card);
            if (audio != null) audio.playVoice(R.raw.sfx_wrong_drop);
            flash(R.string.page9_q_germinate_wrong);
        }
    }

    private void finishRoundGerm() {
        flash(R.string.page9_q_germinate_done);
        if (narrator != null) {
            narrator.speakUncleThen(getString(R.string.page9_q_germinate_done), this::doStartRound2);
        }
        // Safety: if TTS callback never fires, transition after 5 s
        roundGerm.postDelayed(this::doStartRound2, 5000);
    }

    private void doStartRound2() {
        if (round2Started || !isAdded()) return;
        round2Started = true;
        startRound2();
    }

    // ── Round 2: what plants need ─────────────────────────────────────

    private void startRound2() {
        if (!isAdded()) return;
        roundGerm.setVisibility(View.GONE);
        feedback.setVisibility(View.GONE);

        question.setText(getString(R.string.page9_q2));
        if (narrator != null) narrator.speakUncle(getString(R.string.page9_q2));

        buildRound2Cards();

        round2.setVisibility(View.VISIBLE);
        round2.setAlpha(0f);
        round2.animate().alpha(1f).setDuration(280).start();
    }

    private void buildRound2Cards() {
        if (cards == null) return;
        cards.removeAllViews();

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < CARD_EMOJI.length; i++) order.add(i);
        Collections.shuffle(order);

        int cardW = dp(96), cm = dp(6), pad = dp(10);
        for (final int i : order) {
            LinearLayout card = new LinearLayout(requireContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(pad, pad, pad, pad);
            card.setBackgroundResource(R.drawable.ui_tile);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = cardW;
            lp.setMargins(cm, cm, cm, cm);
            card.setLayoutParams(lp);

            if (CARD_USES_ICON[i]) {
                ImageView icon = new ImageView(requireContext());
                int iconSz = dp(40);
                icon.setLayoutParams(new LinearLayout.LayoutParams(iconSz, iconSz));
                icon.setImageResource(CARD_ICON[i]);
                icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                card.addView(icon);
            } else {
                TextView emo = new TextView(requireContext());
                emo.setText(CARD_EMOJI[i]);
                emo.setTextSize(34f);
                emo.setGravity(Gravity.CENTER);
                card.addView(emo);
            }

            TextView lab = new TextView(requireContext());
            lab.setText(getString(CARD_LABEL[i]));
            lab.setTextColor(0xFF2E5018);
            lab.setTextSize(14f);
            lab.setTypeface(lab.getTypeface(), Typeface.BOLD);
            lab.setGravity(Gravity.CENTER);
            card.addView(lab);

            final boolean need = CARD_NEED[i];
            card.setOnClickListener(v -> onCardTap(card, need));
            cards.addView(card);
        }
    }

    private void onCardTap(LinearLayout card, boolean need) {
        if (need) {
            card.setOnClickListener(null);
            card.setBackgroundResource(R.drawable.ui_quiz_card_ok);
            popIn(card);
            if (audio != null) audio.playVoice(R.raw.sfx_correct_drop);
            needsFound++;
            if (needsFound >= NEEDS_TOTAL) finishQuiz();
        } else {
            wiggle(card);
            if (audio != null) audio.playVoice(R.raw.sfx_wrong_drop);
            flash(R.string.page9_q2_wrong);
        }
    }

    private void finishQuiz() {
        AppState.get().finalQuizScore = AppState.FINAL_QUIZ_QUESTION_COUNT;
        for (int i = 0; i < AppState.get().finalQuizAnswers.length; i++) {
            AppState.get().finalQuizAnswers[i] = true;
        }
        flash(R.string.page9_done);
        // Speak the result, then auto-advance — no Next button needed at story's end.
        if (narrator != null) {
            narrator.speakUncleThen(getString(R.string.page9_done), this::doAdvanceToEnd);
        }
        // Safety: advance after 5 s even if TTS never reports completion.
        if (cards != null) cards.postDelayed(this::doAdvanceToEnd, 5000);
    }

    private void doAdvanceToEnd() {
        if (quizAdvanced || !isAdded() || navigated) return;
        quizAdvanced = true;
        navigated = true;
        if (narrator != null) narrator.stop();
        host.goToPage(10);
    }

    // ── Shared effects ────────────────────────────────────────────────

    private void flash(int res) {
        if (feedback == null) return;
        feedback.setText(getString(res));
        feedback.setVisibility(View.VISIBLE);
        feedback.setAlpha(0f);
        feedback.animate().alpha(1f).setDuration(220).start();
    }

    private void popIn(View v) {
        v.setScaleX(0.4f); v.setScaleY(0.4f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(300)
                .setInterpolator(new OvershootInterpolator(3f)).start();
    }

    private void wiggle(View v) {
        float d = 8 * density;
        v.animate().translationX(-d).setDuration(60)
                .withEndAction(() -> v.animate().translationX(d).setDuration(60)
                        .withEndAction(() -> v.animate().translationX(0f).setDuration(60).start()).start()).start();
    }

    private int dp(int val) { return (int)(val * density); }

    // ── Lifecycle ─────────────────────────────────────────────────────

    @Override
    public void onResume() {
        super.onResume();
        if (audio != null) audio.playLoop(R.raw.bgm_quiz, 0.18f);
        if (narrator != null) narrator.speakUncle(getString(R.string.page9_q1));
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
        if (audio    != null) { audio.release();    audio    = null; }
        if (narrator != null) { narrator.shutdown(); narrator = null; }
        question = feedback = null;
        slotsRow = tray = roundGerm = round2 = null;
        germCards = cards = null;
        btnNext = null;
    }
}
