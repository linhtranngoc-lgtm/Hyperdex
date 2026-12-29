# HyperDeX — Thiết kế ứng dụng Desktop Mode kiểu Samsung DeX cho Xiaomi 13 Ultra (HyperOS 3.0.4)

## 1. Mục tiêu & Lý do (Intent & Why)
Xây dựng ứng dụng Android thuần (**HyperDeX**) mang lại trải nghiệm làm việc dạng máy tính để bàn giống **Samsung DeX** trên **Xiaomi 13 Ultra (HyperOS 3.0.4, nền Android 16, chưa root)** khi kết nối ra màn hình ngoài qua cổng USB-C 3.2 (DisplayPort Alt Mode) cùng **bàn phím và chuột rời**.

Người dùng muốn biến điện thoại thành máy trạm làm việc gọn nhẹ cho **các ứng dụng văn phòng** (Word, Excel, Google Docs/Sheets, WPS, PDF, Quản lý tệp…), **duyệt web đa cửa sổ** và **theo dõi thông báo điện thoại ngay trên màn hình rời**, giữ nguyên hệ sinh thái app/file/bộ gõ sẵn có mà **không cần root máy**.

---

## 2. Hiện trạng đã xác minh trên thiết bị mục tiêu
Đã kiểm chứng trực tiếp trên **Mi 13 Ultra – HyperOS 3.0.4 (chưa root, đã unlock bootloader)**:
- **Phần cứng:** Cổng USB-C 3.2 hỗ trợ xuất hình trực tiếp DisplayPort Alt Mode độ trễ thấp.
- **Tùy chọn nhà phát triển (Quản lý cửa sổ):** Đã bật thành công 3 tùy chọn:
  1. *Buộc các hoạt động có thể thay đổi kích thước*
  2. *Bật tùy chọn không thay đổi kích thước trong nhiều cửa sổ*
  3. *Bật cửa sổ có thể đổi kích thước trên màn hình phụ*
- **Hành vi màn hình phụ thực tế:** Màn hình phụ **tách biệt hoàn toàn khỏi màn hình điện thoại** (không bị ép mirror) và là **màn hình trống hoàn toàn** (HyperOS 3.0.4 không vẽ đè thanh điều hướng hay taskbar hệ thống ở cạnh dưới).

---

## 3. Các hướng tiếp cận đã cân nhắc (Approaches)

| Hướng tiếp cận | Cách hoạt động | Ưu điểm | Đánh đổi |
|---|---|---|---|
| **Hướng 1: Hybrid Android Desktop Launcher + Overlay Taskbar (ĐÃ CHỌN)** | `DesktopActivity` (`SECONDARY_HOME`) hiển thị nền & lưới shortcut + **Overlay Taskbar / Start Menu / Notification Center** nổi trên màn hình phụ (`TYPE_APPLICATION_OVERLAY`), mở app Android dạng Freeform, tùy chọn Shizuku cho DPI | Giống Samsung DeX nhất; Taskbar luôn bấm được ngay cả khi mở Word/Chrome toàn màn hình; dùng chung toàn bộ app/file/bộ gõ/thông báo; không cần root | Cần cấp quyền *"Hiển thị trên ứng dụng khác"* (kèm quyền pop-up nền của HyperOS) và *"Truy cập thông báo"* |
| **Hướng 2: Linux Desktop qua Termux:X11** | Chạy XFCE + Firefox/LibreOffice bản PC trong Termux:X11 | Trình duyệt & Office bản PC đầy đủ, không phụ thuộc WindowManager của HyperOS | Tốn 2–4 GB bộ nhớ, cài đặt phức tạp, không chạy trực tiếp app Android & không đồng bộ trải nghiệm native |
| **Hướng 3: Workspace tự vẽ qua `Presentation API`** | App tự vẽ cửa sổ WebView nội bộ lên màn hình phụ | Chạy được cả khi ROM khóa Desktop Mode | Không mở được các ứng dụng Android cài ngoài (Word, Excel, Chrome native) ở dạng cửa sổ nổi |

**Lý do chọn Hướng 1 (nâng cấp kiến trúc Hybrid Overlay):** Kết quả kiểm tra thực tế xác nhận Mi 13 Ultra + HyperOS 3.0.4 tách được màn hình phụ trống hoàn toàn mà không cần root. Nâng cấp Taskbar/Start Menu/Thông báo sang lớp `TYPE_APPLICATION_OVERLAY` gắn riêng trên `DisplayContext` của màn hình ngoài khắc phục triệt để hạn chế Z-order của Android (tránh việc cửa sổ Chrome/Word che mất Taskbar hoặc bấm Taskbar làm ẩn mất cửa sổ đang làm việc).

