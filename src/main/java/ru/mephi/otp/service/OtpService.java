package ru.mephi.otp.service;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import ru.mephi.otp.dao.OtpCodeDao;
import ru.mephi.otp.dto.GenerateOtpRequest;
import ru.mephi.otp.dto.GenerateOtpResponse;
import ru.mephi.otp.dto.ValidateOtpRequest;
import ru.mephi.otp.dto.ValidateOtpResponse;
import ru.mephi.otp.model.OtpCode;
import ru.mephi.otp.model.OtpConfig;
import ru.mephi.otp.model.OtpStatus;
import ru.mephi.otp.model.User;
import ru.mephi.otp.notification.NotificationDispatcher;

@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final OtpCodeDao otpCodeDao;
    private final OtpConfigService configService;
    private final NotificationDispatcher dispatcher;

    public OtpService(OtpCodeDao otpCodeDao,
                      OtpConfigService configService,
                      NotificationDispatcher dispatcher) {
        this.otpCodeDao = otpCodeDao;
        this.configService = configService;
        this.dispatcher = dispatcher;
    }

    public GenerateOtpResponse generate(User user, GenerateOtpRequest request) {
        OtpConfig config = configService.getConfig();
        String code = generateCode(config.getCodeLength());
        OffsetDateTime now = OffsetDateTime.now();

        OtpCode otpCode = new OtpCode();
        otpCode.setUserId(user.getId());
        otpCode.setOperationId(normalize(request.operationId()));
        otpCode.setCode(code);
        otpCode.setStatus(OtpStatus.ACTIVE);
        otpCode.setChannel(request.channel());
        otpCode.setExpiresAt(now.plusSeconds(config.getTtlSeconds()));

        OtpCode saved = otpCodeDao.insert(otpCode);
        log.info("Generated OTP code id={} for user '{}' (operation={}, channel={})",
                saved.getId(), user.getUsername(), saved.getOperationId(), saved.getChannel());

        // Deliver the code through the requested channel (override destination if provided).
        dispatcher.dispatch(request.channel(), user, request.destination(), code);

        return new GenerateOtpResponse(
                saved.getId(),
                saved.getOperationId(),
                saved.getChannel().name(),
                saved.getStatus().name(),
                saved.getExpiresAt().toString(),
                "OTP code generated and sent via " + saved.getChannel());
    }

    public ValidateOtpResponse validate(User user, ValidateOtpRequest request) {
        String operationId = normalize(request.operationId());
        Optional<OtpCode> match = otpCodeDao.findActiveMatch(user.getId(), request.code(), operationId);

        if (match.isEmpty()) {
            log.info("OTP validation failed for user '{}' (no active matching code)", user.getUsername());
            return new ValidateOtpResponse(false, "INVALID",
                    "Code is invalid, already used, or expired");
        }

        OtpCode code = match.get();
        if (code.getExpiresAt().isBefore(OffsetDateTime.now())) {
            // The scheduled job will transition it to EXPIRED on its next run.
            log.info("OTP code id={} for user '{}' is expired", code.getId(), user.getUsername());
            return new ValidateOtpResponse(false, OtpStatus.EXPIRED.name(), "Code has expired");
        }

        otpCodeDao.markUsed(code.getId());
        log.info("OTP code id={} validated and marked USED for user '{}'", code.getId(), user.getUsername());
        return new ValidateOtpResponse(true, OtpStatus.USED.name(), "Code is valid");
    }

    private String generateCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }

    private String normalize(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
