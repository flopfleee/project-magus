package flopfleee.projectmagus.crossing;

import com.mojang.serialization.Codec;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.CollectorEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.PackSnail;
import flopfleee.projectmagus.entity.RoadMob;
import flopfleee.projectmagus.entity.Stallkeeper;
import flopfleee.projectmagus.entity.Stallkeeper.Trade;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.realm.Realms;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Wren's realm. It is every crossroads that there has ever been, and she had a stall at the one in the middle. */
public final class Crossing {
	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ProjectMagus.id("the_crossing"));
	public static final int OPENING = 50;
	/** What people leave on her counter: a coin, a card, and something to send a letter with. */
	public static final int COIN = 1, CARD = 2, STAMP = 4, ALL = 7;
	private static final int CROWD = 7;

	private record Opening(Vec3 from, int[] ticks) {
	}

	private static final AttachmentType<Integer> LEFT = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).copyOnDeath().buildAndRegister(ProjectMagus.id("crossing_left"));
	private static final AttachmentType<Boolean> FOUND = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath().buildAndRegister(ProjectMagus.id("crossing_found"));
	private static final AttachmentType<Boolean> SEALED = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath().buildAndRegister(ProjectMagus.id("crossing_sealed"));
	/** Where the arrow at the top of the screen points. */
	private static final AttachmentType<BlockPos> SITE = AttachmentRegistry.<BlockPos>builder().syncWith(BlockPos.STREAM_CODEC.cast(), AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("crossing_site"));
	private static final AttachmentType<List<Integer>> PLAN = AttachmentRegistry.<List<Integer>>builder().syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT.apply(net.minecraft.network.codec.ByteBufCodecs.list()).cast(), AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("crossing_plan"));
	private static final Map<UUID, Opening> OPENINGS = new HashMap<>();
	private static final Map<Long, Long> RESTED = new HashMap<>();
	private static final Map<UUID, Integer> STEPPED = new HashMap<>();
	private static final int MENDED = 20 * 60 * 20;
	private static CollectorEntity collector;
	private static long again;

	private Crossing() {
	}

	public static void init() {
		CrossGenerator.init();
		Errands.init();
		ServerTickEvents.END_SERVER_TICK.register(Crossing::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			OPENINGS.clear();
			RESTED.clear();
			STEPPED.clear();
			CardGame.clear();
			collector = null;
			again = 0;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof ServerPlayer player && here(player.level())) {
				Errands.knocked(player, taken);
			}
		});
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, block) -> player.isCreative() || !hers(level, pos) && !(here(level) && (state.is(MagusBlocks.SIGNPOST) || state.is(MagusBlocks.WAYWARD_DOOR))));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!here(level)) {
				return InteractionResult.PASS;
			}
			ItemStack held = player.getItemInHand(hand);
			if (stall(hit.getBlockPos()) && offering(held.getItem()) != 0) {
				if (player instanceof ServerPlayer giver) {
					leaveOn(giver, held);
				}
				return InteractionResult.SUCCESS;
			}
			if (!player.isCreative() && hers(level, hit.getBlockPos().relative(hit.getDirection())) && (held.getItem() instanceof BlockItem || held.getItem() instanceof BucketItem || held.is(Items.FLINT_AND_STEEL)) && !level.getBlockState(hit.getBlockPos()).is(MagusBlocks.SIGNPOST)) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
	}

	public static boolean here(Level level) {
		return level.dimension() == LEVEL;
	}

	private static boolean inside(BlockPos middle, Vec3 at, double wide) {
		return Math.hypot(at.x - middle.getX() - 0.5, at.z - middle.getZ() - 0.5) < wide;
	}

	/** The bits that nobody gets to dig up. */
	public static boolean hers(Level level, BlockPos pos) {
		Vec3 at = Vec3.atCenterOf(pos);
		return here(level) && (inside(Roads.market(), at, Roads.MARKET + 1) || inside(Roads.court(), at, Roads.COURT + 1) || inside(new BlockPos(Roads.middle(0), 0, Roads.middle(0)), at, 30));
	}

	/** Nobody picks a fight in the market. It's the only rule, and it was the first one. */
	public static boolean safe(LivingEntity who) {
		return here(who.level()) && inside(Roads.market(), who.position(), Roads.MARKET);
	}

	public static boolean found(Player player) {
		return player.getAttachedOrElse(FOUND, false);
	}

	/** Whether they've been let off. */
	public static boolean trusted(Player player) {
		return player.getAttachedOrElse(SEALED, false);
	}

	public static boolean seal(ServerPlayer player) {
		return !Boolean.TRUE.equals(player.setAttached(SEALED, true));
	}

	public static int left(Player player) {
		return player.getAttachedOrElse(LEFT, 0);
	}

	public static boolean lacks(Player player, int what) {
		return (left(player) & what) == 0;
	}

	/** Whether the Collector has heard about them. */
	public static boolean summoned(Player player) {
		return left(player) == ALL || player.isCreative();
	}

	/** What somebody's game has been told about where things are. */
	public static List<Integer> plan(Player player) {
		return player.getAttached(PLAN);
	}

	public static BlockPos site(Player player) {
		return player.getAttached(SITE);
	}

	// ------------------------------------------------------------------ getting there

	/** Whether that is somewhere that two paths cross. */
	public static boolean crossroads(Level level, BlockPos pos) {
		if (!level.getBlockState(pos).is(Blocks.DIRT_PATH)) {
			return false;
		}
		for (Direction way : Direction.Plane.HORIZONTAL) {
			for (int i = 1; i <= 3; i++) {
				BlockPos at = pos.relative(way, i);
				if (!level.getBlockState(at).is(Blocks.DIRT_PATH) && !level.getBlockState(at.above()).is(Blocks.DIRT_PATH) && !level.getBlockState(at.below()).is(Blocks.DIRT_PATH)) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean take(ServerPlayer player, Item item) {
		return player.isCreative() || Realms.take(player, item, 1) > 0;
	}

	/** Somebody has held a grimoire over the middle of a crossroads. */
	public static void knock(ServerPlayer player, BlockPos pos) {
		if (here(player.level()) || !player.level().dimensionType().hasSkyLight() || OPENINGS.containsKey(player.getUUID()) || Realms.busy(player)) {
			return;
		}
		if (!crossroads(player.level(), pos)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.crossing.roads").withColor(0xF0D8A0));
			return;
		}
		if (!player.isCreative() && !Gloam.trusted(player)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.crossing.seal").withColor(0xF0D8A0));
			return;
		}
		if (!player.isCreative() && (player.getInventory().countItem(Items.GOLD_NUGGET) == 0 || player.getInventory().countItem(Items.PAPER) == 0 || player.getInventory().countItem(MagusItems.SALT) == 0)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.crossing.leave").withColor(0xF0D8A0));
			return;
		}
		OPENINGS.put(player.getUUID(), new Opening(player.position(), new int[1]));
		MagusNetworking.effect(player.level(), FxKind.CROSSING, player, Vec3.atBottomCenterOf(pos.above()), Vec3.ZERO, 10);
		MagusSounds.play(player.level(), player.position(), MagusSounds.CROSSING_OPEN, 2, 1);
	}

	public static boolean enter(ServerPlayer player) {
		ServerLevel level = player.level().getServer().getLevel(LEVEL);
		if (level == null || here(player.level())) {
			return false;
		}
		Vec3 gate = new Vec3(Roads.middle(0) - 14 + 0.5, Roads.FLOOR, Roads.middle(0) - 14 + 3);
		boolean known = found(player);
		BlockPos market = Roads.market();
		Realms.enter(player, level, known ? new Vec3(market.getX() + 0.5, Roads.FLOOR, market.getZ() + 12.5) : gate, known ? 180 : -45);
		STEPPED.put(player.getUUID(), player.tickCount + 40);
		point(player);
		MagusSounds.play(level, player.position(), MagusSounds.DOOR_STEP, 1.5F, 1);
		player.sendSystemMessage(Component.translatable("message.projectmagus.crossing.arrive").withColor(0xF0D8A0));
		if (!known) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.crossing.look").withStyle(ChatFormatting.GRAY));
		}
		return true;
	}

	public static boolean leave(ServerPlayer player) {
		if (!here(player.level())) {
			return false;
		}
		if (collector() != null && collector.holds(player)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.collector.stay").withColor(0xFF7060));
			return false;
		}
		MagusSounds.play(player.level(), player.position(), MagusSounds.DOOR_STEP, 1.5F, 0.8F);
		Realms.home(player);
		player.removeAttached(SITE);
		return true;
	}

	/** Points the arrow at whatever matters most. */
	static void point(ServerPlayer player) {
		if (!Roads.plan().equals(player.getAttached(PLAN))) {
			player.setAttached(PLAN, Roads.plan());
		}
		BlockPos to = Errands.to(player);
		if (to == null) {
			to = left(player) == ALL && !trusted(player) ? Roads.court() : Roads.market();
		}
		if (!to.equals(player.getAttached(SITE))) {
			player.setAttached(SITE, to);
		}
	}

	// ------------------------------------------------------------------ doors, and signs

	private static Vec3 doorstep(int a, int b) {
		if (Roads.market(a, b)) {
			BlockPos at = Roads.market();
			return new Vec3(at.getX() + 29.5, Roads.FLOOR, at.getZ() - 20 + 2.5);
		}
		return new Vec3(Roads.middle(a) + 14.5, Roads.height(a, b), Roads.middle(b) + 14 - 1.5);
	}

	/** Where the door at that crossroads goes to. */
	public static int[] beyond(int a, int b) {
		int[] to = Roads.through(a, b);
		boolean none = to[0] == 0 && to[1] == 0 || Roads.court(to[0], to[1]) || to[0] == a && to[1] == b;
		return none ? new int[]{Roads.square(Roads.market().getX()), Roads.square(Roads.market().getZ())} : to;
	}

	private static void step(ServerLevel level, ServerPlayer player) {
		BlockState in = level.getBlockState(player.blockPosition());
		boolean out = in.is(MagusBlocks.WAY_OUT);
		if (!out && !in.is(MagusBlocks.WAYWARD_DOOR)) {
			return;
		}
		int ready = STEPPED.getOrDefault(player.getUUID(), 0);
		if (player.tickCount < ready && ready - player.tickCount < 100) {
			return;
		}
		STEPPED.put(player.getUUID(), player.tickCount + 30);
		if (out) {
			leave(player);
			return;
		}
		int[] to = beyond(Roads.square(player.getX()), Roads.square(player.getZ()));
		Vec3 at = doorstep(to[0], to[1]);
		MagusSounds.play(level, player.position(), MagusSounds.DOOR_STEP, 1, 1);
		MagusNetworking.effect(level, FxKind.CROSSING, player, player.position(), Vec3.ZERO, 11);
		boolean market = Roads.market(to[0], to[1]);
		player.teleportTo(level, at.x, at.y, at.z, Set.of(), market ? 45 : 135, 0, true);
		player.resetFallDistance();
		MagusSounds.play(level, at, MagusSounds.DOOR_STEP, 1, 1.15F);
		MagusNetworking.effect(level, FxKind.CROSSING, player, at, Vec3.ZERO, 11);
	}

	/** Straight back to the market, for anybody who has bought one. */
	public static boolean pocket(ServerPlayer player) {
		if (!here(player.level()) || collector() != null && collector.holds(player)) {
			return false;
		}
		BlockPos market = Roads.market();
		MagusNetworking.effect(player.level(), FxKind.CROSSING, player, player.position(), Vec3.ZERO, 11);
		player.teleportTo(player.level(), market.getX() + 0.5, Roads.FLOOR, market.getZ() + 12.5, Set.of(), 180, 0, true);
		player.resetFallDistance();
		MagusSounds.play(player.level(), player.position(), MagusSounds.DOOR_STEP, 1.5F, 1);
		return true;
	}

	static void read(ServerPlayer player, BlockPos pos) {
		if (!here(player.level())) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.signpost.home").withColor(0xE8D2A0));
			return;
		}
		int a = Roads.square(pos.getX()), b = Roads.square(pos.getZ());
		if (Errands.deliver(player, a, b)) {
			return;
		}
		Vec3 from = Vec3.atCenterOf(pos), market = Vec3.atCenterOf(Roads.market());
		player.sendSystemMessage(Component.translatable("message.projectmagus.sign.at", Component.translatable("land.projectmagus." + CrossGenerator.land(a, b).name().toLowerCase(java.util.Locale.ROOT))).withColor(0xE8D2A0));
		if (!Roads.market(a, b)) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.sign.market", Realms.far(from, market), Realms.way(from, market)).withColor(0xC8B890));
		}
		if (summoned(player) && !Roads.court(a, b)) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.sign.court", Realms.far(from, Vec3.atCenterOf(Roads.court())), Realms.way(from, Vec3.atCenterOf(Roads.court()))).withColor(0xD08070));
		}
		if (!Roads.court(a, b) && (a != 0 || b != 0)) {
			int[] to = beyond(a, b);
			Vec3 there = Roads.at(to[0], to[1]);
			player.sendSystemMessage(Component.translatable("message.projectmagus.sign.door", Realms.far(from, there), Realms.way(from, there)).withColor(0xA8C0C8));
		}
	}

	// ------------------------------------------------------------------ her stall

	private static boolean stall(BlockPos pos) {
		return Vec3.atCenterOf(pos).subtract(Market.keeper(Market.WREN)).horizontalDistance() < 4.5 && pos.getY() < Roads.FLOOR + 5;
	}

	private static int offering(Item item) {
		return item == MagusItems.LUCKY_PENNY ? COIN : item == MagusItems.BLANK_CARD ? CARD : item == MagusItems.FIRST_STAMP ? STAMP : 0;
	}

	private static void leaveOn(ServerPlayer player, ItemStack held) {
		int what = offering(held.getItem());
		if (!lacks(player, what)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.stall.twice").withColor(0xE8D2A0));
			return;
		}
		held.consume(1, player);
		int now = left(player) | what;
		player.setAttached(LEFT, now);
		MagusNetworking.effect(player.level(), FxKind.CROSSING, player, Market.keeper(Market.WREN).add(0, 1.4, 0), Vec3.ZERO, 12);
		MagusSounds.play(player.level(), player.position(), MagusSounds.LANTERN_LIT, 1, 1.3F);
		player.sendSystemMessage(Component.translatable("message.projectmagus.stall.left." + (what == COIN ? "coin" : what == CARD ? "card" : "stamp")).withColor(0xF0D8A0));
		if (now == ALL) {
			// She kept the other copy. Somebody notices, a long way down.
			flopfleee.projectmagus.lore.Pages.award(player, flopfleee.projectmagus.lore.Pages.From.STALL);
			player.sendSystemMessage(Component.translatable("message.projectmagus.stall.all").withColor(0xFF8070));
			player.sendSystemMessage(Component.translatable("message.projectmagus.stall.court").withStyle(ChatFormatting.GRAY));
			MagusSounds.play(player.level(), player.position(), MagusSounds.SEAL_SLAM, 2, 0.6F);
		}
		point(player);
	}

	/** For tests, and for anybody who is only looking. */
	public static void leaveAll(ServerPlayer player) {
		player.setAttached(LEFT, ALL);
		point(player);
	}

	// ------------------------------------------------------------------ being there

	private static void tick(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, Opening>> it = OPENINGS.entrySet().iterator(); it.hasNext(); ) {
			var entry = it.next();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			Opening opening = entry.getValue();
			if (player == null || !player.isAlive() || player.position().distanceTo(opening.from) > 3.5) {
				it.remove();
			} else if (++opening.ticks[0] >= OPENING) {
				it.remove();
				if (take(player, Items.GOLD_NUGGET) & take(player, Items.PAPER) & take(player, MagusItems.SALT)) {
					enter(player);
				}
			}
		}
		ServerLevel level = server.getLevel(LEVEL);
		if (level == null || level.players().isEmpty()) {
			return;
		}
		if (level.getGameTime() % 40 == 7) {
			stallkeepers(level);
		}
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (player.isSpectator() || !player.isAlive()) {
				continue;
			}
			step(level, player);
			if (!here(player.level())) {
				continue;
			}
			if (player.getY() < Roads.BOTTOM && !player.isCreative()) {
				fall(level, player);
			}
			Errands.tick(level, player);
			if (player.tickCount % 10 == 0) {
				point(player);
				if (!found(player) && safe(player)) {
					player.setAttached(FOUND, true);
					MagusSounds.play(level, player.position(), MagusSounds.VOW_SWORN, 1.5F, 0.9F);
					Realms.title(player, "crossing.found", 0xFFD080, 0xF0D8A0);
					player.sendSystemMessage(Component.translatable("message.projectmagus.crossing.how").withStyle(ChatFormatting.GRAY));
				}
			}
			if (level.getGameTime() % 20 == 0) {
				collect(level, player);
			}
			if (level.getGameTime() % 40 == 0) {
				populate(level, player);
			}
		}
	}

	/** There isn't a bottom. There's only the rest of it, from above. */
	private static void fall(ServerLevel level, ServerPlayer player) {
		int a = Roads.square(player.getX()), b = Roads.square(player.getZ());
		if (Roads.court(a, b)) {
			a--;
		}
		Vec3 at = Roads.at(a, b);
		player.teleportTo(level, at.x + 2, at.y + 26, at.z + 2, Set.of(), player.getYRot(), player.getXRot(), true);
		player.resetFallDistance();
		player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 130, 0, false, false));
		player.sendOverlayMessage(Component.translatable("hint.projectmagus.crossing.fell").withColor(0xE8D2A0));
	}

	private static void stallkeepers(ServerLevel level) {
		BlockPos market = Roads.market();
		if (level.players().stream().noneMatch(p -> inside(market, p.position(), 90)) || !level.isLoaded(market.offset(30, 0, 30)) || !level.isLoaded(market.offset(-30, 0, -30)) || !level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(market))) {
			return;
		}
		var there = level.getEntitiesOfClass(Stallkeeper.class, new AABB(market).inflate(Roads.MARKET, 12, Roads.MARKET));
		for (int i = 1; i < Market.STALLS; i++) {
			Trade trade = Trade.ALL[i];
			if (there.stream().noneMatch(one -> one.trade() == trade && one.isPersistenceRequired())) {
				Stallkeeper came = Realms.spawn(level, MagusEntities.STALLKEEPER, Market.keeper(i), Market.facing(i));
				if (came != null) {
					came.keep(trade, Market.facing(i));
				}
			}
		}
		if (there.stream().filter(one -> one.trade() == Trade.TRAVELLER).count() < 4) {
			double turn = level.getRandom().nextDouble() * Math.PI * 2;
			Stallkeeper came = Realms.spawn(level, MagusEntities.STALLKEEPER, new Vec3(market.getX() + 0.5 + Math.cos(turn) * 17, Roads.FLOOR, market.getZ() + 0.5 + Math.sin(turn) * 17), 0);
			if (came != null) {
				came.trade(Trade.TRAVELLER);
			}
		}
	}

	private static void populate(ServerLevel level, ServerPlayer player) {
		var random = level.getRandom();
		if (level.getEntitiesOfClass(RoadMob.class, player.getBoundingBox().inflate(70, 40, 70)).size() >= CROWD) {
			return;
		}
		boolean peaceful = level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL;
		int pa = Roads.square(player.getX()), pb = Roads.square(player.getZ());
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				int a = pa + i, b = pb + j;
				long key = (long) a << 32 ^ b & 0xFFFFFFFFL;
				if (level.getGameTime() - RESTED.getOrDefault(key, -99999L) < 20 * 60 * 5) {
					continue;
				}
				Vec3 middle = Roads.at(a, b);
				double far = player.position().subtract(middle).horizontalDistance();
				if (far < 20 || far > 112 || !level.isLoaded(BlockPos.containing(middle))) {
					continue;
				}
				RESTED.put(key, level.getGameTime());
				if (a == 0 && b == 0 || Roads.market(a, b) || Roads.court(a, b)) {
					continue;
				}
				// A troll, if that's the sort of bridge it is.
				for (int side = 0; side < 2; side++) {
					if (!peaceful && Roads.hash(a, b, 60 + side) % 5 == 0) {
						double x = middle.x + (side == 0 ? Roads.SQUARE / 2.0 - 3 : 0), z = middle.z + (side == 1 ? Roads.SQUARE / 2.0 - 3 : 0);
						BlockPos at = Realms.footing(level, Mth.floor(x), (int) middle.y, Mth.floor(z), 12);
						if (at != null && level.getEntitiesOfClass(RoadMob.class, new AABB(at).inflate(12)).isEmpty()) {
							Realms.spawn(level, MagusEntities.TOLL_TROLL, Vec3.atBottomCenterOf(at), 0);
						}
					}
				}
				int what = random.nextInt(10);
				for (int n = 0; n < (what < 4 ? 2 + random.nextInt(2) : what < 7 ? 1 + random.nextInt(2) : 1); n++) {
					double turn = random.nextDouble() * Math.PI * 2, out = 5 + random.nextInt(8);
					BlockPos at = Realms.footing(level, Mth.floor(middle.x + Math.cos(turn) * out), (int) middle.y, Mth.floor(middle.z + Math.sin(turn) * out), 5);
					if (at == null) {
						continue;
					}
					Vec3 on = Vec3.atBottomCenterOf(at);
					if (what < 4 && !peaceful) {
						Realms.spawn(level, MagusEntities.FOOTPAD, on, 0);
					} else if (what < 7 && !peaceful) {
						Realms.spawn(level, MagusEntities.BAILIFF, on, 0);
					} else if (what < 9) {
						PackSnail snail = Realms.spawn(level, MagusEntities.PACK_SNAIL, on, random.nextFloat() * 360);
					} else {
						Stallkeeper came = Realms.spawn(level, MagusEntities.STALLKEEPER, on, 0);
						if (came != null) {
							came.trade(Trade.TRAVELLER);
						}
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ him

	public static CollectorEntity collector() {
		return collector == null || collector.isRemoved() ? null : collector;
	}

	private static void collect(ServerLevel level, ServerPlayer player) {
		if (collector() == null && level.getGameTime() >= again && summoned(player) && inside(Roads.court(), player.position(), 20) && Math.abs(player.getY() - Roads.FLOOR) < 6) {
			place(level, player);
		}
	}

	private static void place(ServerLevel level, ServerPlayer player) {
		for (CollectorEntity stray : level.getEntitiesOfClass(CollectorEntity.class, new AABB(Roads.court()).inflate(60))) {
			stray.discard();
		}
		collector = MagusEntities.COLLECTOR.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
		collector.call(player);
		level.addFreshEntity(collector);
	}

	public static void beaten(CollectorEntity him) {
		if (him == collector) {
			collector = null;
			again = him.level().getGameTime() + MENDED;
		}
	}

	public static void gone(CollectorEntity him) {
		if (him == collector) {
			collector = null;
			again = him.level().getGameTime() + 100;
		}
	}

	private static boolean to(ServerPlayer player, BlockPos middle, int south) {
		ServerLevel level = player.level().getServer().getLevel(LEVEL);
		if (level == null || Realms.busy(player) || !here(player.level()) && !enter(player)) {
			return false;
		}
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				level.getChunk((middle.getX() >> 4) + x, (middle.getZ() >> 4) + z);
			}
		}
		player.teleportTo(level, middle.getX() + 0.5, Roads.FLOOR, middle.getZ() + south + 0.5, Set.of(), 180, 0, true);
		player.resetFallDistance();
		return true;
	}

	public static boolean visit(ServerPlayer player) {
		if (!to(player, Roads.court(), 15)) {
			return false;
		}
		again = 0;
		player.setAttached(LEFT, ALL);
		if (collector() == null) {
			place(player.level(), player);
		}
		return true;
	}

	public static boolean market(ServerPlayer player) {
		return to(player, Roads.market(), 12);
	}
}
