import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TiffinSubscriptionSystem extends JFrame {
    private static final Color GREEN = new Color(13, 133, 96);
    private static final Color MINT = new Color(225, 248, 239);
    private static final Color BG = new Color(246, 249, 248);
    private static final Color TEXT = new Color(35, 48, 45);
    private static final File DATA_FILE = new File("tiffin_data.dat");

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private AppData data = new AppData();
    private final CustomerModel customerModel = new CustomerModel();
    private final OrderModel orderModel = new OrderModel();
    private final MenuModel menuModel = new MenuModel();
    private final FeedbackModel feedbackModel = new FeedbackModel();
    private final SpecialRequestModel requestModel = new SpecialRequestModel();

    private JTable customerTable, orderTable, menuTable, feedbackTable;
    private JTextField nameField, phoneField, searchField, caloriesField;
    private JComboBox<String> mealPreferenceBox, orderCustomerBox, festivalBox, ratingBox;
    private JTextArea customMealArea, vegMenuArea, nonVegMenuArea, instructionsArea, feedbackArea;
    private JPanel customMealPanel;
    private JSpinner menuDateSpinner, orderDateSpinner, rotiSpinner;
    private JCheckBox extraSabjiBox, extraCurryBox, cancelBox;
    private JLabel calorieTrackerLabel, todayOrdersLabel;
    private JLabel adminOrdersMetric, adminRevenueMetric, adminRequestsMetric;
    private Customer selectedCustomer;
    private boolean adminSession;
    private Customer loggedInCustomer;
    private JTextField loginUserField;
    private JPasswordField loginPasswordField;

    public TiffinSubscriptionSystem() {
        installFlatLafIfAvailable();
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) { saveAsync(true); }
        });
        buildPublicUI();
        loadAsync();
    }

    private void installFlatLafIfAvailable() {
        try {
            Class<?> laf = Class.forName("com.formdev.flatlaf.FlatLightLaf");
            laf.getMethod("setup").invoke(null);
        } catch (Exception ignored) {
            UIManager.put("Button.arc", 14);
            UIManager.put("Component.arc", 14);
        }
    }

    private void buildUI() {
        setTitle("TiffinFlow | Smart Indian Tiffin Service");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(1280, 780);
        setMinimumSize(new Dimension(1080, 650));
        setLocationRelativeTo(null);
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(BG);
        root.setBorder(new EmptyBorder(18, 24, 24, 24));
        setContentPane(root);
        root.add(header(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("SansSerif", Font.BOLD, 14));
        // Menu is deliberately first: it is the customer-facing showcase.
        tabs.addTab("Dashboard", adminDashboardPanel());
        tabs.addTab("Orders & Revenue", adminOrdersPanel());
        tabs.addTab("Customer Special Requests", specialRequestsPanel());
        root.add(tabs, BorderLayout.CENTER);
    }

    private JPanel header() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        JLabel title = new JLabel("TiffinFlow");
        title.setFont(new Font("SansSerif", Font.BOLD, 29));
        title.setForeground(GREEN);
        JLabel subtitle = new JLabel(adminSession ? "Administrator control centre" : "Fresh Indian meals, your way");
        subtitle.setForeground(new Color(100, 115, 110));
        JPanel words = new JPanel(); words.setOpaque(false);
        words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS)); words.add(title); words.add(subtitle);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); actions.setOpaque(false);
        if (adminSession) { JButton save = button("Save Data", GREEN); save.addActionListener(e -> saveAsync(false)); actions.add(save); }
        JButton logout = button("Logout", new Color(95, 108, 104)); logout.addActionListener(e -> logout()); actions.add(logout);
        panel.add(words, BorderLayout.WEST); panel.add(actions, BorderLayout.EAST);
        return panel;
    }

    private void buildPublicUI() {
        adminSession = false; loggedInCustomer = null;
        setTitle("TiffinFlow | Fresh Indian Tiffin Menu");
        setSize(1180, 740); setMinimumSize(new Dimension(950, 600)); setLocationRelativeTo(null);
        JPanel root = new JPanel(new BorderLayout(0, 14)); root.setBackground(BG); root.setBorder(new EmptyBorder(18, 24, 24, 24));
        JPanel header = new JPanel(new BorderLayout()); header.setOpaque(false);
        JLabel brand = new JLabel("TiffinFlow"); brand.setFont(new Font("SansSerif", Font.BOLD, 29)); brand.setForeground(GREEN);
        JLabel subtitle = new JLabel("Browse today's fresh Indian meals - registration is optional until you want to subscribe."); subtitle.setForeground(new Color(95,112,105));
        JPanel words = new JPanel(); words.setOpaque(false); words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS)); words.add(brand); words.add(subtitle);
        JButton adminLogin = button("Admin Login", new Color(95,108,104)); adminLogin.addActionListener(e -> showAdminLoginDialog());
        header.add(words, BorderLayout.WEST); header.add(adminLogin, BorderLayout.EAST); root.add(header, BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane(); tabs.setFont(new Font("SansSerif", Font.BOLD, 14));
        tabs.addTab("Today's Indian Menu", customerMenuPanel()); tabs.addTab("Register for Tiffin", registrationPanel());
        tabs.addTab("Order / Change My Tiffin", customerOrderPanel()); tabs.addTab("Special Day Request", specialDayRequestPanel()); tabs.addTab("Calorie Tracker", caloriePanel());
        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root); revalidate(); repaint();
    }

    private void showAdminLoginDialog() {
        JDialog dialog = new JDialog(this, "Administrator Login", true); dialog.setSize(390, 310); dialog.setLocationRelativeTo(this);
        JPanel panel = new JPanel(); panel.setBackground(Color.WHITE); panel.setBorder(new EmptyBorder(25,25,25,25)); panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.add(title("Administrator Login")); panel.add(Box.createVerticalStrut(18)); panel.add(label("USERNAME"));
        loginUserField = new JTextField(); style(loginUserField); panel.add(loginUserField); panel.add(Box.createVerticalStrut(12)); panel.add(label("PASSWORD"));
        loginPasswordField = new JPasswordField(); style(loginPasswordField); panel.add(loginPasswordField); panel.add(Box.createVerticalStrut(18));
        JButton login = button("Login", GREEN); login.addActionListener(e -> { if (!"admin".equals(loginUserField.getText().trim()) || !"admin123".equals(new String(loginPasswordField.getPassword()))) { error("Invalid administrator username or password."); return; } dialog.dispose(); adminSession = true; setSize(1280,780); setMinimumSize(new Dimension(1080,650)); buildUI(); refreshAll(); }); panel.add(login);
        dialog.setContentPane(panel); dialog.setVisible(true);
    }

    private void logout() {
        int choice = JOptionPane.showConfirmDialog(this, "Log out of this account?", "Logout", JOptionPane.YES_NO_OPTION);
        if (choice == JOptionPane.YES_OPTION) { saveAsync(false); selectedCustomer = null; buildPublicUI(); }
    }

    private JPanel customerMenuPanel() {
        JPanel panel = new JPanel(new BorderLayout()); panel.setBackground(BG); panel.setBorder(new EmptyBorder(18, 0, 0, 0));
        JPanel card = roundedPanel(Color.WHITE); card.setLayout(new BorderLayout(0, 12)); card.setBorder(new EmptyBorder(20,20,20,20));
        JPanel heading = new JPanel(new BorderLayout(0, 10)); heading.setOpaque(false); heading.add(title("Today's Available Indian Meals"), BorderLayout.NORTH);
        FoodHeroPanel hero = new FoodHeroPanel(); hero.setPreferredSize(new Dimension(0, 155)); heading.add(hero, BorderLayout.CENTER); card.add(heading, BorderLayout.NORTH);
        JTable customerMenuTable = new JTable(menuModel); styleTable(customerMenuTable); customerMenuTable.setEnabled(false); card.add(new JScrollPane(customerMenuTable), BorderLayout.CENTER);
        panel.add(card, BorderLayout.CENTER); return panel;
    }

    private JPanel customerOrderPanel() {
        JPanel panel = new JPanel(new BorderLayout(16, 0)); panel.setBackground(BG); panel.setBorder(new EmptyBorder(18,0,0,0));
        JPanel form = roundedPanel(Color.WHITE); form.setPreferredSize(new Dimension(360,0)); form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS)); form.setBorder(new EmptyBorder(20,20,20,20));
        form.add(title("Order or Change Your Tiffin")); form.add(Box.createVerticalStrut(12));
        JTextField phone = field(form, "REGISTERED 10-DIGIT PHONE"); form.add(label("DELIVERY DATE")); JSpinner date = dateSpinner(); style(date); form.add(date); form.add(Box.createVerticalStrut(10));
        form.add(label("MEAL TYPE")); JComboBox<String> meal = new JComboBox<String>(new String[]{"Veg", "Non-Veg"}); style(meal); form.add(meal); form.add(Box.createVerticalStrut(10));
        form.add(label("CHAPATI / ROTI QUANTITY")); JSpinner rotis = new JSpinner(new SpinnerNumberModel(4,1,15,1)); style(rotis); form.add(rotis);
        JCheckBox sabji = new JCheckBox("Add extra sabji / vegetable (+ Rs.25)"); JCheckBox curry = new JCheckBox("Add extra curry / dal (+ Rs.30)"); JCheckBox cancel = new JCheckBox("Cancel this date (Off Day)");
        for (JCheckBox box : new JCheckBox[]{sabji,curry,cancel}) { box.setOpaque(false); box.setForeground(TEXT); form.add(box); }
        form.add(label("FESTIVAL ADD-ON")); JComboBox<String> festival = new JComboBox<String>(new String[]{"No Festival Add-on","Diwali Sweets Box (+ Rs.120)","Holi Gujiya Pack (+ Rs.90)","Ugadi Special (+ Rs.110)"}); style(festival); form.add(festival);
        form.add(label("SPECIAL INSTRUCTIONS")); JTextArea instructions = textArea("No onion, extra lemon, less spicy, add salad"); form.add(new JScrollPane(instructions)); form.add(Box.createVerticalStrut(12));
        JButton order = button("Place / Update Daily Order", GREEN); order.addActionListener(e -> placeCustomerOrder(phone.getText().trim(), dateValue(date), String.valueOf(meal.getSelectedItem()), (Integer)rotis.getValue(), sabji.isSelected(), curry.isSelected(), String.valueOf(festival.getSelectedItem()), instructions.getText().trim(), cancel.isSelected())); form.add(order);

        JPanel guide = roundedPanel(Color.WHITE); guide.setBorder(new EmptyBorder(28,28,28,28)); guide.setLayout(new BoxLayout(guide, BoxLayout.Y_AXIS)); guide.add(title("Your meal, your control")); guide.add(Box.createVerticalStrut(12));
        JLabel text = new JLabel("<html>Use your registered phone number to order meals, add extras, request an off day, or select a festival special.<br><br>Prices are calculated automatically and sent to the admin revenue tracker.</html>"); text.setForeground(TEXT); guide.add(text);
        panel.add(form, BorderLayout.WEST); panel.add(guide, BorderLayout.CENTER); return panel;
    }

    private JPanel specialDayRequestPanel() {
        JPanel panel = new JPanel(new GridBagLayout()); panel.setBackground(BG); panel.setBorder(new EmptyBorder(18,0,0,0));
        JPanel form = roundedPanel(Color.WHITE); form.setPreferredSize(new Dimension(500,440)); form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS)); form.setBorder(new EmptyBorder(26,26,26,26));
        form.add(title("Special Day Menu Request")); form.add(Box.createVerticalStrut(8)); JLabel hint = new JLabel("Request a one-time menu change for a birthday, fast, festival, or medical diet."); hint.setForeground(new Color(95,112,105)); form.add(hint); form.add(Box.createVerticalStrut(18));
        JTextField phone = field(form,"REGISTERED 10-DIGIT PHONE"); form.add(label("REQUEST DATE")); JSpinner date = dateSpinner(); style(date); form.add(date); form.add(Box.createVerticalStrut(10)); form.add(label("REQUEST DETAILS")); JTextArea request = textArea("Example: Jain food for a family function, no onion-garlic, extra rotis."); form.add(new JScrollPane(request)); form.add(Box.createVerticalStrut(14));
        JButton send = button("Send Special Request", GREEN); send.addActionListener(e -> saveSpecialRequest(phone.getText().trim(), dateValue(date), request.getText().trim())); form.add(send); panel.add(form); return panel;
    }

    private JPanel adminDashboardPanel() {
        JPanel panel = new JPanel(new BorderLayout(0,18)); panel.setBackground(BG); panel.setBorder(new EmptyBorder(18,0,0,0));
        JPanel cards = new JPanel(new GridLayout(1,3,16,0)); cards.setOpaque(false); adminOrdersMetric = metricLabel("0"); adminRevenueMetric = metricLabel("Rs.0"); adminRequestsMetric = metricLabel("0"); cards.add(metricCard("TOTAL ORDERS",adminOrdersMetric)); cards.add(metricCard("ORDER REVENUE",adminRevenueMetric)); cards.add(metricCard("PENDING SPECIAL REQUESTS",adminRequestsMetric));
        JPanel note = roundedPanel(Color.WHITE); note.setBorder(new EmptyBorder(28,28,28,28)); note.add(new JLabel("<html><b>Admin tracking dashboard</b><br><br>Track customer orders, cancellation status, special-day requests, prices, and revenue in real time.</html>")); panel.add(cards,BorderLayout.NORTH); panel.add(note,BorderLayout.CENTER); return panel;
    }

    private JPanel adminOrdersPanel() {
        JPanel panel = new JPanel(new BorderLayout()); panel.setBackground(BG); panel.setBorder(new EmptyBorder(18,0,0,0)); JPanel card=roundedPanel(Color.WHITE); card.setLayout(new BorderLayout(0,12)); card.setBorder(new EmptyBorder(20,20,20,20)); card.add(title("Customer Orders and Revenue"),BorderLayout.NORTH); JTable table=new JTable(orderModel); styleTable(table); card.add(new JScrollPane(table),BorderLayout.CENTER); panel.add(card); return panel;
    }

    private JPanel specialRequestsPanel() {
        JPanel panel = new JPanel(new BorderLayout()); panel.setBackground(BG); panel.setBorder(new EmptyBorder(18,0,0,0)); JPanel card=roundedPanel(Color.WHITE); card.setLayout(new BorderLayout(0,12)); card.setBorder(new EmptyBorder(20,20,20,20)); card.add(title("Special-Day Menu Requests"),BorderLayout.NORTH); JTable table=new JTable(requestModel); styleTable(table); card.add(new JScrollPane(table),BorderLayout.CENTER); panel.add(card); return panel;
    }

    private JPanel registrationPanel() {
        JPanel panel = new JPanel(new GridBagLayout()); panel.setBackground(BG);
        JPanel form = roundedPanel(Color.WHITE); form.setPreferredSize(new Dimension(440, 500)); form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS)); form.setBorder(new EmptyBorder(28,28,28,28));
        form.add(title("Tiffin Registration")); form.add(Box.createVerticalStrut(8));
        JLabel note = new JLabel("Create your subscription after exploring the menu."); note.setForeground(new Color(95,112,105)); form.add(note); form.add(Box.createVerticalStrut(18));
        JTextField customerName = field(form, "YOUR NAME"); JTextField customerPhone = field(form, "10-DIGIT PHONE");
        form.add(label("MEAL PREFERENCE")); JComboBox<String> preference = new JComboBox<String>(new String[]{"Veg", "Non-Veg", "Custom"}); style(preference); form.add(preference);
        JPanel custom = new JPanel(); custom.setOpaque(false); custom.setLayout(new BoxLayout(custom, BoxLayout.Y_AXIS)); custom.setBorder(new EmptyBorder(12,0,0,0)); custom.add(label("CUSTOM MEAL REQUEST")); JTextArea customText = textArea("Example: Jain meal, 6 rotis, no onion"); custom.add(new JScrollPane(customText)); custom.setVisible(false); form.add(custom); form.add(Box.createVerticalStrut(18));
        preference.addActionListener(e -> { custom.setVisible(preference.getSelectedIndex() == 2); form.revalidate(); });
        JButton register = button("Register for Tiffin", GREEN); register.addActionListener(e -> registerPublicCustomer(customerName, customerPhone, preference, customText)); form.add(register);
        panel.add(form); return panel;
    }

    private void registerPublicCustomer(JTextField nameField, JTextField phoneField, JComboBox<String> preferenceBox, JTextArea customField) {
        String name = nameField.getText().trim(), phone = phoneField.getText().trim(), preference = String.valueOf(preferenceBox.getSelectedItem()), custom = customField.getText().trim();
        if (!name.matches("[A-Za-z][A-Za-z .'-]{1,49}")) { error("Enter a valid name using letters and spaces only."); return; }
        if (!phone.matches("\\d{10}")) { error("Phone number must be exactly 10 digits."); return; }
        if ("Custom".equals(preference) && custom.isEmpty()) { error("Describe your custom meal request."); return; }
        for (Customer customer : data.customers) if (customer.phone.equals(phone)) { error("This phone number is already registered."); return; }
        data.customers.add(new Customer(UUID.randomUUID().toString(), name, phone, preference, custom)); saveAsync(false); refreshAll();
        JOptionPane.showMessageDialog(this, "Registration successful! Our tiffin team will confirm your subscription.", "Welcome to TiffinFlow", JOptionPane.INFORMATION_MESSAGE);
        nameField.setText(""); phoneField.setText(""); preferenceBox.setSelectedIndex(0); customField.setText("");
    }

    private JPanel menuPanel() {
        JPanel panel = new JPanel(new BorderLayout(16, 0));
        panel.setBackground(BG); panel.setBorder(new EmptyBorder(18, 0, 0, 0));
        JPanel form = roundedPanel(Color.WHITE);
        form.setPreferredSize(new Dimension(365, 0)); form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBorder(new EmptyBorder(20, 20, 20, 20));
        form.add(title("Create Daily Indian Menu")); form.add(Box.createVerticalStrut(12));
        form.add(label("MENU DATE")); menuDateSpinner = dateSpinner(); style(menuDateSpinner); form.add(menuDateSpinner);
        form.add(Box.createVerticalStrut(10)); form.add(label("VEG MENU"));
        vegMenuArea = textArea("Roti, Dal Tadka, Paneer Masala, Jeera Rice, Salad"); form.add(new JScrollPane(vegMenuArea));
        form.add(Box.createVerticalStrut(10)); form.add(label("NON-VEG MENU"));
        nonVegMenuArea = textArea("Roti, Chicken Curry, Jeera Rice, Salad"); form.add(new JScrollPane(nonVegMenuArea));
        form.add(Box.createVerticalStrut(10)); caloriesField = field(form, "TOTAL CALORIES FOR THIS MENU");
        JButton publish = button("Publish / Update Menu", GREEN); publish.addActionListener(e -> saveMenu()); form.add(publish);

        JPanel list = roundedPanel(Color.WHITE); list.setLayout(new BorderLayout(0, 12)); list.setBorder(new EmptyBorder(20, 20, 20, 20));
        list.add(title("Available Daily Menus"), BorderLayout.NORTH);
        menuTable = new JTable(menuModel); styleTable(menuTable); list.add(new JScrollPane(menuTable), BorderLayout.CENTER);
        panel.add(form, BorderLayout.WEST); panel.add(list, BorderLayout.CENTER);
        return panel;
    }

    private JPanel subscriptionsPanel() {
        JPanel panel = new JPanel(new BorderLayout(16, 0));
        panel.setBackground(BG); panel.setBorder(new EmptyBorder(18, 0, 0, 0));
        JPanel form = roundedPanel(Color.WHITE);
        form.setPreferredSize(new Dimension(320, 0)); form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBorder(new EmptyBorder(20, 20, 20, 20));
        form.add(title("Customer Subscription")); form.add(Box.createVerticalStrut(16));
        nameField = field(form, "CUSTOMER NAME"); phoneField = field(form, "10-DIGIT PHONE");
        form.add(label("DAILY MEAL PREFERENCE"));
        mealPreferenceBox = new JComboBox<String>(new String[]{"Veg", "Non-Veg", "Custom"}); style(mealPreferenceBox); form.add(mealPreferenceBox);
        customMealPanel = new JPanel(); customMealPanel.setOpaque(false); customMealPanel.setLayout(new BoxLayout(customMealPanel, BoxLayout.Y_AXIS));
        customMealPanel.setBorder(new EmptyBorder(12, 0, 0, 0)); customMealPanel.add(label("CUSTOM MEAL REQUEST"));
        customMealArea = textArea("Example: 6 rotis, dal, no onion, extra salad"); customMealPanel.add(new JScrollPane(customMealArea));
        customMealPanel.setVisible(false); form.add(customMealPanel); form.add(Box.createVerticalStrut(14));
        mealPreferenceBox.addActionListener(e -> { customMealPanel.setVisible(mealPreferenceBox.getSelectedIndex() == 2); form.revalidate(); });
        JButton add = button("Add / Update Customer", GREEN); add.addActionListener(e -> saveCustomer()); form.add(add);
        JButton clear = button("Clear Form", new Color(95, 108, 104)); clear.addActionListener(e -> clearCustomerForm()); form.add(Box.createVerticalStrut(8)); form.add(clear);

        JPanel list = roundedPanel(Color.WHITE); list.setLayout(new BorderLayout(0, 12)); list.setBorder(new EmptyBorder(20, 20, 20, 20));
        JPanel top = new JPanel(new BorderLayout(10, 0)); top.setOpaque(false); top.add(title("Subscribers"), BorderLayout.WEST);
        searchField = new JTextField(); searchField.setPreferredSize(new Dimension(250, 38)); searchField.putClientProperty("JTextField.placeholderText", "Search name or phone..."); style(searchField);
        searchField.getDocument().addDocumentListener(new DocumentListener() { public void insertUpdate(DocumentEvent e){refreshCustomers();} public void removeUpdate(DocumentEvent e){refreshCustomers();} public void changedUpdate(DocumentEvent e){refreshCustomers();} });
        top.add(searchField, BorderLayout.EAST); list.add(top, BorderLayout.NORTH);
        customerTable = new JTable(customerModel); styleTable(customerTable); customerTable.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting() && customerTable.getSelectedRow() >= 0) { selectedCustomer = customerModel.rows.get(customerTable.getSelectedRow()); fillCustomerForm(selectedCustomer); } });
        list.add(new JScrollPane(customerTable), BorderLayout.CENTER);
        JButton delete = button("Delete Selected", new Color(195, 69, 64)); delete.addActionListener(e -> deleteCustomer()); list.add(delete, BorderLayout.SOUTH);
        panel.add(form, BorderLayout.WEST); panel.add(list, BorderLayout.CENTER); return panel;
    }

    private JPanel orderPanel() {
        JPanel panel = new JPanel(new BorderLayout(16, 0)); panel.setBackground(BG); panel.setBorder(new EmptyBorder(18, 0, 0, 0));
        JPanel form = roundedPanel(Color.WHITE); form.setPreferredSize(new Dimension(350, 0)); form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS)); form.setBorder(new EmptyBorder(20,20,20,20));
        form.add(title(adminSession ? "Daily Meal Change / Off Day" : "My Meal Change / Off Day")); form.add(Box.createVerticalStrut(12));
        form.add(label("CUSTOMER")); orderCustomerBox = new JComboBox<String>(); style(orderCustomerBox); form.add(orderCustomerBox);
        orderCustomerBox.setEnabled(adminSession);
        form.add(Box.createVerticalStrut(10)); form.add(label("DELIVERY DATE")); orderDateSpinner = dateSpinner(); style(orderDateSpinner); form.add(orderDateSpinner);
        form.add(Box.createVerticalStrut(10)); form.add(label("CHAPATI / ROTI QUANTITY")); rotiSpinner = new JSpinner(new SpinnerNumberModel(4, 1, 15, 1)); style(rotiSpinner); form.add(rotiSpinner);
        extraSabjiBox = new JCheckBox("Add extra sabji / vegetable"); extraCurryBox = new JCheckBox("Add extra curry / dal"); cancelBox = new JCheckBox("Cancel tiffin for this day (Off Day)");
        for (JCheckBox box : new JCheckBox[]{extraSabjiBox, extraCurryBox, cancelBox}) { box.setOpaque(false); box.setForeground(TEXT); form.add(box); }
        form.add(Box.createVerticalStrut(10)); form.add(label("FESTIVAL ADD-ON")); festivalBox = new JComboBox<String>(new String[]{"No Festival Add-on", "Diwali Sweets Box", "Holi Gujiya Pack", "Ugadi Special"}); style(festivalBox); form.add(festivalBox);
        form.add(Box.createVerticalStrut(10)); form.add(label("SPECIAL INSTRUCTIONS")); instructionsArea = textArea("No onion, extra lemon, less spicy, add salad"); form.add(new JScrollPane(instructionsArea));
        JButton save = button("Save Daily Request", GREEN); save.addActionListener(e -> saveOrder()); form.add(Box.createVerticalStrut(12)); form.add(save);

        JPanel list = roundedPanel(Color.WHITE); list.setLayout(new BorderLayout(0, 12)); list.setBorder(new EmptyBorder(20,20,20,20)); list.add(title("Daily Delivery & Cancellation List"), BorderLayout.NORTH);
        orderTable = new JTable(orderModel); styleTable(orderTable); list.add(new JScrollPane(orderTable), BorderLayout.CENTER);
        JButton delete = button("Delete Selected Request", new Color(195,69,64)); delete.addActionListener(e -> { if (orderTable.getSelectedRow() >= 0) { data.orders.remove(orderModel.rows.get(orderTable.getSelectedRow())); refreshAll(); saveAsync(false); } }); list.add(delete, BorderLayout.SOUTH);
        panel.add(form, BorderLayout.WEST); panel.add(list, BorderLayout.CENTER); return panel;
    }

    private JPanel caloriePanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 16)); panel.setBackground(BG); panel.setBorder(new EmptyBorder(18,0,0,0));
        JPanel tracker = roundedPanel(Color.WHITE); tracker.setBorder(new EmptyBorder(28, 30, 28, 30)); tracker.setLayout(new BoxLayout(tracker, BoxLayout.Y_AXIS));
        tracker.add(title("Daily Calorie Tracker")); tracker.add(Box.createVerticalStrut(10));
        JLabel info = new JLabel("Select a menu from the Menu screen. This tracker totals calories for all meals available today."); info.setForeground(new Color(95,112,105)); tracker.add(info); tracker.add(Box.createVerticalStrut(18));
        calorieTrackerLabel = new JLabel("0 kcal available today"); calorieTrackerLabel.setFont(new Font("SansSerif", Font.BOLD, 30)); calorieTrackerLabel.setForeground(GREEN); tracker.add(calorieTrackerLabel);
        todayOrdersLabel = new JLabel("0 confirmed tiffins scheduled today"); todayOrdersLabel.setFont(new Font("SansSerif", Font.PLAIN, 15)); todayOrdersLabel.setForeground(TEXT); tracker.add(Box.createVerticalStrut(8)); tracker.add(todayOrdersLabel);
        panel.add(tracker, BorderLayout.NORTH); return panel;
    }

    private JPanel feedbackPanel() {
        JPanel panel = new JPanel(new BorderLayout(16,0)); panel.setBackground(BG); panel.setBorder(new EmptyBorder(18,0,0,0));
        JPanel form = roundedPanel(Color.WHITE); form.setPreferredSize(new Dimension(330,0)); form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS)); form.setBorder(new EmptyBorder(20,20,20,20));
        form.add(title("Share Your Feedback")); form.add(Box.createVerticalStrut(14)); form.add(label("CUSTOMER"));
        JComboBox<String> customer = new JComboBox<String>(); style(customer); customer.setEnabled(adminSession); form.add(customer);
        form.add(label("RATING")); ratingBox = new JComboBox<String>(new String[]{"5 - Excellent", "4 - Good", "3 - Average", "2 - Poor", "1 - Very Poor"}); style(ratingBox); form.add(ratingBox);
        form.add(Box.createVerticalStrut(10)); form.add(label("YOUR FEEDBACK")); feedbackArea = textArea("Tell us about the food, delivery, quantity, or menu."); form.add(new JScrollPane(feedbackArea));
        JButton submit = button("Submit Feedback", GREEN); submit.addActionListener(e -> { if (customer.getSelectedItem() == null) { error("Add a customer before submitting feedback."); return; } data.feedback.add(new Feedback(String.valueOf(customer.getSelectedItem()), String.valueOf(ratingBox.getSelectedItem()), feedbackArea.getText().trim(), new SimpleDateFormat("dd MMM yyyy").format(new Date()))); refreshAll(); saveAsync(false); feedbackArea.setText(""); }); form.add(Box.createVerticalStrut(12)); form.add(submit);
        // Keep this combobox in sync with subscribers.
        customer.setName("feedbackCustomer");
        JPanel list = roundedPanel(Color.WHITE); list.setLayout(new BorderLayout()); list.setBorder(new EmptyBorder(20,20,20,20)); list.add(title("Customer Feedback"), BorderLayout.NORTH); feedbackTable = new JTable(feedbackModel); styleTable(feedbackTable); list.add(new JScrollPane(feedbackTable), BorderLayout.CENTER);
        panel.add(form, BorderLayout.WEST); panel.add(list, BorderLayout.CENTER); return panel;
    }

    private void saveCustomer() {
        String name = nameField.getText().trim(), phone = phoneField.getText().trim(), preference = String.valueOf(mealPreferenceBox.getSelectedItem()), custom = customMealArea.getText().trim();
        if (!name.matches("[A-Za-z][A-Za-z .'-]{1,49}")) { error("Enter a valid name using letters and spaces only."); return; }
        if (!phone.matches("\\d{10}")) { error("Phone number must be exactly 10 digits."); return; }
        if ("Custom".equals(preference) && custom.isEmpty()) { error("Describe the custom meal request."); return; }
        if (selectedCustomer == null) data.customers.add(new Customer(UUID.randomUUID().toString(), name, phone, preference, custom));
        else { selectedCustomer.name = name; selectedCustomer.phone = phone; selectedCustomer.preference = preference; selectedCustomer.customMeal = custom; }
        clearCustomerForm(); refreshAll(); saveAsync(false);
    }

    private void saveOrder() {
        if (orderCustomerBox.getSelectedItem() == null) { error("Add a customer before creating a request."); return; }
        data.orders.add(new DailyOrder(String.valueOf(orderCustomerBox.getSelectedItem()), dateValue(orderDateSpinner), (Integer)rotiSpinner.getValue(), extraSabjiBox.isSelected(), extraCurryBox.isSelected(), String.valueOf(festivalBox.getSelectedItem()), instructionsArea.getText().trim(), cancelBox.isSelected()));
        refreshAll(); saveAsync(false); JOptionPane.showMessageDialog(this, cancelBox.isSelected() ? "Off-day cancellation saved." : "Daily request saved.");
    }

    private void placeCustomerOrder(String phone, String date, String meal, int rotis, boolean sabji, boolean curry, String festival, String instructions, boolean cancelled) {
        Customer customer = findCustomer(phone);
        if (customer == null) { error("Please register with this phone number before placing an order."); return; }
        double price = cancelled ? 0 : 100 + ("Non-Veg".equals(meal) ? 40 : 0) + Math.max(0, rotis - 4) * 8 + (sabji ? 25 : 0) + (curry ? 30 : 0) + festivalPrice(festival);
        if (cancelled) {
            data.orders.add(new DailyOrder(customer.name + " - " + customer.phone, date, meal, rotis, sabji, curry, festival, instructions, true, 0, "Not required", "Cancelled"));
            refreshAll(); saveAsync(false); JOptionPane.showMessageDialog(this, "Off-day cancellation saved.");
        } else {
            showPaymentDialog(customer, date, meal, rotis, sabji, curry, festival, instructions, price);
        }
    }

    private void showPaymentDialog(Customer customer, String date, String meal, int rotis, boolean sabji, boolean curry, String festival, String instructions, double price) {
        JDialog dialog = new JDialog(this, "Secure Demo Payment", true); dialog.setSize(440, 440); dialog.setLocationRelativeTo(this);
        JPanel panel = new JPanel(); panel.setBackground(Color.WHITE); panel.setBorder(new EmptyBorder(26,26,26,26)); panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        JLabel heading = title("Complete Your Payment"); panel.add(heading); panel.add(Box.createVerticalStrut(8));
        JLabel amount = new JLabel("Amount payable: Rs." + String.format("%.0f", price)); amount.setFont(new Font("SansSerif", Font.BOLD, 25)); amount.setForeground(GREEN); panel.add(amount);
        JLabel description = new JLabel("Dummy checkout - no real money is charged."); description.setForeground(new Color(95,112,105)); panel.add(description); panel.add(Box.createVerticalStrut(18));
        panel.add(label("PAYMENT METHOD")); JComboBox<String> method = new JComboBox<String>(new String[]{"UPI", "Debit / Credit Card", "Cash on Delivery"}); style(method); panel.add(method); panel.add(Box.createVerticalStrut(12));
        panel.add(label("PAYMENT DETAILS")); JTextField details = new JTextField("demo@upi"); style(details); panel.add(details); panel.add(Box.createVerticalStrut(18));
        method.addActionListener(e -> details.setText(method.getSelectedIndex() == 0 ? "demo@upi" : method.getSelectedIndex() == 1 ? "4111 1111 1111 1111" : "Pay at delivery"));
        JButton pay = button("Pay Rs." + String.format("%.0f", price), GREEN);
        pay.addActionListener(e -> { String selectedMethod = String.valueOf(method.getSelectedItem()); String status = "Cash on Delivery".equals(selectedMethod) ? "Payment Pending" : "Paid"; data.orders.add(new DailyOrder(customer.name + " - " + customer.phone, date, meal, rotis, sabji, curry, festival, instructions, false, price, selectedMethod, status)); refreshAll(); saveAsync(false); dialog.dispose(); JOptionPane.showMessageDialog(this, "Order confirmed. Payment status: " + status); });
        panel.add(pay); dialog.setContentPane(panel); dialog.setVisible(true);
    }

    private void saveSpecialRequest(String phone, String date, String details) {
        Customer customer = findCustomer(phone);
        if (customer == null) { error("Please register with this phone number before sending a request."); return; }
        if (details.trim().isEmpty()) { error("Describe the special-day menu change you need."); return; }
        data.requests.add(new SpecialRequest(customer.name + " - " + customer.phone, date, details.trim())); refreshAll(); saveAsync(false);
        JOptionPane.showMessageDialog(this, "Your special-day request has been sent to the admin.");
    }

    private Customer findCustomer(String phone) { for (Customer customer : data.customers) if (customer.phone.equals(phone)) return customer; return null; }
    private int festivalPrice(String festival) { if (festival.contains("120")) return 120; if (festival.contains("90")) return 90; if (festival.contains("110")) return 110; return 0; }

    private void saveMenu() {
        String veg = vegMenuArea.getText().trim(), nonVeg = nonVegMenuArea.getText().trim(); int calories;
        if (veg.isEmpty() || nonVeg.isEmpty()) { error("Enter both Veg and Non-Veg menus."); return; }
        try { calories = Integer.parseInt(caloriesField.getText().trim()); if (calories < 0) throw new NumberFormatException(); }
        catch (NumberFormatException e) { error("Enter a valid calorie count."); return; }
        data.menus.put(dateValue(menuDateSpinner), new DailyMenu(dateValue(menuDateSpinner), veg, nonVeg, calories)); refreshAll(); saveAsync(false);
    }

    private void refreshAll() {
        refreshCustomers(); orderModel.rows = new ArrayList<DailyOrder>();
        for (DailyOrder order : data.orders) {
            if (adminSession || (loggedInCustomer != null && order.customer.endsWith("- " + loggedInCustomer.phone))) orderModel.rows.add(order);
        }
        orderModel.fireTableDataChanged();
        menuModel.rows = new ArrayList<DailyMenu>(data.menus.values()); Collections.sort(menuModel.rows, Comparator.comparing(m -> m.date)); menuModel.fireTableDataChanged();
        feedbackModel.rows = new ArrayList<Feedback>(data.feedback); feedbackModel.fireTableDataChanged();
        requestModel.rows = new ArrayList<SpecialRequest>(data.requests); requestModel.fireTableDataChanged();
        syncCustomerBoxes(); updateTracker();
        updateAdminMetrics();
    }

    private void syncCustomerBoxes() {
        List<JComboBox<String>> boxes = new ArrayList<JComboBox<String>>(); if (orderCustomerBox != null) boxes.add(orderCustomerBox);
        findNamedCombos(getContentPane(), "feedbackCustomer", boxes);
        for (JComboBox<String> box : boxes) {
            String previous = (String) box.getSelectedItem(); box.removeAllItems();
            if (adminSession) for (Customer c : data.customers) box.addItem(c.name + " - " + c.phone);
            else if (loggedInCustomer != null) box.addItem(loggedInCustomer.name + " - " + loggedInCustomer.phone);
            if (previous != null) box.setSelectedItem(previous);
        }
    }
    @SuppressWarnings("unchecked") private void findNamedCombos(Container parent, String name, List<JComboBox<String>> found) { for (Component c : parent.getComponents()) { if (c instanceof JComboBox && name.equals(c.getName())) found.add((JComboBox<String>)c); if (c instanceof Container) findNamedCombos((Container)c, name, found); } }
    private void refreshCustomers() { if (searchField == null) return; String q = searchField.getText().trim().toLowerCase(); customerModel.rows.clear(); for (Customer c : data.customers) if (c.name.toLowerCase().contains(q) || c.phone.contains(q)) customerModel.rows.add(c); customerModel.fireTableDataChanged(); }
    private void updateTracker() { if (calorieTrackerLabel == null) return; String today = new SimpleDateFormat("dd MMM yyyy").format(new Date()); DailyMenu menu = data.menus.get(today); calorieTrackerLabel.setText((menu == null ? 0 : menu.calories) + " kcal available today"); int orders = 0; for (DailyOrder o : data.orders) if (today.equals(o.date) && !o.cancelled) orders++; todayOrdersLabel.setText(orders + " confirmed tiffins scheduled today"); }
    private void updateAdminMetrics() { if (adminOrdersMetric == null) return; double revenue = 0; for (DailyOrder order : data.orders) revenue += order.price; adminOrdersMetric.setText(String.valueOf(data.orders.size())); adminRevenueMetric.setText("Rs." + String.format("%.0f", revenue)); adminRequestsMetric.setText(String.valueOf(data.requests.size())); }
    private void deleteCustomer() { if (selectedCustomer == null) { error("Select a customer first."); return; } data.customers.remove(selectedCustomer); clearCustomerForm(); refreshAll(); saveAsync(false); }
    private void clearCustomerForm() { selectedCustomer = null; nameField.setText(""); phoneField.setText(""); mealPreferenceBox.setSelectedIndex(0); customMealArea.setText(""); customMealPanel.setVisible(false); if (customerTable != null) customerTable.clearSelection(); }
    private void fillCustomerForm(Customer c) { nameField.setText(c.name); phoneField.setText(c.phone); mealPreferenceBox.setSelectedItem(c.preference); customMealArea.setText(c.customMeal); customMealPanel.setVisible("Custom".equals(c.preference)); }
    private void loadAsync() { io.submit(() -> { if (DATA_FILE.exists()) try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(DATA_FILE))) { data = (AppData)in.readObject(); } catch (Exception ignored) { data = new AppData(); } SwingUtilities.invokeLater(this::refreshAll); }); }
    private void saveAsync(boolean exit) { io.submit(() -> { try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(DATA_FILE))) { out.writeObject(data); if (!exit) SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Data saved successfully.")); } catch (IOException e) { SwingUtilities.invokeLater(() -> error("Could not save data.")); } finally { if (exit) { io.shutdown(); SwingUtilities.invokeLater(() -> { dispose(); System.exit(0); }); } } }); }

    private JLabel title(String t) { JLabel l = new JLabel(t); l.setFont(new Font("SansSerif", Font.BOLD, 18)); l.setForeground(TEXT); return l; }
    private JLabel metricLabel(String t) { JLabel l = new JLabel(t); l.setFont(new Font("SansSerif", Font.BOLD, 26)); l.setForeground(GREEN); return l; }
    private JPanel metricCard(String heading, JLabel value) { JPanel p=roundedPanel(Color.WHITE); p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS)); p.setBorder(new EmptyBorder(22,22,22,22)); JLabel h=label(heading); p.add(h); p.add(Box.createVerticalStrut(9)); p.add(value); return p; }
    private JLabel label(String t) { JLabel l = new JLabel(t); l.setFont(new Font("SansSerif", Font.BOLD, 10)); l.setForeground(new Color(95,112,105)); l.setBorder(new EmptyBorder(0,1,5,0)); return l; }
    private JTextField field(JPanel panel, String t) { panel.add(label(t)); JTextField f = new JTextField(); style(f); panel.add(f); panel.add(Box.createVerticalStrut(10)); return f; }
    private JTextArea textArea(String t) { JTextArea a = new JTextArea(t, 4, 20); a.setLineWrap(true); a.setWrapStyleWord(true); style(a); return a; }
    private JSpinner dateSpinner() { JSpinner s = new JSpinner(new SpinnerDateModel()); s.setEditor(new JSpinner.DateEditor(s, "dd MMM yyyy")); return s; }
    private String dateValue(JSpinner s) { return new SimpleDateFormat("dd MMM yyyy").format((Date)s.getValue()); }
    private void style(JComponent c) { c.setFont(new Font("SansSerif", Font.PLAIN, 13)); c.setBackground(new Color(250,252,251)); c.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(215,229,222)), new EmptyBorder(8,10,8,10))); c.setMaximumSize(new Dimension(Integer.MAX_VALUE,42)); }
    private void styleTable(JTable t) { t.setRowHeight(38); t.setFont(new Font("SansSerif",Font.PLAIN,13)); t.setForeground(TEXT); t.setSelectionBackground(new Color(205,241,226)); t.setShowVerticalLines(false); t.getTableHeader().setFont(new Font("SansSerif",Font.BOLD,11)); t.getTableHeader().setBackground(MINT); t.getTableHeader().setForeground(GREEN); }
    private JButton button(String t, Color c) { JButton b = new JButton(t); b.setFont(new Font("SansSerif",Font.BOLD,13)); b.setForeground(Color.WHITE); b.setBackground(c); b.setFocusPainted(false); b.setBorder(new EmptyBorder(10,16,10,16)); return b; }
    private JPanel roundedPanel(Color color) { JPanel p = new JPanel() { @Override protected void paintComponent(Graphics gr) { Graphics2D g=(Graphics2D)gr.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON); g.setColor(new Color(30,70,55,15)); g.fillRoundRect(4,5,getWidth()-7,getHeight()-7,20,20); g.setColor(color); g.fillRoundRect(0,0,getWidth()-6,getHeight()-6,20,20); g.dispose(); super.paintComponent(gr); } }; p.setOpaque(false); return p; }
    private void error(String t) { JOptionPane.showMessageDialog(this,t,"TiffinFlow",JOptionPane.ERROR_MESSAGE); }
    public static void main(String[] args) { SwingUtilities.invokeLater(() -> new TiffinSubscriptionSystem().setVisible(true)); }

    static class AppData implements Serializable { List<Customer> customers = new ArrayList<Customer>(); List<DailyOrder> orders = new ArrayList<DailyOrder>(); Map<String,DailyMenu> menus = new HashMap<String,DailyMenu>(); List<Feedback> feedback = new ArrayList<Feedback>(); List<SpecialRequest> requests = new ArrayList<SpecialRequest>(); }
    static class Customer implements Serializable { String id,name,phone,preference,customMeal; Customer(String id,String name,String phone,String preference,String customMeal) { this.id=id; this.name=name; this.phone=phone; this.preference=preference; this.customMeal=customMeal; } }
    static class DailyOrder implements Serializable { String customer,date,mealType,festival,instructions,paymentMethod,paymentStatus; int rotis; boolean extraSabji,extraCurry,cancelled; double price; DailyOrder(String customer,String date,int rotis,boolean sabji,boolean curry,String festival,String instructions,boolean cancelled) { this(customer,date,"Registered Preference",rotis,sabji,curry,festival,instructions,cancelled, cancelled ? 0 : 100 + (sabji?25:0) + (curry?30:0), "Not selected", cancelled ? "Cancelled" : "Pending"); } DailyOrder(String customer,String date,String mealType,int rotis,boolean sabji,boolean curry,String festival,String instructions,boolean cancelled,double price) { this(customer,date,mealType,rotis,sabji,curry,festival,instructions,cancelled,price,"Not selected",cancelled ? "Cancelled" : "Pending"); } DailyOrder(String customer,String date,String mealType,int rotis,boolean sabji,boolean curry,String festival,String instructions,boolean cancelled,double price,String paymentMethod,String paymentStatus) { this.customer=customer;this.date=date;this.mealType=mealType;this.rotis=rotis;this.extraSabji=sabji;this.extraCurry=curry;this.festival=festival;this.instructions=instructions;this.cancelled=cancelled;this.price=price;this.paymentMethod=paymentMethod;this.paymentStatus=paymentStatus; } }
    static class DailyMenu implements Serializable { String date,veg,nonVeg; int calories; DailyMenu(String date,String veg,String nonVeg,int calories) { this.date=date;this.veg=veg;this.nonVeg=nonVeg;this.calories=calories; } }
    static class Feedback implements Serializable { String customer,rating,text,date; Feedback(String customer,String rating,String text,String date) { this.customer=customer;this.rating=rating;this.text=text;this.date=date; } }
    static class SpecialRequest implements Serializable { String customer,date,details,status="Pending"; SpecialRequest(String customer,String date,String details) { this.customer=customer;this.date=date;this.details=details; } }
    static class CustomerModel extends AbstractTableModel { String[] c={"Name","Phone","Meal Preference","Custom Request"}; List<Customer> rows=new ArrayList<Customer>(); public int getRowCount(){return rows.size();} public int getColumnCount(){return c.length;} public String getColumnName(int i){return c[i];} public Object getValueAt(int r,int i){Customer x=rows.get(r); return i==0?x.name:i==1?x.phone:i==2?x.preference:x.customMeal;} }
    static class OrderModel extends AbstractTableModel { String[] c={"Customer","Date","Meal","Rotis","Changes","Festival","Order Status","Price","Payment","Instructions"}; List<DailyOrder> rows=new ArrayList<DailyOrder>(); public int getRowCount(){return rows.size();} public int getColumnCount(){return c.length;} public String getColumnName(int i){return c[i];} public Object getValueAt(int r,int i){DailyOrder x=rows.get(r); String changes=(x.extraSabji?"Extra Sabji ":"")+(x.extraCurry?"Extra Curry":""); return i==0?x.customer:i==1?x.date:i==2?x.mealType:i==3?x.rotis:i==4?(changes.trim().isEmpty()?"None":changes):i==5?x.festival:i==6?(x.cancelled?"OFF DAY / CANCELLED":"CONFIRMED"):i==7?"Rs."+String.format("%.0f",x.price):i==8?x.paymentStatus+" ("+x.paymentMethod+")":x.instructions;} }
    static class MenuModel extends AbstractTableModel { String[] c={"Date","Veg Indian Menu","Non-Veg Indian Menu","Calories"}; List<DailyMenu> rows=new ArrayList<DailyMenu>(); public int getRowCount(){return rows.size();} public int getColumnCount(){return c.length;} public String getColumnName(int i){return c[i];} public Object getValueAt(int r,int i){DailyMenu x=rows.get(r); return i==0?x.date:i==1?x.veg:i==2?x.nonVeg:x.calories+" kcal";} }
    static class FeedbackModel extends AbstractTableModel { String[] c={"Customer","Rating","Feedback","Date"}; List<Feedback> rows=new ArrayList<Feedback>(); public int getRowCount(){return rows.size();} public int getColumnCount(){return c.length;} public String getColumnName(int i){return c[i];} public Object getValueAt(int r,int i){Feedback x=rows.get(r); return i==0?x.customer:i==1?x.rating:i==2?x.text:x.date;} }
    static class SpecialRequestModel extends AbstractTableModel { String[] c={"Customer","Requested Date","Menu Change Request","Status"}; List<SpecialRequest> rows=new ArrayList<SpecialRequest>(); public int getRowCount(){return rows.size();} public int getColumnCount(){return c.length;} public String getColumnName(int i){return c[i];} public Object getValueAt(int r,int i){SpecialRequest x=rows.get(r); return i==0?x.customer:i==1?x.date:i==2?x.details:x.status;} }

    static class FoodHeroPanel extends JPanel {
        FoodHeroPanel() { setOpaque(false); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            GradientPaint gradient = new GradientPaint(0, 0, new Color(8, 132, 96), getWidth(), getHeight(), new Color(255, 191, 88)); g.setPaint(gradient); g.fillRoundRect(0,0,getWidth(),getHeight(),22,22);
            g.setColor(new Color(255,255,255,45)); for (int i=0;i<9;i++) g.fillOval(25+i*130, 12+(i%2)*70, 55,55);
            g.setColor(new Color(235,235,225)); g.fillOval(getWidth()-260, 12, 210, 130); g.setColor(new Color(150,150,145)); g.drawOval(getWidth()-260,12,210,130);
            g.setColor(new Color(244,202,110)); g.fillOval(getWidth()-230,34,50,50); g.setColor(new Color(202,95,46)); g.fillOval(getWidth()-166,34,50,50); g.setColor(new Color(72,139,75)); g.fillOval(getWidth()-102,34,50,50);
            g.setColor(Color.WHITE); g.setFont(new Font("SansSerif",Font.BOLD,21)); g.drawString("Fresh Indian comfort food, delivered with love", 30, 58); g.setFont(new Font("SansSerif",Font.PLAIN,13)); g.drawString("Veg and Non-Veg meals • custom add-ons • festival specials", 30, 84); g.dispose(); super.paintComponent(graphics);
        }
    }
}