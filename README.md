# XFXZ Mod

一个面向 Minecraft Fabric 26.3 - 26.4.1 服务端的综合管理模组。集成了维度传送、AI 对话、原生控制台增强、自定义插件加载系统、Node.js 扩展支持以及内嵌 Ubuntu 环境的 Mini Server，并配有专属的 Android 远程管理客户端。

## 支持版本

- Minecraft: 26.3 ~ 26.4.1
- Fabric Loader: 0.20.1+
- Fabric API: 0.169.2+26.4 ~ 0.170.0+26.4.1
- Java: 25+
- Android 客户端: Android 8.0+

---

## 项目结构

- **xfxzmod**：主模组，核心命令、控制台增强、AI 聊天、维度传送、Node.js 插件管理
- **xfxzlib**：依赖库模组
- **xfxzPluginLoader**：旧版 `.xfxzpe` 插件加载器
- **xfxzmod-mini-server**：内嵌 Ubuntu 环境，通过 proot/chroot 运行，提供 SSH 服务
- **plugins/MyThon**：示例插件
- **plugins/XfPanel**：Web 面板插件，为 Android 客户端提供 HTTP 和 WebSocket 服务
- **xfxzapp**：Android 管理端
- **xfxzcli**：Go 构建工具
- **new_plugin/xfxz-node-lib**：Node.js 底层库插件

---

## 服务端命令

### `/xftp`
传送玩家到指定维度。不需要 OP。
- 格式：`/xftp <玩家> <维度ID>`
- 配置：`config/xfxz/world_config/<命名空间>/<维度名>.cfg`
- 首次启动生成 `bw2`、`rural`、`main`，坐标 `0 64 0`

### `/ai`
AI 聊天开关。不需要 OP。
- 格式：`/ai chat true|false`
- 接口协议：Xefex/1.1（`GET /v1.1/models`，`POST /v1.1/protocol/chat`）
- 配置：`config/xfxz/ai/ai.cfg`
- 默认模型：`xenon-v1.1-flash:1214b`

### `/xfxz`
综合管理命令，需要原版 OP 或模组 OP。
- `/xfxz version` — 查看版本
- `/xfxz reload` — 重载配置并重新生成插件包
- `/xfxz op add|rm|ls <玩家>` — 管理模组 OP
- `/xfxz plugins list|add|rm` — 管理 `.xfxzpe` 旧版插件
- `/xfxz new_plugin list|add|rm` — 管理 Node.js 新插件
- `/xfxz mini user add|rm` — 交互式管理 Mini Server 系统用户（需安装 mini-server）

---

## 控制台增强

使用 TerminalConsoleAppender + JLine，通过 Mixin 拦截原版控制台线程，提供固定在底部的 `>` 输入行。日志刷屏不会打断正在输入的命令。

---

## 插件系统

### 旧版插件（`.xfxzpe`）
- 本质是带 `assets/plugin.xfxzjson` 元数据的 Fabric 模组 jar
- `xfxzPluginLoader` 在 `preLaunch` 阶段扫描 `config/xfxz/plugins/`，按 ID 取最高版本，打包进 `mods/xfxzplugins.jar`

### 新版 Node.js 插件
- 目录：`config/xfxz/new_plugin/`
- 每个插件是完整的 Node.js 项目（含 `package.json` 和 `index.js`）
- 服务端启动时自动通过 `depends/node` 软链接执行
- 下载路径：`https://github.com/xiaofangii2-dev/xfxzmod/releases/download/new_plugin/<ID>.xfxzpn`
- 支持 Gitee 加速（`config/xfxz/config.yml` 里 `domestic-acceleration=true`）

---

## Mini Server

### 原理
通过 proot 或 chroot 在 Termux/Linux 上运行内嵌的 Ubuntu 24.04.5 LTS 根文件系统，并启动 SSH 服务。

### 前置要求
- 系统已安装 `proot` 或具备 `chroot` 权限（Linux / Termux）
- 系统已安装 `node`（新插件需要）
- 非 Windows 系统（Windows 下直接崩溃）

