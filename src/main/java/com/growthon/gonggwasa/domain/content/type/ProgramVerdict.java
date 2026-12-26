package com.growthon.gonggwasa.domain.content.type;

/**
 * 프로그램 이름만 보고 한 판단. AMBIGUOUS는 보는 내용에 따라 달라지는 사이트(예: YouTube)로, 페이지 제목으로 다시 판단한다.
 * UNKNOWN은 판단하지 못한 경우이며 Helper가 나중에 다시 묻는다.
 */
public enum ProgramVerdict {
    STUDY,
    DISTRACTION,
    AMBIGUOUS,
    UNKNOWN
}
