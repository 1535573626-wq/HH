# 许可、素材和数据

House Hero 项目原创源代码、测试、程序生成几何的代码和文档正文使用 [MIT 许可](LICENSE)。欢迎修改、分发和继续开发，分发时请保留许可及版权声明。

## 第三方组件及素材

| 内容 | 来源与范围 |
| --- | --- |
| PICO Spatial SDK、PICO CLI、启动图标及模板素材 | 依 [PICO 开发者平台](https://developer-cn.picoxr.com/) 提供的相关条款使用。SDK 通过 Gradle 获取。 |
| Gradle Wrapper、Android、AndroidX、Kotlin 等依赖 | 各自的许可证继续适用。见 [Gradle](https://github.com/gradle/gradle/blob/master/LICENSE) 和 [Android 开源项目](https://source.android.com/docs/setup/about/licenses)。 |
| `app/src/main/assets/tripo/*.glb` | 作者提供的 Tripo 生成模型。保留 [Tripo](https://www.tripo3d.ai/help/privacy-policy/how-to-use-tripo-models-commercially) 来源说明，项目不将模型重新授权为 MIT。另行发布素材时需核对原生成账号的许可。 |
| `app/src/main/assets/mini/*.glb` | 由仓库内的 `tools/build_miniatures.mjs` 原创生成，随源码按 MIT 许可发布。 |
| 图片、录音、图标和截图 | MIT 源码许可不覆盖这些媒体。美术来源见[生成记录](docs/art-prompts.md)。 |
| 可选分类权重 | [Google MobileNet V1 1.0 224 quantized](https://github.com/tensorflow/models/blob/master/research/slim/nets/mobilenet_v1.md)，来自 TensorFlow 官方归档。仓库只提供校验和准备脚本，不包含权重。使用者应遵守模型原许可。 |

## 权限与隐私

房间扫描请求 PICO 空间权限。双手清扫和指节装饰使用手势权限。眼动授权仅用于设计时的家具选中，可拒绝并改用头向。只有主动选择「识别扫把或吸尘器」才请求摄像头权限。图像停留在本机 SpatialML 管线，应用只读取时间戳和分类分数，不保存或上传画面。拒绝后可手选。

角色、体重、进度、清洁偏好、相对家具尺寸与位置保存在设备本地。房间原始网格、手部采样和眼动方向不写入存档。清除应用数据会删除全部本地角色和记录。请勿在公开 Issue 中附带未经允许的现场录屏、房间网格、账号或设备标识。
