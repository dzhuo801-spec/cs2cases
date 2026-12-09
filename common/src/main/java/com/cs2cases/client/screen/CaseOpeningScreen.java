package com.cs2cases.client.screen;

import com.cs2cases.CS2CasesCommon;
import com.cs2cases.client.tooltip.CS2TooltipHelper;
import com.cs2cases.component.CS2ItemAttributes;
import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseManager;
import com.cs2cases.logic.CaseRoller;
import com.cs2cases.logic.PendingRewardManager;
import com.cs2cases.network.ClaimRewardPayload;
import com.cs2cases.network.RequestOpenCasePayload;
import com.cs2cases.network.StartCaseRollPayload;
import com.cs2cases.platform.Services;
import com.cs2cases.rarity.CS2Rarity;
import com.cs2cases.rarity.CS2WearGrade;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * Authentic CS2 Horizontal Deceleration Roulette & Dramatic Reveal Screen.
 * - Uses wall-clock milliseconds with quartic ease-out curve for 60/144/240fps smoothness
 * - Plays tactile tick sound on every card boundary passing the center red/gold needle
 * - Masks EXCEEDINGLY_RARE gold cards behind the iconic Golden ★ Mystery Icon until reveal
 * - Guarantees reward claim on reveal, skip, or early close (zero lost items)
 */
public class CaseOpeningScreen extends Screen {
    private static final ResourceLocation GOLD_STAR_ICON = CS2CasesCommon.id("textures/gui/gold_rare_icon.png");

    private static final long ROLL_DURATION_MS = 6000L;
    private static final long REVEAL_DELAY_MS = 380L;

    private static final int CARD_W = 86;
    private static final int CARD_H = 92;
    private static final int CARD_GAP = 6;
    private static final int STRIDE = CARD_W + CARD_GAP;

    private final StartCaseRollPayload payload;
    private final long startTimeMs;

    private int lastTickCardIndex = -1;
    private boolean revealed = false;
    private long revealStartMs = 0L;
    private boolean rewardClaimed = false;

    private Button skipButton;
    private Button continueButton;
    private Button openAgainButton;

    public CaseOpeningScreen(StartCaseRollPayload payload) {
        super(Component.literal(payload.caseDisplayName()));
        this.payload = payload;
        this.startTimeMs = Util.getMillis();
    }

    @Override
    protected void init() {
        super.init();
        int centerX = this.width / 2;
        int bottomY = Math.min(this.height - 34, this.height / 2 + 92);

        this.skipButton = this.addRenderableWidget(Button.builder(
                Component.translatable("button.cs2cases.skip"),
                btn -> triggerReveal()
        ).bounds(centerX - 45, bottomY, 90, 20).build());

        this.continueButton = this.addRenderableWidget(Button.builder(
                Component.translatable("button.cs2cases.continue"),
                btn -> this.onClose()
        ).bounds(centerX - 105, bottomY, 98, 20).build());

        this.openAgainButton = this.addRenderableWidget(Button.builder(
                Component.translatable("button.cs2cases.open_another"),
                btn -> onOpenAnother()
        ).bounds(centerX + 7, bottomY, 98, 20).build());

        updateButtonVisibility();
    }

    private void updateButtonVisibility() {
        if (skipButton != null) {
            skipButton.visible = !revealed;
        }
        if (continueButton != null) {
            continueButton.visible = revealed;
        }
        if (openAgainButton != null) {
            openAgainButton.visible = revealed;
            openAgainButton.active = canOpenAnother();
        }
    }

    private boolean canOpenAnother() {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        if (player.isCreative()) {
            return true;
        }
        Optional<CaseDefinition> defOpt = CaseManager.getClientCase(payload.caseId());
        if (defOpt.isEmpty()) {
            return false;
        }
        CaseDefinition def = defOpt.get();
        return PendingRewardManager.hasCase(player.getInventory(), def.id())
                && PendingRewardManager.hasRequiredKey(player.getInventory(), def);
    }

