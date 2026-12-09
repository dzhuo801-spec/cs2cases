package com.cs2cases.client.screen;

import com.cs2cases.config.CaseDefinition;
import com.cs2cases.config.CaseEntry;
import com.cs2cases.config.CaseManager;
import com.cs2cases.menu.CaseEditorMenu;
import com.cs2cases.network.DeleteCaseDefinitionPayload;
import com.cs2cases.network.GiveCaseItemPayload;
import com.cs2cases.network.SaveCaseDefinitionPayload;
import com.cs2cases.platform.Services;
import com.cs2cases.rarity.CS2Rarity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * OP In-Game Visual Case & Drop Pool Editor.
 * Click ANY vanilla or modded item in the player's inventory below to clone it directly
 * (with full enchantments and DataComponents) into the case prize pool.
 */
public class CaseEditorScreen extends AbstractContainerScreen<CaseEditorMenu> {
    private static final int LIST_X = 8;
    private static final int LIST_Y = 56;
    private static final int LIST_W = 176;
    private static final int LIST_H = 100;
    private static final int ROW_H = 24;
    private static final int VISIBLE_ROWS = 4;

    private List<CaseDefinition> knownCases = new ArrayList<>();
    private int currentCaseIndex = 0;

    // Editable state for current case
    private String editCaseId = "custom_case";
    private String editDisplayName = "Custom Weapon Case";
    private String editDescription = "";
    private int editAccentColor = 0xE5A93B;
    private boolean editRequiresKey = true;
    private String editKeyId = "";
    private String editKeyDisplayName = "";
    private boolean editAllowUniversalKey = true;
    private double editMobDropChance = 0.03;
    private double editBossDropChance = 0.50;
    private double editKeyMobDropChance = 0.015;
    private final List<CaseEntry> editEntries = new ArrayList<>();

    private int selectedEntryIndex = -1;
    private int listScroll = 0;
    private boolean replaceItemMode = false;

    // Top metadata widgets
    private EditBox caseIdBox;
    private EditBox caseNameBox;
    private EditBox keyIdBox;
    private EditBox mobDropBox;
    private Button requiresKeyBtn;
    private Button universalKeyBtn;

    // Entry inspector widgets
    private Button rarityBtn;
    private Button wearToggleBtn;
    private Button replaceModeBtn;
    private Button deleteEntryBtn;
    private EditBox minCountBox;
    private EditBox maxCountBox;
    private EditBox weightBox;
    private EditBox minFloatBox;
    private EditBox maxFloatBox;
    private EditBox statTrakBox;

    private boolean suppressFieldCallbacks = false;

    public CaseEditorScreen(CaseEditorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = CaseEditorMenu.GUI_WIDTH;
        this.imageHeight = CaseEditorMenu.GUI_HEIGHT;
        loadKnownCases(menu.getInitialCaseId());
    }

    private void loadKnownCases(String preferredId) {
        this.knownCases = new ArrayList<>(CaseManager.getAllClientCases());
        if (knownCases.isEmpty()) {
            createNewDraftCase();
            return;
        }
        int targetIdx = 0;
        if (preferredId != null && !preferredId.isBlank()) {
            String sanitized = CaseManager.sanitizeId(preferredId);
            for (int i = 0; i < knownCases.size(); i++) {
                if (knownCases.get(i).id().equals(sanitized)) {
                    targetIdx = i;
                    break;
                }
            }
        }
        this.currentCaseIndex = targetIdx;
        loadFromDefinition(knownCases.get(targetIdx));
    }

    private void createNewDraftCase() {
        String id = "custom_case_" + (knownCases.size() + 1);
        this.editCaseId = id;
        this.editDisplayName = "Custom Case #" + (knownCases.size() + 1);
        this.editDescription = "Custom CS2 Weapon Case";
        this.editAccentColor = 0xE5A93B;
        this.editRequiresKey = true;
        this.editKeyId = id + "_key";
        this.editKeyDisplayName = this.editDisplayName + " Key";
        this.editAllowUniversalKey = true;
        this.editMobDropChance = 0.03;
        this.editBossDropChance = 0.50;
        this.editKeyMobDropChance = 0.015;
        this.editEntries.clear();
        this.selectedEntryIndex = -1;
        this.listScroll = 0;
        this.replaceItemMode = false;
        syncWidgetsFromState();
    }

