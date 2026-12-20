package cryptclimber.core;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

public class Assets {

    public BufferedImage heroR1, heroR2, heroL1, heroL2;
    public final BufferedImage iconSwordR, iconSwordL, iconCrossbowR, iconCrossbowL;
    public final BufferedImage slime1, slime2;
    public final BufferedImage skelR1, skelR2, skelL1, skelL2;
    public final BufferedImage bat1, bat2;
    public final BufferedImage mageR1, mageR2, mageL1, mageL2;
    public final BufferedImage bossR1, bossR2, bossL1, bossL2;
    public final BufferedImage chestClosed, chestOpen;
    public final BufferedImage coinSpr, potionSpr, spikeSpr, torch1, torch2;
    public final BufferedImage tileStone, tileWood;

    public Assets() {
        Map<Character, Color> pal = new HashMap<>();
        pal.put('K', new Color(18, 16, 26));
        pal.put('W', new Color(248, 250, 255));
        pal.put('S', new Color(195, 208, 226));
        pal.put('D', new Color(108, 120, 145));
        pal.put('R', new Color(230, 52, 72));
        pal.put('r', new Color(148, 26, 46));
        pal.put('C', new Color(65, 240, 255));
        pal.put('G', new Color(92, 232, 112));
        pal.put('g', new Color(36, 145, 68));
        pal.put('Y', new Color(255, 214, 64));
        pal.put('O', new Color(245, 132, 42));
        pal.put('P', new Color(168, 76, 232));
        pal.put('p', new Color(86, 36, 132));
        pal.put('B', new Color(156, 94, 54));
        pal.put('b', new Color(92, 52, 30));
        pal.put('E', new Color(234, 224, 198));
        pal.put('e', new Color(172, 160, 136));
        pal.put('T', new Color(66, 68, 92));
        pal.put('t', new Color(40, 42, 60));
        pal.put('L', new Color(100, 104, 134));

        heroR1 = makeSprite(new String[]{
            "....RRR.....",
            "...KSSSK....",
            "..KSSSSSK...",
            "..KSKCKCK...",
            "...KDDDK....",
            "..rKSSSK....",
            ".rrKSDDK....",
            ".rrKYYYK....",
            "...KDDDK....",
            "...KK.KK....",
            "..KK...KK...",
            "..KK...KK..."
        }, pal);

        heroR2 = makeSprite(new String[]{
            ".....RRR....",
            "...KSSSK....",
            "..KSSSSSK...",
            "..KSKCKCK...",
            "...KDDDK....",
            ".rrKSSSK....",
            "..rKSDDK....",
            "...KYYYK....",
            "...KDDDK....",
            "....KKK.....",
            "...KK.KK....",
            "...KK.KK...."
        }, pal);
        heroL1 = flipH(heroR1);
        heroL2 = flipH(heroR2);

        iconSwordR = makeSprite(new String[]{
            ".........KK.",
            "........KCK.",
            ".......KCSK.",
            "......KCSK..",
            ".....KCSK...",
            "..K.KCSK....",
            ".KYKCSK.....",
            "..KYYK......",
            "..KBYK......",
            ".KBBK.......",
            "KBBK........",
            ".KK........."
        }, pal);
        iconSwordL = flipH(iconSwordR);

        iconCrossbowR = makeSprite(new String[]{
            "......KK....",
            ".....KSK....",
            "....KSSK....",
            "....KDSK.K..",
            "KKKKBBBSKCK.",
            "KBBBYYYYYCCK",
            "KKKKBBBSKCK.",
            "....KDSK.K..",
            "....KSSK....",
            ".....KSK....",
            "......KK....",
            "............"
        }, pal);
        iconCrossbowL = flipH(iconCrossbowR);

        slime1 = makeSprite(new String[]{
            "............",
            "............",
            "............",
            "....KKKK....",
            "..KKGGGGKK..",
            ".KGGWGGGGGK.",
            ".KGGGGGGGGK.",
            "KGGKGGGKGGGK",
            "KGGGGGGGGGGK",
            "KggggggggggK",
            ".KggggggggK.",
            "..KKKKKKKK.."
        }, pal);

        slime2 = makeSprite(new String[]{
            "............",
            "............",
            "............",
            "............",
            "...KKKKKK...",
            ".KKGWGgGGKK.",
            "KGGGGGGGGGGK",
            "KGGKGGGKGGGK",
            "KggggggggggK",
            "KggggggggggK",
            "KKKKKKKKKKKK",
            "............"
        }, pal);

        skelR1 = makeSprite(new String[]{
            "....KKKK....",
            "...KEEEEK...",
            "..KEEEEEKK..",
            "..KEKKEKEK..",
            "...KEeeEK...",
            "....KKEK....",
            "..KKEEEEKK..",
            ".K.KEKKEK.K.",
            "...KKEEK....",
            "...KK..KK...",
            "..KK....KK..",
            "..KK....KK.."
        }, pal);

        skelR2 = makeSprite(new String[]{
            "....KKKK....",
            "...KEEEEK...",
            "..KEEEEEKK..",
            "..KEKKEKEK..",
            "...KEeeEK...",
            "....KKEK....",
            ".KKKEEEEKK..",
            "...KEKKEK.K.",
            "...KKEEK....",
            "....KKKK....",
            "...KK..KK...",
            "...KK..KK..."
        }, pal);
        skelL1 = flipH(skelR1);
        skelL2 = flipH(skelR2);

        bat1 = makeSprite(new String[]{
            "............",
            "K..........K",
            "KK........KK",
            "KPK.K..K.KPK",
            "KPPKPPPPKPPK",
            ".KPPPRRPPPK.",
            "..KPPPPPPK..",
            "...KppppK...",
            "....KKKK....",
            "............",
            "............",
            "............"
        }, pal);

        bat2 = makeSprite(new String[]{
            "............",
            "............",
            "....K..K....",
            "...KPPPPK...",
            "..KPPPRRPK..",
            ".KPPPPPPPPK.",
            "KppKppppKppK",
            "KpK.KKKK.KpK",
            "KK........KK",
            "............",
            "............",
            "............"
        }, pal);

        mageR1 = makeSprite(new String[]{
            "....KKKK....",
            "...KPPPPK...",
            "..KPPPPPPK..",
            "..KPpKKpPK..",
            "..KpKCCKpK..",
            "...KppKKK...",
            "..KPPPPPPKK.",
            ".KPpPPPPKBK.",
            ".K.KPPPPKCK.",
            "...KPPPPKBK.",
            "..KKppppKBK.",
            "..KKKKKKKK.."
        }, pal);

        mageR2 = makeSprite(new String[]{
            "....KKKK....",
            "...KPPPPK...",
            "..KPPPPPPK..",
            "..KPpKKpPK..",
            "..KpKCCKpK..",
            "...KppKKK...",
            "..KPPPPPKYK.",
            ".KPpPPPPKBK.",
            ".K.KPPPPKWK.",
            "...KPPPPKBK.",
            ".KKppppKKBK.",
            ".KKKKKKKKK.."
        }, pal);
        mageL1 = flipH(mageR1);
        mageL2 = flipH(mageR2);

        bossR1 = makeSprite(new String[]{
            "..YY........YY..",
            "..KYK.YYYY.KYK..",
            "...KKKYYYYKKK...",
            "...KppppppppK...",
            "..KppRppppRppK..",
            "..KppppppppppK..",
            "..KppWWKKWWppK..",
            ".rKppppppppppKr.",
            "rrKppYYYYYYppKrr",
            "r.KppppppppppK.r",
            "r.KppOppppOppK.r",
            "..KppppppppppK..",
            "..KKppKKKKppKK..",
            "..KppK....KppK..",
            ".KKppK....KppKK.",
            ".KKKK......KKKK."
        }, pal);

        bossR2 = makeSprite(new String[]{
            ".YY..........YY.",
            "..KYK.YYYY.KYK..",
            "...KKKYYYYKKK...",
            "...KppppppppK...",
            "..KppOppppOppK..",
            "..KppppppppppK..",
            "..KppWWKKWWppK..",
            "rrKppppppppppKrr",
            "r.KppYYYYYYppK.r",
            "..KppppppppppK..",
            "..KppRppppRppK..",
            "..KppppppppppK..",
            "...KKppKKppKK...",
            "...KppK..KppK...",
            "..KKppK..KppKK..",
            "..KKKK....KKKK.."
        }, pal);
        bossL1 = flipH(bossR1);
        bossL2 = flipH(bossR2);

        chestClosed = makeSprite(new String[]{
            ".KKKKKKKKKK.",
            "KYYYYYYYYYYK",
            "KYBBBBBBBBYK",
            "KYYYYYYYYYYK",
            "KbbbbYYbbbbK",
            "KbbbbYYbbbbK",
            "KbbbbbbbbbbK",
            "KYYYYYYYYYYK",
            ".KKKKKKKKKK.",
            "............"
        }, pal);

        chestOpen = makeSprite(new String[]{
            ".KKKKKKKKKK.",
            "KbbbbbbbbbbK",
            "KYYYYYYYYYYK",
            "KYOOYYYYOOYK",
            "KbbbbYYbbbbK",
            "KbbbbYYbbbbK",
            "KbbbbbbbbbbK",
            "KYYYYYYYYYYK",
            ".KKKKKKKKKK.",
            "............"
        }, pal);

        coinSpr = makeSprite(new String[]{
            "..KKKK..",
            ".KYYYYK.",
            "KYWYYOYK",
            "KYWYYOYK",
            "KYYYYOYK",
            "KYYOOYYK",
            ".KYYYYK.",
            "..KKKK.."
        }, pal);

        potionSpr = makeSprite(new String[]{
            "..KKKK..",
            "..KBBK..",
            "..KSSK..",
            ".KSSSSK.",
            "KSRWWRRK",
            "KRRRRRRK",
            "KRrRRrRK",
            ".KrrrrK.",
            "..KKKK.."
        }, pal);

        spikeSpr = makeSprite(new String[]{
            "..K.....K.....K.",
            ".KSK...KSK...KSK",
            ".KWK...KWK...KWK",
            "KWSK..KWSK..KWSK",
            "KSDK..KSDK..KSDK",
            "KDDK..KDDK..KDDK",
            "KDDKK.KDDKK.KDDK",
            "KKKKKKKKKKKKKKKK"
        }, pal);

        torch1 = makeSprite(new String[]{
            "...Y....",
            "..OYO...",
            ".OYYYO..",
            "..RRO...",
            "..KbbK..",
            "..KBBK..",
            "..KbbK..",
            "...KK..."
        }, pal);

        torch2 = makeSprite(new String[]{
            "....Y...",
            "..OYO...",
            "..OYYO..",
            ".ORRO...",
            "..KbbK..",
            "..KBBK..",
            "..KbbK..",
            "...KK..."
        }, pal);

        tileStone = makeSprite(new String[]{
            "LLLLLLLLLLLLLLLL",
            "LTTTTTTtLTTTTTTt",
            "LTTTTTTtLTTTTTTt",
            "LTTTTTTtLTTTTTTt",
            "LTTTTTTtLTTTTTTt",
            "LtttttttLttttttt",
            "KKKKKKKKKKKKKKKK",
            "TTTTtLLLLLLLLtTT",
            "TTTTtLTTTTTTTtTT",
            "TTTTtLTTTTTTTtTT",
            "TTTTtLTTTTTTTtTT",
            "ttttKLtttttttKtt",
            "KKKKKKKKKKKKKKKK",
            "LTTTTTTTTtLTTTTt",
            "LTTTTTTTTtLTTTTt",
            "tttttttttttttttt"
        }, pal);

        tileWood = makeSprite(new String[]{
            "KKKKKKKKKKKKKKKK",
            "YBBBBBBBBBBBBBBY",
            "BBBBBBBBBBBBBBBB",
            "bbbbbbbbbbbbbbbb",
            "KKKKKKKKKKKKKKKK",
            "..KbbK....KbbK..",
            "..KbbK....KbbK..",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................"
        }, pal);
    }

    public void setHeroSprites(BufferedImage r1, BufferedImage r2) {
        if (r1 == null || r2 == null) return;
        this.heroR1 = r1;
        this.heroR2 = r2;
        this.heroL1 = flipH(r1);
        this.heroL2 = flipH(r2);
    }

    public static BufferedImage makeSprite(String[] grid, Map<Character, Color> pal) {
        int h = grid.length;
        int w = grid[0].length();
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                char c = grid[y].charAt(x);
                if (c != '.' && pal.containsKey(c)) {
                    img.setRGB(x, y, pal.get(c).getRGB());
                }
            }
        }
        return img;
    }

    public static BufferedImage flipH(BufferedImage src) {
        BufferedImage dst = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.drawImage(src, src.getWidth(), 0, -src.getWidth(), src.getHeight(), null);
        g.dispose();
        return dst;
    }
}