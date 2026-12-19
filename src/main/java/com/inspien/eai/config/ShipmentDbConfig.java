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

@Configuration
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
        dataSource.setMaximumPoolSize(2);
        return dataSource;
    }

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
