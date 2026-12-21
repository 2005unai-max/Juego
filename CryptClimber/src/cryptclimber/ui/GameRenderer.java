package cryptclimber.ui;

import static cryptclimber.config.GameConfig.*;
import cryptclimber.config.KeybindManager;
import cryptclimber.config.KeybindManager.Action;
import cryptclimber.model.Effects.*;
import cryptclimber.model.Enemy;
import cryptclimber.model.Player;
import cryptclimber.model.Projectiles.*;
import cryptclimber.model.Relic;
import cryptclimber.model.WorldItems.*;
import cryptclimber.systems.HeroClassSystem;
import cryptclimber.systems.HeroClassSystem.HeroClass;
import cryptclimber.systems.UltimateAbilitySystem;
import cryptclimber.systems.WeaponSystem;
import cryptclimber.systems.WeaponSystem.WeaponKind;
import java.awt.*;
import java.awt.image.BufferedImage;

public class GameRenderer {

    private static final Font FONT_PLAIN_9  = new Font("Monospaced", Font.PLAIN, 9);
    private static final Font FONT_PLAIN_10 = new Font("Monospaced", Font.PLAIN, 10);
    private static final Font FONT_PLAIN_11 = new Font("Monospaced", Font.PLAIN, 11);
    private static final Font FONT_PLAIN_12 = new Font("Monospaced", Font.PLAIN, 12);
    private static final Font FONT_PLAIN_13 = new Font("Monospaced", Font.PLAIN, 13);
    private static final Font FONT_PLAIN_15 = new Font("Monospaced", Font.PLAIN, 15);

    private static final Font FONT_BOLD_9  = new Font("Monospaced", Font.BOLD, 9);
    private static final Font FONT_BOLD_10 = new Font("Monospaced", Font.BOLD, 10);
    private static final Font FONT_BOLD_11 = new Font("Monospaced", Font.BOLD, 11);
    private static final Font FONT_BOLD_12 = new Font("Monospaced", Font.BOLD, 12);
    private static final Font FONT_BOLD_13 = new Font("Monospaced", Font.BOLD, 13);
    private static final Font FONT_BOLD_14 = new Font("Monospaced", Font.BOLD, 14);
    private static final Font FONT_BOLD_15 = new Font("Monospaced", Font.BOLD, 15);
    private static final Font FONT_BOLD_16 = new Font("Monospaced", Font.BOLD, 16);
    private static final Font FONT_BOLD_17 = new Font("Monospaced", Font.BOLD, 17);
    private static final Font FONT_BOLD_18 = new Font("Monospaced", Font.BOLD, 18);
    private static final Font FONT_BOLD_19 = new Font("Monospaced", Font.BOLD, 19);
    private static final Font FONT_BOLD_28 = new Font("Monospaced", Font.BOLD, 28);
    private static final Font FONT_BOLD_32 = new Font("Monospaced", Font.BOLD, 32);
    private static final Font FONT_BOLD_44 = new Font("Monospaced", Font.BOLD, 44);
    private static final Font FONT_BOLD_46 = new Font("Monospaced", Font.BOLD, 46);
    private static final Font FONT_BOLD_54 = new Font("Monospaced", Font.BOLD, 54);

    private static final BasicStroke STROKE_1   = new BasicStroke(1f);
    private static final BasicStroke STROKE_1_5 = new BasicStroke(1.5f);
    private static final BasicStroke STROKE_1_8 = new BasicStroke(1.8f);
    private static final BasicStroke STROKE_2   = new BasicStroke(2f);
    private static final BasicStroke STROKE_2_5 = new BasicStroke(2.5f);
    private static final BasicStroke STROKE_2_6 = new BasicStroke(2.6f);
    private static final BasicStroke STROKE_3   = new BasicStroke(3f);
    private static final BasicStroke STROKE_3_5 = new BasicStroke(3.5f);
    private static final BasicStroke STROKE_4_5 = new BasicStroke(4.5f);
    private static final BasicStroke STROKE_ROUND_3   = new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BasicStroke STROKE_ROUND_6   = new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BasicStroke STROKE_ROUND_7_5 = new BasicStroke(7.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    public void render(Graphics2D g, GamePanel gp) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        if (gp.state == State.MENU) {
            drawMenu(g, gp);
            if (gp.gameModes.isSelectorOpen()) {
                gp.gameModes.renderOverlay(g, gp.animTime);
            }
            drawGlobalOverlays(g, gp);
            return;
        }
        if (gp.state == State.CHARACTER) {
            drawCharacterScreen(g, gp);
            drawGlobalOverlays(g, gp);
            return;
        }

        boolean uiOverlayOpen = gp.settingsOverlay.isOpen() || gp.buildViewer.isOpen()
            || gp.runHistory.isOpen() || gp.appearanceEditor.isOpen() || gp.specialRooms.isOpen();
        int biome = safeBiome(gp.gameModes.getEffectiveFloorNumber(gp.floor), BIOME_BG.length);
        int sx = 0, sy = 0;
        if (gp.shakeTimer > 0 && gp.state == State.PLAYING && !uiOverlayOpen) {
            sx = (int) ((gp.rand.nextDouble() - 0.5) * 2 * gp.shakePower);
            sy = (int) ((gp.rand.nextDouble() - 0.5) * 2 * gp.shakePower);
        }

        g.translate(sx, sy);
        try {
            drawWorld(g, gp, biome);
        } finally {
            g.translate(-sx, -sy);
        }

        drawHUD(g, gp);

        if (gp.state == State.PAUSED) drawPauseOverlay(g, gp);
        else if (gp.specialRooms.isOpen()) gp.specialRooms.renderOverlay(g, gp.player.runGold, gp.player, gp.animTime);
        else if (gp.state == State.SHRINE) drawShrine(g, gp);
        else if (gp.state == State.GAME_OVER) drawGameOver(g, gp);

        drawGlobalOverlays(g, gp);
    }

    private void drawGlobalOverlays(Graphics2D g, GamePanel gp) {
        if (gp.appearanceEditor.isOpen()) {
            gp.appearanceEditor.render(g, gp.animTime);
        } else if (gp.settingsOverlay.isOpen()) {
            gp.settingsOverlay.render(g, gp.animTime);
        } else if (gp.buildViewer.isOpen()) {
            gp.refreshBuildExtras();
            gp.buildViewer.render(
                g, gp.player, gp.save.selectedWeapon, gp.floor,
                gp.gameModes.getShortModeLabel(), gp.gameModes.getActiveSeedCode(),
                gp.buildExtras, gp.animTime, gp.settings
            );
        } else if (gp.runHistory.isOpen()) {
            gp.runHistory.render(g, gp.animTime, gp.settings);
        }

        if (gp.settings.isShowFpsCounter()) {
            int fw = 76, fh = 20;
            int fx = WIDTH - fw - 12, fy = HEIGHT - fh - 8;
            Color fpsBorder = gp.settings.applyColorblindFilter(
                gp.currentFps >= 50 ? new Color(90, 255, 160) : new Color(255, 195, 75)
            );
            g.setColor(new Color(14, 12, 24, 210));
            g.fillRoundRect(fx, fy, fw, fh, 6, 6);
            g.setColor(fpsBorder);
            g.drawRoundRect(fx, fy, fw, fh, 6, 6);
            g.setFont(FONT_BOLD_11);
            g.setColor(Color.WHITE);
            String txt = gp.currentFps + " FPS";
            FontMetrics fm = g.getFontMetrics();
            g.drawString(txt, fx + (fw - fm.stringWidth(txt)) / 2, fy + 14);
        }
    }

