package flopfleee.projectmagus.test;

import flopfleee.projectmagus.client.fx.DuelCamera;
import flopfleee.projectmagus.crossing.CrossGenerator;
import flopfleee.projectmagus.crossing.Crossing;
import flopfleee.projectmagus.crossing.Roads;
import flopfleee.projectmagus.entity.CollectorEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.RoadMob;
import flopfleee.projectmagus.entity.StagedMob;
import flopfleee.projectmagus.entity.Stallkeeper;
import flopfleee.projectmagus.gear.Suit;
import flopfleee.projectmagus.gear.Wear;
import flopfleee.projectmagus.gear.WearItem;
import flopfleee.projectmagus.item.Arm;
import flopfleee.projectmagus.item.MagusItems;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Goes round the last two realms with a camera. */
final class RealmFilm {
	/** Where to stand, where to look from and at, and what to do once a tick. */
	private static final class Scene {
		Vec3 stand, from, to;
		GameType mode = GameType.SPECTATOR;
		int length = 12;
		float yaw = 180;
		BiConsumer<ServerPlayer, Integer> each = (player, tick) -> {
		};

		Scene(Vec3 stand, Vec3 from, Vec3 to) {
			this.stand = stand;
			this.from = from;
			this.to = to;
		}
	}

	private final ShowcaseTest film;
	private final ClientGameTestContext context;
	private final TestSingleplayerContext world;

	RealmFilm(ShowcaseTest film, ClientGameTestContext context, TestSingleplayerContext world) {
		this.film = film;
		this.context = context;
		this.world = world;
	}

	private void on(Consumer<ServerPlayer> action) {
		world.getServer().runOnServer(server -> action.accept(server.getPlayerList().getPlayers().getFirst()));
	}

	static <T extends Mob> T put(ServerLevel level, EntityType<T> type, Vec3 at, float yaw, boolean still) {
		T mob = type.create(level, EntitySpawnReason.COMMAND);
		level.getChunk(BlockPos.containing(at));
		mob.snapTo(at.x, at.y, at.z, yaw, 0);
		mob.setYBodyRot(yaw);
		mob.setYHeadRot(yaw);
		mob.setNoAi(still);
		level.addFreshEntity(mob);
		return mob;
	}

