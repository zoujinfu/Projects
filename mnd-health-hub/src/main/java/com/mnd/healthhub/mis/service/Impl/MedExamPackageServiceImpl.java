package com.mnd.healthhub.mis.service.Impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.MD5;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.mnd.healthhub.common.JsonUtil;
import com.mnd.healthhub.common.MinIO;
import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.common.constant.RedisKeyConstant;
import com.mnd.healthhub.db.entity.MedExamPackageEntity;
import com.mnd.healthhub.db.mapper.MedExamPackageMapper;
import com.mnd.healthhub.exception.HisException;
import com.mnd.healthhub.mis.controller.form.SaveMedExamPackageForm;
import com.mnd.healthhub.mis.controller.form.UpdateMedExamPackageForm;
import com.mnd.healthhub.mis.service.MedExamPackageService;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.repository.query.Param;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


@Service
@RequiredArgsConstructor
@Slf4j
public class MedExamPackageServiceImpl implements MedExamPackageService {

    private final MedExamPackageMapper medExamPackageMapper;
    private final MinIO minIo;

    @Override
    public PageResult<Map<String, Object>> pageResult(Map<String, Object> params) {
        //query total count
        Long total = medExamPackageMapper.selectPageCount(params);
        log.info("totalCount: {}", total);
        //2.if total count larger than page size, then query page list
        List<Map<String, Object>> pageList = new ArrayList<>();
        if (total > 0) {
            pageList = medExamPackageMapper.selectPageList(params);
            log.info("pageList: {}", pageList);

        }
        return PageResult.of(total, pageList);

    }

