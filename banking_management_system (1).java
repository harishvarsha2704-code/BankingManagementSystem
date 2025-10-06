import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.*;

public class BankingManagementSystem {
    
    private static Map<String, User> users = new HashMap<>(); // username -> User
    private static Map<String, Account> accounts = new HashMap<>(); // accNo -> Account
    private static List<Transaction> transactions = new ArrayList<>();
    private static Map<Integer, Loan> loans = new HashMap<>();

    private static final Scanner sc = new Scanner(System.in);
    private static final String USERS_FILE = "users.ser";
    private static final String ACCOUNTS_FILE = "accounts.ser";
    private static final String TRANSACTIONS_FILE = "transactions.ser";
    private static final String LOANS_FILE = "loans.ser";

    private static int nextAccountNumber = 100100; // simple auto-increment
    private static int nextLoanId = 1;

    
    private static final String ADMIN_USER = "admin";
    private static final String ADMIN_PASS = "admin123"; // will be hashed when stored

    public static void main(String[] args) {
        loadData();
        ensureDefaultAdmin();
        mainMenu();
        saveData();
        System.out.println("Exiting. Data saved.");
    }

    private static void mainMenu() {
        while (true) {
            System.out.println("\n=== Banking Management System ===");
            System.out.println("1) Register");
            System.out.println("2) Login");
            System.out.println("3) Admin Login");
            System.out.println("0) Exit");
            System.out.print("Choose: ");
            String c = sc.nextLine().trim();
            switch (c) {
                case "1": registerUser(); break;
                case "2": loginUser(); break;
                case "3": adminLogin(); break;
                case "0": return;
                default: System.out.println("Invalid choice");
            }
        }
    }

    
    private static void registerUser() {
        System.out.println("--- Register New User ---");
        System.out.print("Enter username: ");
        String username = sc.nextLine().trim();
        if (users.containsKey(username)) {
            System.out.println("Username already exists.");
            return;
        }
        System.out.print("Enter full name: ");
        String name = sc.nextLine().trim();
        System.out.print("Enter password: ");
        String pwd = sc.nextLine();
        String hash = hashPassword(pwd);
        User u = new User(username, name, hash);
        users.put(username, u);
        saveData();
        System.out.println("Registration successful. You can now login.");
    }

    private static void loginUser() {
        System.out.println("--- User Login ---");
        System.out.print("Username: ");
        String username = sc.nextLine().trim();
        System.out.print("Password: ");
        String pwd = sc.nextLine();
        User u = users.get(username);
        if (u == null) { System.out.println("No such user."); return; }
        if (!u.getPasswordHash().equals(hashPassword(pwd))) { System.out.println("Wrong password."); return; }
        if (!u.isEnabled()) { System.out.println("Account disabled. Contact admin."); return; }
        userMenu(u);
    }

    private static void userMenu(User u) {
        while (true) {
            System.out.println("\n--- Welcome, " + u.getFullName() + " ---");
            System.out.println("1) Create Bank Account (Savings/Current)");
            System.out.println("2) View My Accounts");
            System.out.println("3) Update Profile");
            System.out.println("4) Deposit");
            System.out.println("5) Withdraw");
            System.out.println("6) Fund Transfer");
            System.out.println("7) Mini-statement");
            System.out.println("8) Apply for Loan");
            System.out.println("0) Logout");
            System.out.print("Choose: ");
            String c = sc.nextLine().trim();
            switch (c) {
                case "1": createAccount(u); break;
                case "2": viewAccounts(u); break;
                case "3": updateProfile(u); break;
                case "4": deposit(u); break;
                case "5": withdraw(u); break;
                case "6": fundTransfer(u); break;
                case "7": miniStatement(u); break;
                case "8": applyLoan(u); break;
                case "0": saveData(); return;
                default: System.out.println("Invalid choice");
            }
        }
    }

    
    private static void createAccount(User u) {
        System.out.println("--- Create Account ---");
        System.out.print("Type (S for Savings, C for Current): ");
        String t = sc.nextLine().trim().toUpperCase();
        if (!(t.equals("S") || t.equals("C"))) { System.out.println("Invalid type"); return; }
        String type = t.equals("S") ? "Savings" : "Current";
        String accNo = String.valueOf(nextAccountNumber++);
        Account a = new Account(accNo, usernameFromUser(u), type);
        accounts.put(accNo, a);
        u.getAccountNos().add(accNo);
        saveData();
        System.out.println("Account created. Account No: " + accNo);
    }

