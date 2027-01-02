package flopfleee.projectmagus.item;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.DartEntity;
import flopfleee.projectmagus.gear.Knacks;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The weapons. What each one does goes through the same sums as gear does, so there is a quarter of it against people. */
public class ArmItem extends Item {
	/** What somebody has been doing with theirs. */
	private static final class Hands {
		int hits, last = -1000, swung = -1000;
	}

	private record Echo(ServerPlayer by, LivingEntity victim, int when, float amount) {
	}

	private record Mark(UUID by, int count, long until) {
	}

	/** Comes down a moment after it was let go of. */
	private record Slam(ServerPlayer by, int when) {
	}

	private static final Map<UUID, Hands> HANDS = new HashMap<>();
	private static final Map<UUID, Mark> MARKS = new HashMap<>();
	private static final List<Echo> ECHOES = new ArrayList<>();
	private static final List<Slam> SLAMS = new ArrayList<>();
	public static final double LINE = 14, QUAKE = 5;
	/** How long the Hour Hand has to have been still for, to hit as hard as it can. */
	public static final int HOUR = 80;
	public final Arm arm;

	public ArmItem(Arm arm, Properties properties) {
		super(properties);
		this.arm = arm;
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			HANDS.clear();
			MARKS.clear();
			ECHOES.clear();
			SLAMS.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Echo echo : List.copyOf(ECHOES)) {
				if (echo.by.tickCount >= echo.when || echo.by.isRemoved()) {
					ECHOES.remove(echo);
					if (echo.victim.isAlive() && echo.by.isAlive() && echo.victim.level() == echo.by.level()) {
						MagusNetworking.effect(echo.by.level(), FxKind.HOUR, echo.by, echo.victim.getBoundingBox().getCenter(), Vec3.ZERO, 2);
						MagusSounds.play(echo.by.level(), echo.victim.position(), MagusSounds.CLOCK_TICK, 1, 1.2F);
						Knacks.dent(echo.by, echo.victim, "echoed", echo.amount, Vec3.ZERO);
					}
				}
			}
			for (Slam slam : List.copyOf(SLAMS)) {
				if (slam.by.tickCount >= slam.when || slam.by.isRemoved()) {
					SLAMS.remove(slam);
					if (slam.by.isAlive()) {
						quake(slam.by);
					}
				}
			}
		});
	}

	/** The same again, in a second. */
	public static void again(ServerPlayer by, LivingEntity victim, float amount) {
		ECHOES.add(new Echo(by, victim, by.tickCount + 20, amount));
	}

	private static Hands hands(LivingEntity who) {
		return HANDS.computeIfAbsent(who.getUUID(), id -> new Hands());
	}

	@Override
	public float getAttackDamageBonus(net.minecraft.world.entity.Entity victim, float damage, net.minecraft.world.damagesource.DamageSource source) {
		if (arm == Arm.HOUR_HAND && source.getEntity() instanceof ServerPlayer player) {
			float held = Mth.clamp((player.tickCount - hands(player).swung) / (float) HOUR, 0, 1);
			return damage * held * (victim instanceof Player ? 0.25F : 1);
		}
		return 0;
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity victim, LivingEntity attacker) {
		if (!(attacker instanceof ServerPlayer player)) {
			return;
		}
		ServerLevel level = player.level();
		Hands hands = hands(player);
		int now = player.tickCount;
		hands.hits = now - hands.last < 80 && now >= hands.last ? hands.hits + 1 : 1;
		hands.last = now;
		hands.swung = now;
		switch (arm) {
			case SWORDSTICK -> {
				if (hands.hits % 3 == 0) {
					Vec3 way = victim.position().subtract(player.position()).multiply(1, 0, 1).normalize();
					MagusNetworking.effect(level, FxKind.CROSSING, player, player.position().add(0, 1, 0), way.scale(5), 13);
					MagusSounds.play(level, player.position(), MagusSounds.QUILL_HIT, 1.2F, 1.4F);
					for (LivingEntity near : line(player, player.position(), way, 5)) {
						Knacks.dent(player, near, "swordstick", near == victim ? 6 : 5, Vec3.ZERO);
					}
					Vec3 to = player.position().add(way.scale(3.4));
					if (level.noCollision(player, player.getBoundingBox().move(to.subtract(player.position())))) {
						SpellEngine.impulse(player, way.scale(1.1).add(0, 0.1, 0));
					}
				}
			}
			case BAILIFFS_STAMP -> {
				Mark mark = MARKS.get(victim.getUUID());
				int count = mark != null && mark.by.equals(player.getUUID()) && mark.until > level.getGameTime() ? mark.count + 1 : 1;
				MagusNetworking.effect(level, FxKind.CROSSING, victim, victim.getBoundingBox().getCenter(), new Vec3(count, 0, 0), 14);
				if (count < 3) {
					MARKS.put(victim.getUUID(), new Mark(player.getUUID(), count, level.getGameTime() + 200));
					MagusSounds.play(level, victim.position(), MagusSounds.SEAL_SLAM, 0.8F, 1.5F);
				} else {
					MARKS.remove(victim.getUUID());
					MagusSounds.play(level, victim.position(), MagusSounds.SEAL_SLAM, 1.5F, 0.9F);
					for (LivingEntity near : Knacks.round(player, victim.position(), 3)) {
						Knacks.dent(player, near, "stamped", near == victim ? 12 : 6, new Vec3(0, 0.3, 0));
					}
				}
			}
			case MINUTE_HAND -> ECHOES.add(new Echo(player, victim, now + 20, 5));
			default -> {
			}
		}
		stack.hurtAndBreak(1, attacker, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
	}

	private static List<LivingEntity> line(LivingEntity by, Vec3 from, Vec3 way, double far) {
		List<LivingEntity> all = new ArrayList<>();
		for (LivingEntity near : by.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, from.add(way.scale(far))).inflate(1.2, 1.6, 1.2), e -> e != by && e.isAlive() && SpellEngine.canHarm(by, e))) {
			Vec3 off = near.getBoundingBox().getCenter().subtract(from);
			double along = off.dot(way);
			if (along > 0 && along < far + 0.5 && off.subtract(way.scale(along)).multiply(1, 0.4, 1).length() < 0.9 + near.getBbWidth() / 2) {
				all.add(near);
			}
		}
		return all;
	}

	private static void quake(ServerPlayer player) {
		ServerLevel level = player.level();
		MagusNetworking.effect(level, FxKind.HOUR, player, player.position(), new Vec3(QUAKE, 0, 0), 3);
		MagusSounds.play(level, player.position(), MagusSounds.FIRST_SLAM, 1.5F, 1.1F);
		for (LivingEntity near : Knacks.round(player, player.position(), QUAKE)) {
			Knacks.dent(player, near, "palace_maul", 15, near.position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(0.6).add(0, 0.5, 0));
		}
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (arm != Arm.MARKED_DECK && arm != Arm.AZBERITHS_QUILL && arm != Arm.PALACE_MAUL || hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (!(user instanceof ServerPlayer player)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack stack = player.getItemInHand(hand);
		ServerLevel server = player.level();
		Vec3 eye = player.getEyePosition().add(0, -0.25, 0), look = player.getLookAngle();
		switch (arm) {
			case MARKED_DECK -> {
				for (int i = -1; i <= 1; i++) {
					server.addFreshEntity(new DartEntity(server, player, DartEntity.Look.CARD, eye, look.yRot(i * 0.16F), 1.1, 6, 1));
				}
				MagusSounds.play(server, eye, MagusSounds.CARD_FLIP, 1.2F, 0.9F);
				player.getCooldowns().addCooldown(stack, 34);
			}
			case AZBERITHS_QUILL -> {
				Vec3 way = look.multiply(1, 0.35, 1).normalize();
				MagusNetworking.effect(server, FxKind.CROSSING, player, eye, way.scale(LINE), 15);
				MagusSounds.play(server, eye, MagusSounds.QUILL_SCRATCH, 1.5F, 1.1F);
				for (LivingEntity near : line(player, eye, way, LINE)) {
					Knacks.dent(player, near, "underlined", 11, Vec3.ZERO);
				}
				player.getCooldowns().addCooldown(stack, 70);
			}
			default -> {
				SLAMS.add(new Slam(player, player.tickCount + 11));
				MagusSounds.play(server, eye, MagusSounds.STRIKE_HEAVY, 1, 0.6F);
				player.getCooldowns().addCooldown(stack, 90);
				SpellEngine.impulse(player, look.multiply(0.35, 0, 0.35).add(0, 0.42, 0));
			}
		}
		stack.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Lore.add(lines, Component.translatable("arm.projectmagus." + arm.id()), ChatFormatting.LIGHT_PURPLE);
		lines.accept(Component.translatable("item.projectmagus.made.people").withStyle(ChatFormatting.DARK_GRAY));
	}
}