    private void onOpenAnother() {
        claimRewardOnce();
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(CS2CasesCommon.SOUND_CASE_UNLOCK.get(), 1.0f, 0.9f)
        );
        Services.PLATFORM.sendToServer(new RequestOpenCasePayload(payload.caseId(), true));
    }

    private void triggerReveal() {
        if (revealed) {
            return;
        }
        revealed = true;
        revealStartMs = Util.getMillis();
        claimRewardOnce();
        playRevealSound(payload.winAttributes().rarity());
        updateButtonVisibility();
    }

    private void claimRewardOnce() {
        if (!rewardClaimed) {
            rewardClaimed = true;
            Services.PLATFORM.sendToServer(new ClaimRewardPayload(payload.rollId()));
        }
    }

    private void playRevealSound(CS2Rarity rarity) {
        SoundEvent sound = switch (rarity) {
            case EXCEEDINGLY_RARE -> CS2CasesCommon.SOUND_REVEAL_GOLD.get();
            case COVERT -> CS2CasesCommon.SOUND_REVEAL_COVERT.get();
            case CLASSIFIED, RESTRICTED -> CS2CasesCommon.SOUND_REVEAL_RARE.get();
            default -> CS2CasesCommon.SOUND_REVEAL_COMMON.get();
        };
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0f, 1.0f));
    }

    @Override
    public void onClose() {
        claimRewardOnce();
        super.onClose();
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
        // Disabled for razor-sharp rendering across all shaders & modpacks.
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0xD40A0D14);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);

        long now = Util.getMillis();
        long elapsed = now - startTimeMs;

        if (!revealed && elapsed >= ROLL_DURATION_MS + REVEAL_DELAY_MS) {
            triggerReveal();
        }

        if (!revealed) {
            renderRollingStage(g, elapsed);
        } else {
            renderRevealStage(g, now - revealStartMs);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderRollingStage(GuiGraphics g, long elapsedMs) {
        int centerX = this.width / 2;
        int centerY = this.height / 2 - 8;

        // Title header
        g.drawCenteredString(this.font,
                Component.translatable("screen.cs2cases.opening.unlocking", payload.caseDisplayName())
                        .withColor(payload.accentColor()),
                centerX, centerY - 76, 0xFFFFFF);

        int viewW = Math.min(this.width - 28, 464);
        int viewH = CARD_H + 20;
        int viewLeft = centerX - viewW / 2;
        int viewTop = centerY - viewH / 2;

        // Outer metallic case roller frame
        g.fill(viewLeft - 4, viewTop - 4, viewLeft + viewW + 4, viewTop + viewH + 4, 0xFF141A24);
        g.renderOutline(viewLeft - 4, viewTop - 4, viewW + 8, viewH + 8, 0xFF344257);
        g.fill(viewLeft, viewTop, viewLeft + viewW, viewTop + viewH, 0xFF0D1118);

        // Compute smooth quartic ease-out scroll position
        double t = Math.min(1.0, Math.max(0.0, elapsedMs / (double) ROLL_DURATION_MS));
        double eased = 1.0 - Math.pow(1.0 - t, 4.2);

        double startScroll = 2.0 * STRIDE;
        double targetCenterOfWin = payload.winIndex() * (double) STRIDE + (CARD_W / 2.0) + (payload.landingOffset() * CARD_W);
        double currentWorldCenterX = startScroll + (targetCenterOfWin - startScroll) * eased;

        // Fire tactile tick sound whenever a new card crosses the center needle
        int cardUnderNeedle = (int) Math.floor(currentWorldCenterX / STRIDE);
        if (lastTickCardIndex == -1) {
            lastTickCardIndex = cardUnderNeedle;
        } else if (cardUnderNeedle != lastTickCardIndex && t < 1.0) {
            lastTickCardIndex = cardUnderNeedle;
            float pitch = 0.94f + (float) (0.12 * (1.0 - t));
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(CS2CasesCommon.SOUND_ROLLER_TICK.get(), pitch, 0.78f)
            );
        }

        // Render horizontal card strip clipped inside viewport
        g.enableScissor(viewLeft, viewTop, viewLeft + viewW, viewTop + viewH);
        List<CaseRoller.RollCard> strip = payload.strip();
        int cardY = viewTop + 10;

        for (int i = 0; i < strip.size(); i++) {
            double cardLeftWorld = i * (double) STRIDE;
            int screenX = (int) Math.round(centerX + (cardLeftWorld - currentWorldCenterX));
            if (screenX + CARD_W < viewLeft - 4 || screenX > viewLeft + viewW + 4) {
                continue;
            }
            renderRollCard(g, strip.get(i), screenX, cardY);
        }

        // Left & right vignette shadows inside viewport for depth
        g.fill(viewLeft, viewTop, viewLeft + 26, viewTop + viewH, 0x88080B10);
        g.fill(viewLeft + viewW - 26, viewTop, viewLeft + viewW, viewTop + viewH, 0x88080B10);

        g.disableScissor();

        // Iconic CS2 center golden/red indicator needle
        g.fill(centerX - 1, viewTop - 6, centerX + 1, viewTop + viewH + 6, 0xFFFFD147);
        // Top & bottom indicator triangles (pixel stepped)
        for (int row = 0; row < 6; row++) {
            int half = 6 - row;
            g.fill(centerX - half, viewTop - 6 + row, centerX + half, viewTop - 5 + row, 0xFFFFD147);
            g.fill(centerX - half, viewTop + viewH + 5 - row, centerX + half, viewTop + viewH + 6 - row, 0xFFFFD147);
        }

        // Subtle progress bar beneath roller
        int barW = Math.min(260, viewW - 20);
        int barX = centerX - barW / 2;
        int barY = viewTop + viewH + 12;
        g.fill(barX, barY, barX + barW, barY + 3, 0xFF1F2735);
        g.fill(barX, barY, barX + (int) (barW * t), barY + 3, 0xFF000000 | payload.accentColor());
    }

    private void renderRollCard(GuiGraphics g, CaseRoller.RollCard card, int x, int y) {
        CS2Rarity rarity = card.rarity();
        if (rarity.isGold()) {
            // Iconic CS2 Golden ★ Mystery Card during rolling
            g.fill(x, y, x + CARD_W, y + CARD_H, 0xFF2B2312);
            g.fillGradient(x, y, x + CARD_W, y + CARD_H - 5, 0x38FFD700, 0x77B8860B);
            g.fill(x, y + CARD_H - 5, x + CARD_W, y + CARD_H, CS2Rarity.EXCEEDINGLY_RARE.getArgbColor());
            g.renderOutline(x, y, CARD_W, CARD_H, 0xFFFFD700);

            // Native 1:1 32x32 star texture for razor-sharp rendering
            g.blit(GOLD_STAR_ICON, x + (CARD_W - 32) / 2, y + 18, 0, 0, 32, 32, 32, 32);
            g.drawCenteredString(this.font, Component.translatable("rarity.cs2cases.gold_mystery"),
                    x + CARD_W / 2, y + CARD_H - 22, 0xFFD700);
            return;
        }

        g.fill(x, y, x + CARD_W, y + CARD_H, 0xFF1A212E);
        int glow = (0x55 << 24) | rarity.getRgbColor();
        g.fillGradient(x, y + CARD_H - 42, x + CARD_W, y + CARD_H - 5, 0x00000000, glow);
        g.fill(x, y + CARD_H - 5, x + CARD_W, y + CARD_H, rarity.getArgbColor());
        g.renderOutline(x, y, CARD_W, CARD_H, 0xFF2B3648);

        // Scaled exact 2x item icon at integer coordinates
        g.pose().pushPose();
        g.pose().translate(x + (CARD_W - 32) / 2, y + 16, 0);
        g.pose().scale(2.0f, 2.0f, 1.0f);
        g.renderItem(card.displayStack(), 0, 0);
        g.pose().popPose();

        // StatTrak™ tag top-left
        if (card.statTrak()) {
            g.drawString(this.font, "ST™", x + 4, y + 4, CS2ItemAttributes.STATTRAK_COLOR, true);
        }
        // Quantity badge top-right
        if (card.quantity() > 1) {
            String qty = "x" + card.quantity();
            g.drawString(this.font, qty, x + CARD_W - this.font.width(qty) - 4, y + 4, 0xFFFFFF, true);
        }

        // Item name clipped
        String name = this.font.plainSubstrByWidth(card.displayStack().getHoverName().getString(), CARD_W - 8);
        g.drawCenteredString(this.font, name, x + CARD_W / 2, y + CARD_H - 18, 0xF0F4FA);
    }

    private void renderRevealStage(GuiGraphics g, long sinceRevealMs) {
        int centerX = this.width / 2;
        int centerY = this.height / 2 - 12;

        CS2ItemAttributes attrs = payload.winAttributes();
        CS2Rarity rarity = attrs.rarity();
        CaseRoller.RollCard winCard = payload.strip().get(payload.winIndex());
        ItemStack winStack = winCard.displayStack();

        // Smooth pop-in scale (0.4 -> 1.0 over 320ms)
        float popT = Math.min(1.0f, sinceRevealMs / 320.0f);
        float easePop = 1.0f - (1.0f - popT) * (1.0f - popT) * (1.0f - popT);

        // Pulsing rarity aura
        float pulse = (float) (0.75 + 0.25 * Math.sin(sinceRevealMs / 240.0));
        int auraAlpha = Math.min(150, (int) ((rarity.isGold() ? 130 : 85) * pulse * easePop));
        int auraColor = (auraAlpha << 24) | rarity.getRgbColor();

        int boxW = 280;
        int boxH = 162;
        int boxLeft = centerX - boxW / 2;
        int boxTop = centerY - boxH / 2;

        g.fill(boxLeft, boxTop, boxLeft + boxW, boxTop + boxH, 0xF0131822);
        g.fillGradient(boxLeft, boxTop, boxLeft + boxW, boxTop + boxH, auraColor, 0x00131822);
        g.fill(boxLeft, boxTop, boxLeft + boxW, boxTop + 3, rarity.getArgbColor());
        g.fill(boxLeft, boxTop + boxH - 3, boxLeft + boxW, boxTop + boxH, rarity.getArgbColor());
        g.renderOutline(boxLeft, boxTop, boxW, boxH, rarity.getArgbColor());

        // Top rarity banner
        MutableComponent banner = Component.empty();
        if (rarity.isGold()) {
            banner.append(Component.literal("★ ").withColor(0xFFD700));
        }
        banner.append(rarity.getDisplayName());
        g.drawCenteredString(this.font, banner, centerX, boxTop + 10, 0xFFFFFF);

        // 3x crisp integer-snapped revealed item showcase
        float itemScale = popT >= 1.0f ? 3.0f : (3.0f * easePop);
        int itemDrawX = Math.round(centerX - (8.0f * itemScale));
        int itemDrawY = Math.round(centerY - 26.0f - (8.0f * itemScale) + 18.0f);
        g.pose().pushPose();
        g.pose().translate(itemDrawX, itemDrawY, 0);
        g.pose().scale(itemScale, itemScale, 1.0f);
        g.renderItem(winStack, 0, 0);
        g.pose().popPose();

        // Winning item full title
        MutableComponent title = Component.empty();
        if (rarity.isGold()) {
            title.append(Component.literal("★ ").withColor(0xFFD700));
        }
        if (attrs.statTrak()) {
            title.append(Component.literal("StatTrak™ ").withColor(CS2ItemAttributes.STATTRAK_COLOR));
        }
        title.append(winStack.getHoverName().copy().withColor(rarity.getRgbColor()));
        if (payload.winQuantity() > 1) {
            title.append(Component.literal("  x" + payload.winQuantity()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        }
        g.drawCenteredString(this.font, title, centerX, centerY + 24, 0xFFFFFF);

        // Wear & Float details (no cluttering pattern seed)
        int infoY = centerY + 40;
        if (attrs.hasWear()) {
            CS2WearGrade grade = attrs.wearGrade();
            Component wearText = Component.translatable(
                    "tooltip.cs2cases.wear_exterior",
                    grade.getDisplayName(),
                    Component.literal(attrs.formattedFloat()).withStyle(ChatFormatting.GRAY)
            );
            g.drawCenteredString(this.font, wearText, centerX, infoY, 0xCCCCCC);
            g.drawCenteredString(this.font, CS2TooltipHelper.buildWearBar(attrs.wearFloat()), centerX, infoY + 14, 0xFFFFFF);
        } else if (attrs.statTrak()) {
            g.drawCenteredString(this.font,
                    Component.translatable("tooltip.cs2cases.stattrak_kills", 0).withColor(CS2ItemAttributes.STATTRAK_COLOR),
                    centerX, infoY + 8, CS2ItemAttributes.STATTRAK_COLOR);
        }

        // Origin case footer
        g.drawCenteredString(this.font,
                Component.translatable("tooltip.cs2cases.origin_case", payload.caseDisplayName()).withStyle(ChatFormatting.DARK_GRAY),
                centerX, boxTop + boxH - 14, 0x777777);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