    private static void viewAccounts(User u) {
        System.out.println("--- Your Accounts ---");
        if (u.getAccountNos().isEmpty()) { System.out.println("No accounts."); return; }
        for (String accNo : u.getAccountNos()) {
            Account a = accounts.get(accNo);
            if (a == null) continue;
            System.out.println(a);
        }
    }

    private static void updateProfile(User u) {
        System.out.println("--- Update Profile ---");
        System.out.print("New full name (leave blank keep): ");
        String name = sc.nextLine().trim();
        if (!name.isEmpty()) u.setFullName(name);
        System.out.print("Change password? (y/N): ");
        String ch = sc.nextLine().trim().toLowerCase();
        if (ch.equals("y")) {
            System.out.print("Enter new password: ");
            String p = sc.nextLine();
            u.setPasswordHash(hashPassword(p));
        }
        saveData();
        System.out.println("Profile updated.");
    }

    
    private static void deposit(User u) {
        System.out.println("--- Deposit ---");
        String accNo = chooseAccount(u);
        if (accNo == null) return;
        System.out.print("Amount to deposit: ");
        double amt = readDouble();
        if (amt <= 0) { System.out.println("Invalid amount"); return; }
        Account a = accounts.get(accNo);
        a.setBalance(a.getBalance() + amt);
        Transaction t = new Transaction(accNo, "DEPOSIT", amt);
        transactions.add(t);
        saveData();
        System.out.println("Deposited " + amt + " to " + accNo);
    }

    private static void withdraw(User u) {
        System.out.println("--- Withdraw ---");
        String accNo = chooseAccount(u);
        if (accNo == null) return;
        System.out.print("Amount to withdraw: ");
        double amt = readDouble();
        Account a = accounts.get(accNo);
        if (amt <= 0 || amt > a.getBalance()) { System.out.println("Insufficient funds or invalid amount."); return; }
        a.setBalance(a.getBalance() - amt);
        Transaction t = new Transaction(accNo, "WITHDRAW", amt);
        transactions.add(t);
        saveData();
        System.out.println("Withdrawn " + amt + " from " + accNo);
    }

    private static void fundTransfer(User u) {
        System.out.println("--- Fund Transfer ---");
        String fromAcc = chooseAccount(u);
        if (fromAcc == null) return;
        System.out.print("Enter beneficiary account no: ");
        String toAcc = sc.nextLine().trim();
        if (!accounts.containsKey(toAcc)) { System.out.println("Beneficiary not found."); return; }
        System.out.print("Amount to transfer: ");
        double amt = readDouble();
        Account aFrom = accounts.get(fromAcc);
        Account aTo = accounts.get(toAcc);
        if (amt <= 0 || amt > aFrom.getBalance()) { System.out.println("Insufficient funds or invalid amount."); return; }
        aFrom.setBalance(aFrom.getBalance() - amt);
        aTo.setBalance(aTo.getBalance() + amt);
        Transaction t1 = new Transaction(fromAcc, "TRANSFER_OUT", amt, "To:" + toAcc);
        Transaction t2 = new Transaction(toAcc, "TRANSFER_IN", amt, "From:" + fromAcc);
        transactions.add(t1); transactions.add(t2);
        saveData();
        System.out.println("Transferred " + amt + " from " + fromAcc + " to " + toAcc);
    }

    private static void miniStatement(User u) {
        System.out.println("--- Mini Statement ---");
        String accNo = chooseAccount(u);
        if (accNo == null) return;
        System.out.print("How many recent transactions to show? (default 5): ");
        String in = sc.nextLine().trim();
        int n = 5; try { if (!in.isEmpty()) n = Integer.parseInt(in); } catch (Exception e) { n = 5; }
        List<Transaction> list = new ArrayList<>();
        for (int i = transactions.size()-1; i >=0 && list.size() < n; i--) {
            Transaction t = transactions.get(i);
            if (t.getAccountNo().equals(accNo)) list.add(t);
        }
        if (list.isEmpty()) { System.out.println("No transactions."); return; }
        for (Transaction t : list) System.out.println(t);
    }

    
    private static void applyLoan(User u) {
        System.out.println("--- Apply for Loan ---");
        System.out.print("Enter loan amount: ");
        double amt = readDouble();
        if (amt <= 0) { System.out.println("Invalid amount"); return; }
        System.out.print("Enter tenure (months): ");
        int months = Integer.parseInt(sc.nextLine().trim());
        Loan loan = new Loan(nextLoanId++, usernameFromUser(u), amt, months);
        loans.put(loan.getId(), loan);
        saveData();
        System.out.println("Loan applied. Loan id: " + loan.getId() + ", status: " + loan.getStatus());
    }

    
    private static void adminLogin() {
        System.out.println("--- Admin Login ---");
        System.out.print("Admin username: ");
        String user = sc.nextLine().trim();
        System.out.print("Password: ");
        String pass = sc.nextLine();
        if (!user.equals(ADMIN_USER) || !hashPassword(pass).equals(users.get(ADMIN_USER).getPasswordHash())) { System.out.println("Invalid admin credentials."); return; }
        adminMenu();
    }

