package com.growthon.gonggwasa.domain.studyprep.dto;

/**
 * preparing: 노트북이 공부 준비 화면을 열어 두었는지.
 * flip: 노트북에 휴대폰 뒤집기 안내가 떠 있는지. 휴대폰은 이 값으로 자기 화면을 노트북과 같은 순간에 바꾼다.
 */
public record StudyPrepResponse(boolean preparing, boolean flip) {
}
