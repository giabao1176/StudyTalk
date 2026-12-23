package vn.edu.course.studytalk.ui;

import android.os.Bundle;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import vn.edu.course.studytalk.ui.assistant.AssistantFragment;
import vn.edu.course.studytalk.ui.profile.ProfileFragment;
import vn.edu.course.studytalk.ui.profile.ProfileModel;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.navigation.NavigationBarView;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.databinding.ActivityMainBinding;
import vn.edu.course.studytalk.ui.account.AccountFragment;
import vn.edu.course.studytalk.ui.account.AccountViewModel;
import vn.edu.course.studytalk.ui.chat.ChatFragment;
import vn.edu.course.studytalk.ui.contacts.ContactsFragment;
import vn.edu.course.studytalk.ui.contacts.ContactsViewModel;
import vn.edu.course.studytalk.ui.feed.FeedFragment;
import vn.edu.course.studytalk.ui.call.CallActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import vn.edu.course.studytalk.ui.groups.GroupRealtimeViewModel;
import vn.edu.course.studytalk.ui.groups.GroupsFragment;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private AccountViewModel account;
    private GroupRealtimeViewModel realtime;
    private AccountViewModel.Session previousSession;
    private boolean preserveNavigation;
    private ProfileModel profiles;
    private boolean updatingTab;
    private int current;
    private String pendingFeedDraft;
    private boolean keyboardVisible;

    private boolean inRoom;

    public void showChatRoom(boolean open) {
        if (inRoom != open) {
            inRoom = open;
            updateNavigation();
        }
    }

    private void updateNavigation() {
        AccountViewModel.Session session = account.session().getValue();
        boolean signedOut = session == null || !session.allowsData();
        binding.fragmentContainer.setVisibility(session == AccountViewModel.Session.CHECKING ? View.INVISIBLE : View.VISIBLE);
        int visibility = signedOut || keyboardVisible || inRoom || getSupportFragmentManager().getBackStackEntryCount() > 0 ? View.GONE : View.VISIBLE;
        binding.bottomNavigation.setVisibility(visibility);
        binding.navDivider.setVisibility(View.GONE);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(R.style.Theme_StudyTalk);
        getDelegate().setLocalNightMode(getSharedPreferences("loop.appearance", MODE_PRIVATE)
                .getInt("night", androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        vn.edu.course.studytalk.ui.common.StudyMotion.roundGlass(binding.bottomNavigation);
        ViewModelProvider models = new ViewModelProvider(this);
        account = models.get(AccountViewModel.class);
        profiles = models.get(ProfileModel.class);
        preserveNavigation = savedInstanceState != null;
        if (preserveNavigation) current = savedInstanceState.getInt("loop.tab");
        realtime = models.get(GroupRealtimeViewModel.class);
        ContactsViewModel contacts = ContactsViewModel.from(this);
        realtime.onRejected(account::recheckSession);
        realtime.call().observe(this, invitation -> {
            if (invitation != null && account.session().getValue() == AccountViewModel.Session.VALID && !isFinishing()) {
                new MaterialAlertDialogBuilder(this).setTitle(R.string.call_title).setMessage(R.string.call_invitation)
                        .setNegativeButton(R.string.call_decline, (dialog, which) -> {})
                        .setPositiveButton(R.string.call_join, (dialog, which) -> CallActivity.join(this, invitation.conversationId, invitation.callId)).show();
            }
        });
        realtime.onProfile(profiles::invalidate);
        realtime.state().observe(this, status -> {
            if (status == vn.edu.course.studytalk.data.groups.GroupRealtime.State.SYNCED)
                profiles.reconnected();
        });
        android.content.res.Configuration config = getResources().getConfiguration();
        if (config.fontScale > 1.2f || config.screenWidthDp < 350) {
            binding.bottomNavigation.setLabelVisibilityMode(NavigationBarView.LABEL_VISIBILITY_SELECTED);
        }
        // MainActivity owns system and keyboard padding. Do not pad the navigation bar twice.
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNavigation, (v, insets) -> insets);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int ime = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            keyboardVisible = ime > bars.bottom;
            updateNavigation();
            view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime));
            return insets;
        });

        getSupportFragmentManager().addOnBackStackChangedListener(this::updateNavigation);
        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            if (updatingTab) return true;
            if (!account.session().getValue().allowsData()) return false;
            return selectTab(item.getItemId());
        });
        binding.bottomNavigation.setOnItemReselectedListener(item -> {
            if (!updatingTab && account.session().getValue().allowsData()) selectTab(item.getItemId());
        });
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                FragmentManager fm = getSupportFragmentManager();
                if (fm.getBackStackEntryCount() > 0) fm.popBackStack();
                else if (current != 0 && current != R.id.nav_feed) go(R.id.nav_feed);
                else {
                    setEnabled(false);
                    try { getOnBackPressedDispatcher().onBackPressed(); }
                    finally { setEnabled(true); }
                }
            }
        });
        account.session().observe(this, session -> {
            contacts.onSessionChanged(session);
            profiles.session(account.accountId(), account::recheckSession);
            updateNavigation();
            realtime.setActive(session.allowsData());
            if (session == AccountViewModel.Session.CHECKING) return;
            if (!session.allowsData()) {
                pendingFeedDraft = null;
                showLogin();
            } else if (current == 0 || (!preserveNavigation && shouldOpenHome(previousSession, session))) {
                go(R.id.nav_feed);
            } else {
                mark(current);
            }
            previousSession = session;
            preserveNavigation = false;
        });
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("loop.tab", current);
        super.onSaveInstanceState(out);
    }

    private void mark(int id) {
        updatingTab = true;
        binding.bottomNavigation.setSelectedItemId(id);
        binding.bottomNavigation.select(id);
        updatingTab = false;
    }

    public void go(int id) {
        if (selectTab(id)) mark(id);
    }

    public void startPost() {
        go(R.id.nav_feed);
        Fragment target = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (target instanceof FeedFragment) ((FeedFragment) target).createPost();
    }

    private void showLogin() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isStateSaved()) return;
        fm.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        if (current == 0 && fm.findFragmentById(R.id.fragment_container) instanceof AccountFragment) return;
        FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
        for (int id : tabs()) {
            Fragment old = fm.findFragmentByTag("tab." + id);
            if (old != null) tx.remove(old);
        }
        current = 0;
        tx.replace(R.id.fragment_container, new AccountFragment(), "login").commitNow();
    }

    private int[] tabs() {
        return new int[]{R.id.nav_feed, R.id.nav_chat, R.id.nav_ai, R.id.nav_groups, R.id.nav_account};
    }

    private Fragment root(int id) {
        if (id == R.id.nav_chat) return new ChatFragment();
        if (id == R.id.nav_groups) return new GroupsFragment();
        if (id == R.id.nav_ai) return new AssistantFragment();
        if (id == R.id.nav_account) return ProfileFragment.create(null);
        return new FeedFragment();
    }

    // Detaching retains the tab's ViewModel and saved view hierarchy without hidden live views.
    private boolean selectTab(int id) {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isStateSaved() || !account.session().getValue().allowsData()) return false;
        fm.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        Fragment visible = fm.findFragmentById(R.id.fragment_container);
        String tag = "tab." + id;
        Fragment next = fm.findFragmentByTag(tag);
        if (next == null) next = root(id);
        if (visible != next) {
            FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
            if (android.animation.ValueAnimator.areAnimatorsEnabled()) tx.setCustomAnimations(R.anim.study_enter, 0);
            if (visible instanceof AccountFragment) tx.remove(visible);
            else if (visible != null) tx.detach(visible);
            if (next.isDetached()) tx.attach(next);
            else tx.add(R.id.fragment_container, next, tag);
            tx.setPrimaryNavigationFragment(next).commitNow();
        }
        current = id;
        binding.bottomNavigation.select(id);
        if (next instanceof FeedFragment && pendingFeedDraft != null) {
            ((FeedFragment) next).composeAi(pendingFeedDraft);
            pendingFeedDraft = null;
        }
        return true;
    }

    public void detail(Fragment fragment) {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isStateSaved() || !account.session().getValue().allowsData()) return;
        FragmentTransaction detail = fm.beginTransaction().setReorderingAllowed(true);
        if (android.animation.ValueAnimator.areAnimatorsEnabled())
            detail.setCustomAnimations(R.anim.study_enter, 0, R.anim.study_enter, 0);
        detail.replace(R.id.fragment_container, fragment)
                .setPrimaryNavigationFragment(fragment).addToBackStack(null).commit();
    }

    public void openProfile(String user) {
        if (user != null) detail(ProfileFragment.create(user));
    }

    static boolean shouldOpenHome(AccountViewModel.Session previous, AccountViewModel.Session current) {
        return current == AccountViewModel.Session.VALID &&
                (previous == null || previous == AccountViewModel.Session.CHECKING ||
                 previous == AccountViewModel.Session.SIGNED_OUT || previous == AccountViewModel.Session.REJECTED);
    }

    public void openContacts() {
        detail(new ContactsFragment());
    }

    public void shareAiToFeed(String text) {
        pendingFeedDraft = text;
        go(R.id.nav_feed);
    }

    @Override protected void onStart() {
        super.onStart();
        realtime.setActive(account.session().getValue().allowsData());
    }

    @Override protected void onStop() {
        if (!isChangingConfigurations()) realtime.setActive(false);
        super.onStop();
    }
}
