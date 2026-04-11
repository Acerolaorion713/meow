package com.meow

import org.mybatis.spring.annotation.MapperScan
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
@MapperScan("com.meow.auth.mapper")
class MeowApplication

fun main(args: Array<String>) {
    runApplication<MeowApplication>(*args)
}
