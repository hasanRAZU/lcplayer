
package com.lcplayer.music.ui.gallery;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Size;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.lcplayer.music.R;
import com.lcplayer.music.data.gallery.GalleryPhoto;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GalleryPhotoAdapter
        extends RecyclerView.Adapter<GalleryPhotoAdapter.PhotoViewHolder> {

    public interface OnPhotoClickListener {
        void onPhotoClick(GalleryPhoto photo, int position);
    }

    public interface OnSelectionChangedListener {
        void onSelectionChanged(int selectedCount);
    }

    private final ContentResolver contentResolver;

    private final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    private final ExecutorService thumbnailExecutor =
            Executors.newFixedThreadPool(3);

    private final List<GalleryPhoto> photos = new ArrayList<>();

    private final Set<String> selectedUris = new HashSet<>();

    private final OnPhotoClickListener clickListener;

    private OnSelectionChangedListener selectionChangedListener;

    private boolean selectionMode = false;
    private static final String PAYLOAD_SELECTION = "selection";


    public GalleryPhotoAdapter(
            Context context,
            OnPhotoClickListener clickListener
    ) {
        contentResolver =
                context.getApplicationContext().getContentResolver();

        this.clickListener = clickListener;
    }

    public void setOnSelectionChangedListener(
            OnSelectionChangedListener listener
    ) {
        selectionChangedListener = listener;
    }

    @NonNull
    @Override
    public PhotoViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_gallery_photo, parent, false);

        return new PhotoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull PhotoViewHolder holder,
            int position
    ) {
        GalleryPhoto photo = photos.get(position);

        Uri uri = photo.getUri();

        String photoKey = uri.toString();

        holder.imageView.setImageResource(
                android.R.drawable.ic_menu_gallery
        );

        holder.imageView.setTag(uri);

        holder.imageView.setContentDescription(
                photo.getDisplayName()
        );

        updateSelectionAppearance(holder, photoKey);

        holder.itemView.setOnClickListener(view -> {

            int currentPosition =
                    holder.getBindingAdapterPosition();

            if (currentPosition == RecyclerView.NO_POSITION) {
                return;
            }

            GalleryPhoto currentPhoto = photos.get(currentPosition);

            if (selectionMode) {
                toggleSelection(currentPhoto);
            } else if (clickListener != null) {
                clickListener.onPhotoClick(
                        currentPhoto,
                        currentPosition
                );
            }
        });

        holder.itemView.setOnLongClickListener(view -> {

            int currentPosition =
                    holder.getBindingAdapterPosition();

            if (currentPosition == RecyclerView.NO_POSITION) {
                return false;
            }

            GalleryPhoto currentPhoto = photos.get(currentPosition);

            if (!selectionMode) {
                selectionMode = true;
            }

            toggleSelection(currentPhoto);

            return true;
        });

        loadThumbnail(holder.imageView, uri);
    }

    @Override
    public void onBindViewHolder(
            @NonNull PhotoViewHolder holder,
            int position,
            @NonNull List<Object> payloads
    ) {
        if (!payloads.isEmpty()
                && PAYLOAD_SELECTION.equals(payloads.get(0))) {

            GalleryPhoto photo = photos.get(position);

            updateSelectionAppearance(
                    holder,
                    photo.getUri().toString()
            );

            return;
        }

        onBindViewHolder(holder, position);
    }

    private void updateSelectionAppearance(
            PhotoViewHolder holder,
            String photoKey
    ) {
        if (selectedUris.contains(photoKey)) {

            holder.imageView.setColorFilter(
                    Color.argb(100, 30, 120, 255)
            );

            holder.itemView.setBackgroundColor(
                    Color.rgb(30, 120, 255)
            );

        } else {

            holder.imageView.clearColorFilter();

            holder.itemView.setBackgroundColor(
                    Color.TRANSPARENT
            );
        }
    }

    private void toggleSelection(GalleryPhoto photo) {

        String key = photo.getUri().toString();

        if (selectedUris.contains(key)) {
            selectedUris.remove(key);
        } else {
            selectedUris.add(key);
        }

        if (selectedUris.isEmpty()) {
            selectionMode = false;
        }

        notifySelectionItemChanged(key);
        notifySelectionChanged();
    }

    private void notifySelectionItemChanged(String key) {

        for (int i = 0; i < photos.size(); i++) {

            if (photos.get(i).getUri().toString().equals(key)) {
                notifyItemChanged(i, PAYLOAD_SELECTION);
                return;
            }
        }
    }

    public void selectAll() {

        selectedUris.clear();

        for (GalleryPhoto photo : photos) {
            selectedUris.add(photo.getUri().toString());
        }

        selectionMode = !photos.isEmpty();

        notifyItemRangeChanged(
                0,
                photos.size(),
                PAYLOAD_SELECTION
        );

        notifySelectionChanged();
    }

    public void clearSelection() {

        selectedUris.clear();
        selectionMode = false;

        notifyItemRangeChanged(
                0,
                photos.size(),
                PAYLOAD_SELECTION
        );

        notifySelectionChanged();
    }

    public boolean isSelectionMode() {
        return selectionMode;
    }

    public boolean isSelected(GalleryPhoto photo) {
        return selectedUris.contains(photo.getUri().toString());
    }

    public int getSelectedCount() {
        return selectedUris.size();
    }

    public List<GalleryPhoto> getSelectedPhotos() {

        List<GalleryPhoto> selectedPhotos = new ArrayList<>();

        for (GalleryPhoto photo : photos) {

            if (selectedUris.contains(photo.getUri().toString())) {
                selectedPhotos.add(photo);
            }
        }

        return selectedPhotos;
    }

    private void notifySelectionChanged() {

        if (selectionChangedListener != null) {
            selectionChangedListener.onSelectionChanged(
                    selectedUris.size()
            );
        }
    }

    private void loadThumbnail(
            ImageView imageView,
            Uri uri
    ) {
        thumbnailExecutor.execute(() -> {

            Bitmap bitmap = null;

            try {
                bitmap = contentResolver.loadThumbnail(
                        uri,
                        new Size(300, 300),
                        null
                );

            } catch (Exception firstError) {

                try (InputStream input =
                             contentResolver.openInputStream(uri)) {

                    if (input != null) {

                        BitmapFactory.Options options =
                                new BitmapFactory.Options();

                        options.inJustDecodeBounds = true;

                        BitmapFactory.decodeStream(
                                input, null, options
                        );

                        int width = options.outWidth;
                        int height = options.outHeight;

                        if (width > 0 && height > 0) {

                            int sampleSize = 1;

                            while (width / sampleSize > 300
                                    || height / sampleSize > 300) {

                                sampleSize *= 2;
                            }

                            try (InputStream secondInput =
                                         contentResolver.openInputStream(uri)) {

                                if (secondInput != null) {

                                    BitmapFactory.Options decodeOptions =
                                            new BitmapFactory.Options();

                                    decodeOptions.inSampleSize =
                                            sampleSize;

                                    bitmap = BitmapFactory.decodeStream(
                                            secondInput,
                                            null,
                                            decodeOptions
                                    );
                                }
                            }
                        }
                    }

                } catch (Exception ignored) {
                    // Photo may have been removed or access revoked.
                }
            }

            Bitmap result = bitmap;

            mainHandler.post(() -> {

                Object currentTag = imageView.getTag();

                if (result != null && uri.equals(currentTag)) {
                    imageView.setImageBitmap(result);
                }
            });
        });
    }

    public void setPhotos(List<GalleryPhoto> newPhotos) {

        photos.clear();

        if (newPhotos != null) {
            photos.addAll(newPhotos);
        }

        Set<String> availableUris = new HashSet<>();

        for (GalleryPhoto photo : photos) {
            availableUris.add(photo.getUri().toString());
        }

        selectedUris.retainAll(availableUris);

        if (selectedUris.isEmpty()) {
            selectionMode = false;
        }

        notifyDataSetChanged();

        notifySelectionChanged();
    }

    public List<GalleryPhoto> getPhotos() {
        return new ArrayList<>(photos);
    }

    @Override
    public int getItemCount() {
        return photos.size();
    }

    public void shutdown() {
        thumbnailExecutor.shutdown();
    }

    public static class PhotoViewHolder
            extends RecyclerView.ViewHolder {

        final ImageView imageView;

        public PhotoViewHolder(@NonNull View itemView) {
            super(itemView);

            imageView =
                    itemView.findViewById(R.id.imgGalleryPhoto);
        }
    }
}
