# OTP Clipboard Bridge (LSPosed module)

Module LSPosed tự dùng: khi có **mã OTP** trong thông báo của **Gmail**, **Zalo**, **Tin nhắn Google**
(hoặc SMS), module sẽ trích mã và **tự copy vào clipboard** để Gboard hiện gợi ý dán nhanh.

> Chỉ dùng cho thiết bị của chính bạn và các tài khoản bạn được phép truy cập.

## Cách hoạt động

1. **Hook thông báo** — Module hook `android.app.NotificationManager.notify()` **bên trong tiến trình**
   của từng app được chọn trong LSPosed. Mọi app khi có tin nhắn/mail mới đều phải post notification,
   nên cách này không phụ thuộc vào class bị obfuscate của Zalo/Gmail và ổn định qua nhiều phiên bản.
   Nội dung được đọc từ `EXTRA_TITLE`, `EXTRA_TEXT`, `EXTRA_BIG_TEXT`, `EXTRA_TEXT_LINES`.
2. **Parse OTP** — `OtpParser` tìm token 4–12 ký tự có chứa chữ số, ưu tiên dòng có từ khóa
   (`otp`, `code`, `mã`, `xác thực`, `verification`, `mã xác thực`, `验证码`…), lọc link và số điện thoại,
   loại mã toàn số giống nhau / tăng dần.
3. **Ghi clipboard** — Hook chạy trong app đang foreground nên `ClipboardManager.setPrimaryClip()` hợp lệ
   trên Android 10+. Nếu thất bại, module broadcast sang receiver của chính nó, và có thể dùng
   Accessibility Service làm đường dự phòng.
4. **SMS fallback** — Module APK tự đăng ký `SMS_RECEIVED` (quyền `RECEIVE_SMS`) để bắt OTP qua SMS,
   không cần hook app Tin nhắn.

## Yêu cầu

- Thiết bị đã **root** và cài **LSPosed** (Zygisk/Riru) hoặc bản LSPosed tương thích.
- Android 7.0+ (minSdk 24). Đã test logic trên API 24–35.
- Android Studio (khuyến nghị) hoặc JDK 17 + Android SDK 35 để build.

## Build

### Cách 1: Android Studio (dễ nhất)

1. Mở Android Studio → **Open** → chọn thư mục `otp-clipboard-bridge`.
2. Đợi Gradle sync (Android Studio tự tạo Gradle wrapper nếu thiếu).
3. **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. APK ở `app/build/outputs/apk/debug/app-debug.apk`.

### Cách 2: dòng lệnh (wrapper đã có sẵn)

```bash
cd otp-clipboard-bridge
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

### Cách 3: GitHub Actions (không cần Android Studio)

Repo đã có sẵn `.github/workflows/build-apk.yml`.

1. Đẩy project lên một repo GitHub (private cũng được).
2. Vào tab **Actions** → workflow **Build APK** → **Run workflow**.
3. Tải artifact `otp-clipboard-bridge-debug` (chứa `app-debug.apk`).

Workflow dùng JDK 17 + Android SDK + Gradle 8.7, build và upload APK tự động.

## Cài đặt & cấu hình

1. Cài APK vừa build.
2. Mở **LSPosed Manager → Modules → OTP Clipboard Bridge** → bật module.
3. Trong **Scope**, tick các app bạn muốn lấy mã:
   - `com.google.android.gm` — Gmail
   - `com.zing.zalo` — Zalo
   - `com.google.android.apps.messaging` — Tin nhắn Google
   - (tuỳ chọn) app SMS khác
4. **Force-stop** các app đích rồi mở lại (bắt buộc để hook được nạp).
5. Mở app **OTP Clipboard Bridge**:
   - Bấm **Cấp quyền đọc SMS** nếu muốn fallback SMS.
   - Bấm **Test parser + copy clipboard** để kiểm tra nhanh.
   - (Tuỳ chọn) Bật **Accessibility** nếu clipboard không đổi khi app chạy nền.

Sau đó khi có OTP, mã sẽ xuất hiện trong clipboard; Gboard hiện gợi ý/paste nhanh (giữ ô nhập → Clipboard).

## Kiểm tra nhanh

- Mở app module → **Test parser + copy clipboard** → dán thử vào ô bất kỳ.
- Gửi thử 1 SMS chứa `Ma xac thuc: 123456` → toast `OTP: 123456`.
- Gửi mail/Zalo có mã → xem toast và clipboard.

## Giới hạn đã biết

- Nếu app **ẩn nội dung thông báo** (Zalo bật "ẩn nội dung", Gmail tắt preview), notification không chứa mã
  → module không đọc được. Cần bật hiển thị nội dung thông báo cho app đó.
- Một số ROM chặn ghi clipboard từ background: bật Accessibility Service của module để dự phòng.
- Mã OTP dạng 4 số trong đoạn văn dài bị bỏ qua để giảm nhầm lẫn; mã 6 số được ưu tiên.
- Không đọc lịch sử tin nhắn cũ, chỉ xử lý thông báo/SMS mới phát sinh.

## Quyền riêng tư & an toàn

- Toàn bộ xử lý **cục bộ trên máy**, không có code gửi dữ liệu ra mạng, không có `INTERNET` permission.
- OTP là thông tin nhạy cảm: không chia sẻ mã, không cài module lên máy người khác khi chưa được đồng ý.
- `OtpReceiver` được export để process app khác gửi được sang; chỉ dùng trên máy cá nhân. Nếu muốn chặt hơn,
  có thể bỏ nhánh broadcast và chỉ dựa vào ghi clipboard trực tiếp + Accessibility Service.

## Cấu trúc project

```
otp-clipboard-bridge/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml        # metadata xposedmodule/xposedscope
        ├── assets/xposed_init         # com.otpbridge.HookEntry
        ├── java/com/otpbridge/
        │   ├── HookEntry.kt           # entry point IXposedHookLoadPackage
        │   ├── NotificationHook.kt    # hook NotificationManager.notify
        │   ├── OtpParser.kt           # regex + heuristic trích OTP
        │   ├── OtpBus.kt              # điều phối + clipboard + broadcast
        │   ├── ClipboardWriter.kt
        │   ├── SmsReceiver.kt         # fallback SMS
        │   ├── OtpReceiver.kt         # nhận broadcast từ hook
        │   ├── OtpAccessibilityService.kt
        │   └── MainActivity.kt
        └── res/…
```

## Troubleshooting

| Vấn đề | Cách xử lý |
| --- | --- |
| Không có toast khi có tin nhắn | Kiểm tra module đã bật trong LSPosed + đã tick scope + đã force-stop app đích. |
| Có toast nhưng clipboard không đổi | Bật Accessibility Service của module; kiểm tra ROM có chặn clipboard nền. |
| Zalo không nhận | Bật hiển thị nội dung thông báo trong Zalo; kiểm tra scope `com.zing.zalo`. |
| Gmail không nhận | Bật notification preview cho Gmail; scope `com.google.android.gm`. |
| Muốn xem log | LSPosed Manager → Logs, lọc tag `OtpBridge`. |

## Ghi chú phát triển

- Không minify để tránh obfuscate entry point (`isMinifyEnabled = false`).
- Hook dùng `XposedBridge.hookAllMethods` nên bắt mọi overload `notify(...)`.
- Muốn thêm nguồn (Telegram, Messenger…): thêm package vào `res/values/strings.xml` →
  `xposed_scope`, rồi tick scope trong LSPosed. Không cần sửa code vì hook dùng chung pipeline thông báo.
