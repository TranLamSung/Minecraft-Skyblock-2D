# BÁO CÁO QUÉT TOÀN BỘ GAME SKYBLOCK 2D (`SKYBLOCK_AUDIT.md`)

> Quét trực tiếp từ mã nguồn `app/src/main/java/com/example/skyblock2d/` sau khi đã xóa toàn bộ gói nhà máy (`com.example.factory`).

---

## 1. Trạng thái phiên bản hiện tại (Sau khi tinh gọn)

- **Màn hình chính:** `Skyblock2DScreen` (`MainActivity.kt` khởi chạy trực tiếp).
- **Bản đồ khởi đầu (`resetWorld`):** Đảo **3×3** ô `GRASS` (`x = 0..2, y = 0..2`) với **1 Cây sồi (`OAK_TREE`) ở chính giữa `(1, 1)`**.
  - Không còn rương khởi đầu, không còn Đảo Cát, không còn Đảo Quặng, không còn quái khởi đầu.
  - Người chơi spawn tại `(1, 2)`, hướng nhìn `UP` (về phía cây).
  - File lưu mới: `skyblock2d_3x3_save.json` (tách khỏi save cũ).
- **Giao diện (HUD) trên màn hình:**
  - **Giữ lại:** Thế giới đảo 2D (`SkyblockCanvas`), **Joystick di chuyển** (góc dưới phải), **2 nút tròn Đập & Đặt đồ** (góc dưới trái), **Khung vật phẩm 9 ô (`MinecraftHotbar`)** (giữa dưới).
  - **Đã ẩn:** Bảng tim/đói/XP/xu/cấp độ/tọa độ/gợi ý, thanh XP, nút Cài đặt, nút Chế tạo/Mod, nút Túi đồ.
- **Đồ khởi đầu trong túi:** `Ván gỗ sồi x2`, `Mầm cây x1`, `Táo x2`.
- **Thanh 9 ô Hotbar mặc định:** `Tay không`, `Gỗ sồi`, `Ván gỗ sồi`, `Đá cuội`, `Đất cỏ`, `Xô nước`, `Xô dung nham`, `Đuốc`, `Mầm cây`.
- **Các file code cũ còn tồn tại nhưng không gọi từ HUD:**
  - `SkyblockModals.kt` (GUI Bàn chế tạo/Lò nung/Mod vẫn mở được nếu người chơi tự đặt Bàn chế tạo/Lò nung/Rương rồi bấm Đặt đồ).
  - `CoreLoopData.kt`, `CoreLoopCodexModal.kt`, `app/src/main/assets/core_loop_items.json` (dữ liệu tham khảo Core Loop Minecraft Java).
  - Thư mục `app/src/main/java/com/example/game/` (code 3D cũ — chỉ đang dùng `VirtualJoystick` và `SoundEngine`).

---

## 2. Danh sách Khối / Ô đất (`TileType` — 14 loại)

| ID | Tên hiển thị | Cứng (`isSolid`) | Ghi chú cơ chế |
|---|---|---|---|
| `void` | Vực thẳm | Không | Không đi được, có thể đặt block cầu |
| `grass` | Cỏ | Có | Đập rớt Đất (+35% Hạt giống), cuốc được thành Đất ruộng |
| `dirt` | Đất | Có | Đập rớt Đất, trồng mầm cây được |
| `farmland` | Đất ruộng | Có | Cuốc từ Cỏ/Đất, trồng được Lúa mì |
| `cobblestone` | Đá cuội | Có | Đập rớt Đá cuội (tái tạo nếu giữa Nước & Dung nham) |
| `stone` | Đá | Có | Đập rớt Đá cuội |
| `wood_bridge` | Ván gỗ | Có | Lát cầu, đập thu hồi Ván gỗ |
| `cobble_slab` | Đá phiến | Có | Lát cầu, đập thu hồi Đá phiến |
| `sand` | Cát | Có | Đập rớt Cát |
| `glass` | Kính | Có | Đập vỡ không rớt đồ |
| `ice` | Khối băng | Có | Đập tan thành `water` |
| `water` | Nước | Không | Múc được bằng Xô sắt |
| `lava` | Dung nham | Không | Múc được bằng Xô sắt |
| `bedrock` | Đá nền | Có | Không thể phá |

