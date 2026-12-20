
package com.lcplayer.music.ui.gallery;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.os.Build;
import android.util.Size;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryAlbum;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GalleryAlbumAdapter
        extends RecyclerView.Adapter<GalleryAlbumAdapter.AlbumViewHolder> {

    public interface OnAlbumClickListener {
        void onAlbumClick(GalleryAlbum album);
    }

    private final ContentResolver resolver;
    private final OnAlbumClickListener listener;

    private final List<GalleryAlbum> albums = new ArrayList<>();

    private final ExecutorService thumbnailExecutor =
            Executors.newFixedThreadPool(3);

    public GalleryAlbumAdapter(
            ContentResolver resolver,
            OnAlbumClickListener listener
    ) {
        this.resolver = resolver;
        this.listener = listener;
    }

    @NonNull
    @Override
    public AlbumViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_gallery_album,
                        parent,
                        false
                );

        return new AlbumViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull AlbumViewHolder holder,
            int position
    ) {

        GalleryAlbum album = albums.get(position);

        holder.txtAlbumName.setText(album.getName());

        holder.txtAlbumPhotoCount.setText(
                album.getPhotoCount()
                        + (album.getPhotoCount() == 1
                        ? " photo"
                        : " photos")
        );

        holder.imgAlbumCover.setImageResource(
                android.R.drawable.ic_menu_gallery
        );

        holder.imgAlbumCover.setTag(album.getCoverUri());

        thumbnailExecutor.execute(() -> {

            Bitmap bitmap = null;

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    bitmap = resolver.loadThumbnail(
                            album.getCoverUri(),
                            new Size(400, 400),
                            null
                    );
                }
            } catch (IOException | SecurityException ignored) {
            }

            Bitmap finalBitmap = bitmap;

            holder.imgAlbumCover.post(() -> {

                if (finalBitmap != null
                        && album.getCoverUri().equals(
                        holder.imgAlbumCover.getTag()
                )) {
                    holder.imgAlbumCover.setImageBitmap(finalBitmap);
                }
            });
        });

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onAlbumClick(album);
            }
        });
    }

    @Override
    public int getItemCount() {
        return albums.size();
    }

    public void setAlbums(List<GalleryAlbum> newAlbums) {
        albums.clear();

        if (newAlbums != null) {
            albums.addAll(newAlbums);
        }

        notifyDataSetChanged();
    }

    static class AlbumViewHolder extends RecyclerView.ViewHolder {

        ImageView imgAlbumCover;
        TextView txtAlbumName;
        TextView txtAlbumPhotoCount;

        AlbumViewHolder(@NonNull View itemView) {
            super(itemView);

            imgAlbumCover = itemView.findViewById(
                    R.id.imgAlbumCover
            );

            txtAlbumName = itemView.findViewById(
                    R.id.txtAlbumName
            );

            txtAlbumPhotoCount = itemView.findViewById(
                    R.id.txtAlbumPhotoCount
            );
        }
    }
}