    private static void adminMenu() {
        while (true) {
            System.out.println("\n--- Admin Module ---");
            System.out.println("1) View all users");
            System.out.println("2) View all accounts");
            System.out.println("3) Enable/Disable user");
            System.out.println("4) Monitor transactions (recent)");
            System.out.println("5) Approve/Reject loans");
            System.out.println("6) Generate monthly statement for account");
            System.out.println("7) Balance summary");
            System.out.println("0) Logout");
            System.out.print("Choose: ");
            String c = sc.nextLine().trim();
            switch (c) {
                case "1": viewAllUsers(); break;
                case "2": viewAllAccounts(); break;
                case "3": toggleUser(); break;
                case "4": monitorTransactions(); break;
                case "5": manageLoans(); break;
                case "6": generateMonthlyStatement(); break;
                case "7": balanceSummary(); break;
                case "0": saveData(); return;
                default: System.out.println("Invalid");
            }
        }
    }

    private static void viewAllUsers() {
        System.out.println("--- Users ---");
        for (User u : users.values()) {
            System.out.println(u.brief());
        }
    }

    private static void viewAllAccounts() {
        System.out.println("--- Accounts ---");
        for (Account a : accounts.values()) System.out.println(a);
    }

    private static void toggleUser() {
        System.out.print("Enter username to enable/disable: ");
        String u = sc.nextLine().trim();
        User user = users.get(u);
        if (user == null) { System.out.println("No such user"); return; }
        user.setEnabled(!user.isEnabled());
        System.out.println("User " + u + " enabled=" + user.isEnabled());
        saveData();
    }

    private static void monitorTransactions() {
        System.out.println("--- Recent Transactions ---");
        int show = Math.min(20, transactions.size());
        for (int i = transactions.size()-1; i >= Math.max(0, transactions.size()-show); i--) {
            System.out.println(transactions.get(i));
        }
    }

    private static void manageLoans() {
        System.out.println("--- Loans ---");
        for (Loan l : loans.values()) System.out.println(l);
        System.out.print("Enter loan id to act on (or blank): ");
        String in = sc.nextLine().trim();
        if (in.isEmpty()) return;
        int id = Integer.parseInt(in);
        Loan loan = loans.get(id);
        if (loan == null) { System.out.println("Not found"); return; }
        System.out.print("Approve (A) / Reject (R) / Skip (S): ");
        String act = sc.nextLine().trim().toUpperCase();
        if (act.equals("A")) loan.setStatus("APPROVED");
        else if (act.equals("R")) loan.setStatus("REJECTED");
        else System.out.println("Skipped");
        saveData();
    }

    private static void generateMonthlyStatement() {
        System.out.print("Enter account no: ");
        String acc = sc.nextLine().trim();
        if (!accounts.containsKey(acc)) { System.out.println("No such account"); return; }
        System.out.print("Enter month-year (MM-yyyy) e.g. 09-2025: ");
        String my = sc.nextLine().trim();
        SimpleDateFormat sdf = new SimpleDateFormat("MM-yyyy");
        System.out.println("--- Monthly Statement for " + acc + " (" + my + ") ---");
        boolean found=false;
        for (Transaction t : transactions) {
            if (t.getAccountNo().equals(acc) && sdf.format(t.getDate()).equals(my)) {
                System.out.println(t); found=true;
            }
        }
        if (!found) System.out.println("No transactions in that month.");
    }

    private static void balanceSummary() {
        double total = 0;
        for (Account a : accounts.values()) total += a.getBalance();
        System.out.println("Total deposits across all accounts: " + total);
    }

    
    private static String chooseAccount(User u) {
        if (u.getAccountNos().isEmpty()) { System.out.println("No accounts. Create one first."); return null; }
        System.out.println("Select account:");
        for (int i=0;i<u.getAccountNos().size();i++) System.out.println((i+1)+") " + u.getAccountNos().get(i));
        System.out.print("Choose number: ");
        try {
            int idx = Integer.parseInt(sc.nextLine().trim())-1;
            if (idx<0 || idx>=u.getAccountNos().size()) { System.out.println("Invalid"); return null; }
            return u.getAccountNos().get(idx);
        } catch (Exception e) { System.out.println("Invalid"); return null; }
    }

