# Iteration 2 — Java 25 & Spring Boot 4.2 Upgrade: Executive Report  
  
---  
  
## 1. Executive Summary  
  
- 🎯 This iteration upgraded `download-server` from **Java 8 / Spring Boot 1.2.3.RELEASE** to **Java 25 / Spring Boot 4.2.0** (Spring Framework 7.1.0 via BOM).  
- 🤖 Two OpenRewrite recipes ran first: `com.amazonaws.java.migrate.UpgradeToJava25` (Java version and compiler settings) and `com.amazonaws.java.spring.boot4.UpgradeSpringBoot_4_0` (framework upgrade including the javax→jakarta migration and Spring Boot parent bump to 4.0.x). The Amazon Kiro CLI then performed multiple build-fix and additional-upgrade passes to reach the final green state.  
- ✅ Post-upgrade verification build: **SUCCESS** — 12 tests run, 0 failures, 0 errors.  
- ⚠️ Application runtime behaviour is **unverified**: the smoke-start tier was not enabled, so whether the application starts successfully is unknown.  
- 🔎 Static compatibility check passed: no Java-17-incompatible Spring artefact detected; the effective Spring Framework version is managed by the Spring Boot BOM and was not independently pinned.  
  
---  
  
## 2. Application Changes  
  
### `pom.xml`  
- 📦 **Spring Boot parent** bumped from `1.2.3.RELEASE` → `4.2.0`; all Spring Framework modules now version-managed by that BOM at **7.1.0**.  
- ☕ **Java target** changed from `<source>1.8</source><target>1.8</target>` to `<release>25</release>` via `maven-compiler-plugin` 3.16.0 (up from 3.0).  
- 🔄 `spring-boot-starter-web:1.2.3.RELEASE` replaced by `spring-boot-starter-webmvc` (version managed by BOM) — the OpenRewrite `ChangeDependency` recipe applied this rename for the Spring Boot 4.0 line.  
- ➕ `jakarta.servlet:jakarta.servlet-api` added at **test** scope to satisfy the test-compile classpath after the javax→jakarta namespace migration.  
- 🧪 `org.codehaus.groovy:groovy-all:2.4.3` removed; replaced with `org.apache.groovy:groovy` at **test** scope (version 5.1.3, managed by the Spring Boot 4.2.0 BOM which pins `groovy-bom:5.1.3`).  
- 🗑️ `cglib:cglib-nodep:3.1` removed — Spring Framework 6+ uses ByteBuddy for class proxying; cglib is no longer needed.  
- 🗑️ `com.google.guava:guava` bumped from `18.0` → `29.0-jre` (explicitly pinned; not managed by Spring Boot BOM).  
- 🗑️ Stale `spring.version=4.1.1.RELEASE` property removed — it had no effect on Spring Framework resolution, which was always driven by the Spring Boot BOM.  
- 🔺 Spock upgraded from `1.0-groovy-2.4` → `2.5-groovy-5.0` for both `spock-core` and `spock-spring` — required for JUnit Platform (JUnit 6) and Groovy 5 compatibility.  
- 🔧 `gmavenplus-plugin:4.3.1` added with `addTestSources` + `compileTests` goals, `targetBytecode=${java.version}` (25), and an explicit `org.apache.groovy:groovy:5.1.3` plugin classpath dependency — required because Groovy 5 rejects the Java 8 bytecode target that GMavenPlus 3.x defaulted to.  
- 🔧 `maven-dependency-plugin` added (`properties` goal) to expose transitive dependency paths as Maven properties, enabling the byte-buddy agent JVM arg in Surefire.  
- 🔧 `maven-surefire-plugin` configured with `@{argLine} -javaagent:${net.bytebuddy:byte-buddy-agent:jar}` and `*Spec.class` include patterns to run Spock specifications.  
- 🗑️ All explicit Spring Framework `4.1.6.RELEASE` version pins removed from individual `spring-*` dependencies — versions now managed by the Spring Boot 4.2.0 BOM.  
  
