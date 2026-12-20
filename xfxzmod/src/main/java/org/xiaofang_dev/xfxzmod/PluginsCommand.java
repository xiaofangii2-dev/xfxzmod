package org.xiaofang_dev.xfxzmod;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

public class PluginsCommand {
    private static final Path PLUGINS_DIR = Paths.get(System.getProperty("user.dir")).resolve("config/xfxz/plugins");
    private static final Path NEW_PLUGIN_DIR = Paths.get(System.getProperty("user.dir")).resolve("config/xfxz/new_plugin");
    private static final String BASE_URL = "https://github.com/xiaofangii2-dev/xfxzmod/releases/download/plugins/";
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.ALWAYS)
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    public static int list(CommandContext<CommandSourceStack> ctx) {
        if (!isOp(ctx)) return 0;
        if (!Files.exists(PLUGINS_DIR)) {
            ctx.getSource().sendSuccess(() -> Component.literal("插件目录不存在"), false);
            return 1;
        }
        StringBuilder sb = new StringBuilder("插件列表:\n");
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(PLUGINS_DIR, "*.xfxzpe")) {
            for (Path p : stream) {
                String name = readName(p);
                sb.append(name != null ? name : p.getFileName().toString()).append("\n");
            }
        } catch (IOException e) {
            ctx.getSource().sendFailure(Component.literal("读取失败: " + e.getMessage()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    public static int rm(CommandContext<CommandSourceStack> ctx) {
        if (!isOp(ctx)) return 0;
        String id = StringArgument.getString(ctx, "id");
        Path target = PLUGINS_DIR.resolve(id + ".xfxzpe");
        try {
            if (Files.deleteIfExists(target)) {
                ctx.getSource().sendSuccess(() -> Component.literal("已删除: " + id), false);
                return 1;
            } else {
                ctx.getSource().sendFailure(Component.literal("未找到: " + id));
                return 0;
            }
        } catch (IOException e) {
            ctx.getSource().sendFailure(Component.literal("删除失败: " + e.getMessage()));
            return 0;
        }
    }

    public static int add(CommandContext<CommandSourceStack> ctx) {
        if (!isOp(ctx)) return 0;
        String id = StringArgument.getString(ctx, "id");
        String url = BASE_URL + id + ".xfxzpe";
        try {
            Files.createDirectories(PLUGINS_DIR);
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .GET()
                    .header("User-Agent", "xfxzmod")
                    .build();
            HttpResponse<byte[]> resp = CLIENT.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (resp.statusCode() != 200) {
                ctx.getSource().sendFailure(Component.literal("下载失败 HTTP " + resp.statusCode()));
                return 0;
            }
            Files.write(PLUGINS_DIR.resolve(id + ".xfxzpe"), resp.body());
            ctx.getSource().sendSuccess(() -> Component.literal("已下载: " + id + "，重启后生效"), false);
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("下载异常: " + e.getMessage()));
            return 0;
        }
    }

    public static int newPluginList(CommandContext<CommandSourceStack> ctx) {
        if (!Files.exists(NEW_PLUGIN_DIR)) {
            ctx.getSource().sendSuccess(() -> Component.literal("新插件目录不存在"), false);
            return 1;
        }
        StringBuilder sb = new StringBuilder("新插件列表:\n");
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(NEW_PLUGIN_DIR)) {
            for (Path p : stream) if (Files.isDirectory(p)) sb.append("- ").append(p.getFileName().toString()).append("\n");
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("读取失败: " + e.getMessage()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return 1;
    }

    public static int newPluginRm(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgument.getString(ctx, "name");
        Path target = NEW_PLUGIN_DIR.resolve(name);
        if (!Files.exists(target)) {
            ctx.getSource().sendFailure(Component.literal("未找到插件: " + name));
            return 0;
        }
        try {
            Files.walk(target).sorted((p1, p2) -> p2.compareTo(p1)).forEach(p -> { try { Files.delete(p); } catch (Exception ignored) {} });
            ctx.getSource().sendSuccess(() -> Component.literal("已删除插件: " + name), false);
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("删除失败: " + e.getMessage()));
            return 0;
        }
    }

    public static int newPluginAdd(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgument.getString(ctx, "id");
        String baseUrl = XfxzMod.DOMESTIC_ACCELERATION ? "https://gitee.com/xiaofangii2-dev/xfxzmod/releases/download/new_plugin/" : "https://github.com/xiaofangii2-dev/xfxzmod/releases/download/new_plugin/";
        String url = baseUrl + id + ".xfxzpn";
        try {
            Files.createDirectories(NEW_PLUGIN_DIR);
            Path zipFile = Files.createTempFile("xfxzpn-", ".zip");
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).GET().build();
            HttpResponse<Path> resp = CLIENT.send(req, HttpResponse.BodyHandlers.ofFile(zipFile));
            if (resp.statusCode() == 200) {
                try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipFile))) {
                    ZipEntry entry;
                    while ((entry = zis.getNextEntry()) != null) {
                        Path outPath = NEW_PLUGIN_DIR.resolve(entry.getName());
                        if (!outPath.normalize().startsWith(NEW_PLUGIN_DIR)) throw new RuntimeException("Bad zip entry");
                        if (entry.isDirectory()) Files.createDirectories(outPath);
                        else {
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
                ctx.getSource().sendFailure(Component.literal("下载失败 HTTP " + resp.statusCode()));
                return 0;
            }
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("下载异常: " + e.getMessage()));
            return 0;
        }
    }

    private static boolean isOp(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer p)) {
            ctx.getSource().sendFailure(Component.literal("只能由玩家执行"));
            return false;
        }
        if (!OpConfig.isOp(p.getName().getString())) {
            ctx.getSource().sendFailure(Component.literal("你没有权限"));
            return false;
        }
        return true;
    }

    private static String readName(Path xfxzpe) {
        try (ZipFile zip = new ZipFile(xfxzpe.toFile())) {
            ZipEntry entry = zip.getEntry("assets/plugin.xfxzjson");
            if (entry == null) entry = zip.getEntry("META-INF/plugin.xfxzjson");
            if (entry == null) return null;
            try (InputStream in = zip.getInputStream(entry)) {
                String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                int idx = content.indexOf("\"name\"");
                if (idx < 0) return null;
                int colon = content.indexOf(':', idx);
                int q1 = content.indexOf('"', colon);
                int q2 = content.indexOf('"', q1 + 1);
                return content.substring(q1 + 1, q2);
            }
        } catch (IOException e) {
            return null;
        }
    }
}
