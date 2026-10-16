package vn.edu.studygroup.common.ui.component;

import vn.edu.studygroup.common.ui.theme.*;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;

/** Small, reusable desktop primitives. All methods are presentation-only. */
public final class Ui {
    private Ui() { }
    public static JPanel panel(LayoutManager layout) { JPanel p=new JPanel(layout); p.setOpaque(false); return p; }
    public static JPanel surface(LayoutManager layout, String token, int padding) {
        JPanel p=new JPanel(layout); p.putClientProperty("app.background",token);
        p.setBackground(AppTheme.color(token)); p.setBorder(new EmptyBorder(padding,padding,padding,padding)); return p;
    }
    public static JLabel label(String text,int size,String token) {
        JLabel l=new JLabel(text); l.putClientProperty("html.disable",true); l.putClientProperty("app.foreground",token);
        l.setFont(AppTheme.font(size)); l.setForeground(AppTheme.color(token)); return l;
    }
    public static JButton button(String text,String icon,String variant) {
        JButton b=new JButton(text){@Override protected void paintComponent(Graphics g){super.paintComponent(g);if(Boolean.TRUE.equals(getClientProperty("app.activeTab"))){g.setColor(AppTheme.color("primary"));g.fillRect(4,getHeight()-2,getWidth()-8,2);}}}; b.putClientProperty("app.button",variant); b.putClientProperty("app.icon",icon);
        b.setFont(AppTheme.font(12)); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setMinimumSize(new Dimension(32,32)); b.setPreferredSize(new Dimension(Math.max(32,b.getPreferredSize().width+12),32));
        b.setMargin(new Insets(4,8,4,8)); styleButton(b);
        b.setPreferredSize(null); Dimension natural=b.getUI().getPreferredSize(b);
        b.setPreferredSize(new Dimension(Math.max(32,natural.width+8),Math.max(32,natural.height))); return b;
    }
    public static JButton iconButton(String icon,String tooltip) {
        JButton b=button("",icon,"ghost"); b.setMargin(new Insets(0,0,0,0)); b.setPreferredSize(new Dimension(32,32)); b.setToolTipText(tooltip); b.getAccessibleContext().setAccessibleName(tooltip); return b;
    }
    public static void styleButton(AbstractButton b) {
        String variant=(String)b.getClientProperty("app.button"); if(variant==null)return;
        String bg=switch(variant){case "primary"->"primary"; case "danger"->"danger"; case "nav"->"nav"; default->"surface";};
        String fg=switch(variant){case "primary"->"onPrimary";case "danger"->"onDanger";case "nav"->"navText";default->"text";};
        b.setBackground(AppTheme.color(bg)); b.setForeground(AppTheme.color(fg));
        b.putClientProperty("JButton.buttonType", "ghost".equals(variant)||"nav".equals(variant)?"toolBarButton":null);
        b.putClientProperty("FlatLaf.style", "arc: 8; focusWidth: 2; innerFocusWidth: 0");
        String icon=(String)b.getClientProperty("app.icon"); if(icon!=null)b.setIcon(Icons.get(icon,18,fg));
    }
    public static void input(JTextField field,String placeholder,String icon) {
        field.setFont(AppTheme.font(14)); field.putClientProperty("JTextField.placeholderText",placeholder);
        field.putClientProperty("FlatLaf.style","arc: 8; focusWidth: 2");
        if(icon!=null)field.putClientProperty("JTextField.leadingIcon",Icons.get(icon,16,"muted"));
        field.setPreferredSize(new Dimension(180,32)); field.setMinimumSize(new Dimension(40,32));
    }
    public static JScrollPane scroll(Component c) {
        JScrollPane s=new JScrollPane(c);s.setBorder(null);s.getVerticalScrollBar().setUnitIncrement(20);
        s.setMinimumSize(new Dimension(0,0));return s;
    }
    public static JPanel empty(String icon,String title,String detail,JButton...actions) {
        JPanel outer=panel(new GridBagLayout()),box=panel(new GridLayout(0,1,0,12));
        JLabel symbol=label("",24,"primary");symbol.setIcon(Icons.get(icon,24,"primary"));symbol.setHorizontalAlignment(0);box.add(symbol);
        for(JLabel l:List.of(label(title,18,"text"),label(detail,12,"muted"))){l.setHorizontalAlignment(0);box.add(l);}
        if(actions.length>0){JPanel buttons=panel(new FlowLayout(FlowLayout.CENTER,8,0));for(JButton b:actions)buttons.add(b);box.add(buttons);}
        outer.add(box);return outer;
    }
    public static JPanel card(LayoutManager layout,String token,int padding){JPanel p=new JPanel(layout){@Override protected void paintComponent(Graphics g){Graphics2D c=(Graphics2D)g.create();c.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);c.setColor(AppTheme.color(token));c.fillRoundRect(0,0,getWidth()-1,getHeight()-1,12,12);c.setColor(AppTheme.color("border"));c.drawRoundRect(0,0,getWidth()-1,getHeight()-1,12,12);c.dispose();}};p.setOpaque(false);p.setBorder(new EmptyBorder(padding,padding,padding,padding));return p;}
    public static JLabel badge(long count) {
        JLabel l=label(count>99?"99+":Long.toString(count),11,"onPrimary");l.setOpaque(true);l.setBackground(AppTheme.color("primary"));
        l.setBorder(new EmptyBorder(2,5,2,5));l.setVisible(count>0);return l;
    }
    public static JLabel chip(String text) {JLabel l=label(text,11,"text");l.setOpaque(true);l.setBackground(AppTheme.color("soft"));l.setBorder(new EmptyBorder(4,6,4,6));return l;}
    public static JLabel dot(boolean online) {JLabel l=label("",12,"muted");l.setIcon(new Dot(online?"success":"muted"));return l;}
    private record Dot(String token) implements Icon {
        public int getIconWidth(){return 12;}public int getIconHeight(){return 12;}
        public void paintIcon(Component c,Graphics g,int x,int y){Graphics2D p=(Graphics2D)g.create();p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);p.setColor(AppTheme.color(token));p.fillOval(x+2,y+2,8,8);p.dispose();}
    }
    public static JLabel avatar(String name,boolean round) {
        String safe=name==null||name.isBlank()?"?":name.strip();String[] parts=safe.split("\\s+");
        String initials=parts[0].substring(0,1)+(parts.length>1?parts[parts.length-1].substring(0,1):"");
        JLabel l=new JLabel(initials.toUpperCase(java.util.Locale.ROOT),SwingConstants.CENTER){
            @Override protected void paintComponent(Graphics g){Graphics2D p=(Graphics2D)g.create();p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill=Color.getHSBColor(Math.floorMod(safe.hashCode(),360)/360f,AppTheme.dark()?.4f:.18f,AppTheme.dark()?.38f:.94f);p.setColor(fill);p.fillRoundRect(0,0,getWidth(),getHeight(),round?getHeight():8,round?getHeight():8);p.dispose();super.paintComponent(g);}
        };l.setFont(AppTheme.font(12));l.setForeground(new Color(0x10282B));if(AppTheme.dark())l.setForeground(Color.WHITE);
        l.setPreferredSize(new Dimension(32,32));return l;
    }
    public static JLabel logo(){JLabel l=label("S/G",12,"onPrimary");l.setHorizontalAlignment(SwingConstants.CENTER);l.setOpaque(true);l.putClientProperty("app.background","primary");l.setBackground(AppTheme.color("primary"));l.setPreferredSize(new Dimension(32,32));return l;}
    public static void refresh(Component c) {
        if(c instanceof JComponent j){Object bg=j.getClientProperty("app.background"),fg=j.getClientProperty("app.foreground");
            if(bg instanceof String s)j.setBackground(AppTheme.color(s));if(fg instanceof String s)j.setForeground(AppTheme.color(s));
            if(j instanceof AbstractButton b)styleButton(b);}
        if(c instanceof Container p)for(Component child:p.getComponents())refresh(child);
    }
    public static DocumentListener changes(Runnable r){return new DocumentListener(){public void insertUpdate(DocumentEvent e){r.run();}public void removeUpdate(DocumentEvent e){r.run();}public void changedUpdate(DocumentEvent e){r.run();}};}
    public static void shortcut(JComponent owner,String key,String name,Runnable r){owner.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key),name);owner.getActionMap().put(name,new AbstractAction(){public void actionPerformed(ActionEvent e){r.run();}});}
    public static void busy(JButton button,boolean busy,String idle){button.setEnabled(!busy);button.setText(busy?"Đang xử lý…":idle);}
    public static JProgressBar skeleton(){JProgressBar b=new JProgressBar();b.setIndeterminate(true);b.setPreferredSize(new Dimension(120,4));return b;}
}
