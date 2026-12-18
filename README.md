# World FM · 海外电台收音机（Android / LuaJ）

一款基于 Android 原生 View + LuaJ 脚本的海外网络电台收音机。英文界面、大字大按钮，
适配系统读屏（TalkBack），内置 42 个海外电台直播流。

## 功能

- 按 87.5–108.0 MHz 频段刻度浏览电台，上一个 / 下一个、输入频率微调
- 收藏常用频率（本机保存，最多 9 个）
- 静音、连接中 / 播放中 / 已暂停等状态提示
- 系统读屏虚拟节点适配，不内置独立读屏
- 界面与交互逻辑全部由 Lua 脚本绘制，Java 侧提供音频播放与手势桥接

## 问题反馈

打开 [反馈页面](./feedback/)，按住麦克风说话即可语音转文字，也可以手动打字；提交后会跳转到本仓库的新建 Issue 页面，确认即可发送反馈。语音识别在浏览器本地完成，不上传录音文件。

## 目录结构

| 路径 | 说明 |
|---|---|
| `app/src/lua/main.lua` | Lua 主脚本：界面、交互、内嵌电台表 |
| `app/src/com/fmradio/lua/` | Java 桥接层：Activity、View、音频、读屏节点 |
| `app/AndroidManifest.xml` | Android 清单 |
| `app/res/` | 应用图标资源 |
| `stations.json` | 电台流清单（与 `main.lua` 内嵌表保持一致） |
| `feedback/` | 语音反馈网页（按住说话转文字，提交新建 Issue） |
| `desktop/` | 桌面调试 / 测试桩，不参与 APK 打包 |

## 构建

依赖：JDK 11+、Android SDK Build-Tools、LuaJ 3.0.1。

1. 把 LuaJ 运行时 jar 放到 `libs/luaj-jse-3.0.1.jar`（第三方二进制不随本仓库分发）。
2. 配置环境变量：`JAVA_HOME`、`ANDROID_JAR`（android.jar）、`BUILD_TOOLS_DIR`
   （或直接修改 `build.sh` 中的路径）。
3. 执行 `./build.sh`，打包产物在 `build/` 目录及工程根目录。

## 版权与免责声明

- 本项目**代码**以 MIT 协议发布；电台名称、台标、节目内容、直播流地址的权利
  归各原电台 / 版权方所有，不随代码一并开放。
- 直播流多为第三方聚合地址，可能随时失效，个别电台条款也可能限制二次搬运；
  本仓库仅供学习交流，二次分发、商用或公开播放需另行取得授权。
- 仓库不内置任何音频节目素材，也不附带成品安装包。

## 许可

见 [LICENSE](LICENSE)（MIT）。
