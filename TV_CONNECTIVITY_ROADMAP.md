# Lộ trình Kết nối và Phát triển Giao thức Smart TV (TV_CONNECTIVITY_ROADMAP)

## 1. Bảng hiện trạng driver (Dựa trên mã nguồn thực tế)

| Driver / Module | Giao thức chính | Trạng thái | Các tính năng còn thiếu / Hạn chế | File mã nguồn chính |
|---|---|---|---|---|
| **Android TV** (`tv/androidtv`) | Android TV Remote Protocol v2 (TLS TCP 6466/7467, Protobuf) | (a) Hoàn chỉnh & đã dùng được | Cần nghiệm thu thực tế trên phần cứng Android TV vật lý. | `AndroidTvDriver.kt`, `AndroidTvRemoteSession.kt`, `AndroidTvPairingSession.kt` |
| **Google Cast** (`tv/cast`) | Google Cast v2 (TLS TCP 8009, Protobuf CastChannel) | (a) Hoàn chỉnh & đã dùng được | Đã tích hợp vào `CastViewModel`, cần test sandbox thực tế. | `GoogleCastProtocolClient.kt`, `GoogleCastController.kt`, `GoogleCastMediaController.kt` |
| **DIAL** (`tv/dial`) | DIAL (Discovery & Launch) REST (HTTP port 56700) | (a) Hoàn chỉnh & đã dùng được | Đã hỗ trợ khởi động ứng dụng cơ bản. | `DialDriver.kt`, `DialController.kt` |
| **Fire TV** (`tv/firetv`) | ADB over Network (TCP 5555) | (a) Hoàn chỉnh & đã dùng được | Quản lý khóa RSA/PIN ghép nối chưa hoàn toàn tự động hoá trên mọi dòng Fire Stick. | `FireTvDriver.kt`, `FireTvController.kt`, `FireTvKeyMapper.kt` |
| **LG webOS** (`tv/lg`) | LG webOS WebSocket (WSS port 3001) + DLNA | (a) Hoàn chỉnh & đã dùng được | Thiếu trích xuất tự động địa chỉ MAC qua SSDP/mDNS ở một số mẫu máy. | `LgWebOsDriver.kt`, `LgWebOsController.kt`, `LgWebOsCastController.kt` |
| **Roku** (`tv/roku`) | Roku ECP (External Control Protocol) (HTTP port 8060) | (a) Hoàn chỉnh & đã dùng được | Thiếu trích xuất MAC tự động cho tính năng Wake-on-LAN. | `RokuDriver.kt`, `RokuController.kt` |
| **Samsung Tizen** (`tv/samsung`) | Samsung Tizen WSS (port 8002/8001) + DLNA UPnP | (a) Hoàn chỉnh & đã dùng được | Cần xác thực token Tizen, phụ thuộc phản hồi chấp nhận trên TV. | `SamsungTizenDriver.kt`, `SamsungTizenController.kt`, `SamsungDlnaCastController.kt` |
| **Sony Bravia** (`tv/sony`) | Sony IRCC-IP & REST API (`/sony/*`) (HTTP port 80 / 10000) | (a) Hoàn chỉnh & đã dùng được | Hỗ trợ PSK (Pre-Shared Key) hoặc PIN, cần kiểm tra model cũ. | `SonyBraviaDriver.kt`, `SonyBraviaController.kt`, `SonyKeyMapper.kt` |
| **Hisense Vidaa** (`tv/vidaa`) | Vidaa REST / Remote API over HTTP | (a/b) Hoàn chỉnh cơ bản | Thiếu một số lệnh nâng cao và điều khiển giọng nói riêng của Vidaa. | `VidaaDriver.kt` |
| **Vizio SmartCast** (`tv/vizio`) | Vizio SmartCast HTTPS (port 7345 / 9000) | (a) Hoàn chỉnh & đã dùng được | Ghép cặp PIN qua API HTTPS, đã có keymapper và controller test. | `VizioDriver.kt`, `VizioController.kt`, `VizioKeyMapper.kt` |

---

## 2. Bảng khoảng trống (Gap Analysis) các hãng & phương thức bổ sung

