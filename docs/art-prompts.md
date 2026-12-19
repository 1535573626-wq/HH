# House Hero 插画与全景素材

本轮的头像、人体示意和落叶图集由内置 imagegen 生成。没有调用 Tripo API。环境使用程序生成的三维几何与可选扫描点云，早期全景图仅用作选景缩略图。

## 本轮新增素材

| 资源 | 设计与处理 |
| --- | --- |
| `hero_team.png` | 四位不同发型、肤色和服装配色的运动角色，以透明背景 2 × 2 图集绘制。三维版已改用 GLB，旧稿保留在 [美术档案](art/hero_team.png)，不再打入 APK。 |
| `motion_body.png` | 正面全身运动服人体示意图。Compose 叠加肩部、前臂和部分家务的大腿光点与引线。 |
| `autumn.png` | 透明背景 4 × 4 秋叶图集，保留叶脉、卷边、多种形状和秋色。绘制层使用稳定的旋转、尺寸和接触阴影。 |
| `assets/mini/*.glb` | [原创建模脚本](../tools/build_miniatures.mjs) 生成 20 个模型。大厅和衣柜用 SpatialModelView，灰尘、水滴、岩浆细节用空间实体。 |

以下保留早期素材的生成记录。

## app/src/main/res/drawable-nodpi/mode_objects.png

本轮使用内置 imagegen 文生图模式生成透明 PNG。三枚图标依次为清洁、整理和设计。Compose 分列取样并叠加到独立的空间卡片上，悬停时放大。图标本身为静态插画。

Transparent PNG sprite sheet for a very elegant, premium, first-party spatial home game. Very wide 3:1 aspect ratio, THREE completely separate equally sized highly detailed luxurious soft industrial design 3D miniatures standing in a horizontal row. Object centers are precisely x=16.67%, 50%, 83.33% at y=50%, each object entirely within its own third, each occupies 26% of total sheet width, NO touching. Lots of transparent padding between and around. Completely transparent background including between objects. No canvas, no cards, no app icon squares, no text, NO letters or numbers, no borders, no people, no animals, no external shadows. Boutique product rendering, premium realistic satin finishes, rounded tactile forms, exquisite softbox lighting, crisp silhouettes, ray-traced ambient occlusion, tasteful sophisticated pastel colors with ivory highlights and elegant fine details, isometric elevated front three-quarter view in all three. LEFT: a striking compact pearl white floor vacuum cleaner head with clear azure blue visible cylindrical roller, dark wheel and short angled chrome neck, with two tiny floating ivory shine twinkles and one little orange maple leaf in front, dynamic diagonal. MIDDLE: a refined tangerine upholstered midcentury rounded club armchair, light cream cushion, tiny walnut tapered legs, a thin broken ivory outline of a square in perspective indicating the chair's place underneath. RIGHT: architectural scale model of a miniature lilac living room corner on a thin beveled square ivory platform, lavender walls, a violet miniature sofa and orchid purple round rug, tiny floor lamp and small green plant. No extra main objects. Each miniature has about the same visual weight.

## docs/art/modes-v1.png

旧版插画只保存在文档目录中。

Create ONE horizontal 3:2 game selection triptych texture for an original premium lifestyle sports adventure game. Three precisely equal-width vertical full-bleed color panels touching with sharp straight seams at 1/3 and 2/3. No gutters or frames or text. Each contains a single distinctive charming dimensional soft vinyl still life with rich sophisticated warm studio lighting and shadows. Polished art direction, refined and stylish, luxury toy miniatures, elegant satisfying shapes, slight camera tilt and soft tactile details. Each still life is vertically centered with comfortable margin on all sides in its own panel. LEFT panel: vibrant sky blue cyan background, a dynamic diagonal pearl white and cobalt vacuum cleaner floor head with a chrome angled wand, visibly sucking up a tiny swirl of yellow autumn leaves with little white twinkles. MIDDLE panel: vivid tangerine orange background, an open golden cardboard storage box of pastel books with a cute tiny green potted plant and a rolled white towel, neat placement, a floating book above it. RIGHT panel: lavender violet background, a miniature rounded plush purple sofa in 3/4 view with a yellow throw cushion, tiny modern white floor lamp beside it, white decorative floorplan lines below. Soft radial falloff in each panel, tonal highlights, no people, no writing, no labels, no characters, no logos, no white outside background. Artwork only.

