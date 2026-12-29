package flopfleee.projectmagus.duel;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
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
import java.util.List;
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
				Commands.literal("magus").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("duel")
								.then(Commands.literal("watch").executes(c -> watch(c, true))
										.then(Commands.literal("freecam").executes(c -> watch(c, false))))
								.then(Commands.literal("showcase").executes(c -> showcase(c, true))
										.then(Commands.literal("freecam").executes(c -> showcase(c, false))))
								.then(Commands.literal("play").executes(c -> spar(c, null)))
								.then(Commands.literal("players")
										.then(Commands.argument("player1", EntityArgument.player())
												.then(Commands.argument("player2", EntityArgument.player()).executes(MagusCommand::players)))))
						.then(Commands.literal("spar").executes(c -> spar(c, Difficulty.MEDIUM))
								.then(Commands.literal("easy").executes(c -> spar(c, Difficulty.EASY)))
								.then(Commands.literal("medium").executes(c -> spar(c, Difficulty.MEDIUM)))
								.then(Commands.literal("hard").executes(c -> spar(c, Difficulty.HARD))))
						.then(Commands.literal("dummy").executes(MagusCommand::dummy))
						.then(Commands.literal("stop").executes(c -> {
							int stopped = DuelManager.stopAll();
							c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.stopped", stopped), false);
							return stopped;
						}))
						.then(Commands.literal("learn")
								.then(Commands.argument("spell", StringArgumentType.word())
										.suggests((c, builder) -> {
											builder.suggest("all");
											return SharedSuggestionProvider.suggest(java.util.Arrays.stream(Spell.ALL).map(Spell::id), builder);
										})
										.executes(c -> learn(c, List.of(c.getSource().getPlayerOrException())))
										.then(Commands.argument("targets", EntityArgument.players()).executes(c -> learn(c, EntityArgument.getPlayers(c, "targets"))))))
						.then(Commands.literal("points")
								.then(Commands.argument("amount", IntegerArgumentType.integer(-1000, 1000)).executes(c -> points(c, List.of(c.getSource().getPlayerOrException())))
										.then(Commands.argument("targets", EntityArgument.players()).executes(c -> points(c, EntityArgument.getPlayers(c, "targets"))))))
						.then(Commands.literal("respec").executes(c -> respec(c, List.of(c.getSource().getPlayerOrException())))
								.then(Commands.argument("targets", EntityArgument.players()).executes(c -> respec(c, EntityArgument.getPlayers(c, "targets")))))
						.then(Commands.literal("reload").executes(c -> {
							MagusConfig.load();
							c.getSource().sendSuccess(() -> Component.translatable("commands.projectmagus.reloaded"), true);
							return 1;
						}))
						// Dev features: free casting, and everything unlocked. Safe to delete this branch for a release.
						.then(Commands.literal("dev")
								.then(Commands.literal("nocooldowns").executes(MagusCommand::noCooldowns))
								.then(Commands.literal("unlockall").executes(MagusCommand::unlockAll)))));
	}

	private static int watch(CommandContext<CommandSourceStack> c, boolean cinematic) throws CommandSyntaxException {
		ExhibitionBout.begin(c.getSource().getPlayerOrException(), cinematic);
		return 1;
	}

	private static int showcase(CommandContext<CommandSourceStack> c, boolean cinematic) throws CommandSyntaxException {
		ScriptedDuel.demo(c.getSource().getPlayerOrException(), cinematic);
		return 1;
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
