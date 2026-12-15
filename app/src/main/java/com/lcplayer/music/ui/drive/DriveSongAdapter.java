
package com.lcplayer.music.ui.drive;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.local.LocalMusicRepository;
import com.lcplayer.music.data.remote.drive.DriveFile;
import com.lcplayer.music.data.remote.drive.DriveSongMapper;
import com.lcplayer.music.domain.model.Song;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DriveSongAdapter
        extends RecyclerView.Adapter<DriveSongAdapter.SongViewHolder> {

    public interface OnSongClickListener {
        void onSongClick(Song song);
    }

    public interface OnFolderClickListener {
        void onFolderClick(String folderId, String folderName);
    }

    public interface OnDownloadClickListener {
        void onDownloadClick(DriveFile file);
    }

    private final List<DriveFile> files = new ArrayList<>();

    private final OnSongClickListener songListener;
    private final OnFolderClickListener folderListener;
    private final OnDownloadClickListener downloadListener;
    private final LocalMusicRepository localRepository;

    private Set<String> localAudioNames = new HashSet<>();

    private final Set<String> downloadingIds = new HashSet<>();
    private final Map<String, Integer> downloadProgress = new HashMap<>();

    public DriveSongAdapter(
            OnSongClickListener songListener,
            OnFolderClickListener folderListener,
            LocalMusicRepository localRepository,
            OnDownloadClickListener downloadListener
    ) {
        this.songListener = songListener;
        this.folderListener = folderListener;
        this.localRepository = localRepository;
        this.downloadListener = downloadListener;
    }

    public void setFiles(List<DriveFile> newFiles) {

        localAudioNames = localRepository.getAudioDisplayNames();

        files.clear();

        if (newFiles != null) {
            for (DriveFile file : newFiles) {
                if (file.isAudio() || file.isFolder()) {
                    files.add(file);
                }
            }
        }

        notifyDataSetChanged();
    }

    public void refreshLocalStatus() {
        localAudioNames = localRepository.getAudioDisplayNames();
        notifyDataSetChanged();
    }

    public void setDownloading(String fileId, boolean downloading) {

        if (fileId == null) return;

        if (downloading) {
            downloadingIds.add(fileId);
            downloadProgress.put(fileId, 0);
        } else {
            downloadingIds.remove(fileId);
            downloadProgress.remove(fileId);
        }

        notifyDataSetChanged();
    }

    public void setDownloadProgress(String fileId, int percentage) {

        if (fileId == null || !downloadingIds.contains(fileId)) {
            return;
        }

        downloadProgress.put(
                fileId,
                Math.max(0, Math.min(100, percentage))
        );

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public SongViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_drive_song, parent, false);

        return new SongViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull SongViewHolder holder,
            int position
    ) {
        DriveFile file = files.get(position);

        holder.title.setText(file.getName());

        if (file.isFolder()) {

            holder.artist.setText("Folder");
            holder.status.setText("");

            holder.downloadButton.setVisibility(View.GONE);
            holder.downloadButton.setOnClickListener(null);

            holder.itemView.setOnClickListener(v -> {
                if (folderListener != null) {
                    folderListener.onFolderClick(
                            file.getId(),
                            file.getName()
                    );
                }
            });

        } else {

            holder.artist.setText("Google Drive audio");
            holder.downloadButton.setVisibility(View.VISIBLE);

            boolean downloaded =
                    localAudioNames.contains(file.getName());

            boolean downloading =
                    downloadingIds.contains(file.getId());

            if (downloaded) {

                holder.status.setText("✓ Available locally");

                holder.downloadButton.setAlpha(0.30f);
                holder.downloadButton.setEnabled(false);
                holder.downloadButton.setOnClickListener(null);

            } else if (downloading) {

                Integer progress = downloadProgress.get(file.getId());

                if (progress != null && progress > 0) {
                    holder.status.setText("Downloading " + progress + "%");
                } else {
                    holder.status.setText("Downloading...");
                }

                // Keep the button clickable so the user can cancel.
                holder.downloadButton.setAlpha(0.75f);
                holder.downloadButton.setEnabled(true);

                holder.downloadButton.setOnClickListener(v -> {
                    if (downloadListener != null) {
                        downloadListener.onDownloadClick(file);
                    }
                });

            } else {

                holder.status.setText("Not downloaded");

                holder.downloadButton.setAlpha(1.0f);
                holder.downloadButton.setEnabled(true);

                holder.downloadButton.setOnClickListener(v -> {
                    if (downloadListener != null) {
                        downloadListener.onDownloadClick(file);
                    }
                });
            }

            holder.itemView.setOnClickListener(v -> {
                if (songListener != null) {
                    songListener.onSongClick(
                            DriveSongMapper.toSong(file)
                    );
                }
            });
        }
    }

    @Override
    public int getItemCount() {
        return files.size();
    }

    static class SongViewHolder extends RecyclerView.ViewHolder {

        final TextView title;
        final TextView artist;
        final TextView status;
        final ImageButton downloadButton;

        SongViewHolder(@NonNull View itemView) {
            super(itemView);

            title = itemView.findViewById(R.id.txtDriveSongTitle);
            artist = itemView.findViewById(R.id.txtDriveSongArtist);
            status = itemView.findViewById(R.id.txtDriveSongStatus);
            downloadButton = itemView.findViewById(R.id.btnDriveDownload);
        }
    }
}
