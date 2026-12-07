package com.bjzxyy.bed.config;

import com.bjzxyy.bed.crypto.FieldCrypto;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CryptoConfig {
    @Bean
    public FieldCrypto fieldCrypto(AppProperties properties) {
        return new FieldCrypto(properties.getFieldKey(), properties.getHashKey(), properties.getBackupKey());
    }
}