---

## 3. Danh sách Công trình (`StructureType` — 16 loại)

| ID | Tên | HP gốc | Cản đường | Mod tự động | Ghi chú |
|---|---|---:|---|---|---|
| `chest` | Rương | 10 | Có | Không | Lưu trữ đồ khi người chơi đặt |
| `oak_tree` | Cây sồi | 4 | Có | Không | Rớt 3 Gỗ, 85% 1 Mầm, 50% 1 Táo, +10 XP, +4 Xu |
| `sapling` | Mầm cây | 1 | Không | Không | Tự lớn thành Cây sồi sau **14s** (hoặc tức thì với Bột xương) |
| `wheat_crop` | Lúa mì | 1 | Không | Không | Chín sau **15s** ban ngày (ban đêm tốc độ x0.45) |
| `cactus` | Xương rồng | 3 | Có | Không | Rớt 1 Mầm + 1 Hạt giống, +8 XP, +5 Xu |
| `crafting_table` | Bàn chế tạo | 6 | Có | Không | Chạm Đặt đồ mở GUI chế tạo 3×3 |
| `furnace` | Lò nung | 8 | Có | Không | Chạm Đặt đồ mở GUI nung |
| `torch` | Đuốc | 1 | Không | Không | Trang trí / chiếu sáng |
| `coal_ore` | Quặng than | 6 | Có | Không | Rớt 2 Than, +14 XP, +8 Xu |
| `iron_ore` | Quặng sắt | 8 | Có | Không | Cần **Cúp đá+**, rớt 1 Quặng sắt, +22 XP, +14 Xu |
| `diamond_ore` | Quặng kim cương | 12 | Có | Không | Cần **Cúp sắt+**, rớt 1 Kim cương, +45 XP, +35 Xu |
| `mod_cobble_gen` | Máy đá cuội | 12 | Có | Có | Chu kỳ gốc 5.0s (giảm 14%/cấp, tối thiểu 2.2s) |
| `mod_tree_farm` | Vườn cây Mod | 12 | Có | Có | Chu kỳ gốc 6.5s |
| `mod_smelter` | Lò luyện kim | 14 | Có | Có | Chu kỳ gốc 8.5s |
| `mod_mob_spawner` | Đài triệu hồi Mob | 16 | Có | Có | Chu kỳ gốc 10.5s (sinh quái quanh máy, tối đa 6 quái) |
| `mod_beacon` | Tháp Ánh Sáng | 18 | Có | Có | Chu kỳ gốc 6.0s, hồi HP & tăng XP toàn đảo |

---

## 4. Danh sách Vật phẩm & Chỉ số (`ItemType` — 48 mục)

### 4.1. Gỗ, Nông sản & Quái rơi
| ID | Tên | Hồi Đói | Hồi Máu | Đặt được |
|---|---|---:|---:|---|
| `oak_log` | Gỗ sồi | 0 | 0 | — |
| `oak_planks` | Ván gỗ sồi | 0 | 0 | `wood_bridge` |
| `stick` | Que gỗ | 0 | 0 | — |
| `sapling` | Mầm cây | 0 | 0 | `sapling` |
| `seeds` | Hạt giống | 0 | 0 | `wheat_crop` |
| `apple` | Táo | 4 | 3 | — |
| `wheat` | Lúa mì | 0 | 0 | — |
| `bread` | Bánh mì | 6 | 4 | — |
| `rotten_flesh` | Thịt thối | 3 | 0 | — |
| `bone` | Xương | 0 | 0 | — |
| `bone_meal` | Bột xương | 0 | 0 | Thúc lớn cây/lúa |
| `slime_ball` | Quả cầu Slime | 0 | 0 | — |

