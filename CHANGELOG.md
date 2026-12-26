# TWR Bot 0.10.0

- Finite tunnel (length 1-128, width 1/3/5, height 2-4) and cuboid clear (max 32768 blocks) jobs, with queued and direct execution.
- Normal survival breaking, non-woodcutting single-block TreeChop mode, tool checks, cargo collection and automatic unload.
- Interactive vanilla inventory for nearby owned bots; 27 cargo slots and a restricted tool slot at bottom left. The bot pauses while its owner uses the inventory.
- Two-click confirmation to clear pending queue tasks; command requires explicit confirm.
- Fixed direct delivery to a named storage group. Menu protocol 7.

---

# TWR Bot 0.9.1

- Split worker creation into its own console tab. The Bots tab now contains only management controls.
- Creation shows name validation, duplicate-name and quota checks; server-confirmed bots are selected for management.

---

# TWR Bot 0.9.0

- Named storage groups, saved per owner and dimension in the world warehouse database.
- Direct delivery and haul destinations can select one registered storage container
  or a group; filters and simulated capacity are checked before delivery.
- Gathering automatically unloads to the configured default destination and
  returns to the original job without consuming another FIFO entry.
- If no destination can accept remaining cargo, the bot retains it, notifies the
  owner, and pauses the queue. Resume retries the interrupted service trip.
- The warehouse console supports group membership editing and default selection.
- Overflow ground drops are recovered on return when still available; an active
  service trip is not persisted across restarts.
- Menu protocol 6; server and client must use the same mod release.

---

# TWR Bot 0.1.0

冬季救援稳定版的独立客户端后勤 Bot。只控制当前 Minecraft 玩家；不需要 LLM、API key、外部服务器、Minescript、PlayerEngine 或另建 Minecraft 账号。

## 安装

目标环境（从本机实际文件核对）：

| 组件 | 版本 |
|---|---|
| Minecraft | 1.20.1 |
| Forge | 47.4.0 |
| FrostedHeart | 0.6.14（JAR manifest: 1.20.1-0.6.14） |
| Baritone | 1.10.5（现有 Baritone UI 内嵌 Standalone） |
| Java | 编译目标 Java 17 |

关闭游戏，复制 `dist/twrbot-0.1.0.jar` 到整合包的
`versions/The Winter Rescue/mods/` 目录。保留现有 FrostedHeart 和 Baritone UI。
初次测试请使用测试存档，先备份重要存档。当前未自动安装或启动游戏。

## 使用

1. 准备两个**不同的单箱或木桶**，并保证两者之间有正常可走的路。不要使用双箱。
2. 准备源箱物资，例如煤；玩家主背包及快捷栏不要预先存放待搬运的同种物品，至少留一个手或快捷栏可空出。
3. 看向源箱，输入 `/twrbot source`。或输入 `/twrbot source 100 64 200`（目标区块须已经加载）。
4. 看向目标箱，输入 `/twrbot target`，或使用同样的坐标格式。
5. 执行 `/twrbot haul minecraft:coal 3`。
6. Bot 会走到源箱，最多执行三次成功的源箱物品堆叠快速转移，再走到目标箱，尝试放下全部本次货物。成功搬运数由实际库存差计算；堆叠不等于固定 64 个物品。缺货、背包空间不足时允许部分搬运；目标箱装不下时，余货留在背包。

### 命令

| 命令 | 行为 |
|---|---|
| `/twrbot` 或 `/twrbot help` | 显示使用帮助 |
| `/twrbot source [x y z]` | 设置源仓库 |
| `/twrbot target [x y z]` | 设置目的仓库 |
| `/twrbot haul <namespace:item> <1-27>` | 单次运输指定物品；数量是最多成功装载堆叠次数 |
| `/twrbot status` | 当前状态、源和目标、已核对的装载和交付数量、体温及生命状态 |
| `/twrbot stop` | 停止当前任务 |
| F8 | 紧急停止（箱子界面中也可触发） |

