# XMShops

Villager shopkeepers for **Paper 26.1.x**, by **MalekXMine**.

- **Admin shops**: unlimited stock, for server shops.
- **Player shops**: stock comes from a linked chest (or barrel). Payments go into the same chest.
- **Any mob as the shopkeeper**: villager, piglin, witch, fox and more. You choose which ones in `config.yml`.
- **Click editor**: set up to 40 trades, each with a second price if you want one. There are also buttons to rename, change mob, move and delete.
- **Shopkeepers can't be hurt, pushed, leashed, set on fire or converted**, and they never wander.
- **Shop chests are protected**: only the owner can open or break them, and hoppers can't pull from them. A player can only link a chest they placed themselves.
- **Works inside WorldGuard regions** that have `mob-spawning deny`.

## Commands

| Command | What it does |
|---|---|
| `/shop create player [mob]` | Look at your chest. Creates a shop where you're standing, stocked from that chest. |
| `/shop create admin [mob] [name]` | Creates an infinite-stock shop where you're standing. Needs `xmshops.admin`. |
| `/shop edit` | Edits the shop you're looking at. You can also sneak + right-click it. |
| `/shop remove` | Deletes the shop you're looking at. |
| `/shop list` (`/shop list all`) | Lists your shops (or every shop, for admins). |
| `/shop reload` | Reloads the config. |

Aliases: `/xmshop`, `/xmshops`, `/shopkeeper`

## Permissions

| Permission | Default | Lets you |
|---|---|---|
| `xmshops.player` | everyone | Create player shops |
| `xmshops.admin` | op | Create admin shops, edit or remove any shop, reload |
| `xmshops.bypass` | op | Open other players' shop chests, use any chest, skip the shop limit |

## Using the editor

There's one trade per column (8 per page):

- **Row 1** is the item the customer gets.
- **Row 2** is the price.
- **Row 3** is an optional second price.

To set a slot, pick up an item and click the slot. Your own item is **not** taken; the slot just copies it. On a filled slot:

- **Left-click** adds 1.
- **Right-click** takes 1 away.
- **Shift-click** clears the slot.

The editor saves when you close it.

## Building

The project builds with Gradle and **JDK 25** against `paper-api 26.1.2`.

- **On GitHub:** push this folder to a repo. The included workflow (`.github/workflows/build.yml`) builds it automatically. Download the jar from the run's **Artifacts**.
- **Locally:** run `gradle build` with Gradle 9.x and JDK 25. The jar ends up in `build/libs/`.
