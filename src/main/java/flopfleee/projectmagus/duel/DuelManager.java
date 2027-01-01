package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Ringcraft;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Strikes;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.InteractionResult;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/** Runs scripted duels and sparring partners. */
public final class DuelManager {
	/** Anything here ticks until it returns false. */
	interface Bout {
		boolean tick();

		void finish();

		boolean involves(LivingEntity entity);

		default boolean watchedBy(ServerPlayer player) {
			return false;
		}

		default void onCast(CasterState state) {
		}

		default void onStrike(CasterState state, Strikes.Kind kind) {
		}
	}

	private static final List<Bout> BOUTS = new ArrayList<>();

	private DuelManager() {
	}

	public static void init() {
		ServerTickEvents.START_SERVER_TICK.register(server -> {
			for (Bout bout : new ArrayList<>(BOUTS)) {
				if (!bout.tick()) {
					bout.finish();
					BOUTS.remove(bout);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> stopAll());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Stage.forgetAll());
		ReturnTicket.init();
		Stage.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Bout bout : BOUTS) {
				if (bout instanceof Match2D match) {
					match.keepToTheLine();
				}
			}
			// Anyone whose match ended without them (a crash, a lost connection) goes home as soon as they are back.
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				if (ReturnTicket.has(player) && player.isAlive() && match(player) == null && player.connection.hasClientLoaded()) {
					ReturnTicket.redeem(player);
				}
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			Match2D match = match(entity);
			return match == null || match.allowDamage(entity, source);
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			Match2D match = match(entity);
			if (match != null) {
				match.onDeath(entity);
			}
			return match == null;
		});
		UseItemCallback.EVENT.register((player, level, hand) -> player instanceof ServerPlayer fighter && match(fighter) != null ? InteractionResult.FAIL : InteractionResult.PASS);
		Ringcraft.caller = (who, what) -> {
			Match2D match = match(who);
			if (match != null) {
				match.call(who, what);
			}
		};
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> player instanceof ServerPlayer fighter && match(fighter) != null ? InteractionResult.FAIL : InteractionResult.PASS);
		Strikes.listener = (state, kind) -> {
			for (Bout bout : new ArrayList<>(BOUTS)) {
				bout.onStrike(state, kind);
			}
		};
		SpellEngine.castListener = state -> {
			for (Bout bout : new ArrayList<>(BOUTS)) {
				bout.onCast(state);
			}
		};
	}

	/** The 2D match someone is fighting in or watching, or null. */
	public static Match2D match(LivingEntity entity) {
		for (Bout bout : BOUTS) {
			if (bout instanceof Match2D match && (match.involves(entity) || entity instanceof ServerPlayer player && match.watchedBy(player))) {
				return match;
			}
		}
		return null;
	}

	/** Picks up and throws whatever is in reach on a 2D stage, or springs off the wall. */
	public static boolean useStage(LivingEntity who) {
		Match2D match = match(who);
		return match != null && match.useStage(who);
	}

	/** For tests. */
	public static void turn(LivingEntity entity, LivingEntity towards) {
		face(entity, towards.getEyePosition());
	}

	static void add(Bout bout) {
		BOUTS.add(bout);
	}

	public static int stopAll() {
		int count = BOUTS.size();
		List<Bout> all = new ArrayList<>(BOUTS);
		BOUTS.clear();
		all.forEach(Bout::finish);
		return count;
	}

	/** Ends any fight put on for this player, so asking for another replaces it. */
	static void stopWatchedBy(ServerPlayer player) {
		for (Bout bout : new ArrayList<>(BOUTS)) {
			if (bout.watchedBy(player)) {
				bout.finish();
				BOUTS.remove(bout);
			}
		}
	}

	public static void stopInvolving(LivingEntity entity) {
		for (Bout bout : new ArrayList<>(BOUTS)) {
			if (bout.involves(entity)) {
				if (bout instanceof Match2D match) {
					match.forfeit(entity);
				}
				bout.finish();
				BOUTS.remove(bout);
			}
		}
	}

	/** Spawns a stand-in mage. It is a vanilla mannequin wearing one of the mod's skins, so it animates like a player. */
	public static Mannequin spawnMage(ServerLevel level, Vec3 pos, float yaw, String skin, Component name) {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "minecraft:mannequin");
		tag.putBoolean("hide_description", true);
		CompoundTag profile = new CompoundTag();
		profile.putString("texture", ProjectMagus.id("entity/mage/" + skin).toString());
		profile.putString("model", "wide");
		tag.put("profile", profile);
		Entity entity = EntityType.loadEntityRecursive(tag, level, new EntitySpawnRequest(EntitySpawnReason.COMMAND, true), e -> e);
		if (!(entity instanceof Mannequin mage)) {
			throw new IllegalStateException("Could not create a mannequin");
		}
		mage.setCustomName(name);
		mage.addTag("projectmagus.mage");
		mage.snapTo(pos.x, pos.y, pos.z, yaw, 0);
		mage.setYHeadRot(yaw);
		mage.setYBodyRot(yaw);
		level.addFreshEntity(mage);
		return mage;
	}

	static void face(LivingEntity entity, Vec3 point) {
		Vec3 to = point.subtract(entity.getEyePosition());
		float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90;
		float pitch = (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
		if (entity instanceof ServerPlayer player) {
			if (Math.abs(Mth.wrapDegrees(player.getYRot() - yaw)) > 4 || Math.abs(player.getXRot() - pitch) > 8) {
				player.teleportTo(player.level(), player.getX(), player.getY(), player.getZ(), java.util.Set.of(), yaw, pitch, false);
			}
			return;
		}
		entity.setYRot(yaw);
		entity.setXRot(pitch);
		entity.setYHeadRot(yaw);
		entity.setYBodyRot(yaw);
	}
}
