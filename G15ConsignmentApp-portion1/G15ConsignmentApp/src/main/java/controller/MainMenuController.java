package controller;

import model.MainMenuModel;
import view.MainMenuView;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import model.StoreModel;
import view.StoreView;
import model.MovementModel;
import view.MovementView;
import model.RemittanceModel;
import view.RemittanceView;

public class MainMenuController implements ActionListener {
    private final MainMenuView view;
    private final MainMenuModel model;

    public MainMenuController(MainMenuView view, MainMenuModel model) {
        this.view = view;
        this.model = model;
        this.view.addActionListener(this);
        this.view.setDatabaseStatus(model.checkDatabaseConnection());
    }

    @Override
    public void actionPerformed(ActionEvent event) {
        String command = event.getActionCommand();
        switch (command) {
            case "Stores" -> {
                StoreView storeView = new StoreView();
                StoreModel storeModel = new StoreModel();

                new StoreController(storeView, storeModel);

                storeView.setVisible(true);
            }

            case "Products" -> view.showComingSoon("Product Management");
            case "Placements" -> view.showComingSoon("Placement Management");
            case "Movements" -> {
                MovementView movementView = new MovementView();
                MovementModel movementModel = new MovementModel();
                new MovementController(movementView, movementModel);
                movementView.setVisible(true);
            }
            case "Remittances" -> {
                RemittanceView remittanceView = new RemittanceView();
                RemittanceModel remittanceModel = new RemittanceModel();
                new RemittanceController(remittanceView, remittanceModel);
                remittanceView.setVisible(true);
            }
            case "Reports" -> view.showComingSoon("Reports");
            default -> { }
        }
    }
}
