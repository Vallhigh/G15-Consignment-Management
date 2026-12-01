GROUP 15 DATABASE UPGRADE - README

PURPOSE

These files create and populate a new normalized database named G15_consign_v2 from the existing G15_consign database.

Applied techniques:
- Reference/lookup tables replace repeated ENUM labels and managed descriptions.
- Third Normal Form moves delivery metadata into deliveries and receipt metadata into receipts.
- Specialization/generalization splits movements into sales and stock_returns subtypes.

FILES AND RUN ORDER

1. database/01_improved_schema.sql
   Creates G15_consign_v2 and all reference, parent, and subtype tables.

2. database/02_migrate_from_G15_consign.sql
   Requires G15_consign to exist and contain the original seeded data.
   Runs preflight checks, then populates G15_consign_v2 with INSERT ... SELECT.
   Prints expected/actual row counts at the end.

3. database/03_report_queries.sql
   Runs the four report queries against G15_consign_v2. Set the MySQL user variables at the top of the file before running.

Run order example from this folder:

    mysql -u root -p < database\01_improved_schema.sql
    mysql -u root -p < database\02_migrate_from_G15_consign.sql
    mysql -u root -p < database\03_report_queries.sql

Use a fresh empty G15_consign_v2. Do not use --force. Stop and investigate on any SQL error. If an error occurs during the migration insert transaction, roll back before rerunning.

DATABASE NAMES

- Source database: G15_consign
  Read-only in this migration. No table in this database is altered, dropped, or populated by these files.

- Target database: G15_consign_v2
  Created by 01_improved_schema.sql and populated by 02_migrate_from_G15_consign.sql.

PREFLIGHT CHECKS IN 02_migrate_from_G15_consign.sql

The migration stops with a duplicate-key error naming the failed check if any of these are found:

- delivery_metadata_conflict
  Lines sharing one delivref disagree on store_no or placedt.

- receipt_metadata_conflict
  Allocations sharing one rcpt_no disagree on recvdate, paymode, or payref, or a BANK_TRANSFER/CHECK receipt has a missing payref.

- mixed_store_receipt
  One receipt allocates to sales from more than one store.

- allocation_to_non_sale_movement
  A receipt allocation points to a movement that is not a Sale.

EXPECTED MIGRATED COUNTS

stores            20
products          44
deliveries       244
placements       498
movements       1841
sales           1536
stock_returns    305
receipts         453
receipt_allocs  1388

REPORT VARIABLES

03_report_queries.sql uses these MySQL user variables:

@report_start_date   placement/sale/receipt window start date
@report_end_date     placement/sale/receipt window end date and registration cutoff
@report_store_no     optional store number
@report_city         optional city name
@report_status       optional store status code
@report_min_lines    minimum placement lines
@report_product_code optional product code
@report_category     optional product category code
@report_method       optional pay method code
@report_min_gross    minimum gross sales amount
@report_min_amount   minimum total receipt amount

Set an optional filter to NULL to disable it. Status, category, and method filters use the stable codes stored in G15_consign_v2: ACTIVE, ONHOLD, CLOSED, STATIONERY, HOMEWARE, ACCESSORIES, GIFTWARE, SALE, RETURN, CASH, BANK_TRANSFER, CHECK.

Report mapping:
- Store Placement Participation | Member 1: deliveries.placedt basis, stores registered by end date.
- Product Placement Coverage | Member 2: deliveries.placedt basis, store filter applied to matched lines only, zero-activity products retained when minimum lines is 0.
- Recorded Gross Sales by Store and Product | Member 3: sales only, movements.eventdt basis, no receipt join.
- Recorded Supplier Receipts by Store and Method | Member 4: receipts.recvdate basis, distinct receipt and sale counts.

ENVIRONMENT VARIABLES

The existing Java project uses these names:

- G15_DB_URL
  Default is jdbc:mysql://localhost:3306/G15_consign_v2. Point this at jdbc:mysql://localhost:3306/G15_consign only to revert to the old database.

- G15_DB_USER
  Default is root.

- G15_DB_PASSWORD
  Set locally before running Java code. Example for Windows PowerShell:

      $env:G15_DB_PASSWORD = "your local MySQL password"
      $env:G15_DB_URL = "jdbc:mysql://localhost:3306/G15_consign_v2"

System properties g15.db.url, g15.db.user, and g15.db.password also work in the existing Java project.

These SQL files do not read the Java environment variables. Pass MySQL credentials with the mysql client options or a client option file.

SCOPE NOTE

G15_consign stays untouched. Java DAOs were updated to v2 while SQL was prepared. No MySQL server was started, no SQL file was executed, and no database changes were made while preparing these files. The schema and mappings were prepared from static review of the project specifications and the initial creation script; expected counts are stated by the specification and are not live-verified.
