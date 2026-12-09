package com.jfant.specter.settings;

import com.jfant.specter.core.settings.Setting;
import com.jfant.specter.core.settings.SettingGroup;
import com.jfant.specter.core.systems.modules.Module;
import com.jfant.specter.core.SpecterCore;
import java.lang.invoke.MethodHandles;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Dev-only counter: for every module registered in SpecterClientAddon / MoveModules / AutoModules it prints how many settings
 * are declared and how many show in the Sheet by default (groups that start expanded, setting visible with default values).
 * Output goes to the console and to build/reports/visible-settings.txt. Modules that cannot be built without a running game
 * are listed as "n/a". The only assertion is the soft ceiling in {@link #ceiling()}.
 */
class VisibleSettingsCountTest {
    private static final String BASE = "src/main/java/com/jfant/specter/";
    private static final Pattern NEW = Pattern.compile("add\\(new ((?:[\\w.]+\\.)?\\w+)\\(\\)");
    private static final Pattern IMPORT = Pattern.compile("^import (com\\.jfant\\.specter\\.[\\w.]+);", Pattern.MULTILINE);

    static int ceiling() {
        return 10;
    }

    private static List<Class<?>> modules() throws Exception {
        List<Class<?>> out = new ArrayList<>();
        for (String file : new String[]{"SpecterClientAddon.java", "move/MoveModules.java", "auto/AutoModules.java"}) {
            String src = Files.readString(Path.of(BASE + file));
            Map<String, String> imports = new HashMap<>();
            Matcher im = IMPORT.matcher(src);
            while (im.find()) {
                String fqn = im.group(1);
                imports.put(fqn.substring(fqn.lastIndexOf('.') + 1), fqn);
            }
            String pkg = file.contains("/") ? "com.jfant.specter." + file.substring(0, file.indexOf('/')) : "com.jfant.specter";
            Matcher m = NEW.matcher(src);
            while (m.find()) {
                String n = m.group(1);
                String fqn = n.contains(".") ? n : imports.getOrDefault(n, pkg + "." + n);
                try {
                    Class<?> c = Class.forName(fqn);
                    if (Module.class.isAssignableFrom(c) && !out.contains(c)) out.add(c);
                } catch (Throwable ignored) {
                    // not a module (a command, a theme) or not loadable here
                }
            }
        }
        return out;
    }

    /** declared, visible-by-default, folded (visible once opened, but sitting in a group that starts folded) */
    static int[] count(Module module) {
        int declared = 0, visible = 0, folded = 0;
        List<SettingGroup> shown = new ArrayList<>();
        for (SettingGroup g : module.settings.groups) {
            boolean any = false;
            for (Setting<?> s : g) {
                declared++;
                if (s.isVisible()) any = true;
            }
            // like SettingsPanel: only groups with something to show take part, and headers appear from two groups up
            if (any) shown.add(g);
        }
        boolean headed = shown.size() > 1;
        for (SettingGroup g : shown) {
            for (Setting<?> s : g) {
                if (!s.isVisible()) continue;
                if (headed && !g.sectionExpanded) folded++;
                else visible++;
            }
        }
        return new int[]{declared, visible, folded};
    }

    /** Which settings show by default, one line per group (SPECTER_DETAIL=1 in the environment, modules over 10 only). */
    static String detail(Module module) {
        StringBuilder sb = new StringBuilder();
        boolean headed = module.settings.groups.stream().filter(g -> g.iterator().hasNext()).count() > 1;
        for (SettingGroup g : module.settings.groups) {
            if (!g.iterator().hasNext()) continue;
            StringBuilder line = new StringBuilder();
            for (Setting<?> s : g) {
                if (s.isVisible()) line.append(' ').append(s.name);
            }
            sb.append("    [").append(g.name).append(headed && !g.sectionExpanded ? " folded" : "").append("]").append(line).append(System.lineSeparator());
        }
        return sb.toString();
    }

    private static boolean booted;

    @BeforeAll
    static synchronized void bootstrap() {
        if (booted) return;
        booted = true;
        // registries (Items, Blocks, SoundEvents...) are touched by module field initialisers
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // the Orbit event bus needs this before a module with @EventHandler methods is subscribed to anything
        SpecterCore.EVENT_BUS.registerLambdaFactory("com.jfant.specter", (lookupInMethod, klass) -> (MethodHandles.Lookup) lookupInMethod.invoke(null, klass, MethodHandles.lookup()));
    }

    @Test
    void ceilingHolds() throws Exception {
        StringBuilder sb = new StringBuilder("module | declared | visible by default | folded\n");
        int tDecl = 0, tVis = 0, tFold = 0, built = 0, over10 = 0;
        int worst = 0;
        for (Class<?> c : modules()) {
            try {
                Module m = (Module) c.getDeclaredConstructor().newInstance();
                int[] n = count(m);
                sb.append(String.format("%s | %d | %d | %d%n", c.getSimpleName(), n[0], n[1], n[2]));
                if (System.getenv("SPECTER_DETAIL") != null && n[1] > 10) sb.append(detail(m));
                tDecl += n[0];
                tVis += n[1];
                tFold += n[2];
                built++;
                if (n[1] > 10) over10++;
                worst = Math.max(worst, n[1]);
            } catch (Throwable t) {
                Throwable r = t;
                while (r.getCause() != null) r = r.getCause();
                String why = String.valueOf(r.getMessage());
                if (System.getenv("SPECTER_TRACE") != null) {
                    StackTraceElement[] st = r.getStackTrace();
                    for (int i = 0; i < Math.min(st.length, 12); i++) sb.append("      at ").append(st[i]).append('\n');
                }
                sb.append(String.format("%s | n/a (%s: %s)%n", c.getSimpleName(), r.getClass().getSimpleName(), why.lines().findFirst().orElse("")));
            }
        }
        sb.append(String.format("TOTAL %d modules: declared %d, visible by default %d, folded %d, modules over 10 visible: %d, worst %d%n", built, tDecl, tVis, tFold, over10, worst));
        System.out.println(sb);
        Path out = Path.of("build/reports/visible-settings.txt");
        Files.createDirectories(out.getParent());
        Files.writeString(out, sb.toString());
        assertTrue(built > 50, "built only " + built + " modules");
        assertTrue(worst <= ceiling(), "a module shows " + worst + " settings by default");
    }
}
