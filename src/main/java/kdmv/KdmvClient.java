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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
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
        ModScreen() { super(Component.literal("KDMV Mods")); }

        int left() { return width / 2 - 140; }
        int top() { return height / 2 - 80; }
        int cardX(int i) { return left() + 10 + (i % 2) * 134; }
        int cardY(int i) { return top() + 30 + (i / 2) * 56; }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            int x = left(), y = top();
            g.fill(x, y, x + 280, y + 160, 0xE01C2836);
            g.fill(x, y, x + 280, y + 2, 0xFF7FC7B8);
            g.drawString(font, title, x + 10, y + 12, 0xFFFFFFFF);
            for (int i = 0; i < MODS.length; i++) {
                int cx = cardX(i), cy = cardY(i);
                boolean on = on(MODS[i]);
                boolean hover = mx >= cx && mx < cx + 126 && my >= cy && my < cy + 50;
                g.fill(cx, cy, cx + 126, cy + 50, hover ? 0x50FFFFFF : 0x22FFFFFF);
                g.fill(cx + 8, cy + 8, cx + 10, cy + 18, 0xFF7FC7B8);
                g.drawString(font, MODS[i], cx + 15, cy + 9, 0xFFFFFFFF);
                g.fill(cx + 8, cy + 30, cx + 34, cy + 42, on ? 0xFF2F8F7E : 0xFF5B6B7C);
                int knob = on ? cx + 23 : cx + 10;
                g.fill(knob, cy + 32, knob + 9, cy + 40, 0xFFFFFFFF);
                g.drawString(font, on ? "ON" : "OFF", cx + 40, cy + 32, 0xFFD5DDE5);
            }
            g.drawString(font, "Right Shift to close", x + 10, y + 147, 0xFFAAB8C6);
            super.render(g, mx, my, delta);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
            for (int i = 0; i < MODS.length; i++) {
                int cx = cardX(i), cy = cardY(i);
                if (event.button() == 0 && event.x() >= cx && event.x() < cx + 126
                        && event.y() >= cy && event.y() < cy + 50) {
                    CONFIG.setProperty(MODS[i], String.valueOf(!on(MODS[i])));
                    return true;
                }
            }
            return super.mouseClicked(event, doubled);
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
