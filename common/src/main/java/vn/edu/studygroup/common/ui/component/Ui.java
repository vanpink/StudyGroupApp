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
        l.setFont(AppTheme.font(size)); l.setForeground(AppTheme.color(token));
        l.setToolTipText(" "+text);l.addPropertyChangeListener("text",e->l.setToolTipText(" "+e.getNewValue()));return l;
    }
    public static JButton button(String text,String icon,String variant) {
        JButton b=new JButton(text){@Override protected void paintComponent(Graphics g){super.paintComponent(g);if(Boolean.TRUE.equals(getClientProperty("app.activeTab"))){g.setColor(AppTheme.color("primary"));g.fillRect(AppTheme.XS,getHeight()-AppTheme.FOCUS_WIDTH,getWidth()-AppTheme.S,AppTheme.FOCUS_WIDTH);}}}; b.putClientProperty("app.button",variant); b.putClientProperty("app.icon",icon);
        b.setFont(AppTheme.font(AppTheme.CAPTION)); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setMinimumSize(new Dimension(AppTheme.CONTROL_HEIGHT,AppTheme.CONTROL_HEIGHT)); b.setPreferredSize(new Dimension(Math.max(AppTheme.CONTROL_HEIGHT,b.getPreferredSize().width+AppTheme.M),AppTheme.CONTROL_HEIGHT));
        b.setMargin(new Insets(AppTheme.XS,AppTheme.S,AppTheme.XS,AppTheme.S)); styleButton(b);
        b.setPreferredSize(null); Dimension natural=b.getUI().getPreferredSize(b);
        b.setPreferredSize(new Dimension(Math.max(AppTheme.CONTROL_HEIGHT,natural.width+AppTheme.S),Math.max(AppTheme.CONTROL_HEIGHT,natural.height))); return b;
    }
    public static JButton iconButton(String icon,String tooltip) {
        JButton b=button("",icon,"ghost"); b.setMargin(new Insets(0,0,0,0)); b.setPreferredSize(new Dimension(AppTheme.CONTROL_HEIGHT,AppTheme.CONTROL_HEIGHT)); b.setToolTipText(tooltip); b.getAccessibleContext().setAccessibleName(tooltip); return b;
    }
    public static void styleButton(AbstractButton b) {
        String variant=(String)b.getClientProperty("app.button"); if(variant==null)return;
        String bg=switch(variant){case "primary"->"primary"; case "danger"->"danger"; case "nav"->"nav"; default->"surface";};
        String fg=switch(variant){case "primary"->"onPrimary";case "danger"->"onDanger";case "nav"->"navText";default->"text";};
        b.setBackground(AppTheme.color(bg)); b.setForeground(AppTheme.color(fg));
        b.putClientProperty("JButton.buttonType", "ghost".equals(variant)||"nav".equals(variant)?"toolBarButton":null);
        java.util.Map<String,Object> style=new java.util.HashMap<>();
        style.put("arc",AppTheme.CONTROL_RADIUS);style.put("focusWidth",AppTheme.FOCUS_WIDTH);style.put("innerFocusWidth",0);
        style.put("focusedBorderColor",AppTheme.color("primary"));style.put("disabledBackground",AppTheme.color("disabledSurface"));style.put("disabledText",AppTheme.color("disabled"));
        style.put("hoverBackground",AppTheme.color("primary".equals(variant)?"primaryHover":"danger".equals(variant)?"dangerHover":"soft"));
        style.put("pressedBackground",AppTheme.color("primary".equals(variant)?"primaryPressed":"danger".equals(variant)?"dangerPressed":"border"));
        if("nav".equals(variant)){style.put("hoverBackground",AppTheme.color("primary"));style.put("pressedBackground",AppTheme.color("primaryPressed"));}
        b.putClientProperty("FlatLaf.style",style);
        String icon=(String)b.getClientProperty("app.icon"); if(icon!=null)b.setIcon(Icons.get(icon,AppTheme.ICON_SIZE,fg));
    }
    public static void input(JTextField field,String placeholder,String icon) {
        field.setFont(AppTheme.font(AppTheme.BODY)); field.putClientProperty("JTextField.placeholderText",placeholder);
        field.putClientProperty("FlatLaf.style",java.util.Map.of("arc",AppTheme.CONTROL_RADIUS,"focusWidth",AppTheme.FOCUS_WIDTH,"focusedBorderColor",AppTheme.color("primary")));
        if(icon!=null)field.putClientProperty("JTextField.leadingIcon",Icons.get(icon,AppTheme.SUBTITLE,"muted"));
        field.setPreferredSize(new Dimension(AppTheme.FIELD_WIDTH,AppTheme.CONTROL_HEIGHT)); field.setMinimumSize(new Dimension(AppTheme.COMPOSER_MIN_HEIGHT,AppTheme.CONTROL_HEIGHT));
    }
    public static JScrollPane scroll(Component c) {
        JScrollPane s=new JScrollPane(c);s.setBorder(null);s.getVerticalScrollBar().setUnitIncrement(AppTheme.LIST_SCROLL_STEP);
        s.setMinimumSize(new Dimension(0,0));return s;
    }
    public static JPanel empty(String icon,String title,String detail,JButton...actions) {
        JPanel outer=panel(new GridBagLayout()),box=panel(new GridLayout(0,1,0,AppTheme.M));
        JLabel symbol=label("",AppTheme.TITLE,"primary");symbol.setIcon(Icons.get(icon,AppTheme.TITLE,"primary"));symbol.setHorizontalAlignment(0);box.add(symbol);
        for(JLabel l:List.of(label(title,AppTheme.TITLE,"text"),label(detail,AppTheme.CAPTION,"muted"))){l.setHorizontalAlignment(0);box.add(l);}
        if(actions.length>0){JPanel buttons=panel(new FlowLayout(FlowLayout.CENTER,AppTheme.S,0));for(JButton b:actions)buttons.add(b);box.add(buttons);}
        outer.add(box);return outer;
    }
    /** A short, actionable empty state without illustration or promotional copy. */
    public static JPanel empty(String detail,JButton...actions){
        JPanel outer=panel(new GridBagLayout()),box=panel(new GridLayout(0,1,0,AppTheme.L));
        JLabel label=label(detail,AppTheme.BODY,"muted");label.setHorizontalAlignment(SwingConstants.CENTER);box.add(label);
        if(actions.length>0){JPanel buttons=panel(new FlowLayout(FlowLayout.CENTER,AppTheme.S,0));for(JButton action:actions)buttons.add(action);box.add(buttons);}
        outer.add(box);return outer;
    }
    /** Enter remains a newline in form text areas; Tab/Shift+Tab traverse controls. */
    public static void textInput(JTextArea area){
        area.setFont(AppTheme.font(AppTheme.BODY));area.setLineWrap(true);area.setWrapStyleWord(true);
        area.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS,java.util.Set.of(KeyStroke.getKeyStroke("TAB")));
        area.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS,java.util.Set.of(KeyStroke.getKeyStroke("shift TAB")));
        area.setBorder(new AbstractBorder(){
            @Override public Insets getBorderInsets(Component c){return new Insets(AppTheme.S,AppTheme.S,AppTheme.S,AppTheme.S);}
            @Override public Insets getBorderInsets(Component c,Insets i){i.set(AppTheme.S,AppTheme.S,AppTheme.S,AppTheme.S);return i;}
            @Override public void paintBorder(Component c,Graphics g,int x,int y,int w,int h){
                Graphics2D copy=(Graphics2D)g.create();copy.setColor(AppTheme.color(c.isFocusOwner()?"primary":"border"));
                copy.setStroke(new BasicStroke(c.isFocusOwner()?AppTheme.FOCUS_WIDTH:AppTheme.HAIRLINE));
                copy.drawRoundRect(x+1,y+1,w-3,h-3,AppTheme.CONTROL_RADIUS,AppTheme.CONTROL_RADIUS);copy.dispose();
            }
        });
        if(!Boolean.TRUE.equals(area.getClientProperty("app.focusRepaint"))){
            area.putClientProperty("app.focusRepaint",true);
            area.addFocusListener(new FocusAdapter(){public void focusGained(FocusEvent e){area.repaint();}public void focusLost(FocusEvent e){area.repaint();}});
        }
    }
    public static JPanel card(LayoutManager layout,String token,int padding){JPanel p=new JPanel(layout){@Override protected void paintComponent(Graphics g){Graphics2D c=(Graphics2D)g.create();c.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);c.setColor(AppTheme.color(token));c.fillRoundRect(0,0,getWidth()-1,getHeight()-1,AppTheme.CARD_RADIUS,AppTheme.CARD_RADIUS);c.setColor(AppTheme.color("border"));c.drawRoundRect(0,0,getWidth()-1,getHeight()-1,AppTheme.CARD_RADIUS,AppTheme.CARD_RADIUS);c.dispose();}};p.setOpaque(false);p.setBorder(new EmptyBorder(padding,padding,padding,padding));return p;}
    public static JLabel badge(long count) {
        JLabel l=label(count>99?"99+":Long.toString(count),AppTheme.CAPTION,"onPrimary");l.setOpaque(true);l.setBackground(AppTheme.color("primary"));
        l.setBorder(new EmptyBorder(AppTheme.FOCUS_WIDTH,AppTheme.S,AppTheme.FOCUS_WIDTH,AppTheme.S));l.setVisible(count>0);return l;
    }
    public static JLabel chip(String text) {JLabel l=label(text,AppTheme.CAPTION,"text");l.setOpaque(true);l.setBackground(AppTheme.color("soft"));l.setBorder(new EmptyBorder(AppTheme.XS,AppTheme.S,AppTheme.XS,AppTheme.S));return l;}
    public static JLabel dot(boolean online) {JLabel l=label("",AppTheme.CAPTION,"muted");l.setIcon(new Dot(online?"success":"muted"));return l;}
    private record Dot(String token) implements Icon {
        public int getIconWidth(){return AppTheme.M;}public int getIconHeight(){return AppTheme.M;}
        public void paintIcon(Component c,Graphics g,int x,int y){Graphics2D p=(Graphics2D)g.create();p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);p.setColor(AppTheme.color(token));p.fillOval(x+AppTheme.FOCUS_WIDTH,y+AppTheme.FOCUS_WIDTH,AppTheme.S,AppTheme.S);p.dispose();}
    }
    public static JLabel avatar(String name,boolean round) {
        String safe=name==null||name.isBlank()?"?":name.strip();String[] parts=safe.split("\\s+");
        String initials=parts[0].substring(0,1)+(parts.length>1?parts[parts.length-1].substring(0,1):"");
        JLabel l=new JLabel(initials.toUpperCase(java.util.Locale.ROOT),SwingConstants.CENTER){
            @Override protected void paintComponent(Graphics g){Graphics2D p=(Graphics2D)g.create();p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill=AppTheme.color("soft");p.setColor(fill);p.fillRoundRect(0,0,getWidth(),getHeight(),round?getHeight():AppTheme.CONTROL_RADIUS,round?getHeight():AppTheme.CONTROL_RADIUS);p.dispose();super.paintComponent(g);}
        };l.setFont(AppTheme.font(AppTheme.CAPTION));l.setForeground(AppTheme.color("onSurface"));
        l.setPreferredSize(new Dimension(AppTheme.CONTROL_HEIGHT,AppTheme.CONTROL_HEIGHT));return l;
    }
    public static JLabel logo(){JLabel l=label("S/G",AppTheme.CAPTION,"onPrimary");l.setHorizontalAlignment(SwingConstants.CENTER);l.setOpaque(true);l.putClientProperty("app.background","primary");l.setBackground(AppTheme.color("primary"));l.setPreferredSize(new Dimension(AppTheme.CONTROL_HEIGHT,AppTheme.CONTROL_HEIGHT));return l;}
    public static void refresh(Component c) {
        if(c instanceof JComponent j){Object bg=j.getClientProperty("app.background"),fg=j.getClientProperty("app.foreground");
            if(bg instanceof String s)j.setBackground(AppTheme.color(s));if(fg instanceof String s)j.setForeground(AppTheme.color(s));
            if(j instanceof AbstractButton b)styleButton(b);}
        if(c instanceof Container p)for(Component child:p.getComponents())refresh(child);
    }
    public static DocumentListener changes(Runnable r){return new DocumentListener(){public void insertUpdate(DocumentEvent e){r.run();}public void removeUpdate(DocumentEvent e){r.run();}public void changedUpdate(DocumentEvent e){r.run();}};}
    public static void shortcut(JComponent owner,String key,String name,Runnable r){owner.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key),name);owner.getActionMap().put(name,new AbstractAction(){public void actionPerformed(ActionEvent e){r.run();}});}
    public static void busy(JButton button,boolean busy,String idle){button.setEnabled(!busy);button.setText(busy?"Đang xử lý…":idle);}
    public static JProgressBar skeleton(){JProgressBar b=new JProgressBar();b.setIndeterminate(true);b.setPreferredSize(new Dimension(AppTheme.MESSAGE_MIN_WIDTH,AppTheme.XS));return b;}
}
