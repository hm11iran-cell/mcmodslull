package dev.pipboy.pixelated.render;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Original blocky wrist-computer geometry. All dimensions are Minecraft model pixels. */
public final class WristDeviceModel {
    private static final ModelPart BAKED = bake();

    private WristDeviceModel() {}

    public static ModelPart baked() { return BAKED; }

    private static ModelPart bake() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // A broad dark strap sits around the lower forearm, under the raised metal housing.
        root.addOrReplaceChild("strap",
                CubeListBuilder.create()
                        .texOffs(0, 24)
                        .addBox(-2.9F, 6.0F, -2.55F, 5.8F, 2.6F, 5.1F),
                net.minecraft.client.model.geom.PartPose.ZERO);

        // Raised rectangular alloy case with stepped corners and a protective lip.
        root.addOrReplaceChild("case",
                CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(-3.45F, 4.0F, -3.25F, 6.9F, 5.0F, 6.5F),
                net.minecraft.client.model.geom.PartPose.ZERO);

        // Bezel and phosphor screen are separate shallow cuboids so the display has real depth.
        root.addOrReplaceChild("bezel",
                CubeListBuilder.create()
                        .texOffs(32, 16)
                        .addBox(-2.85F, 4.55F, -3.62F, 5.7F, 3.9F, 0.48F),
                net.minecraft.client.model.geom.PartPose.ZERO);
        root.addOrReplaceChild("display",
                CubeListBuilder.create()
                        .texOffs(32, 0)
                        .addBox(-2.25F, 5.08F, -3.94F, 4.5F, 2.82F, 0.22F),
                net.minecraft.client.model.geom.PartPose.ZERO);

        // A physical brass dial on the outer edge, plus a small push switch on the opposite edge.
        root.addOrReplaceChild("dial",
                CubeListBuilder.create()
                        .texOffs(32, 16)
                        .addBox(3.25F, 5.15F, -1.65F, 1.2F, 2.45F, 2.15F),
                net.minecraft.client.model.geom.PartPose.ZERO);
        root.addOrReplaceChild("switch",
                CubeListBuilder.create()
                        .texOffs(42, 0)
                        .addBox(-3.9F, 5.55F, 0.4F, 0.7F, 1.25F, 0.85F),
                net.minecraft.client.model.geom.PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }
}