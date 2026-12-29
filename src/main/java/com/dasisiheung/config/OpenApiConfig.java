package com.dasisiheung.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.boot.web.server.MimeMappings;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.web.server.servlet.ConfigurableServletWebServerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    /** 인증이 필요한 API 는 {@code @SecurityRequirement(name = BEARER_AUTH)} 로 표시한다. */
    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("다시, 시흥 API")
                        .description("빈 상가를 짧은 판매·전시 공간으로 연결하는 서비스의 백엔드 API")
                        .version("v1"))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }

    /**
     * Spring Framework 7 은 정적 리소스(ResourceHttpRequestHandler)에 ContentNegotiationManager 의
     * 확장자 매핑을 복사하지 않으므로, 서블릿 컨테이너 MIME 매핑에 .yaml/.yml → application/yaml 을 등록해
     * /docs/openapi3.yaml 이 application/octet-stream 으로 내려가지 않도록 한다.
     */
    @Bean
    public WebServerFactoryCustomizer<ConfigurableServletWebServerFactory> yamlMimeMappingCustomizer() {
        return factory -> {
            MimeMappings mappings = new MimeMappings();
            mappings.add("yaml", "application/yaml");
            mappings.add("yml", "application/yaml");
            factory.addMimeMappings(mappings);
        };
    }
}
