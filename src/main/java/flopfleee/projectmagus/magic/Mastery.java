package flopfleee.projectmagus.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusConfig;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * How far a player's magic has come. Saved with the player, kept on death, and synced to that player only.
 *
 * @param xp     progress towards the next level
 * @param level  each one is worth a point
 * @param bonus  points handed out by command
 * @param nodes  skill tree nodes they own
 * @param off    owned nodes they have switched off
 */
public record Mastery(int xp, int level, int bonus, List<String> nodes, List<String> off) {
	public static final Mastery EMPTY = new Mastery(0, 0, 0, List.of(), List.of());

	public static final Codec<Mastery> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("xp", 0).forGetter(Mastery::xp),
			Codec.INT.optionalFieldOf("level", 0).forGetter(Mastery::level),
			Codec.INT.optionalFieldOf("bonus", 0).forGetter(Mastery::bonus),
			Codec.STRING.listOf().optionalFieldOf("nodes", List.of()).forGetter(Mastery::nodes),
			Codec.STRING.listOf().optionalFieldOf("off", List.of()).forGetter(Mastery::off)
	).apply(i, Mastery::new));

	public static final AttachmentType<Mastery> TYPE = AttachmentRegistry.<Mastery>builder()
			.persistent(CODEC)
			.copyOnDeath()
			.syncWith(ByteBufCodecs.fromCodecWithRegistries(CODEC), AttachmentSyncPredicate.targetOnly())
			.buildAndRegister(ProjectMagus.id("mastery"));

	public static Mastery of(Player player) {
		return player.getAttachedOrElse(TYPE, EMPTY);
	}

	public static void set(Player player, Mastery mastery) {
		player.setAttached(TYPE, mastery);
	}

	/** Whether someone owns a node and has it switched on, along with everything it is built on. */
	public static boolean has(LivingEntity entity, MagusTree node) {
		return entity instanceof Player player && MagusConfig.get().skillTree && of(player).active(node);
	}

	/** How many of a run of nodes someone has. */
	public static int count(LivingEntity entity, MagusTree... nodes) {
		int count = 0;
		for (MagusTree node : nodes) {
			if (has(entity, node)) {
				count++;
			}
		}
		return count;
	}

	public boolean owns(MagusTree node) {
		return nodes.contains(node.id());
	}

	public boolean active(MagusTree node) {
		for (MagusTree each = node; each != null; each = each.needs) {
			if (!owns(each) || off.contains(each.id())) {
				return false;
			}
		}
		return true;
	}

	public int spent() {
		int spent = 0;
		for (MagusTree node : MagusTree.ALL) {
			if (owns(node)) {
				spent += node.cost;
			}
		}
		return spent;
	}

	public int points() {
		return level + bonus - spent();
	}

	/** Experience needed to get from this level to the next. */
	public int needed() {
		return 40 + 6 * level;
	}

	// ------------------------------------------------------------------ changing it

	public Mastery unlock(MagusTree node) {
		if (node == null || owns(node) || points() < node.cost || node.needs != null && !owns(node.needs)) {
			return this;
		}
		List<String> more = new ArrayList<>(nodes);
		more.add(node.id());
		return new Mastery(xp, level, bonus, List.copyOf(more), off);
	}

	public Mastery toggle(MagusTree node) {
		if (node == null || !owns(node)) {
			return this;
		}
		List<String> changed = new ArrayList<>(off);
		if (!changed.remove(node.id())) {
			changed.add(node.id());
		}
		return new Mastery(xp, level, bonus, nodes, List.copyOf(changed));
	}

	/** Hands every point back. */
	public Mastery refund() {
		return new Mastery(xp, level, bonus, List.of(), List.of());
	}

	public Mastery grant(int points) {
		return new Mastery(xp, level, Math.max(0, bonus + points), nodes, off);
	}

	/** Dev feature: everything at once, with the points to pay for it. */
	public Mastery everything() {
		Mastery full = new Mastery(xp, level, bonus, MagusTree.ALL.stream().map(MagusTree::id).toList(), List.of());
		return full.points() < 0 ? full.grant(-full.points()) : full;
	}

	/** Practice pays. Called for hits, parries and kills made with magic. */
	public static void earn(LivingEntity entity, float amount) {
		if (!(entity instanceof ServerPlayer player) || amount <= 0 || !Spellbook.of(player).awakened()) {
			return;
		}
		CasterState state = SpellEngine.state(player);
		if (state.practising) {
			return; // a dummy teaches you nothing you can spend
		}
		// Small hits add up instead of being rounded away.
		state.unbankedXp += amount * MagusConfig.get().experienceMultiplier;
		int gained = (int) state.unbankedXp;
		if (gained <= 0) {
			return;
		}
		state.unbankedXp -= gained;
		Mastery now = of(player);
		int xp = now.xp + gained;
		int level = now.level;
		while (xp >= 40 + 6 * level) {
			xp -= 40 + 6 * level;
			level++;
		}
		Mastery next = new Mastery(xp, level, now.bonus, now.nodes, now.off);
		set(player, next);
		if (level > now.level) {
			MagusSounds.play(player.level(), player.position(), MagusSounds.LEARN, 0.7F, 1.3F);
			player.sendOverlayMessage(Component.translatable("hud.projectmagus.level_up", level, next.points()));
		}
	}

	public static void init() {
	}
}
