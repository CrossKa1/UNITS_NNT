package com.unitsnnt.server;

import com.unitsnnt.item.UnitsItems;
import com.unitsnnt.network.Packets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Чипы улучшений: вставка в слот / извлечение (предмет списывается из инвентаря и возвращается обратно)
 * и их эффекты. Чип ночного зрения даёт ночное зрение, пока лежит в слоте.
 */
public final class ChipService {

    private static final int EFFECT_REFRESH_TICKS = 40;
    private static final int EFFECT_DURATION_TICKS = 400;

    private ChipService() {
    }

    private static boolean isChip(Item item) {
        return item == UnitsItems.NIGHTVISION_CHIP.get();
    }

    private static String idOf(Item item) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
        return key == null ? "" : key.toString();
    }

    public static void handle(Packets.ChipPacket packet, ServerPlayer player) {
        if (packet.slot() < 0 || packet.slot() >= PlayerQuestData.CHIP_SLOTS) {
            return;
        }
        PlayerQuestData data = QuestService.data(player);
        String current = data.chips[packet.slot()];

        if (packet.equip()) {
            if (!current.isEmpty()) {
                QuestService.fail(player, "Слот уже занят.");
                return;
            }
            Inventory inventory = player.getInventory();
            for (int index = 0; index < inventory.items.size(); index++) {
                ItemStack stack = inventory.items.get(index);
                if (!stack.isEmpty() && isChip(stack.getItem())) {
                    data.chips[packet.slot()] = idOf(stack.getItem());
                    stack.shrink(1);
                    if (stack.isEmpty()) {
                        inventory.items.set(index, ItemStack.EMPTY);
                    }
                    inventory.setChanged();
                    QuestService.markDirty(player);
                    QuestService.sendData(player);
                    applyEffects(player, data);
                    QuestService.ok(player, "Чип установлен.");
                    return;
                }
            }
            QuestService.fail(player, "В инвентаре нет чипов.");
        } else {
            if (current.isEmpty()) {
                return;
            }
            ResourceLocation id = ResourceLocation.tryParse(current);
            Item item = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
            data.chips[packet.slot()] = "";
            if (item != null) {
                ItemStack back = new ItemStack(item);
                player.getInventory().add(back);
                if (!back.isEmpty()) {
                    player.drop(back, false);
                }
            }
            QuestService.markDirty(player);
            QuestService.sendData(player);
            if (!hasNightVision(data)) {
                MobEffectInstance active = player.getEffect(MobEffects.NIGHT_VISION);
                if (active != null && active.isAmbient()) {
                    player.removeEffect(MobEffects.NIGHT_VISION);
                }
            }
            QuestService.ok(player, "Чип извлечён.");
        }
    }

    private static boolean hasNightVision(PlayerQuestData data) {
        String wanted = idOf(UnitsItems.NIGHTVISION_CHIP.get());
        for (String chip : data.chips) {
            if (wanted.equals(chip)) {
                return true;
            }
        }
        return false;
    }

    private static void applyEffects(ServerPlayer player, PlayerQuestData data) {
        if (hasNightVision(data)) {
            // Ambient без частиц: эффект обновляется раз в 2 секунды и не мигает перед окончанием.
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, EFFECT_DURATION_TICKS, 0, true, false, true));
        }
    }

    /** Раз в 2 секунды обновляет эффекты чипов у игроков онлайн. */
    public static void onServerTick(MinecraftServer server) {
        if (server.getTickCount() % EFFECT_REFRESH_TICKS != 0) {
            return;
        }
        EconomyData economy = EconomyData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PlayerQuestData data = economy.peek(player.getUUID());
            if (data != null) {
                applyEffects(player, data);
            }
        }
    }
}
