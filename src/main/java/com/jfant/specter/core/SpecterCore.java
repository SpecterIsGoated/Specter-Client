/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package com.jfant.specter.core;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.gui.screen.HudAddPanel;
import com.jfant.specter.gui.screen.HudElementPanel;
import com.jfant.specter.gui.screen.SpecterScreen;
import com.jfant.specter.core.events.meteor.KeyInputEvent;
import com.jfant.specter.core.events.meteor.MouseClickEvent;
import com.jfant.specter.core.events.world.TickEvent;
import com.jfant.specter.core.gui.GuiThemes;
import com.jfant.specter.core.gui.WidgetScreen;
import com.jfant.specter.core.gui.tabs.Tabs;
import com.jfant.specter.core.systems.Systems;
import com.jfant.specter.core.systems.config.Config;
import com.jfant.specter.core.systems.hud.screens.AddHudElementScreen;
import com.jfant.specter.core.systems.hud.screens.HudEditorScreen;
import com.jfant.specter.core.systems.hud.screens.HudElementPresetsScreen;
import com.jfant.specter.core.systems.hud.screens.HudElementScreen;
import com.jfant.specter.core.systems.modules.Categories;
import com.jfant.specter.core.systems.modules.Modules;
import com.jfant.specter.core.utils.PostInit;
import com.jfant.specter.core.utils.PreInit;
import com.jfant.specter.core.utils.ReflectInit;
import com.jfant.specter.core.utils.Utils;
import com.jfant.specter.core.utils.misc.Version;
import com.jfant.specter.core.utils.misc.input.KeyAction;
import com.jfant.specter.core.utils.misc.input.KeyBinds;
import meteordevelopment.orbit.EventBus;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.IEventBus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.MixinEnvironment;

import java.io.File;
import java.lang.invoke.MethodHandles;

public class SpecterCore implements ClientModInitializer {
    public static final String MOD_ID = "specter";
    public static final ModMetadata MOD_META;
    public static final String NAME;
    public static final Version VERSION;
    public static final String BUILD_NUMBER;

    public static SpecterCore INSTANCE;

    public static Minecraft mc;
    public static final IEventBus EVENT_BUS = new EventBus();
    public static final File FOLDER = gameFolder();
    public static final Logger LOG;

    static {
        // A plain unit test has no Fabric loader: fall back to dummies so a Module can still be constructed there
        MOD_META = loadMeta();

        NAME = MOD_META != null ? MOD_META.getName() : "Specter";
        LOG = LoggerFactory.getLogger(NAME);

        String versionString = MOD_META != null ? MOD_META.getVersion().getFriendlyString() : "0.0.0";
        if (versionString.contains("-")) versionString = versionString.split("-")[0];
        if (versionString.contains("+")) versionString = versionString.split("\\+")[0];
        // When building and running through IntelliJ and not Gradle it doesn't replace the version so just use a dummy
        if (versionString.equals("${version}")) versionString = "0.0.0";

        VERSION = new Version(versionString);
        BUILD_NUMBER = MOD_META != null ? MOD_META.getCustomValue(SpecterCore.MOD_ID + ":build_number").getAsString() : "0";
    }

    private static ModMetadata loadMeta() {
        try {
            return FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow().getMetadata();
        } catch (RuntimeException e) {
            return null; // loader not started (unit tests)
        }
    }

    private static File gameFolder() {
        try {
            return FabricLoader.getInstance().getGameDir().resolve(MOD_ID).toFile();
        } catch (RuntimeException e) {
            return new File(MOD_ID); // loader not started (unit tests)
        }
    }

    @Override
    public void onInitializeClient() {
        if (INSTANCE == null) {
            INSTANCE = this;
            return;
        }

        // Global minecraft client accessor
        mc = Minecraft.getInstance();

        if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
            LOG.info("Force loading mixins");
            MixinEnvironment.getCurrentEnvironment().audit();
        }

        LOG.info("Initializing {}", NAME);

        // Pre-load
        if (!FOLDER.exists()) {
            FOLDER.getParentFile().mkdirs();
            FOLDER.mkdir();
        }

        // Register event handlers
        EVENT_BUS.registerLambdaFactory("com.jfant.specter", (lookupInMethod, klass) -> (MethodHandles.Lookup) lookupInMethod.invoke(null, klass, MethodHandles.lookup()));

        // Register init classes
        ReflectInit.registerPackages();

        // Pre init
        ReflectInit.init(PreInit.class);

        // Register module categories
        Categories.init();

        // Load systems
        Systems.init();

        // Subscribe after systems are loaded
        EVENT_BUS.subscribe(this);

        // Initialise Specter's modules, HUD elements and commands
        SpecterClientAddon.init();

        // Sort modules after they have been added
        Modules.get().sortModules();

        // Load configs
        Systems.load();

        // Themes: world look (needs modules and config loaded)
        com.jfant.specter.gui.theme.Themes.afterLoad();

        // Dev runs only: -Dspecter.devOn=atmosphere,skybox switches modules on at start (never set in a real launch)
        String devOn = System.getProperty("specter.devOn");
        if (devOn != null) {
            for (String name : devOn.split(",")) {
                com.jfant.specter.core.systems.modules.Module m = Modules.get().get(name.trim());
                if (m != null && !m.isActive()) m.toggle();
                LOG.info("Dev start: {} is {}", name, m == null ? "not a module" : m.isActive() ? "on" : "off");
            }
        }

        // Post init
        ReflectInit.init(PostInit.class);

        // Save on shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            Systems.save();
            GuiThemes.save();
        }));
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.gui.screen() == null && mc.gui.overlay() == null && KeyBinds.OPEN_COMMANDS.consumeClick()) {
            mc.gui.setScreen(new ChatScreen(Config.get().prefix.get(), true));
        }
    }

    @EventHandler
    private void onKey(KeyInputEvent event) {
        if (event.action == KeyAction.Press && KeyBinds.OPEN_GUI.matches(event.input)) {
            toggleGui();
        }
    }

    @EventHandler
    private void onMouseClick(MouseClickEvent event) {
        if (event.action == KeyAction.Press && KeyBinds.OPEN_GUI.matchesMouse(event.click)) {
            toggleGui();
        }
    }

    private void toggleGui() {
        if (Utils.canCloseGui()) mc.gui.screen().onClose();
        else if (Utils.canOpenGui()) mc.gui.setScreen(new SpecterScreen());
    }

    // Hide HUD

    public static boolean shouldHideHud() {
        if (!GuiThemes.get().hideHUD()) return false;

        Screen screen = mc.gui.screen();
        boolean guiScreen = screen instanceof WidgetScreen
            || screen instanceof SpecterScreen
            || screen instanceof HudElementPanel
            || screen instanceof HudAddPanel;
        if (!guiScreen) return false;

        return !(screen instanceof HudEditorScreen)
            && !(screen instanceof HudElementPanel)
            && !(screen instanceof HudAddPanel)
            && !(screen instanceof AddHudElementScreen)
            && !(screen instanceof HudElementScreen)
            && !(screen instanceof HudElementPresetsScreen);
    }

    public static Identifier identifier(String path) {
        return Identifier.fromNamespaceAndPath(SpecterCore.MOD_ID, path);
    }
}
