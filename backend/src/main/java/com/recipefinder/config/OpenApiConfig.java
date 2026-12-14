package com.recipefinder.config;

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
    OpenAPI recipeFinderOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Smart Recipe Finder API")
                        .version("1.0.0")
                        .description("Find recipes from the ingredients you have (TheMealDB), see what's missing, "
                                + "get substitutes, keep favourites and your own recipes, and build a shopping list."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
