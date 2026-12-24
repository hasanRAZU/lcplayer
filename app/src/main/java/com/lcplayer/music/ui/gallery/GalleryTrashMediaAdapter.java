
package com.lcplayer.music.ui.gallery;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.CancellationSignal;
import android.util.Size;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryTrashItem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class GalleryTrashMediaAdapter
        extends RecyclerView.Adapter<GalleryTrashMediaAdapter.MediaViewHolder> {

    private static final String PAYLOAD_SELECTION = "payload_selection";

    public interface OnRecoverClickListener {
        void onRecoverClick(GalleryTrashItem item);
    }

    public interface OnSelectionChangedListener {
        void onSelectionChanged(int selectedCount);
    }

    private final ContentResolver resolver;
    private final OnRecoverClickListener recoverListener;
    private final OnSelectionChangedListener selectionListener;

    private final ExecutorService thumbnailExecutor =
            Executors.newFixedThreadPool(3);

    private final Set<String> selectedUris = new HashSet<>();
    private final List<GalleryTrashItem> items = new ArrayList<>();

    private boolean selectionMode = false;

    public GalleryTrashMediaAdapter(
            ContentResolver resolver,
            OnRecoverClickListener recoverListener,
            OnSelectionChangedListener selectionListener
    ) {
        this.resolver = resolver;
        this.recoverListener = recoverListener;
        this.selectionListener = selectionListener;
    }

    @NonNull
    @Override
    public MediaViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_gallery_trash_media, parent, false);

        return new MediaViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull MediaViewHolder holder,
            int position
    ) {
        bindItem(holder, position);
    }

    @Override
    public void onBindViewHolder(
            @NonNull MediaViewHolder holder,
            int position,
            @NonNull List<Object> payloads
    ) {
        if (!payloads.isEmpty()) {
            updateSelectionUi(holder, items.get(position));
        } else {
            bindItem(holder, position);
        }
    }

    private void bindItem(MediaViewHolder holder, int position) {

        GalleryTrashItem item = items.get(position);

        holder.txtName.setText(item.getDisplayName());
        holder.txtType.setText(item.isVideo() ? "Video" : "Photo");

        updateSelectionUi(holder, item);

        holder.checkBox.setOnCheckedChangeListener((buttonView, checked) -> {
            String key = item.getUri().toString();

            if (checked) {
                selectedUris.add(key);
            } else {
                selectedUris.remove(key);
            }

            notifySelectionChanged();
        });

        holder.itemView.setOnClickListener(v -> {

            int currentPosition = holder.getBindingAdapterPosition();

            if (currentPosition == RecyclerView.NO_POSITION) {
                return;
            }

            if (selectionMode) {
                toggleSelection(currentPosition);
            }
        });

        holder.itemView.setOnLongClickListener(v -> {

            int currentPosition = holder.getBindingAdapterPosition();

            if (currentPosition == RecyclerView.NO_POSITION) {
                return true;
            }

            GalleryTrashItem currentItem = items.get(currentPosition);

            if (!selectionMode) {
                selectionMode = true;
                selectedUris.clear();
            }

            selectedUris.add(currentItem.getUri().toString());

            refreshSelectionUi();
            notifySelectionChanged();

            return true;
        });

        holder.btnRecover.setOnClickListener(v -> {
            if (recoverListener != null) {
                recoverListener.onRecoverClick(item);
            }
        });

        loadThumbnail(holder, item.getUri());
    }

    private void updateSelectionUi(
            MediaViewHolder holder,
            GalleryTrashItem item
    ) {
        String key = item.getUri().toString();

        holder.checkBox.setOnCheckedChangeListener(null);

        holder.checkBox.setVisibility(
                selectionMode ? View.VISIBLE : View.GONE
        );

        holder.checkBox.setChecked(selectedUris.contains(key));

        holder.checkBox.setOnCheckedChangeListener((buttonView, checked) -> {

            if (checked) {
                selectedUris.add(key);
            } else {
                selectedUris.remove(key);
            }

            notifySelectionChanged();
        });
    }

    private void refreshSelectionUi() {
        if (getItemCount() > 0) {
            notifyItemRangeChanged(
                    0,
                    getItemCount(),
                    PAYLOAD_SELECTION
            );
        }
    }

    private void loadThumbnail(
            MediaViewHolder holder,
            Uri uri
    ) {
        holder.thumbnail.setTag(uri);
        holder.thumbnail.setImageDrawable(null);

        thumbnailExecutor.execute(() -> {

            Bitmap bitmap = null;

            try {
                bitmap = resolver.loadThumbnail(
                        uri,
                        new Size(160, 160),
                        new CancellationSignal()
                );
            } catch (Exception ignored) {
            }

            Bitmap result = bitmap;

            holder.thumbnail.post(() -> {

                if (uri.equals(holder.thumbnail.getTag())) {
                    if (result != null) {
                        holder.thumbnail.setImageBitmap(result);
                    }
                }
            });
        });
    }

    public void setItems(List<GalleryTrashItem> newItems) {

        items.clear();

        if (newItems != null) {
            items.addAll(newItems);
        }

        selectedUris.clear();
        selectionMode = false;

        notifyDataSetChanged();
        notifySelectionChanged();
    }

    public void enterSelectionMode() {

        if (selectionMode) {
            return;
        }

        selectionMode = true;

        refreshSelectionUi();
        notifySelectionChanged();
    }

    public void exitSelectionMode() {

        selectionMode = false;
        selectedUris.clear();

        refreshSelectionUi();
        notifySelectionChanged();
    }

    public void toggleSelection(int position) {

        if (position < 0 || position >= items.size()) {
            return;
        }

        selectionMode = true;

        String key = items.get(position).getUri().toString();

        if (selectedUris.contains(key)) {
            selectedUris.remove(key);
        } else {
            selectedUris.add(key);
        }

        refreshSelectionUi();
        notifySelectionChanged();
    }

    public void selectAll() {

        selectionMode = true;
        selectedUris.clear();

        for (GalleryTrashItem item : items) {
            selectedUris.add(item.getUri().toString());
        }

        refreshSelectionUi();
        notifySelectionChanged();
    }

    public void clearSelection() {

        selectedUris.clear();

        refreshSelectionUi();
        notifySelectionChanged();
    }

    public boolean isAllSelected() {
        return !items.isEmpty()
                && selectedUris.size() == items.size();
    }

    public boolean isSelectionMode() {
        return selectionMode;
    }

    public int getSelectedCount() {
        return selectedUris.size();
    }

    public List<GalleryTrashItem> getSelectedItems() {

        List<GalleryTrashItem> selected = new ArrayList<>();

        for (GalleryTrashItem item : items) {
            if (selectedUris.contains(item.getUri().toString())) {
                selected.add(item);
            }
        }

        return selected;
    }

    private void notifySelectionChanged() {

        if (selectionListener != null) {
            selectionListener.onSelectionChanged(
                    selectedUris.size()
            );
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public void shutdown() {
        thumbnailExecutor.shutdownNow();
    }

    static final class MediaViewHolder extends RecyclerView.ViewHolder {

        final ImageView thumbnail;
        final TextView txtName;
        final TextView txtType;
        final Button btnRecover;
        final CheckBox checkBox;

        MediaViewHolder(@NonNull View itemView) {
            super(itemView);

            thumbnail = itemView.findViewById(R.id.imgTrashMediaThumbnail);
            txtName = itemView.findViewById(R.id.txtTrashMediaName);
            txtType = itemView.findViewById(R.id.txtTrashMediaType);
            btnRecover = itemView.findViewById(R.id.btnRecoverTrashMedia);
            checkBox = itemView.findViewById(R.id.chkTrashMedia);
        }
    }
}
