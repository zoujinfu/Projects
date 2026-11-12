package com.mnd.healthhub.mis.service.Impl;

import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.db.entity.MedDepartmentFlowEntity;
import com.mnd.healthhub.db.mapper.FlowRegulationMapper;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.mis.service.FlowRegulationService;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * FlowRegulation 业务实现
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FlowRegulationServiceImpl implements FlowRegulationService {

    private final FlowRegulationMapper flowRegulationMapper;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public List<String> getDepartmentNames() {
        return flowRegulationMapper.getDepartmentNames();
    }

    @Override
    public PageResult<MedDepartmentFlowEntity> queryPage(Map<String, Object> params) {
        long total = flowRegulationMapper.selectPageCount(params);
        List<MedDepartmentFlowEntity> records = new ArrayList<>();
        if (total > 0) {
            records = flowRegulationMapper.selectPageList(params);
        }
        return PageResult.of(total, records);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(MedDepartmentFlowEntity entity) {
        int rows = flowRegulationMapper.insert(entity);
        if (rows != 1) {
            throw new HisException("部门调控规则保存失败",500);
        }

        log.info("部门调流规则保存成功，部门名={}", entity.getDepartmentName());
    }

    @Override
    public MedDepartmentFlowEntity findById(Integer id) {
        MedDepartmentFlowEntity entity = flowRegulationMapper.selectById(id);
        if (entity == null) {
            throw new HisException("部门调流规则不存在", 404);
        }

        return  entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(MedDepartmentFlowEntity entity) {
        int rows = flowRegulationMapper.update(entity);
        if (rows != 1) {
            throw new HisException("部门调流规则更新失败", 500);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeByIds(@NotEmpty(message = "ids不能为空") Integer[] ids) {
        int rows = flowRegulationMapper.deleteBatchIds(List.of(ids));
        if (rows != ids.length) {
            log.warn("部门调流规则删除失败，共{}条数据，实际删除{}条", ids.length, rows);
            throw new HisException("部门调流规则删除失败", 500);
        }
        log.info("部门调流规则删除成功，共{}条数据", rows);
    }


}
