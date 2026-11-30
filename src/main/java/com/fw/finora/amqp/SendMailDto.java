package com.fw.finora.amqp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendMailDto {
    private String emailContent;
    private String email;
    private EmailType emailType;
}
