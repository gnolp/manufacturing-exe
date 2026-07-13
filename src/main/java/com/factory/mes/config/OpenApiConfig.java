package com.factory.mes.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI mesOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("MES - Manufacturing Execution System API")
                        .version("1.0.0")
                        .description("Hệ thống Điều hành Sản xuất chuẩn ISA-95: Master Data, Lot Tracking, Work Order, Shop-floor Execution, Quality/NCR, Downtime & OEE, Traceability.")
                        .contact(new Contact().name("MES Engineering Team")));
    }
}
