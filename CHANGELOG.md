# Nhật ký thay đổi

## v1.3.0 (code 4) – 2026-11-29
- Đổi sang **bộ phím HP** (ảnh): nền bàn phím, khuôn phím, chữ phát sáng, nhãn chức năng (123, #+=, VI/EN, Gửi/Tìm/Đi/Tiếp/Xong, Tiếng Việt/English) lấy từ bộ BoPhim_HP, đặt đúng toạ độ `toa_do_phim.json`.
- Phím nhấn: khuôn phím sáng xanh + chữ đổi vàng, giữ hiệu ứng vòng điện/tia sét.
- **Màn mở bàn phím mới** theo ảnh HOAI PHUC: tối → lõi năng lượng xanh dương bật sáng, rung điện, hơi nước ở hai vòi → cửa tách đôi tại đường nối giữa → phím sáng dần.
- Trang số/ký hiệu dùng khuôn phím của bộ HP; phông gợi ý Lexend.
- Giao diện mới mặc định; vẫn chọn được Black Shark (vẽ), Tối đơn giản, Sáng.

## v1.2.0 (code 3) – 2026-11-29
- Hiệu ứng **mở bàn phím** (~1 giây): nắp máy tối → lõi năng lượng sáng vàng, hơi nước phụt hai bên → chuyển xanh, vòng điện → nhiệt đỏ hai bên → cửa tách đôi mở → phím hiện vạch vàng, phím SPACE trượt lên → chữ sáng xanh. Chạm để bỏ qua.
- Hiệu ứng nhấn làm lại theo từng khung hình video: mặt phím chuyển xanh + chữ vàng, hai cung xanh dương → vòng cyan → vòng điện, tia sét vàng chanh trong vòng, bức xạ ngang/dọc, hạt bụi tan (phím chữ); phím số/chức năng chỉ vòng sáng.
- Phông chữ phím **Comfortaa** (giống mẫu), chữ kỹ thuật **Orbitron** (SPACE, nhãn).
- **Bàn phím nổi**: kéo thanh trên cùng để di chuyển, chạm đúp để neo lại.
- **Kéo chỉnh chiều cao** 70–140%: biểu tượng ↕ trên thanh công cụ.
- Tự tạo GitHub Release mỗi khi có APK mới (GitHub Actions).

## v1.1.0 (code 2) – 2026-11-29
- Giao diện **Black Shark**: nền cơ khí (bánh răng, vòng tròn trung tâm, khung kim loại, vạch cảnh báo, bảng tên BLACK SHARK), phím vát góc viền kim loại, chữ xanh phát sáng, phím cách `‹ SPACE ›`, thanh công cụ có nút bát giác.
- Hiệu ứng nhấn: tia điện xanh (phím chữ) + vòng sáng (phím chức năng/số), chọn được trong cài đặt.
- Bàn phím số kiểu Black Shark (cột ký hiệu trái, số 3×3, xoá/cách/enter bên phải).
- Gợi ý từ kiểu Gboard (3 ô, ô giữa là từ sẽ chèn khi nhấn cách), gợi ý từ tiếp theo.
- Tự sửa lỗi chính tả khi nhấn cách, tự thêm dấu cho từ gõ không dấu (khong → không), xoá ngay sau đó để hoàn tác.
- Tự nhận ra từ tiếng Anh khi đang gõ Telex (text → giữ "text").
- Học từ của người dùng (lưu trên máy, xoá được trong cài đặt).
- Tiếng Anh cũng có gợi ý + tự sửa.
- Tự kiểm tra bản mới trên GitHub, tải và cài ngay trong app.

## v1.0 (code 1)
- Bàn phím Java thuần (chạy máy 64-bit), Telex/VNI, emoji, clipboard, vuốt phím cách di chuyển con trỏ.
