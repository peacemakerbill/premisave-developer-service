package com.premisave.developer.config;

import com.premisave.developer.portal.FeatureGateInterceptor;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Puts the feature switches in front of the portal API and the payments API, after the portal switch and the sign in check. */
@Configuration
public class FeatureGateConfig implements WebMvcConfigurer {

    private final FeatureGateInterceptor featureGate;

    public FeatureGateConfig(FeatureGateInterceptor featureGate) {
        this.featureGate = featureGate;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(featureGate).addPathPatterns("/api/v1/**", "/v1/**").order(1);
    }
}
