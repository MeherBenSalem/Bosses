package com.nightbeam.remnants.realm;

import com.nightbeam.remnants.Constants;
import com.nightbeam.remnants.config.RealmConfig;
import com.nightbeam.remnants.network.ClientboundRealmFxPacket;
import com.nightbeam.remnants.platform.Services;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Realm does not change (realm.md section 8): survival and adventure players can neither break nor place
 * blocks there, use items on blocks (except those in #remnant_bosses:realm_usable) or empty buckets, and
 * explosions leave the terrain whole. Creative and spectator players are exempt. Blocks can still be used:
 * graces, Waygates, doors and chests work as usual.
 */
public final class RealmProtection {
	public static final TagKey<Item> USABLE = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "realm_usable"));
	private static final long WARNING_INTERVAL_MS = 2000;
	private static final Map<UUID, Long> LAST_WARNING = new ConcurrentHashMap<>();

	private RealmProtection() {
	}

	/**
	 * Whether build protection applies in this level. A client follows its server's {@code build_protection}
	 * ({@link BuildProtectionRule}), so a server set to 0 lets players break blocks whatever their own config says.
	 */
	public static boolean active(@Nullable Level level) {
		if (!EclipsedRealm.isRealm(level)) return false;
		return BuildProtectionRule.resolve(level.isClientSide, BuildProtectionRule.fromServer(), RealmConfig::buildProtection);
	}

	/** Sends this server's {@code build_protection} to the player's client (on login and on every Realm arrival). */
	public static void sync(ServerPlayer player) {
		Services.NETWORK.sendRealmFx(player, ClientboundRealmFxPacket.rules(RealmConfig.buildProtection()));
	}

	public static boolean denies(@Nullable Player player, @Nullable Level level) {
		return player != null && !player.isCreative() && !player.isSpectator() && active(level);
	}

	/** An action-bar reminder from the server side, at most every two seconds per player. */
	public static void warn(Player player) {
		if (player.level().isClientSide) return;
		long now = System.currentTimeMillis();
		Long last = LAST_WARNING.get(player.getUUID());
		if (last != null && now - last < WARNING_INTERVAL_MS) return;
		LAST_WARNING.put(player.getUUID(), now);
		player.displayClientMessage(Component.translatable("message.remnant_bosses.realm.protected"), true);
	}
}
