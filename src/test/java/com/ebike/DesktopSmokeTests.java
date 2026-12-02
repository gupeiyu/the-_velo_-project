package com.ebike;

import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import static com.ebike.Models.*;

/** In-process Swing integration tests. No OS input or real user authentication is automated. */
public final class DesktopSmokeTests {
    private static DesktopApp app;
    private static int checks;
    private static <T> T edt(Callable<T> task) throws Exception {
        FutureTask<T> future=new FutureTask<>(task);SwingUtilities.invokeAndWait(future);return future.get();
    }
    private static Component find(Component root,String name) {
        if(name.equals(root.getName()))return root;
        if(root instanceof Container c)for(Component child:c.getComponents()){Component result=find(child,name);if(result!=null)return result;}
        return null;
    }
    private static JButton buttonByText(Component root,String text) {
        if(root instanceof JButton b&&b.getText().equals(text))return b;
        if(root instanceof Container c)for(Component child:c.getComponents()){JButton result=buttonByText(child,text);if(result!=null)return result;}
        return null;
    }
    private static void waitUntil(Callable<Boolean> condition) throws Exception {
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);
        while(System.nanoTime()<deadline){if(edt(condition))return;Thread.sleep(40);}
        throw new AssertionError("Timed out waiting for Swing operation");
    }
    private static void idle() throws Exception {waitUntil(()->!app.isWorking());}
    private static void check(boolean value,String label) {if(!value)throw new AssertionError(label);checks++;System.out.println("PASS "+label);}
    private static void nav(String page) throws Exception {
        edt(()->{((JButton)find(app.frame,"nav."+page)).doClick();return null;});idle();
    }
    private static JDialog dialog(String title) {
        for(Window w:Window.getWindows())if(w instanceof JDialog d&&d.isVisible()&&d.getTitle().equals(title))return d;
        return null;
    }
    private static JDialog openForm(String button,String title) throws Exception {
        SwingUtilities.invokeLater(()->buttonByText(app.frame,button).doClick());
        waitUntil(()->dialog(title)!=null);return edt(()->dialog(title));
    }
    private static void fill(JDialog dialog,String key,String value) throws Exception {
        edt(()->{((JTextField)find(dialog,key)).setText(value);return null;});
    }
    private static void submit(JDialog dialog) throws Exception {
        edt(()->{((JButton)find(dialog,"form.submit")).doClick();return null;});
        waitUntil(()->!dialog.isVisible());idle();
    }
    private static void capture(String file) throws Exception {
        captureComponent(app.frame.getContentPane(),file);
    }
    private static void captureComponent(Component surface,String file) throws Exception {
        edt(()->{
            BufferedImage image=new BufferedImage(surface.getWidth(),surface.getHeight(),BufferedImage.TYPE_INT_RGB);
            Graphics2D g=image.createGraphics();surface.printAll(g);g.dispose();Path path=Path.of("docs/screenshots",file);Files.createDirectories(path.getParent());ImageIO.write(image,"png",path.toFile());return null;
        });
    }
    public static void main(String[] args) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));String url=System.getenv("EBIKE_TEST_DB_URL");
        if(url==null||!url.matches("jdbc:mysql://[^/]+/ebike_test_gui[a-zA-Z0-9_]*(\\?.*)?"))throw new IllegalStateException("Use an isolated ebike_test_gui* database.");
        AppConfig config=new AppConfig(url,System.getenv().getOrDefault("EBIKE_TEST_DB_USER","root"),System.getenv().getOrDefault("EBIKE_TEST_DB_PASSWORD",""),"zh");
        Database db=new Database(config);db.initialize();AuthService auth=new AuthService(db);CatalogService catalog=new CatalogService(db);RentalService rentals=new RentalService(db);
        if(db.read(c->Database.one(c,"SELECT COUNT(*) FROM users",r->r.getLong(1)))==0){
            auth.bootstrapAdmin("qaadmin","Quality123!");DemoData.seed(db);User admin=auth.login("qaadmin","Quality123!");
            String[] names={"陈小雨","林一凡","赵明","周子涵","王思远","李可欣"};
            for(int n=0;n<names.length;n++)catalog.addCustomer(admin,names[n],"1390000000"+n,"qa"+n+"@example.com","customer"+n,"Customer123!");
            for(int n=5;n<=12;n++)catalog.addBike(admin,String.format("EB-%03d",n),n%2==0?"雅迪":"爱玛",n%2==0?"城市轻行":"轻旅 Pro",new BigDecimal(n%2==0?"15.00":"12.00"));
            java.util.List<Customer> customers=catalog.customers(admin,"");java.util.List<Bike> bikes=catalog.bikes(admin,"",true);
            LocalDateTime now=LocalDateTime.now().withNano(0);
            for(int n=0;n<9;n++){
                Customer customer=customers.get(n%customers.size());Bike bike=bikes.get(n%bikes.size());LocalDateTime start=now.minusDays(12-n).minusHours(4);
                long id=rentals.rent(admin,customer.id(),bike.id(),start,3);rentals.returnBike(admin,id,start.plusHours(2).plusMinutes(18));if(n%3!=0)rentals.pay(admin,id,PaymentMethod.values()[n%3]);
            }
            rentals.rent(admin,customers.get(1).id(),bikes.get(0).id(),now.minusHours(2),4);
            rentals.rent(admin,customers.get(2).id(),bikes.get(1).id(),now.minusHours(1),3);
        }
        User admin=auth.login("qaadmin","Quality123!");
        edt(()->{UiKit.install();app=new DesktopApp(config);app.open();return null;});capture("00-login.png");
        edt(()->{app.showWorkspace(admin);app.frame.setTitle("VELO UI QA");return null;});idle();
        check(edt(()->app.frame.isVisible()&&find(app.frame,"nav.customers")!=null),"admin workspace and navigation");capture("01-overview.png");
        nav("bikes");check(edt(()->((JTable)find(app.frame,"bikes.table")).getRowCount()>=12),"fleet table loaded");
        edt(()->{((JTextField)find(app.frame,"bikes.search")).setText("EB-001");return null;});
        check(edt(()->((JTable)find(app.frame,"bikes.table")).getRowCount()==1),"live fleet search");
        edt(()->{((JTextField)find(app.frame,"bikes.search")).setText("");return null;});capture("02-fleet.png");
        int bikeCount=edt(()->((JTable)find(app.frame,"bikes.table")).getRowCount());
        JDialog bikeForm=openForm("＋ 添加车辆","＋ 添加车辆");String suffix=String.valueOf(System.currentTimeMillis());
        fill(bikeForm,"gui.bikeCode","UI-"+suffix);fill(bikeForm,"gui.brandField","界面测试品牌");fill(bikeForm,"gui.model","城市版");fill(bikeForm,"gui.hourlyRate","18.50");submit(bikeForm);
        check(edt(()->((JTable)find(app.frame,"bikes.table")).getRowCount()==bikeCount+1),"add-bike form persists and refreshes");
        nav("customers");int customerCount=edt(()->((JTable)find(app.frame,"customers.table")).getRowCount());capture("03-customers.png");
        JDialog customerForm=openForm("＋ 添加客户","＋ 添加客户");
        fill(customerForm,"gui.name","界面测试客户");fill(customerForm,"gui.phone","158"+suffix.substring(suffix.length()-8));fill(customerForm,"gui.email","");
        fill(customerForm,"gui.username","ui_"+suffix);fill(customerForm,"gui.initialPassword","UiTest123!");fill(customerForm,"gui.repeatPassword","UiTest123!");submit(customerForm);
        check(edt(()->((JTable)find(app.frame,"customers.table")).getRowCount()==customerCount+1),"add-customer form persists and refreshes");
        nav("rentals");check(edt(()->((JTable)find(app.frame,"rentals.table")).getRowCount()>=11),"rental table loaded");capture("04-rentals.png");
        nav("bills");check(edt(()->((JTable)find(app.frame,"bills.table")).getRowCount()>=9),"bills table loaded");capture("05-bills.png");
        edt(()->{((JTable)find(app.frame,"bills.table")).setRowSelectionInterval(0,0);return null;});
        JDialog bill=openForm("查看账单","租赁账单");captureComponent(bill.getContentPane(),"06-bill-detail.png");
        check(edt(()->buttonByText(bill,"导出账单 TXT")!=null),"bill details and export action");edt(()->{bill.dispose();return null;});
        JDialog rent=openForm("＋ 新建租赁","＋ 新建租赁");captureComponent(rent.getContentPane(),"07-new-rental.png");
        check(edt(()->find(rent,"gui.startOptional")!=null),"rental dialog loads available choices");edt(()->{rent.dispose();return null;});
        edt(()->{buttonByText(app.frame,"中文 / EN").doClick();return null;});idle();
        check(edt(()->buttonByText(app.frame,"+ New rental")!=null),"English workspace switch");
        edt(()->{buttonByText(app.frame,"中文 / EN").doClick();return null;});idle();
        User customer=auth.login("alice","Demo12345!");edt(()->{app.showWorkspace(customer);return null;});idle();
        check(edt(()->find(app.frame,"nav.customers")==null),"customer workspace hides admin navigation");
        nav("rentals");int expected=rentals.history(customer,null).size();
        check(edt(()->((JTable)find(app.frame,"rentals.table")).getRowCount()==expected),"customer table uses own history");
        edt(()->{app.showWorkspace(admin);app.frame.setTitle("VELO UI QA");return null;});idle();
        System.out.println("PASS: "+checks+" desktop UI checks; screenshots written to docs/screenshots");
        if(args.length==0||!args[0].equals("--preview"))edt(()->{app.frame.dispose();return null;});
    }
}
