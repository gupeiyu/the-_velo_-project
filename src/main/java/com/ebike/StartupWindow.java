package com.ebike;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.util.List;

/** Prepares local storage off the event thread before the login window is shown. */
final class StartupWindow {
    static void open() {
        SwingUtilities.invokeLater(()->{
            UiKit.install();JFrame window=new JFrame("VELO · 正在准备");window.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
            JPanel panel=new JPanel(new BorderLayout(0,20));panel.setBackground(UiKit.BG);panel.setBorder(UiKit.pad(30,32,30,32));
            panel.add(UiKit.label("VELO  /  准备本机数据库",22,UiKit.INK,true),BorderLayout.NORTH);
            JLabel progress=UiKit.label("正在检查数据库状态…",13,UiKit.MUTED,false);panel.add(progress,BorderLayout.CENTER);
            JProgressBar bar=new JProgressBar();bar.setIndeterminate(true);panel.add(bar,BorderLayout.SOUTH);
            window.setContentPane(panel);window.setSize(560,220);window.setLocationRelativeTo(null);window.setVisible(true);
            new SwingWorker<AppConfig,String>() {
                @Override protected AppConfig doInBackground() throws Exception {return LocalDatabase.ensureRunning(Path.of("."),this::publish);}
                @Override protected void process(List<String> updates){progress.setText(updates.get(updates.size()-1));}
                @Override protected void done(){
                    window.dispose();try{new DesktopApp(get()).open();}
                    catch(Exception e){Throwable cause=e.getCause()==null?e:e.getCause();
                        JOptionPane.showMessageDialog(null,"本机数据库准备未完成："+cause.getMessage()+"\n可在登录页面使用数据库配置窗口连接已有的 MySQL。","VELO · 启动提示",JOptionPane.WARNING_MESSAGE);
                        DesktopApp.launch();}
                }
            }.execute();
        });
    }
}
