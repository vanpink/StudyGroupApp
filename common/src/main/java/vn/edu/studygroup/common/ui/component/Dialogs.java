package vn.edu.studygroup.common.ui.component;

import vn.edu.studygroup.common.ui.theme.AppTheme;
import javax.swing.*;
import java.awt.*;
import java.util.function.BooleanSupplier;

/** Consistent modal shell with explicit primary action, Enter and Escape. */
public final class Dialogs {
    private Dialogs() { }
    public static boolean show(Component owner,String title,JComponent content,String action,boolean danger,BooleanSupplier valid) {
        JDialog dialog=new JDialog(SwingUtilities.getWindowAncestor(owner),title,Dialog.ModalityType.APPLICATION_MODAL);
        boolean[] accepted={false}; JButton cancel=Ui.button("Hủy",null,"secondary"),ok=Ui.button(action,null,danger?"danger":"primary");
        JPanel root=content(title,content,cancel,ok);dialog.setContentPane(PageDeck.windowContent(root));
        cancel.addActionListener(e->dialog.dispose());ok.addActionListener(e->{if(valid.getAsBoolean()){accepted[0]=true;dialog.dispose();}});
        dialog.getRootPane().setDefaultButton(ok);Ui.shortcut(root,"ESCAPE","cancel",dialog::dispose);
        dialog.setFocusTraversalPolicy(new LayoutFocusTraversalPolicy());
        dialog.pack();dialog.setResizable(false);dialog.setLocationRelativeTo(owner);
        SwingUtilities.invokeLater(()->{Component first=firstInput(content);(first==null?cancel:first).requestFocusInWindow();});
        dialog.setVisible(true);return accepted[0];
    }
    private static Component firstInput(Container root){
        for(Component child:root.getComponents()){
            if(child.isEnabled()&&child.isFocusable()&&(child instanceof javax.swing.text.JTextComponent||child instanceof JComboBox<?>||child instanceof JSpinner))return child;
            if(child instanceof Container nested){Component found=firstInput(nested);if(found!=null)return found;}
        }
        return root instanceof JComboBox<?>||root instanceof javax.swing.text.JTextComponent?root:null;
    }
    /** Also used by the visual harness, so screenshots render production dialog content. */
    public static JPanel content(String title,JComponent body,JButton cancel,JButton ok){
        JPanel root=Ui.surface(new BorderLayout(0,AppTheme.XL),"surface",AppTheme.XL);root.add(Ui.label(title,AppTheme.TITLE,"text"),BorderLayout.NORTH);
        root.add(body,BorderLayout.CENTER);JPanel buttons=Ui.panel(new FlowLayout(FlowLayout.RIGHT,AppTheme.S,0));buttons.add(cancel);buttons.add(ok);root.add(buttons,BorderLayout.SOUTH);return root;
    }
    public static boolean confirm(Component owner,String title,String consequence,String action){return show(owner,title,Ui.label(consequence,AppTheme.CAPTION,"text"),action,true,()->true);}
}
