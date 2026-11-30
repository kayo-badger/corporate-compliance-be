package com.fw.finora.email;

import com.fw.finora.amqp.SendMailDto;

public interface EmailService {

    void send(SendMailDto dto);
}
