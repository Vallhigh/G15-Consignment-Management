package cli;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import model.MovementModel;
import model.MovementModel.Movement;
import model.MovementModel.MovementSearch;
import model.MovementModel.PlacementContext;

public class SalesReturnsCli {
    private final CliInput input;
    private final MovementModel model;

    public SalesReturnsCli(CliInput input, MovementModel model) {
        this.input = input;
        this.model = model;
    }

    public void run() {
        while (true) {
            System.out.println();
            System.out.println("Sales and Returns");
            System.out.println("1. Search/List Movements");
            System.out.println("2. View Movement");
            System.out.println("3. Record Sale");
            System.out.println("4. Record Return");
            System.out.println("5. Update Movement");
            System.out.println("6. Delete Movement");
            System.out.println("7. Check Placement Remaining Stock");
            System.out.println("0. Back");

            int choice = input.menuChoice("Choose: ", 0, 7);
            try {
                switch (choice) {
                    case 1 -> searchMovements();
                    case 2 -> viewMovement();
                    case 3 -> recordMovement("Sale");
                    case 4 -> recordMovement("Return");
                    case 5 -> updateMovement();
                    case 6 -> deleteMovement();
                    case 7 -> checkPlacement();
                    case 0 -> {
                        return;
                    }
                    default -> {
                    }
                }
            } catch (IllegalArgumentException | SQLException exception) {
                System.out.println("Error: " + exception.getMessage());
            } catch (RuntimeException exception) {
                System.out.println("Unexpected error: " + exception.getMessage());
            }
        }
    }

    private void searchMovements() throws SQLException {
        MovementSearch criteria = new MovementSearch();
        criteria.keyword = input.optional("Keyword (move/place/delivery/store/product/source, optional): ");
        criteria.movementType = chooseMovementTypeFilter();
        criteria.dateBasis = input.requiredFrom("Date basis:", MovementModel.DATE_BASES);
        criteria.dateFrom = input.optionalDate("From date YYYY-MM-DD (optional): ");
        criteria.dateTo = input.optionalDate("To date YYYY-MM-DD (optional): ");
        if (criteria.dateFrom != null && criteria.dateTo != null && criteria.dateFrom.isAfter(criteria.dateTo)) {
            System.out.println("Start date cannot be after end date.");
            return;
        }
        criteria.storeNo = input.optional("Store number filter (optional): ");
        criteria.productCode = input.optional("Product code filter (optional): ");

        List<Movement> movements = model.searchMovements(criteria);
        if (movements.isEmpty()) {
            System.out.println("No matching movements found.");
            return;
        }
        printMovements(movements);
    }

    private void viewMovement() throws SQLException {
        Movement movement = loadMovementByPrompt("Movement number to view: ");
        if (movement != null) {
            printMovementDetail(movement);
        }
    }

    private void recordMovement(String movementType) throws SQLException {
        PlacementContext placement = selectPlacement();
        if (placement == null) {
            return;
        }

        Movement movement = new Movement();
        movement.movementType = movementType;
        movement.placeNo = placement.placeNo;
        movement.moveNo = input.required("Movement number: ");
        fillMovementFields(movement, placement, movementType);

        MovementModel.validate(movement, placement);
        model.createMovement(movement);
        System.out.println(movementType + " recorded.");
    }

    private void updateMovement() throws SQLException {
        Movement existing = loadMovementByPrompt("Movement number to update: ");
        if (existing == null) {
            return;
        }

        int allocations = model.countReceiptAllocations(existing.moveNo);
        if (allocations > 0) {
            System.out.println("Movement has receipt allocations: " + allocations
                    + ". Change-to-return, placement change, quantity change, or price change are blocked.");
        }

        Movement updated = cloneMovement(existing);
        System.out.println("1. Keep current placement " + existing.placeNo);
        System.out.println("2. Select a different placement");
        if (input.menuChoice("Choose: ", 1, 2) == 2) {
            PlacementContext newPlacement = selectPlacement();
            if (newPlacement == null) {
                return;
            }
            updated.placeNo = newPlacement.placeNo;
        }

        PlacementContext placement = model.getPlacement(updated.placeNo);
        if (placement == null) {
            System.out.println("Selected placement was not found.");
            return;
        }

        printPlacement(placement, existing.moveNo);
        updated.movementType = input.requiredFrom("Movement kind:", MovementModel.MOVEMENT_TYPES);
        fillMovementFields(updated, placement, updated.movementType);
        
        if (allocations > 0) {
            boolean settledFieldChanged = !same(updated.placeNo, existing.placeNo)
                    || !same(updated.movementType, existing.movementType)
                    || updated.quantity != existing.quantity
                    || !sameMoney(updated.salePrice, existing.salePrice);
            if (settledFieldChanged) {
                System.out.println("Blocked: settlement-affecting fields cannot change while allocations exist.");
                return;
            }
        }
        
        MovementModel.validate(updated, placement);
        model.updateMovement(updated);
        System.out.println("Movement updated.");
    }

