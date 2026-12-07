package com.bjzxyy.bed.config;

import com.bjzxyy.bed.mapper.SysUserMapper;
import com.bjzxyy.bed.security.AuthFilter;
import com.bjzxyy.bed.security.JwtService;
import com.bjzxyy.bed.service.ConfigService;
import com.bjzxyy.bed.service.UserDirectory;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FilterConfig {
    @Bean
    public AuthFilter authFilter(JwtService jwtService, UserDirectory userDirectory, SysUserMapper userMapper,
                                 ConfigService configService, HospitalClock clock, ObjectMapper objectMapper) {
        return new AuthFilter(jwtService, userDirectory, userMapper, configService, clock, objectMapper);
    }
}
