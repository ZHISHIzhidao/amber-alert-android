# 安珀警报（Amber Alert CN）Android 版

一个仿 iPhone「安珀警报」体验的安卓公益小工具：当手机没有系统自带的安珀警报时，可以用它定时关注**公安部儿童失踪信息紧急发布平台（“团圆”系统）官方微博**的公开警情，在附近（同城 / 同省 / 全国）出现新的儿童失踪协查时，像安珀警报一样**全屏弹出、响铃并振动**。

> ⚠️ 本项目是个人公益作品，**不是公安部官方应用**，未接入公安内网或“团圆”系统，也不等同于运营商/系统级的无线紧急警报（WEA）。数据来自官方微博的公开页面，轮询有延迟。**如遇儿童走失或发现线索，请立即拨打 110。**

---

## 功能特性

| 功能 | 说明 |
| --- | --- |
| 🔴 安珀警报弹窗 | 新警情触发时全屏弹出（支持锁屏显示），播放应用自带的安珀警报音 + 节奏振动，直到点击「已了解，关闭警报」 |
| 🛰 附近警情匹配 | 获取本机定位并反查省/市，按「同城 / 同省 / 全国」筛选；支持地址地理编码后用 Haversine 公式估算“距你约 X 公里” |
| 🔄 后台守护 | 前台服务 + 常驻通知，按 15 / 30 / 60 分钟轮询；开机自动恢复；首轮只建立基线，不拿历史旧闻打扰 |
| 📋 警情列表与详情 | 展示官方发布的急寻儿童姓名、年龄、性别、走失地点、发布时间、联系电话、官方通报照片；支持查看原文、转发协查、一键拨号 |
| 🔔 演练模式 | 「模拟警报（演练）」用明确的模拟数据（标注“演练·非真实警情”）测试弹窗、响铃和振动 |
| ⚙️ 系统权限引导 | 通知权限、定位权限、锁屏全屏提醒（Android 14+）、电池优化白名单状态一目了然，一键跳转设置 |
| 🪶 轻量纯净 | 无 AndroidX / 无第三方 SDK / 无广告 / 无账号 / 不收集上传任何个人数据，APK 约 105 KB |

## 安装