    private void drawWorld(Graphics2D g, GamePanel gp, int biome) {
        Player p = gp.player;
        WeaponKind wk = gp.weaponSystem.getSelected();
        int bgIdx = clampIndex(biome, BIOME_BG.length);
        int pillarIdx = clampIndex(biome, BIOME_PILLAR.length);
        int dustIdx = clampIndex(biome, BIOME_DUST.length);
        int tintIdx = clampIndex(biome, BIOME_TINT.length);

        g.setColor(BIOME_BG[bgIdx]);
        g.fillRect(-20, -20, WIDTH + 40, HEIGHT + 40);

        g.setColor(BIOME_PILLAR[pillarIdx]);
        for (int x = 90; x < WIDTH; x += 210) g.fillRect(x, TILE, 54, HEIGHT - TILE * 2);

        g.setColor(BIOME_DUST[dustIdx]);
        for (AmbientParticle ap : gp.ambient) {
            g.fillRect((int) ap.x, (int) ap.y, ap.size, ap.size);
        }

        BufferedImage tSpr = ((int) (gp.animTime * 8) % 2 == 0) ? gp.assets.torch1 : gp.assets.torch2;
        Color torchGlow = (bgIdx == 2) ? new Color(90, 210, 255, 28) : new Color(255, 160, 50, 28);
        for (Point tp : gp.level.torches) {
            g.setColor(torchGlow);
            g.fillOval(tp.x - 43, tp.y - 43, 110, 110);
            if (tSpr != null) g.drawImage(tSpr, tp.x, tp.y, 24, 24, null);
        }

        int maxRows = Math.min(ROWS, gp.level.map.length);
        for (int r = 0; r < maxRows; r++) {
            int[] row = gp.level.map[r];
            int maxCols = Math.min(COLS, row.length);
            for (int c = 0; c < maxCols; c++) {
                if (row[c] == 1) {
                    g.drawImage(gp.assets.tileStone, c * TILE, r * TILE, TILE, TILE, null);
                    g.setColor(BIOME_TINT[tintIdx]);
                    g.fillRect(c * TILE, r * TILE, TILE, TILE);
                } else if (row[c] == 2) {
                    g.drawImage(gp.assets.tileWood, c * TILE, r * TILE, TILE, TILE, null);
                }
            }
        }

        for (Spike sp : gp.level.spikes) {
            g.drawImage(gp.assets.spikeSpr, sp.x, sp.y, sp.w, sp.h, null);
        }

        // Plataformas móviles/frágiles, muelles, pinchos retráctiles y urnas/barriles
        gp.dynamicWorld.render(g, gp.animTime);

        drawPortal(g, gp);

        for (Chest ch : gp.chests) {
            g.drawImage(ch.opened ? gp.assets.chestOpen : gp.assets.chestClosed, (int) ch.x, (int) ch.y, 36, 30, null);
        }
        for (Coin c : gp.coins) {
            g.drawImage(gp.assets.coinSpr, (int) c.x - 8, (int) c.y - 8, 16, 16, null);
        }
        for (Potion pot : gp.potions) {
            g.drawImage(gp.assets.potionSpr, (int) pot.x - 8, (int) pot.y - 9, 16, 18, null);
        }

        Composite oldComp = g.getComposite();
        try {
            for (Afterimage gh : gp.ghosts) {
                float alpha = Math.max(0f, Math.min(0.6f, (float) (gh.life * 3.0)));
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                BufferedImage sp = gh.facingRight ? gp.assets.heroR1 : gp.assets.heroL1;
                if (sp != null) g.drawImage(sp, (int) gh.x - 6, (int) gh.y - 2, 40, 40, null);
            }
        } finally {
            g.setComposite(oldComp);
        }

        int frame2 = (int) (gp.animTime * 6) % 2;
        Color enemyHpCol = gp.settings.applyColorblindFilter(new Color(230, 52, 72));
        for (Enemy en : gp.enemies) {
            BufferedImage sp;
            if (en.type == 0)      sp = (frame2 == 0) ? gp.assets.slime1 : gp.assets.slime2;
            else if (en.type == 1) sp = en.facingRight ? (frame2 == 0 ? gp.assets.skelR1 : gp.assets.skelR2) : (frame2 == 0 ? gp.assets.skelL1 : gp.assets.skelL2);
            else if (en.type == 2) sp = (frame2 == 0) ? gp.assets.bat1 : gp.assets.bat2;
            else if (en.type == 4) sp = en.facingRight ? (frame2 == 0 ? gp.assets.mageR1 : gp.assets.mageR2) : (frame2 == 0 ? gp.assets.mageL1 : gp.assets.mageL2);
            else                   sp = en.facingRight ? (frame2 == 0 ? gp.assets.bossR1 : gp.assets.bossR2) : (frame2 == 0 ? gp.assets.bossL1 : gp.assets.bossL2);

            if (sp != null) g.drawImage(sp, (int) en.x, (int) en.y, en.w, en.h, null);
            if (en.flashTimer > 0) {
                g.setColor(new Color(255, 255, 255, 160));
                g.fillRect((int) en.x + 2, (int) en.y + 2, Math.max(0, en.w - 4), Math.max(0, en.h - 4));
            }
            if (en.type != 3 && en.maxHp > 0 && en.hp < en.maxHp) {
                double hpRatio = clamp01(en.hp / en.maxHp);
                g.setColor(Color.BLACK);
                g.fillRect((int) en.x, (int) en.y - 8, en.w, 5);
                g.setColor(enemyHpCol);
                g.fillRect((int) en.x + 1, (int) en.y - 7, (int) (Math.max(0, en.w - 2) * hpRatio), 3);
            }
        }

        // Enemigos extra (Caballero Escudo, Volátil Ígneo y Torreta Rúnica)
        gp.extraEnemies.render(g, gp.animTime);

        // Aura, escudo, anillos y proyectiles temáticos del jefe de bioma
        gp.biomeBoss.renderWorldEffects(g, gp.animTime);

        // Aura de clase y efectos de sinergia / Escudo Rúnico alrededor del jugador
        gp.heroClass.drawPlayerAura(g, p, gp.animTime);
        gp.synergies.drawPlayerEffects(g, p, gp.animTime);

        // Jugador y arma equipada
        Color weaponColor = gp.settings.applyColorblindFilter(p.getWeaponRarity().color);
        boolean blink = (p.invulnTimer > 0 && ((int) (gp.animTime * 20) % 2 == 0));
        if (!blink) {
            boolean moving = Math.abs(p.vx) > 20 && p.onGround;
            int hf = moving ? ((int) (gp.animTime * 10) % 2) : 0;
            BufferedImage heroSp = p.facingRight ? (hf == 0 ? gp.assets.heroR1 : gp.assets.heroR2) : (hf == 0 ? gp.assets.heroL1 : gp.assets.heroL2);
            if (heroSp != null) g.drawImage(heroSp, (int) p.px - 6, (int) p.py - 2, 40, 40, null);

            if (wk != WeaponKind.ORBS) {
                int wx = p.facingRight ? (int) (p.px + p.pw - 8) : (int) (p.px - 16);
                int wy = (int) (p.py + 10);
                if (p.weaponLevel >= 2) {
                    int pulse = (int) (Math.sin(gp.animTime * 7) * 20);
                    int glowA = Math.max(30, Math.min(255, 75 + pulse));
                    g.setColor(new Color(weaponColor.getRed(), weaponColor.getGreen(), weaponColor.getBlue(), glowA));
                    g.fillOval(wx - 4, wy - 4, 32, 32);
                }
                drawWeaponIconAny(g, gp, wk, wx, wy, 24, p.facingRight);
            }
        }

        // Espadazo circular 360° (solo cuando el arma real es SWORD, no SPEAR)
        if (wk == WeaponKind.SWORD && p.attackTimer > 0) {
            int cx = (int) (p.px + p.pw / 2.0);
            int cy = (int) (p.py + p.ph / 2.0);
            int r = (int) p.swordRange;
            if (r > 0) {
                float progress = clamp01f((float) (p.attackTimer / 0.2));
                int alpha = clampByte((int) (220 * progress));
                Color fireCol = gp.settings.applyColorblindFilter(new Color(255, 145, 40));
                Color baseCol = p.fireBlade ? fireCol : weaponColor;
                Color ringCol = new Color(baseCol.getRed(), baseCol.getGreen(), baseCol.getBlue(), alpha);

                Stroke oldStroke = g.getStroke();
                try {
                    if (p.weaponLevel >= 6) {
                        g.setColor(new Color(weaponColor.getRed(), weaponColor.getGreen(), weaponColor.getBlue(), alpha / 4));
                        g.setStroke(STROKE_3);
                        g.drawOval(cx - r - 8, cy - r - 8, (r + 8) * 2, (r + 8) * 2);
                    }
                    g.setColor(new Color(baseCol.getRed(), baseCol.getGreen(), baseCol.getBlue(), alpha / (p.fireBlade ? 4 : 5)));
                    g.fillOval(cx - r, cy - r, r * 2, r * 2);

                    g.setColor(ringCol);
                    g.setStroke(p.weaponLevel >= 4 ? STROKE_ROUND_7_5 : STROKE_ROUND_6);
                    g.drawOval(cx - r, cy - r, r * 2, r * 2);

                    int spinAngle = (int) ((1.0 - progress) * 360);
                    if (r > 6) {
                        g.setColor(new Color(255, 255, 255, alpha));
                        g.setStroke(STROKE_ROUND_3);
                        g.drawArc(cx - r + 6, cy - r + 6, (r - 6) * 2, (r - 6) * 2, spinAngle, 140);
                        g.drawArc(cx - r + 6, cy - r + 6, (r - 6) * 2, (r - 6) * 2, spinAngle + 180, 140);
                    }

                    if (p.weaponLevel >= 3) {
                        g.setColor(new Color(weaponColor.getRed(), weaponColor.getGreen(), weaponColor.getBlue(), alpha));
                        g.setStroke(STROKE_2_5);
                        int ir = Math.max(18, r - 18);
                        g.drawArc(cx - ir, cy - ir, ir * 2, ir * 2, -spinAngle * 2, 120);
                        g.drawArc(cx - ir, cy - ir, ir * 2, ir * 2, -spinAngle * 2 + 180, 120);
                    }
                } finally {
                    g.setStroke(oldStroke);
                }
            }
        }

        // Estocadas de Lanza Astral, Orbes Orbitales y bloqueos de proyectil
        gp.weaponSystem.render(g, p, gp.save, gp.animTime);

        // Proyectiles de Ballesta / Lluvia de Virotes
        for (PlayerProjectile proj : gp.playerProjectiles) {
            double ang = Math.atan2(proj.vy, proj.vx);
            Graphics2D pg = (Graphics2D) g.create();
            try {
                pg.translate(proj.x, proj.y);
                pg.rotate(ang);
                Color rawCol = proj.burning ? new Color(255, 120, 35) : (proj.color != null ? proj.color : Color.WHITE);
                Color outer = gp.settings.applyColorblindFilter(rawCol);
                int pr = Math.max(2, proj.radius);
                pg.setColor(new Color(outer.getRed(), outer.getGreen(), outer.getBlue(), 110));
                pg.fillRect(-16, -pr / 2 - 2, 28, pr + 4);
                pg.setColor(outer);
                pg.fillRect(-12, -pr / 2, 22, pr);
                pg.setColor(Color.WHITE);
                pg.fillRect(0, -pr / 2 + 1, 10, Math.max(2, pr - 2));
            } finally {
                pg.dispose();
            }
        }

        for (EnemyOrb o : gp.enemyOrbs) {
            if (o.outerColor != null) {
                g.setColor(gp.settings.applyColorblindFilter(o.outerColor));
                g.fillOval((int) o.x - 8, (int) o.y - 8, 16, 16);
            }
            if (o.innerColor != null) {
                g.setColor(gp.settings.applyColorblindFilter(o.innerColor));
                g.fillOval((int) o.x - 4, (int) o.y - 4, 8, 8);
            }
        }

        // Ondas expansivas, haces espectrales y ralentización temporal de la Ultimate
        gp.ultimate.drawEffects(g, gp.animTime);

        if (gp.settings.isParticlesEnabled()) {
            for (Particle pt : gp.particles) {
                if (pt.color == null) continue;
                g.setColor(pt.color);
                g.fillRect((int) pt.x - 2, (int) pt.y - 2, 5, 5);
            }
        }

        if (gp.settings.isFloatingTextEnabled()) {
            g.setFont(FONT_BOLD_15);
            for (FloatingText t : gp.texts) {
                if (t.text == null || t.text.isEmpty()) continue;
                g.setColor(Color.BLACK);
                g.drawString(t.text, (int) t.x + 1, (int) t.y + 1);
                g.setColor(gp.settings.applyColorblindFilter(t.color != null ? t.color : Color.WHITE));
                g.drawString(t.text, (int) t.x, (int) t.y);
            }
        }
    }

    private void drawPortal(Graphics2D g, GamePanel gp) {
        Rectangle portal = gp.level.portal;
        g.setColor(new Color(50, 48, 72));
        g.fillRoundRect(portal.x - 6, portal.y - 6, portal.width + 12, portal.height + 6, 28, 28);
        if (gp.level.portalOpen) {
            int pulse = (int) (Math.sin(gp.animTime * 8) * 20);
            int green = clampByte(200 + pulse);
            g.setColor(gp.settings.applyColorblindFilter(new Color(45, green, 255)));
            g.fillRoundRect(portal.x, portal.y, portal.width, portal.height, 22, 22);
            g.setColor(new Color(210, 250, 255));
            g.fillRoundRect(portal.x + 12, portal.y + 12, Math.max(0, portal.width - 24), Math.max(0, portal.height - 24), 14, 14);
        } else {
            g.setColor(new Color(24, 22, 34));
            g.fillRoundRect(portal.x, portal.y, portal.width, portal.height, 22, 22);
        }
    }

