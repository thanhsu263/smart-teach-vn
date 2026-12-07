# SmartTeach – làm lại giao diện (landing + màn hình giáo viên)

Brief cho agent làm việc trong repo này. Đọc kèm `CLAUDE.md` của repo và `docs/features.md` (mục UI).

- Giữ các quy tắc ở mục 8 của `CLAUDE.md`: repo public, không commit secret, không xoá dòng trong `.gitignore`.
- Làm trên nhánh riêng, mỗi bước một commit. Chỉ push, mở PR, merge hoặc deploy khi chủ dự án đồng ý.
- Làm xong mỗi bước thì dừng, báo cáo kèm ảnh chụp, chờ chủ dự án duyệt.
- Brief này thay cho `SMARTTEACH_UI_ASTRYX.md`. Không dùng Astryx; tiếp tục Tailwind 4 + token như hiện tại.

## Mục tiêu

1. **Thêm landing page công khai ở `/`.** Tỉ lệ **60% thiết kế Figma cũ, 40% template Hopewell** (cách tính ở Bước 1).
2. **Làm lại các màn hình giáo viên.** Khung sidebar, header, card và bảng học theo template Modernize. Thêm trang tổng quan sau khi đăng nhập.
3. Giữ những gì đang tốt: tải nhanh, Lighthouse cao, 4 trạng thái cho mỗi màn hình dữ liệu, trang học sinh dùng tốt ở 375px.

## Nguồn tham khảo

| Nguồn | Dùng để | Đường dẫn |
|---|---|---|
| Landing Figma bản cũ | Thứ tự các khu vực, nội dung, giọng văn | Repo bản cũ (private): `figmaDesign/landingPage.png` |
| Code landing bản cũ | Hiệu ứng nút, chữ hiện khi cuộn, nền menu Rubber Segment, bộ thẻ quiz ở hero. **Không dùng cảnh 3D** | Repo bản cũ: `src/components/landing-*`, `rubber-segment.*`, `hero-quiz-deck.*` |
| Figma SmartTeach | Các lớp ảnh parallax của hero; logo, loading và thanh cuộn máy bay giấy | File Figma SmartTeach (private), trang "Landing parallax" (hero, `journey-overview`, các frame `journey-demo-*`) và trang "Brand — Paper plane" |
| SportHub (tham khảo hiệu ứng) | Vật thể chạy theo đường gạch đứt ở bên phải khi cuộn | https://sports-center-management-system-tawny.vercel.app/ |
| Hệ thiết kế bản cũ | Màu, font, quy tắc "một vệt vàng", quy tắc chuyển động | Repo bản cũ: `DESIGN.md`, `PRODUCT.md` |
| Màn hình giáo viên bản cũ | Các màn và trạng thái đã thiết kế | Repo bản cũ: `figmaDesign/teacherScreen.png` |
| Hopewell (Bootstrap 5, MIT, K29Solutions/ThemeWagon) | Bố cục hero, dải số liệu, lưới "Vì sao", các bước "Cách dùng", khối CTA; header dính, CTA dính đáy mobile | Bản live https://preview.themewagon.com/hopewell/, mã nguồn: gói tải từ ThemeWagon |
| Modernize (MUI v5, không có file license trong gói) | Sidebar có nhóm, header có menu tài khoản, card dashboard, bảng có chip trạng thái, trang auth | Gói tải từ AdminMart |

Giải nén 2 gói vào `artifacts/templates/` (đã bị gitignore) để mở `index.html` của Hopewell và chạy thử Modernize. Không chép thư mục template vào `frontend/`.

**Repo bản cũ (private)** có sẵn trên máy. Mở bất cứ lúc nào để xem thiết kế, code và tài nguyên. Được chép sang repo Spring:
- Code landing (`src/components/landing-*`, `rubber-segment.*`, `hero-quiz-deck.*`), sửa cho hợp Vite. Không chép các file `hero-classroom-*`, `hero-side-rays*`, `hero-pointer-motion*`, `landing-scroll.tsx` và thư mục `public/hero/`.
- Token và quy tắc trong `DESIGN.md`, câu chữ trong `PRODUCT.md` và Figma.

Chỉ đọc, không sửa, không commit gì vào repo bản cũ. Khi chép file, ghi đường dẫn gốc trong báo cáo.

## Nguyên tắc

