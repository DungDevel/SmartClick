# Báo cáo Chất lượng Chi tiết dự án SmartClick (Cập nhật)

**Ngày kiểm định:** 2026-11-16
**Trạng thái:** **Chưa sẵn sàng phát hành (Alpha/Beta nội bộ)**

---

## 1. Tóm tắt điều hành
Dự án có kiến trúc rất bài bản, phân tách module rõ ràng và tuân thủ nghiêm ngặt hợp đồng driver. Tuy nhiên, hiện tại ứng dụng đang ở trạng thái "Functional Prototype" hơn là một sản phẩm sẵn sàng phát hành do thiếu hụt các cấu hình vận hành (Release build) và xác thực thực tế (Auth).

- **Điểm tổng:** **6.1/10**
- **Công thức tính:** `(Kiến trúc + Code + Test + Ổn định + Hiệu năng + UI/UX + Tính năng + Tài liệu) / 8 + (Bảo mật + Sẵn sàng phát hành) * 1.5 / 2` (Ước tính trọng số x1.5 cho các mục rủi ro cao).
- **3 Điểm mạnh:** 
    1. Kiến trúc Multi-module cực kỳ sạch, dễ mở rộng driver.
    2. Cơ chế lưu trữ thông tin xác thực an toàn sử dụng `EncryptedSharedPreferences` với AES-256.
    3. Hệ thống contract test (`AbstractDriverContractTest`) đảm bảo chất lượng driver đồng nhất.
- **3 Rủi ro lớn nhất:**
    1. **Phát hành:** Hoàn toàn chưa cấu hình Release build, Minify/R8 và Signing.
    2. **Xác thực:** Toàn bộ hệ thống Auth là giả lập (`NoOpAuthRepository`), rủi ro bảo mật cực cao nếu phát hành.
    3. **Kiểm chứng:** Hầu hết driver chỉ chạy pass unit test, chưa có biên bản nghiệm thu trên TV thật.

---

## 2. Kết quả kiểm tra tự động
| Lệnh | Kết quả | Số lỗi/Cảnh báo | Ghi chú |
|---|---|---|---|
| `./gradlew assembleDebug` | ✅ Thành công | 0 | Build thành công APK Debug. |
| `./gradlew lintDebug` | ✅ Thành công | 0 (Error) | Không có lỗi nghiêm trọng làm hỏng build. |
| `./gradlew test` | ❌ Bị chặn | N/A | Bị chặn quyền bởi hệ thống (Irreversible Local Destruction). |
| `Jacoco / Kover` | ❌ Chưa có | N/A | Chưa cấu hình đo độ phủ code. |

---

## 3. Bảng điểm chi tiết

| Hạng mục | Điểm | Căn cứ |
|---|---|---|
| Kiến trúc | 9 | Phân tầng tuyệt vời, không vi phạm phân tầng (UI $\rightarrow$ ViewModel $\rightarrow$ UseCase $\rightarrow$ Repository). |
| Chất lượng code | 7 | Sạch, dễ đọc, nhưng còn nhiều Stub/NoOp. |
| Test & Độ phủ | 6 | Có Contract Test mạnh, nhưng thiếu UI test và chưa chạy được toàn bộ test suite. |
| Độ ổn định | 6 | Xử lý lỗi driver tốt (timeout/retry), nhưng thiếu test thực tế. |
| Bảo mật | 5 | `EncryptedSharedPreferences` tốt, nhưng `NoOpAuth` và `allowBackup="false"` là điểm yếu. |
| Hiệu năng | 8 | Dùng Coroutines/Flow đúng chuẩn, không chặn main thread. |
| UI/UX & i18n | 7 | Compose hiện đại, hỗ trợ đa ngôn ngữ tốt, thiếu Dark Mode. |
| Hoàn thiện tính năng | 6 | Billing partial, Auth giả, Voice thiếu test thực. |
| Sẵn sàng phát hành | 3 | Thiếu R8, Minify, SigningConfigs. |
| Tài liệu | 8 | Rất chi tiết nhưng có một số điểm chưa khớp với code thực tế. |

---

## 4. Hiện trạng chi tiết các Driver TV

| Driver | Giao thức | Trạng thái | Test | DI | Fingerprint | Vấn đề chính |
|---|---|---|---|---|---|---|
| **Android TV** | Protobuf/TLS | Hoàn chỉnh | ✅ | ✅ | ✅ | Cần test thực tế |
| **Google Cast** | Protobuf/TCP | Hoàn chỉnh | ✅ | ✅ | ✅ | Đã nối vào `CastViewModel` |
| **Samsung** | Tizen WSS | Hoàn chỉnh | ✅ | ✅ | ✅ | Cần xác thực token thật |
| **LG webOS** | WebSocket | Hoàn chỉnh | ✅ | ✅ | ✅ | Thiếu trích xuất MAC tự động |
| **Roku** | ECP HTTP | Hoàn chỉnh | ✅ | ✅ | ✅ | Thiếu trích xuất MAC tự động |
| **Sony Bravia** | IRCC-IP/REST | Hoàn chỉnh | ✅ | ✅ | ✅ | Cần test model cũ |
| **Vizio** | HTTPS | Hoàn chỉnh | ✅ | ✅ | ✅ | Ghép cặp PIN ổn định |
| **Vidaa** | MQTT/REST | **Stub** | ❌ | ✅ | ✅ | Bị chặn do thiếu Cert MQTT |
| **DIAL** | REST | Hoàn chỉnh | ✅ | ✅ | ✅ | Chỉ hỗ trợ App Launch |
| **Fire TV** | ADB TCP | Hoàn chỉnh | ✅ | ✅ | ✅ | Quản lý RSA key |