### 配置文件（`config/xfxz/config.yml`）
- `debug=false` — 是否开启详细日志
- `domestic-acceleration=false` — 是否使用 Gitee 加速下载
- `use-chroot=false` — 是否使用 chroot 代替 proot（s390x 等无 proot 环境可开启）
- `ssh-port=2222` — SSH 服务监听的端口号

### 首次启动流程
1. 自动从 assets 解压对应架构的 Ubuntu rootfs 到 `config/xfxz/mini/`
2. 更换清华源并配置时区为 Asia/Shanghai
3. 强制 IPv4 网络访问
4. 安装 `openssh-server`、`locales`、`ca-certificates`、`sudo`
5. 配置中文字符环境（zh_CN.UTF-8 / en_US.UTF-8）
6. 将 `apt` 软链接为 `apk`
7. 写入 `/etc/hosts` 和 `/etc/sudoers.d/root`
8. 配置 sshd 允许 root 登录及密码认证
9. 启动 sshd，监听配置的端口（默认 2222）
10. 写入 `/etc/xfxz/config.yml` 标记初始化完成

后续启动会跳过初始化流程，直接启动 sshd。

### 依赖目录
系统检测通过后，会把 `node`、`proot`、`chroot` 的真实可执行文件软链接到 `config/xfxz/depends/` 下，后续所有相关调用都优先使用这里的软链接。

### 连接方式
- SSH 连接：`ssh -p <端口> root@<服务器IP>`
- Android 客户端：点击底部“迷你终端”（MS 图标），自动使用面板返回的端口连接 SSH，界面外圈为淡绿色背景，中间纯黑终端白字

### 游戏内用户管理
- `/xfxz mini user add`
  - 输入用户名（禁止使用 root）
  - 输入密码
  - 自动创建带 sudo 权限的用户并写入 `/etc/sudoers.d/`
- `/xfxz mini user rm`
  - 输入要删除的用户名
  - 再次输入该用户的密码确认
  - 自动删除用户及对应 sudoers 文件

### 欢迎词
每次 SSH 登录后终端显示：
- Ubuntu 24.04.5 LTS
- Welcome to xfxzmod-mini-server
- You can use the "apk" use the command.
- Current time: <当前时间>

### 已知限制
- proot 环境下部分 systemd 相关的 post-install 脚本会报 `Failed to resolve user/group`，不影响实际使用
- `groups` 命令会报 `cannot find name for group ID`，因 Termux GID 未在 Ubuntu 的 `/etc/group` 中定义
- Windows 系统不支持 Mini Server

---

## Android 客户端 xfxzapp

- 首次启动引导配置连接信息，支持 4 个 Token 验证
- 内置小方块状态面板
- 玩家管理：踢出 / 给 OP / 清除 OP
- 迷你终端：底部 MS 图标，检测到 mini-server 后自动连接 SSH
- RCON 远程执行命令并获取纯文本输出
- 看门狗：TPS / MSPT 阈值监控，触发时弹窗+通知
- 支持中英双语切换及数据刷新间隔自定义

---

## Web 面板 XfPanel

基于 Jetty 11，监听 18923 端口，配置文件为 `config/xfxz/panel.xfxtnt`。

- `GET /api/status` — 服务器状态（含 hasMiniServer 和 sshPort 字段）
- `POST /api/rcon` — 执行命令并返回文本输出
- `GET /api/plugins` — 获取插件列表
- `POST /api/plugins/download` — 服务端代下载插件
- `POST /api/plugins/delete` — 删除插件
- `/ws` — WebSocket 实时状态推送（5秒间隔）

---

## 构建

需要 JDK 25。在根目录执行 `./gradlew build`。

产物在各自子项目 `build/libs/` 下。Android 客户端需要进入 `xfxzapp/` 执行 `./gradlew assembleDebug`。

---

## 许可证

CC BY-NC-SA 4.0。允许使用、修改、分发，不得用于商业用途，修改后的版本必须以相同协议开源。详见 LICENSE。

## 作者

xiaofangii2