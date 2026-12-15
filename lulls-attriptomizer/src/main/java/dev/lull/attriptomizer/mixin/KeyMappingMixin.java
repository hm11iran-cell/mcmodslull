package dev.lull.attriptomizer.mixin;

import dev.lull.attriptomizer.AttriptomizerClient;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    @Inject(method = "setDown", at = @At("HEAD"))
    private void attriptomizer$recordInput(boolean down, CallbackInfo ci) {
        if (down) AttriptomizerClient.lastInputEventNanos = System.nanoTime();
    }
}