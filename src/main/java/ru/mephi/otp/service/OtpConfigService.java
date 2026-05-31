package ru.mephi.otp.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import ru.mephi.otp.dao.OtpConfigDao;
import ru.mephi.otp.dto.OtpConfigRequest;
import ru.mephi.otp.model.OtpConfig;

@Service
public class OtpConfigService {

    private static final Logger log = LoggerFactory.getLogger(OtpConfigService.class);

    private static final OtpConfig DEFAULT_CONFIG = new OtpConfig(6, 300);

    private final OtpConfigDao configDao;

    public OtpConfigService(OtpConfigDao configDao) {
        this.configDao = configDao;
    }

    public OtpConfig getConfig() {
        return configDao.find().orElse(DEFAULT_CONFIG);
    }

    public OtpConfig updateConfig(OtpConfigRequest request) {
        OtpConfig config = new OtpConfig(request.codeLength(), request.ttlSeconds());
        configDao.update(config);
        log.info("OTP config updated: length={}, ttlSeconds={}", config.getCodeLength(), config.getTtlSeconds());
        return config;
    }
}
