# 相册扫码直通（独立模块）

只做一件事的 LSPosed 模块：让 QQ/TIM 把相册里的二维码当成正常扫码，不再被相册检验拦截。

- 包名：`io.github.lengroo.removeqrloginauth`
- 版本：1.1.0（versionCode 3）
- 框架：libxposed API 102，作用域 QQ（`com.tencent.mobileqq`）和 TIM（`com.tencent.tim`）
- 自带一个界面（点开应用图标）：简介、使用方法、致谢、开源许可全文、风险提示；hook 本身无开关，激活即生效

## 原理

QQ/TIM 里 `com.tencent.open.agent.QrAgentLoginManager` 有一个 void 方法，参数里有一个 boolean，表示这次扫码登录的二维码是不是从相册（保存的图片）来的。是相册来的话，QQ 会多做一次检验，可能拒绝登录。

本模块 hook 这个方法，把那个 boolean 强制改成 `false`，让 QQ 把相册二维码当成正常扫码。

QQ 不同版本里这个类的名字和方法形状不一样（`QrAgentLoginManager` / `$a` / `$2`；新版里 flag 是 `(.., boolean, String, Bundle)` 里的那个 boolean，老版里是第一个参数）。本模块不查 QQ 版本号：三个类名依次尝试，按参数类型在方法里找 flag 的位置。QQ 以后改类名或改方法签名，模块就 hook 不上（只在 LSPosed 日志里写一行警告，不闪退）。

## 来源与实现

这个功能的想法来自 [QAuxiliary](https://github.com/cinit/QAuxiliary) 公开的功能列表（「去除相册扫码登录检验」），特此致谢。**实现是本模块独立编写的**：Java + libxposed API 102，不依赖 QAuxiliary 的框架，不查版本号，代码、结构和注释都是重写的，未复制 QAuxiliary 的源码。本项目遵循 GNU Affero General Public License v3，见 `LICENSE.md`（AGPLv3 原文；注意：1.0.x 的 `LICENSE.md` 误放了 QAuxiliary 的通用许可协议，1.1.0 已换成 AGPLv3 原文，应用内的许可页显示的也是这份）。

## 构建

```bash
./build.sh
```

需要 JDK 17、Android SDK（platform android-35、build-tools 34.0.0）、libxposed api 102（`api-classes.jar`），路径通过 `JAVA_HOME` / `ANDROID_HOME` / `LIBXPOSED_DIR` 环境变量指定。签名 keystore 通过 `KEYSTORE` 和 `KEYSTORE_PASS_FILE` 环境变量指定。产物 `AlbumQrLogin-v1.1.0.apk`。

注意：1.1.0 起改用发布版签名，与 1.0.0/1.0.1 的 debug 签名不同，**不能直接覆盖安装旧版，须先卸载旧版再装 1.1.0**。

## 安装使用

1. 安装 APK，在 LSPosed 里激活本模块，作用域勾 QQ / TIM，重启 QQ / TIM。
2. 在 QQ 里扫码登录时选择相册里的二维码图片，不再被相册检验拦截。
3. 查日志：LSPosed 日志里搜 `AlbumQrLogin`，成功会写 `attached to com.tencent.open.agent.QrAgentLoginManager#...`，失败会写 `NOT attached`。

## 风险，必读

- 相册扫码检验是 QQ 的一道安全措施：别人发来的二维码图片，扫了可能把对方设备登录进你的账号。**不要扫来路不明的二维码图片。**
- 用模块改 QQ 行为有被 QQ 风控 / 冻结账号的风险。后果自负。
- 本模块只在当前 QQ 版本的方法签名不变时有效；QQ 更新后可能失效，需要重新适配。