    private void deleteMovement() throws SQLException {
        Movement movement = loadMovementByPrompt("Movement number to delete: ");
        if (movement == null) {
            return;
        }
        int allocations = model.countReceiptAllocations(movement.moveNo);
        if (allocations > 0) {
            System.out.println("Cannot delete: movement has " + allocations + " receipt allocation(s).");
            return;
        }
        printMovementDetail(movement);
        if (!input.confirm("Delete this movement?")) {
            System.out.println("Delete cancelled.");
            return;
        }
        model.deleteMovement(movement.moveNo);
        System.out.println("Movement deleted.");
    }

    private void checkPlacement() throws SQLException {
        PlacementContext placement = selectPlacement();
        if (placement == null) {
            return;
        }
        printPlacement(placement, null);
    }

    private PlacementContext selectPlacement() throws SQLException {
        String keyword = input.line("Search placement (place/delivery/store/product): ");
        List<PlacementContext> placements = model.searchPlacements(keyword);
        if (placements.isEmpty()) {
            System.out.println("No eligible placements found for that search.");
            return null;
        }
        PlacementContext selected = input.choose(placements, "Select placement: ", this::placementLine);
        if (selected != null) {
            selected = model.getPlacement(selected.placeNo);
            if (selected != null) {
                printPlacement(selected, null);
            }
        }
        return selected;
    }

    private Movement loadMovementByPrompt(String prompt) throws SQLException {
        String moveNo = input.required(prompt);
        Movement movement = model.getMovement(moveNo);
        if (movement == null) {
            System.out.println("Movement not found.");
        }
        return movement;
    }

    private void fillMovementFields(Movement movement, PlacementContext placement, String movementType) throws SQLException {
        movement.eventDate = input.requiredDate("Event date (YYYY-MM-DD): ");
        movement.recordDate = input.requiredDate("Recorded date (YYYY-MM-DD): ");
        movement.quantity = input.requiredPositiveInt("Quantity: ");
        movement.storeReference = input.required("Store source reference: ");

        if ("Sale".equals(movementType)) {
            movement.salePrice = input.requiredPositiveMoney("Final unit sale price: ");
            movement.saleReference = input.required("Sale reference: ");
            movement.returnReason = null;
            movement.itemCondition = null;
            movement.remarks = input.optional("Remarks (optional): ");
            BigDecimal due = MovementModel.supplierDue(movement.quantity, movement.salePrice, placement.commissionRate);
            System.out.println("Rounded supplier due for this sale: PHP " + due);
        } else {
            movement.salePrice = null;
            movement.saleReference = null;
            movement.returnReason = input.requiredFrom("Return reason:", MovementModel.RETURN_REASONS);
            movement.itemCondition = input.requiredFrom("Item condition:", MovementModel.ITEM_CONDITIONS);
            movement.remarks = "Other".equals(movement.returnReason)
                    ? input.required("Remarks (required for Other): ")
                    : input.optional("Remarks (optional): ");
        }
    }

    private String chooseMovementTypeFilter() {
        System.out.println("Kind filter:");
        System.out.println("0. All");
        System.out.println("1. Sale");
        System.out.println("2. Return");
        int choice = input.menuChoice("Choose: ", 0, 2);
        return switch (choice) {
            case 1 -> "Sale";
            case 2 -> "Return";
            default -> null;
        };
    }

