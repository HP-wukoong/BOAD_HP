# Nhật ký thay đổi

## v3.10.0 — Chọn font chữ trên phím
- Cài đặt → Bàn phím → "Font chữ trên phím": Mặc định, Roboto, Playfair Display, Dancing Script, Pacifico, Lobster, Great Vibes, Pecita (đều đủ tiếng Việt, giấy phép mở OFL), có dòng xem trước "Aa Ăê Ơư 123" bằng chính font đó.
- Nút "＋ Thêm font từ máy (.ttf / .otf)": chép font của bạn vào app (ví dụ các font SVN-/1FTV bạn đã có), tự kiểm tra font có đủ chữ Việt + số không; nhấn giữ để xoá.
- Chữ và số luôn vừa khít trong ô phím với mọi font: đo nét chữ thật rồi thu phóng (≤58% ngang, ≤46% dọc), căn giữa theo nét chữ nên font viết tay có đuôi dài vẫn nằm gọn; giữ hiệu ứng phát sáng xanh / vàng khi nhấn.

## v3.9.3
- Đổi lại vị trí 2 khung theo đúng chỉ dẫn: khung "THE LEFT" (vạch vàng bên trái) cho dấu phẩy; khung còn lại cho dấu chấm, chữ lật ngược được viết lại thành "THE RIGHT".

## v3.9.2
- Khung mới cho phím dấu phẩy và dấu chấm theo thiết kế của chủ sở hữu. Sửa chữ trên khung cho đúng phía: phím bên trái (dấu phẩy) ghi "THE LEFT" (chữ gốc bị lật ngược đã được viết lại), phím bên phải (dấu chấm) ghi "THE RIGHT".

## v3.9.1
- Dùng bộ khung do chủ sở hữu thiết kế: "Nút đơn trái/phải" làm nền cho nút VI và nút ẩn bàn phím trên thanh công cụ; "Nút kết hợp trái/phải" làm tấm giáp cho cụm Shift + 2 nút dưới và Xoá + 2 nút dưới.
- Tấm giáp chữ L co giãn kiểu cắt lưới 5×5: góc vát, bậc thang, đèn đỏ, đinh vít, tem mã vạch giữ nguyên chi tiết; chỉ phần thân trơn được kéo theo kích thước phím.

## v3.9.0 — Nền mới + chỉnh bố cục toàn bàn phím
- Thay ảnh nền AKUMA bằng nền mới do chủ sở hữu thiết kế (không in sẵn khung phím).
- Mọi phím tự mang khung riêng (co giãn 9 mảnh) + icon riêng đặt trên nền; phím chữ dùng khung kim loại tách nền trong suốt.
- 2 cụm Shift + 2 nút dưới (trái) và Xoá + 2 nút dưới (phải) được vẽ thành 1 tấm giáp liền khối hình chữ L, viền kim loại nhiều lớp + vạch vàng; tự co giãn theo độ rộng/chiều cao phím.
- Chế độ chỉnh bố cục áp dụng cho cả 4 hàng: giữ yên phím bất kỳ 3 giây → kéo vạch ‖ giữa 2 phím để đổi độ rộng (mọi hàng), kéo ⇕ để đổi chiều cao từng hàng, kéo phím hàng dưới để đổi chỗ. Nút Huỷ / ↺ Gốc / ✓ Xong nằm trên thanh công cụ.
- Kéo chiều cao dùng toạ độ màn hình nên không còn bị "giật lùi" khi bàn phím cao lên.

## v3.8.2
- Hàng dưới (khi đã tự chỉnh): 2 cụm hai bên trở lại liền khối như thiết kế gốc — Shift + nút 1 + nút 2 (trái) và Xoá + nút 3 + Enter (phải) nằm chung tấm giáp của ảnh nền, không còn vẽ khung rời cho từng nút. Chỉ dấu phẩy, SPACE, dấu chấm mang khung riêng.

## v3.8.1
- Hàng phím dưới (khi đã tự chỉnh) không còn tách biệt: thay khay nền trơn bằng đúng nền gốc của bàn phím (giữ 2 tấm giáp bên, ray kim loại, hoạ tiết máy), chỉ xoá 3 khung in sẵn ở giữa; mỗi phím vẫn mang khung riêng + icon riêng đặt trên nền.

## v3.8.0 — Bộ não tiếng Việt mới (offline)
- Mô hình ngôn ngữ 3 âm tiết (Phương án A, 12 MB) học từ 291 triệu âm tiết Wikipedia / Wikisource / Wikiquote / Wikivoyage / Wikibooks tiếng Việt (CC BY-SA 4.0), có ưu tiên từ ngữ nhắn tin hằng ngày.
- Tự thêm dấu theo ngữ cảnh khi gõ liền không dấu: "mai minh di choi nhe" → "mai mình đi chơi nhé"; từ gõ sau tự sửa lại 1–4 từ gõ trước (Viterbi). Đo trên câu nhắn tin mẫu: ~96% từ đúng; trên văn bản lạ (chưa học): ~92%.
- Mô hình nơ-ron nhỏ (GRU 2 chiều, 3,6 MB, chạy offline) đọc cả câu để chấm điểm từng cách đặt dấu, kết hợp với mô hình 3 âm tiết.
- Đoán từ tiếp theo theo 2 từ trước (kể cả đầu câu); gợi ý khi gõ được xếp theo độ hợp ngữ cảnh.
- Gõ có dấu như bình thường thì không bị can thiệp; xoá ngay sau khi tự sửa để hoàn tác như cũ.

## v3.7.0 — Hàng phím dưới tự chỉnh + vùng chạm thích ứng
- Giữ yên một phím ở hàng dưới cùng 3 giây → chế độ chỉnh (phím lắc nhẹ): kéo phím để đổi chỗ, kéo vạch ‖ giữa 2 phím để đổi độ rộng, kéo ⇕ ở mép trên để đổi chiều cao cả hàng. Nút Huỷ / ↺ Mặc định / ✓ Xong. Màn dọc và ngang lưu riêng, có trong file sao lưu.
- Giao diện AKUMA: khi đã chỉnh, mỗi phím mang khung riêng co giãn 9 mảnh (giữ nguyên góc vát), icon phóng theo phím và giữ đúng tỉ lệ; khay nền phía dưới được làm sạch để không lệch với khung in sẵn.
- Giữ dấu cách: giờ chọn bàn phím khi thả tay (để giữ tiếp tới 3 giây vào chế độ chỉnh).
- Vùng chạm thích ứng: bàn phím tự học bạn hay bấm lệch về phía nào ở từng phím chữ và dời "tâm thật" của phím theo đó; lần gõ bị xoá ngay không được học. Bật/tắt trong Cài đặt → Bàn phím.

