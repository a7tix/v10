package dev.myutils.mixin;

import dev.myutils.MyUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.TextVisitFactory;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(TextVisitFactory.class)
public class NameProtectMixin {
    // меняет ник только на твоём экране
    @ModifyVariable(method = "visitFormatted(Ljava/lang/String;ILnet/minecraft/text/Style;Lnet/minecraft/text/Style;Lnet/minecraft/text/CharacterVisitor;)Z",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static String myutils$hideName(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (MyUtils.config == null || !MyUtils.config.nameProtect || mc == null || mc.getSession() == null) return text;
        return text.replace(mc.getSession().getUsername(), MyUtils.config.fakeName);
    }
}
