package com.meow.auth.config

import jakarta.annotation.PostConstruct
import java.util.Properties
import javax.sql.DataSource
import org.apache.ibatis.mapping.VendorDatabaseIdProvider
import org.apache.ibatis.session.SqlSessionFactory
import org.mybatis.spring.SqlSessionFactoryBean
import org.mybatis.spring.SqlSessionTemplate
import org.mybatis.spring.annotation.MapperScan
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.transaction.PlatformTransactionManager

@Configuration
@MapperScan(basePackages = ["com.meow.gateway.internal.mapper.identity"], sqlSessionFactoryRef = "identitySqlSessionFactory")
class IdentityDataSourceConfig {
    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource")
    fun identityDataSourceProperties(): DataSourceProperties = DataSourceProperties()

    @Bean(name = ["identityDataSource", "dataSource"])
    @Primary
    fun identityDataSource(
        @Qualifier("identityDataSourceProperties") properties: DataSourceProperties,
    ): DataSource = properties.initializeDataSourceBuilder().build()

    @Bean(name = ["identitySqlSessionFactory"])
    fun identitySqlSessionFactory(@Qualifier("identityDataSource") dataSource: DataSource): SqlSessionFactory {
        val factoryBean = SqlSessionFactoryBean()
        factoryBean.setDataSource(dataSource)
        factoryBean.setDatabaseIdProvider(
            VendorDatabaseIdProvider().apply {
                setProperties(Properties().apply {
                    setProperty("PostgreSQL", "postgresql")
                    setProperty("H2", "h2")
                })
            },
        )
        factoryBean.setConfiguration(org.apache.ibatis.session.Configuration().apply { setMapUnderscoreToCamelCase(true) })
        return factoryBean.`object` ?: throw IllegalStateException("Failed to create identity SqlSessionFactory")
    }

    @Bean(name = ["identitySqlSessionTemplate"])
    fun identitySqlSessionTemplate(
        @Qualifier("identitySqlSessionFactory") sqlSessionFactory: SqlSessionFactory,
    ): SqlSessionTemplate = SqlSessionTemplate(sqlSessionFactory)

    @Bean(name = ["identityTransactionManager", "transactionManager"])
    @Primary
    fun identityTransactionManager(
        @Qualifier("identityDataSource") dataSource: DataSource,
    ): PlatformTransactionManager = DataSourceTransactionManager(dataSource)

    @Bean(name = ["identityJdbcTemplate"])
    fun identityJdbcTemplate(@Qualifier("identityDataSource") dataSource: DataSource): JdbcTemplate = JdbcTemplate(dataSource)

    @Bean
    fun identitySchemaInitializer(
        @Qualifier("identityDataSource") dataSource: DataSource,
    ): IdentitySchemaInitializer = IdentitySchemaInitializer(dataSource)

    class IdentitySchemaInitializer(private val dataSource: DataSource) {
        @PostConstruct
        fun init() {
            ResourceDatabasePopulator(ClassPathResource("sql/schema-identity.sql")).execute(dataSource)
        }
    }
}
