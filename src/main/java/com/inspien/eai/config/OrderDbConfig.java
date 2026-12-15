package com.inspien.eai.config;

import com.inspien.eai.domain.Order;
import com.inspien.eai.repository.OrderRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;

/**
 * Shop DB (ORDER_TB). Uses Spring Boot's auto-configured DataSource (spring.datasource.*),
 * EntityManagerFactory and transaction manager, so plain @Transactional means this DB.
 *
 * Two DBs means repositories must say which one they use, so Spring Boot's automatic repository
 * scan is replaced by two explicit @EnableJpaRepositories: this one and ShipmentDbConfig's.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(basePackageClasses = OrderRepository.class,
        includeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = OrderRepository.class))
public class OrderDbConfig {

    /** Entities of the shop DB: only Order. Without this, Spring Boot would map every @Entity in the project here. */
    @Bean
    public PersistenceManagedTypes persistenceManagedTypes() {
        return PersistenceManagedTypes.of(Order.class.getName());
    }
}