    private void loadFromDefinition(CaseDefinition def) {
        this.editCaseId = def.id();
        this.editDisplayName = def.displayName();
        this.editDescription = def.description();
        this.editAccentColor = def.accentColor();
        this.editRequiresKey = def.requiresKey();
        this.editKeyId = def.requiredKeyId();
        this.editKeyDisplayName = def.keyDisplayName();
        this.editAllowUniversalKey = def.allowUniversalKey();
        this.editMobDropChance = def.mobDropChance();
        this.editBossDropChance = def.bossDropChance();
        this.editKeyMobDropChance = def.keyMobDropChance();
        this.editEntries.clear();
        this.editEntries.addAll(def.entries());
        this.selectedEntryIndex = editEntries.isEmpty() ? -1 : 0;
        this.listScroll = 0;
        this.replaceItemMode = false;
        syncWidgetsFromState();
    }

    @Override
    protected void init() {
        super.init();
        int x = this.leftPos;
        int y = this.topPos;

        // Top toolbar: case switcher + New + Delete | Save + Give Case + Give Key
        this.addRenderableWidget(Button.builder(Component.literal("<"), b -> switchCase(-1))
                .bounds(x + 8, y + 6, 16, 16).build());
        this.addRenderableWidget(Button.builder(Component.literal(">"), b -> switchCase(1))
                .bounds(x + 114, y + 6, 16, 16).build());
        this.addRenderableWidget(Button.builder(Component.translatable("button.cs2cases.new_case"), b -> createNewDraftCase())
                .bounds(x + 134, y + 6, 42, 16).build());
        this.addRenderableWidget(Button.builder(Component.translatable("button.cs2cases.delete_case"), b -> onDeleteCase())
                .bounds(x + 179, y + 6, 36, 16).build());

        this.addRenderableWidget(Button.builder(Component.translatable("button.cs2cases.save_sync"), b -> onSaveAndSync())
                .bounds(x + 224, y + 6, 76, 16).build());
        this.addRenderableWidget(Button.builder(Component.translatable("button.cs2cases.give_case_short"), b ->
                Services.PLATFORM.sendToServer(new GiveCaseItemPayload(CaseManager.sanitizeId(editCaseId), false)))
                .bounds(x + 303, y + 6, 34, 16).build());
        this.addRenderableWidget(Button.builder(Component.translatable("button.cs2cases.give_key_short"), b ->
                Services.PLATFORM.sendToServer(new GiveCaseItemPayload(CaseManager.sanitizeId(editCaseId), true)))
                .bounds(x + 340, y + 6, 32, 16).build());

        // Case Metadata Row (y + 30)
        this.caseIdBox = new EditBox(this.font, x + 8, y + 32, 68, 14, Component.literal("ID"));
        this.caseIdBox.setMaxLength(40);
        this.caseIdBox.setResponder(val -> {
            if (!suppressFieldCallbacks) editCaseId = val;
        });
        this.addRenderableWidget(caseIdBox);

        this.caseNameBox = new EditBox(this.font, x + 80, y + 32, 86, 14, Component.literal("Name"));
        this.caseNameBox.setMaxLength(64);
        this.caseNameBox.setResponder(val -> {
            if (!suppressFieldCallbacks) editDisplayName = val;
        });
        this.addRenderableWidget(caseNameBox);

        this.requiresKeyBtn = this.addRenderableWidget(Button.builder(Component.empty(), b -> {
            editRequiresKey = !editRequiresKey;
            syncWidgetsFromState();
        }).bounds(x + 170, y + 31, 56, 16).build());

        this.keyIdBox = new EditBox(this.font, x + 230, y + 32, 58, 14, Component.literal("Key ID"));
        this.keyIdBox.setMaxLength(40);
        this.keyIdBox.setResponder(val -> {
            if (!suppressFieldCallbacks) editKeyId = val;
        });
        this.addRenderableWidget(keyIdBox);

        this.universalKeyBtn = this.addRenderableWidget(Button.builder(Component.empty(), b -> {
            editAllowUniversalKey = !editAllowUniversalKey;
            syncWidgetsFromState();
        }).bounds(x + 292, y + 31, 44, 16).build());

        this.mobDropBox = new EditBox(this.font, x + 339, y + 32, 33, 14, Component.literal("Drop"));
        this.mobDropBox.setMaxLength(8);
        this.mobDropBox.setResponder(val -> {
            if (!suppressFieldCallbacks) {
                double parsed = parseDoubleOr(val, editMobDropChance);
                editMobDropChance = Math.max(0.0, Math.min(1.0, parsed));
            }
        });
        this.addRenderableWidget(mobDropBox);

        // Right Entry Inspector (x + 190 .. x + 372, y + 56 .. y + 156)
        int rx = x + 192;
        this.replaceModeBtn = this.addRenderableWidget(Button.builder(Component.empty(), b -> {
            replaceItemMode = !replaceItemMode;
            syncWidgetsFromState();
        }).bounds(rx + 96, y + 58, 44, 15).build());

        this.deleteEntryBtn = this.addRenderableWidget(Button.builder(Component.translatable("button.cs2cases.remove_entry"), b -> onDeleteSelectedEntry())
                .bounds(rx + 143, y + 58, 35, 15).build());

        this.rarityBtn = this.addRenderableWidget(Button.builder(Component.empty(), b -> {
            CaseEntry cur = getSelectedEntry();
            if (cur != null) {
                setSelectedEntry(cur.withRarity(cur.rarity().next()));
            }
        }).bounds(rx, y + 77, 178, 16).build());

        // Min count, Max count, Weight
        this.minCountBox = new EditBox(this.font, rx, y + 104, 46, 14, Component.literal("Min"));
        this.minCountBox.setResponder(v -> applyNumbersToSelected());
        this.addRenderableWidget(minCountBox);

        this.maxCountBox = new EditBox(this.font, rx + 52, y + 104, 46, 14, Component.literal("Max"));
        this.maxCountBox.setResponder(v -> applyNumbersToSelected());
        this.addRenderableWidget(maxCountBox);

        this.weightBox = new EditBox(this.font, rx + 104, y + 104, 74, 14, Component.literal("Weight"));
        this.weightBox.setResponder(v -> applyNumbersToSelected());
        this.addRenderableWidget(weightBox);

        // Wear toggle + Min Float + Max Float + StatTrak chance
        this.wearToggleBtn = this.addRenderableWidget(Button.builder(Component.empty(), b -> {
            CaseEntry cur = getSelectedEntry();
            if (cur != null) {
                setSelectedEntry(cur.withWear(!cur.wearEnabled(), cur.minFloat(), cur.maxFloat()));
            }
        }).bounds(rx, y + 130, 52, 16).build());

        this.minFloatBox = new EditBox(this.font, rx + 56, y + 131, 36, 14, Component.literal("MinF"));
        this.minFloatBox.setResponder(v -> applyNumbersToSelected());
        this.addRenderableWidget(minFloatBox);

        this.maxFloatBox = new EditBox(this.font, rx + 96, y + 131, 36, 14, Component.literal("MaxF"));
        this.maxFloatBox.setResponder(v -> applyNumbersToSelected());
        this.addRenderableWidget(maxFloatBox);

        this.statTrakBox = new EditBox(this.font, rx + 138, y + 131, 40, 14, Component.literal("ST"));
        this.statTrakBox.setResponder(v -> applyNumbersToSelected());
        this.addRenderableWidget(statTrakBox);

        syncWidgetsFromState();
    }

