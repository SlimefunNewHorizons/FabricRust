package com.chagui68.rustcore;

import com.chagui68.rustcore.mixin.StructureBlockInfoAccessor;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.RandomAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** The blocks of a structure template in six bytes each. Vanilla needs 52: two objects and a reference. */
public final class PackedBlocks extends AbstractList<StructureBlockInfo> implements RandomAccess {
	private static final int BITS = 10;
	private static final int MASK = (1 << BITS) - 1;

	private final int[] positions;
	private final char[] states;
	private final BlockState[] palette;
	/** For the last blocks only: vanilla sorts the ones with data to the end. */
	private final CompoundTag[] tags;
	/** Set once a mod changes the list. */
	private List<StructureBlockInfo> edited;

	private PackedBlocks(int[] positions, char[] states, BlockState[] palette, CompoundTag[] tags) {
		this.positions = positions;
		this.states = states;
		this.palette = palette;
		this.tags = tags;
	}

	/** Returns the list itself when it does not fit, for example because the structure is more than 1024 blocks long. */
	public static List<StructureBlockInfo> pack(List<StructureBlockInfo> blocks) {
		int size = blocks.size();
		int[] positions = new int[size];
		char[] states = new char[size];
		Map<BlockState, Integer> palette = new LinkedHashMap<>();
		CompoundTag[] tags = {};
		for (int i = 0; i < size; i++) {
			StructureBlockInfoAccessor block = (StructureBlockInfoAccessor) (Object) blocks.get(i);
			BlockPos pos = block.rustcore$pos();
			Integer state = palette.get(block.rustcore$state());
			if (state == null) {
				state = palette.size();
				palette.put(block.rustcore$state(), state);
			}
			if (((pos.getX() | pos.getY() | pos.getZ()) & ~MASK) != 0 || state > Character.MAX_VALUE) {
				return blocks;
			}
			positions[i] = pos.getX() | pos.getY() << BITS | pos.getZ() << 2 * BITS;
			states[i] = (char) (int) state;
			if (block.rustcore$nbt() != null) {
				tags = tags.length == 0 ? new CompoundTag[size - i] : tags;
				tags[i - size + tags.length] = block.rustcore$nbt();
			}
		}
		return new PackedBlocks(positions, states, palette.keySet().toArray(new BlockState[0]), tags);
	}

	@Override
	public StructureBlockInfo get(int index) {
		if (edited != null) {
			return edited.get(index);
		}
		int pos = positions[index];
		int tag = index - positions.length + tags.length;
		return new StructureBlockInfo(new BlockPos(pos & MASK, pos >> BITS & MASK, pos >> 2 * BITS),
				palette[states[index]], tag < 0 ? null : tags[tag]);
	}

	@Override
	public int size() {
		return edited != null ? edited.size() : positions.length;
	}

	private List<StructureBlockInfo> edit() {
		if (edited == null) {
			edited = new ArrayList<>(this);
		}
		return edited;
	}

	@Override
	public StructureBlockInfo set(int index, StructureBlockInfo block) {
		return edit().set(index, block);
	}

	@Override
	public void add(int index, StructureBlockInfo block) {
		modCount++;
		edit().add(index, block);
	}

	@Override
	public StructureBlockInfo remove(int index) {
		modCount++;
		return edit().remove(index);
	}
}
