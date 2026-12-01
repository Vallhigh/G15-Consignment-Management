
package controller;

import model.Report1Model;
import model.Report1Model.ReportRow;
import view.Report1View;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

public class Report1Controller implements ActionListener {

    private final Report1View view;
    private final Report1Model model;

    public Report1Controller(Report1View view, Report1Model model) {
        this.view = view;
        this.model = model;

        view.addActionListeners(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {

        switch (e.getActionCommand()) {

            case "Generate" -> generateReport();

            case "Clear" -> view.clearFilters();

            case "Back" -> view.dispose();
        }
    }

    private void generateReport() {

        try {
            LocalDate startDate =
                    LocalDate.parse(view.getStartDate());

            LocalDate endDate =
                    LocalDate.parse(view.getEndDate());

            String storeNo = view.getStoreNumber();
            String city = view.getCity();
            String status = view.getStatus();

            int minimumLines = Integer.parseInt(
                    view.getMinimumLines()
            );

            if (minimumLines < 0) {
                view.showMessage(
                        "Minimum placement lines cannot be negative."
                );
                return;
            }

            List<ReportRow> results = model.generateReport(
                    startDate,
                    endDate,
                    storeNo,
                    city,
                    status,
                    minimumLines
            );

            view.displayResults(results);

            if (results.isEmpty()) {
                view.showMessage(
                        "No stores matched the selected report filters."
                );
            }

        } catch (DateTimeParseException ex) {

            view.showMessage(
                    "Please enter valid dates in YYYY-MM-DD format."
            );

        } catch (NumberFormatException ex) {

            view.showMessage(
                    "Minimum placement lines must be a whole number."
            );

        } catch (IllegalArgumentException ex) {

            view.showMessage(ex.getMessage());

        } catch (Exception ex) {

            view.showMessage(
                    "Unable to generate report: " + ex.getMessage()
            );
            ex.printStackTrace();
        }
    }
}