### 4.2. Khối, Xô, Tiện ích & Khoáng sản
- **Khối đặt:** `dirt` (Đất), `grass_block` (Đất cỏ), `cobblestone` (Đá cuội), `stone` (Đá), `cobble_slab` (Đá phiến), `sand_block` (Cát), `glass` (Kính), `ice` (Khối băng).
- **Xô:** `bucket` (Xô sắt rỗng), `water_bucket` (đổ `water`), `lava_bucket` (đổ `lava`).
- **Tiện ích:** `torch` (Đuốc), `crafting_table` (Bàn chế tạo), `furnace` (Lò nung), `chest_item` (Rương).
- **Khoáng sản:** `coal` (Than), `iron_ore_item` (Quặng sắt), `iron_ingot` (Thỏi sắt), `diamond` (Kim cương).

### 4.3. Công cụ & Vũ khí (Không có độ bền — dùng vĩnh viễn)
| ID | Tên | Sát thương (`damage`) | Lực đào (`minePower`) | Ghi chú hiệu quả |
|---|---|---:|---:|---|
| `hand` | Tay không | 1 | 1 | Mặc định |
| `wood_pickaxe` | Cúp gỗ | 2 | 2 | Đá/Quặng/Lò: `minePower + 2` |
| `stone_pickaxe` | Cúp đá | 2 | 3 | Đào được Quặng sắt (Tier 2) |
| `iron_pickaxe` | Cúp sắt | 3 | 4 | Đào được Kim cương (Tier 3) |
| `diamond_pickaxe` | Cúp kim cương | 4 | 6 | Đào nhanh nhất (Tier 4) |
| `wood_axe` | Rìu gỗ | 3 | 2 | Gỗ/Cây/Rương/Bàn: `+2` lực đào |
| `stone_axe` | Rìu đá | 4 | 3 | Gỗ/Cây/Rương/Bàn: `+2` lực đào |
| `iron_axe` | Rìu sắt | 5 | 4 | Gỗ/Cây/Rương/Bàn: `+2` lực đào |
| `wood_shovel` | Xẻng gỗ | 1 | 2 | Cỏ/Đất/Cát: `+2` lực đào |
| `stone_shovel` | Xẻng đá | 2 | 3 | Cỏ/Đất/Cát: `+2` lực đào |
| `wood_hoe` | Cuốc gỗ | 1 | 1 | Cuốc Cỏ/Đất → Đất ruộng |
| `stone_hoe` | Cuốc đá | 1 | 1 | Cuốc Cỏ/Đất → Đất ruộng |
| `wood_sword` | Kiếm gỗ | 4 | 1 | +`(level-1)/2` sát thương nhân vật |
| `stone_sword` | Kiếm đá | 5 | 1 | +`(level-1)/2` sát thương nhân vật |
| `iron_sword` | Kiếm sắt | 6 | 2 | +`(level-1)/2` sát thương nhân vật |
| `diamond_sword` | Kiếm kim cương | 8 | 2 | +`(level-1)/2` sát thương nhân vật |

### 4.4. Vật phẩm Công trình Mod
- `mod_cobble_gen`, `mod_tree_farm`, `mod_smelter`, `mod_mob_spawner`, `mod_beacon`.

---

## 5. Công thức Chế tạo & Nung (`SkyblockData.recipes` — 36 công thức)

- **Cơ bản (11):** Ván gỗ sồi (1 Gỗ → 4), Que gỗ (2 Ván → 4), Bàn chế tạo (4 Ván), Rương (8 Ván), Lò nung (8 Đá cuội), Đá phiến (3 Đá cuội → 6), Đuốc (1 Than + 1 Que → 4), Xô sắt (3 Thỏi sắt), Bánh mì (3 Lúa mì), Đất cỏ (1 Mầm + 1 Đất → 2), Bột xương (1 Xương → 3).
- **Cúp (4):** Gỗ, Đá, Sắt, Kim cương (`3 nguyên liệu + 2 Que`).
- **Rìu (3):** Gỗ, Đá, Sắt (`3 nguyên liệu + 2 Que`).
- **Xẻng & Cuốc (4):** Xẻng gỗ/đá (`1 + 2 Que`), Cuốc gỗ/đá (`2 + 2 Que`).
- **Kiếm (4):** Gỗ, Đá, Sắt, Kim cương (`2 nguyên liệu + 1 Que`).
- **Lò nung (4):** Quặng sắt + Than → 1 Thỏi sắt; 2 Đá cuội + Than → 2 Đá; 2 Cát + Than → 2 Kính; 1 Gỗ + 1 Ván → 2 Than.
- **Công trình Mod (5):** Máy đá cuội, Vườn cây Mod, Lò luyện kim (+20 Xu), Đài triệu hồi (+40 Xu), Tháp Ánh Sáng (+60 Xu).