---

## 4. Phạm vi (Goals, Non-Goals, Anti-Goals)

### Goals (Mục tiêu bắt buộc)
1. **Desktop độc lập & Taskbar luôn nổi trên màn hình ngoài:**
   - Thanh **Taskbar** luôn hiển thị ở cạnh dưới màn hình phụ, không bị các cửa sổ Word/Excel/Chrome che khuất.
   - Nền **Desktop** có hình nền tùy chỉnh và lưới shortcut tự động sắp xếp gọn gàng (tự gợi ý app Văn phòng & Web ở lần đầu chạy).
2. **Đa nhiệm tối ưu cho Văn phòng & Duyệt web:**
   - Mở mọi app Android ở chế độ cửa sổ tự do (**Freeform**) trên màn hình ngoài theo 4 bố cục đặt sẵn: *Cửa sổ chuẩn (giữa màn hình)*, *Nửa trái*, *Nửa phải*, *Phóng to*.
   - **Nút "Góc làm việc nhanh" (1-click Split Workspace):** Mở đồng thời 2 app đã chọn (mặc định: Trình duyệt bên trái + Ứng dụng văn phòng bên phải) vừa khít hai nửa màn hình.
3. **Trung tâm Thông báo (Notification Center) trên màn hình rời:**
   - Biểu tượng chuông trên Taskbar hiện **badge số thông báo chưa đọc**.
   - Bấm mở bảng thông báo (Zalo, Gmail, tin nhắn…) ở góc dưới phải: xem nội dung, bấm để mở thẳng ứng dụng tương ứng thành cửa sổ Freeform trên màn hình rời, xóa từng thông báo hoặc xóa tất cả.
4. **Tối ưu cho chuột & bàn phím rời:**
   - Hover highlight rõ ràng, **menu chuột phải** trên nền Desktop và trên từng icon ứng dụng.
   - Start Menu tự động focus vào ô **Tìm kiếm** (hỗ trợ tìm tiếng Việt không dấu), điều hướng bằng phím mũi tên + `Enter` mở + `Esc` đóng.
   - Các phím tắt nhanh khi Desktop/Start Menu đang focus (`Esc`, phím mũi tên, `Ctrl+1..9` mở app ghim trên Taskbar).
5. **Tùy chọn nâng cao không root qua Shizuku:**
   - Hoạt động đầy đủ ngay cả **khi không cài Shizuku**.
   - Khi có Shizuku (qua Gỡ lỗi không dây): mở thêm **tùy chỉnh DPI màn hình ngoài** (160 / 200 / 240 / 320 / Reset 1 chạm) và chế độ khởi chạy dự phòng `am start --display <id> --windowingMode 5` cho những app cứng đầu không nhận `ActivityOptions`.
6. **Companion Dashboard & Chế độ bảo vệ màn hình OLED trên điện thoại:**
   - Quản lý trạng thái màn hình ngoài, checklist cấp quyền riêng cho HyperOS 3.0.4, nút **1 chạm Bật/Tắt Desktop** (kèm **Quick Settings Tile** trên thanh thông báo).
   - **Chế độ màn hình đen OLED (Keep-Awake):** Giữ màn hình ngoài luôn hoạt động không bị tắt theo thời gian chờ khóa máy của điện thoại, đồng thời phủ đen hoàn toàn màn hình điện thoại để tiết kiệm pin và tránh lưu ảnh OLED.

### Non-Goals (Không làm trong phiên bản này)
- **Không làm Touchpad / bàn phím ảo trên màn hình điện thoại** (người dùng sử dụng chuột và bàn phím rời).
- **Không dùng Root / Magisk / LSPosed**.
- **Không thay thế Launcher màn hình chính của điện thoại** (`com.miui.home` giữ nguyên).
- **Không tự vẽ thanh tiêu đề cửa sổ (window chrome)** thay cho Android — việc kéo thả, đổi kích thước, đóng/phóng to từng cửa sổ do Freeform WindowManager của Android 16 / HyperOS 3.0.4 đảm nhiệm.

