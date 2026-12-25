package org.xiaofang_dev.xfxzmod;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MiniUserManager {
    private enum State { IDLE, ADD_USER, ADD_PASS, RM_USER, RM_PASS }
    private static final Map<UUID, State> states = new HashMap<>();
    private static final Map<UUID, String> tempUser = new HashMap<>();

    public static void onChat(ServerPlayer player, String message) {
        UUID id = player.getUUID();
        State s = states.getOrDefault(id, State.IDLE);
        if (s == State.IDLE) return;

        Path configRoot = FabricLoader.getInstance().getConfigDir().resolve("xfxz");
        boolean useChroot = false;
        try {
            Path configFile = configRoot.resolve("config.yml");
            if (Files.exists(configFile)) {
                for (String line : Files.readAllLines(configFile)) {
                    line = line.trim();
                    if (line.startsWith("use-chroot=")) useChroot = Boolean.parseBoolean(line.substring(11));
                }
            }
        } catch (Exception ignored) {}

        String execPath;
        if (useChroot) {
            Path chrootExec = configRoot.resolve("depends/chroot");
            execPath = Files.exists(chrootExec) ? chrootExec.toAbsolutePath().toString() : "chroot";
        } else {
            Path prootExec = configRoot.resolve("depends/proot");
            execPath = Files.exists(prootExec) ? prootExec.toAbsolutePath().toString() : "proot";
        }

        Path miniPath = configRoot.resolve("mini");

        if (s == State.ADD_USER) {
            if (message.equalsIgnoreCase("root")) {
                player.sendSystemMessage(Component.literal("不能使用 root 用户名，请重新输入"));
                return;
            }
            tempUser.put(id, message);
            states.put(id, State.ADD_PASS);
            player.sendSystemMessage(Component.literal("请输入密码:"));
        } else if (s == State.ADD_PASS) {
            String user = tempUser.get(id);
            String pass = message;
            String cmd = "useradd -m -s /bin/bash " + user + " && echo '" + user + ":" + pass + "' | chpasswd && usermod -aG sudo " + user + " && echo '" + user + " ALL=(ALL) ALL' > /etc/sudoers.d/" + user + " && chmod 440 /etc/sudoers.d/" + user;
            execMini(execPath, miniPath, useChroot, cmd);
            player.sendSystemMessage(Component.literal("用户 " + user + " 创建成功（已加入 sudo 组）"));
            states.put(id, State.IDLE);
            tempUser.remove(id);
        } else if (s == State.RM_USER) {
            if (message.equalsIgnoreCase("root")) {
                player.sendSystemMessage(Component.literal("不能删除 root 用户，请输入其他用户名"));
                return;
            }
            tempUser.put(id, message);
            states.put(id, State.RM_PASS);
            player.sendSystemMessage(Component.literal("请再次输入该用户的密码以确认删除:"));
        } else if (s == State.RM_PASS) {
            String user = tempUser.get(id);
            String pass = message;
            if (checkPass(execPath, miniPath, useChroot, user, pass)) {
                execMini(execPath, miniPath, useChroot, "userdel -r " + user + " && rm -f /etc/sudoers.d/" + user);
                player.sendSystemMessage(Component.literal("用户 " + user + " 已删除"));
            } else {
                player.sendSystemMessage(Component.literal("密码错误，取消删除。"));
            }
            states.put(id, State.IDLE);
            tempUser.remove(id);
        }
    }

    private static boolean checkPass(String execPath, Path miniPath, boolean useChroot, String user, String pass) {
        try {
            ProcessBuilder pb;
            String cmd = "echo '" + user + ":" + pass + "' | chpasswd --crypt-method NONE";
            if (useChroot) {
                pb = new ProcessBuilder(execPath, miniPath.toAbsolutePath().toString(), "/bin/bash", "-c",
                        "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; " + cmd);
            } else {
                pb = new ProcessBuilder(execPath, "-0", "-l", "-r", miniPath.toAbsolutePath().toString(),
                        "-b", "/dev", "-b", "/proc", "-b", "/sys", "-b", "/etc/resolv.conf", "-w", "/root",
                        "/bin/bash", "-c", "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; " + cmd);
                pb.environment().remove("LD_PRELOAD");
            }
            Process p = pb.start();
            return p.waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static void execMini(String execPath, Path miniPath, boolean useChroot, String cmd) {
        try {
            ProcessBuilder pb;
            if (useChroot) {
                pb = new ProcessBuilder(execPath, miniPath.toAbsolutePath().toString(), "/bin/bash", "-c",
                        "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; " + cmd);
            } else {
                pb = new ProcessBuilder(execPath, "-0", "-l", "-r", miniPath.toAbsolutePath().toString(),
                        "-b", "/dev", "-b", "/proc", "-b", "/sys", "-b", "/etc/resolv.conf", "-w", "/root",
                        "/bin/bash", "-c", "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; " + cmd);
                pb.environment().remove("LD_PRELOAD");
            }
            pb.start();
        } catch (Exception e) {
            XfxzMod.LOGGER.error("执行 mini 命令失败", e);
        }
    }

    public static int startAdd(ServerPlayer player) {
        states.put(player.getUUID(), State.ADD_USER);
        player.sendSystemMessage(Component.literal("请输入用户名:"));
        return 1;
    }

    public static int startRm(ServerPlayer player) {
        states.put(player.getUUID(), State.RM_USER);
        player.sendSystemMessage(Component.literal("请输入要删除的用户名:"));
        return 1;
    }

    public static boolean isWaiting(UUID uuid) {
        return states.getOrDefault(uuid, State.IDLE) != State.IDLE;
    }
}
