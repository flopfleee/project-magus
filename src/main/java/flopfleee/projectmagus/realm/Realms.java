package flopfleee.projectmagus.realm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.hell.Hell;
import flopfleee.projectmagus.magic.SpellEngine;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/** What the last two realms have in common: getting there, getting home again, and being told where you are. */
public final class Realms {
	private record Way(String dimension, Vec3 position, float yaw) {
		static final Codec<Way> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("dimension").forGetter(Way::dimension), Vec3.CODEC.fieldOf("position").forGetter(Way::position), Codec.FLOAT.fieldOf("yaw").forGetter(Way::yaw)).apply(i, Way::new));
	}

	private static final AttachmentType<Way> BACK = AttachmentRegistry.<Way>builder().persistent(Way.CODEC).copyOnDeath().buildAndRegister(ProjectMagus.id("realm_way_back"));
	private static final String[] WAYS = {"south", "southwest", "west", "northwest", "north", "northeast", "east", "southeast"};

	private Realms() {
	}

	/** Whether somebody is in the middle of something that they can't be taken away from. */
	public static boolean busy(ServerPlayer player) {
		return Hell.of(player) != null || inPrivate(player) || SpellEngine.state(player).inArena;
	}

	private static boolean inPrivate(ServerPlayer player) {
		return flopfleee.projectmagus.hell.PrivateLevel.is(player.level());
	}

	public static void enter(ServerPlayer player, ServerLevel to, Vec3 at, float yaw) {
		// Somebody going from one straight to another still wants to go home at the end of it.
		if (!player.hasAttached(BACK) || !flopfleee.projectmagus.crossing.Crossing.here(player.level()) && !flopfleee.projectmagus.hour.Hour.here(player.level())) {
			player.setAttached(BACK, new Way(player.level().dimension().identifier().toString(), player.position(), player.getYRot()));
		}
		player.stopRiding();
		player.teleportTo(to, at.x, at.y, at.z, Set.of(), yaw, 0, true);
		player.resetFallDistance();
	}

	public static void home(ServerPlayer player) {
		Way way = player.removeAttached(BACK);
		ServerLevel home = way == null ? null : player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(way.dimension)));
		player.stopRiding();
		if (home == null) {
			player.teleport(player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING));
		} else {
			player.teleportTo(home, way.position.x, way.position.y, way.position.z, Set.of(), way.yaw, 0, true);
		}
		player.resetFallDistance();
	}

	public static void title(ServerPlayer player, String key, int colour, int under) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(12, 60, 24));
		player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.projectmagus." + key + ".sub").withColor(under)));
		player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.projectmagus." + key).withColor(colour)));
	}

	public static void give(ServerPlayer player, ItemStack stack) {
		player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
	}

	/** @return how many of them there were to take */
	public static int take(ServerPlayer player, net.minecraft.world.item.Item what, int many) {
		return player.getInventory().clearOrCountMatchingItems(stack -> stack.is(what), false, many, player.inventoryMenu.getCraftSlots());
	}

	/** Which way something is, in words. */
	public static Component way(Vec3 from, Vec3 to) {
		int way = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z)) / 45), 8);
		return Component.translatable("way.projectmagus." + WAYS[way]);
	}

	public static long far(Vec3 from, Vec3 to) {
		return Math.max(10, Math.round(to.subtract(from).horizontalDistance() / 10) * 10);
	}

	public static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, Vec3 at, float yaw) {
		T mob = type.create(level, EntitySpawnReason.NATURAL);
		mob.snapTo(at.x, at.y, at.z, yaw, 0);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		return level.noCollision(mob) && level.addFreshEntity(mob) ? mob : null;
	}

	/** Somewhere to stand at about that height, or null. */
	public static BlockPos footing(Level level, int x, int y, int z, int give) {
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, y + give, z);
		if (!level.isLoaded(at)) {
			return null;
		}
		for (int i = 0; i <= give * 2; i++, at.move(0, -1, 0)) {
			if (level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP) && level.getFluidState(at).isEmpty() && level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) {
				return at.immutable();
			}
		}
		return null;
	}
}
