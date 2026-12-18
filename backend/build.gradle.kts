plugins {
    kotlin("jvm") version "2.4.21"
    kotlin("plugin.spring") version "2.4.21"
    kotlin("plugin.jpa") version "2.4.21"
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "io.github.coolcool"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    // 인증. 비밀번호 해시(BCrypt)와 요청마다 접근 토큰을 확인하는 필터를 쓴다.
    implementation("org.springframework.boot:spring-boot-starter-security")
    // 접근 토큰(JWT)의 발급과 검증.
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    // DB 스키마 마이그레이션. 기동 때 src/main/resources/db/migration 의 SQL을 순서대로 실행한다.
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    // Flyway가 PostgreSQL을 다루려면 DB별 모듈이 따로 필요하다. (H2는 flyway-core에 들어 있다)
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    implementation("tools.jackson.module:jackson-module-kotlin")

    // 로컬 개발과 테스트용 인메모리 DB.
    runtimeOnly("com.h2database:h2")
    // 운영 DB. prod 프로필에서 쓴다.
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
        // JSR-305 null-safety 애노테이션을 엄격하게 해석해 Spring API의 nullability를 Kotlin 타입에 반영한다.
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}

// JPA 엔티티는 지연 로딩 프록시를 위해 open 이어야 한다. (plugin.jpa 는 no-arg 생성자만 만들어준다)
allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

tasks.test {
    useJUnitPlatform()
}
