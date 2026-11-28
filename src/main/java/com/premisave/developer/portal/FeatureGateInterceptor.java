package com.premisave.developer.portal;

import com.premisave.developer.enums.ErrorCode;
import com.premisave.developer.exception.DeveloperException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Stops the requests of a feature an administrator switched off. The answer is 503 FEATURE_DISABLED with a message the app
 * can show. Only the routes in SettingsCatalog are ever stopped, so the administrator screens and everything else stay open.
 */
@Component
public class FeatureGateInterceptor implements HandlerInterceptor {

    private final SettingsCatalog catalog;
    private final PortalSettings settings;

    FeatureGateInterceptor(SettingsCatalog catalog, PortalSettings settings) {
        this.catalog = catalog;
        this.settings = settings;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String method = request.getMethod();
        if ("OPTIONS".equals(method)) {
            return true;
        }
        String path = request.getRequestURI();
        for (SettingsCatalog.FeatureRoute route : catalog.routes()) {
            if (route.matches(method, path) && !settings.featureOn(route.feature())) {
                throw new DeveloperException(ErrorCode.FEATURE_DISABLED, route.message());
            }
        }
        return true;
    }
}
