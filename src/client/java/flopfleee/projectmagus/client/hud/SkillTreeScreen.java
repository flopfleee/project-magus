package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.magic.MagusTree;
import flopfleee.projectmagus.magic.Mastery;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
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
import org.joml.Matrix3x2fStack;

/**
 * The skill tree: eight spokes round a turning sigil. Drag to move, scroll to zoom, click to unlock, right-click to
 * switch something you own off and on. The server checks every purchase.
 */
public class SkillTreeScreen extends Screen {
	private static final int MARGIN = 10;
	private static final int HEADER = 24;
	private static final float UNIT = 46;
	private static final int NODE = 11;
	/** One colour a spoke. */
	private static final int[] SPOKES = {0x6FA8FF, 0x8CF0E0, 0xD8E4FF, 0xFFC46B, 0xFF7A5A, 0xE0506A, 0x8FD07A, 0xB08CFF};
	private static final Identifier SIGIL = ProjectMagus.id("textures/fx/mandala_mirror.png");
	private static final Identifier CLOCK = ProjectMagus.id("textures/fx/mandala_soul.png");
	private static final Identifier GLOW = ProjectMagus.id("textures/fx/glow.png");

	private enum Status {
		ON, OFF, READY, POOR, LOCKED
	}

	private record Star(float x, float y, float twinkle, int size) {
	}

	private final Map<MagusTree, ItemStack> icons = new EnumMap<>(MagusTree.class);
	private final List<Star> stars = new ArrayList<>();
	private float panX;
	private float panY;
	private float zoom = 1;

	public SkillTreeScreen() {
		super(Component.translatable("screen.projectmagus.tab.skills"));
		RandomSource random = RandomSource.create(4);
		for (int i = 0; i < 130; i++) {
			stars.add(new Star(random.nextFloat(), random.nextFloat(), random.nextFloat() * 6.28F, random.nextInt(9) == 0 ? 2 : 1));
		}
	}

	@Override
	protected void init() {
		// Fit the whole tree in to begin with.
		zoom = Math.min(1.35F, (height - MARGIN * 2 - HEADER - 22) / (UNIT * 6 + NODE * 2 + 8));
	}

	private float originX() {
		return width / 2F + panX;
	}

	private float originY() {
		return (MARGIN + HEADER + height - MARGIN - 12) / 2F + panY;
	}

	private static float nodeX(MagusTree node) {
		return (float) node.x() * UNIT;
	}

	private static float nodeY(MagusTree node) {
		return (float) node.y() * UNIT;
	}