- **Học bố cục, không chép code template.** Không cài Bootstrap, MUI, Emotion, AOS hay ApexCharts. Từ hero bản cũ chỉ chuyển bộ thẻ quiz (`hero-quiz-deck`); cảnh 3D, `three` và Lenis bỏ hẳn, thay bằng parallax ở mục "Hero parallax". Viết lại bằng Tailwind và component trong `frontend/src/components`.
- **Giữ token hiện có** trong `@theme` của `frontend/src/index.css`: primary `#2259ED`, navy `#102B68`, vàng `#FFD453`, font Be Vietnam Pro. Không lấy màu xanh lá của Hopewell hay màu `#5D87FF` của Modernize. Cần token mới thì thêm vào `@theme`, không rải mã `#hex` trong trang.
- **Không dùng ảnh hay số liệu giả.** Không dùng ảnh trẻ em của Hopewell. Không có số người dùng, lời chứng thực hay avatar bịa. Hình minh hoạ là ảnh chụp hoặc mockup dựng bằng HTML từ màn hình thật của SmartTeach.
- **Mỗi khu vực trên landing trỏ tới tính năng thật** và route thật.
- **Chuyển động:** giao diện app dùng CSS, 100–260ms, tắt khi `prefers-reduced-motion`. Riêng landing có parallax nhiều lớp khi cuộn: hero (Bước 1, mục "Hero parallax") và cảnh nền liền mạch cho cả trang (mục "Parallax toàn trang"). Không dùng `three`, Lenis hay WebGL. Màn hình live quiz, trang làm bài và màn hình giáo viên không có hiệu ứng trang trí.
- **Không sửa logic:** giữ API, TanStack Query, react-hook-form + zod. Không sửa backend, trừ khi chủ dự án duyệt endpoint tổng quan ở Bước 2.

## Bước 0 – Đo trước khi sửa (không sửa code)

1. Tạo nhánh `feat/ui-redesign` từ `main`.
2. Ghi số đo hiện tại:
   - JS và CSS gzip sau `npm run build`.
   - Lighthouse Performance và Accessibility ở 375px và 1280px cho `/login`, `/classes`, trang làm bài học sinh.
3. Chụp màn hình hiện tại ở 375px và 1280px, lưu vào `artifacts/before/`.
4. Báo cáo: bảng số đo, và danh sách thành phần lấy từ mỗi template (theo các bảng ở Bước 1–3), có ghi tên file nguồn trong template.

## Bước 1 – Landing page ở `/`

**Route:**
- `/` thành trang công khai.
- Người đã đăng nhập vào `/` thì chuyển sang `/dashboard` (Bước 2), hoặc sang `/classes` nếu Bước 2 chưa làm.
- Code-split landing. Học sinh mở `/s/:code` hay `/play` không phải tải code landing, và ngược lại.

**Bản live của Hopewell:** https://preview.themewagon.com/hopewell/ (xem ở 1440px và 375px). Thứ tự trên bản live: header dính → hero → dải số liệu → about → causes → why → how → volunteers → testimonials → CTA → contact → footer.

**Tỉ lệ 60% Figma / 40% Hopewell:**

Figma cũ là gốc. Hopewell chỉ góp cách dàn bố cục và tương tác cho một số khu vực.

| Phần | Figma cũ quyết định | Hopewell được góp |
|---|---|---|
| Thứ tự khu vực | Toàn bộ | Chỉ chen thêm 2 khu: "Vì sao chọn" và "Cách dùng" |
| Tiêu đề, câu chữ, giọng văn ("Thầy cô", "Học trò") | Toàn bộ | Không |
| Màu, font, bo góc, nút, icon, quy tắc một vệt vàng | Toàn bộ | Không |
| Mockup minh hoạ (thẻ quiz, bảng xếp hạng, mini UI) | Toàn bộ | Không |
| Cách dàn bố cục trong khu vực | 7 khu, cộng nửa hero | 5 khu, cộng nửa hero (bảng dưới) |
| Tương tác | Parallax nhiều lớp ở hero và cảnh nền liền mạch cho cả trang, chữ hiện khi cuộn, hover nút, nền menu Rubber Segment | Header dính, thẻ nổi đè cảnh, dải số đè mép hero, nút CTA dính đáy trên mobile, nút lên đầu trang |

Khi Figma và Hopewell khác nhau thì theo Figma.

**Các khu vực, theo thứ tự trên trang:**