    @Override
    public String uploadImage(@Param("file") MultipartFile file) {
        //get file extension
        String originalFilename = file.getOriginalFilename();
        String extension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf("."));
        }

        String fileName = IdUtil.simpleUUID() + extension;
        String filePath = "front/goods/" + fileName;
        minIo.uploadImage(filePath, file);

        return filePath;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(SaveMedExamPackageForm form) {


        MedExamPackageEntity entity = BeanUtil.toBean(form, MedExamPackageEntity.class,
                CopyOptions.create().setIgnoreProperties("departmentExam", "labExam",
                        "medicalExam", "otherExam", "tags"));
        entity.setDepartmentExam(JsonUtil.toJsonStr(form.getDepartmentExam()));
        entity.setLabExam(JsonUtil.toJsonStr(form.getLabExam()));
        entity.setMedicalExam(JsonUtil.toJsonStr(form.getMedicalExam()));
        entity.setOtherExam(JsonUtil.toJsonStr(form.getOtherExam()));
        entity.setTags(JsonUtil.toJsonStr(form.getTags()));

        String md5Hash = generateMd5Hash(entity);
        entity.setMd5Hash(md5Hash);

        MedExamPackageEntity goods = medExamPackageMapper.selectByMd5Hash(md5Hash);
        if (goods != null) {
            throw new HisException("体检套餐已经存在", 409);
        }

        // 编码是唯一索引，提前拦截避免落到数据库抛 500
        if (medExamPackageMapper.countByPackageCode(form.getPackageCode()) > 0) {
            throw new HisException("套餐编码已存在：" + form.getPackageCode(), 409);
        }

        int rows = medExamPackageMapper.insert(entity);

        if (rows != 1) {
            throw new HisException("套餐保存失败", 500);
        }

        log.info("体检套餐保存成功: packageCode={}", entity.getPackageCode());

    }

    @Override
    public Map<String, Object> getById(Integer id) {
        Map<String, Object> map = medExamPackageMapper.selectById(id);
        if (CollUtil.isEmpty(map)) {
            throw new HisException("体检套餐不存在", 404);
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
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = RedisKeyConstant.CACHE_GOODS, key = "#form.id")
    public void update(UpdateMedExamPackageForm form) {
        MedExamPackageEntity entity = BeanUtil.toBean(form, MedExamPackageEntity.class,
                CopyOptions.create().setIgnoreProperties("departmentExam", "labExam",
                        "medicalExam", "otherExam", "tags"));
        entity.setDepartmentExam(JsonUtil.toJsonStr(form.getDepartmentExam()));
        entity.setLabExam(JsonUtil.toJsonStr(form.getLabExam()));
        entity.setMedicalExam(JsonUtil.toJsonStr(form.getMedicalExam()));
        entity.setOtherExam(JsonUtil.toJsonStr(form.getOtherExam()));
        entity.setTags(JsonUtil.toJsonStr(form.getTags()));

        String md5Hash = generateMd5Hash(entity);
        entity.setMd5Hash(md5Hash);

        int rows = medExamPackageMapper.update(entity);

        if (rows != 1) {
            throw new HisException("套餐更新失败", 500);
        }

        log.info("体检套餐更新成功: packageCode={}", entity.getPackageCode());

    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = RedisKeyConstant.CACHE_GOODS, key = "#id")
    public void uploadExamItems(Integer id, MultipartFile file) {
        //1. check file is empty
        if (file.isEmpty()) {
            throw new HisException("文件不能为空", 400);
        }
        //2. check file type
        String filename = file.getOriginalFilename();
        String lowerName = filename == null ? null : filename.toLowerCase();
        if (lowerName == null || !(lowerName.endsWith(".xls") || lowerName.endsWith(".xlsx"))) {
            throw new HisException("文件格式错误，仅支持上传xls或xlsx文件", 400);
        }
        //3. check file size
        if (file.getSize() > 1024 * 1024 * 20) {
            throw new HisException("文件大小不能超过20MB", 400);
        }
        //4. check package exists: 前置校验，避免给不存在的套餐上传文件后在 MinIO 留下孤儿对象
        if (medExamPackageMapper.selectEntityById(id) == null) {
            throw new HisException("体检套餐不存在", 404);
        }

        List<Map<String, String>> list = new ArrayList<>();

        try (BufferedInputStream in = new BufferedInputStream(file.getInputStream())) {

            Workbook workbook = WorkbookFactory.create(in);
            // get first sheet
            Sheet sheet = workbook.getSheetAt(0);
            // get last row num
            int lastRowNum = sheet.getLastRowNum();
            for (int i = 1; i <= lastRowNum; i++) {
                Row row = sheet.getRow(i);
                if (row == null) {
                    continue;
                }

                String place = getCellCellValue(row.getCell(0));
                String name = getCellCellValue(row.getCell(1));
                String item = getCellCellValue(row.getCell(2));
                String type = getCellCellValue(row.getCell(3));
                String code = getCellCellValue(row.getCell(4));
                String sex = getCellCellValue(row.getCell(5));
                String value = getCellCellValue(row.getCell(6));
                String template = getCellCellValue(row.getCell(7));

                if (StringUtils.isAllBlank(place, name, item, type, code, sex, value, template)) {
                    continue;
                }

                Map<String, String> examItem = new LinkedHashMap<>();
                examItem.put("place", place);
                examItem.put("name", name);
                examItem.put("item", item);
                examItem.put("type", type);
                examItem.put("code", code);
                examItem.put("sex", sex);
                examItem.put("value", value);
                examItem.put("template", template);
                list.add(examItem);

            }

            if (list.isEmpty()) {
                throw new HisException("文件内容为空或格式错误", 400);
            }

        } catch (Exception e) {
            log.error("解析excel文件失败", e);
            throw new HisException("解析excel文件失败" + e.getMessage(), 500);
        }

        // upload file to minio server
        String medExamPackageId = String.valueOf(id);
        String path = "mis/goods/exam_items/" + medExamPackageId + ".xlsx";
        minIo.uploadExcel(path, file);

        // update package data to database table
        // 注意：md5_hash 只由 save / update 维护（表示套餐「表单内容」指纹，两个 Form 里都没有 examItems 字段）。
        // 导入项目不改动它，否则 save() 中 selectByMd5Hash 的重复检测会对不上。
        String examItems = JSONUtil.parseArray(list).toString();
        Map<String, Object> param = Map.of("examItems", examItems, "id", id);
        int rows = medExamPackageMapper.updateExamItems(param);
        if (rows != 1) {
            throw new HisException("套餐更新失败", 500);
        }
        log.info("成功更新了具体的体检项目: ID={}", id);

    }

    @Override
    public void downloadExamItems(Integer id, HttpServletResponse response) {
        String filename = id + ".xlsx";
        String path = "mis/goods/exam_items/" + filename;

        // 先确认对象存在再写响应头：否则异常抛出时响应头已提交，前端会收到「带附件头 + 500 + 空包体」
        if (!minIo.exists(path)) {
            throw new HisException("该套餐还没有上传检查项目文档", 404);
        }

        try {
            response.setHeader("Content-Disposition", "attachment; filename=" + filename);
            response.setContentType("application/x-download");
            response.setCharacterEncoding("UTF-8");

            try (InputStream in = minIo.downloadFile(path);
                 BufferedInputStream bin = new BufferedInputStream(in);
                 ServletOutputStream out = response.getOutputStream();
                 BufferedOutputStream bout = new BufferedOutputStream(out)) {
                bin.transferTo(bout);
            }
        } catch (Exception e) {
            log.error("下载体检项目失败,id: {}", id, e);
            throw new HisException("文档下载失败");
        }
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = RedisKeyConstant.CACHE_GOODS, key = "#id")
    public void updateStatus(Integer id, Integer status) {
        MedExamPackageEntity entity = medExamPackageMapper.selectEntityById(id);
        if (entity == null) {
            throw new HisException("体检套餐不存在", 404);
        }
        entity.setStatus(status);
        medExamPackageMapper.updateStatus(entity);
        log.info("成功更新了体检套餐状态: ID={}, STATUS={}", id, status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBatch(@NotEmpty(message = "ids不能为空") Integer[] ids) {

        List<String> images = medExamPackageMapper.selectImagesByIds(ids);

        int rows = medExamPackageMapper.deleteByIds(ids);
        if (rows != ids.length) {
            throw new HisException("体检套餐删除失败", 500);
        }

        // 清除缓存
        for (Integer id : ids) {
            cacheEvictGoods(id);
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                asyncDeleteCoverImages(images);
            }
        });
    }

    @CacheEvict(cacheNames = RedisKeyConstant.CACHE_GOODS, key = "#id")
    public void cacheEvictGoods(Integer id) {

    }


    @Async("taskExecutor")
    public void asyncDeleteCoverImages(List<String> images) {
        if (CollUtil.isEmpty(images)) {
            log.warn("图片集合为空,无须删除");
        }

        List<String> failedImages = new ArrayList<>();
        images.forEach(image -> {
            try {
                minIo.deleteFile(image);
                log.info("成功删除了图片: {}", image);
            } catch (HisException e) {
                log.error("删除图片失败,图片路径: {}", image, e);
                failedImages.add(image);
            }
        });

        if (!failedImages.isEmpty()) {
            log.error("以下图片删除失败:{}", failedImages);
        }
    }

    private String getCellCellValue(Cell cell) {
        if (cell == null) {
            return "";
        }
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> String.valueOf((long) cell.getNumericCellValue());
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> "";
        };
    }

    private String generateMd5Hash(MedExamPackageEntity entity) {
        JSONObject json = JSONUtil.parseObj(entity);

        json.remove("id");
        json.remove("categoryId");
        json.remove("salesVolume");
        json.remove("status");
        json.remove("md5Hash");
        json.remove("createTime");
        json.remove("updateTime");

        return MD5.create().digestHex(json.toString()).toUpperCase();

    }
}