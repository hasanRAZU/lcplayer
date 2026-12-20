
package com.lcplayer.music.ui.gallery;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.util.Size;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryVideoFolder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class GalleryVideoFolderAdapter
        extends RecyclerView.Adapter<GalleryVideoFolderAdapter.FolderViewHolder> {

    public interface OnFolderClickListener {
        void onFolderClick(GalleryVideoFolder folder);
    }

    private final ContentResolver contentResolver;
    private final OnFolderClickListener listener;

    private final List<GalleryVideoFolder> folders =
            new ArrayList<>();

    private final ExecutorService thumbnailExecutor =
            Executors.newFixedThreadPool(3);

    public GalleryVideoFolderAdapter(
            ContentResolver contentResolver,
            OnFolderClickListener listener
    ) {
        this.contentResolver = contentResolver;
        this.listener = listener;
    }

    public void setFolders(List<GalleryVideoFolder> newFolders) {
        folders.clear();

        if (newFolders != null) {
            folders.addAll(newFolders);
        }

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public FolderViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_gallery_video_folder,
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
        GalleryVideoFolder folder = folders.get(position);

        holder.txtFolderName.setText(folder.getName());

        holder.txtVideoCount.setText(
                holder.itemView.getContext().getResources()
                        .getQuantityString(
                                R.plurals.gallery_video_count,
                                folder.getVideoCount(),
                                folder.getVideoCount()
                        )
        );

        holder.imgFolderCover.setImageResource(
                android.R.drawable.ic_menu_gallery
        );

        holder.imgFolderCover.setTag(folder.getId());

        thumbnailExecutor.execute(() -> {

            Bitmap bitmap = null;

            try {
                if (folder.getCoverUri() != null) {
                    bitmap = contentResolver.loadThumbnail(
                            folder.getCoverUri(),
                            new Size(400, 300),
                            null
                    );
                }
            } catch (Exception ignored) {
                // Keep the default folder image.
            }

            Bitmap result = bitmap;

            holder.imgFolderCover.post(() -> {

                Object currentTag = holder.imgFolderCover.getTag();

                if (folder.getId().equals(currentTag)
                        && result != null) {
                    holder.imgFolderCover.setImageBitmap(result);
                }
            });
        });

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onFolderClick(folder);
            }
        });
    }

    @Override
    public int getItemCount() {
        return folders.size();
    }

    public void shutdown() {
        thumbnailExecutor.shutdownNow();
    }

    static final class FolderViewHolder
            extends RecyclerView.ViewHolder {

        final ImageView imgFolderCover;
        final TextView txtFolderName;
        final TextView txtVideoCount;

        FolderViewHolder(@NonNull View itemView) {
            super(itemView);

            imgFolderCover = itemView.findViewById(
                    R.id.imgVideoFolderCover
            );

            txtFolderName = itemView.findViewById(
                    R.id.txtVideoFolderName
            );

            txtVideoCount = itemView.findViewById(
                    R.id.txtVideoFolderCount
            );
        }
    }
}