	void run() {
		film.resize();
		if (!Boolean.getBoolean("magus.hud")) {
			context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		}
		context.runOnClient(minecraft -> minecraft.options.renderDistance().set(Integer.getInteger("magus.distance", 9)));
		film.meadow(world);
		for (String when : System.getProperty("magus.when", "C_GATE").split(",")) {
			boolean crossing = when.startsWith("C_");
			on(player -> {
				player.setGameMode(GameType.CREATIVE);
				if (when.startsWith("S_")) {
					flopfleee.projectmagus.stair.Stair.visit(player);
				} else if (crossing) {
					Crossing.enter(player);
				} else {
					RealmScenes.enter(player);
				}
			});
			for (int i = 0; i < 300 && context.computeOnClient(m -> m.player == null || m.level == null || (when.startsWith("S_") ? !flopfleee.projectmagus.hell.PrivateLevel.is(m.level) : crossing ? !Crossing.here(m.level) : !flopfleee.projectmagus.hour.Hour.here(m.level))); i++) {
				context.waitTick();
			}
			Scene[] got = new Scene[1];
			on(player -> {
				player.setHealth(player.getMaxHealth());
				player.getInventory().clearContent();
				player.getAbilities().flying = false;
				Scene scene = crossing ? crossing(player, when.substring(2)) : null;
				if (!crossing) {
					var other = when.startsWith("S_") ? RealmScenes.stair(player, when.substring(2)) : RealmScenes.of(player, when.substring(2));
					scene = new Scene(other.stand(), other.from(), other.to());
					scene.mode = other.mode();
					scene.length = other.length();
					scene.each = other.each();
				}
				got[0] = scene;
				player.teleportTo(player.level(), scene.stand.x, scene.stand.y, scene.stand.z, java.util.Set.of(), scene.yaw, 0, true);
				player.setGameMode(scene.mode);
			});
			Scene scene = got[0];
			String around = System.getProperty("magus.camera", "");
			boolean eyes = Boolean.getBoolean("magus.eyes");
			context.runOnClient(minecraft -> {
				minecraft.gui.setScreen(null);
				DuelCamera.devView = eyes ? null : ShowcaseTest.view(around.isEmpty() ? ShowcaseTest.look(scene.from, scene.to) : around);
				minecraft.options.setCameraType(eyes ? net.minecraft.client.CameraType.FIRST_PERSON : net.minecraft.client.CameraType.THIRD_PERSON_BACK);
			});
			context.waitTicks(Integer.getInteger("magus.settle", 90));
			for (int i = 0; i < 400 && context.computeOnClient(m -> !m.levelRenderer.hasRenderedAllSections()); i++) {
				context.waitTick();
			}
			int length = Integer.getInteger("magus.length", scene.length), step = Integer.getInteger("magus.step", 6), frame = 0;
			for (int tick = 0; tick < length; tick++) {
				int now = tick;
				on(player -> {
					player.setHealth(player.getMaxHealth());
					scene.each.accept(player, now);
				});
				if (when.endsWith("BAG") && tick == 6) {
					context.runOnClient(minecraft -> minecraft.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(minecraft.player)));
				}
				context.waitTick();
				if (tick % step == 0) {
					film.shot("realm/" + when, String.format("%03d", frame++), 0.5F);
				}
			}
		}
		context.runOnClient(minecraft -> DuelCamera.devView = null);
	}

	private static Vec3 cross(int a, int b) {
		return Roads.at(a, b);
	}

	/** A crossroads that used to be in that sort of country, as near as there is. */
	private static int[] find(java.util.function.BiPredicate<Integer, Integer> wanted) {
		for (int r = 1; r < 24; r++) {
			for (int a = -r; a <= r; a++) {
				for (int b = -r; b <= r; b++) {
					if (Math.max(Math.abs(a), Math.abs(b)) == r && !Roads.market(a, b) && !Roads.court(a, b) && wanted.test(a, b)) {
						return new int[]{a, b};
					}
				}
			}
		}
		return new int[]{1, 0};
	}

	private static Scene crossing(ServerPlayer player, String act) {
		ServerLevel level = player.level();
		Vec3 market = Vec3.atBottomCenterOf(Roads.market()), court = Vec3.atBottomCenterOf(Roads.court());
		if (act.startsWith("LAND_")) {
			int[] at = find((a, b) -> CrossGenerator.land(a, b).name().equals(act.substring(5)));
			Vec3 mid = cross(at[0], at[1]);
			return new Scene(mid.add(0, 30, 0), mid.add(30, 20, 34), mid.add(0, 0, 0));
		}
		if (act.startsWith("WHAT_")) {
			int what = Integer.parseInt(act.substring(5));
			int[] corner = {0};
			int[] at = find((a, b) -> {
				for (int i = 0; i < 3; i++) {
					if (CrossGenerator.feature(a, b, i) == what) {
						corner[0] = i;
						return true;
					}
				}
				return false;
			});
			Vec3 mid = cross(at[0], at[1]).add(corner[0] == 1 ? 14 : -14, 0, corner[0] == 2 ? 14 : -14), road = cross(at[0], at[1]);
			Vec3 in = road.subtract(mid).multiply(1, 0, 1).normalize();
			return new Scene(road.add(0, 1, 0), mid.add(in.scale(13)).add(0, 7, 0), mid.add(0, 2, 0));
		}
		if (act.startsWith("B_")) {
			Crossing.visit(player);
			CollectorEntity him = Crossing.collector();
			CollectorEntity.Act doing = CollectorEntity.Act.valueOf(act.substring(2).replaceAll("\\d", ""));
			him.obedient = true;
			if (doing != CollectorEntity.Act.ARRIVE) {
				him.snapTo(court.x, court.y, court.z - 4, 0, 0);
			}
			boolean wide = List.of(CollectorEntity.Act.AUDIT, CollectorEntity.Act.CHAINS, CollectorEntity.Act.INTEREST, CollectorEntity.Act.CONTRACT, CollectorEntity.Act.STAMP).contains(doing);
			Scene scene = new Scene(court.add(0, 0, 8), wide ? court.add(17, 13, 21) : court.add(7, 3.6, 9), wide ? court.add(0, 0.5, 2) : court.add(0, 2.2, -1));
			if (doing == CollectorEntity.Act.NONE) {
				scene.from = court.add(2.6, 2.6, 3.4);
				scene.to = court.add(0, 2.8, -4);
			}
			scene.mode = GameType.SURVIVAL;
			scene.length = Math.min(130, doing == CollectorEntity.Act.NONE ? 8 : doing == CollectorEntity.Act.GONE ? 230 : 110);
			scene.each = (who, tick) -> {
				who.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 40, 3, false, false));
				CollectorEntity now = Crossing.collector();
				if (tick == 0 && now != null) {
					now.obedient = true;
					now.snapTo(court.x, court.y, court.z - (doing == CollectorEntity.Act.ARRIVE ? 7 : 4), 0, 0);
					now.chase(who);
					if (act.endsWith("2") || act.endsWith("3")) {
						now.skipTo(act.endsWith("2") ? 2 : 3, 0.5F);
					}
					now.begin(doing);
				}
			};
			return scene;
		}
		if (act.startsWith("WEAR")) {
			Vec3 mid = market.add(3, 0, 14);
			var on = act.equals("WEAR1") ? Suit.WAYFARER.pieces() : List.of(Wear.TALLY_HAT, Wear.WAYFARER_COAT, Wear.WAYFARER_TROUSERS, Wear.SEVEN_LEAGUE_BOOTS, Wear.SLEIGHT_GLOVE);
			for (var each : on) {
				player.setItemSlot(each.piece.slot, WearItem.of(each, level.getRandom()));
			}
			Scene scene = new Scene(mid, mid.add(1.3, 1.9, -2.6), mid.add(0, 1.15, 0));
			scene.mode = GameType.SURVIVAL;
			scene.length = 24;
			scene.each = (who, tick) -> {
				if (tick == 12) {
					who.teleportTo(level, mid.x, mid.y, mid.z, java.util.Set.of(), 0, 0, true);
				}
			};
			return scene;
		}
		if (act.startsWith("ARM_")) {
			Vec3 mid = market.add(3, 0, 14);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.ARMS.get(Arm.valueOf(act.substring(4)))));
			Scene scene = new Scene(mid, mid.add(-2.2, 1.6, -2.4), mid.add(0, 1.1, 0));
			scene.mode = GameType.SURVIVAL;
			scene.length = 30;
			scene.each = (who, tick) -> {
				if (tick == 8) {
					who.getMainHandItem().use(level, who, InteractionHand.MAIN_HAND);
				}
			};
			return scene;
		}
		switch (act) {
			case "MARKET" -> {
				return new Scene(market.add(0, 4, 20), market.add(34, 24, 38), market.add(0, 5, 0));
			}
			case "STALLS" -> {
				return new Scene(market.add(0, 2, 10), market.add(6, 5, 16), market.add(24, 2, -6));
			}
			case "WREN" -> {
				Vec3 at = market.add(-18, 0, -25);
				return new Scene(market.add(0, 2, 10), at.add(2.5, 3.4, 9), at.add(0, 2, 0));
			}
			case "COURT" -> {
				return new Scene(court.add(0, 20, 0), court.add(26, 22, 34), court.add(0, 2, 0));
			}
			case "GATE" -> {
				Vec3 at = cross(0, 0).add(-14, 0, -14);
				return new Scene(at.add(0, 2, 6), at.add(5, 3.5, 9), at.add(0, 2, 0));
			}
			case "DOOR" -> {
				Vec3 at = cross(1, 0).add(14, 0, 14);
				return new Scene(at.add(0, 2, -6), at.add(-3, 2.6, -6), at.add(0, 1.6, 0));
			}
			case "SIGN" -> {
				Vec3 at = cross(1, 0).add(4, 0, 4);
				return new Scene(at.add(0, 2, -6), at.add(-3, 2.6, -4), at.add(0, 1.6, 0));
			}
			case "BRIDGE" -> {
				Vec3 at = cross(0, 0).add(48, 0, 0);
				return new Scene(at.add(0, 2, 0), at.add(14, 9, 26), at.add(0, -2, 0));
			}
			case "SKY" -> {
				Vec3 at = cross(0, 0).add(0, 2, 0);
				return new Scene(at, at.add(0, 3, 0), at.add(-10, 5, 9));
			}
			case "SKY2" -> {
				Vec3 at = cross(0, 0).add(25, 2, 0);
				return new Scene(at, at.add(0, 6, 0), at.add(20, 2, -14));
			}
			case "FOLK" -> {
				Vec3 mid = market.add(0, 0, 12);
				for (int i = 0; i < 5; i++) {
					Stallkeeper one = put(level, MagusEntities.STALLKEEPER, mid.add(-3 + 1.5 * i, 0, 0), 0, true);
					one.trade(new Stallkeeper.Trade[]{Stallkeeper.Trade.TRAVELLER, Stallkeeper.Trade.COOK, Stallkeeper.Trade.ALCHEMIST, Stallkeeper.Trade.CLOTHIER, Stallkeeper.Trade.GAMBLER}[i]);
				}
				return new Scene(mid.add(0, 6, 12), mid.add(1, 2, 5.4), mid.add(0, 1.1, 0));
			}
			case "FOLK2" -> {
				Vec3 mid = market.add(0, 0, 12);
				put(level, MagusEntities.FOOTPAD, mid.add(-4.2, 0, 0), 15, true);
				put(level, MagusEntities.BAILIFF, mid.add(-2, 0, 0), 15, true);
				put(level, MagusEntities.TOLL_TROLL, mid.add(1.2, 0, 0), 15, true);
				put(level, MagusEntities.PACK_SNAIL, mid.add(4.6, 0, 0), 50, true);
				return new Scene(mid.add(0, 6, 12), mid.add(0.4, 2.4, 7.6), mid.add(0.2, 1.4, 0));
			}
			case "FIGHT0", "FIGHT1", "FIGHT2" -> {
				Vec3 mid = cross(0, 0);
				int which = act.charAt(5) - '0';
				Scene scene = new Scene(mid.add(0, 0, 3), mid.add(6, 3.4, 5), mid.add(0, 1.2, -1));
				scene.mode = GameType.SURVIVAL;
				scene.length = 120;
				scene.each = (who, tick) -> {
					if (tick == 0) {
						RoadMob mob = put(level, List.of(MagusEntities.FOOTPAD, MagusEntities.BAILIFF, MagusEntities.TOLL_TROLL).get(which), mid.add(0, 0, which == 1 ? -7 : -3), 0, false);
						mob.setTarget(who);
						who.getInventory().add(new ItemStack(MagusItems.PENNY, 20));
					}
				};
				return scene;
			}
			case "CARDS" -> {
				Vec3 mid = market.add(0, 0, 12);
				Stallkeeper dealer = put(level, MagusEntities.STALLKEEPER, mid.add(0, 0, -2), 0, true);
				dealer.trade(Stallkeeper.Trade.GAMBLER);
				Scene scene = new Scene(mid, mid.add(3, 2, 3), mid);
				scene.mode = GameType.SURVIVAL;
				scene.length = 90;
				scene.each = (who, tick) -> {
					switch (tick) {
						case 0 -> {
							who.getInventory().add(new ItemStack(MagusItems.PENNY, 30));
							flopfleee.projectmagus.crossing.CardGame.fixed = new java.util.ArrayDeque<>(List.of(5, 9, 12, 3));
							flopfleee.projectmagus.crossing.CardGame.sit(who, dealer);
						}
						case 20 -> flopfleee.projectmagus.crossing.CardGame.act(who, 0, 1);
						case 40, 60 -> flopfleee.projectmagus.crossing.CardGame.act(who, 1, 0);
						default -> {
						}
					}
				};
				return scene;
			}
			case "SHOP" -> {
				Vec3 mid = market.add(0, 0, 12);
				Scene scene = new Scene(mid, mid.add(3, 2, 3), mid);
				scene.mode = GameType.SURVIVAL;
				scene.length = 12;
				scene.each = (who, tick) -> {
					if (tick == 0) {
						Stallkeeper seller = put(level, MagusEntities.STALLKEEPER, mid.add(0, 0, -2), 0, true);
						seller.trade(Stallkeeper.Trade.CURIOS);
						who.getInventory().add(new ItemStack(MagusItems.PENNY, 64));
						seller.interact(who, InteractionHand.MAIN_HAND, Vec3.ZERO);
					}
				};
				return scene;
			}
			case "BAG" -> {
				Scene scene = new Scene(market.add(0, 0, 12), market.add(0, 3, 16), market);
				scene.mode = GameType.SURVIVAL;
				scene.length = 12;
				scene.each = (who, tick) -> {
					if (tick == 0) {
						for (var item : List.of(MagusItems.PENNY, MagusItems.SALT, MagusItems.PARCEL, MagusItems.POCKET_DOOR, MagusItems.LUCKY_PENNY, MagusItems.BLANK_CARD, MagusItems.FIRST_STAMP, MagusItems.CROSSING_SEAL, MagusItems.WRENS_COIN, MagusItems.ROAD_PAGE)) {
							who.getInventory().add(new ItemStack(item));
						}
						MagusItems.ARMS.values().stream().limit(4).forEach(item -> who.getInventory().add(new ItemStack(item)));
						for (Wear wear : Wear.ALL) {
							if (wear.ordinal() >= Wear.WAYFARER_HAT.ordinal() && wear.suit == Suit.WAYFARER || wear.ordinal() >= Wear.TALLY_HAT.ordinal() && wear.suit == null) {
								who.getInventory().add(WearItem.of(wear, level.getRandom()));
							}
						}
						MagusItems.MEALS.values().stream().skip(7).forEach(item -> who.getInventory().add(new ItemStack(item)));
						flopfleee.projectmagus.ritual.MagusBlocks.CROSSING_ITEMS.forEach(item -> who.getInventory().add(new ItemStack(item)));
					}
				};
				return scene;
			}
			case "LIVE" -> {
				Scene scene = new Scene(cross(1, 0).add(0, 0, 0), cross(1, 0).add(9, 8, 14), cross(1, 0));
				scene.mode = GameType.SURVIVAL;
				scene.length = 560;
				scene.each = (who, tick) -> {
					if (tick == 0) {
						level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
					}
					if (tick == 300) {
						who.teleportTo(level, cross(1, 1).x, cross(1, 1).y, cross(1, 1).z - 22, java.util.Set.of(), 0, 0, true);
					}
					if (tick % 100 == 0) {
						var all = new java.util.TreeMap<String, Integer>();
						level.getEntitiesOfClass(Mob.class, who.getBoundingBox().inflate(120)).forEach(m -> all.merge(m.getType().toShortString(), 1, Integer::sum));
						System.out.println("[gloam] out there: " + all + " at " + who.position());
					}
				};
				return scene;
			}
			default -> throw new IllegalArgumentException(act);
		}
	}
}
