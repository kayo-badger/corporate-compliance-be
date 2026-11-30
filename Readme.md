<p align="center">
  <a href="https://spring.io/projects/spring-boot"><img src="https://www.devopsschool.com/blog/wp-content/uploads/2022/02/spring-boot-logo.png" alt="Spring Boot" height="100"></a>
</p>

<p align="center">
    <em>Java (Spring Boot) is a framework that makes developing web application and microservices with Spring Framework faster and easier.</em>
</p>

---

**Source Code**:

https://github.com/netra-sawad/Finora

---

Spring Boot helps you to create Spring-powered, production-grade applications and services with absolute minimum fuss. It takes an opinionated view of the Spring platform so that new and existing users can quickly get to the bits they need.

You can use Spring Boot to create Java applications that can be started using java -jar or  WAR deployments. We also provide a command-line tool that runs Spring scripts.

## Project Description

Java - Spring Boot Application for Finora.

## Requirements

JDK 25

maven 4.1+

Java 25+

PostgreSQL  database


## Installation

<div class="termy">

Setup an application.yaml file in src/main/resources with following sample
```console

server:
  address: localhost
  port: 8087

# production media path config
media:
  path: ./static/image/
  url: http://${server.address}:${server.port}/

# Database config
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/db_finora
    username:
    password: 
  jpa:
    hibernate:
      ddl-auto: validate    

# flyway config
  flyway:
    enabled: true
    locations: classpath:migration
    baseline-on-migrate: true
  servlet:
    multipart:
      file-size-threshold: 2B


```
</div>

<div class="termy">

Using mvn package

```console
$ mvn clean
```

```console
$ mvn install
```
</div>

<div class="termy">

Run the Project
```console
$ mvn spring-boot:run 
```
</div>

<div class="termy">

Follow the swagger Ui Documentation
```console
{SERVER_HOST}:{SERVER_PORT}/api/docs
```
</div>
