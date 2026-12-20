package cryptclimber;

import cryptclimber.ui.GamePanel;
import java.awt.Dimension;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("CRYPT CLIMBER — Pixel Art Roguelite (Java)");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.setResizable(true);
            f.setMinimumSize(new Dimension(640, 400));

            GamePanel panel = new GamePanel();
            f.add(panel);
            f.pack();
            f.setLocationRelativeTo(null);
            f.setExtendedState(JFrame.MAXIMIZED_BOTH);
            f.setVisible(true);
            panel.requestFocusInWindow();
        });
    }
}