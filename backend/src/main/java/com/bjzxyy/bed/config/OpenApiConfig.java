package com.bjzxyy.bed.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI cardiologyOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("宝鸡市中心医院港务区院区心血管内科住院床位预约管理系统")
                        .version("1.0.0")
                        .description("第一阶段独立运行，不连接 HIS 数据库。床位由人工维护。公共接口均需登录，临床审核权不随管理员身份自动获得。"))
                .addSecurityItem(new SecurityRequirement().addList("bearer"))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }
}
