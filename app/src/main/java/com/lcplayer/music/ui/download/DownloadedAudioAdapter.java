
package com.lcplayer.music.ui.download;

import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.download.DownloadedAudio;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DownloadedAudioAdapter
        extends RecyclerView.Adapter<DownloadedAudioAdapter.AudioViewHolder> {

    public interface Listener {
        void onPlay(DownloadedAudio audio);
        void onDelete(DownloadedAudio audio);
    }

    private final List<DownloadedAudio> audioList = new ArrayList<>();
    private final Listener listener;

    public DownloadedAudioAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<DownloadedAudio> newList) {
        audioList.clear();

        if (newList != null) {
            audioList.addAll(newList);
        }

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AudioViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_downloaded_audio, parent, false);

        return new AudioViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull AudioViewHolder holder,
            int position
    ) {
        DownloadedAudio audio = audioList.get(position);

        holder.title.setText(audio.getTitle());

        String artist = audio.getArtist();

        if (artist == null || artist.trim().isEmpty()) {
            artist = "Unknown artist";
        }

        holder.artist.setText(artist);

        String duration = DateUtils.formatElapsedTime(
                Math.max(0L, audio.getDuration()) / 1000L
        );

        String size = formatFileSize(audio.getSize());

        holder.details.setText(
                String.format(Locale.getDefault(), "%s • %s", duration, size)
        );

        holder.playButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onPlay(audio);
            }
        });

        holder.deleteButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDelete(audio);
            }
        });

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onPlay(audio);
            }
        });
    }

    @Override
    public int getItemCount() {
        return audioList.size();
    }

    private String formatFileSize(long bytes) {
        if (bytes <= 0) {
            return "0 MB";
        }

        double megabytes = bytes / (1024.0 * 1024.0);

        if (megabytes < 1.0) {
            double kilobytes = bytes / 1024.0;
            return String.format(Locale.getDefault(), "%.0f KB", kilobytes);
        }

        return String.format(Locale.getDefault(), "%.1f MB", megabytes);
    }

    static class AudioViewHolder extends RecyclerView.ViewHolder {

        final TextView title;
        final TextView artist;
        final TextView details;
        final ImageButton playButton;
        final ImageButton deleteButton;

        AudioViewHolder(@NonNull View itemView) {
            super(itemView);

            title = itemView.findViewById(
                    R.id.txtDownloadedAudioTitle
            );

            artist = itemView.findViewById(
                    R.id.txtDownloadedAudioArtist
            );

            details = itemView.findViewById(
                    R.id.txtDownloadedAudioDetails
            );

            playButton = itemView.findViewById(
                    R.id.btnPlayDownloadedAudio
            );

            deleteButton = itemView.findViewById(
                    R.id.btnDeleteDownloadedAudio
            );
        }
    }
}