	private static Status status(Mastery mastery, MagusTree node) {
		if (mastery.owns(node)) {
			return mastery.active(node) ? Status.ON : Status.OFF;
		}
		if (node.needs != null && !mastery.owns(node.needs)) {
			return Status.LOCKED;
		}
		return mastery.points() >= node.cost ? Status.READY : Status.POOR;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		Mastery mastery = Mastery.of(minecraft.player);
		float time = System.currentTimeMillis() % 1_000_000L / 1000F;
		int right = width - MARGIN;
		int bottom = height - MARGIN;
		graphics.fill(MARGIN - 2, MARGIN - 2, right + 2, bottom + 2, 0xFF6B4A23);
		graphics.fill(MARGIN - 1, MARGIN - 1, right + 1, bottom + 1, 0xFFC79A4B);
		graphics.fillGradient(MARGIN, MARGIN, right, bottom, 0xFF150F26, 0xFF08060F);

		graphics.enableScissor(MARGIN, MARGIN + HEADER, right, bottom);
		for (Star star : stars) {
			int x = MARGIN + (int) (star.x * (right - MARGIN) + panX * 0.2F);
			int y = MARGIN + (int) (star.y * (bottom - MARGIN) + panY * 0.2F);
			graphics.fill(x, y, x + star.size, y + star.size, Draw.alpha(0xD8C8FF, 0.25F + 0.25F * Mth.sin(time * 1.4F + star.twinkle)));
		}
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(originX(), originY());
		pose.scale(zoom);
		sigil(graphics, SIGIL, 168, time * 0.05F, Draw.alpha(0x7A5CC8, 0.22F));
		sigil(graphics, CLOCK, 92, -time * 0.09F, Draw.alpha(0xB08CFF, 0.25F));
		for (MagusTree node : MagusTree.ALL) {
			link(graphics, mastery, node, time);
		}
		sigil(graphics, GLOW, 34, 0, Draw.alpha(0xB08CFF, 0.6F + 0.15F * Mth.sin(time * 2)));
		sigil(graphics, SIGIL, 21, time * 0.4F, 0xFFF0E4FF);
		MagusTree hovered = nodeAt(mouseX, mouseY);
		for (MagusTree node : MagusTree.ALL) {
			node(graphics, mastery, node, node == hovered, time);
		}
		pose.popMatrix();
		graphics.disableScissor();

		graphics.fill(MARGIN, MARGIN, right, MARGIN + HEADER - 1, 0xF0191227);
		graphics.fill(MARGIN, MARGIN + HEADER - 1, right, MARGIN + HEADER, 0xFF6B4A23);
		graphics.text(font, Component.translatable("screen.projectmagus.level", mastery.level()), MARGIN + 8, MARGIN + 5, 0xFFF0D59A);
		graphics.fill(MARGIN + 8, MARGIN + 16, MARGIN + 78, MARGIN + 18, 0xFF2A2140);
		graphics.fill(MARGIN + 8, MARGIN + 16, MARGIN + 8 + 70 * mastery.xp() / mastery.needed(), MARGIN + 18, 0xFFB08CFF);
		graphics.text(font, points(mastery.points()), MARGIN + 88, MARGIN + 8, mastery.points() > 0 ? 0xFF7FE0B0 : 0xFF9C8FB8);
		GrimoireTabs.draw(graphics, font, GrimoireTabs.SKILLS, right - 6, MARGIN + 5, mouseX, mouseY);
		List<FormattedCharSequence> help = font.split(Component.translatable("screen.projectmagus.skill.help"), 130);
		for (int i = 0; i < help.size(); i++) {
			graphics.text(font, help.get(i), MARGIN + 8, bottom - 5 - (help.size() - i) * 10, 0xFF7A6E98);
		}
		if (hovered != null) {
			tooltip(graphics, mastery, hovered, mouseX, mouseY);
		}
	}

	private static Component points(int count) {
		return count == 1 ? Component.translatable("screen.projectmagus.cost.one") : Component.translatable("screen.projectmagus.cost.many", count);
	}