    private void switchCase(int delta) {
        if (knownCases.isEmpty()) {
            return;
        }
        currentCaseIndex = (currentCaseIndex + delta + knownCases.size()) % knownCases.size();
        loadFromDefinition(knownCases.get(currentCaseIndex));
    }

    private CaseEntry getSelectedEntry() {
        if (selectedEntryIndex < 0 || selectedEntryIndex >= editEntries.size()) {
            return null;
        }
        return editEntries.get(selectedEntryIndex);
    }

    private void setSelectedEntry(CaseEntry updated) {
        if (selectedEntryIndex >= 0 && selectedEntryIndex < editEntries.size()) {
            editEntries.set(selectedEntryIndex, updated);
            syncWidgetsFromState();
        }
    }

    private void onDeleteSelectedEntry() {
        if (selectedEntryIndex >= 0 && selectedEntryIndex < editEntries.size()) {
            editEntries.remove(selectedEntryIndex);
            if (editEntries.isEmpty()) {
                selectedEntryIndex = -1;
            } else {
                selectedEntryIndex = Math.min(selectedEntryIndex, editEntries.size() - 1);
            }
            clampScroll();
            syncWidgetsFromState();
        }
    }

    private void applyNumbersToSelected() {
        if (suppressFieldCallbacks) {
            return;
        }
        CaseEntry cur = getSelectedEntry();
        if (cur == null) {
            return;
        }
        int minC = parseIntOr(minCountBox.getValue(), cur.minCount());
        int maxC = parseIntOr(maxCountBox.getValue(), cur.maxCount());
        double weight = parseDoubleOr(weightBox.getValue(), cur.weight());
        float minF = parseFloatOr(minFloatBox.getValue(), cur.minFloat());
        float maxF = parseFloatOr(maxFloatBox.getValue(), cur.maxFloat());
        double stChance = parseDoubleOr(statTrakBox.getValue(), cur.statTrakChance());

        CaseEntry updated = new CaseEntry(
                cur.item(),
                Math.max(1, minC),
                Math.max(Math.max(1, minC), maxC),
                weight > 0 ? weight : cur.weight(),
                cur.rarity(),
                cur.wearEnabled(),
                Math.max(0.0f, Math.min(1.0f, minF)),
                Math.max(Math.max(0.0f, Math.min(1.0f, minF)), Math.min(1.0f, maxF)),
                Math.max(0.0, Math.min(1.0, stChance))
        );
        editEntries.set(selectedEntryIndex, updated);
    }