    private void drawHUD(Graphics2D g, GamePanel gp) {
        Player p = gp.player;
        WeaponKind wk = gp.weaponSystem.getSelected();
        boolean weaponMaxed = p.weaponLevel >= MAX_WEAPON_LEVEL;

        int barX = 16, barY = 9, barW = 200, barH = 22;
        g.setColor(new Color(18, 16, 26));
        g.fillRect(barX - 2, barY - 2, barW + 4, barH + 4);
        g.setColor(new Color(55, 30, 42));
        g.fillRect(barX, barY, barW, barH);
        double hpRatio = p.maxHp > 0 ? clamp01(p.hp / p.maxHp) : 0.0;
        int fillW = (int) (barW * hpRatio);
        g.setColor(gp.settings.applyColorblindFilter(new Color(230, 52, 72)));
        g.fillRect(barX, barY, fillW, barH);
        g.setColor(gp.settings.applyColorblindFilter(new Color(255, 115, 130)));
        g.fillRect(barX, barY, fillW, 4);
        g.setFont(FONT_BOLD_12);
        g.setColor(Color.WHITE);
        int displayHp = (int) Math.ceil(Math.max(0, p.hp));
        int displayMaxHp = (int) Math.max(0, p.maxHp);
        String hpText = String.format("HP %d/%d (+%.2f)", displayHp, displayMaxHp, p.hpRegen);
        g.drawString(fitText(g.getFontMetrics(), hpText, barW - 10), barX + 6, barY + 15);

        Color wrCol = gp.settings.applyColorblindFilter(p.getWeaponRarity().color);
        if (p.weaponLevel >= 2) {
            g.setColor(new Color(wrCol.getRed(), wrCol.getGreen(), wrCol.getBlue(), 85));
            g.fillOval(222, 5, 28, 28);
        }
        drawWeaponIconAny(g, gp, wk, 225, 9, 22, true);

        int cdX = 252, cdY = 9, cdW = 162, cdH = 22;
        g.setColor(p.weaponLevel >= 2 ? wrCol : new Color(18, 16, 26));
        g.fillRect(cdX - 2, cdY - 2, cdW + 4, cdH + 4);
        g.setColor(new Color(28, 36, 52));
        g.fillRect(cdX, cdY, cdW, cdH);
        double ratio = (wk == WeaponKind.ORBS)
            ? 1.0
            : (p.attackInterval > 0 ? (1.0 - clamp01(p.attackCooldown / p.attackInterval)) : 1.0);
        g.setColor(gp.settings.applyColorblindFilter(
            ratio >= 0.99 ? new Color(80, 240, 175) : new Color(65, 200, 255)
        ));
        g.fillRect(cdX, cdY, (int) (cdW * ratio), cdH);
        g.setColor(Color.WHITE);
        String cdLabel;
        if (wk == WeaponKind.ORBS) {
            cdLabel = "Nv." + p.weaponLevel + " " + gp.weaponSystem.getOrbCount(p) + " ORBES ACT.";
        } else {
            cdLabel = "Nv." + p.weaponLevel + " " + (p.attackCooldown > 0.02
                ? String.format("%.1f/%.2fs", p.attackCooldown, p.attackInterval)
                : String.format("LISTA %.2fs", p.attackInterval));
        }
        g.drawString(fitText(g.getFontMetrics(), cdLabel, cdW - 10), cdX + 6, cdY + 15);

        int dx = 422, dy = 9, dw = 82, dh = 22;
        g.setColor(new Color(18, 16, 26));
        g.fillRect(dx - 2, dy - 2, dw + 4, dh + 4);
        g.setColor(new Color(32, 30, 50));
        g.fillRect(dx, dy, dw, dh);
        double dRatio = p.dashMaxCooldown > 0 ? (1.0 - clamp01(p.dashCooldown / p.dashMaxCooldown)) : 1.0;
        g.setColor(gp.settings.applyColorblindFilter(
            dRatio >= 0.99 ? new Color(150, 130, 255) : new Color(85, 70, 150)
        ));
        g.fillRect(dx, dy, (int) (dw * dRatio), dh);
        g.setColor(Color.WHITE);
        g.drawString(dRatio >= 0.99 ? "DASH OK" : String.format("D %.1fs", p.dashCooldown), dx + 8, dy + 15);

        // Barra de Ultimate alineada exactamente con gp.hudUltClick (512, 9, 96, 22)
        gp.ultimate.drawHudBar(g, gp.hudUltClick.x, gp.hudUltClick.y, wk, gp.animTime);
        if (gp.mousePos != null && gp.hudUltClick.contains(gp.mousePos) && gp.ultimate.isReady()) {
            Stroke oldStroke = g.getStroke();
            try {
                g.setColor(Color.WHITE);
                g.setStroke(STROKE_2);
                g.drawRect(gp.hudUltClick.x - 2, gp.hudUltClick.y - 2, gp.hudUltClick.width + 4, gp.hudUltClick.height + 4);
            } finally {
                g.setStroke(oldStroke);
            }
        }

        // Bloque superior derecho con autoajuste para que el oro y BAJAS nunca se recorten ni pisen la Ultimate
        String floorLabel = safeText(gp.gameModes.getFloorProgressLabel(gp.floor));
        String statsTail = " | MÁX:" + gp.save.maxFloor + " | BAJAS:" + p.kills;
        String goldStr = p.runGold + "G";
        int rightX = WIDTH - 18;
        int minLeftX = gp.hudUltClick.x + gp.hudUltClick.width + 8;
        int maxRightBlockW = Math.max(0, rightX - minLeftX);
        int coinBlockW = 20;
        int goldGap = 12;

        Font[] rightFonts = { FONT_BOLD_13, FONT_BOLD_12, FONT_BOLD_11, FONT_BOLD_10 };
        Font chosenFont = FONT_BOLD_10;
        FontMetrics fm = g.getFontMetrics(chosenFont);
        for (Font rf : rightFonts) {
            g.setFont(rf);
            FontMetrics cand = g.getFontMetrics();
            int needed = coinBlockW + cand.stringWidth(goldStr) + goldGap + cand.stringWidth(floorLabel + statsTail);
            chosenFont = rf;
            fm = cand;
            if (needed <= maxRightBlockW) break;
        }
        g.setFont(chosenFont);

        int tailW = fm.stringWidth(statsTail);
        int goldW = fm.stringWidth(goldStr);
        int maxFloorW = maxRightBlockW - (coinBlockW + goldW + goldGap + tailW);
        String fittedFloor = (maxFloorW > 12) ? fitText(fm, floorLabel, maxFloorW) : "";
        String rightText = fittedFloor.isEmpty() ? statsTail.trim() : (fittedFloor + statsTail);
        if (rightText.startsWith("| ")) rightText = rightText.substring(2);

        int rightTextW = fm.stringWidth(rightText);
        if (coinBlockW + goldW + goldGap + rightTextW > maxRightBlockW) {
            String compact = "M:" + gp.save.maxFloor + " | B:" + p.kills;
            int availTextW = Math.max(0, maxRightBlockW - coinBlockW - goldW - goldGap);
            rightText = fitText(fm, compact, availTextW);
            rightTextW = fm.stringWidth(rightText);
        }

        g.setColor(Color.WHITE);
        g.drawString(rightText, rightX - rightTextW, 24);

        int goldX = rightX - rightTextW - goldGap - goldW;
        g.setColor(gp.settings.applyColorblindFilter(new Color(255, 214, 64)));
        g.drawString(goldStr, goldX, 24);
        g.drawImage(gp.assets.coinSpr, goldX - 20, 10, 16, 16, null);

        boolean comboShown = gp.settings.isShowComboBadge() && p.comboCount >= 2 && p.comboTimer > 0;
        if (comboShown) {
            int cx = 18, cy = 48;
            Color comboCol = gp.settings.applyColorblindFilter(new Color(255, 200, 65));
            g.setColor(new Color(18, 16, 26, 195));
            g.fillRoundRect(cx, cy, 138, 32, 8, 8);
            g.setColor(comboCol);
            g.drawRoundRect(cx, cy, 138, 32, 8, 8);
            g.setFont(FONT_BOLD_14);
            g.drawString("COMBO x" + p.comboCount, cx + 10, cy + 19);
            int cBar = (int) (122 * clamp01(p.comboTimer / 3.5));
            g.fillRect(cx + 8, cy + 25, cBar, 3);
        }

        int badgeY = comboShown ? 88 : 48;
        gp.heroClass.drawClassHudBadge(g, 18, badgeY);
        badgeY += 29;
        gp.gameModes.drawModeHudBadge(g, 18, badgeY);
        gp.specialRooms.drawCurseHudBadge(g, 18, badgeY + 24);
        gp.synergies.drawSynergyBadges(g, 18, badgeY + 48);

        boolean bossAlive = false;
        if (gp.biomeBoss.isActive()) {
            bossAlive = true;
            gp.biomeBoss.drawBossHealthBar(g, gp.animTime);
        } else {
            for (Enemy en : gp.enemies) {
                if (en.type == 3) {
                    bossAlive = true;
                    int bw = 420, bx = (WIDTH - bw) / 2, by = 56;
                    double bossRatio = en.maxHp > 0 ? clamp01(en.hp / en.maxHp) : 0.0;
                    g.setColor(new Color(18, 14, 24));
                    g.fillRect(bx - 3, by - 3, bw + 6, 18);
                    g.setColor(gp.settings.applyColorblindFilter(new Color(220, 40, 68)));
                    g.fillRect(bx, by, (int) (bw * bossRatio), 12);
                    g.setColor(Color.WHITE);
                    g.setFont(FONT_BOLD_12);
                    drawCentered(g, "REY DEMONIO", by - 6);
                    break;
                }
            }
        }

        // Modo activo de recarga de Ultimate junto a gp.hudUltClick (sin pisar la barra superior ni la barra de jefe)
        String ultModeLabel = (gp.settings.getUltimateChargeMode() != null)
            ? safeText(gp.settings.getUltimateChargeMode().label)
            : "";
        if (!ultModeLabel.isEmpty()) {
            g.setFont(FONT_BOLD_9);
            FontMetrics mfm = g.getFontMetrics();
            int desiredW = Math.min(130, mfm.stringWidth(ultModeLabel) + 12);
            int gapStart = gp.hudUltClick.x + gp.hudUltClick.width + 6;
            int gapEnd = (goldX - 20) - 6;
            int availW = gapEnd - gapStart;
            Color ultAccent = gp.settings.applyColorblindFilter(UltimateAbilitySystem.getUltimateColor(wk));

            if (availW >= desiredW) {
                int my = gp.hudUltClick.y + (gp.hudUltClick.height - 18) / 2;
                drawUltModePill(g, gapStart, my, desiredW, 18, ultModeLabel, ultAccent);
            } else if (!bossAlive) {
                int pillW = Math.max(gp.hudUltClick.width, Math.min(160, mfm.stringWidth(ultModeLabel) + 12));
                drawUltModePill(g, gp.hudUltClick.x, gp.hudUltClick.y + gp.hudUltClick.height + 4, pillW, 15, ultModeLabel, ultAccent);
            } else {
                int pillW = Math.min(180, mfm.stringWidth(ultModeLabel) + 12);
                drawUltModePill(g, WIDTH - 18 - pillW, 35, pillW, 15, ultModeLabel, ultAccent);
            }
        }

        if (gp.floorBannerTimer > 0 && gp.state == State.PLAYING
            && gp.floorBannerText != null && !gp.floorBannerText.isEmpty()) {
            float alpha = clamp01f((float) (gp.floorBannerTimer / 0.6));
            int aInt = clampByte((int) (235 * alpha));
            int bY = bossAlive ? 92 : 72;
            Color banCol = gp.settings.applyColorblindFilter(new Color(255, 214, 64));
            g.setColor(new Color(12, 10, 22, clampByte((int) (170 * alpha))));
            g.fillRoundRect(WIDTH / 2 - 230, bY, 460, 40, 12, 12);
            g.setColor(new Color(banCol.getRed(), banCol.getGreen(), banCol.getBlue(), aInt));
            g.setFont(FONT_BOLD_19);
            drawCentered(g, gp.floorBannerText, bY + 27);
        }

        String forgeKey = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.FORGE_WEAPON));
        String pauseKey = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.PAUSE));
        String muteKey  = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.TOGGLE_MUTE));
        String buildKey = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.TOGGLE_BUILD));
        String dropKey  = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.DROP_THROUGH));

        if (!p.activeRelics.isEmpty()) {
            g.setFont(FONT_BOLD_12);
            g.setColor(new Color(220, 225, 240));
            g.drawString("Reliquias:", 16, HEIGHT - 15);
            int maxIcons = Math.min(12, p.activeRelics.size());
            for (int i = 0; i < maxIcons; i++) {
                Relic.Badge rb = p.activeRelics.get(i);
                g.setColor(gp.settings.applyColorblindFilter(rb.rarity.color));
                g.fillRect(94 + i * 16, HEIGHT - 26, 12, 12);
                g.setColor(Color.BLACK);
                g.drawRect(94 + i * 16, HEIGHT - 26, 12, 12);
            }
            if (p.activeRelics.size() > 12) {
                g.setColor(Color.WHITE);
                g.drawString("+" + (p.activeRelics.size() - 12), 94 + 12 * 16 + 4, HEIGHT - 15);
            }
        } else {
            g.setFont(FONT_PLAIN_12);
            g.setColor(new Color(195, 200, 220));
            g.drawString(dropKey + ": bajar  •  E: ULT  •  " + forgeKey + ": forjar  •  " + buildKey + ": build", 16, HEIGHT - 15);
        }

        int fCost = p.getForgeCost();
        boolean canForge = !weaponMaxed && fCost > 0 && p.runGold >= fCost;
        String forgeChipText = weaponMaxed
            ? ("Nv." + p.weaponLevel + " MÁX")
            : ("[" + forgeKey + "] Nv." + (p.weaponLevel + 1) + " (" + fCost + "G)");
        drawHudChip(g, gp, gp.ui.hudForgeClick, forgeChipText, false, canForge, weaponMaxed);
        drawHudChip(g, gp, gp.ui.hudPauseClick, "[" + pauseKey + "] Pausa", false, false);
        drawHudChip(g, gp, gp.ui.hudMuteClick, gp.save.muted ? "[" + muteKey + "] SFX: OFF" : "[" + muteKey + "] SFX: ON", gp.save.muted, false);
    }

    private void drawUltModePill(Graphics2D g, int x, int y, int w, int h, String label, Color accent) {
        g.setColor(new Color(18, 16, 30, 220));
        g.fillRoundRect(x, y, w, h, 6, 6);
        Stroke oldStroke = g.getStroke();
        try {
            g.setColor(accent);
            g.setStroke(STROKE_1);
            g.drawRoundRect(x, y, w, h, 6, 6);
        } finally {
            g.setStroke(oldStroke);
        }
        g.setFont(FONT_BOLD_9);
        FontMetrics fm = g.getFontMetrics();
        String txt = fitText(fm, label, Math.max(0, w - 8));
        g.setColor(new Color(235, 240, 255));
        g.drawString(txt, x + (w - fm.stringWidth(txt)) / 2, y + (h - fm.getHeight()) / 2 + fm.getAscent());
    }

    private void drawHudChip(Graphics2D g, GamePanel gp, Rectangle r, String text, boolean warn, boolean highlight) {
        drawHudChip(g, gp, r, text, warn, highlight, false);
    }

    private void drawHudChip(Graphics2D g, GamePanel gp, Rectangle r, String text,
                             boolean warn, boolean highlight, boolean maxed) {
        if (r == null) return;
        boolean hover = gp.mousePos != null && r.contains(gp.mousePos);
        Color bg;
        Color border;
        Color fg = Color.WHITE;
        if (maxed) {
            bg = new Color(36, 32, 48, 220);
            border = gp.settings.applyColorblindFilter(new Color(185, 160, 95));
            fg = new Color(220, 204, 150);
        } else if (highlight) {
            int pulse = (int) (Math.sin(gp.animTime * 8) * 18);
            bg = hover ? new Color(92, 72, 22, 240) : new Color(clampByte(68 + pulse / 3), clampByte(52 + pulse / 4), 14, 230);
            border = gp.settings.applyColorblindFilter(new Color(255, 214, 64));
            fg = new Color(255, 238, 150);
        } else if (warn) {
            bg = hover ? new Color(68, 38, 48, 230) : new Color(40, 22, 30, 215);
            border = gp.settings.applyColorblindFilter(new Color(230, 95, 110));
        } else {
            bg = hover ? new Color(55, 52, 82, 230) : new Color(20, 18, 30, 210);
            border = new Color(110, 125, 165);
        }
        g.setColor(bg);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        Stroke oldStroke = g.getStroke();
        try {
            g.setColor(border);
            g.setStroke(highlight ? STROKE_2 : STROKE_1);
            g.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        } finally {
            g.setStroke(oldStroke);
        }
        g.setFont(FONT_BOLD_11);
        g.setColor(fg);
        FontMetrics fm = g.getFontMetrics();
        String label = fitText(fm, safeText(text), Math.max(0, r.width - 8));
        g.drawString(label, r.x + (r.width - fm.stringWidth(label)) / 2, r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent());
    }

    private void drawBackdrop(Graphics2D g, GamePanel gp) {
        g.setColor(new Color(16, 14, 26));
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.setColor(new Color(26, 23, 42));
        for (int x = 0; x < WIDTH; x += TILE) g.drawLine(x, 0, x, HEIGHT);
        for (int y = 0; y < HEIGHT; y += TILE) g.drawLine(0, y, WIDTH, y);
        g.setColor(BIOME_DUST[0]);
        for (AmbientParticle ap : gp.ambient) g.fillRect((int) ap.x, (int) ap.y, ap.size, ap.size);
    }

    private void drawMenu(Graphics2D g, GamePanel gp) {
        drawBackdrop(g, gp);

        String muteKey   = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.TOGGLE_MUTE));
        String swordKey  = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.MENU_SWORD));
        String rangedKey = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.MENU_RANGED));
        String leftKey   = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.MOVE_LEFT));
        String rightKey  = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.MOVE_RIGHT));
        String jumpKey   = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.JUMP));
        String dropKey   = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.DROP_THROUGH));
        String dashKey   = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.DASH));
        String forgeKey  = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.FORGE_WEAPON));
        String pauseKey  = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.PAUSE));
        String modesKey  = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.OPEN_MODES));
        String histKey   = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.OPEN_HISTORY));
        String settKey   = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.TOGGLE_SETTINGS));
        String buildKey  = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.TOGGLE_BUILD));

        Color gold = gp.settings.applyColorblindFilter(new Color(255, 214, 64));
        Color cyan = gp.settings.applyColorblindFilter(new Color(70, 240, 255));
        int f = (int) (gp.animTime * 4) % 2;

        // Botón del editor de aspecto alineado con gp.menuAppearanceBtn (16, 22, 180, 44)
        drawButtonWithIconOffset(g, gp.mousePos, gp.menuAppearanceBtn, "[V] ASPECTO",
            new Color(56, 38, 88), gp.settings.applyColorblindFilter(new Color(210, 145, 255)), 12, 38);
        g.drawImage(f == 0 ? gp.assets.heroR1 : gp.assets.heroR2,
            gp.menuAppearanceBtn.x + 12, gp.menuAppearanceBtn.y + 9, 26, 26, null);

        Rectangle topBadge = new Rectangle(WIDTH / 2 - 280, 22, 560, 44);
        g.setColor(new Color(26, 22, 42));
        g.fillRoundRect(topBadge.x, topBadge.y, topBadge.width, topBadge.height, 14, 14);
        Stroke oldStroke = g.getStroke();
        try {
            g.setColor(gold);
            g.setStroke(STROKE_2);
            g.drawRoundRect(topBadge.x, topBadge.y, topBadge.width, topBadge.height, 14, 14);
        } finally {
            g.setStroke(oldStroke);
        }

        g.setFont(FONT_BOLD_17);
        FontMetrics badgeFm = g.getFontMetrics();
        String recStr = (gp.save.maxFloor == 0) ? "Sin récord aún" : ("Piso " + gp.save.maxFloor);
        g.setColor(cyan);
        g.drawString(fitText(badgeFm, "NIVEL MÁX: " + recStr, 314), topBadge.x + 28, topBadge.y + 28);

        g.drawImage(gp.assets.coinSpr, topBadge.x + 352, topBadge.y + 12, 20, 20, null);
        g.setColor(gold);
        int bankMaxW = Math.max(0, topBadge.width - 392);
        g.drawString(fitText(badgeFm, "BANCO: " + gp.save.bankGold + "G", bankMaxW), topBadge.x + 380, topBadge.y + 28);

        // Botón seguro en la esquina superior derecha alineado con gp.menuMuteSafeBtn
        drawButton(g, gp.mousePos, gp.menuMuteSafeBtn, gp.save.muted ? "[" + muteKey + "] SFX: OFF" : "[" + muteKey + "] SFX: ON",
            gp.save.muted ? new Color(75, 36, 44) : new Color(36, 52, 74),
            gp.settings.applyColorblindFilter(gp.save.muted ? new Color(255, 110, 120) : new Color(90, 240, 215)), 12);

        g.drawImage(f == 0 ? gp.assets.heroR1 : gp.assets.heroR2, WIDTH / 2 - 205, 80, 62, 62, null);
        g.drawImage(f == 0 ? gp.assets.slime1 : gp.assets.slime2, WIDTH / 2 - 102, 90, 52, 52, null);
        g.drawImage(f == 0 ? gp.assets.skelL1 : gp.assets.skelL2, WIDTH / 2 - 24, 82, 60, 60, null);
        g.drawImage(f == 0 ? gp.assets.mageL1 : gp.assets.mageL2, WIDTH / 2 + 56, 82, 60, 60, null);
        g.drawImage(f == 0 ? gp.assets.bossL1 : gp.assets.bossL2, WIDTH / 2 + 132, 72, 72, 72, null);

        g.setColor(gold);
        g.setFont(FONT_BOLD_46);
        drawCentered(g, "CRYPT CLIMBER", 192);

        g.setColor(new Color(175, 185, 210));
        g.setFont(FONT_PLAIN_13);
        drawCentered(g, "4 armas, 4 clases, ultimates, sinergias ocultas y jefes por bioma", 218);

        if (gp.menuFeedbackTimer > 0 && gp.menuFeedback != null && !gp.menuFeedback.isEmpty()) {
            g.setColor(gp.settings.applyColorblindFilter(gp.menuFeedbackColor));
            g.setFont(FONT_BOLD_13);
            drawCentered(g, fitText(g.getFontMetrics(), gp.menuFeedback, WIDTH - 40), 252);
        } else {
            g.setColor(new Color(115, 235, 255));
            g.setFont(FONT_BOLD_13);
            drawCentered(g, "ARMAS [1-4 / " + swordKey + "-" + rangedKey + "]   •   CLASES [5-8 / Z-X]   •   ULTIMATE [E]   •   ASPECTO [V]", 252);
        }

        // Fila de 4 tarjetas de arma alineadas con gp.menuWeaponRects
        WeaponKind[] allWeapons = WeaponKind.values();
        for (int i = 0; i < allWeapons.length && i < gp.menuWeaponRects.length; i++) {
            drawMenuWeaponCard(g, gp, gp.menuWeaponRects[i], allWeapons[i], i + 1);
        }

        // Fila de 4 tarjetas de clase alineadas con gp.menuClassRects
        HeroClass[] allClasses = HeroClass.values();
        for (int i = 0; i < allClasses.length && i < gp.menuClassRects.length; i++) {
            drawMenuClassCard(g, gp, gp.menuClassRects[i], allClasses[i], i + 5);
        }

        drawButton(g, gp.mousePos, gp.ui.menuPlayBtn, "[ESPACIO] JUGAR",
            new Color(36, 125, 92), gp.settings.applyColorblindFilter(new Color(90, 255, 160)), 19);
        drawButton(g, gp.mousePos, gp.ui.menuCharBtn, "[C] PERSONAJE",
            new Color(48, 42, 92), gp.settings.applyColorblindFilter(new Color(115, 210, 255)), 19);

        g.setColor(new Color(180, 188, 210));
        g.setFont(FONT_PLAIN_12);
        drawCentered(g, leftKey + "/" + rightKey + ": Mover  •  " + jumpKey + ": Saltar (x2)  •  "
            + dropKey + ": Bajar  •  " + dashKey + "/Clic Der: Dash  •  E: Ult", 526);
        drawCentered(g, forgeKey + ": Forjar  •  " + pauseKey + ": Pausa  •  " + muteKey + ": Sonido  •  "
            + modesKey + ": Modos  •  " + histKey + ": Historial  •  " + settKey + ": Ajustes  •  "
            + buildKey + ": Build  •  V: Aspecto", 548);

        g.setColor(new Color(145, 220, 255));
        g.setFont(FONT_BOLD_12);
        drawCentered(g, "Equipado: " + gp.weaponSystem.getSelected().displayName
            + " (" + gp.heroClass.getSelected().displayName + ")"
            + "   •   Modo: " + gp.gameModes.getShortModeLabel()
            + "   •   Bajas: " + gp.save.totalKills
            + "   •   Combo: x" + gp.save.bestCombo, 580);

        g.setColor(gold);
        g.setFont(FONT_BOLD_12);
        drawCentered(g, "Al morir (o salir en pausa), tus monedas se guardan en el banco", 608);
    }

    private void drawMenuWeaponCard(Graphics2D g, GamePanel gp, Rectangle r, WeaponKind wk, int keyNum) {
        if (r == null) return;
        boolean hover = gp.mousePos != null && r.contains(gp.mousePos);
        boolean hc = gp.settings.isHighContrastCards();
        boolean unlocked = gp.weaponSystem.isUnlocked(wk);
        boolean selected = unlocked && (gp.weaponSystem.getSelected() == wk);
        Color ac = gp.settings.applyColorblindFilter(wk.accent);

        Color bg;
        Color border;
        if (!unlocked) {
            bg = hover ? new Color(34, 28, 46) : new Color(19, 17, 29);
            border = hover ? new Color(165, 145, 100) : new Color(68, 64, 88);
        } else if (selected) {
            bg = hc ? new Color(24, 38, 52) : new Color(32, 46, 68);
            border = ac;
        } else {
            bg = hc ? (hover ? new Color(26, 24, 42) : new Color(16, 14, 24))
                    : (hover ? new Color(34, 30, 54) : new Color(24, 21, 38));
            border = hover ? new Color(145, 160, 205) : new Color(72, 78, 112);
        }

        g.setColor(bg);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        Stroke oldStroke = g.getStroke();
        try {
            g.setColor(border);
            g.setStroke(selected ? STROKE_3 : STROKE_1_8);
            g.drawRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        } finally {
            g.setStroke(oldStroke);
        }

        Shape oldClip = g.getClip();
        g.clipRect(r.x + 1, r.y + 1, Math.max(0, r.width - 2), Math.max(0, r.height - 2));
        try {
            g.setColor(new Color(14, 12, 24));
            g.fillRoundRect(r.x + 8, r.y + 15, 48, 48, 9, 9);
            if (unlocked) {
                drawWeaponIconAny(g, gp, wk, r.x + 14, r.y + 21, 36, true);
            } else {
                Composite old = g.getComposite();
                try {
                    g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.42f));
                    drawWeaponIconAny(g, gp, wk, r.x + 14, r.y + 21, 36, true);
                } finally {
                    g.setComposite(old);
                }
                g.setFont(FONT_BOLD_16);
                g.setColor(gp.settings.applyColorblindFilter(new Color(255, 214, 64)));
                g.drawString("!", r.x + 42, r.y + 30);
            }

            int maxTextW = Math.max(0, r.width - 70);
            g.setFont(FONT_BOLD_12);
            g.setColor(unlocked ? (selected ? ac : Color.WHITE) : new Color(165, 165, 185));
            g.drawString(fitText(g.getFontMetrics(), safeText(wk.displayName), maxTextW), r.x + 64, r.y + 26);

            g.setFont(FONT_PLAIN_10);
            if (unlocked) {
                g.setColor(Color.LIGHT_GRAY);
                String statsLine = String.format("%.2fs auto • Daño %.0f", wk.baseInterval, gp.weaponSystem.getBaseDamage(wk, gp.save));
                g.drawString(fitText(g.getFontMetrics(), statsLine, maxTextW), r.x + 64, r.y + 45);
                g.setFont(FONT_BOLD_10);
                g.setColor(selected ? gp.settings.applyColorblindFilter(new Color(255, 214, 64)) : new Color(145, 175, 215));
                String equipLine = selected ? "[EQUIPADA]" : "[" + keyNum + "] Equipar";
                g.drawString(fitText(g.getFontMetrics(), equipLine, maxTextW), r.x + 64, r.y + 63);
            } else {
                g.setColor(gp.settings.applyColorblindFilter(new Color(255, 198, 86)));
                String costLine = "[" + keyNum + "] Desbl. " + wk.goldUnlockCost + "G";
                g.drawString(fitText(g.getFontMetrics(), costLine, maxTextW), r.x + 64, r.y + 45);
                g.setColor(new Color(155, 160, 185));
                g.drawString(fitText(g.getFontMetrics(), safeText(wk.unlockHint), maxTextW), r.x + 64, r.y + 63);
            }
        } finally {
            g.setClip(oldClip);
        }
    }

    private void drawMenuClassCard(Graphics2D g, GamePanel gp, Rectangle r, HeroClass hc, int keyNum) {
        if (r == null) return;
        boolean hover = gp.mousePos != null && r.contains(gp.mousePos);
        boolean unlocked = gp.heroClass.isUnlocked(hc);
        boolean selected = unlocked && (gp.heroClass.getSelected() == hc);
        Color ac = gp.settings.applyColorblindFilter(hc.accent);

        Color bg = !unlocked
            ? (hover ? new Color(34, 28, 44) : new Color(18, 16, 26))
            : (selected ? new Color(28, 42, 62) : (hover ? new Color(32, 28, 50) : new Color(22, 19, 34)));
        Color border = !unlocked
            ? (hover ? new Color(165, 145, 100) : new Color(64, 60, 82))
            : (selected ? ac : (hover ? new Color(140, 155, 195) : new Color(68, 72, 102)));

        g.setColor(bg);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        Stroke oldStroke = g.getStroke();
        try {
            g.setColor(border);
            g.setStroke(selected ? STROKE_2_6 : STROKE_1_5);
            g.drawRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        } finally {
            g.setStroke(oldStroke);
        }

        Shape oldClip = g.getClip();
        g.clipRect(r.x + 1, r.y + 1, Math.max(0, r.width - 2), Math.max(0, r.height - 2));
        try {
            g.setColor(new Color(14, 12, 22));
            g.fillRoundRect(r.x + 8, r.y + 10, 28, 28, 7, 7);
            Composite old = g.getComposite();
            try {
                if (!unlocked) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
                HeroClassSystem.drawClassEmblem(g, hc, r.x + 11, r.y + 13, 22);
            } finally {
                g.setComposite(old);
            }

            int maxTextW = Math.max(0, r.width - 48);
            g.setFont(FONT_BOLD_12);
            if (unlocked) {
                g.setColor(selected ? ac : Color.WHITE);
                String nameLine = hc.displayName + (selected ? " ★" : " [" + keyNum + "]");
                g.drawString(fitText(g.getFontMetrics(), nameLine, maxTextW), r.x + 42, r.y + 21);
                g.setFont(FONT_PLAIN_10);
                g.setColor(Color.LIGHT_GRAY);
                g.drawString(fitText(g.getFontMetrics(), safeText(hc.passiveName), maxTextW), r.x + 42, r.y + 38);
            } else {
                g.setColor(new Color(175, 175, 195));
                String lockName = hc.displayName + " (" + hc.goldUnlockCost + "G)";
                g.drawString(fitText(g.getFontMetrics(), lockName, maxTextW), r.x + 42, r.y + 21);
                g.setFont(FONT_PLAIN_9);
                g.setColor(new Color(150, 155, 180));
                g.drawString(fitText(g.getFontMetrics(), safeText(hc.unlockHint), maxTextW), r.x + 42, r.y + 38);
            }
        } finally {
            g.setClip(oldClip);
        }
    }

    private void drawCharacterScreen(Graphics2D g, GamePanel gp) {
        drawBackdrop(g, gp);

        WeaponKind wk = gp.weaponSystem.getSelected();
        String weaponKey = wk.name();
        HeroClass hc = gp.heroClass.getSelected();
        Color wkAccent = gp.settings.applyColorblindFilter(wk.accent);
        Color gold = gp.settings.applyColorblindFilter(new Color(255, 214, 64));
        Color cyan = gp.settings.applyColorblindFilter(new Color(70, 240, 255));
        String forgeKey = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.FORGE_WEAPON));
        int f = (int) (gp.animTime * 4) % 2;

        // Niveles activos: globales (0, 1, 5, 6) y propios del arma equipada (2, 3, 4)
        int hpLvl    = gp.save.getUpgradeLevel(0, weaponKey);
        int regenLvl = gp.save.getUpgradeLevel(1, weaponKey);
        int dmgLvl   = gp.save.getUpgradeLevel(2, weaponKey);
        int rangeLvl = gp.save.getUpgradeLevel(3, weaponKey);
        int critLvl  = gp.save.getUpgradeLevel(4, weaponKey);
        int speedLvl = gp.save.getUpgradeLevel(5, weaponKey);
        int goldLvl  = gp.save.getUpgradeLevel(6, weaponKey);

        // Botón del editor de aspecto alineado con gp.charAppearanceBtn (40, 14, 160, 36)
        drawButtonWithIconOffset(g, gp.mousePos, gp.charAppearanceBtn, "[V] ASPECTO",
            new Color(56, 38, 88), gp.settings.applyColorblindFilter(new Color(210, 145, 255)), 12, 34);
        g.drawImage(f == 0 ? gp.assets.heroR1 : gp.assets.heroR2,
            gp.charAppearanceBtn.x + 10, gp.charAppearanceBtn.y + 6, 24, 24, null);

        g.setColor(gold);
        g.setFont(FONT_BOLD_28);
        drawCentered(g, "PERSONAJE Y MEJORAS PERMANENTES", 42);

        g.setColor(new Color(165, 180, 205));
        g.setFont(FONT_PLAIN_13);
        drawCentered(g, "Mejoras (1-7). * [3-5] son independientes para " + wk.displayName
            + "  •  Forjar en partida: [" + forgeKey + "]", 65);

        Stroke oldStroke = g.getStroke();
        g.setColor(gp.settings.isHighContrastCards() ? new Color(16, 14, 24) : new Color(24, 21, 38));
        g.fillRoundRect(40, 82, 290, 456, 16, 16);
        try {
            g.setColor(new Color(95, 110, 150));
            g.setStroke(STROKE_2);
            g.drawRoundRect(40, 82, 290, 456, 16, 16);
        } finally {
            g.setStroke(oldStroke);
        }

        g.setColor(new Color(16, 14, 26));
        g.fillRoundRect(105, 92, 160, 86, 14, 14);
        g.drawImage(f == 0 ? gp.assets.heroR1 : gp.assets.heroR2, 126, 98, 74, 74, null);
        drawWeaponIconAny(g, gp, wk, 210, 118, 36, true);

        drawButton(g, gp.mousePos, gp.ui.charWeaponToggleBtn,
            "Arma: " + wk.displayName + " [Q/E]",
            new Color(38, 52, 74), wkAccent, 11);

        g.setFont(FONT_BOLD_14);
        FontMetrics statHdrFm = g.getFontMetrics();
        g.setColor(cyan);
        g.drawString(fitText(statHdrFm, "NIVEL MÁX: " + (gp.save.maxFloor == 0 ? "Ninguno" : "Piso " + gp.save.maxFloor), 252), 60, 248);

        g.drawImage(gp.assets.coinSpr, 60, 254, 18, 18, null);
        g.setColor(gold);
        g.drawString(fitText(statHdrFm, "ORO BANCO: " + gp.save.bankGold + "G", 228), 84, 269);

        g.setColor(new Color(55, 58, 84));
        g.drawLine(60, 280, 310, 280);

        g.setFont(FONT_BOLD_12);
        FontMetrics statFm = g.getFontMetrics();
        g.setColor(Color.WHITE);
        int sy = 297;
        g.drawString(fitText(statFm, "Arma:        " + wk.displayName, 252), 60, sy); sy += 19;
        g.drawString(fitText(statFm, String.format("Recarga:     %.2fs (base)", wk.baseInterval), 252), 60, sy); sy += 19;
        g.drawString(fitText(statFm, "Vida máx.:   " + (100 + hpLvl * 12) + " HP", 252), 60, sy); sy += 19;
        g.drawString(fitText(statFm, String.format("Regen.:      +%.2f HP/s", 0.5 + regenLvl * 0.15), 252), 60, sy); sy += 19;

        g.setColor(wkAccent);
        g.drawString(fitText(statFm, "Daño base*:  " + (int) gp.weaponSystem.getBaseDamage(wk, gp.save) + " (Nv." + dmgLvl + ")", 252), 60, sy); sy += 19;
        if (wk == WeaponKind.SWORD) {
            g.drawString(fitText(statFm, "Radio 360°*: " + (64 + rangeLvl * 10) + " px", 252), 60, sy);
        } else if (wk == WeaponKind.SPEAR) {
            g.drawString(fitText(statFm, "Largo*:      " + Math.min(300, 155 + rangeLvl * 13) + " px", 252), 60, sy);
        } else if (wk == WeaponKind.ORBS) {
            g.drawString(fitText(statFm, "Órbita*:     " + Math.min(140, 72 + rangeLvl * 6) + " px", 252), 60, sy);
        } else {
            g.drawString(fitText(statFm, "Perfor.*:    +" + Math.min(6, rangeLvl / 2) + " enemigos", 252), 60, sy);
        }
        sy += 19;
        g.drawString(fitText(statFm, "Crítico*:    " + Math.min(85, 15 + critLvl * 5) + "%", 252), 60, sy); sy += 19;

        g.setColor(Color.WHITE);
        g.drawString(fitText(statFm, "Velocidad:   " + (290 + speedLvl * 25), 252), 60, sy); sy += 19;
        g.drawString(fitText(statFm, "Bonus oro:   +" + (goldLvl * 15) + "%", 252), 60, sy); sy += 19;
        g.setColor(gp.settings.applyColorblindFilter(hc.accent));
        g.drawString(fitText(statFm, "Clase:       " + hc.displayName, 252), 60, sy); sy += 19;
        g.setFont(FONT_PLAIN_11);
        g.drawString(fitText(g.getFontMetrics(), "Pasiva:      " + hc.passiveName, 252), 60, sy);

        // Botón para rotar clase alineado con gp.charClassToggleBtn (58, 504, 254, 26)
        drawButtonWithIconOffset(g, gp.mousePos, gp.charClassToggleBtn,
            "Clase: " + hc.displayName + " [Z/X]",
            new Color(38, 42, 68), gp.settings.applyColorblindFilter(hc.accent), 11, 28);
        HeroClassSystem.drawClassEmblem(g, hc, gp.charClassToggleBtn.x + 8, gp.charClassToggleBtn.y + 5, 16);

        String rangeDesc;
        if (wk == WeaponKind.SWORD) {
            rangeDesc = "+10 px radio 360° (" + wk.displayName + ")";
        } else if (wk == WeaponKind.SPEAR) {
            rangeDesc = "+13 px largo estocada, máx. 300 (" + wk.displayName + ")";
        } else if (wk == WeaponKind.ORBS) {
            rangeDesc = "+6 px radio orbital, máx. 140 (" + wk.displayName + ")";
        } else {
            rangeDesc = "+1 perf. cada 2 nv., máx. 6 (" + wk.displayName + ")";
        }

        String[] names = {
            "Vitalidad", "Regeneración", "Fuerza de Arma",
            "Alcance / Perforación", "Instinto Crítico", "Agilidad", "Codicia (Oro)"
        };
        String[] descs = {
            "+12 HP máximos por nivel",
            "+0.15 HP/s de curación pasiva",
            "+" + (int) wk.dmgPerUpgrade + " daño base para " + wk.displayName,
            rangeDesc,
            "+5% prob. de crítico, máx. 85% (" + wk.displayName + ")",
            "+25 de velocidad de movimiento",
            "+15% de valor en todas las monedas"
        };
        Color[] accents = {
            new Color(230, 72, 92), new Color(90, 255, 145), new Color(195, 208, 226),
            new Color(70, 240, 255), new Color(255, 214, 64), new Color(165, 130, 255),
            new Color(255, 175, 50)
        };

        int rowCount = Math.min(7, gp.ui.upgBuyBtns.length);
        for (int i = 0; i < rowCount; i++) {
            int rowY = 82 + i * 65;
            int lvl = gp.save.getUpgradeLevel(i, weaponKey);
            int cost = gp.save.getUpgradeCost(i, weaponKey);
            boolean weaponSpecific = gp.save.isWeaponSpecificUpgrade(i);
            boolean maxed = (lvl >= MAX_UPG_LVL);
            boolean canAfford = !maxed && gp.save.bankGold >= cost;
            Color ac = gp.settings.applyColorblindFilter(accents[i]);

            g.setColor(gp.settings.isHighContrastCards() ? new Color(16, 14, 24) : new Color(24, 21, 38));
            g.fillRoundRect(355, rowY, 605, 58, 12, 12);
            try {
                g.setColor(ac);
                g.setStroke(STROKE_2);
                g.drawRoundRect(355, rowY, 605, 58, 12, 12);
            } finally {
                g.setStroke(oldStroke);
            }

            // Etiqueta de alcance: propia del arma equipada o global
            String tagText;
            Color tagBorder;
            Color tagBg;
            Color tagFg;
            if (weaponSpecific) {
                tagText = "ARMA: " + shortWeaponName(wk);
                tagBorder = wkAccent;
                tagBg = new Color(wkAccent.getRed(), wkAccent.getGreen(), wkAccent.getBlue(), 42);
                tagFg = wkAccent;
            } else {
                tagText = "GLOBAL";
                tagBorder = new Color(115, 128, 160);
                tagBg = new Color(46, 50, 72, 160);
                tagFg = new Color(185, 196, 222);
            }

            g.setFont(FONT_BOLD_9);
            FontMetrics tagFm = g.getFontMetrics();
            tagText = fitText(tagFm, tagText, 96);
            int tagW = tagFm.stringWidth(tagText) + 12;
            int tagX = 672 - tagW;
            int tagY = rowY + 10;
            g.setColor(tagBg);
            g.fillRoundRect(tagX, tagY, tagW, 15, 6, 6);
            try {
                g.setColor(tagBorder);
                g.setStroke(STROKE_1);
                g.drawRoundRect(tagX, tagY, tagW, 15, 6, 6);
            } finally {
                g.setStroke(oldStroke);
            }
            g.setColor(tagFg);
            g.drawString(tagText, tagX + 6, tagY + 11);

            String rowTitle = "[" + (i + 1) + "] " + names[i];
            int maxTitleW = Math.max(80, tagX - 372 - 8);
            g.setFont(FONT_BOLD_14);
            if (g.getFontMetrics().stringWidth(rowTitle) > maxTitleW) {
                g.setFont(FONT_BOLD_13);
            }
            g.setColor(ac);
            g.drawString(fitText(g.getFontMetrics(), rowTitle, maxTitleW), 372, rowY + 23);

            g.setColor(Color.LIGHT_GRAY);
            g.setFont(FONT_PLAIN_12);
            if (g.getFontMetrics().stringWidth(descs[i]) <= 300) {
                g.drawString(descs[i], 372, rowY + 44);
            } else {
                g.setFont(FONT_PLAIN_11);
                drawWrappedText(g, descs[i], 372, rowY + 37, 300, 13);
            }

            g.setColor(Color.WHITE);
            g.setFont(FONT_BOLD_14);
            g.drawString("Nv." + lvl + "/" + MAX_UPG_LVL, 682, rowY + 29);

            g.setFont(FONT_BOLD_9);
            g.setColor(weaponSpecific ? wkAccent : new Color(165, 175, 202));
            g.drawString(weaponSpecific ? "Por arma" : "Global", 682, rowY + 45);

            Rectangle btn = gp.ui.upgBuyBtns[i];
            if (maxed) {
                drawButton(g, gp.mousePos, btn, "MÁXIMO", new Color(50, 50, 62), Color.GRAY, 13);
            } else if (canAfford) {
                drawButton(g, gp.mousePos, btn, "MEJORAR " + cost + "G",
                    new Color(40, 120, 75), gp.settings.applyColorblindFilter(new Color(95, 255, 150)), 13);
            } else {
                drawButton(g, gp.mousePos, btn, "COSTE " + cost + "G", new Color(42, 38, 54), new Color(130, 120, 140), 13);
            }
        }

        if (gp.upgFeedbackTimer > 0 && gp.upgFeedback != null && !gp.upgFeedback.isEmpty()) {
            g.setColor(gp.settings.applyColorblindFilter(gp.upgFeedbackColor));
            g.setFont(FONT_BOLD_15);
            drawCentered(g, gp.upgFeedback, 555);
        }

        drawButton(g, gp.mousePos, gp.ui.charBackBtn, "[ESC] VOLVER AL INICIO", new Color(48, 42, 68), new Color(190, 195, 220), 16);
        drawButton(g, gp.mousePos, gp.ui.charPlayBtn, "[ESPACIO] EMPEZAR PARTIDA",
            new Color(36, 125, 92), gp.settings.applyColorblindFilter(new Color(90, 255, 160)), 18);
    }

    private void drawPauseOverlay(Graphics2D g, GamePanel gp) {
        Player p = gp.player;
        HeroClass hc = gp.heroClass.getSelected();
        Color gold = gp.settings.applyColorblindFilter(new Color(255, 214, 64));
        Color cyan = gp.settings.applyColorblindFilter(new Color(115, 235, 255));
        String pauseKey = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.PAUSE));
        String muteKey  = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.TOGGLE_MUTE));
        String buildKey = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.TOGGLE_BUILD));
        String settKey  = KeybindManager.getKeyLabel(gp.keybinds.getPrimary(Action.TOGGLE_SETTINGS));

        g.setColor(new Color(8, 8, 16, 215));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        g.setColor(gold);
        g.setFont(FONT_BOLD_44);
        drawCentered(g, "PAUSA", 132);

        int effFloor = gp.gameModes.getEffectiveFloorNumber(gp.floor);
        int biomeIdx = safeBiome(effFloor, BIOME_NAMES.length);
        g.setColor(cyan);
        g.setFont(FONT_BOLD_15);
        drawCentered(g, gp.gameModes.getFloorProgressLabel(gp.floor) + "  —  " + BIOME_NAMES[biomeIdx], 168);

        g.setColor(gp.settings.isHighContrastCards() ? new Color(16, 14, 24) : new Color(24, 21, 38));
        g.fillRoundRect(160, 196, 365, 294, 14, 14);
        Stroke oldStroke = g.getStroke();
        try {
            g.setColor(new Color(100, 120, 165));
            g.setStroke(STROKE_2);
            g.drawRoundRect(160, 196, 365, 294, 14, 14);
        } finally {
            g.setStroke(oldStroke);
        }

        final int maxPanelTextW = 328;
        g.setFont(FONT_BOLD_15);
        g.setColor(gold);
        g.drawString("ESTADÍSTICAS ACTUALES", 182, 222);

        g.setFont(FONT_BOLD_13);
        g.setColor(gp.settings.applyColorblindFilter(p.getWeaponRarity().color));
        String weaponLine = safeText(gp.weaponSystem.getWeaponFullName(p))
            + (p.weaponLevel >= MAX_WEAPON_LEVEL ? " [MÁX]" : "");
        g.drawString(fitText(g.getFontMetrics(), weaponLine, maxPanelTextW), 182, 246);

        g.setFont(FONT_BOLD_12);
        g.setColor(gp.settings.applyColorblindFilter(hc.accent));
        String ultTxt = gp.ultimate.isReady()
            ? "LISTA [E]"
            : (Math.min(99, (int) Math.floor(gp.ultimate.getChargeRatio() * 100.0)) + "%");
        g.drawString(fitText(g.getFontMetrics(), "Clase: " + hc.displayName + "  |  ULT: " + ultTxt, maxPanelTextW), 182, 266);

        g.setFont(FONT_PLAIN_13);
        g.setColor(Color.WHITE);
        int py0 = 286;
        g.drawString(String.format("Daño: %.0f  |  Recarga: %.2fs", p.weaponDamage, p.attackInterval), 182, py0); py0 += 20;
        g.drawString(String.format("Crítico: %d%% (%.1fx)  |  Saltos: %d", (int) Math.round(p.critChance * 100), p.critMult, p.maxJumps), 182, py0); py0 += 20;
        g.drawString(String.format("Oro partida: %dG  |  Combo máx: x%d", p.runGold, p.runBestCombo), 182, py0); py0 += 26;

        g.setColor(cyan);
        g.setFont(FONT_BOLD_13);
        g.drawString(fitText(g.getFontMetrics(),
            "RELIQUIAS (" + p.activeRelics.size() + ") • SINERGIAS (" + gp.synergies.getActiveSynergies().size() + ")",
            maxPanelTextW), 182, py0);
        py0 += 20;

        g.setFont(FONT_PLAIN_12);
        if (p.activeRelics.isEmpty()) {
            g.setColor(Color.GRAY);
            g.drawString("Aún no has recogido reliquias.", 182, py0);
        } else {
            int maxShow = Math.min(4, p.activeRelics.size());
            FontMetrics relicFm = g.getFontMetrics();
            for (int i = 0; i < maxShow; i++) {
                Relic.Badge rb = p.activeRelics.get(i);
                g.setColor(gp.settings.applyColorblindFilter(rb.rarity.color));
                g.drawString(fitText(relicFm, "[" + rb.rarity.tag + "] " + rb.name, maxPanelTextW), 182, py0);
                py0 += 19;
            }
            if (p.activeRelics.size() > 4) {
                g.setColor(Color.LIGHT_GRAY);
                g.drawString("  ... y " + (p.activeRelics.size() - 4) + " más", 182, py0);
            }
        }

        g.setFont(FONT_BOLD_11);
        g.setColor(new Color(165, 180, 215));
        g.drawString("[" + buildKey + "] Ver build   •   [" + settKey + "] Ajustes", 182, 476);

        drawButton(g, gp.mousePos, gp.ui.pauseResumeBtn, "[" + pauseKey + "] REANUDAR",
            new Color(36, 125, 92), gp.settings.applyColorblindFilter(new Color(90, 255, 160)), 16);
        drawButton(g, gp.mousePos, gp.ui.pauseMuteBtn, gp.save.muted ? "[" + muteKey + "] SONIDO: OFF" : "[" + muteKey + "] SONIDO: ON",
            gp.save.muted ? new Color(75, 36, 44) : new Color(36, 56, 82),
            gp.settings.applyColorblindFilter(gp.save.muted ? new Color(255, 110, 120) : new Color(90, 240, 215)), 16);
        drawButton(g, gp.mousePos, gp.ui.pauseRestartBtn, "[R] REINICIAR (+" + p.runGold + "G)",
            new Color(74, 54, 34), gp.settings.applyColorblindFilter(new Color(255, 200, 90)), 15);
        drawButton(g, gp.mousePos, gp.ui.pauseMenuBtn, "[I] INICIO (+" + p.runGold + "G)",
            new Color(56, 40, 68), new Color(200, 185, 225), 15);
    }

    private void drawShrine(Graphics2D g, GamePanel gp) {
        Player p = gp.player;
        WeaponKind wk = gp.weaponSystem.getSelected();
        boolean hc = gp.settings.isHighContrastCards();
        boolean weaponMaxed = p.weaponLevel >= MAX_WEAPON_LEVEL;
        Color gold = gp.settings.applyColorblindFilter(new Color(255, 214, 64));
        Color cyan = gp.settings.applyColorblindFilter(new Color(70, 240, 255));

        g.setColor(new Color(10, 8, 20, 225));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        g.setColor(cyan);
        g.setFont(FONT_BOLD_32);
        drawCentered(g, "ALTAR DEL " + gp.gameModes.getFloorProgressLabel(gp.floor) + " SUPERADO", 76);

        if (gp.shrineWasBoss) {
            g.setColor(gold);
            g.setFont(FONT_BOLD_14);
            drawCentered(g, "¡RECOMPENSA DE JEFE! Al menos 1 tarjeta Rara, Épica o Legendaria", 104);
        } else {
            g.setColor(Color.LIGHT_GRAY);
            g.setFont(FONT_PLAIN_15);
            drawCentered(g, "Elige una reliquia gratuita (clic o teclas 1, 2, 3)", 104);
        }

        g.setFont(FONT_BOLD_14);
        g.setColor(gp.settings.applyColorblindFilter(p.getWeaponRarity().color));
        String weaponHeader = safeText(gp.weaponSystem.getWeaponFullName(p))
            + (weaponMaxed ? " [MÁX]" : "");
        String headerLine = String.format("Oro: %dG   •   %s   •   Recarga: %.2fs",
            p.runGold, weaponHeader, p.attackInterval);
        drawCentered(g, fitText(g.getFontMetrics(), headerLine, WIDTH - 40), 134);

        g.setFont(FONT_BOLD_11);
        FontMetrics legFm = g.getFontMetrics();
        Rarity[] rarities = Rarity.values();
        int legendSpacing = 28;
        int totalLegendW = 0;
        for (int i = 0; i < rarities.length; i++) {
            totalLegendW += 14 + legFm.stringWidth(rarities[i].label);
            if (i < rarities.length - 1) totalLegendW += legendSpacing;
        }
        int lx = (WIDTH - totalLegendW) / 2;
        for (Rarity rr : rarities) {
            Color rcLeg = gp.settings.applyColorblindFilter(rr.color);
            g.setColor(rcLeg);
            g.fillRect(lx, 156, 10, 10);
            g.drawString(rr.label, lx + 14, 165);
            lx += 14 + legFm.stringWidth(rr.label) + legendSpacing;
        }

        Stroke oldStroke = g.getStroke();
        int cardCount = Math.min(gp.shrineChoices.size(), gp.ui.cardRects.length);
        for (int i = 0; i < cardCount; i++) {
            Relic r = gp.shrineChoices.get(i);
            Rarity rr = r.rarity;
            Color rc = gp.settings.applyColorblindFilter(rr.color);
            Color iconCol = gp.settings.applyColorblindFilter(r.color);
            Rectangle b = gp.ui.cardRects[i];
            boolean hover = gp.mousePos != null && b.contains(gp.mousePos);

            if (rr.ordinal() >= Rarity.RARE.ordinal()) {
                int pulse = (int) (Math.sin(gp.animTime * (rr == Rarity.LEGENDARY ? 9 : 5) + i) * 28);
                int glowAlpha = clampByte(Math.max(25, (rr == Rarity.LEGENDARY ? 110 : (rr == Rarity.EPIC ? 78 : 48)) + pulse));
                g.setColor(new Color(rc.getRed(), rc.getGreen(), rc.getBlue(), glowAlpha));
                g.fillRoundRect(b.x - 6, b.y - 6, b.width + 12, b.height + 12, 18, 18);
            }

            Color cardBg = hc
                ? (hover ? new Color(28, 26, 44) : new Color(16, 14, 24))
                : (hover ? rr.bg.brighter() : rr.bg);
            g.setColor(cardBg);
            g.fillRoundRect(b.x, b.y, b.width, b.height, 14, 14);

            if (rr == Rarity.LEGENDARY) {
                g.setColor(new Color(255, 245, 170, 210));
                int sp = (int) (Math.sin(gp.animTime * 10 + i) * 2);
                g.fillRect(b.x + 10, b.y + 8 + sp, 4, 4);
                g.fillRect(b.x + b.width - 14, b.y + b.height - 14 - sp, 4, 4);
            }

            try {
                g.setColor(rc);
                g.setStroke(hover ? STROKE_4_5 : (hc || rr == Rarity.LEGENDARY ? STROKE_3_5 : STROKE_3));
                g.drawRoundRect(b.x, b.y, b.width, b.height, 14, 14);
            } finally {
                g.setStroke(oldStroke);
            }

            g.setColor(new Color(rc.getRed(), rc.getGreen(), rc.getBlue(), hc ? 65 : 45));
            g.fillRoundRect(b.x + 10, b.y + 10, Math.max(0, b.width - 20), 26, 8, 8);
            g.setFont(FONT_BOLD_12);
            g.setColor(rc);
            g.drawString(rr.label, b.x + 18, b.y + 27);
            g.setColor(Color.WHITE);
            g.drawString("[" + (i + 1) + "]", b.x + b.width - 36, b.y + 27);

            drawRarityStars(g, b.x + b.width / 2, b.y + 52, rr.stars, rc);

            g.setColor(new Color(14, 12, 24, 180));
            g.fillRoundRect(b.x + b.width / 2 - 22, b.y + 68, 44, 40, 10, 10);
            g.setColor(iconCol);
            g.drawRoundRect(b.x + b.width / 2 - 22, b.y + 68, 44, 40, 10, 10);
            if (r.isWeaponCard) {
                drawWeaponIconAny(g, gp, wk, b.x + b.width / 2 - 14, b.y + 74, 28, true);
            } else {
                Polygon gem = makeStar(b.x + b.width / 2.0, b.y + 88, 12, 6);
                g.setColor(iconCol);
                g.fillPolygon(gem);
                g.setColor(Color.WHITE);
                g.drawPolygon(gem);
            }

            Shape oldClip = g.getClip();
            g.clipRect(b.x + 12, b.y + 112, Math.max(0, b.width - 24), Math.max(0, b.height - 140));
            try {
                g.setFont(FONT_BOLD_16);
                g.setColor(rr == Rarity.COMMON ? Color.WHITE : rc);
                int afterNameY = drawWrappedText(g, r.name, b.x + 16, b.y + 132, b.width - 32, 20);

                g.setColor(Color.WHITE);
                g.setFont(FONT_PLAIN_13);
                drawWrappedText(g, r.desc, b.x + 16, Math.max(b.y + 160, afterNameY + 8), b.width - 32, 18);
            } finally {
                g.setClip(oldClip);
            }

            g.setColor(new Color(180, 190, 215));
            g.setFont(FONT_BOLD_11);
            String foot = (r.isWeaponCard ? "ARMA" : "RELIQUIA") + String.format("  •  POTENCIA x%.2f", rr.mult);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(foot, b.x + (b.width - fm.stringWidth(foot)) / 2, b.y + b.height - 14);

            gp.altarControl.drawBanishCardOverlay(g, b, gp.animTime);
        }

        if (!gp.altarControl.hasActiveNotice()
                && gp.shrineFeedbackTimer > 0
                && gp.shrineFeedback != null
                && !gp.shrineFeedback.isEmpty()) {
            g.setColor(gp.settings.applyColorblindFilter(gp.shrineFeedbackColor));
            g.setFont(FONT_BOLD_14);
            drawCentered(g, fitText(g.getFontMetrics(), gp.shrineFeedback, WIDTH - 40), 488);
        }

        boolean canBuyHeal = p.runGold >= SHRINE_HEAL_COST && p.hp < p.maxHp;
        drawButton(g, gp.mousePos, gp.ui.healBtnRect,
            "[H] CURAR +" + SHRINE_HEAL_AMOUNT + " HP (" + SHRINE_HEAL_COST + "G)",
            canBuyHeal ? new Color(46, 130, 80) : new Color(45, 45, 58),
            canBuyHeal ? gp.settings.applyColorblindFilter(new Color(90, 255, 140)) : Color.GRAY, 15);

        int fCost = p.getForgeCost();
        boolean canForge = !weaponMaxed && fCost > 0 && p.runGold >= fCost;
        String forgeBtnText = weaponMaxed
            ? "ARMA AL MÁX (Nv." + p.weaponLevel + "/" + MAX_WEAPON_LEVEL + ")"
            : "[F] FORJAR Nv." + (p.weaponLevel + 1) + " (" + fCost + "G)";
        drawButton(g, gp.mousePos, gp.ui.forgeBtnRect, forgeBtnText,
            weaponMaxed ? new Color(50, 48, 62) : (canForge ? new Color(115, 82, 22) : new Color(45, 45, 58)),
            weaponMaxed ? new Color(175, 155, 95) : (canForge ? gold : Color.GRAY), 15);

        gp.altarControl.renderControls(g, p.runGold, gp.animTime);

        g.setColor(new Color(180, 190, 215));
        String minRec = String.format("%.2fs", MIN_ATTACK_INTERVAL);
        String tip;
        if (weaponMaxed) {
            tip = "Arma al nivel máximo (Nv." + MAX_WEAPON_LEVEL
                + "). Sigue potenciando tu build con reliquias y sinergias.";
        } else if (wk == WeaponKind.SWORD) {
            tip = "Forjar (máx. Nv." + MAX_WEAPON_LEVEL + "): +10% daño base/nv., +6 px radio (máx. 200), -4% rec. (mín. "
                + minRec + "), +3% crit (imp. ≥3) y +0.15x (nv.5/9)";
        } else if (wk == WeaponKind.SPEAR) {
            tip = "Forjar (máx. Nv." + MAX_WEAPON_LEVEL + "): +10% daño base/nv., +11 px largo (máx. 300), -4% rec. (mín. "
                + minRec + "), +3% crit (imp. ≥3) y +0.15x (nv.5/9)";
        } else if (wk == WeaponKind.ORBS) {
            tip = "Forjar (máx. Nv." + MAX_WEAPON_LEVEL + "): +10% daño base/nv., +5 px órbita (máx. 140), -4% rec. (mín. "
                + minRec + "), +1 orbe (nv.4/7/10, máx. 6) y +3% crit (imp. ≥3)";
        } else {
            tip = "Forjar (máx. Nv." + MAX_WEAPON_LEVEL + "): +10% daño base/nv., +28 vel. (máx. 860), -5% rec. (mín. "
                + minRec + "), +1 perf. (imp. ≥3, máx. 6) y +1 proy. (nv.4/8/12)";
        }

        int maxTipW = gp.settings.isShowFpsCounter() ? (WIDTH - 200) : (WIDTH - 32);
        g.setFont(FONT_PLAIN_11);
        if (g.getFontMetrics().stringWidth(tip) > maxTipW) g.setFont(FONT_PLAIN_10);
        if (g.getFontMetrics().stringWidth(tip) > maxTipW) g.setFont(FONT_PLAIN_9);
        drawCentered(g, fitText(g.getFontMetrics(), tip, maxTipW), 631);
    }

    private void drawRarityStars(Graphics2D g, int centerX, int centerY, int filled, Color fillCol) {
        int total = 5;
        int spacing = 20;
        int startX = centerX - ((total - 1) * spacing) / 2;
        for (int i = 0; i < total; i++) {
            Polygon star = makeStar(startX + i * spacing, centerY, 7.5, 3.4);
            if (i < filled) {
                g.setColor(fillCol);
                g.fillPolygon(star);
                g.setColor(Color.WHITE);
                g.drawPolygon(star);
            } else {
                g.setColor(new Color(38, 38, 54));
                g.fillPolygon(star);
                g.setColor(new Color(82, 86, 114));
                g.drawPolygon(star);
            }
        }
    }

    private Polygon makeStar(double cx, double cy, double outerR, double innerR) {
        int[] xs = new int[10];
        int[] ys = new int[10];
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2 + i * Math.PI / 5;
            double rad = (i % 2 == 0) ? outerR : innerR;
            xs[i] = (int) Math.round(cx + Math.cos(ang) * rad);
            ys[i] = (int) Math.round(cy + Math.sin(ang) * rad);
        }
        return new Polygon(xs, ys, 10);
    }

    private void drawGameOver(Graphics2D g, GamePanel gp) {
        Player p = gp.player;
        Color gold = gp.settings.applyColorblindFilter(new Color(255, 214, 64));
        Color cyan = gp.settings.applyColorblindFilter(new Color(70, 240, 255));
        Color red = gp.settings.applyColorblindFilter(new Color(230, 52, 72));

        g.setColor(new Color(18, 6, 12, 225));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        g.setColor(red);
        g.setFont(FONT_BOLD_54);
        drawCentered(g, "HAS CAÍDO", 168);

        g.setColor(gp.settings.isHighContrastCards() ? new Color(18, 12, 20) : new Color(28, 18, 30));
        g.fillRoundRect(175, 198, 650, 232, 16, 16);
        Stroke oldStroke = g.getStroke();
        try {
            g.setColor(gp.settings.applyColorblindFilter(new Color(180, 60, 80)));
            g.setStroke(STROKE_2);
            g.drawRoundRect(175, 198, 650, 232, 16, 16);
        } finally {
            g.setStroke(oldStroke);
        }

        g.setFont(FONT_BOLD_19);
        g.setColor(Color.WHITE);
        drawCentered(g, "Piso alcanzado: " + gp.floor + (gp.newRecordThisRun ? "  (¡NUEVO RÉCORD!)" : ""), 242);

        g.setColor(cyan);
        drawCentered(g, "Nivel máximo histórico: Piso " + gp.save.maxFloor, 274);

        g.setColor(gp.settings.applyColorblindFilter(p.getWeaponRarity().color));
        g.setFont(FONT_BOLD_15);
        String weaponSummary = safeText(gp.weaponSystem.getWeaponFullName(p))
            + (p.weaponLevel >= MAX_WEAPON_LEVEL ? " [MÁX]" : "");
        String summaryLine = String.format("%s (%s)  |  Recarga: %.2fs",
            weaponSummary,
            gp.heroClass.getSelected().displayName,
            p.attackInterval);
        drawCentered(g, fitText(g.getFontMetrics(), summaryLine, 620), 308);

        g.setColor(Color.LIGHT_GRAY);
        g.setFont(FONT_PLAIN_15);
        drawCentered(g, "Bajas: " + p.kills
            + "  |  Combo: x" + p.runBestCombo + " (Récord x" + gp.save.bestCombo + ")"
            + "  |  Sinergias: " + gp.synergies.getActiveSynergies().size(), 342);

        g.setColor(gold);
        g.setFont(FONT_BOLD_18);
        drawCentered(g, "Oro guardado: +" + p.lastRunGold + "G  (Total banco: " + gp.save.bankGold + "G)", 384);

        g.setColor(new Color(145, 220, 255));
        g.setFont(FONT_BOLD_13);
        drawCentered(g, "Modo: " + gp.gameModes.getShortModeLabel()
            + "   •   Semilla: #" + gp.gameModes.getActiveSeedCode(), 414);

        drawButton(g, gp.mousePos, gp.ui.overRetryBtn, "[R] REINTENTAR",
            new Color(36, 125, 92), gp.settings.applyColorblindFilter(new Color(90, 255, 160)), 16);
        drawButton(g, gp.mousePos, gp.ui.overCharBtn,  "[C] PERSONAJE",
            new Color(48, 42, 92), gp.settings.applyColorblindFilter(new Color(115, 210, 255)), 16);
        drawButton(g, gp.mousePos, gp.ui.overMenuBtn,  "[ESC] INICIO",
            new Color(55, 42, 58), new Color(210, 200, 220), 16);
    }

    private void drawWeaponIconAny(Graphics2D g, GamePanel gp, WeaponKind wk,
                                   int x, int y, int size, boolean facingRight) {
        if (wk == WeaponKind.SWORD) {
            BufferedImage sp = facingRight ? gp.assets.iconSwordR : gp.assets.iconSwordL;
            if (sp != null) g.drawImage(sp, x, y, size, size, null);
        } else if (wk == WeaponKind.CROSSBOW) {
            BufferedImage sp = facingRight ? gp.assets.iconCrossbowR : gp.assets.iconCrossbowL;
            if (sp != null) g.drawImage(sp, x, y, size, size, null);
        } else {
            WeaponSystem.drawWeaponIcon(g, wk, x, y, size);
        }
    }

    private void drawButton(Graphics2D g, Point mousePos, Rectangle r, String label,
                            Color bg, Color border, int fontSize) {
        drawButtonWithIconOffset(g, mousePos, r, label, bg, border, fontSize, 0);
    }

    private void drawButtonWithIconOffset(Graphics2D g, Point mousePos, Rectangle r, String label,
                                          Color bg, Color border, int fontSize, int leftOffset) {
        if (r == null) return;
        String safeLabel = safeText(label);
        boolean hover = mousePos != null && r.contains(mousePos);
        g.setColor(hover ? bg.brighter() : bg);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        Stroke oldStroke = g.getStroke();
        try {
            g.setColor(border);
            g.setStroke(hover ? STROKE_3 : STROKE_2);
            g.drawRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        } finally {
            g.setStroke(oldStroke);
        }

        int availX = r.x + leftOffset;
        int availW = Math.max(0, r.width - leftOffset - (leftOffset > 0 ? 6 : 0));
        int maxTextW = (leftOffset > 0) ? availW : Math.max(0, r.width - 8);

        g.setFont(getBoldFont(fontSize));
        FontMetrics fm = g.getFontMetrics();
        if (maxTextW > 0 && fm.stringWidth(safeLabel) > maxTextW && fontSize > 9) {
            for (int s = fontSize - 1; s >= 9; s--) {
                g.setFont(getBoldFont(s));
                fm = g.getFontMetrics();
                if (fm.stringWidth(safeLabel) <= maxTextW) break;
            }
        }
        String drawText = maxTextW > 0 ? fitText(fm, safeLabel, maxTextW) : safeLabel;

        g.setColor(Color.WHITE);
        int tx = availX + (availW - fm.stringWidth(drawText)) / 2;
        int ty = r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent();
        g.drawString(drawText, tx, ty);
    }

    private int drawWrappedText(Graphics2D g, String text, int x, int y, int maxWidth, int lineHeight) {
        if (text == null || text.isEmpty() || maxWidth <= 0) return y;
        FontMetrics fm = g.getFontMetrics();
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        int cy = y;
        for (String w : words) {
            String candidate = (line.length() == 0) ? w : (line + " " + w);
            if (fm.stringWidth(candidate) > maxWidth && line.length() > 0) {
                g.drawString(line.toString(), x, cy);
                line = new StringBuilder(w);
                cy += lineHeight;
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (line.length() > 0) {
            g.drawString(line.toString(), x, cy);
            cy += lineHeight;
        }
        return cy;
    }

    private void drawCentered(Graphics2D g, String text, int y) {
        String safe = safeText(text);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(safe, (WIDTH - fm.stringWidth(safe)) / 2, y);
    }

    private static String shortWeaponName(WeaponKind wk) {
        if (wk == null) return "ARMA";
        switch (wk) {
            case SWORD:    return "ESPADA";
            case CROSSBOW: return "BALLESTA";
            case SPEAR:    return "LANZA";
            case ORBS:     return "ORBES";
            default:       return safeText(wk.displayName).toUpperCase();
        }
    }

    private static String fitText(FontMetrics fm, String text, int maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0) return "";
        if (fm.stringWidth(text) <= maxWidth) return text;
        final String ellipsis = "...";
        int ellW = fm.stringWidth(ellipsis);
        if (ellW >= maxWidth) return "";
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end)) + ellW > maxWidth) {
            end--;
        }
        return text.substring(0, end) + ellipsis;
    }

    private static Font getBoldFont(int size) {
        switch (size) {
            case 9:  return FONT_BOLD_9;
            case 10: return FONT_BOLD_10;
            case 11: return FONT_BOLD_11;
            case 12: return FONT_BOLD_12;
            case 13: return FONT_BOLD_13;
            case 14: return FONT_BOLD_14;
            case 15: return FONT_BOLD_15;
            case 16: return FONT_BOLD_16;
            case 17: return FONT_BOLD_17;
            case 18: return FONT_BOLD_18;
            case 19: return FONT_BOLD_19;
            case 28: return FONT_BOLD_28;
            case 32: return FONT_BOLD_32;
            case 44: return FONT_BOLD_44;
            case 46: return FONT_BOLD_46;
            case 54: return FONT_BOLD_54;
            default: return new Font("Monospaced", Font.BOLD, size);
        }
    }

    private static int safeBiome(int floor, int length) {
        return clampIndex(getBiomeIndex(floor), length);
    }

    private static int clampIndex(int idx, int length) {
        if (length <= 0) return 0;
        return Math.max(0, Math.min(length - 1, idx));
    }

    private static double clamp01(double v) {
        if (Double.isNaN(v)) return 0.0;
        return Math.max(0.0, Math.min(1.0, v));
    }

    private static float clamp01f(float v) {
        if (Float.isNaN(v)) return 0f;
        return Math.max(0f, Math.min(1f, v));
    }

    private static int clampByte(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static String safeText(String s) {
        return s == null ? "" : s;
    }
}