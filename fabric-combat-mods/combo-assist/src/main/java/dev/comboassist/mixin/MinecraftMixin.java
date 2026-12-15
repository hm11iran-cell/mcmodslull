package dev.comboassist.mixin;

import dev.comboassist.ComboBuffer;
import dev.comboassist.ComboConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow public LocalPlayer player;
    @Shadow private int missTime;                         // vanilla's post-miss click lockout
    @Shadow protected abstract boolean startAttack();     // runs when YOU click attack

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void comboassist$onClick(CallbackInfoReturnable<Boolean> cir) {
        if (ComboBuffer.firing) return;
        ComboConfig cfg = ComboConfig.INSTANCE;
        if (!cfg.enabled || player == null) return;

        if (ComboBuffer.shouldHold(player)) {      // weapon not charged yet -> keep this one click briefly
            ComboBuffer.hold();
            cir.setReturnValue(false);
            return;
        }
        if (cfg.clearMissLockout && ComboBuffer.relevant(player, cfg)) missTime = 0;
        ComboBuffer.clear();                        // a normal click replaces any held one
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void comboassist$release(CallbackInfo ci) {
        if (!ComboBuffer.pending) return;
        if (ComboBuffer.step(player)) {
            ComboBuffer.firing = true;
            try { startAttack(); } finally { ComboBuffer.firing = false; }
        }
    }
}
