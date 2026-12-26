# 美术生成脚本

大多数物品、方块贴图和生物模型由这里的脚本生成。词条饰品、七罪饰品和首领血条直接使用资源目录中的 PNG，修改方式见下方说明。

需要 Windows PowerShell 5.1（自带 .NET 的 `System.Drawing` 与 C# 编译器）。在仓库根目录运行，例如：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File tools/art/capsule.ps1 -OutDir src/main/resources/assets/primordial/textures/item
```

| 脚本 | 生成内容 | 参数 |
| --- | --- | --- |
| `capsule.ps1` | 25 个护符（16px 斜卷轴，真理以上带动画与 `.mcmeta`） | `-OutDir <textures/item>`，`-Sheet <预览.png>` |
| `acc.ps1` | 32 个词条饰品的预览和导出 | `-OutDir <副本目录>`，`-Sheet <预览.png>`，`-Frame 0..7` |
| `recipes.ps1` | 炼金配方 / 配方碎片 / 神秘配方，各 4 个等级 | `-OutDir`，`-Sheet` |
| `fauna.ps1` | 四种生物的掉落物与萤雷灯、冥灯方块 | `-Assets <assets/primordial>`，`-Sheet` |
| `creatures.ps1` | 毕方、雷萤、鸣金雀、冥灯鱼的 GeckoLib 模型、动画和贴图 | `-Assets <assets/primordial>` |
| `textures.ps1` | 四象群系的方块贴图 | `-OutDir <textures/block>`，`-Sheet` |
| `bossbars.ps1` | 13 个首领血条的预览和导出 | `-OutDir <副本目录>`，`-Sheet <预览.png>` |
| `loot.ps1` | 主世界战利品箱新物品：旅人的旧护符、粗铁活力扣（卷轴）、替身草人、残缺的配方页、萤石耳坠、炼金学徒的包裹 | `-OutDir <textures/item>`，`-Sheet` |
| `charms.ps1` | 旧版（平面）护符，已被 `capsule.ps1` 取代，仅作参考 | `-OutDir`，`-Sheet` |

只给 `-Sheet` 时只出一张放大的预览图，不改资源文件。

词条饰品以 `src/main/resources/assets/primordial/textures/item/*_accessory.png` 为准。每张 16×128，按从上到下的顺序存放 8 帧，每帧 16×16，配套的 `.png.mcmeta` 设为 3 tick 一帧。直接编辑这些文件即可。用 `tools/art/acc.ps1 -Sheet preview.png -Frame 4` 可以放大查看第 5 帧，省略 `-Frame` 默认查看首帧。`-OutDir` 将贴图与动画配置复制到指定目录，指定原目录时跳过复制。旧版 `acc_designs.cs` 仅供其他绘图脚本编译时使用。

首领血条以 `src/main/resources/assets/primordial/textures/gui/bossbar/*.png` 为准。直接编辑 1024×256 的 PNG，逻辑尺寸为 256×64，每个逻辑像素占 4×4 像素。透明边框从 (0, 0) 开始，大小为 256×34。血槽位于 (37, 14)，大小为 182×6。客户端先取 (0, 44) 的空槽，再按血量裁取 (0, 36) 的彩色填充，最后叠加边框。底部存放辅助装饰。名称和机制数值由客户端用 Minecraft 字体绘制。

`tools/art/bossbars.ps1 -Sheet bars.png` 按约 70% 生命值合成预览。`-OutDir` 复制原图，指定原目录时跳过复制。旧稿 `bossbars.cs` 不再参与导出。

源文件：
- `charms.cs`：画布 `Cv`（16px 网格、填充、描边、渐变色板）。
- `charm_designs.cs`、`acc_designs.cs`、`recipe_designs.cs`、`fauna_items.cs`、`capsule_designs.cs`：同一个 `partial class Designs` 的各部分；驱动脚本把它们拼在一起编译。
- `creatures.cs`、`creature_designs.cs`：方块式生物模型与贴图展开。

`SinLords.java` 生成七位罪主的 17 份 GeckoLib 模型、7 份动画，以及原初之主的模型和动画；每个模型都带常规贴图、发光遮罩、雕像贴图及雕像遮罩。使用 JDK 17 在仓库根目录执行以下命令即可重新生成。末尾加上模型名就只生成那几个，不加则全部生成。

```powershell
java "-Dfile.encoding=UTF-8" tools/art/SinLords.java src/main/resources/assets/primordial primordial_lord
```

原初之主的设计在文件末尾的 `Primordial` 里。剑和左手的光球是它自己的骨骼（`sword`、`orb`），没有独立配件；第三阶段由 `client/SinBossClient.java` 隐藏 `halo`，改名时要一起改。

角色与配件共用绑定姿势坐标。修改手部或坐鞍位置时，请同时检查配件的握点、`client/LordAttachments.java` 中的挂点及休眠姿势。改动暴食枪尖或枪身轴线时，还需同步 `client/SinBossClient.java` 的投枪定位。

| 职介 | 角色 | 独立配件 | 挂点 |
| --- | --- | --- | --- |
| 剑士 | 懒惰 | `sloth_greatsword` | `weapon` |
| 弓兵 | 傲慢 | `pride_bow`、`pride_blades` | `weapon`、`halo` |
| 骑兵 | 贪婪 | `greed_lance`、`greed_mount` | `weapon`、`mount` |
| 狂战士 | 暴怒 | `wrath_claw_right`、`wrath_claw_left` | `right_hand`、`left_hand` |
| 暗杀者 | 嫉妒 | `envy_dagger` | `weapon`，复制的物品使用 `right_item` |
| 魔法师 | 色欲 | `lust_sceptre` | `weapon` |
| 枪兵 | 暴食 | `gluttony_lance` | `weapon` |

`SigilsAndCores.java` 生成七罪之印（16×16 静态）和四个维度核心（8 帧动画条与 mcmeta）：在仓库根目录运行 `java tools/art/SigilsAndCores.java src/main/resources/assets/primordial`；末尾再加一个 PNG 路径时只输出预览图，不改动贴图。

七件赦罪饰品和「七宗罪」以 `src/main/resources/assets/primordial/textures/item/` 下的 `*_absolution.png`、`seven_sins.png` 及对应的 `.png.mcmeta` 为准。每张 16×128，按从上到下的顺序存放 8 帧，每帧 16×16，每 3 tick 换帧。

在仓库根目录运行 `java tools/art/SinAbsolutions.java src/main/resources/assets/primordial preview.png` 可预览全部帧，每列一件饰品。去掉末尾的 `preview.png` 并将首个参数换成目标资源目录，即可将 8 张贴图和动画配置导出到该目录的 `textures/item` 下。指定原目录时跳过复制。

`BladeBlocks.java` 生成肃金刃原巨剑用的两种方块贴图（残锋旧铁、褪色鎏金，16×16 静态）：在仓库根目录运行 `java tools/art/BladeBlocks.java src/main/resources/assets/primordial/textures/block`。

`NbtRename.java` 是把结构 `.nbt` 文件中 `angel_charm` 改名为 `primordial` 的一次性工具：`java tools/art/NbtRename.java <目录或文件...>`（递归处理其中的 `.nbt`）。

`bond_book.pl` 从 `AffixBonds.java` 和语言文件生成图鉴里的“羁绊”篇（中英文）：在仓库根目录运行 `perl tools/art/bond_book.pl src/main src/main/resources`。改了羁绊或其文字后重新运行即可。
