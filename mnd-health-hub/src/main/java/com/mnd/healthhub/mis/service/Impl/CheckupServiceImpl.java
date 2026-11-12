package com.mnd.healthhub.mis.service.Impl;

import cn.hutool.core.date.DateUtil;
import com.mnd.healthhub.db.mapper.CheckupResultDao;
import com.mnd.healthhub.mis.service.CheckupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * checkup 业务实现
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CheckupServiceImpl implements CheckupService {

    private final CheckupResultDao checkupResultDao;

    @Override
    public Map<String, Object> getCheckupByPlace(String uuid, String place) {
        List<Map> checkList = checkupResultDao.selectCheckupByPlace(uuid, place);
        boolean hasCheckupResults = checkupResultDao.hasCheckupResults(uuid,place);
        Map<String, Object> map = new HashMap<>();
        map.put("checkList", checkList);
        map.put("hasCheckupResults", hasCheckupResults);
        return map;
    }

    @Override
    public void addResult(int doctorId, String doctorName, String uuid, String place, String template, List item) {
        Map map = new HashMap<>();
        map.put("doctorId", doctorId);
        map.put("doctorName", doctorName);
        map.put("date", DateUtil.today());
        map.put("place", place);
        map.put("template", template);
        map.put("item", item);
        checkupResultDao.addResult(uuid,place,map)  ;
    }
}
