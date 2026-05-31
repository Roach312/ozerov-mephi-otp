package ru.mephi.otp.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ru.mephi.otp.dto.MessageResponse;
import ru.mephi.otp.dto.OtpConfigRequest;
import ru.mephi.otp.dto.OtpConfigResponse;
import ru.mephi.otp.dto.UserResponse;
import ru.mephi.otp.service.AdminUserService;
import ru.mephi.otp.service.OtpConfigService;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final OtpConfigService configService;
    private final AdminUserService adminUserService;

    public AdminController(OtpConfigService configService, AdminUserService adminUserService) {
        this.configService = configService;
        this.adminUserService = adminUserService;
    }

    @GetMapping("/otp-config")
    public ResponseEntity<OtpConfigResponse> getConfig() {
        return ResponseEntity.ok(OtpConfigResponse.from(configService.getConfig()));
    }

    @PutMapping("/otp-config")
    public ResponseEntity<OtpConfigResponse> updateConfig(@Valid @RequestBody OtpConfigRequest request) {
        return ResponseEntity.ok(OtpConfigResponse.from(configService.updateConfig(request)));
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> listUsers() {
        return ResponseEntity.ok(adminUserService.listNonAdmins());
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<MessageResponse> deleteUser(@PathVariable Long id) {
        adminUserService.deleteUser(id);
        return ResponseEntity.ok(new MessageResponse("User " + id + " and related OTP codes deleted"));
    }
}
