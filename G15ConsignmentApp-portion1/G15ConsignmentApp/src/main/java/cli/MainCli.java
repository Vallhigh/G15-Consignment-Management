package cli;

import java.util.Scanner;
import model.MovementModel;
import model.Report3Model;

public class MainCli {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        CliInput input = new CliInput(scanner);
        MovementModel movementModel = new MovementModel();
        Report3Model report3Model = new Report3Model();
        SalesReturnsCli salesReturnsCli = new SalesReturnsCli(input, movementModel);
        Report3Cli report3Cli = new Report3Cli(input, report3Model);

        System.out.println("Consignment Management CLI - Member 3");
        while (true) {
            System.out.println();
            System.out.println("1. Sales and Returns");
            System.out.println("2. Report 3 - Recorded Gross Sales by Store and Product");
            System.out.println("0. Exit");
            int choice = input.menuChoice("Choose: ", 0, 2);
            switch (choice) {
                case 1 -> salesReturnsCli.run();
                case 2 -> report3Cli.run();
                case 0 -> {
                    System.out.println("Bye.");
                    return;
                }
                default -> {
                }
            }
        }
    }
}
