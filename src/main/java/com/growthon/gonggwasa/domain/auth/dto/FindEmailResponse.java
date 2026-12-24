package com.growthon.gonggwasa.domain.auth.dto;

import java.util.List;

/** emails: 일부를 가린 이메일(ab***@example.com) */
public record FindEmailResponse(List<String> emails) {
}
