# SmartTeach – đưa landing về đúng Figma

Brief sửa lỗi cho agent làm việc trong repo này. Đọc kèm `SMARTTEACH_UI_REDESIGN.md` (bản 07/12/2026). Hai file mâu thuẫn thì theo file này.

- Giữ quy tắc mục 8 của `CLAUDE.md`: repo public, không commit secret, không xoá dòng trong `.gitignore`.
- Làm trên nhánh `feat/landing-journey` tạo từ `main`, mỗi bước một commit. Chỉ push, mở PR hay deploy khi chủ dự án đồng ý.
- Xong mỗi bước thì dừng, gửi ảnh so sánh, chờ duyệt.

## Kiểm tra ngày 07/12/2026

Bản live https://smart-teach-vn.vercel.app ở 1440px, so với Figma (file SmartTeach, trang "Landing parallax") và ảnh trong `docs/design/`.

**Đã đúng, giữ nguyên:** thứ tự 13 khu, câu chữ, dải số liệu, lưới "Vì sao" 3×2, 3 bước "Cách dùng", bảng giá, hỏi đáp, khối CTA cuối có nút vàng duy nhất, footer 3 cột, token màu trong `@theme`, font Be Vietnam Pro.

**Lệch so với Figma:**

| # | Chỗ | Bản live | Figma / brief |
|---|---|---|---|
| 1 | Hero | `HeroClassroom`: canvas three.js (lớp học 3D) và tia sáng shader. Khi WebGL không chạy, nền chỉ còn màu nhạt trơn | 5 lớp "dãy núi học tập" (trời + mặt trời, núi sách, đồi giữa, rừng bút chì, tiền cảnh), parallax bằng CSS khi cuộn |
| 2 | Cuộn trang | Lenis (`useSmoothScroll`, class `lenis` trên `<html>`) | Cuộn gốc của trình duyệt. Không dùng `three`, Lenis, WebGL |
| 3 | Nền cả trang | Các khu xen kẽ nền trắng (`bg-surface`) và nền nhạt | Một bầu trời liền mạch trên `<main>`: biển mây dưới hero, trên mây (khu 4–7), hoàng hôn, đêm (khu 8), bình minh, ban ngày (khu 9–11), hạ cánh với 4 lớp núi trước footer |
| 4 | Quiz trực tiếp | Thẻ navy bo góc nằm trong container | Cả khu là chặng đêm phủ hết bề ngang: sao, trăng khuyết `#F0F5FF`, dải mây hoàng hôn ở trên và bình minh ở dưới |
| 5 | Logo | Ô xanh chứa icon dấu hỏi, chữ "SmartTeach" | Logo C: máy bay giấy trắng trong ô xanh bo góc, có chấm vàng. Dùng cho nav, footer, favicon |
| 6 | Máy bay giấy | Không có | Màn loading và sticker máy bay chạy trên thanh cuộn bên phải |
| 7 | Footer | Navy phẳng | Navy là "mặt đất", 4 lớp núi `#C9D8FF` → `#7FA2F7` → `#2F55C8` → `#102B68` nhô lên khi footer vào khung nhìn |

## Nguyên nhân

1. **Code làm trước khi thiết kế được chốt.** Landing được commit ngày 05/12 (`29d2380`), còn hero parallax, "hành trình bay" và logo C chốt ngày 07/12. Từ đó tới nay `frontend/src/landing/` chỉ có thêm một lần sửa icon avatar.
2. **Brief cũ còn một câu sai.** Brief từng ghi "Code hero của bản cũ … nên được chuyển sang", nên agent chuyển nguyên cảnh 3D và Lenis từ repo bản cũ (private). Câu này đã sửa ngày 07/12.
3. **Brief và ảnh mẫu nằm ngoài repo.** Agent chỉ đọc repo, nên không thấy brief mới và các frame Figma.
4. **Thiếu ảnh Figma để đối chiếu.** Khi thiếu hình, agent dựng tạm theo bố cục Hopewell. Các khu Hopewell vốn đúng tỉ lệ, nhưng phần 60% của Figma (cảnh, logo, nhịp nền) chưa được làm.

