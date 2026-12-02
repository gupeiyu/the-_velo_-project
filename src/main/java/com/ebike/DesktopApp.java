package com.ebike;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.SQLException;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import static com.ebike.Models.*;
import static com.ebike.UiKit.*;

/** Desktop presentation. It shares the console application's authenticated business services. */
public final class DesktopApp {
    private AppConfig config;
    private Database db;
    private AuthService auth;
    private CatalogService catalog;
    private RentalService rentals;
    private I18n messages;
    private User user;
    final JFrame frame=new JFrame();
    private JPanel body;
    private JLabel footer;
    private String page="home";
    private boolean busy;
    private static final DateTimeFormatter INPUT=DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DISPLAY=DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void launch() {
        SwingUtilities.invokeLater(()->{
            UiKit.install();
            AppConfig c;
            try {c=AppConfig.load();}
            catch(Exception e) {c=new AppConfig("jdbc:mysql://127.0.0.1:3306/ebike_rental?characterEncoding=UTF-8&connectionTimeZone=Asia/Shanghai","ebike","","zh");}
            new DesktopApp(c).open();
        });
    }
    DesktopApp(AppConfig config) {
        configure(config); messages=new I18n(config.language());
        frame.setTitle(t("gui.appTitle"));frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1320,850);frame.setMinimumSize(new Dimension(1120,740));frame.setLocationRelativeTo(null);
        // A generated Java2D app icon; no external assets are required.
        java.awt.image.BufferedImage icon=new java.awt.image.BufferedImage(64,64,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=icon.createGraphics();g.setColor(PRIMARY);g.fillRoundRect(0,0,64,64,18,18);
        g.setColor(Color.WHITE);g.setFont(new Font("SansSerif",Font.BOLD,42));g.drawString("V",17,48);g.dispose();frame.setIconImage(icon);
    }
    private void configure(AppConfig next) {config=next;db=new Database(next);auth=new AuthService(db);catalog=new CatalogService(db);rentals=new RentalService(db);}
    void open() {showLogin();frame.setVisible(true);}
    boolean isWorking() {return busy;}
    void showWorkspace(User loggedIn) {user=loggedIn;page="home";shell();frame.setVisible(true);}
    private String catalogName(String value) {
        return switch(value) {
            case "Aima" -> t("catalog.aima");
            case "Yadea" -> t("catalog.yadea");
            case "Urban Lite" -> t("catalog.urbanLite");
            case "City Pro" -> t("catalog.cityPro");
            default -> value;
        };
    }
    private String t(String key,Object... args) {return messages.text(key,args);}
    private JButton action(String key,boolean primary,Runnable run) {return button(t(key),primary,()->attempt(run));}
    private void attempt(Runnable run) {try {run.run();}catch(Exception e){error(frame,e);}}
    private void switchLanguage() {messages.toggle();if(user==null)showLogin();else shell();}

