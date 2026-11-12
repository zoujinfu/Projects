package com.mnd.healthhub;

import com.mnd.healthhub.async.AsyncInitWork;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.ServletComponentScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.mnd.healthhub.db.mapper")
@ServletComponentScan
@EnableAsync
@EnableCaching
@EnableScheduling
public class MndHealthHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(MndHealthHubApplication.class, args);
    }

    // 注入异步初始化对象
    @Resource
    private AsyncInitWork asyncInitWork;


    // Bean初始化完成后，Redis、数据库连接都已就绪
    @PostConstruct
    public void init() {
        asyncInitWork.initWork();
    }

}
