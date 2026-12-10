package com.example.drmayday;

import com.example.drmayday.features.lesion.service.impl.LesionPhotoServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        classes = DrMayDayApplicationContextTest.ProductionContextConfig.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "jwt.secret=test-jwt-secret-key-at-least-32-bytes-long-for-context-boot",
                "spring.datasource.url=jdbc:postgresql://127.0.0.1:1/dummy",
                "spring.datasource.hikari.initialization-fail-timeout=-1",
                "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
                "spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false",
                "app.schema-upgrade.enabled=false",
                "app.utf8-repair.enabled=false",
                "app.seed.enabled=false"
        }
)
@DisplayName("DrMayDayApplicationContext")
class DrMayDayApplicationContextTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @ConfigurationPropertiesScan("com.example.drmayday")
    @EnableScheduling
    @EnableJpaRepositories(basePackages = "com.example.drmayday")
    @ComponentScan(
            basePackages = "com.example.drmayday",
            excludeFilters = {
                    @ComponentScan.Filter(
                            type = FilterType.ASSIGNABLE_TYPE,
                            classes = DrMayDayApplication.class
                    ),
                    @ComponentScan.Filter(
                            type = FilterType.REGEX,
                            pattern = ".*Test(\\$.*)?"
                    )
            }
    )
    static class ProductionContextConfig {
    }

    @LocalServerPort
    private int port;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    @DisplayName("Boots full application context and serves /api/v1/health")
    void bootsFullContextAndServesHealthEndpoint() throws Exception {
        assertThat(applicationContext.getBean(Clock.class)).isNotNull();
        assertThat(applicationContext.getBean(LesionPhotoServiceImpl.class)).isNotNull();

        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/v1/health"))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("UP");
    }
}