## v3.6.0 — Bảng ảnh động / nhãn dán / emoji thông minh
- Gợi ý khi gõ: gõ "ngầu", "buồn", "cảm ơn", "đói"… thanh gợi ý hiện ngay emoji 3D và ảnh động hợp ý (chạm emoji để chèn, chạm ảnh để mở các ảnh khớp). Ưu tiên cái bạn hay chọn. Tắt được trong Cài đặt.
- Ô tìm 🔍 trong mục Ảnh động, Nhãn dán và Emoji: gõ tiếng Việt có dấu hay không dấu đều ra; tìm "tức" ra cả nhóm Giận; chạm nhãn trên thanh tìm để đổi GIF ⇆ Nhãn ⇆ Emoji.
- Hàng chủ đề: ⭐ Hay dùng · Tất cả · 😎 Ngầu · 😂 Vui · 😢 Buồn · 😡 Giận · 😱 Sốc · 💃 Quẩy · 🍔 Ăn · 🥰 Thương · 👋 Chào · 😴 Mệt · 🔫 Chiến · 💪 Làm việc (vuốt ngang để xem thêm).
- 61 ảnh động mèo đã được gắn từ khoá sẵn. Nhấn giữ ảnh bất kỳ → # Từ khoá để tự gắn. Nhãn dán tự lấy chữ trên nhãn làm từ khoá; ảnh/video thêm vào tự lấy tên file (nếu có nghĩa).
- "Hay dùng" tự xếp theo số lần gửi (giảm dần theo thời gian); thứ tự "Tất cả" không còn nhảy lung tung sau khi gửi.
- Sửa giật/lỗi ảnh động: gộp khung hình của nhiều ảnh động vào 1 lần vẽ mỗi nhịp màn hình, vẽ sẵn đầu bảng, giữ ảnh đã giải mã khi cuộn, cuộn có quán tính như Gboard.
- Bỏ chữ WEBP/GIF trên từng ô.

## v3.5.1
- Sửa lỗi chọn ảnh/video ở ô "＋ Thêm GIF" (và "Tạo nhãn") nhưng không thêm được gì: màn chọn ảnh bị đóng sớm nên mất kết quả.
- Thêm 34 ảnh động mèo mới (đợt 2), hiện đầu mục Ảnh động; ảnh đã xoá ở đợt trước không bị thêm lại.
- Chuyển video (MOV/MP4) thành ảnh động: tự cắt viền đen, giữ đúng tỉ lệ (cạnh dài 240px), đọc được cả video mà máy không đọc theo khung.

## v3.5.0
- Emoji 3D (bộ Fluent của Microsoft, giấy phép MIT) cho 540 emoji trong bảng; chữ gửi đi vẫn là emoji chuẩn. Tắt được trong Cài đặt → Emoji, nhãn dán & bảng ghim.
- Sao lưu / khôi phục: cài đặt, từ đã học, nhãn dán, ảnh động, bảng ghim, ảnh nền → 1 file .zip.
- Mã PIN chủ sở hữu: băm PBKDF2 (120.000 vòng) + khoá tạm khi nhập sai 5 lần; đổi được PIN trên máy.
- Mở bàn phím nhanh hơn: giải mã sẵn ảnh giao diện ở luồng nền; bớt cấp phát bộ nhớ mỗi khung hình khi vẽ.
- APK gọn hơn: thu gọn font (giữ đủ tiếng Việt), nén font trong gói.
- Bộ kiểm thử giả lập app khó (Shopee, Termux, ChatGPT, Zalo) + đo độ chính xác gõ vuốt (96% từ đầu, 99% trong 3 gợi ý) chạy tự động trên GitHub mỗi lần đẩy code.
- Build & ký APK bằng GitHub Actions (chạy tay); gom log lỗi hỗ trợ khoá tài khoản dịch vụ quyền hẹp.

## v3.4.2 (code 53) – 2026-12-18
- **Icon app mới**: hộp sọ cá mập cơ khí ngậm bàn phím trên sa mạc — cắt bo góc trùng khung đồng, làm nét, xuất đủ 5 mật độ màn hình.
- **Sửa bàn phím ẩn/hiện liên tục khi chạm màn hình** (vd app điều khiển máy tính từ xa): tính năng "tự ẩn khi chạm ra ngoài" nay **tắt mặc định**; nếu bật mà app nào tự bật lại bàn phím ngay sau khi ẩn, bàn phím ghi nhớ và không tự ẩn ở app đó nữa.

## v3.4.1 (code 52) – 2026-12-18
- Sửa tự ẩn bàn phím: **chạm vào chính ô nhập** (kể cả chỗ con trỏ đang đứng) không còn làm bàn phím hạ xuống. Bàn phím nhận biết chạm-trong-ô-nhập qua 3 tín hiệu của Android (chạm vào ô soạn, cập nhật vị trí con trỏ, đổi lựa chọn); chỉ hạ khi chạm ra ngoài vùng nhập liệu. Vuốt quay lại / chuyển app vẫn hạ như thường.

## v3.4.0 (code 51) – 2026-12-18
- **Nạp video thẳng vào mục GIF** (ô ＋ Thêm GIF): chọn được **MOV / MP4** (vd Live Photo iPhone) bên cạnh GIF / WebP động; video được **chuyển thành ảnh động WebP ngay trên máy**: rộng 240px, 15 hình/giây, tối đa 6 giây, đủ màu, ~50–200 KB/ảnh, lặp vô hạn. Chọn nhiều video cùng lúc được.
  - Không cần thư viện ngoài: lấy khung hình bằng bộ giải mã video của Android, nén từng khung bằng bộ nén WebP của hệ thống, rồi ghép thành ảnh động.

## v3.3.1 (code 50) – 2026-12-18
- Nút nhãn dán trên thanh công cụ mở **mục GIF đầu tiên**.
- **Ô đầu tiên của lưới là dấu ＋**: ở mục GIF = "Thêm GIF" (chỉ nhận ảnh động GIF / WebP động, ảnh tĩnh bị bỏ qua); ở mục Nhãn dán = "Tạo nhãn" (mở trình tạo nhãn: chọn ảnh, kéo chọn vùng, thêm chữ, viền).
- Bỏ 3 nút Dán / Ảnh / Tạo trên thanh đầu bảng và phần mã thừa của chúng; thanh đầu gọn lại chỉ còn ABC · GIF · Nhãn dán · Emoji.

