package com.fw.finora.email;

import com.fw.finora.amqp.SendMailDto;
import com.fw.finora.exception.CustomApiException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String from;

    @Override
    public void send(SendMailDto dto) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(from);
            helper.setTo(dto.getEmail());
            helper.setSubject(MailTemplate.subject(dto.getEmailType()));
            helper.setText(MailTemplate.body(dto), true);
            mailSender.send(message);
            log.info("Email sent to {}", dto.getEmail());
        } catch (MessagingException e) {
            log.error("Failed to send email to {}", dto.getEmail(), e);
            throw new CustomApiException("Failed to send email");
        }
    }
}
