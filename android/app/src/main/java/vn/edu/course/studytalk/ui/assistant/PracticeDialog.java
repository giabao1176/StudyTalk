package vn.edu.course.studytalk.ui.assistant;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.assistant.AssistantRepository.Entry;
import vn.edu.course.studytalk.databinding.DialogAiPracticeBinding;
import vn.edu.course.studytalk.ui.common.GlassDialog;

public final class PracticeDialog extends DialogFragment {
    private DialogAiPracticeBinding binding;
    private RoomPractice quiz;
    private boolean flipped;
    private AssistantViewModel model;

    static PracticeDialog open(Entry entry) {
        PracticeDialog dialog = new PracticeDialog();
        Bundle args = new Bundle();
        args.putLong("entry", entry.id);
        args.putLong("created", entry.createdAt);
        dialog.setArguments(args);
        return dialog;
    }

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle saved) {
        if (saved != null) {
            flipped = saved.getBoolean("flipped");
            if (saved.containsKey("quiz")) {
                quiz = new RoomPractice();
                quiz.restore(saved.getIntArray("quiz"));
            }
        }
        binding = DialogAiPracticeBinding.inflate(getLayoutInflater());
        model = ((AssistantFragment) requireParentFragment()).practiceModel();
        Dialog dialog = new GlassDialog(requireContext()).setTitle(R.string.ai_card)
                .setView(binding.getRoot()).setNegativeButton(R.string.loop_close, null).create();
        model.state().observe(this, state -> render());
        return dialog;
    }

    private void render() {
        if (binding == null) return;
        Entry selected = null;
        for (Entry row : model.rows()) {
            if (row.id == requireArguments().getLong("entry")
                    && row.createdAt == requireArguments().getLong("created")) selected = row;
        }
        if (selected == null || !model.signedIn()) {
            binding.getRoot().setVisibility(View.INVISIBLE);
            dismissAllowingStateLoss();
            return;
        }
        if (quiz == null || !RoomPractice.available(selected)) showCard(selected);
        else showQuiz(selected);
    }

    private void showCard(Entry row) {
        binding.practiceStage.setText(flipped ? R.string.ai_card_back : R.string.ai_card_front);
        binding.practiceText.setText(flipped ? row.answer : row.question);
        binding.practiceFlip.setText(flipped ? R.string.ai_show_question : R.string.ai_show_answer);
        binding.practiceFlip.setOnClickListener(v -> {
            flipped = !flipped;
            render();
        });
        bindMark(binding.practiceFavorite, row, "favorite");
        bindMark(binding.practiceReview, row, "review");
        boolean sample = RoomPractice.available(row);
        binding.practiceInfo.setVisibility(sample ? View.VISIBLE : View.GONE);
        binding.practiceNext.setVisibility(sample ? View.VISIBLE : View.GONE);
        for (Button choice : choices()) choice.setVisibility(View.GONE);
        if (!sample) return;
        int previous = model.mark(row, "score");
        String info = getString(R.string.ai_demo_room_intro);
        if (previous >= 0) info += "\n" + getString(R.string.ai_demo_score, previous, RoomPractice.count());
        binding.practiceInfo.setText(info);
        binding.practiceNext.setText(R.string.ai_begin_room);
        binding.practiceNext.setOnClickListener(v -> startQuiz());
    }

    private void bindMark(android.widget.CompoundButton button, Entry row, String key) {
        button.setOnCheckedChangeListener(null);
        button.setEnabled(model.hasMarks());
        button.setChecked(model.mark(row, key) == 1);
        button.setOnCheckedChangeListener((v, checked) -> model.mark(row, key, checked ? 1 : -1));
    }

    private Button[] choices() {
        return new Button[]{binding.practiceA, binding.practiceB, binding.practiceC};
    }

    private void startQuiz() {
        quiz = new RoomPractice();
        render();
    }

    private void showQuiz(Entry row) {
        binding.practiceFlip.setVisibility(View.GONE);
        binding.practiceFavorite.setVisibility(View.GONE);
        binding.practiceReview.setVisibility(View.GONE);
        binding.practiceStage.setText(R.string.ai_demo_room);
        binding.practiceInfo.setVisibility(View.VISIBLE);
        binding.practiceNext.setVisibility(View.VISIBLE);
        if (quiz.complete()) {
            for (Button button : choices()) button.setVisibility(View.GONE);
            binding.practiceText.setText(getString(R.string.ai_demo_score, quiz.score(), RoomPractice.count()));
            binding.practiceInfo.setText(R.string.ai_demo_room_intro);
            binding.practiceNext.setText(R.string.ai_demo_again);
            binding.practiceNext.setOnClickListener(v -> startQuiz());
        } else {
            RoomPractice.Question question = quiz.current();
            boolean answered = quiz.choice() >= 0;
            String stage = getString(R.string.ai_demo_question, quiz.index() + 1, RoomPractice.count());
            binding.practiceText.setText(getString(R.string.ai_question_prompt, stage, getString(question.prompt)));
            binding.practiceInfo.setVisibility(answered ? View.VISIBLE : View.GONE);
            int[] labels = {R.string.ai_choice_a, R.string.ai_choice_b, R.string.ai_choice_c};
            Button[] choices = choices();
            for (int i = 0; i < choices.length; i++) {
                int option = i;
                Button button = choices[i];
                button.setVisibility(!answered || i == quiz.choice() ? View.VISIBLE : View.GONE);
                button.setText(getString(labels[i], getString(question.options[i])));
                button.setEnabled(!answered);
                button.setOnClickListener(v -> {
                    quiz.answer(option);
                    render();
                });
            }
            if (answered) {
                binding.practiceInfo.setText(getString(quiz.choice() == question.correct
                        ? R.string.ai_correct : R.string.ai_incorrect, getString(question.explanation)));
            }
            boolean last = quiz.index() + 1 == RoomPractice.count();
            binding.practiceNext.setVisibility(answered ? View.VISIBLE : View.GONE);
            binding.practiceNext.setText(last ? R.string.ai_demo_done : R.string.ai_demo_next);
            binding.practiceNext.setOnClickListener(v -> {
                quiz.next();
                if (quiz.complete()) model.mark(row, "score", quiz.score());
                render();
            });
        }
        binding.getRoot().scrollTo(0, 0);
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("flipped", flipped);
        if (quiz != null) out.putIntArray("quiz", quiz.snapshot());
    }

    @Override public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
