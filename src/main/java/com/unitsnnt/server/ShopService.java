package com.unitsnnt.server;

import com.unitsnnt.network.CreateQuestPacket;
import com.unitsnnt.quest.QuestDefinition;
import com.unitsnnt.quest.QuestRegistry;
import com.unitsnnt.quest.QuestRequirement;
import com.unitsnnt.quest.QuestText;
import com.unitsnnt.shop.ShopListing;
import com.unitsnnt.shop.ShopRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Серверная логика магазина и «творческих» действий: покупка, публикация товара
 * и создание задания из GUI (последние два доступны только игрокам в креативе).
 * Клиенту ничего не доверяется: цена, количество, режим игры и баланс проверяются здесь.
 */
public final class ShopService {

    private static final int MAX_NBT_LENGTH = 8192;
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    private ShopService() {
    }

    // ------------------------------------------------------------------ покупка

    public static void buy(ServerPlayer player, long listingId, int quantity) {
        ShopListing listing = ShopRegistry.get(listingId);
        if (listing == null) {
            QuestService.fail(player, "Товар не найден.");
            return;
        }
        if (quantity < 1 || quantity > listing.maxQuantity()) {
            QuestService.fail(player, "Недопустимое количество.");
            return;
        }

        long total;
        try {
            total = Math.multiplyExact(listing.price(), (long) quantity);
        } catch (ArithmeticException exception) {
            QuestService.fail(player, "Слишком большая сумма.");
            return;
        }

        PlayerQuestData data = QuestService.data(player);
        if (data.balance < total) {
            QuestService.fail(player, "Недостаточно средств.");
            return;
        }

        data.balance -= total;
        QuestService.markDirty(player);

        ItemStack reward = listing.stack().copy();
        reward.setCount(quantity);
        player.getInventory().add(reward);
        if (!reward.isEmpty()) {
            // Не поместилось в инвентарь — выбрасываем остаток под ноги.
            player.drop(reward, false);
        }

        QuestService.sendData(player);
        QuestService.ok(player, "Куплено: " + listing.stack().getHoverName().getString()
                + " x" + quantity + " за " + total);
    }

    // ------------------------------------------------------------------ публикация товара

    public static void publish(ServerPlayer player, ItemStack stack, long price, String rawDescription) {
        if (!player.isCreative()) {
            QuestService.fail(player, "Выставлять товары можно только в творческом режиме.");
            return;
        }
        if (stack == null || stack.isEmpty()) {
            QuestService.fail(player, "Выберите предмет.");
            return;
        }
        if (stack.hasTag() && stack.getTag().toString().length() > MAX_NBT_LENGTH) {
            QuestService.fail(player, "У предмета слишком большие данные (NBT).");
            return;
        }
        if (price < 1 || price > ShopListing.MAX_PRICE) {
            QuestService.fail(player, "Цена должна быть от 1 до " + ShopListing.MAX_PRICE + ".");
            return;
        }

        String description = clean(rawDescription, ShopListing.MAX_DESCRIPTION_LENGTH);
        ShopListing listing = ShopRegistry.add(stack, price, description);
        if (listing == null) {
            QuestService.fail(player, "Достигнут лимит товаров: " + ShopRegistry.MAX_LISTINGS);
            return;
        }

        QuestService.onShopChanged(player.server);
        QuestService.ok(player, "Товар выставлен: " + listing.stack().getHoverName().getString());
    }

    // ------------------------------------------------------------------ создание задания

