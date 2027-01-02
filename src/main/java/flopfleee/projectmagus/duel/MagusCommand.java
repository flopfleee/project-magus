package flopfleee.projectmagus.duel;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import flopfleee.projectmagus.MagusConfig;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Mastery;
import flopfleee.projectmagus.item.DummyItem;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;

public final class MagusCommand {
	private MagusCommand() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
				Commands.literal("magus")
						.then(arena())
						.then(op("duel")
								.then(Commands.literal("watch").executes(c -> watch(c, true))
										.then(Commands.literal("freecam").executes(c -> watch(c, false))))
								.then(Commands.literal("showcase").executes(c -> showcase(c, true))
										.then(Commands.literal("freecam").executes(c -> showcase(c, false))))
								.then(Commands.literal("play").executes(c -> spar(c, null)))
								.then(Commands.literal("players")
										.then(Commands.argument("player1", EntityArgument.player())
												.then(Commands.argument("player2", EntityArgument.player()).executes(MagusCommand::players)))))
						.then(op("spar").executes(c -> spar(c, Difficulty.MEDIUM))
								.then(Commands.literal("easy").executes(c -> spar(c, Difficulty.EASY)))
								.then(Commands.literal("medium").executes(c -> spar(c, Difficulty.MEDIUM)))
								.then(Commands.literal("hard").executes(c -> spar(c, Difficulty.HARD))))
						.then(op("god").executes(c -> god(c, Difficulty.MEDIUM))
								.then(Commands.literal("easy").executes(c -> god(c, Difficulty.EASY)))
								.then(Commands.literal("medium").executes(c -> god(c, Difficulty.MEDIUM)))
								.then(Commands.literal("hard").executes(c -> god(c, Difficulty.HARD)))
								.then(Commands.literal("watch").executes(c -> {
									GodBout.begin(c.getSource().getPlayerOrException());
									return 1;
								}))
								.then(Commands.literal("banish").executes(MagusCommand::banish)))
						.then(op("dummy").executes(MagusCommand::dummy))
						.then(op("stop").executes(c -> {
							int stopped = DuelManager.stopAll();
							c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.stopped", stopped), false);
							return stopped;
						}))
						.then(op("learn")
								.then(Commands.argument("spell", StringArgumentType.word())
										.suggests((c, builder) -> {
											builder.suggest("all");
											return SharedSuggestionProvider.suggest(java.util.Arrays.stream(Spell.ALL).filter(s -> !s.isUltimate() && !s.isGiven()).map(Spell::id), builder);
										})
										.executes(c -> learn(c, List.of(c.getSource().getPlayerOrException())))
										.then(Commands.argument("targets", EntityArgument.players()).executes(c -> learn(c, EntityArgument.getPlayers(c, "targets"))))))
						.then(ladder(op("ladder")))
						.then(school(op("school")))
						.then(dark(op("dark")))
						.then(light(op("light")))
						.then(op("gloaming").executes(c -> flopfleee.projectmagus.gloam.Gloam.enter(c.getSource().getPlayerOrException()) ? 1 : 0)
								.then(Commands.literal("leave").executes(c -> flopfleee.projectmagus.gloam.Gloam.leave(c.getSource().getPlayerOrException()) ? 1 : 0))
								.then(Commands.literal("lodge").executes(c -> flopfleee.projectmagus.gloam.Gloam.lodge(c.getSource().getPlayerOrException()) ? 1 : 0))
								.then(Commands.literal("boss").executes(c -> flopfleee.projectmagus.gloam.Gloam.visit(c.getSource().getPlayerOrException()) ? 1 : 0))
								.then(Commands.literal("hunt").executes(c -> {
									ServerPlayer hunted = c.getSource().getPlayerOrException();
									if (!flopfleee.projectmagus.gloam.Gloam.here(hunted.level())) {
										return 0;
									}
									flopfleee.projectmagus.gloam.Hunt.call(hunted.level(), hunted);
									return 1;
								}))
								.then(Commands.literal("tracks").executes(c -> {
									ServerPlayer tracker = c.getSource().getPlayerOrException();
									return flopfleee.projectmagus.gloam.Gloam.here(tracker.level()) && flopfleee.projectmagus.gloam.Tracks.begin(tracker.level(), tracker) ? 1 : 0;
								})))
						.then(op("stair").executes(c -> flopfleee.projectmagus.stair.Stair.visit(c.getSource().getPlayerOrException()) ? 1 : 0)
								.then(Commands.literal("leave").executes(c -> flopfleee.projectmagus.stair.Stair.leave(c.getSource().getPlayerOrException()) ? 1 : 0)))
						.then(op("hour").executes(c -> flopfleee.projectmagus.hour.Hour.enter(c.getSource().getPlayerOrException()) ? 1 : 0)
								.then(Commands.literal("leave").executes(c -> flopfleee.projectmagus.hour.Hour.leave(c.getSource().getPlayerOrException()) ? 1 : 0))
								.then(Commands.literal("clock").executes(c -> flopfleee.projectmagus.hour.Hour.clock(c.getSource().getPlayerOrException()) ? 1 : 0))
								.then(Commands.literal("colossus").executes(c -> flopfleee.projectmagus.hour.Hour.colossus(c.getSource().getPlayerOrException()) ? 1 : 0))
								.then(Commands.literal("boss").executes(c -> flopfleee.projectmagus.hour.Hour.visit(c.getSource().getPlayerOrException()) ? 1 : 0)))
						.then(op("crossing").executes(c -> flopfleee.projectmagus.crossing.Crossing.enter(c.getSource().getPlayerOrException()) ? 1 : 0)
								.then(Commands.literal("leave").executes(c -> flopfleee.projectmagus.crossing.Crossing.leave(c.getSource().getPlayerOrException()) ? 1 : 0))
								.then(Commands.literal("market").executes(c -> flopfleee.projectmagus.crossing.Crossing.market(c.getSource().getPlayerOrException()) ? 1 : 0))
								.then(Commands.literal("boss").executes(c -> flopfleee.projectmagus.crossing.Crossing.visit(c.getSource().getPlayerOrException()) ? 1 : 0)))
						.then(op("kiln").then(Commands.literal("volcano").executes(c -> volcano(c, false))).then(Commands.literal("erupt").executes(c -> volcano(c, true)))
								.then(Commands.literal("boss").executes(c -> flopfleee.projectmagus.kiln.Kiln.visit(c.getSource().getPlayerOrException()) ? 1 : 0))
								.executes(c -> flopfleee.projectmagus.kiln.Kiln.enter(c.getSource().getPlayerOrException()) ? 1 : 0)
								.then(Commands.literal("leave").executes(c -> flopfleee.projectmagus.kiln.Kiln.leave(c.getSource().getPlayerOrException()) ? 1 : 0)))
						.then(op("points")
								.then(Commands.argument("amount", IntegerArgumentType.integer(-1000, 1000)).executes(c -> points(c, List.of(c.getSource().getPlayerOrException())))
										.then(Commands.argument("targets", EntityArgument.players()).executes(c -> points(c, EntityArgument.getPlayers(c, "targets"))))))
						.then(op("respec").executes(c -> respec(c, List.of(c.getSource().getPlayerOrException())))
								.then(Commands.argument("targets", EntityArgument.players()).executes(c -> respec(c, EntityArgument.getPlayers(c, "targets")))))
						.then(op("reload").executes(c -> {
							MagusConfig.load();
							c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.reloaded"), true);
							return 1;
						}))
						// Dev features: free casting, and everything unlocked. Safe to delete this branch for a release.
						.then(op("dev")
								.then(Commands.literal("nocooldowns").executes(MagusCommand::noCooldowns))
								.then(Commands.literal("unlockall").executes(MagusCommand::unlockAll)))));
	}

	/** Everything but the 2D mode changes the world or somebody's spells, so it is for operators. */
	private static LiteralArgumentBuilder<CommandSourceStack> op(String name) {
		return Commands.literal(name).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
	}

	/** Who has asked whom for a 2D match, and when. */
	private static final Map<UUID, Challenge> CHALLENGES = new HashMap<>();

	private record Challenge(UUID from, long until, boolean ranked) {
	}

	private static LiteralArgumentBuilder<CommandSourceStack> arena() {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("2d").requires(source -> MagusConfig.get().anyoneCanFight2d || Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(source))
				.executes(c -> versus(c, Difficulty.MEDIUM, null));
		for (Difficulty difficulty : Difficulty.values()) {
			root.then(themes(Commands.literal(difficulty.id()).executes(c -> versus(c, difficulty, null)), (c, theme) -> versus(c, difficulty, theme)));
		}
		root.then(themes(Commands.literal("watch").executes(c -> watch2d(c, null)), MagusCommand::watch2d));
		LiteralArgumentBuilder<CommandSourceStack> dummy = Commands.literal("dummy").executes(c -> started(c, Match2D.practice(c.getSource().getPlayerOrException(), null, null)));
		for (Practice.Drill drill : Practice.Drill.values()) {
			dummy.then(Commands.literal(drill.id()).executes(c -> started(c, Match2D.practice(c.getSource().getPlayerOrException(), drill, null))));
		}
		root.then(themes(dummy, (c, theme) -> started(c, Match2D.practice(c.getSource().getPlayerOrException(), null, theme))));
		root.then(Commands.literal("stop").executes(c -> {
			ServerPlayer player = c.getSource().getPlayerOrException();
			boolean busy = DuelManager.match(player) != null;
			if (busy) {
				DuelManager.stopInvolving(player);
				DuelManager.stopWatchedBy(player);
			} else {
				c.getSource().sendFailure(Component.translatable("commands.projectmagus.2d.not_fighting"));
			}
			return busy ? 1 : 0;
		}));
		root.then(Commands.literal("accept").executes(MagusCommand::accept));
		root.then(Commands.argument("player", EntityArgument.player()).executes(c -> challenge(c, true))
				.then(Commands.literal("friendly").executes(c -> challenge(c, false))));
		root.then(Commands.literal("ranks").executes(c -> {
			flopfleee.projectmagus.net.MagusNetworking.ladder(c.getSource().getPlayerOrException(), true);
			return 1;
		}));
		return root;
	}

	private interface OnStage {
		int run(CommandContext<CommandSourceStack> c, Stage.Theme theme) throws CommandSyntaxException;
	}

	private static LiteralArgumentBuilder<CommandSourceStack> themes(LiteralArgumentBuilder<CommandSourceStack> node, OnStage action) {
		for (Stage.Theme theme : Stage.Theme.values()) {
			node.then(Commands.literal(theme.id()).executes(c -> action.run(c, theme)));
		}
		return node;
	}

	private static int started(CommandContext<CommandSourceStack> c, Match2D match) {
		if (match == null) {
			c.getSource().sendFailure(Component.translatable("commands.projectmagus.2d.no_stage"));
			return 0;
		}
		if (match.phase() == Match2D.Phase.LOADING && match.select() == null && match.practice() == null && !match.watchedBy(c.getSource().getPlayer())) {
			match.choosing(); // but not for a dummy, which there isn't any waiting about for
		}
		return 1;
	}

	private static int versus(CommandContext<CommandSourceStack> c, Difficulty difficulty, Stage.Theme theme) throws CommandSyntaxException {
		return started(c, Match2D.versus(c.getSource().getPlayerOrException(), difficulty, theme));
	}

	private static int watch2d(CommandContext<CommandSourceStack> c, Stage.Theme theme) throws CommandSyntaxException {
		return started(c, Match2D.watch(c.getSource().getPlayerOrException(), theme));
	}

	private static int challenge(CommandContext<CommandSourceStack> c, boolean wanted) throws CommandSyntaxException {
		ServerPlayer from = c.getSource().getPlayerOrException();
		ServerPlayer to = EntityArgument.getPlayer(c, "player");
		if (from == to || !from.canHarmPlayer(to)) {
			c.getSource().sendFailure(Component.translatable(from == to ? "commands.projectmagus.2d.yourself" : "commands.projectmagus.2d.no_pvp"));
			return 0;
		}
		boolean ranked = wanted && MagusConfig.get().rankedDuels;
		CHALLENGES.put(to.getUUID(), new Challenge(from.getUUID(), System.currentTimeMillis() + 60_000, ranked));
		to.sendSystemMessage(Component.translatable(ranked ? "commands.projectmagus.2d.challenged.ranked" : "commands.projectmagus.2d.challenged", from.getDisplayName()).append(" ")
				.append(Component.translatable("commands.projectmagus.2d.accept").withStyle(style -> style.withColor(net.minecraft.ChatFormatting.GREEN).withUnderlined(true).withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/magus 2d accept")))));
		c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.2d.sent", to.getName()), false);
		return 1;
	}

	private static int accept(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer to = c.getSource().getPlayerOrException();
		Challenge challenge = CHALLENGES.remove(to.getUUID());
		ServerPlayer from = challenge == null || System.currentTimeMillis() > challenge.until ? null : c.getSource().getServer().getPlayerList().getPlayer(challenge.from);
		if (from == null || !from.isAlive()) {
			c.getSource().sendFailure(Component.translatable("commands.projectmagus.2d.nobody"));
			return 0;
		}
		return started(c, Match2D.versus(from, to, null, challenge.ranked));
	}

	private static int watch(CommandContext<CommandSourceStack> c, boolean cinematic) throws CommandSyntaxException {
		ExhibitionBout.begin(c.getSource().getPlayerOrException(), cinematic);
		return 1;
	}

	private static int showcase(CommandContext<CommandSourceStack> c, boolean cinematic) throws CommandSyntaxException {
		ScriptedDuel.demo(c.getSource().getPlayerOrException(), cinematic);
		return 1;
	}

	private static int god(CommandContext<CommandSourceStack> c, Difficulty difficulty) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		if (player.level().getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
			c.getSource().sendFailure(Component.translatable("hint.projectmagus.effigy.peaceful"));
			return 0;
		}
		GodBout.summon(player.level(), player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(16)), player.getYRot() + 180, difficulty);
		c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.god", difficulty.title()), false);
		return 1;
	}

	private static int banish(CommandContext<CommandSourceStack> c) {
		int gone = 0;
		for (var god : c.getSource().getLevel().getEntities(flopfleee.projectmagus.entity.MagusEntities.NOCTHAROTH, e -> true)) {
			god.banish();
			gone++;
		}
		int count = gone;
		c.getSource().sendSuccess(() -> Component.translatable(count == 0 ? "commands.projectmagus.god.none" : "commands.projectmagus.god.banished"), false);
		return gone;
	}

	private static int dummy(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		DummyItem.place(player.level(), SpellActions.ground(player.level(), player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(3)), 6), player.getYRot() + 180);
		c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.dummy"), false);
		return 1;
	}

	private static int spar(CommandContext<CommandSourceStack> c, Difficulty difficulty) throws CommandSyntaxException {
		SparringBout.begin(c.getSource().getPlayerOrException(), difficulty);
		c.getSource().sendSuccess(() -> difficulty == null ? Component.translatable("commands.projectmagus.play") : Component.translatable("commands.projectmagus.spar", difficulty.title()), false);
		return 1;
	}

	private static int players(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer first = EntityArgument.getPlayer(c, "player1");
		ServerPlayer second = EntityArgument.getPlayer(c, "player2");
		double distance = first.distanceTo(second);
		if (first == second || first.level() != second.level() || distance < 7 || distance > 18) {
			c.getSource().sendFailure(Component.translatable("commands.projectmagus.players_distance"));
			return 0;
		}
		ServerPlayer source = c.getSource().getPlayer();
		ScriptedDuel.withPlayers(first, second, source == null || source == first || source == second ? List.of() : List.of(source));
		return 1;
	}

	private static LiteralArgumentBuilder<CommandSourceStack> ladder(LiteralArgumentBuilder<CommandSourceStack> node) {
		return node.then(Commands.literal("clear").executes(c -> forget(c, null))
						.then(Commands.argument("player", EntityArgument.player()).executes(c -> forget(c, EntityArgument.getPlayer(c, "player").getUUID()))))
				.then(Commands.literal("set").then(Commands.argument("player", EntityArgument.player()).then(Commands.argument("rating", IntegerArgumentType.integer(0, 9999)).executes(c -> {
					ServerPlayer player = EntityArgument.getPlayer(c, "player");
					Ladder ladder = Ladder.of(c.getSource().getServer());
					ladder.set(player.getUUID(), player.getGameProfile().name(), IntegerArgumentType.getInteger(c, "rating"));
					ladder.show(c.getSource().getServer());
					c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.ladder.set", player.getDisplayName(), IntegerArgumentType.getInteger(c, "rating")), true);
					return 1;
				}))));
	}

	private static int forget(CommandContext<CommandSourceStack> c, UUID who) {
		Ladder ladder = Ladder.of(c.getSource().getServer());
		int gone = ladder.forget(who);
		ladder.show(c.getSource().getServer());
		c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.ladder.cleared", gone), true);
		return gone;
	}

	private static LiteralArgumentBuilder<CommandSourceStack> school(LiteralArgumentBuilder<CommandSourceStack> node) {
		for (flopfleee.projectmagus.magic.School school : flopfleee.projectmagus.magic.School.ALL) {
			node.then(Commands.literal(school.id()).executes(c -> join(c, school, List.of(c.getSource().getPlayerOrException())))
					.then(Commands.argument("targets", EntityArgument.players()).executes(c -> join(c, school, EntityArgument.getPlayers(c, "targets")))));
		}
		node.then(Commands.literal("none").executes(c -> join(c, null, List.of(c.getSource().getPlayerOrException()))));
		// Dev feature: a full meter, to try them out with.
		node.then(Commands.literal("charge").executes(c -> {
			CasterState state = SpellEngine.state(c.getSource().getPlayerOrException());
			state.fervour = flopfleee.projectmagus.magic.School.FULL;
			state.dirty = true;
			c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.school.charge"), true);
			return 1;
		}));
		return node;
	}

	/** Dev features, all of them: trying out the dark arts without having to bleed for it. */
	private static LiteralArgumentBuilder<CommandSourceStack> dark(LiteralArgumentBuilder<CommandSourceStack> node) {
		LiteralArgumentBuilder<CommandSourceStack> pact = Commands.literal("pact");
		for (flopfleee.projectmagus.magic.Pact each : flopfleee.projectmagus.magic.Pact.ALL) {
			pact.then(Commands.literal(each.id()).executes(c -> {
				boolean sworn = flopfleee.projectmagus.magic.Damnation.promise(c.getSource().getPlayerOrException(), each);
				c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.dark." + (sworn ? "sworn" : "full"), each.title()), true);
				return sworn ? 1 : 0;
			}));
		}
		return node.then(pact)
				.then(Commands.literal("shards").then(Commands.argument("amount", IntegerArgumentType.integer(1, 64)).executes(c -> {
					ServerPlayer player = c.getSource().getPlayerOrException();
					ItemStack shards = new ItemStack(flopfleee.projectmagus.item.MagusItems.HELL_SHARD, IntegerArgumentType.getInteger(c, "amount"));
					if (!player.getInventory().add(shards)) {
						player.drop(shards, false, net.minecraft.util.Prediction.SERVER_ONLY);
					}
					var now = flopfleee.projectmagus.magic.Damnation.of(player);
					if (!now.touched()) {
						flopfleee.projectmagus.magic.Damnation.set(player, now.stained(4)); // or there would be no page to spend them on
					}
					return 1;
				})))
				.then(Commands.literal("corruption").then(Commands.argument("amount", IntegerArgumentType.integer(0, 100)).executes(c -> {
					ServerPlayer player = c.getSource().getPlayerOrException();
					var before = flopfleee.projectmagus.magic.Damnation.of(player);
					flopfleee.projectmagus.magic.Damnation.set(player, before.heated(0).stained(IntegerArgumentType.getInteger(c, "amount")));
					flopfleee.projectmagus.magic.Damnation.tip(player, before);
					return 1;
				})))
				.then(Commands.literal("hell").executes(c -> flopfleee.projectmagus.hell.Hell.claim(c.getSource().getPlayerOrException()) ? 1 : 0)
						.then(Commands.literal("leave").executes(c -> flopfleee.projectmagus.hell.Hell.release(c.getSource().getPlayerOrException()) ? 1 : 0)
								.then(Commands.argument("targets", EntityArgument.players()).executes(c -> (int) EntityArgument.getPlayers(c, "targets").stream().filter(flopfleee.projectmagus.hell.Hell::release).count()))))
				.then(Commands.literal("master").executes(c -> {
					flopfleee.projectmagus.magic.Damnation.master(c.getSource().getPlayerOrException());
					return 1;
				}))
				.then(Commands.literal("cleanse").executes(c -> {
					flopfleee.projectmagus.magic.Damnation.cleanse(c.getSource().getPlayerOrException());
					c.getSource().sendSuccess(() -> Component.translatable("message.projectmagus.blood.cleansed"), true);
					return 1;
				}));
	}

	/** Dev features, like the ones for the dark. */
	private static LiteralArgumentBuilder<CommandSourceStack> light(LiteralArgumentBuilder<CommandSourceStack> node) {
		LiteralArgumentBuilder<CommandSourceStack> vow = Commands.literal("vow");
		LiteralArgumentBuilder<CommandSourceStack> breaks = Commands.literal("break");
		for (flopfleee.projectmagus.magic.Vow each : flopfleee.projectmagus.magic.Vow.ALL) {
			vow.then(Commands.literal(each.id()).executes(c -> {
				boolean sworn = flopfleee.projectmagus.magic.Grace.swear(c.getSource().getPlayerOrException(), each);
				c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.light." + (sworn ? "sworn" : "full"), each.title()), true);
				return sworn ? 1 : 0;
			}));
			breaks.then(Commands.literal(each.id()).executes(c -> {
				flopfleee.projectmagus.magic.Grace.breaks(c.getSource().getPlayerOrException(), each);
				return 1;
			}));
		}
		return node.then(vow).then(breaks)
				.then(Commands.literal("grace").then(Commands.argument("amount", IntegerArgumentType.integer(0, 100)).executes(c -> {
					ServerPlayer player = c.getSource().getPlayerOrException();
					var now = flopfleee.projectmagus.magic.Grace.of(player);
					float to = IntegerArgumentType.getInteger(c, "amount");
					flopfleee.projectmagus.magic.Grace.set(player, now.at(Math.min(to, now.grace())));
					flopfleee.projectmagus.magic.Grace.earn(player, to - Math.min(to, now.grace()));
					return 1;
				})))
				.then(Commands.literal("heaven").executes(c -> flopfleee.projectmagus.heaven.Heaven.ascend(c.getSource().getPlayerOrException()) ? 1 : 0)
						.then(Commands.literal("leave").executes(c -> flopfleee.projectmagus.heaven.Heaven.release(c.getSource().getPlayerOrException()) ? 1 : 0)))
				.then(Commands.literal("bless").executes(c -> {
					flopfleee.projectmagus.magic.Grace.bless(c.getSource().getPlayerOrException());
					return 1;
				}))
				.then(Commands.literal("forsake").executes(c -> {
					flopfleee.projectmagus.magic.Grace.forsake(c.getSource().getPlayerOrException());
					return 1;
				}));
	}

	private static int join(CommandContext<CommandSourceStack> c, flopfleee.projectmagus.magic.School school, Collection<ServerPlayer> targets) {
		targets.forEach(player -> flopfleee.projectmagus.magic.School.set(player, school, true));
		c.getSource().sendSuccess(() -> school == null ? Component.translatable("commands.projectmagus.school.none", targets.size()) : Component.translatable("commands.projectmagus.school.joined", targets.size(), school.title()), true);
		return targets.size();
	}

	private static int learn(CommandContext<CommandSourceStack> c, Collection<ServerPlayer> targets) {
		String name = StringArgumentType.getString(c, "spell");
		Spell spell = Spell.byId(name);
		if (spell == null && !name.equals("all")) {
			c.getSource().sendFailure(Component.translatable("commands.projectmagus.unknown_spell", name));
			return 0;
		}
		for (ServerPlayer player : targets) {
			Spellbook book = Spellbook.of(player);
			for (Spell each : spell == null ? Spell.ALL : new Spell[] {spell}) {
				book = book.learn(each);
			}
			if (spell != null && spell.needsRelic()) {
				relic(player, spell); // can't be learnt, so hand over the object instead
			}
			Spellbook.set(player, book);
		}
		c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.learnt", name, targets.size()), true);
		return targets.size();
	}

	private static void relic(ServerPlayer player, Spell spell) {
		ItemStack relic = new ItemStack(flopfleee.projectmagus.item.MagusItems.RELICS.get(spell));
		if (!player.getInventory().contains(relic) && !player.getInventory().add(relic)) {
			player.drop(relic, false, net.minecraft.util.Prediction.SERVER_ONLY);
		}
	}

	/** Goes to the nearest volcano that has any life in it, or sets it off. */
	private static int volcano(CommandContext<CommandSourceStack> c, boolean erupt) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		if (!(player.level().getChunkSource().getGenerator() instanceof flopfleee.projectmagus.kiln.KilnGenerator ground)) {
			c.getSource().sendFailure(Component.translatable("commands.projectmagus.kiln.nowhere"));
			return 0;
		}
		var nearest = ground.volcanoes(player.getBlockX(), player.getBlockZ(), 1200).stream()
				.filter(v -> v.state() != flopfleee.projectmagus.kiln.Volcano.State.EXTINCT && v.size() != flopfleee.projectmagus.kiln.Volcano.Size.MOULD)
				.min(java.util.Comparator.comparingDouble(v -> v.from(player.getX(), player.getZ()))).orElse(null);
		if (nearest == null) {
			return 0;
		}
		if (erupt) {
			return flopfleee.projectmagus.kiln.Volcanoes.wake(player.level(), nearest, false) ? 1 : 0;
		}
		double a = nearest.angle() + 0.5, far = nearest.size().wide + 8;
		int x = (int) (nearest.x() + Math.cos(a) * far), z = (int) (nearest.z() + Math.sin(a) * far);
		player.level().getChunk(x >> 4, z >> 4);
		player.teleportTo(player.level(), x + 0.5, player.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z), z + 0.5, java.util.Set.of(), (float) Math.toDegrees(Math.atan2(-(nearest.x() - x), nearest.z() - z)), -12, true);
		return 1;
	}

	private static int points(CommandContext<CommandSourceStack> c, Collection<ServerPlayer> targets) {
		int amount = IntegerArgumentType.getInteger(c, "amount");
		targets.forEach(player -> Mastery.set(player, Mastery.of(player).grant(amount)));
		c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.points", amount, targets.size()), true);
		return targets.size();
	}

	private static int respec(CommandContext<CommandSourceStack> c, Collection<ServerPlayer> targets) {
		targets.forEach(player -> Mastery.set(player, Mastery.of(player).refund()));
		c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.respec", targets.size()), true);
		return targets.size();
	}

	private static int unlockAll(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		Spellbook book = Spellbook.of(player);
		for (Spell spell : Spell.ALL) {
			book = book.learn(spell);
		}
		Spellbook.set(player, book);
		flopfleee.projectmagus.item.MagusItems.RELICS.keySet().forEach(spell -> relic(player, spell));
		Mastery.set(player, Mastery.of(player).everything());
		c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.unlockall"), true);
		return 1;
	}

	private static int noCooldowns(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		CasterState state = SpellEngine.state(c.getSource().getPlayerOrException());
		state.freeCasting = !state.freeCasting;
		state.clearCooldowns();
		state.mana = state.maxMana;
		c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.nocooldowns." + (state.freeCasting ? "on" : "off")), true);
		return 1;
	}
}
