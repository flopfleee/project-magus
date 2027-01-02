package flopfleee.projectmagus.hour;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.gear.Gear;
import flopfleee.projectmagus.item.LoreItem;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Titan;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** His. Turn it over, and everything near you waits, for as long as the sand lasts. Whatever you do to it meanwhile, it finds out afterwards. */
public class HourglassItem extends LoreItem {
	public static final int WAIT = 20 * 50, LASTS = 60, REACH = 10;

	private record Held(ServerPlayer by, LivingEntity who, int until) {
	}

	private static final List<Held> HELD = new ArrayList<>();

	public HourglassItem(Properties properties) {
		super(properties);
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> HELD.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Held held : List.copyOf(HELD)) {
				if (held.by.tickCount >= held.until || held.by.isRemoved() || !held.who.isAlive() || held.who.level() != held.by.level()) {
					HELD.remove(held);
				} else {
					SpellEngine.freeze(held.who, held.by);
				}
			}
		});
	}

	/** Holds everything round somebody. People get a quarter of it, and things that are too big to hold get a third. */
	public static void stop(ServerPlayer by, double reach, int ticks) {
		MagusNetworking.effect(by.level(), FxKind.HOUR, by, by.position(), new Vec3(reach, ticks, 0), 8);
		MagusSounds.play(by.level(), by.position(), MagusSounds.HOUR_STOP, 2, 1);
		for (LivingEntity near : by.level().getEntitiesOfClass(LivingEntity.class, new AABB(by.position(), by.position()).inflate(reach), e -> e != by && e.isAlive() && SpellEngine.canHarm(by, e) && e.distanceTo(by) < reach)) {
			HELD.add(new Held(by, near, by.tickCount + (Gear.person(near) ? ticks / 4 : near instanceof Titan ? ticks / 3 : ticks)));
		}
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (user instanceof ServerPlayer player) {
			if (SpellEngine.state(player).inArena || player.getCooldowns().isOnCooldown(player.getItemInHand(hand))) {
				return InteractionResult.FAIL;
			}
			stop(player, REACH, LASTS);
			player.getCooldowns().addCooldown(player.getItemInHand(hand), WAIT);
		}
		return InteractionResult.SUCCESS;
	}
}
