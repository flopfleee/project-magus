package flopfleee.projectmagus.test;

import flopfleee.projectmagus.entity.Courtier;
import flopfleee.projectmagus.entity.HourMob;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.StillKingEntity;
import flopfleee.projectmagus.gear.Suit;
import flopfleee.projectmagus.gear.Wear;
import flopfleee.projectmagus.gear.WearItem;
import flopfleee.projectmagus.hour.Hour;
import flopfleee.projectmagus.hour.Palace;
import flopfleee.projectmagus.item.Arm;
import flopfleee.projectmagus.item.MagusItems;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** What there is to film in the Long Hour. */
final class RealmScenes {
	record Scene(Vec3 stand, Vec3 from, Vec3 to, GameType mode, int length, BiConsumer<ServerPlayer, Integer> each) {
	}

	private RealmScenes() {
	}

	static void enter(ServerPlayer player) {
		Hour.enter(player);
	}

	static Vec3 room(Palace.Room sort) {
		for (int r = 0; r < 20; r++) {
			for (int a = -r; a <= r; a++) {
				for (int b = -r; b <= r; b++) {
					if (Math.max(Math.abs(a), Math.abs(b)) == r && Palace.sort(a, b) == sort) {
						return Palace.middle(a, b);
					}
				}
			}
		}
		throw new IllegalStateException(sort.name());
	}

	private static Scene still(Vec3 stand, Vec3 from, Vec3 to) {
		return new Scene(stand, from, to, GameType.SPECTATOR, 12, (player, tick) -> {
		});
	}

