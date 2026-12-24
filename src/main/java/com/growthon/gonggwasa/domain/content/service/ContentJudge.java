package com.growthon.gonggwasa.domain.content.service;

import com.growthon.gonggwasa.domain.content.dto.ProgramJudgementResponse;
import com.growthon.gonggwasa.domain.content.type.ContentVerdict;

/** 공부인지 딴짓인지 판단한다. 판단하지 못하면 예외 대신 UNKNOWN을 돌려준다. */
public interface ContentJudge {
    /** 이름만 보고 판단한다. 일반 프로그램은 공부/딴짓 중 하나이고, 웹사이트만 AMBIGUOUS가 될 수 있다. */
    ProgramJudgementResponse judgeProgram(String studyType, String name, boolean site);

    /** 이름만으로 애매한 사이트의 페이지 제목이 공부 목표와 관련 있는지 판단한다. */
    ContentVerdict judgeTitle(String goal, String studyType, String site, String title);
}
