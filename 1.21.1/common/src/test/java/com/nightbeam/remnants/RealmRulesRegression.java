package com.nightbeam.remnants;

import com.nightbeam.remnants.realm.BuildProtectionRule;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * CurseForge report: with build_protection 0 on a server, players could place blocks in the Realm but not break
 * them, because each client checked its own config (default 1) before it started mining. A client must follow the
 * value its server sends, and both loaders must send it on login.
 *
 * <p>Args: the common main sources, then each loader's main sources.
 */
public final class RealmRulesRegression {
	private static final List<String> FAILURES = new ArrayList<>();

	private RealmRulesRegression() {
	}

	public static void main(String[] args) throws Exception {
		// A server ignores any value a client received (singleplayer shares the JVM) and reads its own config.
		check(!BuildProtectionRule.resolve(false, Boolean.TRUE, () -> false), "server with config 0 stays off");
		check(BuildProtectionRule.resolve(false, Boolean.FALSE, () -> true), "server with config 1 stays on");
		// The reported case: server sent 0, the player's own config is still 1.
		check(!BuildProtectionRule.resolve(true, Boolean.FALSE, () -> true), "client follows the server's 0");
		check(BuildProtectionRule.resolve(true, Boolean.TRUE, () -> false), "client follows the server's 1");
		// Before any server has sent its value the client keeps its own config.
		check(BuildProtectionRule.resolve(true, null, () -> true), "client without a server value uses its config");
		check(!BuildProtectionRule.resolve(true, null, () -> false), "client without a server value uses its config (0)");
		check(BuildProtectionRule.resolve(true, Boolean.FALSE, () -> {
			throw new AssertionError("config read");
		}) == false, "client with a server value does not read its config");
		BuildProtectionRule.receive(false);
		check(Boolean.FALSE.equals(BuildProtectionRule.fromServer()), "received value is kept");
		BuildProtectionRule.receive(true);
		check(Boolean.TRUE.equals(BuildProtectionRule.fromServer()), "a newer server value replaces the old one");

		if (args.length < 3) throw new IllegalArgumentException("expected common, fabric and forge/neoforge source roots");
		Path common = Path.of(args[0]);
		requireIn(common, "realm/RealmProtection.java", "BuildProtectionRule.resolve(");
		requireIn(common, "realm/RealmProtection.java", "ClientboundRealmFxPacket.rules(RealmConfig.buildProtection())");
		requireIn(common, "client/realm/RealmClient.java", "case ClientboundRealmFxPacket.RULES -> BuildProtectionRule.receive(");
		requireIn(common, "realm/RealmTravel.java", "RealmProtection.sync(player);");
		for (int i = 1; i < args.length; i++) {
			if (!anySourceContains(Path.of(args[i]), "RealmProtection.sync(")) {
				FAILURES.add("no login sync of build_protection under " + args[i]);
			}
		}

		if (!FAILURES.isEmpty()) throw new IllegalStateException("Realm rules regression failed: " + FAILURES);
		System.out.println("Realm rules regression passed");
	}

	private static void check(boolean ok, String name) {
		if (!ok) FAILURES.add(name);
	}

	private static void requireIn(Path root, String relative, String needle) throws Exception {
		Path file = Files.walk(root).filter(p -> p.toString().replace('\\', '/').endsWith("/remnants/" + relative))
				.findFirst().orElse(null);
		if (file == null) {
			FAILURES.add("missing " + relative);
			return;
		}
		if (!Files.readString(file).contains(needle)) FAILURES.add(relative + " lacks " + needle);
	}

	private static boolean anySourceContains(Path root, String needle) throws Exception {
		if (!Files.isDirectory(root)) return false;
		try (Stream<Path> files = Files.walk(root)) {
			for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
				if (Files.readString(file).contains(needle)) return true;
			}
		}
		return false;
	}
}
