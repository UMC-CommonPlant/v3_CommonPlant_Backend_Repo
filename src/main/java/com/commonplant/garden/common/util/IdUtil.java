package com.commonplant.garden.common.util;

import com.aventrix.jnanoid.jnanoid.NanoIdUtils;

import java.util.UUID;

public class IdUtil {

    private IdUtil() {}

    /*
     * NanoID
     */
    public static String generateNanoId() {
        return NanoIdUtils.randomNanoId(
                NanoIdUtils.DEFAULT_NUMBER_GENERATOR,
                NanoIdUtils.DEFAULT_ALPHABET,
                12
        );
    }

    /*
     * UUID
     */
    // 하이픈 없는 랜덤 UUID 생성 (32자)
    public static String generateUuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
