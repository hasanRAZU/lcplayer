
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GalleryVideoAdapter
        extends RecyclerView.Adapter<GalleryVideoAdapter.VideoViewHolder> {

    public interface OnVideoClickListener {
        void onVideoClick(GalleryVideo video, int position);
    }

    public interface OnSelectionChangedListener {
        void onSelectionChanged(int selectedCount);
    }

    private static final Object PAYLOAD_SELECTION = new Object();

    private final ContentResolver resolver;
    private final OnVideoClickListener listener;

    private OnSelectionChangedListener selectionListener;

    private final List<GalleryVideo> videos = new ArrayList<>();
    private final Set<String> selectedUris = new HashSet<>();

    private final ExecutorService thumbnailExecutor =
            Executors.newFixedThreadPool(3);

    public GalleryVideoAdapter(
            ContentResolver resolver,
            OnVideoClickListener listener
    ) {
        this(resolver, listener, null);
    }

    public GalleryVideoAdapter(
            ContentResolver resolver,
            OnVideoClickListener listener,
            OnSelectionChangedListener selectionListener
    ) {
        this.resolver = resolver;
        this.listener = listener;
        this.selectionListener = selectionListener;
    }

    public void setOnSelectionChangedListener(
            OnSelectionChangedListener listener
    ) {
        this.selectionListener = listener;
        notifySelectionChanged();
    }

    @NonNull
    @Override
    public VideoViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_gallery_video, parent, false);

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

        updateSelectionAppearance(holder, video);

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

        holder.itemView.setOnLongClickListener(v -> {
            if (!isSelectionMode()) {
                toggleSelection(video);
                return true;
            }
            return false;
        });

        holder.itemView.setOnClickListener(v -> {
            int adapterPosition = holder.getBindingAdapterPosition();

            if (adapterPosition == RecyclerView.NO_POSITION
                    || adapterPosition >= videos.size()) {
                return;
            }

            GalleryVideo clickedVideo = videos.get(adapterPosition);

            if (isSelectionMode()) {
                toggleSelection(clickedVideo);
            } else if (listener != null) {
                listener.onVideoClick(clickedVideo, adapterPosition);
            }
        });
    }

    @Override
    public void onBindViewHolder(
            @NonNull VideoViewHolder holder,
            int position,
            @NonNull List<Object> payloads
    ) {
        if (!payloads.isEmpty()
                && payloads.contains(PAYLOAD_SELECTION)) {
            updateSelectionAppearance(holder, videos.get(position));
            return;
        }

        super.onBindViewHolder(holder, position, payloads);
    }

    private void updateSelectionAppearance(
            VideoViewHolder holder,
            GalleryVideo video
    ) {
        boolean selected = isSelected(video);

        holder.itemView.setBackgroundColor(
                selected
                        ? 0x333B82F6
                        : android.graphics.Color.TRANSPARENT
        );

        holder.imgVideoThumbnail.setAlpha(selected ? 0.65f : 1.0f);
    }

    private String getKey(GalleryVideo video) {
        return video.getUri().toString();
    }

    private void toggleSelection(GalleryVideo video) {
        String key = getKey(video);

        if (!selectedUris.add(key)) {
            selectedUris.remove(key);
        }

        int position = findPosition(video);

        if (position != RecyclerView.NO_POSITION) {
            notifyItemChanged(position, PAYLOAD_SELECTION);
        }

        notifySelectionChanged();
    }

    private int findPosition(GalleryVideo video) {
        String key = getKey(video);

        for (int i = 0; i < videos.size(); i++) {
            if (getKey(videos.get(i)).equals(key)) {
                return i;
            }
        }

        return RecyclerView.NO_POSITION;
    }

    public boolean isSelectionMode() {
        return !selectedUris.isEmpty();
    }

    public boolean isSelected(GalleryVideo video) {
        return selectedUris.contains(getKey(video));
    }

    public int getSelectedCount() {
        return selectedUris.size();
    }

    public List<GalleryVideo> getSelectedVideos() {
        List<GalleryVideo> result = new ArrayList<>();

        for (GalleryVideo video : videos) {
            if (isSelected(video)) {
                result.add(video);
            }
        }

        return result;
    }

    public void selectAll() {
        selectedUris.clear();

        for (GalleryVideo video : videos) {
            selectedUris.add(getKey(video));
        }

        notifyItemRangeChanged(
                0,
                videos.size(),
                PAYLOAD_SELECTION
        );

        notifySelectionChanged();
    }

    public void clearSelection() {
        selectedUris.clear();

        notifyItemRangeChanged(
                0,
                videos.size(),
                PAYLOAD_SELECTION
        );

        notifySelectionChanged();
    }

    private void notifySelectionChanged() {
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(selectedUris.size());
        }
    }

    public List<GalleryVideo> getVideos() {
        return new ArrayList<>(videos);
    }

    public void setVideos(List<GalleryVideo> newVideos) {
        videos.clear();

        if (newVideos != null) {
            videos.addAll(newVideos);
        }

        Set<String> validUris = new HashSet<>();

        for (GalleryVideo video : videos) {
            validUris.add(getKey(video));
        }

        selectedUris.retainAll(validUris);

        notifyDataSetChanged();
        notifySelectionChanged();
    }

    public void shutdown() {
        thumbnailExecutor.shutdownNow();
    }

    @Override
    public int getItemCount() {
        return videos.size();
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
