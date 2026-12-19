# House Hero｜让每一次家务都看得见

[开源许可](LICENSE) · [素材授权与隐私](NOTICE.md) · [项目目标](PRODUCT_GOALS.md) · [交付计划和四小时真机测试](docs/house-hero-plan.md) · [评分与验收](docs/scoring.md) · [PICO Space Program](https://spaceprogram-cn.picoxr.com/#criteria)

戴上 PICO，把家里的一块地面变成清洁关卡。扫过一道，灰尘退开，真实地板重新显露。做完一条就能收工，也可以沿着小地图补齐漏扫的地方。

Android Kotlin、Compose、PICO Spatial SDK 6.2.8。安装名 House Hero，包名 `com.hh.sweepscape`。[三维版验收、模型清单与真机待验项](docs/3d-check.md) · [截止前已验证的源码](https://github.com/1535573626-wq/HH/tree/a9521d072caec51edbdfee0514d0ecb97c92c782) · [早期实测](docs/fitness.md)

| 大厅 | 自定义清洁 |
| --- | --- |
| ![清洁、整理和设计入口](docs/screens/daylight/lobby.jpg) | ![房间地图、清洁工具与污渍选择](docs/screens/daylight/setup.jpg) |
| 满地落叶 | 同机位扫过一条 |
| ![清扫前](docs/screens/daylight/before.jpg) | ![清扫后](docs/screens/daylight/after.jpg) |
| 发型和服装 | 同一角色的运动总结 |
| ![衣柜](docs/screens/daylight/wardrobe.jpg) | ![运动总结](docs/screens/daylight/recap.jpg) |

以上为 PICO 模拟器截图。[角色选择](docs/screens/daylight/roles.jpg) · [设置](docs/screens/daylight/settings.jpg) · [暂停与退出](docs/screens/daylight/pause.jpg) · [低头查看肌群](docs/screens/daylight/glance.jpg)

扫描后，在「自定义清洁」里选择区域和污渍。浅色卡片上带勾的选项已选中。扫过一条就可以收工，点「继续」查看本次鼓励。练习热量只作参考，不增加真实活动周报、经验和连续天数。

## 上手

1. 新建角色或选择已有角色。最近的角色可以直接选「扫描后开扫」，本次会话已有地图时可一键开扫。第一位角色必须扫描，当前会话内的新角色可沿用房间。真机扫描约 24 秒，模拟器约 7 秒，先看地面和墙脚，出现房间轮廓后环视桌椅和门窗。真机扫到地面并经过 8 秒后可提前完成。
2. 大厅点「立即开扫」进入徒手练习，或点「自定义清洁」换区域、污渍和禁扫区。中央头像查看记录，齿轮重扫或切换角色。大厅返回角色页，再返回弹出退出确认。使用系统窗口栏移动、关闭或最小化菜单。
3. 「房间风格」可选择太空站、霓虹工厂、海景别墅或清新花园。大厅或徒手清洁时左手捏合向右拉动约 12 厘米也能切换。清洁和整理时，1–50% 只在上方显示主题装饰，地面与障碍物留给透视。设计外直接转头显旋钮。0% 是纯透视，场景物体会隐藏，右旋少许可重新显示。实物操作前确认看得清房间，沉浸度超过 50% 时会暂停清洁。

## 玩法

- **清洁**　新角色默认密铺落叶。先张开右手，让指向落在污渍上，再捏住并扫动。也可展开控制台拖动地图。第一笔有效清除后计时。左上是模式和时间，右上显示房间轮廓、位置、方向、剩余污渍和进度。自定义时可多选已识别的地面、桌面、窗户玻璃。选中区域，再点选立体污渍模型，可选灰尘、水渍、岩浆、彩带、猫毛、泥渍和落叶。左图拖出矩形排除禁扫区。当前区域清除至少 75% 时，金环标记接下来可补扫的一处残留。主题切换不改变进度。
- **徒手擦拭（实验）**　真机识别到桌面或玻璃后可开启「贴面擦拭」。右手在平面附近稳定出现并连续移动才记录轨迹。捏合指向练习与拖动地图只计练习。掌部定位无法判断是否真的擦净表面。
- **工具分类（实验）**　进入「自定义清洁 → 实物工具」。手选扫把、吸尘器或洗地机，也可在含模型的头显包里点击「识别扫把或吸尘器」，居中展示工具，核对分类和建议宽度。使用 PICO SpatialML 在本机分类，置信度低、无模型或权限不可用时手选。分类不提供扫头位置。
- **单手工具（实验）**　握杆，低头对准贴地的扫头，用空手捏合记录相对位置。试推核对圆环后再次捏合开扫。仅适合短距离、固定姿态直推，转动工具要重新校准。有效活动满一秒且没有混用虚拟输入时，真机结算可自行确认打扫，记录会标注「本人确认」。不确认只保留估算练习。
- **直接追踪（实验）**　另需一枚支持物体追踪模式的 PICO Motion Tracker，固定在扫头中央，选择「PICO 追踪器」，放平后「贴地校准」。只接受同一设备的连续有效位置。丢失追踪、离开已扫描区域、明显抬起时停笔。可退回练习。手柄校准保留为可选入口。以上硬件能力仍需真机验证。
- **整理**　真机进入时先扫描。未保存理想房间时，检查桌边是否有明显离排的同类椅子。未识别桌子时，也会检查三把同类椅子是否构成一个有明确空位的四座队列。核对建议，查看橙色现位和蓝色目标框，现实归位后复扫。也可在房间整齐时「保存理想房间」，之后扫描对比位置。误识别可「补标家具」。不判断零碎物品或真实卫生程度。
- **设计**　原地全景试摆，默认只显示窄工具条。桌、椅、沙发、床、柜、盆栽均可作为候选，最多 32 件。允许眼动后注视家具，亮起青色角框再右手捏住并平移，左手每次捏合旋转 90°。绿框可放，红框冲突，松手确认。未授权时用头向。展开「布局」可微调、保存和载入方案，并把实测家具方案设为整理目标。
- **暂停**　三个模式都可以暂停和退出。清洁或整理有进度时可选「结束并总结」，放弃前会请求确认。设计暂停会放回手中的家具，退出时可以另存或放弃，替换已有方案前还需确认。
- **收工**　总结显示用时、估计热量和当前装扮的小人。按任务类型在小人身上标出可能参与的肌群。开启「低头回顾」后，在总结页低头可查看肌群图，抬头收起。点「继续」查看鼓励。每 100 XP 升一级，复扫验证的每件归位家具加 5 XP。
- **衣柜和音乐**　点大厅头像进入「发型和服装」。可搭配四种发型和六套服饰，初始可用薄荷与珊瑚。手部装饰随服饰切换。万圣节和圣诞节按头显本地日期赠送专属套装，每名角色独立领取。设置可关闭大厅循环音乐。

## 能力与边界

- 真机默认由原生 Progressive Stage 控制沉浸度，设计使用 Full Stage。模拟器默认用 Mixed Stage 保持作业区完整可见。在设置中可切换「全地面透视」与「旋钮调节」。全地面透视下作业和回顾使用固定透视，旋钮不控制混合比例。四套主题由程序生成三维网格，缩略图仅用于选景。实测墙、地面和天花板可以在本地生成高斯点云。遮挡和漏扫会留下缺口，不能消除现实中的家具。
- 地面按平面三角形裁剪，其他区域用矩形近似。每类清洁面取面积最大的可用面。整理结合平面和语义网格保留多件同类家具。尺寸和门窗位置只能帮助对齐，未能确认同一房间时请勿照着提示移动。扫描可能漏掉茶几等障碍物，手动框选不能保证安全。首次测试在空旷干燥平地进行，先不用通电机具，不按虚拟布局走动。
- 按家务类别分别计算 MET × 体重（kg）× 有效活动小时数并求和。体重默认 65 kg，可在个人主页修改。分类参照[成人活动代谢当量表的家务条目](https://pacompendium.com/home-activities/)。整理采用轻量家务近似，移动和握杆估算都有误差。肌群图和腕部光带仅作示意。应用不测量心率或肌电。
- 角色资料、清洁偏好和布局只在本机保存。每个角色可在设置中切换 3 个房间，各有一份整理基线及 A、B、C 三个布局方案。切换后需重扫地面。基线包含房间尺寸、家具和门窗的类别、相对位置及尺寸。关闭应用会丢弃未结算进度和房间网格。无需在线生成模型。

## 构建和测试

复打包验证使用 JDK 21、Android SDK 35、Build Tools 35.0.0 和仓库内的 Gradle Wrapper。设置 `ANDROID_HOME` 后在仓库根目录运行 `./gradlew clean assembleRelease`。Windows 使用 `gradlew.bat`。首次运行要能下载 Gradle 和 Maven 依赖。PICO Spatial SDK 依赖会自动解析，无需本地签名密钥、Node、PICO_HOME 或模型生成工具。

官方 [Vibe Lab 中国区云打包](https://developer.picoxr.com/document/distribute/pico-vibelab-requirements/) 使用仓库链接和完整提交号，发布签名由平台处理。推送 main 不会自动替换已经提交的版本。请按需要核对提交号，截止前构建和后续修订见[验收记录](docs/3d-check.md)。

如需操作模拟器，可按 [PICO CLI 安装指南](https://developer-cn.picoxr.com/document/pico-cli-installation-guide.md) 配置工具。复现本项目默认包和测试时运行下列命令。

```sh
git rev-parse HEAD
adb devices -l
./gradlew assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest assembleRelease
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.hh.sweepscape.test/androidx.test.runner.AndroidJUnitRunner
adb shell am start -n com.hh.sweepscape/.platform.LaunchActivity
```

可选的真机工具分类器需在构建前另行运行 `python3 tools/prepare_tool_model.py`，也可传入 `--archive /path/to/mobilenet.zip`。脚本核对压缩包、权重哈希和标签。默认 GitHub 复打包不含分类权重，可以手选工具。

Debug 包使用本地调试签名，Release 默认未签名。设备测试向独立测试偏好文件写入构造数据。只有实际转动旋钮、眼手联动、追踪器和相机测试可以验证相应硬件。

## 工程入口与素材

- [ToolRecognition.kt](app/src/main/java/com/hh/sweepscape/content/ToolRecognition.kt) 负责本机分类与多帧投票。[TrackedHead.kt](app/src/main/java/com/hh/sweepscape/content/TrackedHead.kt) 接收追踪器位姿。[Grip.kt](app/src/main/java/com/hh/sweepscape/content/Grip.kt) 单独提供手部偏移估算。

- [Lobby.kt](app/src/main/java/com/hh/sweepscape/content/Lobby.kt) 绘制模式卡与风格选择。[Arrange.kt](app/src/main/java/com/hh/sweepscape/content/Arrange.kt) 负责本地理想布局、朝向对齐及差异计算。[Organize.kt](app/src/main/java/com/hh/sweepscape/content/Organize.kt) 绘制对比地图与原位立体框。
- [Room.kt](app/src/main/java/com/hh/sweepscape/content/Room.kt) 管理平面、污渍掩码、扫掠路径、连击和能耗。更换主题不会重新创建掩码。
- [Tracking.kt](app/src/main/java/com/hh/sweepscape/content/Tracking.kt) 接入平面、空间网格、手柄和手势。[HomeStage.kt](app/src/main/java/com/hh/sweepscape/content/HomeStage.kt) 组织空间实体、控制台、头显锚定 HUD 和空间音效。[Main.kt](app/src/main/java/com/hh/sweepscape/Main.kt) 额外声明独立地图、记录两个 WindowContainer，由 [Windows.kt](app/src/main/java/com/hh/sweepscape/content/Windows.kt) 共享同一会话。
- [Debris.kt](app/src/main/java/com/hh/sweepscape/content/Debris.kt) 和 [LeafField.kt](app/src/main/java/com/hh/sweepscape/content/LeafField.kt) 让绘制层、曲面落叶及独立模型共用清扫进度。每个地面、桌面和玻璃面各最多放置 152、34 和 44 个独立细节，资源不可用时保留基础绘制层。
- 参考 PICO 官方 [Spatial Mesh](https://github.com/Pico-Developer/PICO-Spatial-SDK-Sample-SpatialMesh) 和 [Spatial UI](https://github.com/Pico-Developer/PICO-Spatial-SDK-Sample-SpatialUI)。项目基于 PICO Stage 模板。
- [House Hero 安装图标](app/src/main/res/mipmap-xxxhdpi/ic_house_hero.png) 与大厅使用同一枚薄荷色小屋标志。PICO 桌面使用独立的背景层、前景层及对应的 SDF。全部 PNG 已入库，构建不依赖图标生成工具。
- [建模脚本](tools/build_miniatures.mjs) 生成角色、套装、工具、区域和污渍模型。执行 `node tools/build_miniatures.mjs` 可重建程序生成的 GLB，执行 `node tools/lobby_music.mjs` 可重新合成大厅音乐。成品已入库。
- [原创素材与生成提示词](docs/art-prompts.md)。已有 Tripo 模型继续用于清洁细节，本轮没有消耗 Tripo 积分。

## 早期版本模拟器截图（保留作对照）

| 早期大厅 | 清洁练习结算 |
| --- | --- |
| ![大厅](docs/screens/lobby.png) | ![结算](docs/screens/summary.png) |
| 示例地图上的椅子偏移 | 查看原位 |
| ![对比](docs/screens/compare.png) | ![原位空间框](docs/screens/guide.png) |

上图取自模拟器演示，家具位置来自示例数据。以下保留之前版本的环境与独立窗口记录。

| 太空站 | 霓虹工厂 |
| --- | --- |
| ![太空站](docs/screens/hero-orbit.png) | ![霓虹工厂](docs/screens/hero-industrial.png) |
| 海景别墅 | 清新花园 |
| ![海景别墅](docs/screens/hero-villa.png) | ![清新花园](docs/screens/hero-grove.png) |
| 太空站大厅 | 独立地图与记录窗口 |
| ![太空站大厅](docs/screens/hero-station-lobby.png) | ![独立地图与记录窗口](docs/screens/hero-windows.png) |

截图来自 PICO 6.2 模拟器开发过程。演示场景未能识别茶几，后续加入了手动排除区域。最终行为与已知限制见[真机计划](docs/house-hero-plan.md)。
