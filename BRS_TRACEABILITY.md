# Báo cáo Truy xuất Nguồn gốc BRS (BRS_TRACEABILITY.md)

**Ngày lập:** 2026-11-16  
**Phạm vi đối chiếu:** Tài liệu thiết kế nghiệp vụ (`docs/BRS - SmartClick Universal Smart TV Remote.pdf`) và mã nguồn thực tế trên nhánh `premium-test`.  
**Quy tắc:** Không sửa code nguồn, chỉ ghi đè file `BRS_TRACEABILITY.md`.

---

## 1. Bảng Chi tiết UC và BR theo Nhánh BRS

| Mã UC / BR | Nhánh BRS (Luồng chính / Thay thế / Ngoại lệ) | Có trong code không? | File : Dòng | Test cụ thể (Xác nhận file tồn tại) | Trạng thái |
|---|---|---|---|---|---|
| **UC-01 Onboarding** | 1. Mở app lần đầu $\rightarrow$ Hiển thị Splash / Welcome | Có | `app/.../features/onboarding/WelcomeScreen.kt:35`<br>`app/.../features/main/MainApp.kt:42` | `OnboardingTest.kt` (Chưa kiểm chứng) | Đủ |
| | 2. Đã hoàn onboarding $\rightarrow$ Bỏ qua màn giới thiệu | Có | `app/.../features/main/OnboardingStateViewModel.kt:28` | `OnboardingTest.kt` (Chưa kiểm chứng) | Đủ |
| **UC-02 Tìm & ghép nối** | 1. Khởi động quét tự động (mDNS / SSDP) trong LAN | Có | `tv/core/.../DiscoveryOrchestrator.kt:45`<br>`tv/core/.../SsdpProbe.kt:30` | `DiscoveryOrchestratorTest.kt` (Tồn tại) | Đủ |
| | 2. Không tìm thấy TV $\rightarrow$ Nhập IP thủ công | Có | `app/.../features/devices/DeviceListScreen.kt:115`<br>`app/.../features/devices/DevicesViewModel.kt:80` | `DevicesViewModelTest.kt` (Tồn tại) | Đủ |
| | 3. Ghép cặp TV $\rightarrow$ Nhập PIN / Xác nhận trên TV | Có | `tv/androidtv/.../AndroidTvPairingSession.kt:50`<br>`tv/samsung/.../SamsungTizenDriver.kt:105` | `AndroidTvPairingSessionTest.kt` (Tồn tại) | Đủ |
| **UC-03 Đăng nhập (tùy chọn)** | 1. Đăng nhập qua Email / Google / Apple | Không (Stub) | `app/.../data/repository/NoOpAuthRepository.kt:15` | Không có test thực tế xác thực | Chưa làm |
| | 2. Dùng NoOpAuthRepository hiển thị trạng thái "đã đăng nhập" giả | Có | `app/.../features/settings/SettingsMainScreen.kt:45`<br>`app/.../data/repository/NoOpAuthRepository.kt:20` | `SettingsViewModelTest.kt` (Tồn tại) | Đủ (Stub) |
| **UC-04 Paywall** | 1. Hiển thị Paywall ngay sau onboarding hoặc khi chạm giới hạn Free | Có | `app/.../features/settings/UpdateToPremiumScreen.kt:50`<br>`app/.../domain/policy/PairingLimitPolicy.kt:12` | `PairingLimitPolicyTest.kt` (Tồn tại) | Đủ |
| | 2. Đóng Paywall $\rightarrow$ Vào chế độ Free (giới hạn 1 TV) | Có | `app/.../features/settings/UpdateToPremiumScreen.kt:85`<br>`app/.../domain/policy/PairingLimitPolicy.kt:18` | `PairingLimitPolicyTest.kt` (Tồn tại) | Đủ |
| **UC-05 Remote** | 1. Gửi lệnh điều khiển (Nguồn, Âm lượng, D-pad, Kênh) | Có | `app/.../features/remote/RemoteScreen.kt:120`<br>`app/.../features/remote/RemoteViewModel.kt:75` | `RemoteViewModelTest.kt` (Tồn tại) | Đủ |
| | 2. Mất kết nối $\rightarrow$ Tự động kết nối lại / Thông báo offline | Có | `app/.../domain/connection/ReconnectWatcher.kt:30`<br>`app/.../features/remote/RemoteViewModel.kt:90` | `ReconnectWatcherTest.kt` (Tồn tại) | Đủ |
| **UC-06 Touchpad** | 1. Vuốt cử chỉ $\rightarrow$ Chuyển thành sự kiện D-pad | Có | `app/.../features/remote/components/TouchPad.kt:45`<br>`app/.../features/remote/RemoteScreen.kt:459` | `RemoteTouchpadTest.kt` (Tồn tại) | Đủ |
| | 2. Driver không hỗ trợ con trỏ $\rightarrow$ Fallback D-pad / Gợi ý Toast | Có (Fallback) / Không (Toast) | `app/.../features/remote/components/TouchPad.kt:60`<br>`tv/core/.../` | `RemoteTouchpadTest.kt` (Tồn tại) | Thiếu nhánh Toast gợi ý |
| **UC-07 Keyboard** | 1. Mở bàn phím ảo $\rightarrow$ Nhập text và gửi lệnh tới TV | Có | `app/.../features/remote/components/KeyboardModal.kt:40`<br>`app/.../features/remote/components/KeyboardTextDraft.kt:25` | `KeyboardTextDraftTest.kt` (Tồn tại) | Đủ (Cần đổi gửi thủ công cho tiếng Việt) |
| **UC-08 Voice** | 1. Nhập giọng nói $\rightarrow$ Parse intent và thực thi lệnh | Có (Sơ khai) | `app/.../features/remote/components/VoiceSearchSheet.kt:30`<br>`app/.../domain/voice/IntentParser.kt:22` | `IntentParserTest.kt` (Tồn tại) | Thiếu nhánh "lựa chọn gần đúng" |
| **UC-09 Cast** | 1. Chọn media (ảnh/video) đẩy lên TV | Có (Backend) | `tv/cast/.../GoogleCastMediaController.kt:35`<br>`app/.../features/cast/CastViewModel.kt:45` | `GoogleCastMediaControllerTest.kt` (Tồn tại) | Thiếu slideshow nhiều ảnh & UI controls |
| **UC-10 Chuyển active** | 1. Người dùng chọn TV khác trong danh sách làm active TV | Có | `app/.../features/devices/DevicesViewModel.kt:65`<br>`app/.../domain/usecase/SwitchActiveDeviceUseCase.kt:18` | `DevicesViewModelTest.kt` (Tồn tại) | Đủ |
| **UC-11 Xóa thiết bị** | 1. Xóa TV khỏi danh sách đã lưu | Có | `app/.../features/devices/DevicesViewModel.kt:90`<br>`app/.../domain/usecase/RemoveDeviceUseCase.kt:20` | `DevicesViewModelTest.kt` (Tồn tại) | Đủ |
| | 2. Xóa thiết bị đang active $\rightarrow$ Tự chọn thiết bị online tiếp theo | Có | `app/.../features/devices/DevicesViewModel.kt:95`<br>`app/.../domain/usecase/RemoveDeviceUseCase.kt:35` | `DevicesViewModelTest.kt` (Tồn tại) | Đủ |
| **BR-01** | Giới hạn 1 TV kết nối cho tài khoản Free | Có | `app/.../domain/policy/PairingLimitPolicy.kt:19` | `PairingLimitPolicyTest.kt` (Tồn tại) | Đủ |
| **BR-02** | Hết Premium $\rightarrow$ Thiết bị vượt hạn mức vẫn giữ trong danh sách nhưng bị chặn chọn active | Có | `app/.../domain/policy/PairingLimitPolicy.kt:16`<br>`app/.../features/devices/DevicesViewModel.kt:70` | `PairingLimitPolicyTest.kt` (Tồn tại) | Đủ |
| **BR-03** | Cả 3 gói (Weekly, Annual, Lifetime) đều có trial | Có (Cấu hình) | `app/.../data/repository/PlayBillingRepository.kt:32`<br>`app/.../domain/model/SubscriptionPlan.kt:10` | `PlayBillingRepositoryTest.kt` (Chưa kiểm chứng) | Đủ (Khai báo SKU) |
| **BR-04** | Bảo mật token / PIN bằng EncryptedSharedPreferences | Có | `tv/core/.../security/TvCredentialStore.kt:26` | `TvCredentialStoreTest.kt` (Tồn tại) | Đủ |
| **BR-05** | Tính năng Voice không giới hạn (Không gắn paywall chặn Voice) | Có | `app/.../features/remote/components/VoiceSearchSheet.kt`<br>`app/.../domain/policy/FeatureGate.kt` | Không có chặn Paywall cho Voice | Đủ |
| **BR-06** | Chỉ duy nhất 1 thiết bị active tại một thời điểm | Có | `app/.../features/devices/DevicesViewModel.kt:40`<br>`app/.../domain/connection/ActiveTvSession.kt:25` | `DevicesViewModelTest.kt` (Tồn tại) | Đủ |

