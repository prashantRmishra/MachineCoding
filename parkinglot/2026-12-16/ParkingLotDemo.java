import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;

enum VehicleType {
    BIKE,
    CAR
}

abstract class Vehicle {
    private final String number;
    private final VehicleType vehicleType;

    protected Vehicle(String number, VehicleType vehicleType) {
        if (number == null || number.trim().isEmpty()) {
            throw new IllegalArgumentException("Vehicle number cannot be blank");
        }
        this.number = number.trim();
        this.vehicleType = Objects.requireNonNull(vehicleType, "vehicleType cannot be null");
    }

    public String getNumber() {
        return number;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    @Override
    public String toString() {
        return vehicleType + "(" + number + ")";
    }
}

final class Car extends Vehicle {
    public Car(String number) {
        super(number, VehicleType.CAR);
    }
}

final class Bike extends Vehicle {
    public Bike(String number) {
        super(number, VehicleType.BIKE);
    }
}

class ParkingException extends RuntimeException {
    public ParkingException(String message) {
        super(message);
    }
}

class ParkingFullException extends ParkingException {
    public ParkingFullException(String message) {
        super(message);
    }
}

class VehicleAlreadyParkedException extends ParkingException {
    public VehicleAlreadyParkedException(String message) {
        super(message);
    }
}

class VehicleNotParkedException extends ParkingException {
    public VehicleNotParkedException(String message) {
        super(message);
    }
}

class InvalidParkingConfigurationException extends ParkingException {
    public InvalidParkingConfigurationException(String message) {
        super(message);
    }
}

final class Floor {
    private final int floorNo;
    private final Map<VehicleType, Integer> occupiedSpaces;
    private final Map<VehicleType, Integer> maxSpaces;
    private final Map<String, Vehicle> vehicles;

    public Floor(int floorNo, Map<VehicleType, Integer> maxSpaces) {
        if (maxSpaces == null || maxSpaces.isEmpty()) {
            throw new InvalidParkingConfigurationException("Floor capacity must be provided");
        }

        this.floorNo = floorNo;
        this.maxSpaces = new EnumMap<>(VehicleType.class);
        this.occupiedSpaces = new EnumMap<>(VehicleType.class);
        this.vehicles = new java.util.HashMap<>();

        for (Map.Entry<VehicleType, Integer> entry : maxSpaces.entrySet()) {
            VehicleType type = Objects.requireNonNull(entry.getKey(), "Vehicle type cannot be null");
            Integer capacity = Objects.requireNonNull(entry.getValue(), "Capacity cannot be null");
            if (capacity < 0) {
                throw new InvalidParkingConfigurationException("Capacity cannot be negative");
            }
            this.maxSpaces.put(type, capacity);
            this.occupiedSpaces.put(type, 0);
        }

        // Treat an omitted vehicle type as having zero capacity.
        for (VehicleType type : VehicleType.values()) {
            this.maxSpaces.putIfAbsent(type, 0);
            this.occupiedSpaces.putIfAbsent(type, 0);
        }
    }

    public int getFloorNo() {
        return floorNo;
    }

    public synchronized boolean isSpaceFor(VehicleType type) {
        int occupied = occupiedSpaces.getOrDefault(type, 0);
        int capacity = maxSpaces.getOrDefault(type, 0);
        return occupied < capacity;
    }

    public synchronized boolean park(Vehicle vehicle) {
        Objects.requireNonNull(vehicle, "vehicle cannot be null");

        if (vehicles.containsKey(vehicle.getNumber())) {
            throw new VehicleAlreadyParkedException(
                "Vehicle " + vehicle.getNumber() + " is already parked on floor " + floorNo
            );
        }

        VehicleType type = vehicle.getVehicleType();
        if (!isSpaceFor(type)) {
            return false;
        }

        vehicles.put(vehicle.getNumber(), vehicle);
        occupiedSpaces.put(type, occupiedSpaces.getOrDefault(type, 0) + 1);
        return true;
    }

    public synchronized Vehicle unpark(String vehicleNumber) {
        Vehicle vehicle = vehicles.get(vehicleNumber);
        if (vehicle == null) {
            throw new VehicleNotParkedException(
                "Vehicle " + vehicleNumber + " is not parked on floor " + floorNo
            );
        }

        vehicles.remove(vehicleNumber);
        VehicleType type = vehicle.getVehicleType();
        occupiedSpaces.put(type, occupiedSpaces.get(type) - 1);
        return vehicle;
    }

    public synchronized int getOccupiedSpaces(VehicleType type) {
        return occupiedSpaces.getOrDefault(type, 0);
    }

    public synchronized int getMaxSpaces(VehicleType type) {
        return maxSpaces.getOrDefault(type, 0);
    }
}

final class VehicleParkingDetails {
    private final Vehicle vehicle;
    private final Floor floor;

    public VehicleParkingDetails(Vehicle vehicle, Floor floor) {
        this.vehicle = Objects.requireNonNull(vehicle, "vehicle cannot be null");
        this.floor = Objects.requireNonNull(floor, "floor cannot be null");
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Floor getFloor() {
        return floor;
    }

    public int getFloorNo() {
        return floor.getFloorNo();
    }
}

final class Building {
    // TreeMap keeps floors ordered: the lowest floor number is selected first.
    private final NavigableMap<Integer, Floor> floors = new TreeMap<>();

    // The building owns the authoritative vehicle -> floor mapping.
    private final Map<String, VehicleParkingDetails> vehicleParkingDetails = new java.util.HashMap<>();

