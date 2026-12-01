
package model;

import util.DBConnector;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MovementModel {

    public static class PlacementOption {
        public String placeNo;
        public String storeName;
        public String productName;
        public String unit;
        public int originalQuantity;
        public int remainingQuantity;

        public PlacementOption(String placeNo, String storeName,
                               String productName, String unit,
                               int originalQuantity, int remainingQuantity) {
            this.placeNo = placeNo;
            this.storeName = storeName;
            this.productName = productName;
            this.unit = unit;
            this.originalQuantity = originalQuantity;
            this.remainingQuantity = remainingQuantity;
        }

        @Override
        public String toString() {
            return placeNo + " | " + storeName + " | "
                    + productName + " | Remaining: "
                    + remainingQuantity + " " + unit;
        }
    }

    public boolean hasRemittanceAllocations(String moveNo) throws SQLException {
        String sql = """
            
                SELECT COUNT(*)
            FROM remittances
            WHERE move_no = ?
            """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, moveNo);

            try (ResultSet rs = stmt.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }


    public static class MovementRow {
        public String moveNo;
        public String placeNo;
        public String storeName;
        public String productName;
        public String movementType;
        public String eventDate;
        public String recordDate;
        public int quantity;
        public String unit;
        public String storeRef;
        public double salePrice;
        public String saleRef;
        public String returnReason;
        public String itemCondition;
        public String remarks;

        public MovementRow(String moveNo, String placeNo,
                           String storeName, String productName,
                           String movementType, String eventDate,
                           String recordDate, int quantity,
                           String unit, String storeRef,
                           double salePrice, String saleRef,
                           String returnReason, String itemCondition,
                           String remarks) {
            this.moveNo = moveNo;
            this.placeNo = placeNo;
            this.storeName = storeName;
            this.productName = productName;
            this.movementType = movementType;
            this.eventDate = eventDate;
            this.recordDate = recordDate;
            this.quantity = quantity;
            this.unit = unit;
            this.storeRef = storeRef;
            this.salePrice = salePrice;
            this.saleRef = saleRef;
            this.returnReason = returnReason;
            this.itemCondition = itemCondition;
            this.remarks = remarks;
        }
    }




    public List<PlacementOption> getAvailablePlacements() throws SQLException {

        List<PlacementOption> placements = new ArrayList<>();

        String sql = """
        SELECT p.place_no,
               s.storname,
               pr.prodname,
               pr.unit,
               p.qty,
               p.qty - COALESCE(m.total_moved, 0) AS remaining_qty
        FROM placements p
        JOIN stores s ON p.store_no = s.store_no
        JOIN products pr ON p.prodcode = pr.prodcode
        LEFT JOIN (
            SELECT place_no, SUM(qty) AS total_moved
            FROM movements
            GROUP BY place_no
        ) m ON p.place_no = m.place_no
        ORDER BY p.placedt DESC, p.place_no ASC
        """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                placements.add(new PlacementOption(
                        rs.getString("place_no"),
                        rs.getString("storname"),
                        rs.getString("prodname"),
                        rs.getString("unit"),
                        rs.getInt("qty"),
                        rs.getInt("remaining_qty")
                ));
            }
        }

        return placements;
    }




    public List<MovementRow> getAllMovements() throws SQLException {

        List<MovementRow> movements = new ArrayList<>();

        String sql = """
        SELECT m.move_no,
               m.place_no,
               s.storname,
               pr.prodname,
               m.movetype,
               m.eventdt,
               m.recorddt,
               m.qty,
               pr.unit,
               m.storeref,
               m.saleprc,
               m.saleref,
               m.retwhy,
               m.itemcond,
               m.remarks
        FROM movements m
        JOIN placements p ON m.place_no = p.place_no
        JOIN stores s ON p.store_no = s.store_no
        JOIN products pr ON p.prodcode = pr.prodcode
        ORDER BY m.eventdt DESC, m.move_no ASC
        """;

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                movements.add(new MovementRow(
                        rs.getString("move_no"),
                        rs.getString("place_no"),
                        rs.getString("storname"),
                        rs.getString("prodname"),
                        rs.getString("movetype"),
                        rs.getString("eventdt"),
                        rs.getString("recorddt"),
                        rs.getInt("qty"),
                        rs.getString("unit"),
                        rs.getString("storeref"),
                        rs.getDouble("saleprc"),
                        rs.getString("saleref"),
                        rs.getString("retwhy"),
                        rs.getString("itemcond"),
                        rs.getString("remarks")
                ));
            }
        }

        return movements;
    }



    public List<MovementRow> searchMovements(
            String keyword,
            String dateBasis,
            String startDate,
            String endDate
    ) throws SQLException {

        List<MovementRow> movements = new ArrayList<>();

        java.sql.Date start = null;
        java.sql.Date end = null;

        try {
            if (startDate != null && !startDate.isBlank()) {
                start = java.sql.Date.valueOf(startDate.trim());
            }

            if (endDate != null && !endDate.isBlank()) {
                end = java.sql.Date.valueOf(endDate.trim());
            }
        } catch (IllegalArgumentException e) {
            throw new SQLException("Dates must use YYYY-MM-DD format.");
        }

        if (start != null && end != null && start.after(end)) {
            throw new SQLException("Start date cannot be later than end date.");
        }

        String dateColumn;

        if ("Event Date".equals(dateBasis)) {
            dateColumn = "m.eventdt";
        } else if ("Recording Date".equals(dateBasis)) {
            dateColumn =
                "m.recorddt";
        } else {
            throw new SQLException(
                "Invalid date search basis.");
        }
                String sql = """
            SELECT m.move_no
                , m.place_no,
                   s.storname, pr.prodname,
                   m.
                movetype, m.
                eventdt, m.recorddt,
                   m.qty,
                pr.unit, m.storeref,
                   m.
                saleprc, m.saleref,
                   m.
                retwhy, m.
                itemcond,
                m.remarks
                            FROM movements
                  JOIN placements p ON m.place_no = p
                .place_no
                            JOIN stores s ON p.store_no
                = s.store_n
                 JOIN products pr ON p.prodcode = pr.
                            prodcode
          
                             ? = ''
                OR
                m.move_no LIKE ?
                OR m.
                place_no LIKE ?
                OR s.storname LIKE ?
                OR pr.prodname LIKE ?
                OR m.storeref LIKE ?
                OR m.saleref LIKE ?
                OR m.movetype LIKE ?
            )
            AND (? IS NULL OR %s >= ?)
            AND (? IS NULL OR %s <= ?)
            ORDER BY m.eventdt DESC, m.move_no ASC
            """.formatted(dateColumn, dateColumn);

        String search = keyword == null ? "" : keyword.trim();
        String pattern = "%" + search + "%";

        try (Connection conn = DBConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, search);

            for (int i = 2; i <= 8; i++) {
                stmt.setString(i, pattern);
            }

            stmt.setDate(9, start);
            stmt.setDate(10, start);
            stmt.setDate(11, end);
            stmt.setDate(12, end);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    movements.add(new MovementRow(
                            rs.getString("move_no"),
                            rs.getString("place_no"),
                            rs.getString("storname"),
                            rs.getString("prodname"),
                            rs.getString("movetype"),
                            rs.getString("eventdt"),
                            rs.getString("recorddt"),
                            rs.getInt("qty"),
                            rs.getString("unit"),
                            rs.getString("storeref"),
                            rs.getDouble("saleprc"),
                            rs.getString("saleref"),
                            rs.getString("retwhy"),
                            rs.getString("itemcond"),
                            rs.getString("remarks")
                    ));
                }
            }
        }

        return movements;
    }

    public void addMovement(
            String moveNo,
            String placeNo,
            String movementType,
            String eventDate,
            String recordDate,
            String quantity,
            String storeRef,
            String salePrice,
            String saleRef,
            String returnReason,
            String itemCondition,
            String remarks
    ) throws SQLException {

        if (moveNo.isBlank() || placeNo.isBlank() ||
                storeRef.isBlank() || quantity.isBlank()) {
            throw new SQLException("Movement reference, placement, store reference, and quantity are required.");
        }

        int qty;
        java.sql.Date event;
        java.sql.Date recorded;
        java.math.BigDecimal price = null;

        try {
            qty = Integer.parseInt(quantity.trim());
            event = java.sql.Date.valueOf(eventDate.trim());
            recorded = java.sql.Date.valueOf(recordDate.trim());

            if ("Sale".equals(movementType)) {
                price = new java.math.BigDecimal(salePrice.trim());
            }

        } catch (Exception e) {
            throw new SQLException("Please enter valid numbers and dates in YYYY-MM-DD format.");
        }

        if (qty <= 0) {
            throw new SQLException("Quantity must be greater than zero.");
        }

        if (recorded.before(event)) {
            throw new SQLException("Recording date cannot be earlier than the event date.");
        }

        if (!"Sale".equals(movementType) && !"Return".equals(movementType)) {
            throw new SQLException("Invalid movement type.");
        }

        if ("Sale".equals(movementType)) {
            if (price == null || price.compareTo(java.math.BigDecimal.ZERO) <= 0
                    || saleRef == null || saleRef.isBlank()) {
                throw new SQLException("A sale requires a positive sale price and a sale reference.");
            }
        } else {
            if (returnReason == null ||
                    !List.of("Unsold", "Damaged", "StoreClosure", "Other").contains(returnReason)) {
                throw new SQLException("Select a valid return reason.");
            }

            if (itemCondition == null ||
                    !List.of("Saleable", "Damaged", "ForReview").contains(itemCondition)) {
                throw new SQLException("Select a valid item condition.");
            }

            if ("Other".equals(
                        returnReason) &&
                    (remarks == null ||
                        remarks.isBlank())) {
                throw new
                        SQLException("Please explain the return when the reason is Other.");
            }
        }

        try (Connection conn = DBConnector.getConnection()) {
            conn.setAutoCommit(false);

            try {
                String placementSql = """
                SELECT qty, placedt
                FROM placements
                WHERE place_no = ?
                FOR UPDATE
                """;

                int originalQty;
                java.sql.Date placementDate;

                try (PreparedStatement stmt = conn.prepareStatement(placementSql)) {
                    stmt.setString(1, placeNo);

                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Placement not found.")
                        ;
                        }
                        originalQty = rs.getInt("qty");
                        placementDate = rs.getDate("placedt");
                    }
                }

                if (event.before(placementDate)) {
                    throw new SQLException("Movement date cannot be earlier than the placement date.");
                }

                String stockSql = """
                SELECT COALESCE(SUM(qty), 0)
                FROM movements
                WHERE place_no = ?
                """;

                int alreadyMoved;

                try (PreparedStatement stmt = conn.prepareStatement(stockSql)) {
                    stmt.setString(1, placeNo);

                    try (ResultSet rs = stmt.executeQuery()) {
                        rs.next();
                        alreadyMoved = rs
                        .getInt(1);
                    }
                }

                int remaining = originalQty - alreadyMoved;

                if (qty > remaining) {
                    throw new SQLException(
                            "Insufficient remaining stock. Available quantity: " + remaining
                    );
                }

                String historicalStockSql = """
        SELECT COALESCE(SUM(qty), 0)
        FROM movements
        WHERE place_no = ?
          AND eventdt <= ?
        """;

                int movedByEventDate;

                try (PreparedStatement stmt = conn.prepareStatement(historicalStockSql)) {
                    stmt.setString(1, placeNo);
                    stmt.setDate(2, event);

                    try (ResultSet rs = stmt.executeQuery()) {
                        rs.next();
                        movedByEventDate = rs
                        .getInt(1);
                    }
                }
                        if (movedByEventDate + qty >
                        originalQty) {
                    throw new SQLException(
                        "Insufficient stock on this event date. Available quantity: "
                                    + (originalQty - movedByEventDate)
                    );
                }

                String duplicateSql = """
        SELECT COUNT(*)
        FROM movements m
        JOIN placements p ON m.place_no = p.place_no
        WHERE p.store_no = ?
          AND m.place_no = ?
          AND m.eventdt = ?
          AND m.storeref = ?
        """;

                try (PreparedStatement stmt = conn.prepareStatement(duplicateSql)) {
                    try (PreparedStatement storeStmt = conn.prepareStatement(
                            "SELECT store_no FROM placements WHERE place_no = ?")) {
                        storeStmt.setString(1, placeNo);

                        try (ResultSet rs = storeStmt.executeQuery()) {
                            rs.next();
                            stmt.setString(1, rs.getString("store_no"));
                        }
                    }

                    stmt.setString(2, placeNo);
                    stmt.setDate(3, event);
                    stmt.setString(4, storeRef.trim());

                    try (ResultSet rs = stmt.executeQuery()) {
                        rs.next();

                        if (rs.getInt(1) >
                        0) {
                            throw new SQLException(
                                    "This store reference already placement and event date."

                            );
                        }
                    }
                }

                String insertSql = """
                INSERT INTO movements
                (move_no, place_no, movetype, eventdt, recorddt,
                 qty, storeref, saleprc, saleref, retwhy,
                 itemcond, remarks)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

                try (PreparedStatement stmt = conn.prepareStatement(insertSql)) {
                    stmt.setString(1, moveNo.trim());
                    stmt.setString(2, placeNo);
                    stmt.setString(3, movementType);
                    stmt.setDate(4, event);
                    stmt.setDate(5, recorded);
                    stmt.setInt(6, qty);
                    stmt.setString(7, storeRef.trim());

                    if ("Sale".equals(movementType)) {
                        stmt.setBigDecimal(8, price);
                        stmt.setString(9, saleRef.trim());
                        stmt.setNull(10, Types.VARCHAR);
                        stmt.setNull(11, Types.VARCHAR);
                    } else {
                        stmt.setNull(8, Types.DECIMAL);
                        stmt.setNull(9, Types.VARCHAR);
                        stmt.setString(10, returnReason);
                        stmt.setString(11, itemCondition);
                    }

                    stmt.setString(12, remarks);
                    stmt.executeUpdate();
                }

                conn.commit();

            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }


    public void updateMovement(
            String moveNo,
            String placeNo,
            String movementType,
            String eventDate,
            String recordDate,
            String quantity,
            String storeRef,
            String salePrice,
            String saleRef,
            String returnReason,
            String itemCondition,
            String remarks
    ) throws SQLException {

        if (moveNo == null || moveNo.isBlank()) {
            throw new SQLException("Select a movement to update.");
        }

        if (placeNo == null || placeNo.isBlank()
                || storeRef == null || storeRef.isBlank()
                || quantity == null || quantity.isBlank()) {
            throw new SQLException(
                    "Placement, store reference, and quantity are required."
            );
        }

        int qty;
        java.sql.Date event;
        java.sql.Date recorded;
        java.math.BigDecimal price = null;

        try {
            qty = Integer.parseInt(quantity.trim());
            event = java.sql.Date.valueOf(eventDate.trim());
            recorded = java.sql.Date.valueOf(recordDate.trim());

            if ("Sale".equals(movementType)) {
                price = new java.math.BigDecimal(salePrice.trim());
            }
        } catch (Exception e) {
            throw new SQLException(
                    "Please enter valid numbers and dates in YYYY-MM-DD format."
            );
        }

        if (qty <= 0) {
            throw new SQLException("Quantity must be greater than zero.");
        }

        if (recorded.before(event)) {
            throw new SQLException(
                    "Recording date cannot be earlier than the event date."
            );
        }

        if (!"Sale".equals(movementType)
                && !"Return".equals(movementType)) {
            throw new SQLException("Invalid movement type.");
        }

        if ("Sale".equals(movementType)) {
            if (price.compareTo(java.math.BigDecimal.ZERO) <= 0
                    || saleRef == null || saleRef.isBlank()) {
                throw new SQLException(
                        "A sale requires a positive sale price and a sale reference."
                );
            }
        } else {
            if (returnReason == null ||
                    !List.of("Unsold", "Damaged", "StoreClosure", "Other")
                            .contains(returnReason)) {
                throw new SQLException("Select a valid return reason.");
            }

            if (itemCondition == null ||
                    !List.of("Saleable", "Damaged", "ForReview")
                            .contains(itemCondition)) {
                throw new SQLException("Select a valid item condition.");
            }

            if ("Other".equals(returnReason)
                    && (remarks == null || remarks.isBlank())) {
                throw new SQLException(
                        "Please explain the return when the reason is Other."
                );
            }
        }

        try (Connection conn = DBConnector.getConnection()) {
            conn.setAutoCommit(false);

            try {
                // Lock the existing movement.
                String movementLockSql = """
                    SELECT move_no
                    FROM movements
                    WHERE move_no = ?
                    FOR UPDATE
                    """;

                try (PreparedStatement stmt =
                             conn.prepareStatement(movementLockSql)) {
                    stmt.setString(1, moveNo.trim());

                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Movement not found.");
                        }
                    }
                }

                // Protect movements with existing remittance allocations.
                String allocationSql = """
                    SELECT COUNT(*)
                    FROM remittances
                    WHERE move_no = ?
                    """;

                try (PreparedStatement stmt =
                             conn.prepareStatement(allocationSql)) {
                    stmt.setString(1, moveNo.trim());

                    try (ResultSet rs = stmt.executeQuery()) {
                        rs.next();

                        if (rs.getInt(1) > 0) {
                            throw new SQLException(
                                    "This movement has remittance allocations "
                                            + "and cannot be edited."
                            );
                        }
                    }
                }

                // Lock the selected placement.
                String placementSql = """
                    SELECT qty, placedt, store_no
                    FROM placements
                    WHERE place_no = ?
                    FOR UPDATE
                    """;

                int originalQty;
                java.sql.Date placementDate;
                String storeNo;

                try (PreparedStatement stmt =
                             conn.prepareStatement(placementSql)) {
                    stmt.setString(1, placeNo);

                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Placement not found.");
                        }

                        originalQty = rs.getInt("qty");
                        placementDate = rs.getDate("placedt");
                        storeNo = rs.getString("store_no");
                    }
                }

                if (event.before(placementDate)) {
                    throw new SQLException(
                            "Movement date cannot be earlier than the placement date."
                    );
                }

                // Check duplicate store reference, excluding this movement.
                String duplicateSql = """
                    SELECT COUNT(*)
                    FROM movements m
                    JOIN placements p ON m.place_no = p.place_no
                    WHERE p.store_no = ?
                      AND m.place_no = ?
                      AND m.eventdt = ?
                      AND m.storeref = ?
                      AND m.move_no <> ?
                    """;

                try (PreparedStatement stmt =
                             conn.prepareStatement(duplicateSql)) {
                    stmt.setString(1, storeNo);
                    stmt.setString(2, placeNo);
                    stmt.setDate(3, event);
                    stmt.setString(4, storeRef.trim());
                    stmt.setString(5, moveNo.trim());

                    try (ResultSet rs = stmt.executeQuery()) {
                        rs.next();

                        if (rs.getInt(1) > 0) {
                            throw new SQLException(
                                    "This store reference already exists "
                                            + "for this placement and event date."
                            );
                        }
                    }
                }

                // Revalidate the complete chronological stock history.
                String historySql = """
                    SELECT eventdt, SUM(qty) AS moved_qty
                    FROM movements
                    WHERE place_no = ?
                      AND move_no <> ?
                    GROUP BY eventdt
                    ORDER BY eventdt ASC
                    """;

                int cumulativeMoved = 0;
                boolean candidateAdded = false;

                try (PreparedStatement stmt =
                             conn.prepareStatement(historySql)) {
                    stmt.setString(1, placeNo);
                    stmt.setString(2, moveNo.trim());

                    try (ResultSet rs = stmt.executeQuery()) {
                        while (rs.next()) {
                            java.sql.Date existingDate =
                                    rs.getDate("eventdt");

                            if (!candidateAdded
                                    && !event.after(existingDate)) {
                                cumulativeMoved += qty;
                                candidateAdded = true;

                                if (cumulativeMoved > originalQty) {
                                    throw new SQLException(
                                            "Insufficient stock on "
                                                    + event
                                                    + ". Available quantity: "
                                                    + (originalQty - cumulativeMoved + qty)
                                    );
                                }
                            }

                            cumulativeMoved += rs.getInt("moved_qty");

                            if (cumulativeMoved > originalQty) {
                                throw new SQLException(
                                        "This update would cause insufficient "
                                                + "stock on "
                                                + existingDate + "."
                                );
                            }
                        }
                    }
                }

                if (!candidateAdded) {
                    cumulativeMoved += qty;
                }

                if (cumulativeMoved > originalQty) {
                    throw new SQLException(
                            "Insufficient remaining stock. Available quantity: "
                                    + (originalQty - cumulativeMoved + qty)
                    );
                }

                // Update the movement.
                String updateSql = """
                    UPDATE movements
                    SET place_no = ?,
                        movetype = ?,
                        eventdt = ?,
                        recorddt = ?,
                        qty = ?,
                        storeref = ?,
                        saleprc = ?,
                        saleref = ?,
                        retwhy = ?,
                        itemcond = ?,
                        remarks = ?
                    WHERE move_no = ?
                    """;

                try (PreparedStatement stmt =
                             conn.prepareStatement(updateSql)) {

                    stmt.setString(1, placeNo);
                    stmt.setString(2, movementType);
                    stmt.setDate(3, event);
                    stmt.setDate(4, recorded);
                    stmt.setInt(5, qty);
                    stmt.setString(6, storeRef.trim());

                    if ("Sale".equals(movementType)) {
                        stmt.setBigDecimal(7, price);
                        stmt.setString(8, saleRef.trim());
                        stmt.setNull(9, Types.VARCHAR);
                        stmt.setNull(10, Types.VARCHAR);
                    } else {
                        stmt.setNull(7, Types.DECIMAL);
                        stmt.setNull(8, Types.VARCHAR);
                        stmt.setString(9, returnReason);
                        stmt.setString(10, itemCondition);
                    }

                    stmt.setString(11, remarks);
                    stmt.setString(12, moveNo.trim());

                    stmt.executeUpdate();
                }

                conn.commit();

            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }


    public void deleteMovement(String moveNo) throws SQLException {

        if (moveNo == null || moveNo.isBlank()) {
            throw new SQLException("Select a movement to delete.");
        }

        try (Connection conn = DBConnector.getConnection()) {
            conn.setAutoCommit(false);

            try {
                // Lock and verify the movement.
                String checkSql = """
                    SELECT move_no
                    FROM movements
                    WHERE move_no = ?
                    FOR UPDATE
                    """;

                try (PreparedStatement stmt =
                             conn.prepareStatement(checkSql)) {
                    stmt.setString(1, moveNo.trim());

                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Movement not found.");
                        }
                    }
                }

                // Prevent deletion if money has already been allocated.
                String allocationSql = """
                    SELECT COUNT(*)
                    FROM remittances
                    WHERE move_no = ?
                    """;

                try (PreparedStatement stmt =
                             conn.prepareStatement(allocationSql)) {
                    stmt.setString(1, moveNo.trim());

                    try (ResultSet rs = stmt.executeQuery()) {
                        rs.next();

                        if (rs.getInt(1) > 0) {
                            throw new SQLException(
                                    "This movement has remittance allocations "
                                            + "and cannot be deleted."
                            );
                        }
                    }
                }

                // Delete the movement.
                String deleteSql = """
                    DELETE FROM movements
                    WHERE move_no = ?
                    """;

                try (PreparedStatement stmt =
                             conn.prepareStatement(deleteSql)) {
                    stmt.setString(1, moveNo.trim());
                    stmt.executeUpdate();
                }

                conn.commit();

            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }
}