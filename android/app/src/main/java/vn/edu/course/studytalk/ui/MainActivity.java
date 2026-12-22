package vn.edu.course.studytalk.ui;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import vn.edu.course.studytalk.ui.account.AccountViewModel;
import vn.edu.course.studytalk.ui.groups.GroupRealtimeViewModel;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.databinding.ActivityMainBinding;
import vn.edu.course.studytalk.ui.account.AccountFragment;
import vn.edu.course.studytalk.ui.chat.ChatFragment;
import vn.edu.course.studytalk.ui.contacts.ContactsFragment;
import vn.edu.course.studytalk.ui.contacts.ContactsViewModel;
import vn.edu.course.studytalk.ui.groups.GroupsFragment;
import vn.edu.course.studytalk.ui.feed.FeedFragment;
import vn.edu.course.studytalk.ui.call.CallActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private AccountViewModel account;
    private GroupRealtimeViewModel realtime;
    private AccountViewModel.Session previousSession;
    private boolean preserveNavigation;
    private String pendingFeedDraft;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewModelProvider models = new ViewModelProvider(this);
        account = models.get(AccountViewModel.class);
        preserveNavigation = savedInstanceState != null;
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
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            getSupportFragmentManager().popBackStackImmediate(null,
                    androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE);
            int id = item.getItemId();
            Fragment fragment;
            if (id == R.id.nav_feed) {
                fragment = FeedFragment.withDraft(pendingFeedDraft);
                pendingFeedDraft = null;
            }
            else if (id == R.id.nav_account) fragment = new AccountFragment();
            else if (id == R.id.nav_contacts) fragment = new ContactsFragment();
            else if (id == R.id.nav_chat) fragment = new ChatFragment();
            else if (id == R.id.nav_groups) fragment = new GroupsFragment();
            else return false;
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, fragment).commit();
            return true;
        });
        if (savedInstanceState == null) {
            binding.bottomNavigation.setSelectedItemId(R.id.nav_account);
            getSupportFragmentManager().executePendingTransactions();
            if (getSupportFragmentManager().findFragmentById(R.id.fragment_container) == null) {
                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.fragment_container, new AccountFragment()).commit();
            }
        }
        account.session().observe(this, session -> {
            contacts.onSessionChanged(session);
            realtime.setActive(session.allowsData());
            if (!preserveNavigation && shouldOpenHome(previousSession, session)) {
                binding.bottomNavigation.setSelectedItemId(R.id.nav_feed);
            }
            previousSession = session;
            if (session != AccountViewModel.Session.CHECKING) preserveNavigation = false;
        });
    }

    static boolean shouldOpenHome(AccountViewModel.Session previous, AccountViewModel.Session current) {
        return current == AccountViewModel.Session.VALID &&
                (previous == null || previous == AccountViewModel.Session.CHECKING ||
                 previous == AccountViewModel.Session.SIGNED_OUT || previous == AccountViewModel.Session.REJECTED);
    }

    public void openContacts() {
        binding.bottomNavigation.setSelectedItemId(R.id.nav_contacts);
    }

    public void shareAiToFeed(String text) {
        pendingFeedDraft = text;
        binding.bottomNavigation.setSelectedItemId(R.id.nav_feed);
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
