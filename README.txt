本mod制作了一些难以在kubejs实现的玩具，本mod由AI编写。

物品补充：
- 量子密钥 `mysticartifacts:quantum_key` / 曼德尔砖 `mysticartifacts:mandel_brick`
  从 KubeJS 复刻迁回，旧 `rainbow:*` 存档 ID 由 `MissingMappingsHandler` 自动迁移。
- 小恶魔苏打 `mysticartifacts:fiendish_soda` / 重斧 `mysticartifacts:heavy_axe` /
  捕梦网 `mysticartifacts:dream_catcher`：从 CreatureFeature 移植并独立实现；
  捕梦网可搬运任意可破坏方块（含容器，保留 BlockState 与 BlockEntity NBT）。
  贴图需按 `Docs/MysticArtifacts-CreatureFeaturePort.md` 的提示词生成后放入对应路径。

参考MOD：
武士刀弹反弹幕
https://github.com/baguchi/EnchantWithMob-Forge/tree/1.20.1
开源协议：https://github.com/baguchi/EnchantWithMob-Forge/blob/1.20.1/LICENSE.md
武士刀格挡
https://github.com/jiGGO1/ClassicSwordBlocking/tree/1.20
开源协议：https://github.com/jiGGO1/ClassicSwordBlocking/blob/1.20/LICENSE.md
武士刀格挡粒子
https://github.com/AlexModGuy/RetroDamageIndicators
开源协议：https://www.curseforge.com/minecraft/mc-mods/retro-damage-indicators#license
长矛
https://github.com/Unknowneth/Backported-Spears/tree/1.20.1
https://github.com/Jerotes/JerotesWarehouse
开源协议：https://github.com/Jerotes/JerotesWarehouse?tab=GPL-3.0-1-ov-file
