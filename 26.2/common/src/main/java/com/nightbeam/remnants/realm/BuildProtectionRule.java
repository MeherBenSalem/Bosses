package com.nightbeam.remnants.realm;

import java.util.function.BooleanSupplier;

/**
 * Which {@code build_protection} value a side follows. The server reads its own config. A client follows the value
 * its server sent ({@code ClientboundRealmFxPacket.RULES}, on login and on every Realm arrival), so the client-side
 * checks (whether mining starts at all, item use on blocks) agree with the server. Before a server has sent it, the
 * client falls back to its own config.
 *
 * <p>Without this, a server with {@code build_protection} 0 let players place blocks (the server decides) but not
 * break them, because each client's own config (default 1) stopped mining before the server was asked.
 */
public final class BuildProtectionRule {
	private static volatile Boolean fromServer;

	private BuildProtectionRule() {
	}

	/** Client side: the server's value. Every server running the mod sends it on login, replacing any older one. */
	public static void receive(boolean buildProtection) {
		fromServer = buildProtection;
	}

	/** The server's value as last received on this client, or null if no server has sent one. */
	public static Boolean fromServer() {
		return fromServer;
	}

	/** The value one side follows: a client defers to its server's value when it has one, a server to its config. */
	public static boolean resolve(boolean clientSide, Boolean fromServer, BooleanSupplier ownConfig) {
		return clientSide && fromServer != null ? fromServer : ownConfig.getAsBoolean();
	}
}
