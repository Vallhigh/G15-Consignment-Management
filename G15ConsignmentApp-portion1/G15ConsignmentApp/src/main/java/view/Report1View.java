
package view;

import model.Report1Model.ReportRow;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionListener;
import java.util.List;

public class Report1View extends JFrame {

    private JTextField startDateField;
    private JTextField endDateField;
    private JTextField storeField;
    private JTextField cityField;
    private JTextField minimumLinesField;

    private JComboBox<String> statusBox;

    private JButton generateButton;
    private JButton clearButton;
    private JButton backButton;

    private JTable reportTable;
    private DefaultTableModel tableModel;

    public Report1View() {
        setTitle("Report 1 - Store Placement Participation");
        setSize(1100, 650);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        JLabel title = new JLabel(
                "STORE PLACEMENT PARTICIPATION",
                SwingConstants.CENTER
        );
        title.setFont(new Font("Arial", Font.BOLD, 22));
        title.setBorder(BorderFactory.createEmptyBorder(15, 10, 10, 10));

        add(title, BorderLayout.NORTH);

        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 15, 15, 15));

        JPanel filterPanel = new JPanel(new GridLayout(0, 4, 10, 10));
        filterPanel.setBorder(BorderFactory.createTitledBorder("Report Filters"));

        startDateField = new JTextField("2024-11-01");
        endDateField = new JTextField("2026-10-31");
        storeField = new JTextField();
        cityField = new JTextField();
        minimumLinesField = new JTextField("0");

        statusBox = new JComboBox<>(
                new String[]{"All", "Active", "OnHold", "Closed"}
        );

        filterPanel.add(new JLabel("Start Date (YYYY-MM-DD):"));
        filterPanel.add(startDateField);

        filterPanel.add(new JLabel("End Date (YYYY-MM-DD):"));
        filterPanel.add(endDateField);

        filterPanel.add(new JLabel("Store Number (optional):"));
        filterPanel.add(storeField);

        filterPanel.add(new JLabel("City (optional):"));
        filterPanel.add(cityField);

        filterPanel.add(new JLabel("Current Store Status:"));
        filterPanel.add(statusBox);

        filterPanel.add(new JLabel("Minimum Placement Lines:"));
        filterPanel.add(minimumLinesField);

        generateButton = new JButton("Generate Report");
        clearButton = new JButton("Clear Filters");
        backButton = new JButton("Back");

        filterPanel.add(generateButton);
        filterPanel.add(clearButton);
        filterPanel.add(backButton);

        mainPanel.add(filterPanel, BorderLayout.NORTH);

        String[] columns = {
                "Store No.",
                "Store Name",
                "City",
                "Current Status",
                "Placement Lines",
                "Delivery Documents",
                "Distinct Products"
        };

        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        reportTable = new JTable(tableModel);
        reportTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        reportTable.setRowHeight(26);

        reportTable.getColumnModel().getColumn(0).setPreferredWidth(90);
        reportTable.getColumnModel().getColumn(1).setPreferredWidth(180);
        reportTable.getColumnModel().getColumn(2).setPreferredWidth(150);
        reportTable.getColumnModel().getColumn(3).setPreferredWidth(120);
        reportTable.getColumnModel().getColumn(4).setPreferredWidth(140);
        reportTable.getColumnModel().getColumn(5).setPreferredWidth(160);
        reportTable.getColumnModel().getColumn(6).setPreferredWidth(150);

        JScrollPane scrollPane = new JScrollPane(reportTable);
        scrollPane.setBorder(
                BorderFactory.createTitledBorder("Report Results")
        );

        mainPanel.add(scrollPane, BorderLayout.CENTER);

        add(mainPanel, BorderLayout.CENTER);
    }

    public void addActionListeners(ActionListener listener) {
        generateButton.setActionCommand("Generate");
        clearButton.setActionCommand("Clear");
        backButton.setActionCommand("Back");

        generateButton.addActionListener(listener);
        clearButton.addActionListener(listener);
        backButton.addActionListener(listener);
    }

    public String getStartDate() {
        return startDateField.getText().trim();
    }

    public String getEndDate() {
        return endDateField.getText().trim();
    }

    public String getStoreNumber() {
        return storeField.getText().trim();
    }

    public String getCity() {
        return cityField.getText().trim();
    }

    public String getStatus() {
        String status = (String) statusBox.getSelectedItem();
        return "All".equals(status) ? "" : status;
    }

    public String getMinimumLines() {
        return minimumLinesField.getText().trim();
    }

    public void displayResults(List<ReportRow> results) {
        tableModel.setRowCount(0);

        for (ReportRow row : results) {
            tableModel.addRow(new Object[]{
                    row.storeNo,
                    row.storeName,
                    row.cityName,
                    row.status,
                    row.placementLines,
                    row.deliveryCount,
                    row.productCount
            });
        }
    }

    public void clearFilters() {
        startDateField.setText("2024-11-01");
        endDateField.setText("2026-10-31");
        storeField.setText("");
        cityField.setText("");
        minimumLinesField.setText("0");
        statusBox.setSelectedItem("All");
        tableModel.setRowCount(0);
    }

    public void showMessage(String message) {
        JOptionPane.showMessageDialog(this, message);
    }
}

