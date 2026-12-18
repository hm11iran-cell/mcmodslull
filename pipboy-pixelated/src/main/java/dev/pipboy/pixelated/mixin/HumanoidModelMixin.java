package dev.pipboy.pixelated.mixin;

import dev.pipboy.pixelated.WristAnimation;
import dev.pipboy.pixelated.config.PipConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the local player's eased wrist-check pose to the normal third-person avatar arm animation. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart head;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void pipboy$checkWrist(HumanoidRenderState renderState, CallbackInfo ci) {
        if (!(renderState instanceof AvatarRenderState avatar) || avatar.isSpectator) return;
        var player = Minecraft.getInstance().player;
        if (player == null || avatar.id != player.getId()) return;

        PipConfig cfg = PipConfig.get();
        if (!cfg.showDeviceOnArm || !cfg.showDeviceThirdPerson) return;
        float progress = WristAnimation.progress();
        if (progress <= 0.001f) return;

        ModelPart arm = cfg.deviceArmLeft ? leftArm : rightArm;
        float targetArmPitch = cfg.deviceArmLeft ? -2.18f : -2.18f;
        arm.xRot = Mth.lerp(progress, arm.xRot, targetArmPitch);
        arm.zRot += (cfg.deviceArmLeft ? -0.16f : 0.16f) * progress;

        // The small head dip and yaw make the motion read as checking the screen on the wrist.
        head.xRot = Mth.clamp(head.xRot + 0.17f * progress, -0.85f, 1.15f);
        head.yRot += (cfg.deviceArmLeft ? -0.12f : 0.12f) * progress;
    }
}