## v3.3.0 (code 49) – 2026-12-18
- **Mục Ảnh động (GIF)** trong bảng nhãn dán, đứng trước Nhãn dán (thứ tự: GIF → Nhãn dán → Emoji):
  - Kèm sẵn **đợt mẫu đầu tiên: 27 ảnh động mèo** (chuyển từ Live Photo .MOV sang WebP động 240px, 15 hình/giây, ~3,2 MB cả bộ).
  - **Nạp thêm ảnh động**: nút Ảnh (chọn GIF/WebP động trong máy, chọn nhiều cùng lúc) và nút Dán (GIF vừa chép) — lưu vào mục Ảnh động riêng, không lẫn với nhãn dán.
  - Hiện mượt: ảnh tĩnh thu nhỏ hiện ngay (lưu sẵn), ảnh động chạy sau; tối đa 12 ảnh động chuyển động cùng lúc; nhấn giữ để xoá.
  - Gửi thẳng vào ô chat (app hỗ trợ ảnh), không thì tự chép vào bộ nhớ tạm để dán.

## v3.2.2 (code 48) – 2026-12-16
- Bảng nhãn dán (theo video người dùng): các nhãn đầu bảng chỉ hiện lần lượt từng cái rồi lại về vòng tải. Làm lại cách nạp ảnh:
  - Mỗi nhãn có **ảnh tĩnh thu nhỏ** nạp trên luồng riêng, **lưu sẵn vào bộ nhớ đệm trên máy** → hiện ngay, lần sau mở tức thì, không phụ thuộc ảnh động.
  - Ảnh động (GIF/WebP) chỉ nạp **sau khi đã có ảnh tĩnh**; chưa xong / lỗi thì vẫn hiện ảnh tĩnh thay vì vòng tải.
  - PNG/JPG không nạp kiểu ảnh động nữa (nhẹ hơn).

## v3.2.1 (code 47) – 2026-12-16
- Nút nhãn dán trên thanh công cụ **luôn mở bảng Nhãn dán trước** (không mở lại tab Emoji lần trước); cần emoji thì bấm nút Emoji trong bảng.

## v3.2.0 (code 46) – 2026-12-16
- **Tự thu gọn kiểu Gboard** (đều bật sẵn, tắt được trong Cài đặt):
  - **Tự ẩn bàn phím khi chạm ra ngoài** (cuộn nội dung, chạm vùng trống). Thông minh: chạm vào ô nhập khác, đổi vị trí con trỏ hay bấm Gửi trong app chat thì bàn phím vẫn giữ.
  - **Chọn xong nhãn dán / emoji / ghim → bảng tự thu về bàn phím chữ.**
  - **Cài đặt: chỉ 1 thẻ mở một lúc** — mở thẻ này thì thẻ đang mở tự thu lại, tự cuộn tới thẻ vừa mở.
- Cập nhật: tải bản mới **tự nối tiếp khi mạng chập chờn** (đổi Wi-Fi/4G, lỗi "Software caused connection abort"), thử lại tối đa 6 lần, tải vào file tạm rồi mới thay.

## v3.1.8 (code 45) – 2026-12-16
- Bảng nhãn dán: sửa ảnh **kẹt mãi ở vòng tải**: khoá bộ đệm trước đây đọc thời gian sửa file ở MỖI khung hình (đọc ổ đĩa liên tục → giật, khoá đổi khi file được cập nhật → nạp lại vô tận). Nay tính 1 lần khi mở bảng; ảnh nạp quá 4 giây được nạp lại.
- Giảm giật: bỏ vòng tải quay liên tục (vẽ lại 20 lần/giây); tối đa 8 nhãn động (GIF/WebP) chạy cùng lúc.
- Nút **Nhãn dán đứng trước Emoji** trên thanh đầu bảng.

## v3.1.7 (code 44) – 2026-12-12
- Từ nhật ký lỗi tự động (ChatGPT): bấm **Gửi ngay sau khi gõ** (ô nhập bị xoá trắng trong vòng nửa giây) — bàn phím bỏ qua báo vị trí con trỏ "0" vì tưởng là tiếng vọng, giữ lại từ cũ và báo lỗi nhầm. Nay: vị trí con trỏ lùi về trước từ đang gõ luôn được xử lý; ô nhập trống → bỏ từ đang gõ, không báo lỗi.

## v3.1.6 (code 43) – 2026-12-11
- **Tìm ra gốc lỗi gõ Shopee** (bản ghi chẩn đoán nhẹ): ô tìm kiếm Shopee khai báo loại ô nhập "0x220000" — lớp 0 (giống terminal/game) nhưng thực chất là ô văn bản đầy đủ. Bàn phím tưởng là ô chỉ-nhận-phím nên xoá bằng phím Xoá → Shopee xử lý phím Xoá trễ hơn lệnh chèn → "buoc"+w = "buoư", "dd"... cũng lệch.
  - Nay chỉ coi là ô chỉ-nhận-phím khi loại ô nhập = 0 tuyệt đối hoặc app không báo vị trí con trỏ; Shopee & app tương tự được sửa chữ bằng lệnh văn bản đúng thứ tự.

## v3.1.5 (code 42) – 2026-12-11
- Chẩn đoán gõ "nhẹ": không đọc lại ô nhập sau mỗi lệnh nữa (việc đọc làm app xử lý tuần tự nên che mất lỗi); chỉ ghi lệnh + vị trí app báo về + ảnh chụp nội dung ô nhập khi ngừng gõ 0,4 giây → bắt được lỗi đúng như khi dùng bình thường.

## v3.1.4 (code 41) – 2026-12-11
- **Sửa dứt điểm lỗi gõ Shopee** nhờ bản ghi chẩn đoán: Shopee xử lý **phím Xoá (sự kiện phím) chậm hơn và lệch thứ tự** so với lệnh chèn chữ — "buoc"+w: chèn "ươc" xong rồi mới xoá → ra "buoư". Khi bật chẩn đoán, các lệnh đọc kèm theo vô tình bắt app xử lý tuần tự nên lỗi biến mất.
  - Bỏ cách xoá bằng phím Xoá (chỉ giữ cho ô nhập không hỗ trợ văn bản như terminal/game); xoá bằng lệnh văn bản cùng đường với lệnh chèn.
  - Thêm "rào chắn" đồng bộ sau mỗi lần sửa chữ ở chế độ trực tiếp: đợi app xử lý xong rồi mới làm bước tiếp.

## v3.1.3 (code 40) – 2026-12-11
- **Chẩn đoán gõ** (Cài đặt → mục Chế độ tương thích → "Bật chẩn đoán 15 phút"): ghi lại từng bước giữa bàn phím và ô nhập của app — phím bấm, lệnh chèn/xoá kèm kết quả, vị trí con trỏ app báo về, chữ thật trước con trỏ sau mỗi lệnh. Ẩn bàn phím là bản ghi tự gửi lên GitHub thành Issue riêng để nhà phát triển xem chính xác app phản hồi ra sao. Tự tắt sau 15 phút.

