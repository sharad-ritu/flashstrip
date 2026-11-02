import io.github.sharadritu.flashstrip.StickerDesign;
import io.github.sharadritu.flashstrip.StickerPack;
import io.github.sharadritu.flashstrip.StickerPixels;
import io.github.sharadritu.flashstrip.StickerPixelsKt;
import java.awt.image.BufferedImage;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.io.File;
import javax.imageio.ImageIO;

/** Host-only asset check. Calls the compiled production cutout algorithm without Android. */
class CheckStickerAssets {
    public static void main(String[] args) throws Exception {
        int checked = 0;
        BufferedImage board = new BufferedImage(1840, StickerPack.values().length * 170, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = board.createGraphics();
        graphics.setColor(new Color(0xF6E7EB));
        graphics.fillRect(0, 0, board.getWidth(), board.getHeight());
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setFont(new Font("SansSerif", Font.BOLD, 18));
        for (StickerPack pack : StickerPack.values()) {
            graphics.setColor(new Color(0xAA3454));
            graphics.drawString(pack.getLabel(), 16, pack.ordinal() * 170 + 92);
            File file = new File(args[0], pack.getAsset());
            BufferedImage atlas = ImageIO.read(file);
            if (atlas == null || !atlas.getColorModel().hasAlpha()) {
                throw new IllegalStateException("Missing transparent sticker atlas: " + file);
            }
            int cellWidth = atlas.getWidth() / 4;
            int cellHeight = atlas.getHeight() / 3;
            for (StickerDesign design : StickerDesign.values()) {
                if (design.getPack() != pack) continue;
                int cell = design.getCell();
                int[] pixels = atlas.getRGB((cell % 4) * cellWidth, (cell / 4) * cellHeight,
                    cellWidth, cellHeight, null, 0, cellWidth);
                StickerPixels cutout = StickerPixelsKt.stickerCutout(pixels, cellWidth, cellHeight);
                int opaque = 0;
                int transparent = 0;
                for (int pixel : cutout.getPixels()) {
                    if ((pixel >>> 24) > 128) opaque++;
                    if ((pixel >>> 24) == 0) transparent++;
                }
                if (cutout.getWidth() <= cellWidth * .18 || cutout.getHeight() <= cellHeight * .18
                    || cutout.getWidth() >= cellWidth * .92 || cutout.getHeight() >= cellHeight * .92
                    || opaque <= 1000 || transparent == 0) {
                    throw new IllegalStateException("Invalid isolated artwork: " + design + " "
                        + cutout.getWidth() + "x" + cutout.getHeight() + ", opaque=" + opaque);
                }
                checked++;
                BufferedImage icon = new BufferedImage(cutout.getWidth(), cutout.getHeight(), BufferedImage.TYPE_INT_ARGB);
                icon.setRGB(0, 0, icon.getWidth(), icon.getHeight(), cutout.getPixels(), 0, icon.getWidth());
                float scale = Math.min(120f / icon.getWidth(), 130f / icon.getHeight());
                int width = Math.round(icon.getWidth() * scale);
                int height = Math.round(icon.getHeight() * scale);
                graphics.drawImage(icon, 160 + cell * 140 + (140 - width) / 2,
                    pack.ordinal() * 170 + (170 - height) / 2, width, height, null);
            }
        }
        if (checked != StickerDesign.values().length) throw new IllegalStateException("Incomplete sticker check: " + checked);
        graphics.dispose();
        if (args.length > 1) {
            File output = new File(args[1]);
            output.getParentFile().mkdirs();
            ImageIO.write(board, "png", output);
            System.out.println("Sticker preview: " + output.getAbsolutePath());
        }
        System.out.println("Sticker assets: " + checked + " transparent, nonempty cutouts passed the production extractor");
    }
}
