# Modrinth / CurseForge 商店页文案（直接复制使用）

---

## 1. Project Name（项目名称）

```text
CS2 Cases
```

---

## 2. Summary（一句话简介，粘贴到 Summary 栏）

```text
Authentic CS2 Case Opening in Minecraft 1.21.1 — smooth roulette, Wear/Float, StatTrak™ kill counters, survival drops & in-game visual editor.
```

---

## 3. Description（正文详情，直接全选复制粘贴到 Description 栏）

```markdown
# CS2 Cases — Authentic CS2 Case Opening for Minecraft 1.21.1

Bring the full **Counter-Strike 2 Case Opening** experience to Minecraft **1.21.1** (both **NeoForge** and **Fabric**), designed for singleplayer survival, private SMP servers, and large modpacks.

---

## ✨ Key Features

- **Ultra-High Modpack Compatibility**
  - **Zero Mixins** & **Zero third-party library dependencies** (NeoForge requires nothing extra; Fabric only requires Fabric API).
  - Built cleanly on native Minecraft 1.21.1 `DataComponent`s and `ItemStack.CODEC` — 100% preserves enchantments, custom names, potions, and modded item NBT/components (Create, TACZ, Epic Fight, etc.).
  - Crisp, blur-free GUI rendering designed to stay sharp alongside Sodium, Iris, and shader packs.
- **Authentic CS2 Opening Experience**
  - **7 Classic Rarity Tiers**: Consumer, Industrial, Mil-Spec, Restricted, Classified, Covert, and Exceedingly Rare Special (`★` Gold).
  - Smooth deceleration horizontal roulette with randomized sub-card offset, per-slot tick sounds, golden `★` mystery card reveal, and server-authoritative anti-cheat RNG with disconnect-safe reward delivery.
- **Wear / Float & Live StatTrak™ Kill Counters**
  - **5 Wear Grades** (Factory New → Battle-Scarred) with 8-decimal float values and color-coded wear progress bar.
  - **Live StatTrak™**: Tracks confirmed mob & player kills on any vanilla or modded weapon.
- **Full Survival Gameplay**
  - **Mob & Boss Drops**: Hostile mobs drop cases & keys, with greatly increased drop rates on vanilla and high-HP modded bosses (supports **Looting**).
  - **Structure & Dungeon Chest Loot**: Automatically injected into 13 vanilla treasure chest loot tables (Dungeons, Mineshafts, Pyramids, Strongholds, Bastions, End Cities, Ancient Cities, Mansions, etc.).
  - **Craftable Universal Case Key**: Craft with **3 Gold Ingots + 1 Diamond + 1 Iron Ingot** to unlock any universal-enabled case.
- **Fully Customizable Loot Pools & Drop Rates**
  - **In-Game Visual Editor (`/cs2cases editor`)**: OP-only GUI where you can click any vanilla or modded item in your inventory to add it to a case, adjust quantity ranges (`min`–`max`), exact weights (`%`), rarity, wear range, StatTrak™ chance, and mob drop chance — then save & sync to all players immediately.
  - **JSON Configs + Hot Reload**: Edit `config/cs2cases/cases/*.json` and `config/cs2cases/survival.json`, then run `/cs2cases reload` without restarting the server.

---

## 🛠️ Crafting Recipe (Universal Case Key)

```text
[   ] [ Gold Ingot ] [ Gold Ingot ]
[   ] [  Diamond   ] [ Gold Ingot ]
[ Iron Ingot ] [   ] [   ]
```

## 💻 Commands

| Command | Permission | Description |
| --- | --- | --- |
| `/cs2cases list` | Everyone | List all loaded cases |
| `/cs2cases editor [case_id]` | OP (Level 2) | Open the in-game visual case & loot pool editor |
| `/cs2cases give case <player> <case_id> [count]` | OP (Level 2) | Give weapon cases |
| `/cs2cases give key <player> <case_id\|key_id\|universal> [count]` | OP (Level 2) | Give a specific key or Universal Key |
| `/cs2cases open <case_id>` | OP (Level 2) | Free test-open a case |
| `/cs2cases reload` | OP (Level 2) | Hot-reload all case & survival JSON configs |

---

## 🇨🇳 中文简介

专为 **Minecraft 1.21.1（NeoForge & Fabric 双端）** 打造的 CS2 开箱模组，零 Mixin、极佳整合包兼容性，适用于单人生存与私人联机服务器：

- **还原 CS2 开箱**：7 级经典品质色条、高帧率减速转盘、金色 `★` 隐秘占位与爆金展示、服务端权威防作弊与防掉线吞物。
- **磨损值（Float）与 StatTrak™ 击杀计数**：5 级磨损档位、8 位小数磨损值与进度条；任意原版/模组武器均可附加实时击杀计数器。
- **生存模式完整可玩**：敌对生物与 Boss 概率掉落（支持抢夺附魔）、13 类原版遗迹/地牢宝箱战利品、支持工作台合成**通用武器箱钥匙**（3 金锭 + 1 钻石 + 1 铁锭），所有参数均可在 `config/cs2cases/survival.json` 中自由调整。
- **物品数量与概率完全自定义**：OP 输入 `/cs2cases editor` 打开游戏内可视化编辑器，直接把背包里的任意原版或模组物品加入奖池，自由设置数量区间、权重百分比与掉率，也支持外部 JSON 修改后 `/cs2cases reload` 热重载。
```

---

## 4. Modrinth 后台必填勾选参考

- **Project Type**：`Mod`
- **License**：`MIT`
- **Client side**：`Required`
- **Server side**：`Required`
- **Categories**：`Equipment`、`Utility`、`Game Mechanics`
- **Versions（分两次上传 2 个版本）**：
  1. `cs2cases-neoforge-1.21.1-1.1.0.jar` → Loader 选 `NeoForge`，Game version 选 `1.21.1`，前置留空
  2. `cs2cases-fabric-1.21.1-1.1.0.jar` → Loader 选 `Fabric`，Game version 选 `1.21.1`，前置添加 `Fabric API (Required)`
