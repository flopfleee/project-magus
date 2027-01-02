package flopfleee.projectmagus.crossing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.RoadMob;
import flopfleee.projectmagus.entity.Stallkeeper;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.realm.Realms;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The post. It goes to whoever is at the other end of a road, and it has always been late. */
public final class Errands {
	/** Where it's going, by square, how long it has got, and what is in it. */
	public record Parcel(int a, int b, int left, int sort) {
		static final Codec<Parcel> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("a").forGetter(Parcel::a), Codec.INT.fieldOf("b").forGetter(Parcel::b), Codec.INT.fieldOf("left").forGetter(Parcel::left), Codec.INT.fieldOf("sort").forGetter(Parcel::sort)).apply(i, Parcel::new));
	}

	/** It hums, it drips, or it's asleep. The first is ordinary, the second can't be dropped, and the third mustn't wake up. */
	public static final int PLAIN = 0, FRAGILE = 1, WANTED = 2;
	private static final AttachmentType<Parcel> HELD = AttachmentRegistry.<Parcel>builder().persistent(Parcel.CODEC).copyOnDeath().buildAndRegister(ProjectMagus.id("parcel"));
	private static final AttachmentType<Integer> DONE = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).copyOnDeath().buildAndRegister(ProjectMagus.id("parcels_delivered"));

	private Errands() {
	}

	static void init() {
	}

	public static Parcel of(ServerPlayer player) {
		return player.getAttached(HELD);
	}

	public static int done(ServerPlayer player) {
		return player.getAttachedOrElse(DONE, 0);
	}

	/** Somebody has come up to the counter at the post office. */
	public static void post(ServerPlayer player, Stallkeeper at) {
		Parcel parcel = of(player);
		if (parcel != null) {
			at.say(player, "post.still", Math.round(Realms.far(player.position(), Roads.at(parcel.a, parcel.b))), Realms.way(player.position(), Roads.at(parcel.a, parcel.b)));
			return;
		}
		var random = player.getRandom();
		BlockPos market = Roads.market();
		int a = Roads.square(market.getX()), b = Roads.square(market.getZ()), ta, tb;
		do {
			ta = a + random.nextInt(7) - 3;
			tb = b + random.nextInt(7) - 3;
		} while (Math.abs(ta - a) + Math.abs(tb - b) < 2 || Math.abs(ta - a) + Math.abs(tb - b) > 4 || Roads.court(ta, tb) || ta == 0 && tb == 0);
		int sort = random.nextInt(3), squares = Math.abs(ta - a) + Math.abs(tb - b);
		parcel = new Parcel(ta, tb, 20 * (50 + 45 * squares), sort);
		player.setAttached(HELD, parcel);
		Realms.give(player, new ItemStack(MagusItems.PARCEL));
		at.say(player, "post.take." + sort);
		player.sendSystemMessage(Component.translatable("message.projectmagus.post.where", Realms.far(player.position(), Roads.at(ta, tb)), Realms.way(player.position(), Roads.at(ta, tb))).withColor(0xB8A888));
		Crossing.point(player);
	}

	/** Where somebody ought to be going, if they have been given something to take there. */
	static BlockPos to(ServerPlayer player) {
		Parcel parcel = of(player);
		return parcel == null ? null : BlockPos.containing(Roads.at(parcel.a, parcel.b));
	}

	static void tick(ServerLevel level, ServerPlayer player) {
		Parcel parcel = of(player);
		if (parcel == null) {
			return;
		}
		if (player.tickCount % 20 == 0) {
			if (player.getInventory().countItem(MagusItems.PARCEL) == 0) {
				lose(player, "gone");
				return;
			}
			int left = parcel.left - 20;
			if (left <= 0) {
				lose(player, "late");
				return;
			}
			if (left / 20 == 30) {
				player.sendOverlayMessage(Component.translatable("hint.projectmagus.post.soon").withColor(0xFFB060));
			}
			player.setAttached(HELD, new Parcel(parcel.a, parcel.b, left, parcel.sort));
		}
		// Somebody always seems to know which one is worth having.
		if (parcel.sort == WANTED && player.tickCount % 500 == 0 && !Crossing.safe(player) && level.getEntitiesOfClass(RoadMob.class, player.getBoundingBox().inflate(28), m -> m.kind == RoadMob.Kind.FOOTPAD).size() < 3) {
			for (int i = 0; i < 2; i++) {
				double turn = level.getRandom().nextDouble() * Math.PI * 2;
				BlockPos at = Realms.footing(level, (int) (player.getX() + Math.cos(turn) * 14), player.getBlockY(), (int) (player.getZ() + Math.sin(turn) * 14), 8);
				if (at != null) {
					RoadMob thief = Realms.spawn(level, MagusEntities.FOOTPAD, Vec3.atBottomCenterOf(at), 0);
					if (thief != null) {
						thief.setTarget(player);
					}
				}
			}
		}
	}

	/** They fell, or were knocked about. */
	static void knocked(ServerPlayer player, float amount) {
		Parcel parcel = of(player);
		if (parcel != null && parcel.sort == FRAGILE && amount >= 6) {
			lose(player, "broken");
		}
	}

	private static void lose(ServerPlayer player, String why) {
		player.removeAttached(HELD);
		Realms.take(player, MagusItems.PARCEL, 64);
		player.sendSystemMessage(Component.translatable("message.projectmagus.post." + why).withColor(0xFF9070));
		MagusSounds.play(player.level(), player.position(), MagusSounds.FIZZLE, 0.8F, 0.8F);
		Crossing.point(player);
	}

	/** They have got to a signpost with it. @return whether it was the right one */
	static boolean deliver(ServerPlayer player, int a, int b) {
		Parcel parcel = of(player);
		if (parcel == null || parcel.a != a || parcel.b != b) {
			return false;
		}
		player.removeAttached(HELD);
		Realms.take(player, MagusItems.PARCEL, 64);
		int done = done(player) + 1;
		player.setAttached(DONE, done);
		int pay = 9 + parcel.left / (20 * 20) + (parcel.sort == PLAIN ? 0 : 5);
		Realms.give(player, new ItemStack(MagusItems.PENNY, Math.min(64, pay)));
		if (Crossing.lacks(player, Crossing.STAMP) && player.getInventory().countItem(MagusItems.FIRST_STAMP) == 0) {
			Realms.give(player, new ItemStack(MagusItems.FIRST_STAMP));
			player.sendSystemMessage(Component.translatable("message.projectmagus.post.stamp").withColor(0xE8D2A0));
		}
		if (done % 3 == 0) {
			Realms.give(player, new ItemStack(MagusItems.ROAD_PAGE));
		}
		flopfleee.projectmagus.magic.Mastery.earn(player, 30);
		player.sendSystemMessage(Component.translatable("message.projectmagus.post.done", pay).withColor(0xF0D8A0));
		MagusSounds.play(player.level(), player.position(), MagusSounds.PENNY, 1.2F, 1.1F);
		Crossing.point(player);
		return true;
	}
}