    public static void createQuest(ServerPlayer player, CreateQuestPacket packet) {
        if (!player.isCreative()) {
            QuestService.fail(player, "Создавать задания можно только в творческом режиме.");
            return;
        }

        String title = clean(packet.title(), CreateQuestPacket.MAX_TITLE);
        if (title.isEmpty()) {
            QuestService.fail(player, "Введите название задания.");
            return;
        }
        if (QuestRegistry.size() >= QuestRegistry.MAX_QUESTS) {
            QuestService.fail(player, "Достигнут лимит заданий: " + QuestRegistry.MAX_QUESTS);
            return;
        }

        // --- предметы: «minecraft:oak_log 16, coal 8» ---
        List<QuestRequirement> requirements = new ArrayList<>();
        String itemsError = parseRequirements(packet.itemsText(), requirements);
        if (itemsError != null) {
            QuestService.fail(player, itemsError);
            return;
        }
        if (requirements.isEmpty()) {
            QuestService.fail(player, "Укажите хотя бы один предмет, например: minecraft:oak_log 16");
            return;
        }

        // --- иконка ---
        String icon = packet.icon() == null ? "" : packet.icon().trim();
        if (!icon.isEmpty()) {
            ResourceLocation iconLocation = ResourceLocation.tryParse(icon);
            if (iconLocation == null || !ForgeRegistries.ITEMS.containsKey(iconLocation)) {
                QuestService.fail(player, "Неизвестный предмет для иконки.");
                return;
            }
            icon = iconLocation.toString();
        }

        // --- кому показывать: пусто или @a — всем, иначе ники через запятую ---
        List<String> visibleTo = new ArrayList<>();
        String visibleError = parseVisibleTo(packet.visibleToText(), visibleTo);
        if (visibleError != null) {
            QuestService.fail(player, visibleError);
            return;
        }

        long reward = Math.max(0L, Math.min(QuestDefinition.MAX_REWARD, packet.reward()));
        String description = clean(packet.description(), CreateQuestPacket.MAX_DESCRIPTION);

        QuestDefinition quest = new QuestDefinition(QuestRegistry.nextFreeId(), title, description, icon,
                reward, requirements, visibleTo, packet.main());
        QuestRegistry.put(quest);
        QuestService.onQuestsChanged(player.server);
        QuestService.ok(player, "Задание создано: " + QuestText.strip(title));
        if (quest.main()) {
            QuestService.announceMainQuest(player.server, quest);
        }
    }

    /** @return текст ошибки или {@code null}, если всё разобрано */
    private static String parseRequirements(String text, List<QuestRequirement> out) {
        Map<String, Integer> merged = new LinkedHashMap<>();
        for (String token : text.split(",")) {
            String entry = token.trim();
            if (entry.isEmpty()) {
                continue;
            }
            String[] parts = entry.split("\\s+");
            ResourceLocation location = ResourceLocation.tryParse(parts[0]);
            if (location == null || !ForgeRegistries.ITEMS.containsKey(location)) {
                return "Неизвестный предмет: " + parts[0];
            }
            int count = 1;
            if (parts.length > 1) {
                String number = parts[1].replaceFirst("^[xXхХ×]", "");
                try {
                    count = Integer.parseInt(number);
                } catch (NumberFormatException exception) {
                    return "Неверное количество у предмета " + parts[0] + ": " + parts[1];
                }
                if (count < 1 || count > QuestRequirement.MAX_COUNT) {
                    return "Количество должно быть от 1 до " + QuestRequirement.MAX_COUNT + ".";
                }
            }
            merged.put(location.toString(), count);
        }
        if (merged.size() > QuestDefinition.MAX_REQUIREMENTS) {
            return "Слишком много предметов (максимум " + QuestDefinition.MAX_REQUIREMENTS + ").";
        }
        merged.forEach((item, count) -> out.add(new QuestRequirement(item, count)));
        return null;
    }

    private static String parseVisibleTo(String text, List<String> out) {
        for (String token : text.split(",")) {
            String name = token.trim();
            if (name.isEmpty()) {
                continue;
            }
            if (name.equals("@a") || name.equalsIgnoreCase("all") || name.equalsIgnoreCase("все") || name.equals("*")) {
                out.clear();
                return null;
            }
            if (!PLAYER_NAME.matcher(name).matches()) {
                return "Некорректный ник: " + name;
            }
            out.add(name);
        }
        if (out.size() > QuestDefinition.MAX_VISIBLE_NAMES) {
            return "Слишком много игроков (максимум " + QuestDefinition.MAX_VISIBLE_NAMES + ").";
        }
        return null;
    }

    /** Убирает управляющие символы и пробелы по краям, обрезает до лимита. */
    private static String clean(String value, int max) {
        if (value == null) {
            return "";
        }
        String text = value.replaceAll("\\p{Cntrl}", " ").trim();
        return text.length() <= max ? text : text.substring(0, max);
    }
}
