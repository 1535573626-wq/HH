# House Hero｜让每一次家务都看得见

[产品目标与体验设计](PRODUCT_GOALS.md) · [交付计划与真机验证](docs/house-hero-plan.md) · [比赛评分表](docs/scoring.md)

下文说明当前可运行原型。已有安装包与截图沿用早期名称「扫境 / SweepScape」。新体验、验收目标和后续功能见产品目标文档。

在 PICO 透视房间里清除虚拟污渍，查看漏扫区域，再把同一间屋子切换成星月书院、深海遗迹、霓虹城或花园。Kotlin + Compose + PICO Spatial SDK 6.2.8 原型，参赛方向为 Spatial 空间应用创作。

[PICO Space Program](https://spaceprogram-cn.picoxr.com/#criteria)

## 试一局

1. 模拟器打开「扫境」，在左侧俯视图按住拖动，或者选「自动演示」再「收起」。右上角小地图显示头显位置、家具、剩余污渍和全局进度。百分比只表示虚拟污渍被清除的比例。
2. 清扫中换景。面板按钮随时可用。授予手部权限后，左手捏合向右移动约 12 厘米会切换一次，松手后可再次触发。污渍位置、类型、分数和进度保持不变。
3. 「区域」可多选地面、沙发、桌面、玻璃和墙面。点污渍名称轮换泥渍、落叶、灰尘、水渍、岩浆、彩带和猫毛。至少保留一个区域，再按「开始新局」。每个区域独立计数，完成后自动切换。工具名称是操作建议。
4. 「试摆」里拖动小图，或选中沙发、桌子后以 25 厘米步长微调。也可开启手势，右手指向家具底部，捏合并移动。碰撞与越界检查会拒绝无效位置。保存、还原、载入都只改变虚拟方案，回到清洁后沿用原始边界。
5. 「记录」里可调体重，初值 65 kg。污渍布局每天更新，保留最近 30 局，按最近七天的实景完成天数点亮徽章。演示不计徽章。

## 从扫描开始

「区域 → 扫描房间」会请求空间权限。原地环视约七秒，成功后开启新局，失败则保留原房间。应用使用 Full Space 下的 Mixed Stage。右手柄按住侧握键扫动；「手柄射线」与目标面求交，「扫头投影」使用手柄正下方地面坐标。尚未实现实体吸尘器的自动跟踪或偏移校准。识别结果不保证涵盖障碍物，实景清扫请保持透视并留意周围。

- 每种语义选用最大平面。地面按三角形裁剪，其他区域使用矩形近似。平面缺少桌子或沙发时，尝试从空间网格对应的语义顶点聚类。未识别的家具不能自动遮挡污渍。
- 模拟房间与「原地全景预览」使用程序化墙面、天花、地面和简化家具，尺寸基于房间边界。仅供原地查看，请勿按虚拟布局走动。扫描场景中缺失的家具标为「示例」，不参与实际清扫边界计算。未进行实景照片重建、移除真实物体或生成式视频换景。
- 试摆方案仅按房间尺寸匹配，未做跨会话空间锚点重定位。缺少可信识别时请核对载入结果。整理模式暂未实现。
- 按实体手柄连续有效清扫的时间粗估总能耗，公式为 3.0 × 体重（kg）× 小时。参考 [2024 成人活动代谢当量表 05043](https://www.nibn.go.jp/activities/documents/2024Compendium_table_adult_ver1_1_5.pdf) 的中等强度吸尘值。各清洁动作统一使用该近似值。模拟器、自动演示、地图操作不累计热量。肩部和前臂是可能参与推拉的部位提示，未测量肌肉激活或训练效果。参见[吸尘时的上肢负荷研究](https://pubmed.ncbi.nlm.nih.gov/35709612/)。
- 房间网格只在会话内使用。体重、最近记录、保存的相对位置留在本机应用数据中。无需 Tripo 在线服务。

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

- [Room.kt](app/src/main/java/com/hh/sweepscape/content/Room.kt) 管理平面、污渍掩码、扫掠路径、连击和能耗。更换主题不会重新创建掩码。
- [Tracking.kt](app/src/main/java/com/hh/sweepscape/content/Tracking.kt) 接入平面、空间网格、手柄和手势。[HomeStage.kt](app/src/main/java/com/hh/sweepscape/content/HomeStage.kt) 组织空间实体、控制台、头显锚定 HUD 和空间音效。控制台与 HUD 是同一 Stage 内的独立面板，尚未验证是否满足赛事独立多窗口要求。
- [Debris.kt](app/src/main/java/com/hh/sweepscape/content/Debris.kt) 按掩码索引加载和复用项目提供的 16 个 Tripo GLB。每种四个变体。单个地面最多 72 个立体细节，其他水平面最多 14 个。垂直面和资源不可用时使用绘制层。
- 参考 PICO 官方 [Spatial Mesh](https://github.com/Pico-Developer/PICO-Spatial-SDK-Sample-SpatialMesh) 和 [Spatial UI](https://github.com/Pico-Developer/PICO-Spatial-SDK-Sample-SpatialUI)。项目基于 PICO Stage 模板，保留模板启动图标。

## 模拟器实测

同一局切换主题前后，地面落叶分布和右上角地图保持一致。

| 星月书院 | 深海遗迹 |
| --- | --- |
| ![星月书院](docs/screens/academy.png) | ![深海遗迹](docs/screens/tide.png) |
| 模拟器环境平面识别（早期泥渍测试） | 霓虹城演示结算 |
| ![平面检测](docs/screens/planes.png) | ![结算](docs/screens/result.png) |

本地 PICO 6.2 模拟器测试中收到了 48 个网格，识别出地面、玻璃、墙面，未识别出桌子或沙发。图中部分泥渍与现实茶几重叠。需要在真机验证遮挡、权限、长距离定位、手势和扫头实际轨迹。
