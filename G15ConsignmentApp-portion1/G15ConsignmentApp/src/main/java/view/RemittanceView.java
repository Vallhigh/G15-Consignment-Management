package view;

import model.RemittanceModel.Allocation;
import model.RemittanceModel.ReceiptSummary;
import model.RemittanceModel.SaleOption;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionListener;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class RemittanceView extends JFrame {
    private JTextField receiptNoField = new JTextField();
    private JTextField allocNoField = new JTextField();
    private JTextField moveNoField = new JTextField();
    private JTextField receiveDateField = new JTextField();
    private JTextField amountField = new JTextField();
    private JComboBox<String> payModeBox = new JComboBox<>(new String[]{"Cash", "BankTransfer", "Check"});
    private JTextField payRefField = new JTextField();
    private JTextField remarksField = new JTextField();
    private JTextField searchField = new JTextField();
    private JTextField saleInfoField = new JTextField();

    private JButton findSaleButton = new JButton("Find Sale");
    private JButton addButton = new JButton("Add Allocation");
    private JButton updateButton = new JButton("Update Allocation");
    private JButton deleteButton = new JButton("Delete Allocation");
    private JButton clearButton = new JButton("Clear");
    private JButton searchButton = new JButton("Search");
    private JButton refreshButton = new JButton("Refresh");
    private JButton backButton = new JButton("Back");

    private DefaultTableModel receiptTableModel;
    private JTable receiptTable;
    private DefaultTableModel allocTableModel;
    private JTable allocTable;

    public RemittanceView() {
        setTitle("Remittance Management");
        setSize(1400, 780);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        root.setBackground(new Color(241, 246, 249));

        JLabel title = new JLabel("REMITTANCE / RECEIPT ALLOCATION MANAGEMENT");
        title.setFont(new Font("Arial", Font.BOLD, 23));
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(title, BorderLayout.WEST);
        top.add(backButton, BorderLayout.EAST);
        root.add(top, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        form.setBorder(BorderFactory.createTitledBorder("Allocation Details"));
        form.setBackground(Color.WHITE);
        addField(form, "Receipt No.:", receiptNoField);
        addField(form, "Allocation No.:", allocNoField);
        JPanel salePanel = new JPanel(new BorderLayout(4, 0));
        salePanel.setOpaque(false);
        salePanel.add(moveNoField, BorderLayout.CENTER);
        salePanel.add(findSaleButton, BorderLayout.EAST);
        addField(form, "Sale Move No.:", salePanel);
        saleInfoField.setEditable(false);
        saleInfoField.setBackground(new Color(245,245,245));
        addField(form, "Sale Info:", saleInfoField);
        addField(form, "Receive Date (YYYY-MM-DD):", receiveDateField);
        addField(form, "Amount (PHP):", amountField);
        addField(form, "Payment Mode:", payModeBox);
        addField(form, "Payment Ref (required for transfer/check):", payRefField);
        addField(form, "Remarks:", remarksField);

        JPanel buttons = new JPanel(new GridLayout(2, 2, 8, 8));
        buttons.setOpaque(false);
        buttons.add(addButton); buttons.add(updateButton); buttons.add(deleteButton); buttons.add(clearButton);
        JPanel left = new JPanel(new BorderLayout(8, 8));
        left.setOpaque(false);
        left.add(new JScrollPane(form), BorderLayout.CENTER);
        left.add(buttons, BorderLayout.SOUTH);
        left.setPreferredSize(new Dimension(470, 600));

        receiptTableModel = new DefaultTableModel(new String[]{"Receipt No.", "Date", "Store", "Method", "Pay Ref", "Alloc Rows", "Total"}, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        receiptTable = new JTable(receiptTableModel);
        receiptTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        receiptTable.setRowHeight(24);

        allocTableModel = new DefaultTableModel(new String[]{"Alloc No.", "Sale Move", "Store", "Product", "Amount", "Pay Mode", "Pay Ref", "Date", "Remarks"}, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        allocTable = new JTable(allocTableModel);
        allocTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        allocTable.setRowHeight(24);

        JPanel searchPanel = new JPanel(new BorderLayout(8,8));
        searchPanel.setOpaque(false);
        searchPanel.add(new JLabel("Search (receipt/payref/store/sale):"), BorderLayout.WEST);
        searchPanel.add(searchField, BorderLayout.CENTER);
        JPanel sbtns = new JPanel(new GridLayout(1,2,5,5)); sbtns.setOpaque(false); sbtns.add(searchButton); sbtns.add(refreshButton);
        searchPanel.add(sbtns, BorderLayout.EAST);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                wrap(receiptTable, "Receipts"), wrap(allocTable, "Allocations for Selected Receipt"));
        split.setResizeWeight(0.45);

        JPanel right = new JPanel(new BorderLayout(8,8));
        right.setOpaque(false);
        right.add(searchPanel, BorderLayout.NORTH);
        right.add(split, BorderLayout.CENTER);

        root.add(left, BorderLayout.WEST);
        root.add(right, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JScrollPane wrap(JTable t, String title) {
        JScrollPane s = new JScrollPane(t);
        s.setBorder(BorderFactory.createTitledBorder(title));
        return s;
    }
    private void addField(JPanel p, String l, Component c) { p.add(new JLabel(l)); p.add(c); }

    public void addActionListeners(ActionListener l) {
        findSaleButton.setActionCommand("FindSale");
        addButton.setActionCommand("Add");
        updateButton.setActionCommand("Update");
        deleteButton.setActionCommand("Delete");
        clearButton.setActionCommand("Clear");
        searchButton.setActionCommand("Search");
        refreshButton.setActionCommand("Refresh");
        backButton.setActionCommand("Back");
        for (JButton b : new JButton[]{findSaleButton, addButton, updateButton, deleteButton, clearButton, searchButton, refreshButton, backButton})
            b.addActionListener(l);
    }
    public void addReceiptSelectionListener(javax.swing.event.ListSelectionListener l) { receiptTable.getSelectionModel().addListSelectionListener(l); }
    public void addAllocationSelectionListener(javax.swing.event.ListSelectionListener l) { allocTable.getSelectionModel().addListSelectionListener(l); }

    public void displayReceipts(List<ReceiptSummary> list) {
        receiptTableModel.setRowCount(0);
        for (ReceiptSummary r : list) receiptTableModel.addRow(new Object[]{r.receiptNo, r.receiveDate, r.storeNo+" "+r.storeName, r.paymentMode, r.paymentRef, r.allocationCount, r.totalAmount});
    }
    public void displayAllocations(List<Allocation> list) {
        allocTableModel.setRowCount(0);
        for (Allocation a : list) allocTableModel.addRow(new Object[]{a.allocationNo, a.moveNo, a.storeNo+" "+a.storeName, a.productCode+" "+a.productName, a.amount, a.paymentMode, a.paymentRef, a.receiveDate, a.remarks});
    }

    public Allocation getInput() {
        Allocation a = new Allocation();
        a.receiptNo = receiptNoField.getText().trim();
        a.allocationNo = parseInt(allocNoField.getText().trim());
        a.moveNo = moveNoField.getText().trim();
        a.receiveDate = parseDate(receiveDateField.getText().trim());
        a.amount = parseMoney(amountField.getText().trim());
        a.paymentMode = (String) payModeBox.getSelectedItem();
        a.paymentRef = blankToNull(payRefField.getText());
        a.remarks = blankToNull(remarksField.getText());
        return a;
    }
    private int parseInt(String s){ if(s==null||s.isBlank()) return 0; return Integer.parseInt(s); }
    private LocalDate parseDate(String s){ if(s==null||s.isBlank()) return null; return LocalDate.parse(s); }
    private BigDecimal parseMoney(String s){ if(s==null||s.isBlank()) return null; return new BigDecimal(s); }
    private String blankToNull(String s){ if(s==null) return null; String t=s.trim(); return t.isEmpty()?null:t; }

    public String getSearchKeyword() { return searchField.getText().trim(); }
    public String getSelectedReceiptNo() { int r = receiptTable.getSelectedRow(); return r < 0 ? null : String.valueOf(receiptTableModel.getValueAt(r,0)); }
    public String getSelectedAllocReceiptNo() { return getSelectedReceiptNo(); }
    public int getSelectedAllocNo() { int r = allocTable.getSelectedRow(); return r < 0 ? 0 : Integer.parseInt(String.valueOf(allocTableModel.getValueAt(r,0))); }

    public void setAllocationFields(Allocation a) {
        receiptNoField.setText(a.receiptNo);
        allocNoField.setText(String.valueOf(a.allocationNo));
        moveNoField.setText(a.moveNo);
        receiveDateField.setText(a.receiveDate==null?"":a.receiveDate.toString());
        amountField.setText(a.amount==null?"":a.amount.toPlainString());
        payModeBox.setSelectedItem(a.paymentMode==null?"Cash":a.paymentMode);
        payRefField.setText(a.paymentRef==null?"":a.paymentRef);
        remarksField.setText(a.remarks==null?"":a.remarks);
        receiptNoField.setEditable(false);
        allocNoField.setEditable(false);
    }
    public void setSaleInfo(SaleOption s) {
        if (s == null) { saleInfoField.setText(""); return; }
        moveNoField.setText(s.moveNo);
        saleInfoField.setText(s.storeNo+" "+s.storeName+" | "+s.productCode+" "+s.productName+" | due "+s.supplierDue+" | remaining "+s.remainingDue);
    }
    public void clearFields() {
        receiptNoField.setText(""); allocNoField.setText(""); moveNoField.setText(""); receiveDateField.setText(""); amountField.setText("");
        payModeBox.setSelectedIndex(0); payRefField.setText(""); remarksField.setText(""); saleInfoField.setText("");
        receiptNoField.setEditable(true); allocNoField.setEditable(true);
        receiptTable.clearSelection(); allocTable.clearSelection();
    }
    public void showMessage(String m) { JOptionPane.showMessageDialog(this, m); }
    public boolean confirmDelete() { return JOptionPane.showConfirmDialog(this, "Delete selected allocation?", "Confirm Delete", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION; }
    public void setUpdateEnabled(boolean e) { updateButton.setEnabled(e); deleteButton.setEnabled(e); }
    public void setAddEnabled(boolean e) { addButton.setEnabled(e); }
    public String promptSaleKeyword() { return JOptionPane.showInputDialog(this, "Search eligible sale (move/store/product):", "Find Sale", JOptionPane.PLAIN_MESSAGE); }
    public SaleOption chooseSale(List<SaleOption> sales) {
        if (sales==null||sales.isEmpty()) return null;
        String[] opts = new String[sales.size()];
        for (int i=0;i<sales.size();i++){ SaleOption s=sales.get(i); opts[i]=s.moveNo+" | "+s.storeNo+" "+s.storeName+" | "+s.productCode+" "+s.productName+" | remaining "+s.remainingDue; }
        Object sel = JOptionPane.showInputDialog(this, "Select sale:", "Eligible Sales", JOptionPane.PLAIN_MESSAGE, null, opts, opts[0]);
        if (sel==null) return null;
        for (int i=0;i<opts.length;i++) if (opts[i].equals(sel)) return sales.get(i);
        return null;
    }
}
