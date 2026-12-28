# OTP Clipboard Bridge (LSPosed module)

Module LSPosed tự dùng: khi có **mã OTP** trong thông báo của **Gmail**, **Zalo**, **Telegram**, **WhatsApp**, **Tin nhắn Google/SMS**, module trích text của notification, **phân biệt OTP với tin nhắn thường**, rồi copy mã vào clipboard để Gboard hiện gợi ý dán nhanh.

> Chỉ dùng cho thiết bị của chính bạn và các tài khoản bạn được phép truy cập.

## Cách hoạt động

1. **Hook thông báo** — Module hook `android.app.NotificationManager.notify()` **bên trong tiến trình** của từng app được chọn trong LSPosed. Mọi app khi có tin nhắn/mail mới đều phải post notification, nên cách này không phụ thuộc vào class bị obfuscate.
2. **Thu thập text notification** (`NotificationText.kt`):
   - `EXTRA_TITLE`, `EXTRA_TEXT`, `EXTRA_BIG_TEXT`, `EXTRA_SUB_TEXT`, `EXTRA_SUMMARY_TEXT`, `EXTRA_INFO_TEXT`, `EXTRA_TITLE_BIG`, `EXTRA_CONVERSATION_TITLE`.
   - Dòng cuối của `EXTRA_TEXT_LINES` (InboxStyle), tin nhắn mới nhất của **MessagingStyle**, và wearable pages.
   - Quét extras riêng của app, bỏ qua bundle tin nhắn lịch sử và remote input history.
   - **Quét toàn bộ extras**, kể cả khóa riêng do app tự đặt.
   - **RemoteViews**: bắt `setTextViewText()`/`setCharSequence()` trong cửa sổ 2 giây; text được xóa khỏi bộ đệm sau notification kế tiếp.
3. **Chấm điểm OTP** (`OtpParser.kt`) thay vì chỉ tìm từ khóa:
   - Quét **mọi dòng**, không bỏ qua dòng không có từ khóa (lỗi bản cũ khiến mã trong body email bị trượt).
   - **+ điểm mạnh** cho `OTP`, `verification code`, `login code`, `mã xác thực`, `mã OTP`, `passcode`, `do not share / đừng chia sẻ`, tên dịch vụ (`TikTok`, `Google`, `WhatsApp`, `Telegram`, ngân hàng…).
   - **+ điểm** cho định dạng 6 số, mã chữ+số, mã tách nhóm `482 913` / `48-29-13`.
   - **− điểm mạnh** nếu gần `đơn hàng`, `giá`, `VND`, `%`, `khuyến mãi`, `coupon`, `tracking`, `giao dịch`, `số dư`, `hóa đơn`, `ticket`, `booking`, `points`…
   - Ngưỡng riêng theo nguồn: Gmail/SMS dễ hơn, Telegram/WhatsApp/Zalo **chặt hơn** để không copy nhầm tin chat thường.
   - Kết quả: tin thường như "Đơn hàng 123456…" hay "Mai đi cà phê… số 123456" bị **bỏ qua**.
4. **Ghi clipboard** — Clip được đánh dấu là dữ liệu nhạy cảm. Nếu ghi trực tiếp thất bại, hook gọi provider nội bộ; provider kiểm tra UID của app gọi khớp với package nguồn. Accessibility Service được thử trước bước relay khi sẵn sàng.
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

1. Push lên `main`/`master`, hoặc mở tab **Actions** → **Build APK** → **Run workflow**.
2. Workflow chạy unit tests rồi build artifact `otp-clipboard-bridge-debug`.
3. Khi chạy thủ công, chỉ chọn `publish_debug_release` nếu muốn tạo GitHub Release thủ công.

Workflow chạy parser unit tests trước khi build APK.

### Android Studio

Mở thư mục project → **Build → Build APK(s)**. APK ở `app/build/outputs/apk/debug/app-debug.apk`.

### Dòng lệnh

```bash
cd otp-clipboard-bridge
./gradlew assembleDebug
```

Chạy parser unit tests riêng:

```bash
./gradlew testDebugUnitTest
```

## Cài đặt & cấu hình

1. Cài APK (bật “Cài từ nguồn không xác định” nếu được hỏi).
2. **LSPosed Manager → Modules** → bật **OTP Clipboard Bridge**.
3. Tick scope các app ở bảng trên (đặc biệt tick `com.google.android.gm` nếu lấy mã từ email).
4. **Force-stop** app đích rồi mở lại (bắt buộc để hook nạp).
5. Mở app module:
   - **Cấp quyền đọc SMS** nếu dùng fallback SMS.