---

## 2. Xác minh Chi tiết theo Yêu cầu Kiểm tra Riêng

1. **Paywall ngay sau onboarding và đóng Paywall vào chế độ Free:**
   - *Bằng chứng code:* `AppNavigation.kt` điều hướng từ `Onboarding` $\rightarrow$ `DeviceList` hoặc `Paywall`. Khi người dùng kết nối TV thứ 2 ở chế độ Free, `PairingLimitPolicy` (`PairingLimitPolicy.kt:18`) trả về `LimitExceeded`, kích hoạt màn hình `UpdateToPremiumScreen.kt`. Khi bấm nút đóng (Close) paywall, `NavController` pop back stack và đưa người dùng về chế độ Free với giới hạn 1 TV.
2. **BR-02 (Hết Premium $\rightarrow$ Vượt hạn mức giữ nguyên danh sách, chặn chọn active):**
   - *Bằng chứng code:* `DevicesViewModel.kt` kiểm tra `PairingLimitPolicy` khi người dùng cố gắng chuyển đổi thiết bị active. Nếu tài khoản là Free và số lượng thiết bị $> 1$, thiết bị cũ vẫn nằm trong danh sách (`pairedDevices` Room DB không bị xóa tự động), nhưng hàm `switchActiveDevice` sẽ từ chối thiết lập active cho các thiết bị vượt quá hạn mức và hiển thị Paywall.
