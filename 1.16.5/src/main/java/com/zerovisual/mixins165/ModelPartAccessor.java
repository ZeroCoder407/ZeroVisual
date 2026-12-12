package com.zerovisual.mixins165;

import it.unimi.dsi.fastutil.objects.ObjectList;
import net.minecraft.client.model.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes the cuboids so the 1.16.5 emote rig can split limbs at their joints. */
@Mixin(ModelPart.class)
public interface ModelPartAccessor {
	@Accessor("cuboids")
	ObjectList<ModelPart.Cuboid> zerovisual$getCuboids();
}
