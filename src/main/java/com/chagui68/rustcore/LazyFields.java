package com.chagui68.rustcore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Makes the value of a field when a method reads it for the first time, and no longer in every constructor. */
final class LazyFields {
	private LazyFields() {
	}

	/** Only for fields whose type starts like this, and only if their value needs nothing from the constructor. */
	static void apply(ClassNode owner, String type) {
		owner.fields.stream().filter(field -> field.desc.startsWith(type)).forEach(field -> makeLazy(owner, field));
	}

	private static void makeLazy(ClassNode owner, FieldNode field) {
		Map<AbstractInsnNode, InsnList> reads = new LinkedHashMap<>();
		Map<List<AbstractInsnNode>, InsnList> writes = new LinkedHashMap<>();
		for (MethodNode method : owner.methods) {
			for (AbstractInsnNode code : method.instructions) {
				if (code instanceof FieldInsnNode use && use.name.equals(field.name) && use.desc.equals(field.desc) && use.owner.equals(owner.name)) {
					List<AbstractInsnNode> statement = use.getOpcode() == Opcodes.PUTFIELD ? statement(use) : List.of(use);
					if (statement.isEmpty() || !isThis(before(statement.get(0)), method) || use.getOpcode() == Opcodes.PUTFIELD != method.name.equals("<init>")) {
						return;
					}
					if (use.getOpcode() == Opcodes.PUTFIELD) {
						writes.put(statement, method.instructions);
					} else {
						reads.put(use, method.instructions);
					}
				}
			}
		}
		if (writes.isEmpty()) {
			return;
		}
		List<AbstractInsnNode> make = writes.keySet().iterator().next();
		reads.forEach((read, method) -> {
			LabelNode made = new LabelNode();
			InsnList code = new InsnList();
			code.add(new InsnNode(Opcodes.DUP));
			code.add(new JumpInsnNode(Opcodes.IFNONNULL, made));
			code.add(new InsnNode(Opcodes.POP));
			code.add(new VarInsnNode(Opcodes.ALOAD, 0));
			make.subList(0, make.size() - 1).forEach(step -> code.add(step.clone(Map.of())));
			code.add(new InsnNode(Opcodes.DUP_X1));
			code.add(make.get(make.size() - 1).clone(Map.of()));
			code.add(made);
			method.insert(read, code);
		});
		writes.forEach((statement, method) -> {
			method.remove(before(statement.get(0)));
			statement.forEach(method::remove);
		});
		field.access &= ~Opcodes.ACC_FINAL;
	}

	/** From the "new" to the write of the field. Empty if there is something else than calls and constants between them. */
	private static List<AbstractInsnNode> statement(AbstractInsnNode write) {
		List<AbstractInsnNode> statement = new ArrayList<>(List.of(write));
		AbstractInsnNode code = before(write);
		if (!(code instanceof MethodInsnNode call) || !call.name.equals("<init>")) {
			return List.of();
		}
		int open = 0;
		for (; code != null && !(code instanceof VarInsnNode) && !(code instanceof JumpInsnNode); code = before(code)) {
			statement.add(0, code);
			open += code instanceof MethodInsnNode made && made.name.equals("<init>") ? 1 : code.getOpcode() == Opcodes.NEW ? -1 : 0;
			if (open == 0) {
				return statement;
			}
		}
		return List.of();
	}

	/** The instruction before this one, without labels and line numbers. */
	private static AbstractInsnNode before(AbstractInsnNode code) {
		do {
			code = code.getPrevious();
		} while (code != null && code.getOpcode() < 0);
		return code;
	}

	private static boolean isThis(AbstractInsnNode code, MethodNode method) {
		return code instanceof VarInsnNode load && load.getOpcode() == Opcodes.ALOAD && load.var == 0 && (method.access & Opcodes.ACC_STATIC) == 0;
	}
}
