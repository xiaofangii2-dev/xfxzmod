#!/bin/bash

export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
export DEBIAN_FRONTEND=noninteractive
export TZ=Asia/Shanghai
export TMPDIR=/tmp

mini_dir="$1"
ssh_port="$2"
mode="$3"

CHROOT_BIN="$mini_dir/../../depends/chroot"
CHROOT_CMD="chroot"
if [ -f "$CHROOT_BIN" ]; then
    CHROOT_CMD="$CHROOT_BIN"
fi

# 修复 chroot 下 /dev/null 权限问题
if [ ! -e "$mini_dir/dev/null" ]; then
    mknod -m 666 "$mini_dir/dev/null" c 1 3 2>/dev/null || true
else
    chmod 666 "$mini_dir/dev/null" 2>/dev/null || true
fi

init_cmd="export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; \
export DEBIAN_FRONTEND=noninteractive; export TZ=Asia/Shanghai; export TMPDIR=/tmp; \
mkdir -p /tmp && chmod 1777 /tmp; \
chmod 666 /dev/null 2>/dev/null || true; \
echo 'nameserver 114.114.114.114' > /etc/resolv.conf; \
echo 'nameserver 223.5.5.5' >> /etc/resolv.conf; \
echo '127.0.0.1 localhost' >> /etc/hosts; \
ln -sf /usr/share/zoneinfo/Asia/Shanghai /etc/localtime; \
echo 'Asia/Shanghai' > /etc/timezone; \
cat > /etc/apt/apt.conf.d/99force-ipv4 << 'IPV4'
Acquire::ForceIPv4 \"true\";
IPV4
cat > /etc/apt/sources.list.d/ubuntu.sources << 'SOURCES'
Types: deb
URIs: http://mirrors.tuna.tsinghua.edu.cn/ubuntu-ports/
Suites: noble noble-updates noble-backports
Components: main universe restricted multiverse
Signed-By: /usr/share/keyrings/ubuntu-archive-keyring.gpg

Types: deb
URIs: http://mirrors.tuna.tsinghua.edu.cn/ubuntu-ports/
Suites: noble-security
Components: main universe restricted multiverse
Signed-By: /usr/share/keyrings/ubuntu-archive-keyring.gpg
SOURCES
apt-get update; \
apt-get install -y openssh-server locales ca-certificates sudo; \
sed -i 's/# en_US.UTF-8 UTF-8/en_US.UTF-8 UTF-8/' /etc/locale.gen; \
sed -i 's/# zh_CN.UTF-8 UTF-8/zh_CN.UTF-8 UTF-8/' /etc/locale.gen; \
locale-gen en_US.UTF-8 zh_CN.UTF-8; \
echo 'LANG=zh_CN.UTF-8' > /etc/default/locale; \
ln -sf /usr/bin/apt /usr/local/bin/apk; \
mkdir -p /root; \
echo 'root ALL=(ALL) ALL' > /etc/sudoers.d/root; \
chmod 440 /etc/sudoers.d/root; \
cat >> /root/.bashrc << 'WELCOME'
echo 'Ubuntu 24.04.5 LTS'
echo 'Welcome to xfxzmod-mini-server'
echo ''
echo 'You can use the \"apk\" use the command.'
echo \"Current time: \$(date '+%Y-%m-%d %H:%M:%S')\"
WELCOME
sed -i 's/^#*PermitRootLogin.*/PermitRootLogin yes/' /etc/ssh/sshd_config; \
sed -i 's/^#*PasswordAuthentication.*/PasswordAuthentication yes/' /etc/ssh/sshd_config; \
sed -i 's/^#*UsePAM.*/UsePAM no/' /etc/ssh/sshd_config; \
mkdir -p /run/sshd; \
/usr/sbin/sshd -p $ssh_port; \
if [ -f /usr/sbin/sshd ]; then mkdir -p /etc/xfxz; echo 'initialize=true' > /etc/xfxz/config.yml; else echo 'SSHD_INSTALL_FAILED'; fi"

if [ "$mode" = "init" ]; then
    $CHROOT_CMD "$mini_dir" /bin/bash -c "$init_cmd"
else
    $CHROOT_CMD "$mini_dir" /bin/bash -c "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; export TMPDIR=/tmp; mkdir -p /run/sshd && /usr/sbin/sshd -p $ssh_port"
fi
