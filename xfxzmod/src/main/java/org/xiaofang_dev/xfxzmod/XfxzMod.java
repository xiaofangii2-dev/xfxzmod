package org.xiaofang_dev.xfxzmod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

public class XfxzMod implements ModInitializer {
    public static final String MOD_ID = "xfxzmod";
    public static final String MOD_VERSION = "3.0.0";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static boolean DEBUG_MODE = false;
    public static boolean DOMESTIC_ACCELERATION = false;
    public static boolean USE_CHROOT = false;
    public static int SSH_PORT = 2222;

    private static final List<Process> nodeProcesses = new ArrayList<>();

    @Override
    public void onInitialize() {
        loadConfig();
        copyDefaultConfig();
        
        if (FabricLoader.getInstance().isModLoaded("xfxzmod-mini-server")) {
            runInitScript();
        }

        startNodePlugins();
        WorldConfig.reload();
        AiConfig.init();
        OpConfig.load();
        PlayerJoinListener.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            XftpCommand.register(dispatcher);
            AiChatCommand.register(dispatcher);
            XfxzCommand.register(dispatcher);
        });
        AiChatListener.register();
        
        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            if (MiniUserManager.isWaiting(sender.getUUID())) {
                MiniUserManager.onChat(sender, message.signedContent());
            }
        });

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            for (Process p : nodeProcesses) p.destroy();
        }));
        
        LOGGER.info("XFXZ Mod 初始化完成，/xftp、/ai、/xfxz 已注册。");
    }

    private void runInitScript() {
        try {
            boolean isWin = System.getProperty("os.name").toLowerCase().contains("win");
            String scriptName = isWin ? "init.bat" : "init.sh";
            
            InputStream is = getClass().getResourceAsStream("/scripts/" + scriptName);
            if (is == null) return;
            
            Path tempScript = Files.createTempFile("xfxz-init-", isWin ? ".bat" : ".sh");
            Files.copy(is, tempScript, StandardCopyOption.REPLACE_EXISTING);
            tempScript.toFile().setExecutable(true);

            String bashPath = "bash";
            if (Files.exists(Paths.get("/data/data/com.termux/files/usr/bin/bash"))) bashPath = "/data/data/com.termux/files/usr/bin/bash";
            else if (Files.exists(Paths.get("/bin/bash"))) bashPath = "/bin/bash";
            else if (Files.exists(Paths.get("/usr/bin/bash"))) bashPath = "/usr/bin/bash";

            List<String> cmd = new ArrayList<>();
            cmd.add(bashPath);
            cmd.add(tempScript.toAbsolutePath().toString());
            if (USE_CHROOT) {
                cmd.add("--use-chroot");
            }

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line;
            boolean missingProot = false;
            boolean missingNode = false;

            while ((line = reader.readLine()) != null) {
                if (line.contains("[STATUS] WINDOWS_UNSUPPORTED")) throw new RuntimeException("不支持 Windows");
                if (line.contains("[STATUS] PROOT_MISSING")) missingProot = true;
                if (line.contains("[STATUS] NODE_MISSING")) missingNode = true;
            }
            process.waitFor();
            Files.deleteIfExists(tempScript);

            if (!USE_CHROOT && missingProot) throw new RuntimeException("缺少 Proot 环境。");
            if (missingNode) throw new RuntimeException("缺少 Node.js 环境。");
        } catch (Exception e) {
            LOGGER.error("环境检测失败", e);
            throw new RuntimeException(e);
        }
    }

    private void startNodePlugins() {
        Path dir = FabricLoader.getInstance().getConfigDir().resolve("xfxz/new_plugin");
        if (!Files.exists(dir)) return;

        Path nodeExec = FabricLoader.getInstance().getConfigDir().resolve("xfxz/depends/node");
        String execPath = Files.exists(nodeExec) ? nodeExec.toAbsolutePath().toString() : "node";

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path pluginDir : stream) {
                if (Files.isDirectory(pluginDir)) {
                    Path pkg = pluginDir.resolve("package.json");
                    Path indexJs = pluginDir.resolve("index.js");
                    
                    if (Files.exists(pkg) && Files.exists(indexJs)) {
                        LOGGER.info("正在启动 Node.js 插件: {}", pluginDir.getFileName());
                        String absoluteIndexPath = indexJs.toAbsolutePath().toString();
                        ProcessBuilder pb = new ProcessBuilder(execPath, absoluteIndexPath);
                        pb.directory(pluginDir.toAbsolutePath().toFile());
                        pb.redirectErrorStream(true);
                        
                        Process process = pb.start();
                        nodeProcesses.add(process);
                        
                        new Thread(() -> {
                            try (BufferedReader r = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                                String line;
                                while ((line = r.readLine()) != null) {
                                    if (DEBUG_MODE) LOGGER.info("[{}] {}", pluginDir.getFileName(), line);
                                }
                            } catch (Exception ignored) {}
                        }).start();
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.error("扫描并启动 Node.js 插件失败", e);
        }
    }

    private void loadConfig() {
        Path configFile = FabricLoader.getInstance().getConfigDir().resolve("xfxz").resolve("config.yml");
        try {
            if (!Files.exists(configFile)) {
                Files.createDirectories(configFile.getParent());
                String defaultConfig = "# xfxzmod 配置文件\n\n" +
                        "# 是否开启debug，顾名思义开启debug模式可以看详细日志，不推荐普通人开启，适合开发者开启\n" +
                        "debug=false\n" +
                        "# 在中国访问GitHub一定很慢吧，打开这个开关可以让你使用国内更快的Gitee！\n" +
                        "domestic-acceleration=false\n" +
                        "# 此选项可以让你使用chroot来运行Mini Server\n" +
                        "use-chroot=false\n" +
                        "# ssh 端口号\n" +
                        "ssh-port=2222\n";
                Files.writeString(configFile, defaultConfig);
            }
            for (String line : Files.readAllLines(configFile)) {
                line = line.trim();
                if (line.startsWith("debug=")) DEBUG_MODE = Boolean.parseBoolean(line.substring(6));
                else if (line.startsWith("domestic-acceleration=")) DOMESTIC_ACCELERATION = Boolean.parseBoolean(line.substring(22));
                else if (line.startsWith("use-chroot=")) USE_CHROOT = Boolean.parseBoolean(line.substring(11));
                else if (line.startsWith("ssh-port=")) {
                    try { SSH_PORT = Integer.parseInt(line.substring(9).trim()); } catch (Exception ignored) {}
                }
            }
        } catch (Exception e) {
            LOGGER.error("读取 config.yml 失败", e);
        }
    }

    private void copyDefaultConfig() {
        Path configRoot = FabricLoader.getInstance().getConfigDir().resolve("xfxz");
        if (Files.exists(configRoot)) return;
        try {
            Files.createDirectories(configRoot.resolve("world_config/xfxz"));
            Files.createDirectories(configRoot.resolve("ai"));
            Files.createDirectories(configRoot.resolve("user"));
            Files.createDirectories(configRoot.resolve("plugins"));
            Files.createDirectories(configRoot.resolve("new_plugin"));
            Files.createDirectories(configRoot.resolve("depends"));
            String tpl = "# xfxz可传送维度列表\nnamespace:xfxz\nid:%s\ncoordinates: 0 64 0\n";
            for (String id : List.of("bw2", "rural", "main")) {
                Files.writeString(configRoot.resolve("world_config/xfxz/" + id + ".cfg"), String.format(tpl, id));
            }
            Files.writeString(configRoot.resolve("ai/ai.cfg"), "# xfxz AI 聊天配置（仅服务器端使用）\napi_url: \napi_key: \nmodel: \n");
            Files.writeString(configRoot.resolve("user/op.ini"), "");
            LOGGER.info("已创建默认配置文件: {}", configRoot);
        } catch (IOException e) {
            LOGGER.error("创建默认配置文件失败", e);
        }
    }
}