    private void syncWidgetsFromState() {
        if (caseIdBox == null) {
            return;
        }
        suppressFieldCallbacks = true;
        try {
            caseIdBox.setValue(editCaseId);
            caseNameBox.setValue(editDisplayName);
            keyIdBox.setValue(editKeyId);
            keyIdBox.setEditable(editRequiresKey);
            requiresKeyBtn.setMessage(Component.translatable(
                    editRequiresKey ? "button.cs2cases.key_on" : "button.cs2cases.key_off"
            ));
            universalKeyBtn.active = editRequiresKey;
            universalKeyBtn.setMessage(Component.translatable(
                    editAllowUniversalKey ? "button.cs2cases.universal_on" : "button.cs2cases.universal_off"
            ));
            mobDropBox.setValue(formatCleanDouble(editMobDropChance));

            CaseEntry sel = getSelectedEntry();
            boolean hasSel = sel != null;
            rarityBtn.active = hasSel;
            wearToggleBtn.active = hasSel;
            deleteEntryBtn.active = hasSel;
            replaceModeBtn.active = hasSel;
            replaceModeBtn.setMessage(Component.translatable(
                    replaceItemMode ? "button.cs2cases.replace_on" : "button.cs2cases.replace_off"
            ));

            minCountBox.setEditable(hasSel);
            maxCountBox.setEditable(hasSel);
            weightBox.setEditable(hasSel);
            minFloatBox.setEditable(hasSel && sel.wearEnabled());
            maxFloatBox.setEditable(hasSel && sel.wearEnabled());
            statTrakBox.setEditable(hasSel);

            if (hasSel) {
                rarityBtn.setMessage(Component.translatable("button.cs2cases.rarity_label", sel.rarity().getDisplayName()));
                wearToggleBtn.setMessage(Component.translatable(
                        sel.wearEnabled() ? "button.cs2cases.wear_on" : "button.cs2cases.wear_off"
                ));
                minCountBox.setValue(String.valueOf(sel.minCount()));
                maxCountBox.setValue(String.valueOf(sel.maxCount()));
                weightBox.setValue(formatCleanDouble(sel.weight()));
                minFloatBox.setValue(formatCleanFloat(sel.minFloat()));
                maxFloatBox.setValue(formatCleanFloat(sel.maxFloat()));
                statTrakBox.setValue(formatCleanDouble(sel.statTrakChance()));
            } else {
                rarityBtn.setMessage(Component.translatable("screen.cs2cases.editor.select_entry"));
                wearToggleBtn.setMessage(Component.translatable("button.cs2cases.wear_off"));
                minCountBox.setValue("");
                maxCountBox.setValue("");
                weightBox.setValue("");
                minFloatBox.setValue("");
                maxFloatBox.setValue("");
                statTrakBox.setValue("");
            }
        } finally {
            suppressFieldCallbacks = false;
        }
    }

