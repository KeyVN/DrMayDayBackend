package com.example.drmayday.features.auth.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Optional SMTP Email OTP sender that activates only when {@code spring.mail.host}
 * and a {@code JavaMailSender} bean are both present on the runtime classpath.
 */
@Component
public class SpringMailEmailOtpSender implements EmailOtpSender {

    private static final Logger log = LoggerFactory.getLogger(SpringMailEmailOtpSender.class);
    private static final String JAVA_MAIL_SENDER_CLASS = "org.springframework.mail.javamail.JavaMailSender";
    private static final String SIMPLE_MAIL_MESSAGE_CLASS = "org.springframework.mail.SimpleMailMessage";

    private final Environment environment;
    private final ApplicationContext applicationContext;

    public SpringMailEmailOtpSender(Environment environment, ApplicationContext applicationContext) {
        this.environment = environment;
        this.applicationContext = applicationContext;
    }

    @Override
    public boolean isAvailable() {
        String mailHost = environment.getProperty("spring.mail.host");
        if (mailHost == null || mailHost.isBlank()) {
            return false;
        }
        return resolveMailSenderBean() != null;
    }

    @Override
    public void send(String email, String code, long expirationMinutes) {
        Object mailSender = resolveMailSenderBean();
        if (mailSender == null) {
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Dịch vụ gửi email chưa khả dụng");
        }
        try {
            Class<?> simpleMessageType = Class.forName(SIMPLE_MAIL_MESSAGE_CLASS);
            Object message = simpleMessageType.getDeclaredConstructor().newInstance();

            String from = environment.getProperty("spring.mail.from");
            if (from == null || from.isBlank()) {
                from = environment.getProperty("spring.mail.username");
            }
            if (from != null && !from.isBlank()) {
                simpleMessageType.getMethod("setFrom", String.class).invoke(message, from.trim());
            }
            simpleMessageType.getMethod("setTo", String[].class)
                    .invoke(message, (Object) new String[]{email});
            simpleMessageType.getMethod("setSubject", String.class)
                    .invoke(message, "Ma xac thuc khoi phuc mat khau DrMayDay");
            simpleMessageType.getMethod("setText", String.class)
                    .invoke(message, String.format(
                            Locale.ROOT,
                            "Ma xac thuc DrMayDay cua ban la %s. Ma co hieu luc trong %d phut.",
                            code,
                            expirationMinutes));

            Method sendMethod = mailSender.getClass().getMethod("send", simpleMessageType);
            sendMethod.invoke(mailSender, message);
        } catch (Exception ex) {
            log.error("Failed to send password reset OTP email: {}", ex.getMessage());
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Không thể gửi email đặt lại mật khẩu");
        }
    }

    private Object resolveMailSenderBean() {
        try {
            Class<?> mailSenderType = Class.forName(JAVA_MAIL_SENDER_CLASS);
            ObjectProvider<?> provider = applicationContext.getBeanProvider(mailSenderType);
            return provider.getIfAvailable();
        } catch (ClassNotFoundException ignored) {
            return null;
        }
    }
}
