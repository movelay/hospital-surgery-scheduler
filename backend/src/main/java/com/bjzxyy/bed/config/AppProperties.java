package com.bjzxyy.bed.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private boolean swaggerEnabled = true;
    private String jwtSecret;
    private String fieldKey;
    private String hashKey;
    private String backupKey;
    private String backupDir = "./data/backups";
    private String corsOrigins = "http://localhost:5173";
    private String adminUsername = "";
    private String adminPassword = "";
    private boolean schedulingEnabled = true;
    private boolean demoEnabled = false;
    private String zone = "Asia/Shanghai";
}
