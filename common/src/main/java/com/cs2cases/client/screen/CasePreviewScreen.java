package com.cs2cases.client.screen;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseEntry;
import com.cs2cases.config.CaseManager;
import com.cs2cases.logic.PendingRewardManager;
import com.cs2cases.network.OpenEditorRequestPayload;
import com.cs2cases.network.RequestOpenCasePayload;
import com.cs2cases.platform.Services;
import com.cs2cases.rarity.CS2Rarity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * CS2 Panorama-inspired Case Inspection & Unlock screen.
 * Shows all items inside the case, drop probabilities, key requirement status,
 * and allows players to unlock the case or OPs to jump directly to the visual editor.
 */
public class CasePreviewScreen extends Screen {
    private static final ResourceLocation GOLD_STAR_ICON = CS2CasesCommon.id("textures/gui/gold_rare_icon.png");

    private static final int CARD_W = 74;
    private static final int CARD_H = 66;
    private static final int CARD_GAP = 6;

    private final String caseId;
    private final InteractionHand hand;

    private CaseDefinition caseDef;
    private List<DisplayTile> tiles = new ArrayList<>();
    private int scrollOffset = 0;
    private int maxScroll = 0;

    private Button unlockButton;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int gridTop;
    private int gridBottom;
    private int columns;

    private sealed interface DisplayTile permits EntryTile, GoldMysteryTile {
    }

    private record EntryTile(CaseEntry entry, double percent) implements DisplayTile {
    }

    private record GoldMysteryTile(List<CaseEntry> goldEntries, double totalPercent) implements DisplayTile {
    }

    public CasePreviewScreen(String caseId, InteractionHand hand) {
        super(Component.translatable("screen.cs2cases.preview.title"));
        this.caseId = caseId;
        this.hand = hand;
        refreshCaseData();
    }

    public void refreshCaseData() {
        Optional<CaseDefinition> defOpt = CaseManager.getClientCase(caseId);
        this.caseDef = defOpt.orElse(null);
        List<DisplayTile> built = new ArrayList<>();
        if (caseDef != null) {
            List<CaseEntry> nonGold = new ArrayList<>(caseDef.nonGoldEntries());
            nonGold.sort(Comparator.comparingInt(e -> e.rarity().getTier()));
            for (CaseEntry entry : nonGold) {
                built.add(new EntryTile(entry, caseDef.probabilityPercent(entry)));
            }
            List<CaseEntry> gold = caseDef.goldEntries();
            if (!gold.isEmpty()) {
                double goldPct = 0.0;
                for (CaseEntry g : gold) {
                    goldPct += caseDef.probabilityPercent(g);
                }
                built.add(new GoldMysteryTile(gold, goldPct));
            }
        }
        this.tiles = built;
        recalculateScroll();
    }

    @Override
    protected void init() {
        super.init();
        this.panelWidth = Math.min(this.width - 24, 424);
        this.panelHeight = Math.min(this.height - 20, 260);
        this.panelLeft = (this.width - this.panelWidth) / 2;
        this.panelTop = (this.height - this.panelHeight) / 2;
        this.gridTop = this.panelTop + 56;
        this.gridBottom = this.panelTop + this.panelHeight - 36;
        this.columns = Math.max(2, (this.panelWidth - 20) / (CARD_W + CARD_GAP));
        recalculateScroll();

        Player player = Minecraft.getInstance().player;
        boolean canUnlock = canPlayerUnlock(player);

        this.unlockButton = this.addRenderableWidget(Button.builder(
                Component.translatable("button.cs2cases.unlock_case"),
                btn -> onUnlockClicked()
        ).bounds(this.panelLeft + this.panelWidth - 186, this.panelTop + this.panelHeight - 28, 118, 20).build());
        this.unlockButton.active = canUnlock;

        this.addRenderableWidget(Button.builder(
                Component.translatable("button.cs2cases.close"),
                btn -> this.onClose()
        ).bounds(this.panelLeft + this.panelWidth - 62, this.panelTop + this.panelHeight - 28, 52, 20).build());

        if (player != null && player.hasPermissions(2)) {
            this.addRenderableWidget(Button.builder(
                    Component.translatable("button.cs2cases.edit_case"),
                    btn -> Services.PLATFORM.sendToServer(new OpenEditorRequestPayload(caseId))
            ).bounds(this.panelLeft + this.panelWidth - 78, this.panelTop + 8, 68, 18).build());
        }
    }

