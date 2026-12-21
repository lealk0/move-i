import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

// Transparent fixture for offline previews. No provider account required.
class PreviewLogo {
    public static void main(String[] args) throws Exception {
        BufferedImage logo = new BufferedImage(600, 300, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = logo.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(205, 175, 255));
        g.setStroke(new BasicStroke(9));
        g.drawOval(224, 8, 152, 152);
        g.rotate(-0.27, 300, 84);
        g.drawOval(145, 61, 310, 46);
        g.setColor(Color.WHITE);
        g.fillOval(423, 57, 25, 25);
        g.rotate(0.27, 300, 84);
        g.setFont(new Font("SansSerif", Font.BOLD, 146));
        String title = "ORION";
        g.drawString(title, (600 - g.getFontMetrics().stringWidth(title)) / 2, 289);
        g.dispose();
        ImageIO.write(logo, "png", new File(args[0]));
    }
}
