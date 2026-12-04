-- Classroom tools on /tools (Phase 21). The page is open to everyone; access says who may use a tool.
-- built_in: the code is in the frontend and the slug picks it.
-- link / embed: added by an admin, an https page opened in a new tab or shown in an iframe.
CREATE TABLE tools (
    id          BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    slug        VARCHAR(40)  NOT NULL
        CONSTRAINT uq_tools_slug UNIQUE
        CONSTRAINT ck_tools_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    kind        VARCHAR(10)  NOT NULL CONSTRAINT ck_tools_kind CHECK (kind IN ('built_in', 'link', 'embed')),
    name        VARCHAR(60)  NOT NULL CONSTRAINT ck_tools_name CHECK (char_length(btrim(name)) >= 1),
    description VARCHAR(200) NOT NULL DEFAULT '',
    icon        VARCHAR(30)  NOT NULL,
    url         VARCHAR(500),
    access      VARCHAR(10)  NOT NULL DEFAULT 'public'
        CONSTRAINT ck_tools_access CHECK (access IN ('public', 'account', 'pro')),
    enabled     BOOLEAN      NOT NULL DEFAULT TRUE,
    position    INTEGER      NOT NULL,
    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_tools_url CHECK (CASE WHEN kind = 'built_in' THEN url IS NULL ELSE url ~ '^https://' END)
);

INSERT INTO tools (slug, kind, name, description, icon, position) VALUES
    ('spinner', 'built_in', 'Vòng quay học sinh', 'Quay ngẫu nhiên để gọi một học sinh lên bảng.', 'wheel', 1),
    ('groups', 'built_in', 'Chia nhóm', 'Chia lớp thành nhóm ngẫu nhiên theo số nhóm hoặc số người mỗi nhóm.', 'users', 2),
    ('timer', 'built_in', 'Bấm giờ', 'Đếm ngược cho hoạt động trên lớp, hoặc bấm giờ.', 'timer', 3),
    ('noise', 'built_in', 'Đo độ ồn', 'Đo tiếng ồn trong lớp bằng micro và báo khi quá ngưỡng.', 'volume', 4),
    ('seating', 'built_in', 'Sơ đồ chỗ ngồi', 'Xếp học sinh vào bàn, đổi chỗ ngẫu nhiên và in ra.', 'seat', 5),
    ('random', 'built_in', 'Xúc xắc, đồng xu, bốc thăm', 'Tung xúc xắc, tung đồng xu, bốc số không lặp.', 'dice', 6),
    ('qr', 'built_in', 'Tạo mã QR', 'Biến một đường link thành mã QR lớn để học sinh quét.', 'qr', 7);

-- Lets signed-in teachers add their own tools. Only the switch exists for now; the feature comes later.
ALTER TABLE system_settings ADD COLUMN user_tools_enabled BOOLEAN NOT NULL DEFAULT FALSE;
