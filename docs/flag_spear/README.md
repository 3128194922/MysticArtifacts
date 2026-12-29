# 旗枪物品渲染

当前运行资源使用 Minecraft 物品 JSON 和原版物品渲染器：

- `textures/item/flag_spear.png`：16×16 物品栏与手持图标。
- `textures/item/flag_spear_thrown.png`：32×32 投掷实体贴图，供原版物品图集使用。
- `models/item/flag_spear.json`：原版 handheld 模型入口；带 `mysticartifacts:thrown` 物品属性时切换到投掷贴图模型。
- `models/item/flag_spear_handheld.json`：原版 handheld 显示变换。
- `models/item/flag_spear_thrown.json`：原版 generated 贴图模型，由 `ThrownItemRenderer` 绘制。

`FlagSpearItem` 的投掷物品副本带 `FlagSpearThrown` 标记；客户端物品属性据此选择投掷贴图模型。旗枪攻击轨迹仍由独立的 trail renderer 绘制，不参与枪体模型渲染。

`FlagSpearModel.java`、64×64 UV 贴图及旧 Gecko/Blockbench 模型已从运行资源删除。`FlagSpearModel.bbmodel` 和旧预览仅保留为建模历史资料。
