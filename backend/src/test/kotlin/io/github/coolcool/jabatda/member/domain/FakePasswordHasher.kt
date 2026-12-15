package io.github.coolcool.jabatda.member.domain

/** 테스트용. 원문 앞에 접두어를 붙인 것을 해시로 삼는다. */
object FakePasswordHasher : PasswordHasher {
    override fun hash(password: RawPassword): PasswordHash = PasswordHash("hashed:${password.value}")

    override fun matches(rawPassword: String, hash: PasswordHash): Boolean = hash.value == "hashed:$rawPassword"
}