    public Building(Collection<Floor> floors) {
        if (floors == null || floors.isEmpty()) {
            throw new InvalidParkingConfigurationException("Building must contain at least one floor");
        }

        for (Floor floor : floors) {
            Objects.requireNonNull(floor, "Floor cannot be null");
            Floor previous = this.floors.put(floor.getFloorNo(), floor);
            if (previous != null) {
                throw new InvalidParkingConfigurationException(
                    "Duplicate floor number: " + floor.getFloorNo()
                );
            }
        }
    }

    /**
     * Attempts to park on the closest available floor.
     * The synchronized method makes duplicate validation, floor allocation,
     * and updating the building-level index one atomic operation.
     */
    public synchronized Floor park(Vehicle vehicle) {
        Objects.requireNonNull(vehicle, "vehicle cannot be null");
        String vehicleNumber = vehicle.getNumber();

        if (vehicleParkingDetails.containsKey(vehicleNumber)) {
            throw new VehicleAlreadyParkedException(
                "Vehicle " + vehicleNumber + " is already parked in this building"
            );
        }

        for (Floor floor : floors.values()) {
            if (floor.park(vehicle)) {
                vehicleParkingDetails.put(vehicleNumber, new VehicleParkingDetails(vehicle, floor));
                return floor;
            }
        }

        throw new ParkingFullException(
            "No available " + vehicle.getVehicleType() + " space in the building"
        );
    }

    /** Informational availability check; the result can change immediately after this call. */
    public synchronized Floor spaceAvailable(VehicleType type) {
        for (Floor floor : floors.values()) {
            if (floor.isSpaceFor(type)) {
                return floor;
            }
        }
        return null;
    }

    public synchronized VehicleParkingDetails getDetails(String vehicleNumber) {
        VehicleParkingDetails details = vehicleParkingDetails.get(vehicleNumber);
        if (details == null) {
            throw new VehicleNotParkedException(
                "Vehicle " + vehicleNumber + " is not parked in this building"
            );
        }
        return details;
    }

    public synchronized Vehicle unpark(String vehicleNumber) {
        VehicleParkingDetails details = vehicleParkingDetails.get(vehicleNumber);
        if (details == null) {
            throw new VehicleNotParkedException(
                "Vehicle " + vehicleNumber + " is not parked in this building"
            );
        }

        Vehicle removedVehicle = details.getFloor().unpark(vehicleNumber);
        vehicleParkingDetails.remove(vehicleNumber);
        return removedVehicle;
    }

    public synchronized boolean isVehicleParked(String vehicleNumber) {
        return vehicleParkingDetails.containsKey(vehicleNumber);
    }

    public synchronized int getFloorCount() {
        return floors.size();
    }
}

final class Receipt {
    private final long id;
    private final Vehicle vehicle;
    private final Instant entryTime;
    private final int floorNo;

    public Receipt(long id, Vehicle vehicle, Instant entryTime, int floorNo) {
        this.id = id;
        this.vehicle = Objects.requireNonNull(vehicle, "vehicle cannot be null");
        this.entryTime = Objects.requireNonNull(entryTime, "entryTime cannot be null");
        this.floorNo = floorNo;
    }

    public long getId() {
        return id;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Instant getEntryTime() {
        return entryTime;
    }

    public int getFloorNo() {
        return floorNo;
    }

    @Override
    public String toString() {
        return "Receipt{" +
            "id=" + id +
            ", vehicle=" + vehicle +
            ", entryTime=" + entryTime +
            ", floorNo=" + floorNo +
            '}';
    }
}

final class ParkingManager {
    private final Building building;
    private final AtomicLong receiptIdGenerator = new AtomicLong(1L);

    public ParkingManager(Building building) {
        this.building = Objects.requireNonNull(building, "building cannot be null");
    }

    public Receipt request(Vehicle vehicle) {
        // Building performs duplicate checking and allocation atomically.
        Floor floor = building.park(vehicle);
        return generateReceipt(vehicle, floor.getFloorNo());
    }

    public VehicleParkingDetails getVehicleDetails(String vehicleNumber) {
        return building.getDetails(vehicleNumber);
    }

    public void freeVehicleSpace(String vehicleNumber) {
        building.unpark(vehicleNumber);
    }

    public boolean spaceAvailable(VehicleType type) {
        return building.spaceAvailable(type) != null;
    }

    private Receipt generateReceipt(Vehicle vehicle, int floorNo) {
        return new Receipt(
            receiptIdGenerator.getAndIncrement(),
            vehicle,
            Instant.now(),
            floorNo
        );
    }
}

public class ParkingLotDemo {
    public static void main(String[] args) {
        Map<VehicleType, Integer> capacity = new EnumMap<>(VehicleType.class);
        capacity.put(VehicleType.CAR, 1);
        capacity.put(VehicleType.BIKE, 2);

        List<Floor> floors = new ArrayList<>();
        floors.add(new Floor(0, capacity));
        floors.add(new Floor(1, capacity));

        Building building = new Building(floors);
        ParkingManager parkingManager = new ParkingManager(building);

        try {
            Receipt carReceipt = parkingManager.request(new Car("MH01AB1234"));
            Receipt bikeReceipt = parkingManager.request(new Bike("MH02CD5678"));

            System.out.println(carReceipt);
            System.out.println(bikeReceipt);

            VehicleParkingDetails details = parkingManager.getVehicleDetails("MH01AB1234");
            System.out.println("Car is parked on floor: " + details.getFloorNo());

            parkingManager.freeVehicleSpace("MH01AB1234");
            System.out.println("Car space released.");
        } catch (ParkingException exception) {
            System.err.println("Parking operation failed: " + exception.getMessage());
        }
    }
}
