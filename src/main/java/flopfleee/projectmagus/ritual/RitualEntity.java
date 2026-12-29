package flopfleee.projectmagus.ritual;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.MagicEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.item.VesselItem;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Mastery;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The imbuing ritual. The circle draws itself, the four offerings are taken one by one, and the spell is forced into its
 * vessel. It doesn't want to go: three times it lashes out at whoever is leading, and someone has to turn it aside.
 *
 * <p>Like every other spell it is never saved. If the server stops half way, whatever is still on the stones is kept.
 */
public class RitualEntity extends MagicEntity {
	private static final EntityDataAccessor<Integer> SPELL = SynchedEntityData.defineId(RitualEntity.class, EntityDataSerializers.INT);

	public static final int RUNNING = 0;
	public static final int DONE = 1;
	public static final int BROKEN = 2;

	/** How far the pedestals stand from the altar. */
	public static final int REACH = 3;
	public static final double CIRCLE = 5.2;
	/** The leader has to stay inside this. */
	public static final double LEASH = 9;
	public static final int[] TAKEN = {60, 100, 140, 180};
	public static final int[] LASHES = {110, 170, 235};
	/** Warning before each lash lands. */
	public static final int LASH_TELL = 24;
	public static final int BINDING = 260;
	public static final int LENGTH = 340;
	private static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

	private BlockPos altar = BlockPos.ZERO;

	public RitualEntity(EntityType<? extends RitualEntity> type, Level level) {
		super(type, level);
	}

	private RitualEntity(ServerLevel level, ServerPlayer leader, BlockPos altar, Spell spell) {
		this(MagusEntities.RITUAL, level);
		this.altar = altar;
		setup(leader, null, Vec3.atBottomCenterOf(altar), 0);
		this.entityData.set(SPELL, spell.ordinal());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(SPELL, 0);
	}

	public Spell spell() {
		return Spell.byIndex(this.entityData.get(SPELL));
	}

	/** Where the nth pedestal stands. */
	public static BlockPos pedestal(BlockPos altar, int index) {
		return altar.relative(SIDES.get(index), REACH);
	}

	/** Whether a ritual is using this altar or pedestal. */
	static boolean running(Level level, BlockPos pos) {
		return !level.getEntitiesOfClass(RitualEntity.class, new AABB(pos).inflate(REACH + 1), e -> e.stage() == RUNNING).isEmpty();
	}

	// ------------------------------------------------------------------ starting

	static void attempt(ServerPlayer leader, BlockPos altar, PlinthBlockEntity plinth) {
		Component problem = problem(leader, altar, plinth);
		if (problem != null) {
			leader.sendOverlayMessage(problem);
			return;
		}
		ServerLevel level = leader.level();
		Spell spell = ((VesselItem) plinth.item().getItem()).spell;
		level.addFreshEntity(new RitualEntity(level, leader, altar, spell));
		MagusSounds.play(level, Vec3.atCenterOf(altar), MagusSounds.RITUAL_CHANT, 2.5F, 1);
		MagusNetworking.animate(leader, "ritual");
		for (ServerPlayer near : level.players()) {
			if (near.distanceToSqr(leader) < 48 * 48) {
				near.sendOverlayMessage(Component.translatable("message.projectmagus.ritual.begin", spell.title().copy().withColor(spell.colour)));
			}
		}
	}