| Hãng / Phương thức | Đã có? | Giao thức đề xuất | Độ khó | Rủi ro | Giá trị thị trường (Đặc biệt VN & Quốc tế) | Ưu tiên |
|---|---|---|---|---|---|---|
| **Apple TV (AirPlay / Companion)** | ❌ Chưa | RAOP / AirPlay Companion Protocol (TCP/UDP) | L | Bản quyền giao thức khép kín của Apple, mã hóa FairPlay. | Rất cao (Phân khúc người dùng iPhone/Apple TV cao cấp). | **P1** |
| **IR Blaster (Hồng ngoại vật lý)** | ❌ Chưa | Android `ConsumerIrManager` API | M | Điện thoại đời mới ít cổng hồng ngoại; chỉ dùng khi có mắt IR. | Cao (Giải pháp cứu cánh khi TV mất Wi-Fi hoặc lỗi mạng). | **P1** |
| **Bluetooth HID (Bàn phím/Chuột BLE)** | ❌ Chưa | Bluetooth LE HID Profile (`BluetoothHidDevice`) | M | Yêu cầu quyền Bluetooth lớn, TV phải hỗ trợ kết nối Bluetooth. | Trung bình-Cao (Hữu ích khi gõ văn bản, điều khiển con trỏ). | **P2** |
| **Panasonic Viera** | ❌ Chưa | Panasonic Viera Remote API (HTTP/SOAP port 55000) | M | Tài liệu cũ, các model mới đã chuyển sang Android TV/My Home Screen. | Trung bình (Thị phần TV Panasonic tại VN/Quốc tế ở mức trung bình). | **P2** |
| **Philips (JointSpace / NetTV cũ)** | ❌ Chưa | Philips JointSpace API (HTTP port 1925) | M | Model cũ, đa số Philips mới đã dùng Android TV hoặc Titan OS. | Thấp-Trung bình. | **P2** |
| **Samsung Orsay (Tizen cũ pre-2015)** | ❌ Chưa | Samsung Legacy HTTP / UPnP SOAP | L | Các dòng TV quá cũ (trước 2015), giao thức phân mảnh. | Thấp (Tỷ lệ người dùng thấp). | **P2** |
| **Kodi Media Center** | ❌ Chưa | Kodi JSON-RPC (HTTP port 8080 / WebSocket) | S | Không phải TV thương mại chính thống, nhưng phổ biến trong HTPC. | Thấp (Ngách kỹ thuật). | **P2** |

---

## 3. Các hãng "phủ miễn phí" nhờ driver nền tảng & Fingerprinting
Nhiều thương hiệu TV trên thị trường (đặc biệt tại Việt Nam và Đông Nam Á) không tự phát triển hệ điều hành riêng mà sử dụng các nền tảng gốc (Android TV / Google TV / Roku OS / AOSP). Do đó, SmartClick **không cần viết driver mới** cho các hãng này, mà chỉ cần bổ sung định danh (fingerprint / SSDP / mDNS / User-Agent matching) trong `DeviceFingerprintEngine.kt` để ánh xạ về các driver có sẵn:

1. **Casper Smart TV**: Phần lớn các dòng TV thông minh của Casper chạy **Android TV / Google TV** (hoặc AOSP). 
   - *Giải pháp:* Ánh xạ nhận diện về **Android TV Driver (`tv/androidtv`)** và **Google Cast (`tv/cast`)**.
2. **Coocaa & Skyworth**: Coocaa là thương hiệu con của Skyworth, sử dụng nền tảng **Google TV / Android TV**.
   - *Giải pháp:* Ánh xạ về **Android TV Driver (`tv/androidtv`)**.
3. **Asanzo**: Các dòng Smart TV Android của Asanzo.
   - *Giải pháp:* Ánh xạ về **Android TV Driver (`tv/androidtv`)** hoặc **DIAL**.
4. **TCL**: Một số dòng dùng Roku (thị trường Mỹ/Quốc tế), dòng mới dùng Google TV.
   - *Giải pháp:* Ánh xạ tự động về **Roku Driver (`tv/roku`)** hoặc **Android TV Driver (`tv/androidtv`)**.
