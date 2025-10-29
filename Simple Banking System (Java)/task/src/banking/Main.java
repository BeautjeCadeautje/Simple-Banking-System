package banking;

import java.sql.*;
import java.util.Scanner;
import java.util.Random;

class Account {
    private String cardNumber;
    private String pin;
    private int balance;

    public Account(String cardNumber, String pin, int balance) {
        this.cardNumber = cardNumber;
        this.pin = pin;
        this.balance = balance;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public String getPin() {
        return pin;
    }

    public int getBalance() {
        return balance;
    }
}

public class Main {
    private static final Scanner scanner = new Scanner(System.in);
    private static final Random random = new Random();
    private static Connection conn;
    private static String dbFileName;

    public static void main(String[] args) {
        // Parse database filename
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-fileName") && i + 1 < args.length) {
                dbFileName = args[i + 1];
                break;
            }
        }

        if (dbFileName == null) {
            System.out.println("Database file not specified. Use -fileName <filename>");
            return;
        }

        connectDB(dbFileName);
        createTableIfNotExists();

        boolean exit = false;
        while (!exit) {
            printMainMenu();
            String choice = scanner.nextLine();
            switch (choice) {
                case "1":
                    createAccount();
                    break;
                case "2":
                    logIntoAccount();
                    break;
                case "0":
                    System.out.println("Bye!");
                    exit = true;
                    break;
                default:
                    System.out.println("Invalid option!");
            }
        }

        closeDB();
    }

    private static void connectDB(String fileName) {
        String url = "jdbc:sqlite:" + fileName;
        try {
            conn = DriverManager.getConnection(url);
        } catch (SQLException e) {
            System.out.println("Cannot connect to database.");
            e.printStackTrace();
        }
    }

    private static void createTableIfNotExists() {
        String sql = "CREATE TABLE IF NOT EXISTS card (" +
                "id INTEGER PRIMARY KEY," +
                "number TEXT," +
                "pin TEXT," +
                "balance INTEGER DEFAULT 0" +
                ");";
        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private static void closeDB() {
        try {
            if (conn != null) conn.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private static void printMainMenu() {
        System.out.println("1. Create an account");
        System.out.println("2. Log into account");
        System.out.println("0. Exit");
    }

    private static void createAccount() {
        String cardNumber = generateCardNumber();
        String pin = String.format("%04d", random.nextInt(10000));
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO card (number, pin) VALUES (?, ?)")) {
            ps.setString(1, cardNumber);
            ps.setString(2, pin);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }

        System.out.println("Your card has been created");
        System.out.println("Your card number:");
        System.out.println(cardNumber);
        System.out.println("Your card PIN:");
        System.out.println(pin);
    }

    private static String generateCardNumber() {
        String bin = "400000";
        String accountNumber = String.format("%09d", random.nextInt(1_000_000_000));
        String partialCard = bin + accountNumber;
        int checksum = calculateLuhnChecksum(partialCard);
        return partialCard + checksum;
    }

    private static int calculateLuhnChecksum(String number) {
        int sum = 0;
        for (int i = 0; i < number.length(); i++) {
            int digit = Character.getNumericValue(number.charAt(i));
            if ((i + 1) % 2 != 0) {
                digit *= 2;
                if (digit > 9) digit -= 9;
            }
            sum += digit;
        }
        return (10 - (sum % 10)) % 10;
    }

    private static void logIntoAccount() {
        System.out.println("Enter your card number:");
        String cardNumber = scanner.nextLine();
        System.out.println("Enter your PIN:");
        String pin = scanner.nextLine();

        Account account = getAccountFromDB(cardNumber, pin);
        if (account != null) {
            System.out.println("You have successfully logged in!");
            accountMenu(account);
        } else {
            System.out.println("Wrong card number or PIN!");
        }
    }

    private static Account getAccountFromDB(String cardNumber, String pin) {
        String sql = "SELECT number, pin, balance FROM card WHERE number = ? AND pin = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cardNumber);
            ps.setString(2, pin);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new Account(rs.getString("number"), rs.getString("pin"), rs.getInt("balance"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    private static void accountMenu(Account account) {
        boolean loggedIn = true;
        while (loggedIn) {
            System.out.println("1. Balance");
            System.out.println("2. Add income");
            System.out.println("3. Do transfer");
            System.out.println("4. Close account");
            System.out.println("5. Log out");
            System.out.println("0. Exit");
            String choice = scanner.nextLine();
            switch (choice) {
                case "1":
                    System.out.println("Balance: " + getBalance(account));
                    break;
                case "2":
                    addIncome(account);
                    break;
                case "3":
                    doTransfer(account);
                    break;
                case "4":
                    closeAccount(account);
                    loggedIn = false;
                    break;
                case "5":
                    System.out.println("You have successfully logged out!");
                    loggedIn = false;
                    break;
                case "0":
                    System.out.println("Bye!");
                    closeDB();
                    System.exit(0);
                default:
                    System.out.println("Invalid option!");
            }
        }
    }

    private static int getBalance(Account account) {
        String sql = "SELECT balance FROM card WHERE number = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, account.getCardNumber());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt("balance");
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    private static void addIncome(Account account) {
        System.out.println("Enter income:");
        int income = Integer.parseInt(scanner.nextLine());
        String sql = "UPDATE card SET balance = balance + ? WHERE number = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, income);
            ps.setString(2, account.getCardNumber());
            ps.executeUpdate();
            System.out.println("Income was added!");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private static void doTransfer(Account account) {
        System.out.println("Transfer");
        System.out.println("Enter card number:");
        String receiverCard = scanner.nextLine();

        if (receiverCard.equals(account.getCardNumber())) {
            System.out.println("You can't transfer money to the same account!");
            return;
        }

        if (!validateLuhn(receiverCard)) {
            System.out.println("Probably you made a mistake in the card number. Please try again!");
            return;
        }

        if (!cardExists(receiverCard)) {
            System.out.println("Such a card does not exist.");
            return;
        }

        System.out.println("Enter how much money you want to transfer:");
        int amount = Integer.parseInt(scanner.nextLine());
        int currentBalance = getBalance(account);

        if (amount > currentBalance) {
            System.out.println("Not enough money!");
            return;
        }

        try {
            conn.setAutoCommit(false);
            try (PreparedStatement withdraw = conn.prepareStatement(
                    "UPDATE card SET balance = balance - ? WHERE number = ?");
                 PreparedStatement deposit = conn.prepareStatement(
                         "UPDATE card SET balance = balance + ? WHERE number = ?")) {
                withdraw.setInt(1, amount);
                withdraw.setString(2, account.getCardNumber());
                withdraw.executeUpdate();

                deposit.setInt(1, amount);
                deposit.setString(2, receiverCard);
                deposit.executeUpdate();

                conn.commit();
                System.out.println("Success!");
            } catch (SQLException e) {
                conn.rollback();
                e.printStackTrace();
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private static boolean validateLuhn(String number) {
        String partial = number.substring(0, number.length() - 1);
        int checksum = calculateLuhnChecksum(partial);
        return number.equals(partial + checksum);
    }

    private static boolean cardExists(String cardNumber) {
        String sql = "SELECT 1 FROM card WHERE number = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cardNumber);
            ResultSet rs = ps.executeQuery();
            return rs.next();
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    private static void closeAccount(Account account) {
        String sql = "DELETE FROM card WHERE number = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, account.getCardNumber());
            ps.executeUpdate();
            System.out.println("The account has been closed!");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
