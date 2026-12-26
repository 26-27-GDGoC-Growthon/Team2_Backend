package com.growthon.gonggwasa.domain.content.type;

/** 페이지 제목이 공부 목표에 맞는 내용인지에 대한 판단. UNKNOWN이면 기존 규칙대로 분류한다. */
public enum ContentVerdict {
    EDUCATIONAL,
    NOT_EDUCATIONAL,
    UNKNOWN
}