---

## 6. Chỉ số Nhân vật, Quái vật & Thế giới

### 6.1. Nhân vật & Thế giới
- **Máu tối đa khởi đầu:** `20` (mỗi lần lên cấp: `+2 maxHp`, hồi đầy HP, `+20 * level` Xu).
- **Đói tối đa:** `20` (mỗi `16s` giảm `1` Đói; khi `hunger >= 16` tự hồi `1` HP).
- **XP lên cấp:** `40 + (level - 1) * 35`.
- **Tốc độ di chuyển Joystick:** `4.15 ô/giây` (ngưỡng deadzone `0.14`, bán kính va chạm `0.24`).
- **Chu kỳ Ngày/Đêm:** Tự chuyển mỗi `90s`.
- **Hệ số XP từ Tháp Ánh Sáng (`MOD_BEACON`):** Lv0 `x1.0`, Lv1 `x1.2`, Lv2 `x1.4`, Lv3 `x1.6`, Lv4 `x1.8`, Lv5 `x2.2`.
- **Tự động lưu:** Mỗi `12s` + khi `onPause` / `onDestroy` + sau khi chế tạo/nâng cấp/mở rương.

### 6.2. Quái vật (`MobKind` — 4 loại)
| Quái | HP gốc | Sát thương | XP | Xu | Đồ rơi |
|---|---:|---:|---:|---:|---|
| Slime | 8 | 1 | 16 | 10 | 1–2 Quả cầu Slime |
| Zombie | 14 | 2 | 26 | 18 | 1 Thịt thối (30% +1 Thỏi sắt) |
| Cốt binh (`SKELETON`) | 18 | 3 | 36 | 25 | 1–2 Xương (25% +1 Thỏi sắt) |
| Golem Đá (`GOLEM`) | 30 | 4 | 65 | 50 | 3 Thỏi sắt + 1 Kim cương |

- Quái ban đêm tự spawn mỗi `11s` nếu số quái `< 4`.
- AI quái: Tấn công mỗi `1.85s` khi đứng kề (`dist == 1`), đuổi theo Manhattan mỗi `1.45s` khi `dist in 2..6`.

---

## 7. Danh sách LỖI CHƠI, LỖ HỔNG LOGIC & THIẾU SÓT phát hiện được

1. **[Nghiêm trọng] Đào vô hạn Đá cuội / Đá / Cát (`Skyblock2DEngine.kt`):**
   - Trong `performMineOrAttack()`, nhánh `TileType.COBBLESTONE`, `TileType.STONE`, `TileType.SAND` chỉ cộng vật phẩm vào túi mà **không xóa ô thành `VOID`** (trừ trường hợp nằm giữa Nước và Dung nham). Đứng 1 chỗ có thể đào vô hạn tài nguyên.
2. **[Nghiêm trọng] Đào vô hạn Đất & Hạt giống khi đảo còn ≤ 5 ô (`Skyblock2DEngine.kt`):**
   - Nhánh `GRASS / DIRT / FARMLAND` luôn cộng `DIRT` (+35% `SEEDS`), nhưng chặn xóa ô nếu `cells.count { isSolid } <= 5`, dẫn đến farm đất và hạt giống vô hạn.
3. **[Nghiêm trọng] Người chơi bất tử (`Skyblock2DEngine.kt`):**
   - Khi bị quái đánh: `hp = (hp - m.kind.damage).coerceAtLeast(1)`. Máu không bao giờ về `0`, không có logic chết hay hồi sinh/rớt đồ.
