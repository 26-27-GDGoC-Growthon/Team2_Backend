package com.growthon.gonggwasa.domain.oauth.type;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum OAuthProvider {
    GOOGLE,
    KAKAO;

    /** 주소에 쓰는 소문자 이름 */
    public String path() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<OAuthProvider> fromPath(String path) {
        return Arrays.stream(values()).filter(p -> p.path().equals(path)).findFirst();
    }
}
