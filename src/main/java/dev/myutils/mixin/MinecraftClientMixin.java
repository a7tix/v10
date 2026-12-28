package dev.myutils.mixin;

import dev.myutils.MyUtils;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    // doItemPick вызывается по кнопке "Выбор блока" (по умолчанию колёсико)
    @Inject(method = "doItemPick", at = @At("HEAD"), cancellable = true)
    private void myutils$middleClick(CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (MyUtils.config.middleClick && client.player != null && !client.player.isSpectator()) {
            MyUtils.requestPearl(client);
            ci.cancel();
        }
    }
}
