package com.tacticalarsenal;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

public class TacticalArsenalClient implements ClientModInitializer {
    private static KeyMapping reloadKey;
    private static KeyMapping scopeKey;
    private static boolean scoped = false;
    private static int previousFov = 70;

    @Override public void onInitializeClient() {
        KeyMapping.Category category = new KeyMapping.Category(TacticalArsenal.id("weapons"));
        reloadKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.tacticalarsenal.reload", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, category
        ));
        scopeKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.tacticalarsenal.scope", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, category
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (reloadKey.consumeClick()) {
                if (client.player != null && client.getConnection() != null) client.getConnection().sendCommand("ta_reload");
            }
            while (scopeKey.consumeClick()) {
                if (client.player != null && client.player.getMainHandItem().is(TacticalArsenal.SNIPER)) {
                    if (!scoped) {
                        previousFov = client.options.fov().get();
                        client.options.fov().set(25);
                        scoped = true;
                    } else {
                        client.options.fov().set(previousFov);
                        scoped = false;
                    }
                }
            }
            if (scoped && (client.player == null || !client.player.getMainHandItem().is(TacticalArsenal.SNIPER))) {
                client.options.fov().set(previousFov);
                scoped = false;
            }
        });
        HudElementRegistry.addLast(TacticalArsenal.id("ammo_hud"), (graphics, tickCounter) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null) return;
            ItemStack held = client.player.getMainHandItem();
            if (held.getItem() instanceof TacticalArsenal.GunItem) {
                int max = held.getMaxDamage() - 1;
                int loaded = Math.max(0, max - held.getDamageValue());
                int x = client.getWindow().getGuiScaledWidth() / 2 + 12;
                int y = client.getWindow().getGuiScaledHeight() - 54;
                graphics.drawString(client.font, Component.literal("§f" + loaded + " §7/ §f" + max + "  §e[R]"), x, y, 0xFFFFFF, true);
            }
        });
    }
}
