package io.github.coolcool.jabatda.tenant.domain

import io.github.coolcool.jabatda.common.domain.DomainException
import io.github.coolcool.jabatda.common.domain.TenantId
import java.time.ZoneId

/** 이미 쓰이고 있는 tenant ID다. */
class TenantIdAlreadyUsedException : DomainException("이미 쓰이고 있는 tenant ID다.")

/**
 * tenant를 만든다. `tenant` 컨텍스트가 다른 컨텍스트에 내놓는 생성 기능이다.
 *
 * tenant는 첫 관리자와 함께 만들어져야 하므로 이 서비스만 따로 부르지 않는다.
 * `member` 컨텍스트의 가입 도메인 서비스가 첫 관리자를 만들면서 함께 부른다.
 *
 * `id`의 유일성은 사전 조회만으로는 동시 요청에서 보장되지 않는다. DB의 기본 키 제약이 최종 보장이다.
 */
class TenantRegistrar(
    private val tenantRepository: TenantRepository,
) {
    fun register(id: TenantId, name: String, timezone: ZoneId = Tenant.DEFAULT_TIMEZONE): Tenant {
        if (tenantRepository.existsById(id)) {
            throw TenantIdAlreadyUsedException()
        }
        return tenantRepository.save(Tenant(id, name, timezone))
    }
}