    private void showLogin() {
        user=null;frame.setTitle(t("gui.appTitle"));
        JPanel root=new JPanel(new GridLayout(1,2));root.setBackground(BG);
        JPanel hero=new RoundedPanel(new BorderLayout(),DARK,0);hero.setBorder(pad(42,48,40,40));
        JPanel brand=stack();brand.add(label("V E L O",30,Color.WHITE,true));brand.add(Box.createVerticalStrut(8));
        brand.add(label(t("gui.brand"),13,new Color(167,201,192),false));hero.add(brand,BorderLayout.NORTH);
        JPanel story=stack();story.add(Box.createVerticalStrut(55));
        story.add(label("S M A R T   M O B I L I T Y",11,new Color(172,218,192),true));story.add(Box.createVerticalStrut(18));
        story.add(label(t("gui.loginHeadline"),36,Color.WHITE,true));story.add(Box.createVerticalStrut(18));
        story.add(label(t("gui.loginSubhead"),14,new Color(174,201,196),false));
        BikeArt bike=new BikeArt(true);bike.setAlignmentX(Component.LEFT_ALIGNMENT);bike.setMaximumSize(new Dimension(600,290));story.add(bike);
        JPanel tags=panel(new FlowLayout(FlowLayout.LEFT,14,0));tags.add(label(t("gui.tag1"),12,new Color(180,213,202),false));
        tags.add(label("/",12,new Color(90,134,127),false));tags.add(label(t("gui.tag2"),12,new Color(180,213,202),false));
        story.add(tags);hero.add(story,BorderLayout.CENTER);hero.add(label("VELO  /  RENTAL MANAGEMENT",11,new Color(118,158,149),false),BorderLayout.SOUTH);
        root.add(hero);
        JPanel right=panel(new BorderLayout());right.setBorder(pad(24,32,26,32));
        JPanel tools=panel(new FlowLayout(FlowLayout.RIGHT));tools.add(button("中文 / EN",false,this::switchLanguage));right.add(tools,BorderLayout.NORTH);
        JPanel center=panel(new GridBagLayout());JPanel login=stack();login.setPreferredSize(new Dimension(390,470));
        login.add(label(t("gui.welcomeBack"),29,INK,true));login.add(Box.createVerticalStrut(12));
        login.add(label(t("gui.loginHint"),13,MUTED,false));login.add(Box.createVerticalStrut(30));
        JTextField username=field("");username.setName("login.username");JPasswordField password=secret();password.setName("login.password");
        addField(login,t("gui.username"),username);addField(login,t("gui.password"),password);
        JButton signIn=action("gui.signIn",true,()->{
            String name=username.getText(),pass=new String(password.getPassword());
            work(frame,()->auth.login(name,pass),account->{password.setText("");showWorkspace(account);});
        });signIn.setName("login.submit");signIn.setAlignmentX(Component.LEFT_ALIGNMENT);signIn.setMaximumSize(new Dimension(Integer.MAX_VALUE,46));
        login.add(Box.createVerticalStrut(10));login.add(signIn);login.add(Box.createVerticalStrut(22));
        login.add(action("gui.connectionSetup",false,()->connectionDialog()));login.add(Box.createVerticalStrut(16));
        login.add(label(t(LocalDatabase.enabled()?"gui.localAccounts":"gui.firstTime"),12,MUTED,false));center.add(login);right.add(center,BorderLayout.CENTER);
        right.add(label(t("gui.loginFooter"),11,MUTED,false),BorderLayout.SOUTH);root.add(right);
        frame.setContentPane(root);frame.getRootPane().setDefaultButton(signIn);frame.revalidate();frame.repaint();username.requestFocusInWindow();
    }
    private void shell() {
        frame.getRootPane().setDefaultButton(null);
        JPanel root=new JPanel(new BorderLayout());root.setBackground(BG);
        JPanel sidebar=new JPanel(new BorderLayout());sidebar.setBackground(DARK);sidebar.setPreferredSize(new Dimension(218,0));sidebar.setBorder(pad(32,18,22,18));
        JPanel top=stack();top.add(label("V E L O",28,Color.WHITE,true));top.add(Box.createVerticalStrut(8));
        top.add(label(t("gui.brand"),11,new Color(154,186,178),false));top.add(Box.createVerticalStrut(44));
        top.add(label(t("gui.workspace"),10,new Color(117,158,149),true));top.add(Box.createVerticalStrut(14));
        String[] pages=user.admin()?new String[]{"home","bikes","customers","rentals","bills"}:new String[]{"home","bikes","rentals","bills"};
        String[] codes={"01","02","03","04","05"};int index=0;
        for(String key:pages) {
            JButton nav=new JButton(codes[index++]+"    "+t("gui.nav."+key));nav.setName("nav."+key);
            nav.setHorizontalAlignment(SwingConstants.LEFT);nav.setFont(FONT.deriveFont(14f));nav.setBorder(pad(14,16,14,10));
            nav.setForeground(page.equals(key)?Color.WHITE:new Color(175,199,192));nav.setBackground(page.equals(key)?new Color(34,79,73):DARK);
            nav.setOpaque(true);nav.setContentAreaFilled(true);nav.setBorderPainted(false);nav.setFocusPainted(false);nav.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            nav.setAlignmentX(Component.LEFT_ALIGNMENT);nav.setMaximumSize(new Dimension(Integer.MAX_VALUE,49));
            nav.addActionListener(e->{page=key;shell();});top.add(nav);top.add(Box.createVerticalStrut(7));
        }
        sidebar.add(top,BorderLayout.NORTH);
        JPanel bottom=stack();bottom.add(label(user.username(),16,Color.WHITE,true));bottom.add(Box.createVerticalStrut(6));
        bottom.add(label(t("role."+user.role()),11,new Color(155,192,179),false));bottom.add(Box.createVerticalStrut(20));
        bottom.add(action("gui.account",false,this::accountDialog));bottom.add(Box.createVerticalStrut(10));
        bottom.add(action("gui.signOut",false,()->{if(confirm(frame,t("gui.logoutConfirm")))showLogin();}));sidebar.add(bottom,BorderLayout.SOUTH);
        root.add(sidebar,BorderLayout.WEST);
        JPanel main=panel(new BorderLayout(0,22));main.setBorder(pad(28,32,16,32));
        JPanel header=panel(new BorderLayout(20,0));JPanel headings=stack();
        headings.add(label(t("gui.breadcrumb"),11,MUTED,false));headings.add(Box.createVerticalStrut(7));
        headings.add(label(t("gui.nav."+page),27,INK,true));header.add(headings,BorderLayout.WEST);
        JPanel headerTools=panel(new FlowLayout(FlowLayout.RIGHT,10,6));headerTools.add(button("中文 / EN",false,this::switchLanguage));
        JButton refresh=action("gui.refresh",false,this::loadPage);refresh.setName("page.refresh");headerTools.add(refresh);
        JButton rent=action("gui.newRental",true,()->rentDialog(null));rent.setName("rental.new");headerTools.add(rent);header.add(headerTools,BorderLayout.EAST);
        main.add(header,BorderLayout.NORTH);body=panel(new BorderLayout(0,20));main.add(body,BorderLayout.CENTER);
        JPanel foot=panel(new BorderLayout());footer=label(t("gui.connected"),11,MUTED,false);foot.add(footer,BorderLayout.WEST);
        foot.add(label(LocalDate.now().toString()+"   /   Asia/Shanghai",11,MUTED,false),BorderLayout.EAST);main.add(foot,BorderLayout.SOUTH);
        root.add(main,BorderLayout.CENTER);frame.setContentPane(root);frame.revalidate();frame.repaint();loadPage();
    }
    private void loadPage() {
        if(busy)return;
        switch(page) {case "home"->dashboard();case "bikes"->bikePage();case "customers"->customerPage();case "rentals"->rentalPage(false);case "bills"->rentalPage(true);default->throw new IllegalStateException(page);}
    }
    private void display(JComponent content) {body.removeAll();body.add(content,BorderLayout.CENTER);body.revalidate();body.repaint();}
    private record Snapshot(List<Bike> bikes,List<Rental> orders,Revenue revenue) {}
    private void dashboard() {
        work(frame,()->new Snapshot(catalog.bikes(user,"",false),rentals.history(user,null),user.admin()?rentals.revenue(user):null),data->{
            JPanel dashboard=panel(new BorderLayout(0,20));
            int available=(int)data.bikes().stream().filter(b->b.status()==BikeStatus.AVAILABLE).count();
            int rented=(int)data.bikes().stream().filter(b->b.status()==BikeStatus.RENTED).count();int maintenance=data.bikes().size()-available-rented;
            long active=data.orders().stream().filter(r->r.status()==RentalStatus.ACTIVE).count();
            BigDecimal paid=data.revenue()!=null?data.revenue().paid():data.orders().stream().filter(r->r.paymentStatus()==PaymentStatus.PAID).map(Rental::amount).reduce(BigDecimal.ZERO,BigDecimal::add);
            JPanel stats=panel(new GridLayout(1,4,16,0));
            stats.add(stat(t("gui.availableBikes"),String.valueOf(available),t("gui.readyToRide"),"01"));
            stats.add(stat(t("gui.activeRentals"),String.valueOf(active),t("gui.inProgress"),"02"));
            stats.add(stat(t("gui.totalRentals"),String.valueOf(data.orders().size()),t("gui.recordedTrips"),"03"));
            stats.add(stat(t(user.admin()?"gui.revenue":"gui.myPaid"),"¥ "+paid.setScale(2).toPlainString(),t("gui.cny"),"04"));
            stats.setPreferredSize(new Dimension(0,127));dashboard.add(stats,BorderLayout.NORTH);
            JPanel middle=panel(new BorderLayout(0,20));
            JPanel hero=new RoundedPanel(new BorderLayout(),DARK,18);hero.setBorder(pad(22,26,18,18));hero.setPreferredSize(new Dimension(0,180));
            JPanel copy=stack();copy.add(label(t("gui.heroEyebrow"),10,new Color(171,213,186),true));copy.add(Box.createVerticalStrut(9));
            copy.add(label(t("gui.heroTitle"),25,Color.WHITE,true));copy.add(Box.createVerticalStrut(9));copy.add(label(t("gui.heroBody"),12,new Color(184,211,201),false));
            copy.add(Box.createVerticalStrut(14));copy.add(action("gui.startRide",true,()->rentDialog(null)));hero.add(copy,BorderLayout.CENTER);
            BikeArt art=new BikeArt(true);art.setPreferredSize(new Dimension(290,145));hero.add(art,BorderLayout.EAST);middle.add(hero,BorderLayout.NORTH);
            JPanel lower=panel(new BorderLayout(20,0));
            JPanel recent=card(new BorderLayout(0,12));recent.setBorder(pad(18,18,18,18));
            JPanel recentHeader=panel(new BorderLayout());recentHeader.add(label(t("gui.recentRentals"),16,INK,true),BorderLayout.WEST);
            recentHeader.add(action("gui.viewAll",false,()->{page="rentals";shell();}),BorderLayout.EAST);recent.add(recentHeader,BorderLayout.NORTH);
            List<Rental> rows=data.orders().stream().limit(6).toList();
            Object[][] cells=rows.stream().map(r->new Object[]{"#"+r.id(),r.bikeCode(),r.startedAt().format(DateTimeFormatter.ofPattern("MM-dd HH:mm")),status(r.status()),r.amount()==null?"—":"¥ "+r.amount()}).toArray(Object[][]::new);
            JTable recentTable=table(new String[]{t("gui.orderId"),t("gui.bikeCode"),t("gui.start"),t("gui.status"),t("gui.amount")},cells);
            widths(recentTable,60,90,150,100,90);
            recent.add(tablePane(recentTable),BorderLayout.CENTER);if(rows.isEmpty())recent.add(label(t("gui.noRentals"),12,MUTED,false),BorderLayout.SOUTH);
            lower.add(recent,BorderLayout.CENTER);
            JPanel fleet=card(new BorderLayout(0,4));fleet.setBorder(pad(20,16,16,16));fleet.setPreferredSize(new Dimension(230,250));
            fleet.add(label(t("gui.fleetStatus"),16,INK,true),BorderLayout.NORTH);fleet.add(new FleetChart(available,rented,maintenance),BorderLayout.CENTER);
            JPanel legend=vertical(8);legend.add(label("●  "+t("status.AVAILABLE")+"   "+available,12,PRIMARY,false));
            legend.add(label("●  "+t("status.RENTED")+"   "+rented,12,new Color(100,157,139),false));
            legend.add(label("●  "+t("status.MAINTENANCE")+"   "+maintenance,12,ORANGE,false));fleet.add(legend,BorderLayout.SOUTH);
            lower.add(fleet,BorderLayout.EAST);middle.add(lower,BorderLayout.CENTER);dashboard.add(middle,BorderLayout.CENTER);display(dashboard);
        });
    }
    private JPanel stat(String title,String value,String hint,String number) {
        JPanel card=card(new BorderLayout(0,6));card.setBorder(pad(18,20,15,16));
        JPanel top=panel(new BorderLayout());top.add(label(title,12,MUTED,false),BorderLayout.WEST);top.add(label(number,10,PRIMARY,true),BorderLayout.EAST);
        card.add(top,BorderLayout.NORTH);card.add(label(value,value.length()>11?22:29,INK,true),BorderLayout.CENTER);card.add(label(hint,10,MUTED,false),BorderLayout.SOUTH);return card;
    }
    private void bikePage() {
        work(frame,()->catalog.bikes(user,"",false),rows->{
            JPanel pagePanel=panel(new BorderLayout(0,16));JTextField search=field("");search.setPreferredSize(new Dimension(265,40));search.setName("bikes.search");
            JComboBox<String> filter=new JComboBox<>(new String[]{t("gui.allStatuses"),t("status.AVAILABLE"),t("status.RENTED"),t("status.MAINTENANCE")});
            JPanel tools=panel(new FlowLayout(FlowLayout.LEFT,10,0));tools.add(label(t("gui.search"),12,MUTED,false));tools.add(search);tools.add(filter);
            if(user.admin())tools.add(action("gui.addBike",true,()->bikeDialog(null)));
            pagePanel.add(tools,BorderLayout.NORTH);
            JTable table=table(new String[]{t("gui.id"),t("gui.bikeCode"),t("gui.brandField"),t("gui.model"),t("gui.hourlyRate"),t("gui.status")},new Object[0][]);table.setName("bikes.table");
            List<Bike> visible=new ArrayList<>();Runnable update=()->{
                String term=search.getText().strip().toLowerCase(Locale.ROOT);int choice=filter.getSelectedIndex();visible.clear();
                rows.stream().filter(b->(b.id()+" "+b.code()+" "+b.brand()+" "+b.model()+" "+catalogName(b.brand())+" "+catalogName(b.model())).toLowerCase(Locale.ROOT).contains(term))
                    .filter(b->choice==0||b.status()==BikeStatus.values()[choice-1]).forEach(visible::add);
                replace(table,visible.stream().map(b->new Object[]{b.id(),b.code(),catalogName(b.brand()),catalogName(b.model()),"¥ "+b.hourlyRate(),status(b.status())}).toArray(Object[][]::new));
            };watch(search,update);filter.addActionListener(e->update.run());update.run();
            pagePanel.add(tablePane(table),BorderLayout.CENTER);JPanel actions=panel(new FlowLayout(FlowLayout.LEFT,10,0));
            actions.add(action("gui.rentSelected",true,()->rentDialog(selected(table,visible).id())));
            if(user.admin()) {
                actions.add(action("gui.editBike",false,()->bikeDialog(selected(table,visible))));
                actions.add(action("gui.availability",false,()->availabilityDialog(selected(table,visible))));
            }
            actions.add(label(t("gui.selectRowHint"),11,MUTED,false));pagePanel.add(actions,BorderLayout.SOUTH);display(pagePanel);
        });
    }
    private void customerPage() {
        work(frame,()->catalog.customers(user,""),rows->{
            JPanel panel=panel(new BorderLayout(0,16));JTextField search=field("");search.setPreferredSize(new Dimension(300,40));
            JPanel tools=panel(new FlowLayout(FlowLayout.LEFT,10,0));tools.add(label(t("gui.customerSearch"),12,MUTED,false));tools.add(search);
            tools.add(action("gui.addCustomer",true,()->customerDialog(null)));panel.add(tools,BorderLayout.NORTH);
            JTable table=table(new String[]{t("gui.id"),t("gui.name"),t("gui.phone"),t("gui.email")},new Object[0][]);table.setName("customers.table");
            List<Customer> visible=new ArrayList<>();Runnable update=()->{
                String term=search.getText().strip().toLowerCase(Locale.ROOT);visible.clear();rows.stream().filter(c->(c.id()+" "+c.name()).toLowerCase(Locale.ROOT).contains(term)).forEach(visible::add);
                replace(table,visible.stream().map(c->new Object[]{c.id(),c.name(),c.phone(),c.email()==null?"—":c.email()}).toArray(Object[][]::new));
            };watch(search,update);update.run();panel.add(tablePane(table),BorderLayout.CENTER);
            JPanel actions=panel(new FlowLayout(FlowLayout.LEFT,10,0));actions.add(action("gui.editCustomer",false,()->customerDialog(selected(table,visible))));
            actions.add(label(t("gui.selectRowHint"),11,MUTED,false));panel.add(actions,BorderLayout.SOUTH);display(panel);
        });
    }
    private void rentalPage(boolean bills) {
        work(frame,()->rentals.history(user,bills?"RETURNED":null),rows->{
            JPanel panel=panel(new BorderLayout(0,16));JTextField search=field("");search.setPreferredSize(new Dimension(230,40));
            JComboBox<String> filter=new JComboBox<>(bills?new String[]{t("gui.allStatuses"),t("status.PENDING"),t("status.PAID")}:
                    new String[]{t("gui.allStatuses"),t("status.ACTIVE"),t("status.RETURNED")});
            JPanel tools=panel(new FlowLayout(FlowLayout.LEFT,10,0));tools.add(label(t("gui.search"),12,MUTED,false));tools.add(search);tools.add(filter);
            tools.add(label(t(bills?"gui.billsHint":"gui.ordersHint"),11,MUTED,false));panel.add(tools,BorderLayout.NORTH);
            JTable table=table(new String[]{t("gui.orderId"),t("gui.name"),t("gui.bikeCode"),t("gui.start"),t("gui.status"),t("gui.amount"),t("gui.paymentStatus")},new Object[0][]);
            widths(table,70,125,105,200,110,110,110);
            table.setName(bills?"bills.table":"rentals.table");List<Rental> visible=new ArrayList<>();Runnable update=()->{
                String term=search.getText().strip().toLowerCase(Locale.ROOT);int choice=filter.getSelectedIndex();visible.clear();
                rows.stream().filter(r->(r.id()+" "+r.customerName()+" "+r.bikeCode()).toLowerCase(Locale.ROOT).contains(term))
                    .filter(r->choice==0||(bills?r.paymentStatus()==(choice==1?PaymentStatus.PENDING:PaymentStatus.PAID):r.status()==(choice==1?RentalStatus.ACTIVE:RentalStatus.RETURNED))).forEach(visible::add);
                replace(table,visible.stream().map(r->new Object[]{r.id(),r.customerName(),r.bikeCode(),date(r.startedAt()),status(r.status()),
                        r.amount()==null?"—":"¥ "+r.amount(),r.paymentStatus()==null?"—":status(r.paymentStatus())}).toArray(Object[][]::new));
            };watch(search,update);filter.addActionListener(e->update.run());update.run();panel.add(tablePane(table),BorderLayout.CENTER);
            JPanel actions=panel(new FlowLayout(FlowLayout.LEFT,10,0));
            if(!bills)actions.add(action("gui.returnBike",true,()->returnDialog(selected(table,visible))));
            actions.add(action("gui.viewBill",false,()->billDialog(selected(table,visible))));
            actions.add(action("gui.recordPayment",bills,()->paymentDialog(selected(table,visible))));
            panel.add(actions,BorderLayout.SOUTH);display(panel);
        });
    }
    private void customerDialog(Customer c) {
        Form f=new Form(t(c==null?"gui.addCustomer":"gui.editCustomer"));
        JTextField name=f.text("gui.name",c==null?"":c.name()),phone=f.text("gui.phone",c==null?"":c.phone()),email=f.text("gui.email",c==null||c.email()==null?"":c.email());
        JTextField username=c==null?f.text("gui.username",""):null;JPasswordField password=c==null?f.secret("gui.initialPassword"):null;
        JPasswordField repeat=c==null?f.secret("gui.repeatPassword"):null;
        f.submit(()->{
            String n=name.getText(),p=phone.getText(),e=email.getText();
            String u=username==null?null:username.getText(),pw=password==null?null:new String(password.getPassword());
            if(c==null&&!pw.equals(new String(repeat.getPassword())))throw new AppException("auth.mismatch");
            work(f.dialog,()->{if(c==null)catalog.addCustomer(user,n,p,e,u,pw);else catalog.updateCustomer(user,c.id(),n,p,e);return true;},done->{f.dialog.dispose();loadPage();});
        });f.show();
    }
    private void bikeDialog(Bike b) {
        Form f=new Form(t(b==null?"gui.addBike":"gui.editBike"));JTextField code=f.text("gui.bikeCode",b==null?"":b.code()),brand=f.text("gui.brandField",b==null?"":b.brand());
        JTextField model=f.text("gui.model",b==null?"":b.model()),rate=f.text("gui.hourlyRate",b==null?"10.00":b.hourlyRate().toPlainString());
        f.note("gui.rateHint");f.submit(()->{
            String co=code.getText(),br=brand.getText(),mo=model.getText();BigDecimal price=money(rate.getText());
            work(f.dialog,()->{if(b==null)catalog.addBike(user,co,br,mo,price);else catalog.updateBike(user,b.id(),co,br,mo,price);return true;},done->{f.dialog.dispose();loadPage();});
        });f.show();
    }
    private void availabilityDialog(Bike b) {
        if(b.status()==BikeStatus.RENTED)throw new AppException("bike.rented");
        Form f=new Form(t("gui.availability"));f.detail(b.code()+" / "+catalogName(b.brand())+" "+catalogName(b.model()));
        JComboBox<String> states=new JComboBox<>(new String[]{t("status.AVAILABLE"),t("status.MAINTENANCE")});states.setSelectedIndex(b.status()==BikeStatus.MAINTENANCE?1:0);f.component("gui.status",states);
        f.submit(()->{BikeStatus status=states.getSelectedIndex()==0?BikeStatus.AVAILABLE:BikeStatus.MAINTENANCE;
            work(f.dialog,()->{catalog.setAvailability(user,b.id(),status);return true;},done->{f.dialog.dispose();loadPage();});});f.show();
    }
    private record Choices(List<Bike> bikes,List<Customer> customers) {}
    private record Choice(long id,String description) { @Override public String toString(){return description;} }
    private void rentDialog(Long chosenBike) {
        work(frame,()->new Choices(catalog.bikes(user,"",true),user.admin()?catalog.customers(user,""):List.of(catalog.customer(user,user.customerId()))),choices->{
            if(choices.bikes().isEmpty()) {info(frame,t("gui.noAvailable"));return;}
            if(choices.customers().isEmpty()) {info(frame,t("gui.noCustomers"));return;}
            Form f=new Form(t("gui.newRental"));
            JComboBox<Choice> customer=new JComboBox<>(choices.customers().stream().map(c->new Choice(c.id(),c.name()+"  (#"+c.id()+")")).toArray(Choice[]::new));
            JComboBox<Choice> bike=new JComboBox<>(choices.bikes().stream().map(b->new Choice(b.id(),b.code()+" · "+catalogName(b.brand())+" "+catalogName(b.model())+" · ¥"+b.hourlyRate()+"/h")).toArray(Choice[]::new));
            if(chosenBike!=null) {boolean found=false;for(int n=0;n<bike.getItemCount();n++)if(bike.getItemAt(n).id()==chosenBike){bike.setSelectedIndex(n);found=true;}
                if(!found){f.dialog.dispose();info(frame,t("bike.unavailable"));return;}}
            f.component("gui.customer",customer);f.component("gui.bike",bike);JTextField start=f.text("gui.startOptional","");
            JSpinner hours=new JSpinner(new SpinnerNumberModel(2,1,720,1));f.component("gui.plannedHours",hours);
            JLabel estimate=label("",18,PRIMARY,true);estimate.setAlignmentX(Component.LEFT_ALIGNMENT);f.fields.add(estimate);
            Runnable quote=()->{int idx=bike.getSelectedIndex();if(idx>=0)estimate.setText(t("gui.estimated",choices.bikes().get(idx).hourlyRate().multiply(BigDecimal.valueOf(((Number)hours.getValue()).longValue())).toPlainString()));};
            bike.addActionListener(e->quote.run());hours.addChangeListener(e->quote.run());quote.run();f.note("gui.rentalRule");
            f.submit(()->{long customerId=((Choice)customer.getSelectedItem()).id(),bikeId=((Choice)bike.getSelectedItem()).id();LocalDateTime time=parseTime(start.getText());int period=((Number)hours.getValue()).intValue();
                work(f.dialog,()->rentals.rent(user,customerId,bikeId,time,period),id->{f.dialog.dispose();info(frame,t("rental.created",id));loadPage();});});f.show();
        });
    }
    private void returnDialog(Rental r) {
        if(r.status()!=RentalStatus.ACTIVE)throw new AppException("rental.returned");
        Form f=new Form(t("gui.returnBike"));f.detail("#"+r.id()+" · "+r.bikeCode()+" · "+r.customerName());
        f.detail(t("gui.startedAt",date(r.startedAt())));f.detail(t("gui.lockedRate",r.hourlyRate().toPlainString()));
        JTextField returned=f.text("gui.returnOptional","");f.note("gui.returnRule");
        f.submit(()->{LocalDateTime end=parseTime(returned.getText());Charge charge=Billing.calculate(r.startedAt(),end,r.hourlyRate());
            if(!confirm(f.dialog,t("gui.returnConfirm",charge.hours(),charge.amount().toPlainString())))return;
            work(f.dialog,()->{rentals.returnBike(user,r.id(),end);return rentals.get(user,r.id());},done->{f.dialog.dispose();loadPage();billDialog(done);});});f.show();
    }
    private void billDialog(Rental r) {
        if(r.status()==RentalStatus.ACTIVE){info(frame,t("billing.active"));return;}
        Form f=new Form(t("gui.billTitle"));f.detail("VELO / #"+r.id());
        f.detail(r.customerName()+"  ·  "+r.bikeCode());f.detail(t("gui.startedAt",date(r.startedAt())));f.detail(t("gui.returnedAt",date(r.returnedAt())));
        f.detail(t("gui.billHours",r.billedHours()));f.detail(t("gui.lockedRate",r.hourlyRate().toPlainString()));
        JLabel total=label("¥ "+r.amount().toPlainString(),36,PRIMARY,true);total.setAlignmentX(Component.LEFT_ALIGNMENT);f.fields.add(total);f.fields.add(Box.createVerticalStrut(16));
        f.detail(t("gui.paymentLabel",t("status."+r.paymentStatus())));
        if(r.paymentStatus()==PaymentStatus.PAID) {f.detail(t("gui.paymentMethod",t("method."+r.paymentMethod())));f.detail(t("gui.paidAt",date(r.paidAt())));}
        f.note("gui.rentalRule");
        if(r.paymentStatus()==PaymentStatus.PENDING)f.extra("gui.recordPayment",()->{f.dialog.dispose();paymentDialog(r);});
        f.extra("gui.exportBill",()->{
            JFileChooser chooser=new JFileChooser();chooser.setSelectedFile(new File("VELO-bill-"+r.id()+".txt"));
            if(chooser.showSaveDialog(f.dialog)==JFileChooser.APPROVE_OPTION) {
                Path path=chooser.getSelectedFile().toPath();if(Files.exists(path)&&!confirm(f.dialog,t("gui.overwrite")))return;
                try {Files.writeString(path,t("billing.receipt",r.id(),date(r.startedAt()),date(r.returnedAt()),r.billedHours(),r.hourlyRate().toPlainString(),r.amount().toPlainString(),t("status."+r.paymentStatus()),r.paymentMethod()==null?"-":t("method."+r.paymentMethod()),date(r.paidAt())),StandardCharsets.UTF_8);info(f.dialog,t("saved"));}
                catch(IOException e){error(f.dialog,e);}
            }
        });f.show();
    }
    private void paymentDialog(Rental r) {
        if(r.status()!=RentalStatus.RETURNED)throw new AppException("payment.notReturned");
        if(r.paymentStatus()==PaymentStatus.PAID)throw new AppException("payment.alreadyPaid");
        Form f=new Form(t("gui.recordPayment"));f.detail("#"+r.id()+" · "+r.customerName()+" · "+r.bikeCode());f.detail(t("gui.payable",r.amount().toPlainString()));
        JComboBox<String> method=new JComboBox<>(new String[]{t("method.CASH"),t("method.CARD"),t("method.TRANSFER")});f.component("gui.method",method);f.note("gui.manualPayment");
        f.submit(()->{PaymentMethod selected=PaymentMethod.values()[method.getSelectedIndex()];
            work(f.dialog,()->{rentals.pay(user,r.id(),selected);return rentals.get(user,r.id());},done->{f.dialog.dispose();loadPage();billDialog(done);});});f.show();
    }
    private void accountDialog() {
        Form f=new Form(t("gui.account"));f.detail(user.username()+" / "+t("role."+user.role()));
        f.extra("gui.changePassword",()->{
            Form change=new Form(t("gui.changePassword"));JPasswordField old=change.secret("gui.oldPassword"),next=change.secret("gui.newPassword"),repeat=change.secret("gui.repeatPassword");
            change.submit(()->{String before=new String(old.getPassword()),after=new String(next.getPassword());if(!after.equals(new String(repeat.getPassword())))throw new AppException("auth.mismatch");
                work(change.dialog,()->{auth.changePassword(user,before,after);return true;},done->{change.dialog.dispose();info(f.dialog,t("saved"));});});change.show();
        });
        if(!user.admin())f.extra("gui.myProfile",()->work(f.dialog,()->catalog.customer(user,user.customerId()),c->info(f.dialog,c.name()+"\n"+c.phone()+"\n"+(c.email()==null?"":c.email()))));
        f.note("gui.accountHint");f.show();
    }
    private void connectionDialog() {
        Form f=new Form(t("gui.connectionSetup"));f.dialog.setSize(670,730);
        JTextField url=f.text("gui.jdbcUrl",config.url()),username=f.text("gui.dbUser",config.user());JPasswordField password=f.secret("gui.dbPassword");password.setText(config.password());
        f.note("gui.databaseHint");
        java.util.function.Supplier<AppConfig> values=()->{
            String address=url.getText().strip();if(!address.startsWith("jdbc:mysql:")&&!address.startsWith("jdbc:mariadb:"))throw new AppException("config.url");
            return new AppConfig(address,username.getText().strip(),new String(password.getPassword()),config.language());
        };
        f.extra("gui.testConnection",()->{
            AppConfig c=values.get();work(f.dialog,()->new Database(c).read(connection->connection.isValid(3)),ok->info(f.dialog,t(ok?"gui.connectionOk":"db.connection")));
        });
        f.extra("gui.initializeTables",()->{AppConfig c=values.get();work(f.dialog,()->{new Database(c).initialize();return true;},ok->info(f.dialog,t("setup.done")));});
        f.extra("gui.createAdmin",()->{
            AppConfig c=values.get();Form admin=new Form(t("gui.createAdmin"));JTextField name=admin.text("gui.username","admin");JPasswordField pw=admin.secret("gui.newPassword"),repeat=admin.secret("gui.repeatPassword");
            admin.submit(()->{String n=name.getText(),pass=new String(pw.getPassword());if(!pass.equals(new String(repeat.getPassword())))throw new AppException("auth.mismatch");
                work(admin.dialog,()->{new AuthService(new Database(c)).bootstrapAdmin(n,pass);return true;},done->{admin.dialog.dispose();info(f.dialog,t("auth.adminCreated"));});});admin.show();
        });
        f.extra("gui.demoData",()->{AppConfig c=values.get();if(confirm(f.dialog,t("gui.seedConfirm")))work(f.dialog,()->DemoData.seed(new Database(c)),created->info(f.dialog,t(created?"setup.seeded":"setup.seedExists")));});
        f.submit(()->{
            AppConfig next=values.get();work(f.dialog,()->{
                try(var connection=new Database(next).connect()) {if(!connection.isValid(3))throw new SQLException("Connection invalid");}
                Properties p=new Properties();p.setProperty("db.url",next.url());p.setProperty("db.user",next.user());p.setProperty("db.password",next.password());p.setProperty("app.language",next.language());
                Files.createDirectories(Path.of("config"));Path temp=Files.createTempFile(Path.of("config"),"app-",".tmp");
                try(Writer out=Files.newBufferedWriter(temp,StandardCharsets.UTF_8)){p.store(out,"E-Bike desktop database configuration");}
                try{Files.move(temp,Path.of("config/app.properties"),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
                catch(AtomicMoveNotSupportedException e){Files.move(temp,Path.of("config/app.properties"),StandardCopyOption.REPLACE_EXISTING);}
                LocalDatabase.disable();return next;
            },saved->{configure(saved);f.dialog.dispose();info(frame,t("gui.connectionSaved"));});
        });f.show();
    }

    private final class Form {
        final JDialog dialog=new JDialog(frame,true);
        final JPanel fields=stack(),buttons=panel(new FlowLayout(FlowLayout.RIGHT,10,0));
        Form(String title) {
            dialog.setTitle(title);dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);dialog.setSize(570,660);dialog.setMinimumSize(new Dimension(480,400));
            JPanel root=new JPanel(new BorderLayout(0,20));root.setBackground(BG);root.setBorder(pad(26,30,22,30));
            root.add(label(title,23,INK,true),BorderLayout.NORTH);fields.setBorder(pad(0,0,8,10));
            JScrollPane scroll=new JScrollPane(fields);scroll.setBorder(null);scroll.setOpaque(false);scroll.getViewport().setOpaque(false);scroll.getVerticalScrollBar().setUnitIncrement(18);root.add(scroll,BorderLayout.CENTER);
            buttons.add(button(t("gui.close"),false,dialog::dispose));root.add(buttons,BorderLayout.SOUTH);dialog.setContentPane(root);
        }
        JTextField text(String key,String value) {JTextField f=field(value);f.setName(key);component(key,f);return f;}
        JPasswordField secret(String key) {JPasswordField f=UiKit.secret();f.setName(key);component(key,f);return f;}
        void component(String key,JComponent component) {component.getAccessibleContext().setAccessibleName(t(key));addField(fields,t(key),component);}
        void detail(String text) {JLabel l=label(text,13,INK,false);l.setAlignmentX(Component.LEFT_ALIGNMENT);fields.add(l);fields.add(Box.createVerticalStrut(16));}
        void note(String key) {JLabel l=label(t(key),12,MUTED,false);l.setAlignmentX(Component.LEFT_ALIGNMENT);fields.add(Box.createVerticalStrut(8));fields.add(l);fields.add(Box.createVerticalStrut(12));}
        void extra(String key,Runnable action) {JButton b=DesktopApp.this.action(key,false,action);b.setAlignmentX(Component.LEFT_ALIGNMENT);fields.add(b);fields.add(Box.createVerticalStrut(10));}
        void submit(Runnable action) {JButton save=button(t("gui.save"),true,()->{try{action.run();}catch(Exception e){error(dialog,e);}});save.setName("form.submit");buttons.add(save);dialog.getRootPane().setDefaultButton(save);}
        void show() {dialog.setLocationRelativeTo(frame);dialog.setVisible(true);}
    }
    private static void addField(JPanel panel,String text,JComponent field) {
        JLabel title=label(text,12,MUTED,false);title.setLabelFor(field);title.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(title);panel.add(Box.createVerticalStrut(8));field.setAlignmentX(Component.LEFT_ALIGNMENT);field.setMaximumSize(new Dimension(Integer.MAX_VALUE,43));
        field.setPreferredSize(new Dimension(300,43));panel.add(field);panel.add(Box.createVerticalStrut(20));
    }
    private static JTable table(String[] columns,Object[][] rows) {
        return new JTable(new DefaultTableModel(rows,columns){@Override public boolean isCellEditable(int row,int column){return false;}});
    }
    private static void replace(JTable table,Object[][] data) {
        DefaultTableModel model=(DefaultTableModel)table.getModel();model.setRowCount(0);for(Object[] row:data)model.addRow(row);
    }
    private static void widths(JTable table,int... widths) {for(int n=0;n<widths.length;n++)table.getColumnModel().getColumn(n).setPreferredWidth(widths[n]);}
    private <T> T selected(JTable table,List<T> rows) {int index=table.getSelectedRow();if(index<0)throw new AppException("gui.selectFirst");return rows.get(table.convertRowIndexToModel(index));}
    private StatusCell status(Enum<?> status) {Color c=status==BikeStatus.MAINTENANCE||status==PaymentStatus.PENDING?ORANGE:status==RentalStatus.ACTIVE||status==BikeStatus.RENTED?new Color(72,138,155):PRIMARY;return new StatusCell(t("status."+status.name()),c);}
    private static void watch(JTextField field,Runnable run) {field.getDocument().addDocumentListener(new DocumentListener(){public void insertUpdate(DocumentEvent e){run.run();}public void removeUpdate(DocumentEvent e){run.run();}public void changedUpdate(DocumentEvent e){run.run();}});}
    private static LocalDateTime parseTime(String value) {if(value.isBlank())return LocalDateTime.now().withNano(0);try{return LocalDateTime.parse(value.strip(),INPUT);}catch(DateTimeParseException e){throw new AppException("validation.dateFormat");}}
    private static BigDecimal money(String value) {try{return Validation.rate(new BigDecimal(value.strip()));}catch(NumberFormatException e){throw new AppException("validation.rate");}}
    private static String date(LocalDateTime value) {return value==null?"—":value.format(DISPLAY);}
    private boolean confirm(Component owner,String message) {return JOptionPane.showConfirmDialog(owner,message,t("gui.confirm"),JOptionPane.YES_NO_OPTION,JOptionPane.QUESTION_MESSAGE)==JOptionPane.YES_OPTION;}
    private void info(Component owner,String message) {JOptionPane.showMessageDialog(owner,message,t("gui.appTitle"),JOptionPane.INFORMATION_MESSAGE);}
    private void error(Component owner,Throwable e) {
        while(e instanceof java.util.concurrent.ExecutionException&&e.getCause()!=null)e=e.getCause();String message;
        if(e instanceof AppException a)message=t(a.key(),a.arguments());
        else if(e instanceof SQLException sql) {
            String state=sql.getSQLState();String key=sql.getErrorCode()==1062?"db.duplicate":sql.getErrorCode()==1146?"db.schema":
                    state!=null&&(state.startsWith("08")||state.equals("28000")||sql.getErrorCode()==1049)?"db.connection":"db.error";message=t(key);
        } else message=t("error.unexpected")+" ("+e.getClass().getSimpleName()+")";
        JOptionPane.showMessageDialog(owner,message,t("gui.error"),JOptionPane.WARNING_MESSAGE);
    }
    /** Every JDBC operation runs off the EDT; the owner remains blocked until completion. */
    private <T> void work(Component owner,Callable<T> task,Consumer<T> success) {
        if(busy)return;busy=true;
        RootPaneContainer root=owner instanceof RootPaneContainer r?r:frame;
        JPanel glass=new JPanel();glass.setOpaque(false);glass.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));glass.addMouseListener(new MouseAdapter(){});
        root.setGlassPane(glass);glass.setVisible(true);if(footer!=null)footer.setText(t("gui.loading"));
        new SwingWorker<T,Void>() {
            @Override protected T doInBackground() throws Exception{return task.call();}
            @Override protected void done() {
                busy=false;glass.setVisible(false);if(footer!=null)footer.setText(t("gui.connected"));
                try{success.accept(get());}catch(Exception e){error(owner,e);}
            }
        }.execute();
    }
}
