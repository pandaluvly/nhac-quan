# Nhạc quán

App Android nhỏ phát nhạc nền cho quán. Bật máy là có nhạc, và nhiều máy phát cùng bài, cùng giây mà không cần mạng.

[English](README.md)

## App làm gì

- Tự phát khi máy khởi động, chạy tới khi tắt máy.
- Phát theo lịch cố định như đài radio. Mỗi ngày đúng 06:00 (giờ máy) bắt đầu lại từ bài 1, phát theo thứ tự tên file, hết thì quay vòng. Máy bật lúc 14:07 sẽ vào đúng chỗ lịch đang chạy tới.
- Hai máy có cùng bộ file và đúng giờ thì phát khớp nhau, dù không hề liên lạc với nhau. Mỗi phút app so vị trí đang phát với lịch, lệch quá 1,5 giây thì chỉnh lại.
- Không có màn hình. Thông báo có một nút Dừng hoặc Phát. Bấm Phát thì nhạc về đúng chỗ theo lịch, không phải chỗ vừa dừng.

App không phát trực tuyến, không tải nhạc, không đổi âm lượng máy và không có chỗ sửa danh sách phát. Giờ bắt đầu là một hằng số trong [`Schedule.kt`](app/src/main/java/io/pandify/nhacquan/Schedule.kt).

Chúng tôi đang dùng app này trên máy bán hàng Android ở quán của mình. Repo không kèm nhạc; bạn dùng file mà mình có quyền phát nơi công cộng.

## Cần có

- Máy Android 10 trở lên.
- JDK 17, Android SDK (platform 35), lệnh `adb`.
- Để chạy các script: macOS (script dùng `stat` kiểu BSD); riêng `ghep-album.sh` cần `ffmpeg` có `libmp3lame`.

## Build và cài

```bash
./gradlew :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell pm grant io.pandify.nhacquan android.permission.POST_NOTIFICATIONS   # Android 13 trở lên
adb shell am start -n io.pandify.nhacquan/.StartActivity
```

Mở app một lần trước khi chép nhạc. Thư mục nhạc phải do chính app tạo; nếu `adb` tạo thì app không đọc được file.

```bash
adb push "01 Buổi sáng.mp3" /sdcard/Android/data/io.pandify.nhacquan/files/nhac/
adb shell am start -n io.pandify.nhacquan/.StartActivity
```

Đúng thì bạn nghe thấy nhạc, và thông báo hiện tên file (đã bỏ số ở đầu). App đọc `m4a`, `mp3`, `aac`, `ogg`, `opus`, `flac`, `wav`, và xem lại thư mục mỗi phút.

Bản release ký bằng khoá debug của máy đã build. APK build ở máy khác sẽ không cài đè lên được. Nếu định phát hành app, bạn hãy dùng khoá ký riêng.

## Script

| Script | Việc |
|---|---|
| `scripts/ghep-album.sh <thư mục album> <file ra .mp3> [LUFS]` | Ghép một album thành một file MP3 320 kbps liền mạch, các bài to bằng nhau (mặc định -18 LUFS). Đặt biến `BO` là regex tên bài muốn bỏ. |
| `scripts/doi-nhac.sh <ip:5555> <thư mục>` | Đổi nhạc trên một máy. Nhạc cũ vẫn phát tới khi file mới chép đủ và đúng dung lượng. Chỉ nhận MP3. |
| `scripts/day-nhac.sh <serial> <thư mục>` | Cách đơn giản hơn: xoá nhạc cũ trước, nên máy im lặng trong lúc chép. |
| `scripts/cai-may.sh <ip:5555> <thư mục>` | Cài máy mới: cài cả hai app (nhớ build thêm `:canh`), chép nhạc, rớt mạng thì tự thử lại. |

Muốn biết các máy có khớp nhau không, so độ lệch trong log:

```bash
adb logcat -s NhacQuan:I | grep 'kiểm lịch'
```

## Tuỳ chọn: app canh

`:canh` là app thứ hai, mở lại trình phát khi nó bị tắt hẳn. App kiểm 15 phút một lần, và 90 giây sau khi bật máy. Nếu bạn bấm Dừng trên thông báo thì app canh không đụng tới.

App canh nối vào adb của chính máy ở `127.0.0.1:5555`, nên chỉ chạy được khi cổng đó đã mở sẵn và không đòi khoá. Để máy như vậy trong mạng bạn không kiểm soát là nguy hiểm. Đọc [SECURITY.md](SECURITY.md) trước khi cài. Đa số máy không mở cổng này, và trình phát vẫn chạy bình thường khi không có app canh.

```bash
./gradlew :canh:assembleRelease
adb install -r canh/build/outputs/apk/release/canh-release.apk
adb shell am start -n io.pandify.nhaccanh/.ArmActivity   # chạy một lần để lên lịch kiểm
```

## Lỗi hay gặp

- **Thông báo ghi “Chưa có file nhạc”.** Thư mục trống, hoặc do `adb` tạo. Trường hợp sau thì xoá `/sdcard/Android/data/io.pandify.nhacquan`, mở app rồi chép lại.
- **Hai máy phát khác nhau.** Kiểm hai máy có đúng cùng bộ file không, và đã bật ngày giờ tự động chưa.
- **Tua không chính xác.** Dùng MP3 bitrate cố định (CBR). `ghep-album.sh` xuất ra loại này.

## Góp ý

Gặp lỗi thì mở issue. Lỗ hổng bảo mật thì làm theo [SECURITY.md](SECURITY.md).

## Giấy phép

Apache-2.0. © 2026 Panda (Pandify). Khi phân phối lại, bạn giữ nguyên file [NOTICE](NOTICE). App canh dùng [dadb](https://github.com/mobile-dev-inc/dadb) (Apache-2.0).