| # | Khu vực | Nguồn chính | Nội dung (từ Figma) | Hopewell góp gì |
|---|---|---|---|---|
| 1 | Header | **Figma** | Logo máy bay giấy (mục "Máy bay giấy"), anchor (Tính năng, Cách dùng, Bảng giá, Hỏi đáp), Đăng nhập, nút "Bắt đầu miễn phí" | Chỉ hành vi dính khi cuộn |
| 2 | Hero | **Figma + Hopewell** (mỗi bên một nửa) | Cảnh "dãy núi học tập" 5 lớp phủ cả hero, parallax khi cuộn (mục "Hero parallax"). Tiêu đề "Bật hứng khởi. Mở tri thức." có một cụm gạch chân vàng. Mô tả 2 câu. CTA "Dùng tài khoản demo", nút phụ "Tạo tài khoản". Dòng nhỏ "Học sinh vào bằng mã, không cần tài khoản". Bộ thẻ quiz (`hero-quiz-deck`) có chip mã PIN, dựng bằng HTML | Badge pill trên tiêu đề. 2 thẻ nổi đè lên cảnh, ghi tính năng thật ("Chấm tự động", "Mã PIN cho cả lớp"). Bố cục chữ bên trái, bộ thẻ quiz bên phải |
| 3 | Dải số liệu | **Hopewell** | Số liệu thật: 5 loại câu hỏi, tối đa 100 học sinh/lớp, chấm ngay khi nộp, 0 cài đặt | Khối nền primary bo góc, đè lên mép dưới hero, 4 cột. Thay dải số liệu của Figma |
| 4 | Tính năng chính | **Figma** | "Mọi điều lớp học cần. Trong một nơi." 4 thẻ: Lớp học, Quiz, Bài tập + chấm điểm, Quiz trực tiếp, mỗi thẻ có mini mockup | Không |
| 5 | Không gian giáo viên | **Figma** | "Nắm nhịp cả lớp. Chạm tới từng em." Ảnh chụp `/dashboard` thật và các ý theo Figma | Không |
| 6 | Vì sao chọn SmartTeach | **Hopewell** | 6 ý: dữ liệu lớp tách riêng từng giáo viên, mã học sinh thay tài khoản, nhập/xuất Excel, chống chuyển tab, AI soạn nháp câu hỏi, chạy tốt trên điện thoại | Lưới 3×2 thẻ trắng, icon vuông nền màu (khu Why). Không thêm pill trên tiêu đề |
| 7 | Cách dùng | **Hopewell** | 3 bước 01/02/03 của Figma: tạo lớp → giao bài → xem kết quả | 3 vòng số nối bằng nét đứt trong một khối trắng bo góc (khu How) |
| 8 | Quiz trực tiếp | **Figma** | Khối navy "Không chỉ đúng đáp án. Cả lớp cùng bật mood!", bục xếp hạng, CTA "Thử vào phòng bằng PIN" (`/play`) | Không |
| 9 | Hai nhóm người dùng | **Figma** | "Thầy cô nhẹ việc. Học trò chủ động." 2 thẻ, mỗi thẻ 3–4 ý | Không |
| 10 | Bảng giá | **Figma** | Kiểu thẻ giá của Figma, dữ liệu thật: Free 0đ và Pro (`pro_month`, `pro_year`) từ `GET /api/public/billing/plans`. Dùng lại logic của `PricingPage` | Không |
| 11 | Hỏi đáp | **Figma** | 2 cột như Figma, 5–6 câu, dùng `<details>` | Không |
| 12 | CTA cuối | **Hopewell** | Câu chữ theo Figma. Nút vàng "Dùng tài khoản demo" (nút vàng duy nhất của trang) | Khối primary bo góc, icon, tiêu đề lớn căn giữa. Kèm nút CTA dính đáy trên mobile và nút lên đầu trang (mục dưới) |
| 13 | Footer | **Hopewell** | Nền navy, 3 cột: Sản phẩm; Học sinh (`/s`, `/play`); Dự án (GitHub, API docs, Chính sách). Dòng bản quyền | Bố cục footer nhiều cột của Hopewell. Bỏ newsletter, mạng xã hội, địa chỉ |

Tổng: 7,5 khu theo Figma (58%), 5,5 khu theo Hopewell (42%). Kể cả trong các khu Hopewell, nội dung và token vẫn của Figma, nên nhìn tổng thể trang phải nhận ra ngay đây là landing SmartTeach cũ được làm mới, không phải Hopewell đổi màu.

Tỉ lệ này chỉ áp dụng cho landing. Màn hình giáo viên theo Bước 2.

