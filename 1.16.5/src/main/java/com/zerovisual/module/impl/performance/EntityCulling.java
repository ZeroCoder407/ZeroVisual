package com.zerovisual.module.impl.performance;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.NumberSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

public class EntityCulling extends Module {
	public final NumberSetting distance = add(new NumberSetting("Distance", 48, 16, 128, 4));
	public final BooleanSetting players = add(new BooleanSetting("Players too", false));

	public EntityCulling() {
		super("EntityCulling", "Does not draw entities farther than the set distance", Category.PERFORMANCE);
	}

	public boolean hides(Entity entity, double camX, double camY, double camZ) {
		if (entity == mc.player || entity == mc.getCameraEntity()) return false;
		if (entity instanceof PlayerEntity && !players.get()) return false;
		double d = distance.get();
		return entity.squaredDistanceTo(camX, camY, camZ) > d * d;
	}
}
