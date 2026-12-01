package com.vulnshop.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Protège l'espace d'administration : seul un utilisateur dont la session porte
 * le rôle ADMIN peut y accéder (version corrigée du contrôle d'accès).
 * NB : les endpoints /api/admin/vuln/* restent ouverts = démonstration A01:2025.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AdminAuthInterceptor()).addPathPatterns("/admin", "/admin/**");
    }

    static class AdminAuthInterceptor implements HandlerInterceptor {
        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
                throws Exception {
            Object role = request.getSession().getAttribute("authRole");
            if (!"ADMIN".equals(role)) {
                response.sendRedirect("/login?admin");
                return false;
            }
            return true;
        }
    }
}
