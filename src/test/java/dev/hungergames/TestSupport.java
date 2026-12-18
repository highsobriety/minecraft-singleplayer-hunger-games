package dev.hungergames;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

/** Boots the vanilla registries once so unit tests can use blocks and items. */
public final class TestSupport {
	private static boolean ready;

	private TestSupport() {
	}

	public static synchronized void ensureBootstrapped() {
		if (!ready) {
			ready = true;
			SharedConstants.tryDetectVersion();
			Bootstrap.bootStrap();
		}
	}
}
