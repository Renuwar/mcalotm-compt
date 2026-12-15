package com.mcalotm;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.jakob.lotm.util.BeyonderData;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Player-facing commands (no op needed): /faction ... */
@EventBusSubscriber(modid = "mcalotm")
public final class FactionCommands {
    private static final double REACH = 10.0;

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("faction")
                .then(Commands.literal("recruit").executes(FactionCommands::recruit))
                .then(Commands.literal("dismiss").executes(FactionCommands::dismiss))
                .then(Commands.literal("task")
                        .then(Commands.argument("task", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(FactionTask.ids(), b))
                                .executes(FactionCommands::taskNearest)))
                .then(Commands.literal("taskall")
                        .then(Commands.argument("task", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(FactionTask.ids(), b))
                                .executes(FactionCommands::taskAll)))
                .then(Commands.literal("list").executes(FactionCommands::list))
                .then(Commands.literal("name")
                        .then(Commands.argument("name", StringArgumentType.greedyString()).executes(FactionCommands::rename)))
                .then(Commands.literal("gather").executes(FactionCommands::gather)));
    }

    private static int recruit(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        VillagerEntityMCA v = FactionManager.nearestFree(player, REACH);
        if (v == null) {
            ctx.getSource().sendFailure(Component.literal("No unrecruited villager within " + (int) REACH + " blocks."));
            return 0;
        }
        return FactionManager.recruit(player, v) ? 1 : 0;
    }

    private static int dismiss(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        VillagerEntityMCA v = FactionManager.nearestMember(player, REACH);
        if (v == null) {
            ctx.getSource().sendFailure(Component.literal("None of your villagers is within " + (int) REACH + " blocks."));
            return 0;
        }
        return FactionManager.dismiss(player, v) ? 1 : 0;
    }

    private static FactionTask parseTask(CommandContext<CommandSourceStack> ctx) {
        FactionTask task = FactionTask.byId(StringArgumentType.getString(ctx, "task"));
        if (task == null) {
            ctx.getSource().sendFailure(Component.literal("Unknown task. Use: " + String.join(", ", FactionTask.ids())));
        }
        return task;
    }

    private static int taskNearest(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        FactionTask task = parseTask(ctx);
        if (task == null) {
            return 0;
        }
        VillagerEntityMCA v = FactionManager.nearestMember(player, REACH);
        if (v == null) {
            ctx.getSource().sendFailure(Component.literal("None of your villagers is within " + (int) REACH + " blocks."));
            return 0;
        }
        return FactionManager.setTask(player, v, task, false) ? 1 : 0;
    }

    private static int taskAll(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        FactionTask task = parseTask(ctx);
        if (task == null) {
            return 0;
        }
        MinecraftServer server = src.getServer();
        int changed = 0;
        for (UUID id : new ArrayList<>(FactionData.get(server).members(player.getUUID()).keySet())) {
            VillagerEntityMCA v = Gathering.findLoaded(server, id);
            if (v != null && FactionManager.setTask(player, v, task, true)) {
                changed++;
            }
        }
        int n = changed;
        src.sendSuccess(() -> Component.literal(n + " villager" + (n == 1 ? "" : "s") + " now: " + task.label), false);
        return n;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        MinecraftServer server = src.getServer();
        Map<UUID, String> roster = FactionData.get(server).members(player.getUUID());
        String header = FactionManager.factionName(server, player) + " (" + roster.size() + " member" + (roster.size() == 1 ? "" : "s") + ")";
        src.sendSuccess(() -> Component.literal(header), false);
        for (Map.Entry<UUID, String> e : roster.entrySet()) {
            VillagerEntityMCA v = Gathering.findLoaded(server, e.getKey());
            String line;
            if (v == null) {
                line = "- " + e.getValue() + " | not loaded (too far away)";
            } else {
                LivingEntity le = v;
                String title = BeyonderData.getSequenceName(BeyonderData.getPathway(le), BeyonderData.getSequence(le));
                line = "- " + e.getValue() + " | " + title + " | " + v.getData(ModAttachments.FACTION).taskType().id
                        + " | " + v.blockPosition().toShortString();
            }
            String out = line;
            src.sendSuccess(() -> Component.literal(out), false);
        }
        return roster.size();
    }

    private static int rename(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        String name = StringArgumentType.getString(ctx, "name").trim();
        if (name.isEmpty()) {
            src.sendFailure(Component.literal("The name cannot be empty."));
            return 0;
        }
        if (name.length() > 32) {
            name = name.substring(0, 32);
        }
        FactionData.get(src.getServer()).setName(player.getUUID(), name);
        String shown = name;
        src.sendSuccess(() -> Component.literal("Your faction is now called " + shown + "."), false);
        return 1;
    }

    private static int gather(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player = src.getPlayerOrException();
        int n = Gathering.startFaction((ServerLevel) player.level(), player.position(), player);
        if (n == 0) {
            src.sendFailure(Component.literal("None of your villagers could join the gathering."));
            return 0;
        }
        src.sendSuccess(() -> Component.literal(n + " of your villagers are gathering."), false);
        return n;
    }

    private FactionCommands() {
    }
}
