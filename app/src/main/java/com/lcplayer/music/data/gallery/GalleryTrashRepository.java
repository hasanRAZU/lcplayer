
package com.lcplayer.music.data.gallery;

import android.content.Context;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class GalleryTrashRepository {

    private final GalleryRepository photoRepository;
    private final GalleryVideoRepository videoRepository;

    public GalleryTrashRepository(Context context) {
        photoRepository = new GalleryRepository(context);
        videoRepository = new GalleryVideoRepository(context);
    }

    public List<GalleryTrashFolder> getTrashFolders() {

        Map<String, int[]> folderCounts = new LinkedHashMap<>();

        List<GalleryPhoto> photos = getTrashPhotosSafely();
        List<GalleryVideo> videos = getTrashVideosSafely();

        for (GalleryPhoto photo : photos) {

            String folderName = normalizeFolderName(
                    photo.getFolderName()
            );

            int[] counts = folderCounts.computeIfAbsent(
                    folderName,
                    key -> new int[2]
            );

            counts[0]++;
        }

        for (GalleryVideo video : videos) {

            String folderName = normalizeFolderName(
                    video.getFolderName()
            );

            int[] counts = folderCounts.computeIfAbsent(
                    folderName,
                    key -> new int[2]
            );

            counts[1]++;
        }

        List<GalleryTrashFolder> result = new ArrayList<>();

        for (Map.Entry<String, int[]> entry
                : folderCounts.entrySet()) {

            int[] counts = entry.getValue();

            result.add(new GalleryTrashFolder(
                    entry.getKey(),
                    counts[0],
                    counts[1]
            ));
        }

        return result;
    }

    public List<GalleryTrashItem> getTrashItems(
            String requestedFolderName
    ) {

        List<GalleryTrashItem> result = new ArrayList<>();

        if (requestedFolderName == null) {
            return result;
        }

        List<GalleryPhoto> photos = getTrashPhotosSafely();

        for (GalleryPhoto photo : photos) {

            String folderName = normalizeFolderName(
                    photo.getFolderName()
            );

            if (folderName.equals(requestedFolderName)) {

                result.add(new GalleryTrashItem(
                        photo.getUri(),
                        photo.getDisplayName(),
                        folderName,
                        GalleryTrashItem.TYPE_PHOTO,
                        0L
                ));
            }
        }

        List<GalleryVideo> videos = getTrashVideosSafely();

        for (GalleryVideo video : videos) {

            String folderName = normalizeFolderName(
                    video.getFolderName()
            );

            if (folderName.equals(requestedFolderName)) {

                result.add(new GalleryTrashItem(
                        video.getUri(),
                        video.getDisplayName(),
                        folderName,
                        GalleryTrashItem.TYPE_VIDEO,
                        video.getDuration()
                ));
            }
        }

        return result;
    }

    private List<GalleryPhoto> getTrashPhotosSafely() {

        try {
            return photoRepository.getTrashPhotos();

        } catch (SecurityException e) {
            return new ArrayList<>();
        }
    }

    private List<GalleryVideo> getTrashVideosSafely() {

        try {
            return videoRepository.getTrashVideos();

        } catch (SecurityException e) {
            return new ArrayList<>();
        }
    }

    private String normalizeFolderName(String folderName) {

        if (folderName == null || folderName.trim().isEmpty()) {
            return "Other";
        }

        return folderName.trim();
    }
}
