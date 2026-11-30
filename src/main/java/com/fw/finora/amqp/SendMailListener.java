package com.fw.finora.amqp;

import com.fw.finora.email.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class SendMailListener {

    private final EmailService emailService;

    @RabbitListener(queues = "${rabbitmq.queues.mail}")
    public void sendEmail(SendMailDto sendMailOTP) {
        log.info("Sending email to {}", sendMailOTP.getEmail());
        emailService.send(sendMailOTP);
    }
}
