package com.kostolany.server.reviewfixture.api

import com.kostolany.server.reviewfixture.infrastructure.FixtureRepository
import org.springframework.web.bind.annotation.RestController

/** 이름이 Controller로 끝나지 않아도 실제 HTTP 어노테이션의 저장소 접근을 거절할 반례다. */
@RestController
class InvalidEndpoint(val repository: FixtureRepository)
