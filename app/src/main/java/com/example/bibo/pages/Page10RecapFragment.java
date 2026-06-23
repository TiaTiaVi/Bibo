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

import com.google.android.material.button.MaterialButton;

import com.example.bibo.PageHost;
import com.example.bibo.R;
import com.example.bibo.audio.AudioHelper;
import com.example.bibo.audio.Narrator;
import com.example.bibo.state.AppState;

import java.util.Random;

/**
 * Page 10 — Celebration finish.
 *
 * <p>A happy "You did it!" screen: a gold-star award, a proud Bibo, a short recap
 * of everything learned, falling confetti, and a Play Again button that resets all
 * progress and returns to Page 1.
 */
public class Page10RecapFragment extends Fragment {

    private static final int[] CONFETTI = {
            0xFFF2A33D, 0xFF5AA23E, 0xFFEF6FA6, 0xFF4F86D6, 0xFFFFD24A, 0xFFE8533B
    };

    private PageHost host;
    private AudioHelper audio;
    private Narrator narrator;
    private ViewGroup root;
    private float density = 1f;
    private boolean navigated;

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
        return inflater.inflate(R.layout.fragment_page10_finish, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AppState.get().currentPageIndex = 10;
        density = getResources().getDisplayMetrics().density;
        audio = new AudioHelper(requireContext());
        narrator = new Narrator(requireContext());
        narrator.attachDucking(audio, 0.22f, 0.04f);
        root = (ViewGroup) view.findViewById(R.id.page10_root);

        ImageView award = view.findViewById(R.id.img_award);
        award.setScaleX(0.3f); award.setScaleY(0.3f);
        award.animate().scaleX(1f).scaleY(1f).setStartDelay(200).setDuration(560)
                .setInterpolator(new OvershootInterpolator(3f)).start();
        bob(view.findViewById(R.id.img_bibo10));

        view.findViewById(R.id.btn_replay).setOnClickListener(v -> {
            if (navigated) return;
            navigated = true;
            if (narrator != null) narrator.stop();
            AppState.get().reset();
            host.goToPage(1);
        });

        root.postDelayed(this::confetti, 350);
    }

    private void bob(View v) {
        v.animate().translationY(-10 * density).setDuration(900).withEndAction(new Runnable() {
            @Override public void run() {
                if (!isAdded()) return;
                float to = v.getTranslationY() < -5 ? 0f : -10 * density;
                v.animate().translationY(to).setDuration(900).withEndAction(this).start();
            }
        }).start();
    }

    private void confetti() {
        if (root == null) return;
        Random rnd = new Random();
        int sz = (int) (13 * density);
        for (int i = 0; i < 22; i++) {
            final View p = new View(requireContext());
            p.setBackgroundColor(CONFETTI[i % CONFETTI.length]);
            p.setLayoutParams(new ViewGroup.LayoutParams(sz, sz));
            root.addView(p);
            p.setX(root.getWidth() * (0.1f + 0.8f * rnd.nextFloat()));
            p.setY(-sz);
            p.setRotation(rnd.nextInt(360));
            p.animate()
                    .translationYBy(root.getHeight() + sz)
                    .translationXBy((rnd.nextFloat() - 0.5f) * 180f)
                    .rotationBy(360 + rnd.nextInt(360))
                    .setStartDelay(rnd.nextInt(900))
                    .setDuration(1700 + rnd.nextInt(900))
                    .withEndAction(() -> { if (root != null) root.removeView(p); })
                    .start();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (audio != null) audio.playLoop(R.raw.bgm_title, 0.22f);
        if (narrator != null) narrator.speakBibo(getString(R.string.page10_vo));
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
    }
}
