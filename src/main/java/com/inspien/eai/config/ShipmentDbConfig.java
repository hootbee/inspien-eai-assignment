package com.inspien.eai.config;

import com.inspien.eai.domain.Shipment;
import com.inspien.eai.repository.ShipmentRepository;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.boot.jpa.EntityManagerFactoryBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Carrier DB (SHIPMENT_TB): a separate system from the shop DB, so it gets its own connection pool,
 * EntityManagerFactory and transaction manager. ShipmentRepository is bound to them below.
 *
 * defaultCandidate = false: these beans are used only where asked for by name, so the shop DB stays
 * the default everywhere else, and Spring Boot still auto-configures it.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(basePackageClasses = ShipmentRepository.class,
        includeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = ShipmentRepository.class),
        entityManagerFactoryRef = "shipmentEntityManagerFactory",
        transactionManagerRef = "shipmentTransactionManager")
public class ShipmentDbConfig {

    @Bean(defaultCandidate = false)
    public DataSource shipmentDataSource(@Value("${shipment.db.url}") String url,
                                         @Value("${shipment.db.user}") String user,
                                         @Value("${shipment.db.password}") String password) {
        HikariDataSource dataSource = DataSourceBuilder.create().type(HikariDataSource.class)
                .url(url).username(user).password(password).build();
        dataSource.setMaximumPoolSize(2); // shared recruiting DB: keep the pool small
        return dataSource;
    }

    /** Same JPA settings as the shop DB (Spring Boot's builder), but this DB and only the Shipment entity. */
    @Bean(defaultCandidate = false)
    public LocalContainerEntityManagerFactoryBean shipmentEntityManagerFactory(
            EntityManagerFactoryBuilder builder, @Qualifier("shipmentDataSource") DataSource dataSource) {
        return builder.dataSource(dataSource)
                .managedTypes(PersistenceManagedTypes.of(Shipment.class.getName()))
                .persistenceUnit("shipment")
                .build();
    }

    @Bean(defaultCandidate = false)
    public PlatformTransactionManager shipmentTransactionManager(
            @Qualifier("shipmentEntityManagerFactory") EntityManagerFactory entityManagerFactory) {
        return new JpaTransactionManager(entityManagerFactory);
    }
}
