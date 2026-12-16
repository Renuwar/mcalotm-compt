package com.mcalotm;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.jakob.lotm.util.BeyonderData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = "mcalotm")
public final class ModCommands {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mcalotm")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("inspect").executes(ModCommands::inspect))
                .then(Commands.literal("reroll").executes(ModCommands::reroll))
                // /mcalotm gathering        -> Beyonder villagers around you hold a gathering
                // /mcalotm gathering stop   -> end every running gathering
                .then(Commands.literal("gathering")
                        .executes(ModCommands::gather)
                        .then(Commands.literal("stop").executes(ModCommands::stopGatherings)))
                // /mcalotm awaken <pathway> <sequence>            -> nearest MCA villager within 10 blocks
                // /mcalotm awaken <pathway> <sequence> <targets>  -> any entity selector (non-villagers ignored)
                .then(Commands.literal("awaken")
                        .then(Commands.argument("pathway", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(pathways(), b))
                                .then(Commands.argument("sequence", IntegerArgumentType.integer(0, 9))
                                        .executes(ModCommands::awakenNearest)
                                        .then(Commands.argument("targets", EntityArgument.entities())
                                                .executes(ModCommands::awakenTargets))))));
    }

    private static List<String> pathways() {
        List<String> out = new ArrayList<>();
        for (Object o : BeyonderData.implementedPathways) {
            out.add((String) o);
        }
        return out;
    }

    private static VillagerEntityMCA nearest(CommandSourceStack src) {
        Vec3 pos = src.getPosition();
        List<VillagerEntityMCA> list = src.getLevel().getEntitiesOfClass(VillagerEntityMCA.class, new AABB(pos, pos).inflate(10.0));
        return list.stream().min(Comparator.comparingDouble(v -> v.position().distanceToSqr(pos))).orElse(null);
    }

    private static int inspect(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        VillagerEntityMCA v = nearest(src);
        if (v == null) {
            src.sendFailure(Component.literal("No MCA villager within 10 blocks."));
            return 0;
        }
        VillagerBeyonderData d = v.getData(ModAttachments.DATA);
        PotionCeremony c = v.hasData(ModAttachments.CEREMONY) ? v.getData(ModAttachments.CEREMONY) : PotionCeremony.NONE;
        String text = v.getName().getString() + " | rolled=" + d.rolled() + " destined=" + d.destined() + " applied=" + d.applied()
                + " potential=" + String.format("%.2f", d.potential()) + " | rolled result: " + d.pathway() + " seq " + d.sequence()
                + " | LOTM says: " + (BeyonderData.isBeyonder((LivingEntity) v)
                ? BeyonderData.getPathway((LivingEntity) v) + " seq " + BeyonderData.getSequence((LivingEntity) v)
                : "not a Beyonder")
                + (c.active() ? " | drinking " + c.pathway() + " seq " + c.sequence() + " (" + (c.aligned() ? "will succeed" : "will die") + ", " + c.ticksLeft() + " ticks left)" : "");
        src.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int reroll(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        VillagerEntityMCA v = nearest(src);
        if (v == null) {
            src.sendFailure(Component.literal("No MCA villager within 10 blocks."));
            return 0;
        }
        BeyonderData.clearBeyonderData((LivingEntity) v);
        v.removeData(ModAttachments.CEREMONY);
        v.setData(ModAttachments.DATA, VillagerBeyonderData.UNROLLED);
        src.sendSuccess(() -> Component.literal("Reset " + v.getName().getString() + "; it will re-roll within a second."), true);
        return 1;
    }

    private static int awakenNearest(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        VillagerEntityMCA v = nearest(src);
        if (v == null) {
            src.sendFailure(Component.literal("No MCA villager within 10 blocks."));
            return 0;
        }
        return awaken(src, List.of(v), StringArgumentType.getString(ctx, "pathway"), IntegerArgumentType.getInteger(ctx, "sequence"));
    }

    private static int awakenTargets(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        List<VillagerEntityMCA> villagers = new ArrayList<>();
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            if (e instanceof VillagerEntityMCA v) {
                villagers.add(v);
            }
        }
        if (villagers.isEmpty()) {
            src.sendFailure(Component.literal("No MCA villagers matched."));
            return 0;
        }
        return awaken(src, villagers, StringArgumentType.getString(ctx, "pathway"), IntegerArgumentType.getInteger(ctx, "sequence"));
    }

    /** Instantly makes the villagers Beyonders: no potion, no animation, no risk. */
    private static int awaken(CommandSourceStack src, List<VillagerEntityMCA> villagers, String pathway, int sequence) {
        if (!pathways().contains(pathway)) {
            src.sendFailure(Component.literal("Unknown or unimplemented pathway '" + pathway + "'."));
            return 0;
        }
        int strongest = BeyonderData.getHighestImplementedSequence(pathway);
        if (sequence < strongest) {
            src.sendFailure(Component.literal("Pathway '" + pathway + "' only implements sequence " + strongest + " and weaker."));
            return 0;
        }
        for (VillagerEntityMCA v : villagers) {
            VillagerBeyonderData old = v.getData(ModAttachments.DATA);
            v.removeData(ModAttachments.CEREMONY);
            BeyonderData.setBeyonder((LivingEntity) v, pathway, sequence);
            v.setData(ModAttachments.DATA, new VillagerBeyonderData(true, true, true, pathway, sequence, old.potential()));
            VillagerEvents.ensureGoals(v);
        }
        int n = villagers.size();
        src.sendSuccess(() -> Component.literal("Made " + n + " villager" + (n == 1 ? "" : "s") + " a " + pathway + " Sequence " + sequence + " Beyonder."), true);
        return n;
    }

    private static int gather(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        int n = Gathering.start(src.getLevel(), src.getPosition(), src.getPlayer());
        if (n == 0) {
            src.sendFailure(Component.literal("No available Beyonder villagers within " + Config.GATHERING_RADIUS.get() + " blocks."));
            return 0;
        }
        src.sendSuccess(() -> Component.literal(n + " Beyonder villager" + (n == 1 ? " is" : "s are") + " gathering here."), true);
        return n;
    }

    private static int stopGatherings(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        int n = Gathering.stopAll(src.getServer());
        src.sendSuccess(() -> Component.literal("Ended " + n + " gathering" + (n == 1 ? "" : "s") + "."), true);
        return n;
    }

    private ModCommands() {
    }
}
