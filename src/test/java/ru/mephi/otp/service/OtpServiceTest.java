package ru.mephi.otp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import ru.mephi.otp.dao.OtpCodeDao;
import ru.mephi.otp.dto.GenerateOtpRequest;
import ru.mephi.otp.dto.GenerateOtpResponse;
import ru.mephi.otp.dto.ValidateOtpRequest;
import ru.mephi.otp.dto.ValidateOtpResponse;
import ru.mephi.otp.model.Channel;
import ru.mephi.otp.model.OtpCode;
import ru.mephi.otp.model.OtpConfig;
import ru.mephi.otp.model.OtpStatus;
import ru.mephi.otp.model.Role;
import ru.mephi.otp.model.User;
import ru.mephi.otp.notification.NotificationDispatcher;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {

    @Mock
    private OtpCodeDao otpCodeDao;

    @Mock
    private OtpConfigService configService;

    @Mock
    private NotificationDispatcher dispatcher;

    @InjectMocks
    private OtpService otpService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(7L);
        user.setUsername("alice");
        user.setRole(Role.USER);
        user.setEmail("alice@example.com");
    }

    @Test
    void generateCreatesActiveCodeOfConfiguredLengthAndDispatches() {
        when(configService.getConfig()).thenReturn(new OtpConfig(6, 300));
        when(otpCodeDao.insert(any(OtpCode.class))).thenAnswer(invocation -> {
            OtpCode code = invocation.getArgument(0);
            code.setId(100L);
            return code;
        });

        GenerateOtpRequest request = new GenerateOtpRequest("op-1", Channel.EMAIL, null);
        GenerateOtpResponse response = otpService.generate(user, request);

        ArgumentCaptor<OtpCode> captor = ArgumentCaptor.forClass(OtpCode.class);
        verify(otpCodeDao).insert(captor.capture());
        OtpCode persisted = captor.getValue();

        assertThat(persisted.getStatus()).isEqualTo(OtpStatus.ACTIVE);
        assertThat(persisted.getCode()).hasSize(6).containsOnlyDigits();
        assertThat(persisted.getUserId()).isEqualTo(7L);
        assertThat(persisted.getOperationId()).isEqualTo("op-1");
        assertThat(persisted.getChannel()).isEqualTo(Channel.EMAIL);

        verify(dispatcher).dispatch(eq(Channel.EMAIL), eq(user), eq(null), eq(persisted.getCode()));
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.codeId()).isEqualTo(100L);
    }

    @Test
    void validateReturnsValidAndMarksUsedForActiveCode() {
        OtpCode active = new OtpCode();
        active.setId(55L);
        active.setUserId(7L);
        active.setCode("123456");
        active.setStatus(OtpStatus.ACTIVE);
        active.setExpiresAt(OffsetDateTime.now().plusMinutes(5));
        when(otpCodeDao.findActiveMatch(7L, "123456", "op-1")).thenReturn(Optional.of(active));

        ValidateOtpResponse response = otpService.validate(user, new ValidateOtpRequest("op-1", "123456"));

        assertThat(response.valid()).isTrue();
        assertThat(response.status()).isEqualTo("USED");
        verify(otpCodeDao).markUsed(55L);
    }

    @Test
    void validateReturnsExpiredWithoutMarkingUsed() {
        OtpCode expired = new OtpCode();
        expired.setId(56L);
        expired.setUserId(7L);
        expired.setCode("000111");
        expired.setStatus(OtpStatus.ACTIVE);
        expired.setExpiresAt(OffsetDateTime.now().minusSeconds(1));
        when(otpCodeDao.findActiveMatch(7L, "000111", null)).thenReturn(Optional.of(expired));

        ValidateOtpResponse response = otpService.validate(user, new ValidateOtpRequest(null, "000111"));

        assertThat(response.valid()).isFalse();
        assertThat(response.status()).isEqualTo("EXPIRED");
        verify(otpCodeDao, never()).markUsed(any());
    }

    @Test
    void validateReturnsInvalidWhenNoMatch() {
        when(otpCodeDao.findActiveMatch(7L, "999999", null)).thenReturn(Optional.empty());

        ValidateOtpResponse response = otpService.validate(user, new ValidateOtpRequest(null, "999999"));

        assertThat(response.valid()).isFalse();
        assertThat(response.status()).isEqualTo("INVALID");
        verify(otpCodeDao, never()).markUsed(any());
    }
}