### Source files  
- 📄 `src/main/java/com/nurkiewicz/download/DownloadController.java` — redundant `@Autowired` annotation removed from the single-constructor by the `NoAutowiredOnConstructor` OpenRewrite rule.  
- 📄 `src/main/java/com/nurkiewicz/download/MainApplication.java` — `new Integer("1234")` replaced by `Integer.valueOf("1234")` by the `PrimitiveWrapperClassConstructorToValueOf` OpenRewrite rule.  
- 📄 `src/main/resources/logback.xml` — inline anonymous `<appender>` inside `<root>` corrected to a named top-level `<appender name="STDOUT" ...>` referenced by `<appender-ref ref="STDOUT"/>`. The original structure was invalid Logback syntax that silently dropped all log output.  
- 📄 `src/test/java/org/springframework/web/filter/Sha512ShallowEtagHeaderFilter.java` — overridden method signature updated from the removed `generateETagHeaderValue(byte[])` to the Spring Framework 7.x API `generateETagHeaderValue(InputStream inputStream, boolean isWeak) throws IOException`; body updated to hash via `inputStream.readAllBytes()`.  
- 📄 `src/test/java/com/nurkiewicz/download/FileExamples.java` — `TXT_FILE_UUID` and `NOT_FOUND_UUID` changed from `UUID.randomUUID()` to `UUID.fromString("11111111-1111-1111-1111-111111111111")` and `UUID.fromString("22222222-2222-2222-2222-222222222222")` respectively. GMavenPlus compiles Groovy sources in an isolated classloader that runs Java static initialisers; the resulting `ConstantValue` bytecode attribute baked a compile-time UUID into the class file, which never matched the different `UUID.randomUUID()` value generated at Surefire runtime — causing all file-lookup tests to return 404. Fixed constants make the compile-time and runtime values identical.  
  
---  
  
## 3. Tools Used  
  
- ☕ **JDK 25** — build and test execution environment (OpenJDK 64-bit Server VM).  
- 🔁 **OpenRewrite 6.42.0** — automated recipe engine:  
  - `com.amazonaws.java.migrate.UpgradeToJava25` — Java version upgrade chain (Java 8 → 11 → 17 → 21 → 25) with compiler plugin and surefire Mockito agent additions.  
  - `com.amazonaws.java.spring.boot4.UpgradeSpringBoot_4_0` — Spring Boot upgrade chain (1.x → 2.0 → … → 4.0), including jakarta namespace migration (`JavaxServletToJakartaServlet`, `JakartaEE10`), Spring Boot parent bump, and dependency renames.  
- 🤖 **Amazon Kiro CLI 2.35.1** with model **claude-sonnet-4.6** — three automated passes:  
  1. Post-OpenRewrite build-fix: fixed `Sha512ShallowEtagHeaderFilter`, added GMavenPlus, upgraded Spock/Groovy, fixed `logback.xml`, fixed `FileExamples.java` UUID constant-folding bug, upgraded Spring Boot to 4.2.0 with Groovy 5 alignment.  
  2. Additional user prompt pass: Spring Boot 4.0 → 4.2 upgrade including 4.1/4.2 release-note changes.  
  3. Post-migration verification pass: confirmed zero compilation errors remained.  
- 🏗️ **Maven 3.9.8** (via `mvnw`) — build lifecycle, test execution, dependency resolution.  
  
---  
  
## 4. Code Changes  
  
### `DownloadController.java`  
- ➖ Removed: `import org.springframework.beans.factory.annotation.Autowired;`  
- ➖ Removed: `@Autowired` annotation on the constructor — Spring Boot 4 / Spring Framework 7 injects single-constructor beans without the annotation; the OpenRewrite `NoAutowiredOnConstructor` rule applied this change.  
  
### `MainApplication.java`  
- ✏️ `new Integer("1234")` → `Integer.valueOf("1234")` — the boxed-type constructor `new Integer(String)` was removed in Java 9 and the OpenRewrite `PrimitiveWrapperClassConstructorToValueOf` recipe applied the replacement.  
  
### `logback.xml`  
- ✏️ Anonymous inline `<appender class="...">` inside `<root>` → named `<appender name="STDOUT" class="...">` declared at top level, referenced by `<appender-ref ref="STDOUT"/>` — the original structure violated Logback's schema, suppressing all log output.  
  
### `Sha512ShallowEtagHeaderFilter.java`  
- ✏️ `protected String generateETagHeaderValue(byte[] bytes)` → `protected String generateETagHeaderValue(InputStream inputStream, boolean isWeak) throws IOException` — Spring Framework 7.x replaced the byte-array overload with an InputStream-based variant; added `java.io.InputStream` and `java.io.IOException` imports.  
- ✏️ `Hashing.sha512().hashBytes(bytes)` → `Hashing.sha512().hashBytes(inputStream.readAllBytes())`  
  
### `FileExamples.java`  
- ✏️ `UUID.randomUUID()` → `UUID.fromString("11111111-1111-1111-1111-111111111111")` for `TXT_FILE_UUID`  
- ✏️ `UUID.randomUUID()` → `UUID.fromString("22222222-2222-2222-2222-222222222222")` for `NOT_FOUND_UUID`  
  
---  
  
## 5. Risks  
  
### ⚠️ Runtime behaviour unverified  
- The smoke-start tier was **not enabled** (`ENABLE_RUNTIME_VALIDATION=true` was not set). The application build and tests pass, but whether the application actually boots at runtime has not been confirmed in this iteration.  
  
