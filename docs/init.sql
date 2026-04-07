-- =============================================================
-- Hometax DB 초기화 스크립트
-- 실행: psql -U donghan -f docs/init.sql
-- =============================================================

-- 1. 기존 hometax 롤/DB 정리
-- =============================================================
DROP DATABASE IF EXISTS hometax_db;
DROP ROLE IF EXISTS hometax;

-- 2. hometax 롤 + DB 생성
-- =============================================================
CREATE ROLE hometax WITH LOGIN PASSWORD 'hometax';
CREATE DATABASE hometax_db OWNER hometax;

-- 3. hometax_db에 접속하여 ENUM 및 더미데이터 생성
-- =============================================================
\c hometax_db hometax

-- ENUM 타입 생성 (Hibernate가 자동 생성 불가)
CREATE TYPE badge_variant     AS ENUM ('new', 'import', 'default');
CREATE TYPE payment_type      AS ENUM ('납부', '신고');
CREATE TYPE invoice_type      AS ENUM ('일반', '영세율', '수정');
CREATE TYPE invoice_direction AS ENUM ('issued', 'received');
CREATE TYPE step_status       AS ENUM ('completed', 'active', 'pending');
CREATE TYPE incentive_type    AS ENUM ('근로', '자녀');

-- =============================================================
-- 4. 더미 데이터 (앱 기동 후 Hibernate가 테이블을 자동 생성하므로
--    앱을 먼저 한 번 실행한 뒤 아래 INSERT를 실행해야 합니다)
-- =============================================================

-- 더미 유저: kimgooksae / 김국세
-- 비밀번호 원문: password123  (BCrypt 해시)
INSERT INTO users (
    user_login_id, password_hash, name, resident_id_masked,
    email, phone, address, address_detail,
    notify_email, notify_sms,
    created_at, updated_at
) VALUES (
    'kimgooksae',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lF26',
    '김국세',
    '******-*******',
    'kimgooksae@example.com',
    '010-1234-5678',
    '서울특별시 강남구 테헤란로 123',
    '456호',
    TRUE,
    FALSE,
    NOW(), NOW()
);

-- 공지사항 더미
INSERT INTO notices (badge, badge_label, title, content, published_at, created_at, updated_at)
VALUES (
    'new', '신규',
    '2026년 1기 부가가치세 신고 안내',
    '2026년 1기 부가가치세 신고 기간(2026-04-01 ~ 2026-04-25)을 안내드립니다.',
    '2026-03-27',
    NOW(), NOW()
);

-- 납부 예정 더미 (user_id = 1)
INSERT INTO payment_schedules (user_id, badge, badge_label, tax_name, tax_period, deadline, amount, is_paid, created_at, updated_at)
VALUES
    (1, 'import', '기한임박', '부가가치세', '2026년 1기',  '2026-04-01', 870000, FALSE, NOW(), NOW()),
    (1, 'default', '예정',   '종합소득세', '2025년 귀속', '2026-05-31', 380000, FALSE, NOW(), NOW()),
    (1, 'new',    '환급예정', '원천세',     '2026년 2월',  '2026-03-10', NULL,   FALSE, NOW(), NOW());

-- 납부 이력 더미
INSERT INTO payment_histories (
    user_id, payment_no, payment_type,
    badge_label, tax_name, amount, status,
    payment_method, paid_at, acted_at,
    created_at, updated_at
) VALUES (
    1, 'PAY-2026-00001', '납부',
    '납부', '부가가치세', 620000, '납부완료',
    '계좌이체', '2026-03-25T10:00:00+09', '2026-03-25',
    NOW(), NOW()
);

-- 조회/발급 이력 더미
INSERT INTO inquiry_histories (user_id, badge, badge_label, title, status, acted_at, created_at)
VALUES (1, 'new', '발급', '사업자등록증명', '발급완료', '2026-03-27', NOW());

-- 세금계산서 더미 (발급)
INSERT INTO tax_invoices (
    user_id, invoice_no, direction, invoice_type,
    counterpart_business_no, counterpart_name,
    supply_amount, tax_amount, item_name,
    transmitted, confirmed, invoice_date, created_at
) VALUES (
    1, 'INV-2026-001234', 'issued', '일반',
    '123-45-67890', '(주)테크솔루션',
    5000000, 500000, '소프트웨어 개발 용역',
    TRUE, FALSE, '2026-03-20', NOW()
);

-- 연말정산 진행 더미
INSERT INTO adjustment_progresses (user_id, tax_year, current_step, total_steps, estimated_refund, created_at, updated_at)
VALUES (1, 2025, 3, 4, 185000, NOW(), NOW());

-- 연말정산 공제 항목 더미 (progress_id = 1)
INSERT INTO adjustment_deductions (progress_id, category, name, amount, deduction_limit, created_at, updated_at)
VALUES
    (1, '기본공제',     '본인 공제',         1500000, NULL,    NOW(), NOW()),
    (1, '특별소득공제', '국민연금 보험료',   2160000, NULL,    NOW(), NOW()),
    (1, '특별세액공제', '의료비',              850000, 7000000, NOW(), NOW()),
    (1, '특별세액공제', '교육비',            1200000, NULL,    NOW(), NOW()),
    (1, '기타공제',     '신용카드 등 사용금액', 430000, 3000000, NOW(), NOW());

-- 장려금 신청 더미
INSERT INTO incentive_applications (
    user_id, application_no, incentive_type, tax_year,
    bank_code, account_number, amount, status, applied_at,
    created_at, updated_at
) VALUES
    (1, 'INC-2026-00001', 'WORK', 2025, '004', '123-456-789012', NULL,   '심사중',   '2025-09-01', NOW(), NOW()),
    (1, 'INC-2025-00001', 'CHILDREN', 2024, '004', '123-456-789012', 410000, '지급완료', '2024-09-02', NOW(), NOW());
