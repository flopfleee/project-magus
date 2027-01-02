package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.Damnation;
import flopfleee.projectmagus.magic.Pact;
import flopfleee.projectmagus.magic.Sin;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** The page that is only there for people it has something to sell to: four branches, paid for in shards. */
public class SinScreen extends Screen {
	private static final int WIDTH = 396;
	private static final int HEIGHT = 238;
	private static final int COLUMN = 95;
	private static final int STEP = 31;
	private static final int NODE = 22;
	private final Map<Sin, ItemStack> icons = new EnumMap<>(Sin.class);
	private Sin looking = Sin.LONG_BURN;
	private float fit = 1;
	private int left;
	private int top;

	public SinScreen() {
		super(Component.translatable("screen.projectmagus.grimoire"));
	}

	@Override
	protected void init() {
		fit = Math.min(1, (width - 2) / (WIDTH + 4F));
		left = Math.round((width / fit - WIDTH) / 2);
		top = Math.round((height / fit - HEIGHT) / 2);
	}

	private int nodeX(Sin sin) {
		return left + 10 + sin.branch.ordinal() * COLUMN + 8;
	}

	private int nodeY(Sin sin) {
		return top + 74 + sin.depth() * STEP - (sin.depth() > 0 ? 1 : 0);
	}

	private int shards() {
		return minecraft.player.getInventory().countItem(MagusItems.HELL_SHARD);
	}

	private boolean buyable(Damnation now, Sin sin) {
		return !now.owns(sin) && (sin.needs() == null || now.owns(sin.needs())) && (shards() >= sin.cost() || minecraft.player.hasInfiniteMaterials());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		graphics.pose().pushMatrix();
		graphics.pose().scale(fit, fit);
		page(graphics, (int) (mouseX / fit), (int) (mouseY / fit));
		graphics.pose().popMatrix();
	}