运行时请不要自己操作库存、切换物品或另行下达 Baritone 命令。仓库位置仅在本次世界会话内保存，退出世界后清除，不会写入游戏存档。

## 保护策略

- 临时禁用 Baritone 破坏方块、放置方块、冲刺、跑酷、水桶降落和自动库存操作，并清空允许破坏的例外列表；停止后恢复原始设置（不写设置文件）。
- 检查实际方块 ID、视线与保守的互动距离；使用普通玩家交互、箱子快速移动，不直接修改服务器物品。
- 每次移物后等待 10 客户端 tick，核对玩家/箱子物品量变化是否相互抵消。此检查使用客户端同步库存，不能替代服务器端确认。
- FrostedHeart 0.6.14 使用以 37°C 为零点的核心温度偏移。低于等于 36°C 或高于等于 38°C，生命值不超过 8/20，饥饿或水分不超过 6/20，或体温数据/能力缺失时停止。以上是**游戏内保守默认阈值**，并非上游固定规则。
- 寻路超时、容器未打开、库存变化异常、切换世界、手动停止时取消任务；Bot 不会自动丢弃货物或瞬移，也不会自动重试。
- 中断发生在点击尚未核对时，已显示计数可能不包含这次操作；重新开始前检查背包。

## 编译和检查

从 TWRBot 目录运行：

```powershell
python build.py
```

不需要 Gradle 下载。本地脚本读取现有 Forge 的 production SRG JAR、FrostedHeart 及内嵌 Baritone，核验 Baritone SHA-256，以 JDK 17+ 编译 Java 17 字节码。只在本项目的 build/ 与 dist/ 写入文件。

代码：

- `ClientBot.java`：Forge 客户端事件、命令、搬运状态机、箱子和玩家交互。
- `BaritoneRuntime.java`：实际 Standalone 1.10.5 混淆签名适配、寻路和设置恢复；不替换现有 Baritone。
- `SafetyPolicy.java`：生存状态停止条件。
- `TransferCheck.java`：单次库存变动守恒检查。
- `PolicyTest.java`、`RuntimeShapeTest.java`：12 项纯逻辑检查及本机 JAR 运行时签名形状检查。

独立开发代码，没有复制上游实现，也不打包上游 JAR。此版本为私人原型，不主动授予公开再分发许可。

## 实机首次测试

尚未在 Minecraft 中启动本 Mod。建议先测试平坦、温暖的基地：源箱放 2 堆煤、目标为空箱，执行 `haul minecraft:coal 2`，确认玩家确实走过两个箱子、源箱减少、目标箱增加且未留下煤。随后分别测试 F8、目标满箱、源箱无货、低温暂停。若 Mod 加载失败，请保存客户端 latest.log 和 crash-report 供修正。

## 当前限制

- 只支持当前玩家、同一世界内的一趟运输，不生成独立 NPC。
- 只支持原版单箱、陷阱单箱和木桶。暂无发电机直接补煤、蒸汽/流体接口、机器 GUI、采矿、合成，也没有任务队列/循环/热路线规划。
- 体温保护仅停止任务，不自动取暖、补水、吃饭或返航。
- 温度读自同步的客户端 capability；网络延迟和首次同步会影响可见状态，不保证不受冻害。
- 依赖当前具体的混淆 Baritone 版本，更新整合包或 Baritone 后需重新校验。

# TWR Bot 0.2.0 — server entities and live warehouse registry

This version supersedes 0.1.0. Install **only** twrbot-0.2.0.jar, on both
client and server (one installation for a single-player integrated server).
The old /twrbot client mode is retained. The new /twrnpc commands run on the
server and never require a separate Minecraft client or Baritone per bot.

## New commands (ordinary players; owner UUID isolation)

