# BOAD_HP – GBOAD HP

**Chủ sở hữu:** Nguyễn Hồ Hoài Phúc (GitHub [HP-wukoong](https://github.com/HP-wukoong)) · © 2026 · Bảo lưu mọi quyền.

Bàn phím Android **tiếng Việt + tiếng Anh** theo phong cách **Black Shark**, viết bằng Java thuần (không có thư viện native) nên chạy được trên máy chỉ hỗ trợ 64-bit như **vivo X200 Pro mini / OriginOS**.

## Tải về
- Bản mới nhất: trang [Releases](https://github.com/HP-wukoong/BOAD_HP/releases/latest) hoặc thư mục [`releases/`](releases/)
- Thông tin phiên bản cho bộ tự cập nhật: [`update.json`](update.json)

## Tính năng
| Nhóm | Chi tiết |
|---|---|
| Gõ tiếng Việt | Telex / VNI, đặt dấu kiểu mới (hoà) hoặc cũ (hòa), kiểm tra âm tiết hợp lệ |
| Gợi ý kiểu Gboard | 3 ô gợi ý, ô giữa là từ sẽ chèn; gợi ý từ tiếp theo (việt → nam) |
| Tự sửa | Sửa gõ nhầm khi nhấn cách, tự thêm dấu (khong → không), xoá ngay để hoàn tác |
| Học từ | Ghi nhớ từ và cụm từ bạn hay gõ (chỉ lưu trên máy) |
| Giao diện | Phong cách Black Shark, Tối đơn giản, Sáng; phông Comfortaa + Orbitron |
| Hiệu ứng | Mở bàn phím (lõi năng lượng → mở cửa), nhấn phím chữ: vòng điện + tia sét; phím số/chức năng: vòng sáng |
| Bố cục | Bàn phím nổi (kéo để di chuyển), kéo chỉnh chiều cao 70–140% |
| Tiện ích | Emoji, dán clipboard, vuốt phím cách di chuyển con trỏ, vuốt trái ⌫ xoá từ, giữ phím để chọn dấu/số |
| Cập nhật | Tự kiểm tra bản mới trên GitHub, tải & cài trong app |

## Cài đặt
1. Cài APK, mở app **GBOAD HP**.
2. Nhấn *1. Bật bàn phím trong Cài đặt* → bật **GBOAD HP**.
3. Nhấn *2. Chọn làm bàn phím đang dùng*.
4. Lần đầu cập nhật trong app: cho phép *Cài ứng dụng không rõ nguồn* cho GBOAD HP.

## Cập nhật tự động hoạt động thế nào
- Bàn phím đọc `update.json` (tối đa 6 giờ/lần). Nếu `versionCode` lớn hơn bản đang cài, thanh công cụ hiện nút **⬆ vX.Y.Z**.
- Nhấn nút đó (hoặc mở app → *Cập nhật*) để tải và cài. Từ Android 12, sau lần cập nhật đầu qua app, các lần sau có thể cài không cần hỏi.

## Phát hành bản mới
```bash
KS_FILE_PASS='<mật khẩu giải mã khoá ký>' ./release.sh 1.2.0 "Ghi chú thay đổi"
git add -A && git commit -m "v1.2.0" && git push
```
Khi push, GitHub Actions (`.github/workflows/release.yml`) tự tạo **GitHub Release** `vX.Y.Z` kèm APK.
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
- Phông chữ: [Comfortaa](https://github.com/google/fonts/tree/main/ofl/comfortaa), [Orbitron](https://github.com/google/fonts/tree/main/ofl/orbitron) (OFL)

Giao diện được vẽ lại bằng code theo phong cách Black Shark, không dùng hình ảnh gốc của iFlytek.

## Ghi công
- Nút, công tắc và hiệu ứng anime trong Cài đặt / hiệu ứng nhấn "Sakuga" chuyển thể từ [Sakuga VFX](https://github.com/finktheartist/sakuga-vfx) của Justin Finkelman — giấy phép MIT.
- Nhận dạng giọng nói ngoại tuyến: [Vosk](https://github.com/alphacep/vosk-api) (Apache-2.0) + mô hình `vosk-model-small-vn-0.4` (tải về máy khi người dùng bấm), gọi qua [JNA](https://github.com/java-native-access/jna) (Apache-2.0).

## Bản quyền
© 2026 **Nguyễn Hồ Hoài Phúc**. Bảo lưu mọi quyền. Ứng dụng, mã nguồn, giao diện AKUMA và tài nguyên đi kèm thuộc sở hữu của tác giả; không sao chép, phân phối lại hoặc sử dụng thương mại khi chưa có sự đồng ý bằng văn bản. Xem [LICENSE](LICENSE).

## Đếm lượt tải (chủ sở hữu)
Mỗi máy được tính 1 lần (mã máy băm một chiều, không thu thập thông tin cá nhân) vào Firebase Realtime Database; địa chỉ đặt ở trường `statsDb` trong `update.json`, luật bảo mật ở [`firebase.rules.json`](firebase.rules.json). Xem số liệu: mở app → thẻ *Cập nhật* → **giữ lâu dòng "© … Chủ sở hữu"** → nhập mã PIN.

## Ghi công
- Emoji 3D: [Fluent Emoji](https://github.com/microsoft/fluentui-emoji) © Microsoft, giấy phép MIT (xem `proj/assets/emoji3d/LICENSE.txt`).
- Dữ liệu ngôn ngữ (`proj/assets/vi_lm.bin`, `proj/assets/vi_nn.bin`): thống kê và mô hình học từ [Wikipedia tiếng Việt](https://vi.wikipedia.org) cùng Wikisource, Wikiquote, Wikivoyage, Wikibooks tiếng Việt (bản dump 29/12/2025), giấy phép [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Hai tệp dữ liệu này được phát hành theo cùng giấy phép CC BY-SA 4.0; công cụ dựng lại nằm ở `tools/lm/`.
- Font chữ trên phím (`proj/assets/kfonts/`): Roboto, Playfair Display, Dancing Script, Pacifico, Lobster, Great Vibes (Google Fonts) và Pecita (Philippe Cochy) — giấy phép [SIL Open Font License 1.1](proj/assets/kfonts/OFL.txt), đã rút gọn bộ ký tự Latin + tiếng Việt.
