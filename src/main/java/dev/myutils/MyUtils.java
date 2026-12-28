package dev.myutils;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class MyUtils implements ClientModInitializer {
    public static Config config;
    private static KeyBinding waypointKey;
    static KeyBinding menuKey;
    private static KeyBinding swapKey;
    private static int pearlTimer; // тики до броска
    private static boolean holdingSprint;

    @Override
    public void onInitializeClient() {
        config = Config.load();
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("myutils", "main"));
        menuKey = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category);
        swapKey = key("swap", GLFW.GLFW_KEY_G, category);
        waypointKey = key("waypoint", GLFW.GLFW_KEY_B, category);
        ClientTickEvents.END_CLIENT_TICK.register(MyUtils::tick);
        Features.register();
    }

    private static KeyBinding key(String name, int code, KeyBinding.Category category) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.myutils." + name, InputUtil.Type.KEYSYM, code, category));
    }

    private static void tick(MinecraftClient client) {
        if (client.player == null) {
            pearlTimer = 0;
            return;
        }
        while (menuKey.wasPressed()) client.setScreen(new MenuScreen());
        while (swapKey.wasPressed()) if (config.elytraSwap) swapElytra(client);

        if (pearlTimer > 0 && --pearlTimer == 0 && client.currentScreen == null) throwPearl(client);

        while (waypointKey.wasPressed()) if (config.waypoints) Features.addWaypoint(client);
        Features.tick(client);

        // FullBright: ночное зрение только на стороне клиента
        StatusEffectInstance vision = client.player.getStatusEffect(StatusEffects.NIGHT_VISION);
        if (config.fullBright && vision == null) {
            client.player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.NIGHT_VISION, StatusEffectInstance.INFINITE, 0, false, false, false));
        } else if (!config.fullBright && vision != null && vision.isInfinite() && !vision.shouldShowIcon()) {
            client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }

        // AutoSprint: сам зажимает клавишу спринта (по умолчанию Ctrl)
        KeyBinding sprint = client.options.sprintKey;
        if (config.autoSprint) {
            if (!sprint.isPressed()) sprint.setPressed(true);
            holdingSprint = true;
        } else if (holdingSprint) {
            sprint.setPressed(false);
            if (sprint.isPressed()) sprint.setPressed(true); // режим "переключать"
            holdingSprint = false;
        }
    }

    // колёсико: бросок сразу или после задержки
    public static void requestPearl(MinecraftClient client) {
        if (pearlTimer > 0) return;
        if (config.delayMs < 50) throwPearl(client);
        else pearlTimer = config.delayMs / 50 + 1;
    }

    // берёт перл из хотбара, кидает и возвращает прежний слот
    public static void throwPearl(MinecraftClient client) {
        var inventory = client.player.getInventory();
        for (int i = 0; i < 9; i++) {
            if (!inventory.getStack(i).isOf(Items.ENDER_PEARL)) continue;
            int previous = inventory.getSelectedSlot();
            inventory.setSelectedSlot(i);
            client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
            client.player.swingHand(Hand.MAIN_HAND);
            if (!config.safeMode) inventory.setSelectedSlot(previous);
            return;
        }
        client.player.sendMessage(Text.literal("§cЭндер-перла нет в хотбаре"), true);
    }

    // одно нажатие = один свап нагрудного слота с предметом из хотбара
    private static void swapElytra(MinecraftClient client) {
        boolean wearingElytra = client.player.getEquippedStack(EquipmentSlot.CHEST)
                .contains(DataComponentTypes.GLIDER);
        for (int i = 0; i < 9; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            boolean elytra = stack.contains(DataComponentTypes.GLIDER);
            EquippableComponent eq = stack.get(DataComponentTypes.EQUIPPABLE);
            boolean chestplate = !elytra && eq != null && eq.slot() == EquipmentSlot.CHEST;
            if (wearingElytra ? chestplate : elytra) {
                client.interactionManager.clickSlot(client.player.playerScreenHandler.syncId,
                        6, i, SlotActionType.SWAP, client.player);
                return;
            }
        }
        client.player.sendMessage(Text.literal("Нечего надеть: положи предмет в хотбар"), true);
    }
}
