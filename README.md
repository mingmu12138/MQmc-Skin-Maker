# MQmc皮肤制作器

用参数直接生成《我的世界》Java 版 64×64 皮肤，带 3D 预览和逐像素编辑，导出 PNG。
纯 Java（Swing），不依赖任何第三方库。

## 能做什么

- **参数生成**：体型（粗壮 / 纤细）、肤色、发型、发色、眼睛、脸饰、上衣（9 种）、裤子、鞋子、帽子，主色 / 点缀色 / 裤色 / 鞋色 / 帽色全部可选。
- **第二层**：外套、袖口、裤脚这类"边角件"单独画在第二层，可开关。
- **3D 预览**：拖动旋转、滚轮缩放、双击回正，默认游戏式略俯视。
- **像素编辑**：64×64 逐格画，画笔 / 填充 / 橡皮 / 取色，5 档不透明度，撤销重做。
- **只改一块**：头 / 上身 / 手臂 / 腿 四档锁定，范围外压暗且画不进去；切到某一档后部件按钮只列这一档的部件。
- **换衣服**：导入别人的皮肤，只搬「头 / 上衣 / 裤子 / 胳膊」其中一块，可选两层一起、只第一层、只第二层。
- **导入 / 导出**：导入 64×64 PNG 后参数自动锁死，点「重新生成」才回到参数模式；导出同名 PNG 直接丢进游戏目录。
- **自动识别体型**：导入时按手臂贴图右侧留空列判断粗壮 / 纤细。
- **内置教程**：标题栏右上「教程」按钮打开说明窗口，从出皮肤到放进游戏一条线走完。
- **图片取色**：选一张普通图片，按纵向条带（发 / 脸 / 上衣 / 裤 / 鞋）取主色，直接套成一套皮肤；图片外框的底色会被识别成背景并跳过，白墙、纯色底不影响取色。

## 运行

Windows 免安装版：解压后双击 `MQmc皮肤制作器.exe`，自带 JRE，不需要装 Java。

jar 版：解压后双击 `启动.bat`，或 `java -jar MQmc-Skin-Maker.jar`，需要 Java 17 及以上。

源码运行（需要 JDK 17）：

```
javac -encoding UTF-8 -d build/classes (Get-ChildItem -Recurse src\*.java).FullName
java -cp build/classes com.flint.skintool.Main
```

## 自己打包 exe

需要 JDK 17（自带 jpackage）。

```
# 1. 编译
javac -encoding UTF-8 -d build/classes (Get-ChildItem -Recurse src\*.java).FullName

# 2. 打 jar
jar cfe build/app/mcskin.jar com.flint.skintool.Main -C build/classes .

# 3. 出 exe（app-image 形式，自带 runtime）
jpackage --type app-image --name "MQmc皮肤制作器" --app-version 1.0.0 ^
  --input build/app --main-jar mcskin.jar --main-class com.flint.skintool.Main ^
  --icon icon.ico --dest dist
```

`dist\MQmc皮肤制作器\` 里那个 exe 双击就能跑，整个目录拷给别人也能用。

## 参数存档

参数和当前皮肤自动存在 `%LOCALAPPDATA%\MQmcSkinMaker\state.dat`，下次打开还是上次那张。

## 已知限制

- 只支持 64×64 皮肤（1.8 之后的格式），老版 64×32 读不了。
- 不处理披风（cape）。
- 第二层是边角件，不是整件外壳，避免把第一层画的胸甲、迷彩糊掉。
- 半透明像素在部分皮肤站显示异常，属皮肤站渲染问题。
- 纤细（Alex）皮肤的手臂贴图是 14 列，粗壮是 16 列。用错体型看会有一条错位色带，游戏里同理。
- 模型的头比躯干深 4 格，镜头压得很低时会看到头部底面，这是原版模型形状，不是渲染错误。

## 更新记录

- 1.1.0 — 加内置教程窗口；加「图片生成」：按图片纵向条带取发 / 脸 / 上衣 / 裤 / 鞋的主色，外框底色识别为背景并排除，只改颜色不改款式。
- 1.0.0 — 首个桌面版：17 项参数、8 套预设、3D 预览、像素编辑、导入导出。

## 代码结构

```
src/com/flint/skinmaker/   皮肤合成与 3D 光栅化（与安卓版共用同一份，纯 Java）
  Recipe.java              17 项参数、选项表、8 套预设
  ImageRecipe.java         从图片按条带取色，写回配方（纯 Java，两端共用）
  SkinGen.java             把参数画成 64×64 像素
  Skin3D.java              72 个面的软件光栅化，正交投影
src/com/flint/skintool/    桌面界面
  App.java                 主窗口：预览 + 参数 + 导入导出
  PixelDialog.java         像素编辑窗口：画布、范围锁定、换衣服
  SkinCanvas.java          3D 预览面板
  MiniCanvas.java          角落全身小预览
  Ui.java                  自绘按钮 / 下拉 / 色块 / 调色板
  Tutorial.java            说明窗口：8 节，自绘圆角卡片
  Main.java                启动入口，挂窗口图标
  HeadIcon.java            只画头部（本体 + 帽层）的 3D 渲染，输出图标源图
icon.ico                   exe 图标（16 / 24 / 32 / 48 / 64 / 128 / 256 七种尺寸）
icon_source.png            图标源图 1024×1024，透明底，由 HeadIcon 生成
src/com/flint/skintool/icon{16,32,48,64,256}.png  窗口图标资源，打进 jar
```

皮肤合成和 3D 渲染完全不引用 Swing，可以脱离界面单独跑，桌面端、安卓端用的是同一份实现。
