package com.inspien.eai.config;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The carrier DB (SHIPMENT_TB) is a separate system from the shop DB, so it gets its own
 * connection pool, JdbcTemplate and TransactionTemplate. The shop DB uses Spring Boot's
 * auto-configured beans (spring.datasource.*).
 *
 * defaultCandidate = false: these beans are injected only where @Qualifier("shipment") asks for them,
 * so plain JdbcTemplate / TransactionTemplate injection still means the shop DB, and Spring Boot's
 * auto-configuration for the shop DB does not back off because a second DataSource exists.
 */
@Configuration(proxyBeanMethods = false)
public class ShipmentDbConfig {

    @Bean(defaultCandidate = false)
    @Qualifier("shipment")
    public DataSource shipmentDataSource(@Value("${shipment.db.url}") String url,
                                         @Value("${shipment.db.user}") String user,
                                         @Value("${shipment.db.password}") String password) {
        HikariDataSource dataSource = DataSourceBuilder.create().type(HikariDataSource.class)
                .url(url).username(user).password(password).build();
        dataSource.setMaximumPoolSize(2); // shared recruiting DB: keep the pool small
        return dataSource;
    }

    @Bean(defaultCandidate = false)
    @Qualifier("shipment")
    public JdbcTemplate shipmentJdbcTemplate(@Qualifier("shipment") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean(defaultCandidate = false)
    @Qualifier("shipment")
    public TransactionTemplate shipmentTransactionTemplate(@Qualifier("shipment") DataSource dataSource) {
        return new TransactionTemplate(new JdbcTransactionManager(dataSource));
    }
}
