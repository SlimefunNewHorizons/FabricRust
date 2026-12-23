package com.chagui68.rustcore;

import net.fabricmc.api.ModInitializer;

public final class FabricRust implements ModInitializer {
	@Override
	public void onInitialize() {
		RustCore.init();
	}
}