	private void page(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		Damnation now = Damnation.of(minecraft.player);
		float time = System.currentTimeMillis() % 1_000_000L / 1000F;
		graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF3A0C10);
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFF9A2A20);
		graphics.fillGradient(left, top, left + WIDTH, top + HEIGHT, 0xFF14080C, 0xFF2C080A);
		// The bottom of the page is on fire.
		graphics.enableScissor(left, top, left + WIDTH, top + HEIGHT);
		RandomSource random = RandomSource.create(7);
		for (int i = 0; i < 70; i++) {
			float life = (time * (0.16F + random.nextFloat() * 0.2F) + random.nextFloat()) % 1;
			int x = left + (int) (random.nextFloat() * WIDTH + 8 * Mth.sin(time * 1.3F + i));
			int y = top + HEIGHT - (int) (life * (60 + random.nextInt(110)));
			int size = random.nextInt(4) == 0 ? 2 : 1;
			graphics.fill(x, y, x + size, y + size, Draw.alpha(life < 0.3F ? 0xFFC060 : 0xFF4A20, 0.8F * (1 - life)));
		}
		for (int x = 0; x < WIDTH; x += 6) {
			int tall = (int) (9 + 5 * Mth.sin(x * 0.21F + time * 3) + 4 * Mth.sin(x * 0.53F - time * 4.1F));
			graphics.fillGradient(left + x, top + HEIGHT - tall, left + x + 6, top + HEIGHT, 0x00FF4A10, 0x90FF4A10);
		}
		graphics.disableScissor();
		graphics.text(font, title, left + 12, top + 8, 0xFFF0B090);
		GrimoireTabs.draw(graphics, font, GrimoireTabs.SINS, left + WIDTH - 10, top + 5, mouseX, mouseY);

		// How far gone, and what for.
		int corruption = now.corruption();
		graphics.text(font, Component.translatable("screen.projectmagus.sins.corruption", corruption), left + 12, top + 25, 0xFFFF8A70);
		graphics.fill(left + 12, top + 35, left + 112, top + 41, 0xFF100408);
		graphics.fillGradient(left + 12, top + 35, left + 12 + corruption, top + 41, 0xFFFF5A30, 0xFF8A0C18);
		graphics.fill(left + 12 + Math.min(100, Math.round(now.stain())), top + 34, left + 13 + Math.min(100, Math.round(now.stain())), top + 42, 0xFFFFD0B0);
		graphics.item(new ItemStack(MagusItems.HELL_SHARD), left + 12, top + 44);
		graphics.text(font, String.valueOf(shards()), left + 31, top + 49, 0xFFFFD0B0);
		Component tip = null;
		for (int i = 0; i < Pact.MOST; i++) {
			int x = left + 122 + i * 89;
			Pact pact = i < now.pacts().size() ? pact(now.pacts().get(i)) : null;
			graphics.fill(x, top + 24, x + 85, top + 58, pact == null ? 0x60100408 : Draw.alpha(pact.colour, 0.22F));
			frame(graphics, x, top + 24, 85, 34, pact == null ? 0xFF4A1A1C : 0xFF000000 | pact.colour);
			if (pact == null) {
				graphics.centeredText(font, Component.translatable("screen.projectmagus.sins.none"), x + 42, top + 37, 0xFF6A3A3C);
				continue;
			}
			graphics.centeredText(font, pact.title(), x + 42, top + 28, -1);
			int line = top + 39;
			for (FormattedCharSequence text : font.split(pact.text("price"), (int) (79 / 0.6F))) {
				if (line < top + 54) {
					small(graphics, text, x + 4, line, 0.6F, 0xFFD8A8A0);
				}
				line += 6;
			}
			if (mouseX >= x && mouseX < x + 85 && mouseY >= top + 24 && mouseY < top + 58) {
				tip = pact.text("gift");
			}
		}

		for (Sin.Branch branch : Sin.Branch.ALL) {
			int x = left + 10 + branch.ordinal() * COLUMN;
			int depth = now.depth(branch);
			graphics.text(font, branch.title(), x + 4, top + 62, 0xFF000000 | Draw.mix(branch.colour, 0xFFFFFF, 0.25F));
			for (int i = 0; i < 4; i++) {
				graphics.fill(x + 70 + i * 5, top + 64, x + 73 + i * 5, top + 69, i < depth ? 0xFF000000 | branch.colour : 0xFF3A1416);
			}
		}
		for (Sin sin : Sin.ALL) {
			int x = nodeX(sin);
			int y = nodeY(sin);
			boolean owns = now.owns(sin);
			boolean ready = buyable(now, sin);
			boolean over = at(mouseX, mouseY) == sin;
			if (sin.needs() != null) {
				graphics.fill(x + NODE / 2 - 1, y - STEP + NODE, x + NODE / 2 + 1, y, owns ? 0xFF000000 | sin.branch.colour : 0xFF4A1A1C);
			}
			if (owns || ready) {
				float beat = 0.5F + 0.5F * Mth.sin(time * 3 + sin.ordinal());
				graphics.fill(x - 2, y - 2, x + NODE + 2, y + NODE + 2, Draw.alpha(sin.branch.colour, owns ? 0.35F : 0.12F + 0.2F * beat));
			}
			graphics.fill(x, y, x + NODE, y + NODE, owns ? 0xFF4A1210 : 0xFF180A0E);
			frame(graphics, x, y, NODE, NODE, sin == looking || over ? 0xFFFFE0C0 : owns ? 0xFF000000 | sin.branch.colour : ready ? 0xFFC05040 : 0xFF4A1A1C);
			if (sin.spell != null) {
				graphics.blit(RenderPipelines.GUI_TEXTURED, sin.spell.icon(), x + 2, y + 2, 0, 0, 18, 18, 32, 32, 32, 32, owns || ready ? 0xFFFFFFFF : 0xFF6A5A60);
			} else {
				graphics.item(icons.computeIfAbsent(sin, s -> new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(s.icon)))), x + 3, y + 3);
				if (!owns && !ready) {
					graphics.fill(x + 1, y + 1, x + NODE - 1, y + NODE - 1, 0x90100408);
				}
			}
			int line = y + 2;
			for (FormattedCharSequence text : font.split(sin.title(), (int) (60 / 0.75F))) {
				small(graphics, text, x + NODE + 4, line, 0.75F, owns ? 0xFFFFE0C0 : ready ? 0xFFE0B0A0 : 0xFF8A5A58);
				line += 8;
			}
			small(graphics, (owns ? Component.translatable("screen.projectmagus.sins.owned") : Component.translatable("screen.projectmagus.sins.cost", sin.cost())).getVisualOrderText(), x + NODE + 4, line, 0.6F, owns ? 0xFF000000 | sin.branch.colour : 0xFFA06860);
		}
		int y = top + HEIGHT - 39;
		graphics.fill(left + 10, y - 3, left + WIDTH - 10, top + HEIGHT - 5, 0xC0100408);
		graphics.text(font, looking.title(), left + 15, y, 0xFF000000 | Draw.mix(looking.branch.colour, 0xFFFFFF, 0.3F));
		small(graphics, Component.translatable("screen.projectmagus.sins.branch", looking.branch.title(), looking.branch.price()).getVisualOrderText(), left + 22 + font.width(looking.title()), y + 1, 0.75F, 0xFFFF7A60);
		int line = y + 11;
		for (FormattedCharSequence text : font.split(looking.description(), (int) ((WIDTH - 32) / 0.75F))) {
			small(graphics, text, left + 15, line, 0.75F, 0xFFE8D0C8);
			line += 8;
		}
		small(graphics, Component.translatable(looking.needs() != null && !now.owns(looking.needs()) ? "screen.projectmagus.sins.needs" : now.master() ? "screen.projectmagus.sins.master" : now.scarred() ? "screen.projectmagus.sins.scarred" : "screen.projectmagus.sins.hint").getVisualOrderText(), left + 15, top + HEIGHT - 12, 0.6F, 0xFFA06860);
		if (tip != null) {
			graphics.setTooltipForNextFrame(font, font.split(tip, 170), Math.round(mouseX * fit), Math.round(mouseY * fit));
		}
	}

	private static Pact pact(String id) {
		for (Pact pact : Pact.ALL) {
			if (pact.id().equals(id)) {
				return pact;
			}
		}
		return null;
	}

	private void small(GuiGraphicsExtractor graphics, FormattedCharSequence text, int x, int y, float scale, int colour) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		graphics.text(font, text, 0, 0, colour);
		graphics.pose().popMatrix();
	}

	static void frame(GuiGraphicsExtractor graphics, int x, int y, int wide, int tall, int colour) {
		graphics.fill(x, y, x + wide, y + 1, colour);
		graphics.fill(x, y + tall - 1, x + wide, y + tall, colour);
		graphics.fill(x, y + 1, x + 1, y + tall - 1, colour);
		graphics.fill(x + wide - 1, y + 1, x + wide, y + tall - 1, colour);
	}

	private Sin at(double mx, double my) {
		for (Sin sin : Sin.ALL) {
			if (mx >= nodeX(sin) && mx < nodeX(sin) + 88 && my >= nodeY(sin) && my < nodeY(sin) + NODE) {
				return sin;
			}
		}
		return null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x() / fit;
		double my = event.y() / fit;
		GrimoireTabs clicked = GrimoireTabs.at(GrimoireTabs.SINS, left + WIDTH - 10, top + 5, mx, my);
		if (clicked != null) {
			if (clicked != GrimoireTabs.SINS) {
				clicked.open();
			}
			return true;
		}
		Sin sin = at(mx, my);
		if (sin != null) {
			// The first click reads it, and the second takes it. There is no giving these back.
			if (sin == looking && buyable(Damnation.of(minecraft.player), sin)) {
				ClientPlayNetworking.send(new MagusNetworking.Commit(sin.ordinal()));
			}
			looking = sin;
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (MagusKeys.GRIMOIRE.matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
