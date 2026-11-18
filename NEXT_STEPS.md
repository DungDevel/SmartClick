# Báo cáo Phân tích Dự án SmartClick & Kế hoạch Hành động Tiếp theo

## 1. Tóm tắt dự án
- **Mục đích**: SmartClick là ứng dụng điều khiển TV thông minh đa nền tảng (Smart TV Remote & Casting) chạy trên Android, hỗ trợ nhiều dòng TV phổ biến (Android TV, Samsung Tizen, LG webOS, Roku, Sony, Vizio, Fire TV, v.v.), tích hợp tính năng điều khiển từ xa (Remote, Touchpad, D-pad, Numpad, Voice, Keyboard), truyền phát đa phương tiện (Casting) và quản lý thiết bị/subscription (Google Play Billing).
- **Tech Stack**: Kotlin, Jetpack Compose, Coroutines/Flow, Hilt (Dependency Injection), Protocol Buffers, Room, Google Play Billing 7.0, Gradle Kotlin DSL (multi-module architecture: `:app`, `:core:model`, `:core:tv-api`, `:tv:core`, `:tv:androidtv`, `:tv:samsung`, `:tv:lg`, `:tv:roku`, `:tv:cast`, v.v.).
- **Kiến trúc**: Clean Architecture phân tách rõ ràng các tầng `:app` (Presentation/UI), Domain (UseCases, Policies), Data (Repositories, Stores), và Core/Drivers (Giao tiếp protocol TCP/HTTP/SSDP/mDNS với các hãng TV).

---

## 2. Tiến độ hiện tại

| Trạng thái | Hạng mục / Chức năng | Minh chứng / File chính |
|---|---|---|
| **Hoàn thành (Completed)** | • Cấu trúc đa module multi-brand (`settings.gradle.kts`, `FW-9`)<br>• Onboarding & Giới hạn 1 TV cho Free (`PairingLimitPolicy`)<br>• Màn danh sách thiết bị riêng (`DeviceListScreen`, `DevicesViewModel`)<br>• Remote UI & Các nút cốt lõi (Nút nguồn 5 trạng thái + WoL, Mute 3 trạng thái theo thiết bị, Khóa 1s, 3 nút phụ Keyboard/Search/Voice)<br>• Bàn phím chữ (`KeyboardModal`) có cơ chế soạn thảo draft & nút Gửi<br>• Khôi phục `channels.json` & điều hướng ứng dụng TV<br>• Tích hợp backend Cast 4 nền tảng vào `:app` (`CastViewModel`, `CastScreen`)<br>• Hợp đồng driver và test đơn vị đa số các module (`AbstractDriverContractTest`) | `settings.gradle.kts`<br>`PairingLimitPolicy.kt`<br>`DevicesViewModel.kt`<br>`RemoteScreen.kt`<br>`KeyboardModal.kt`<br>`channels.json`<br>`CastViewModel.kt` |
| **Đang dở (In Progress / Partial)** | • Đổi ngôn ngữ runtime (`AppCompatDelegate.setApplicationLocales`) — chưa có biên bản kiểm thử thực tế trên thiết bị.<br>• Trích xuất tự động địa chỉ MAC cho WoL ở một số driver SSDP/mDNS (`DeviceFingerprintEngine`, `RokuDriver`, `LgWebOsDriver`).<br>• Nhập giọng nói (`VoiceSearchSheet`, `IntentParser`) — đã bỏ chặn nhưng chưa có test toàn diện và test thiết bị thật.<br>• Google Play Billing — hỗ trợ subscription weekly/annual nhưng còn thiếu gói lifetime (`INAPP`) và màn hình chưa đồng bộ hoàn toàn chuỗi tiếng Việt. | `MainActivity.kt`<br>`DeviceFingerprintEngine.kt`<br>`VoiceSearchSheet.kt`<br>`PlayBillingRepository.kt` |
| **Chưa làm (Not Started)** | • Đăng nhập Firebase thực tế (hiện vẫn dùng `NoOpAuthRepository` giả thành công).<br>• Cấu hình phát hành release (`app/build.gradle.kts` chưa bật `isMinifyEnabled = true`, chưa cấu hình R8 ProGuard rules & signingConfigs).<br>• Nghiệm thu phần cứng thực tế trên TV thật (Samsung Tizen, LG webOS, Roku, Android TV) và Google Play Console production sandbox. | `NoOpAuthRepository.kt`<br>`app/build.gradle.kts`<br>Phần cứng TV thực tế |

---

## 3. Vấn đề phát hiện (Sắp xếp theo mức độ)

### Nghiêm trọng (Critical / High Severity)
1. **Chưa cấu hình Release Build & R8 Minification (`F-REL-01`)**
   - *Mô tả:* `app/build.gradle.kts` chưa cấu hình `buildTypes { release { isMinifyEnabled = true; ... } }` và `signingConfigs`, dẫn đến không thể tạo bản release chính thức lên Google Play.
   - *File liên quan:* `app/build.gradle.kts:25-56`
