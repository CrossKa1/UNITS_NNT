package com.unitsnnt.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.unitsnnt.network.OpenMenuPacket;
import com.unitsnnt.network.QuestNetwork;
import com.unitsnnt.quest.QuestDefinition;
import com.unitsnnt.quest.QuestRegistry;
import com.unitsnnt.quest.QuestRequirement;
import com.unitsnnt.quest.QuestText;
import com.unitsnnt.shop.ShopListing;
import com.unitsnnt.shop.ShopRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Команды мода.
 *
 * <p>Для всех игроков: {@code /quests} (или {@code /quest}) — открыть главное меню.</p>
 *
 * <p>Для администраторов (уровень OP 4):</p>
 * <pre>
 * /questadmin list
 * /questadmin reload
 * /questadmin create &lt;id&gt; &lt;заголовок&gt;
 * /questadmin remove &lt;id&gt;
 * /questadmin category &lt;id&gt; main|side
 * /questadmin title &lt;id&gt; &lt;текст&gt;
 * /questadmin description &lt;id&gt; &lt;текст&gt;
 * /questadmin reward &lt;id&gt; &lt;сумма&gt;
 * /questadmin item add &lt;id&gt; &lt;предмет&gt; &lt;количество&gt;
 * /questadmin item clear &lt;id&gt;
 * /questadmin give &lt;игроки&gt; &lt;id&gt;
 * /questadmin reset &lt;игроки&gt; &lt;id&gt;
 * /questadmin balance &lt;игроки&gt; set|add &lt;сумма&gt;
 * /questadmin shop list
 * /questadmin shop remove &lt;номер&gt;
 * </pre>
 */
public final class QuestCommands {

    private static final int ADMIN_LEVEL = 4;
    private static final String NO_PLAYERS = "Не найдено ни одного игрока по указанному селектору.";