## Cách sửa

### Bước 1 – Đưa thiết kế vào repo

- Chép `SMARTTEACH_UI_REDESIGN.md`, file này và ảnh mẫu (`landing-demo-*`, `landing-journey-*`, lưu dạng WebP) vào `docs/design/`. Những file này không có secret, đưa vào repo public được.
- Thêm một dòng vào `CLAUDE.md`: "Giao diện landing theo `docs/design/`; lệch với Figma thì theo Figma."
- Dùng Figma MCP lấy ảnh chụp các frame `journey-overview`, `journey-demo-1-bien-may`, `journey-demo-2-chang-vang-dem`, `journey-demo-3-ha-canh`, `hero-parallax-preview` để đối chiếu khi làm.

### Bước 2 – Gỡ phần 3D

- Xoá `HeroClassroom.tsx`, `hero-classroom-*.ts`, `hero-side-rays*.ts`, `hero-pointer-motion*.ts`, `useSmoothScroll.ts` và `public/hero/models/`.
- Gỡ `three`, `@types/three`, `lenis` khỏi `package.json`.
- Giữ `HeroQuizDeck.tsx` và `hero-quiz.ts`.
- Kiểm tra: `grep -rn "three\|lenis" frontend/src` không còn kết quả; ghi lại JS gzip trước và sau khi gỡ.

### Bước 3 – Hero parallax

Làm đúng mục "Hero parallax" của brief chính: xuất 5 lớp từ Figma (WebP có alpha, 3 cỡ), dựng mặt trời bằng SVG inline, chạy hiệu ứng bằng CSS scroll-driven, có phương án khi giảm chuyển động. Giữ chữ, CTA và bộ thẻ quiz như bản live.

### Bước 4 – "Hành trình bay" cho cả trang

Làm đúng mục "Parallax toàn trang":

- Bỏ `bg-surface` và nền riêng của các khu; bầu trời gradient đặt trên `<main>`. Thẻ vẫn trắng.
- Ba lớp `journey-far`, `journey-mid`, `journey-bands` chạy theo `view()`.
- Khu Quiz trực tiếp phủ hết bề ngang, nền đêm.
- 4 lớp núi trước footer.
- Mỗi lớp ≤ 12 KB, tổng ≤ 60 KB. Dưới 768px bỏ lớp mid và giảm offset một nửa.

### Bước 5 – Logo C, loading, thanh cuộn

- Xuất `brand-mark.svg`, `brand-mark-tile.svg`, `favicon.svg`, `apple-touch-icon.png` từ trang "Brand — Paper plane".
- Thay logo ở `LandingHeader`, footer, `AppLayout`, trang đăng nhập/đăng ký; đổi chữ thành "SmartTeachVN".
- Thêm màn loading và sticker máy bay trên thanh cuộn (60px, đường gạch đứt `#2259ED` 45%, `3 14`).

### Bước 6 – Đối chiếu trước khi báo xong

- Ảnh so sánh từng chặng ở 1440px, đặt cạnh nhau: Figma | bản mới. Lưu vào `artifacts/landing-compare/`.
- GIF cuộn hết trang ở 1280px.
- Chụp ở 375px, và một lượt với `prefers-reduced-motion: reduce`.
- Màn đầu (tính cả các lớp parallax) ≤ 250 KB.

## Cách tránh lệch lần sau

- Mỗi lần chốt thiết kế, cập nhật `docs/design/` trong repo, không chỉ ở `F:\CV`.
- Mỗi bước giao diện phải kèm ảnh "Figma | bản mới". Chưa có ảnh thì chưa duyệt.
- Template (Hopewell, Modernize) chỉ góp bố cục ở những khu brief đã ghi. Khu nào brief ghi "Figma" thì không lấy template.
