package com.vulnshop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.multipart.commons.CommonsMultipartResolver;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

/**
 * Active l'upload de fichiers via commons-fileupload (CommonsMultipartResolver)
 * et sert les images uploadees depuis le dossier local "uploads/".
 * => commons-fileupload est reellement sur le chemin d'execution.
 */
@Configuration
public class UploadConfig implements WebMvcConfigurer {

    public static final String UPLOAD_DIR = "uploads";

    @Bean(name = "multipartResolver")
    public CommonsMultipartResolver multipartResolver() {
        CommonsMultipartResolver resolver = new CommonsMultipartResolver();
        resolver.setMaxUploadSize(10_000_000);
        return resolver;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        new File(UPLOAD_DIR).mkdirs();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:" + UPLOAD_DIR + "/");
    }
}
