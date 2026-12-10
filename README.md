# GoldShop Plugin (Paper 26.2)

Custom GUI shop plugin (45-slot GUI, up to 10 items) with automatic **1 Gold Block = 9 Gold Ingots** conversion and OP management commands.

## Default Items
- **Mace**: `441 Gold Ingots` (or `49 Gold Blocks`)
- **Totem of Undying**: `100 Gold Ingots` (or `11 Gold Blocks + 1 Gold Ingot`)

## Commands
- `/shop` — Open the Gold Shop GUI
- `/shop add <name> <price>` — (OP) Hold an item in hand to add it to the shop (max 10 items)
- `/shop setprice <name> <new_price>` — (OP) Edit an item's price
- `/shop remove <name>` — (OP) Remove an item from the shop

## Build
```bash
mvn -B package
```
