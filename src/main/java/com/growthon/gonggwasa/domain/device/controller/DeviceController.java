package com.growthon.gonggwasa.domain.device.controller;

import com.growthon.gonggwasa.domain.device.dto.ConfirmPairingRequest;
import com.growthon.gonggwasa.domain.device.dto.ConfirmPairingResponse;
import com.growthon.gonggwasa.domain.device.dto.DeviceResponse;
import com.growthon.gonggwasa.domain.device.dto.HeartbeatRequest;
import com.growthon.gonggwasa.domain.device.dto.HeartbeatResponse;
import com.growthon.gonggwasa.domain.device.dto.PairingResponse;
import com.growthon.gonggwasa.domain.device.entity.Device;
import com.growthon.gonggwasa.domain.device.security.DeviceContext;
import com.growthon.gonggwasa.domain.device.service.DeviceService;
import com.growthon.gonggwasa.domain.device.type.PairingKind;
import com.growthon.gonggwasa.domain.user.entity.User;
import com.growthon.gonggwasa.domain.user.repository.UserRepository;
import com.growthon.gonggwasa.global.exception.CustomException;
import com.growthon.gonggwasa.global.exception.code.CommonErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class DeviceController {
    private final DeviceService deviceService;
    private final UserRepository userRepository;
    private final Clock clock;

    /** (사용자) 연결 코드 발급. kind=PHONE이면 휴대폰용(QR), 기본은 PC Helper용. */
    @PostMapping("/api/device-pairings")
    public ResponseEntity<PairingResponse> createPairing(
            @AuthenticationPrincipal Long userId,
            @RequestParam(defaultValue = "DESKTOP") PairingKind kind
    ) {
        var pairing = deviceService.createPairing(userId, kind);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new PairingResponse(pairing.code(), pairing.expiresAt()));
    }

    /** (Helper·휴대폰, 인증 없음) 연결 코드로 기기 등록 */
    @PostMapping("/api/device-pairings/confirm")
    public ResponseEntity<ConfirmPairingResponse> confirm(
            @Valid @RequestBody ConfirmPairingRequest request,
            HttpServletRequest http
    ) {
        var paired = deviceService.confirm(
                http.getRemoteAddr(), request.code(), request.deviceName(), request.platform(), request.helperVersion());
        String nickname = userRepository.findById(paired.device().getUserId()).map(User::getNickname).orElse(null);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ConfirmPairingResponse(paired.device().getId(), paired.token(), nickname));
    }

    /** (사용자) 내 기기 목록 */
    @GetMapping("/api/devices")
    public ResponseEntity<List<DeviceResponse>> list(@AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(deviceService.list(userId).stream().map(this::toResponse).toList());
    }

    @GetMapping("/api/devices/{deviceId}")
    public ResponseEntity<DeviceResponse> get(@AuthenticationPrincipal Long userId, @PathVariable Long deviceId) {
        return ResponseEntity.ok(toResponse(deviceService.get(userId, deviceId)));
    }

    /** (Helper·휴대폰) 살아 있음을 알린다. 자기 자신의 id로만 호출할 수 있다. */
    @PostMapping("/api/devices/{deviceId}/heartbeat")
    public ResponseEntity<HeartbeatResponse> heartbeat(
            Authentication authentication,
            @PathVariable Long deviceId,
            @Valid @RequestBody(required = false) HeartbeatRequest request
    ) {
        if (!deviceId.equals(DeviceContext.deviceId(authentication))) {
            throw new CustomException(CommonErrorCode.FORBIDDEN);
        }
        HeartbeatRequest r = request == null ? new HeartbeatRequest(null, null, null, null, null) : request;
        Device device = deviceService.heartbeat(
                deviceId, r.helperVersion(), r.sensor(), r.vibration(), r.hidden(), r.siteRead());
        return ResponseEntity.ok(new HeartbeatResponse(
                clock.instant(), deviceService.statusOf(device), deviceService.laptopConnected(device.getUserId())));
    }

    /** 연결 해제: 기기 토큰이 즉시 무효가 된다. 사용자는 모든 기기를, 휴대폰은 자기 자신만 해제할 수 있다. */
    @DeleteMapping("/api/devices/{deviceId}")
    public ResponseEntity<Void> revoke(
            Authentication authentication,
            @AuthenticationPrincipal Long userId,
            @PathVariable Long deviceId
    ) {
        Long self = DeviceContext.deviceId(authentication);
        if (self != null && !self.equals(deviceId)) {
            throw new CustomException(CommonErrorCode.FORBIDDEN);
        }
        deviceService.revoke(userId, deviceId);
        return ResponseEntity.noContent().build();
    }

    private DeviceResponse toResponse(Device device) {
        return DeviceResponse.of(device, deviceService.statusOf(device));
    }
}
