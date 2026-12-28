package dev.myutils;

import dev.myutils.mixin.HandledScreenAccessor;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

public final class Features {
    private static boolean wasDead;
    private static long lastActive = System.currentTimeMillis();
    private static float lastYaw, lastPitch;
    // только существующие коды клавиш GLFW
    private static final int[][] KEYS = {{32, 32}, {39, 39}, {44, 57}, {59, 59}, {61, 61}, {65, 93}, {96, 96},
            {256, 269}, {280, 284}, {290, 314}, {320, 336}, {340, 348}};

    static void register() {
        HudElementRegistry.addLast(Identifier.of("myutils", "hud"), (ctx, counter) -> hud(ctx));
        // SlotLock: F12 над предметом хотбара в инвентаре
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof HandledScreen<?>)) return;
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, input) -> {
                if (!MyUtils.config.slotLock || input.key() != GLFW.GLFW_KEY_F12) return true;
                Slot slot = ((HandledScreenAccessor) s).myutils$getFocusedSlot();
                if (slot != null && slot.inventory instanceof PlayerInventory && slot.getIndex() < 9) {
                    MyUtils.config.locked[slot.getIndex()] ^= true;
                    MyUtils.config.save();
                }
                return false;
            });
        });
    }

    public static boolean isLocked(int hotbar) {
        return MyUtils.config.slotLock && hotbar >= 0 && hotbar < 9 && MyUtils.config.locked[hotbar];
    }

    // ToolSaver: прочности осталось не больше лимита
    public static boolean isProtected(ItemStack stack) {
        return MyUtils.config.toolSaver && stack.isDamageable()
                && stack.getMaxDamage() - stack.getDamage() <= MyUtils.config.saverLimit;
    }

    static void addWaypoint(MinecraftClient mc) {
        Config.Waypoint p = new Config.Waypoint(mc.player.getBlockX(), mc.player.getBlockY(),
                mc.player.getBlockZ(), mc.world.getRegistryKey().getValue().toString());
        MyUtils.config.points.add(p);
        MyUtils.config.save();
        say(mc, "Точка поставлена: " + p.x() + " " + p.y() + " " + p.z());
    }

    private static void say(MinecraftClient mc, String message) {
        mc.player.sendMessage(Text.literal("§d[MyUtils]§r " + message), false);
    }

    static void tick(MinecraftClient mc) {
        Config c = MyUtils.config;

        boolean dead = mc.player.isDead();
        if (dead && !wasDead && c.deathCoords) {
            String where = "Я умер: " + mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ();
            if (c.deathPublic) mc.player.networkHandler.sendChatMessage(where);
            else say(mc, where);
        }
        wasDead = dead;
        if (dead && c.autoRespawn) {
            mc.player.requestRespawn();
            mc.setScreen(null);
        }

        if (c.autoTool && mc.currentScreen == null && mc.options.attackKey.isPressed()
                && mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = mc.world.getBlockState(hit.getBlockPos());
            PlayerInventory inv = mc.player.getInventory();
            int best = inv.getSelectedSlot();
            float speed = isProtected(inv.getStack(best)) ? 0 : inv.getStack(best).getMiningSpeedMultiplier(state);
            for (int i = 0; i < 9; i++) {
                ItemStack stack = inv.getStack(i);
                if (!isProtected(stack) && stack.getMiningSpeedMultiplier(state) > speed) {
                    speed = stack.getMiningSpeedMultiplier(state);
                    best = i;
                }
            }
            inv.setSelectedSlot(best);
        }

        boolean active = mc.player.getYaw() != lastYaw || mc.player.getPitch() != lastPitch;
        lastYaw = mc.player.getYaw();
        lastPitch = mc.player.getPitch();
        long window = mc.getWindow().getHandle();
        for (int[] range : KEYS) {
            for (int key = range[0]; key <= range[1]; key++) {
                if (key != GLFW.GLFW_KEY_RIGHT_SHIFT && GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS) active = true;
            }
        }
        for (int button = 0; button < 3; button++) {
            if (GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS) active = true;
        }
        if (active) lastActive = System.currentTimeMillis();
    }

    static int parse(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static String portal() {
        return "Портал в аду: X " + Math.floorDiv(parse(MyUtils.config.portalX), 8)
                + "  Z " + Math.floorDiv(parse(MyUtils.config.portalZ), 8);
    }

    private static void hud(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        Config c = MyUtils.config;
        int y = 4;

        long idle = (System.currentTimeMillis() - lastActive) / 1000;
        if (c.afkTimer && idle >= 5) y = line(ctx, mc, String.format("AFK %d:%02d", idle / 60, idle % 60), y);
        if (c.portalCalc) y = line(ctx, mc, portal(), y);
        if (c.waypoints) {
            String dimension = mc.world.getRegistryKey().getValue().toString();
            for (Config.Waypoint p : c.points) {
                if (!p.dimension().equals(dimension)) continue;
                double dx = p.x() + 0.5 - mc.player.getX(), dz = p.z() + 0.5 - mc.player.getZ();
                float turn = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYaw());
                char arrow = "↑↗→↘↓↙←↖".charAt(Math.floorMod(Math.round(turn / 45f), 8));
                y = line(ctx, mc, arrow + " " + p.x() + " " + p.y() + " " + p.z()
                        + "  " + (int) Math.hypot(dx, dz) + " м", y);
            }
        }

        for (int i = 0; i < 9; i++) { // красные метки на заблокированных слотах
            if (!isLocked(i)) continue;
            int x = ctx.getScaledWindowWidth() / 2 - 88 + i * 20, top = ctx.getScaledWindowHeight() - 19;
            ctx.fill(x, top, x + 4, top + 4, 0xFFFF5555);
        }
    }

    private static int line(DrawContext ctx, MinecraftClient mc, String s, int y) {
        ctx.drawTextWithShadow(mc.textRenderer, s, 4, y, 0xFFFFFFFF);
        return y + 11;
    }
}