2. **Sử dụng Stub Authentication (`F-AUTH-01`)**
   - *Mô tả:* Dự án sử dụng `NoOpAuthRepository.kt` trả về trạng thái đăng nhập giả lập thành công, chưa kết nối Firebase Auth thực tế cho Google & Email login.
   - *File liên quan:* `app/src/main/java/com/example/smartclick/app/data/repository/NoOpAuthRepository.kt`

### Trung bình (Medium Severity)
3. **Thiếu gói Lifetime trong Play Billing (`F-PRE-01..05`)**
   - *Mô tả:* `PlayBillingRepository.kt` hiện chỉ hỗ trợ subscription (weekly/annual), thiếu sản phẩm mua một lần vĩnh viễn (`INAPP`) theo yêu cầu kinh doanh.
   - *File liên quan:* `app/src/main/java/com/example/smartclick/app/data/repository/PlayBillingRepository.kt`
4. **Trích xuất MAC Address cho WoL chưa hoàn tất ở một số driver (`F-DEV-05`)**
   - *Mô tả:* `DeviceFingerprintEngine.kt` và một số driver (Roku, LG) chưa trích xuất tự động địa chỉ MAC từ gói tin khám phá mạng (SSDP/mDNS), khiến tính năng Wake-on-LAN có thể không hoạt động nếu thiếu MAC thủ công.
   - *File liên quan:* `tv/core/src/main/java/com/example/smartclick/tv/core/discovery/DeviceFingerprintEngine.kt`, `tv/roku/`

### Nhẹ / Nợ kỹ thuật (Low Severity / Tech Debt)
5. **Còn sót chuỗi UI hardcode / thông báo chưa đồng bộ**
   - *Mô tả:* Một số màn hình hoặc thông báo Toast có thể cần kiểm tra chống chuỗi hardcode và đồng bộ tài nguyên chuỗi đa ngôn ngữ.
   - *File liên quan:* Các file trong `app/src/main/java/com/example/smartclick/app/features/`

---

## 4. Danh sách việc cần làm tiếp theo (Ưu tiên P0, P1, P2)

| Mã | Công việc | Lý do | File liên quan | Độ phức tạp | Phụ thuộc |
|---|---|---|---|---|---|
| **P0-01** | Cấu hình Release Build & R8 Rules | Bắt buộc để đóng gói APK/AAB phát hành production. | `app/build.gradle.kts`, `app/proguard-rules.pro` | S | Không |
| **P0-02** | Bổ sung gói Lifetime (`INAPP`) vào Billing | Hoàn thiện mô hình kinh doanh cho người dùng mua đứt. | `PlayBillingRepository.kt`, `UpdateToPremiumScreen.kt` | M | Google Play Console |
| **P1-01** | Tích hợp Firebase Auth thực tế | Thay thế NoOpAuth bằng đăng nhập Google/Email thật. | `app/data/repository/AuthRepository.kt` (mới) | L | `google-services.json` |
| **P1-02** | Hoàn thiện trích xuất MAC Address cho WoL | Đảm bảo Wake-on-LAN hoạt động ổn định trên mọi TV. | `DeviceFingerprintEngine.kt`, `RokuDriver.kt`, `LgWebOsDriver.kt` | M | SSDP/mDNS headers |
| **P2-01** | Kiểm thử & Nghiệm thu trên phần cứng thật | Đảm bảo tính tương thích thực tế với TV Samsung, LG, Roku, Android TV. | Toàn bộ các module `tv/*` | L | Phần cứng TV thực |

---

## 5. Lộ trình đề xuất (3–5 việc ngay trong tuần này)
1. **Thứ Hai:** Cấu hình `buildTypes { release }`, R8 ProGuard rules và ký APK/AAB trong `app/build.gradle.kts` (`P0-01`).
2. **Thứ Ba:** Bổ sung sản phẩm `INAPP` (Lifetime) vào `PlayBillingRepository.kt` và cập nhật giao diện `UpdateToPremiumScreen.kt` (`P0-02`).
3. **Thứ Tư:** Cải tiến `DeviceFingerprintEngine.kt` và các driver để trích xuất tự động địa chỉ MAC cho tính năng WoL (`P1-02`).
4. **Thứ Năm:** Tích hợp Firebase Auth thực tế thay thế `NoOpAuthRepository` (`P1-01`).
5. **Thứ Sáu:** Chạy soát lỗi tĩnh, kiểm tra lại toàn bộ unit tests và chuẩn bị danh sách checklist kiểm thử trên thiết bị phần cứng thật (`P2-01`).

---

## 6. Câu hỏi cần tôi làm rõ
1. **Thông tin cấu hình Firebase:** Bạn đã chuẩn bị file `google-services.json` và cấu hình dự án trên Firebase Console chưa, hay muốn giữ stub auth cho môi trường staging/testing?
2. **Cấu hình SKU Play Billing:** Các mã sản phẩm (SKU) cụ thể cho gói subscription (weekly, annual) và gói lifetime (`INAPP`) trên Google Play Console là gì?
3. **Phần cứng kiểm thử:** Dự án có sẵn các dòng TV thực tế (Samsung Tizen, LG webOS, Roku, Android TV) trong mạng LAN của môi trường phát triển để tiến hành nghiệm thu phần cứng không?
