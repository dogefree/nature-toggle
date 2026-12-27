# 自然开关 · Nature Toggle

把滑动开关做成九个会呼吸的小生态：一屏装下全部主题，每个都能左右拨动，
总背景随开关状态在**黑夜**与**黄昏**之间渐变，雪花一直降落。

**[⬇️ 下载 APK 直接安装](https://github.com/dogefree/nature-toggle/releases/latest)**（安卓 8.0+）

![雪地云雾开关](docs/snow-on.png)

## 玩法

- 九个主题同屏：苔藓森林、雨后竹林、海洋珊瑚、沙漠绿洲、雪地云雾、
  秋日枫林、夜光蘑菇、樱花庭院、云端彩虹
- 每个开关独立拨动，动效三段：**按压摊开**（挤压拉伸、体积守恒）→
  **拖动滞后**（底部先走、上半截晚半拍）→ **松手回弹晃两下**（阻尼弹簧）
- **全关 = 黑夜**：星空、月亮，背景音是半夜蟋蟀鸣叫
- **全开 = 黄昏**：晚霞、落日，背景音是圣诞音乐盒与雪橇铃
- 开一部分时，天色与声音按比例平滑交叉渐变，不会突然切换
- 两段背景音均为程序合成、无缝循环；点右上角音符静音（缓慢淡出）

| 主题组 A | 主题组 B |
|---|---|
| ![苔藓/竹林/珊瑚/沙漠](docs/themes-a.webp) | ![枫林/蘑菇/樱花/云端](docs/themes-b.webp) |

## 结构

```
app/                  安卓原生应用（单 Activity，零第三方依赖）
  src/.../MainActivity.java   全部界面、动效、背景与音效逻辑
  assets/             九个主题的轨道图、旋钮图与两段背景音
  build.sh            无 Gradle 手工打包脚本
web/                  网页版雪地开关组件（HTML/CSS/JS，可直接嵌入页面）
white-bg/             九个主题的暖白底单图，方便二次修改与复用
gen-audio.js          背景音合成脚本（Node，生成 xmas/crickets 两段循环）
docs/                 效果图
```

## 构建 APK

需要 JDK 17 与 Android SDK（platform android-34、build-tools 34）。
脚本默认从 `~/tools/jdk` 与 `~/tools/android-sdk` 读取，也可用环境变量覆盖：

```bash
cd app
JAVA_HOME=/path/to/jdk ANDROID_HOME=/path/to/android-sdk ./build.sh
# 产物：app/snow-toggle.apk（调试签名，安卓 8.0+）
```

打包流程：`aapt2` 编译资源 → `javac` 编译 → `d8` 转 dex →
`zipalign` 对齐 → `apksigner` 签名。没有 Gradle，没有第三方库。

重新生成背景音：

```bash
node gen-audio.js   # 生成 xmas.wav / crickets.wav（已做无缝循环处理）
ffmpeg -i xmas.wav -c:a libvorbis -q:a 4 app/assets/xmas.ogg
ffmpeg -i crickets.wav -c:a libvorbis -q:a 4 app/assets/crickets.ogg
```

## 灵感来源与致谢

本项目的灵感来自抖音作者 **@im_sorghum** 的苔藓水滴滑动开关作品：
生图选方案、再用代码驱动 Blender 建模，并把「按压摊开、拖动滞后、
松手回弹晃两下」写进动效描述。这个想法太酷了，我们照着学习复刻，
并在此基础上扩展成九个主题、黑夜/黄昏总背景与双背景音。
感谢原作者的创意；本项目与原作者无官方关联，如有冒犯请联系删除。

## 说明

- 主题图片为 AI 生成后拆分加工（空轨道 + 透明旋钮），动效与代码为原创。
- 圣诞旋律为公版歌曲《铃儿响叮当》，音色与蟋蟀声均为程序合成。
- 代码以 MIT 许可证发布（见 LICENSE）；图片素材的商用请自行确认生成服务条款。

---

*A toggle switch reimagined as nine tiny living ecosystems. Drag each knob:
it squashes when pressed, lags while dragging, and wobbles twice when released.
All off is a cricket-filled night; all on is a Christmas-music dusk.
Native Android, single activity, zero dependencies.*
