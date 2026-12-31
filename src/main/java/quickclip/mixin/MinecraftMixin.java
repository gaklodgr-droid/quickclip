package quickclip.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quickclip.ConfigScreen;
import quickclip.Recorder;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Unique private boolean quickclip$held;

    @Inject(method = "tick", at = @At("TAIL"))
    private void quickclip$keys(CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        if (mc.level == null) return;
        // F8 saves a clip (GLFW code 297), J opens the menu (74)
        boolean save = InputConstants.isKeyDown(mc.getWindow(), 297);
        if (save && !quickclip$held && mc.screen == null) Recorder.saveClip(mc);
        quickclip$held = save;
        if (mc.screen == null && InputConstants.isKeyDown(mc.getWindow(), 74)) {
            mc.setScreen(new ConfigScreen());
        }
    }
}
