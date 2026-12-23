package com.chagui68.rustcore.mixin;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import net.minecraft.world.level.chunk.storage.RegionFile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RegionFile.class)
abstract class RegionFileMixin {
	/** Oversized chunks have a file of their own, which may be replaced before another thread gets to parse it. */
	@Redirect(method = "createExternalChunkInputStream", at = @At(value = "INVOKE",
			target = "Ljava/nio/file/Files;newInputStream(Ljava/nio/file/Path;[Ljava/nio/file/OpenOption;)Ljava/io/InputStream;"))
	private InputStream rustcore$readAtOnce(Path path, OpenOption[] options) throws IOException {
		return new ByteArrayInputStream(Files.readAllBytes(path));
	}
}