    private void printMovements(List<Movement> movements) {
        System.out.println("MoveNo | PlaceNo | Delivery | Store | Product | Kind | Event | Record | Qty | Unit | StoreRef | Sale/Return");
        for (Movement movement : movements) {
            System.out.println(movement.moveNo
                    + " | " + movement.placeNo
                    + " | " + movement.deliveryRef
                    + " | " + movement.storeNo + " " + movement.storeName
                    + " | " + movement.productCode + " " + movement.productName
                    + " | " + movement.movementType
                    + " | " + movement.eventDate
                    + " | " + movement.recordDate
                    + " | " + movement.quantity
                    + " | " + movement.unit
                    + " | " + CliInput.show(movement.storeReference)
                    + " | " + saleReturnSummary(movement));
        }
    }

    private void printMovementDetail(Movement movement) {
        System.out.println("Movement: " + movement.moveNo);
        System.out.println("Placement: " + movement.placeNo + " | Delivery: " + movement.deliveryRef);
        System.out.println("Store: " + movement.storeNo + " " + movement.storeName);
        System.out.println("Product: " + movement.productCode + " " + movement.productName + " (" + movement.unit + ")");
        System.out.println("Kind: " + movement.movementType);
        System.out.println("Event date: " + movement.eventDate + " | Recorded: " + movement.recordDate);
        System.out.println("Quantity: " + movement.quantity);
        System.out.println("Store reference: " + CliInput.show(movement.storeReference));
        System.out.println("Sale price: " + (movement.salePrice == null ? "-" : movement.salePrice));
        System.out.println("Sale reference: " + CliInput.show(movement.saleReference));
        System.out.println("Return reason: " + CliInput.show(movement.returnReason));
        System.out.println("Item condition: " + CliInput.show(movement.itemCondition));
        System.out.println("Remarks: " + CliInput.show(movement.remarks));
    }

    private void printPlacement(PlacementContext placement, String excludedMoveNo) throws SQLException {
        int available = placement.remainingQuantity;
        if (excludedMoveNo != null) {
            PlacementContext fresh = model.getPlacement(placement.placeNo);
            Movement existing = model.getMovement(excludedMoveNo);
            if (fresh != null && existing != null && same(fresh.placeNo, existing.placeNo)) {
                available = fresh.remainingQuantity + existing.quantity;
            }
        }
        System.out.println("Placement " + placement.placeNo
                + " | Delivery " + placement.deliveryRef
                + " | " + placement.storeNo + " " + placement.storeName
                + " | " + placement.productCode + " " + placement.productName
                + " | Placed " + placement.placedDate
                + " | Qty " + placement.placedQuantity + " " + placement.unit
                + " | Remaining " + available
                + " | Comm " + placement.commissionRate + "%");
    }

    private String placementLine(PlacementContext placement) {
        return placement.placeNo
                + " | " + placement.deliveryRef
                + " | " + placement.storeNo + " " + placement.storeName
                + " | " + placement.productCode + " " + placement.productName
                + " | " + placement.placedDate
                + " | remaining " + placement.remainingQuantity + " " + placement.unit;
    }

    private String saleReturnSummary(Movement movement) {
        if ("Sale".equals(movement.movementType)) {
            return "saleRef=" + CliInput.show(movement.saleReference) + ", price=" + movement.salePrice;
        }
        return "reason=" + CliInput.show(movement.returnReason) + ", condition=" + CliInput.show(movement.itemCondition);
    }

    private static Movement cloneMovement(Movement source) {
        Movement copy = new Movement();
        copy.moveNo = source.moveNo;
        copy.placeNo = source.placeNo;
        copy.deliveryRef = source.deliveryRef;
        copy.storeNo = source.storeNo;
        copy.storeName = source.storeName;
        copy.productCode = source.productCode;
        copy.productName = source.productName;
        copy.unit = source.unit;
        copy.movementType = source.movementType;
        copy.eventDate = source.eventDate;
        copy.recordDate = source.recordDate;
        copy.quantity = source.quantity;
        copy.storeReference = source.storeReference;
        copy.salePrice = source.salePrice;
        copy.saleReference = source.saleReference;
        copy.returnReason = source.returnReason;
        copy.itemCondition = source.itemCondition;
        copy.remarks = source.remarks;
        copy.commissionRate = source.commissionRate;
        return copy;
    }

    private static boolean same(String left, String right) {
        return (left == null ? "" : left.trim()).equals(right == null ? "" : right.trim());
    }

    private static boolean sameMoney(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return left == right;
        }
        return left.compareTo(right) == 0;
    }
}
