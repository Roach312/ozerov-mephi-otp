package ru.mephi.otp.notification;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import org.jsmpp.bean.Alphabet;
import org.jsmpp.bean.BindType;
import org.jsmpp.bean.ESMClass;
import org.jsmpp.bean.GeneralDataCoding;
import org.jsmpp.bean.NumberingPlanIndicator;
import org.jsmpp.bean.RegisteredDelivery;
import org.jsmpp.bean.SMSCDeliveryReceipt;
import org.jsmpp.bean.TypeOfNumber;
import org.jsmpp.session.BindParameter;
import org.jsmpp.session.SMPPSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import ru.mephi.otp.exception.ApiException;
import ru.mephi.otp.model.Channel;

/**
 * Sends OTP codes via SMS over the SMPP protocol (tested against an SMPPSim emulator).
 * Configured via {@code sms.properties}.
 */
@Component
public class SmsSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(SmsSender.class);

    private final String host;
    private final int port;
    private final String systemId;
    private final String password;
    private final String systemType;
    private final String sourceAddress;

    public SmsSender() {
        Properties config = loadConfig();
        this.host = config.getProperty("smpp.host", "localhost");
        this.port = Integer.parseInt(config.getProperty("smpp.port", "2775"));
        this.systemId = config.getProperty("smpp.system_id", "smppclient1");
        this.password = config.getProperty("smpp.password", "password");
        this.systemType = config.getProperty("smpp.system_type", "OTP");
        this.sourceAddress = config.getProperty("smpp.source_addr", "OTPService");
    }

    private Properties loadConfig() {
        try (InputStream in = SmsSender.class.getClassLoader().getResourceAsStream("sms.properties")) {
            Properties props = new Properties();
            if (in != null) {
                props.load(in);
            } else {
                log.warn("sms.properties not found on the classpath; using SMPP defaults");
            }
            return props;
        } catch (Exception e) {
            throw new RuntimeException("Failed to load SMS configuration", e);
        }
    }

    @Override
    public Channel channel() {
        return Channel.SMS;
    }

    @Override
    public void send(String destination, String code) {
        if (destination == null || destination.isBlank()) {
            throw ApiException.badRequest("No phone number available for the SMS channel");
        }
        SMPPSession session = new SMPPSession();
        try {
            BindParameter bindParameter = new BindParameter(
                    BindType.BIND_TX,
                    systemId,
                    password,
                    systemType,
                    TypeOfNumber.UNKNOWN,
                    NumberingPlanIndicator.UNKNOWN,
                    sourceAddress);

            session.connectAndBind(host, port, bindParameter);

            session.submitShortMessage(
                    systemType,
                    TypeOfNumber.UNKNOWN,
                    NumberingPlanIndicator.UNKNOWN,
                    sourceAddress,
                    TypeOfNumber.UNKNOWN,
                    NumberingPlanIndicator.UNKNOWN,
                    destination,
                    new ESMClass(),
                    (byte) 0,
                    (byte) 1,
                    null,
                    null,
                    new RegisteredDelivery(SMSCDeliveryReceipt.DEFAULT),
                    (byte) 0,
                    new GeneralDataCoding(Alphabet.ALPHA_DEFAULT),
                    (byte) 0,
                    ("Your code: " + code).getBytes(StandardCharsets.UTF_8));

            log.info("OTP code sent via SMS to {}", destination);
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to send SMS: " + e.getMessage());
        } finally {
            session.unbindAndClose();
        }
    }
}