    private void recalculateScroll() {
        if (columns <= 0) {
            maxScroll = 0;
            scrollOffset = 0;
            return;
        }
        int rows = (int) Math.ceil(tiles.size() / (double) columns);
        int contentHeight = rows * (CARD_H + CARD_GAP);
        int viewHeight = Math.max(1, gridBottom - gridTop);
        this.maxScroll = Math.max(0, contentHeight - viewHeight + 6);
        this.scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));
    }

    private boolean canPlayerUnlock(Player player) {
        if (caseDef == null || caseDef.entries().isEmpty() || player == null) {
            return false;
        }
        if (player.isCreative()) {
            return true;
        }
        boolean hasCase = PendingRewardManager.hasCase(player.getInventory(), caseDef.id());
        boolean hasKey = PendingRewardManager.hasRequiredKey(player.getInventory(), caseDef);
        return hasCase && hasKey;
    }

    private void onUnlockClicked() {
        if (caseDef == null) {
            return;
        }
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(CS2CasesCommon.SOUND_CASE_UNLOCK.get(), 1.0f, 0.9f)
        );
        Services.PLATFORM.sendToServer(new RequestOpenCasePayload(caseDef.id(), hand == InteractionHand.MAIN_HAND));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScroll > 0) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) (scrollY * 22)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
        // Intentionally disabled: Minecraft 1.21's blur shader conflicts with many modpack shaders
        // and makes crisp UI cards & text appear blurry.
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0xC40A0E15);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);

        // Main dark CS2 Panorama panel
        g.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, 0xEC141922);
        int borderAccent = caseDef != null ? (0xFF000000 | caseDef.accentColor()) : 0xFFE5A93B;
        g.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 2, borderAccent);
        g.renderOutline(panelLeft, panelTop, panelWidth, panelHeight, 0xFF2B3547);

        if (caseDef == null) {
            g.drawCenteredString(this.font, Component.translatable("message.cs2cases.case_not_found", caseId),
                    this.width / 2, this.height / 2, 0xFF5555);
            super.render(g, mouseX, mouseY, partialTick);
            return;
        }

        // Header title & description
        g.drawString(this.font, Component.literal(caseDef.displayName()).withColor(caseDef.accentColor()),
                panelLeft + 12, panelTop + 10, 0xFFFFFF, true);
        if (!caseDef.description().isBlank()) {
            g.drawString(this.font, Component.literal(caseDef.description()).withStyle(ChatFormatting.GRAY),
                    panelLeft + 12, panelTop + 23, 0xAAAAAA, false);
        }

        // Rarity odds summary bar
        renderRarityOddsStrip(g, panelLeft + 12, panelTop + 37);

        // Divider above grid
        g.fill(panelLeft + 10, gridTop - 4, panelLeft + panelWidth - 10, gridTop - 3, 0xFF2A3446);

        // Scissor-clipped item grid
        g.enableScissor(panelLeft + 8, gridTop, panelLeft + panelWidth - 8, gridBottom);
        DisplayTile hoveredTile = null;
        int totalGridW = columns * CARD_W + (columns - 1) * CARD_GAP;
        int startX = panelLeft + (panelWidth - totalGridW) / 2;

        for (int i = 0; i < tiles.size(); i++) {
            int col = i % columns;
            int row = i / columns;
            int x = startX + col * (CARD_W + CARD_GAP);
            int y = gridTop + 4 + row * (CARD_H + CARD_GAP) - scrollOffset;

            if (y + CARD_H < gridTop || y > gridBottom) {
                continue;
            }
            boolean hovered = mouseX >= x && mouseX < x + CARD_W && mouseY >= y && mouseY < y + CARD_H
                    && mouseY >= gridTop && mouseY < gridBottom;
            DisplayTile tile = tiles.get(i);
            if (hovered) {
                hoveredTile = tile;
            }
            renderTile(g, tile, x, y, hovered);
        }
        g.disableScissor();

        // Scrollbar indicator
        if (maxScroll > 0) {
            int trackX = panelLeft + panelWidth - 8;
            int trackH = gridBottom - gridTop;
            g.fill(trackX, gridTop, trackX + 3, gridBottom, 0x44FFFFFF);
            int thumbH = Math.max(16, (int) (trackH * (trackH / (float) (trackH + maxScroll))));
            int thumbY = gridTop + (int) ((trackH - thumbH) * (scrollOffset / (float) maxScroll));
            g.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, borderAccent);
        }

        // Bottom bar divider & key status
        g.fill(panelLeft + 10, gridBottom + 2, panelLeft + panelWidth - 10, gridBottom + 3, 0xFF2A3446);
        renderKeyStatus(g, panelLeft + 12, panelTop + panelHeight - 23);

        // Update unlock button active state dynamically
        if (unlockButton != null) {
            unlockButton.active = canPlayerUnlock(Minecraft.getInstance().player);
        }

        super.render(g, mouseX, mouseY, partialTick);

        if (hoveredTile != null) {
            renderTileTooltip(g, hoveredTile, mouseX, mouseY);
        }
    }

    private void renderRarityOddsStrip(GuiGraphics g, int x, int y) {
        Map<CS2Rarity, Double> odds = caseDef.rarityProbabilitiesPercent();
        int cursorX = x;
        for (CS2Rarity rarity : CS2Rarity.values()) {
            Double pct = odds.get(rarity);
            if (pct == null || pct <= 0.0) {
                continue;
            }
            String text = String.format(Locale.ROOT, "%.2f%%", pct);
            int w = this.font.width(text) + 12;
            if (cursorX + w > panelLeft + panelWidth - 12) {
                break;
            }
            g.fill(cursorX, y, cursorX + w, y + 12, 0xAA1F2735);
            g.fill(cursorX, y, cursorX + 3, y + 12, rarity.getArgbColor());
            g.drawString(this.font, text, cursorX + 6, y + 2, rarity.getRgbColor(), false);
            cursorX += w + 4;
        }
    }

    private void renderTile(GuiGraphics g, DisplayTile tile, int x, int y, boolean hovered) {
        if (tile instanceof EntryTile entryTile) {
            CaseEntry entry = entryTile.entry();
            CS2Rarity rarity = entry.rarity();
            int bg = hovered ? 0xFF273245 : 0xFF1C2330;
            g.fill(x, y, x + CARD_W, y + CARD_H, bg);
            // Subtle bottom glow gradient
            int glowColor = (0x3A << 24) | rarity.getRgbColor();
            g.fillGradient(x, y + CARD_H - 26, x + CARD_W, y + CARD_H - 3, 0x00000000, glowColor);
            // Bottom CS2 rarity color bar
            g.fill(x, y + CARD_H - 3, x + CARD_W, y + CARD_H, rarity.getArgbColor());
            g.renderOutline(x, y, CARD_W, CARD_H, hovered ? rarity.getArgbColor() : 0xFF2E3A4D);

            // Render item at crisp exact integer 2x scale (zero sub-pixel blur)
            ItemStack display = entry.displayStack();
            g.pose().pushPose();
            g.pose().translate(x + (CARD_W - 32) / 2, y + 11, 0);
            g.pose().scale(2.0f, 2.0f, 1.0f);
            g.renderItem(display, 0, 0);
            g.pose().popPose();

            // Quantity badge top-right
            if (entry.maxCount() > 1) {
                String qty = entry.minCount() == entry.maxCount()
                        ? ("x" + entry.minCount())
                        : ("x" + entry.minCount() + "-" + entry.maxCount());
                g.drawString(this.font, qty, x + CARD_W - this.font.width(qty) - 3, y + 3, 0xE0E6F0, true);
            }

            // Probability top-left
            String pctText = String.format(Locale.ROOT, "%.1f%%", entryTile.percent());
            g.drawString(this.font, pctText, x + 3, y + 3, 0x9AA6BA, false);

            // Item name truncated
            String rawName = display.getHoverName().getString();
            String clipped = this.font.plainSubstrByWidth(rawName, CARD_W - 6);
            g.drawCenteredString(this.font, clipped, x + CARD_W / 2, y + CARD_H - 15, 0xEAEFF7);
        } else if (tile instanceof GoldMysteryTile goldTile) {
            int bg = hovered ? 0xFF3A311A : 0xFF2B2414;
            g.fill(x, y, x + CARD_W, y + CARD_H, bg);
            g.fillGradient(x, y, x + CARD_W, y + CARD_H - 3, 0x33FFD700, 0x66B8860B);
            g.fill(x, y + CARD_H - 3, x + CARD_W, y + CARD_H, CS2Rarity.EXCEEDINGLY_RARE.getArgbColor());
            g.renderOutline(x, y, CARD_W, CARD_H, CS2Rarity.EXCEEDINGLY_RARE.getArgbColor());

            // Gold mystery icon at crisp 1:1 native 32x32 resolution
            g.blit(GOLD_STAR_ICON, x + (CARD_W - 32) / 2, y + 11, 0, 0, 32, 32, 32, 32);

            String pctText = String.format(Locale.ROOT, "%.2f%%", goldTile.totalPercent());
            g.drawString(this.font, pctText, x + 3, y + 3, 0xFFE57F, false);
            g.drawCenteredString(this.font, Component.translatable("rarity.cs2cases.gold_short"),
                    x + CARD_W / 2, y + CARD_H - 15, 0xFFD700);
        }
    }

    private void renderKeyStatus(GuiGraphics g, int x, int y) {
        Player player = Minecraft.getInstance().player;
        if (!caseDef.requiresKey()) {
            g.drawString(this.font, Component.translatable("tooltip.cs2cases.no_key_required"), x, y, 0x55FF7F, false);
            return;
        }
        boolean hasKey = player != null && (player.isCreative() || PendingRewardManager.hasRequiredKey(player.getInventory(), caseDef));
        ItemStack keyIcon = CS2CasesCommon.createKeyStack(caseDef.effectiveKeyId(), 1);
        g.renderItem(keyIcon, x, y - 4);
        Component status = hasKey
                ? Component.translatable("screen.cs2cases.preview.key_ready", caseDef.effectiveKeyDisplayName())
                : Component.translatable("screen.cs2cases.preview.key_missing", caseDef.effectiveKeyDisplayName());
        g.drawString(this.font, status, x + 20, y, hasKey ? 0x55FF7F : 0xFF6B6B, false);
    }

    private void renderTileTooltip(GuiGraphics g, DisplayTile tile, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        if (tile instanceof EntryTile entryTile) {
            CaseEntry entry = entryTile.entry();
            lines.add(entry.displayStack().getHoverName().copy().withColor(entry.rarity().getRgbColor()));
            lines.add(entry.rarity().getDisplayName());
            lines.add(Component.translatable("tooltip.cs2cases.drop_chance",
                    String.format(Locale.ROOT, "%.3f%%", entryTile.percent())).withStyle(ChatFormatting.AQUA));
            if (entry.minCount() == entry.maxCount()) {
                lines.add(Component.translatable("tooltip.cs2cases.quantity_fixed", entry.minCount()).withStyle(ChatFormatting.GRAY));
            } else {
                lines.add(Component.translatable("tooltip.cs2cases.quantity_range", entry.minCount(), entry.maxCount()).withStyle(ChatFormatting.GRAY));
            }
            if (entry.wearEnabled()) {
                lines.add(Component.translatable("tooltip.cs2cases.wear_range",
                        String.format(Locale.ROOT, "%.2f", entry.minFloat()),
                        String.format(Locale.ROOT, "%.2f", entry.maxFloat())).withStyle(ChatFormatting.GRAY));
            }
            if (entry.statTrakChance() > 0.0) {
                lines.add(Component.translatable("tooltip.cs2cases.stattrak_chance",
                        String.format(Locale.ROOT, "%.0f%%", entry.statTrakChance() * 100.0)).withColor(0xCF6A32));
            }
        } else if (tile instanceof GoldMysteryTile goldTile) {
            lines.add(Component.translatable("rarity.cs2cases.exceedingly_rare").withColor(0xFFD700));
            lines.add(Component.translatable("tooltip.cs2cases.drop_chance",
                    String.format(Locale.ROOT, "%.3f%%", goldTile.totalPercent())).withColor(0xFFE57F));
            lines.add(Component.translatable("tooltip.cs2cases.gold_contains", goldTile.goldEntries().size()).withStyle(ChatFormatting.GRAY));
            int shown = 0;
            for (CaseEntry ge : goldTile.goldEntries()) {
                if (shown++ >= 6) {
                    lines.add(Component.literal("  ...").withStyle(ChatFormatting.DARK_GRAY));
                    break;
                }
                lines.add(Component.literal("  ★ ").withColor(0xFFD700)
                        .append(ge.displayStack().getHoverName().copy().withStyle(ChatFormatting.WHITE)));
            }
        }
        g.renderComponentTooltip(this.font, lines, mouseX, mouseY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