- **Test parser + copy clipboard** — màn hình hiện kết quả cho các mẫu có OTP, tin thường và mã tham chiếu; kết quả dùng ngưỡng riêng theo nguồn.
   - Bật **Accessibility** nếu clipboard không đổi khi app chạy nền.

## Lưu ý riêng với Gmail / TikTok

- Gmail thường **không đưa toàn bộ body email vào extras**. Module đã thêm bắt text từ RemoteViews, nhưng nếu Gmail được cấu hình ẩn preview thì vẫn không có gì để đọc. Hãy bật **hiển thị nội dung thông báo / preview** cho Gmail.
- Với email dạng `TikTok\nNew login\n…739204…`, module vẫn bắt được vì quét mọi dòng và cộng điểm khi từ khóa nằm ở tiêu đề.
- Log chỉ ghi trạng thái và package nguồn, không ghi mã OTP. Trên Android 13+, hệ thống hiện feedback clipboard và app không tạo thêm Toast.

## Giới hạn

- Chỉ xử lý notification/SMS mới phát sinh; từ MessagingStyle chỉ lấy tin nhắn mới nhất và không đọc `android.messages.historic`.
- Ẩn nội dung thông báo ở app nào thì app đó không lấy được mã.
- Một số ROM chặn clipboard nền → bật Accessibility Service.
- Mã ngắn 4 số chỉ nhận khi có từ khóa OTP rõ ràng (tránh nhầm năm, giá, số trang).
- Chat Telegram/WhatsApp có ngưỡng cao hơn; nếu bạn gửi OTP dạng tin nhắn trần không có chữ “code/OTP/mã”, module sẽ bỏ qua để tránh copy nhầm số điện thoại/đơn hàng.

## Troubleshooting

| Vấn đề | Cách xử lý |
| --- | --- |
| Không có toast | Kiểm tra module bật + tick scope + force-stop app đích. Với Gmail: bật preview nội dung. |
| Không thấy xác nhận copy | Kiểm tra clipboard; Android 13+ dùng thông báo hệ thống. Nếu ROM chặn ghi nền, bật Accessibility Service. |
| Zalo/Telegram/WhatsApp không nhận | Bật hiển thị nội dung thông báo; kiểm tra đúng package scope; cài lại app bản có scope mới. |
| Bị copy nhầm số đơn hàng | Báo mình nội dung cụ thể để thêm từ khóa loại vào `negativeRegex`. |
| Xem log | LSPosed Manager → Logs, lọc `OtpBridge`. |

## Quyền riêng tư & an toàn

- Toàn bộ xử lý **cục bộ**, không có code gửi dữ liệu ra mạng, **không có quyền INTERNET**.
- OTP là thông tin nhạy cảm: không chia sẻ mã, không cài module lên máy người khác khi chưa được đồng ý.
- Provider IPC chỉ nhận yêu cầu từ UID có package trùng với nguồn notification nằm trong scope; không nhận mã từ app không thuộc scope.
- Clipboard được đánh dấu nhạy cảm để hệ thống che preview trên Android 13+; dữ liệu vẫn nằm trong clipboard để người dùng paste.
- APK hiện là **debug build**. CI không cấu hình khóa ký release ổn định; cài đè có thể bị từ chối nếu signer của bản mới khác. Chỉ gỡ/cài lại khi đã chấp nhận mất cấu hình app; muốn phát hành cập nhật ổn định cần cấu hình khóa ký riêng.

## Cấu trúc chính

```
app/src/main/java/com/otpbridge/
├── HookEntry.kt              # IXposedHookLoadPackage
├── NotificationHook.kt       # hook NotificationManager + RemoteViews
├── NotificationText.kt       # đọc mọi nguồn text trong notification
├── RemoteViewsText.kt        # đệm text RemoteViews (Gmail)
├── OtpParser.kt              # chấm điểm / phân biệt OTP vs tin thường
├── OtpBus.kt                 # clipboard + provider relay + dedupe
├── ClipboardWriter.kt
├── SmsReceiver.kt
├── OtpBridgeProvider.kt      # xác minh UID caller trước khi relay
├── OtpAccessibilityService.kt
└── MainActivity.kt           # cấp quyền + self-test
```

## Kiểm tra tương thích

Xem [COMPATIBILITY.md](COMPATIBILITY.md) để biết điều kiện LSPosed, checklist cài đặt và ma trận Android/thiết bị đã kiểm tra.
