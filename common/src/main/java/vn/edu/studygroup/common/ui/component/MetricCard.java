package vn.edu.studygroup.common.ui.component;

import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import java.awt.*;
import java.util.List;

/** Metric and optional bounded Java2D sparkline. */
public final class MetricCard extends JPanel {
    private final JLabel value=Ui.label("—",24,"text");
    private List<Integer> samples=List.of();
    public MetricCard(String title){super(new BorderLayout(0,8));putClientProperty("app.background","surface");setBackground(AppTheme.color("surface"));setOpaque(false);setBorder(BorderFactory.createEmptyBorder(16,16,16,16));add(Ui.label(title,12,"muted"),BorderLayout.NORTH);add(value);setPreferredSize(new Dimension(150,100));}
    public void value(String text,List<Integer> points){value.setText(text);samples=List.copyOf(points);repaint();}
    @Override protected void paintComponent(Graphics g){super.paintComponent(g);Graphics2D background=(Graphics2D)g.create();background.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);background.setColor(AppTheme.color("surface"));background.fillRoundRect(0,0,getWidth()-1,getHeight()-1,12,12);background.setColor(AppTheme.color("border"));background.drawRoundRect(0,0,getWidth()-1,getHeight()-1,12,12);background.dispose();if(samples.size()<2)return;Graphics2D p=(Graphics2D)g.create();p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);p.setColor(AppTheme.color("primary"));p.setStroke(new BasicStroke(2));int max=Math.max(1,samples.stream().mapToInt(Integer::intValue).max().orElse(1)),width=Math.min(80,getWidth()/3),x=getWidth()-width-12,y=getHeight()-16;for(int i=1;i<samples.size();i++)p.drawLine(x+(i-1)*width/(samples.size()-1),y-samples.get(i-1)*30/max,x+i*width/(samples.size()-1),y-samples.get(i)*30/max);p.dispose();}
}
