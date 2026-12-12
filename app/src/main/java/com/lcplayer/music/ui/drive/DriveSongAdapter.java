
package com.lcplayer.music.ui.drive;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.remote.drive.DriveFile;
import com.lcplayer.music.data.remote.drive.DriveSongMapper;
import com.lcplayer.music.domain.model.Song;

import java.util.ArrayList;
import java.util.List;

public class DriveSongAdapter
        extends RecyclerView.Adapter<DriveSongAdapter.SongViewHolder> {

    public interface OnSongClickListener {
        void onSongClick(Song song);
    }

    public interface OnFolderClickListener {
        void onFolderClick(String folderId, String folderName);
    }

    private final List<DriveFile> files = new ArrayList<>();

    private final OnSongClickListener songListener;
    private final OnFolderClickListener folderListener;

    public DriveSongAdapter(
            OnSongClickListener songListener,
            OnFolderClickListener folderListener
    ) {
        this.songListener = songListener;
        this.folderListener = folderListener;
    }

    public void setFiles(List<DriveFile> newFiles) {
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

        SongViewHolder(@NonNull View itemView) {
            super(itemView);

            title = itemView.findViewById(R.id.txtDriveSongTitle);
            artist = itemView.findViewById(R.id.txtDriveSongArtist);
        }
    }
}