    private void onSaveAndSync() {
        applyNumbersToSelected();
        String sanitizedId = CaseManager.sanitizeId(editCaseId);
        editCaseId = sanitizedId;
        String keyDisplay = editKeyDisplayName.isBlank() ? (editDisplayName + " Key") : editKeyDisplayName;
        CaseDefinition def = new CaseDefinition(
                sanitizedId,
                editDisplayName,
                editDescription,
                editAccentColor,
                editRequiresKey,
                editRequiresKey ? editKeyId : "",
                keyDisplay,
                editAllowUniversalKey,
                editMobDropChance,
                editBossDropChance,
                editKeyMobDropChance,
                new ArrayList<>(editEntries)
        );
        Services.PLATFORM.sendToServer(new SaveCaseDefinitionPayload(def));

        // Update local list optimistically so switcher reflects it right away
        boolean updated = false;
        for (int i = 0; i < knownCases.size(); i++) {
            if (knownCases.get(i).id().equals(def.id())) {
                knownCases.set(i, def);
                currentCaseIndex = i;
                updated = true;
                break;
            }
        }
        if (!updated) {
            knownCases.add(def);
            currentCaseIndex = knownCases.size() - 1;
        }
        syncWidgetsFromState();
    }

    private void onDeleteCase() {
        String id = CaseManager.sanitizeId(editCaseId);
        Services.PLATFORM.sendToServer(new DeleteCaseDefinitionPayload(id));
        knownCases.removeIf(c -> c.id().equals(id));
        if (knownCases.isEmpty()) {
            createNewDraftCase();
        } else {
            currentCaseIndex = Math.min(currentCaseIndex, knownCases.size() - 1);
            loadFromDefinition(knownCases.get(currentCaseIndex));
        }
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int mouseButton, ClickType type) {
        // Intercept clicks on player inventory slots to add/replace items without moving them!
        if (slot != null && slot.hasItem()) {
            ItemStack clickedCopy = slot.getItem().copyWithCount(1);
            if (replaceItemMode && selectedEntryIndex >= 0 && selectedEntryIndex < editEntries.size()) {
                CaseEntry cur = editEntries.get(selectedEntryIndex);
                editEntries.set(selectedEntryIndex, cur.withItem(clickedCopy));
                replaceItemMode = false;
                syncWidgetsFromState();
            } else {
                CaseEntry added = new CaseEntry(
                        clickedCopy,
                        1,
                        1,
                        10.0,
                        CS2Rarity.MIL_SPEC,
                        true,
                        0.0f,
                        1.0f,
                        0.10
                );
                editEntries.add(added);
                selectedEntryIndex = editEntries.size() - 1;
                scrollToSelected();
                syncWidgetsFromState();
            }
        }
    }

