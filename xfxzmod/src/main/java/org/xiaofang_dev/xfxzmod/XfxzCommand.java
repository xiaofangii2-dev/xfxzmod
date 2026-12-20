package org.xiaofang_dev.xfxzmod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionLevel;
import org.xiaofang_dev.xfxzpluginloader.XfxzPluginLoader;

public class XfxzCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("xfxz")
                .then(Commands.literal("version").executes(XfxzCommand::version))
                .then(Commands.literal("reload").executes(XfxzCommand::reload))
                .then(Commands.literal("op")
                        .then(Commands.literal("add")
                                .then(Commands.argument("player", StringArgument.string())
                                        .executes(ctx -> opAdd(ctx, true))))
                        .then(Commands.literal("rm")
                                .then(Commands.argument("player", StringArgument.string())
                                        .executes(ctx -> opAdd(ctx, false))))
                        .then(Commands.literal("ls").executes(XfxzCommand::opList)))
                .then(Commands.literal("plugins")
                        .then(Commands.literal("list").executes(ctx -> PluginsCommand.list(ctx)))
                        .then(Commands.literal("rm")
                                .then(Commands.argument("id", StringArgument.string())
                                        .executes(ctx -> PluginsCommand.rm(ctx))))
                        .then(Commands.literal("add")
                                .then(Commands.argument("id", StringArgument.string())
                                        .executes(ctx -> PluginsCommand.add(ctx)))))
                .then(Commands.literal("new_plugin")
                        .then(Commands.literal("ls").executes(XfxzCommand::newPluginList))
                        .then(Commands.literal("rm")
                                .then(Commands.argument("name", StringArgument.string())
                                        .executes(XfxzCommand::newPluginRm)))
                        .then(Commands.literal("add")
                                .then(Commands.argument("id", StringArgument.string())
                                        .executes(XfxzCommand::newPluginAdd))))
                .then(Commands.literal("mini")
                        .then(Commands.literal("user")
                                .then(Commands.literal("add").executes(XfxzCommand::miniUserAdd))
                                .then(Commands.literal("rm").executes(XfxzCommand::miniUserRm)))));
    }

    private static boolean checkOp(CommandContext<CommandSourceStack> ctx) {
        var source = ctx.getSource();
        // 控制台直接放行
        if (!(source.getEntity() instanceof net.minecraft.server.level.ServerPlayer)) {
            return true;
        }
        // 用 Fabric 权限 API 检查原版 OP 等级（GAMEMASTERS = 2级权限，原版 OP 默认 4 级）
        if (PermissionPredicates.require(
                net.fabricmc.fabric.api.permission.v1.PermissionNode.of("minecraft", "commands.gamemaster"),
                PermissionLevel.GAMEMASTERS
        ).test(source)) {
            return true;
        }
        // 模组自己的 OP 也放行
        if (source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player
                && OpConfig.isOp(player.getName().getString())) {
            return true;
        }
        ctx.getSource().sendFailure(Component.literal("你没有权限"));
        return false;
    }

    private static boolean checkMini(CommandContext<CommandSourceStack> ctx) {
        if (!FabricLoader.getInstance().isModLoaded("xfxzmod-mini-server")) {
            ctx.getSource().sendFailure(Component.literal("未安装 mini-server，无法使用此命令"));
            return false;
        }
        return true;
    }

    private static int version(CommandContext<CommandSourceStack> ctx) {
        if (!checkOp(ctx)) return 0;
        ctx.getSource().sendSuccess(() -> Component.literal(
                "xfxzmod: " + XfxzMod.MOD_VERSION + "\nxfxzlib: " + XfxzLibVersion.VERSION), false);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        if (!checkOp(ctx)) return 0;
        WorldConfig.reload();
        AiConfig.init();
        OpConfig.load();
        boolean ok = XfxzPluginLoader.reload();
        ctx.getSource().sendSuccess(() -> Component.literal(ok ? "配置已重载" : "配置已重载"), false);
        return 1;
    }

    private static int opAdd(CommandContext<CommandSourceStack> ctx, boolean op) {
        if (!checkOp(ctx)) return 0;
        String player = StringArgument.getString(ctx, "player");
        OpConfig.setOp(player, op);
        ctx.getSource().sendSuccess(() -> Component.literal("玩家 " + player + " 的 OP 状态已设为: " + op), false);
        return 1;
    }

    private static int opList(CommandContext<CommandSourceStack> ctx) {
        if (!checkOp(ctx)) return 0;
        StringBuilder sb = new StringBuilder("OP 列表:\n");
        OpConfig.all().forEach((k, v) -> sb.append(k).append(": ").append(v).append("\n"));
        ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    private static int newPluginList(CommandContext<CommandSourceStack> ctx) { if (!checkOp(ctx)) return 0; return PluginsCommand.newPluginList(ctx); }
    private static int newPluginRm(CommandContext<CommandSourceStack> ctx) { if (!checkOp(ctx)) return 0; return PluginsCommand.newPluginRm(ctx); }
    private static int newPluginAdd(CommandContext<CommandSourceStack> ctx) { if (!checkOp(ctx)) return 0; return PluginsCommand.newPluginAdd(ctx); }

    private static int miniUserAdd(CommandContext<CommandSourceStack> ctx) {
        if (!checkOp(ctx) || !checkMini(ctx)) return 0;
        var player = ctx.getSource().getPlayer();
        if (player != null) MiniUserManager.startAdd(player);
        return 1;
    }

    private static int miniUserRm(CommandContext<CommandSourceStack> ctx) {
        if (!checkOp(ctx) || !checkMini(ctx)) return 0;
        var player = ctx.getSource().getPlayer();
        if (player != null) MiniUserManager.startRm(player);
        return 1;
    }
}
