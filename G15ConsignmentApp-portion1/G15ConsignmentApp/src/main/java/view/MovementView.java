package view;

import model.MovementModel;
import model.MovementModel.Movement;
import model.MovementModel.PlacementContext;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionListener;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class MovementView extends JFrame {

    private JTextField moveNoField = new JTextField();
    private JTextField placeNoField = new JTextField();
    private JTextField placementInfoField = new JTextField();
    private JComboBox<String> typeBox =
            new JComboBox<>(new String[]{"Sale", "Return"});
    private JTextField eventDateField = new JTextField();
    private JTextField recordDateField = new JTextField();
    private JTextField qtyField = new JTextField();
    private JTextField storeRefField = new JTextField();
    private JTextField salePriceField = new JTextField();
    private JTextField saleRefField = new JTextField();
    private JComboBox<String> retWhyBox =
            new JComboBox<>(new String[]{"", "Unsold", "Damaged", "StoreClosure", "Other"});
    private JComboBox<String> itemCondBox =
            new JComboBox<>(new String[]{"", "Saleable", "Damaged", "ForReview"});
    private JTextField remarksField = new JTextField();
    private JTextField searchField = new JTextField();

    private JButton findPlacementButton = new JButton("Find Placement");
    private JButton addButton = new JButton("Record Movement");
    private JButton updateButton = new JButton("Update Movement");
    private JButton deleteButton = new JButton("Delete Movement");
    private JButton clearButton = new JButton("Clear");
    private JButton searchButton = new JButton("Search");
    private JButton refreshButton = new JButton("Refresh");
    private JButton backButton = new JButton("Back");

    private DefaultTableModel tableModel;
    private JTable movementTable;

    public MovementView() {
        setTitle("Sales and Returns Management");
        setSize(1400, 760);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        root.setBackground(new Color(241, 246, 249));

        JLabel title = new JLabel("SALES AND RETURNS MANAGEMENT");
        title.setFont(new Font("Arial", Font.BOLD, 23));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(title, BorderLayout.WEST);
        top.add(backButton, BorderLayout.EAST);
        root.add(top, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 7));
        form.setBorder(BorderFactory.createTitledBorder("Movement Details"));
        form.setBackground(Color.WHITE);

        addField(form, "Movement No.:", moveNoField);
        JPanel placePanel = new JPanel(new BorderLayout(4, 0));
        placePanel.setOpaque(false);
        placePanel.add(placeNoField, BorderLayout.CENTER);
        placePanel.add(findPlacementButton, BorderLayout.EAST);
        addField(form, "Placement No.:", placePanel);
        placementInfoField.setEditable(false);
        placementInfoField.setBackground(new Color(245, 245, 245));
        addField(form, "Placement Info:", placementInfoField);
        addField(form, "Kind:", typeBox);
        addField(form, "Event Date (YYYY-MM-DD):", eventDateField);
        addField(form, "Recorded Date (YYYY-MM-DD):", recordDateField);
        addField(form, "Quantity:", qtyField);
        addField(form, "Store Reference:", storeRefField);
        addField(form, "Sale Price (Sale only):", salePriceField);
        addField(form, "Sale Reference (Sale only):", saleRefField);
        addField(form, "Return Reason (Return only):", retWhyBox);
        addField(form, "Item Condition (Return only):", itemCondBox);
        addField(form, "Remarks:", remarksField);

        JPanel buttons = new JPanel(new GridLayout(2, 2, 8, 8));
        buttons.setOpaque(false);
        buttons.add(addButton);
        buttons.add(updateButton);
        buttons.add(deleteButton);
        buttons.add(clearButton);

        JPanel left = new JPanel(new BorderLayout(8, 8));
        left.setOpaque(false);
        left.add(new JScrollPane(form), BorderLayout.CENTER);
        left.add(buttons, BorderLayout.SOUTH);
        left.setPreferredSize(new Dimension(460, 600));

        String[] columns = {
                "Move No.", "Place No.", "Delivery", "Store", "Product",
                "Kind", "Event Date", "Record Date", "Qty", "Unit",
                "Store Ref", "Sale Price", "Sale Ref", "Return Reason", "Condition", "Remarks"
        };
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        movementTable = new JTable(tableModel);
        movementTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        movementTable.setRowHeight(25);
        movementTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        int[] widths = {90, 90, 90, 140, 140, 70, 90, 90, 55, 55, 100, 80, 90, 100, 90, 160};
        for (int i = 0; i < widths.length && i < movementTable.getColumnModel().getColumnCount(); i++) {
            movementTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        JScrollPane scroll = new JScrollPane(movementTable);
        scroll.setBorder(BorderFactory.createTitledBorder("Recorded Movements"));

        JPanel searchPanel = new JPanel(new BorderLayout(8, 8));
        searchPanel.setOpaque(false);
        searchPanel.add(new JLabel("Search:"), BorderLayout.WEST);
        searchPanel.add(searchField, BorderLayout.CENTER);
        JPanel searchButtons = new JPanel(new GridLayout(1, 2, 5, 5));
        searchButtons.setOpaque(false);
        searchButtons.add(searchButton);
        searchButtons.add(refreshButton);
        searchPanel.add(searchButtons, BorderLayout.EAST);

        JPanel right = new JPanel(new BorderLayout(8, 8));
        right.setOpaque(false);
        right.add(searchPanel, BorderLayout.NORTH);
        right.add(scroll, BorderLayout.CENTER);

        root.add(left, BorderLayout.WEST);
        root.add(right, BorderLayout.CENTER);
        setContentPane(root);
    }

    private void addField(JPanel panel, String label, Component field) {
        panel.add(new JLabel(label));
        panel.add(field);
    }

    public void addActionListeners(ActionListener listener) {
        findPlacementButton.setActionCommand("FindPlacement");
        addButton.setActionCommand("Add");
        updateButton.setActionCommand("Update");
        deleteButton.setActionCommand("Delete");
        clearButton.setActionCommand("Clear");
        searchButton.setActionCommand("Search");
        refreshButton.setActionCommand("Refresh");
        backButton.setActionCommand("Back");

        findPlacementButton.addActionListener(listener);
        addButton.addActionListener(listener);
        updateButton.addActionListener(listener);
        deleteButton.addActionListener(listener);
        clearButton.addActionListener(listener);
        searchButton.addActionListener(listener);
        refreshButton.addActionListener(listener);
        backButton.addActionListener(listener);
    }

    public void displayMovements(List<Movement> movements) {
        tableModel.setRowCount(0);
        for (Movement m : movements) {
            tableModel.addRow(new Object[]{
                    m.moveNo, m.placeNo, m.deliveryRef,
                    m.storeNo + " " + m.storeName,
                    m.productCode + " " + m.productName,
                    m.movementType, m.eventDate, m.recordDate,
                    m.quantity, m.unit, m.storeReference,
                    m.salePrice, m.saleReference, m.returnReason, m.itemCondition, m.remarks
            });
        }
    }

    public void addTableSelectionListener(javax.swing.event.ListSelectionListener listener) {
        movementTable.getSelectionModel().addListSelectionListener(listener);
    }

    public Movement getMovementInput() {
        Movement m = new Movement();
        m.moveNo = moveNoField.getText().trim();
        m.placeNo = placeNoField.getText().trim();
        m.movementType = (String) typeBox.getSelectedItem();
        m.eventDate = parseDate(eventDateField.getText().trim());
        m.recordDate = parseDate(recordDateField.getText().trim());
        m.quantity = parseInt(qtyField.getText().trim());
        m.storeReference = blankToNull(storeRefField.getText());
        m.salePrice = parseMoney(salePriceField.getText().trim());
        m.saleReference = blankToNull(saleRefField.getText());
        m.returnReason = blankToNull((String) retWhyBox.getSelectedItem());
        m.itemCondition = blankToNull((String) itemCondBox.getSelectedItem());
        m.remarks = blankToNull(remarksField.getText());
        return m;
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) return null;
        return LocalDate.parse(value);
    }

    private int parseInt(String value) {
        if (value == null || value.isBlank()) return 0;
        return Integer.parseInt(value);
    }

    private BigDecimal parseMoney(String value) {
        if (value == null || value.isBlank()) return null;
        return new BigDecimal(value);
    }

    private String blankToNull(String value) {
        if (value == null) return null;
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }

    public String getSearchKeyword() {
        return searchField.getText().trim();
    }

    public String getSelectedMoveNo() {
        int row = movementTable.getSelectedRow();
        if (row < 0) return null;
        return String.valueOf(tableModel.getValueAt(row, 0));
    }

    public String getPlaceNoInput() {
        return placeNoField.getText().trim();
    }

    public void setPlacementInfo(PlacementContext p) {
        if (p == null) {
            placementInfoField.setText("");
            return;
        }
        placementInfoField.setText(p.storeNo + " " + p.storeName
                + " | " + p.productCode + " " + p.productName
                + " | placed " + p.placedQuantity + " " + p.unit
                + " | remaining " + p.remainingQuantity
                + " | comm " + p.commissionRate + "%");
        placeNoField.setText(p.placeNo);
    }

    public void setMovementFields(Movement m) {
        moveNoField.setText(m.moveNo);
        placeNoField.setText(m.placeNo);
        typeBox.setSelectedItem(m.movementType);
        eventDateField.setText(m.eventDate == null ? "" : m.eventDate.toString());
        recordDateField.setText(m.recordDate == null ? "" : m.recordDate.toString());
        qtyField.setText(String.valueOf(m.quantity));
        storeRefField.setText(m.storeReference == null ? "" : m.storeReference);
        salePriceField.setText(m.salePrice == null ? "" : m.salePrice.toPlainString());
        saleRefField.setText(m.saleReference == null ? "" : m.saleReference);
        retWhyBox.setSelectedItem(m.returnReason == null ? "" : m.returnReason);
        itemCondBox.setSelectedItem(m.itemCondition == null ? "" : m.itemCondition);
        remarksField.setText(m.remarks == null ? "" : m.remarks);
        moveNoField.setEditable(false);
    }

    public void clearFields() {
        moveNoField.setText("");
        placeNoField.setText("");
        placementInfoField.setText("");
        typeBox.setSelectedIndex(0);
        eventDateField.setText("");
        recordDateField.setText("");
        qtyField.setText("");
        storeRefField.setText("");
        salePriceField.setText("");
        saleRefField.setText("");
        retWhyBox.setSelectedIndex(0);
        itemCondBox.setSelectedIndex(0);
        remarksField.setText("");
        moveNoField.setEditable(true);
        movementTable.clearSelection();
    }

    public void showMessage(String message) {
        JOptionPane.showMessageDialog(this, message);
    }

    public boolean confirmDelete() {
        return JOptionPane.showConfirmDialog(this,
                "Are you sure you want to delete this movement?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    public void setUpdateEnabled(boolean enabled) {
        updateButton.setEnabled(enabled);
        deleteButton.setEnabled(enabled);
    }

    public void setAddEnabled(boolean enabled) {
        addButton.setEnabled(enabled);
    }

    public String promptPlacementKeyword() {
        return JOptionPane.showInputDialog(this,
                "Search placement by place/delivery/store/product:",
                "Find Placement", JOptionPane.PLAIN_MESSAGE);
    }

    public PlacementContext choosePlacement(List<PlacementContext> placements) {
        if (placements == null || placements.isEmpty()) return null;
        String[] options = new String[placements.size()];
        for (int i = 0; i < placements.size(); i++) {
            PlacementContext p = placements.get(i);
            options[i] = p.placeNo + " | " + p.deliveryRef
                    + " | " + p.storeNo + " " + p.storeName
                    + " | " + p.productCode + " " + p.productName
                    + " | remaining " + p.remainingQuantity + " " + p.unit;
        }
        Object selected = JOptionPane.showInputDialog(this, "Select placement:",
                "Placements", JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
        if (selected == null) return null;
        for (int i = 0; i < options.length; i++) {
            if (options[i].equals(selected)) return placements.get(i);
        }
        return null;
    }
}
