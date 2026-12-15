package io.github.coolcool.jabatda.member.domain

interface InvitationRepository {
    /** 없으면 `null`. 상태(만료, 폐기, 사용)와 상관없이 돌려준다. */
    fun findByToken(token: InvitationToken): Invitation?

    fun save(invitation: Invitation): Invitation
}
