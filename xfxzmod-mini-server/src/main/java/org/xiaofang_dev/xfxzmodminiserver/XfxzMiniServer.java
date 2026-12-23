package org.xiaofang_dev.xfxzmodminiserver;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public class XfxzMiniServer implements ModInitializer {
    public static final String MOD_ID = "xfxzmod-mini-server";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        boolean isWin = System.getProperty("os.name").toLowerCase().contains("win");
        if (isWin) {
            LOGGER.error("该模组 (XFXZ Mini Server) 不兼容 Windows 系统！");
            throw new RuntimeException("XFXZ Mini Server 拒绝在 Windows 上运行。");
        }

        Path configRoot = FabricLoader.getInstance().getConfigDir().resolve("xfxz");
        Path miniDir = configRoot.resolve("mini");
        Path etcConfig = miniDir.resolve("etc/xfxz/config.yml");

        boolean useChroot = false;
        int sshPort = 2222;

        try {
            Path configFile = configRoot.resolve("config.yml");
            if (Files.exists(configFile)) {
                for (String line : Files.readAllLines(configFile)) {
                    line = line.trim();
                    if (line.startsWith("use-chroot=")) useChroot = Boolean.parseBoolean(line.substring(11));
                    else if (line.startsWith("ssh-port=")) {
                        try { sshPort = Integer.parseInt(line.substring(9).trim()); } catch (Exception ignored) {}
                    }
                }
            }
        } catch (Exception ignored) {}

        try {
            if (!Files.exists(miniDir)) {
                Files.createDirectories(miniDir);
                String arch = System.getProperty("os.arch").toLowerCase();
                String tarName = "";
                if (arch.contains("aarch64") || arch.contains("arm64")) tarName = "ubuntu-arm64.tar.gz";
                else if (arch.contains("amd64") || arch.contains("x86_64")) tarName = "ubuntu-amd64.tar.gz";
                else if (arch.contains("s390x")) tarName = "ubuntu-s390x.tar.gz";
                else throw new RuntimeException("不支持的架构");

                InputStream tarStream = getClass().getResourceAsStream("/assets/" + tarName);
                if (tarStream == null) throw new RuntimeException("找不到环境包: " + tarName);

                Path tarFile = Files.createTempFile("mini-server-", ".tar.gz");
                Files.copy(tarStream, tarFile, StandardCopyOption.REPLACE_EXISTING);
                ProcessBuilder pbTar = new ProcessBuilder("tar", "-xzf", tarFile.toAbsolutePath().toString(), "-C", miniDir.toAbsolutePath().toString());
                pbTar.start().waitFor();
                Files.deleteIfExists(tarFile);
            }

            boolean needInit = !Files.exists(etcConfig);
            if (needInit) {
                LOGGER.info("正在进行首次环境初始化，请稍候...");
                runScript(useChroot, miniDir, sshPort, "init");
                if (!Files.exists(etcConfig)) {
                    LOGGER.error("Mini Server 初始化失败");
                    throw new RuntimeException("Mini Server 初始化失败");
                }
                LOGGER.info("初始化完毕。");
            }

            runScript(useChroot, miniDir, sshPort, "start");
            LOGGER.info("SSH已开启，端口号: {}", sshPort);
            LOGGER.info("连接方式: ssh root@<服务器IP> -p {}", sshPort);

        } catch (Exception e) {
            LOGGER.error("Mini Server 初始化失败", e);
            throw new RuntimeException(e);
        }
    }

    private void runScript(boolean useChroot, Path miniDir, int sshPort, String mode) throws Exception {
        String scriptName = useChroot ? "chroot.sh" : "proot.sh";
        InputStream is = getClass().getResourceAsStream("/scripts/" + scriptName);
        if (is == null) throw new RuntimeException("找不到脚本: " + scriptName);

        Path tempScript = Files.createTempFile("xfxz-mini-", ".sh");
        Files.copy(is, tempScript, StandardCopyOption.REPLACE_EXISTING);
        tempScript.toFile().setExecutable(true);

        List<String> cmd = new ArrayList<>();
        cmd.add("/bin/bash");
        cmd.add(tempScript.toAbsolutePath().toString());
        cmd.add(miniDir.toAbsolutePath().toString());
        cmd.add(String.valueOf(sshPort));
        cmd.add(mode);

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.environment().remove("LD_PRELOAD");
        pb.environment().remove("PROOT_NO_SECCOMP");
        pb.redirectErrorStream(true);
        Process p = pb.start();

        BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
        String line;
        while ((line = r.readLine()) != null) {
            if (line.contains("Setting up") || line.contains("Reading package") || line.contains("Failed")
                    || line.contains("Error") || line.contains("SSHD_INSTALL_FAILED") || line.contains("Operation not permitted")) {
                LOGGER.info("[MiniServer {}] {}", mode, line);
            }
        }
        p.waitFor();
        Files.deleteIfExists(tempScript);
    }
}
