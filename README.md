# 随谱 SuiPu

> 把乐谱照片排成一条，横屏铺满，缓慢自动向上滚——练琴时双手不用离开琴去翻页。

![license](https://img.shields.io/badge/license-MIT-green)
![platform](https://img.shields.io/badge/platform-Android%208.0%2B-blue)
![size](https://img.shields.io/badge/APK-about%20650%20KB-lightgrey)

一个完全离线的安卓看谱工具：没有账号、没有服务器、没有 AI 识谱、不申请任何权限。
照片在哪里就在哪里，App 只做一件事——让谱面按照你设定的速度，安静地往上走。

## 为什么做这个

练琴时手机架在谱架上，一页谱子弹完要伸手去划一下屏幕，手上还拿着拨片。市面上的看谱软件要么要
订阅、要登录、要联网，要么功能堆得很重。

随谱反过来：**只做「多张照片连续显示 + 慢速自动滚动」**，顺带把翻谱前必须做的几件小事做顺——
按拍摄方向摆正、裁掉白边、调整页序、记住上次练到哪。

## 功能

**曲库**

- 一首曲目对应一组照片，可多选导入；导入后自动按 EXIF 摆正、压成 JPEG（长边 ≤ 2400px），
  相册里的原图不受影响，删掉原图也能继续用。
- 曲库列表显示首页缩略图、页数与上次练习时间；可重命名、删除、补图。

**整理**

- 上移／下移调页序，左转／右转 90° 摆正横倒的照片。
- 裁边：四个方向按百分比裁，预览里灰色区域就是会被裁掉的部分；只记录参数，原图保留，可以反复改。

**看谱**

- 默认横屏，谱面按屏幕宽度铺满，多页首尾相接连续滚动，不会拼成一张巨图。
- 5 秒倒计时后开始滚动，速度 1～80 可调并按曲目保存；按帧间真实时间推进，低速也平滑。
- 页间距 0～60 可调，调到 0 时两页贴合。
- 轻点暂停；滚动中按住拖动只是临时挪位置，松手从新位置继续滚，不打断；暂停后拖动是回看。
- 滚到底自动停，可「从头」；看谱页保持常亮；切后台、锁屏、来电自动暂停，回来不会自己启动。
- 记住「第几页 + 页内位置」，重开应用或横竖屏切换后回到原处。

## 上手

1. 安装 APK（见下），打开「随谱」。
2. **＋ 添加一首乐谱** → 填曲名 → 从相册多选照片。
3. 进「整理」：摆正、裁白边、排好页序。
4. 「开始看谱」：手机横放，按「开始」，等 5 秒，谱面开始往上走。
5. 速度不合适就轻点谱面，用控制栏第一行调；页与页之间空太多，用第二行的页距。

整理页还留了「文件添加」，用于导入不在相册里的图片（比如从电脑传过来的谱子截图）。

## 安装

从 [Releases](https://github.com/linqopsx/suipu/releases/latest) 页面下载 `suipu-x.y.z-release.apk` 传到手机安装，允许「安装外部来源
应用」即可。系统要求 Android 8.0（API 26）及以上。

> 不同构建之间如果换了签名，需要先卸载旧版本。本仓库不提供固定签名密钥，详见下面的「签名」。

## 构建

需要 JDK 17 和 Android SDK（compileSdk 35、build-tools 35.0.0）。

```bash
git clone https://github.com/linqopsx/suipu.git suipu
cd suipu
cp local.properties.example local.properties   # 然后改里面的 sdk.dir
./gradlew assembleRelease                      # 产物在 app/build/outputs/apk/release/
./gradlew assembleDebug lintDebug              # 开发时
```

Windows 用 `gradlew.bat`。

依赖只有 Android Gradle Plugin 8.7.3 和 Kotlin 2.0.21，**没有任何第三方运行时依赖**。
`settings.gradle.kts` 里预置了阿里云镜像（国内构建更快），海外可以删掉那几行。

### 签名

仓库里**不放任何密钥**，`app/build.gradle.kts` 从 `local.properties` 或环境变量读取：

| 键 | 说明 |
|---|---|
| `SUIPU_STORE_FILE` | keystore 路径，相对仓库根目录 |
| `SUIPU_STORE_PASSWORD` | store 口令 |
| `SUIPU_KEY_ALIAS` | 别名 |
| `SUIPU_KEY_PASSWORD` | 别名口令 |

配置了就用它给 debug / release 签名；没配置时 debug 用系统默认调试签名，release 产物不签名。
上面四个键也可以用同名环境变量提供，方便 CI。

## 数据与隐私

- 不申请网络权限，`AndroidManifest.xml` 里没有 `INTERNET`，应用自身不联网、不上传乐谱。
- 照片复制到应用私有目录，`library.json` 记录曲目、页序、旋转与裁剪参数、速度、页距和练习位置。
- **卸载应用或在系统设置里清除数据，曲库和进度会一起丢失**，设计上没有做导出/备份。

## 设计取舍

代码刻意保持小：一个 `Activity`（约 600 行）+ 一个自绘 `View`，没有 Room、没有 RecyclerView、
没有 androidx 依赖。

- 谱面本质是「一堆图片 + 一个纵向位移」，自绘 `Canvas` 比 RecyclerView 更直接，
  也更好控制「按帧间真实时间推进」的平滑滚动。
- 曲目数量级是几十首，`library.json` 用 `AtomicFile` 整体重写足够，不值得引入数据库。
- 不引入 androidx，APK 只有约 650 KB。

## 目录结构

```
app/src/main/java/cn/suipu/reader/MainActivity.kt   全部界面与业务逻辑
app/src/main/res/                                   应用名、自适应图标
app/src/main/AndroidManifest.xml                    单 Activity，横竖屏自行处理
gradle/ , gradlew , gradlew.bat                     Gradle 8.9 wrapper
local.properties.example                            本地配置模板
```

## 已知限制

- 只有 Android 版，没做 iOS。
- 没有双指缩放：目前是「按屏幕宽度铺满」。如果你的谱子字号特别密，铺满后仍嫌小，
  欢迎提 issue 说明使用场景。
- 没有 A—B 循环、没有踏板/翻页器支持、没有云同步。
- 真机兼容性主要靠使用者反馈：项目最初针对华为 Mate 60 Pro+（鸿蒙 4.2）设计，但当前版本只做过
  构建与静态检查，还没有系统化的真机回归。遇到导入失败、滚动卡顿、方向不对请开 issue 并附机型和系统版本。

## 更新记录

见 [CHANGELOG.md](CHANGELOG.md)。

## 贡献

欢迎 issue 和 PR。这个项目的取舍是「宁可少一个功能，也不要多一层复杂度」，
提 PR 前建议先开 issue 对一下方向。提交代码请保持现有风格：不额外引入依赖，注释写清"为什么"。

## 许可

[MIT](LICENSE)。乐谱内容属于各自版权方，本项目只提供显示工具，不附带任何乐谱。

---

**English**: SuiPu is a tiny offline Android app for practising from photographed sheet music.
Import photos of your score, straighten and crop them, then watch them scroll upward at a speed you
choose — so your hands never leave the instrument. No account, no network permission, no AI, no
third-party dependencies; a single Activity and a custom-drawn View, ~650 KB APK. MIT licensed.