    private static double readDouble() {
        try { return Double.parseDouble(sc.nextLine().trim()); } catch (Exception e) { return -1; }
    }

    private static String usernameFromUser(User u) { return u.getUsername(); }

    
    private static void loadData() {
        users = readObject(USERS_FILE, new HashMap<String, User>());
        accounts = readObject(ACCOUNTS_FILE, new HashMap<String, Account>());
        transactions = readObject(TRANSACTIONS_FILE, new ArrayList<Transaction>());
        loans = readObject(LOANS_FILE, new HashMap<Integer, Loan>());
        // compute nextAccountNumber
        for (String acc : accounts.keySet()) {
            try { int n = Integer.parseInt(acc); if (n >= nextAccountNumber) nextAccountNumber = n+1; } catch (Exception ignored) {}
        }
        for (int id : loans.keySet()) if (id >= nextLoanId) nextLoanId = id+1;
    }

    @SuppressWarnings("unchecked")
    private static <T> T readObject(String file, T def) {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            return (T) ois.readObject();
        } catch (Exception e) {
            return def;
        }
    }

    private static void saveData() {
        writeObject(USERS_FILE, users);
        writeObject(ACCOUNTS_FILE, accounts);
        writeObject(TRANSACTIONS_FILE, transactions);
        writeObject(LOANS_FILE, loans);
    }

    private static void writeObject(String file, Object obj) {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(file))) {
            oos.writeObject(obj);
        } catch (Exception e) { System.err.println("Failed to save " + file + ": " + e.getMessage()); }
    }

    private static void ensureDefaultAdmin() {
        if (!users.containsKey(ADMIN_USER)) {
            users.put(ADMIN_USER, new User(ADMIN_USER, "Administrator", hashPassword(ADMIN_PASS)));
        }
    }

    
    private static String hashPassword(String pwd) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(pwd.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) { throw new RuntimeException(e); }
    }

    
    public static class User implements Serializable {
        private String username;
        private String fullName;
        private String passwordHash;
        private boolean enabled = true;
        private List<String> accountNos = new ArrayList<>();

        public User(String username, String fullName, String passwordHash) {
            this.username = username; this.fullName = fullName; this.passwordHash = passwordHash;
        }
        public String getUsername(){return username;} public String getFullName(){return fullName;} public void setFullName(String n){fullName=n;}
        public String getPasswordHash(){return passwordHash;} public void setPasswordHash(String h){passwordHash=h;}
        public boolean isEnabled(){return enabled;} public void setEnabled(boolean e){enabled=e;}
        public List<String> getAccountNos(){return accountNos;}
        public String brief(){ return username+" ("+fullName+") enabled="+enabled+" accounts="+accountNos.size(); }
    }

    public static class Account implements Serializable {
        private String accountNo;
        private String ownerUsername;
        private String type; // Savings/Current
        private double balance = 0.0;
        private boolean enabled = true;
        public Account(String no, String owner, String type){this.accountNo=no;this.ownerUsername=owner;this.type=type;}
        public String getAccountNo(){return accountNo;} public String getOwner(){return ownerUsername;} public String getType(){return type;}
        public double getBalance(){return balance;} public void setBalance(double b){balance=b;}
        public String toString(){ return "Acc:"+accountNo+" Owner:"+ownerUsername+" Type:"+type+" Bal:"+balance+" enabled="+enabled; }
    }

    public static class Transaction implements Serializable {
        private String accountNo;
        private String type;
        private double amount;
        private Date date;
        private String note;
        public Transaction(String acc, String type, double amt){this(acc,type,amt,"");}
        public Transaction(String acc, String type, double amt, String note){this.accountNo=acc;this.type=type;this.amount=amt;this.note=note;this.date=new Date();}
        public String getAccountNo(){return accountNo;} public Date getDate(){return date;}
        public String toString(){ return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(date)+" | "+accountNo+" | "+type+" | "+amount+" "+note; }
    }

    public static class Loan implements Serializable {
        private int id; private String username; private double amount; private int months; private String status = "PENDING";
        public Loan(int id, String u, double a, int m){this.id=id;this.username=u;this.amount=a;this.months=m;}
        public int getId(){return id;} public String getStatus(){return status;} public void setStatus(String s){status=s;}
        public String toString(){ return "Loan#"+id+" user="+username+" amt="+amount+" months="+months+" status="+status; }
    }
}
