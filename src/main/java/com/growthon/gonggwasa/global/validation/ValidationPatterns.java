package com.growthon.gonggwasa.global.validation;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ValidationPatterns {

    // 이메일: 아이디 최대 64자, 도메인 각 구간 최대 63자, 최상위 도메인 영문 2~63자
    public static final String EMAIL =
            "^(?=[^@]{1,64}@)"
                    + "[A-Za-z0-9_%+-]+(?:[.][A-Za-z0-9_%+-]+)*"
                    + "@"
                    + "(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?[.])+"
                    + "[A-Za-z]{2,63}$";

    // 비밀번호: 공백을 제외한 ASCII 출력 문자
    public static final String PASSWORD = "[!-~]*";

    // 닉네임: 완성형 한글, 영문 대소문자, 숫자
    public static final String NICKNAME = "[가-힣a-zA-Z0-9]+";
}
