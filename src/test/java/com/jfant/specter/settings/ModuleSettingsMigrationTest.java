package com.jfant.specter.settings;

import com.jfant.specter.auto.AutoInvisibility;
import com.jfant.specter.core.settings.BoolSetting;
import com.jfant.specter.core.settings.DoubleSetting;
import com.jfant.specter.core.settings.IntSetting;
import com.jfant.specter.core.settings.Settings;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.modules.Bioluminescence;
import com.jfant.specter.modules.DebrisFinder;
import com.jfant.specter.modules.PingSystem;
import com.jfant.specter.modules.Snowfall;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Old saves of the merged/renamed module settings still load into the new keys. */
class ModuleSettingsMigrationTest {
    @BeforeAll
    static void boot() {
        VisibleSettingsCountTest.bootstrap();
    }

    private static Settings old(String group, Object... pairs) {
        Settings s = new Settings();
        var g = s.createGroup(group);
        for (int i = 0; i < pairs.length; i += 2) {
            String name = (String) pairs[i];
            Object v = pairs[i + 1];
            if (v instanceof Boolean b) g.add(new BoolSetting.Builder().name(name).defaultValue(!b).build()).set(b);
            else if (v instanceof Double d) g.add(new DoubleSetting.Builder().name(name).defaultValue(d + 1.0).build()).set(d);
            else if (v instanceof Integer n) g.add(new IntSetting.Builder().name(name).defaultValue(n + 1).build()).set(n);
        }
        return s;
    }

    private static Object load(Module m, String key, Settings saved) {
        CompoundTag tag = saved.toTag();
        m.settings.fromTag(tag);
        return m.settings.get(key).get();
    }

    @Test
    void pingExpiryBecomesOneSetting() {
        assertEquals(30.0, load(new PingSystem(), "expire-after", old("General", "expires", true, "duration", 30.0)));
        assertEquals(10.0, load(new PingSystem(), "expire-after", old("General", "expires", true)));
        assertEquals(0.0, load(new PingSystem(), "expire-after", old("General", "duration", 30.0)));
    }

    @Test
    void bioluminescenceNightOnlyOffMeansAllDay() {
        assertEquals(1.0, load(new Bioluminescence(), "day-level", old("When", "night-only", false)));
        assertEquals(0.4, load(new Bioluminescence(), "day-level", old("When", "day-level", 0.4)));
    }

    @Test
    void debrisTracerSwitchesBecomeAMode() {
        assertEquals(DebrisFinder.Tracers.Both, load(new DebrisFinder(), "tracer-mode", old("Render", "tracers", true, "chunk-tracers", true)));
        assertEquals(DebrisFinder.Tracers.Chunks, load(new DebrisFinder(), "tracer-mode", old("Render", "chunk-tracers", true)));
        assertEquals(DebrisFinder.Tracers.Every, load(new DebrisFinder(), "tracer-mode", old("Render", "tracers", true)));
    }

    @Test
    void snowfallIntensityIsFallSpeed() {
        assertEquals(2.0, load(new Snowfall(), "fall-speed", old("General", "intensity", 2.0)));
    }

    @Test
    void invisibilityRandomizeOffMeansNoVariation() {
        assertEquals(0, load(new AutoInvisibility(), "timing-variation", old("Inventory", "randomize-timings", false)));
        assertEquals(45, load(new AutoInvisibility(), "timing-variation", old("Inventory", "timing-variation", 45)));
    }
}
