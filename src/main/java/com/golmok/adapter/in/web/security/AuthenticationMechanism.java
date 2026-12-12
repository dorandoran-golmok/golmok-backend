package com.golmok.adapter.in.web.security;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;

@FunctionalInterface
public interface AuthenticationMechanism {

  void configure(HttpSecurity http) throws Exception;
}