1. 下载 [Releases 最新版](https://github.com/ZHISHIzhidao/amber-alert-android/releases/latest) 里的 `AmberAlert-v1.2.0.apk`（仓库推送后由 GitHub Actions 自动构建、签名并发布；也可以按下方「构建」一节在本地生成）。
2. 在手机上允许「安装未知来源应用」后安装。支持 Android 8.0（API 26）及以上。
3. 首次打开按提示允许**定位**和**通知**权限。
   - Android 14 及以上：如需锁屏直接弹出警报页，请到「设置 → 权限与系统设置 → 锁屏全屏提醒」允许。
   - 建议把本应用加入「电池优化白名单」，并在系统管家里允许自启动/后台运行，避免守护被清理。

## 使用

- **开启守护**：点击首页顶部的大卡片（或右侧开关）。开启后出现常驻通知「安珀警报 · 守护中」。
- **立即刷新**：首页「附近警情」右侧的「立即刷新」会马上抓取一次官方公开页面。
- **模拟警报**：首页底部「模拟警报（演练）」查看全屏警报效果；演练数据不会进入警情列表。
- **设置**：右上角「设置」可调整推送范围（同城 / 同省 / 全国，默认同省）、检查频率（15 / 30 / 60 分钟，默认 15 分钟）、警报声音与振动开关，以及**响铃方式**：
  - 「自带安珀警报音」（默认）：使用应用自带的 853Hz + 960Hz 双音急促脉冲警报音循环播放，走系统闹钟音量通道。
  - 「系统闹钟铃声」：改用手机当前设置的系统闹钟铃声循环播放；点击「选择系统闹钟铃声」可调用系统铃声选择器更换。

## 数据来源与工作原理

- **数据来源**：公安部儿童失踪信息紧急发布平台官方微博（UID `5918987931`）在新浪新闻的公开存档页：<https://www.sina.cn/media/5918987931>。应用直接解析该页面 HTML 中含 `#儿童失踪紧急发布#` 的帖文，不调用任何私有接口，也不需要登录。
  - 官方微博主页：<https://weibo.com/u/5918987931>
- **告警范围**：参考“团圆”系统公开的推送规则（失踪 1 小时内推送半径约 100 公里，2 小时约 200 公里，3 小时约 300 公里，超过 3 小时约 500 公里），应用按定位反查的省/市做范围匹配，并在能解析出警情地址坐标时直接展示“距你约 X 公里”。
  - 尚未授权定位时不会过滤地区（避免漏报），此时按全国展示。
- **新警情判定**：首次抓取只把现有帖文记为已读，不报警；之后每次抓取若发现 48 小时内的新帖文、且位于推送范围内，就发出通知并弹出全屏警报。同一帖文只提醒一次。
- **抓取周期**：前台服务内定时轮询，系统限制与省电策略下最短约 15 分钟一次，属于“定时轮询”而非实时推送，可能晚于警方/微博的即时发布。

## 构建

无需 Gradle 和 AndroidX，脚本直接调用 Android SDK build-tools 完成资源编译、dex 和签名。

环境要求：
- JDK 11 及以上（`javac` 在 PATH 中）
- Android SDK：`platforms/android-34`、`build-tools/34.0.0`
- 设置 `ANDROID_SDK_ROOT` 指向 SDK 目录（默认 `/home/user/android-sdk`，也可直接改 `build.sh`）

```bash
./build.sh
# 产物：AmberAlert-v1.2.0.apk
```

说明：
- 发布签名密钥（自签名）为 `keystore/amber-release.jks`，alias `amber`，密码 `amberalert2026`，仅用于本项目；仓库同时保存了它的 Base64 文本 `keystore/amber-release.jks.base64`，脚本在缺少 `.jks` 时会自动还原，保证 GitHub Actions 每次构建的签名一致、可覆盖安装升级。
- 应用自带的安珀警报音（853Hz + 960Hz 双音脉冲）由 `tools/gen_alert_sound.py` 生成；仓库未提交二进制音频，`build.sh` 在缺少 `res/raw/amber_alert.*` 时会自动调用该脚本生成 WAV。
- 没有 JDK 时 `build.sh` 会尝试使用 Eclipse 编译器 ECJ（`ECJ_JAR` 指定路径），需可用的 `java` 运行时。
- 推送到 `main` 分支后，`.github/workflows/build.yml` 会自动构建、上传 artifact，并把 APK 发布到 Releases 的 `latest` 标签。

## 项目结构

```
AmberAlert/
├── .github/workflows/build.yml    # 推送后自动构建 APK 并发布到 Releases（latest）
├── build.sh                       # 一键构建脚本（aapt2 → javac → d8 → zipalign → apksigner）
├── tools/gen_alert_sound.py       # 生成自带安珀警报音（853Hz + 960Hz 双音脉冲 WAV）
├── keystore/amber-release.jks     # 发布签名密钥（本地生成，不提交二进制）
├── keystore/amber-release.jks.base64  # 同一密钥的 Base64 文本，供 CI 还原
└── app/src/main/
    ├── AndroidManifest.xml
    ├── res/                       # 主题、颜色、字符串、矢量图标（自适应图标）
    │   └── raw/amber_alert.ogg    # 本地生成的自带警报音（CI 由脚本自动生成 .wav）
    └── java/com/amberalert/cn/
        ├── MainActivity.java        # 首页：守护开关、统计、定位、附近警情列表、模拟警报
        ├── AlertActivity.java       # 全屏安珀警报页（响铃、振动、锁屏弹出）
        ├── AlertDetailActivity.java # 警情详情：内容、照片、距离、拨号、转发
        ├── SettingsActivity.java    # 设置与系统权限引导
        ├── GuardService.java        # 前台守护服务：定时轮询、新警情判定、发警报
        ├── AlertNotifier.java       # 通知渠道与高优先级通知
        ├── AlertRepository.java     # 抓取官方公开页面、合并缓存、地理编码算距离
        ├── AlertParser.java         # HTML 解析：姓名/年龄/地址/电话/地区/图片
        ├── LocationHelper.java      # 系统 LocationManager 定位与反查地名
        ├── Store.java               # SharedPreferences 本地存储
        ├── BootReceiver.java        # 开机/更新后恢复守护
        ├── AlertItem.java           # 警情数据模型
        ├── HttpUtil.java            # HttpURLConnection 封装（gzip）
        └── Ui.java                  # 纯代码 UI 工具（圆角、渐变、水波纹）
```

## 权限说明

| 权限 | 用途 |
| --- | --- |
| `INTERNET` / `ACCESS_NETWORK_STATE` | 抓取官方公开页面与图片 |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | 匹配附近警情、估算距离；仅保存在本机 |
| `POST_NOTIFICATIONS` | Android 13+ 发送安珀警报通知 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` | 后台守护与手动刷新时保持服务运行 |
| `USE_FULL_SCREEN_INTENT` | 锁屏/亮屏时全屏弹出警报页（Android 14+ 需用户允许） |
| `VIBRATE` / `WAKE_LOCK` | 警报振动与抓取时短暂唤醒 |
| `RECEIVE_BOOT_COMPLETED` | 重启后恢复守护 |

应用不设服务器、不申请账号、不埋点，所有设置和警情缓存都只保存在手机本地。

## 已知限制与免责声明

- 非官方应用，数据来自官方微博的新浪新闻公开镜像页；若页面改版可能解析失败，届时「立即刷新」会提示错误并继续显示上次缓存。
- 微博正文在公开页上可能被截断（以 `...` 结尾），详情页会尽量补全文字与照片，完整内容请点击“查看官方微博原文”。
- 地理编码与系统定位取决于手机系统/厂商服务；解析不到坐标时只按省/市范围匹配，不显示距离。
- 后台轮询受 Android 省电策略影响，部分机型需手动允许自启动/后台运行/关闭电池优化。
- 警情内容与真实情况请以公安机关官方发布为准；本应用不对数据延迟、遗漏或解析偏差承担责任。**遇到紧急情况请直接拨打 110。**
