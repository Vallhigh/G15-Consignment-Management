package controller;

import model.MainMenuModel;
import view.MainMenuView;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import model.StoreModel;
import view.StoreView;
import model.PlacementModel;
import view.PlacementView;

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
            case "Movements" -> view.showComingSoon("Sales and Returns");
            case "Remittances" -> view.showComingSoon("Remittance Management");
            case "Reports" -> view.showComingSoon("Reports");
            default -> { }
        }
    }
}
