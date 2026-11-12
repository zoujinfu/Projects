-- ============================================================
-- mnd-health-hub 测试数据回滚（删除 gen_seed_data.py 生成的全部数据）
-- 按 id 区间精确删除，不触碰任何既有业务数据
-- ============================================================
SET NAMES utf8mb3;

DELETE FROM med_exam_report        WHERE id BETWEEN 1001 AND 2000;
DELETE FROM med_exam_appointment   WHERE id BETWEEN 1001 AND 2000;
DELETE FROM med_appointment_limit  WHERE id BETWEEN 1001 AND 2000;
DELETE FROM trade_order            WHERE order_id BETWEEN 1001 AND 2000;
DELETE FROM crm_customer_im        WHERE id BETWEEN 2001 AND 3000;
DELETE FROM crm_customer           WHERE id BETWEEN 1001 AND 2000;

