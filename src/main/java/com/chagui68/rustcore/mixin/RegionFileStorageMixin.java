package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.UnparsedChunks;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RegionFileStorage.class)
abstract class RegionFileStorageMixin implements UnparsedChunks.Storage {
	@Shadow
	@Final
	private Path folder;
	@Unique
	private boolean rustcore$postpone;

	@Override
	public void rustcore$postponeParsing() {
		// Points of interest are tiny and the server thread waits for them, so another hop would only cost time.
		rustcore$postpone = !folder.endsWith("poi");
	}

	@Redirect(method = "read", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/storage/RegionFile;getChunkDataInputStream(Lnet/minecraft/world/level/ChunkPos;)Ljava/io/DataInputStream;"))
	private DataInputStream rustcore$keepOpen(RegionFile file, ChunkPos pos) throws IOException {
		DataInputStream in = file.getChunkDataInputStream(pos);
		return in == null || !rustcore$postpone ? in : UnparsedChunks.keepOpen(in);
	}

	@Redirect(method = "read", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/nbt/NbtIo;read(Ljava/io/DataInput;)Lnet/minecraft/nbt/CompoundTag;"))
	private CompoundTag rustcore$postpone(DataInput in) throws IOException {
		return rustcore$postpone ? UnparsedChunks.postpone((DataInputStream) in) : NbtIo.read(in);
	}
}
