package com.mnd.healthhub;
import com.mnd.healthhub.db.mapper.SysUserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Set;

@SpringBootTest
class MndHealthHubApplicationTests {

    @Autowired
    private SysUserMapper sysUserMapper;

    @Test
    void test01() {
        Set<String> permissions = sysUserMapper.selectPermissionsByUserId(1);
        permissions.forEach(System.out::println);
    }

}