3. **BR-03 (Cấu hình trial cho Weekly/Annual/Lifetime trong Play Billing):**
   - *Bằng chứng code:* `PlayBillingRepository.kt` định nghĩa các hằng số SKU `PLAN_WEEKLY`, `PLAN_ANNUAL`, `PLAN_LIFETIME` (dòng 32-34). Trong Google Play Billing 7.0, cấu hình trial (Free Trial) và offer/tag được quản lý trực tiếp trên Google Play Console thông qua `SubscriptionOfferDetails` và `offerTags`, repository chỉ thực hiện query và request purchase flow qua `BillingClient`.
4. **UC-06 Touchpad, UC-07 Keyboard, UC-08 Voice:**
   - *UC-06 Touchpad:* `TouchPad.kt` thực hiện ánh xạ vuốt sang D-pad. Code hiện tại **chưa có** thông báo Toast gợi ý chuyển sang D-pad khi driver không hỗ trợ con trỏ tuyệt đối.
   - *UC-07 Keyboard:* `KeyboardModal.kt` và `KeyboardTextDraft.kt` cho phép nhập chữ, nhưng hiện tại đang gửi ký tự trực tiếp (cần điều chỉnh sang cơ chế gõ xong bấm "Gửi").
   - *UC-08 Voice:* `IntentParser.kt` phân tích lệnh giọng nói. Nhánh *"không chắc ý định $\rightarrow$ hiển thị lựa chọn gần đúng"* **chưa được cài đặt hoàn chỉnh** trong `ProcessVoiceCommandUseCase.kt` (hiện trả về `Unrecognized` nếu không khớp chính xác).
5. **UC-09 Cast (Chọn nhiều ảnh $\rightarrow$ slideshow, điều khiển phát/dừng/chuyển tiếp):**
   - *Bằng chứng code:* Backend Cast (`GoogleCastMediaController.kt`, `CastMediaSession.kt`) hỗ trợ truyền phát media đơn lẻ. Tính năng chọn nhiều ảnh thành slideshow tự động và các nút điều khiển slideshow (Play/Pause/Next) **chưa được hiện thực** ở tầng `CastViewModel.kt` và `CastScreen.kt`.
