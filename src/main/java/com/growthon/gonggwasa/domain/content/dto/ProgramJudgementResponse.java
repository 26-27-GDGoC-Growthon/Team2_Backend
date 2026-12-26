package com.growthon.gonggwasa.domain.content.dto;

import com.growthon.gonggwasa.domain.content.type.ProgramVerdict;

/** fallback: verdict가 AMBIGUOUS인데 제목을 판단할 수 없을 때 대신 쓸 값(STUDY 또는 DISTRACTION). 그 밖에는 null */
public record ProgramJudgementResponse(ProgramVerdict verdict, ProgramVerdict fallback) {
    public static final ProgramJudgementResponse UNKNOWN = new ProgramJudgementResponse(ProgramVerdict.UNKNOWN, null);
}
