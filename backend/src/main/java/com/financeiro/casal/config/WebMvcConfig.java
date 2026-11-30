package com.financeiro.casal.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import org.springframework.http.CacheControl;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Serves the built React app (copied into classpath:/static during the Maven build)
 * and falls back to index.html for client-side routes so deep links work.
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(@NonNull ResourceHandlerRegistry registry) {
        // Vite puts a content hash in every asset name: the phone keeps them for a year and never asks again.
        registry.addResourceHandler("/assets/**")
                .addResourceLocations("classpath:/static/assets/")
                .setCacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable());
        // index.html (and SPA routes) must always be revalidated, or a deploy wouldn't reach anyone.
        registry.addResourceHandler("/**")
                .setCacheControl(CacheControl.noCache())
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new SpaResourceResolver());
    }

    private static class SpaResourceResolver extends PathResourceResolver {
        private final Resource index = new ClassPathResource("static/index.html");

        @Override
        protected Resource getResource(@NonNull String resourcePath, @NonNull Resource location) throws IOException {
            Resource requested = super.getResource(resourcePath, location);
            if (requested != null) {
                return requested;
            }
            // Never shadow the API or actuator; let those 404 normally.
            if (resourcePath.startsWith("api/") || resourcePath.startsWith("actuator/")) {
                return null;
            }
            // Anything else is a client route — hand back the SPA shell.
            return index.exists() ? index : null;
        }
    }
}
