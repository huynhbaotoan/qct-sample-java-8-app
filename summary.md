# Java 25 Migration – Post-OpenRewrite Fix Summary

## Build status

`mvn clean test` → **BUILD SUCCESS** · Tests run: 12, Failures: 0, Errors: 0, Skipped: 0

---

## Changes made

### 1. `pom.xml` – Complete overhaul for Java 25 compatibility

**Spring Boot upgrade** (critical for Java 25 ASM compatibility):
- `spring-boot-starter-parent` `1.2.3.RELEASE` → `3.5.3`
- Spring 4.x bundles an ASM that cannot parse Java 25 (class file major version 69) bytecode; Spring Boot 3.x ships Spring 6 with a modern ASM that can.

**Removed:**
- Old milestone repository (`http://repo.spring.io/milestone/`) – Spring Boot 3.5.x artifacts are in Maven Central
- `spring.version` property (superseded by the Spring Boot BOM)
- All explicit `org.springframework:*` artifact versions (now managed by the Spring Boot BOM)
- `cglib:cglib-nodep` – Spring 6 bundles CGLIB in `spring-core`
- Duplicate `org.springframework:spring-test` dependency

**Updated dependencies:**
- `guava` `29.0-jre` → `33.4.0-jre` (Java 25 / strong-encapsulation compatible)
- `commons-io` `2.4` → `2.18.0`
- `commons-codec` – explicit version removed (managed by Boot BOM)
- `org.codehaus.groovy:groovy-all:2.4.3` → `org.apache.groovy:groovy-all:4.0.22` (Groovy 4.x is required for Java 25; group ID changed from `org.codehaus.groovy` to `org.apache.groovy`)
- `spock-core` / `spock-spring` `1.0-groovy-2.4` → `2.3-groovy-4.0` (Spock 2.x is JUnit 5-based and Java 25-compatible)
- `net.bytebuddy:byte-buddy-agent` added (test scope, version managed by BOM – required for the `-javaagent` surefire argLine)

**Updated plugins:**
- `gmavenplus-plugin 3.0.2` added – Groovy test sources in `src/test/groovy` were not compiled at all because no Groovy compiler plugin was configured; all 12 Spock tests were silently skipped as a result.
- `maven-surefire-plugin` `2.17` → `3.5.2` – old version does not support JUnit Platform (required by Spock 2.x); added `**/*Spec.class` include pattern so Spock `*Spec` classes are discovered for execution.

---

### 2. `src/test/java/org/springframework/web/filter/Sha512ShallowEtagHeaderFilter.java`

Spring 6 changed `ShallowEtagHeaderFilter.generateETagHeaderValue` from:
```java
protected String generateETagHeaderValue(byte[] bytes)               // Spring 5
```
to:
```java
protected String generateETagHeaderValue(InputStream inputStream, boolean isWeak) throws IOException  // Spring 6
```
The `@Override` annotation on the old signature caused a compilation error. Updated to the new signature using `InputStream.readAllBytes()` to compute the SHA-512 hash, and added the optional `W/` prefix for weak ETags.

---

### 3. `src/main/java/com/nurkiewicz/download/FileSystemPointer.java`

Replaced deprecated `com.google.common.io.Files.hash(File, HashFunction)` (deprecated since Guava 22) with the non-deprecated equivalent:
```java
Files.asByteSource(target).hash(Hashing.sha512())
```

---

### 4. `src/test/java/com/nurkiewicz/download/FileExamples.java`

Changed `TXT_FILE_UUID` and `NOT_FOUND_UUID` from `UUID.randomUUID()` to fixed `UUID.fromString(...)` constants.

**Root cause:** Spring Boot 3.x's `SpringBootContextLoader` loads the application context in a child classloader for test isolation. This caused `FileExamples` to be loaded twice – once in the test (Groovy) classloader and once in the Spring context classloader. Each loading called `UUID.randomUUID()` independently, producing different UUIDs. As a result, the URL in `TEXT_FILE` (built from the test classloader's UUID) never matched the `TXT_FILE_UUID` checked inside `FileStorageStub` (loaded by the Spring context classloader), causing all "file found" tests to return 404.

Using deterministic fixed UUIDs makes the value consistent regardless of which classloader loads `FileExamples`.

---

### 5. `src/main/resources/logback.xml`

Fixed Logback 1.5.x compatibility: the old config embedded a nameless `<appender>` inline inside `<root>`, which Logback 1.5.x (bundled with Spring Boot 3.x) rejected with `Missing attribute [name]`. Restructured to the standard pattern: declare `<appender name="CONSOLE" ...>` at the top level and reference it via `<appender-ref ref="CONSOLE"/>` inside `<root>`.

---

## Next steps / notes

- The `MainApplication` still has a dummy `Integer temp = Integer.valueOf("1234")` line that appears to be a test artefact from the OpenRewrite migration run. It is harmless but could be removed in a cleanup pass.
- The `OpenJDK 64-Bit Server VM warning: Sharing is only supported for boot loader classes because bootstrap classpath has been appended` warning is benign – it is emitted by the JVM when the byte-buddy agent is loaded via `-javaagent`. No action required.
- Maven Surefire emits `[WARNING] Parameter 'useJUnitPlatform' is unknown` if that parameter is used; it was removed from the surefire configuration in favour of relying on JUnit Platform auto-detection (triggered by `junit-platform-launcher` on the test classpath via `spring-boot-starter-test`).
- The `logback.xml` is served as a download target in tests (via `FileSystemStorage`) and as a logging config. These two roles are coincidental and harmless, but a future refactor could separate them.
