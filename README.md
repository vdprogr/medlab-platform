# medlab-platform

[![CI](https://github.com/vdprogr/medlab-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/vdprogr/medlab-platform/actions/workflows/ci.yml)

Backend for a medical clinic and lab network. A Maven monorepo of Spring Boot 3.5 services on Java 21.

## Build

```bash
./mvnw -B verify
```

On Windows PowerShell use `.\mvnw.cmd`.

## Run

Build first, then start any service from its jar:

```bash
./mvnw verify
java -jar <module>/target/<module>-*.jar
```

For example, `java -jar patient-service/target/patient-service-*.jar`.

## Health check

```bash
curl localhost:<port>/actuator/health
```

Expected response: `{"status":"UP"}`

## Modules

| Module | Port | Description |
| --- | --- | --- |
| `common` | n/a | Shared library, not runnable |
| `api-gateway` | 8080 | API entry point |
| `clinic-service` | 8081 | Clinics |
| `patient-service` | 8082 | Patients |
| `scheduling-service` | 8083 | Appointment scheduling |
| `lab-integration-service` | 8084 | Laboratory integration |
| `results-service` | 8085 | Test results |
| `notification-service` | 8086 | Notifications |
| `audit-service` | 8087 | Audit log |

## Synthea data

Test data for patients and lab results is generated locally with [Synthea](https://github.com/synthetichealth/synthea). The generated data is not committed (`data/` is in `.gitignore`).

Requires JDK 17+ (the project uses 21). Clone Synthea outside this repository, pinned to a release tag:

```bash
git clone --depth 1 --branch v4.0.0 https://github.com/synthetichealth/synthea.git
cd synthea
```

Generate 1000 patients with a fixed seed and CSV export (about 8 minutes the first time, it also downloads Gradle dependencies). Replace the base directory with the absolute path of your checkout of this repository:

```bash
./run_synthea -s 12345 -r 20260101 -p 1000 \
  --exporter.csv.export=true \
  --exporter.fhir.export=false \
  --exporter.hospital.fhir.export=false \
  --exporter.practitioner.fhir.export=false \
  --exporter.baseDirectory=<path-to-medlab-platform>/data/synthea/
```

On Windows PowerShell use `.\run_synthea.bat` with the same arguments. `-s` is the seed and `-r` fixes the reference date (YYYYMMDD) so the output does not change from day to day. The CSV files end up in `data/synthea/csv/`. Synthea writes a few more than 1000 rows to `patients.csv`, because deceased patients are included.

### Import

The importer lives in `common` (`com.medlab.common.importer`, plain Java, no Spring). It streams `patients.csv` and `observations.csv`, maps them to the domain model and builds a report: imported, skipped (code not in the reference table), type mismatch and malformed counts, patients per clinic, and the top-10 lab tests.

```bash
./mvnw -pl common test -Dtest=SyntheaFullImportTest -Dsurefire.failIfNoSpecifiedTests=false
```

That test runs the full import and prints the report. It is skipped automatically when `data/synthea/csv` does not exist. `common` is a library, so there is no command-line entry point; other modules reuse the importer through `SyntheaImporter.importFrom(Path)`.

Notes:

- Clinics are assigned deterministically: `CL-001` to `CL-300`, index = `abs(patientId.hashCode()) % 300 + 1`.
- Only `CATEGORY = laboratory` is imported. Synthea has no reference ranges, so `common/src/main/resources/lab-reference.csv` holds them for 21 common labs. The values are plausible placeholders and need clinical review.
- Observations whose LOINC code is not in the table are skipped and counted.
- Some Synthea rows contradict the reference table (for example `TYPE = numeric` with value `0.0` and units `{presence}` for a text test). They are skipped and counted separately as type mismatches, not as malformed.
- Malformed rows (bad date, empty or non-numeric value, unknown patient, short row, unsupported TYPE) are logged and skipped; the import continues.

## LOINC catalog

`com.medlab.common.loinc.LoincCatalog` is a thread-safe lazy cache of lab test definitions (code, name, unit, normal and critical range, normal text values). It asks a `LoincSource` for a code the first time that code is requested and keeps the answer. The default source, `CsvLoincSource`, reads `lab-reference.csv`, parsing the file once on first use.

```java
LoincCatalog catalog = LoincCatalog.withDefaultSource();
Optional<LoincEntry> potassium = catalog.find("2823-3"); // empty for an unknown code, never an exception
```

Why `ConcurrentHashMap.computeIfAbsent`:
- The check and the load are one atomic step per key. If 32 threads ask for the same code at once, the source is called exactly once and all of them get the same entry.
- Values are `Optional<LoincEntry>`. `computeIfAbsent` stores nothing when the mapping function returns `null`, so without the wrapper every lookup of an unknown code would hit the source again. Unknown codes are cached as `Optional.empty()`.

Pitfalls of `computeIfAbsent`:
- Do no long work inside the mapping function. It holds a lock on that part of the map, so other updates to the same bin wait. Keep `LoincSource.load` quick (`CsvLoincSource` does its one-time parse lazily under its own lock, and it is a single small file).
- Never update the same map from inside the mapping function (for example a source that calls `catalog.find`). It can loop forever, deadlock, or throw `IllegalStateException: Recursive update`.
- The function may be blocked by, or block, other keys in the same bin, so it must not depend on other threads making progress.

A failed parse of the CSV is not remembered: it is retried on the next call.

The Synthea importer still uses `ReferenceTable`. Moving it to `LoincCatalog` is a follow-up.

## CI

GitHub Actions runs `./mvnw -B verify` on pull requests to `main` and on pushes to `main`.
