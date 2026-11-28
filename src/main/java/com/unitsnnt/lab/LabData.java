package com.unitsnnt.lab;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Состояние Лаборатории: точка спавна (задаётся /worldspawnpoint), флаг предзагрузки чанков
 * и места, откуда игроков телепортировали (чтобы вернуть их обратно).
 */
public final class LabData extends SavedData {

    public record ReturnPoint(String dimension, double x, double y, double z, float yaw, float pitch) {
    }

    private static final String NAME = "units_nnt_lab";

    private boolean spawnSet;
    private BlockPos spawn = BlockPos.ZERO;
    private boolean preloaded;
    private final Map<UUID, ReturnPoint> returns = new HashMap<>();

    public static LabData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(LabData::load, LabData::new, NAME);
    }

    public boolean spawnSet() {
        return this.spawnSet;
    }

    public BlockPos spawn() {
        return this.spawn;
    }

    public void setSpawn(BlockPos pos) {
        this.spawn = pos.immutable();
        this.spawnSet = true;
        this.setDirty();
    }

    public boolean preloaded() {
        return this.preloaded;
    }

    public void setPreloaded(boolean value) {
        this.preloaded = value;
        this.setDirty();
    }

    public ReturnPoint returnPoint(UUID id) {
        return this.returns.get(id);
    }

    public void setReturn(UUID id, ReturnPoint point) {
        this.returns.put(id, point);
        this.setDirty();
    }

    public void clearReturn(UUID id) {
        if (this.returns.remove(id) != null) {
            this.setDirty();
        }
    }

    public static LabData load(CompoundTag tag) {
        LabData data = new LabData();
        data.spawnSet = tag.getBoolean("SpawnSet");
        data.spawn = new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"));
        data.preloaded = tag.getBoolean("Preloaded");
        ListTag list = tag.getList("Returns", Tag.TAG_COMPOUND);
        for (int index = 0; index < list.size(); index++) {
            CompoundTag entry = list.getCompound(index);
            if (entry.hasUUID("Id")) {
                data.returns.put(entry.getUUID("Id"), new ReturnPoint(entry.getString("Dim"), entry.getDouble("X"),
                        entry.getDouble("Y"), entry.getDouble("Z"), entry.getFloat("Yaw"), entry.getFloat("Pitch")));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("SpawnSet", this.spawnSet);
        tag.putInt("X", this.spawn.getX());
        tag.putInt("Y", this.spawn.getY());
        tag.putInt("Z", this.spawn.getZ());
        tag.putBoolean("Preloaded", this.preloaded);
        ListTag list = new ListTag();
        for (Map.Entry<UUID, ReturnPoint> entry : this.returns.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putUUID("Id", entry.getKey());
            ReturnPoint point = entry.getValue();
            item.putString("Dim", point.dimension());
            item.putDouble("X", point.x());
            item.putDouble("Y", point.y());
            item.putDouble("Z", point.z());
            item.putFloat("Yaw", point.yaw());
            item.putFloat("Pitch", point.pitch());
            list.add(item);
        }
        tag.put("Returns", list);
        return tag;
    }
}
