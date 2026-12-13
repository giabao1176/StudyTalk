package vn.edu.course.studytalk.ui.contacts;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.databinding.FragmentContactsBinding;

public final class ContactsFragment extends Fragment {
    private FragmentContactsBinding binding;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentContactsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        ContactsViewModel model = new ViewModelProvider(requireActivity()).get(ContactsViewModel.class);
        ContactAdapter adapter = new ContactAdapter();
        binding.contactList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.contactList.setAdapter(adapter);
        binding.phoneInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { model.clearSearch(); }
        });
        binding.buttonSearch.setOnClickListener(v -> model.search(binding.phoneInput.getText().toString()));
        binding.buttonAdd.setOnClickListener(v -> model.add());
        model.getState().observe(getViewLifecycleOwner(), current -> {
            binding.searchStatus.setText(current.messageRes);
            binding.buttonAdd.setEnabled(current.found != null && !current.alreadyAdded);
            adapter.submitList(current.contacts);
            binding.emptyContacts.setVisibility(current.contacts.isEmpty() ? View.VISIBLE : View.GONE);
            binding.searchResult.setText(current.found == null ? "" :
                    getString(R.string.contact_item_format, current.found.name, current.found.phone));
        });
    }

    @Override public void onDestroyView() {
        binding.contactList.setAdapter(null);
        binding = null;
        super.onDestroyView();
    }
}
