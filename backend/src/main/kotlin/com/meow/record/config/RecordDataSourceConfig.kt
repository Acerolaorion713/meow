package com.meow.record.config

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
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.transaction.PlatformTransactionManager

@Configuration
@MapperScan(basePackages = ["com.meow.gateway.internal.mapper.record"], sqlSessionFactoryRef = "recordSqlSessionFactory")
class RecordDataSourceConfig {
    @Bean
    @ConfigurationProperties("meow.record.datasource")
    fun recordDataSourceProperties(): DataSourceProperties = DataSourceProperties()

    @Bean(name = ["recordDataSource"])
    fun recordDataSource(@Qualifier("recordDataSourceProperties") properties: DataSourceProperties): DataSource =
        properties.initializeDataSourceBuilder().build()

    @Bean(name = ["recordSqlSessionFactory"])
    fun recordSqlSessionFactory(@Qualifier("recordDataSource") dataSource: DataSource): SqlSessionFactory {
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
        return factoryBean.`object` ?: throw IllegalStateException("Failed to create record SqlSessionFactory")
    }

    @Bean(name = ["recordSqlSessionTemplate"])
    fun recordSqlSessionTemplate(@Qualifier("recordSqlSessionFactory") sqlSessionFactory: SqlSessionFactory): SqlSessionTemplate =
        SqlSessionTemplate(sqlSessionFactory)

    @Bean(name = ["recordTransactionManager"])
    fun recordTransactionManager(@Qualifier("recordDataSource") dataSource: DataSource): PlatformTransactionManager =
        DataSourceTransactionManager(dataSource)

    @Bean(name = ["recordJdbcTemplate"])
    fun recordJdbcTemplate(@Qualifier("recordDataSource") dataSource: DataSource): JdbcTemplate = JdbcTemplate(dataSource)

    @Bean
    fun recordSchemaInitializer(@Qualifier("recordDataSource") dataSource: DataSource): RecordSchemaInitializer =
        RecordSchemaInitializer(dataSource)

    class RecordSchemaInitializer(private val dataSource: DataSource) {
        @PostConstruct
        fun init() {
            ResourceDatabasePopulator(ClassPathResource("sql/schema-record.sql")).execute(dataSource)
        }
    }
}
