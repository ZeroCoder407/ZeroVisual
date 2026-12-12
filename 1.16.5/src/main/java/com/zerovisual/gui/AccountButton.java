package com.zerovisual.gui;

import com.zerovisual.render.Anim;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.Render2D;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.MinecraftClient;
import com.zerovisual.render.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.text.Text;

/** Pill in the top left corner of the title screen: current nickname, opens the account manager. */
public class AccountButton extends ClickableWidget {
	private final Screen parent;
	private final Anim hover = new Anim(18f, 0f);

	public AccountButton(Screen parent, int x, int y) {
		super(x, y, 120, 22, new net.minecraft.text.LiteralText("Accounts"));
		this.parent = parent;
	}

	@Override
	public void renderButton(MatrixStack matrices, int mouseX, int mouseY, float delta) {
		DrawContext ctx = new DrawContext(matrices);
		String name = MinecraftClient.getInstance().getSession().getUsername();
		String hint = I18n.translate("zerovisual.account.switch");
		setWidth(36 + Render2D.textWidth(name) + 8 + Render2D.textWidth(hint) + 10);

		float hv = hover.update(isHovered());
		float x = this.x, y = this.y, w = getWidth(), h = getHeight();
		Render2D.shadow(ctx, x, y + 2, w, h, 8, 8, 0x80000000);
		Render2D.rect(ctx, x, y, w, h, 8, ColorUtil.lerp(Theme.BACKGROUND, 0xF0181822, hv));
		Render2D.outline(ctx, x, y, w, h, 8, 1, ColorUtil.lerp(0x18FFFFFF, Theme.accent(), hv));

		ctx.draw();
		java.util.UUID uuid = java.util.UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8));
		Identifier skin = DefaultSkinHelper.getTexture(uuid);
		ctx.drawTexture(skin, (int) x + 5, (int) y + 4, 8, 8, 8, 8, 64, 64);
		Render2D.text(ctx, name, x + 25, y + 7, Theme.TEXT);
		Render2D.text(ctx, hint, x + 25 + Render2D.textWidth(name) + 8, y + 7, ColorUtil.lerp(Theme.TEXT_DIM, Theme.accentLight(), hv));
	}

	@Override
	public void onClick(double mouseX, double mouseY) {
		MinecraftClient.getInstance().openScreen(new AccountScreen(parent));
	}

}
