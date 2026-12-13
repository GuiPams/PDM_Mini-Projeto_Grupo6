package pt.ubi.di.pdm.comunidadealerta.ui;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;

import pt.ubi.di.pdm.comunidadealerta.R;
import pt.ubi.di.pdm.comunidadealerta.data.local.OccurrenceEntity;
import pt.ubi.di.pdm.comunidadealerta.data.repository.OccurrenceRepository;
import pt.ubi.di.pdm.comunidadealerta.ui.adapter.OccurrenceAdapter;
import pt.ubi.di.pdm.comunidadealerta.util.AuthUtils;
import pt.ubi.di.pdm.comunidadealerta.util.UiUtils;

import java.util.List;

public class FeedFragment extends Fragment implements OccurrenceAdapter.OnItemClickListener {

    private OccurrenceRepository repository;
    private OccurrenceAdapter adapter;
    private EditText etSearch;
    private ChipGroup chipGroupCategory;
    private Spinner spinnerSort;

    private String selectedCategory = "Todos";
    private String searchQuery = "";
    private String selectedSort = "Mais Recentes";
    private boolean askedLocationPermission = false;

    private final ActivityResultLauncher<String> locationPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            isGranted -> {
                if (isGranted && isAdded()) {
                    refreshUserLocation();
                }
            }
    );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_feed, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        repository = OccurrenceRepository.getInstance(requireContext());

        etSearch = view.findViewById(R.id.et_search);
        chipGroupCategory = view.findViewById(R.id.chip_group_category);
        spinnerSort = view.findViewById(R.id.spinner_sort);

        RecyclerView rvOccurrences = view.findViewById(R.id.rv_occurrences);
        rvOccurrences.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new OccurrenceAdapter(this);
        rvOccurrences.setAdapter(adapter);

        setupSpinner();
        setupFilters();
        refreshLocalList();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isHidden()) {
            refreshUserLocation();
            refreshFromRemote();
        }
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isAdded()) {
            refreshUserLocation();
            refreshFromRemote();
        }
    }

    private void refreshUserLocation() {
        if (!isAdded()) return;
        if (!UiUtils.hasLocationPermission(requireContext())) {
            if (!askedLocationPermission) {
                askedLocationPermission = true;
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            }
            return;
        }
        UiUtils.fetchUserLocation(requireContext(), (lat, lng) -> {
            if (isAdded() && adapter != null) {
                adapter.setUserLocation(lat, lng);
            }
        });
    }

    private void setupSpinner() {
        String[] options = new String[] { "Mais Recentes", "Mais Votados" };
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, options);
        spinnerSort.setAdapter(spinnerAdapter);
        spinnerSort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedSort = options[position];
                refreshLocalList();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void setupFilters() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString() : "";
                refreshLocalList();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        chipGroupCategory.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chip_traffic) {
                selectedCategory = "Trânsito";
            } else if (checkedId == R.id.chip_trash) {
                selectedCategory = "Lixo";
            } else if (checkedId == R.id.chip_sign) {
                selectedCategory = "Sinalização";
            } else if (checkedId == R.id.chip_vandalism) {
                selectedCategory = "Vandalismo";
            } else if (checkedId == R.id.chip_other) {
                selectedCategory = "Outros";
            } else {
                selectedCategory = "Todos";
            }
            refreshLocalList();
        });
    }

    private void refreshLocalList() {
        List<OccurrenceEntity> localList = repository.getAllOccurrences(selectedCategory, searchQuery, selectedSort);
        adapter.setItems(localList);
    }

    private void refreshFromRemote() {
        refreshLocalList();

        repository.fetchRemoteOccurrences(() -> {
            if (isAdded()) {
                refreshLocalList();
            }
        });
    }

    @Override
    public void onItemClick(OccurrenceEntity item) {
        Intent intent = new Intent(requireContext(), OccurrenceDetailActivity.class);
        intent.putExtra("OCCURRENCE_ID", item.getId());
        startActivity(intent);
    }

    @Override
    public void onUpvoteClick(OccurrenceEntity item) {
        if (!repository.isLoggedIn()) {
            AuthUtils.showAuthPromptDialog(requireContext(),
                    "Para votar nesta ocorrência, precisas de iniciar sessão ou criar conta.");
            return;
        }
        repository.vote(item.getId(), true);
        refreshLocalList();
    }

    @Override
    public void onDownvoteClick(OccurrenceEntity item) {
        if (!repository.isLoggedIn()) {
            AuthUtils.showAuthPromptDialog(requireContext(),
                    "Para votar nesta ocorrência, precisas de iniciar sessão ou criar conta.");
            return;
        }
        repository.vote(item.getId(), false);
        refreshLocalList();
    }
}
