package com.premisave.developer.portal;

import java.util.List;

/**
 * One setting an administrator can see and change: what it is called, how it is edited, which .env variable it normally
 * comes from, and whether a change applies at once or after the service restarts.
 *
 * The key is the Spring property name, for example developer.mail.from, so a saved value replaces the one from .env
 * everywhere that property is read when the service starts. A feature switch has a key that starts with feature. and is on
 * unless it is set to false. Passwords, secrets, API keys and signing keys are not settings: they stay in .env.
 *
 * min and max apply to whole numbers only. A number setting with a min is always a whole number, which is what the
 * configuration classes of this service read.
 */
public record SettingDef(String key, String label, String group, Kind kind, String description, String envName,
                         boolean restart, List<String> choices, Integer min, Integer max) {

    public enum Kind { TEXT, URL, NUMBER, SWITCH, CHOICE }

    static SettingDef url(String key, String label, String group, String description, String envName) {
        return new SettingDef(key, label, group, Kind.URL, description, envName, true, List.of(), null, null);
    }

    static SettingDef text(String key, String label, String group, String description, String envName) {
        return new SettingDef(key, label, group, Kind.TEXT, description, envName, true, List.of(), null, null);
    }

    static SettingDef whole(String key, String label, String group, String description, String envName, int min, int max) {
        return new SettingDef(key, label, group, Kind.NUMBER, description, envName, true, List.of(), min, max);
    }

    static SettingDef flag(String key, String label, String group, String description, String envName) {
        return new SettingDef(key, label, group, Kind.SWITCH, description, envName, true, List.of(), null, null);
    }

    /** A feature switch. It applies at once: the request gate reads it on every request. */
    static SettingDef feature(String key, String label, String description) {
        return new SettingDef(key, label, "Features", Kind.SWITCH, description, null, false, List.of(), null, null);
    }
}