### Anti-Goals (Tuyệt đối tránh)
- Không khai báo `CATEGORY_HOME` trên Activity chính (tránh chiếm quyền màn hình chính điện thoại khi rút cáp).
- Không để Taskbar cướp tiêu điểm bàn phím (keyboard focus) khi người dùng đang gõ tài liệu trong Word/Google Docs/Chrome.
- Không để màn hình ngoài bị kẹt DPI lỗi (luôn có nút Reset DPI 1 chạm và tự khôi phục DPI mặc định khi rút cáp/dừng phiên).
- Không crash khi cắm hoặc rút cáp USB-C/HDMI đột ngột.

---

## 5. Phác thảo giao diện (UI Layout)

### A. Màn hình ngoài — `DesktopActivity` + Overlay Taskbar / Popups
```
+-------------------------------------------------------------------------+
| [Chrome]   [Word]                                                       |
| [Excel]    [Docs]                                                       |
| [Files]    [⚡Web+Doc]                                                  |
|                                                                         |
|              +-------------------------+      +-----------------------+ |
|              | Menu chuột phải icon    |      | Trung tâm thông báo   | |
|              | • Mở cửa sổ chuẩn       |      | [Gmail] Báo cáo Q4    | |
|              | • Mở nửa trái           |      | [Zalo]  Anh Minh: Ok  | |
|              | • Mở nửa phải           |      |       [Xóa tất cả]    | |
|              | • Phóng to              |      +-----------------------+ |
|              | ─────────────────────── |                                |
|              | • Ghim vào Taskbar      |                                |
|              | • Đưa ra Desktop        |                                |
|              | • Thông tin ứng dụng    |                                |
|              +-------------------------+                                |
+-------------------------------------------------------------------------+
| [⊞ Start] | [⚡Web+Doc] | [🌐][📄][📊][📁] | [🔊][📶][🔋85%][🔔3][20:07] |
+-------------------------------------------------------------------------+
```

- **Start Menu (trượt lên góc dưới trái):** Ô tìm kiếm tự động focus, 3 tab (*Văn phòng & Web*, *Tất cả*, *Gần đây*), lưới app hỗ trợ chuột phải và phím mũi tên.
- **Menu chuột phải nền Desktop:** *Mở Góc làm việc nhanh (Web + Văn phòng)*, *Đổi hình nền*, *Cài đặt hiển thị / DPI*, *Làm mới danh sách ứng dụng*.
- **Khay hệ thống tương tác (góc dưới phải):**
  - `🔊` **Âm lượng:** Popup thanh trượt âm lượng Media + nút tắt tiếng.
  - `📶 🔋` **Mạng & Pin:** Hiện trạng thái Wi-Fi/Bluetooth/Pin/Sạc; bấm để mở nhanh trang cài đặt Wi-Fi/Bluetooth trong cửa sổ nổi.
  - `🔔` **Thông báo:** Badge số lượng chưa đọc; bấm mở bảng Notification Center.
  - `20:07` **Đồng hồ:** Giờ + ngày; bấm hiện popup lịch tháng mini.

### B. Màn hình điện thoại — `MainActivity` (Companion Dashboard)
```
+-----------------------------------+
|  HyperDeX                 [🌙/☀]  |
+-----------------------------------+
|  ● Màn hình ngoài: Đã kết nối     |
|    1920x1080 @ 60Hz (ID: 2)       |
|  [   Bật / Dừng chế độ Desktop   ]|
|  [  Chế độ màn hình đen OLED 🌙  ]|
+-----------------------------------+
|  Checklist thiết lập HyperOS      |
|  ✓ Quyền hiển thị trên ứng dụng   |
|  ✓ Quyền cửa sổ pop-up nền (MIUI) |
|  ✓ Quyền truy cập thông báo       |
|  ℹ 3 tùy chọn nhà phát triển      |
+-----------------------------------+
|  Góc làm việc nhanh (Split)       |
|  Trái: Chrome   | Phải: Docs      |
+-----------------------------------+
|  Nâng cao (Shizuku - Không bắt buộc)|
|  Trạng thái: Chưa kết nối         |
|  DPI màn hình ngoài: [Mặc định ▼] |
|  [Đặt lại DPI mặc định]           |
+-----------------------------------+
```

---

## 6. Kiến trúc hệ thống & Ràng buộc kỹ thuật

### Môi trường & SDK
- **Runtime mục tiêu:** Xiaomi 13 Ultra, HyperOS 3.0.4 (Android 16), không root.
- **Môi trường build:** macOS, OpenJDK 21, Android SDK (`~/Library/Android/sdk`, `compileSdk = 35`, `targetSdk = 35`, `minSdk = 33`, `build-tools 35.0.0`).
- **Stack:** Kotlin + Jetpack Compose (Material 3) + Coroutines/StateFlow + Jetpack DataStore Preferences + Shizuku API (tùy chọn).

