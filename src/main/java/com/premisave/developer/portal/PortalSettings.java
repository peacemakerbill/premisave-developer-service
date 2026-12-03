package com.premisave.developer.portal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The settings of the developer service an administrator can change from the app. The value in the database wins, and Reset
 * goes back to .env.
 *
 * A saved value is read from the database before any bean is built, so after a restart every configuration class sees it;
 * until then the app marks the row "Restart needed". Feature switches apply at once: the request gate reads them from the
 * database at most every few seconds, so every running copy of the service follows within moments. The portal switch has its
 * own class, PortalSwitch, and is listed and changed through here like the rest.
 */
@Service
public class PortalSettings {

    private static final Logger log = LoggerFactory.getLogger(PortalSettings.class);
    private static final long CACHE_MILLIS = 5_000L;

    private final PortalSettingRepository repository;
    private final SettingsCatalog catalog;
    private final ConfigurableEnvironment environment;
    private final PortalSwitch portal;

    /** The values first in the Environment. Shared with the boot listener, which filled it before the context started. */
    private final Map<String, Object> live;
    private final Set<String> pendingRestart = ConcurrentHashMap.newKeySet();
    private final Instant startedAt = Instant.now();

    private volatile Map<String, PortalSetting> saved = new ConcurrentHashMap<>();
    private volatile long readAt;
    private volatile boolean read;

    PortalSettings(PortalSettingRepository repository, SettingsCatalog catalog, ConfigurableEnvironment environment, PortalSwitch portal) {
        this.repository = repository;
        this.catalog = catalog;
        this.environment = environment;
        this.portal = portal;
        PropertySource<?> existing = environment.getPropertySources().get(PortalSettingsBootListener.SOURCE_NAME);
        if (existing instanceof MapPropertySource shared) {
            // The boot listener built it as a MapPropertySource, so its map is already typed.
            this.live = shared.getSource();
        } else {
            this.live = new ConcurrentHashMap<>();
            environment.getPropertySources().addFirst(new MapPropertySource(PortalSettingsBootListener.SOURCE_NAME, live));
        }
    }

    // ------------------------------------------------------------------------------------------------- reading

    /** True unless the feature is switched off, so a feature nobody touched is on. */
    public boolean featureOn(String feature) {
        if (PortalSwitch.KEY.equals(feature)) {
            return portal.enabled();
        }
        PortalSetting s = cache().get(feature);
        return parseOn(s != null ? s.getValue() : envValue(feature));
    }

    private Map<String, PortalSetting> cache() {
        long now = System.currentTimeMillis();
        if (!read || now - readAt > CACHE_MILLIS) {
            try {
                Map<String, PortalSetting> fresh = new ConcurrentHashMap<>();
                for (PortalSetting s : repository.findAll()) {
                    if (s.getKey() != null && catalog.find(s.getKey()).isPresent()) {
                        fresh.put(s.getKey(), s);
                    }
                }
                saved = fresh;
                read = true;
            } catch (RuntimeException e) {
                // The database did not answer: keep the last values instead of opening or closing a feature by accident.
                log.warn("The saved settings could not be read: {}", e.getClass().getSimpleName());
            }
            readAt = now;
        }
        return saved;
    }

