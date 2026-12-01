package model;

import util.DBConnector;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MovementModel {
    public static final String[] MOVEMENT_TYPES = {"Sale", "Return"};
    public static final String[] RETURN_REASONS = {"Unsold", "Damaged", "StoreClosure", "Other"};
    public static final String[] ITEM_CONDITIONS = {"Saleable", "Damaged", "ForReview"};
    public static final String[] DATE_BASES = {"event", "record"};

    private static final String MOVEMENT_SELECT = """
            SELECT
                m.move_no,
                m.place_no,
                p.delivref,
                d.store_no,
                s.storname,
                p.prodcode,
                pr.prodname,
                u.unit_label AS unit,
                mt.movetype_label AS movement_label,
                m.eventdt,
                m.recorddt,
                m.qty,
                m.storeref,
                sa.saleprc,
                sa.saleref,
                rr.reason_label AS reason_label,
                ic.cond_label AS cond_label,
                m.remarks,
                p.commrate
            FROM movements m
            JOIN placements p ON p.place_no = m.place_no
            JOIN deliveries d ON d.delivref = p.delivref
            JOIN stores s ON s.store_no = d.store_no
            JOIN products pr ON pr.prodcode = p.prodcode
            JOIN count_unit u ON u.unit_code = pr.unit_code
            JOIN movement_type mt ON mt.movetype_code = m.movetype_code
            LEFT JOIN sales sa ON sa.move_no = m.move_no
            LEFT JOIN stock_returns sr ON sr.move_no = m.move_no
            LEFT JOIN return_reason rr ON rr.reason_code = sr.reason_code
            LEFT JOIN item_condition ic ON ic.cond_code = sr.cond_code
            """;

    private static final String INSERT_MOVEMENT = """
            INSERT INTO movements
                (move_no, place_no, movetype_code, eventdt,
                 recorddt, qty, storeref, remarks)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String UPDATE_MOVEMENT = """
            UPDATE movements
            SET place_no = ?,
                movetype_code = ?,
                eventdt = ?,
                recorddt = ?,
                qty = ?,
                storeref = ?,
                remarks = ?
            WHERE move_no = ?
            """;

    private static final String INSERT_SALE = """
            INSERT INTO sales (move_no, saleprc, saleref)
            VALUES (?, ?, ?)
            ON DUPLICATE KEY UPDATE saleprc = VALUES(saleprc), saleref = VALUES(saleref)
            """;

    private static final String INSERT_RETURN = """
            INSERT INTO stock_returns (move_no, reason_code, cond_code)
            VALUES (?, ?, ?)
            ON DUPLICATE KEY UPDATE reason_code = VALUES(reason_code), cond_code = VALUES(cond_code)
            """;

    public List<Movement> searchMovements(MovementSearch criteria) throws SQLException {
        StringBuilder sql = new StringBuilder(MOVEMENT_SELECT + " WHERE 1=1");
        List<Object> parameters = new ArrayList<>();

        if (criteria != null) {
            if (hasText(criteria.keyword)) {
                sql.append("""
                        AND (
                            m.move_no LIKE ?
                            OR m.place_no LIKE ?
                            OR p.delivref LIKE ?
                            OR d.store_no LIKE ?
                            OR s.storname LIKE ?
                            OR p.prodcode LIKE ?
                            OR pr.prodname LIKE ?
                            OR m.storeref LIKE ?
                            OR COALESCE(sa.saleref, '') LIKE ?
                        )
                        """);
                String pattern = "%" + criteria.keyword.trim() + "%";
                for (int i = 0; i < 9; i++) {
                    parameters.add(pattern);
                }
            }

            if (hasText(criteria.movementType)) {
                sql.append(" AND mt.movetype_label = ?");
                parameters.add(criteria.movementType.trim());
            }
            if (hasText(criteria.storeNo)) {
                sql.append(" AND d.store_no = ?");
                parameters.add(criteria.storeNo.trim());
            }
            if (hasText(criteria.productCode)) {
                sql.append(" AND p.prodcode = ?");
                parameters.add(criteria.productCode.trim());
            }

            String basis = criteria.dateBasis == null ? "event" : criteria.dateBasis;
            String dateColumn = "record".equals(basis) ? "m.recorddt" : "m.eventdt";
            if (criteria.dateFrom != null && criteria.dateTo != null) {
                sql.append(" AND ").append(dateColumn).append(" BETWEEN ? AND ?");
                parameters.add(Date.valueOf(criteria.dateFrom));
                parameters.add(Date.valueOf(criteria.dateTo));
            } else if (criteria.dateFrom != null) {
                sql.append(" AND ").append(dateColumn).append(" >= ?");
                parameters.add(Date.valueOf(criteria.dateFrom));
            } else if (criteria.dateTo != null) {
                sql.append(" AND ").append(dateColumn).append(" <= ?");
                parameters.add(Date.valueOf(criteria.dateTo));
            }
        }

        sql.append(" ORDER BY m.eventdt DESC, m.move_no DESC");

        List<Movement> results = new ArrayList<>();
        try (Connection connection = DBConnector.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            bind(statement, parameters);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    results.add(mapMovement(resultSet));
                }
            }
        }
        return results;
    }

    public Movement getMovement(String moveNo) throws SQLException {
        if (!hasText(moveNo)) {
            return null;
        }
        String sql = MOVEMENT_SELECT + " WHERE m.move_no = ?";
        try (Connection connection = DBConnector.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, moveNo.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapMovement(resultSet) : null;
            }
        }
    }

    public List<PlacementContext> searchPlacements(String keyword) throws SQLException {
        String sql = """
                SELECT
                    p.place_no,
                    p.delivref,
                    d.store_no,
                    s.storname,
                    p.prodcode,
                    pr.prodname,
                    u.unit_label AS unit,
                    d.placedt,
                    p.qty,
                    p.commrate,
                    p.qty - COALESCE(SUM(m.qty), 0) AS remaining_qty
                FROM placements p
                JOIN deliveries d ON d.delivref = p.delivref
                JOIN stores s ON s.store_no = d.store_no
                JOIN products pr ON pr.prodcode = p.prodcode
                JOIN count_unit u ON u.unit_code = pr.unit_code
                LEFT JOIN movements m ON m.place_no = p.place_no
                WHERE 1=1
                  AND (
                      p.place_no LIKE ?
                      OR p.delivref LIKE ?
                      OR d.store_no LIKE ?
                      OR s.storname LIKE ?
                      OR p.prodcode LIKE ?
                      OR pr.prodname LIKE ?
                  )
                GROUP BY p.place_no, p.delivref, d.store_no, s.storname,
                         p.prodcode, pr.prodname, u.unit_label, d.placedt,
                         p.qty, p.commrate
                ORDER BY d.placedt DESC, p.place_no ASC
                LIMIT 200
                """;

        List<PlacementContext> results = new ArrayList<>();
        String pattern = "%" + (keyword == null ? "" : keyword.trim()) + "%";
        try (Connection connection = DBConnector.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 1; i <= 6; i++) {
                statement.setString(i, pattern);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    results.add(mapPlacement(resultSet));
                }
            }
        }
        return results;
    }

    public PlacementContext getPlacement(String placeNo) throws SQLException {
        try (Connection connection = DBConnector.getConnection()) {
            return loadPlacement(connection, placeNo, null, false);
        }
    }

    public int countReceiptAllocations(String moveNo) throws SQLException {
        try (Connection connection = DBConnector.getConnection()) {
            return countAllocations(connection, moveNo);
        }
    }

    public void createMovement(Movement movement) throws SQLException {
        try (Connection connection = DBConnector.getConnection()) {
            connection.setAutoCommit(false);
            try {
                PlacementContext placement = loadPlacement(connection, movement.placeNo, null, true);
                validate(movement, placement);
                insertMovement(connection, movement);
                connection.commit();
            } catch (SQLException exception) {
                rollback(connection);
                throw exception;
            } catch (RuntimeException exception) {
                rollback(connection);
                throw exception;
            }
        }
    }

    public void updateMovement(Movement movement) throws SQLException {
        try (Connection connection = DBConnector.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Movement existing = loadMovement(connection, movement.moveNo, true);
                if (existing == null) {
                    throw new SQLException("Movement not found.");
                }
                if (countAllocations(connection, movement.moveNo) > 0) {
                    boolean settledFieldChanged = !sameText(existing.placeNo, movement.placeNo)
                            || !sameText(existing.movementType, movement.movementType)
                            || existing.quantity != movement.quantity
                            || !sameMoney(existing.salePrice, movement.salePrice);
                    if (settledFieldChanged) {
                        throw new SQLException(
                                "Cannot change placement, kind, quantity, or sale price of a movement with receipt allocations.");
                    }
                }

                PlacementContext placement = loadPlacement(connection, movement.placeNo, movement.moveNo, true);
                validate(movement, placement);
                updateMovementRow(connection, movement);
                connection.commit();
            } catch (SQLException exception) {
                rollback(connection);
                throw exception;
            } catch (RuntimeException exception) {
                rollback(connection);
                throw exception;
            }
        }
    }

    public void deleteMovement(String moveNo) throws SQLException {
        try (Connection connection = DBConnector.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Movement existing = loadMovement(connection, moveNo, true);
                if (existing == null) {
                    throw new SQLException("Movement not found.");
                }
                if (countAllocations(connection, moveNo) > 0) {
                    throw new SQLException("Cannot delete a movement with receipt allocations.");
                }
                deleteSubtypeRows(connection, moveNo.trim());
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM movements WHERE move_no = ?")) {
                    statement.setString(1, moveNo.trim());
                    if (statement.executeUpdate() == 0) {
                        throw new SQLException("Movement not found.");
                    }
                }
                connection.commit();
            } catch (SQLException exception) {
                rollback(connection);
                throw exception;
            } catch (RuntimeException exception) {
                rollback(connection);
                throw exception;
            }
        }
    }

    public static BigDecimal supplierDue(int quantity, BigDecimal salePrice, BigDecimal commissionRate) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive.");
        }
        if (salePrice == null || salePrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Sale price must be positive.");
        }
        if (commissionRate == null || commissionRate.compareTo(BigDecimal.ZERO) < 0
                || commissionRate.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Commission must be between 0 and 100.");
        }
        return BigDecimal.valueOf(quantity)
                .multiply(salePrice)
                .multiply(new BigDecimal("100").subtract(commissionRate))
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
    }

    public static void validate(Movement movement, PlacementContext placement) {
        if (movement == null) {
            throw new IllegalArgumentException("Movement details are required.");
        }
        if (!hasText(movement.moveNo)) {
            throw new IllegalArgumentException("Movement number is required.");
        }
        if (!hasText(movement.placeNo)) {
            throw new IllegalArgumentException("Placement number is required.");
        }
        if (!contains(MOVEMENT_TYPES, movement.movementType)) {
            throw new IllegalArgumentException("Kind must be Sale or Return.");
        }
        if (movement.eventDate == null || movement.recordDate == null) {
            throw new IllegalArgumentException("Event date and recorded date are required.");
        }
        if (movement.recordDate.isBefore(movement.eventDate)) {
            throw new IllegalArgumentException("Recorded date cannot precede event date.");
        }
        if (movement.quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive.");
        }
        if (!hasText(movement.storeReference)) {
            throw new IllegalArgumentException("Store source reference is required.");
        }
        if (placement == null) {
            throw new IllegalArgumentException("Placement not found.");
        }
        if (movement.eventDate.isBefore(placement.placedDate)) {
            throw new IllegalArgumentException("Event date cannot precede placement date.");
        }
        if (movement.quantity > placement.remainingQuantity) {
            throw new IllegalArgumentException("Quantity exceeds remaining placement stock.");
        }
        if (placement.commissionRate == null
                || placement.commissionRate.compareTo(BigDecimal.ZERO) < 0
                || placement.commissionRate.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Placement commission is invalid.");
        }

        if ("Sale".equals(movement.movementType)) {
            if (movement.salePrice == null || movement.salePrice.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Sale requires a positive final unit price.");
            }
            if (!hasText(movement.saleReference)) {
                throw new IllegalArgumentException("Sale reference is required.");
            }
            if (hasText(movement.returnReason) || hasText(movement.itemCondition)) {
                throw new IllegalArgumentException("Return fields must be blank for a Sale.");
            }
        } else {
            if (!contains(RETURN_REASONS, movement.returnReason)) {
                throw new IllegalArgumentException("Select a valid return reason.");
            }
            if (!contains(ITEM_CONDITIONS, movement.itemCondition)) {
                throw new IllegalArgumentException("Select a valid item condition.");
            }
            if (movement.salePrice != null || hasText(movement.saleReference)) {
                throw new IllegalArgumentException("Sale fields must be blank for a Return.");
            }
            if ("Other".equals(movement.returnReason) && !hasText(movement.remarks)) {
                throw new IllegalArgumentException("Remarks are required for an Other return reason.");
            }
        }
    }

    private static Movement loadMovement(Connection connection, String moveNo, boolean lock) throws SQLException {
        if (!hasText(moveNo)) {
            return null;
        }
        if (lock) {
            lockParentRow(connection, moveNo.trim());
        }
        String sql = MOVEMENT_SELECT + " WHERE m.move_no = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, moveNo.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapMovement(resultSet) : null;
            }
        }
    }

    private static void lockParentRow(Connection connection, String moveNo) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM movements WHERE move_no = ? FOR UPDATE")) {
            statement.setString(1, moveNo);
            statement.executeQuery();
        }
    }

    private static PlacementContext loadPlacement(Connection connection, String placeNo,
                                                   String excludedMoveNo, boolean lock) throws SQLException {
        if (!hasText(placeNo)) {
            throw new SQLException("Placement number is required.");
        }
        String sql = """
                SELECT p.place_no, p.delivref, d.store_no, s.storname,
                       p.prodcode, pr.prodname, u.unit_label AS unit,
                       d.placedt, p.qty, p.commrate
                FROM placements p
                JOIN deliveries d ON d.delivref = p.delivref
                JOIN stores s ON s.store_no = d.store_no
                JOIN products pr ON pr.prodcode = p.prodcode
                JOIN count_unit u ON u.unit_code = pr.unit_code
                WHERE p.place_no = ?
                """ + (lock ? "FOR UPDATE" : "");

        PlacementContext placement;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, placeNo.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SQLException("Placement not found.");
                }
                placement = mapPlacement(resultSet);
            }
        }

        String usedSql = "SELECT COALESCE(SUM(qty), 0) FROM movements WHERE place_no = ?";
        if (hasText(excludedMoveNo)) {
            usedSql += " AND move_no <> ?";
        }
        long used;
        try (PreparedStatement statement = connection.prepareStatement(usedSql)) {
            statement.setString(1, placeNo.trim());
            if (hasText(excludedMoveNo)) {
                statement.setString(2, excludedMoveNo.trim());
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                used = resultSet.next() ? resultSet.getLong(1) : 0;
            }
        }
        placement.remainingQuantity = Math.toIntExact(placement.placedQuantity - used);
        return placement;
    }

    private static void insertMovement(Connection connection, Movement movement) throws SQLException {
        String movementTypeCode = lookupCode(connection, "movement_type",
                "movetype_code", "movetype_label", movement.movementType);

        try (PreparedStatement statement = connection.prepareStatement(INSERT_MOVEMENT)) {
            statement.setString(1, movement.moveNo.trim());
            statement.setString(2, movement.placeNo.trim());
            statement.setString(3, movementTypeCode);
            statement.setDate(4, Date.valueOf(movement.eventDate));
            statement.setDate(5, Date.valueOf(movement.recordDate));
            statement.setInt(6, movement.quantity);
            statement.setString(7, movement.storeReference == null ? null : movement.storeReference.trim());
            statement.setString(8, movement.remarks == null ? null : movement.remarks.trim());
            statement.executeUpdate();
        }

        insertSubtypeRow(connection, movement);
    }

    private static void updateMovementRow(Connection connection, Movement movement) throws SQLException {
        String movementTypeCode = lookupCode(connection, "movement_type",
                "movetype_code", "movetype_label", movement.movementType);

        try (PreparedStatement statement = connection.prepareStatement(UPDATE_MOVEMENT)) {
            statement.setString(1, movement.placeNo.trim());
            statement.setString(2, movementTypeCode);
            statement.setDate(3, Date.valueOf(movement.eventDate));
            statement.setDate(4, Date.valueOf(movement.recordDate));
            statement.setInt(5, movement.quantity);
            statement.setString(6, movement.storeReference == null ? null : movement.storeReference.trim());
            statement.setString(7, movement.remarks == null ? null : movement.remarks.trim());
            statement.setString(8, movement.moveNo.trim());
            if (statement.executeUpdate() == 0) {
                throw new SQLException("Movement not found.");
            }
        }

        insertSubtypeRow(connection, movement);
    }

    private static void insertSubtypeRow(Connection connection, Movement movement) throws SQLException {
        if ("Sale".equals(movement.movementType)) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM stock_returns WHERE move_no = ?")) {
                statement.setString(1, movement.moveNo.trim());
                statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement(INSERT_SALE)) {
                statement.setString(1, movement.moveNo.trim());
                statement.setBigDecimal(2, movement.salePrice);
                statement.setString(3, movement.saleReference == null ? null : movement.saleReference.trim());
                statement.executeUpdate();
            }
            return;
        }

        String reasonCode = lookupCode(connection, "return_reason",
                "reason_code", "reason_label", movement.returnReason);
        String conditionCode = lookupCode(connection, "item_condition",
                "cond_code", "cond_label", movement.itemCondition);

        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE FROM sales WHERE move_no = ?")) {
            statement.setString(1, movement.moveNo.trim());
            statement.executeUpdate();
        }
        try (PreparedStatement statement = connection.prepareStatement(INSERT_RETURN)) {
            statement.setString(1, movement.moveNo.trim());
            statement.setString(2, reasonCode);
            statement.setString(3, conditionCode);
            statement.executeUpdate();
        }
    }

    private static void deleteSubtypeRows(Connection connection, String moveNo) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE FROM sales WHERE move_no = ?")) {
            statement.setString(1, moveNo);
            statement.executeUpdate();
        }
        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE FROM stock_returns WHERE move_no = ?")) {
            statement.setString(1, moveNo);
            statement.executeUpdate();
        }
    }

    private static int countAllocations(Connection connection, String moveNo) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM receipt_allocs WHERE move_no = ?")) {
            statement.setString(1, moveNo == null ? "" : moveNo.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        }
    }

    private static String lookupCode(Connection connection, String table,
                                     String codeColumn, String labelColumn,
                                     String label) throws SQLException {
        if (!hasText(label)) {
            throw new SQLException("Invalid " + labelColumn + ".");
        }
        String sql = "SELECT " + codeColumn + " FROM " + table
                + " WHERE " + labelColumn + " = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, label.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getString(1);
                }
            }
        }
        throw new SQLException("Invalid " + labelColumn + ".");
    }

    private static void bind(PreparedStatement statement, List<Object> parameters) throws SQLException {
        for (int i = 0; i < parameters.size(); i++) {
            statement.setObject(i + 1, parameters.get(i));
        }
    }

    private static Movement mapMovement(ResultSet resultSet) throws SQLException {
        Movement movement = new Movement();
        movement.moveNo = resultSet.getString("move_no");
        movement.placeNo = resultSet.getString("place_no");
        movement.deliveryRef = resultSet.getString("delivref");
        movement.storeNo = resultSet.getString("store_no");
        movement.storeName = resultSet.getString("storname");
        movement.productCode = resultSet.getString("prodcode");
        movement.productName = resultSet.getString("prodname");
        movement.unit = resultSet.getString("unit");
        movement.movementType = resultSet.getString("movement_label");
        Date eventDate = resultSet.getDate("eventdt");
        Date recordDate = resultSet.getDate("recorddt");
        movement.eventDate = eventDate == null ? null : eventDate.toLocalDate();
        movement.recordDate = recordDate == null ? null : recordDate.toLocalDate();
        movement.quantity = resultSet.getInt("qty");
        movement.storeReference = resultSet.getString("storeref");
        movement.salePrice = resultSet.getBigDecimal("saleprc");
        movement.saleReference = resultSet.getString("saleref");
        movement.returnReason = resultSet.getString("reason_label");
        movement.itemCondition = resultSet.getString("cond_label");
        movement.remarks = resultSet.getString("remarks");
        movement.commissionRate = resultSet.getBigDecimal("commrate");
        return movement;
    }

    private static PlacementContext mapPlacement(ResultSet resultSet) throws SQLException {
        PlacementContext placement = new PlacementContext();
        placement.placeNo = resultSet.getString("place_no");
        placement.deliveryRef = resultSet.getString("delivref");
        placement.storeNo = resultSet.getString("store_no");
        placement.storeName = resultSet.getString("storname");
        placement.productCode = resultSet.getString("prodcode");
        placement.productName = resultSet.getString("prodname");
        placement.unit = resultSet.getString("unit");
        Date placedDate = resultSet.getDate("placedt");
        placement.placedDate = placedDate == null ? null : placedDate.toLocalDate();
        placement.placedQuantity = resultSet.getInt("qty");
        placement.remainingQuantity = resultSet.getInt("remaining_qty");
        placement.commissionRate = resultSet.getBigDecimal("commrate");
        return placement;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static boolean contains(String[] values, String value) {
        if (value == null) {
            return false;
        }
        for (String candidate : values) {
            if (candidate.equals(value)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sameText(String left, String right) {
        return (left == null ? "" : left.trim()).equals(right == null ? "" : right.trim());
    }

    private static boolean sameMoney(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return left == right;
        }
        return left.compareTo(right) == 0;
    }

    private static void rollback(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
        }
    }

    public static class Movement {
        public String moveNo;
        public String placeNo;
        public String deliveryRef;
        public String storeNo;
        public String storeName;
        public String productCode;
        public String productName;
        public String unit;
        public String movementType;
        public LocalDate eventDate;
        public LocalDate recordDate;
        public int quantity;
        public String storeReference;
        public BigDecimal salePrice;
        public String saleReference;
        public String returnReason;
        public String itemCondition;
        public String remarks;
        public BigDecimal commissionRate;
    }

    public static class PlacementContext {
        public String placeNo;
        public String deliveryRef;
        public String storeNo;
        public String storeName;
        public String productCode;
        public String productName;
        public String unit;
        public LocalDate placedDate;
        public int placedQuantity;
        public int remainingQuantity;
        public BigDecimal commissionRate;
    }

    public static class MovementSearch {
        public String keyword;
        public String movementType;
        public String dateBasis = "event";
        public LocalDate dateFrom;
        public LocalDate dateTo;
        public String storeNo;
        public String productCode;
    }
}
