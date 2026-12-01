GROUP 15 - SALES AND RETURNS CLI (MEMBER 3)

This portion adds a CLI-only Sales and Returns workflow and Report 3.
The existing Swing menu is unchanged.

DATABASE
- Target schema: G15_consign, created by the provided initial SQL script.
- No schema changes are made by this portion.
- Set the database password before running:
    Windows PowerShell:
      $env:G15_DB_PASSWORD = "your local MySQL password"
- Optional overrides:
    G15_DB_URL  (default jdbc:mysql://localhost:3306/G15_consign)
    G15_DB_USER (default root)
  System properties g15.db.url, g15.db.user, and g15.db.password also work.

BUILD
From this folder:
    mvn clean compile
    mvn test-compile
    java -ea -cp "target\classes;target\test-classes" SalesReturnsSelfTest

RUN
    mvn exec:java -Dexec.mainClass=cli.MainCli

CLI MENUS
Main:
    1. Sales and Returns
    2. Report 3 - Recorded Gross Sales by Store and Product
    0. Exit

Sales and Returns:
    1. Search/List Movements
    2. View Movement
    3. Record Sale
    4. Record Return
    5. Update Movement
    6. Delete Movement
    7. Check Placement Remaining Stock
    0. Back

RULES ENFORCED
- Sale needs final unit price and sale reference; Return needs reason and item condition.
- Other return reason needs remarks.
- Event date cannot precede placement date; recorded date cannot precede event date.
- Quantity must be positive and cannot exceed remaining placement stock.
- Remaining stock subtracts every Sale and Return movement from the placed quantity.
- Movements with receipt allocations cannot be deleted, changed to a Return,
  or changed in placement, quantity, or sale price.
- Supplier due uses exact decimal arithmetic with half-up rounding to 2 decimals.
- Report 3 uses actual sale dates, Sale movements only, and never joins receipt allocations.

FILES ADDED
- src/main/java/model/MovementModel.java
- src/main/java/model/Report3Model.java
- src/main/java/cli/CliInput.java
- src/main/java/cli/MainCli.java
- src/main/java/cli/SalesReturnsCli.java
- src/main/java/cli/Report3Cli.java
- src/test/java/SalesReturnsSelfTest.java