**Hero parallax (thay cho cảnh 3D của bản cũ):**

Ý tưởng: giống ảnh dãy núi hay dùng cho parallax, nhưng là "dãy núi học tập". Vector 2.5D (gradient, bóng đổ mềm). Màu chủ đạo theo token SmartTeach, không cần đúng tuyệt đối. Vàng chỉ có ở mặt trời.

Các lớp, từ xa tới gần:

| Lớp | Nội dung | Tốc độ |
|---|---|---|
| 1. Bầu trời | Nền xanh nhạt, mây mềm. Mặt trời vàng ở góc phải trên, bị mép trang cắt còn 1/4 (bán kính 91px ở 1440px), tia nắng tách riêng | 0.2 |
| 2. Núi xa | Các chồng sách khổng lồ màu navy nhạt, phủ sương | 0.4 |
| 3. Đồi giữa | Sách, thước kẻ, quả địa cầu, máy bay giấy bay ngang | 0.6 |
| — Tiêu đề, mô tả, CTA, bộ thẻ quiz | Nằm giữa lớp 3 và lớp 4 | 0.7 |
| 4. Đồi gần | Hàng bút chì như rừng cây, vở mở, toà nhà trường nhỏ | 0.85 |
| 5. Tiền cảnh | Mép bàn học, chồng sách, cốc bút. Che dần chân tiêu đề khi cuộn | 1.0 |

Tốc độ 1.0 là đi cùng trang. Lớp có tốc độ `v` dịch `translateY((1 − v) × quãng cuộn)`, nên lớp xa đi chậm, lớp gần đi nhanh. Khi cuộn hết hero, lớp 4 và 5 che phần dưới chữ, chữ mờ dần.

**Lấy ảnh từ Figma:** file SmartTeach, trang "Landing parallax". Mỗi lớp là một component riêng: `hero-layer-1-sky`, `hero-layer-2-far`, `hero-layer-3-mid`, `hero-layer-4-near`, `hero-layer-5-foreground`, kích thước 1440×1100 (dư 200px phía dưới để khi dịch không lộ mép). Lớp 2–5 nền trong suốt. Frame `hero-parallax-preview` (1440×900) ghép đủ 5 lớp với chữ và bộ quiz, dùng để đối chiếu vị trí; không xuất frame này.
- Xuất WebP có alpha ở 3 cỡ: 768, 1440, 2880px ngang. Dùng `<picture>`/`srcset`, có `width`/`height`.
- Lớp 1 nếu chỉ là gradient và mây thì dựng bằng CSS + SVG nhỏ, không cần ảnh.
- Mặt trời (`sun-glow`, `sun-rays`, `sun-disc` trong `hero-layer-1-sky`) dựng bằng SVG inline, neo `right: 0` ngay dưới nav, không nằm trong ảnh lớp 1. Lý do: ở 375px ảnh lớp bị cắt hai bên nên mặt trời trong ảnh sẽ mất; SVG riêng thì luôn nằm đúng góc. Mobile thu bán kính còn khoảng 60px.
- Tổng các lớp ≤ 180 KB ở bản 1440px và ≤ 90 KB ở bản 768px. Vượt thì giảm chất lượng hoặc đơn giản hoá hình, không cắt bớt lớp.
- Các lớp là ảnh trang trí: `alt=""`, `aria-hidden="true"`.

**Cách làm parallax:**
- Dùng CSS scroll-driven animation: `animation: hero-layer linear both;` rồi mới `animation-timeline: scroll(root);` và `animation-range: 0 100vh;`. Khai báo `animation-timeline` **sau** shorthand `animation`, vì shorthand đặt lại giá trị này.
- Trình duyệt chưa hỗ trợ (`@supports not (animation-timeline: scroll())`): cảnh đứng yên. Nếu cần hỗ trợ thì dùng `useScroll` + `useTransform` từ `motion/react`, chỉ nạp trong chunk landing.
- Chỉ animate `transform` và `opacity`. `will-change: transform` chỉ đặt trên các lớp.
- Không dùng `background-attachment: fixed` (iOS Safari bỏ qua thuộc tính này).
- Đặt toàn bộ hiệu ứng trong `@media (prefers-reduced-motion: no-preference)`. Khi giảm chuyển động: các lớp đứng yên, cuộn bình thường. Parallax có thể gây chóng mặt cho một số người.
- Mobile 375px vẫn chạy parallax với bản ảnh 768px. Chữ và CTA vẫn nằm trọn trong màn đầu.
- Chữ đọc rõ: tương phản chữ và CTA ≥ 4.5:1 trên cảnh. Cần thì thêm lớp phủ sáng mỏng sau chữ.
- Tia nắng: nhóm `sun-rays` có animation riêng cùng timeline `scroll(root)`, range `0 100vh`. Dịch chéo ra xa mặt trời `translate(-24px, 24px)` và opacity 0.9 → 0.6, cộng thêm vào chuyển động 0.2 của lớp 1. Đĩa mặt trời và quầng sáng không dịch thêm. Giảm chuyển động: tia đứng yên.