### ⚠️ Deprecation warning in `FileSystemPointer.java`  
- `com.google.common.io.Files.hash(File, HashFunction)` from Guava 29.0-jre is deprecated. The build emits a compiler warning. This does not block the build today but will need attention if Guava is upgraded to a version that removes the method.  
  
### ⚠️ `java.util.Date` in `DownloadController`  
- `@RequestHeader(IF_MODIFIED_SINCE) Optional<Date>` uses `java.util.Date`, which is deprecated in Spring Framework 7.1. The binding still works at runtime but may be removed in a future Spring Framework version.  
  
### 🔍 `jakarta.servlet:jakarta.servlet-api` scope  
- Added at **test** scope only. The embedded Tomcat server provided by `spring-boot-starter-webmvc` supplies the runtime Servlet API; the test-scoped declaration does not shadow it and **does not create a classloader-conflict risk in production**.  
  
### 🔍 `org.apache.groovy:groovy` scope  
- Added at **test** scope only. This is the Spock/Groovy runtime used exclusively in test execution and does not ship in the production artifact.  
  
### 🔍 Version pinning gap for Guava  
- `com.google.guava:guava:29.0-jre` is explicitly pinned and is not managed by the Spring Boot 4.2.0 BOM. The version predates the BOM and carries the `sun.misc.Unsafe::objectFieldOffset` JVM warning at runtime. No conflict with current dependencies, but the pin should be revisited.  
  
### 🔍 No prior test baseline  
- The parity evidence recorded zero test classes on the pre-upgrade side and one on the post-upgrade side. The Spock test suite (`DownloadControllerSpec`) was not running before the upgrade because Spock 1.0 / Groovy 2.4 is incompatible with Java 17+ and had no Groovy compiler plugin configured. All 12 tests are new-to-green rather than regression-verified.  
  
---  
  
## 6. Time Savings  
  
- ⏱️ **Transformation duration:** 30 minutes  
- 💡 **Estimated time saved vs. manual effort:** 480 minutes (8 hours)  
- 📊 The largest individual saving was diagnosing and resolving the Groovy compile-time `ConstantValue` constant-folding bug — a non-obvious failure mode requiring bytecode inspection (`javap`) that would typically consume several hours of manual debugging.  
  
---  
  
## 7. Next Steps  
  
### Validation  
- 🚦 Enable runtime validation (`export ENABLE_RUNTIME_VALIDATION=true`) in a follow-up iteration to verify the application boots successfully under Java 25 and Spring Boot 4.2.0.  
- 🧪 Confirm ETag caching behaviour end-to-end against a real HTTP client, since `Sha512ShallowEtagHeaderFilter` now reads the full response body via `InputStream.readAllBytes()` instead of a pre-accumulated byte array.  
- 🔍 Review `server.tomcat.servlet.use-relative-redirects` behaviour: Spring Boot 4.2 changed this default to `true`; verify the redirect-download path in `DownloadController` behaves as expected.  
  
### Improvements  
- 🔧 Migrate `@RequestHeader(IF_MODIFIED_SINCE) Optional<Date>` in `DownloadController` to `Optional<Instant>` to eliminate the deprecated `java.util.Date` binding ahead of its eventual removal.  
- 📦 Upgrade `com.google.guava:guava` from `29.0-jre` to the latest stable version to eliminate the `sun.misc.Unsafe` JVM warning and replace the deprecated `com.google.common.io.Files.hash()` call in `FileSystemPointer` with the `com.google.common.io.Files.asByteSource(file).hash(hashFunction)` alternative.  
- 📦 Replace the `commons-io:2.4` dependency (used only for the `ONE_MB` constant in `ExistingFile`) with an inline `long` literal (`1024L * 1024L`) to remove a 2012-era transitive dependency.  
- 🧵 Consider migrating the Spock `@WebAppConfiguration` + `@ContextConfiguration` test setup to `@SpringBootTest(webEnvironment = MOCK)` to align with Spring Boot 4.x idiomatic test infrastructure.

## Verification results

Copied from this iteration's report.json, progress.json and runtime-validation.log after the final build. This section is not written by the AI.

- 🛠️ Post-upgrade verification build: SUCCESS
- 🧪 Automated tests: 12 tests run
- ⏱️ Transformation duration: 30 minute(s)
- ⏳ Estimated time saved: 480 minute(s)
- 🚦 Runtime validation (runtime-validation.log):
  - OK (static): no Java-17-incompatible Spring detected (effective Spring n/a: no build file pins a Spring Framework version; a Spring Boot parent or imported BOM, if present, manages it).
  - Smoke-start tier skipped (opt-in: export ENABLE_RUNTIME_VALIDATION=true to enable an advisory app-boot check).

## Kiro credit usage

💳 Kiro CLI credits used: 61.54  
Includes 0.48 for job setup (startup smoke test and knowledge-base indexing).  
