# FingerWheel · 指尖滚轮

用悬浮窗的 ▲ / ▼ 或手机音量键，向屏幕中心发送鼠标滚轮事件。适用于单手阅读、浏览长列表，以及测试同一页面对触摸和鼠标输入的响应差异。

Android 8.0+ · 无需 Root · MIT · v0.1 测试版

> 已通过构建和 APK 签名校验，尚未在真机验证。不同系统对输入注入、按键过滤和后台服务的限制不同。

## 触摸滑不动时，滚轮能切换吗？

有些应用在强制观看广告时禁用手指上下滑动。假如页面只拦截了触摸手势，仍保留鼠标滚轮翻页逻辑，点一下 ▼，页面就有可能切到下一条。可以先在普通内容页测试，再在受限页面对比。

关键在于**目标应用是否仍然处理滚轮事件**。指尖滚轮通过 Android 输入系统发送滚轮事件，最终由收到事件的窗口决定是否滚动。如果广告覆盖了原页面、应用锁住了翻页逻辑，或者播放器根本不支持鼠标滚轮，按钮就无法强制切换。工具不会修改广告倒计时，也不会生成观看完成或奖励记录。

| 模式 | 需要的服务 | 目标应用收到的输入 |
| --- | --- | --- |
| 真实鼠标滚轮（默认） | 无障碍 + Shizuku | 鼠标垂直滚轮，每次一格 |
| 模拟滑动 | 无障碍 | 屏幕中部的一次触摸滑动，仍可能被手势拦截 |

## 安装和配置

### 1. 安装并启动 Shizuku