**Parallax toàn trang – "hành trình bay"** (chủ dự án chốt 07/12/2026):

Ý tưởng: cả trang là một chuyến bay của máy bay giấy, từ sáng tới đêm rồi tới lúc hạ cánh. Nền trời đổi màu liền mạch phía sau các khu. Sticker máy bay ở thanh cuộn bên phải là nhân vật bay qua cảnh. Bản vẽ ở Figma, trang "Landing parallax": frame `journey-overview` (cả trang, 1440×7166) và 3 frame 1440×900 `journey-demo-1-bien-may`, `journey-demo-2-chang-vang-dem`, `journey-demo-3-ha-canh`. Nội dung các khu trong bản vẽ lấy tạm từ landing Figma cũ; khi code thì theo thứ tự khu ở bảng trên.

| Chặng | Khu | Cảnh |
|---|---|---|
| Bình minh | 2 Hero, 3 Dải số | Cảnh 5 lớp của hero. Ở đáy hero có **biển mây** 3 tầng trắng/xanh nhạt trồi lên phủ mặt đất: máy bay đã bay lên trên mây. Dải số liệu đè lên biển mây |
| Trên mây | 4 Tính năng → 7 Cách dùng | Trời ban ngày `#F5F8FF` → `#EAF1FF`. Mây trắng lẻ ở hai bên (lớp giữa), mây nhỏ mờ 70% ở xa (lớp xa) |
| Chạng vạng | Vùng chuyển cảnh 120px trước khu 8 | Trời sẫm dần `#D6E2FC` → `#6F8DDD` → `#102B68`. Ba hàng mây `#8FA8E8`, `#4A6BC4`, `#102B68` nhô lên, hàng trước cùng màu navy để nối liền khu 8 |
| Đêm | 8 Quiz trực tiếp | Nền navy của khu này. Khoảng 45 chấm sao trắng (opacity 0.35–0.9), 5 sao 4 cánh, trăng khuyết `#F0F5FF`. Không dùng vàng cho trăng hay sao |
| Bình minh lần 2 | Vùng chuyển cảnh 160px sau khu 8 | Mây navy và `#3F5FB8` rủ xuống từ khu 8, trời sáng lại `#DCE6FB` → `#F0F5FF` |
| Trời sáng | 9 Hai nhóm → 11 Hỏi đáp | Như chặng "Trên mây", thưa mây hơn |
| Hạ cánh | 12 CTA cuối, 13 Footer | 4 dãy núi `#C9D8FF`, `#7FA2F7`, `#2F55C8`, `#102B68` mọc lên sau đáy khối CTA. Dãy cuối cùng màu với footer navy, như mặt đất. Ở 100% tiến độ, sticker đáp ở đáy thanh, ngay trên footer |

- **Nền trời:** một gradient dọc đặt trên `<main>` của landing, cuộn cùng trang (không parallax). Các khu bỏ nền riêng (`#F0F5FF` xen kẽ của Figma, nền navy của khu 8) để nền trời hiện liền. Thẻ, bảng giá, hỏi đáp vẫn giữ nền trắng của chúng. Mốc màu đặt theo khu (CSS custom property trên từng khu), không theo pixel, để đúng ở mọi chiều cao màn hình.
- **Ba lớp cảnh**, đều là SVG trang trí `aria-hidden="true"`, nằm `position: absolute` sau nội dung của khu mình:
  - `journey-far`: mây xa, sao, trăng. `translateY` 0 → +80px trên `animation-timeline: view()` của khu (trông chậm hơn trang).
  - `journey-mid`: mây hai bên. 0 → +40px.
  - `journey-bands`: biển mây, mây chạng vạng/bình minh, núi cuối trang. 0 → −24px (nhanh hơn trang một chút). Riêng 4 dãy núi: +60/+40/+20/0px → 0 khi footer vào màn hình, để núi "mọc lên" lúc hạ cánh.