### 5 thành phần cốt lõi

```mermaid
flowchart LR
    PhoneUI["MainActivity (Điện thoại)<br/>Dashboard + OLED Keep-Awake"] --> Service["DesktopOverlayService<br/>(Foreground Service)"]
    Tile["HyperDexTileService<br/>(Quick Settings Tile)"] --> Service
    Notif["HyperDexNotificationListener<br/>(NotificationListenerService)"] --> Service
    DisplayMon["DisplayMonitor<br/>(DisplayManager)"] --> Service
    Service --> Overlay["External Display Overlays<br/>Taskbar / Start / Tray / Notifs"]
    Service --> DesktopAct["DesktopActivity<br/>(SECONDARY_HOME Backdrop + Grid)"]
    Overlay --> Launcher["WindowLauncher + BoundsCalc<br/>(ActivityOptions / Shizuku)"]
    DesktopAct --> Launcher
```

1. **`DesktopOverlayService` (Foreground Service):**
   - Dùng `foregroundServiceType="specialUse"` (khai báo hợp lệ trên Android 15 / `targetSdk = 35` kèm thông báo đang chạy có nút *Dừng Desktop*).
   - Lắng nghe `DisplayManager.DisplayListener`: khi có màn hình ngoài (`displayId != Display.DEFAULT_DISPLAY`, hỗ trợ cả HDMI thật lẫn *Simulate secondary displays*), tạo `DisplayContext` → `WindowContext(TYPE_APPLICATION_OVERLAY)` gắn trực tiếp lên màn hình ngoài.
   - Quản lý các cửa sổ Overlay Compose (kèm custom `LifecycleOwner` + `SavedStateRegistryOwner` + `ViewModelStoreOwner`):
     - **Taskbar window:** mặc định gắn `FLAG_NOT_FOCUSABLE` (không bao giờ cướp focus gõ phím của Word/Chrome), bám đáy màn hình ngoài (cao `56dp`, tự động cộng thêm bottom `WindowInsets` nếu có).
     - **Popup windows (Start Menu / Volume / Notification Center / Context Menu):** chỉ bật trạng thái focusable khi **Start Menu** mở để nhận gõ phím tìm kiếm, và trả lại `FLAG_NOT_FOCUSABLE` ngay khi đóng (`Esc` hoặc bấm ra ngoài).
   - Khi rút cáp / dừng dịch vụ: gỡ sạch mọi overlay trên màn hình phụ và tự gọi reset DPI nếu phiên có đổi DPI qua Shizuku.
2. **`DesktopActivity` (`SECONDARY_HOME`):**
   - Khai báo `CATEGORY_SECONDARY_HOME`, `launchMode="singleTask"`, `resizeableActivity="true"`, `excludeFromRecents="true"` (tuyệt đối không khai báo `CATEGORY_HOME`).
   - Hiển thị hình nền + lưới shortcut tự động sắp xếp + menu chuột phải nền desktop.
   - Có cơ chế khởi chạy chủ động lên `externalDisplayId` từ `DesktopOverlayService` / `MainActivity` (nếu Shizuku sẵn sàng có thể ép `windowingMode = 1` fullscreen cho backdrop; nếu HyperOS bọc thành cửa sổ thì người dùng vẫn thao tác trọn vẹn qua Overlay Taskbar & Start Menu độc lập).
3. **`HyperDexNotificationListener` (`NotificationListenerService`):**
   - Đồng bộ danh sách thông báo đang hoạt động (lọc bỏ thông báo foreground của chính HyperDeX) qua `StateFlow` vào khay hệ thống trên màn hình phụ.
   - Hỗ trợ bấm mở app gửi thông báo lên màn hình ngoài dạng cửa sổ Freeform, xóa từng thông báo (`cancelNotification(key)`) hoặc xóa tất cả (`cancelAllNotifications()`).