仅使用模拟滑动可直接跳到第二步。真实滚轮模式请从 [Shizuku 官网](https://shizuku.rikka.app/zh-hans/download/) 安装。安装后还要启动服务。

**Android 11 及以上，使用无线调试**

1. 连接 Wi-Fi。在系统设置的「关于手机」中连续点击版本号，直到提示开发者选项已开启。不同厂商菜单可能不同。
2. 在「开发者选项」中开启 USB 调试和无线调试。允许 Shizuku 显示通知，以便输入配对码。
3. 打开 Shizuku，选择「通过无线调试启动」下的「配对」。回到系统的「无线调试」详情页，选择「使用配对码配对设备」。
4. 在 Shizuku 通知中输入系统显示的六位配对码。配对成功后返回 Shizuku，点击「启动」，确认首页显示服务正在运行。
5. 手机重启后通常需重新启动服务。设备仍在已配对列表时，一般无需重新配对。

**Android 8–10，或无线调试不可用**

在电脑安装 [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools)，开启手机 USB 调试，用数据线连接并确认电脑授权。在 Shizuku 中选择通过电脑启动，按应用显示的命令操作。详见 [官方启动指南](https://shizuku.rikka.app/zh-hans/guide/setup/)。

### 2. 配置指尖滚轮

1. 安装下文构建出的 APK，打开「指尖滚轮」。
2. 点击「打开无障碍设置」，在已安装的服务中找到「指尖滚轮」并启用。返回应用。
3. 保持「真实鼠标滚轮」开启，点击「授权 Shizuku」并允许。确认出现「滚轮服务已连接」。已授权时可点「连接 / 重连滚轮服务」。
4. 开启「显示上下浮窗」，拖动中间的 ≡ 把浮窗移到屏幕边缘。**拖动只改变按钮位置，滚轮落点固定在主屏中心。**
5. 可选开启「音量键控制滚动」。音量＋向上，音量－向下，长按可连续滚动。关闭此项即可恢复正常调音。锁屏时不接管音量键。

不使用 Shizuku 时，关闭「真实鼠标滚轮」即可切换到模拟滑动。关闭浮窗不会自动关闭音量键控制。要完全停用，请关闭指尖滚轮的无障碍服务，也可在 Shizuku 的授权管理中撤销权限。

### 3. 验证输入

在指尖滚轮首页找到「滚轮检测」，保持浮窗远离屏幕中心。

| 操作 | 预期结果 |
| --- | --- |
| 点 ▲ 或按音量＋（需启用音量键） | 计数增加，显示 VSCROLL 1.0 |
| 点 ▼ 或按音量－ | 计数增加，显示 VSCROLL -1.0 |
| 关闭真实滚轮后再点按钮 | 模拟手指滑动，滚轮计数不变 |

检测页会消费滚轮事件，因此请以计数为准。随后切换到浏览器长网页，将可滚动区域放在屏幕中央，再测试实际滚动。

## 实现原理

- [Main.java](src/dev/seventeen/wheel/Main.java) 管理开关、授权和测试。检测页在 dispatchGenericMotionEvent 中检查事件来源和动作，读取垂直滚动轴。
- [WheelService.java](src/dev/seventeen/wheel/WheelService.java) 使用 TYPE_ACCESSIBILITY_OVERLAY 显示浮窗。启用音量键控制后，通过 onKeyEvent 接收按键。两种入口共用同一个滚动方法。
- 真实滚轮模式通过 Binder 将中心坐标和方向传给 [WheelRemote.java](src/dev/seventeen/wheel/WheelRemote.java)。它作为 Shizuku UserService 在调试授权提供的 shell 身份下运行。参考 [scrcpy 的 injectScroll](https://github.com/Genymobile/scrcpy/blob/master/server/src/main/java/com/genymobile/scrcpy/control/Controller.java)，构造来源为 SOURCE_MOUSE、动作为 ACTION_SCROLL 的 MotionEvent，把 AXIS_VSCROLL 设为 +1 或 -1，再反射调用 InputManagerGlobal 或 InputManager 的 injectInputEvent 异步注入。无需运行 scrcpy 或投屏。
- 滑动模式直接调用无障碍服务的 dispatchGesture，沿屏幕中部模拟一次持续 230 毫秒、跨度约为屏幕高度 24% 的手势。

## 排查问题

| 现象 | 排查方法 |
| --- | --- |
| 提示需授权或未连接 | 确认 Shizuku 正在运行且已授权，返回应用重连。 |
| 系统拒绝注入 | 检查系统调试限制。非公开接口可能随 ROM 或 Android 版本变化，可切换到滑动模式。 |
| 浮窗正常但音量键无效 | 确认对应开关已开启，检查其他无障碍服务是否占用了按键过滤。 |
| 检测计数增加，其他应用没反应 | 确认屏幕中心位于可滚动区域，用长网页交叉测试。只有特定页面失效时，该页面可能未处理滚轮。 |

## 从源码构建

Linux 或 WSL，安装 JDK 21、Android SDK Platform 35、Build Tools 35.0.0、curl、zip、unzip 和 sha256sum。在项目根目录运行，ANDROID_HOME 指向 SDK 目录。

```bash
BT="$ANDROID_HOME/build-tools/35.0.0" J="$ANDROID_HOME/platforms/android-35/android.jar" bash build.sh
```

输出为 `out/Wheel-0.1.apk`。首次构建从 Maven Central 下载 Shizuku API 13.1.5 的四个依赖，并按 [校验清单](shizuku.sha256) 验证。脚本生成本地测试签名，口令公开，请勿用于正式发行。不同签名的 APK 无法互相覆盖安装。

## 权限与许可

无障碍服务用于浮窗、可选按键过滤和触摸模拟，未申请读取窗口内容的能力。应用未声明联网权限。Shizuku 授权具有较高权限，请仅对可信构建授权。

本项目采用 [MIT 许可证](LICENSE)。[Shizuku API](https://github.com/RikkaApps/Shizuku-API) 的许可见 [Shizuku-LICENSE.txt](Shizuku-LICENSE.txt)。输入事件设计参考 [scrcpy](https://github.com/Genymobile/scrcpy)，不包含其服务端。

## 自动发布

维护者更新 AndroidManifest.xml 中的 versionName 并递增 versionCode 后，推送对应标签（例如版本 0.2 对应 v0.2），即可触发 [发布工作流](.github/workflows/release.yml)。首次发布也可在 Actions → Publish Android APK → Run workflow 选择 main，工作流按清单版本创建新标签。已有发布不会被覆盖。

v0.1 首次发布复用已签名的 APK 并对比重编译的字节码。后续版本的构建任务使用仓库 Actions Secret `FINGERWHEEL_KEYSTORE_BASE64` 保存的测试签名，校验签名证书指纹。只有发布任务申请仓库内容写入权限。发布后自动回下载 APK 和 SHA-256 文件进行验证。请勿将签名文件或其 Base64 内容提交到仓库。
