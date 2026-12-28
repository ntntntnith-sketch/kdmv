package kdmv;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class KdmvClient implements ClientModInitializer {
    static final String[] MODS = {"FPS", "Ping", "CPS", "Keystrokes"};
    static final Properties CONFIG = new Properties();
    static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("kdmv.properties");
    static final Deque<Long> CLICKS = new ArrayDeque<>();
    static boolean wasDown;

    static boolean on(String mod) {
        return Boolean.parseBoolean(CONFIG.getProperty(mod, "true"));
    }

    @Override
    public void onInitializeClient() {
        try (InputStream in = Files.newInputStream(FILE)) { CONFIG.load(in); } catch (IOException ignored) {}
        KeyMapping menu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "KDMV Menu", InputConstants.Type.KEYSYM, InputConstants.KEY_RSHIFT, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.consumeClick()) mc.setScreen(new ModScreen());
            boolean down = mc.options.keyAttack.isDown();
            if (down && !wasDown) CLICKS.add(System.currentTimeMillis());
            wasDown = down;
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("kdmvclient", "hud"), (g, delta) -> drawHud(g));
    }

    static void drawHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        int y = 6;
        if (on("FPS")) y = text(g, "FPS " + mc.getFps(), y);
        if (on("Ping") && mc.getConnection() != null) {
            var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info != null) y = text(g, "Ping " + info.getLatency() + " ms", y);
        }
        CLICKS.removeIf(t -> System.currentTimeMillis() - t > 1000);
        if (on("CPS")) y = text(g, "CPS " + CLICKS.size(), y);
        if (on("Keystrokes")) {
            var o = mc.options;
            key(g, "W", 28, y, o.keyUp);
            key(g, "A", 6, y + 22, o.keyLeft);
            key(g, "S", 28, y + 22, o.keyDown);
            key(g, "D", 50, y + 22, o.keyRight);
        }
    }

    static int text(GuiGraphics g, String s, int y) {
        g.drawString(Minecraft.getInstance().font, s, 6, y, 0xFFFFFFFF);
        return y + 12;
    }

    static void key(GuiGraphics g, String label, int x, int y, KeyMapping k) {
        g.fill(x, y, x + 20, y + 20, k.isDown() ? 0xCC2F8F7E : 0xAA1C2836);
        g.drawString(Minecraft.getInstance().font, label, x + 7, y + 6, 0xFFFFFFFF);
    }

    static class ModScreen extends Screen {
        ModScreen() { super(Component.literal("KDMV Client")); }

        @Override
        protected void init() {
            for (int i = 0; i < MODS.length; i++) {
                String mod = MODS[i];
                addRenderableWidget(Button.builder(label(mod), b -> {
                    CONFIG.setProperty(mod, String.valueOf(!on(mod)));
                    b.setMessage(label(mod));
                }).bounds(width / 2 - 100, 60 + i * 24, 200, 20).build());
            }
        }

        static Component label(String mod) {
            return Component.literal(mod + ": " + (on(mod) ? "ON" : "OFF"));
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            super.render(g, mx, my, delta);
            g.drawCenteredString(font, title, width / 2, 36, 0xFFFFFFFF);
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (event.key() == InputConstants.KEY_RSHIFT) { onClose(); return true; }
            return super.keyPressed(event);
        }

        @Override
        public void removed() {
            try (OutputStream out = Files.newOutputStream(FILE)) { CONFIG.store(out, "KDMV"); } catch (IOException ignored) {}
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }
}
