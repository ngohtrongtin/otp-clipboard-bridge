# OTP Clipboard Bridge (LSPosed module)

Module LSPosed tự dùng: khi có **mã OTP** trong thông báo của **Gmail**, **Zalo**, **Telegram**, **WhatsApp**, **Tin nhắn Google/SMS**, module sẽ đọc toàn bộ nội dung, **phân biệt OTP thật với tin nhắn thường**, rồi tự **copy mã vào clipboard** để Gboard hiện gợi ý dán nhanh.

> Chỉ dùng cho thiết bị của chính bạn và các tài khoản bạn được phép truy cập.

## Cách hoạt động

1. **Hook thông báo** — Module hook `android.app.NotificationManager.notify()` **bên trong tiến trình** của từng app được chọn trong LSPosed. Mọi app khi có tin nhắn/mail mới đều phải post notification, nên cách này không phụ thuộc vào class bị obfuscate.
2. **Đọc TOÀN BỘ nội dung** (`NotificationText.kt`):
   - `EXTRA_TITLE`, `EXTRA_TEXT`, `EXTRA_BIG_TEXT`, `EXTRA_SUB_TEXT`, `EXTRA_SUMMARY_TEXT`, `EXTRA_INFO_TEXT`, `EXTRA_TITLE_BIG`, `EXTRA_CONVERSATION_TITLE`.
   - `EXTRA_TEXT_LINES` (InboxStyle), `EXTRA_REMOTE_INPUT_HISTORY`.
   - **MessagingStyle**: mọi tin nhắn trong hội thoại (WhatsApp/Telegram/Zalo).
   - **Historic messages** (`android.messages.historic`) và **wearable pages**.
   - **Quét toàn bộ extras**, kể cả khóa riêng do app tự đặt.
   - **RemoteViews**: bắt `setTextViewText()`/`setCharSequence()` trong 5 giây gần notify — đây là phần quan trọng để lấy nội dung email **Gmail** khi mã chỉ nằm trong layout thông báo, không nằm trong extras.
3. **Chấm điểm OTP** (`OtpParser.kt`) thay vì chỉ tìm từ khóa:
   - Quét **mọi dòng**, không bỏ qua dòng không có từ khóa (lỗi bản cũ khiến mã trong body email bị trượt).
   - **+ điểm mạnh** cho `OTP`, `verification code`, `login code`, `mã xác thực`, `mã OTP`, `passcode`, `do not share / đừng chia sẻ`, tên dịch vụ (`TikTok`, `Google`, `WhatsApp`, `Telegram`, ngân hàng…).
   - **+ điểm** cho định dạng 6 số, mã chữ+số, mã tách nhóm `482 913` / `48-29-13`.
   - **− điểm mạnh** nếu gần `đơn hàng`, `giá`, `VND`, `%`, `khuyến mãi`, `coupon`, `tracking`, `giao dịch`, `số dư`, `hóa đơn`, `ticket`, `booking`, `points`…
   - Ngưỡng riêng theo nguồn: Gmail/SMS dễ hơn, Telegram/WhatsApp/Zalo **chặt hơn** để không copy nhầm tin chat thường.
   - Kết quả: tin thường như "Đơn hàng 123456…" hay "Mai đi cà phê… số 123456" bị **bỏ qua**.
4. **Ghi clipboard** — Hook chạy trong app đang foreground nên `ClipboardManager.setPrimaryClip()` hợp lệ trên Android 10+. Nếu thất bại, broadcast sang receiver của module; Accessibility Service là đường dự phòng.
5. **SMS fallback** — Module tự đăng ký `SMS_RECEIVED` (quyền `RECEIVE_SMS`).

## Nguồn hỗ trợ (scope)

| Package | Ứng dụng |
| --- | --- |
| `com.google.android.gm` | Gmail |
| `com.zing.zalo` | Zalo |
| `com.google.android.apps.messaging` | Tin nhắn Google |
| `org.telegram.messenger` | Telegram |
| `org.telegram.messenger.web` / `org.telegram.plus` | Telegram Web / Telegram X |
| `com.whatsapp` | WhatsApp |
| `com.whatsapp.w4b` | WhatsApp Business |
| `com.android.mms`, `com.samsung.android.messaging` | SMS hệ thống / Samsung |

Danh sách đầy đủ nằm ở `app/src/main/res/values/strings.xml` → `xposed_scope`.

## Build

### GitHub Actions (khuyến nghị)