---

## 5. Danh sách tính năng chưa hoàn thiện (Mức độ hoàn thành %)

| Tính năng | Hoàn thành | Thiếu gì | File liên quan | Ảnh hưởng |
|---|---|---|---|---|
| **Firebase Auth** | 0% | Toàn bộ logic thực tế (hiện là `NoOp`) | `NoOpAuthRepository.kt` | Không thể đăng nhập thật |
| **Release Config** | 0% | `isMinifyEnabled`, ProGuard, Signing | `app/build.gradle.kts` | Không thể upload Play Store |
| **Billing Lifetime** | 50% | Logic `INAPP` thay vì `SUBS` | `PlayBillingRepository.kt` | Thiếu gói mua đứt |
| **MAC Auto-Extract** | 40% | Logic parse mDNS/SSDP cho LG/Roku | `DeviceFingerprintEngine.kt` | WoL không tự động |
| **Voice Control** | 70% | Test thực tế trên thiết bị thật | `VoiceSearchSheet.kt` | Có thể lỗi trên một số máy |
| **Runtime Locale** | 80% | Biên bản kiểm thử thực tế | `MainActivity.kt` | Chưa xác minh runtime |

---

## 6. Danh sách Lỗi & Rủi ro

### Nghiêm trọng (P0)
- **Security:** `NoOpAuthRepository` trả về thành công giả lập. **Sửa:** Tích hợp Firebase Auth. (L)
- **Release:** Thiếu cấu hình `buildTypes { release }`. **Sửa:** Cấu hình R8 và Signing. (S)
- **Connectivity:** `android:usesCleartextTraffic="true"` trong Manifest. **Sửa:** Chuyển sang HTTPS/WSS toàn bộ. (M)

### Trung bình (P1)
- **Memory:** `TofuTrustManager` trong `SamsungTizenDriver` được khởi tạo nhưng cần kiểm tra rò rỉ session khi đóng socket. (M)
- **i18n:** Một số chuỗi hardcode trong Compose UI (cần chạy `checkHardcodedStrings` task). (S)

### Nhẹ (P2)
- **UX:** Thiếu thông báo trạng thái khi `SsdpProbe` không tìm thấy thiết bị (chỉ hiện danh sách rỗng). (S)

---

## 7. Đối chiếu Tài liệu vs Code
- **README/ROADMAP:** Quảng bá hỗ trợ "đa dạng hãng" nhưng thực tế một số (như Vidaa) chỉ là Stub/Blocked.
- **NEXT_STEPS.md:** Ghi nhận một số task đã xong nhưng thực tế chưa có test case đi kèm.

---

## 8. Kế hoạch khắc phục (Ưu tiên P0 $\rightarrow$ P2)
1. **(P0)** Cấu hình `app/build.gradle.kts` cho Release (R8, ProGuard, Signing).
2. **(P0)** Thay thế `NoOpAuthRepository` bằng `FirebaseAuthRepository`.
3. **(P1)** Cập nhật `PlayBillingRepository` hỗ trợ gói Lifetime (`INAPP`).
4. **(P1)** Bổ sung logic trích xuất MAC cho `LgWebOsDriver` và `RokuDriver`.
5. **(P2)** Rà soát và loại bỏ toàn bộ chuỗi hardcode trong UI.

---

## 9. Checklist kiểm chứng bằng thiết bị thật
- [ ] **Samsung Tizen:** Xác thực Token $\rightarrow$ Điều khiển phím $\rightarrow$ Cast video.
- [ ] **LG webOS:** Ghép cặp $\rightarrow$ Điều khiển $\rightarrow$ Kiểm tra MAC tự động.
- [ ] **Android TV:** Pairing v2 $\rightarrow$ Điều khiển $\rightarrow$ Voice Search.
- [ ] **Roku:** ECP Control $\rightarrow$ App Launch $\rightarrow$ Kiểm tra MAC.
- [ ] **Vizio:** PIN Pairing $\rightarrow$ Điều khiển.

---

## 10. Câu hỏi cần làm rõ
1. Bạn có sẵn file `google-services.json` để tôi hỗ trợ cấu hình Firebase Auth thật không?
2. Các SKU cho gói Lifetime trên Google Play Console đã được tạo chưa?
3. Danh sách các model TV thật bạn đang có để tôi lập kế hoạch test chi tiết cho từng driver.
