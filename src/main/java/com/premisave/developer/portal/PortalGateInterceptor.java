package com.premisave.developer.portal;

import com.premisave.developer.enums.ErrorCode;
import com.premisave.developer.exception.DeveloperException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Refuses every portal endpoint (/api/v1/**) and every payments API endpoint (/v1/**) while the portal is switched off,
 * before the sign in check runs, so nothing behind it is reachable and nobody can tell whether a token is good. The status
 * call under /platform and the service to service calls under /internal are not behind it. Browsers' preflight requests
 * pass, so the app shows this message instead of a network error.
 */
@Component("developerPortalGate")
public class PortalGateInterceptor implements HandlerInterceptor {

    private final PortalSwitch portal;

    PortalGateInterceptor(PortalSwitch portal) {
        this.portal = portal;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equals(request.getMethod()) || portal.enabled()) {
            return true;
        }
        throw new DeveloperException(ErrorCode.PORTAL_DISABLED, "The developer portal is switched off for now. Please try again later.");
    }
}
