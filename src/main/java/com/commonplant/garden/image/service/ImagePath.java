package com.commonplant.garden.image.service;

import java.util.regex.Pattern;

/**
 * 도메인별 이미지 저장 경로. 파일명은 저장할 때 UUID 로 생성된다.
 *
 * <pre>
 * user   images/users/{nanoId}
 * place  images/places/{placeCode}
 * plant  images/places/{placeCode}/plants/{plantId}
 * memo   images/places/{placeCode}/plants/{plantId}/memos/{memoId}
 * </pre>
 */
public record ImagePath(String directory) {

    private static final String ROOT = "images";
    // 경로를 벗어나는 값("../" 등)을 막기 위해 허용하는 문자
    private static final Pattern SAFE_SEGMENT = Pattern.compile("[A-Za-z0-9_-]+");

    public ImagePath {
        if (directory == null || directory.isBlank()
                || directory.startsWith("/")
                || directory.endsWith("/")
                || directory.contains("//")
                || directory.contains("..")) {
            throw new IllegalArgumentException("Invalid image directory");
        }
    }

    public static ImagePath user(String nanoId) {
        return new ImagePath(ROOT + "/users/" + segment("nanoId", nanoId));
    }

    public static ImagePath place(String placeCode) {
        return new ImagePath(ROOT + "/places/" + segment("placeCode", placeCode));
    }

    public static ImagePath plant(String placeCode, Long plantId) {
        return new ImagePath(place(placeCode).directory() + "/plants/" + positiveId("plantId", plantId));
    }

    public static ImagePath memo(String placeCode, Long plantId, Long memoId) {
        return new ImagePath(plant(placeCode, plantId).directory()
                + "/memos/" + positiveId("memoId", memoId));
    }

    /** 경로에 넣을 문자열 검증 */
    private static String segment(String name, String value) {
        if (value == null || !SAFE_SEGMENT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid " + name);
        }
        return value;
    }

    /** 경로에 넣을 ID 검증. 아직 저장되지 않은 엔티티의 ID(null)도 여기서 걸린다. */
    private static long positiveId(String name, Long value) {
        if (value == null || value <= 0) {
            throw new IllegalArgumentException("Invalid " + name);
        }
        return value;
    }
}
