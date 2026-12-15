# TNTBedrock

Minecraft Java Edition **26.3** / **Fabric** 客户端辅助模组，用于**原版 TNT bug 破基岩**（headless piston + TNT）的卡点操作。

> 与 [SkyNeonMC/BedrockMiner](https://github.com/SkyNeonMC/BedrockMiner) 是两个不同的项目。那个是活塞+拉杆的全自动方案；本项目只做 TNT 破基岩的**时机辅助**，不搭建结构、不自动清理，模组 ID、包名、按键、配置、UI 全部独立（`tntbedrock` / `com.tntbedrock`）。

## 原理

原版里 TNT 爆炸能摧毁基岩的爆炸抗性判定，配合活塞在爆炸同 tick 被激活时，可以把基岩「顶掉」。手工操作窗口极小（同 tick），所以本模组做的事是：

1. 扫描范围内已点燃的 TNT，读出引信剩余 tick；
2. 引信进入阈值窗口时在动作栏提示 `现在放活塞！`；
3. 开启自动放置后，在窗口内每 tick 对你准星指向的方块调用若干次右键（手持活塞/粘性活塞），替你抢那一 tick。

模组不修改任何方块、不掉落物品、不改战利品表、不发包给服务器之外的东西——只调用正常的右键操作，属于客户端辅助。

## 功能

- **引信 HUD**：动作栏实时显示最近 TNT 的引信 tick / 秒、10 段进度条、状态、累计卡点次数、准星指向的基岩坐标。
- **卡点自动放置**：窗口内自动右键，可调每 tick 点击次数（网络延迟补偿）。
- **游戏内 UI**（`J`）：自动放置开关、HUD 开关、引信阈值（1–20t）、每 tick 点击（1–10）、扫描半径（3–32），底部实时显示附近 TNT 与最近引信；界面打开时世界不暂停。
- **模组列表配置入口**：装了 [Mod Menu](https://modrinth.com/mod/modmenu) 后，在「Mods」列表里本模组右侧有齿轮按钮，点开就是同一个设置界面。
- **界面内改键**：设置界面底部三个快捷键按钮，点一下再按新键即改；ESC 取消，改完立刻写进 `options.txt`，和原版按键设置互通。
- **配置持久化**：`config/tntbedrock.json`。

## 按键

| 按键 | 作用 |
| --- | --- |
| `G` | 开关自动放置 |
| `H` | 开关 HUD |
| `J` | 打开设置界面 |

改键两种方式，随便用哪种：设置界面（`J` 或 Mod Menu 齿轮）底部三个按钮直接按新键；或原版「选项 → 控制 → 按键绑定 → TNT 破基岩」。两处改的是同一份 `options.txt`，不会各改各的。

## 安装

1. 装 Fabric Loader ≥ 0.20.1（Minecraft 26.3）；
2. 把 [Fabric API](https://modrinth.com/mod/fabric-api) 和本模组 jar 一起丢进 `mods/`；想要模组列表里的配置入口，再装一个 [Mod Menu](https://modrinth.com/mod/modmenu) 21.0.3+（不装也能用，`J` 一样进设置）；
3. 需要 Java 25。

## 构建

```bash
./gradlew build
```

产物在 `build/libs/tntbedrock-1.0.0.jar`。JDK 25、Gradle 9.8.2。

## 用法要点

- 结构自己搭：黑曜石底 + 上方实心块 + 拉杆，目标基岩正上方放朝上的活塞，两个 TNT，活板门爬行位。
- 拉杆点燃后盯 HUD，等 `现在放活塞！`；开自动放置则只需手持活塞对准要顶的方块。
- 网络有延迟就调高「每 tick 点击」，本地单人一般 1–3 即可。

## License

MIT
