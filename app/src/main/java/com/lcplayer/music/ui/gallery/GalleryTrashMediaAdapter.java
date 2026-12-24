
package com.lcplayer.music.ui.gallery;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.os.Build;
import android.util.Size;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryTrashItem;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GalleryTrashMediaAdapter
        extends RecyclerView.Adapter<GalleryTrashMediaAdapter.MediaViewHolder> {

    public interface OnRecoverClickListener {
        void onRecoverClick(GalleryTrashItem item);
    }

    private final ContentResolver resolver;
    private final OnRecoverClickListener listener;

    private final List<GalleryTrashItem> items = new ArrayList<>();

    private final ExecutorService thumbnailExecutor =
            Executors.newFixedThreadPool(3);

    public GalleryTrashMediaAdapter(
            ContentResolver resolver,
            OnRecoverClickListener listener
    ) {
        this.resolver = resolver;
        this.listener = listener;
    }

    @NonNull
    @Override
    public MediaViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_gallery_trash_media,
                        parent,
                        false
                );

        return new MediaViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull MediaViewHolder holder,
            int position
    ) {
        GalleryTrashItem item = items.get(position);

        holder.txtName.setText(item.getDisplayName());

        holder.txtType.setText(
                item.isPhoto() ? "Photo" : "Video"
        );

        holder.imgThumbnail.setImageResource(
                item.isPhoto()
                        ? android.R.drawable.ic_menu_gallery
                        : android.R.drawable.ic_media_play
        );

        holder.imgThumbnail.setTag(item.getUri());

        holder.btnRecover.setOnClickListener(v -> {
            int currentPosition = holder.getBindingAdapterPosition();

            if (currentPosition != RecyclerView.NO_POSITION
                    && listener != null) {
                listener.onRecoverClick(items.get(currentPosition));
            }
        });

        thumbnailExecutor.execute(() -> {
            Bitmap bitmap = null;

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    bitmap = resolver.loadThumbnail(
                            item.getUri(),
                            new Size(300, 300),
                            null
                    );
                }
            } catch (IOException | SecurityException ignored) {
            }

            Bitmap result = bitmap;

            holder.imgThumbnail.post(() -> {
                if (result != null
                        && item.getUri().equals(
                        holder.imgThumbnail.getTag()
                )) {
                    holder.imgThumbnail.setImageBitmap(result);
                }
            });
        });
    }

    public void setItems(List<GalleryTrashItem> newItems) {
        items.clear();

        if (newItems != null) {
            items.addAll(newItems);
        }

        notifyDataSetChanged();
    }

    public List<GalleryTrashItem> getItems() {
        return new ArrayList<>(items);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public void shutdown() {
        thumbnailExecutor.shutdownNow();
    }

    static class MediaViewHolder extends RecyclerView.ViewHolder {

        ImageView imgThumbnail;
        TextView txtName;
        TextView txtType;
        Button btnRecover;

        MediaViewHolder(@NonNull View itemView) {
            super(itemView);

            imgThumbnail = itemView.findViewById(
                    R.id.imgTrashMediaThumbnail
            );

            txtName = itemView.findViewById(
                    R.id.txtTrashMediaName
            );

            txtType = itemView.findViewById(
                    R.id.txtTrashMediaType
            );

            btnRecover = itemView.findViewById(
                    R.id.btnRecoverTrashMedia
            );
        }
    }
}
