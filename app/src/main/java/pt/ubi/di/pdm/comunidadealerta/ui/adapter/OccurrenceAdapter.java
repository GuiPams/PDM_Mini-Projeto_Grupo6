package pt.ubi.di.pdm.comunidadealerta.ui.adapter;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import pt.ubi.di.pdm.comunidadealerta.R;
import pt.ubi.di.pdm.comunidadealerta.data.local.OccurrenceEntity;
import pt.ubi.di.pdm.comunidadealerta.data.repository.OccurrenceRepository;
import pt.ubi.di.pdm.comunidadealerta.util.UiUtils;

import java.util.ArrayList;
import java.util.List;

public class OccurrenceAdapter extends RecyclerView.Adapter<OccurrenceAdapter.OccurrenceViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(OccurrenceEntity item);
        void onUpvoteClick(OccurrenceEntity item);
        void onDownvoteClick(OccurrenceEntity item);
    }

    private List<OccurrenceEntity> items = new ArrayList<>();
    private final OnItemClickListener listener;
    private Double userLat = null;
    private Double userLng = null;

    public OccurrenceAdapter(OnItemClickListener listener) {
        this.listener = listener;
        this.userLat = UiUtils.getLastUserLat();
        this.userLng = UiUtils.getLastUserLng();
    }

    public void setUserLocation(double lat, double lng) {
        this.userLat = lat;
        this.userLng = lng;
        notifyDataSetChanged();
    }

    public void setItems(List<OccurrenceEntity> newItems) {
        this.items = newItems != null ? newItems : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public OccurrenceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_occurrence, parent, false);
        return new OccurrenceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull OccurrenceViewHolder holder, int position) {
        OccurrenceEntity item = items.get(position);
        Double lat = userLat != null ? userLat : UiUtils.getLastUserLat();
        Double lng = userLng != null ? userLng : UiUtils.getLastUserLng();
        holder.bind(item, lat, lng, listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class OccurrenceViewHolder extends RecyclerView.ViewHolder {

        TextView tvCategoryTag;
        TextView tvStatusTag;
        TextView tvTitle;
        TextView tvDistanceTime;
        TextView tvAddress;
        TextView btnUpvote;
        TextView btnDownvote;

        public OccurrenceViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCategoryTag = itemView.findViewById(R.id.tv_category_tag);
            tvStatusTag = itemView.findViewById(R.id.tv_status_tag);
            tvTitle = itemView.findViewById(R.id.tv_title);
            tvDistanceTime = itemView.findViewById(R.id.tv_distance_time);
            tvAddress = itemView.findViewById(R.id.tv_address);
            btnUpvote = itemView.findViewById(R.id.btn_upvote);
            btnDownvote = itemView.findViewById(R.id.btn_downvote);
        }

        public void bind(final OccurrenceEntity item, Double userLat, Double userLng, final OnItemClickListener listener) {
            UiUtils.styleCategoryTag(tvCategoryTag, item.getCategory());
            UiUtils.styleStatusTag(tvStatusTag, item.getStatus());
            tvTitle.setText(item.getTitle());
            String distance = UiUtils.formatDistance(userLat, userLng, item.getLatitude(), item.getLongitude());
            String timeAgo = UiUtils.getTimeAgo(item.getTimestamp());
            tvDistanceTime.setText(distance != null ? distance + " · " + timeAgo : timeAgo);
            tvAddress.setText(item.getAddress());
            btnUpvote.setText("▲ " + item.getUpvotes());
            btnDownvote.setText("▼ " + item.getDownvotes());

            int voteType = OccurrenceRepository.getInstance(itemView.getContext()).getUserVoteType(item.getId());
            if (voteType == 1) {
                btnUpvote.setTextColor(Color.parseColor("#2196F3"));
                btnDownvote.setTextColor(Color.parseColor("#757575"));
            } else if (voteType == -1) {
                btnUpvote.setTextColor(Color.parseColor("#757575"));
                btnDownvote.setTextColor(Color.parseColor("#2196F3"));
            } else {
                btnUpvote.setTextColor(Color.parseColor("#757575"));
                btnDownvote.setTextColor(Color.parseColor("#757575"));
            }

            itemView.setOnClickListener(v -> {
                if (listener != null) listener.onItemClick(item);
            });

            btnUpvote.setOnClickListener(v -> {
                if (listener != null) listener.onUpvoteClick(item);
            });

            btnDownvote.setOnClickListener(v -> {
                if (listener != null) listener.onDownvoteClick(item);
            });
        }
    }
}
