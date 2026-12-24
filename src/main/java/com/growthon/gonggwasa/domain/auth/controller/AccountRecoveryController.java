package com.growthon.gonggwasa.domain.auth.controller;

import com.growthon.gonggwasa.domain.auth.dto.FindEmailRequest;
import com.growthon.gonggwasa.domain.auth.dto.FindEmailResponse;
import com.growthon.gonggwasa.domain.auth.dto.ForgotPasswordRequest;
import com.growthon.gonggwasa.domain.auth.dto.RecoveryOptionsResponse;
import com.growthon.gonggwasa.domain.auth.dto.ResetPasswordRequest;
import com.growthon.gonggwasa.domain.auth.service.AccountRecoveryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AccountRecoveryController {
    private final AccountRecoveryService service;

    @GetMapping("/recovery-options")
    public ResponseEntity<RecoveryOptionsResponse> options() {
        return ResponseEntity.ok(new RecoveryOptionsResponse(service.mailEnabled()));
    }

    @PostMapping("/find-email")
    public ResponseEntity<FindEmailResponse> findEmail(
            @Valid @RequestBody FindEmailRequest request,
            HttpServletRequest http
    ) {
        return ResponseEntity.ok(new FindEmailResponse(service.findEmails(http.getRemoteAddr(), request.nickname())));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest http
    ) {
        service.sendResetLink(http.getRemoteAddr(), request.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reset-password/token")
    public ResponseEntity<Void> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            HttpServletRequest http
    ) {
        service.resetPassword(http.getRemoteAddr(), request);
        return ResponseEntity.noContent().build();
    }
}
