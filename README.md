# BOAD_HP – Bàn phím BS Việt

Bàn phím Android **tiếng Việt + tiếng Anh** theo phong cách **Black Shark**, viết bằng Java thuần (không có thư viện native) nên chạy được trên máy chỉ hỗ trợ 64-bit như **vivo X200 Pro mini / OriginOS**.

## Tải về
- Bản mới nhất: [`releases/`](releases/) (file `BanPhim_BS_Viet_vX.Y.Z.apk`)
- Thông tin phiên bản cho bộ tự cập nhật: [`update.json`](update.json)

## Tính năng
| Nhóm | Chi tiết |
|---|---|
| Gõ tiếng Việt | Telex / VNI, đặt dấu kiểu mới (hoà) hoặc cũ (hòa), kiểm tra âm tiết hợp lệ |
| Gợi ý kiểu Gboard | 3 ô gợi ý, ô giữa là từ sẽ chèn; gợi ý từ tiếp theo (việt → nam) |
| Tự sửa | Sửa gõ nhầm khi nhấn cách, tự thêm dấu (khong → không), xoá ngay để hoàn tác |
| Học từ | Ghi nhớ từ và cụm từ bạn hay gõ (chỉ lưu trên máy) |
| Giao diện | Black Shark (nguyên bản), Tối đơn giản, Sáng; hiệu ứng tia điện / vòng sáng |
| Tiện ích | Emoji, dán clipboard, vuốt phím cách di chuyển con trỏ, vuốt trái ⌫ xoá từ, giữ phím để chọn dấu/số |
| Cập nhật | Tự kiểm tra bản mới trên GitHub, tải & cài trong app |

## Cài đặt
1. Cài APK, mở app **Bàn phím BS Việt**.
2. Nhấn *1. Bật bàn phím trong Cài đặt* → bật **Bàn phím BS Việt**.
3. Nhấn *2. Chọn làm bàn phím đang dùng*.
4. Lần đầu cập nhật trong app: cho phép *Cài ứng dụng không rõ nguồn* cho Bàn phím BS Việt.

## Cập nhật tự động hoạt động thế nào
- Bàn phím đọc `update.json` (tối đa 6 giờ/lần). Nếu `versionCode` lớn hơn bản đang cài, thanh công cụ hiện nút **⬆ vX.Y.Z**.
- Nhấn nút đó (hoặc mở app → *Cập nhật*) để tải và cài. Từ Android 12, sau lần cập nhật đầu qua app, các lần sau có thể cài không cần hỏi.

## Phát hành bản mới
```bash
KS_FILE_PASS='<mật khẩu giải mã khoá ký>' ./release.sh 1.2.0 "Ghi chú thay đổi"
git add -A && git commit -m "v1.2.0" && git push
```
`release.sh` tăng `versionCode`, build, ký bằng **cùng một khoá** (`signing/release.jks.enc`, mã hoá AES-256), chép APK vào `releases/` và cập nhật `update.json`.
> Mất mật khẩu giải mã = không ký được bản cập nhật cùng chữ ký (máy sẽ phải gỡ bản cũ rồi cài lại).

## Build thủ công
```bash
KEYSTORE=/đường/dẫn/release.jks KS_PASS=... ./build.sh
```
Cần JDK 17+, Python 3, Internet lần đầu (tải apktool, dex2jar, android.jar, uber-apk-signer từ GitHub).

## Cấu trúc
```
src/vn/hp/bskey/   BsIME (dịch vụ bàn phím), KeyboardView (vẽ & hiệu ứng), VnEngine (Telex/VNI),
                   Lexicon (gợi ý/tự sửa), UserDict (học từ), Updater (tự cập nhật), SettingsActivity
proj/              AndroidManifest, tài nguyên, assets (từ điển, phông Quicksand)
tools/BuildDict.java  tạo từ điển từ danh sách tần suất
test/              kiểm thử bộ gõ và từ điển
```

## Nguồn dữ liệu
- Tần suất từ: [hermitdave/FrequencyWords](https://github.com/hermitdave/FrequencyWords) (CC-BY-SA 4.0)
- Từ ghép tiếng Việt: [duyet/vietnamese-wordlist](https://github.com/duyet/vietnamese-wordlist)
- Phông chữ: [Quicksand](https://github.com/google/fonts/tree/main/ofl/quicksand) (OFL)

Giao diện được vẽ lại bằng code theo phong cách Black Shark, không dùng hình ảnh gốc của iFlytek.
