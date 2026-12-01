import java.math.BigDecimal;
import java.time.LocalDate;
import model.MovementModel;
import model.MovementModel.Movement;
import model.MovementModel.PlacementContext;

public class SalesReturnsSelfTest {
    public static void main(String[] args) {
        testSupplierDueRounding();
        testValidSale();
        testReturnRequiresCondition();
        testOtherReasonRequiresRemarks();
        testRecordDateBeforeEventDate();
        testQuantityOverRemaining();
        System.out.println("All Sales/Returns self-tests passed.");
    }

    private static void testSupplierDueRounding() {
        BigDecimal due = MovementModel.supplierDue(1, new BigDecimal("0.01"), new BigDecimal("50.00"));
        assert due.compareTo(new BigDecimal("0.01")) == 0 : "half-up rounding failed: " + due;
    }

    private static void testValidSale() {
        Movement movement = sale();
        MovementModel.validate(movement, placement(10));
    }

    private static void testReturnRequiresCondition() {
        Movement movement = sale();
        movement.movementType = "Return";
        movement.salePrice = null;
        movement.saleReference = null;
        movement.returnReason = "Unsold";
        movement.itemCondition = null;
        expectFailure(movement, placement(10), "Select a valid item condition.");
    }

    private static void testOtherReasonRequiresRemarks() {
        Movement movement = sale();
        movement.movementType = "Return";
        movement.salePrice = null;
        movement.saleReference = null;
        movement.returnReason = "Other";
        movement.itemCondition = "ForReview";
        movement.remarks = "  ";
        expectFailure(movement, placement(10), "Remarks are required for an Other return reason.");
    }

    private static void testRecordDateBeforeEventDate() {
        Movement movement = sale();
        movement.recordDate = movement.eventDate.minusDays(1);
        expectFailure(movement, placement(10), "Recorded date cannot precede event date.");
    }

    private static void testQuantityOverRemaining() {
        Movement movement = sale();
        expectFailure(movement, placement(0), "Quantity exceeds remaining placement stock.");
    }

    private static Movement sale() {
        Movement movement = new Movement();
        movement.moveNo = "MV-SELFTEST-001";
        movement.placeNo = "PL-SELFTEST-001";
        movement.movementType = "Sale";
        movement.eventDate = LocalDate.of(2026, 1, 10);
        movement.recordDate = LocalDate.of(2026, 1, 11);
        movement.quantity = 2;
        movement.storeReference = "SRC-001";
        movement.salePrice = new BigDecimal("10.00");
        movement.saleReference = "SALE-001";
        return movement;
    }

    private static PlacementContext placement(int remaining) {
        PlacementContext placement = new PlacementContext();
        placement.placeNo = "PL-SELFTEST-001";
        placement.placedDate = LocalDate.of(2026, 1, 1);
        placement.remainingQuantity = remaining;
        placement.commissionRate = new BigDecimal("10.00");
        return placement;
    }

    private static void expectFailure(Movement movement, PlacementContext placement, String message) {
        try {
            MovementModel.validate(movement, placement);
            throw new AssertionError("Expected validation failure: " + message);
        } catch (IllegalArgumentException exception) {
            assert message.equals(exception.getMessage()) : "Wrong message: " + exception.getMessage();
        }
    }
}
