package com.cs2cases.platform;

import com.cs2cases.network.StartCaseRollPayload;
import net.minecraft.world.InteractionHand;

/**
 * Safe client-side callback bridge registered only on the physical client.
 * Prevents any client classloading on dedicated servers.
 */
public final class ClientBridge {
    public interface Handler {
        void openCasePreview(String caseId, InteractionHand hand);
        void openCaseRoll(StartCaseRollPayload payload);
        void onCasesSynced();
    }

    private static Handler handler;

    private ClientBridge() {
    }

    public static void register(Handler clientHandler) {
        handler = clientHandler;
    }

    public static void openCasePreview(String caseId, InteractionHand hand) {
        if (handler != null) {
            handler.openCasePreview(caseId, hand);
        }
    }

    public static void openCaseRoll(StartCaseRollPayload payload) {
        if (handler != null) {
            handler.openCaseRoll(payload);
        }
    }

    public static void onCasesSynced() {
        if (handler != null) {
            handler.onCasesSynced();
        }
    }
}
