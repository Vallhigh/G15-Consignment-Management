GROUP 15 - FIRST PORTION: PROJECT FOUNDATION

1. Create the MySQL database by running your provided GROUP15 Project Initial DB Creation Script.
   It creates and populates the database named G15_consign.
2. Ensure MySQL is running.
3. Open src/main/java/util/DBConnector.java and change PASSWORD to your local MySQL root password.
4. Ensure Java 21 and Maven are installed.
5. From this folder run:
      mvn clean compile
      mvn exec:java

The code follows the reference project's MVC separation: view, controller, model, and util/DBConnector.
