package controller;

import model.MovementModel;
import model.MovementModel.Movement;
import model.MovementModel.MovementSearch;
import model.MovementModel.PlacementContext;
import view.MovementView;

import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.SQLException;
import java.time.format.DateTimeParseException;
import java.util.List;

public class MovementController implements ActionListener, ListSelectionListener {

    private final MovementView view;
    private final MovementModel model;

    public MovementController(MovementView view, MovementModel model) {
        this.view = view;
        this.model = model;
        view.addActionListeners(this);
        view.addTableSelectionListener(this);
        view.setUpdateEnabled(false);
        loadMovements();
    }

    private void loadMovements() {
        try {
            view.displayMovements(model.searchMovements(new MovementSearch()));
        } catch (SQLException e) {
            view.showMessage("Unable to load movements: " + e.getMessage());
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        switch (e.getActionCommand()) {
            case "FindPlacement" -> findPlacement();
            case "Add" -> addMovement();
            case "Update" -> updateMovement();
            case "Delete" -> deleteMovement();
            case "Search" -> searchMovements();
            case "Refresh" -> {
                loadMovements();
                view.clearFields();
                view.setUpdateEnabled(false);
                view.setAddEnabled(true);
            }
            case "Clear" -> {
                view.clearFields();
                view.setUpdateEnabled(false);
                view.setAddEnabled(true);
            }
            case "Back" -> view.dispose();
            default -> { }
        }
    }

    private void findPlacement() {
        try {
            String keyword = view.promptPlacementKeyword();
            if (keyword == null) return;
            List<PlacementContext> placements = model.searchPlacements(keyword);
            if (placements.isEmpty()) {
                view.showMessage("No placements found.");
                return;
            }
            PlacementContext selected = view.choosePlacement(placements);
            if (selected != null) {
                PlacementContext fresh = model.getPlacement(selected.placeNo);
                view.setPlacementInfo(fresh != null ? fresh : selected);
            }
        } catch (SQLException ex) {
            view.showMessage("Unable to search placements: " + ex.getMessage());
        }
    }

    private void addMovement() {
        try {
            Movement movement = view.getMovementInput();
            PlacementContext placement = model.getPlacement(movement.placeNo);
            if (placement == null) {
                view.showMessage("Placement not found.");
                return;
            }
            MovementModel.validate(movement, placement);
            model.createMovement(movement);
            view.showMessage("Movement successfully recorded!");
            view.clearFields();
            view.setUpdateEnabled(false);
            view.setAddEnabled(true);
            loadMovements();
        } catch (DateTimeParseException ex) {
            view.showMessage("Invalid date or number format. Use YYYY-MM-DD and valid numbers.");
        } catch (NumberFormatException ex) {
            view.showMessage("Invalid number format for quantity or price.");
        } catch (IllegalArgumentException | SQLException ex) {
            view.showMessage("Unable to record movement: " + ex.getMessage());
        }
    }

    private void updateMovement() {
        try {
            Movement movement = view.getMovementInput();
            Movement existing = model.getMovement(movement.moveNo);
            if (existing == null) {
                view.showMessage("Movement not found.");
                return;
            }
            int allocations = model.countReceiptAllocations(movement.moveNo);
            if (allocations > 0) {
                boolean settledChanged = !same(movement.placeNo, existing.placeNo)
                        || !same(movement.movementType, existing.movementType)
                        || movement.quantity != existing.quantity
                        || !sameMoney(movement.salePrice, existing.salePrice);
                if (settledChanged) {
                    view.showMessage("Cannot change placement, kind, quantity, or sale price while receipt allocations exist.");
                    return;
                }
            }
            PlacementContext placement = model.getPlacement(movement.placeNo);
            if (placement == null) {
                view.showMessage("Placement not found.");
                return;
            }
            MovementModel.validate(movement, placement);
            model.updateMovement(movement);
            view.showMessage("Movement successfully updated!");
            view.clearFields();
            view.setUpdateEnabled(false);
            view.setAddEnabled(true);
            loadMovements();
        } catch (DateTimeParseException ex) {
            view.showMessage("Invalid date or number format. Use YYYY-MM-DD and valid numbers.");
        } catch (NumberFormatException ex) {
            view.showMessage("Invalid number format for quantity or price.");
        } catch (IllegalArgumentException | SQLException ex) {
            view.showMessage("Unable to update movement: " + ex.getMessage());
        }
    }

    private void deleteMovement() {
        String moveNo = view.getSelectedMoveNo();
        if (moveNo == null) {
            view.showMessage("Please select a movement first.");
            return;
        }
        if (!view.confirmDelete()) return;
        try {
            model.deleteMovement(moveNo);
            view.showMessage("Movement successfully deleted!");
            view.clearFields();
            view.setUpdateEnabled(false);
            view.setAddEnabled(true);
            loadMovements();
        } catch (SQLException ex) {
            view.showMessage("Unable to delete movement: " + ex.getMessage());
        }
    }

    private void searchMovements() {
        try {
            MovementSearch criteria = new MovementSearch();
            criteria.keyword = view.getSearchKeyword();
            List<Movement> results = model.searchMovements(criteria);
            if (results.isEmpty()) {
                view.showMessage("No movements matched the search.");
            }
            view.displayMovements(results);
        } catch (SQLException ex) {
            view.showMessage("Search failed: " + ex.getMessage());
        }
    }

    @Override
    public void valueChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) return;
        String moveNo = view.getSelectedMoveNo();
        if (moveNo == null) return;
        try {
            Movement movement = model.getMovement(moveNo);
            if (movement != null) {
                view.setMovementFields(movement);
                PlacementContext placement = model.getPlacement(movement.placeNo);
                view.setPlacementInfo(placement);
                view.setUpdateEnabled(true);
                view.setAddEnabled(false);
            }
        } catch (SQLException ex) {
            view.showMessage("Unable to retrieve movement: " + ex.getMessage());
        }
    }

    private static boolean same(String a, String b) {
        return (a == null ? "" : a.trim()).equals(b == null ? "" : b.trim());
    }

    private static boolean sameMoney(java.math.BigDecimal a, java.math.BigDecimal b) {
        if (a == null || b == null) return a == b;
        return a.compareTo(b) == 0;
    }
}
