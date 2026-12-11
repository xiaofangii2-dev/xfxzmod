package org.xiaofang_dev.xfxzmod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;

public class AiChatCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ai")
                .then(Commands.literal("chat")
                        .then(Commands.argument("enabled", StringArgument.string())
                                .executes(AiChatCommand::run))));
    }

    private static int run(CommandContext<CommandSourceStack> ctx) {
        var source = ctx.getSource();
        if (!(source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) {
            source.sendFailure(Component.literal("该命令只能由玩家执行"));
            return 0;
        }
        String val = StringArgument.getString(ctx, "enabled").toLowerCase();
        if (!val.equals("true") && !val.equals("false")) {
            source.sendFailure(Component.literal("参数只能是 true 或 false"));
            return 0;
        }
        boolean on = val.equals("true");
        AiChatManager.toggle(player.getUUID(), on);
        source.sendSuccess(() -> Component.literal("AI 聊天模式: " + (on ? "开启" : "关闭")), false);
        return 1;
    }
}
