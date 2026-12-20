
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
import com.lcplayer.music.data.gallery.GalleryVideo;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GalleryVideoAdapter
        extends RecyclerView.Adapter<GalleryVideoAdapter.VideoViewHolder> {

    public interface OnVideoClickListener {
        void onVideoClick(GalleryVideo video, int position);
    }

    private final ContentResolver resolver;
    private final OnVideoClickListener listener;

    private final List<GalleryVideo> videos = new ArrayList<>();

    private final ExecutorService thumbnailExecutor =
            Executors.newFixedThreadPool(3);

    public GalleryVideoAdapter(
            ContentResolver resolver,
            OnVideoClickListener listener
    ) {
        this.resolver = resolver;
        this.listener = listener;
    }

    @NonNull
    @Override
    public VideoViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(
                        R.layout.item_gallery_video,
                        parent,
                        false
                );

        return new VideoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull VideoViewHolder holder,
            int position
    ) {

        GalleryVideo video = videos.get(position);

        holder.txtVideoName.setText(video.getDisplayName());

        holder.txtVideoDuration.setText(
                formatDuration(video.getDuration())
        );

        holder.imgVideoThumbnail.setImageResource(
                android.R.drawable.ic_media_play
        );

        holder.imgVideoThumbnail.setTag(video.getUri());

        thumbnailExecutor.execute(() -> {

            Bitmap bitmap = null;

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    bitmap = resolver.loadThumbnail(
                            video.getUri(),
                            new Size(400, 300),
                            null
                    );
                }
            } catch (IOException | SecurityException ignored) {
            }

            Bitmap result = bitmap;

            holder.imgVideoThumbnail.post(() -> {

                if (result != null
                        && video.getUri().equals(
                        holder.imgVideoThumbnail.getTag()
                )) {
                    holder.imgVideoThumbnail.setImageBitmap(result);
                }
            });
        });


        holder.itemView.setOnClickListener(v -> {

            if (listener != null) {
                int adapterPosition = holder.getBindingAdapterPosition();

                if (adapterPosition != RecyclerView.NO_POSITION
                        && adapterPosition < videos.size()) {

                    listener.onVideoClick(
                            videos.get(adapterPosition),
                            adapterPosition
                    );
                }
            }
        });

    }

    @Override
    public int getItemCount() {
        return videos.size();
    }


    public List<GalleryVideo> getVideos() {
        return new ArrayList<>(videos);
    }


    public void setVideos(List<GalleryVideo> newVideos) {

        videos.clear();

        if (newVideos != null) {
            videos.addAll(newVideos);
        }

        notifyDataSetChanged();
    }

    private String formatDuration(long durationMs) {

        long totalSeconds = durationMs / 1000;

        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;

        if (hours > 0) {
            return String.format(
                    java.util.Locale.getDefault(),
                    "%d:%02d:%02d",
                    hours,
                    minutes,
                    seconds
            );
        }

        return String.format(
                java.util.Locale.getDefault(),
                "%d:%02d",
                minutes,
                seconds
        );
    }

    static class VideoViewHolder extends RecyclerView.ViewHolder {

        ImageView imgVideoThumbnail;
        TextView txtVideoName;
        TextView txtVideoDuration;

        VideoViewHolder(@NonNull View itemView) {
            super(itemView);

            imgVideoThumbnail = itemView.findViewById(
                    R.id.imgVideoThumbnail
            );

            txtVideoName = itemView.findViewById(
                    R.id.txtVideoName
            );

            txtVideoDuration = itemView.findViewById(
                    R.id.txtVideoDuration
            );
        }
    }
}
