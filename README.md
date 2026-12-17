# House Hero｜让每一次家务都看得见

[项目目标](PRODUCT_GOALS.md) · [交付计划和四小时真机测试](docs/house-hero-plan.md) · [评分与验收](docs/scoring.md) · [PICO Space Program](https://spaceprogram-cn.picoxr.com/#criteria)

戴上 PICO，把家里的一块地面变成清洁关卡。扫过一道，灰尘退开，真实地板重新显露。做完一条就能收工，也可以沿着小地图补齐漏扫的地方。

Android Kotlin、Compose 和 PICO Spatial SDK 6.2.8。安装名为 House Hero，沿用包名 `com.hh.sweepscape`。当前是待真机验证的原型。

## 第一次进入

1. 选择已有角色，或点「新建角色」选头像、填写昵称。每次创建都询问扫描地图。第一位角色必须成功扫描地面才能创建，失败可以重试或返回。同一运行期间，新角色可以沿用当前地图。退出应用后，地图坐标不会被直接复用。
2. 扫描时允许空间权限，原地环顾约七秒。PICO 模拟器需要启用能提供空间平面的环境，例如日间客厅。若重启后看到黑色背景且找不到地面，先选环境再重试。模拟器已有角色在扫描失败后可选择带「示例地图」标记的练习，无法通过该入口新建角色。
3. 大厅里点「立即开扫」直接进入手柄练习。需要换区域、排除障碍或校准扫头时点「自定义清洁」。已有角色冷启动后进入模式会自动请求重新定位，取消会回到原页。点中央大头像打开个人主页，点小齿轮重扫、切换角色或启用手势。大厅返回角色页，再次返回弹出退出确认。
4. 点「房间风格」，选太空站、霓虹工厂、海景别墅或清新花园，用圆形旋钮、加减按钮或右摇杆横向调整覆盖率。0% 恢复透视，100% 为完整全景。点「看全景」收起大厅。授权手势后，左手捏合向右拉动约 12 厘米可切换主题。换景不会改变污渍数据。

## 玩法

- **清洁**。快捷入口默认铺满地面灰尘。自定义时可多选已识别的地面、桌面或窗户玻璃。开始后记住当前角色的偏好，再次进入只启用本次扫描可用的区域。点名称轮换灰尘、水渍、岩浆、彩带、猫毛、泥渍或落叶。左图拖出矩形可排除家具或禁扫区。百分比表示虚拟污渍清除比例，不代表现实卫生程度。
- **练习**。拖动清洁地图，或按住右手柄侧握键瞄准扫动。模拟器支持自动演示。第一笔有效清除后开始计时。左上是模式和正计时，右上地图显示头显位置、朝向、剩余污渍和进度。点收起可让出视野。清除第一笔后可随时选择「结束清洁」。练习记录单列，不计热量、经验和实景连续天数。
- **扫头校准（实验）**。从「自定义清洁」进入，每局重新校准。仅用于右手柄与无动力演示工具相对位置固定的测试条件。输入扫头宽度与沿手柄前向的水平偏移，记录贴地高度。选中地面灰尘后，以右侧握键控制清除，抬高超过约 4.5 cm 时断笔。需实测跟踪稳定性、朝向、转弯、遮挡和抬起。手柄与扫头可相对转动时该模型会失效。没有可信定位时使用射线练习。
- **整理**。第一次在整理好的房间核对扫描结果，必要时「补标家具」，点「保存理想房间」。下次进入自动复扫，必要时核对朝向。对照橙色现位和蓝色原位，点「查看原位」显示空间框。复位后「复扫验证」，确认归位后可点「完成整理」。只对比家具占地，不判断小物件、卫生状况或摆放好坏。
- **设计**。在地图拖动家具，或用方向按钮每次微调 25 cm。也可授权手势后用右手捏合移动。支持重叠、越界检查及按角色保存、还原和载入方案。缺失家具用标有「示例」的模型试摆，不参与真实清扫边界。
- **收工**。先看本次成果，点「继续」后根据首扫、连续天数、近七天次数或整理件数鼓励。每 100 XP 升级，实景扫头任务按清除百分比给经验，每件通过复扫验证的归位家具加 5 XP，示例整理不计入记录。角色保留最近 30 条记录。个人主页可选手套并调节体重，初值 65 kg。手套改变计时器图标和清扫圆环颜色。按设备本地日期，万圣节、圣诞节当天首次登录发放专属手套，当日大厅有特别标题，已领取的手套可持续使用。

## 能力与边界

- Mixed Stage 保留透视。大厅和设计用离线全景球原地预览，真机进入清洁和整理恢复透视。模拟器没有透视画面时，示例练习以全景作为背景。系统硬件旋钮尚未接管应用内圆盘。全景图没有房间尺度的多视角重建能力，试摆也不会消除现实家具。
- 地面按平面三角形裁剪，其他区域用矩形近似。每类清洁面取面积最大的可用面。整理结合平面和语义网格保留多件同类家具。尺寸和门窗位置只能帮助对齐，未能确认同一房间时请勿照着提示移动。扫描可能漏掉茶几等障碍物，手动框选不能保证安全。首次测试在空旷干燥平地进行，先不用通电机具，不按虚拟布局走动。
- 仅在校准后的真机扫头任务中按有效运动时间粗估能耗。3 MET × 体重（kg）× 小时，采用[成人活动代谢当量表](https://pacompendium.com/wp-content/uploads/2024/02/1_2024-adult-compendium_1_2024.pdf#page=6)中的中等强度吸尘参考值。肩部与前臂发光是可能参与部位示意，未测量肌电、心率或训练效果。[动作负荷研究](https://pubmed.ncbi.nlm.nih.gov/35709612/)
- 角色资料、清洁偏好和布局只在本机保存。每个角色可保存一份理想房间，包含房间尺寸、家具和门窗的类别、相对位置及尺寸。关闭应用会丢弃未结算进度和房间网格。无需在线生成模型。

## 构建和测试

安装 JDK 21、Android SDK 35、PICO SDK 6.2 和 arm64 模拟器。按 [PICO CLI 安装指南](https://developer-cn.picoxr.com/document/pico-cli-installation-guide.md) 配置环境。按本机安装位置设置 ANDROID_HOME 与 PICO_HOME，或由 Android Studio 生成 local.properties。

```sh
pico-cli emulator doctor
pico-cli emulator status
./gradlew assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.hh.sweepscape.test/androidx.test.runner.AndroidJUnitRunner
adb shell am start -n com.hh.sweepscape/.platform.LaunchActivity
```

## 工程入口与素材

- [Lobby.kt](app/src/main/java/com/hh/sweepscape/content/Lobby.kt) 绘制模式卡与风格选择。[Arrange.kt](app/src/main/java/com/hh/sweepscape/content/Arrange.kt) 负责本地理想布局、朝向对齐及差异计算。[Organize.kt](app/src/main/java/com/hh/sweepscape/content/Organize.kt) 绘制对比地图与原位立体框。
- [Room.kt](app/src/main/java/com/hh/sweepscape/content/Room.kt) 管理平面、污渍掩码、扫掠路径、连击和能耗。更换主题不会重新创建掩码。
- [Tracking.kt](app/src/main/java/com/hh/sweepscape/content/Tracking.kt) 接入平面、空间网格、手柄和手势。[HomeStage.kt](app/src/main/java/com/hh/sweepscape/content/HomeStage.kt) 组织空间实体、控制台、头显锚定 HUD 和空间音效。[Main.kt](app/src/main/java/com/hh/sweepscape/Main.kt) 额外声明独立地图、记录两个 WindowContainer，由 [Windows.kt](app/src/main/java/com/hh/sweepscape/content/Windows.kt) 共享同一会话。
- [Debris.kt](app/src/main/java/com/hh/sweepscape/content/Debris.kt) 按掩码索引加载和复用项目提供的 16 个 Tripo GLB。每种四个变体。单个地面最多 72 个立体细节，其他水平面最多 14 个。垂直面和资源不可用时使用绘制层。
- 参考 PICO 官方 [Spatial Mesh](https://github.com/Pico-Developer/PICO-Spatial-SDK-Sample-SpatialMesh) 和 [Spatial UI](https://github.com/Pico-Developer/PICO-Spatial-SDK-Sample-SpatialUI)。项目基于 PICO Stage 模板，保留模板启动图标。
- [原创素材与生成提示词](docs/art-prompts.md)。已有 Tripo 模型继续用于清洁细节，本轮没有消耗 Tripo 积分。

## 模拟器预览

| 新版大厅 | 清洁练习结算 |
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
