package dev.hungergames.arena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

import org.jetbrains.annotations.Nullable;

/** Saved dome geometry of the last built arena, used for block protection after a reload. */
public final class ArenaDomeData extends SavedData {
	private static final String DATA_NAME = "hungergames_dome";

	@Nullable
	private ArenaDome.Bounds bounds;
	private ArenaCenterStyle centerStyle = ArenaCenterStyle.CLASSIC;

	public static ArenaDomeData get(ServerLevel overworld) {
		return overworld.getDataStorage().computeIfAbsent(
				new SavedData.Factory<>(ArenaDomeData::new, ArenaDomeData::load, DataFixTypes.LEVEL),
				DATA_NAME);
	}

	@Nullable
	public ArenaDome.Bounds getBounds() {
		return bounds;
	}

	public void setBounds(ArenaDome.Bounds bounds) {
		this.bounds = bounds;
		setDirty();
	}

	/** Center style of the last built arena, used by the AI to handle the lake paths. */
	public ArenaCenterStyle getCenterStyle() {
		return centerStyle == null ? ArenaCenterStyle.CLASSIC : centerStyle;
	}

	public void setCenterStyle(ArenaCenterStyle centerStyle) {
		this.centerStyle = centerStyle == null ? ArenaCenterStyle.CLASSIC : centerStyle;
		setDirty();
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		if (bounds != null) {
			tag.putLong("Center", bounds.center().asLong());
			tag.putDouble("Radius", bounds.radius());
			tag.putDouble("Height", bounds.height());
			tag.putInt("Depth", bounds.depth());
		}
		tag.putString("CenterStyle", getCenterStyle().id());
		return tag;
	}

	public static ArenaDomeData load(CompoundTag tag, HolderLookup.Provider registries) {
		ArenaDomeData data = new ArenaDomeData();
		if (tag.contains("Center")) {
			data.bounds = new ArenaDome.Bounds(
					BlockPos.of(tag.getLong("Center")),
					tag.getDouble("Radius"),
					tag.getDouble("Height"),
					tag.getInt("Depth"));
		}
		if (tag.contains("CenterStyle")) {
			data.centerStyle = ArenaCenterStyle.byId(tag.getString("CenterStyle"));
		}
		return data;
	}
}
