# 随谱 SuiPu

<p align="left">
  <a href="https://github.com/linqopsx/suipu/actions/workflows/android-ci.yml"><img alt="Android CI" src="https://github.com/linqopsx/suipu/actions/workflows/android-ci.yml/badge.svg" /></a>
  <a href="https://github.com/linqopsx/suipu/releases"><img alt="Release" src="https://img.shields.io/github/v/release/linqopsx/suipu?style=flat-square&color=10B981" /></a>
  <img alt="APK ~650 KB" src="https://img.shields.io/badge/APK-~650%20KB-6366F1?style=flat-square" />
  <a href="./LICENSE"><img alt="License MIT" src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" /></a>
</p>

<p align="left">
  <a href="./README.md">English</a> &nbsp;·&nbsp; <strong>简体中文</strong>
</p>

> 把乐谱照片排成一条，横屏铺满，缓慢自动向上滚——练琴时双手不用离开琴去翻页。

一个完全离线的安卓看谱工具：没有账号、没有服务器、没有 AI 识谱、不申请任何权限。
照片在哪里就在哪里，App 只做一件事——让谱面按照你设定的速度，安静地往上走。

## 为什么做这个

练琴时手机架在谱架上，一页谱子弹完要伸手去划一下屏幕，手上还拿着拨片。市面上的看谱软件要么要订阅、要登录、要联网，要么功能堆得很重。

随谱反过来：**只做「多张照片连续显示 + 慢速自动滚动」**，顺带把翻谱前必须做的几件小事做顺——按拍摄方向摆正、裁掉白边、调整页序、记住上次练到哪。

## 功能

**曲库**
- 一首曲目对应一组照片，可多选导入；导入后自动按 EXIF 摆正、压成 JPEG（长边 ≤ 2400px），相册里的原图不受影响，删掉原图也能继续用。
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

## 安装

从 [Releases](https://github.com/linqopsx/suipu/releases/latest) 页面下载 `suipu-x.y.z-release.apk` 传到手机安装，系统要求 Android 8.0（API 26）及以上。

## 构建

需要 JDK 17 和 Android SDK（`compileSdk 35`、`build-tools 35.0.0`）。

```bash
git clone https://github.com/linqopsx/suipu.git suipu
cd suipu
cp local.properties.example local.properties   # 改里面的 sdk.dir
./gradlew assembleRelease                      # 产物在 app/build/outputs/apk/release/
./gradlew assembleDebug lintDebug              # 开发时
```

依赖只有 Android Gradle Plugin 8.7.3 和 Kotlin 2.0.21，**没有任何第三方运行时依赖**。

## 数据与隐私

- 不申请网络权限，`AndroidManifest.xml` 里没有 `INTERNET`，应用自身不联网、不上传乐谱。
- 照片复制到应用私有目录，`library.json` 记录曲目、页序、旋转与裁剪参数、速度、页距和练习位置。
- 卸载应用或在系统设置里清除数据，曲库和进度会一起丢失。

## 设计取舍

代码刻意保持小：一个 `Activity`（约 600 行）+ 一个自绘 `View`，没有 Room、没有 RecyclerView、没有 androidx 依赖。

- 谱面本质是「一堆图片 + 一个纵向位移」，自绘 `Canvas` 比 RecyclerView 更直接，也更好控制按帧间真实时间推进的平滑滚动。
- 曲目数量级是几十首，`library.json` 用 `AtomicFile` 整体重写足够，不值得引入数据库。
- 不引入 androidx，APK 只有约 650 KB。

## 更新记录与许可

- 更新记录见 [CHANGELOG.md](./CHANGELOG.md)。
- 欢迎 issue 和 PR，请保持零第三方依赖与克制风格。
- 基于 [MIT](./LICENSE) 协议开源。
