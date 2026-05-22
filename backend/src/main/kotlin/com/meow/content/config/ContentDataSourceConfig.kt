package com.meow.content.config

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
@MapperScan(basePackages = ["com.meow.content.mapper"], sqlSessionFactoryRef = "contentSqlSessionFactory")
class ContentDataSourceConfig {
    @Bean
    @ConfigurationProperties("meow.content.datasource")
    fun contentDataSourceProperties(): DataSourceProperties = DataSourceProperties()

    @Bean(name = ["contentDataSource"])
    fun contentDataSource(@Qualifier("contentDataSourceProperties") properties: DataSourceProperties): DataSource =
        properties.initializeDataSourceBuilder().build()

    @Bean(name = ["contentSqlSessionFactory"])
    fun contentSqlSessionFactory(@Qualifier("contentDataSource") dataSource: DataSource): SqlSessionFactory {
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
        return factoryBean.`object` ?: throw IllegalStateException("Failed to create content SqlSessionFactory")
    }

    @Bean(name = ["contentSqlSessionTemplate"])
    fun contentSqlSessionTemplate(
        @Qualifier("contentSqlSessionFactory") sqlSessionFactory: SqlSessionFactory,
    ): SqlSessionTemplate = SqlSessionTemplate(sqlSessionFactory)

    @Bean(name = ["contentTransactionManager"])
    fun contentTransactionManager(@Qualifier("contentDataSource") dataSource: DataSource): PlatformTransactionManager =
        DataSourceTransactionManager(dataSource)

    @Bean(name = ["contentJdbcTemplate"])
    fun contentJdbcTemplate(@Qualifier("contentDataSource") dataSource: DataSource): JdbcTemplate = JdbcTemplate(dataSource)

    @Bean
    fun contentSchemaInitializer(@Qualifier("contentDataSource") dataSource: DataSource): ContentSchemaInitializer =
        ContentSchemaInitializer(dataSource)

    class ContentSchemaInitializer(private val dataSource: DataSource) {
        @PostConstruct
        fun init() {
            ResourceDatabasePopulator(ClassPathResource("sql/schema-content.sql")).execute(dataSource)
            val dbName = dataSource.connection.use { it.metaData.databaseProductName.lowercase() }
            if (dbName.contains("postgresql")) {
                JdbcTemplate(dataSource).execute(
                    "CREATE UNIQUE INDEX IF NOT EXISTS uk_media_pipelines_video_active " +
                        "ON media_pipelines(video_id) WHERE status IN ('CREATED', 'QUEUED', 'RUNNING')",
                )
            }
        }
    }
}
