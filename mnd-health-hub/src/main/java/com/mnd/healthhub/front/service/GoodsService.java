package com.mnd.healthhub.front.service;

import com.mnd.healthhub.common.PageResult;
import com.mnd.healthhub.front.controller.form.PageQueryGoodsForm;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

import java.util.List;
import java.util.Map;

public interface GoodsService {
    /**
     * 根据商品id查询商品信息
     *
     * @param id 商品id
     * @return 商品信息
     */
    Map<String, Object> getById(Integer id);

    Map<Integer, List<Map<String, Object>>> getTop4ByCategoryIds(@NotEmpty(message = "categoryIds不能为空") Integer[] categoryIds);

    PageResult<Map<String, Object>> queryPage(@Valid PageQueryGoodsForm form);

    Map<String, Object> getBySnapshotId(@NotBlank(message = "商品快照id不能为空") @Pattern(regexp = "^[0-9a-z]{24}$",message = "商品快照id内容错误") String snapshotId, Integer customerId);
}
