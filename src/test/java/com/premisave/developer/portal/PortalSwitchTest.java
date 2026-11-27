package com.premisave.developer.portal;

import com.premisave.developer.Fake;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PortalSwitchTest {

    private final Map<String, PortalSetting> store = new HashMap<>();
    private final PortalSettingRepository repo = Fake.of(PortalSettingRepository.class, Map.of(
            "findById", a -> Optional.ofNullable(store.get((String) a[0])),
            "save", a -> {
                PortalSetting s = (PortalSetting) a[0];
                store.put(s.getKey(), s);
                return s;
            },
            "deleteById", a -> store.remove((String) a[0])));

    private PortalSwitch with(String fromEnv) {
        return new PortalSwitch(repo, new MockEnvironment(), fromEnv);
    }

    @Test
    void isOnUnlessSomethingSwitchesItOff() {
        assertTrue(with("true").enabled());
        assertTrue(with("").enabled());
        assertFalse(with("false").enabled());
    }

    @Test
    void aSavedValueWinsOverEnvAndResetGoesBack() {
        PortalSwitch portal = with("true");
        portal.update(PortalSwitch.KEY, "off", "admin@premisave.com");
        assertFalse(portal.enabled());
        Map<String, Object> view = portal.view().get(0);
        assertEquals("false", view.get("value"));
        assertEquals("DATABASE", view.get("source"));
        assertEquals("admin@premisave.com", view.get("updatedBy"));

        portal.reset(PortalSwitch.KEY, "admin@premisave.com");
        assertTrue(portal.enabled());
        assertEquals("ENV", portal.view().get(0).get("source"));
    }

    @Test
    void anotherCopyOfTheServiceSeesTheChangeOnceItsCacheExpires() {
        store.put(PortalSwitch.KEY, saved("false"));
        assertFalse(with("true").enabled());
    }

    @Test
    void refusesUnknownKeysAndUnclearValues() {
        PortalSwitch portal = with("true");
        assertThrows(IllegalArgumentException.class, () -> portal.update("feature.bookings", "off", "a"));
        assertThrows(IllegalArgumentException.class, () -> portal.update(PortalSwitch.KEY, "maybe", "a"));
        assertThrows(IllegalArgumentException.class, () -> portal.reset("something.else", "a"));
        assertTrue(portal.enabled());
    }

    private static PortalSetting saved(String value) {
        PortalSetting s = new PortalSetting();
        s.setKey(PortalSwitch.KEY);
        s.setValue(value);
        return s;
    }
}