## v3.1.2 (code 39) – 2026-12-11
- Sửa lỗi gõ ở Shopee theo video người dùng quay: gõ b-u-o-c-w-s ra "buoưs" thay vì "bước" — Shopee báo vị trí con trỏ/đọc chữ **trễ** ngay sau mỗi lần bàn phím sửa chữ, bàn phím tưởng mất từ nên phím **w** bị coi là từ mới ("ư") và đè lên chữ c.
  - **Chế độ trực tiếp xoá bằng phím Xoá thật** (như bấm tay) thay cho lệnh xoá ngầm → mọi app (React Native, Flutter, web) xử lý đúng thứ tự.
  - Bỏ qua "tiếng vọng" vị trí con trỏ app gửi về trong 0,5 giây sau mỗi lần sửa; chỉ đọc lại chữ thật khi người dùng đã dừng tay.
  - Shopee (mọi quốc gia) mặc định dùng chế độ trực tiếp.
  - Bộ tự kiểm tra đợi app ổn định (0,7 giây) rồi mới so chữ → báo lỗi chính xác hơn.

## v3.1.1 (code 38) – 2026-12-11
- Nhật ký lỗi **gửi ngay lập tức** (gom các lỗi xảy ra cùng lúc trong 1,5 giây) thay vì chờ 10 phút; mất mạng thì tự thử lại. Lỗi sập app gửi ngay lần mở kế tiếp.
- GitHub gom nhật ký thành Issue **mỗi 5 phút** (trước: mỗi giờ).

## v3.1.0 (code 37) – 2026-12-11
- **Tự phát hiện & báo lỗi**:
  - Bắt mọi lỗi làm sập bàn phím/app (kèm vết lỗi stack trace).
  - **Tự kiểm tra sau mỗi lần sửa chữ**: 0,2 giây sau khi bàn phím chèn/sửa một từ, đối chiếu chữ thật trong ô nhập; lệch (như lỗi Shopee) → ghi lại app, loại ô nhập, chế độ gõ.
  - Ghi lại lệch pha khi app tự làm mới ô nhập.
  - Nhật ký gửi về database Firebase (chỉ ghi, không ai đọc công khai), GitHub Action mỗi giờ gom thành **Issue nhãn `auto-log`** trong repo; lỗi trùng được gộp, đếm số lần/số máy/phiên bản.
  - Riêng tư: mặc định **không gửi chữ bạn gõ**; công tắc "Kèm chữ đang gõ khi lỗi" (tắt sẵn) để bật trên máy chủ sở hữu. Giới hạn 40 sự kiện/ngày/máy. Tắt hẳn được trong Cài đặt.

## v3.0.3 (code 36) – 2026-12-11
- Sửa tiếp lỗi gõ ở ô tìm kiếm Shopee & app tương tự ("được" ra "đuoọw", "bước" ra "buuơs"):
  - Trước khi xoá/sửa chữ luôn **bỏ vùng gạch chân còn sót** của app — Android sẽ xoá nhầm các chữ ĐỨNG TRƯỚC vùng gạch chân, gây lặp/sai chữ.
  - Chế độ trực tiếp: **đọc chữ thật trước con trỏ ở mỗi phím** và tính lại phần cần sửa từ đó, không dựa vào trí nhớ của bàn phím → app có tự đổi chữ cũng không bị lệch.

## v3.0.2 (code 35) – 2026-12-11
- **Sửa lỗi gõ tiếng Việt bị lệch trong một số app** (vd ô tìm kiếm Shopee: "nuow" ra "nuoư" thay vì "nươ"). Nguyên nhân: các app viết bằng React Native / Flutter / WebView tự làm mới ô nhập hoặc báo vị trí con trỏ trễ sau mỗi phím, bàn phím tưởng người dùng đã rời từ nên "quên" chữ đang gõ, phím dấu tiếp theo bị áp vào một từ mới.
  - Kiểm tra theo **nội dung chữ thật** quanh con trỏ thay vì chỉ tin vị trí app báo → chữ còn nguyên thì giữ từ đang gõ.
  - App khởi động lại ô nhập giữa chừng: giữ nguyên từ đang gõ nếu chữ vẫn còn.
  - **Tự học chế độ tương thích**: app nào lệch pha 2 lần liên tiếp sẽ tự chuyển sang gõ trực tiếp (không gạch chân) và được nhớ cho lần sau; xem/xoá danh sách trong Cài đặt → mục Chế độ tương thích.

## v3.0.1 (code 34) – 2026-12-05
- **Sửa nhãn dán đã tạo**: nhấn giữ một nhãn dán → ✎ Sửa / ✕ Xoá. Màn sửa có đủ công cụ như lúc tạo (kéo chọn vùng, phóng to, tỉ lệ khung, chữ, viền); **Lưu thay đổi** thay nhãn cũ (giữ nguyên vị trí) hoặc **Lưu bản mới** giữ cả bản cũ. Ảnh động (GIF/WebP động) chỉ có Xoá. Ảnh vừa sửa hiện ngay, không bị ảnh cũ trong bộ nhớ đệm.

## v3.0.0 (code 33) – 2026-12-05
- **Ô xem chữ đang nhập** ngay trên bàn phím: đồng bộ trực tiếp với ô nhập của app (có con trỏ nhấp nháy, che mật khẩu, hiện gợi ý ô nhập) — cho game & app không đẩy khung nhập lên. Tự bật khi xoay ngang hoặc app là game; tuỳ chọn Luôn hiện / Tắt (Cài đặt → Giao diện).
- **Bàn phím tràn viền, hòa vào app**: phủ cả vùng tai thỏ/camera khi xoay ngang (không còn khe lộ app bên cạnh), phím lùi vào vùng an toàn; thanh điều hướng cùng màu bàn phím.
- **Bảng ghim kiểu Gboard**: lưới ô 2 cột (3 cột khi màn rộng), mỗi ô 3 dòng; **nút gửi ➤** trong từng ô (dán + gửi luôn); **nút ＋** tạo ghim thủ công; nhấn giữ ô → Ghim / **Sửa** / Xoá; xong tự quay lại bảng ghim.
- **Cắt nhãn dán**: kéo ảnh để chọn vùng, chụm 2 ngón phóng to/thu nhỏ, chọn tỉ lệ Gốc / 1:1 / 4:3 / 3:4 / 16:9, xem trước kết quả trực tiếp.
- Tối ưu: viền RGB chạy 30 hình/giây thay vì vẽ lại liên tục cả bàn phím (giảm lag, nóng máy, hao pin); không đặt lại thuộc tính cửa sổ khi không đổi.

## v2.9.4 (code 32) – 2026-12-03
- AKUMA nút VI/EN: EN giờ là **nửa vòng còn lại** của vòng tròn (VI cung trên-trái 40°→220°, EN cung dưới-phải 220°→40°) — ghép 2 trạng thái lại thành đúng 1 vòng tròn khép kín; nửa vòng VI được xoá sạch khi ở EN.

