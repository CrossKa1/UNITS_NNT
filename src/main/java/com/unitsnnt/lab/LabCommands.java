package com.unitsnnt.lab;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;

/**
 * Команды Лаборатории (нужен уровень OP 2):
 * <pre>
 * /worldspawnpoint [x y z]          задать точку спавна Лаборатории
 * /labtp                            телепортироваться в Лабораторию
 * /labtp &lt;игроки&gt;                   телепортировать игроков в Лабораторию
 * /labtp exit [игроки]              вернуть из Лаборатории
 * </pre>
 */
public final class LabCommands {

    private static final int PERMISSION = 2;

    private LabCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("worldspawnpoint")
                .requires(source -> source.hasPermission(PERMISSION))
                .executes(context -> setSpawn(context, null))
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(context -> setSpawn(context, BlockPosArgument.getBlockPos(context, "pos")))));

        dispatcher.register(Commands.literal("labtp")
                .requires(source -> source.hasPermission(PERMISSION))
                .executes(context -> enter(context, List.of(context.getSource().getPlayerOrException())))
                .then(Commands.literal("exit")
                        .executes(context -> exit(context, List.of(context.getSource().getPlayerOrException())))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(context -> exit(context, EntityArgument.getPlayers(context, "targets")))))
                .then(Commands.argument("targets", EntityArgument.players())
                        .executes(context -> enter(context, EntityArgument.getPlayers(context, "targets")))));
    }

    private static int setSpawn(CommandContext<CommandSourceStack> context, BlockPos explicit) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        BlockPos pos = explicit;
        if (pos == null) {
            // Без координат берём позицию команды, если она выполнена в Лаборатории, иначе (0, 64, 0).
            boolean inLab = source.getLevel().dimension() == UnitsDimensions.LAB;
            pos = inLab ? BlockPos.containing(source.getPosition()) : new BlockPos(0, 64, 0);
        }
        if (!LabService.setSpawn(source.getServer(), pos)) {
            source.sendFailure(message("Измерение «Лаборатория» не загружено.", ChatFormatting.RED));
            return 0;
        }
        final BlockPos finalPos = pos;
        source.sendSuccess(() -> message("Точка спавна Лаборатории: " + finalPos.getX() + " " + finalPos.getY()
                + " " + finalPos.getZ() + ". Чанки предзагружены.", ChatFormatting.GREEN), true);
        return 1;
    }

    private static int enter(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> targets) {
        CommandSourceStack source = context.getSource();
        int done = 0;
        for (ServerPlayer player : targets) {
            String error = LabService.teleportIn(player);
            if (error != null) {
                source.sendFailure(message(error, ChatFormatting.RED));
                return done;
            }
            done++;
        }
        final int count = done;
        source.sendSuccess(() -> message("В Лабораторию телепортировано игроков: " + count, ChatFormatting.GREEN), true);
        return done;
    }

    private static int exit(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> targets) {
        for (ServerPlayer player : targets) {
            LabService.teleportOut(player);
        }
        final int count = targets.size();
        context.getSource().sendSuccess(() -> message("Из Лаборатории возвращено игроков: " + count,
                ChatFormatting.GREEN), true);
        return count;
    }

    private static Component message(String text, ChatFormatting color) {
        return Component.literal("[Лаборатория] ").withStyle(ChatFormatting.DARK_GREEN)
                .append(Component.literal(text).withStyle(color));
    }
}