4. **`WindowLauncher` & `WindowBoundsCalculator`:**
   - Tính vùng làm việc khả dụng: `workHeight = displayHeight - taskbarHeightPx - bottomInsetPx`.
   - 4 preset tọa độ `Rect`:
     - `CENTER`: 72% rộng × 82% cao, căn giữa vùng làm việc.
     - `LEFT_HALF`: 50% rộng × 100% cao vùng làm việc, bám trái.
     - `RIGHT_HALF`: 50% rộng × 100% cao vùng làm việc, bám phải.
     - `MAXIMIZED`: 100% rộng × 100% cao vùng làm việc.
   - **Split Workspace 1 chạm:** Mở ứng dụng trái trước, sau ~250ms mở ứng dụng phải để cả 2 xếp khít hai nửa màn hình.
   - **Chế độ chuẩn (không Shizuku):** `ActivityOptions.makeBasic().setLaunchDisplayId(displayId).setLaunchBounds(rect)` (+ thử gọi an toàn `setLaunchWindowingMode(5)` qua reflection trong `runCatching`).
   - **Chế độ Shizuku (tùy chọn):** Dự phòng `am start --display <id> --windowingMode 5` + chỉnh/reset `wm density <dpi> -d <id>`.
5. **`AppRepository` & `PreferencesRepository` (DataStore):**
   - Quét app (`ACTION_MAIN` + `CATEGORY_LAUNCHER`), cache icon tối ưu bộ nhớ, tìm kiếm tiếng Việt không dấu.
   - Tự động phân loại nhóm **Văn phòng & Web** theo danh sách package phổ biến và từ khóa (Microsoft 365/Word/Excel/PowerPoint, Google Docs/Sheets/Slides/Drive, WPS, OnlyOffice, Chrome, Edge, Firefox, Brave, Files, Notion, OneNote…).
   - Tách rõ 2 danh sách ghim độc lập trong DataStore: `pinnedTaskbarPackages` và `pinnedDesktopPackages`, cùng danh sách `recentSessionPackages` theo dõi các app đã mở trong phiên.

---

## 7. Các quyết định mình đã tự chốt để bạn kiểm tra (Builder Calls)
1. **Kiến trúc Hybrid Overlay cho Taskbar & Start Menu:** Dùng `TYPE_APPLICATION_OVERLAY` gắn lên màn hình ngoài qua Foreground Service thay vì nhét Taskbar trong `DesktopActivity`, để đảm bảo Taskbar luôn nổi và bấm được khi mở app văn phòng toàn màn hình.
2. **Lưới icon Desktop tự động sắp xếp (Auto-arranged Grid):** Dùng danh sách có thứ tự thay vì kéo thả tọa độ 2D tự do — giúp bố cục luôn gọn đẹp khi đổi độ phân giải/DPI giữa các màn hình khác nhau.
3. **Tách riêng 2 thao tác ghim:** *"Ghim vào Taskbar"* và *"Đưa ra Desktop"* là 2 mục độc lập trong menu chuột phải (giống Windows/DeX).
4. **Menu chuột phải nền Desktop:** Gồm 4 tác vụ thiết thực: *Mở Góc làm việc nhanh*, *Đổi hình nền*, *Cài đặt hiển thị / DPI*, *Làm mới danh sách app*.
5. **Khởi động thủ công + Quick Settings Tile + Chế độ màn hình đen OLED:** Bật/tắt chủ động từ Dashboard hoặc ô cài đặt nhanh trên thanh trạng thái (có thêm tùy chọn tự kích hoạt khi cắm cáp khi service đang bật), kèm màn hình đen OLED chống tắt màn hình ngoài khi điện thoại hết thời gian chờ sáng.
6. **Khay hệ thống tương tác:** Popup thanh trượt âm lượng, popup lịch mini khi bấm giờ, bấm Wi-Fi/Bluetooth mở nhanh cài đặt trong cửa sổ nổi, và bảng Notification Center đầy đủ.

---

## 8. Những phần để ngỏ cho bước lập kế hoạch & cài đặt (Left to the Builder)
- Cấu trúc gói (package layout, đề xuất `com.hyperdex.launcher`), thiết lập Gradle Wrapper và vị trí dự án (`/Users/khanhmy/.gemini/antigravity/scratch/hyperdex`).
- Thiết kế chi tiết bảng màu Dark/Light Material 3, độ trong suốt Taskbar, bộ hình nền gradient/vector mặc định.
- Chi tiết kết nối Shizuku (`dev.rikka.shizuku:api` & `provider`) tương thích Android 16.
- Bộ unit test cho `WindowBoundsCalculator`, bộ lọc/tìm kiếm app tiếng Việt không dấu (`AppCatalogFilter`), quản lý trạng thái pin/recent và DataStore.
- Build APK cài trực tiếp lên Mi 13 Ultra qua `adb install` hoặc chép file APK.
