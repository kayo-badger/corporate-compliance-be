package com.fw.finora.amqp;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.amqp.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;


@Configuration
public class RabbitMqConfig {
    private final CachingConnectionFactory cachingConnectionFactory;

    @Value("${rabbitmq.queues.mail}")
    private String mailQueue;

    public RabbitMqConfig(CachingConnectionFactory cachingConnectionFactory) {
        this.cachingConnectionFactory = cachingConnectionFactory;
    }

    //   TODo : Retry settings come from application.yml
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(SimpleRabbitListenerContainerFactoryConfigurer configurer) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, cachingConnectionFactory);
        factory.setAcknowledgeMode(AcknowledgeMode.AUTO);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

//    @Bean
//    public TopicExchange appExchange() {
//        return ExchangeBuilder.topicExchange(props.getExchange()).durable(true).build();
//    }
//
//    @Bean
//    public TopicExchange deadLetterExchange() {
//        return ExchangeBuilder.topicExchange(props.getDeadLetterExchange()).durable(true).build();
//    }

    @Bean
    public Queue sendMailQueue() {
        return new Queue(this.mailQueue);
    }

//    @Bean
//    public JacksonJsonMessageConverter converter(ObjectMapper objectMapper) {
//        return new JacksonJsonMessageConverter(objectMapper);
//    }

    @Bean
    public JacksonJsonMessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(JacksonJsonMessageConverter converter) {
        RabbitTemplate template = new RabbitTemplate(cachingConnectionFactory);
        template.setMessageConverter(converter);
        return template;
    }
}
