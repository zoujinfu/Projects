package com.mnd.healthhub.mis.service.Impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.IdcardUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.qrcode.QrCodeUtil;
import cn.hutool.extra.qrcode.QrConfig;
import com.mnd.healthhub.common.FaceAuthUtil;
import com.mnd.healthhub.common.MinIO;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.db.mapper.*;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.mis.controller.form.PageQueryAppointmentForm;
import com.mnd.healthhub.mis.service.AppointmentService;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class AppointmentServiceImpl implements AppointmentService {

    private final MedAppointmentLimitMapper medAppointmentLimitMapper;
    private final MedExamAppointmentMapper medExamAppointmentMapper;
    private final FaceAuthUtil faceAuthUtil;
    private final MinIO minIO;
    private final GoodsSnapshotDao goodsSnapshotDao;
    private final CheckupResultDao checkupResultDao;
    private final MedExamPackageMapper medExamPackageMapper;
    private final TradeOrderMapper tradeOrderMapper;
    private final MedExamReportMapper medExamReportMapper;

    @Override
    public List<Map<String, Object>> getByOrderId(Integer orderId) {
        return medAppointmentLimitMapper.selectByOrderId(orderId);
    }

    @Override
    public PageResult<Map<String, Object>> queryPage(PageQueryAppointmentForm form) {
        Integer pageNo = form.getPageNo();
        Integer pageSize = form.getPageSize();

        Map<String, Object> params = BeanUtil.beanToMap(form);
        params.put("startIndex", (pageNo - 1) * pageSize);

        long total = medExamAppointmentMapper.selectPageCountForMis(params);

        List<Map<String, Object>> records = new ArrayList<>();
        if (total > 0) {
            records = medExamAppointmentMapper.selectPageListForMis(params);
        }

        return PageResult.of(total, records);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeByIds(@NotEmpty(message = "ids不能为空") List<Integer> ids) {
        int rows = medExamAppointmentMapper.deleteBatchIds(ids);
        if (rows != ids.size()) {
            throw new HisException("删除失败",500);
        }
        log.info("删除成功，影响行数：{}", rows);
    }

    @Override
    public int hasAppointmentInToday(Map<String, Object> param) {
        Map<String, Object> map = medExamAppointmentMapper.selectAppointInToday(param);
        if (CollUtil.isEmpty(map)) {
            log.info("今日无预约，参数：{}", param);
            return 0;
        }
        int status = MapUtil.getInt(map, "status", 0);
        if (status == 1) {
            log.info("今日有预约，未签到，预约信息：{}", map);
            return 1;
        } else {
            log.warn("今日有预约，已签到/已结束，预约信息：{}", map);
            return -1;
        }
    }

    /**
     * 查当天待签到的预约主键。
     *
     * @return 预约 id；当天无「未签到」记录时返回 null
     */
    private Integer findTodayCheckinId(Map<String, Object> param) {
        Map<String, Object> map = medExamAppointmentMapper.selectAppointInToday(param);
        if (CollUtil.isEmpty(map) || MapUtil.getInt(map, "status", 0) != 1) {
            return null;
        }
        return MapUtil.getInt(map, "id");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean checkin(Map<String, Object> params) {

        String idCardNo = MapUtil.getStr(params, "idCardNo");
        String name = MapUtil.getStr(params, "patientName");
        String sex = IdcardUtil.getGenderByIdCard(idCardNo) == 1 ? "男" : "女";
        String photo_1 = MapUtil.getStr(params, "photo_1");
        String photo_2 = MapUtil.getStr(params, "photo_2");

        // 0. 幂等前置校验：只有「今日有预约且未签到」才允许往下走。
        //    否则重复点签到会重复上传照片、重复插入体检结果（Mongo 无唯一约束，挡不住重复数据）。
        Map<String, Object> checkParam = new HashMap<>();
        checkParam.put("idCardNo", idCardNo);
        checkParam.put("patientName", name);
        checkParam.put("gender", sex);
        int todayStatus = hasAppointmentInToday(checkParam);
        if (todayStatus == 0) {
            log.warn("签到失败，今日无该客户的预约，身份证号：{}", idCardNo);
            throw new HisException("今日无预约，无法签到", 400);
        }
        if (todayStatus != 1) {
            log.warn("签到失败，该客户今日已签到或已结束，身份证号：{}", idCardNo);
            throw new HisException("该客户今日已签到，请勿重复操作", 400);
        }

        // 0.1 先把这次要签的预约主键定下来。
        //     后面改状态、查预约号都必须认准这一条：同一个人当天可能有多个套餐，
        //     按身份证号批量更新会一次改掉多行，按身份证号回查也可能查到另一条。
        Integer appointmentId = findTodayCheckinId(checkParam);
        if (appointmentId == null) {
            log.warn("签到失败，未定位到今日待签到的预约，身份证号：{}", idCardNo);
            throw new HisException("今日无预约，无法签到", 400);
        }

        // 拿到当前这条预约的快照ID先留着：人脸通过后再查会读到从库，可能因复制延迟拿错数据。
        // 必须按 appointmentId 查——按身份证号查会在「同一人当天两个套餐」时命中两行，
        // MyBatis selectOne 直接抛异常，签到永远失败；而且预约号与快照也可能错配。
        Map<String, Object> appointmentInfo =
                medAppointmentLimitMapper.selectAppointmentNoAndSnapshotId(appointmentId);
        if (CollUtil.isEmpty(appointmentInfo)) {
            log.error("查询预约信息失败，预约ID：{}，身份证号：{}", appointmentId, idCardNo);
            throw new HisException("查询预约信息失败，没有该订单");
        }
        String snapshotId = MapUtil.getStr(appointmentInfo, "snapshotId");

        log.info("开始签到: 预约ID：{}, 身份证号：{}, 姓名：{}, 性别：{}", appointmentId, idCardNo, name, sex);
        boolean success = faceAuthUtil.verifyFaceModel(name, idCardNo, sex, photo_1, photo_2);

        if (!success) {
            log.error("人脸验证失败，签到失败,身份证号：{}", idCardNo);
            return false;
        }

        String filename = idCardNo + "_" + System.currentTimeMillis() + ".jpg";
        String path = "checkin/" + filename;
        log.info("开始上传图片到MinIO，路径：{}", path);
        minIO.uploadImage(path, photo_2);
        log.info("图片上传成功，路径：{}", path);

        int rows = medExamAppointmentMapper.updateStatusById(appointmentId);
        if (rows != 1) {
            // 走到这里只有一种可能：并发重复签到，另一次请求已经把它改成 2 了（乐观锁 status = 1 不再命中）
            log.error("更新预约状态失败，预约ID：{}，影响行数：{}", appointmentId, rows);
            throw new HisException("该客户今日已签到，请勿重复操作", 400);
        }

        log.info("签到预约成功，预约ID：{}，身份证号：{}", appointmentId, idCardNo);

        String appointmentNo = MapUtil.getStr(appointmentInfo, "appointmentNo");
        log.info("查询到预约信息, 预约号：{}, 快照ID：{}", appointmentNo, snapshotId);

        List<Map> checkup = goodsSnapshotDao.searchCheckup(snapshotId,sex);
        if (CollUtil.isEmpty(checkup)) {
            log.error("查询体检信息内容失败，没有该订单，快照ID：{}", snapshotId);
            throw new HisException("查询体检信息内容失败，没有该订单");
        }

        log.info("查询到体检项目数量：{}", checkup.size());

        boolean result = checkupResultDao.insert(appointmentNo,checkup);
        if (!result) {
            log.error("插入体检结果失败，预约号：{}", appointmentNo);
            throw new HisException("插入体检结果失败");
        }

        log.info("插入体检结果成功，预约号：{}", appointmentNo);

        log.info("签到预约成功，身份证号：{}", idCardNo);

        return true;


    }

    @Override
    public Map<String, Object> loadGuidanceInfo(Integer id) {

        log.info("开始加载导诊信息，预约ID：{}", id);
        Map<String,Object> map = medAppointmentLimitMapper.selectSummaryById(id);

        if (CollUtil.isEmpty(map)) {
            log.error("查询预约信息失败，没有该订单，预约ID：{}", id);
            throw new HisException("查询预约信息失败，没有该订单");
        }

        QrConfig qrConfig = new QrConfig();
        qrConfig.setWidth(100);
        qrConfig.setHeight(100);
        qrConfig.setMargin(0);

        String snapshotId = MapUtil.getStr(map, "snapshotId");
        String gender = MapUtil.getStr(map, "gender");
        String appointmentNo = MapUtil.getStr(map, "appointmentNo");

        if (StrUtil.isBlank(appointmentNo)) {
            log.error("预约记录缺少预约号,无法生成二维码,预约ID：{}", id);
            throw new HisException("预约记录缺少预约号", 400);
        }

        String qrCodeBase64 = QrCodeUtil.generateAsBase64(appointmentNo, qrConfig,"jpg");
        map.put("qrCodeBase64",qrCodeBase64);
        log.info("生成的二维码Base64：{}", qrCodeBase64);

        List<Map> checkList = goodsSnapshotDao.searchCheckup(snapshotId,gender);
        log.info("查询到体检项目数量：{}", checkList.size());

        Set<Map<String,Object>> checkSet = new HashSet<>();
        if (CollUtil.isNotEmpty(checkList)) {
            for (Map item : checkList) {
                Map<String,Object> temp = new HashMap<>();
                temp.put("place",MapUtil.getStr(item, "place"));
                temp.put("name",MapUtil.getStr(item, "name"));
                checkSet.add(temp);
            }
        }

        map.put("checkup",checkSet);
        log.info("去重后体检项目数量：{}", checkSet.size());

        log.info("加载导诊信息成功，预约编号：{}", appointmentNo);
        return map;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateAppointmentStatus(Map<String, Object> param) {

        String appointmentNo = MapUtil.getStr(param, "appointmentNo");
        Integer status = MapUtil.getInt(param, "status");
        log.info("更新预约状态，预约号：{}，状态：{}", appointmentNo, status);

        // ① 先查预约。一次查询管三件事：是否存在、是否已完成、把主键提前取出来。
        //    不能等改完状态再查——查不到时就成了「状态已改、下挂数据没写全」的不一致。
        Map<String, Object> appointment = medExamAppointmentMapper.selectByAppointNo(appointmentNo);
        if (CollUtil.isEmpty(appointment)) {
            log.warn("预约不存在，预约号：{}", appointmentNo);
            throw new HisException("预约不存在，请核对预约号", 400);
        }
        Integer appointmentId = MapUtil.getInt(appointment, "id");
        Integer currentStatus = MapUtil.getInt(appointment, "status");
        if (currentStatus != null && currentStatus == 3) {
            log.warn("预约已完成体检，拒绝重复操作，预约号：{}", appointmentNo);
            throw new HisException("该预约已完成体检，请勿重复操作", 400);
        }

        // ② 非「完成体检」的状态变更（体检中、取消等），不涉及下挂数据，改完即返回
        if (status != 3) {
            int rows = medExamAppointmentMapper.updateStatusByAppointNo(appointmentNo, status);
            if (rows != 1) {
                log.warn("更新预约状态未命中，预约号：{}，目标状态：{}", appointmentNo, status);
                throw new HisException("预约状态变更失败，请刷新后重试", 400);
            }
            log.info("预约状态更新成功，预约号：{}，状态：{}", appointmentNo, status);
            return true;
        }

        // ③ 完成体检：所有前置依赖校验通过之后，才允许改库。
        //    早前是先改状态、后查体检结果，查不到直接 return false；
        //    但 @Transactional 只认异常、不认返回值，事务照样提交 ——
        //    结果「预约已标记完成、体检报告却没生成」，且重试被 status != 3 挡住，永久卡死。
        String reportId = checkupResultDao.findIdByAppointNo(appointmentNo);
        if (StrUtil.isBlank(reportId)) {
            log.warn("未查询到体检结果，无法完成体检，预约号：{}", appointmentNo);
            throw new HisException("未查询到该预约的体检结果，无法完成体检", 400);
        }

        // med_exam_report.appointment_id 上有唯一约束。先查重，
        // 避免重复完成时撞唯一键抛 DuplicateKeyException，被全局兜底成 500「未知异常」。
        int reportCount = medExamReportMapper.countByAppointmentId(appointmentId);
        if (reportCount > 0) {
            log.warn("该预约已生成体检报告，预约号：{}，报告数：{}", appointmentNo, reportCount);
            throw new HisException("该预约已生成体检报告，请勿重复操作", 400);
        }

        // ④ 改预约状态
        int rows = medExamAppointmentMapper.updateStatusByAppointNo(appointmentNo, status);
        if (rows != 1) {
            log.warn("更新预约状态未命中，预约号：{}，影响行数：{}", appointmentNo, rows);
            throw new HisException("预约状态已变更，请刷新后重试", 400);
        }

        // ⑤ 订单结算：该订单下所有预约都完成了，才把订单置为已完成。
        //    这里不能「先查份数再在 Java 里比较」——同一个事务里刚把这张预约改成 3，
        //    紧接着的读在读写分离下会落到从库，拿到的还是改之前的状态，
        //    已完成数算出来偏小，与份数永远不相等，订单就结算不了（实测踩过）。
        //    判断下推到写语句里，读写必然在同一节点，结果才准。
        Map<String, Object> orderInfo = tradeOrderMapper.selectOrderIsFinished(appointmentNo);
        if (CollUtil.isEmpty(orderInfo)) {
            log.error("查询订单信息失败，预约号：{}", appointmentNo);
            throw new HisException("查询订单信息失败，预约号：" + appointmentNo, 400);
        }
        Integer orderId = MapUtil.getInt(orderInfo, "orderId");

        int settled = tradeOrderMapper.settleOrderIfAllFinished(orderId);
        if (settled == 1) {
            log.info("订单体检全部完成，已结算为已完成，订单ID：{}", orderId);
        } else {
            // 影响 0 行不是错误：要么份数还没齐，要么已经是完成态
            log.info("订单暂不结算（份数未齐或已完成），订单ID：{}，预约号：{}", orderId, appointmentNo);
        }

        // ⑥ 生成体检报告
        param.put("reportId", reportId);
        param.put("appointmentId", appointmentId);

        rows = medExamReportMapper.insert(param);
        if (rows != 1) {
            log.error("插入体检报告失败，预约号：{}，影响行数：{}", appointmentNo, rows);
            throw new HisException("生成体检报告失败，预约号：" + appointmentNo, 400);
        }

        log.info("完成体检成功，预约号：{}，预约ID：{}，报告ID：{}", appointmentNo, appointmentId, reportId);
        return true;
    }

    @Override
    public Map<String, Object> getAppointmentInfo(String appointmentNo) {

        Map<String,Object> map = medExamAppointmentMapper.selectByAppointmentNo(appointmentNo);

        if (CollUtil.isEmpty(map)) {
            log.error("该体检人没有预约,预约号: {}", appointmentNo);
            throw new HisException("该体检人没有预约",400);
        }

        int status = MapUtil.getInt(map, "status");

        log.info("查询用户预约信息状态成功,预约号: {},状态: {}", appointmentNo, status);



        if (status == 1) {
            log.warn("用户未签到，预约号：{}", appointmentNo);
            throw new HisException("用户未签到，请先签到", 400);
        } else if(status == 4) {
            log.warn("用户已取消预约，预约号：{}", appointmentNo);
            throw new HisException("用户已取消预约，请勿重复操作", 400);
        }

        return map;

    }


}