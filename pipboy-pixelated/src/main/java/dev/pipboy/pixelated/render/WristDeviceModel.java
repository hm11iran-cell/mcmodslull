package dev.pipboy.pixelated.render;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Original blocky wrist-computer geometry in four variants (Classic, Slim, Compact, Retro).
 * All dimensions are Minecraft model pixels. Case-attached parts are scaled about the case center by the variant factors,
 * so every variant keeps the same texture layout (see tools/gen_wrist_extra.py for the shared patches).
 */
public final class WristDeviceModel {
    public static final String[] VARIANT_NAMES = {"MODEL 3000", "MODEL 3000 SLIM", "MODEL OVERSEER"};
    /** Per-variant: width, depth, height factor, knobs, buttons, grille slats, antenna height (0 = none), premium (1 = extra trim). */
    private static final float[][] SPEC = {
            {1.00f, 1.00f, 1.00f, 3, 5, 4, 2.9f, 0},   // 3000: bulky, every feature
            {0.80f, 0.78f, 0.85f, 1, 3, 4, 0.0f, 0},   // 3000 SLIM
            {1.08f, 1.06f, 1.06f, 2, 4, 6, 0.0f, 1}};  // OVERSEER: wide and clean: full glass face, light lines, flush clasp
    private static final ModelPart[] BAKED = new ModelPart[SPEC.length];

    private WristDeviceModel() {}

    /** Set while the first-run guide (or a menu) hovers a model: the arm shows it before it is chosen. -1 = none. */
    public static volatile int previewVariant = -1;
    public static int effective(int configured) { int p = previewVariant; return p >= 0 && p < SPEC.length ? p : configured; }

    public static ModelPart baked(int variant) {
        int v = Math.max(0, Math.min(SPEC.length - 1, variant));
        if (BAKED[v] == null) BAKED[v] = bake(SPEC[v]);
        return BAKED[v];
    }

    public static ModelPart baked() { return baked(0); }

    private static final float CY = 6.5F;   // vertical center of the case

    private static ModelPart bake(float[] sp) {
        float fx = sp[0], fz = sp[1], fy = sp[2];
        int knobs = (int) sp[3], buttons = (int) sp[4], slats = (int) sp[5];
        float ant = sp[6];
        boolean premium = sp[7] > 0;
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Straps always wrap the real forearm, independent of case size.
        box(root, "strap", 0, 24, -2.9F, 6.0F, -2.55F, 5.8F, 2.6F, 5.1F, 1, 1, 1);
        box(root, "strap_hi", 0, 48, -2.35F, 2.3F, -2.35F, 4.7F, 1.7F, 4.7F, 1, 1, 1);
        box(root, "strap_lo", 0, 48, -2.35F, 9.0F, -2.35F, 4.7F, 1.7F, 4.7F, 1, 1, 1);
        box(root, "buckle_hi", 24, 36, 2.35F, 2.55F, -0.9F, 0.35F, 1.2F, 1.8F, 1, 1, 1);
        box(root, "buckle_lo", 24, 36, 2.35F, 9.25F, -0.9F, 0.35F, 1.2F, 1.8F, 1, 1, 1);

        // Case, bezel and phosphor display (separate shallow cuboids so the screen has depth).
        box(root, "case", 0, 0, -3.45F, 4.0F, -3.25F, 6.9F, 5.0F, 6.5F, fx, fy, fz);
        box(root, "bezel", 32, 16, -2.85F, 4.55F, -3.62F, 5.7F, 3.9F, 0.48F, fx, fy, fz);
        box(root, "display", 32, 0, -2.25F, 5.08F, -3.94F, 4.5F, 2.82F, 0.22F, fx, fy, fz);
        // Main brass dial on the outer edge, push switch on the inner edge.
        box(root, "dial", 32, 16, 3.25F, 5.15F, -1.65F, 1.2F, 2.45F, 2.15F, fx, fy, fz);
        box(root, "switch", 42, 0, -3.9F, 5.55F, 0.4F, 0.7F, 1.25F, 0.85F, fx, fy, fz);
        // Knob cluster beside the dial.
        for (int i = 0; i < knobs; i++) box(root, "knob" + i, 24, 36, 3.25F, 4.55F + i * 1.35F, 1.25F, 0.85F, 0.85F, 1.1F, fx, fy, fz);
        // Speaker grille slats on the inner side.
        for (int i = 0; i < slats; i++) box(root, "grille" + i, 0, 60, -3.75F, 4.5F + i * 0.75F, -2.5F, 0.3F, 0.4F, 1.9F, fx, fy, fz);
        // Hardware button row under the bezel (centered for any count).
        for (int i = 0; i < buttons; i++) {
            float bx = (i - (buttons - 1) / 2.0f) * 1.05F - 0.4F;
            box(root, "btn" + i, 24, 60, bx, 8.5F, -3.55F, 0.8F, 0.4F, 0.3F, fx, fy, fz);
        }
        // Rear brass plate and antenna.
        box(root, "back_plate", 24, 36, -2.6F, 4.4F, 3.25F, 5.2F, 4.2F, 0.25F, fx, fy, fz);
        if (ant > 0) {
            box(root, "antenna", 0, 36, 3.1F, 4.0F - ant, 2.1F, 0.4F, ant, 0.4F, fx, 1, fz);
            box(root, "antenna_tip", 24, 36, 3.05F, 3.5F - ant, 2.05F, 0.5F, 0.5F, 0.5F, fx, 1, fz);
        }
        if (premium) {
            // Luxury look: edge-to-edge glass over the screen, hairline glowing accents, flush clasp, no studs or brass.
            box(root, "glass_front", 32, 0, -2.95F, 4.45F, -4.12F, 5.9F, 4.1F, 0.12F, fx, fy, fz);          // full-face glass pane (glows like the screen)
            box(root, "accent_l", 32, 0, -3.55F, 4.2F, -3.0F, 0.1F, 4.6F, 0.12F, fx, fy, fz);               // hairline light strips down both sides
            box(root, "accent_r", 32, 0, 3.45F, 4.2F, -3.0F, 0.1F, 4.6F, 0.12F, fx, fy, fz);
            box(root, "accent_top", 32, 0, -2.2F, 3.92F, -2.7F, 4.4F, 0.1F, 0.12F, fx, fy, fz);             // light line along the top edge
            box(root, "chin", 0, 0, -3.2F, 8.7F, -3.3F, 6.4F, 0.35F, 6.2F, fx, fy, fz);                      // thin lower lip that makes the case look slimmer
            box(root, "clasp", 0, 48, 2.45F, 5.0F, -1.2F, 0.25F, 2.2F, 2.4F, 1, 1, 1);                      // clean flush clasp on the strap, same color as the straps
        }
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    /** Adds a cuboid with x/z extents scaled about the arm axis (x=0,z=0) and y scaled about the case center. */
    private static void box(PartDefinition root, String name, int u, int v,
                            float x, float y, float z, float w, float h, float d, float fx, float fy, float fz) {
        float nx = x * fx, nz = z * fz, nw = w * fx, nd = d * fz;
        float ny = CY + (y - CY) * fy, nh = h * fy;
        root.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(nx, ny, nz, nw, nh, nd), PartPose.ZERO);
    }
}