- /twrnpc summon worker1 — persistent independent entity, spawned nearby
- /twrnpc list — owned bots, including unloaded ones, and current limit
- /twrnpc follow worker1
- /twrnpc stay worker1
- /twrnpc dismiss worker1 — requires empty cargo, frees quota
- /twrnpc warehouse set supply 100 65 200 *
- /twrnpc warehouse set fuel 105 65 200 minecraft:coal,minecraft:charcoal,#minecraft:logs
- /twrnpc warehouse list
- /twrnpc warehouse remove fuel
- /twrnpc haul worker1 supply fuel minecraft:coal 64
- /twrnpc deliver worker1 fuel — retry remaining cargo after changing rules
- /twrnpc recover worker1 — stop task and drop carried items near the bot
  (owner must be within four blocks)

A warehouse name is unique per player. Registration is in the caller's current
dimension and requires a loaded accessible vanilla single chest or barrel.
Rules are comma-separated allowlists of exact namespaced item IDs, item tags
prefixed with #, or * for anything. They restrict bot insertion, not manual
player insertion or bot extraction. Setting the same name immediately replaces
its coordinate and rules; removal is immediate. Tasks read the live registry
again before accessing a container, including after a mid-task rule change.
No manual server restart or reload needed. The NBT file is NOT an externally
editable hot-reload interface. All writes occur on the server thread.

## Persistence / limits

The world-wide SavedData file is WORLD/data/twrbot_database.dat (overworld data).
It holds UUID ownership, names, dimensions, positions and rules; all bots owned
by a player share that player's entries. Bot UUIDs count toward quota even when
their chunks unload. Bot entity NBT holds owner/name and a 9-slot cargo inventory.
SavedData changes are marked dirty and written at normal world save, not fsynced
at each command. Running tasks are deliberately not restored after restarting;
cargo is retained. Default maximum is four bots per player; edit
WORLD/serverconfig/twrbot-server.toml (maxBotsPerPlayer, 0–64).
Reducing the limit does not delete existing bots.

## Prototype scope

No player temperature/hunger/thirst controller on independent mobs. They use
vanilla mob health, gravity, collisions and ground pathfinding. They do not
force-load chunks, teleport between dimensions, mine obstacles, or automatically
select a source/destination. Tasks pause while owners are offline/in another
dimension; unavailable containers or a full/rejected destination stop the task.
Cargo that could not be delivered remains in the bot; death drops cargo.
Double chests, modded storage, permissions from third-party claim mods,
automatic scheduling and cross-owner sharing are not implemented. Vanilla
spawn protection is checked. The current renderer uses the vanilla villager
model as a placeholder.

## Verification

Offline compiled against the locally installed MC 1.20.1, Forge 47.4.0,
FrostedHeart 0.6.14 and the existing Baritone runtime. Policy/transfer,
runtime signature, live database replacement/removal, owner isolation and
NBT round-trip checks passed. No integrated or dedicated server runtime test
yet. No upstream or installed mod files modified.

# TWR Bot 0.3.0 — automatic sorting

Install only dist/twrbot-0.3.0.jar; it supersedes 0.1.0 and 0.2.0.
Keep the same Minecraft/Forge/FrostedHeart versions. Existing warehouse
data is compatible: records without an Input flag default to STORAGE.

Example (use actual chest coordinates in the current dimension):

    /twrnpc warehouse input inbox 100 65 200
    /twrnpc warehouse set fuel 105 65 200 minecraft:coal,minecraft:charcoal
    /twrnpc warehouse set wood 110 65 200 #minecraft:logs
    /twrnpc warehouse set overflow 115 65 200 *
    /twrnpc summon sorter
    /twrnpc sort sorter inbox
    /twrnpc list
    /twrnpc stay sorter

INPUT warehouses are sources, never automatic sorting targets. Set a
warehouse back to regular STORAGE using warehouse set. Existing manual
haul/deliver commands can still explicitly target INPUT warehouses.
Every player's bots use only that player's registry. Multiple bots can sort
at once, but there is no reservation system or global assignment of idle bots.

