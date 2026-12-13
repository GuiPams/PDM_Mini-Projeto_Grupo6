package pt.ubi.di.pdm.comunidadealerta.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import pt.ubi.di.pdm.comunidadealerta.R;
import pt.ubi.di.pdm.comunidadealerta.data.local.CommentEntity;
import pt.ubi.di.pdm.comunidadealerta.util.UiUtils;

import java.util.ArrayList;
import java.util.List;

public class CommentAdapter extends RecyclerView.Adapter<CommentAdapter.CommentViewHolder> {

    private List<CommentEntity> items = new ArrayList<>();

    public void setItems(List<CommentEntity> newItems) {
        this.items = newItems != null ? newItems : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CommentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_comment, parent, false);
        return new CommentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CommentViewHolder holder, int position) {
        CommentEntity item = items.get(position);
        holder.bind(item);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class CommentViewHolder extends RecyclerView.ViewHolder {

        TextView tvAuthor;
        TextView tvRole;
        TextView tvTime;
        TextView tvText;

        public CommentViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAuthor = itemView.findViewById(R.id.tv_comment_author);
            tvRole = itemView.findViewById(R.id.tv_comment_role);
            tvTime = itemView.findViewById(R.id.tv_comment_time);
            tvText = itemView.findViewById(R.id.tv_comment_text);
        }

        public void bind(CommentEntity item) {
            tvAuthor.setText(item.getAuthorName());
            if (item.getAuthorRole() != null && !item.getAuthorRole().isEmpty()) {
                tvRole.setText(item.getAuthorRole());
                tvRole.setVisibility(View.VISIBLE);
            } else {
                tvRole.setVisibility(View.GONE);
            }
            tvTime.setText(UiUtils.getTimeAgo(item.getTimestamp()));
            tvText.setText(item.getText());
        }
    }
}
