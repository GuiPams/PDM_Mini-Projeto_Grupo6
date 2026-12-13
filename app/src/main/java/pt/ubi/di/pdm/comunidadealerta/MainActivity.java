package pt.ubi.di.pdm.comunidadealerta;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import pt.ubi.di.pdm.comunidadealerta.data.repository.OccurrenceRepository;
import pt.ubi.di.pdm.comunidadealerta.ui.CreateReportActivity;
import pt.ubi.di.pdm.comunidadealerta.ui.FeedFragment;
import pt.ubi.di.pdm.comunidadealerta.ui.MapFragment;
import pt.ubi.di.pdm.comunidadealerta.ui.ProfileFragment;
import pt.ubi.di.pdm.comunidadealerta.util.AuthUtils;

public class MainActivity extends AppCompatActivity {

    private static final String TAG_FEED = "tag_feed";
    private static final String TAG_MAP = "tag_map";
    private static final String TAG_PROFILE = "tag_profile";
    private static final String KEY_ACTIVE_TAG = "active_tag";

    private String activeTag = TAG_FEED;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (savedInstanceState != null) {
            activeTag = savedInstanceState.getString(KEY_ACTIVE_TAG, TAG_FEED);
        }

        BottomNavigationView bottomNavView = findViewById(R.id.bottom_navigation);
        FloatingActionButton fab = findViewById(R.id.fab_add_report);
        android.view.View fragmentContainer = findViewById(R.id.fragment_container);

        Runnable syncBottomOffsets = () -> {
            int navHeight = bottomNavView.getHeight();
            if (navHeight <= 0) return;

            int baseMargin = (int) (16 * getResources().getDisplayMetrics().density);

            CoordinatorLayout.LayoutParams containerParams =
                    (CoordinatorLayout.LayoutParams) fragmentContainer.getLayoutParams();
            if (containerParams.bottomMargin != navHeight) {
                containerParams.bottomMargin = navHeight;
                fragmentContainer.setLayoutParams(containerParams);
            }

            CoordinatorLayout.LayoutParams fabParams =
                    (CoordinatorLayout.LayoutParams) fab.getLayoutParams();
            int targetFabMargin = navHeight + baseMargin;
            if (fabParams.bottomMargin != targetFabMargin) {
                fabParams.bottomMargin = targetFabMargin;
                fab.setLayoutParams(fabParams);
            }
        };

        bottomNavView.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if ((bottom - top) != (oldBottom - oldTop)) {
                syncBottomOffsets.run();
            }
        });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets statusInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout());
            Insets navInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars());

            v.setPadding(0, statusInsets.top, 0, 0);
            bottomNavView.setPadding(0, 0, 0, navInsets.bottom);
            bottomNavView.post(syncBottomOffsets);

            return insets;
        });

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        BottomNavigationView bottomNav = findViewById(R.id.bottom_navigation);
        FloatingActionButton fabAddReport = findViewById(R.id.fab_add_report);

        bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_feed) {
                switchFragment(TAG_FEED);
                return true;
            } else if (itemId == R.id.nav_map) {
                switchFragment(TAG_MAP);
                return true;
            } else if (itemId == R.id.nav_profile) {
                switchFragment(TAG_PROFILE);
                return true;
            }
            return false;
        });

        fabAddReport.setOnClickListener(v -> {
            if (!OccurrenceRepository.getInstance(MainActivity.this).isLoggedIn()) {
                AuthUtils.showAuthPromptDialog(MainActivity.this, "Para publicar uma nova ocorrência, precisas de iniciar sessão ou criar conta.");
            } else {
                startActivity(new Intent(MainActivity.this, CreateReportActivity.class));
            }
        });

        // Default Fragment
        if (savedInstanceState == null) {
            switchFragment(TAG_FEED);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_ACTIVE_TAG, activeTag);
    }

    private void switchFragment(String targetTag) {
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction tx = fm.beginTransaction();

        Fragment current = fm.findFragmentByTag(activeTag);
        if (current != null && !activeTag.equals(targetTag)) {
            tx.hide(current);
        }

        Fragment target = fm.findFragmentByTag(targetTag);
        if (target == null) {
            if (TAG_MAP.equals(targetTag)) {
                target = new MapFragment();
            } else if (TAG_PROFILE.equals(targetTag)) {
                target = new ProfileFragment();
            } else {
                target = new FeedFragment();
            }
            tx.add(R.id.fragment_container, target, targetTag);
        } else {
            tx.show(target);
        }

        activeTag = targetTag;
        tx.commit();
    }
}
