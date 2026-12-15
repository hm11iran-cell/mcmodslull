package dev.lull.attriptomizer.mixin;

import dev.lull.attriptomizer.AttriptomizerClient;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class KeyMappingMixin {
    @Inject(method = "keyPress", at = @At("HEAD"))
    private void attriptomizer$recordInput(CallbackInfo ci) {
        AttriptomizerClient.lastInputEventNanos = System.nanoTime();
    }
}