	/** And the end of it. */
	static Scene stair(ServerPlayer player, String act) {
		var stair = flopfleee.projectmagus.stair.Stair.of(player);
		var him = stair.him();
		him.obedient = true;
		him.awake();
		Vec3 mid = flopfleee.projectmagus.stair.Stair.CENTRE;
		if (act.equals("PLACE")) {
			return still(mid.add(0, 1, 17), mid.add(30, 24, 48), mid.add(-4, 0, -8));
		}
		if (act.equals("PLACE2")) {
			return still(mid.add(0, 1, 17), mid.add(-44, 8, 20), mid.add(20, 8, -14));
		}
		if (act.equals("SKY") || act.equals("GATE")) {
			boolean gate = act.equals("GATE");
			return new Scene(mid.add(0, 0, 10), mid.add(0, 4, -8), mid.add(gate ? 4 : -24, gate ? 2 : 12, gate ? 40 : 16), GameType.SURVIVAL, 300, (one, tick) -> {
				him.snapTo(mid.x + 11, mid.y, mid.z + 6, 0, 0);
				if (tick == 0) {
					him.begin(flopfleee.projectmagus.entity.RisenEntity.Act.LIGHTS);
				}
			});
		}
		if (act.equals("WAYUP")) {
			return new Scene(mid.add(0, 0, 10), mid.add(12, 9, 16), mid, GameType.SURVIVAL, 150, (one, tick) -> {
				him.snapTo(mid.x, mid.y, mid.z - 24, 0, 0);
				if (tick == 0) {
					flopfleee.projectmagus.net.MagusNetworking.effect(one.level(), flopfleee.projectmagus.net.FxKind.STAIR, null, mid, new Vec3(140, 0, 0), 22);
				}
			});
		}
		if (act.equals("DOWN")) {
			return new Scene(mid.add(0, 0, 3), mid.add(0, 4.5, 3), mid.add(0, 1, -13), GameType.SURVIVAL, 90, (one, tick) -> {
				if (tick == 0) {
					him.chase(one);
					him.skipTo(2, 0.5F);
					him.begin(flopfleee.projectmagus.entity.RisenEntity.Act.SPLIT);
				}
			});
		}
		if (act.startsWith("HELP")) {
			var who = flopfleee.projectmagus.entity.RisenEntity.Help.values()[act.charAt(4) - '0'];
			return new Scene(mid.add(0, 0, 10), mid.add(17, 9, 19), mid.add(0, 4.5, -2), GameType.SURVIVAL, 60, (one, tick) -> {
				if (tick == 0) {
					him.snapTo(mid.x, mid.y, mid.z - 4, 0, 0);
					him.chase(one);
					him.begin(flopfleee.projectmagus.entity.RisenEntity.Act.NONE);
				}
				if (tick == 4) {
					him.help(one.level(), who);
				}
			});
		}
		var doing = flopfleee.projectmagus.entity.RisenEntity.Act.valueOf(act.replaceAll("\\d", ""));
		boolean near = doing == flopfleee.projectmagus.entity.RisenEntity.Act.NONE, split = doing == flopfleee.projectmagus.entity.RisenEntity.Act.SPLIT;
		return new Scene(mid.add(0, 0, 10), near ? mid.add(4, 5, 13) : split ? mid.add(9, 16, 27) : mid.add(19, 10, 23), near ? mid.add(0, 7, -4) : mid.add(0, split ? 1 : 4, -2), GameType.SURVIVAL, 200, (one, tick) -> {
			one.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 40, 3, false, false));
			if (tick == 0) {
				him.snapTo(mid.x, mid.y, mid.z - 5, 0, 0);
				him.chase(one);
				if (act.endsWith("2") || act.endsWith("3")) {
					him.skipTo(act.endsWith("2") ? 2 : 3, 0.5F);
				}
				him.begin(doing);
			}
		});
	}

	static Scene of(ServerPlayer player, String act) {
		ServerLevel level = player.level();
		Vec3 mid = Palace.middle(0, 0);
		if (act.startsWith("R_")) {
			String name = act.substring(2);
			boolean going = name.endsWith("1");
			Palace.Room sort = Palace.Room.valueOf(name.replaceAll("\\d", ""));
			Vec3 at = room(sort);
			boolean open = List.of(Palace.Room.GARDEN, Palace.Room.BATTLE, Palace.Room.RIFT, Palace.Room.GATE, Palace.Room.VAULT, Palace.Room.COLOSSUS).contains(sort);
			return new Scene(at.add(0, 2, 9), open ? at.add(25, 15, 27) : sort == Palace.Room.CLOCK ? at.add(9, 7, -20) : at.add(24, 9, sort == Palace.Room.THRONE ? 26 : 22), open ? at.add(-3, 0, -3) : sort == Palace.Room.CLOCK ? at.add(0, 10, 22) : at.add(-6, 4, -8), GameType.SPECTATOR, 12, (who, tick) -> {
				if (going && tick == 0) {
					Hour.set(level, 400);
				}
			});
		}
		if (act.startsWith("B_")) {
			Hour.visit(player);
			Vec3 throne = Palace.throne();
			StillKingEntity.Act doing = StillKingEntity.Act.valueOf(act.substring(2).replaceAll("\\d", ""));
			boolean wide = List.of(StillKingEntity.Act.SWEEP, StillKingEntity.Act.TWELVE, StillKingEntity.Act.GONE, StillKingEntity.Act.STOP).contains(doing);
			boolean near = doing == StillKingEntity.Act.NONE;
			return new Scene(throne.add(0, 0, 6), near ? throne.add(2.6, 3, 2.6) : wide ? throne.add(15, 11, 18) : throne.add(8, 4, 9), near ? throne.add(0, 2.8, -4) : throne.add(0, wide ? 2 : 2.2, -4), GameType.SURVIVAL, near ? 8 : Math.min(200, doing == StillKingEntity.Act.GONE ? 430 : 200), (who, tick) -> {
				who.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 40, 3, false, false));
				StillKingEntity now = Hour.king();
				if (now != null) {
					now.obedient = true;
				}
				if (tick == 0 && now != null) {
					now.chase(who);
					if (act.endsWith("2") || act.endsWith("3")) {
						now.skipTo(act.endsWith("2") ? 2 : 3, 0.5F);
					}
					now.snapTo(throne.x, throne.y, throne.z - 5, 0, 0);
					now.begin(doing);
				}
			});
		}
		if (act.startsWith("WEAR")) {
			Vec3 at = mid.add(3, 0, 10);
			var on = act.equals("WEAR1") ? Suit.HOURGUARD.pieces() : List.of(Wear.COLOSSUS_CROWN, Wear.HOURGUARD_CUIRASS, Wear.HOURGUARD_GREAVES, Wear.HOURGUARD_SABATONS, Wear.SECOND_HAND);
			for (var each : on) {
				player.setItemSlot(each.piece.slot, WearItem.of(each, level.getRandom()));
			}
			return new Scene(at, at.add(1.3, 1.9, -2.6), at.add(0, 1.15, 0), GameType.SURVIVAL, 24, (who, tick) -> {
				if (tick == 12) {
					who.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), 0, 0, true);
				}
			});
		}
		if (act.startsWith("ARM_")) {
			Vec3 at = mid.add(3, 0, 10);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.ARMS.get(Arm.valueOf(act.substring(4)))));
			return new Scene(at, at.add(-2.2, 1.6, -2.4), at.add(0, 1.1, 0), GameType.SURVIVAL, 36, (who, tick) -> {
				if (tick == 8) {
					who.getMainHandItem().use(level, who, InteractionHand.MAIN_HAND);
				}
			});
		}
		switch (act) {
			case "SKY" -> {
				return still(mid.add(0, 2, 10), mid.add(0, 3, 10), mid.add(-10, 8, 4));
			}
			case "SKY2" -> {
				return still(mid.add(0, 2, 10), mid.add(0, 24, 10), mid.add(14, 24, 17));
			}
			case "SKY3" -> {
				return still(mid.add(0, 2, 10), mid.add(0, 24, 10), mid.add(-4, 26, -4));
			}
			case "FOLK" -> {
				Vec3 at = mid.add(0, 0, 14);
				for (int i = 0; i < 4; i++) {
					HourMob one = RealmFilm.put(level, i < 2 ? MagusEntities.HOURGUARD : MagusEntities.HOUR_ARCHER, at.add(-3 + 1.6 * i, 0, 0), 15, true);
					one.red(i % 2 == 1);
				}
				RealmFilm.put(level, MagusEntities.TOCK, at.add(3.2, 0, 0), 40, true);
				RealmFilm.put(level, MagusEntities.ECHO, at.add(4.6, 0, 0), 15, true);
				return still(at.add(0, 6, 12), at.add(1, 2, 5.8), at.add(0.7, 1.1, 0));
			}
			case "FOLK2" -> {
				Vec3 at = mid.add(0, 0, 14);
				for (int i = 0; i < 4; i++) {
					Courtier one = RealmFilm.put(level, MagusEntities.COURTIER, at.add(-3 + 1.7 * i, 0, 0), 10, true);
					one.look(i);
				}
				RealmFilm.put(level, MagusEntities.MAYFLY, at.add(3.6, 0.2, 2), 40, true);
				return still(at.add(0, 6, 12), at.add(0.6, 2, 5.2), at.add(0.3, 1.2, 0));
			}
			case "GIANT" -> {
				Vec3 at = mid.add(0, 0, 12);
				RealmFilm.put(level, MagusEntities.PALACE_COLOSSUS, at, 20, true);
				return still(at.add(0, 6, 12), at.add(3.4, 3.4, 9), at.add(0, 3, 0));
			}
			case "FIGHT0", "FIGHT1", "FIGHT2", "FIGHT3", "FIGHT4" -> {
				int which = act.charAt(5) - '0';
				Vec3 at = mid.add(0, 0, 15);
				return new Scene(at.add(0, 0, 3), at.add(which == 4 ? 12 : 6, which == 4 ? 7 : 3.4, which == 4 ? 9 : 5), at.add(0, which == 4 ? 2.4 : 1.2, -1), GameType.SURVIVAL, which == 4 ? 240 : 120, (who, tick) -> {
					who.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 40, 3, false, false));
					if (tick == 0) {
						Hour.set(level, 4000);
						HourMob mob = RealmFilm.put(level, List.of(MagusEntities.HOURGUARD, MagusEntities.HOUR_ARCHER, MagusEntities.TOCK, MagusEntities.ECHO, MagusEntities.PALACE_COLOSSUS).get(which), at.add(0, 0, which == 4 ? -7 : which == 1 || which == 3 ? -7 : -3), 0, false);
						mob.setTarget(who);
					}
				});
			}
			case "FLOW" -> {
				Vec3 at = room(Palace.Room.BATTLE);
				return new Scene(at.add(0, 12, 0), at.add(24, 11, 22), at.add(4, 1, -4), GameType.SPECTATOR, 70, (who, tick) -> {
					if (tick == 10) {
						Hour.set(level, 40);
					}
				});
			}
			case "GATES" -> {
				for (int a = -5; a < 6; a++) {
					for (int b = -5; b < 6; b++) {
						if (Palace.door(a, b, true) == 2) {
							Vec3 at = Palace.middle(a, b).add(Palace.HALF - 1, 0, 0);
							return new Scene(at.add(-8, 2, 3), at.add(-11, 4, 5), at.add(0, 4, 0), GameType.SPECTATOR, 40, (who, tick) -> {
								if (tick == 10) {
									Hour.set(level, 400);
								}
							});
						}
					}
				}
				throw new IllegalStateException();
			}
			case "BAG" -> {
				return new Scene(mid.add(0, 0, 12), mid.add(0, 3, 16), mid, GameType.SURVIVAL, 12, (who, tick) -> {
					if (tick == 0) {
						for (var item : List.of(MagusItems.STOPPED_WATCH, MagusItems.SPARE_SECOND, MagusItems.BRASS_COG, MagusItems.SILVER_COG, MagusItems.GREAT_COG, MagusItems.HOUR_SEAL, MagusItems.STILL_HOURGLASS, MagusItems.STILL_PAGE)) {
							who.getInventory().add(new ItemStack(item));
						}
						MagusItems.ARMS.values().stream().skip(4).forEach(item -> who.getInventory().add(new ItemStack(item)));
						for (Wear wear : Wear.ALL) {
							if (wear.suit == Suit.HOURGUARD || wear == Wear.SECOND_HAND || wear == Wear.COLOSSUS_CROWN) {
								who.getInventory().add(WearItem.of(wear, level.getRandom()));
							}
						}
						MagusItems.MEALS.values().stream().skip(10).forEach(item -> who.getInventory().add(new ItemStack(item)));
						flopfleee.projectmagus.ritual.MagusBlocks.HOUR_ITEMS.forEach(item -> who.getInventory().add(new ItemStack(item)));
					}
				});
			}
			case "LIVE" -> {
				return new Scene(mid.add(0, 0, 20), mid.add(9, 8, 14), mid, GameType.SURVIVAL, 400, (who, tick) -> {
					if (tick == 0) {
						level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
						Hour.set(level, 0);
					}
					if (tick == 200) {
						Vec3 at = room(Palace.Room.BALLROOM);
						who.teleportTo(level, at.x, at.y, at.z + 18, java.util.Set.of(), 180, 0, true);
					}
					if (tick % 100 == 0) {
						var all = new java.util.TreeMap<String, Integer>();
						level.getEntitiesOfClass(Mob.class, who.getBoundingBox().inflate(60)).forEach(m -> all.merge(m.getType().toShortString(), 1, Integer::sum));
						System.out.println("[gloam] out there: " + all + " at " + who.position());
					}
				});
			}
			default -> throw new IllegalArgumentException(act);
		}
	}
}
