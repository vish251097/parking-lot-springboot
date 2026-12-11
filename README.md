# Parking Lot Spring Boot Backend

Spring Boot REST API for the parking defect lab. This remains the existing [parking-lot-springboot](https://github.com/vish251097/parking-lot-springboot) repository with its original history and root Maven project. The dashboard lives in the separate [parking-lot-frontend](https://github.com/vish251097/parking-lot-frontend) repository.

## Run on Windows

Requires Java 21 and Maven 3.6.3 or later. From this repository:

```powershell
mvn clean package
java -jar .\target\parking-lot-1.0.0-SNAPSHOT.jar
```

Alternatively run `mvn spring-boot:run`. The API listens on **http://127.0.0.1:8085**. To use a different port:

```powershell
java -jar .\target\parking-lot-1.0.0-SNAPSHOT.jar --server.port=8086
```

Run `npm start` from the separate frontend checkout and open **http://127.0.0.1:3000/**. The frontend proxies API calls here. If the backend port changes, set the frontend's `BACKEND_URL` accordingly. This backend no longer serves `/`, `index.html`, JavaScript, CSS, or the defect guide.

The default lot has 8 bays and a rate of INR 40 per started hour, minimum one hour. Data is in memory and resets on restart. This is a local training fixture with no authentication or payment handling.

## Tests and original defect baseline

```powershell
mvn test
```

The suite contains **87 tests**. All should pass on the current backend, which retains the PL-001 to PL-003 fixes already merged through SDLC in `98fb938`. The original unfixed lab baseline had 56 passing and 31 failing tests, with no errors or skipped tests. The repository split adds no business fixes.

| Defect | Expected behavior | Original defective behavior |
| --- | --- | --- |
| PL-001 | Number plates are case insensitive; duplicates are rejected | Differently cased duplicates are accepted |
| PL-002 | Every started hour is charged; 61 minutes costs INR 80 | Partial hours are rounded down |
| PL-003 | Available = capacity minus occupied | Availability is one too low |

The business implementation remains in `src/main/java/com/kairiz/parking/ParkingService.java`. Regression tests cover exact hours, nanosecond boundaries, backward clocks, receipts, duplicate rejection, availability transitions, slot reuse, invalid input, and API responses. The HTTP suite also checks that frontend assets are absent from the backend.

Frontend server tests run separately with `npm test` in the frontend repository. No business fixes are included in this repository split.

## Historical SDLC defect exercise

> Fix PL-001 in `src/main/java/com/kairiz/parking/ParkingService.java`. Number plates must be matched without regard to letter case so that `TN01AB1234` followed by `tn01ab1234` rejects the second entry. Preserve capacity, slot allocation, and checkout behavior. Do not change the POM or existing tests. Validate with `mvn "-Dtest=ParkingServiceTest#PL001_rejectsDuplicateIgnoringLetterCase" test`. Other PL-001 cases cover this behavior too; PL-002 and PL-003 tests should remain failing until those defects are addressed.

This request applies to the original unfixed baseline. PL-001 to PL-003 are already fixed on current `main`. Validate all current behavior with `mvn test`.

## Repository setup in Atlas

- Provider host: `api.github.com`
- Backend repository: `vish251097/parking-lot-springboot`
- Approved branch: `main`
- Read paths, one per line: `README.md`, `pom.xml`, `src/main/`, `src/test/`
- Initial read operations: `RESOLVE_COMMIT`, `READ_FILE`
- Keep `pom.xml` and `src/test/` protected for defect-fixing exercises.

Backend source paths and Maven commands stay unchanged. Configure frontend work against its separate repository. Enter repository credentials only in Atlas's secure repository-setup form.

## API

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/parking` | Capacity, occupancy, availability, rate and active tickets |
| POST | `/api/parking/entries` | Check in using JSON `{"plate":"TN01AB1234"}` |
| DELETE | `/api/parking/entries/{ticketId}` | Check out and return a receipt |

Invalid plates return HTTP 400, duplicate/full-lot requests return 409, and unknown tickets return 404. Fees are whole Indian rupees. The frontend's `/defects.html` documents the original lab defects.
