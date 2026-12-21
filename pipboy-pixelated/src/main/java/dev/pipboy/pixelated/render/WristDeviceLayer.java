package dev.pipboy.pixelated.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.pipboy.pixelated.config.PipConfig;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/** Adds the original 3D cuff to player avatars in third person. It is local-only rendering. */
public final class WristDeviceLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            "pipboy_pixelated", "textures/entity/wrist_device.png");

    @SuppressWarnings("unchecked")
    public WristDeviceLayer(AvatarRenderer<?> parent) {
        super((RenderLayerParent<AvatarRenderState, PlayerModel>) (RenderLayerParent<?, ?>) parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight,
                       AvatarRenderState state, float yRot, float xRot) {
        PipConfig cfg = PipConfig.get();
        if (!cfg.showDeviceOnArm || !cfg.showDeviceThirdPerson || state.isInvisible) return;

        // LOD: other players' devices vanish beyond the configured distance; the local player keeps theirs.
        var me = net.minecraft.client.Minecraft.getInstance().player;
        boolean self = me != null && state.id == me.getId();
        double lod = cfg.deviceLodBlocks;
        if (!self && state.distanceToCameraSq > lod * lod) return;

        HumanoidArm arm = cfg.deviceArmLeft ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
        ModelPart armPart = getParentModel().getArm(arm);

        RenderType renderType = RenderTypes.entityCutout(WristTexture.current());
        ModelPart device = WristDeviceModel.baked(self ? WristDeviceModel.effective(cfg.modelVariant) : cfg.modelVariant);
        poseStack.pushPose();
        armPart.translateAndRotate(poseStack);
        collector.order(0).submitModelPart(device, poseStack, renderType,
                packedLight, OverlayTexture.NO_OVERLAY, null);
        poseStack.popPose();
    }
}