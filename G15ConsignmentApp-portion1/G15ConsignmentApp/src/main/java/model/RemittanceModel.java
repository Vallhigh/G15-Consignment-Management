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

public class RemittanceModel {
    public static final String[] PAYMENT_MODES = {"Cash", "BankTransfer", "Check"};

    private static final String ALLOCATION_SELECT = """
            SELECT
                r.rcpt_no,
                ra.alloc_no,
                ra.move_no,
                r.recvdate,
                ra.amount,
                pm.paymode_label AS paymode,
                r.payref,
                ra.remarks,
                s.store_no,
                s.storname,
                pr.prodcode,
                pr.prodname,
                sa.saleprc,
                m.qty,
                p.commrate
            FROM receipt_allocs ra
            JOIN receipts r ON r.rcpt_no = ra.rcpt_no
            JOIN pay_method pm ON pm.paymode_code = r.paymode_code
            JOIN sales sa ON sa.move_no = ra.move_no
            JOIN movements m ON m.move_no = ra.move_no
            JOIN placements p ON p.place_no = m.place_no
            JOIN stores s ON s.store_no = r.store_no
            JOIN products pr ON pr.prodcode = p.prodcode
            """;

    public List<ReceiptSummary> searchReceipts(String keyword, String storeNo, String moveNo,
                                                String payMode, LocalDate from, LocalDate to) throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT
                    r.rcpt_no,
                    r.recvdate,
                    s.store_no,
                    s.storname,
                    pm.paymode_label AS paymode,
                    r.payref,
                    COUNT(ra.alloc_no) AS allocation_count,
                    COALESCE(SUM(ra.amount), 0) AS total_amount
                FROM receipts r
                JOIN pay_method pm ON pm.paymode_code = r.paymode_code
                JOIN stores s ON s.store_no = r.store_no
                LEFT JOIN receipt_allocs ra ON ra.rcpt_no = r.rcpt_no
                WHERE r.rcpt_no IN (
                    SELECT fr.rcpt_no
                    FROM receipts fr
                    JOIN pay_method fpm ON fpm.paymode_code = fr.paymode_code
                    JOIN stores fs ON fs.store_no = fr.store_no
                    LEFT JOIN receipt_allocs fra ON fra.rcpt_no = fr.rcpt_no
                    WHERE 1=1
                """);

        List<Object> params = new ArrayList<>();
        if (hasText(keyword)) {
            sql.append("""
                    AND (
                        fr.rcpt_no LIKE ?
                        OR fr.payref LIKE ?
                        OR fs.storname LIKE ?
                        OR fs.store_no LIKE ?
                        OR fra.move_no LIKE ?
                    )
                    """);
            String ptn = "%" + keyword.trim() + "%";
            for (int i = 0; i < 5; i++) {
                params.add(ptn);
            }
        }
        if (hasText(storeNo)) {
            sql.append(" AND fs.store_no = ?");
            params.add(storeNo.trim());
        }
        if (hasText(moveNo)) {
            sql.append(" AND fra.move_no = ?");
            params.add(moveNo.trim());
        }
        if (hasText(payMode)) {
            sql.append(" AND fpm.paymode_label = ?");
            params.add(payMode.trim());
        }
        if (from != null) {
            sql.append(" AND fr.recvdate >= ?");
            params.add(Date.valueOf(from));
        }
        if (to != null) {
            sql.append(" AND fr.recvdate <= ?");
            params.add(Date.valueOf(to));
        }
        sql.append("""
                )
                GROUP BY r.rcpt_no, r.recvdate, s.store_no, s.storname,
                         pm.paymode_label, r.payref
                ORDER BY r.recvdate DESC, r.rcpt_no DESC
                """);

        List<ReceiptSummary> list = new ArrayList<>();
        try (Connection c = DBConnector.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ReceiptSummary s = new ReceiptSummary();
                    s.receiptNo = rs.getString("rcpt_no");
                    Date d = rs.getDate("recvdate");
                    s.receiveDate = d == null ? null : d.toLocalDate();
                    s.storeNo = rs.getString("store_no");
                    s.storeName = rs.getString("storname");
                    s.paymentMode = rs.getString("paymode");
                    s.paymentRef = rs.getString("payref");
                    s.allocationCount = rs.getInt("allocation_count");
                    s.totalAmount = rs.getBigDecimal("total_amount");
                    list.add(s);
                }
            }
        }
        return list;
    }

    public List<Allocation> getAllocations(String receiptNo) throws SQLException {
        String sql = ALLOCATION_SELECT + " WHERE r.rcpt_no = ? ORDER BY ra.alloc_no ASC";
        List<Allocation> list = new ArrayList<>();
        try (Connection c = DBConnector.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, receiptNo == null ? "" : receiptNo.trim());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapAllocation(rs));
                }
            }
        }
        return list;
    }

    public Allocation getAllocation(String receiptNo, int allocNo) throws SQLException {
        String sql = ALLOCATION_SELECT + " WHERE r.rcpt_no = ? AND ra.alloc_no = ?";
        try (Connection c = DBConnector.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, receiptNo == null ? "" : receiptNo.trim());
            ps.setInt(2, allocNo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapAllocation(rs) : null;
            }
        }
    }

    public List<SaleOption> searchEligibleSales(String keyword, String storeNo) throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT
                    m.move_no,
                    s.store_no,
                    s.storname,
                    pr.prodcode,
                    pr.prodname,
                    m.eventdt,
                    m.qty,
                    sa.saleprc,
                    p.commrate,
                    COALESCE(SUM(ra.amount), 0) AS allocated
                FROM movements m
                JOIN movement_type mt ON mt.movetype_code = m.movetype_code
                JOIN sales sa ON sa.move_no = m.move_no
                JOIN placements p ON p.place_no = m.place_no
                JOIN deliveries d ON d.delivref = p.delivref
                JOIN stores s ON s.store_no = d.store_no
                JOIN products pr ON pr.prodcode = p.prodcode
                LEFT JOIN receipt_allocs ra ON ra.move_no = m.move_no
                WHERE 1=1
                  AND mt.movetype_label = ?
                """);

        List<Object> params = new ArrayList<>();
        params.add("Sale");

        if (hasText(storeNo)) {
            sql.append(" AND s.store_no = ?");
            params.add(storeNo.trim());
        }
        if (hasText(keyword)) {
            sql.append("""
                    AND (
                        m.move_no LIKE ?
                        OR s.storname LIKE ?
                        OR s.store_no LIKE ?
                        OR pr.prodname LIKE ?
                        OR pr.prodcode LIKE ?
                    )
                    """);
            String ptn = "%" + keyword.trim() + "%";
            for (int i = 0; i < 5; i++) {
                params.add(ptn);
            }
        }
        sql.append("""
                GROUP BY m.move_no, s.store_no, s.storname, pr.prodcode,
                         pr.prodname, m.eventdt, m.qty, sa.saleprc, p.commrate
                ORDER BY m.eventdt DESC, m.move_no DESC
                LIMIT 200
                """);

        List<SaleOption> list = new ArrayList<>();
        try (Connection c = DBConnector.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SaleOption s = new SaleOption();
                    s.moveNo = rs.getString("move_no");
                    s.storeNo = rs.getString("store_no");
                    s.storeName = rs.getString("storname");
                    s.productCode = rs.getString("prodcode");
                    s.productName = rs.getString("prodname");
                    Date d = rs.getDate("eventdt");
                    s.eventDate = d == null ? null : d.toLocalDate();
                    s.quantity = rs.getInt("qty");
                    s.salePrice = rs.getBigDecimal("saleprc");
                    s.commissionRate = rs.getBigDecimal("commrate");
                    s.supplierDue = supplierDue(s.quantity, s.salePrice, s.commissionRate);
                    s.allocated = rs.getBigDecimal("allocated");
                    s.remainingDue = s.supplierDue.subtract(s.allocated);
                    if (s.remainingDue.compareTo(BigDecimal.ZERO) > 0) {
                        list.add(s);
                    }
                }
            }
        }
        return list;
    }

    public void addAllocation(Allocation a) throws SQLException {
        try (Connection c = DBConnector.getConnection()) {
            c.setAutoCommit(false);
            try {
                validateAllocation(a);
                String paymodeCode = lookupCode(c, "pay_method",
                        "paymode_code", "paymode_label", a.paymentMode);
                SaleSnapshot sale = lockSale(c, a.moveNo);
                ensureReceiptState(c, a, sale.storeNo, paymodeCode, true, false, null, 0);
                checkRemainingDue(c, a, sale, null, 0);

                try (PreparedStatement ps = c.prepareStatement("""
                        INSERT INTO receipt_allocs (rcpt_no, alloc_no, move_no, amount, remarks)
                        VALUES (?, ?, ?, ?, ?)
                        """)) {
                    ps.setString(1, a.receiptNo.trim());
                    ps.setInt(2, a.allocationNo);
                    ps.setString(3, a.moveNo.trim());
                    ps.setBigDecimal(4, a.amount);
                    ps.setString(5, blankToNull(a.remarks));
                    ps.executeUpdate();
                }
                c.commit();
            } catch (Exception ex) {
                rollback(c);
                throw wrap(ex);
            }
        }
    }

    public void updateAllocation(String oldReceiptNo, int oldAllocNo, Allocation a) throws SQLException {
        try (Connection c = DBConnector.getConnection()) {
            c.setAutoCommit(false);
            try {
                Allocation existing = lockAllocation(c, oldReceiptNo, oldAllocNo);
                if (existing == null) {
                    throw new SQLException("Allocation not found.");
                }
                validateAllocation(a);
                String paymodeCode = lookupCode(c, "pay_method",
                        "paymode_code", "paymode_label", a.paymentMode);
                SaleSnapshot sale = lockSale(c, a.moveNo);
                checkRemainingDue(c, a, sale, oldReceiptNo, oldAllocNo);

                boolean sameReceiptKey = sameReceipt(oldReceiptNo, oldAllocNo, a);
                if (sameReceiptKey) {
                    ensureReceiptState(c, a, sale.storeNo, paymodeCode, false, true, a.receiptNo, a.allocationNo);
                    updateReceiptHeader(c, a, paymodeCode);
                } else {
                    ensureReceiptState(c, a, sale.storeNo, paymodeCode, true, false, null, 0);
                }

                try (PreparedStatement ps = c.prepareStatement("""
                        UPDATE receipt_allocs
                        SET rcpt_no = ?, alloc_no = ?, move_no = ?, amount = ?, remarks = ?
                        WHERE rcpt_no = ? AND alloc_no = ?
                        """)) {
                    ps.setString(1, a.receiptNo.trim());
                    ps.setInt(2, a.allocationNo);
                    ps.setString(3, a.moveNo.trim());
                    ps.setBigDecimal(4, a.amount);
                    ps.setString(5, blankToNull(a.remarks));
                    ps.setString(6, oldReceiptNo.trim());
                    ps.setInt(7, oldAllocNo);
                    if (ps.executeUpdate() == 0) {
                        throw new SQLException("Allocation not found.");
                    }
                }

                if (!sameReceiptKey) {
                    cleanupEmptyReceipt(c, oldReceiptNo);
                }
                c.commit();
            } catch (Exception ex) {
                rollback(c);
                throw wrap(ex);
            }
        }
    }

    public void deleteAllocation(String receiptNo, int allocNo) throws SQLException {
        try (Connection c = DBConnector.getConnection()) {
            c.setAutoCommit(false);
            try {
                Allocation existing = lockAllocation(c, receiptNo, allocNo);
                if (existing == null) {
                    throw new SQLException("Allocation not found.");
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "DELETE FROM receipt_allocs WHERE rcpt_no = ? AND alloc_no = ?")) {
                    ps.setString(1, receiptNo.trim());
                    ps.setInt(2, allocNo);
                    ps.executeUpdate();
                }
                cleanupEmptyReceipt(c, receiptNo);
                c.commit();
            } catch (Exception ex) {
                rollback(c);
                throw wrap(ex);
            }
        }
    }

    private Allocation lockAllocation(Connection c, String receiptNo, int allocNo) throws SQLException {
        String key = receiptNo == null ? "" : receiptNo.trim();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT 1 FROM receipt_allocs WHERE rcpt_no = ? AND alloc_no = ? FOR UPDATE")) {
            ps.setString(1, key);
            ps.setInt(2, allocNo);
            ps.executeQuery();
        }
        try (PreparedStatement ps = c.prepareStatement(
                ALLOCATION_SELECT + " WHERE r.rcpt_no = ? AND ra.alloc_no = ?")) {
            ps.setString(1, key);
            ps.setInt(2, allocNo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapAllocation(rs) : null;
            }
        }
    }

    private SaleSnapshot lockSale(Connection c, String moveNo) throws SQLException {
        String sql = """
                SELECT m.move_no, m.eventdt, m.recorddt, m.qty, sa.saleprc,
                       p.commrate, d.store_no
                FROM movements m
                JOIN movement_type mt ON mt.movetype_code = m.movetype_code
                JOIN sales sa ON sa.move_no = m.move_no
                JOIN placements p ON p.place_no = m.place_no
                JOIN deliveries d ON d.delivref = p.delivref
                WHERE m.move_no = ? AND mt.movetype_label = ? FOR UPDATE
                """;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, moveNo == null ? "" : moveNo.trim());
            ps.setString(2, "Sale");
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Eligible sale movement not found.");
                }
                SaleSnapshot s = new SaleSnapshot();
                s.moveNo = rs.getString("move_no");
                Date e = rs.getDate("eventdt");
                Date r = rs.getDate("recorddt");
                s.eventDate = e == null ? null : e.toLocalDate();
                s.recordDate = r == null ? null : r.toLocalDate();
                s.qty = rs.getInt("qty");
                s.salePrice = rs.getBigDecimal("saleprc");
                s.commRate = rs.getBigDecimal("commrate");
                s.storeNo = rs.getString("store_no");
                return s;
            }
        }
    }

    private void ensureReceiptState(Connection c, Allocation a, String saleStoreNo,
                                    String paymodeCode, boolean createIfMissing,
                                    boolean excludeCurrent, String excludedReceipt,
                                    int excludedAlloc) throws SQLException {

        boolean exists = false;
        String findSql = "SELECT recvdate, paymode_code, payref, store_no FROM receipts WHERE rcpt_no = ? FOR UPDATE";
        try (PreparedStatement ps = c.prepareStatement(findSql)) {
            ps.setString(1, a.receiptNo.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    exists = true;
                    Date d = rs.getDate("recvdate");
                    LocalDate receiptDate = d == null ? null : d.toLocalDate();
                    String existingMode = rs.getString("paymode_code");
                    String existingRef = rs.getString("payref");
                    String existingStore = rs.getString("store_no");
                    if (!a.receiveDate.equals(receiptDate)
                            || !same(existingMode, paymodeCode)
                            || !same(existingRef, a.paymentRef)
                            || !same(existingStore, saleStoreNo)) {
                        throw new SQLException(
                                "Receipt metadata/store must be consistent across all allocations in the same receipt.");
                    }
                }
            }
        }

        if (!exists) {
            if (!createIfMissing) {
                throw new SQLException("Receipt not found.");
            }
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO receipts (rcpt_no, store_no, recvdate, paymode_code, payref)
                    VALUES (?, ?, ?, ?, ?)
                    """)) {
                ps.setString(1, a.receiptNo.trim());
                ps.setString(2, saleStoreNo);
                ps.setDate(3, Date.valueOf(a.receiveDate));
                ps.setString(4, paymodeCode);
                ps.setString(5, blankToNull(a.paymentRef));
                ps.executeUpdate();
            }
        }

        StringBuilder checkSql = new StringBuilder("""
                SELECT 1
                FROM receipt_allocs ra
                JOIN movements m ON m.move_no = ra.move_no
                JOIN placements p ON p.place_no = m.place_no
                JOIN deliveries d ON d.delivref = p.delivref
                WHERE ra.rcpt_no = ?
                """);
        if (excludeCurrent) {
            checkSql.append(" AND (ra.rcpt_no <> ? OR ra.alloc_no <> ?)");
        }
        checkSql.append(" AND d.store_no <> ? LIMIT 1");

        try (PreparedStatement ps = c.prepareStatement(checkSql.toString())) {
            ps.setString(1, a.receiptNo.trim());
            if (excludeCurrent) {
                ps.setString(2, excludedReceipt == null ? "" : excludedReceipt.trim());
                ps.setInt(3, excludedAlloc);
                ps.setString(4, saleStoreNo);
            } else {
                ps.setString(2, saleStoreNo);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    throw new SQLException(
                            "Receipt metadata/store must be consistent across all allocations in the same receipt.");
                }
            }
        }
    }

    private void updateReceiptHeader(Connection c, Allocation a, String paymodeCode) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE receipts SET recvdate = ?, paymode_code = ?, payref = ?
                WHERE rcpt_no = ?
                """)) {
            ps.setDate(1, Date.valueOf(a.receiveDate));
            ps.setString(2, paymodeCode);
            ps.setString(3, blankToNull(a.paymentRef));
            ps.setString(4, a.receiptNo.trim());
            if (ps.executeUpdate() == 0) {
                throw new SQLException("Receipt not found.");
            }
        }
    }

    private void cleanupEmptyReceipt(Connection c, String receiptNo) throws SQLException {
        if (!hasText(receiptNo)) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT 1 FROM receipts WHERE rcpt_no = ? FOR UPDATE")) {
            ps.setString(1, receiptNo.trim());
            ps.executeQuery();
        }
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM receipt_allocs WHERE rcpt_no = ?")) {
            ps.setString(1, receiptNo.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return;
                }
            }
        }
        try (PreparedStatement ps = c.prepareStatement(
                "DELETE FROM receipts WHERE rcpt_no = ?")) {
            ps.setString(1, receiptNo.trim());
            ps.executeUpdate();
        }
    }

    private void checkRemainingDue(Connection c, Allocation a, SaleSnapshot sale,
                                   String excludeRcpt, int excludeAlloc) throws SQLException {
        BigDecimal allocated = allocatedForSale(c, a.moveNo, excludeRcpt, excludeAlloc);
        BigDecimal due = supplierDue(sale.qty, sale.salePrice, sale.commRate);
        if (allocated.add(a.amount).compareTo(due) > 0) {
            throw new SQLException("Allocation exceeds remaining supplier due for sale.");
        }
    }

    private BigDecimal allocatedForSale(Connection c, String moveNo, String excludeRcpt, int excludeAlloc) throws SQLException {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM receipt_allocs WHERE move_no = ?";
        if (hasText(excludeRcpt)) {
            sql += " AND NOT (rcpt_no = ? AND alloc_no = ?)";
        }
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, moveNo.trim());
            if (hasText(excludeRcpt)) {
                ps.setString(2, excludeRcpt.trim());
                ps.setInt(3, excludeAlloc);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        }
    }

    public static BigDecimal supplierDue(int qty, BigDecimal salePrice, BigDecimal commRate) {
        if (salePrice == null || commRate == null) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(qty).multiply(salePrice)
                .multiply(new BigDecimal("100").subtract(commRate))
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
    }

    private static String lookupCode(Connection c, String table, String codeColumn,
                                     String labelColumn, String label) throws SQLException {
        if (!hasText(label)) {
            throw new SQLException("Invalid " + labelColumn + ".");
        }
        String sql = "SELECT " + codeColumn + " FROM " + table
                + " WHERE " + labelColumn + " = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, label.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString(1);
                }
            }
        }
        throw new SQLException("Invalid " + labelColumn + ".");
    }

    private static void validateAllocation(Allocation a) {
        if (a == null) {
            throw new IllegalArgumentException("Allocation required.");
        }
        if (!hasText(a.receiptNo)) {
            throw new IllegalArgumentException("Receipt number is required.");
        }
        if (a.allocationNo <= 0) {
            throw new IllegalArgumentException("Allocation number must be positive.");
        }
        if (!hasText(a.moveNo)) {
            throw new IllegalArgumentException("Sale movement is required.");
        }
        if (a.receiveDate == null) {
            throw new IllegalArgumentException("Receive date is required.");
        }
        if (a.amount == null || a.amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be positive.");
        }
        if (!contains(PAYMENT_MODES, a.paymentMode)) {
            throw new IllegalArgumentException("Invalid payment mode.");
        }
        if (("BankTransfer".equals(a.paymentMode) || "Check".equals(a.paymentMode))
                && !hasText(a.paymentRef)) {
            throw new IllegalArgumentException("Payment reference required for BankTransfer/Check.");
        }
    }

    private static Allocation mapAllocation(ResultSet rs) throws SQLException {
        Allocation a = new Allocation();
        a.receiptNo = rs.getString("rcpt_no");
        a.allocationNo = rs.getInt("alloc_no");
        a.moveNo = rs.getString("move_no");
        Date d = rs.getDate("recvdate");
        a.receiveDate = d == null ? null : d.toLocalDate();
        a.amount = rs.getBigDecimal("amount");
        a.paymentMode = rs.getString("paymode");
        a.paymentRef = rs.getString("payref");
        a.remarks = rs.getString("remarks");
        a.storeNo = rs.getString("store_no");
        a.storeName = rs.getString("storname");
        a.productCode = rs.getString("prodcode");
        a.productName = rs.getString("prodname");
        a.salePrice = rs.getBigDecimal("saleprc");
        a.saleQty = rs.getInt("qty");
        a.commissionRate = rs.getBigDecimal("commrate");
        return a;
    }

    private static boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static boolean contains(String[] arr, String v) {
        if (v == null) {
            return false;
        }
        for (String x : arr) {
            if (x.equals(v)) {
                return true;
            }
        }
        return false;
    }

    private static boolean same(String a, String b) {
        return (a == null ? "" : a.trim()).equals(b == null ? "" : b.trim());
    }

    private static boolean sameReceipt(String r, int n, Allocation a) {
        return same(r, a.receiptNo) && n == a.allocationNo;
    }

    private static String blankToNull(String s) {
        return hasText(s) ? s.trim() : null;
    }

    private static void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    private static void rollback(Connection c) {
        try {
            c.rollback();
        } catch (SQLException ignored) {
        }
    }

    private static SQLException wrap(Exception ex) {
        return ex instanceof SQLException s ? s : new SQLException(ex.getMessage(), ex);
    }

    private static class SaleSnapshot {
        String moveNo;
        String storeNo;
        LocalDate eventDate;
        LocalDate recordDate;
        int qty;
        BigDecimal salePrice;
        BigDecimal commRate;
    }

    public static class ReceiptSummary {
        public String receiptNo;
        public LocalDate receiveDate;
        public String storeNo;
        public String storeName;
        public String paymentMode;
        public String paymentRef;
        public int allocationCount;
        public BigDecimal totalAmount;
    }

    public static class Allocation {
        public String receiptNo;
        public int allocationNo;
        public String moveNo;
        public LocalDate receiveDate;
        public BigDecimal amount;
        public String paymentMode;
        public String paymentRef;
        public String remarks;
        public String storeNo;
        public String storeName;
        public String productCode;
        public String productName;
        public BigDecimal salePrice;
        public int saleQty;
        public BigDecimal commissionRate;
    }

    public static class SaleOption {
        public String moveNo;
        public String storeNo;
        public String storeName;
        public String productCode;
        public String productName;
        public LocalDate eventDate;
        public int quantity;
        public BigDecimal salePrice;
        public BigDecimal commissionRate;
        public BigDecimal supplierDue;
        public BigDecimal allocated;
        public BigDecimal remainingDue;
    }
}