## app/src/main/assets/orbit.png

Photoreal high resolution spherical panorama texture for a VR application, photographic, full equirectangular 360° x 180° projection, flat 2:1 aspect ratio with horizon through center, entire scene wraps seamlessly left to right, correct distorted zenith and nadir, single continuous full bleed panorama, no people, no text or watermarks, no UI, no border. Standing camera at 1.55m in the exact center of a large empty clear floor with open space for movement. No objects close to camera. Epic sense of depth. Luxury near-future orbital station observation lounge. Curved bright white ceramic architectural struts, brushed dark graphite, inset warm amber and cyan guide lighting; a breathtaking enormous blue earth with thin atmosphere and sunlit cloud bands fills panoramic curved space-facing bay windows wrapping around the station, sun rising above horizon, majestic starfield. Interior has clean silver floor panels with thin amber stripes.

## app/src/main/assets/industrial.png

Photoreal high resolution spherical panorama texture for a VR application, photographic, full equirectangular 360° x 180° projection, flat 2:1 aspect ratio with horizon through center, entire scene wraps seamlessly left to right, correct distorted zenith and nadir, single continuous full bleed panorama, no people, no text or watermarks, no UI, no border. Standing camera at 1.55m in the exact center of a large empty clear floor with open space for movement. No objects close to camera. Epic sense of depth. A dramatic cinematic futuristic industrial night loft, polished charcoal metal catwalk floors gridded with recessed light strips, structural steel trusses, warm amber strip lighting, bright cyan linear tubes and magenta reflections, massive windows overlook cyberpunk metropolis skyline at blue hour, stunning details, no signage.

## app/src/main/assets/villa.png

Photoreal high resolution spherical panorama texture for a VR application, photographic, full equirectangular 360° x 180° projection, flat 2:1 aspect ratio with horizon through center, entire scene wraps seamlessly left to right, correct distorted zenith and nadir, single continuous full bleed panorama, no people, no text or watermarks, no UI, no border. Standing camera at 1.55m in the exact center of a large empty clear floor with open space for movement. No objects close to camera. Epic sense of depth. Breathtaking high-end modernist seaside villa, refined warm minimalist interior with continuous floor-to-ceiling glass walls overlooking a sparkling blue infinity pool, wide turquoise ocean, distant green coastal headlands. Honey oak slatted ceiling, elegant warm limestone floor, large soft shadows in golden afternoon light, sparse designer furniture off to the far sides, photoreal luxury architecture editorial.

## app/src/main/assets/grove.png

Photoreal high resolution spherical panorama texture for a VR application, photographic, full equirectangular 360° x 180° projection, flat 2:1 aspect ratio with horizon through center, entire scene wraps seamlessly left to right, correct distorted zenith and nadir, single continuous full bleed panorama, no people, no text or watermarks, no UI, no border. Standing camera at 1.55m in the exact center of a large empty clear floor with open space for movement. No objects close to camera. Epic sense of depth. Airy garden conservatory open to a lush sunlit woodland in spring, Japanese wisteria hanging from natural oak pergola overhead, serene little koi pond at the side, lush ferns and white wildflowers, stone pathway around a circular light oak wooden terrace floor, bright misty morning sunlight filtering through the canopy. Tactile realistic detail.

## House Hero 启动图标

薄荷色圆底、深青色房屋轮廓和两颗四角星由 [HouseHeroIcon.java](../tools/HouseHeroIcon.java) 直接绘制，来自大厅品牌标志的简化设计。静态图标使用平滑边缘，空间前景使用二值透明度。两张 SDF 由 PICO Spatial Plugin 6.2.3 生成。重绘时可使用 JDK 21 和插件的 lib 目录执行工具文件开头的命令。常规打包直接读取仓库中的 PNG。

[空间图标规范](https://developer-cn.picoxr.com/document/spatial-design/app-icon/) · [PICO 图标配置工具](https://developer-cn.picoxr.com/document/spatial-toolkit/manage-app-icon/)
