package com.mnd.healthhub.common;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.mnd.healthhub.exception.HisException;

import java.lang.reflect.Array;
import java.util.List;
import java.util.Map;

public final class JsonUtil {

    private JsonUtil() {
    }

    public static String toJsonStr(Object value) {
        if (isEmptyForJson(value)) {
            return null;
        }
        try {
            return JSONUtil.toJsonStr(value);
        } catch (Exception e) {
            throw new HisException("JSON序列化失败", e);
        }
    }

    public static <T> List<T> toList(String json, Class<T> clazz) {
        if (StrUtil.isBlank(json)) {
            return null;
        }
        try {
            return JSONUtil.toList(json, clazz);
        } catch (Exception e) {
            throw new HisException("JSON反序列化失败", e);
        }
    }

    @SuppressWarnings("unchecked")
    public static <T> T[] toArray(String json, Class<T> clazz) {
        List<T> list = toList(json, clazz);
        if (list == null) {
            return null;
        }
        T[] array = (T[]) Array.newInstance(clazz, list.size());
        return list.toArray(array);
    }

    public static Map<String, Object> toMap(String json) {
        if (StrUtil.isBlank(json)) {
            return null;
        }
        try {
            return JSONUtil.parseObj(json);
        } catch (Exception e) {
            throw new HisException("JSON反序列化失败", e);
        }
    }

    public static <T> T toBean(String json, Class<T> clazz) {
        if (StrUtil.isBlank(json)) {
            return null;
        }
        try {
            return JSONUtil.toBean(json, clazz);
        } catch (Exception e) {
            throw new HisException("JSON反序列化失败", e);
        }
    }

    private static boolean isEmptyForJson(Object value) {
        if (value == null) {
            return true;
        }
        if (value instanceof CharSequence text) {
            return StrUtil.isBlank(text);
        }
        if (value instanceof Iterable<?> iterable) {
            return !iterable.iterator().hasNext();
        }
        if (value instanceof Map<?, ?> map) {
            return map.isEmpty();
        }
        if (value.getClass().isArray()) {
            return Array.getLength(value) == 0;
        }
        return false;
    }
}
