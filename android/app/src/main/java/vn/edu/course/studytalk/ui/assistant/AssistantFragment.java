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

import vn.edu.course.studytalk.ui.common.GlassDialog;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.databinding.FragmentAssistantBinding;
import vn.edu.course.studytalk.ui.MainActivity;
import vn.edu.course.studytalk.ui.account.AccountViewModel;
import vn.edu.course.studytalk.ui.assistant.AssistantViewModel.State;
import vn.edu.course.studytalk.ui.common.CompactEditor;
import vn.edu.course.studytalk.ui.groups.GroupsInsets;

public final class AssistantFragment extends Fragment {
    private FragmentAssistantBinding binding;
    private AssistantViewModel model;
    private AnswerAdapter answers;
    private OnBackPressedCallback historyBack;
    private androidx.appcompat.app.AlertDialog documentNotice;
    private final androidx.activity.result.ActivityResultLauncher<String[]> documentPicker =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
                    uri -> {
                        if (model != null && isAdded()) model.document(requireContext(), uri);
                    });

    @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent,
                                       @Nullable Bundle saved) {
        binding = FragmentAssistantBinding.inflate(inflater, parent, false);
        GroupsInsets.apply(binding.aiScroll);
        CompactEditor.attach(binding.getRoot(), binding.aiInput, binding.aiHeader);
        binding.aiBox.setLengthCounter(text -> Character.codePointCount(text, 0, text.length()));
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle saved) {
        AccountViewModel account = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        model = new ViewModelProvider(this, AssistantViewModel.factory(requireContext(),
                account::recheckSession)).get(AssistantViewModel.class);
        answers = new AnswerAdapter(entry -> ((MainActivity) requireActivity()).shareAiToFeed(
                getString(R.string.feed_ai_draft, entry.question, entry.answer)), entry -> {
            if (model.busy() || !model.rows().contains(entry) || getChildFragmentManager().isStateSaved()
                    || getChildFragmentManager().findFragmentByTag("practice") != null) return;
            PracticeDialog.open(entry).showNow(getChildFragmentManager(), "practice");
        });
        binding.aiHistoryList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.aiHistoryList.setItemAnimator(null);
        binding.aiHistoryList.setAdapter(answers);
        vn.edu.course.studytalk.ui.common.StudyMotion.roundGlass(binding.aiComposer);
        historyBack = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() { history(false); }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), historyBack);
        binding.aiHistory.setOnClickListener(button -> history(!historyBack.isEnabled()));
        binding.aiSuggestion.setOnClickListener(button -> {
            if (!model.draft().isEmpty()) return;
            binding.aiInput.setText(binding.aiSuggestion.getText());
            binding.aiInput.setSelection(binding.aiInput.length());
            binding.aiInput.requestFocus();
        });
        binding.aiDocument.setOnClickListener(button -> {
            documentNotice = new GlassDialog(requireContext())
                    .setTitle(R.string.ai_attach_note).setMessage(R.string.ai_import_info)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.ai_select_txt, (dialog, which) -> {
                        if (model.beginDocument()) documentPicker.launch(new String[]{"text/plain"});
                    }).show();
        });
        binding.aiSend.setOnClickListener(button -> {
            requireContext().getSystemService(InputMethodManager.class)
                    .hideSoftInputFromWindow(button.getWindowToken(), 0);
            model.send();
        });
        binding.aiRefresh.setOnClickListener(button -> {
            history(false);
            model.refresh();
        });
        binding.aiOlder.setOnClickListener(button -> {
            binding.aiScroll.scrollTo(0, binding.aiHistoryList.getTop());
            model.older();
        });
        binding.aiRetry.setOnClickListener(button -> {
            if (model.state().getValue() == State.ASKING) model.cancelQuestion();
            else model.retry();
        });
        binding.aiClear.setOnClickListener(button -> new ConfirmClear().showNow(getChildFragmentManager(), "clear"));
        binding.aiInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) { model.edit(text.toString(), model.mode());
                binding.aiSuggestion.setVisibility(text.length() == 0 && model.rows().isEmpty()
                        ? View.VISIBLE : View.GONE);
            }
        });
        binding.aiModes.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            String task = id == R.id.ai_quiz ? "quiz" : id == R.id.ai_summarize ? "summarize" : "explain";
            model.edit(model.draft(), task);
            showHint();
        });
        account.session().observe(getViewLifecycleOwner(), session -> {
            model.bindOwner(requireContext(), account.accountId());
            model.session(session.allowsData());
        });
        model.state().observe(getViewLifecycleOwner(), this::render);
    }

    private void showHint() {
        binding.aiSuggestion.setText("quiz".equals(model.mode()) ? R.string.study_try_quiz
                : "summarize".equals(model.mode()) ? R.string.study_try_summary : R.string.study_try_explain);
        binding.aiInput.setHint(getString("quiz".equals(model.mode()) ? R.string.ai_hint_quiz
                : "summarize".equals(model.mode()) ? R.string.ai_hint_summarize : R.string.ai_hint_explain));
    }

    public void reviewDraft(String text) {
        if (binding == null || !model.reviewDraft(text)) {
            android.widget.Toast.makeText(requireContext(), R.string.ai_draft_kept,
                    android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        history(false);
        render(model.state().getValue());
        binding.aiInput.setSelection(binding.aiInput.length());
    }

    private void history(boolean open) {
        if (open) {
            requireContext().getSystemService(InputMethodManager.class)
                    .hideSoftInputFromWindow(binding.aiInput.getWindowToken(), 0);
            binding.aiInput.clearFocus();
        }
        historyBack.setEnabled(open);
        binding.aiHistory.setImageResource(open ? R.drawable.loop_close : R.drawable.ic_loop_history);
        int label = open ? R.string.loop_close : R.string.ai_history;
        binding.aiHistory.setContentDescription(getString(label));
        binding.aiHistory.setTooltipText(getString(label));
        binding.aiLibrary.setVisibility(open ? View.VISIBLE : View.GONE);
        binding.aiScroll.setVisibility(open ? View.GONE : View.VISIBLE);
        binding.aiComposer.setVisibility(open ? View.GONE : View.VISIBLE);
        if (!open) binding.aiTopics.removeAllViews();
        if (open) {
            binding.aiLibrary.scrollTo(0, 0);
            topics();
        }
    }

    private void topics() {
        binding.aiTopics.removeAllViews();
        binding.aiEmpty.setVisibility(model.rows().isEmpty() ? View.VISIBLE : View.GONE);
        for (vn.edu.course.studytalk.data.assistant.AssistantRepository.Entry entry : model.rows()) {
            android.widget.TextView topic = (android.widget.TextView) getLayoutInflater()
                    .inflate(R.layout.item_ai_topic, binding.aiTopics, false);
            String title = entry.question;
            if (model.mark(entry, "review") == 1) title = getString(R.string.ai_review_mark, title);
            if (model.mark(entry, "favorite") == 1) title = getString(R.string.ai_saved_mark, title);
            topic.setText(title);
            topic.setOnClickListener(view -> {
                history(false);
                binding.aiScroll.post(() -> {
                    if (binding == null) return;
                    int index = answers.getCurrentList().indexOf(entry);
                    if (index < 0) return;
                    View row = binding.aiHistoryList.getLayoutManager().findViewByPosition(index);
                    if (row != null) binding.aiScroll.smoothScrollTo(0, binding.aiHistoryList.getTop() + row.getTop());
                });
            });
            binding.aiTopics.addView(topic);
        }
    }

    private void render(State status) {
        boolean active = model.signedIn() && !model.busy();
        boolean canAsk = active && model.source() != null && !"disabled".equals(model.source());
        boolean mock = "mock".equals(model.source());
        binding.aiBadge.setVisibility(mock ? View.VISIBLE : View.GONE);
        answers.setMockHeader(mock);
        binding.aiNotice.setVisibility(mock || model.source() == null ? View.GONE : View.VISIBLE);
        binding.aiNotice.setText("mock".equals(model.source()) ? R.string.loop_mock :
                "openai".equals(model.source()) ? R.string.ai_privacy : R.string.ai_disabled);
        binding.aiModes.check("quiz".equals(model.mode()) ? R.id.ai_quiz :
                "summarize".equals(model.mode()) ? R.id.ai_summarize : R.id.ai_explain);
        showHint();
        for (int i = 0; i < binding.aiModes.getChildCount(); i++) {
            binding.aiModes.getChildAt(i).setEnabled(canAsk);
        }
        binding.aiBox.setEnabled(canAsk);
        if (!model.draft().contentEquals(binding.aiInput.getText())) binding.aiInput.setText(model.draft());
        if (canAsk && !binding.aiSend.isEnabled()) {
            vn.edu.course.studytalk.ui.common.StudyMotion.appear(binding.aiSend);
        }
        binding.aiSend.setEnabled(canAsk);
        binding.aiDocument.setEnabled(canAsk);
        if (!active && documentNotice != null) documentNotice.dismiss();
        binding.aiSuggestion.setEnabled(canAsk);
        binding.aiSuggestion.setVisibility(canAsk && model.rows().isEmpty() && model.draft().isEmpty()
                ? View.VISIBLE : View.GONE);
        binding.aiClear.setVisibility(model.rows().isEmpty() ? View.GONE : View.VISIBLE);
        binding.aiProgress.setVisibility(model.busy() ? View.VISIBLE : View.GONE);
        binding.aiStatus.setVisibility(status.message == 0 ? View.GONE : View.VISIBLE);
        if (status.message != 0) {
            binding.aiStatus.setText(status.message);
            binding.aiStatus.setTextColor(com.google.android.material.color.MaterialColors.getColor(
                    binding.aiStatus, model.busy() || status == State.SIGNED_OUT
                            ? com.google.android.material.R.attr.colorOnSurfaceVariant
                            : androidx.appcompat.R.attr.colorError));
        }
        binding.aiRetry.setText(status == State.ASKING ? R.string.ai_cancel : R.string.ai_retry);
        binding.aiRetry.setVisibility(status == State.ASKING || model.canRetry() ? View.VISIBLE : View.GONE);
        binding.aiRefresh.setEnabled(active);
        binding.aiClear.setEnabled(active && !model.rows().isEmpty());
        binding.aiOlder.setVisibility(model.hasOlder() ? View.VISIBLE : View.GONE);
        binding.aiOlder.setEnabled(active);
        if (historyBack.isEnabled()) {
            if (!model.signedIn() || model.busy()) history(false);
            else topics();
        }
        binding.aiWelcome.setVisibility(status == State.READY && model.rows().isEmpty() ? View.VISIBLE : View.GONE);
        binding.aiHistory.setEnabled(active);
        binding.aiHistoryList.setVisibility(model.signedIn() ? View.VISIBLE : View.GONE);
        answers.submitList(model.rows().isEmpty() ? null : model.rows());
        if (!model.signedIn()) {
            Fragment confirm = getChildFragmentManager().findFragmentByTag("clear");
            if (confirm instanceof DialogFragment) ((DialogFragment) confirm).dismissAllowingStateLoss();
        }
    }

    AssistantViewModel practiceModel() { return model; }

    public static final class ConfirmClear extends DialogFragment {
        @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle saved) {
            return new GlassDialog(new android.view.ContextThemeWrapper(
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
        if (documentNotice != null) documentNotice.dismiss();
        documentNotice = null;
        binding.aiHistoryList.setAdapter(null);
        binding = null;
        answers = null;
        historyBack = null;
        super.onDestroyView();
    }
}
