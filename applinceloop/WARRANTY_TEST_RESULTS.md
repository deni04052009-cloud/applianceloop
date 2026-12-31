# Warranty Unit Test Results

## Test Cases

| Case | Expected | Actual |
|---|---|---|
| 31 Jan 2024 + 1 month | 2024-02-29 | Pending — not executable in this environment |
| 31 Jan 2027 + 1 month | 2027-02-28 | Pending — not executable in this environment |
| 29 Feb 2024 + 12 months | 2025-02-28 | Pending — not executable in this environment |
| Manual override | Preserved manual expiry and `expiryOverride=true` | Pending — not executable in this environment |
| Empty name | `IllegalArgumentException` | Pending — not executable in this environment |
| Warranty months 0 | `IllegalArgumentException` | Pending — not executable in this environment |
| Warranty months 1201 | `IllegalArgumentException` | Pending — not executable in this environment |
| Invalid phone 123 | `IllegalArgumentException` | Pending — not executable in this environment |
| Status boundary -1 day | `EXPIRED` | Pending — not executable in this environment |
| Status boundary 0 days | `EXPIRING_SOON` | Pending — not executable in this environment |
| Status boundary 1 day | `EXPIRING_SOON` | Pending — not executable in this environment |
| Status boundary 30 days | `EXPIRING_SOON` | Pending — not executable in this environment |
| Status boundary 31 days | `ACTIVE` | Pending — not executable in this environment |

## Execution Status

JUnit tests were created, but execution could not start because no Java runtime, Gradle wrapper JAR, Android SDK, or local JDK was available to this workspace.

The test class writes each expected and actual result with `println`, so results will be visible in the Gradle test report once a complete Android build environment is available:

```powershell
cd applinceloop
.\gradlew testDebugUnitTest
```