## v2.9.3 (code 31) – 2026-12-03
- Giữ phím **F** giờ nhập **dấu gạch dưới _** (thay cho gạch giữa –).
- AKUMA: khi chuyển **EN**, nửa vòng vàng ở nút VI/EN lật đối xứng sang bên phải; VI giữ nửa vòng bên trái như cũ.
- Đổi mã PIN mục quản lý của chủ sở hữu.
- Đếm lượt tải: kết nối database Firebase `gboad-hp` (tự dò đúng địa chỉ vùng của database).

## v2.9.2 (code 30) – 2026-12-03
- **Ấn ký chủ sở hữu**: "© 2026 GBOAD HP · Chủ sở hữu: Nguyễn Hồ Hoài Phúc" trong app (thẻ Cập nhật), trong thông tin APK (manifest), README và LICENSE.
- **Đếm lượt tải — mỗi máy 1 lần** (Firebase): mã máy băm một chiều, cài lại/xoá dữ liệu app không bị tính trùng; tự đếm nền khi có mạng. Địa chỉ database cấu hình qua `update.json` (không cần ra bản mới).
- **Mục quản lý chỉ chủ sở hữu**: giữ lâu dòng ©… → nhập mã PIN → xem số máy đã cài + tổng lượt tải APK trên GitHub.

## v2.9.1 (code 29) – 2026-12-03
- AKUMA: sửa phím **Xoá** vẽ lỗi ở bàn số/ký hiệu (lộ cả mảng viền ảnh nền) — giờ là khung phím chuẩn + biểu tượng ⌫ tách riêng từ bộ AKUMA.
- AKUMA: phím cách ở bàn số/ký hiệu bỏ chữ "Tiếng Việt", thay bằng biểu tượng **[ SPACE ]** của bộ phím (dùng chung cho ảnh nền riêng).

## v2.9.0 (code 28) – 2026-12-01
- **Kéo chỉnh kích thước hiệu ứng** (Cài đặt → Giao diện & hiệu ứng): 2 thanh kéo riêng cho hiệu ứng phím chữ và phím chức năng & space, từ 40% đến 250% (bước 5%, tự hít vào mốc 100%). Vừa kéo vừa xem thử ngay trên ô test; áp dụng tức thì cho bàn phím đang mở, mọi hiệu ứng kể cả Sakuga.

## v2.8.2 (code 27) – 2026-12-01
- AKUMA màn hình dọc: trả lại bộ chữ ảnh gốc và vị trí ký tự phụ như bản 2.7.4. Màn hình ngang giữ chữ vector sắc nét + ký tự phụ trong lòng phím (2.8.1).

