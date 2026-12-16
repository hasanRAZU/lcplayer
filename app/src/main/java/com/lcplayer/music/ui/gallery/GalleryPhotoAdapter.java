
package com.lcplayer.music.ui.gallery;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GalleryPhotoAdapter
        extends RecyclerView.Adapter<GalleryPhotoAdapter.PhotoViewHolder> {

    public interface OnPhotoClickListener {
        void onPhotoClick(GalleryPhoto photo, int position);
    }

    private final ContentResolver contentResolver;
    private final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    private final ExecutorService thumbnailExecutor =
            Executors.newFixedThreadPool(3);

    private final List<GalleryPhoto> photos = new ArrayList<>();
    private final OnPhotoClickListener clickListener;

    public GalleryPhotoAdapter(
            Context context,
            OnPhotoClickListener clickListener
    ) {
        contentResolver =
                context.getApplicationContext().getContentResolver();

        this.clickListener = clickListener;
    }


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

        holder.imageView.setImageResource(
                android.R.drawable.ic_menu_gallery
        );

        holder.imageView.setTag(uri);

        holder.imageView.setContentDescription(
                photo.getDisplayName()
        );

        holder.itemView.setOnClickListener(view -> {

            int currentPosition =
                    holder.getBindingAdapterPosition();

            if (currentPosition != RecyclerView.NO_POSITION
                    && clickListener != null) {

                clickListener.onPhotoClick(
                        photos.get(currentPosition),
                        currentPosition
                );
            }
        });

        loadThumbnail(holder.imageView, uri);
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

                // Fallback: decode a smaller version of the original image.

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

        notifyDataSetChanged();
    }

    public List<GalleryPhoto> getPhotos() {
        return new ArrayList<>(photos);
    }

    @Override
    public int getItemCount() {
        return photos.size();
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