5. **Westinghouse / RCA / Insignia**: Thường dùng nền tảng Fire TV hoặc Roku.
   - *Giải pháp:* Ánh xạ về **Fire TV Driver (`tv/firetv`)** hoặc **Roku Driver (`tv/roku`)**.

---

## 4. Đề xuất thứ tự triển khai (3–5 tính năng / driver ưu tiên)

1. **Ưu tiên số 1 (P1) — IR Blaster Fallback (`ConsumerIrManager`):** 
   - *Lý do:* Giải quyết triệt để bài toán khi TV không kết nối chung mạng Wi-Fi hoặc mạng LAN bị lỗi, giúp ứng dụng vẫn điều khiển được cơ bản (Nguồn, Âm lượng, Kênh) với điện thoại có cổng hồng ngoại.
2. **Ưu tiên số 2 (P1) — Apple TV (AirPlay / Companion Protocol):** 
   - *Lý do:* Mở rộng tập khách hàng cao cấp sử dụng hệ sinh thái Apple (iPhone/iPad kết nối Apple TV), nâng tầm cạnh tranh cho ứng dụng.
3. **Ưu tiên số 3 (P2) — Panasonic Viera TV Driver:** 
   - *Lý do:* Bổ sung nốt một trong những thương hiệu TV truyền thống còn thiếu trong dải sản phẩm hỗ trợ IP control.
4. **Ưu tiên số 4 (P2) — Bluetooth LE HID Profile:** 
   - *Lý do:* Cải thiện trải nghiệm gõ phím và điều khiển con trỏ mượt mà khi kết nối IP gặp độ trễ cao.

---

## 5. Kế hoạch chi tiết cho tính năng ưu tiên số 1: IR Blaster Fallback Driver

### 5.1. Mô tả kiến trúc & Mục tiêu
Tạo module hoặc thành phần mới `tv/ir` triển khai `IProtocolDriver` dựa trên Android `ConsumerIrManager` API, cung cấp khả năng phát lệnh hồng ngoại từ điện thoại (nếu phần cứng hỗ trợ).

### 5.2. Danh sách file cần tạo / sửa
- **Tạo mới module/package:** `tv/ir/src/main/java/com/example/smartclick/app/tvconnection/ir/IrBlasterDriver.kt`
- **Tạo Controller:** `tv/ir/src/main/java/com/example/smartclick/app/tvconnection/ir/IrBlasterController.kt`
- **Tạo KeyMapper:** `tv/ir/src/main/java/com/example/smartclick/app/tvconnection/ir/IrBlasterKeyMapper.kt`
- **Cập nhật DI & DriverRegistry:** Đăng ký `IrBlasterDriver` vào `DriverRegistry.kt` trong `core/tv-api`.
- **Cập nhật Manifest:** Thêm `<uses-permission android:name="android.permission.TRANSMIT_IR" />` vào `AndroidManifest.xml`.

### 5.3. Các bước ghép cặp & Kết nối
- Không cần ghép cặp qua mạng (No pairing required).
- Kiểm tra khả năng phần cứng qua `context.getSystemService(Context.CONSUMER_IR_SERVICE) as ConsumerIrManager`.
- Kiểm tra `irManager.hasIrEmitter()` trước khi kích hoạt driver.

### 5.4. Các lệnh cần hỗ trợ
- `Power`: Bật/tắt nguồn (Mã tần số chuẩn NEC/RC5 cho Samsung/Sony/LG/Universal).
- `Volume Up / Down / Mute`: Điều chỉnh âm lượng.
- `Channel Up / Down`: Chuyển kênh.

### 5.5. Cách viết Test tuân thủ `AbstractDriverContractTest`
- Tạo test class: `tv/ir/src/test/java/com/example/smartclick/app/tvconnection/ir/IrBlasterDriverTest.kt` kế thừa từ `AbstractDriverContractTest`.
- Mock `ConsumerIrManager` bằng Robolectric hoặc Fake implementation để kiểm tra luồng phát tần số hồng ngoại mà không cần thiết bị phần cứng thật.