## v2.8.1 (code 26) – 2026-12-01
- AKUMA: ký tự phụ (số, %, @, #…) ở góc phím giờ nằm **trong lòng phím**, không đè lên viền kim loại — tính theo độ dày viền thật của ảnh nên đúng ở cả màn dọc lẫn ngang.
- AKUMA: chữ trên phím vẽ bằng **font vector Lexend** (cùng màu, cỡ, vị trí, ánh sáng như bộ chữ ảnh cũ) thay cho ảnh chữ 96×150 → luôn sắc nét, không mờ/nhòe ở mọi kích thước, chiều cao và khi xoay ngang.

## v2.8.0 (code 25) – 2026-12-01
- **AKUMA xoay ngang hiện đủ ảnh**: bỏ kiểu phóng to/cắt (bị mờ, mất chi tiết) của 2.7.4. Mặc định **Kéo giãn đủ ảnh** — toàn bộ nền AKUMA hiện nguyên vẹn trên cả bề ngang, phím nằm đúng ô vẽ sẵn như màn dọc; hiệu ứng mở bàn phím cũng giãn theo. Tuỳ chọn **Giữ tỉ lệ (căn giữa)**: bàn phím đúng tỉ lệ gốc, hai bên phủ nền mờ của chính ảnh. (Cài đặt → Giao diện → "AKUMA khi xoay ngang")
- **Ảnh nền từ thư viện** (Cài đặt → Giao diện → Ảnh nền bàn phím): chọn ảnh, canh khung riêng cho màn dọc và màn ngang theo đúng tỉ lệ thật của bàn phím (kéo/chụm để phóng); ảnh không bao giờ bị kéo méo; nút "Toàn ảnh" giữ trọn ảnh, phần dư phủ nền mờ; "Phủ kín" lấp đầy khung. Có lưới phím xem trước, độ tối ảnh 0–55%, Canh lại / Bỏ ảnh. Dùng được cho mọi giao diện; với AKUMA phím được vẽ khung riêng trên ảnh của bạn. Tự đọc hướng xoay EXIF, ảnh lớn được thu về 2560px.
- Sửa: bàn phím nổi khi xoay ngang với AKUMA có thể cao gần hết màn hình.
- Sửa: biểu tượng ẩn bàn phím trên thanh công cụ AKUMA bị méo khi giãn ngang.

## v2.7.4 (code 24) – 2026-12-01
- Đổi tên giao diện **"Bộ phím HP (ảnh)" → "AKUMA"**.
- **AKUMA chạy được khi xoay ngang**: trước đây màn hình ngang tự rơi về giao diện vẽ vì ảnh nền dọc không giãn được. Nay nền AKUMA phủ kín (giữ tỉ lệ, không méo), mặt phím co giãn 3 mảnh của bộ AKUMA, chữ & nhãn (VI/EN, ?123, #+=, space, Đi/Gửi…) đúng tỉ lệ, phím Shift/Xoá theo bộ; bố cục phím rộng vừa màn hình ngang.

## v2.7.3 (code 23) – 2026-12-01
- **Sửa vệt sáng xanh kẹt ở phím q**: chạm phím mép trái rồi vuốt ra mép màn hình (cử chỉ Quay lại của hệ thống) làm hệ thống huỷ thao tác chạm, vệt gõ vuốt không được xoá và nằm lại trên bàn phím. Nay huỷ chạm sẽ xoá vệt; ẩn bàn phím cũng xoá mọi trạng thái chạm dở.

## v2.7.2 (code 22) – 2026-11-30
- Hiệu ứng Phật Như Lai: **tượng nhỏ lại** (~2/3); bỏ cột sáng hình chữ nhật, thay bằng **hào quang hình ngọn lửa mờ thở nhẹ**, **vòng sen ánh sáng** lan trên mặt phím và **dải bụi sáng vàng xoắn ốc** bay quanh tượng (đi sau rồi vòng ra trước).

## v2.7.1 (code 21) – 2026-11-30
- **Hiệu ứng Phật Như Lai** làm lại bằng tượng Phật theo ảnh mẫu (tách nền, giữ nguyên chi tiết: tóc xoắn ốc, chuỗi tràng hạt, chữ 卍 trên ngực, toà sen nhiều lớp), phủ ánh vàng kim; vòng hào quang sáng sau đầu như ảnh, tia sáng xoay chậm, cột sáng, viền sáng vàng quanh tượng, hạt vàng bay lên.

## v2.7.0 (code 20) – 2026-11-30
- **Phím Shift**: chữ thường giữ biểu tượng "a"; khi bật chữ hoa đổi sang biểu tượng mới — khung ngoặc bo góc + chữ **A** cách điệu phát sáng (giữ để khoá chữ hoa: biểu tượng chuyển vàng).
- **Hiệu ứng mới "Phật Như Lai vàng kim"**: tượng Phật ngồi thiền trên toà sen vàng kim hiện lên từ phím, hào quang tia sáng xoay, vòng sáng quanh đầu và thân, cột sáng, hạt vàng bay lên. Chọn ở Cài đặt › Giao diện & hiệu ứng (phím chữ hoặc phím chức năng).

## v2.6.0 (code 19) – 2026-11-30
- **Giọng nói Gboard (A)**: chọn *Cách nhận giọng → Gboard*: bấm 🎤 trên GBOAD HP sẽ chuyển sang Gboard; bấm 🎤 của Gboard để nói (chất lượng như Gboard), xong bấm 🌐 hoặc giữ phím cách để quay về GBOAD HP. Cài đặt báo Gboard đã bật chưa + nút bật/cài.
- **Gói ngoại tuyến lớn (C)**: chọn *Loại gói* Nhỏ (32 MB, nhanh) hoặc Lớn (~78 MB, từ vựng lớn hơn); tải & cài 1 chạm, xoá được; có gói nào dùng gói đó.
- **Tự động** (mặc định): có dịch vụ Google → dùng; không có → gói GBOAD; chưa có gói → chuyển sang Gboard; không có gì → mời tải gói 1 chạm.
- **Tinh giản phần giọng nói**: bỏ các mục chỉ dành cho dịch vụ Google (gói ngôn ngữ Google, ưu tiên ngoại tuyến, Google voice typing, cài dịch vụ Google…); phần "Dịch vụ Google (nâng cao)" và quyền micro của Google chỉ hiện khi máy có dịch vụ đó.
- **Sắp xếp lại Cài đặt**: thẻ thu gọn/mở rộng (chạm tiêu đề, nhớ trạng thái), thứ tự mới: Thiết lập & quyền · Gõ tiếng Việt · Gợi ý, tự sửa & gõ tắt · Bàn phím · Giọng nói · Giao diện & hiệu ứng · Emoji, nhãn dán & bảng ghim · Cập nhật · Thử gõ. Gộp Kích hoạt + Cấp quyền; Gõ tắt vào Gợi ý; Bảng ghim vào Nhãn dán; Âm thanh & rung vào Giao diện; các mẹo gom một chỗ; tiêu đề nhỏ trong thẻ.

## v2.5.0 (code 18) – 2026-11-30
- **Sửa gõ tiếng Việt trên Google Chrome** (thanh địa chỉ / tìm kiếm) và các trình duyệt khác:
  - Trước đây ô địa chỉ (kiểu URI) bị khoá về English → nay **gõ tiếng Việt được** để tìm kiếm.
  - Chrome tô đen phần gợi ý tự động phía sau con trỏ làm bàn phím tưởng con trỏ đã đi chỗ khác và bỏ dở từ (Telex không ghép dấu) → nay nhận ra trường hợp này, gõ liền mạch.
  - Gõ địa chỉ web không bị biến dạng: từ nằm trong chuỗi có `. / : @ =` giữ nguyên; gõ "google" rồi "." tự trả lại "google" (không thành "gôgle").
- **App làm mất vùng gạch chân** khi đang gõ (một số app chat/WebView): bàn phím tự đặt lại vùng gạch chân thay vì bỏ dở từ.
- **Chế độ tương thích** (Cài đặt › Bàn phím): gõ không gạch chân — xoá/chèn trực tiếp; tự bật cho ô không có kiểu nhập (terminal, game…). Bật nếu gặp app nào gõ tiếng Việt vẫn lỗi.

## v2.4.0 (code 17) – 2026-11-30
- **Gói giọng nói tiếng Việt của GBOAD HP (ngoại tuyến)**: nhận giọng ngay trên máy bằng Vosk — **không cần Google, không cần mạng**. Bấm 1 lần "⬇ Tải & cài gói tiếng Việt (32 MB)" trong Cài đặt › Giọng nói (hoặc chạm vòng tròn trên màn ghi âm khi máy không có dịch vụ nhận giọng) → tự tải, giải nén, cài; xong là nói được ngay. Có "Thử nói ngay" và "Xoá gói".
- Thứ tự tự động: Google (nếu có) → **GBOAD ngoại tuyến** → dịch vụ khác; máy không có Google như vivo sẽ dùng gói GBOAD.
- **Tự cập nhật ổn định hơn**: kiểm tra bản mới mỗi 30 phút (trước 6 giờ — lý do 2.3.0 không hiện), mở Cài đặt là kiểm tra ngay; bàn phím **tải sẵn bản mới ở nền**, mở Cài đặt là **tự cài** (nếu đã cho phép "Cài bản cập nhật"); kiểm tra mã SHA-256 trước khi cài, file lỗi thì tải lại.
- Tên file cài đặt: `GBOAD_HP_v*.apk`.

## v2.3.0 (code 16) – 2026-11-30
- **Ô VI/EN (góc dưới bên phải) gán được công cụ**: trong chế độ sắp xếp (nhấn giữ icon trên thanh), ô VI/EN viền nét đứt như ?123 và #+= — thả công cụ bất kỳ vào để thay; nút VI/EN có thể đưa lên thanh công cụ (hiện chữ VI/EN).
- **Thanh công cụ 2 trang**: vuốt trái trên thanh để xem trang 2 (Chỉnh cỡ, Một tay, ← →…), vuốt phải để quay lại; chuyển trang trượt mượt, có chấm báo trang. Chế độ sắp xếp: "khay" đổi thành "Trang 2".

## v2.2.0 (code 15) – 2026-11-30
- **Đổi tên ứng dụng thành GBOAD HP** (tên trên màn hình, Cài đặt, file APK `GBOAD_HP_v*.apk`). Vẫn cập nhật đè được từ bản cũ.
- **Sửa giọng nói "Dịch vụ đang bận"**: trang Cài đặt giữ kết nối tới dịch vụ nhận giọng (kiểm tra gói ngôn ngữ) làm bàn phím bị từ chối → nay trả kết nối ngay; bàn phím chờ rồi thử lại 3 lần, đổi dịch vụ, cuối cùng tự chuyển sang Google.
- **Chế độ "Google (như Gboard)"**: nếu máy không có bàn phím Google voice typing thì mở thẳng **hộp thoại giọng nói của Google** (cùng bộ nhận giọng với Gboard), nói xong chữ tự chèn vào ô chat.
- **Tải gói ngôn ngữ**: mở cài đặt Gboard thay cho trang "Thêm ngôn ngữ" trống của ứng dụng Google.
- **Chọn kiểu danh sách sổ xuống** cho mọi mục chọn trong Cài đặt (giao diện, hiệu ứng, dịch vụ giọng nói, độ rung…), mục đang chọn có dấu ●.
- **Chữ dài tự chạy** từ phải sang trái (dừng 1 giây ở đầu rồi chạy lặp): nút trong Cài đặt, thông báo trên màn ghi âm, ô xem nhanh bộ nhớ tạm, thanh mời thêm nhãn dán, hướng dẫn trong bảng nhãn dán.

## v2.1.0 (code 14) – 2026-11-30
- **Gõ vuốt** (gesture typing): vuốt qua các chữ không dấu, từ điển trả về từ có dấu (k-h-o-n-g → **không**, d-u-o-c → **được**, n-g-u-o-i → **người**); tiếng Anh cũng được. Vệt vuốt phát sáng nhọn dần; thanh gợi ý hiện 2 từ thay thế; vuốt tiếp tự cách ra; gõ thêm phím dấu Telex ngay sau từ vuốt để sửa dấu (viết + j → việt). Bật/tắt trong Cài đặt.
- **Chế độ một tay**: bàn phím thu 80% sang trái/phải (giữ chiều cao), thanh bên có nút ⇆ đổi bên và ⤢ trở lại bình thường. Nút trên thanh công cụ (khay) + lựa chọn trong Cài đặt.
- **Dịch nhanh** 文A: gõ vào thanh dịch (Telex, gõ vuốt được), bản dịch hiện thẳng vào ô chat; tự nhận ngôn ngữ nguồn; chạm "→ Anh ⇆" đổi đích (Anh, Việt, Trung, Hàn, Nhật, Pháp, Thái, Đức, Nga, Tây Ban Nha); Enter/✕ để xong. Dùng Google Dịch, cần Internet.
- **Giọng nói như Gboard**: tuỳ chọn *Cách nhận giọng* — Tự động (bảng BS Việt, lỗi thì chuyển sang **Google voice typing**), Luôn Google voice typing, Chỉ bảng BS Việt. Google voice typing là cùng bộ nhận giọng của Gboard; nói xong tự quay về BS Việt. Cài đặt hiển thị đã bật chưa + nút bật.
- **Tải gói ngôn ngữ**: nút ⬇ mở thẳng trang *Nhận dạng giọng nói ngoại tuyến* của Google (hoặc cài đặt Gboard / Speech Services) kèm hướng dẫn chọn Tiếng Việt.
- Công cụ mặc định trên thanh: Bảng ghim · Emoji/Nhãn dán · Micro · Dịch · Nổi · Cài đặt; khay: Chỉnh cỡ · Một tay · ← →.

## v2.0.0 (code 13) – 2026-11-29
**Sửa lỗi nghiêm trọng**
- Giọng nói tự tắt ngay sau khi chèn chữ ở Messenger/Zalo/Facebook/Chrome (các app này "khởi động lại ô nhập" mỗi lần có chữ mới → bàn phím đóng bảng giọng nói). Nay giữ nguyên bảng giọng nói & nhãn dán khi ô nhập khởi động lại, không chèn trùng chữ.
- Lỗi "đã cấp quyền micro nhưng không chạy": thường do **ứng dụng nhận giọng (Google)** chưa có quyền micro, hoặc dịch vụ mặc định của máy (vivo) không hỗ trợ tiếng Việt. Nay tự thử lần lượt: Google → Speech Services by Google → dịch vụ khác → nhận dạng trên máy → hộp thoại hệ thống; báo rõ lỗi và chạm để mở trang cấp quyền đúng ứng dụng.
- Đổi thiết lập khi đang gõ trong Cài đặt không còn làm bàn phím giật/vẽ lại.

**Mới**
- **Cấp quyền** (Cài đặt): công tắc cho Micro, Micro của ứng dụng nhận giọng, Cài bản cập nhật, Không giới hạn pin, Bàn phím đã bật, Bàn phím mặc định — tự cập nhật trạng thái.
- **Giọng nói** (Cài đặt): chọn dịch vụ nhận giọng, ưu tiên ngoại tuyến, xem tình trạng **gói Tiếng Việt / English** (trực tuyến / ngoại tuyến đã cài / đang tải / có thể tải — Android 13+), nút **⬇ tải gói**, mở cài đặt giọng nói, cài dịch vụ Google, **🎤 Thử nói ngay** (hiện chữ nhận được hoặc mã lỗi + cách sửa).
- **Gõ tắt**: bộ có sẵn (ko→không, dc/đc→được, bn→bạn, mk→mình, ntn→như thế nào, vs→với, cx→cũng…) + danh sách riêng "tắt = đầy đủ"; bung khi nhấn cách, xoá ngay để hoàn tác.
- **Bảo mật bảng ghim**: không lưu mã OTP/PIN; tuỳ chọn tự xoá mục chưa ghim sau 1 giờ.
- Tối ưu vẽ sóng âm (không tạo đối tượng mới mỗi khung hình).

## v1.9.1 (code 12) – 2026-11-29
- **Giao diện ghi âm mới** theo ảnh mẫu (khoang máy TITAN): đường chấm vàng ngang, **sóng âm cột cam** nhảy theo giọng nói ở giữa, bảng "HOLD DOWN" thành trạng thái (MỜI NÓI / ĐANG NGHE / XỬ LÝ…), thanh năng lượng dưới = âm lượng, chữ đang nói hiện ở khung dưới. Nút: VI/EN (góc trái), ⌫, ✕ (góc phải) để quay lại bàn phím; chạm vòng tròn giữa để dừng / nói tiếp.
- **Icon micro mới** (thân micro + giá chữ U + chân đế).
- **Icon công cụ bỏ khung bao** bên ngoài, chỉ giữ biểu tượng (to hơn một chút).

## v1.9.0 (code 11) – 2026-11-29
- **Gõ bằng giọng nói** 🎤: nút micro trên thanh công cụ (tự thêm vào vị trí thứ 3, có thể kéo đổi chỗ / thay ô ?123). Bảng giọng nói kiểu HUD tương lai: quả cầu micro phát sáng nảy theo âm lượng, vòng sóng âm, cột âm lượng hai bên.
  - Chữ hiện **trực tiếp** khi đang nói, chốt khi ngừng; nói **liên tục** (tự nghe lại sau mỗi câu), im 2 lần thì tạm dừng — chạm quả cầu để nói tiếp / dừng.
  - Đổi **Tiếng Việt ↔ English** ngay trên bảng; tự thêm dấu cách và viết hoa đầu câu; nút ⌫ (giữ để xoá liên tục), Xong / ABC để quay lại bàn phím.
  - Lần đầu xin quyền micro; máy không có dịch vụ nhận giọng cho bàn phím thì tự mở hộp thoại nhận giọng của hệ thống rồi chèn kết quả.

## v1.8.1 (code 10) – 2026-11-29
- **Bảng ghim để riêng**: nút bảng ghim mở bảng riêng (tiêu đề BẢNG GHIM, không có thẻ Emoji/Nhãn dán); nút ☺ chỉ còn 2 thẻ Emoji · Nhãn dán.

## v1.8.0 (code 9) – 2026-11-29
- **Bảng ghim sửa lại hoàn toàn**: nút bảng ghim mở danh sách những gì đã chép (tối đa 40 mục + mục ghim, lưu lại sau khi khởi động lại). Chạm để dán, nhấn giữ → 📌 Ghim / Bỏ ghim / Xoá, nút thùng rác xoá các mục chưa ghim. Trước đây nút chỉ dán khi bộ nhớ tạm còn chữ nên trông như không hoạt động.
- **Gộp Emoji vào bảng Nhãn dán**: một bảng 3 thẻ — Emoji (theo nhóm + gần đây, nút ⌫ giữ để xoá liên tục) · Nhãn dán / ảnh động · Bảng ghim. Nút Emoji riêng trên thanh công cụ được bỏ, vị trí các nút đã sắp xếp vẫn giữ nguyên.

## v1.7.0 (code 8) – 2026-11-29
- **Hiệu ứng mới**: Phi tiêu (nhát chém chữ X, 3 phi tiêu thép xoay bay ra có bóng mờ, tia lửa), Sương máu (giọt bắn rơi + màn sương đỏ lan), Chữ vạn 卍 kiểu Như Lai Thần Chưởng (卍 vàng thu từ lớn về, hào quang tia xoay, vòng sáng, hạt vàng).
- **Ô thử hiệu ứng** ngay dưới lựa chọn hiệu ứng trong Cài đặt: chạm phím chữ / space / ⌫ để so sánh; đổi lựa chọn là tự chạy mẫu.
- Đổi thiết lập trong Cài đặt **áp dụng ngay** cho bàn phím đang mở (không cần đóng mở lại).
- **Sửa lỗi** trang Cài đặt tự nhảy vị trí khi chọn một mục (ô nhập giữ tiêu điểm kéo trang); đổi màu nhấn giữ nguyên vị trí cuộn.
- "Tắt" luôn nằm cuối vòng lựa chọn hiệu ứng.

## v1.6.0 (code 7) – 2026-11-29
- **Phối hiệu ứng**: tách 2 lựa chọn — *Hiệu ứng phím chữ* và *Hiệu ứng phím chức năng & space* (Tia điện, Vòng sáng, Sấm sét, Đầu lâu, Lửa, Ma pháp trận, Glitch, Sakuga, Tắt). Tự chuyển từ thiết lập cũ.
- **Sắp xếp công cụ mượt hơn**: giữ & kéo trên thanh, lướt qua icon nào là tự đổi chỗ ngay (icon trượt mượt).
- **Thay ô ?123 và #+=**: trong chế độ sắp xếp, hai phím này viền nét đứt — kéo công cụ bất kỳ (nhãn dán, emoji, nổi…) thả vào để thay; ?123 / #+= có thể đưa lên thanh hoặc vào khay. Nút Mặc định để trả lại.

## v1.5.0 (code 6) – 2026-11-29
- **Sắp xếp thanh công cụ**: nhấn giữ một biểu tượng → kéo sang vị trí khác để đổi chỗ, hoặc kéo xuống **khay** để thay bằng công cụ đang ẩn (← →…). Có nút Mặc định / Xong. Lưu tự động.
- **Biểu tượng bảng nhãn dán mới** kiểu tương lai: khung vát góc viền neon cyan→xanh, nét sáng phát quang (Dán, Thư viện, Tạo mới) thay cho emoji.
- **Telex với chữ đầu z, w, f, j, dz** (tiếng lóng / phiên âm): zaayx → zẫy, was → wá, zuis → zúi; không còn bị trả về chữ tiếng Anh.
- **Tự nhận ảnh vừa chép**: khi chép ảnh / GIF / WebP / link ảnh từ bình luận, thanh trên bàn phím hỏi "Ảnh động vừa chép · thêm vào nhãn dán?" với nút ＋ Thêm / ✕.

## v1.4.0 (code 5) – 2026-11-29
- **Gõ bù dấu**: lỡ nhấn cách/di chuyển con trỏ giữa chừng, quay lại ngay sau chữ rồi gõ tiếp vẫn biến đổi được (Hue → e → Huê → s → Huế; d→đ, aw/aa/ee/oo/ow/uw, các dấu thanh; cả VNI).
- **Ký tự đặc biệt nhấn giữ kiểu Gboard**: q% w\ e| r= t[ y] u< i> o{ p} · a@ s# dđ f– g& h- j+ k( l) · z* x" c' v: b; n! m? (hiện gợi ý nhỏ trên phím).
- **Tốc độ hiệu ứng mở bàn phím** chỉnh được trong Cài đặt (nhập số giây, mặc định 0.005 s; 1.05 s = như video gốc).
- **Nút bàn phím nổi** ⧉ ngay trên thanh công cụ (bật/tắt 1 chạm).
- **Nhãn dán & ảnh động**: bảng nhãn dán trên bàn phím (GIF/WebP động chạy trực tiếp), gửi thẳng vào Messenger/Zalo/Telegram… (commitContent), ô không hỗ trợ thì tự chép vào bộ nhớ tạm. Thêm nhãn từ: bộ nhớ tạm (ảnh hoặc link ảnh chép từ bình luận), thư viện, Chia sẻ → "Lưu nhãn dán BS", trình tạo nhãn (cắt vuông, viền trắng die-cut, chữ viền đen). Nhấn giữ nhãn để xoá.
- **Hiệu ứng nhấn mới**: Sấm sét, Đầu lâu neon, Lửa, Ma pháp trận, Glitch RGB, Sakuga ドン!.
- **Cài đặt làm lại**: nền liquid chuyển động + lưới tương lai, thẻ kính, nút/công tắc Sakuga (bẹp – nổ gai – mây – chữ ドン, công tắc trượt có vệt nhoè và bọt nước).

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
