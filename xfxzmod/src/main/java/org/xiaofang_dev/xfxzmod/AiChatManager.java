package org.xiaofang_dev.xfxzmod;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class AiChatManager {
    private static final Set<UUID> ENABLED = ConcurrentHashMap.newKeySet();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    public static boolean toggle(UUID uuid, boolean on) {
        if (on) return ENABLED.add(uuid);
        ENABLED.remove(uuid);
        return false;
    }

    public static boolean isEnabled(UUID uuid) { return ENABLED.contains(uuid); }

    public static void ask(MinecraftServer server, ServerPlayer player, String message) {
        try {
            String playerName = player.getName().getString();
            String sessionId = "xfxz-" + playerName;

            JsonObject body = new JsonObject();
            body.addProperty("model", AiConfig.model);
            
            JsonArray messages = new JsonArray();
            JsonObject sysMsg = new JsonObject();
            sysMsg.addProperty("role", "system");
            sysMsg.addProperty("content", "你是 xfxz 服务器的聊天 AI Xenon。");
            messages.add(sysMsg);

            JsonObject userMsg = new JsonObject();
            userMsg.addProperty("role", "user");
            userMsg.addProperty("content", message);
            messages.add(userMsg);

            body.add("messages", messages);
            body.addProperty("stream", false);
            body.addProperty("temperature", 0.7);
            body.addProperty("max_tokens", 512);
            body.addProperty("player", playerName);
            body.addProperty("session_id", sessionId);

            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(AiConfig.apiUrl))
                    .header("Content-Type", "application/json");
            if (!AiConfig.apiKey.isEmpty()) {
                builder.header("Authorization", "Bearer " + AiConfig.apiKey);
            }
            HttpRequest req = builder
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                    .build();

            CLIENT.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                    .thenAccept(resp -> {
                        String reply;
                        try {
                            JsonObject json = JsonParser.parseString(resp.body()).getAsJsonObject();
                            int code = json.get("code").getAsInt();
                            if (code == 0) {
                                reply = json.getAsJsonObject("data").get("reply").getAsString();
                            } else {
                                reply = "协议错误(" + code + "): " + json.get("message").getAsString();
                            }
                        } catch (Exception e) {
                            reply = "解析 Xefex 响应失败: " + e.getMessage();
                        }
                        final String r = reply;
                        server.execute(() -> player.sendSystemMessage(Component.literal("Xenon: " + r)));
                    })
                    .exceptionally(ex -> {
                        server.execute(() -> player.sendSystemMessage(Component.literal("AI 请求失败: " + ex.getMessage())));
                        return null;
                    });
        } catch (Exception e) {
            player.sendSystemMessage(Component.literal("AI 请求异常: " + e.getMessage()));
        }
    }
}
