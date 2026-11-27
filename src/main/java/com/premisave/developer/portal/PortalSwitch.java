package com.premisave.developer.portal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The one switch that shows or hides the whole developer portal: its sign in page, its dashboard and every endpoint.
 * A Premisave administrator flips it from the Services screen of the app. The value is kept in the database and read
 * at most every few seconds, so a change reaches every running copy of the service almost at once. Reset goes back to
 * the DEVELOPER_PORTAL_ENABLED value from .env, which is on when it is not set.
 */
@Service
public class PortalSwitch {

    public static final String KEY = "feature.developer-portal";

    private static final Logger log = LoggerFactory.getLogger(PortalSwitch.class);
    private static final long CACHE_MILLIS = 5_000L;

    private final PortalSettingRepository repository;
    private final Environment environment;
    private final boolean fromEnv;
    private final Instant startedAt = Instant.now();

    private volatile PortalSetting saved;
    private volatile long readAt;
    private volatile boolean read;

    PortalSwitch(PortalSettingRepository repository, Environment environment, @Value("${feature.developer-portal:true}") String fromEnv) {
        this.repository = repository;
        this.environment = environment;
        this.fromEnv = parse(fromEnv, true);
    }

    /** True unless an administrator switched the portal off (or .env did). */
    public boolean enabled() {
        PortalSetting s = current();
        return s == null ? fromEnv : parse(s.getValue(), fromEnv);
    }

    private PortalSetting current() {
        long now = System.currentTimeMillis();
        if (!read || now - readAt > CACHE_MILLIS) {
            try {
                saved = repository.findById(KEY).orElse(null);
                read = true;
            } catch (RuntimeException e) {
                // The database did not answer: keep the last value instead of opening or closing the portal by accident.
                log.warn("The developer portal switch could not be read: {}", e.getClass().getSimpleName());
            }
            readAt = now;
        }
        return saved;
    }

    public Map<String, Object> update(String key, String raw, String by) {
        requireKey(key);
        String value = normalise(raw);
        PortalSetting s = new PortalSetting();
        s.setKey(KEY);
        s.setValue(value);
        s.setUpdatedBy(by);
        s.setUpdatedAt(Instant.now());
        repository.save(s);
        saved = s;
        read = true;
        readAt = System.currentTimeMillis();
        log.info("The developer portal was switched {} by {}", "true".equals(value) ? "on" : "off", by);
        return describe();
    }

    public Map<String, Object> reset(String key, String by) {
        requireKey(key);
        repository.deleteById(KEY);
        saved = null;
        read = true;
        readAt = System.currentTimeMillis();
        log.info("The developer portal switch was reset to .env by {}", by);
        return describe();
    }

    /** The setting in the same shape the other services use, so the app lists it like the rest. */
    public List<Map<String, Object>> view() {
        return List.of(describe());
    }

    private Map<String, Object> describe() {
        PortalSetting s = current();
        boolean on = s == null ? fromEnv : parse(s.getValue(), fromEnv);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", KEY);
        m.put("label", "Developer portal");
        m.put("group", "Features");
        m.put("kind", "switch");
        m.put("description", "Shows the developer portal: its sign in page, its dashboard and every endpoint, including the payments API "
                + "businesses call. Switched off, none of it can be reached and the app hides it.");
        m.put("envName", "DEVELOPER_PORTAL_ENABLED");
        m.put("restart", false);
        m.put("choices", List.of());
        m.put("source", s != null ? "DATABASE" : "ENV");
        m.put("overridden", s != null);
        m.put("value", String.valueOf(on));
        m.put("envValue", String.valueOf(fromEnv));
        m.put("pendingRestart", false);
        m.put("updatedBy", s == null ? null : s.getUpdatedBy());
        m.put("updatedAt", s == null || s.getUpdatedAt() == null ? null : s.getUpdatedAt().toString());
        return m;
    }

    public Map<String, Object> info() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("service", environment.getProperty("spring.application.name", "premisave-developer-service"));
        m.put("startedAt", startedAt.toString());
        m.put("uptimeSeconds", Duration.between(startedAt, Instant.now()).toSeconds());
        m.put("javaVersion", System.getProperty("java.version"));
        m.put("profiles", List.of(environment.getActiveProfiles()));
        m.put("savedCount", current() == null ? 0 : 1);
        m.put("pendingRestart", new ArrayList<String>());
        m.put("settingsCount", 1);
        return m;
    }

    private static void requireKey(String key) {
        if (!KEY.equals(key)) {
            throw new IllegalArgumentException("There is no setting called " + key + ".");
        }
    }

    private static String normalise(String raw) {
        String t = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (t.equals("true") || t.equals("on") || t.equals("yes") || t.equals("1")) {
            return "true";
        }
        if (t.equals("false") || t.equals("off") || t.equals("no") || t.equals("0")) {
            return "false";
        }
        throw new IllegalArgumentException("Use on or off for the developer portal.");
    }

    private static boolean parse(String v, boolean fallback) {
        if (v == null || v.isBlank()) {
            return fallback;
        }
        String t = v.trim().toLowerCase(Locale.ROOT);
        return !(t.equals("false") || t.equals("off") || t.equals("no") || t.equals("0"));
    }
}
