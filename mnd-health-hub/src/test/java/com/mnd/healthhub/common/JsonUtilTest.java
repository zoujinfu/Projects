package com.mnd.healthhub.common;

import com.mnd.healthhub.exception.HisException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonUtilTest {

    @Test
    void toJsonStr_emptyReturnsNull() {
        assertNull(JsonUtil.toJsonStr(null));
        assertNull(JsonUtil.toJsonStr(""));
        assertNull(JsonUtil.toJsonStr("   "));
        assertNull(JsonUtil.toJsonStr(List.of()));
        assertNull(JsonUtil.toJsonStr(new Integer[0]));
        assertNull(JsonUtil.toJsonStr(Map.of()));
    }

    @Test
    void toJsonStr_listAndArray() {
        assertEquals("[1,2,3]", JsonUtil.toJsonStr(List.of(1, 2, 3)));
        assertEquals("[1,2,3]", JsonUtil.toJsonStr(new Integer[]{1, 2, 3}));
        assertTrue(JsonUtil.toJsonStr(List.of(Map.of("a", 1))).contains("\"a\""));
    }

    @Test
    void toArray_parsesIntegerList() {
        Integer[] array = JsonUtil.toArray("[1,2,3]", Integer.class);
        assertArrayEquals(new Integer[]{1, 2, 3}, array);
        assertNull(JsonUtil.toArray(null, Integer.class));
    }

    @Test
    void toList_parsesStringList() {
        List<String> list = JsonUtil.toList("[\"a\",\"b\"]", String.class);
        assertEquals(List.of("a", "b"), list);
        assertNull(JsonUtil.toList("", String.class));
    }

    @Test
    void invalidJson_throwsHisException() {
        assertThrows(HisException.class, () -> JsonUtil.toList("not-json", Integer.class));
        assertThrows(HisException.class, () -> JsonUtil.toMap("not-json"));
        assertThrows(HisException.class, () -> JsonUtil.toBean("not-json", Map.class));
    }

    @Test
    void toBean_and_toMap() {
        Map<String, Object> map = JsonUtil.toMap("{\"a\":1}");
        assertEquals(1, map.get("a"));
        assertNull(JsonUtil.toMap(null));
    }
}
