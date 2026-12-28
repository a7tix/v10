package dev.myutils.mixin;

import dev.myutils.MyUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.ObjectAllocator;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class MotionBlurMixin {
    // после мира, до интерфейса: HUD и меню не размываются
    @Inject(method = "renderWorld", at = @At("TAIL"))
    private void myutils$motionBlur(RenderTickCounter counter, CallbackInfo ci) {
        if (!MyUtils.config.motionBlur) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        int level = Math.max(1, Math.min(10, (MyUtils.config.blurAmount + 19) / 20));
        PostEffectProcessor effect = mc.getShaderLoader().loadPostEffect(
                Identifier.of("myutils", "motion_blur_" + level), DefaultFramebufferSet.MAIN_ONLY);
        if (effect != null) effect.render(mc.getFramebuffer(), ObjectAllocator.TRIVIAL);
    }
}
