package com.hagglemaster.bff;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Backend-for-Frontend (docs/02-architecture.md section 4): the browser only talks to this app and
 * only holds an HttpOnly session cookie. Tokens stay here, in the Redis session.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class BffApplication {

  public static void main(String[] args) {
    SpringApplication.run(BffApplication.class, args);
  }
}
