#!/usr/bin/env bash
# ============================================================
# 把 seed_test_data.sql / cleanup_test_data.sql 应用到全部 7 个 mysqld 实例
#
# 为什么必须逐实例写入（而不是只经 ShardingSphere-Proxy 3320 写一次）：
#   Proxy 的 mgr_group 是「单写多读」：write_a(=3306 的 A 组主库) 是唯一写库，
#   读池却是 6 个节点 —— read_a_1(3307) read_a_2(3308) read_b_1(3310)
#   read_b_2(3311) write_b(3309) write_c(3312)。
#   而 A 组(3306/3307/3308) 与 B 组(3309/3310/3311) 是两条**互不同步**的 MGR，
#   3312 是仲裁节点（有库表，但不在任何 MGR 里）。
#   实测：经 3320 写一行只会落到 A 组三节点，B 组与 3312 看不到 →
#   读请求轮询到那 4 个节点时返回旧数据（曾出现 12 次采样里 2 次读到空表）。
#   所以本脚本对每个实例各执行一次同样的幂等 SQL。
#
# 用法：
#   ./apply.sh            写入测试数据
#   ./apply.sh cleanup    删除测试数据
# ============================================================
set -euo pipefail

cd "$(dirname "$0")"

MODE="${1:-seed}"
case "$MODE" in
  seed)    SQL=seed_test_data.sql ;;
  cleanup) SQL=cleanup_test_data.sql ;;
  *) echo "用法: $0 [seed|cleanup]" >&2; exit 2 ;;
esac

DB_USER="${DB_USER:-root}"
DB_PASS="${DB_PASS:-}"   # 口令从环境变量读，别再写死在脚本里
DB_NAME=mnd-health
# 3306 A组主 / 3307 A组从1 / 3308 A组从2 / 3309 B组主 / 3310 B组从1 / 3311 B组从2 / 3312 仲裁节点
PORTS=(3306 3307 3308 3309 3310 3311 3312)

echo "SQL = $SQL"
for p in "${PORTS[@]}"; do
  printf '  -> %-5s ' "$p"
  if out=$(mysql -h127.0.0.1 -P"$p" -u"$DB_USER" -p"$DB_PASS" --skip-ssl \
             --default-character-set=utf8mb3 -D "$DB_NAME" < "$SQL" 2>&1); then
    echo "OK"
  else
    echo "FAILED"
    echo "$out" | grep -v 'Deprecated program name' | sed 's/^/       /' >&2
    exit 1
  fi
done

echo
echo "逐节点行数（crm_customer / trade_order / med_exam_appointment / med_exam_report / med_appointment_limit / crm_customer_im）："
for p in "${PORTS[@]}"; do
  printf '  %-5s ' "$p"
  mysql -h127.0.0.1 -P"$p" -u"$DB_USER" -p"$DB_PASS" --skip-ssl -D "$DB_NAME" -N -e "
    select concat((select count(*) from crm_customer),          '/',
                  (select count(*) from trade_order),           '/',
                  (select count(*) from med_exam_appointment),  '/',
                  (select count(*) from med_exam_report),       '/',
                  (select count(*) from med_appointment_limit), '/',
                  (select count(*) from crm_customer_im));" 2>/dev/null | tail -1
done