The sorter repeatedly approaches the input, looks at actual item stacks
(including NBT), simulates target insertion, and loads at most one stack
(64 or the target's simulated free capacity) per trip. It prioritizes exact
item IDs above matching item tags above wildcard storage, then distance
from the bot, then warehouse name. Full/unloaded/inaccessible containers are
excluded. The bot carries the goods to the target, revalidates its rules and
capacity at delivery, and returns to the input. If a target changes, fills,
disappears, or becomes inaccessible, the bot tries another eligible target.
A one-minute path timeout excludes that target for the rest of the task.
If all alternatives fail while carrying items, the bot stops and preserves
cargo. The user can use deliver or recover to clear cargo before restarting
sort. An input with unmatched items is left unchanged, and the bot stops
if no remaining items have any eligible destination. Assigning another
task stops sorting; active tasks are not restored after a world reload.

The server reads live warehouse records and accesses inventories on the
server thread. It checks capacity again immediately before actual transfer,
so concurrent bots do not depend on outdated capacity as authorization.
No force-loaded chunks, obstacle breaking, new client accounts, or LLM.

Tests: 12 prior policy/transfer checks, binary runtime signature checks,
database hot update and persistence including pre-0.3.0 input-role migration,
and nine pure deterministic routing assertions passed. This is not an
in-game test of movement, transfers, or concurrent bots.

# TWR Bot 0.4.0 — in-game logistics console

Install only dist/twrbot-0.4.0.jar, on both client and server. It is compatible
with the previous world database. The new network channel requires matching
0.4.0 clients and servers.

Press **Right Shift** in-game to open the original two-pane TWR logistics
console. The key can be changed under Options > Controls > Key Binds > TWR Bot.
Esc or the configured key closes the console. It does not pause the world.

Bots tab:
- Select a bot by name and see its current server-reported status and quota.
- Type a new bot name and press Summon.
- Follow, Stay, Recover (drops cargo near the bot), Dismiss (empty cargo only).
- Click From and To to cycle registered warehouses in the current dimension.
- Select an INPUT in From and press Sort for automatic classification.
- Press Deliver for existing cargo, or enter the item ID and count and press
  Haul for a manual transfer. The held item at opening fills the item ID.

Warehouses tab:
- Select a warehouse in the left list to edit it, or click New.
- Look at a chest/barrel before opening the menu to capture its position.
  Use Looked block to copy the captured coordinates; manually enter X/Y/Z
  if desired. The server validates a loaded single chest/barrel.
- Toggle Input / Storage. Enter comma-separated item IDs, #tags, or *.
  Held item appends the ID of the item held when opening the screen.
- Save updates the registry immediately; Remove deletes the selected record.
- Existing records in other dimensions are visible, but edit their
  coordinates/rules in the original dimension.
- The UI currently displays the first 256 warehouse records, sorted by name,
  with pagination; all existing commands remain available.

The client requests a fresh owner-scoped server snapshot every two seconds
and after each action. All actions use the same server-side validation as
the commands; the GUI cannot bypass the quota, ownership, inventories,
same-dimension checks or warehouse allowlist. No external network services.
Labels are localized in English, Simplified Chinese, and Traditional Chinese;
backend task states and some server feedback are still English. The UI is
original; no Wurst source, assets or interface copies are used. Very small
GUI resolutions give a prompt to reduce GUI scale.

Verification: offline compilation, existing policy/runtime/database/sorting
tests, and MenuNetworkTest snapshot round-trip / malformed-count check passed.
No actual game UI, live client/server network, or entity movement test yet.
No installed game mods or upstream files have been modified.

# TWR Bot 0.4.1 — summon hotfix

Real game log showed freshly summoned bots dying of suffocation at world
origin (0, 0, 0). The 0.4.0 summon implementation called SRG m_20334_(DDD),
which sets delta movement (velocity), not position. The fix uses
m_7678_(DDDFF), verified in the locally installed bytecode to set position,
rotation and bounding box. It tries six nearby loaded unobstructed positions,
checks the actual coordinates before registering, and logs the final
coordinates. Seven new regression checks verify both the mapping semantics
and the summon call site. Install only twrbot-0.4.1.jar after shutting down
the game. Existing warehouse data is unchanged; dead bots must be summoned
again. Actual in-game retest is still required.

# TWR Bot 0.5.0 — Recall, status and cargo preview

Install only dist/twrbot-0.5.0.jar, on both client and server (network protocol 2).
Includes the 0.4.1 spawn-position fix. Existing databases migrate automatically.

Open the menu with Right Shift; the first available bot is now selected
automatically when opening the Bots tab. Select a bot and click Status:
- Task, health / maximum health, dimension, current block coordinates.
- Last saved coordinates if its entity is not presently loaded.
- All nine cargo slots, showing item icon, exact item ID and quantity.
  This is a read-only preview of item ID/count, not a live container or
  complete item NBT/durability display. Unloaded cargo is shown as unavailable.
  The existing Recover button retrieves cargo by dropping it near the bot.

Click Recall (or /twrnpc recall NAME) to stop the bot's task and teleport
the existing entity to an unobstructed nearby location, preserving cargo.
Recall is currently same-dimension only. For an unloaded bot, the server
uses the last recorded chunk and a temporary ticket for up to 100 server
ticks (roughly five seconds at 20 TPS), with one pending recall per player.
The ticket is removed on completion, cancellation, timeout or server stop.
If the actual UUID cannot be found, no replacement entity is created.
Legacy records without a saved location may require loading the original
chunk before recall. Position is updated once per second and on chunk
unload. Warehouse data is unaffected. Snapshot refresh remains every two
seconds. Cross-dimension recall and direct inventory editing are not
implemented.

Tests: offline compile, database location persistence and legacy migration,
menu snapshot cargo codec, prior sorting/policy checks, and twelve
spawn/recall mapping regression checks passed. Live in-game recall,
temporary chunk loading and the new status screen have not yet been tested.

# TWR Bot 0.6.0 — gathering, work queue, selectors, kill

Install only dist/twrbot-0.6.0.jar on client and server (menu protocol 3).
Includes prior summon/recall fixes; old warehouse and bot data is compatible.

## Gathering
In the Bots tab choose a bot, then Gather. Choose Mine (a pickaxe) or
Wood (an axe), center coordinates, radius 1–8 blocks horizontally and a
fixed ±4-block vertical band, exact block ID or #block tag, and a limit
of 1–128 blocks. Looking at a block before opening the console can fill
the center coordinates. The defaults are coal ore for mining and
#minecraft:logs for wood. Hold a real tool and stand within four blocks of
the bot; Give tool transfers one tool from the player's hand into a
separate persistent work-tool slot. Take tool drops it near the bot.
The bot waits in WAIT_TOOL when a suitable tool is absent or insufficient.
It walks to matching accessible blocks, checks line of sight and reach,
waits according to hardness and tool speed, and invokes standard Forge
survival block breaking via a per-bot FakePlayer. Forge BlockBreakEvent is
called, normal drops and tool durability apply, and only newly created
nearby item entities are collected. Blocks with block entities or
incompatible tags are excluded. External claim mods may deny FakePlayer
breaks. No tunnels, climbing, complete tree felling, automatic replanting,
automatic tool replacement or advanced TWR-specific gathering yet.
Use an intentionally bounded area; the bot cannot distinguish placed
logs/ores from naturally generated ones. The task ends on limit, no
reachable matching blocks, or lack of a free cargo slot; cargo can be
sent to storage via a following queued Deliver task.

## Queue
Toggle Queue ON in the Bots tab to append Sort, Haul, Deliver or Gather
instead of replacing the current task. Task queue opens a paginated
list with Resume, Pause, Clear queue. Up to 16 pending work orders per bot.
FIFO; completion starts the next task. Task errors pause the queue,
preserving cargo and pending work. Queue pause stops dispatch of future
jobs, not the already-running job; Stay stops the current job and pauses
the queue. Recall likewise pauses and retains pending work. Pending jobs
persist in entity NBT but are paused on reload; current jobs are not
restored. No queueing of destructive kill/recall commands.

## Selectors and kill
Click ... or Tab in the item ID, warehouse rule or gather block field.
Search by registry ID or localized item name; the popover lists icons
and IDs, and Tab/Enter picks the highlighted result (arrow keys move it).
Tags are available for warehouse and block filters. Comma-separated
warehouse rules replace only the last token. Source/destination buttons
now open a searchable warehouse list with role and coordinates rather
than cycling. The original Looked block shortcut remains. Chat command
completion uses Brigadier for names, warehouse names, item/block IDs and
tags. No JEI dependency; uses the installed Forge registry.

Status page has Kill bot, requiring a second confirmation click; it
destroys the owned, currently loaded bot and releases its quota while
dropping cargo and its work tool. Dismiss now requires both cargo and
tool slots empty. No deletion of an unloaded entity via this button.

Commands:
  /twrnpc equip BOT
  /twrnpc unequip BOT
  /twrnpc gather BOT mine|wood X Y Z RADIUS BLOCK_ID_OR_TAG COUNT
  /twrnpc queue BOT add gather wood 100 65 200 5 #minecraft:logs 32
  /twrnpc queue BOT add deliver wood
  /twrnpc queue BOT list|resume|pause|clear
  /twrnpc kill BOT

Compilation, runtime mapping checks, database and snapshot codec tests,
FIFO/queue limits and prior policy/sorting tests passed. Verified the
installed survival destroy method calls ForgeHooks.onBlockBreakEvent.
Actual gathering, mod-specific drops/claim behavior, GUI and queue
execution still require in-game testing. No installed game files changed.

# TWR Bot 0.7.0 — player-global item groups

Install only dist/twrbot-0.7.0.jar on both client and server (menu protocol 4).
The world SavedData registry remains unchanged in structure. Global item
groups are separate, versioned JSON files stored under the running server's
Forge config directory: config/twrbot/item-groups/<player-uuid>.json.
In a single-player installation the config directory is shared by saves,
so the same player UUID can use the same groups in every world. Different
player UUIDs are isolated. Dedicated servers have their own group files;
groups are not cloud-synced and do not follow players to other installations.

To use: Right Shift > Warehouses > Item groups. Create a named group by
adding exact item IDs or #item tags from the searchable picker, or typing
a comma-separated list; save it. At most 64 groups per user, 128 members
and 1800 characters per group. Nested groups and wildcard members are not
supported. Warehouse rule picker includes @group references, for example:

  /twrnpc group set fuel minecraft:coal,minecraft:charcoal
  /twrnpc warehouse set fuel_box 100 65 200 @fuel

An @group is a live reference, not a copied list. Group and tag matches
have priority 2 (exact item priority 3, wildcard 1). Removing a group
makes references to it match nothing unless another rule matches. The
GUI requires two clicks to confirm global deletion. Corrupt files fail
closed and are not overwritten. Writes use a temporary file and atomic
replacement when supported. Existing warehouse rules still work.
Only warehouse classification filters currently support groups; exact
haul item IDs and block gathering filters are not group references.

Commands:
  /twrnpc group list
  /twrnpc group set NAME ITEM,#TAG,...
  /twrnpc group remove NAME

Also corrected menu view wiring discovered during review: Gather,
Task queue, Status, Recall and Kill buttons now reach their implemented
screens, and view-specific widgets/status updates no longer use the
wrong panel's controls.

Tests: global persistence across new store instances, separate UUIDs,
editing, deletion, malformed file protection, snapshot groups codec,
registry resolution call-site and all six menu view call-site checks
passed along with previous tests. Actual world switching and UI operation
still require in-game testing. No installed mods or worlds modified.
## 0.7.1 — Legacy bot cleanup

Use `/twrnpc purge NAME` to remove a bot owned by the requesting player,
even if its entity is unloaded or its database record has no location.
The status panel also offers a confirmed removal action. A persistent
UUID/owner tombstone prevents an old entity from reappearing when its
chunk loads. Loaded entities use the existing kill/cargo-drop behavior.
Other bots and warehouse records are unchanged. The database test covers
legacy records, ownership checks, quota release and tombstone persistence.
In-world testing is still required.

## 0.7.2 — Gather UI and area search

Gather fields have persistent labels for X/Y/Z, search radius, target block
count, and block ID/tag. Auto search (default) resolves the search center at
the bot's position when the task actually starts, including queued tasks.
Fixed center retains explicit coordinates; Looked block switches to it.
Radius 1–32 applies in all three dimensions (default 16), and count remains
1–128 blocks. The alias logs resolves to #minecraft:logs.

The server scans loaded blocks in incremental Chebyshev shells (at most
4096 positions per work tick), reuses candidate batches, and uses native
mob navigation to reachable stand positions with a line of sight. Existing
Forge survival break/permission/tool handling remains. It does not tunnel
through other blocks, place scaffolding, force-load chunks or use the
client's Baritone instance. Elevated/obstructed targets may be unreachable.

The last gather draft is saved locally per player UUID in
config/twrbot/gather/<UUID>.properties, including mode, separate mine/wood
filters, coordinate values, radius and count; it is shared across worlds.
Auto mode ignores remembered fixed coordinates. The screen saves on close,
submission, picker selection and periodic updates.

Example: /twrnpc gather jester wood ~ ~ ~ 16 #minecraft:logs 32

Nine automated test programs pass, including shell coverage/order, vertical
range, preference persistence, mode separation, user isolation and auto queue
syntax. Actual in-world navigation and screen rendering remain to be tested.
No installed game files changed.

## 0.8.0 — Whole-tree harvesting, larger searches and cargo

- Integrate the installed TreeChop 0.19.0 runtime. Detect trees, choose a low
  root, use the normal Forge break event with temporary per-bot chop settings,
  and repeat until the detected logs are gone. A TreeChop-canceled vanilla
  break is not automatically a failure. Collect new log/branch/leaf drops
  across the detected tree bounds. Overflow remains in the world.
- Search radius 1–512, default 16. Scan loaded chunk sections incrementally
  using palette filtering, not a billion-block cube. No force-loading of the
  whole search area. Original segmented navigation selects intermediate
  waypoints for distant targets; no Baritone code copied into MIT sources.
- 27 cargo slots, three rows in the status panel, 1728-item haul limit, and
  migration of old nine-slot NBT. Network protocol 5 requires matching mod
  versions on server and client.
- A small expiring moving chunk ticket per loaded bot, active while the owner
  is online, configurable with keepBotChunksLoaded. Known positions are
  temporarily loaded upon owner login. Ticket release occurs upon removal,
  logout, moving chunks, or expiry. Away from the owner in the same dimension,
  workers can continue tasks; offline/cross-dimension work is not implemented.

Automated compilation against the installed runtime passed, including all nine
test programs (512-radius bounds, 27-slot network snapshot and legacy cargo
NBT migration). TreeChop events, large-tree drops and unattended chunks still
require in-game integration testing.

## 0.8.1 — Gathering with existing cargo

- Gathering no longer requires an empty inventory. Free slots or partially filled stacks allow continued work. Normal Forge insertion merges compatible drops; if any drops cannot fit, the excess stays on the ground and gathering stops. Hauling and sorting retain their existing empty-cargo checks.
- Added tests for partial stack capacity and task-specific cargo guards.
