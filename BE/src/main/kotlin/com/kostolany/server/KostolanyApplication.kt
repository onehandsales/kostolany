package com.kostolany.server

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

/** 업무 기능을 등록하지 않은 상태에서 보안·전송·DB 공통 구성을 시작한다. */
@SpringBootApplication
@ConfigurationPropertiesScan
class KostolanyApplication

/** 환경에서 검증한 설정으로 서버를 시작하고 설정 실패를 성공으로 숨기지 않는다. */
fun main(args: Array<String>) {
    runApplication<KostolanyApplication>(*args)
}