    /** The value .env gives, ignoring anything saved from the app. */
    private String envValue(String key) {
        MutablePropertySources without = new MutablePropertySources();
        for (PropertySource<?> ps : environment.getPropertySources()) {
            if (!PortalSettingsBootListener.SOURCE_NAME.equals(ps.getName())) {
                without.addLast(ps);
            }
        }
        try {
            return new PropertySourcesPropertyResolver(without).getProperty(key);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public List<Map<String, Object>> view() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (SettingDef d : catalog.all()) {
            out.add(describe(d));
        }
        return out;
    }

    private Map<String, Object> describe(SettingDef d) {
        if (PortalSwitch.KEY.equals(d.key())) {
            return portal.view().get(0);
        }
        PortalSetting s = cache().get(d.key());
        String env = envValue(d.key());
        boolean isFeature = d.key().startsWith("feature.");
        String effective = s != null ? s.getValue() : env;
        if (isFeature && (effective == null || effective.isBlank())) {
            effective = "true";
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", d.key());
        m.put("label", d.label());
        m.put("group", d.group());
        m.put("kind", d.kind().name().toLowerCase(Locale.ROOT));
        m.put("description", d.description());
        m.put("envName", d.envName());
        m.put("restart", d.restart());
        m.put("choices", d.choices());
        m.put("source", s != null ? "DATABASE" : "ENV");
        m.put("overridden", s != null);
        m.put("value", effective);
        m.put("envValue", isFeature && (env == null || env.isBlank()) ? "true" : env);
        m.put("pendingRestart", pendingRestart.contains(d.key()));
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
        m.put("savedCount", cache().size());
        m.put("pendingRestart", new ArrayList<>(pendingRestart));
        m.put("settingsCount", catalog.all().size());
        return m;
    }

    // ------------------------------------------------------------------------------------------------- changing

    public Map<String, Object> update(String key, String raw, String by) {
        SettingDef d = find(key);
        if (PortalSwitch.KEY.equals(key)) {
            return portal.update(key, raw, by);
        }
        String value = validate(d, raw);
        PortalSetting s = new PortalSetting();
        s.setKey(key);
        s.setValue(value);
        s.setUpdatedBy(by);
        s.setUpdatedAt(Instant.now());
        repository.save(s);
        cache().put(key, s);
        if (d.restart()) {
            live.put(key, value);
            pendingRestart.add(key);
        }
        log.info("Setting {} was changed by {}", key, by);
        return describe(d);
    }

    public Map<String, Object> reset(String key, String by) {
        SettingDef d = find(key);
        if (PortalSwitch.KEY.equals(key)) {
            return portal.reset(key, by);
        }
        repository.deleteById(key);
        cache().remove(key);
        if (d.restart()) {
            live.remove(key);
            pendingRestart.add(key);
        }
        log.info("Setting {} was reset to .env by {}", key, by);
        return describe(d);
    }

    private SettingDef find(String key) {
        return catalog.find(key).orElseThrow(() -> new IllegalArgumentException("There is no setting called " + key + "."));
    }

    private static boolean parseOn(String v) {
        if (v == null || v.isBlank()) {
            return true;
        }
        String t = v.trim().toLowerCase(Locale.ROOT);
        return !(t.equals("false") || t.equals("off") || t.equals("no") || t.equals("0"));
    }

    private static String validate(SettingDef d, String raw) {
        String v = raw == null ? "" : raw.trim();
        if (v.isEmpty()) {
            throw new IllegalArgumentException("Enter a value, or use Reset to go back to the .env value.");
        }
        if (v.length() > 2000) {
            throw new IllegalArgumentException("That value is too long.");
        }
        switch (d.kind()) {
            case SWITCH -> {
                String t = v.toLowerCase(Locale.ROOT);
                if (t.equals("on") || t.equals("yes") || t.equals("1")) {
                    t = "true";
                } else if (t.equals("off") || t.equals("no") || t.equals("0")) {
                    t = "false";
                }
                if (!t.equals("true") && !t.equals("false")) {
                    throw new IllegalArgumentException("Choose on or off.");
                }
                return t;
            }
            case NUMBER -> {
                if (d.min() == null) {
                    try {
                        new BigDecimal(v);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("Enter a number.");
                    }
                    return v;
                }
                long n;
                try {
                    n = Long.parseLong(v);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Enter a whole number.");
                }
                int max = d.max() == null ? Integer.MAX_VALUE : d.max();
                if (n < d.min() || n > max) {
                    throw new IllegalArgumentException("Enter a whole number from " + d.min() + " to " + max + ".");
                }
                return String.valueOf(n);
            }
            case URL -> {
                try {
                    URI uri = new URI(v);
                    String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
                    boolean ok = scheme.equals("http") || scheme.equals("https");
                    if (!ok || uri.getHost() == null) {
                        throw new IllegalArgumentException("Enter a full address that starts with https:// or http://.");
                    }
                } catch (URISyntaxException e) {
                    throw new IllegalArgumentException("That is not a valid address.");
                }
                return v;
            }
            case CHOICE -> {
                for (String c : d.choices()) {
                    if (c.equalsIgnoreCase(v)) {
                        return c;
                    }
                }
                throw new IllegalArgumentException("Choose one of: " + String.join(", ", d.choices()) + ".");
            }
            default -> {
                return v;
            }
        }
    }
}
