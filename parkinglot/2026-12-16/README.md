# Parking Lot — 2026-12-16 practice implementation

This dated implementation is an additional LLD exercise in the existing `parkinglot/` collection. It does not replace the earlier implementations in this directory.

## Scope

- Multiple floors with independent capacities for cars and bikes.
- Allocate the closest available floor (lowest floor number first).
- Reject a vehicle that is already parked anywhere in the building.
- Generate a parking receipt after successful allocation.
- Look up a vehicle's assigned floor and release its space on exit.
- Use domain-specific unchecked exceptions for parking failures.

## Design notes

- `Floor` owns per-floor capacity and occupancy.
- `Building` owns the ordered floor collection and the authoritative vehicle-to-floor index.
- `ParkingManager` coordinates the request and receipt generation.
- The entry receipt records the vehicle, entry timestamp, and allocated floor. Pricing is intentionally left for a later extension because the parking duration is only known at exit.

## Run

Requires Java 8 or later.

```bash
javac ParkingLotDemo.java
java ParkingLotDemo
```

The source is a standalone single-file demo; supporting classes are package-private and declared in the same file.
