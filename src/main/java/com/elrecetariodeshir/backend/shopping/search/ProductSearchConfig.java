package com.elrecetariodeshir.backend.shopping.search;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Configuration
@EnableConfigurationProperties({
        OpenAiProductSearchProperties.class,
        ProductSearchLimitsProperties.class
})
public class ProductSearchConfig {

    @Bean
    @ConditionalOnProperty(
            name = "app.shopping.openai.enabled",
            havingValue = "true")
    public ProductSearchProvider productSearchProvider(
            OpenAiProductSearchProperties properties) {

        return new OpenAiProductSearchProvider(properties);
    }
}
