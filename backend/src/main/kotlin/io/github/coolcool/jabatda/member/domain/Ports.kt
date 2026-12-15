package io.github.coolcool.jabatda.member.domain

import io.github.coolcool.jabatda.common.domain.TenantId
import java.time.ZoneId

/**
 * `tenant` 컨텍스트가 내놓는 tenant 생성 기능. 구현은 infrastructure 계층에서 `tenant` 컨텍스트에 연결한다.
 */
interface TenantCreator {
    /** tenant를 만든다. [timezone]은 그 tenant의 시간대이고 만든 뒤에는 바뀌지 않는다. [id]가 이미 쓰이고 있거나 값이 규칙에 맞지 않으면 도메인 예외를 던진다. */
    fun create(id: TenantId, name: String, timezone: ZoneId)
}

/** 임시 비밀번호를 만든다. 구현은 infrastructure 계층에 둔다. */
interface TemporaryPasswordGenerator {
    /** 추측할 수 없고 비밀번호 규칙([RawPassword])을 만족하는 값을 돌려준다. */
    fun generate(): String
}
