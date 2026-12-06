package com.kostolany.server.reviewfixture.domain

import org.springframework.context.ApplicationContext

/** domain에서 Spring 타입을 참조하는 금지 의존을 검사기에 주입하는 반례다. */
class InvalidDomain(val context: ApplicationContext)