1. Push project lên repo GitHub.
2. Tab **Actions** → **Build APK** → **Run workflow**.
3. Tải artifact `otp-clipboard-bridge-debug`, hoặc tải file `.apk` trực tiếp ở tab **Releases** (bản mới nhất do workflow tạo).

### Android Studio

Mở thư mục project → **Build → Build APK(s)**. APK ở `app/build/outputs/apk/debug/app-debug.apk`.

### Dòng lệnh

```bash
cd otp-clipboard-bridge
./gradlew assembleDebug
```

## Cài đặt & cấu hình

1. Cài APK (bật “Cài từ nguồn không xác định” nếu được hỏi).
2. **LSPosed Manager → Modules** → bật **OTP Clipboard Bridge**.
3.Tick scope các app ở bảng trên (đặc biệt tick `com.google.android.gm` nếu lấy mã từ email).
4. **Force-stop** app đích rồi mở lại (bắt buộc để hook nạp).
5. Mở app module:
   - **Cấp quyền đọc SMS** nếu dùng fallback SMS.
   - **Test parser + copy clipboard** — màn hình hiện kết quả cho cả mẫu có OTP lẫn tin thường; dòng nào bị `bỏ qua` là parser đã chặn đúng.
   - Bật **Accessibility** nếu clipboard không đổi khi app chạy nền.

## Lưu ý riêng với Gmail / TikTok

- Gmail thường **không đưa toàn bộ body email vào extras**. Module đã thêm bắt text từ RemoteViews, nhưng nếu Gmail được cấu hình ẩn preview thì vẫn không có gì để đọc. Hãy bật **hiển thị nội dung thông báo / preview** cho Gmail.
- Với email dạng `TikTok\nNew login\n…739204…`, module vẫn bắt được vì quét mọi dòng và cộng điểm khi từ khóa nằm ở tiêu đề.
- Nếu vẫn không có toast: vào **LSPosed → Logs**, lọc `OtpBridge`, xem dòng `code=… source=com.google.android.gm copied=…`.

## Giới hạn

- Không đọc lịch sử tin nhắn/email cũ — chỉ xử lý notification/SMS mới phát sinh.
- Ẩn nội dung thông báo ở app nào thì app đó không lấy được mã.
- Một số ROM chặn clipboard nền → bật Accessibility Service.
- Mã ngắn 4 số chỉ nhận khi có từ khóa OTP rõ ràng (tránh nhầm năm, giá, số trang).
- Chat Telegram/WhatsApp có ngưỡng cao hơn; nếu bạn gửi OTP dạng tin nhắn trần không có chữ “code/OTP/mã”, module sẽ bỏ qua để tránh copy nhầm số điện thoại/đơn hàng.

## Troubleshooting

| Vấn đề | Cách xử lý |
| --- | --- |
| Không có toast | Kiểm tra module bật + tick scope + force-stop app đích. Với Gmail: bật preview nội dung. |
| Có toast nhưng clipboard không đổi | Bật Accessibility Service của module. |
| Zalo/Telegram/WhatsApp không nhận | Bật hiển thị nội dung thông báo; kiểm tra đúng package scope; cài lại app bản có scope mới. |
| Bị copy nhầm số đơn hàng | Báo mình nội dung cụ thể để thêm từ khóa loại vào `negativeRegex`. |
| Xem log | LSPosed Manager → Logs, lọc `OtpBridge`. |

## Quyền riêng tư & an toàn

- Toàn bộ xử lý **cục bộ**, không có code gửi dữ liệu ra mạng, **không có quyền INTERNET**.
- OTP là thông tin nhạy cảm: không chia sẻ mã, không cài module lên máy người khác khi chưa được đồng ý.
- `OtpReceiver` được export để process app khác gửi sang; chỉ dùng trên máy cá nhân.
- Bản build là **debug**, không minify để giữ nguyên entry point Xposed.

## Cấu trúc chính

```
app/src/main/java/com/otpbridge/
├── HookEntry.kt              # IXposedHookLoadPackage
├── NotificationHook.kt       # hook NotificationManager + RemoteViews
├── NotificationText.kt       # đọc mọi nguồn text trong notification
├── RemoteViewsText.kt        # đệm text RemoteViews (Gmail)
├── OtpParser.kt              # chấm điểm / phân biệt OTP vs tin thường
├── OtpBus.kt                 # clipboard + broadcast + dedupe
├── ClipboardWriter.kt
├── SmsReceiver.kt
├── OtpReceiver.kt
├── OtpAccessibilityService.kt
└── MainActivity.kt           # cấp quyền + self-test
```