	/** Why it can't start, or null if it can. */
	private static Component problem(ServerPlayer leader, BlockPos altar, PlinthBlockEntity plinth) {
		ServerLevel level = leader.level();
		if (!Spellbook.of(leader).awakened()) {
			return Component.translatable("message.projectmagus.need_grimoire").withStyle(ChatFormatting.RED);
		}
		if (running(level, altar)) {
			return Component.translatable("message.projectmagus.ritual.running").withStyle(ChatFormatting.RED);
		}
		boolean missing = false;
		List<Item> wanted = new ArrayList<>(plinth.item().getItem() instanceof VesselItem vessel ? Offerings.of(vessel.spell) : List.of());
		for (int i = 0; i < 4; i++) {
			BlockPos at = pedestal(altar, i);
			if (level.getBlockState(at).getBlock() == MagusBlocks.PEDESTAL && level.getBlockEntity(at) instanceof PlinthBlockEntity stone) {
				wanted.remove(stone.item().getItem());
			} else {
				missing = true; // show them where it goes
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 24, 0.2, 0.3, 0.2, 0.005);
			}
		}
		if (missing) {
			return Component.translatable("message.projectmagus.ritual.pedestals", REACH - 1).withStyle(ChatFormatting.LIGHT_PURPLE);
		}
		if (!(plinth.item().getItem() instanceof VesselItem)) {
			return Component.translatable("message.projectmagus.ritual.vessel").withStyle(ChatFormatting.LIGHT_PURPLE);
		}
		if (!wanted.isEmpty()) {
			MutableComponent list = Component.empty();
			for (int i = 0; i < wanted.size(); i++) {
				list.append(i == 0 ? "" : ", ").append(new ItemStack(wanted.get(i)).getHoverName());
			}
			return Component.translatable("message.projectmagus.ritual.offerings", list).withStyle(ChatFormatting.LIGHT_PURPLE);
		}
		return null;
	}

	// ------------------------------------------------------------------ the ritual itself

	private PlinthBlockEntity stone(ServerLevel level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof PlinthBlockEntity plinth ? plinth : null;
	}

	private boolean standing(ServerLevel level) {
		if (!(stone(level, this.altar) instanceof PlinthBlockEntity plinth) || !(plinth.item().getItem() instanceof VesselItem)) {
			return false;
		}
		for (int i = 0; i < 4; i++) {
			PlinthBlockEntity stone = stone(level, pedestal(this.altar, i));
			// An offering has to stay put until it is taken.
			if (stone == null || this.tickCount < TAKEN[i] && !Offerings.of(spell()).contains(stone.item().getItem())) {
				return false;
			}
		}
		return true;
	}

	@Override
	protected void serverTick(ServerLevel level) {
		if (stage() != RUNNING) {
			if (this.stageTick > 40) {
				discard();
			}
			return;
		}
		LivingEntity leader = getOwner();
		if (leader == null || !leader.isAlive() || leader.level() != level || leader.position().distanceTo(position()) > LEASH || !standing(level)) {
			shatter(level);
			return;
		}
		int t = this.tickCount;
		Vec3 heart = position().add(0, 1.5, 0);
		for (int i = 0; i < 4; i++) {
			if (t == TAKEN[i]) {
				BlockPos at = pedestal(this.altar, i);
				stone(level, at).put(ItemStack.EMPTY);
				MagusSounds.play(level, Vec3.atCenterOf(at), MagusSounds.RITUAL_OFFERING, 2, 0.8F + i * 0.13F);
				MagusNetworking.effect(level, FxKind.RITUAL, this, Vec3.atCenterOf(at).add(0, 0.8, 0), heart.subtract(Vec3.atCenterOf(at).add(0, 0.8, 0)), i);
			}
		}
		for (int lash : LASHES) {
			if (t == lash) {
				MagusSounds.play(level, heart, MagusSounds.RITUAL_WARNING, 1.8F, 1);
				MagusNetworking.effect(level, FxKind.RITUAL, this, heart, Vec3.ZERO, 12);
			} else if (t == lash + LASH_TELL) {
				lash(level, leader, heart);
			}
		}
		if (stage() != RUNNING) {
			return;
		}
		if (t > BINDING) {
			CasterState state = SpellEngine.state(leader);
			state.mana = Math.min(state.mana, state.maxMana * (LENGTH - t) / (LENGTH - BINDING)); // it takes everything you have
			state.dirty = true;
		}
		if (t == BINDING) {
			MagusSounds.play(level, heart, MagusSounds.RITUAL_BINDING, 3, 1);
			MagusNetworking.animate(leader, "ritual_bind");
		}
		if (t >= LENGTH) {
			complete(level, leader);
		}
	}

	private void lash(ServerLevel level, LivingEntity leader, Vec3 heart) {
		Vec3 to = leader.getBoundingBox().getCenter().subtract(heart);
		boolean turned = Wards.isParrying(leader, heart) || Wards.wallBetween(level, heart, heart.add(to), null) != null;
		MagusNetworking.effect(level, FxKind.RITUAL, leader, heart, to, turned ? 11 : 10);
		if (turned) {
			if (Wards.isParrying(leader, heart)) {
				Wards.parried(leader, leader.getEyePosition());
			}
			return;
		}
		if (SpellEngine.strike(null, leader, this, "backlash", 5, to.multiply(1, 0, 1).normalize().scale(0.5).add(0, 0.25, 0))) {
			setPower(power() + 1);
			MagusSounds.play(level, leader.position(), MagusSounds.of(Spell.THORN_CIRCLE, true), 1.4F, 0.7F);
			if (power() >= LASHES.length) {
				shatter(level); // it never once met any resistance
			}
		}
	}

	private void complete(ServerLevel level, LivingEntity leader) {
		setStage(DONE);
		stone(level, this.altar).put(new ItemStack(MagusItems.RELICS.get(spell())));
		MagusSounds.play(level, position(), MagusSounds.RITUAL_DONE, 4, 1);
		MagusNetworking.effect(level, FxKind.RITUAL, this, position().add(0, 1.5, 0), Vec3.ZERO, 20);
		MagusNetworking.animate(leader, "victory");
		Mastery.earn(leader, 60);
		if (leader instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.ritual.done", new ItemStack(MagusItems.RELICS.get(spell())).getHoverName().copy().withColor(spell().colour)));
		}
	}

	/** Gone wrong. The vessel survives; anything already taken doesn't. */
	private void shatter(ServerLevel level) {
		setStage(BROKEN);
		Vec3 heart = position().add(0, 1.2, 0);
		MagusSounds.play(level, heart, MagusSounds.RITUAL_FAIL, 3, 1);
		MagusNetworking.effect(level, FxKind.RITUAL, this, heart, Vec3.ZERO, 30);
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(heart, heart).inflate(CIRCLE, 3, CIRCLE))) {
			Vec3 away = near.position().subtract(position()).multiply(1, 0, 1);
			if (SpellEngine.strike(null, near, this, "backlash", 4, away.normalize().scale(0.8).add(0, 0.4, 0))) {
				SpellEngine.stagger(near, 16);
			}
		}
		if (getOwner() instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.ritual.fail").withStyle(ChatFormatting.RED));
		}
	}

	@Override
	public void purge() {
		// Far too heavy for a flash of light.
	}
}
