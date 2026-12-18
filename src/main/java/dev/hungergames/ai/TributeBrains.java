package dev.hungergames.ai;

import dev.hungergames.HungerGamesMod;
import dev.hungergames.config.GamesConfig;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Registry of tribute AI brains.
 *
 * <p>Extension example: register a smarter brain and switch to it in one line.</p>
 * <pre>{@code
 * TributeBrains.register(ResourceLocation.fromNamespaceAndPath("mymod", "custom"), CustomBrain::new);
 * // then set GamesConfig.TRIBUTE_BRAIN_ID to "mymod:custom"
 * }
 *
 * <p>Built-in brains: "hungergames:basic" ({@link SimpleTributeBrain}) and
 * "hungergames:smart" ({@link SmartTributeBrain}).
 * }</pre>
 *
 * <p>You can also replace the "hungergames:basic" entry to upgrade every future tribute.</p>
 */
public final class TributeBrains {
	public static final ResourceLocation BASIC_ID = ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, "basic");
	public static final ResourceLocation SMART_ID = ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, "smart");

	private static final Map<ResourceLocation, Supplier<TributeBrain>> REGISTRY = new LinkedHashMap<>();

	static {
		register(BASIC_ID, SimpleTributeBrain::new);
		register(SMART_ID, SmartTributeBrain::new);
	}

	private TributeBrains() {
	}

	public static synchronized void register(ResourceLocation id, Supplier<TributeBrain> factory) {
		REGISTRY.put(id, factory);
	}

	/** Creates a brain from the id configured in {@link GamesConfig#TRIBUTE_BRAIN_ID}. */
	public static TributeBrain createConfigured() {
		return create(GamesConfig.TRIBUTE_BRAIN_ID);
	}

	public static TributeBrain create(ResourceLocation id) {
		Supplier<TributeBrain> factory = REGISTRY.get(id);
		if (factory == null) {
			HungerGamesMod.LOGGER.warn("Unknown tribute brain '{}', falling back to '{}'", id, BASIC_ID);
			factory = REGISTRY.get(BASIC_ID);
		}
		return factory.get();
	}
}
