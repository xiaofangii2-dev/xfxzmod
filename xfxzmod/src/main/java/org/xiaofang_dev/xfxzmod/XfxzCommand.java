package org.xiaofang_dev.xfxzmod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import org.xiaofang_dev.xfxzpluginloader.XfxzPluginLoader;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.*;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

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
                                        .executes(XfxzCommand::newPluginAdd)))));
    }

    private static int version(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> Component.literal(
                "xfxzmod: " + XfxzMod.MOD_VERSION + "\nxfxzlib: " + XfxzLibVersion.VERSION), false);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        WorldConfig.reload();
        AiConfig.init();
        OpConfig.load();
        boolean ok = XfxzPluginLoader.reload();
        ctx.getSource().sendSuccess(() -> Component.literal(
                ok ? "配置已重载，旧版插件包已重新生成，重启后生效" : "配置已重载"), false);
        return 1;
    }

    private static int opAdd(CommandContext<CommandSourceStack> ctx, boolean op) {
        String player = StringArgument.getString(ctx, "player");
        OpConfig.setOp(player, op);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "玩家 " + player + " 的 OP 状态已设为: " + op), false);
        return 1;
    }

    private static int opList(CommandContext<CommandSourceStack> ctx) {
        Map<String, Boolean> all = OpConfig.all();
        if (all.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("没有 OP 记录"), false);
            return 1;
        }
        StringBuilder sb = new StringBuilder("OP 列表:\n");
        for (Map.Entry<String, Boolean> e : all.entrySet()) {
            sb.append(e.getKey()).append(": ").append(e.getValue()).append("\n");
        }
        ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    private static int newPluginList(CommandContext<CommandSourceStack> ctx) {
        Path dir = Paths.get(System.getProperty("user.dir")).resolve("config/xfxz/new_plugin");
        if (!Files.exists(dir)) {
            ctx.getSource().sendSuccess(() -> Component.literal("新插件目录不存在"), false);
            return 1;
        }
        StringBuilder sb = new StringBuilder("新插件列表:\n");
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path p : stream) {
                if (Files.isDirectory(p)) {
                    sb.append("- ").append(p.getFileName().toString()).append("\n");
                }
            }
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("读取失败: " + e.getMessage()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    private static int newPluginRm(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgument.getString(ctx, "name");
        Path target = Paths.get(System.getProperty("user.dir")).resolve("config/xfxz/new_plugin").resolve(name);
        if (!Files.exists(target)) {
            ctx.getSource().sendFailure(Component.literal("未找到插件: " + name));
            return 0;
        }
        try {
            Files.walk(target)
                    .sorted((p1, p2) -> p2.compareTo(p1))
                    .forEach(p -> {
                        try { Files.delete(p); } catch (Exception ignored) {}
                    });
            ctx.getSource().sendSuccess(() -> Component.literal("已删除插件: " + name), false);
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("删除失败: " + e.getMessage()));
            return 0;
        }
    }

    private static int newPluginAdd(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgument.getString(ctx, "id");
        String baseUrl = XfxzMod.DOMESTIC_ACCELERATION ? 
                "https://gitee.com/xiaofangii2-dev/xfxzmod/releases/download/new_plugin/" : 
                "https://github.com/xiaofangii2-dev/xfxzmod/releases/download/new_plugin/";
        String url = baseUrl + id + ".xfxzpn";

        Path destDir = Paths.get(System.getProperty("user.dir")).resolve("config/xfxz/new_plugin");
        
        try {
            Files.createDirectories(destDir);
            Path zipFile = Files.createTempFile("xfxzpn-", ".zip");
            
            HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).build();
            HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url)).GET().build();
            HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(zipFile));
            
            if (response.statusCode() == 200) {
                try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipFile))) {
                    ZipEntry entry;
                    while ((entry = zis.getNextEntry()) != null) {
                        Path outPath = destDir.resolve(entry.getName());
                        if (!outPath.normalize().startsWith(destDir)) {
                            throw new RuntimeException("Bad zip entry: " + entry.getName());
                        }
                        if (entry.isDirectory()) {
                            Files.createDirectories(outPath);
                        } else {
                            Files.createDirectories(outPath.getParent());
                            Files.copy(zis, outPath, StandardCopyOption.REPLACE_EXISTING);
                        }
                    }
                }
                Files.deleteIfExists(zipFile);
                ctx.getSource().sendSuccess(() -> Component.literal("已成功下载并解压新插件: " + id), false);
                return 1;
            } else {
                Files.deleteIfExists(zipFile);
                int finalCode = response.statusCode();
                ctx.getSource().sendFailure(Component.literal("下载失败 HTTP " + finalCode));
                return 0;
            }
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("下载异常: " + e.getMessage()));
            return 0;
        }
    }
}