- Cách viết giống hero: scroll-driven animation, khai báo `animation-timeline` sau shorthand, chỉ `transform`/`opacity`, bọc trong `@media (prefers-reduced-motion: no-preference)`. Giảm chuyển động: cảnh và màu vẫn giữ, các lớp đứng yên.
- **Chữ đọc rõ:** không đặt chữ trên đoạn gradient chuyển màu. Hai vùng chuyển cảnh 120px và 160px không chứa nội dung. Mây trắng được phép nằm sau chữ (chữ ink trên mây trắng vẫn đạt 4.5:1). Mây sẫm và núi không được nằm sau chữ.
- **Hiệu năng:** mỗi lớp ≤ 12 KB, cả 3 lớp ≤ 60 KB, ngoài ngân sách 250 KB của màn đầu. Chỉ biển mây nằm trong màn đầu; các lớp còn lại tải lười. Mỗi lúc tối đa 6 lớp đang chuyển động trên màn hình. Các khu dùng `content-visibility: auto`.
- **Mobile dưới 768px:** bỏ lớp `journey-mid` (lề quá hẹp), giảm một nửa độ dịch. Vùng chuyển cảnh còn 80px và 100px.

**Hiệu ứng khác lấy từ bản cũ:**

| Hiệu ứng | Cách làm | File bản cũ |
|---|---|---|
| Chữ hiện khi cuộn | Các khu bên dưới hiện dần khi vào màn hình. Viết bằng CSS `animation-timeline: view()` hoặc IntersectionObserver, không dùng GSAP. Nội dung phải đọc được khi tắt JS | `landing-animated-content.tsx`, `landing-reveal.module.css` |
| Hover | Nút CTA có hiệu ứng hover/press của bản cũ. Thẻ tính năng nhấc nhẹ khi hover | `landing-button-effects.*` |
| Nền menu | Nền mục menu co giãn theo khu đang đọc (Rubber Segment) | `rubber-segment.*` |

**Máy bay giấy (logo, loading, thanh cuộn):**

Máy bay giấy là biểu tượng chung của hệ thống. Bản vẽ ở trang Figma "Brand — Paper plane".

- **Logo:** có 3 hướng. A là máy bay 2.5D đứng một mình, B là vòng bay gạch đứt, C là máy bay trắng trong ô xanh bo góc có chấm vàng. **Đã chốt C** (07/12/2026) cho nav, favicon và icon app: thay thẳng ô tia sét hiện tại và vẫn đọc rõ ở 16px. Máy bay 2.5D của hướng A dùng cho loading và thanh cuộn. Xuất SVG: `brand-mark.svg`, `brand-mark-tile.svg`, `favicon.svg`, kèm `apple-touch-icon.png` 180px.
- **Loading chờ backend** (frame `loading-paper-plane-storyboard`):
  1. Máy bay 32px bay vào từ mép trái, để lại vệt gạch đứt.
  2. Tới giữa vùng nội dung thì ngóc lên và bay vòng ngược chiều kim đồng hồ, bán kính 44px, 1,2 s/vòng, lặp cho tới khi có phản hồi. Vệt gạch chỉ giữ 3/4 vòng phía sau máy bay.
  3. Có phản hồi thì bay hết vòng hiện tại, ra mép phải. Lớp loading mờ đi trong 200ms.
  - Chỉ hiện khi request chạy quá 400ms, để request nhanh không bị nháy.
  - Dùng cho chờ API: đăng nhập, tạo quiz bằng AI, tải bảng giá, mở phòng quiz trực tiếp. Không dùng làm màn chờ khi tải trang lần đầu.
  - Viết bằng CSS keyframes hoặc SVG `offset-path`, chỉ animate `transform` và `opacity`. Một component `PaperPlaneLoader`, có `role="status"` và chữ "Đang tải…" cho trình đọc màn hình.
  - Giảm chuyển động: máy bay đứng yên giữa vòng gạch đứt, kèm chữ "Đang tải…".
