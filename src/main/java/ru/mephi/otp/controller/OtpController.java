package ru.mephi.otp.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ru.mephi.otp.dto.GenerateOtpRequest;
import ru.mephi.otp.dto.GenerateOtpResponse;
import ru.mephi.otp.dto.ValidateOtpRequest;
import ru.mephi.otp.dto.ValidateOtpResponse;
import ru.mephi.otp.security.AppUserDetails;
import ru.mephi.otp.service.OtpService;

@RestController
@RequestMapping("/api/otp")
public class OtpController {

    private final OtpService otpService;

    public OtpController(OtpService otpService) {
        this.otpService = otpService;
    }

    @PostMapping("/generate")
    public ResponseEntity<GenerateOtpResponse> generate(
            @AuthenticationPrincipal AppUserDetails principal,
            @Valid @RequestBody GenerateOtpRequest request) {
        return ResponseEntity.ok(otpService.generate(principal.getUser(), request));
    }

    @PostMapping("/validate")
    public ResponseEntity<ValidateOtpResponse> validate(
            @AuthenticationPrincipal AppUserDetails principal,
            @Valid @RequestBody ValidateOtpRequest request) {
        return ResponseEntity.ok(otpService.validate(principal.getUser(), request));
    }
}
