package pt.ubi.di.pdm.comunidadealerta.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import pt.ubi.di.pdm.comunidadealerta.R;
import pt.ubi.di.pdm.comunidadealerta.data.local.OccurrenceEntity;
import pt.ubi.di.pdm.comunidadealerta.data.repository.OccurrenceRepository;
import pt.ubi.di.pdm.comunidadealerta.ui.adapter.OccurrenceAdapter;
import pt.ubi.di.pdm.comunidadealerta.util.UiUtils;

import java.util.List;

public class ProfileFragment extends Fragment implements OccurrenceAdapter.OnItemClickListener {

    private OccurrenceRepository repository;
    private View containerGuest;
    private View containerLoggedIn;
    private TextView tvProfileName;
    private TextView tvStatsReports;
    private TextView tvStatsVotes;
    private View cardOfflinePending;
    private TextView tvPendingCount;
    private Button btnSyncNow;
    private RecyclerView rvMyReports;
    private OccurrenceAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        repository = OccurrenceRepository.getInstance(requireContext());

        containerGuest = view.findViewById(R.id.container_guest);
        containerLoggedIn = view.findViewById(R.id.container_logged_in);

        tvProfileName = view.findViewById(R.id.tv_profile_name);
        tvStatsReports = view.findViewById(R.id.tv_stats_reports);
        tvStatsVotes = view.findViewById(R.id.tv_stats_votes);

        cardOfflinePending = view.findViewById(R.id.card_offline_pending);
        tvPendingCount = view.findViewById(R.id.tv_pending_count);
        btnSyncNow = view.findViewById(R.id.btn_sync_now);

        rvMyReports = view.findViewById(R.id.rv_my_reports);
        rvMyReports.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new OccurrenceAdapter(this);
        rvMyReports.setAdapter(adapter);

        Button btnLogin = view.findViewById(R.id.btn_profile_login);
        Button btnRegister = view.findViewById(R.id.btn_profile_register);
        Button btnLogout = view.findViewById(R.id.btn_logout);

        btnLogin.setOnClickListener(v -> startActivity(new Intent(requireContext(), LoginActivity.class)));
        btnRegister.setOnClickListener(v -> startActivity(new Intent(requireContext(), RegisterActivity.class)));
        btnLogout.setOnClickListener(v -> {
            repository.logoutUser();
            updateUI();
        });

        btnSyncNow.setOnClickListener(v -> {
            repository.syncPendingOccurrences(new OccurrenceRepository.SyncCallback() {
                @Override
                public void onSuccess(int count) {
                    if (isAdded()) {
                        Toast.makeText(requireContext(), "Sincronização concluída (" + count + " ocorrência(s))",
                                Toast.LENGTH_SHORT).show();
                        updateUI();
                    }
                }

                @Override
                public void onError(String message) {
                    if (isAdded()) {
                        Toast.makeText(requireContext(), "Erro na sincronização: " + message, Toast.LENGTH_SHORT)
                                .show();
                        updateUI();
                    }
                }
            });
        });

        updateUI();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isHidden()) {
            refreshUserLocation();
            updateUI();
        }
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isAdded()) {
            refreshUserLocation();
            updateUI();
        }
    }

    private void refreshUserLocation() {
        if (!isAdded()) return;
        UiUtils.fetchUserLocation(requireContext(), (lat, lng) -> {
            if (isAdded() && adapter != null) {
                adapter.setUserLocation(lat, lng);
            }
        });
    }

    private void updateUI() {
        boolean loggedIn = repository.isLoggedIn();
        if (loggedIn) {
            containerGuest.setVisibility(View.GONE);
            containerLoggedIn.setVisibility(View.VISIBLE);

            String userName = repository.getUserName();
            tvProfileName.setText("Olá, " + (userName != null && !userName.isEmpty() ? userName : "Utilizador"));
            List<OccurrenceEntity> myReports = repository.getMyOccurrences();
            tvStatsReports.setText(String.valueOf(myReports.size()));

            int totalVotes = 0;
            for (OccurrenceEntity o : myReports) {
                totalVotes += o.getUpvotes();
            }
            tvStatsVotes.setText(String.valueOf(totalVotes));

            adapter.setItems(myReports);

            List<OccurrenceEntity> unsynced = repository.getUnsyncedOccurrences();
            if (unsynced != null && !unsynced.isEmpty()) {
                cardOfflinePending.setVisibility(View.VISIBLE);
                tvPendingCount.setText("Pendentes de envio · " + unsynced.size());
            } else {
                cardOfflinePending.setVisibility(View.GONE);
            }

        } else {
            containerGuest.setVisibility(View.VISIBLE);
            containerLoggedIn.setVisibility(View.GONE);
        }
    }

    @Override
    public void onItemClick(OccurrenceEntity item) {
        Intent intent = new Intent(requireContext(), OccurrenceDetailActivity.class);
        intent.putExtra("OCCURRENCE_ID", item.getId());
        startActivity(intent);
    }

    @Override
    public void onUpvoteClick(OccurrenceEntity item) {
        if (!repository.isLoggedIn()) return;
        repository.vote(item.getId(), true);
        updateUI();
    }

    @Override
    public void onDownvoteClick(OccurrenceEntity item) {
        if (!repository.isLoggedIn()) return;
        repository.vote(item.getId(), false);
        updateUI();
    }
}
