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

        Path dependsDir = configRoot.resolve("depends");
        Path prootExec = dependsDir.resolve("proot");
        Path chrootExec = dependsDir.resolve("chroot");

        String prootCmd = Files.exists(prootExec) ? prootExec.toAbsolutePath().toString() : "proot";
        String chrootCmd = Files.exists(chrootExec) ? chrootExec.toAbsolutePath().toString() : "chroot";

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

            if (!Files.exists(etcConfig)) {
                LOGGER.info("正在进行首次环境初始化，请稍候...");

                String initScript = "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; " +
                        "export DEBIAN_FRONTEND=noninteractive; " +
                        "export TZ=Asia/Shanghai; " +
                        "export TMPDIR=/tmp; " +
                        "mkdir -p /tmp && chmod 1777 /tmp; " +
                        "echo 'nameserver 114.114.114.114' > /etc/resolv.conf; " +
                        "echo 'nameserver 223.5.5.5' >> /etc/resolv.conf; " +
                        "echo '127.0.0.1 localhost' >> /etc/hosts; " +
                        "ln -sf /usr/share/zoneinfo/Asia/Shanghai /etc/localtime; " +
                        "echo 'Asia/Shanghai' > /etc/timezone; " +
                        "cat > /etc/apt/apt.conf.d/99force-ipv4 << 'IPV4'\nAcquire::ForceIPv4 \"true\";\nIPV4\n" +
                        "cat > /etc/apt/sources.list.d/ubuntu.sources << 'SOURCES'\n" +
                        "Types: deb\nURIs: http://mirrors.tuna.tsinghua.edu.cn/ubuntu-ports/\nSuites: noble noble-updates noble-backports\nComponents: main universe restricted multiverse\nSigned-By: /usr/share/keyrings/ubuntu-archive-keyring.gpg\n\n" +
                        "Types: deb\nURIs: http://mirrors.tuna.tsinghua.edu.cn/ubuntu-ports/\nSuites: noble-security\nComponents: main universe restricted multiverse\nSigned-By: /usr/share/keyrings/ubuntu-archive-keyring.gpg\nSOURCES\n" +
                        "apt-get update; " +
                        "apt-get install -y openssh-server locales ca-certificates sudo; " +
                        "sed -i 's/# en_US.UTF-8 UTF-8/en_US.UTF-8 UTF-8/' /etc/locale.gen; " +
                        "sed -i 's/# zh_CN.UTF-8 UTF-8/zh_CN.UTF-8 UTF-8/' /etc/locale.gen; " +
                        "locale-gen en_US.UTF-8 zh_CN.UTF-8; " +
                        "echo 'LANG=zh_CN.UTF-8' > /etc/default/locale; " +
                        "ln -sf /usr/bin/apt /usr/local/bin/apk; " +
                        "mkdir -p /root; " +
                        "echo 'root ALL=(ALL) ALL' > /etc/sudoers.d/root; " +
                        "chmod 440 /etc/sudoers.d/root; " +
                        "cat >> /root/.bashrc << 'WELCOME'\n" +
                        "echo 'Ubuntu 24.04.5 LTS'\n" +
                        "echo 'Welcome to xfxzmod-mini-server'\n" +
                        "echo ''\n" +
                        "echo 'You can use the \"apk\" use the command.'\n" +
                        "echo \"Current time: \\$(date '+%Y-%m-%d %H:%M:%S')\"\n" +
                        "WELCOME\n" +
                        "sed -i 's/^#*PermitRootLogin.*/PermitRootLogin yes/' /etc/ssh/sshd_config; " +
                        "sed -i 's/^#*PasswordAuthentication.*/PasswordAuthentication yes/' /etc/ssh/sshd_config; " +
                        "sed -i 's/^#*UsePAM.*/UsePAM no/' /etc/ssh/sshd_config; " +
                        "mkdir -p /run/sshd; " +
                        "/usr/sbin/sshd -p " + sshPort + "; " +
                        "if [ -f /usr/sbin/sshd ]; then mkdir -p /etc/xfxz; echo 'initialize=true' > /etc/xfxz/config.yml; else echo 'SSHD_INSTALL_FAILED'; fi";

                ProcessBuilder pbInit;
                if (useChroot) {
                    pbInit = new ProcessBuilder(chrootCmd, miniDir.toAbsolutePath().toString(), "/bin/bash", "-c", initScript);
                } else {
                    pbInit = new ProcessBuilder(prootCmd, "-0", "-l", "-r", miniDir.toAbsolutePath().toString(),
                            "-b", "/dev", "-b", "/proc", "-b", "/sys", "-b", "/etc/resolv.conf", "-w", "/root", "/bin/bash", "-c", initScript);
                    pbInit.environment().remove("LD_PRELOAD");
                    pbInit.environment().remove("PROOT_NO_SECCOMP");
                }
                pbInit.redirectErrorStream(true);
                Process pInit = pbInit.start();

                BufferedReader r = new BufferedReader(new InputStreamReader(pInit.getInputStream()));
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.contains("Setting up") || line.contains("Reading package") || line.contains("Failed") || line.contains("Error") || line.contains("SSHD_INSTALL_FAILED")) {
                        LOGGER.info("[MiniServer Init] {}", line);
                    }
                }
                pInit.waitFor();
                if (!Files.exists(etcConfig)) {
                    LOGGER.error("Mini Server 初始化失败");
                    throw new RuntimeException("Mini Server 初始化失败");
                }
                LOGGER.info("初始化完毕。");
            }

            String sshStartCmd = "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; export TMPDIR=/tmp; mkdir -p /run/sshd && /usr/sbin/sshd -p " + sshPort;
            ProcessBuilder pbSsh;
            if (useChroot) {
                pbSsh = new ProcessBuilder(chrootCmd, miniDir.toAbsolutePath().toString(), "/bin/bash", "-c", sshStartCmd);
            } else {
                pbSsh = new ProcessBuilder(prootCmd, "-0", "-l", "-r", miniDir.toAbsolutePath().toString(),
                        "-b", "/dev", "-b", "/proc", "-b", "/sys", "-b", "/etc/resolv.conf", "-w", "/root", "/bin/bash", "-c", sshStartCmd);
                pbSsh.environment().remove("LD_PRELOAD");
                pbSsh.environment().remove("PROOT_NO_SECCOMP");
            }
            pbSsh.start();

            LOGGER.info("SSH已开启，端口号: {}", sshPort);
            LOGGER.info("连接方式: ssh root@<服务器IP> -p {}", sshPort);

        } catch (Exception e) {
            LOGGER.error("Mini Server 初始化失败", e);
            throw new RuntimeException(e);
        }
    }
}
