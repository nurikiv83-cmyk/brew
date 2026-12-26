# AutoBrewer — Minecraft 1.21.11 (Fabric Client Mod)

Ushbu mod **Brewing Stand** ichida quyidagi siklni avtomatik ravishda, **Water Bottle** lar tugaguncha bajaradi:
1. Inventorydan **Water Bottle** olib, bo'sh shisha slotlariga (bir vaqtning o'zida 3 tagacha) joylaydi.
2. Yoqilg'i (Fuel) tugasa, inventorydan **Blaze Powder** soladi.
3. **Nether Wart** qo'yib → **Awkward Potion** pishiradi.
4. **Blaze Powder** qo'yib → **Strength (3:00)** pishiradi.
5. **Redstone Dust** qo'yib → **Strength (8:00)** pishiradi.
6. Tayyor potionlarni avtomatik inventoryga chiqaradi va yana qaytadan boshlaydi.

## Tayyor `.jar` qilib olish (2 usul)

### 1-usul: GitHub Actions (kompyuterga Gradle o'rnatmasdan, eng oson)
1. Yangi GitHub repo yarating va ushbu arxiv ichidagi barcha fayllarni (shu jumladan `.github/workflows/build.yml` ni) yuklang.
2. Repo → **Actions** bo'limiga kiring → **Build AutoBrewer** ishga tushadi.
3. Tugagandan keyin **Artifacts** qismidan `autobrewer-1.21.11-jar` ni yuklab oling.

### 2-usul: Lokal build (Java 21 + Gradle)
```bash
gradle build
```
Tayyor `.jar` fayl `build/libs/autobrewer-1.21.11-1.0.0.jar` ichida paydo bo'ladi.

## Ishlatish
1. `.jar` faylni va **Fabric API (`0.141.6+1.21.11`)** ni `.minecraft/mods/` papkasiga tashlang.
2. Inventoryga: **Water Bottle** lar, **Nether Wart**, **Blaze Powder**, **Redstone Dust** oling.
3. Brewing Standni oching va o'ng tomondagi **`AutoBrew: OFF`** tugmasini bosing — u **`AutoBrew: ON`** bo'lib, hammasini o'zi qiladi!
4. Water Bottle, ingredient tugasa yoki Brewing Standni yopsangiz avtomatik to'xtaydi va chatda xabar beradi.