	private void sigil(GuiGraphicsExtractor graphics, Identifier texture, int radius, float turn, int colour) {
		graphics.pose().pushMatrix();
		graphics.pose().rotate(turn);
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, -radius, -radius, 0, 0, radius * 2, radius * 2, radius * 2, radius * 2, colour);
		graphics.pose().popMatrix();
	}

	private void link(GuiGraphicsExtractor graphics, Mastery mastery, MagusTree node, float time) {
		float x = nodeX(node);
		float y = nodeY(node);
		float fromX = node.needs == null ? 0 : nodeX(node.needs);
		float fromY = node.needs == null ? 0 : nodeY(node.needs);
		int colour = SPOKES[node.spoke];
		boolean on = mastery.active(node);
		boolean reachable = node.needs == null || mastery.owns(node.needs);
		line(graphics, fromX, fromY, x, y, on ? 3 : 1, on ? Draw.alpha(colour, 0.45F) : reachable ? 0xFF5A4A7A : 0xFF2A2140);
		if (on) {
			line(graphics, fromX, fromY, x, y, 1, 0xFF000000 | colour);
			// Mana running out along the spoke.
			float t = (time * 0.7F + node.spoke * 0.13F + node.ring * 0.33F) % 1;
			graphics.pose().pushMatrix();
			graphics.pose().translate(Mth.lerp(t, fromX, x), Mth.lerp(t, fromY, y));
			sigil(graphics, GLOW, 5, 0, 0xFFFFFFFF);
			graphics.pose().popMatrix();
		}
	}

	private static void line(GuiGraphicsExtractor graphics, float x1, float y1, float x2, float y2, int thick, int colour) {
		float dx = x2 - x1;
		float dy = y2 - y1;
		graphics.pose().pushMatrix();
		graphics.pose().translate(x1, y1);
		graphics.pose().rotate((float) Math.atan2(dy, dx));
		graphics.pose().translate(0, -thick / 2F);
		graphics.fill(0, 0, Math.round(Mth.sqrt(dx * dx + dy * dy)), thick, colour);
		graphics.pose().popMatrix();
	}

	private void node(GuiGraphicsExtractor graphics, Mastery mastery, MagusTree node, boolean hovered, float time) {
		Status status = status(mastery, node);
		int colour = 0xFF000000 | SPOKES[node.spoke];
		float pulse = 0.5F + 0.5F * Mth.sin(time * 4);
		graphics.pose().pushMatrix();
		graphics.pose().translate(nodeX(node), nodeY(node));
		if (status == Status.ON || status == Status.READY) {
			sigil(graphics, GLOW, NODE + 11, 0, Draw.alpha(colour, status == Status.ON ? 0.5F : 0.15F + 0.35F * pulse));
		}
		int rim = switch (status) {
			case ON -> colour;
			case READY -> Draw.mix(0x6A5A8C, 0xFFFFFF, pulse) | 0xFF000000;
			case OFF -> 0xFF6A6478;
			case POOR -> 0xFF7A3A46;
			case LOCKED -> 0xFF2F2742;
		};
		round(graphics, NODE + 1, hovered ? 0xFFFFFFFF : rim);
		round(graphics, NODE, status == Status.ON ? 0xFF2C2145 : 0xFF140F22);
		graphics.item(icons.computeIfAbsent(node, n -> new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(n.icon)))), -8, -8);
		if (status == Status.LOCKED || status == Status.OFF || status == Status.POOR) {
			round(graphics, NODE, status == Status.POOR ? 0x60100A18 : 0xA8100A18);
		}
		graphics.pose().popMatrix();
	}

	private static void round(GuiGraphicsExtractor graphics, int radius, int colour) {
		for (int dy = -radius; dy <= radius; dy++) {
			int dx = (int) Math.sqrt(radius * radius + radius - dy * dy);
			graphics.fill(-dx, dy, dx + 1, dy + 1, colour);
		}
	}

	private void tooltip(GuiGraphicsExtractor graphics, Mastery mastery, MagusTree node, int mouseX, int mouseY) {
		Component action = switch (status(mastery, node)) {
			case ON -> Component.translatable("screen.projectmagus.skill.on");
			case OFF -> Component.translatable("screen.projectmagus.skill.off");
			case READY -> Component.translatable("screen.projectmagus.skill.buy", points(node.cost));
			case POOR -> Component.translatable("screen.projectmagus.skill.poor", points(node.cost));
			case LOCKED -> Component.translatable("screen.projectmagus.skill.locked", node.needs.title());
		};
		List<FormattedCharSequence> lines = new ArrayList<>();
		lines.add(node.title().copy().withColor(SPOKES[node.spoke]).getVisualOrderText());
		lines.addAll(font.split(node.description(), 180));
		lines.addAll(font.split(action.copy().withColor(status(mastery, node) == Status.READY ? 0x7FE0B0 : 0x9C8FB8), 180));
		graphics.setTooltipForNextFrame(font, lines, mouseX, mouseY);
	}

	private MagusTree nodeAt(double mouseX, double mouseY) {
		if (mouseY < MARGIN + HEADER || mouseY > height - MARGIN) {
			return null;
		}
		double x = (mouseX - originX()) / zoom;
		double y = (mouseY - originY()) / zoom;
		for (MagusTree node : MagusTree.ALL) {
			if (Math.hypot(x - nodeX(node), y - nodeY(node)) <= NODE + 2) {
				return node;
			}
		}
		return null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		GrimoireTabs clicked = GrimoireTabs.at(GrimoireTabs.SKILLS, width - MARGIN - 6, MARGIN + 5, event.x(), event.y());
		if (clicked != null) {
			if (clicked != GrimoireTabs.SKILLS) {
				clicked.open();
			}
			return true;
		}
		MagusTree node = nodeAt(event.x(), event.y());
		if (node != null) {
			boolean owned = Mastery.of(minecraft.player).owns(node);
			if (owned == (event.button() == 1)) {
				ClientPlayNetworking.send(new MagusNetworking.Study(node.ordinal(), owned));
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		panX = Mth.clamp(panX + (float) dx, -UNIT * 4 * zoom, UNIT * 4 * zoom);
		panY = Mth.clamp(panY + (float) dy, -UNIT * 4 * zoom, UNIT * 4 * zoom);
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		zoom = Mth.clamp(zoom * (float) Math.pow(1.12, scrollY), 0.5F, 2.5F);
		return true;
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