4. **[Trung bình] Hết Đói (`hunger == 0`) không bị trừ máu:**
   - Bộ đếm đói chỉ giảm xuống `0` rồi dừng, không gây sát thương đói như Minecraft.
5. **[Trung bình] Với giao diện tối giản mới, người chơi KHÔNG thể mở túi đồ / chế tạo tay / cài đặt nếu chưa có Bàn chế tạo:**
   - Do đã bỏ nút Chế tạo, Túi đồ và Rương khởi đầu theo yêu cầu tinh gọn, khi chặt xong cây sồi chỉ có Gỗ sồi / Mầm cây / Táo trên thanh 9 ô — không mở được GUI chế tạo để làm Ván gỗ / Bàn chế tạo / Công cụ nếu không có nút Chế tạo hoặc crafting 2×2.
6. **[Trung bình] `MOD_MOB_SPAWNER` không có phần thu hoạch trong `harvestBuilding()`:**
   - Rơi vào `else -> {}` dù có giao diện công trình Mod.
7. **[Trung bình] Đổ Nước / Dung nham ghi đè trực tiếp lên ô đất/đá dưới chân công trình:**
   - Nhánh `placeTile == WATER/LAVA` không kiểm tra ô đích có phải `VOID` hay có `structure` đang đứng hay không (có thể làm cây sồi hoặc rương đứng trên dung nham).
8. **[Nhẹ] Lưu game (`saveGame` / `loadGame`) chưa lưu quái vật (`mobs`), `cobbleRegenTimers`, `genProgress`, `hungerTimer`, `dayCycleTimer`:**
   - Thoát app mở lại sẽ mất hết quái đang đánh và reset thanh tiến độ máy Mod.
9. **[Nhẹ] Thiếu kiểm tra Tier cúp cho Đá cuội / Đá / Quặng than:**
   - Chỉ `IRON_ORE` (Cúp đá) và `DIAMOND_ORE` (Cúp sắt) bị chặn; đào Đá cuội, Đá và Quặng than bằng tay không vẫn rớt đồ.
10. **[Nhẹ] Chế tạo chưa kiểm tra xếp hình lưới 3×3:**
    - `craft()` chỉ kiểm tra tổng số nguyên liệu trong `recipe.ingredients`, không đối chiếu `recipe.pattern`.
11. **[Nhẹ] Công cụ chưa có độ bền (Durability):**
    - Tất cả cúp/rìu/xẻng/cuốc/kiếm dùng mãi không hỏng.
12. **[Nhẹ] Thiếu bậc công cụ:**
    - Không có `Rìu kim cương`, `Xẻng sắt/kim cương`, `Cuốc sắt/kim cương`, và không có giáp/cung/khiên trong `ItemType` của game 2D (chỉ mới có trong file dữ liệu `core_loop_items.json`).
13. **[Nhẹ] Code thừa trong `Skyblock2DEngine.kt` (điều kiện `if` lồng nhau khi đào cỏ/đất) & `Models.kt`:**
    - Hai lớp điều kiện `cells.count { it.value.tile.isSolid } <= 4` và `> 5` bị trùng lặp.
14. **[Nhẹ] `Skyblock2DEngine.kt` vẫn giữ logic cũ về rương Đảo Cát (`pos.x > 2` trong `collectChestLoot()`) & `pingSandIsland()`** dù bản đồ hiện chỉ còn đảo 3×3.
15. **[Nhẹ] Âm thanh spam (`SoundEngine`):**
    - Nhấn nút Đập liên tục tạo nhiều `AudioTrack` chạy tuần tự trên 1 luồng nên có thể gây trễ âm nếu bấm quá nhanh.
16. **[Nhẹ] Thiếu đồng bộ giữa `assets/core_loop_items.json` và `ItemType` thật trong game:**
    - File JSON có cả Nether, The End, Piglin, Blaze, Ender Dragon nhưng engine 2D hiện tại chỉ có vòng lặp Overworld/đảo bay cơ bản.
