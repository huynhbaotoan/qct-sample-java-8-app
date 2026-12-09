# Spring Boot Migration Summary

## Status: BUILD SUCCESS — 12/12 tests passing

## Upgrade history
- Initial state: Spring Boot **4.0.10** / Spring Framework **7.0.11** / Groovy 2.4 / Spock 1.0
- Previous session: fixed compilation errors for the 4.0 state (Sha512 filter, Spock/GMavenPlus setup, logback, UUID constant-folding)
- This session: **Spring Boot 4.0.10 → 4.2.0** / Spring Framework **7.1.0** / Groovy **5.1.3** / Spock **2.5-groovy-5.0**

## Changes in this upgrade (4.0 → 4.2)

### `pom.xml`

| What | Before | After | Reason |
|------|--------|-------|--------|
| Spring Boot parent | `4.0.10` | `4.2.0` | Target version |
| `spring.version` property | `4.1.1.RELEASE` | removed | Stale leftover with no effect; Spring Boot manages Spring Framework through its own BOM |
| Groovy BOM import | explicit `groovy-bom:4.0.32` | removed | Spring Boot 4.2.0's BOM already manages `groovy-bom:5.1.3` |
| `org.apache.groovy:groovy` (test) | version locked to 4.0.32 | version from BOM (5.1.3) | Groovy 5.1.3 is the Spring Boot 4.2 baseline |
| `spock-core` / `spock-spring` | `2.5-groovy-4.0` | `2.5-groovy-5.0` | Align with Groovy 5; Spring Boot 4.1 release notes explicitly restored Spock support for Groovy 5 |
| GMavenPlus | `3.0.2` | `4.3.1` | Groovy 5.x requires a newer GMavenPlus; 3.x defaults to Java 8 bytecode which Groovy 5 no longer accepts |
| GMavenPlus `targetBytecode` | (default = 1.8) | `${java.version}` (25) | Groovy 5.0.0+ rejects the Java 8 bytecode target; must specify Java 11+ |
| GMavenPlus Groovy plugin dep | `4.0.32` | `5.1.3` | The compiler classpath must match the Groovy 5 runtime |

### Source code
No source code changes were required. The existing production code is compatible with Spring Framework 7.1.0:
- `ShallowEtagHeaderFilter.generateETagHeaderValue(InputStream, boolean)` signature (updated in the previous session) is unchanged in Spring Framework 7.1
- `@RequestHeader(IF_MODIFIED_SINCE) Optional<Date>` still works in Spring MVC 7.1 (deprecated but not removed)
- `HandlerMappingIntrospector` removal in Spring Framework 7.1 does not affect this project (no Spring Security, no CORS config)
- Stricter MIME type parsing in Spring Framework 7.1 does not affect this project (Guava's `MediaType` parser is used for inbound content-type detection; Spring `MediaType` objects are only constructed from clean type/subtype/charset strings)

## Test Results

```
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

## Resolved dependency versions
- Spring Boot: **4.2.0**
- Spring Framework: **7.1.0**
- Groovy: **5.1.3**
- Spock: **2.5-groovy-5.0**
- GMavenPlus: **4.3.1**

## Next Steps / Notes

- `com.google.guava:guava:29.0-jre` is explicitly pinned and quite old. Guava 33.x would eliminate the `sun.misc.Unsafe::objectFieldOffset` JVM warning (from Guava's own use of Unsafe), but the upgrade was out of scope for this task.
- `commons-io:2.4` (2012) is still used only for the `ONE_MB` constant. It could be replaced with a plain `long` literal (`1024 * 1024L`) to remove the dependency entirely.
- `java.util.Date` is used in `DownloadController` and `ExistingFile` for `IF_MODIFIED_SINCE` handling. It is deprecated in Spring Framework 7.1 (RestTemplate-side) but `@RequestHeader` date binding still works. Consider migrating to `Instant` in a future cycle.
- `Hashing.sha512()` and `Files.hash()` from Guava are deprecated since Guava 29. `FileSystemPointer` should migrate to `com.google.common.hash.Hashing.sha512()` → actually these are the same, but the idiomatic replacement would be `java.security.MessageDigest` or a newer Guava API.
