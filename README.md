# Parking Lot Spring Boot · Defect Lab

A runnable Spring Boot application with a Microsoft Edge compatible parking dashboard, a REST API, and **three intentional business-logic defects** for testing the SDLC "Fix a defect" workflow. No external database, paid API, or Git token is needed to run it.

## Run on Windows

Requires Java 21 and Maven 3.6.3 or later. From this repository:

```powershell
mvn clean package -DskipTests
java -jar .\target\parking-lot-1.0.0-SNAPSHOT.jar
```

Open **http://localhost:8085/** in Microsoft Edge. The application listens on loopback only. Alternatively, run `mvn spring-boot:run`. To change the port:

```powershell
java -jar .\target\parking-lot-1.0.0-SNAPSHOT.jar --server.port=8086
```

The default lot has 8 bays and a ₹40 rate per started hour, minimum one hour. Park vehicles and check them out from the active-ticket list. Data is in memory and resets whenever the application restarts. Multiple tabs share the same running lot. This is a local training fixture, with no authentication or payment handling.

## Intentional failures

Run `mvn test`. The expected initial baseline is **11 tests, 3 assertion failures, 0 errors**. Those three failures are deliberate; the application still compiles and runs. Use `-DskipTests` only to package this intentionally defective baseline. Once fixed, all 11 tests should pass without skipping tests.

| Defect | Expected behavior | Current behavior | Regression test |
| --- | --- | --- | --- |
| PL-001 | Number plates are case insensitive; a duplicate is rejected | Differently cased duplicates are accepted | `PL001_rejectsDuplicateIgnoringLetterCase` |
| PL-002 | 61 minutes costs ₹80 | It costs ₹40 | `PL002_billsEveryStartedHour` |
| PL-003 | Available = capacity − occupied | Available is one too low | `PL003_reportsAllFreeSlots` |

All three defects are in `src/main/java/com/kairiz/parking/ParkingService.java`. The application also provides a browser-readable guide at `/defects.html`.

## Example SDLC defect request

> Fix PL-001 in `src/main/java/com/kairiz/parking/ParkingService.java`. Number plates must be matched without regard to letter case so that `TN01AB1234` followed by `tn01ab1234` rejects the second entry. Preserve the existing capacity, slot allocation, and checkout behavior. Do not change the POM or the existing tests. Validate with `mvn "-Dtest=ParkingServiceTest#PL001_rejectsDuplicateIgnoringLetterCase" test`. The other two intentional defect tests should remain failing until addressed in separate requests.

For all three fixes, request PL-001, PL-002 and PL-003 together and validate with `mvn test`.

### Repository setup in Atlas

- Provider host: `api.github.com`
- Repository: `vadivel-azhagan_kairiz/parking-lot-springboot`
- Approved branch: `main`
- Read paths, one per line: `README.md`, `pom.xml`, `src/main/`, `src/test/`
- Initial read operations: `RESOLVE_COMMIT`, `READ_FILE`
- Keep `pom.xml` and `src/test/` protected against changes for defect-fixing exercises.

Enter the private repository's credential only in Atlas's secure repository-setup form. Repository configuration requests are submitted by the operator; an organization administrator verifies and saves the approved setup. Draft PR delivery needs its separate permissions and paired Git operations.

## API

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/parking` | Capacity, occupancy, available count, rate, active tickets |
| POST | `/api/parking/entries` | Check in using JSON `{"plate":"TN01AB1234"}` |
| DELETE | `/api/parking/entries/{ticketId}` | Check out and return a receipt |

Invalid number plates return HTTP 400, duplicate/full-lot requests return 409, and unknown tickets return 404. Fees are whole Indian rupees. Source changes are an exercise; the app contains no deployment automation.
