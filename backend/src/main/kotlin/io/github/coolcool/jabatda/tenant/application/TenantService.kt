package io.github.coolcool.jabatda.tenant.application

import io.github.coolcool.jabatda.common.application.Caller
import io.github.coolcool.jabatda.common.application.NotFoundException
import io.github.coolcool.jabatda.common.application.TenantInfo
import io.github.coolcool.jabatda.common.domain.Actor
import io.github.coolcool.jabatda.common.domain.TenantDeleted
import io.github.coolcool.jabatda.common.domain.TenantId
import io.github.coolcool.jabatda.tenant.domain.Tenant
import io.github.coolcool.jabatda.tenant.domain.TenantRepository
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class RenameTenantCommand(val by: Actor, val tenantId: TenantId, val name: String)

data class DeleteTenantCommand(val by: Actor, val tenantId: TenantId)

/** tenant 목록, 이름 변경, 삭제. tenant를 만드는 일은 첫 관리자 계정과 함께라서 `member` 컨텍스트가 시작한다. */
@Service
class TenantService(
    private val tenantRepository: TenantRepository,
    private val events: ApplicationEventPublisher,
) {
    /** 요청자가 볼 수 있는 tenant. 전체 관리자는 전부를, 구성원은 자기 tenant 하나를 본다. */
    @Transactional(readOnly = true)
    fun listVisibleTo(caller: Caller): List<TenantInfo> =
        tenantRepository.findAll().filter { caller.canSee(it.id) }.map { it.toInfo() }

    @Transactional
    fun rename(command: RenameTenantCommand): TenantInfo {
        val tenant = tenantRepository.findById(command.tenantId) ?: throw NotFoundException()
        command.by.requireCanManage(tenant.id)
        tenant.rename(command.name)
        return tenantRepository.save(tenant).toInfo()
    }

    /** tenant를 삭제한다. 그 tenant의 구성원 계정, 자원, 태그, 예약, 초대도 같은 트랜잭션에서 사라진다. */
    @Transactional
    fun delete(command: DeleteTenantCommand) {
        command.by.requireSystemAdmin()
        val tenant = tenantRepository.findById(command.tenantId) ?: throw NotFoundException()
        tenantRepository.delete(tenant)
        events.publishEvent(TenantDeleted(tenant.id))
    }
}

internal fun Tenant.toInfo() = TenantInfo(id, name, timezone)
