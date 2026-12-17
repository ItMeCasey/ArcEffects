package com.itmecasey.arceffects.server.script;

import com.itmecasey.arceffects.script.EffectDef;
import com.itmecasey.arceffects.script.Overrides;
import com.itmecasey.arceffects.script.TriggerDef;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** {@code /arcfx play|stop|list|validate}, for operators. */
final class ArcFxCommand {
    private ArcFxCommand() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("arcfx")
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                .then(Commands.literal("play")
                        .then(Commands.argument("effect", IdentifierArgument.id())
                                .suggests(SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(ScriptRuntime.EFFECTS.ids(), builder)))
                                .executes(context -> play(context, null))
                                .then(Commands.argument("pos", Vec3Argument.vec3())
                                        .executes(context -> play(context, Vec3Argument.getVec3(context, "pos"))))))
                .then(Commands.literal("stop")
                        .executes(context -> stop(context, null))
                        .then(Commands.argument("effect", IdentifierArgument.id())
                                .suggests(SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(ScriptRuntime.EFFECTS.ids(), builder)))
                                .executes(context -> stop(context, IdentifierArgument.getId(context, "effect").toString()))))
                .then(Commands.literal("list").executes(ArcFxCommand::list))
                .then(Commands.literal("validate").executes(ArcFxCommand::validate)));
    }

    private static void say(CommandContext<CommandSourceStack> context, String text) {
        context.getSource().sendSuccess(() -> Component.literal(text), false);
    }

    private static int play(CommandContext<CommandSourceStack> context, Vec3 pos) {
        CommandSourceStack source = context.getSource();
        String id = IdentifierArgument.getId(context, "effect").toString();
        EffectDef effect = ScriptRuntime.EFFECTS.get(id);
        if (effect == null) {
            source.sendFailure(Component.literal("There is no effect called " + id));
            return 0;
        }
        Entity entity = source.getEntity(), target = null;
        Vec3 origin = pos;
        if (entity != null && entity.level() == source.getLevel()) {
            HitResult look = Triggers.look(entity, 64);
            if (look instanceof EntityHitResult hit) {
                target = hit.getEntity();
            }
            if (origin == null) {
                origin = target != null ? target.position() : look.getLocation();
            }
        }
        if (origin == null) {
            origin = source.getPosition();
        }
        UUID handle = ScriptRuntime.play(id, effect, source.getLevel(), origin, entity, target, Overrides.NONE);
        if (handle == null) {
            source.sendFailure(Component.literal("Too many effects are playing"));
            return 0;
        }
        say(context, "Playing " + id);
        return 1;
    }

    private static int stop(CommandContext<CommandSourceStack> context, String id) {
        int n = ScriptRuntime.stopAll(id);
        say(context, "Stopped " + n + (n == 1 ? " effect" : " effects"));
        return n;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        var effects = ScriptRuntime.EFFECTS.ids();
        var triggers = ScriptRuntime.TRIGGERS.ids();
        say(context, "Effects (" + effects.size() + "): " + String.join(", ", effects));
        say(context, "Triggers (" + triggers.size() + "): " + String.join(", ", triggers));
        say(context, "Playing: " + ScriptRuntime.handles().size());
        return effects.size();
    }

    private static int validate(CommandContext<CommandSourceStack> context) {
        ScriptRuntime.Loaded found = ScriptRuntime.read(context.getSource().getServer());
        List<String> problems = found.problems();
        for (int i = 0; i < problems.size() && i < 20; i++) {
            String problem = problems.get(i);
            context.getSource().sendFailure(Component.literal(problem));
        }
        if (problems.size() > 20) {
            context.getSource().sendFailure(Component.literal("and " + (problems.size() - 20) + " more"));
        }
        for (var entry : found.triggers().entrySet()) {
            TriggerDef trigger = entry.getValue();
            if (!found.effects().containsKey(trigger.play) && ScriptRuntime.EFFECTS.get(trigger.play) == null) {
                context.getSource().sendFailure(Component.literal("Trigger " + entry.getKey() + " plays " + trigger.play + ", and there is no effect with that id"));
            }
        }
        say(context, found.effects().size() + " effects and " + found.triggers().size() + " triggers are valid, "
                + problems.size() + (problems.size() == 1 ? " file has a problem" : " files have problems"));
        return problems.isEmpty() ? 1 : 0;
    }
}
