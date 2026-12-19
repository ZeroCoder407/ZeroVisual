package com.zerovisual.module.impl.utilities;

import com.zerovisual.gui.Theme;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.DrawContext;
import com.zerovisual.render.Render2D;
import com.zerovisual.setting.BooleanSetting;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;

public class AutoTool extends Module {
	public final BooleanSetting onlyWhileMining = add(new BooleanSetting("Only while mining", true));

	public AutoTool() {
		super("AutoTool", "Highlights the best hotbar tool for the block", Category.UTILITIES);
	}

	public void render(DrawContext ctx) {
		if (mc.player == null || mc.world == null || mc.player.isSpectator()) return;
		if (onlyWhileMining.get() && !mc.gameSettings.keyBindAttack.isKeyDown()) return;
		RayTraceResult hit = mc.objectMouseOver;
		if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) return;
		BlockPos pos = hit.getBlockPos();
		net.minecraft.block.state.IBlockState block = mc.world.getBlockState(pos);
		if (block.getMaterial() == Material.AIR || block.getBlockHardness(mc.world, pos) <= 0) return;

		int selected = mc.player.inventory.currentItem;
		int best = -1;
		float bestSpeed = speed(mc.player.inventory.getStackInSlot(selected), block);
		for (int i = 0; i < 9; i++) {
			ItemStack stack = mc.player.inventory.getStackInSlot(i);

			if (!block.getMaterial().isToolNotRequired() && (stack == null || stack.isEmpty() || !stack.canHarvestBlock(block))) continue;
			float speed = speed(stack, block);
			if (speed > bestSpeed + 0.01f) {
				bestSpeed = speed;
				best = i;
			}
		}
		if (best < 0) return;

		float x = ctx.getScaledWindowWidth() / 2f - 91 + best * 20;
		float y = ctx.getScaledWindowHeight() - 22;
		float pulse = (float) (0.6 + 0.4 * Math.sin(System.currentTimeMillis() / 180.0));
		int accent = Theme.accent();
		Render2D.shadow(ctx, x + 1, y + 1, 20, 20, 4, 4, ColorUtil.withAlpha(accent, 0.5f * pulse));
		Render2D.outline(ctx, x + 1, y + 1, 20, 20, 4, 1.5f, ColorUtil.withAlpha(Theme.accentLight(), 0.6f + 0.4f * pulse));
	}

	private static float speed(ItemStack stack, net.minecraft.block.state.IBlockState block) {
		return stack == null || stack.isEmpty() ? 1 : stack.getDestroySpeed(block);
	}
}