- **Thanh cuộn bên phải** (frame `scroll-rail-paper-plane`; tham khảo SportHub):
  - Lớp `position: fixed` bên phải, rộng 96px, cao `100svh`, `pointer-events: none`, nằm dưới nav.
  - Đường SVG dọc tại `x = 100vw − 56px`, chạy từ y = 250px tới đáy viewport, uốn sin biên độ 16px, 2 nhịp. Nét 2px, `stroke-dasharray: 3 14`, màu `#2259ED` 45%.
  - Sticker máy bay 2.5D cỡ 64–72px: viền trắng kiểu decal, bóng navy 18% lệch (3, 6).
  - Tiến độ = `scrollY / (scrollHeight − innerHeight)`. Đặt máy bay bằng `path.getPointAtLength(tiến độ × độ dài)`, mũi xoay theo tiếp tuyến, chao cánh ±8° ở khúc cua. Dùng `useScroll` + `useSpring` của `motion/react` (stiffness 120, damping 24), chỉ nạp trong chunk landing.
  - Ở hero thì ẩn cả sticker lẫn đường, vì góc phải đã có mặt trời. Cuộn qua 8% thì sticker hiện dần (opacity 0 → 1, scale 0.6 → 1, 300ms) và đường hiện dần tới 45%. Ở 100% máy bay đáp ở đáy thanh.
  - Chỉ áp dụng trên landing. Ẩn khi màn hình dưới 1024px. Giảm chuyển động: ẩn đường, máy bay đứng yên ở đầu thanh.

**Lấy thêm từ bản live:**
Hai mục này thuộc phần 40% của Hopewell.
- Trên mobile, nút "Dùng tài khoản demo" dính ở đáy màn hình sau khi cuộn qua hero (Hopewell có nút "Donate Now" dính đáy). Ẩn khi bàn phím mở hoặc khi đã tới khối CTA cuối.
- Nút "lên đầu trang" nhỏ ở góc phải dưới.

**Không làm:**
- Khu "Học liệu/thư viện" của Figma, vì bản Spring không có.
- Các khu volunteers, testimonials (carousel) và form contact của Hopewell, vì không có dữ liệu thật và không có backend nhận form.
- Màn chờ "Loading…" khi tải trang lần đầu. Nó làm chậm lần hiển thị đầu và trừ điểm Lighthouse. Loading máy bay giấy chỉ dùng khi chờ API (mục "Máy bay giấy").
- Thư viện AOS. Hiệu ứng hiện dần khi cuộn thì dùng CSS (`animation-timeline: view()` hoặc IntersectionObserver), nội dung phải đọc được khi tắt JS.
- Nhãn pill trên đầu mọi khu vực. Hopewell đặt pill trên mỗi tiêu đề, còn `DESIGN.md` cũ cấm kiểu này. Chỉ giữ pill ở hero.

**Dung lượng:** bản live Hopewell tải khoảng 656 KB, trong đó ảnh khoảng 570 KB (19 ảnh). Landing SmartTeach giữ dưới 250 KB cho màn đầu, tính cả các lớp parallax:
- Ảnh chụp màn hình dùng WebP/AVIF, có `width`/`height`, `loading="lazy"` cho ảnh dưới màn đầu.
- Bộ thẻ quiz ở hero dựng bằng HTML/CSS thay vì ảnh.

**Yêu cầu:**
- Mobile 375px: menu gọn trong disclosure, hero xếp một cột, CTA nằm trong màn đầu.
- `<title>`, meta description và ảnh Open Graph cho trang `/`.
- Lighthouse cho `/` ở 375px: Performance ≥ 90, Accessibility ≥ 95.
- Lighthouse cho `/` ở 1280px: Performance ≥ 90, Accessibility ≥ 95. LCP là tiêu đề, không phải ảnh lớp.
- Không có layout shift khi các lớp tải (CLS < 0.1). Cuộn qua hero không giật trên Chrome DevTools, CPU giảm 4 lần.

**Báo cáo Bước 1 phải chứng minh tỉ lệ 60/40:**
1. Bảng 13 khu vực như trên, mỗi khu ghi nguồn chính thực tế đã làm và tên component. Khu nào đổi nguồn so với brief thì ghi lý do.
2. Ảnh so sánh từng khu ở 1280px, xếp cạnh nhau: Figma cũ | bản mới | khu Hopewell tương ứng (nếu có). Lưu vào `artifacts/landing-compare/`.
3. Ảnh cả trang mới đặt cạnh `landingPage.png` của Figma.
4. Video ngắn hoặc GIF cuộn qua hero ở 1280px và 375px, có tia nắng dịch theo cuộn. GIF cuộn hết trang ở 1280px để thấy đủ các chặng của "hành trình bay" cùng thanh cuộn máy bay giấy và GIF loading khi chờ một request chậm (giả lập Slow 3G). Kèm ảnh hero khi bật giảm chuyển động, và dung lượng từng lớp ảnh.
5. Kiểm tra nhanh: không có màu, font hay câu chữ nào lấy từ Hopewell (grep `#16a34a`, `Poppins`, `Nunito`, `Donate`, `volunteer` trong `frontend/src`).

