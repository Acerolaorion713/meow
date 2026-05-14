package com.meow.oss.config

import jakarta.annotation.PostConstruct
import javax.sql.DataSource
import org.apache.ibatis.session.SqlSessionFactory
import org.apache.ibatis.mapping.VendorDatabaseIdProvider
import org.mybatis.spring.SqlSessionFactoryBean
import org.mybatis.spring.SqlSessionTemplate
import org.mybatis.spring.annotation.MapperScan
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.datasource.DataSourceTransactionManager
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.transaction.PlatformTransactionManager
import java.util.Properties

@Configuration
@MapperScan(
    basePackages = ["com.meow.oss.mapper"],
    sqlSessionFactoryRef = "storageSqlSessionFactory",
)
class StorageDataSourceConfig {

    @Bean
    @ConfigurationProperties("meow.storage.datasource")
    fun storageDataSourceProperties(): DataSourceProperties = DataSourceProperties()

    @Bean(name = ["storageDataSource"])
    fun storageDataSource(
        @Qualifier("storageDataSourceProperties") properties: DataSourceProperties,
    ): DataSource = properties.initializeDataSourceBuilder().build()

    @Bean(name = ["storageSqlSessionFactory"])
    fun storageSqlSessionFactory(
        @Qualifier("storageDataSource") dataSource: DataSource,
    ): SqlSessionFactory {
        val factoryBean = SqlSessionFactoryBean()
        factoryBean.setDataSource(dataSource)
        factoryBean.setDatabaseIdProvider(
            VendorDatabaseIdProvider().apply {
                setProperties(
                    Properties().apply {
                        setProperty("PostgreSQL", "postgresql")
                        setProperty("H2", "h2")
                    },
                )
            },
        )
        factoryBean.setConfiguration(org.apache.ibatis.session.Configuration().apply {
            setMapUnderscoreToCamelCase(true)
        })
        return factoryBean.`object`
            ?: throw IllegalStateException("Failed to create storage SqlSessionFactory")
    }

    @Bean(name = ["storageSqlSessionTemplate"])
    fun storageSqlSessionTemplate(
        @Qualifier("storageSqlSessionFactory") sqlSessionFactory: SqlSessionFactory,
    ): SqlSessionTemplate = SqlSessionTemplate(sqlSessionFactory)

    @Bean(name = ["storageTransactionManager"])
    fun storageTransactionManager(
        @Qualifier("storageDataSource") dataSource: DataSource,
    ): PlatformTransactionManager = DataSourceTransactionManager(dataSource)

    @Bean
    fun storageSchemaInitializer(
        @Qualifier("storageDataSource") dataSource: DataSource,
    ): StorageSchemaInitializer = StorageSchemaInitializer(dataSource)

    class StorageSchemaInitializer(
        private val dataSource: DataSource,
    ) {
        @PostConstruct
        fun init() {
            ResourceDatabasePopulator(ClassPathResource("sql/schema-storage.sql")).execute(dataSource)
        }
    }
}
