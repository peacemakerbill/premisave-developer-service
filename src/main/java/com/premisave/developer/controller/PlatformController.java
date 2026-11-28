package com.premisave.developer.controller;

import com.premisave.developer.dto.ApiResponse;
import com.premisave.developer.enums.ErrorCode;
import com.premisave.developer.exception.DeveloperException;
import com.premisave.developer.portal.PortalSettings;
import com.premisave.developer.portal.PortalSwitch;
import com.premisave.developer.security.PlatformTokenVerifier;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What the Premisave app needs from the developer service apart from the portal itself: whether the portal is on (anyone
 * can ask, so the app knows whether to show it), and the switch for Premisave administrators, in the same shape the other
 * services give their settings. These calls stay open while the portal is switched off, because they are how it is switched
 * back on.
 */
@RestController
@RequestMapping("/platform/v1")
public class PlatformController {

    private final PortalSwitch portal;
    private final PortalSettings settings;
    private final PlatformTokenVerifier tokens;

    PlatformController(PortalSwitch portal, PortalSettings settings, PlatformTokenVerifier tokens) {
        this.portal = portal;
        this.settings = settings;
        this.tokens = tokens;
    }

    /** Public: is the portal on. */
    @GetMapping("/developer-portal")
    public ApiResponse<Map<String, Object>> status() {
        boolean on = portal.enabled();
        return ApiResponse.success(on ? "The developer portal is on" : "The developer portal is switched off", Map.of("enabled", on));
    }

    @GetMapping("/settings")
    public ApiResponse<Map<String, Object>> list(HttpServletRequest request) {
        administrator(request);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", settings.info());
        data.put("settings", settings.view());
        return ApiResponse.success("Settings retrieved", data);
    }

    @PutMapping("/settings/{key:.+}")
    public ApiResponse<Map<String, Object>> update(@PathVariable String key, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        String by = administrator(request);
        Object value = body == null ? null : body.get("value");
        try {
            return ApiResponse.success("Setting saved", settings.update(key, value == null ? null : String.valueOf(value), by));
        } catch (IllegalArgumentException e) {
            throw DeveloperException.validation("value", e.getMessage());
        }
    }

    @DeleteMapping("/settings/{key:.+}")
    public ApiResponse<Map<String, Object>> reset(@PathVariable String key, HttpServletRequest request) {
        String by = administrator(request);
        try {
            return ApiResponse.success("Setting reset to the .env value", settings.reset(key, by));
        } catch (IllegalArgumentException e) {
            throw DeveloperException.validation("key", e.getMessage());
        }
    }

    /** The administrator's name from the Premisave token, or the failure to send back. */
    private String administrator(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new DeveloperException(ErrorCode.UNAUTHENTICATED, "Sign in to Premisave as an administrator.");
        }
        PlatformTokenVerifier.Verdict verdict = tokens.check(auth.substring(7).trim());
        switch (verdict.kind()) {
            case ADMIN:
                return verdict.subject();
            case NOT_ADMIN:
                throw new DeveloperException(ErrorCode.FORBIDDEN, "Only an administrator can see or change these settings.");
            default:
                if (!tokens.configured()) {
                    throw new DeveloperException(ErrorCode.FORBIDDEN, "JWT_SECRET is not set on the developer service, so it cannot recognise administrators.");
                }
                throw new DeveloperException(ErrorCode.UNAUTHENTICATED, "Your Premisave session has expired. Please sign in again.");
        }
    }
}
