package flopfleee.projectmagus.net;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.MagusTree;
import flopfleee.projectmagus.magic.Mastery;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Strikes;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class MagusNetworking {
	private MagusNetworking() {
	}

	/** Client to server: "I pressed the key for this slot". The server decides everything else. */
	public record Cast(int slot, float moveX, float moveZ) implements CustomPacketPayload {
		public static final Type<Cast> TYPE = new Type<>(ProjectMagus.id("cast"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Cast> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeByte(p.slot);
			buf.writeFloat(p.moveX);
			buf.writeFloat(p.moveZ);
		}, buf -> new Cast(buf.readByte(), buf.readFloat(), buf.readFloat()));

		@Override
		public Type<Cast> type() {
			return TYPE;
		}
	}

	/** Client to server: a hand strike, and what was held at the time. */
	public record Strike(Strikes.Press press) implements CustomPacketPayload {
		public static final Type<Strike> TYPE = new Type<>(ProjectMagus.id("strike"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Strike> CODEC = StreamCodec.of((buf, p) -> buf.writeByte((p.press.limb() & 7) << 5 | (p.press.back() ? 1 : 0) | (p.press.low() ? 2 : 0) | (p.press.rush() ? 4 : 0) | (p.press.forward() ? 8 : 0) | (p.press.grab() ? 16 : 0)), buf -> {
			int bits = buf.readByte();
			return new Strike(new Strikes.Press((bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0, (bits & 16) != 0, Math.min(4, bits >> 5 & 7)));
		});

		@Override
		public Type<Strike> type() {
			return TYPE;
		}
	}

	/** Client to server: the block button went down or came up. */
	public record Block(boolean on) implements CustomPacketPayload {
		public static final Type<Block> TYPE = new Type<>(ProjectMagus.id("block"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Block> CODEC = StreamCodec.of((buf, p) -> buf.writeBoolean(p.on), buf -> new Block(buf.readBoolean()));

		@Override
		public Type<Block> type() {
			return TYPE;
		}
	}

	/** Client to server: join a school, or put its robes on or take them off. */
	public record Enrol(int school, boolean robes) implements CustomPacketPayload {
		public static final Type<Enrol> TYPE = new Type<>(ProjectMagus.id("enrol"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Enrol> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeByte(p.school);
			buf.writeBoolean(p.robes);
		}, buf -> new Enrol(buf.readByte(), buf.readBoolean()));

		@Override
		public Type<Enrol> type() {
			return TYPE;
		}
	}

	/** Client to server: the ultimate. */
	public record Unleash() implements CustomPacketPayload {
		public static final Type<Unleash> TYPE = new Type<>(ProjectMagus.id("unleash"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Unleash> CODEC = StreamCodec.unit(new Unleash());

		@Override
		public Type<Unleash> type() {
			return TYPE;
		}
	}

	/** Client to server: spend hell shards. */
	public record Commit(int sin) implements CustomPacketPayload {
		public static final Type<Commit> TYPE = new Type<>(ProjectMagus.id("commit"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Commit> CODEC = StreamCodec.of((buf, p) -> buf.writeByte(p.sin), buf -> new Commit(buf.readByte()));

		@Override
		public Type<Commit> type() {
			return TYPE;
		}
	}

	/** Client to server: ask a circle of blood for something. */
	public record Swear(int circle, int rite) implements CustomPacketPayload {
		public static final Type<Swear> TYPE = new Type<>(ProjectMagus.id("swear"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Swear> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.circle);
			buf.writeByte(p.rite);
		}, buf -> new Swear(buf.readVarInt(), buf.readByte()));

		@Override
		public Type<Swear> type() {
			return TYPE;
		}
	}

	/** Client to server: what they mean to do in a circle of chalk. */
	public record Vowing(int circle, int rite) implements CustomPacketPayload {
		public static final Type<Vowing> TYPE = new Type<>(ProjectMagus.id("vowing"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Vowing> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.circle);
			buf.writeByte(p.rite);
		}, buf -> new Vowing(buf.readVarInt(), buf.readByte()));

		@Override
		public Type<Vowing> type() {
			return TYPE;
		}
	}

	/** Server to client: the chalk circle is ready. */
	public record OpenDawn(int circle) implements CustomPacketPayload {
		public static final Type<OpenDawn> TYPE = new Type<>(ProjectMagus.id("open_dawn"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenDawn> CODEC = StreamCodec.of((buf, p) -> buf.writeVarInt(p.circle), buf -> new OpenDawn(buf.readVarInt()));

		@Override
		public Type<OpenDawn> type() {
			return TYPE;
		}
	}

	/** Server to client: the circle is listening. */
	public record OpenRites(int circle) implements CustomPacketPayload {
		public static final Type<OpenRites> TYPE = new Type<>(ProjectMagus.id("open_rites"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenRites> CODEC = StreamCodec.of((buf, p) -> buf.writeVarInt(p.circle), buf -> new OpenRites(buf.readVarInt()));

		@Override
		public Type<OpenRites> type() {
			return TYPE;
		}
	}

	/** Server to client: what an open eye makes of whoever it is looking at. */
	public record Gaze(int entity, float mana, float maxMana, int next, int[] slots, int[] waits) implements CustomPacketPayload {
		public static final Type<Gaze> TYPE = new Type<>(ProjectMagus.id("gaze"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Gaze> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.entity);
			buf.writeFloat(p.mana);
			buf.writeFloat(p.maxMana);
			buf.writeVarInt(p.next);
			buf.writeVarIntArray(p.slots);
			buf.writeVarIntArray(p.waits);
		}, buf -> new Gaze(buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarIntArray(16), buf.readVarIntArray(16)));

		@Override
		public Type<Gaze> type() {
			return TYPE;
		}
	}

	/** Server to client: how the card game is going. */
	public record Cards(int state, int card, int last, int pot, int round) implements CustomPacketPayload {
		public static final Type<Cards> TYPE = new Type<>(ProjectMagus.id("cards"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Cards> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeByte(p.state);
			buf.writeByte(p.card);
			buf.writeByte(p.last);
			buf.writeVarInt(p.pot);
			buf.writeByte(p.round);
		}, buf -> new Cards(buf.readByte(), buf.readByte(), buf.readByte(), buf.readVarInt(), buf.readByte()));

		@Override
		public Type<Cards> type() {
			return TYPE;
		}
	}

	/** Client to server: something said at the card table. */
	public record CardsDo(int what, int stake) implements CustomPacketPayload {
		public static final Type<CardsDo> TYPE = new Type<>(ProjectMagus.id("cards_do"));
		public static final StreamCodec<RegistryFriendlyByteBuf, CardsDo> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeByte(p.what);
			buf.writeByte(p.stake);
		}, buf -> new CardsDo(buf.readByte(), buf.readByte()));

		@Override
		public Type<CardsDo> type() {
			return TYPE;
		}
	}

	/** Client to server: pushing back in a clash. */
	public record Push() implements CustomPacketPayload {
		public static final Type<Push> TYPE = new Type<>(ProjectMagus.id("push"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Push> CODEC = StreamCodec.unit(new Push());

		@Override
		public Type<Push> type() {
			return TYPE;
		}
	}

	/** Client to server: use the breaker. */
	public record BreakOut() implements CustomPacketPayload {
		public static final Type<BreakOut> TYPE = new Type<>(ProjectMagus.id("break_out"));
		public static final StreamCodec<RegistryFriendlyByteBuf, BreakOut> CODEC = StreamCodec.unit(new BreakOut());

		@Override
		public Type<BreakOut> type() {
			return TYPE;
		}
	}

	/** Client to server: put a spell in a slot. Spell -1 clears it. */
	public record Bind(int slot, int spell) implements CustomPacketPayload {
		public static final Type<Bind> TYPE = new Type<>(ProjectMagus.id("bind"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Bind> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeByte(p.slot);
			buf.writeByte(p.spell);
		}, buf -> new Bind(buf.readByte(), buf.readByte()));

		@Override
		public Type<Bind> type() {
			return TYPE;
		}
	}

	/** Client to server: buy a skill tree node, or switch one you own on or off. */
	public record Study(int node, boolean toggle) implements CustomPacketPayload {
		public static final Type<Study> TYPE = new Type<>(ProjectMagus.id("study"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Study> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.node);
			buf.writeBoolean(p.toggle);
		}, buf -> new Study(buf.readVarInt(), buf.readBoolean()));

		@Override
		public Type<Study> type() {
			return TYPE;
		}
	}

	/** Someone started casting. Everyone nearby plays the animation, and the target gets a warning. */
	public record CastStarted(int caster, int spell, int target, int ticksToImpact) implements CustomPacketPayload {
		public static final Type<CastStarted> TYPE = new Type<>(ProjectMagus.id("cast_started"));
		public static final StreamCodec<RegistryFriendlyByteBuf, CastStarted> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.caster);
			buf.writeByte(p.spell);
			buf.writeVarInt(p.target + 1);
			buf.writeByte(p.ticksToImpact);
		}, buf -> new CastStarted(buf.readVarInt(), buf.readByte(), buf.readVarInt() - 1, buf.readByte()));

		@Override
		public Type<CastStarted> type() {
			return TYPE;
		}
	}

	/** Plays (or with an empty name, stops) a body animation. */
	public record Animate(int entity, String animation) implements CustomPacketPayload {
		public static final Type<Animate> TYPE = new Type<>(ProjectMagus.id("animate"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Animate> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.entity);
			buf.writeUtf(p.animation);
		}, buf -> new Animate(buf.readVarInt(), buf.readUtf()));

		@Override
		public Type<Animate> type() {
			return TYPE;
		}
	}

	/** A one-off visual effect. */
	public record Effect(FxKind kind, int entity, Vec3 pos, Vec3 dir, float power) implements CustomPacketPayload {
		public static final Type<Effect> TYPE = new Type<>(ProjectMagus.id("effect"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Effect> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeEnum(p.kind);
			buf.writeVarInt(p.entity + 1);
			Vec3.STREAM_CODEC.encode(buf, p.pos);
			Vec3.STREAM_CODEC.encode(buf, p.dir);
			buf.writeFloat(p.power);
		}, buf -> new Effect(buf.readEnum(FxKind.class), buf.readVarInt() - 1, Vec3.STREAM_CODEC.decode(buf), Vec3.STREAM_CODEC.decode(buf), buf.readFloat()));

		@Override
		public Type<Effect> type() {
			return TYPE;
		}
	}

	/** Mana and cooldowns, sent only to the player they belong to. */
	public record Status(float mana, float maxMana, int stagger, int hush, boolean empowered, boolean holding, boolean combo, float breaker, float fervour, int devoured, int[] cooldowns) implements CustomPacketPayload {
		public static final Type<Status> TYPE = new Type<>(ProjectMagus.id("status"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Status> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeFloat(p.mana);
			buf.writeFloat(p.maxMana);
			buf.writeVarInt(p.stagger);
			buf.writeVarInt(p.hush);
			buf.writeBoolean(p.empowered);
			buf.writeBoolean(p.holding);
			buf.writeBoolean(p.combo);
			buf.writeFloat(p.breaker);
			buf.writeFloat(p.fervour);
			buf.writeVarInt(p.devoured);
			buf.writeVarIntArray(p.cooldowns);
		}, buf -> new Status(buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarIntArray(256)));

		@Override
		public Type<Status> type() {
			return TYPE;
		}
	}

	/** Tells an attacker how their combo is going. */
	public record Combo(int hits, float damage) implements CustomPacketPayload {
		public static final Type<Combo> TYPE = new Type<>(ProjectMagus.id("combo"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Combo> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.hits);
			buf.writeFloat(p.damage);
		}, buf -> new Combo(buf.readVarInt(), buf.readFloat()));

		@Override
		public Type<Combo> type() {
			return TYPE;
		}
	}

	/** Dev feature: moves the viewer's camera around the scripted duel. */
	public record Cinematic(boolean on, boolean scripted, int first, int second, Vec3 centre, float yaw) implements CustomPacketPayload {
		public static final Type<Cinematic> TYPE = new Type<>(ProjectMagus.id("cinematic"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Cinematic> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeBoolean(p.on);
			buf.writeBoolean(p.scripted);
			buf.writeVarInt(p.first);
			buf.writeVarInt(p.second);
			Vec3.STREAM_CODEC.encode(buf, p.centre);
			buf.writeFloat(p.yaw);
		}, buf -> new Cinematic(buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), Vec3.STREAM_CODEC.decode(buf), buf.readFloat()));

		@Override
		public Type<Cinematic> type() {
			return TYPE;
		}
	}

	/** Starts or ends the 2D view of a match. The first fighter begins on the left. */
	public record Arena(boolean on, int first, int second, Component firstName, Component secondName, Vec3 centre, int halfWidth) implements CustomPacketPayload {
		public static final Arena OFF = new Arena(false, 0, 0, Component.empty(), Component.empty(), Vec3.ZERO, 0);
		public static final Type<Arena> TYPE = new Type<>(ProjectMagus.id("arena"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Arena> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeBoolean(p.on);
			buf.writeVarInt(p.first);
			buf.writeVarInt(p.second);
			ComponentSerialization.STREAM_CODEC.encode(buf, p.firstName);
			ComponentSerialization.STREAM_CODEC.encode(buf, p.secondName);
			Vec3.STREAM_CODEC.encode(buf, p.centre);
			buf.writeVarInt(p.halfWidth);
		}, buf -> new Arena(buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), ComponentSerialization.STREAM_CODEC.decode(buf), ComponentSerialization.STREAM_CODEC.decode(buf), Vec3.STREAM_CODEC.decode(buf), buf.readVarInt()));

		@Override
		public Type<Arena> type() {
			return TYPE;
		}
	}

	/** The state of a 2D match. @param still whether the player being told has to stand still */
	public record ArenaScore(int phase, int clock, int firstWins, int secondWins, boolean still) implements CustomPacketPayload {
		public static final Type<ArenaScore> TYPE = new Type<>(ProjectMagus.id("arena_score"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ArenaScore> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.phase);
			buf.writeVarInt(p.clock);
			buf.writeVarInt(p.firstWins);
			buf.writeVarInt(p.secondWins);
			buf.writeBoolean(p.still);
		}, buf -> new ArenaScore(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));

		@Override
		public Type<ArenaScore> type() {
			return TYPE;
		}
	}

	/** Something done to one of somebody's own variations. @param index one past the end for a new one */
	public record VariationDo(int what, int index, String name, java.util.List<String> slots) implements CustomPacketPayload {
		public static final int SAVE = 0, DELETE = 1, EQUIP = 2;
		public static final Type<VariationDo> TYPE = new Type<>(ProjectMagus.id("variation_do"));
		public static final StreamCodec<RegistryFriendlyByteBuf, VariationDo> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeByte(p.what);
			buf.writeVarInt(p.index);
			buf.writeUtf(p.name, 64);
			buf.writeVarInt(p.slots.size());
			p.slots.forEach(slot -> buf.writeUtf(slot, 64));
		}, buf -> {
			int what = buf.readByte(), index = buf.readVarInt();
			String name = buf.readUtf(64);
			java.util.List<String> slots = new java.util.ArrayList<>();
			for (int i = Math.min(8, buf.readVarInt()); i > 0; i--) {
				slots.add(buf.readUtf(64));
			}
			return new VariationDo(what, index, name, slots);
		});

		@Override
		public Type<VariationDo> type() {
			return TYPE;
		}
	}

	/** Something done on the select screen. */
	public record SelectDo(int what, int at) implements CustomPacketPayload {
		public static final int LOOK = 0, LOCK = 1, UNLOCK = 2, EDIT = 3, BACK = 4, LEAVE = 5;
		public static final Type<SelectDo> TYPE = new Type<>(ProjectMagus.id("select_do"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SelectDo> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeByte(p.what);
			buf.writeVarInt(p.at);
		}, buf -> new SelectDo(buf.readByte(), buf.readVarInt()));

		@Override
		public Type<SelectDo> type() {
			return TYPE;
		}
	}

	/** Everything that one of the two can pick from. Both of them get both. */
	public record SelectList(int side, java.util.List<flopfleee.projectmagus.magic.Variations.Variation> choices) implements CustomPacketPayload {
		public static final Type<SelectList> TYPE = new Type<>(ProjectMagus.id("select_list"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SelectList> CODEC = StreamCodec.composite(
				net.minecraft.network.codec.ByteBufCodecs.VAR_INT, SelectList::side,
				flopfleee.projectmagus.magic.Variations.Variation.STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list()), SelectList::choices, SelectList::new);

		@Override
		public Type<SelectList> type() {
			return TYPE;
		}
	}

	/** Where they have both got to. @param clock how long there is left, or -1 if there isn't any hurry. @param locked whether that is that */
	public record SelectState(int clock, boolean locked, int at1, boolean ready1, boolean editing1, int at2, boolean ready2, boolean editing2) implements CustomPacketPayload {
		public static final Type<SelectState> TYPE = new Type<>(ProjectMagus.id("select_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SelectState> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeInt(p.clock);
			buf.writeBoolean(p.locked);
			buf.writeVarInt(p.at1);
			buf.writeBoolean(p.ready1);
			buf.writeBoolean(p.editing1);
			buf.writeVarInt(p.at2);
			buf.writeBoolean(p.ready2);
			buf.writeBoolean(p.editing2);
		}, buf -> new SelectState(buf.readInt(), buf.readBoolean(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean()));

		@Override
		public Type<SelectState> type() {
			return TYPE;
		}
	}

	/** How practice is going: what the dummy is doing, and what the last and best combos came to. */
	public record ArenaPractice(int drill, int hits, float damage, int gap, int bestHits, float bestDamage) implements CustomPacketPayload {
		public static final Type<ArenaPractice> TYPE = new Type<>(ProjectMagus.id("arena_practice"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ArenaPractice> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.drill);
			buf.writeVarInt(p.hits);
			buf.writeFloat(p.damage);
			buf.writeVarInt(p.gap);
			buf.writeVarInt(p.bestHits);
			buf.writeFloat(p.bestDamage);
		}, buf -> new ArenaPractice(buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(), buf.readFloat()));

		@Override
		public Type<ArenaPractice> type() {
			return TYPE;
		}
	}

	/** Big words across the middle of the screen. */
	public record ArenaBanner(Component text, int colour, int ticks) implements CustomPacketPayload {
		public static final Type<ArenaBanner> TYPE = new Type<>(ProjectMagus.id("arena_banner"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ArenaBanner> CODEC = StreamCodec.of((buf, p) -> {
			ComponentSerialization.STREAM_CODEC.encode(buf, p.text);
			buf.writeInt(p.colour);
			buf.writeVarInt(p.ticks);
		}, buf -> new ArenaBanner(ComponentSerialization.STREAM_CODEC.decode(buf), buf.readInt(), buf.readVarInt()));

		@Override
		public Type<ArenaBanner> type() {
			return TYPE;
		}
	}

	/** Client to server, in a 2D match: a dash (0 forwards, 1 back), or 2 for using whatever is nearby. */
	public record Ring(int what) implements CustomPacketPayload {
		public static final Type<Ring> TYPE = new Type<>(ProjectMagus.id("ring"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Ring> CODEC = StreamCodec.of((buf, p) -> buf.writeByte(p.what), buf -> new Ring(buf.readByte()));

		@Override
		public Type<Ring> type() {
			return TYPE;
		}
	}

	/** Stamina, super meter and footing for both fighters. @param scene the fighter whose super is playing out, or -1 */
	public record ArenaMeters(int stamina1, int meter1, int flags1, int stamina2, int meter2, int flags2, int scene) implements CustomPacketPayload {
		/** Off their feet, so there is nothing solid to bump into. */
		public static final int DOWN = 1;
		public static final int WINDED = 2;
		/** There is something in reach to throw, or a wall to jump off. */
		public static final int THROWABLE = 4;
		public static final int WALL = 8;
		/** Can neither walk nor turn. */
		public static final int HELPLESS = 16;
		public static final Type<ArenaMeters> TYPE = new Type<>(ProjectMagus.id("arena_meters"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ArenaMeters> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeVarInt(p.stamina1);
			buf.writeVarInt(p.meter1);
			buf.writeByte(p.flags1);
			buf.writeVarInt(p.stamina2);
			buf.writeVarInt(p.meter2);
			buf.writeByte(p.flags2);
			buf.writeByte(p.scene);
		}, buf -> new ArenaMeters(buf.readVarInt(), buf.readVarInt(), buf.readByte(), buf.readVarInt(), buf.readVarInt(), buf.readByte(), buf.readByte()));

		@Override
		public Type<ArenaMeters> type() {
			return TYPE;
		}
	}

	/** A word under a fighter's name: that was a reversal, a roll, a breaker. */
	public record ArenaCall(int side, String what) implements CustomPacketPayload {
		public static final Type<ArenaCall> TYPE = new Type<>(ProjectMagus.id("arena_call"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ArenaCall> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeByte(p.side);
			buf.writeUtf(p.what);
		}, buf -> new ArenaCall(buf.readByte(), buf.readUtf()));

		@Override
		public Type<ArenaCall> type() {
			return TYPE;
		}
	}

	/** Client to server: may I see the ladder? */
	public record AskLadder() implements CustomPacketPayload {
		public static final Type<AskLadder> TYPE = new Type<>(ProjectMagus.id("ask_ladder"));
		public static final StreamCodec<RegistryFriendlyByteBuf, AskLadder> CODEC = StreamCodec.unit(new AskLadder());

		@Override
		public Type<AskLadder> type() {
			return TYPE;
		}
	}

	/** Server to client: the top of it. @param open whether to open the page, rather than only fill it in */
	public record LadderPage(java.util.List<flopfleee.projectmagus.duel.Ladder.Entry> top, boolean open) implements CustomPacketPayload {
		public static final Type<LadderPage> TYPE = new Type<>(ProjectMagus.id("ladder_page"));
		public static final StreamCodec<RegistryFriendlyByteBuf, LadderPage> CODEC = StreamCodec.composite(
				flopfleee.projectmagus.duel.Ladder.Entry.STREAM.apply(net.minecraft.network.codec.ByteBufCodecs.list()), LadderPage::top,
				net.minecraft.network.codec.ByteBufCodecs.BOOL, LadderPage::open, LadderPage::new);

		@Override
		public Type<LadderPage> type() {
			return TYPE;
		}
	}

	public static void ladder(ServerPlayer player, boolean open) {
		var all = flopfleee.projectmagus.duel.Ladder.of(player.level().getServer()).sorted();
		send(player, new LadderPage(all.size() > 100 ? all.subList(0, 100) : all, open));
	}

	/** Taking off whatever is on a finger, or round a neck. */
	public record TakeOff(boolean amulet) implements CustomPacketPayload {
		public static final Type<TakeOff> TYPE = new Type<>(ProjectMagus.id("take_off"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TakeOff> CODEC = StreamCodec.composite(net.minecraft.network.codec.ByteBufCodecs.BOOL, TakeOff::amulet, TakeOff::new);

		@Override
		public Type<TakeOff> type() {
			return TYPE;
		}
	}

	/** Somebody in the air has pushed off the shadow under them. */
	public record ShadowLeap() implements CustomPacketPayload {
		public static final ShadowLeap LEAP = new ShadowLeap();
		public static final Type<ShadowLeap> TYPE = new Type<>(ProjectMagus.id("shadow_leap"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ShadowLeap> CODEC = StreamCodec.unit(LEAP);

		@Override
		public Type<ShadowLeap> type() {
			return TYPE;
		}
	}

	/** Opens it at something that they have just found. */
	public record OpenPage(int page) implements CustomPacketPayload {
		public static final Type<OpenPage> TYPE = new Type<>(ProjectMagus.id("open_page"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenPage> CODEC = StreamCodec.composite(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, OpenPage::page, OpenPage::new);

		@Override
		public Type<OpenPage> type() {
			return TYPE;
		}
	}

	/** Opens the grimoire screen. */
	public record OpenGrimoire() implements CustomPacketPayload {
		public static final Type<OpenGrimoire> TYPE = new Type<>(ProjectMagus.id("open_grimoire"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenGrimoire> CODEC = StreamCodec.unit(new OpenGrimoire());

		@Override
		public Type<OpenGrimoire> type() {
			return TYPE;
		}
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Cast.TYPE, Cast.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(CardsDo.TYPE, CardsDo.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Cards.TYPE, Cards.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Strike.TYPE, Strike.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Block.TYPE, Block.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Enrol.TYPE, Enrol.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Unleash.TYPE, Unleash.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Commit.TYPE, Commit.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Swear.TYPE, Swear.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenRites.TYPE, OpenRites.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Gaze.TYPE, Gaze.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Push.TYPE, Push.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BreakOut.TYPE, BreakOut.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Bind.TYPE, Bind.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(VariationDo.TYPE, VariationDo.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SelectDo.TYPE, SelectDo.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SelectList.TYPE, SelectList.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SelectState.TYPE, SelectState.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Ring.TYPE, Ring.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ArenaMeters.TYPE, ArenaMeters.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ArenaCall.TYPE, ArenaCall.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Study.TYPE, Study.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CastStarted.TYPE, CastStarted.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Animate.TYPE, Animate.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Effect.TYPE, Effect.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Status.TYPE, Status.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Combo.TYPE, Combo.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Cinematic.TYPE, Cinematic.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Arena.TYPE, Arena.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ArenaScore.TYPE, ArenaScore.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ArenaPractice.TYPE, ArenaPractice.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ArenaBanner.TYPE, ArenaBanner.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenGrimoire.TYPE, OpenGrimoire.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenPage.TYPE, OpenPage.CODEC);

		PayloadTypeRegistry.serverboundPlay().register(Vowing.TYPE, Vowing.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenDawn.TYPE, OpenDawn.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Vowing.TYPE, (payload, context) -> {
			if (payload.rite() >= 0 && payload.rite() < flopfleee.projectmagus.ritual.DawnRite.ALL.length && context.player().level().getEntity(payload.circle()) instanceof flopfleee.projectmagus.ritual.DawnCircleEntity circle) {
				String problem = circle.begin(context.player(), flopfleee.projectmagus.ritual.DawnRite.ALL[payload.rite()]);
				if (problem != null) {
					context.player().sendOverlayMessage(Component.translatable("message.projectmagus.dawn.no." + problem).withColor(0xFFE9A8));
				}
			}
		});
		PayloadTypeRegistry.serverboundPlay().register(TakeOff.TYPE, TakeOff.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ShadowLeap.TYPE, ShadowLeap.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ShadowLeap.TYPE, (payload, context) -> flopfleee.projectmagus.gear.Knacks.leapt(context.player()));
		PayloadTypeRegistry.serverboundPlay().register(AskLadder.TYPE, AskLadder.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(LadderPage.TYPE, LadderPage.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TakeOff.TYPE, (payload, context) -> flopfleee.projectmagus.gear.Charms.remove(context.player(), payload.amulet()));
		ServerPlayNetworking.registerGlobalReceiver(AskLadder.TYPE, (payload, context) -> ladder(context.player(), false));

		ServerPlayNetworking.registerGlobalReceiver(Cast.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			Spell spell = Spellbook.of(player).inSlot(payload.slot());
			if (spell == null) {
				return;
			}
			if (flopfleee.projectmagus.realm.Seals.shut(player, payload.slot())) {
				flopfleee.projectmagus.MagusSounds.play(player.level(), player.position(), flopfleee.projectmagus.MagusSounds.FIZZLE, 0.5F, 0.8F);
				return;
			}
			Vec3 move = Vec3.ZERO;
			if (Float.isFinite(payload.moveX()) && Float.isFinite(payload.moveZ())) {
				move = new Vec3(payload.moveX(), 0, payload.moveZ());
				move = move.lengthSqr() > 1.0E-4 ? move.normalize() : Vec3.ZERO;
			}
			SpellEngine.tryCast(player, spell, move);
		});
		ServerPlayNetworking.registerGlobalReceiver(CardsDo.TYPE, (payload, context) -> flopfleee.projectmagus.crossing.CardGame.act(context.player(), payload.what(), payload.stake()));
		ServerPlayNetworking.registerGlobalReceiver(Strike.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if ((Spellbook.of(player).awakened() || SpellEngine.state(player).inArena) && Strikes.handsFree(player)) {
				Strikes.press(player, payload.press());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(Block.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			SpellEngine.state(player).blocking = payload.on() && (Spellbook.of(player).awakened() || SpellEngine.state(player).inArena) && Strikes.handsFree(player);
		});
		ServerPlayNetworking.registerGlobalReceiver(Enrol.TYPE, (payload, context) -> {
			if (payload.school() >= 0 && payload.school() < flopfleee.projectmagus.magic.School.ALL.length) {
				enrol(context.player(), flopfleee.projectmagus.magic.School.ALL[payload.school()], payload.robes());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(Unleash.TYPE, (payload, context) -> {
			var school = flopfleee.projectmagus.magic.School.of(context.player());
			if (school != null && Spellbook.of(context.player()).awakened()) {
				SpellEngine.tryCast(context.player(), school.ultimate, Vec3.ZERO);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(Commit.TYPE, (payload, context) -> {
			if (payload.sin() >= 0 && payload.sin() < flopfleee.projectmagus.magic.Sin.ALL.size()) {
				flopfleee.projectmagus.magic.Damnation.spend(context.player(), flopfleee.projectmagus.magic.Sin.ALL.get(payload.sin()));
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(Swear.TYPE, (payload, context) -> {
			if (payload.rite() >= 0 && payload.rite() < flopfleee.projectmagus.ritual.Rite.ALL.length && context.player().level().getEntity(payload.circle()) instanceof flopfleee.projectmagus.ritual.BloodCircleEntity circle) {
				String problem = circle.begin(context.player(), flopfleee.projectmagus.ritual.Rite.ALL[payload.rite()]);
				if (problem != null) {
					context.player().sendOverlayMessage(Component.translatable("message.projectmagus.blood.no." + problem).withStyle(net.minecraft.ChatFormatting.RED));
				}
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(Push.TYPE, (payload, context) -> flopfleee.projectmagus.magic.Clash.push(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(BreakOut.TYPE, (payload, context) -> {
			if (Spellbook.of(context.player()).awakened() || SpellEngine.state(context.player()).inArena) {
				SpellEngine.breakOut(context.player());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(Ring.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!SpellEngine.state(player).inArena) {
				return;
			}
			if (payload.what() == 2) {
				flopfleee.projectmagus.duel.DuelManager.useStage(player);
			} else {
				flopfleee.projectmagus.magic.Ringcraft.dash(player, payload.what() == 0);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(Study.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!Spellbook.of(player).awakened()) {
				return;
			}
			Mastery before = Mastery.of(player);
			MagusTree node = payload.node() >= 0 && payload.node() < MagusTree.ALL.size() ? MagusTree.ALL.get(payload.node()) : null;
			Mastery after = payload.toggle() ? before.toggle(node) : before.unlock(node);
			if (after != before) {
				Mastery.set(player, after);
				if (!payload.toggle()) {
					MagusSounds.play(player.level(), player.position(), MagusSounds.LEARN, 0.8F, 1.2F);
				}
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(VariationDo.TYPE, (payload, context) -> {
			switch (payload.what()) {
				case VariationDo.SAVE -> flopfleee.projectmagus.magic.Variations.save(context.player(), payload.index(), payload.name(), payload.slots());
				case VariationDo.DELETE -> flopfleee.projectmagus.magic.Variations.delete(context.player(), payload.index());
				case VariationDo.EQUIP -> flopfleee.projectmagus.magic.Variations.equip(context.player(), payload.index());
				default -> {
				}
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(SelectDo.TYPE, (payload, context) -> {
			if (flopfleee.projectmagus.duel.DuelManager.match(context.player()) instanceof flopfleee.projectmagus.duel.Match2D match) {
				match.onSelect(context.player(), payload);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(Bind.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			Spellbook.set(player, Spellbook.of(player).bind(payload.slot(), Spell.byIndex(payload.spell())));
		});
	}

	/** The first school is free. After that it costs levels, and the new one starts from nothing. @return whether they are in it now */
	public static boolean enrol(ServerPlayer player, flopfleee.projectmagus.magic.School school, boolean robes) {
		var now = flopfleee.projectmagus.magic.School.of(player);
		if (!Spellbook.of(player).awakened() || flopfleee.projectmagus.magic.Ultimates.of(player) != null) {
			return false;
		}
		if (now != school) {
			if (now != null && !player.hasInfiniteMaterials()) {
				if (player.experienceLevel < flopfleee.projectmagus.magic.School.CHANGE) {
					return false;
				}
				player.giveExperienceLevels(-flopfleee.projectmagus.magic.School.CHANGE);
			}
			SpellEngine.state(player).fervour = 0;
			SpellEngine.state(player).dirty = true;
			MagusSounds.play(player.level(), player.position(), MagusSounds.LEARN, 1, 0.8F);
		}
		flopfleee.projectmagus.magic.School.set(player, school, robes);
		return true;
	}

	/** Sends to everyone who can see the entity, including the entity itself if it is a player. */
	public static void broadcast(Entity entity, CustomPacketPayload payload) {
		Set<ServerPlayer> viewers = new HashSet<>(PlayerLookup.tracking(entity));
		if (entity instanceof ServerPlayer self) {
			viewers.add(self);
		}
		for (ServerPlayer viewer : viewers) {
			send(viewer, payload);
		}
	}

	public static void effect(ServerLevel level, FxKind kind, Entity entity, Vec3 pos, Vec3 dir, float power) {
		Effect payload = new Effect(kind, entity == null ? -1 : entity.getId(), pos, dir, power);
		for (ServerPlayer viewer : PlayerLookup.around(level, pos, 96)) {
			send(viewer, payload);
		}
	}

	/** The same, for things that can be seen from further away than that. */
	public static void effectFor(ServerLevel level, FxKind kind, Vec3 pos, Vec3 dir, float power, double range) {
		Effect payload = new Effect(kind, -1, pos, dir, power);
		for (ServerPlayer viewer : PlayerLookup.around(level, pos, range)) {
			send(viewer, payload);
		}
	}

	public static void animate(Entity entity, String animation) {
		broadcast(entity, new Animate(entity.getId(), animation));
	}

	public static void status(ServerPlayer player, CasterState state) {
		send(player, new Status(state.mana, state.maxMana, state.stagger, state.hush, state.empowered, state.chain != null, state.comboHits > 1, state.breaker, state.fervour, state.devoured == null ? -1 : state.devoured.ordinal(), state.cooldowns.clone()));
	}

	public static void send(ServerPlayer player, CustomPacketPayload payload) {
		if (ServerPlayNetworking.canSend(player, payload.type())) {
			ServerPlayNetworking.send(player, payload);
		}
	}
}
