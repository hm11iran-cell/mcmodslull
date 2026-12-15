package dev.hungertags.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Field access (not getters) so it survives getter renames between versions. */
@Mixin(Camera.class)
public interface CameraAccessor {
    @Accessor("position")
    Vec3 hungertags$position();

    @Accessor("rotation")
    Quaternionf hungertags$rotation();
}
