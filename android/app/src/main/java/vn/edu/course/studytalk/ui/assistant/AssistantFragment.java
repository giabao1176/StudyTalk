package vn.edu.course.studytalk.ui.assistant;

import android.app.Dialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import vn.edu.course.studytalk.ui.groups.GroupsInsets;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.MainActivity;
import vn.edu.course.studytalk.databinding.FragmentAssistantBinding;
import vn.edu.course.studytalk.ui.account.AccountViewModel;
import vn.edu.course.studytalk.ui.assistant.AssistantViewModel.State;

public final class AssistantFragment extends Fragment {
    private FragmentAssistantBinding binding;
    private AssistantViewModel model;
    private AnswerAdapter answers;

    @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent,
                                       @Nullable Bundle saved) {
        binding = FragmentAssistantBinding.inflate(inflater, parent, false);
        GroupsInsets.apply(binding.getRoot());
        binding.aiBox.setLengthCounter(text -> Character.codePointCount(text, 0, text.length()));
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        AccountViewModel account = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        model = new ViewModelProvider(this, AssistantViewModel.factory(requireContext(),
                account::recheckSession)).get(AssistantViewModel.class);
        answers = new AnswerAdapter(entry -> ((MainActivity) requireActivity()).shareAiToFeed(
                getString(R.string.feed_ai_draft, entry.question, entry.answer)));
        binding.aiHistoryList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.aiHistoryList.setItemAnimator(null);
        binding.aiHistoryList.setAdapter(answers);
        binding.aiBack.setOnClickListener(button -> getParentFragmentManager().popBackStack());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { getParentFragmentManager().popBackStack(); }
        });
        binding.aiSend.setOnClickListener(button -> {
            requireContext().getSystemService(InputMethodManager.class)
                    .hideSoftInputFromWindow(button.getWindowToken(), 0);
            model.send();
        });
        binding.aiRefresh.setOnClickListener(button -> model.refresh());
        binding.aiOlder.setOnClickListener(button -> {
            binding.aiScroll.scrollTo(0, binding.aiHistoryList.getTop());
            model.older();
        });
        binding.aiRetry.setOnClickListener(button -> model.retry());
        binding.aiClear.setOnClickListener(button -> new ConfirmClear().showNow(getChildFragmentManager(), "clear"));
        binding.aiInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) { model.edit(text.toString(), model.mode()); }
        });
        binding.aiModes.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            String task = id == R.id.ai_quiz ? "quiz" : id == R.id.ai_summarize ? "summarize" : "explain";
            model.edit(model.draft(), task);
            showHint();
        });
        account.session().observe(getViewLifecycleOwner(), session -> model.session(session.allowsData()));
        model.state().observe(getViewLifecycleOwner(), this::render);
    }

    private void showHint() {
        binding.aiBox.setHint(getString("quiz".equals(model.mode()) ? R.string.ai_hint_quiz
                : "summarize".equals(model.mode()) ? R.string.ai_hint_summarize : R.string.ai_hint_explain));
    }

    private void render(State status) {
        boolean active = model.signedIn() && !model.busy();
        boolean canAsk = active && model.source() != null && !"disabled".equals(model.source());
        binding.aiNotice.setVisibility(model.source() == null ? View.GONE : View.VISIBLE);
        binding.aiNotice.setText("mock".equals(model.source()) ? R.string.ai_demo :
                "openai".equals(model.source()) ? R.string.ai_privacy : R.string.ai_disabled);
        binding.aiModes.check("quiz".equals(model.mode()) ? R.id.ai_quiz :
                "summarize".equals(model.mode()) ? R.id.ai_summarize : R.id.ai_explain);
        showHint();
        for (int i = 0; i < binding.aiModes.getChildCount(); i++) {
            binding.aiModes.getChildAt(i).setEnabled(canAsk);
        }
        binding.aiBox.setEnabled(canAsk);
        if (!model.draft().contentEquals(binding.aiInput.getText())) binding.aiInput.setText(model.draft());
        binding.aiSend.setEnabled(canAsk);
        binding.aiProgress.setVisibility(model.busy() ? View.VISIBLE : View.GONE);
        binding.aiStatus.setVisibility(status.message == 0 ? View.GONE : View.VISIBLE);
        if (status.message != 0) {
            binding.aiStatus.setText(status.message);
            binding.aiStatus.setTextColor(com.google.android.material.color.MaterialColors.getColor(
                    binding.aiStatus, model.busy() || status == State.SIGNED_OUT
                            ? com.google.android.material.R.attr.colorOnSurfaceVariant
                            : androidx.appcompat.R.attr.colorError));
        }
        binding.aiRetry.setVisibility(model.canRetry() ? View.VISIBLE : View.GONE);
        binding.aiRefresh.setEnabled(active);
        binding.aiClear.setEnabled(active && !model.rows().isEmpty());
        binding.aiOlder.setVisibility(model.hasOlder() ? View.VISIBLE : View.GONE);
        binding.aiOlder.setEnabled(active);
        binding.aiEmpty.setVisibility(status == State.READY && model.rows().isEmpty() ? View.VISIBLE : View.GONE);
        binding.aiHistoryList.setVisibility(model.signedIn() ? View.VISIBLE : View.GONE);
        answers.submitList(model.rows().isEmpty() ? null : model.rows());
        if (!model.signedIn()) {
            Fragment confirm = getChildFragmentManager().findFragmentByTag("clear");
            if (confirm instanceof DialogFragment) ((DialogFragment) confirm).dismissAllowingStateLoss();
        }
    }

    public static final class ConfirmClear extends DialogFragment {
        @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle saved) {
            return new MaterialAlertDialogBuilder(new android.view.ContextThemeWrapper(
                    requireContext(), R.style.Theme_StudyTalk_Groups))
                    .setTitle(R.string.ai_clear).setMessage(R.string.ai_confirm)
                    .setNegativeButton(R.string.ai_cancel, null)
                    .setPositiveButton(R.string.ai_delete, (dialog, which) -> {
                        AssistantFragment screen = (AssistantFragment) requireParentFragment();
                        if (screen.model.signedIn() && !screen.model.rows().isEmpty()) screen.model.clearConfirmed();
                    }).create();
        }
    }

    @Override public void onDestroyView() {
        binding.aiHistoryList.setAdapter(null);
        binding = null;
        answers = null;
        super.onDestroyView();
    }
}
