package com.mnd.healthhub.config;

import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.plugin.*;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.util.Properties;
import java.util.regex.Pattern;

@Intercepts({
        @Signature(type = StatementHandler.class, method = "prepare",
                   args = {Connection.class, Integer.class})
})
public class PaginationHintInterceptor implements Interceptor {

    private static final String HINT = "/* SHARDINGSPHERE_HINT: WRITE_ROUTE_ONLY=true */ ";

    private static final Pattern PAGINATION_PATTERN = Pattern.compile(
            "(?i).*LIMIT\\s+\\d*\\s*,\\s*\\d+.*", Pattern.DOTALL);

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        StatementHandler handler = (StatementHandler) invocation.getTarget();
        BoundSql boundSql = handler.getBoundSql();
        String originalSql = boundSql.getSql();

        if (PAGINATION_PATTERN.matcher(originalSql).matches()) {
            Field sqlField = BoundSql.class.getDeclaredField("sql");
            sqlField.setAccessible(true);
            sqlField.set(boundSql, HINT + originalSql);
        }

        return invocation.proceed();
    }

    @Override
    public Object plugin(Object target) {
        return Plugin.wrap(target, this);
    }

    @Override
    public void setProperties(Properties properties) {
    }
}