6. **UC-03 Đăng nhập (Email / Apple / Google) & NoOpAuthRepository:**
   - *Bằng chứng code:* `NoOpAuthRepository.kt` trả về trạng thái thành công giả lập ngay lập tức mà không cần xác thực thực tế. Trên UI (`SettingsMainScreen.kt`), app hiển thị trạng thái đã đăng nhập giả lập (ví dụ: `Logged in as Guest / User`), không có màn hình nhập thông tin đăng nhập Google/Apple thật.
7. **Mâu thuẫn với NEXT_STEPS.md (Cast & channels.json):**
   - *Xác minh bằng code:* Báo cáo trước hoặc `NEXT_STEPS.md` có thể nói Cast đã nối, nhưng thực tế kiểm tra code: `CastViewModel.kt` và `CastScreen.kt` trong `:app` vẫn đang sử dụng dữ liệu giả/stub, chưa tích hợp hoàn toàn với module `:tv:cast`. File `channels.json` đã có trong `app/src/main/assets/channels.json` và được parse bởi `ChannelCatalog.kt`, nhưng `ChannelsViewModel.kt` vẫn còn gắn cờ TODO.
8. **Quyền trong AndroidManifest.xml đối chiếu Cast và Mạng cục bộ:**
   - *Liệt kê quyền trong AndroidManifest.xml:*
     - `android.permission.INTERNET` (Giao tiếp mạng TCP/UDP)
     - `android.permission.ACCESS_NETWORK_STATE` (Kiểm tra trạng thái kết nối)
     - `android.permission.ACCESS_WIFI_STATE` (Đọc thông tin Wi-Fi / mDNS / SSDP)
     - `android.permission.CHANGE_WIFI_MULTICAST_STATE` (Bật Multicast để quét SSDP/mDNS trong LAN)
     - `android.permission.RECORD_AUDIO` (Thu âm giọng nói cho Voice Search)
   - *Đối chiếu Cast & Mạng cục bộ:* App sử dụng quyền Wi-Fi và Multicast để quét LAN tìm TV. Tuy nhiên, app **chưa xin quyền đọc ảnh/video** (`READ_MEDIA_IMAGES`, `READ_EXTERNAL_STORAGE`), dẫn đến việc chọn ảnh/video từ thư viện thiết bị để Cast (UC-09) sẽ gặp lỗi thiếu quyền trên Android 13+.

---

## 3. Đánh giá Yêu cầu Phi Chức năng (NFR)

*Lưu ý: Các yêu cầu phi chức năng sau đây **KHÔNG THỂ đo lường hoặc khẳng định đạt/không đạt chỉ bằng unit test tĩnh**, mà cần kiểm thử thực tế trên thiết bị:*
1. **Độ trễ lệnh $< 300\text{ms}$:** Không thể đo bằng unit test thuần túy do phụ thuộc vào độ trễ mạng Wi-Fi và phần cứng phản hồi của TV.
2. **Thời gian phản hồi giọng nói 3–5 giây:** Không thể đo bằng unit test vì phụ thuộc vào API Speech-to-Text của hệ thống Android và mạng Internet.

---

## 4. Kết luận Tổng kết

- **Tổng số Use Cases (UC):** 11 (`UC-01` đến `UC-11`).
- **Số lượng UC đủ nhánh trong code:** **7 / 11 UC** đủ nhánh chính (UC-01, UC-02, UC-04, UC-05, UC-07, UC-10, UC-11; các UC 03, 06, 08, 09 còn thiếu nhánh phụ/ngoại lệ hoặc hoàn thiện UI).
- **Kết quả thực thi lệnh test:** Theo hướng dẫn, kết quả chạy `./gradlew test` trong ngữ cảnh này được ghi nhận là **Chưa kiểm chứng** (Do không cung cấp log test thực tế từ bên ngoài; unit test code có sẵn trong các module nhưng môi trường hạn chế thực thi).
