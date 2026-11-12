#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
mnd-health-hub 测试数据生成器（确定性，固定 seed）

生成内容：
  1. crm_customer         新增 24 个客户（id 1001-1024）
  2. crm_customer_im      为其中 20 个客户生成 IM 登录记录
  3. trade_order          新增 60 条订单（order_id 1001-1060），状态 1-6 全覆盖
  4. med_exam_appointment 为状态 5/6 的订单生成预约记录（1:1）
  5. med_exam_report      为状态 3(已完成) 的预约生成报告
  6. med_appointment_limit 未来 21 天的限流配置

一致性保证：
  - 订单金额按 promotion_rule(rule_id=1 双人同行折扣) 的 QLExpress 公式计算：
    result = (n/2)*0.5*p*2 + (n%2)*p
  - 预约的 id_card_no 校验码合法（GB 11643-1999），birth_date/gender 与身份证一致
  - 预约 status 与订单 status 匹配：订单5->预约1/2，订单6->预约3
  - med_appointment_limit.actual_count = 当日真实预约条数(不含已取消)
  - 已有数据一行不改（客户1张三的18条老订单保持原状）

输出：seed_test_data.sql（可重复执行，INSERT ... ON DUPLICATE KEY UPDATE）
      cleanup_test_data.sql（按 id 区间精确回滚）
