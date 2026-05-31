package ru.mephi.otp.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import ru.mephi.otp.dao.OtpCodeDao;

/**
 * Periodically transitions ACTIVE OTP codes whose expiry has passed to the EXPIRED status.
 */
@Component
public class OtpExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(OtpExpiryScheduler.class);

    private final OtpCodeDao otpCodeDao;

    public OtpExpiryScheduler(OtpCodeDao otpCodeDao) {
        this.otpCodeDao = otpCodeDao;
    }

    @Scheduled(fixedDelayString = "${app.otp.expiry-check-interval-ms:60000}")
    public void markExpiredCodes() {
        try {
            int updated = otpCodeDao.markExpired();
            if (updated > 0) {
                log.info("Marked {} OTP code(s) as EXPIRED", updated);
            } else {
                log.debug("No OTP codes to expire");
            }
        } catch (Exception ex) {
            // Never let a transient failure (e.g. DB unavailable) kill the scheduled task.
            log.warn("Failed to mark expired OTP codes: {}", ex.getMessage());
        }
    }
}
