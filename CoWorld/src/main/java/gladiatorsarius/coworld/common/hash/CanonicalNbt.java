package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * Writes vanilla NBT as format-1 canonical values, per rejoin.md. NBT write order is not
 * canonical; this reuses {@link CanonicalWriter}'s sorted compounds and raw primitive bits.
 * Block-entity and entity data keep their NBT shape but drop NBT framing.
 */
public final class CanonicalNbt {
	private CanonicalNbt() {
	}

	public static void put(String key, Tag tag, CanonicalWriter writer) {
		switch (tag) {
			case ByteTag value -> writer.putByte(key, value.value());
			case ShortTag value -> writer.putShort(key, value.value());
			case IntTag value -> writer.putInt(key, value.value());
			case LongTag value -> writer.putLong(key, value.value());
			case FloatTag value -> writer.putFloat(key, value.value());
			case DoubleTag value -> writer.putDouble(key, value.value());
			case StringTag value -> writer.putString(key, value.value());
			case ByteArrayTag value -> writer.putByteArray(key, value.getAsByteArray());
			case IntArrayTag value -> writer.putIntArray(key, value.getAsIntArray());
			case LongArrayTag value -> writer.putLongArray(key, value.getAsLongArray());
			case ListTag value -> {
				writer.beginList(key);
				for (Tag element : value) add(element, writer);
				writer.end();
			}
			case CompoundTag value -> {
				writer.beginCompound(key);
				putAll(value, writer);
				writer.end();
			}
			default -> throw new IllegalArgumentException("unsupported nbt tag");
		}
	}

	public static void add(Tag tag, CanonicalWriter writer) {
		switch (tag) {
			case ByteTag value -> writer.addByte(value.value());
			case ShortTag value -> writer.addShort(value.value());
			case IntTag value -> writer.addInt(value.value());
			case LongTag value -> writer.addLong(value.value());
			case FloatTag value -> writer.addFloat(value.value());
			case DoubleTag value -> writer.addDouble(value.value());
			case StringTag value -> writer.addString(value.value());
			case ByteArrayTag value -> writer.addByteArray(value.getAsByteArray());
			case IntArrayTag value -> writer.addIntArray(value.getAsIntArray());
			case LongArrayTag value -> writer.addLongArray(value.getAsLongArray());
			case ListTag value -> {
				writer.addList();
				for (Tag element : value) add(element, writer);
				writer.end();
			}
			case CompoundTag value -> {
				writer.addCompound();
				putAll(value, writer);
				writer.end();
			}
			default -> throw new IllegalArgumentException("unsupported nbt tag");
		}
	}

	public static void putAll(CompoundTag tag, CanonicalWriter writer) {
		for (String key : tag.keySet()) put(key, tag.get(key), writer);
	}
}
