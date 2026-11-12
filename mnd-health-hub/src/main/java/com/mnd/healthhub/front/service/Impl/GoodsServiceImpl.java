package com.mnd.healthhub.front.service.Impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.db.entity.GoodsSnapshotEntity;
import com.mnd.healthhub.db.mapper.GoodsSnapshotDao;
import com.mnd.healthhub.db.mapper.MedExamPackageMapper;
import com.mnd.healthhub.db.mapper.TradeOrderMapper;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.front.controller.form.PageQueryGoodsForm;
import com.mnd.healthhub.front.service.GoodsService;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class GoodsServiceImpl implements GoodsService {
    private final MedExamPackageMapper medExamPackageMapper;
    private final GoodsSnapshotDao goodsSnapshotDao;
    private final TradeOrderMapper tradeOrderMapper;

    @Override
    public Map<String, Object> getById(Integer id) {
        Map<String, Object> map = medExamPackageMapper.selectById(id);
        if (CollUtil.isEmpty(map)) {
            throw new HisException("商品不存在", 404);
        }
        String[] jsonFields = {"departmentExam", "labExam", "medicalExam", "otherExam", "tags"};
        for (String field : jsonFields) {
            String value = MapUtil.getStr(map, field);
            if (StrUtil.isNotBlank(value)) {
                map.put(field, JSONUtil.parseArray(value));
            }
        }
        return map;
    }

    @Override
    public Map<Integer, List<Map<String, Object>>> getTop4ByCategoryIds(@NotEmpty(message = "categoryIds不能为空") Integer[] categoryIds) {
        if (categoryIds == null || categoryIds.length < 3) {
            return new HashMap<>();
        }
        List<Map<String,Object>> allList = medExamPackageMapper.selectTop4ByCategoryIds(categoryIds[0], categoryIds[1],categoryIds[2]);

        Map<Integer, List<Map<String, Object>>> map = new HashMap<>();
        for (Map<String, Object> item : allList) {
            Integer categoryId = (Integer) item.get("category_id");
            map.computeIfAbsent(categoryId, k -> new ArrayList<>()).add(item);
        }
        return map;
    }

    @Override
    public PageResult<Map<String, Object>> queryPage(PageQueryGoodsForm form) {
        Integer pageNo = form.getPageNo();
        Integer pageSize = form.getPageSize();
        Integer startIndex = (pageNo - 1) * pageSize;
        Map<String,Object> param = BeanUtil.beanToMap(form);
        param.put("startIndex", startIndex);

        long total = medExamPackageMapper.selectPageCountListForFront(param);

        List<Map<String,Object>> records = new ArrayList<>();

        if (total > 0) {
            records = medExamPackageMapper.selectPageListForFront(param);
        }

        return PageResult.of(total, records);
    }

    @Override
    public Map<String, Object> getBySnapshotId(String snapshotId, Integer customerId) {
        GoodsSnapshotEntity goodsSnapshot = goodsSnapshotDao.getBySnapShotId(snapshotId);
        if (goodsSnapshot == null) {
            throw new HisException("商品快照不存在", 404);
        }
        // 业务端（customerId 非空）必须做归属校验：客户只能看自己下过单的那份快照，
        // 否则拿到别人的快照 ID 就能越权预览。mis 端不需要限制，调用时传 null 即跳过。
        if (customerId != null) {
            int count = tradeOrderMapper.countByCustomerIdAndSnapshotId(customerId, snapshotId);
            if (count == 0) {
                throw new HisException("无权查看该商品快照", 403);
            }
        }
        return BeanUtil.beanToMap(goodsSnapshot);
    }
}
