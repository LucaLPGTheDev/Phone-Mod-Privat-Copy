package dev.lucalpg.phonemod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.ArrayDeque;
import java.util.Deque;

/** Client-side presentation for messages delivered by the phone messaging service. */
public final class PhoneNotifications {
    private static final Deque<Notice> NOTICES = new ArrayDeque<>();
    private static long visibleUntil;
    private static Notice latest;
    private static int unread;

    private record Notice(String sender, String message, long receivedAt) {}

    private PhoneNotifications() {}

    /** Call on the Minecraft client thread when a real message packet is received. */
    public static void receiveMessage(String sender, String message) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.isOnThread() == false) {
            if (client != null) client.execute(() -> receiveMessage(sender, message));
            return;
        }
        String safeSender = sender == null || sender.isBlank() ? "Unknown" : sender;
        String safeMessage = message == null ? "" : message;
        Notice notice = new Notice(safeSender, safeMessage, System.currentTimeMillis());
        latest = notice;
        NOTICES.addLast(notice);
        while (NOTICES.size() > 5) NOTICES.removeFirst();
        unread++;
        visibleUntil = System.currentTimeMillis() + 5000L;
    }

    /** Call when the player opens/reads the messages app. */
    public static void markRead() {
        unread = 0;
    }

    public static int getUnreadCount() { return unread; }
    public static String getLatestSender() { return latest == null ? "" : latest.sender(); }
    public static String getLatestMessage() { return latest == null ? "" : latest.message(); }

    public static void renderBanner(DrawContext context, MinecraftClient client) {
        if (latest == null || System.currentTimeMillis() > visibleUntil) return;
        int width = Math.min(260, client.getWindow().getScaledWidth() - 24);
        int x = (client.getWindow().getScaledWidth() - width) / 2;
        int y = 12;
        context.fill(x, y, x + width, y + 48, 0xEE171C28);
        context.fill(x, y, x + 3, y + 48, 0xFF4D8DFF);
        context.drawTextWithShadow(client.textRenderer,
                Text.literal("1 new message from " + latest.sender()), x + 11, y + 8, 0xFFFFFFFF);
        String preview = latest.message().replace('\n', ' ');
        if (preview.length() > 34) preview = preview.substring(0, 31) + "...";
        context.drawTextWithShadow(client.textRenderer, Text.literal(preview), x + 11, y + 27, 0xFFB9C4D8);
    }

    public static void renderPhoneNotice(DrawContext context, MinecraftClient client, int x, int y) {
        if (latest == null) return;
        context.fill(x + 8, y + 151, x + 104, y + 178, 0xFF29364A);
        String title = unread == 1 ? "1 new message" : unread + " new messages";
        context.drawTextWithShadow(client.textRenderer, Text.literal(title + " from"),
                x + 12, y + 154, 0xFF9FC4FF);
        String sender = latest.sender();
        if (sender.length() > 15) sender = sender.substring(0, 12) + "...";
        context.drawTextWithShadow(client.textRenderer, Text.literal(sender),
                x + 12, y + 166, 0xFFFFFFFF);
    }
}