Chủ dự án duyệt tỉ lệ trước khi sang Bước 2. Nếu trang trông giống Hopewell hơn Figma thì sửa lại các khu Hopewell cho gần Figma hơn, không thêm khu mới.

## Bước 2 – Khung app và trang tổng quan (học từ Modernize)

| Thành phần | Làm gì | File Modernize tham khảo |
|---|---|---|
| Sidebar | Chia nhóm có tiêu đề nhỏ: **Dạy học** (Tổng quan, Lớp học, Quiz, Bài tập), **Công cụ** (Công cụ lớp học, Tài liệu), **Tài khoản** (Gói Pro, Admin nếu là ADMIN). Cuối sidebar có thẻ nhỏ "Nâng cấp Pro" (ẩn với tài khoản Pro). Giữ breakpoint hiện có: drawer < 720px, hẹp 720–959px, đủ rộng từ 960px | `layouts/full/sidebar/*` |
| Header | Bỏ nút "Đăng xuất" rời. Avatar mở menu: Tài khoản, Gói Pro, Đăng xuất. Menu dùng được bằng bàn phím, Escape để đóng | `layouts/full/header/Profile.js` |
| Card | Component `DashboardCard`: tiêu đề, mô tả ngắn, chỗ đặt nút hành động, nội dung. Thay các card tự dựng trong trang | `components/shared/DashboardCard.js` |
| Bảng | Bảng có chip trạng thái (Nháp / Đã giao / Đã đóng), hover cả hàng, trên mobile chuyển thành danh sách thẻ | `views/dashboard/components/ProductPerformance.js` |
| Trang tổng quan `/dashboard` | Hàng 4 thẻ số liệu (số lớp, số học sinh, bài đang mở, bài chờ chấm). Danh sách "Bài tập gần đây", lối tắt "Tạo quiz", "Giao bài", "Mở phòng live" | `views/dashboard/Dashboard.js` |
| Trang auth | Login và Register: thẻ trắng giữa nền nhạt, logo phía trên. Giữ nút Google và nút tài khoản demo | `views/authentication/*` |

**Dữ liệu cho `/dashboard`:**
- Trước tiên lấy từ các endpoint danh sách đang có.
- Nếu cần quá 3 request hay phải tải toàn bộ danh sách chỉ để đếm, thì dừng lại và đề xuất `GET /api/dashboard/summary`: owner-filtered, có test. Chỉ làm sau khi chủ dự án đồng ý.

**Biểu đồ:** nếu cần thì vẽ bằng SVG hoặc CSS, không thêm thư viện chart.

## Bước 3 – Áp khung mới cho các trang

Mỗi nhóm một commit:
1. `classes/`
2. `quizzes/`, gồm cả AI tạo câu hỏi
3. `assignments/`, gồm phân tích câu hỏi và chấm bài
4. `account`, `billing/`, `rag/DocumentsPage`, `admin/`
5. `student/` và `live/`: chỉ đổi theo token và spacing mới, giữ bố cục mobile-first. Màn chiếu live quiz giữ chữ lớn, không trang trí.

Mỗi trang giữ đủ 4 trạng thái: đang tải, trống, lỗi, có dữ liệu.

## Bước 4 – Kiểm tra và tài liệu

- `npm run lint`, `npm run build` và `./mvnw -B verify` pass (backend không đổi thì vẫn phải xanh).
- Đo lại như Bước 0, làm bảng trước/sau. JS gzip của phần app giáo viên không tăng quá 30 KB.
- Chụp lại toàn bộ ảnh trong `docs/screenshots/` và thêm ảnh landing.
- Cập nhật README (ảnh, bảng Lighthouse) và mục UI trong `docs/features.md`.
- Thêm ghi công trong README: bố cục landing tham khảo Hopewell (ThemeWagon), khung dashboard tham khảo Modernize (AdminMart). Không chép code.

## Không làm

- Không cài Bootstrap, MUI, AOS, ApexCharts, thư viện animation hay UI kit mới.
- Không dùng ảnh, logo, chữ của Hopewell hay Modernize.
- Không dùng lại TSX của bản cũ. Chỉ lấy bố cục, token và nội dung.
- Không commit `artifacts/` hay thư mục template.