    private void scrollToSelected() {
        if (selectedEntryIndex < listScroll) {
            listScroll = Math.max(0, selectedEntryIndex);
        } else if (selectedEntryIndex >= listScroll + VISIBLE_ROWS) {
            listScroll = selectedEntryIndex - VISIBLE_ROWS + 1;
        }
        clampScroll();
    }

    private void clampScroll() {
        int max = Math.max(0, editEntries.size() - VISIBLE_ROWS);
        listScroll = Math.max(0, Math.min(listScroll, max));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int lx = this.leftPos + LIST_X;
        int ly = this.topPos + LIST_Y;
        if (mouseX >= lx && mouseX < lx + LIST_W && mouseY >= ly && mouseY < ly + LIST_H) {
            int row = (int) ((mouseY - ly - 2) / ROW_H);
            int idx = listScroll + row;
            if (idx >= 0 && idx < editEntries.size()) {
                selectedEntryIndex = idx;
                replaceItemMode = false;
                syncWidgetsFromState();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int lx = this.leftPos + LIST_X;
        int ly = this.topPos + LIST_Y;
        if (mouseX >= lx && mouseX < lx + LIST_W && mouseY >= ly && mouseY < ly + LIST_H) {
            listScroll -= (int) Math.signum(scrollY);
            clampScroll();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        // Prevent inventory key (E) from closing screen while typing into any EditBox
        if (this.getFocused() instanceof EditBox box && box.isFocused()) {
            if (box.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
            if (this.minecraft != null && this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        // Main dark CS2 editor container
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xF0151B25);
        g.fill(x, y, x + imageWidth, y + 2, 0xFF000000 | editAccentColor);
        g.renderOutline(x, y, imageWidth, imageHeight, 0xFF2D394C);

        // Current case indicator pill between < and >
        g.fill(x + 26, y + 6, x + 112, y + 22, 0xFF1F2837);
        String idClip = this.font.plainSubstrByWidth(editCaseId, 80);
        g.drawCenteredString(this.font, idClip, x + 69, y + 10, 0xFFD966);

        // Metadata field captions
        g.drawString(this.font, Component.translatable("screen.cs2cases.editor.case_id"), x + 8, y + 23, 0x8F9CB0, false);
        g.drawString(this.font, Component.translatable("screen.cs2cases.editor.case_name"), x + 80, y + 23, 0x8F9CB0, false);
        g.drawString(this.font, Component.translatable("screen.cs2cases.editor.key_id"), x + 230, y + 23, 0x8F9CB0, false);
        g.drawString(this.font, Component.translatable("screen.cs2cases.editor.mob_drop"), x + 339, y + 23, 0x55FF7F, false);

        // Prize pool list background
        int lx = x + LIST_X;
        int ly = y + LIST_Y;
        g.fill(lx, ly, lx + LIST_W, ly + LIST_H, 0xFF0E131B);
        g.renderOutline(lx, ly, LIST_W, LIST_H, 0xFF2B3548);

        double totalWeight = 0.0;
        for (CaseEntry entry : editEntries) {
            totalWeight += entry.weight();
        }

        if (editEntries.isEmpty()) {
            g.drawCenteredString(this.font, Component.translatable("screen.cs2cases.editor.empty_pool"),
                    lx + LIST_W / 2, ly + LIST_H / 2 - 4, 0x7A869A);
        } else {
            for (int r = 0; r < VISIBLE_ROWS; r++) {
                int idx = listScroll + r;
                if (idx >= editEntries.size()) {
                    break;
                }
                CaseEntry entry = editEntries.get(idx);
                int ry = ly + 2 + r * ROW_H;
                boolean selected = idx == selectedEntryIndex;
                g.fill(lx + 2, ry, lx + LIST_W - 2, ry + ROW_H - 2, selected ? 0xFF28354A : 0xFF171E2B);
                g.fill(lx + 2, ry, lx + 5, ry + ROW_H - 2, entry.rarity().getArgbColor());

                g.renderItem(entry.displayStack(), lx + 8, ry + 3);
                String name = this.font.plainSubstrByWidth(entry.displayStack().getHoverName().getString(), 88);
                g.drawString(this.font, name, lx + 27, ry + 3, 0xEAEFF7, false);

                double pct = totalWeight > 0 ? (entry.weight() / totalWeight) * 100.0 : 0.0;
                String sub = String.format(Locale.ROOT, "x%d-%d  %.2f%%", entry.minCount(), entry.maxCount(), pct);
                g.drawString(this.font, sub, lx + 27, ry + 13, entry.rarity().getRgbColor(), false);
            }
        }

        // Right Inspector box
        int rx = x + 188;
        g.fill(rx, ly, x + imageWidth - 8, ly + LIST_H, 0xFF101620);
        g.renderOutline(rx, ly, imageWidth - 196, LIST_H, 0xFF2B3548);

        CaseEntry sel = getSelectedEntry();
        if (sel != null) {
            g.renderItem(sel.displayStack(), rx + 4, ly + 2);
            String titleClip = this.font.plainSubstrByWidth(sel.displayStack().getHoverName().getString(), 72);
            g.drawString(this.font, titleClip, rx + 22, ly + 6, sel.rarity().getRgbColor(), false);
        }

        // Inspector field labels
        g.drawString(this.font, Component.translatable("screen.cs2cases.editor.min"), x + 192, y + 95, 0x8F9CB0, false);
        g.drawString(this.font, Component.translatable("screen.cs2cases.editor.max"), x + 244, y + 95, 0x8F9CB0, false);
        String pctHint = "";
        if (sel != null && totalWeight > 0) {
            pctHint = String.format(Locale.ROOT, " (%.2f%%)", (sel.weight() / totalWeight) * 100.0);
        }
        g.drawString(this.font, Component.translatable("screen.cs2cases.editor.weight").getString() + pctHint,
                x + 296, y + 95, 0x55E0FF, false);

        g.drawString(this.font, Component.translatable("screen.cs2cases.editor.wear_min"), x + 248, y + 122, 0x8F9CB0, false);
        g.drawString(this.font, Component.translatable("screen.cs2cases.editor.wear_max"), x + 288, y + 122, 0x8F9CB0, false);
        g.drawString(this.font, "ST%", x + 330, y + 122, 0xCF6A32, false);

        // Player Inventory Picker Backdrop
        int invBgX = x + CaseEditorMenu.INV_START_X - 4;
        int invBgY = y + CaseEditorMenu.INV_START_Y - 4;
        g.fill(invBgX, invBgY, invBgX + 9 * 18 + 6, invBgY + 82, 0xFF0E131B);
        g.renderOutline(invBgX, invBgY, 9 * 18 + 6, 82, 0xFF2B3548);
        for (Slot slot : this.menu.slots) {
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF1F2736);
            g.renderOutline(x + slot.x - 1, y + slot.y - 1, 18, 18, 0xFF323E54);
        }

        // Helper hint on bottom-left
        g.drawWordWrap(this.font,
                Component.translatable(replaceItemMode ? "screen.cs2cases.editor.hint_replace" : "screen.cs2cases.editor.hint_pick")
                        .withStyle(replaceItemMode ? ChatFormatting.GOLD : ChatFormatting.GRAY),
                x + 8, y + 164, 96, 0xAAAAAA);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // Handled cleanly in renderBg so default vanilla labels don't overlap our custom layout
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
        // Disabled so the visual editor stays crisp in all modpacks & shader setups.
    }

    @Override
    public void renderTransparentBackground(GuiGraphics g) {
        g.fill(0, 0, this.width, this.height, 0xB80A0E15);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }

    private static int parseIntOr(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static double parseDoubleOr(String s, double fallback) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static float parseFloatOr(String s, float fallback) {
        try {
            return Float.parseFloat(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String formatCleanDouble(double val) {
        if (val == (long) val) {
            return String.format(Locale.ROOT, "%d", (long) val);
        }
        return String.format(Locale.ROOT, "%.4f", val).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private static String formatCleanFloat(float val) {
        return String.format(Locale.ROOT, "%.2f", val);
    }
}
