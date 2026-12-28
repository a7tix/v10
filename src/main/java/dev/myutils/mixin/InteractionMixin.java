package dev.myutils.mixin;

import dev.myutils.Features;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerInteractionManager.class)
public class InteractionMixin {
    private static boolean myutils$protected() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player != null && Features.isProtected(mc.player.getMainHandStack());
    }

    @Inject(method = {"attackBlock", "updateBlockBreakingProgress"}, at = @At("HEAD"), cancellable = true)
    private void myutils$saveTool(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (myutils$protected()) cir.setReturnValue(false);
    }

    @Inject(method = "attackEntity", at = @At("HEAD"), cancellable = true)
    private void myutils$saveWeapon(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (myutils$protected()) ci.cancel();
    }

    @Inject(method = "clickSlot", at = @At("HEAD"), cancellable = true)
    private void myutils$slotLock(int syncId, int slotId, int button, SlotActionType type,
                                  PlayerEntity player, CallbackInfo ci) {
        if (slotId < 0 || slotId >= player.currentScreenHandler.slots.size()) return;
        Slot slot = player.currentScreenHandler.slots.get(slotId);
        if (slot.inventory instanceof PlayerInventory && Features.isLocked(slot.getIndex())) ci.cancel();
    }
}
