package com.growthon.gonggwasa.domain.session.dto;

/** endedAgoMs: 종료 버튼을 누른 때가 지금보다 몇 ms 전인지(선택, 최대 60초). 본문 자체를 생략할 수 있다. */
public record CompleteSessionRequest(Long endedAgoMs) {
}