"""
import random
from datetime import date, datetime, timedelta

random.seed(20261024)

# 基准时间取「真实的当前时刻」：否则 status=1 的 20 分钟支付窗口、
# 未来预约日期都会相对真实 now 偏移（曾生成出「未来创建」的订单）
NOW = datetime.now().replace(microsecond=0)
TODAY = NOW.date()

# ---------------------------------------------------------------- 基础素材
SURNAMES = "王李张刘陈杨黄赵吴周徐孙马朱胡郭何高林罗郑梁谢宋唐许韩冯邓曹彭曾"
GIVEN_M = ["建国", "志强", "伟", "军", "磊", "洋", "勇", "涛", "明", "超",
           "鹏", "浩然", "子轩", "宇航", "嘉豪", "文博", "振华", "国庆"]
GIVEN_F = ["秀英", "芳", "娜", "敏", "静", "丽", "娟", "艳", "晓燕", "雪梅",
           "欣怡", "紫涵", "雨萱", "佳琪", "思彤", "梦洁", "雅静", "玉兰"]

# 真实存在的行政区划码前缀（前6位）
AREA_CODES = ["110101", "310101", "440305", "330106", "510107",
              "320102", "420106", "370102", "500103", "610113"]

CITIES = ["北京市东城区", "上海市黄浦区", "深圳市南山区", "杭州市西湖区",
          "成都市武侯区", "南京市玄武区", "武汉市武昌区", "济南市历下区",
          "重庆市渝中区", "西安市雁塔区"]
STREETS = ["人民路", "解放路", "中山路", "建设大道", "健康街", "科技路",
           "长江路", "文化路", "和平街", "高新大道"]
COMPANIES = ["华信科技有限公司", "中远物流集团", "东方医疗器械有限公司",
             "恒通建筑工程公司", "蓝海软件技术有限公司", "瑞康药业集团",
             "天成贸易有限公司", "新元教育事业集团", None, None]

WEIGHTS = [7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2]
CHECK_CODES = "10X98765432"


def id_card(area, birth: date, male: bool, seq: int) -> str:
    """生成校验位合法的 18 位身份证号"""
    body = f"{area}{birth:%Y%m%d}{seq:02d}{1 if male else 2}"
    assert len(body) == 17
    s = sum(int(body[i]) * WEIGHTS[i] for i in range(17))
    return body + CHECK_CODES[s % 11]


def phone(i: int) -> str:
    prefixes = ["138", "139", "150", "151", "158", "186", "187", "188", "135", "136"]
    return f"{prefixes[i % len(prefixes)]}{10000000 + i * 137:08d}"


def rand_dt(days_ago_max: int, days_ago_min: int = 0) -> datetime:
    """历史时间点，保证 <= NOW（避免造出「未来创建」的脏数据）"""
    delta = random.randint(days_ago_min, days_ago_max)
    d = NOW - timedelta(days=delta)
    d = d.replace(hour=random.randint(8, 20), minute=random.randint(0, 59),
                  second=random.randint(0, 59))
    if d > NOW:
        d -= timedelta(days=1)
    return d


def minutes_ago(lo: int, hi: int) -> datetime:
    """NOW 之前 lo~hi 分钟内（用于测「20 分钟支付超时」边界）"""
    return NOW - timedelta(minutes=random.randint(lo, hi),
                           seconds=random.randint(0, 59))


def sql_str(v):
    if v is None:
        return "NULL"
    if isinstance(v, (int,)):
        return str(v)
    s = str(v).replace("\\", "\\\\").replace("'", "''")
    return f"'{s}'"


def promo_amount(price, n):
    """rule_id=1 双人同行折扣：(n/2)*0.5*p*2 + (n%2)*p，整除语义"""
    from decimal import Decimal
    p = Decimal(str(price))
    q = Decimal(n)
    half = Decimal(int(n / 2))
    return (half * Decimal("0.5") * p * Decimal(2)) + (Decimal(n % 2) * p)


# ---------------------------------------------------------------- 客户
customers = []          # (id, name, gender, phone, register_time)
used_names = set()
cid = 1001
for i in range(24):
    male = (i % 2 == 0)
    while True:
        name = random.choice(SURNAMES) + random.choice(GIVEN_M if male else GIVEN_F)
        if name not in used_names:
            used_names.add(name)
            break
    customers.append((cid + i, name, "男" if male else "女", phone(i),
                      rand_dt(120, 3)))
CUSTOMER_IDS = [c[0] for c in customers]

# ---------------------------------------------------------------- 订单
# 商品库（均 promotion_id=1，status=1）
GOODS = {
    1:  ("新感恩敬老中级体检套餐", 2142.00, "front/goods/77af33109c7f4a48ba233498083de04e.jpg",
         "「感恩季到检钜惠」适合人群：适用于中、老年人及血管疾病风险人群，提供专业血管健康筛查。",
         "6acf5a960017e58303ab6c23"),
    2:  ("职场精英全面体检套餐", 1599.00, "front/goods/77af33109c7f4a48ba233498083de04e.jpg",
         "专为职场人士设计的全面体检方案，关注办公室人群常见亚健康问题与职业病风险预防。",
         "6ad3363c96c6ce6e12cee6e6"),
    3:  ("入职体检标准套餐", 299.00, "front/goods/77af33109c7f4a48ba233498083de04e.jpg",
         "企业入职体检标准套餐，符合国家相关规定要求，快速出具体检证明方便入职流程。",
         "6acf5aad9b0db565ea898eef"),
    4:  ("高端个人深度体检", 5299.00, "front/goods/77af33109c7f4a48ba233498083de04e.jpg",
         "面向高净值人群的深度体检，覆盖肿瘤标志物、心脑血管与影像学全面筛查。", None),
    6:  ("银发族专属体检套餐", 1999.00, "front/goods/77af33109c7f4a48ba233498083de04e.jpg",
         "专为 60 岁以上长者设计，侧重慢病管理与骨骼、心脑血管风险筛查。", None),
    8:  ("女性专属体检套餐", 1899.00, "front/goods/77af33109c7f4a48ba233498083de04e.jpg",
         "针对女性生理特点定制，含乳腺、妇科、甲状腺等重点筛查项目。", None),
    11: ("新春感恩敬老基础体检套餐", 1699.00, "front/goods/77af33109c7f4a48ba233498083de04e.jpg",
         "新春敬老基础筛查，覆盖常规内外科、血尿常规与心电图。", None),
    12: ("职场白领全面体检套餐", 1999.00, "front/goods/77af33109c7f4a48ba233498083de04e.jpg",
         "白领人群高频亚健康项目组合，含颈椎、视力与代谢指标检测。", None),
    14: ("铂金级个人深度体检", 10800.00, "front/goods/77af33109c7f4a48ba233498083de04e.jpg",
         "铂金级深度体检，含全身 MRI、胃肠镜与肿瘤早筛等高端项目。", None),
}
GOODS_IDS = list(GOODS.keys())

# 状态分布：共 60 条
# 状态配额：60 单覆盖 6 种状态，含边界（已退款 4 单、已完成 10 单）
STATUS_PLAN = ([1] * 6) + ([2] * 8) + ([3] * 18) + ([4] * 4) + ([5] * 14) + ([6] * 10)
assert len(STATUS_PLAN) == 60
# 打散，避免「前 N 条全是未支付」这种按顺序切片造成的偏差
# （曾因此让 6 条 status=1 全部落在同一个客户身上）
random.shuffle(STATUS_PLAN)

# 客户分配：客户1（张三）拿 8 条，其余 52 条平摊给 24 个新客户
owner_plan = [1] * 8 + [CUSTOMER_IDS[i % 24] for i in range(52)]


def gen_out_trade_no(dt: datetime, seq: int) -> str:
    """32 位定长：MD + yyyyMMddHHmmss + 16 位数字"""
    return f"MD{dt:%Y%m%d%H%M%S}{seq:016d}"


def gen_transaction_id(seq: int) -> str:
    """32 位，模仿微信支付单号（42 开头）"""
    return f"42{seq:030d}"


orders = []   # dict
appointments = []
reports = []

order_seq = 0
for idx, status in enumerate(STATUS_PLAN):
    order_seq += 1
    oid = 1000 + order_seq
    customer_id = owner_plan[idx]
    goods_id = GOODS_IDS[idx % len(GOODS_IDS)]
    title, price, image, desc, mongo_snapshot = GOODS[goods_id]
    quantity = random.choice([1, 1, 1, 2, 2, 3])
    total = promo_amount(price, quantity)

    if status == 1:
        # 未付款：必须落在 20 分钟支付窗口内，否则 PayOrderCloseJob
        # (@Scheduled fixedDelay=60s, pay-timeout-seconds=1200) 会在一分钟内
        # 把它改成 order_status=2，导致 seed 数据「跑着跑着变样」，验证不可复现。
        # 「超时未付 → 自动关闭」这条分支由 status=2 的数据覆盖。
        created = minutes_ago(2, 18)
        txid = None
    elif status == 2:
        created = minutes_ago(25, 1200)  # 已关闭：必然超过 20 分钟
        txid = None
    else:
        created = rand_dt(60, 1)
        txid = gen_transaction_id(order_seq)

    out_trade_no = gen_out_trade_no(created, order_seq)
    snapshot_id = mongo_snapshot if mongo_snapshot else f"snapshot-{out_trade_no}"
    out_refund_no = None
    refund_time = None
    refund_date = None
    if status == 4:
        out_refund_no = f"RF{order_seq:030d}"
        rdt = created + timedelta(days=random.randint(1, 5))
        refund_time = rdt
        refund_date = rdt.date()

    orders.append(dict(
        order_id=oid, out_trade_no=out_trade_no, customer_id=customer_id,
        goods_id=goods_id, goods_title=title, goods_price=price,
        goods_image=image, goods_description=desc, quantity=quantity,
        total_amount=total, transaction_id=txid, order_status=status,
        snapshot_id=snapshot_id, out_refund_no=out_refund_no,
        create_time=created, create_date=created.date(),
        refund_time=refund_time, refund_date=refund_date,
    ))

# ---------------------------------------------------------------- 预约 + 报告
cust_map = {c[0]: c for c in customers}
cust_map[1] = (1, "张三", "男", "13800138000", datetime(2026, 10, 10, 18, 21, 27))

apt_id = 1001
for o in orders:
    if o["order_status"] not in (5, 6):
        continue
    cid_ = o["customer_id"]
    _cid, name, gender, ph, _reg = cust_map[cid_]
    male = (gender == "男")
    birth = date(random.randint(1955, 2003), random.randint(1, 12), random.randint(1, 28))
    card = id_card(random.choice(AREA_CODES), birth, male, random.randint(1, 99))
    city = random.choice(CITIES)
    addr = f"{city}{random.choice(STREETS)}{random.randint(1, 200)}号{random.randint(1, 30)}栋{random.randint(101, 2503)}室"
    company = random.choice(COMPANIES)

    if o["order_status"] == 6:
        # 已完成：预约日期在过去
        apt_date = TODAY - timedelta(days=random.randint(1, 25))
        apt_status = 3
        checkin = datetime.combine(apt_date, datetime.min.time()) + timedelta(hours=8, minutes=random.randint(0, 40))
    else:
        # 已预约：预约日期在未来
        apt_date = TODAY + timedelta(days=random.randint(0, 20))
        apt_status = random.choice([1, 1, 2])
        checkin = (datetime.combine(apt_date, datetime.min.time()) + timedelta(hours=8, minutes=random.randint(0, 40))
                   if apt_status == 2 else None)

    # 下单(创建预约)发生在过去 1-12 天内，一定早于 now
    created = NOW - timedelta(days=random.randint(1, 12))
    created = created.replace(hour=random.randint(9, 21), minute=random.randint(0, 59),
                              second=random.randint(0, 59))
    apt_no = f"AP{created:%Y%m%d%H%M%S}{apt_id:016d}"[:32]

    appointments.append(dict(
        id=apt_id, appointment_no=apt_no, order_id=o["order_id"],
        appointment_date=apt_date, patient_name=name, gender=gender,
        id_card_no=card, birth_date=birth, phone=ph, address=addr,
        company=company, status=apt_status, checkin_time=checkin,
        create_time=created,
    ))

    if apt_status == 3:
        # 固定交替 2/3，保证每次生成的分布稳定（随机 choice 会随 seed 漂移）
        rep_status = 3 if len(reports) % 2 else 2
        exam_day = apt_date
        rep_created = datetime.combine(exam_day, datetime.min.time()) + timedelta(days=2, hours=10)
        # 报告生成时间不得晚于 now（体检日期可能就在最近几天）
        if rep_created > NOW:
            rep_created = NOW - timedelta(hours=random.randint(1, 20))
        express_no = f"SF{random.randint(10**11, 10**12 - 1)}" if rep_status == 3 else None
        express_date = (rep_created + timedelta(days=1)).date() if rep_status == 3 else None
        reports.append(dict(
            id=1000 + len(reports) + 1,
            appointment_id=apt_id,
            report_id=f"{0x65f0a1c2b3d4e5f6000000 + len(reports) * 7919:024x}",
            status=rep_status,
            file_url=f"/reports/2026/{exam_day:%m}/RPT{apt_id}.pdf",
            express_no=express_no,
            express_date=express_date,
            exam_date=exam_day,
            create_time=rep_created,
        ))
    apt_id += 1

# ---------------------------------------------------------------- 限流配置
limit_rows = []
day_count = {}
for a in appointments:
    if a["status"] != 4:
        day_count[a["appointment_date"]] = day_count.get(a["appointment_date"], 0) + 1

for i in range(21):
    d = TODAY + timedelta(days=i)
    max_limit = 120
    actual_limit = random.choice([60, 80, 90, 100, 120])
    cnt = day_count.get(d, 0)
    assert cnt <= actual_limit, f"{d} 预约 {cnt} 超过限流 {actual_limit}"
    remark = "周末班次，限流下调" if d.weekday() >= 5 else "常规工作日班次"
    limit_rows.append(dict(
        id=1000 + i + 1, appointment_date=d,
        actual_limit=actual_limit, max_limit=max_limit, actual_count=cnt,
        remark=remark, create_time=NOW - timedelta(days=7),
    ))

# ---------------------------------------------------------------- 输出 SQL
def emit_header():
    return [
        "-- ============================================================",
        "-- mnd-health-hub 测试数据（由 sql/test_data/gen_seed_data.py 生成）",
        f"-- 生成基准时间：{NOW:%Y-%m-%d %H:%M:%S}：seed=20261024（确定性）",
        "-- 可重复执行：先按本脚本独占的 id 区间 DELETE，再 INSERT（幂等）",
        "-- 回滚：执行 cleanup_test_data.sql",
        "-- ============================================================",
        "SET NAMES utf8mb3;",
        "",
        "-- 幂等：先清掉本脚本自己的 id 区间（1001-2000 / 2001-3000），",
        "-- 这些区间不包含任何既有业务数据，重复执行不会累积脏数据",
        "DELETE FROM med_exam_report        WHERE id BETWEEN 1001 AND 2000;",
        "DELETE FROM med_exam_appointment   WHERE id BETWEEN 1001 AND 2000;",
        "DELETE FROM med_appointment_limit  WHERE id BETWEEN 1001 AND 2000;",
        "DELETE FROM trade_order            WHERE order_id BETWEEN 1001 AND 2000;",
        "DELETE FROM crm_customer_im        WHERE id BETWEEN 2001 AND 3000;",
        "DELETE FROM crm_customer           WHERE id BETWEEN 1001 AND 2000;",
        "",
    ]


lines = emit_header()

lines.append("-- ---------- 1. 客户信息 crm_customer（新增 24 条，id 1001-1024）")
lines.append("INSERT INTO crm_customer (id, customer_name, gender, phone, photo_url, register_time) VALUES")
vals = []
for (i, n, g, ph, rt) in customers:
    vals.append(f"({i}, {sql_str(n)}, {sql_str(g)}, {sql_str(ph)}, NULL, {sql_str(rt)})")
lines.append(",\n".join(vals) + "\nON DUPLICATE KEY UPDATE customer_name=VALUES(customer_name);")
lines.append("")

lines.append("-- ---------- 2. 客户IM账号 crm_customer_im（前 20 个客户）")
lines.append("INSERT INTO crm_customer_im (id, customer_id, last_login_time) VALUES")
vals = []
for k, c in enumerate(customers[:20]):
    login = NOW - timedelta(days=random.randint(0, 15), hours=random.randint(0, 23))
    vals.append(f"({2001 + k}, {c[0]}, {sql_str(login)})")
lines.append(",\n".join(vals) + "\nON DUPLICATE KEY UPDATE last_login_time=VALUES(last_login_time);")
lines.append("")

lines.append("-- ---------- 3. 交易订单 trade_order（新增 60 条，order_id 1001-1060）")
lines.append("-- 金额按 promotion_rule(1) 双人同行折扣计算：(n/2)*0.5*p*2 + (n%2)*p")
lines.append("INSERT INTO trade_order (order_id, out_trade_no, customer_id, goods_id, goods_title,")
lines.append("    goods_price, goods_image, goods_description, quantity, total_amount, transaction_id,")
lines.append("    order_status, snapshot_id, out_refund_no, create_time, create_date, refund_time, refund_date) VALUES")
vals = []
for o in orders:
    vals.append("(" + ", ".join([
        sql_str(o["order_id"]), sql_str(o["out_trade_no"]), sql_str(o["customer_id"]),
        sql_str(o["goods_id"]), sql_str(o["goods_title"]), sql_str(f"{o['goods_price']:.2f}"),
        sql_str(o["goods_image"]), sql_str(o["goods_description"]), sql_str(o["quantity"]),
        sql_str(f"{o['total_amount']:.2f}"), sql_str(o["transaction_id"]),
        sql_str(o["order_status"]), sql_str(o["snapshot_id"]), sql_str(o["out_refund_no"]),
        sql_str(o["create_time"]), sql_str(o["create_date"]),
        sql_str(o["refund_time"]), sql_str(o["refund_date"]),
    ]) + ")")
lines.append(",\n".join(vals) + "\nON DUPLICATE KEY UPDATE total_amount=VALUES(total_amount);")
lines.append("")

lines.append("-- ---------- 4. 体检预约 med_exam_appointment（status 5/6 的订单 1:1）")
lines.append("INSERT INTO med_exam_appointment (id, appointment_no, order_id, appointment_date, patient_name,")
lines.append("    gender, id_card_no, birth_date, phone, address, company, status, checkin_time, create_time) VALUES")
vals = []
for a in appointments:
    vals.append("(" + ", ".join([
        sql_str(a["id"]), sql_str(a["appointment_no"]), sql_str(a["order_id"]),
        sql_str(a["appointment_date"]), sql_str(a["patient_name"]), sql_str(a["gender"]),
        sql_str(a["id_card_no"]), sql_str(a["birth_date"]), sql_str(a["phone"]),
        sql_str(a["address"]), sql_str(a["company"]), sql_str(a["status"]),
        sql_str(a["checkin_time"]), sql_str(a["create_time"]),
    ]) + ")")
lines.append(",\n".join(vals) + "\nON DUPLICATE KEY UPDATE patient_name=VALUES(patient_name);")
lines.append("")

lines.append("-- ---------- 5. 体检报告 med_exam_report（status=3 的预约）")
lines.append("INSERT INTO med_exam_report (id, appointment_id, report_id, status, file_url,")
lines.append("    express_no, express_date, exam_date, create_time) VALUES")
vals = []
for r in reports:
    vals.append("(" + ", ".join([
        sql_str(r["id"]), sql_str(r["appointment_id"]), sql_str(r["report_id"]),
        sql_str(r["status"]), sql_str(r["file_url"]), sql_str(r["express_no"]),
        sql_str(r["express_date"]), sql_str(r["exam_date"]), sql_str(r["create_time"]),
    ]) + ")")
lines.append(",\n".join(vals) + "\nON DUPLICATE KEY UPDATE status=VALUES(status);")
lines.append("")

lines.append("-- ---------- 6. 预约限流 med_appointment_limit（未来 21 天）")
lines.append("INSERT INTO med_appointment_limit (id, appointment_date, actual_limit, max_limit,")
lines.append("    actual_count, remark, create_time) VALUES")
vals = []
for l in limit_rows:
    vals.append("(" + ", ".join([
        sql_str(l["id"]), sql_str(l["appointment_date"]), sql_str(l["actual_limit"]),
        sql_str(l["max_limit"]), sql_str(l["actual_count"]),
        sql_str(l["remark"]), sql_str(l["create_time"]),
    ]) + ")")
lines.append(",\n".join(vals) + "\nON DUPLICATE KEY UPDATE actual_count=VALUES(actual_count);")
lines.append("")

with open("/home/sky/Projects/mnd-health-hub/sql/test_data/seed_test_data.sql", "w", encoding="utf-8") as f:
    f.write("\n".join(lines) + "\n")

# ---------------------------------------------------------------- 回滚脚本
rollback = [
    "-- ============================================================",
    "-- mnd-health-hub 测试数据回滚（删除 gen_seed_data.py 生成的全部数据）",
    "-- 按 id 区间精确删除，不触碰任何既有业务数据",
    "-- ============================================================",
    "SET NAMES utf8mb3;",
    "",
    "DELETE FROM med_exam_report        WHERE id BETWEEN 1001 AND 2000;",
    "DELETE FROM med_exam_appointment   WHERE id BETWEEN 1001 AND 2000;",
    "DELETE FROM med_appointment_limit  WHERE id BETWEEN 1001 AND 2000;",
    "DELETE FROM trade_order            WHERE order_id BETWEEN 1001 AND 2000;",
    "DELETE FROM crm_customer_im        WHERE id BETWEEN 2001 AND 3000;",
    "DELETE FROM crm_customer           WHERE id BETWEEN 1001 AND 2000;",
    "",
]
with open("/home/sky/Projects/mnd-health-hub/sql/test_data/cleanup_test_data.sql", "w", encoding="utf-8") as f:
    f.write("\n".join(rollback) + "\n")

# ---------------------------------------------------------------- 摘要
print("生成完成：")
print(f"  crm_customer           +{len(customers)}  (id 1001-{1000+len(customers)})")
print(f"  crm_customer_im        +{min(20, len(customers))}  (id 2001-{2000+min(20,len(customers))})")
print(f"  trade_order            +{len(orders)}  (order_id 1001-{1000+len(orders)})")
print(f"  med_exam_appointment   +{len(appointments)}  (id 1001-{1000+len(appointments)})")
print(f"  med_exam_report        +{len(reports)}")
print(f"  med_appointment_limit  +{len(limit_rows)}")
from collections import Counter
print(f"  订单状态分布: {dict(sorted(Counter(o['order_status'] for o in orders).items()))}")
print(f"  预约状态分布: {dict(sorted(Counter(a['status'] for a in appointments).items()))}")
print(f"  报告状态分布: {dict(sorted(Counter(r['status'] for r in reports).items()))}")
