package com.ebike;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.geom.*;

/** Small, dependency-free Swing design system. */
final class UiKit {
    static final Color BG=new Color(244,247,249), INK=new Color(27,49,56), MUTED=new Color(112,130,138);
    static final Color PRIMARY=new Color(19,125,113), DARK=new Color(16,45,48), LINE=new Color(228,235,238);
    static final Color SOFT=new Color(230,245,240), ORANGE=new Color(210,143,49);
    static final Font FONT=new Font("Microsoft YaHei UI",Font.PLAIN,14);
    static void install() {
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) { }
        var keys=UIManager.getDefaults().keys();
        while(keys.hasMoreElements()) {
            Object key=keys.nextElement();
            if(UIManager.get(key) instanceof Font) UIManager.put(key,FONT);
        }
        UIManager.put("Panel.background",BG);
        UIManager.put("OptionPane.background",BG);
        UIManager.put("TextField.caretForeground",INK);
        UIManager.put("ComboBox.background",Color.WHITE);
        UIManager.put("ComboBox.selectionBackground",SOFT);
        UIManager.put("ComboBox.selectionForeground",INK);
        UIManager.put("Table.focusCellHighlightBorder",new EmptyBorder(0,0,0,0));
        UIManager.put("ScrollBar.width",10);
    }
    static JLabel label(String text,int size,Color color,boolean bold) {
        JLabel label=new JLabel(text);
        label.setFont(FONT.deriveFont(bold?Font.BOLD:Font.PLAIN,(float)size));
        label.setForeground(color); return label;
    }
    static JPanel panel(LayoutManager layout) { JPanel p=new JPanel(layout); p.setOpaque(false); return p; }
    static JPanel vertical(int gap) {
        JPanel p=panel(new GridLayout(0,1,0,gap)); return p;
    }
    static JPanel stack() { JPanel p=panel(null); p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS)); return p; }
    static Border pad(int top,int left,int bottom,int right) { return new EmptyBorder(top,left,bottom,right); }
    static JTextField field(String value) { JTextField f=new JTextField(value); styleField(f); return f; }
    static JPasswordField secret() { JPasswordField f=new JPasswordField(); styleField(f); return f; }
    static void styleField(JTextField f) {
        f.setFont(FONT); f.setForeground(INK); f.setBackground(Color.WHITE);
        f.setBorder(new CompoundBorder(new LineBorder(LINE,1,true),pad(10,12,10,12)));
        f.setPreferredSize(new Dimension(220,42));
    }
    static JButton button(String text,boolean primary,Runnable action) {
        JButton b=new RoundedButton(text,primary);
        b.addActionListener(e->action.run()); return b;
    }
    static JPanel card(LayoutManager layout) { return new RoundedPanel(layout,Color.WHITE,18); }
    static JScrollPane tablePane(JTable table) {
        table.setFont(FONT.deriveFont(13f)); table.setForeground(INK); table.setBackground(Color.WHITE);
        table.setRowHeight(48); table.setShowGrid(false); table.setIntercellSpacing(new Dimension(0,0));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(SOFT); table.setSelectionForeground(INK);
        table.setFillsViewportHeight(true); table.setAutoCreateRowSorter(true);
        JTableHeader header=table.getTableHeader(); header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(0,44)); header.setBackground(new Color(247,250,251));
        header.setForeground(MUTED); header.setFont(FONT.deriveFont(Font.BOLD,12f));
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t,Object value,boolean s,boolean f,int row,int col) {
                super.getTableCellRendererComponent(t,value,s,f,row,col);
                setBackground(new Color(247,250,251)); setForeground(MUTED);
                setFont(FONT.deriveFont(Font.BOLD,12f)); setBorder(pad(0,14,0,10)); return this;
            }
        });
        table.setDefaultRenderer(Object.class,new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t,Object value,boolean selected,boolean focused,int row,int col) {
                super.getTableCellRendererComponent(t,value,selected,focused,row,col);
                setBackground(selected?SOFT:row%2==0?Color.WHITE:new Color(251,253,253));
                setForeground(INK); setBorder(pad(0,14,0,10));
                if(value instanceof StatusCell status) {
                    setText("●  "+status.text()); setForeground(status.color());
                }
                return this;
            }
        });
        JScrollPane scroll=new JScrollPane(table); scroll.setBorder(new LineBorder(LINE,1,true));
        scroll.getViewport().setBackground(Color.WHITE); return scroll;
    }
    record StatusCell(String text,Color color) { @Override public String toString() {return text;} }
    static final class RoundedPanel extends JPanel {
        private final Color color; private final int radius;
        RoundedPanel(LayoutManager layout,Color color,int radius) {super(layout);this.color=color;this.radius=radius;setOpaque(false);}
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=(Graphics2D)graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(color);g.fillRoundRect(0,0,getWidth(),getHeight(),radius,radius);g.dispose();super.paintComponent(graphics);
        }
    }
    private static final class RoundedButton extends JButton {
        private final boolean primary;
        RoundedButton(String text,boolean primary) {
            super(text);this.primary=primary;setFont(FONT.deriveFont(Font.BOLD,13f));
            setForeground(primary?Color.WHITE:INK);setBorder(pad(10,18,10,18));
            setFocusPainted(false);setContentAreaFilled(false);setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(!isEnabled()?LINE:primary?(getModel().isRollover()?PRIMARY.brighter():PRIMARY):
                    (getModel().isRollover()?SOFT:Color.WHITE));
            g.fillRoundRect(0,0,getWidth(),getHeight(),10,10);
            if(!primary) {g.setColor(LINE);g.drawRoundRect(0,0,getWidth()-1,getHeight()-1,10,10);}
            g.dispose();super.paintComponent(graphics);
        }
    }
    /** Original Java2D illustration, scales cleanly on high-DPI displays. */
    static final class BikeArt extends JComponent {
        private final boolean landscape;
        BikeArt(boolean landscape) { this.landscape=landscape;setPreferredSize(new Dimension(360,220)); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            double scale=Math.min(getWidth()/420.0,getHeight()/260.0);
            g.translate((getWidth()-420*scale)/2,(getHeight()-260*scale)/2);g.scale(scale,scale);
            if(landscape) {
                g.setColor(new Color(255,255,255,12));g.fillOval(180,-90,320,320);g.fillOval(-90,130,250,250);
                g.setColor(new Color(160,223,193,35));g.fill(new RoundRectangle2D.Double(12,207,396,2,2,2));
            }
            g.setColor(new Color(0,0,0,22));g.fillOval(30,210,360,20);
            g.setStroke(new BasicStroke(9,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            for(int x:new int[]{90,320}) {
                g.setColor(new Color(11,37,40));g.fillOval(x-52,126,104,104);
                g.setColor(new Color(196,226,215));g.setStroke(new BasicStroke(4));g.drawOval(x-44,134,88,88);
                g.setColor(new Color(143,179,167));g.setStroke(new BasicStroke(1));
                for(int a=0;a<12;a++) {double r=a*Math.PI/6;g.drawLine(x,178,x+(int)(40*Math.cos(r)),178+(int)(40*Math.sin(r)));}
            }
            g.setStroke(new BasicStroke(12,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.setColor(new Color(190,236,154));
            g.drawLine(90,178,153,98);g.drawLine(153,98,210,178);g.drawLine(210,178,90,178);
            g.drawLine(153,98,287,98);g.drawLine(287,98,210,178);g.drawLine(287,98,320,178);
            g.setColor(new Color(24,79,73));g.setStroke(new BasicStroke(8));g.drawLine(287,98,275,62);g.drawLine(275,62,300,62);
            g.drawLine(153,98,145,77);g.drawLine(130,76,165,76);
            g.setColor(new Color(241,249,223));g.fillRoundRect(164,105,38,55,9,9);
            g.setColor(PRIMARY);g.fillPolygon(new int[]{185,176,185,180,194,186},new int[]{114,135,135,151,129,129},6);
            g.setColor(new Color(22,59,58));g.fillOval(198,166,24,24);g.setStroke(new BasicStroke(4));
            g.drawLine(210,178,230,190);g.drawLine(223,191,238,191);g.dispose();
        }
    }
    static final class FleetChart extends JComponent {
        private final int available,rented,maintenance;
        FleetChart(int a,int r,int m) {available=a;rented=r;maintenance=m;setPreferredSize(new Dimension(210,190));}
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int size=Math.min(getWidth()-24,getHeight()-12),x=(getWidth()-size)/2,y=(getHeight()-size)/2;
            int total=available+rented+maintenance;double angle=90;
            g.setStroke(new BasicStroke(20,BasicStroke.CAP_BUTT,BasicStroke.JOIN_ROUND));
            int inset=14;g.setColor(LINE);g.drawOval(x+inset,y+inset,size-2*inset,size-2*inset);
            int[] counts={available,rented,maintenance};Color[] colors={PRIMARY,new Color(130,188,170),ORANGE};
            if(total>0) for(int j=0;j<3;j++) {
                double extent=-360.0*counts[j]/total;g.setColor(colors[j]);
                g.draw(new Arc2D.Double(x+inset,y+inset,size-2*inset,size-2*inset,angle,extent,Arc2D.OPEN));angle+=extent;
            }
            String text=String.valueOf(total);g.setFont(FONT.deriveFont(Font.BOLD,38));g.setColor(INK);
            FontMetrics fm=g.getFontMetrics();g.drawString(text,(getWidth()-fm.stringWidth(text))/2,getHeight()/2+12);g.dispose();
        }
    }
}