    private QuestCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext context) {
        dispatcher.register(Commands.literal("quests").executes(QuestCommands::open));
        dispatcher.register(Commands.literal("quest").executes(QuestCommands::open));
        dispatcher.register(buildAdmin(context));
    }

    // ------------------------------------------------------------------ построение дерева

    private static LiteralArgumentBuilder<CommandSourceStack> buildAdmin(CommandBuildContext context) {
        return Commands.literal("questadmin")
                .requires(source -> source.hasPermission(ADMIN_LEVEL))
                .then(Commands.literal("list").executes(QuestCommands::list))
                .then(Commands.literal("reload").executes(QuestCommands::reload))
                .then(Commands.literal("create")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .then(Commands.argument("title", StringArgumentType.greedyString())
                                        .executes(QuestCommands::create))))
                .then(Commands.literal("remove")
                        .then(questId().executes(QuestCommands::remove)))
                .then(Commands.literal("category")
                        .then(questId()
                                .then(Commands.literal("main").executes(commandContext -> category(commandContext, true)))
                                .then(Commands.literal("side").executes(commandContext -> category(commandContext, false)))))
                .then(Commands.literal("title")
                        .then(questId()
                                .then(Commands.argument("text", StringArgumentType.greedyString())
                                        .executes(commandContext -> editText(commandContext, true)))))
                .then(Commands.literal("description")
                        .then(questId()
                                .then(Commands.argument("text", StringArgumentType.greedyString())
                                        .executes(commandContext -> editText(commandContext, false)))))
                .then(Commands.literal("reward")
                        .then(questId()
                                .then(Commands.argument("amount", LongArgumentType.longArg(0, QuestDefinition.MAX_REWARD))
                                        .executes(QuestCommands::reward))))
                .then(Commands.literal("item")
                        .then(Commands.literal("add")
                                .then(questId()
                                        .then(Commands.argument("item", ItemArgument.item(context))
                                                .then(Commands.argument("count",
                                                                IntegerArgumentType.integer(1, QuestRequirement.MAX_COUNT))
                                                        .executes(QuestCommands::itemAdd)))))
                        .then(Commands.literal("clear")
                                .then(questId().executes(QuestCommands::itemClear))))
                .then(Commands.literal("give")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(questId().executes(commandContext -> assign(commandContext, true)))))
                .then(Commands.literal("reset")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(questId().executes(commandContext -> assign(commandContext, false)))))
                .then(Commands.literal("shop")
                        .then(Commands.literal("list").executes(QuestCommands::shopList))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("listing", LongArgumentType.longArg(1))
                                        .executes(QuestCommands::shopRemove))))
                .then(Commands.literal("balance")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.literal("set")
                                        .then(Commands.argument("amount",
                                                        LongArgumentType.longArg(0, PlayerQuestData.MAX_BALANCE))
                                                .executes(commandContext -> balance(commandContext, true))))
                                .then(Commands.literal("add")
                                        .then(Commands.argument("amount",
                                                        LongArgumentType.longArg(-PlayerQuestData.MAX_BALANCE,
                                                                PlayerQuestData.MAX_BALANCE))
                                                .executes(commandContext -> balance(commandContext, false))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> questId() {
        return Commands.argument("id", StringArgumentType.word())
                .suggests((commandContext, builder) -> SharedSuggestionProvider.suggest(QuestRegistry.ids(), builder));
    }

    // ------------------------------------------------------------------ пользовательская команда

    private static int open(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        QuestNetwork.sendTo(player, new OpenMenuPacket());
        return 1;
    }

    // ------------------------------------------------------------------ управление заданиями

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (QuestRegistry.size() == 0) {
            source.sendSuccess(() -> feedback("Заданий нет. Создайте: /questadmin create <id> <заголовок>",
                    ChatFormatting.YELLOW), false);
            return 0;
        }
        for (QuestDefinition quest : QuestRegistry.all()) {
            String line = quest.id() + " — " + QuestText.strip(quest.title())
                    + " (награда: " + quest.reward() + ", предметов: " + quest.requirements().size() + ")";
            source.sendSuccess(() -> feedback(line, ChatFormatting.WHITE), false);
        }
        return QuestRegistry.size();
    }

    private static int reload(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        try {
            int count = QuestRegistry.load();
            QuestService.onQuestsChanged(source.getServer());
            source.sendSuccess(() -> feedback("Задания перезагружены: " + count, ChatFormatting.GREEN), true);
            return count;
        } catch (IOException exception) {
            source.sendFailure(feedback("Не удалось загрузить quests.json: " + exception.getMessage(),
                    ChatFormatting.RED));
            return 0;
        }
    }

    private static int create(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, "id");
        String title = StringArgumentType.getString(context, "title");

        if (!QuestDefinition.ID_PATTERN.matcher(id).matches()) {
            source.sendFailure(feedback("Недопустимый id: только A-Z a-z 0-9 _ . - и не длиннее "
                    + QuestDefinition.MAX_ID_LENGTH + " символов.", ChatFormatting.RED));
            return 0;
        }
        if (QuestRegistry.get(id) != null) {
            source.sendFailure(feedback("Задание с таким id уже существует.", ChatFormatting.RED));
            return 0;
        }
        if (QuestRegistry.size() >= QuestRegistry.MAX_QUESTS) {
            source.sendFailure(feedback("Достигнут лимит заданий: " + QuestRegistry.MAX_QUESTS, ChatFormatting.RED));
            return 0;
        }
        return apply(source, new QuestDefinition(id, title, "", "", 0, List.of(), List.of(), true),
                "Задание создано. Добавьте предметы: /questadmin item add " + id + " <предмет> <кол-во>");
    }

    private static int remove(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, "id");
        if (!QuestRegistry.remove(id)) {
            source.sendFailure(feedback("Задание не найдено: " + id, ChatFormatting.RED));
            return 0;
        }
        QuestService.onQuestsChanged(source.getServer());
        source.sendSuccess(() -> feedback("Задание удалено: " + id, ChatFormatting.GREEN), true);
        return 1;
    }

    private static int editText(CommandContext<CommandSourceStack> context, boolean title) {
        QuestDefinition quest = require(context);
        if (quest == null) {
            return 0;
        }
        String text = StringArgumentType.getString(context, "text");
        QuestDefinition updated = title ? quest.withTitle(text) : quest.withDescription(text);
        return apply(context.getSource(), updated, title ? "Заголовок обновлён." : "Описание обновлено.");
    }

    private static int category(CommandContext<CommandSourceStack> context, boolean main) {
        QuestDefinition quest = require(context);
        if (quest == null) {
            return 0;
        }
        return apply(context.getSource(), quest.withMain(main), main ? "Категория: основной квест." : "Категория: побочный квест.");
    }

    private static int reward(CommandContext<CommandSourceStack> context) {
        QuestDefinition quest = require(context);
        if (quest == null) {
            return 0;
        }
        long amount = LongArgumentType.getLong(context, "amount");
        return apply(context.getSource(), quest.withReward(amount), "Награда обновлена: " + amount);
    }

    private static int itemAdd(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        QuestDefinition quest = require(context);
        if (quest == null) {
            return 0;
        }
        Item item = ItemArgument.getItem(context, "item").getItem();
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
        if (key == null) {
            context.getSource().sendFailure(feedback("Неизвестный предмет.", ChatFormatting.RED));
            return 0;
        }
        int count = IntegerArgumentType.getInteger(context, "count");

        List<QuestRequirement> requirements = new ArrayList<>(quest.requirements());
        requirements.removeIf(requirement -> requirement.item().equals(key.toString()));
        if (requirements.size() >= QuestDefinition.MAX_REQUIREMENTS) {
            context.getSource().sendFailure(feedback("В задании не может быть больше "
                    + QuestDefinition.MAX_REQUIREMENTS + " предметов.", ChatFormatting.RED));
            return 0;
        }
        requirements.add(new QuestRequirement(key.toString(), count));
        return apply(context.getSource(), quest.withRequirements(requirements),
                "Требование добавлено: " + key + " x" + count);
    }

    private static int itemClear(CommandContext<CommandSourceStack> context) {
        QuestDefinition quest = require(context);
        if (quest == null) {
            return 0;
        }
        return apply(context.getSource(), quest.withRequirements(List.of()), "Список предметов очищен.");
    }

    /** Сохраняет изменённое задание в файл и рассылает его игрокам. */
    private static int apply(CommandSourceStack source, QuestDefinition updated, String okMessage) {
        boolean saved = QuestRegistry.put(updated);
        QuestService.onQuestsChanged(source.getServer());
        String message = saved ? okMessage : okMessage + " (файл quests.json записать не удалось, см. лог)";
        source.sendSuccess(() -> feedback(message, saved ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
        return 1;
    }

    private static QuestDefinition require(CommandContext<CommandSourceStack> context) {
        String id = StringArgumentType.getString(context, "id");
        QuestDefinition quest = QuestRegistry.get(id);
        if (quest == null) {
            context.getSource().sendFailure(feedback("Задание не найдено: " + id, ChatFormatting.RED));
        }
        return quest;
    }

    // ------------------------------------------------------------------ выдача и баланс

    private static int assign(CommandContext<CommandSourceStack> context, boolean give) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        Collection<ServerPlayer> targets = EntityArgument.getOptionalPlayers(context, "targets");
        if (targets.isEmpty()) {
            source.sendFailure(feedback(NO_PLAYERS, ChatFormatting.RED));
            return 0;
        }
        QuestDefinition quest = require(context);
        if (quest == null) {
            return 0;
        }

        for (ServerPlayer player : targets) {
            if (give) {
                QuestService.give(player, quest);
            } else {
                QuestService.reset(player, quest);
            }
        }

        final int count = targets.size();
        source.sendSuccess(() -> feedback((give ? "Задание выдано. " : "Задание сброшено. ")
                + "Игроков: " + count, ChatFormatting.GREEN), true);
        return count;
    }

    private static int balance(CommandContext<CommandSourceStack> context, boolean set) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        Collection<ServerPlayer> targets = EntityArgument.getOptionalPlayers(context, "targets");
        if (targets.isEmpty()) {
            source.sendFailure(feedback(NO_PLAYERS, ChatFormatting.RED));
            return 0;
        }
        long amount = LongArgumentType.getLong(context, "amount");

        for (ServerPlayer player : targets) {
            if (set) {
                QuestService.setBalance(player, amount);
            } else {
                QuestService.addBalance(player, amount);
            }
        }

        final int count = targets.size();
        source.sendSuccess(() -> feedback("Баланс обновлён. Игроков: " + count, ChatFormatting.GREEN), true);
        return count;
    }

    // ------------------------------------------------------------------ магазин

    private static int shopList(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (ShopRegistry.size() == 0) {
            source.sendSuccess(() -> feedback("Магазин пуст.", ChatFormatting.YELLOW), false);
            return 0;
        }
        for (ShopListing listing : ShopRegistry.all()) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(listing.stack().getItem());
            String line = "#" + listing.id() + " — " + key + " (цена: " + listing.price() + ")";
            source.sendSuccess(() -> feedback(line, ChatFormatting.WHITE), false);
        }
        return ShopRegistry.size();
    }

    private static int shopRemove(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        long id = LongArgumentType.getLong(context, "listing");
        if (!ShopRegistry.remove(id)) {
            source.sendFailure(feedback("Товар не найден: #" + id, ChatFormatting.RED));
            return 0;
        }
        QuestService.onShopChanged(source.getServer());
        source.sendSuccess(() -> feedback("Товар удалён: #" + id, ChatFormatting.GREEN), true);
        return 1;
    }

    private static Component feedback(String text, ChatFormatting color) {
        return Component.literal("[Quests] ").withStyle(ChatFormatting.DARK_GREEN)
                .append(Component.literal(text).withStyle(color));
    }
}
