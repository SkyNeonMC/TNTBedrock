# TNTBedrock

Minecraft Java Edition **26.3** / **Fabric** 客户端辅助模组，用于**原版 TNT bug 破基岩**：一键把机位搭完，并在引信窗口内自动补活塞。

> 与 [SkyNeonMC/BedrockMiner](https://github.com/SkyNeonMC/BedrockMiner) 是两个不同项目。那个是活塞+拉杆方案；本项目做 TNT 破基岩的搭建与卡点辅助，模组 ID、包名、按键、配置、UI 全部独立（`tntbedrock` / `com.tntbedrock`）。

## 原理

TNT 爆炸的破坏判定与活塞动作落在同一 tick 时，可以把基岩顶掉。手搓窗口只有 1 tick，所以本模组负责：

1. 扫描附近已点燃的 TNT，读出引信剩余 tick；
2. 进入阈值窗口时动作栏提示 `现在放活塞！`；
3. 开自动放置后，在窗口内对准基岩侧面连续右键（手持活塞），替你抢 tick。

不修改方块、不改战利品、不发自定义包，全部走正常放置与正常移动，服务器端看到的就是一个手速很快的玩家。

## 功能

- **一键自动搭建**：准星对基岩按一次「自动搭建」键，自动摆完黑曜石 + 垫块 + 活塞 + 两个 TNT + 活板门 + 拉杆。够不着自己走过去，脚下卡住自己跳，放完自己校验方块状态；身体压住目标位会自己让开。
- **引信 HUD**：动作栏显示最近 TNT 的引信 tick、进度条、累计卡点次数、准星基岩坐标。
- **卡点自动放置**：窗口内自动右键，每 tick 点击次数可调（延迟补偿）；搭完自动把准星压到黑曜石侧面。
- **游戏内设置界面**（`J`）：所有开关 + 三个滑条 + 四个快捷键按钮（点一下再按新键即改），打开时世界不暂停。
- **Mod Menu 入口**：装 Mod Menu 后模组列表右侧齿轮进同一个界面。
- **聊天命令**：`/tb` 面板，`/tb build` 搭建，`/tb place` 开关自动放置。

## 按键

| 默认键 | 作用 |
| --- | --- |
| `↑` 上方向键 | 开关自动放置 |
| `↓` 下方向键 | 一键自动搭建（准星瞄基岩） |
| `I` | 开关 HUD |
| `J` | 打开设置界面 |

设置界面底部四个按钮可直接改键，改完写进 `options.txt`，与原版「控制」里的按键绑定互通。

## 安装

Fabric Loader ≥ 0.20.1 + [Fabric API](https://modrinth.com/mod/fabric-api)，Java 25。装 [Mod Menu](https://modrinth.com/mod/modmenu) 21.0.3+ 才有模组列表里的配置按钮（不装也能用 `J`）。

## 构建

```bash
./gradlew build
```

产物 `build/libs/tntbedrock-1.3.2.jar`。JDK 25 / Gradle 9.8.2 / Loom 1.19.7。

26.3 起游戏不再混淆，Fabric 也不再提供 yarn 映射，因此本项目直接对 Mojang 官方名编译，`build.gradle` 中没有 `mappings`。

## 版本

- **1.3.3**：走位改为直接给速度/跳跃初速（26.3 会每帧用真实键盘状态覆盖 `KeyMapping.isDown`，模拟按键无效）；放置改用自算 `BlockHitResult` 直接 `useItemOn`，不再靠回读准星判定，消除静默重试；站位排除玩家脚下格与机位方块，解决「人站在活塞格里 → 原版拒绝放置 → 让位逻辑原地打转」。
- **1.3.2**：改按键派发方案 —— 26.3 下 `KeyMapping.consumeClick()` / `isKeyDown()` 均收不到按键，改为 Mixin 注入 `KeyboardHandler#keyPress`，用 `KeyMapping.matches(KeyEvent)` 自行比对（同 tick 派发，不依赖轮询）；修设置界面 `Can only blur once per frame` 崩溃；HUD 默认键改 `I`（避开 MiniHUD/Xaero）；放置前校验玩家碰撞箱；清掉调试代码。
- 1.3.0：加入自动搭建与设置界面改键。
- 1.2.x：Mod Menu 配置入口、自动瞄准。

## License

MIT
