
package com.lcplayer.music.ui.gallery;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryTrashFolder;

import java.util.ArrayList;
import java.util.List;

public class GalleryTrashFolderAdapter
        extends RecyclerView.Adapter<GalleryTrashFolderAdapter.FolderViewHolder> {

    public interface OnFolderClickListener {
        void onFolderClick(GalleryTrashFolder folder);
    }

    private final List<GalleryTrashFolder> folders = new ArrayList<>();
    private final OnFolderClickListener listener;

    public GalleryTrashFolderAdapter(OnFolderClickListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public FolderViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_gallery_trash_folder,
                        parent,
                        false
                );

        return new FolderViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull FolderViewHolder holder,
            int position
    ) {
        GalleryTrashFolder folder = folders.get(position);

        holder.txtFolderName.setText(folder.getFolderName());
        holder.txtFolderCount.setText(folder.getDisplayCount());

        holder.itemView.setOnClickListener(v -> {
            int currentPosition = holder.getBindingAdapterPosition();

            if (currentPosition != RecyclerView.NO_POSITION
                    && listener != null) {
                listener.onFolderClick(folders.get(currentPosition));
            }
        });
    }

    public void setFolders(List<GalleryTrashFolder> newFolders) {
        folders.clear();

        if (newFolders != null) {
            folders.addAll(newFolders);
        }

        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return folders.size();
    }

    static class FolderViewHolder extends RecyclerView.ViewHolder {

        TextView txtFolderName;
        TextView txtFolderCount;

        FolderViewHolder(@NonNull View itemView) {
            super(itemView);

            txtFolderName = itemView.findViewById(
                    R.id.txtTrashFolderName
            );

            txtFolderCount = itemView.findViewById(
                    R.id.txtTrashFolderCount
            );
        }
    }
}
