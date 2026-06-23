package com.example.bibo;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.example.bibo.pages.Page01TitleFragment;
import com.example.bibo.pages.Page02FarmArrivalFragment;
import com.example.bibo.pages.Page03PlantPartsFragment;
import com.example.bibo.pages.Page04QuizFragment;
import com.example.bibo.pages.Page05WhyPlantsFragment;
import com.example.bibo.pages.Page06TastingFragment;
import com.example.bibo.pages.Page07SimulationFragment;
import com.example.bibo.pages.Page08GrowthFragment;
import com.example.bibo.pages.Page09VideoFragment;
import com.example.bibo.pages.Page10RecapFragment;
import com.example.bibo.state.AppState;

/**
 * Single Activity that hosts every screen as a Fragment and owns all navigation.
 * See {@link PageHost} for why navigation lives here rather than in the fragments.
 */
public class MainActivity extends AppCompatActivity implements PageHost {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Only place the first page on a fresh launch (not on recreation).
        if (savedInstanceState == null) {
            goToPage(FIRST_PAGE);
        }
    }

    @Override
    public void goToPage(int pageNumber) {
        if (pageNumber < FIRST_PAGE || pageNumber > LAST_PAGE) {
            return; // ignore out-of-range; story ends at LAST_PAGE.
        }
        // NOTE: this always builds a fresh fragment instance. That's fine
        // today because the story is forward-only except Page 3 <-> Page 4
        // (whose progress already lives in AppState, so it survives the
        // rebuild correctly). If a path back to an EARLIER page is ever
        // added (e.g. revisiting Page 2's farm walk), that page's visual
        // progress (Bibo's position, etc.) will need to be saved into
        // AppState and read back on creation, since recreating the
        // fragment here will otherwise reset it to its starting state.
        AppState.get().currentPageIndex = pageNumber;
        showFragment(createPageFragment(pageNumber), false);
    }

    @Override
    public void goBack() {
        if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
            getSupportFragmentManager().popBackStack();
        }
    }

    private void showFragment(Fragment fragment, boolean addToBackStack) {
        FragmentTransaction tx = getSupportFragmentManager()
                .beginTransaction();
        // Gentle cross-fade so screens don't jump abruptly.
        tx.setCustomAnimations(R.anim.page_enter, R.anim.page_exit,
                R.anim.page_enter, R.anim.page_exit);
        tx.replace(R.id.nav_host_container, fragment);
        if (addToBackStack) {
            tx.addToBackStack(null);
        }
        tx.commit();
    }

    /** Factory mapping a page number to its fragment. Single source of truth for order. */
    private Fragment createPageFragment(int pageNumber) {
        switch (pageNumber) {
            case 1:  return new Page01TitleFragment();
            case 2:  return new Page02FarmArrivalFragment();
            case 3:  return new Page03PlantPartsFragment();
            case 4:  return new Page04QuizFragment();
            case 5:  return new Page05WhyPlantsFragment();
            case 6:  return new Page06TastingFragment();
            case 7:  return new Page07SimulationFragment();
            case 8:  return new Page08GrowthFragment();
            case 9:  return new Page09VideoFragment();
            case 10: return new Page10RecapFragment();
            default: return new Page01TitleFragment();
        }
    }
}
