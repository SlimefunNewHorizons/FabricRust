package com.chagui68.rustcore;

import com.mojang.datafixers.DataFixerBuilder;
import com.mojang.serialization.Dynamic;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.filefix.FileFixException;
import net.minecraft.util.filefix.FileFixerUpper;
import net.minecraft.util.worldupdate.UpgradeProgress;
import net.minecraft.world.level.storage.LevelStorageSource;

/** The same idea as {@link LazyDataFixer} for the files of a world, which only need fixing when the world is older. */
public final class LazyFileFixer extends FileFixerUpper {
	private final int current = SharedConstants.getCurrentVersion().dataVersion().version();
	private final Supplier<FileFixerUpper> real;

	public LazyFileFixer(DataFixerBuilder.Result nothing, Supplier<FileFixerUpper> real) {
		super(nothing, List.of(), 0);
		this.real = real;
	}

	@Override
	public boolean requiresFileFixing(int version) {
		return version < current && real.get().requiresFileFixing(version);
	}

	@Override
	public Dynamic<?> fix(LevelStorageSource.LevelStorageAccess world, Dynamic<?> level, UpgradeProgress progress, int toVersion)
			throws FileFixException {
		return NbtUtils.getDataVersion(level) < toVersion ? real.get().fix(world, level, progress, toVersion)
				: super.fix(world, level, progress, toVersion);
	}

	@Override
	public void applyFileFixers(UpgradeProgress progress, int fromVersion, int toVersion, Path world) throws IOException {
		real.get().applyFileFixers(progress, fromVersion, toVersion, world);
	}
}
