package quickclip.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quickclip.Recorder;

// Runs just before the finished picture is shown on screen
@Mixin(RenderSystem.class)
public class GameRendererMixin {
    @Inject(method = "flipFrame", at = @At("HEAD"))
    private static void quickclip$capture(CallbackInfo ci) {
        Recorder.capture(Minecraft.getInstance());
    }
}
