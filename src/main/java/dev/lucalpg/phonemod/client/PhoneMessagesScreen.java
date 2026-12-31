package dev.lucalpg.phonemod.client;

import dev.lucalpg.phonemod.network.PhoneMessagePackets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PhoneMessagesScreen extends Screen {
    private static final Map<UUID, String> PLAYERS = new LinkedHashMap<>();
    private static final Map<UUID, List<Message>> CONVERSATIONS = new HashMap<>();
    private static final Map<UUID, Long> TYPING_UNTIL = new HashMap<>();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm")
            .withZone(ZoneId.systemDefault());

    private UUID selectedPlayer;
    private TextFieldWidget composer;
    private int panelX, panelY, panelWidth, panelHeight, leftWidth;
    private long lastTypingPacket;

    private record Message(UUID sender, UUID recipient, String senderName, String text,
                           long timestamp, long readAt) {}

    public PhoneMessagesScreen() {
        super(Text.literal("Messages"));
    }

    public static void registerNetworking() {
        ClientPlayNetworking.registerGlobalReceiver(PhoneMessagePackets.Sync.ID, (payload, context) -> {
            try {
                int kind = payload.kind();
                UUID playerId = payload.playerUuid().isBlank() ? null : UUID.fromString(payload.playerUuid());
                if (kind == 6) {
                    PLAYERS.clear();
                } else if (kind == 0 && playerId != null) {
                    PLAYERS.put(playerId, payload.playerName());
                } else if (kind == 1 && playerId != null) {
                    CONVERSATIONS.put(playerId, new ArrayList<>());
                } else if (kind == 2) {
                    UUID sender = UUID.fromString(payload.playerUuid());
                    UUID recipient = UUID.fromString(payload.otherUuid());
                    UUID local = context.player().getUuid();
                    UUID other = sender.equals(local) ? recipient : sender;
                    List<Message> messages = CONVERSATIONS.computeIfAbsent(other, ignored -> new ArrayList<>());
                    Message message = new Message(sender, recipient, payload.playerName(),
                            payload.text(), payload.timestamp(), payload.readAt());
                    int existing = -1;
                    for (int i = 0; i < messages.size(); i++) {
                        Message old = messages.get(i);
                        if (old.sender().equals(sender) && old.timestamp() == message.timestamp()) {
                            existing = i;
                            break;
                        }
                    }
                    if (existing >= 0) messages.set(existing, message);
                    else messages.add(message);
                    messages.sort(Comparator.comparingLong(Message::timestamp));
                    if (!sender.equals(local) && !(context.client().currentScreen instanceof PhoneMessagesScreen)) {
                        PhoneNotifications.receiveMessage(payload.playerName(), payload.text());
                    }
                } else if (kind == 4 && playerId != null) {
                    TYPING_UNTIL.put(playerId, Util.getMeasuringTimeMs() + 2200L);
                }
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed server data rather than breaking the client UI.
            }
        });
    }

    @Override
    protected void init() {
        panelWidth = Math.min(680, Math.max(280, width - 24));
        panelHeight = Math.min(430, Math.max(240, height - 24));
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        leftWidth = Math.min(180, panelWidth / 3);

        composer = new TextFieldWidget(textRenderer, panelX + leftWidth + 18,
                panelY + panelHeight - 48, Math.max(90, panelWidth - leftWidth - 112), 24,
                Text.literal("Message"));
        composer.setMaxLength(256);
        composer.setPlaceholder(Text.literal("Write a message…"));
        composer.setChangedListener(value -> sendTyping());
        addDrawableChild(composer);

        addDrawableChild(ButtonWidget.builder(Text.literal("Send"), button -> sendMessage())
                .dimensions(panelX + panelWidth - 82, panelY + panelHeight - 48, 64, 24).build());
        ClientPlayNetworking.send(new PhoneMessagePackets.Request(0, "", ""));
        if (selectedPlayer != null) requestHistory(selectedPlayer);
    }

    private void sendTyping() {
        if (selectedPlayer == null || composer.getText().isBlank()) return;
        long now = Util.getMeasuringTimeMs();
        if (now - lastTypingPacket < 700L) return;
        lastTypingPacket = now;
        ClientPlayNetworking.send(new PhoneMessagePackets.Request(3, selectedPlayer.toString(), ""));
    }

    private void requestHistory(UUID player) {
        CONVERSATIONS.put(player, new ArrayList<>());
        ClientPlayNetworking.send(new PhoneMessagePackets.Request(2, player.toString(), ""));
    }

    private void sendMessage() {
        if (selectedPlayer == null || composer.getText().isBlank()) return;
        ClientPlayNetworking.send(new PhoneMessagePackets.Request(1, selectedPlayer.toString(), composer.getText()));
        composer.setText("");
        composer.setFocused(true);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
            if (selectedPlayer != null) {
                sendMessage();
                return true;
            }
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
        double mx = click.x();
        double my = click.y();
        if (mx >= panelX + 8 && mx <= panelX + leftWidth - 8
                && my >= panelY + 48 && my < panelY + panelHeight - 12) {
            int row = (int) ((my - panelY - 48) / 42);
            List<Map.Entry<UUID, String>> entries = new ArrayList<>(PLAYERS.entrySet());
            if (row >= 0 && row < entries.size()) {
                selectedPlayer = entries.get(row).getKey();
                requestHistory(selectedPlayer);
                if (composer != null) composer.setFocused(true);
                return true;
            }
        }
        if (mx >= panelX + panelWidth - 28 && mx <= panelX + panelWidth - 8
                && my >= panelY + 8 && my <= panelY + 30) {
            close();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        context.fill(0, 0, width, height, 0xA8000000);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xFF111722);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + 38, 0xFF1D2736);
        context.drawTextWithShadow(textRenderer, Text.literal("Messages"),
                panelX + 16, panelY + 14, 0xFFFFFFFF);
        context.drawTextWithShadow(textRenderer, Text.literal("×"),
                panelX + panelWidth - 20, panelY + 12, 0xFFB8C5D8);
        context.fill(panelX + leftWidth, panelY + 38, panelX + leftWidth + 1,
                panelY + panelHeight, 0xFF303B4D);
        context.drawTextWithShadow(textRenderer, Text.literal("PLAYERS"),
                panelX + 14, panelY + 44, 0xFF8195B3);

        List<Map.Entry<UUID, String>> entries = new ArrayList<>(PLAYERS.entrySet());
        int visible = Math.max(0, (panelHeight - 72) / 42);
        for (int i = 0; i < Math.min(entries.size(), visible); i++) {
            Map.Entry<UUID, String> entry = entries.get(i);
            int y = panelY + 62 + i * 42;
            if (entry.getKey().equals(selectedPlayer)) {
                context.fill(panelX + 7, y - 5, panelX + leftWidth - 7, y + 34, 0xFF2A3D58);
            }
            PhoneAvatarRenderer.drawHeadCircle(context, entry.getKey(),
                    panelX + 29, y + 12, 25);
            String name = entry.getValue();
            if (name.length() > 15) name = name.substring(0, 13) + "…";
            context.drawTextWithShadow(textRenderer, Text.literal(name),
                    panelX + 49, y + 7, 0xFFE7EDF7);
            context.drawTextWithShadow(textRenderer, Text.literal("Online"),
                    panelX + 49, y + 20, 0xFF71C995);
        }

        int contentX = panelX + leftWidth + 16;
        int contentRight = panelX + panelWidth - 14;
        if (selectedPlayer == null) {
            context.drawCenteredTextWithShadow(textRenderer, Text.literal("Choose a player to start chatting"),
                    (contentX + contentRight) / 2, panelY + panelHeight / 2, 0xFF9EABC0);
        } else {
            String name = PLAYERS.getOrDefault(selectedPlayer, "Player");
            context.drawTextWithShadow(textRenderer, Text.literal(name),
                    contentX, panelY + 49, 0xFFFFFFFF);
            List<Message> messages = CONVERSATIONS.getOrDefault(selectedPlayer, List.of());
            int maxRows = Math.max(1, (panelHeight - 145) / 42);
            int start = Math.max(0, messages.size() - maxRows);
            int y = panelY + 78;
            for (int i = start; i < messages.size(); i++) {
                Message message = messages.get(i);
                boolean own = client != null && client.player != null
                        && message.sender().equals(client.player.getUuid());
                int bubbleWidth = Math.min(contentRight - contentX - 8, 290);
                int bx = own ? contentRight - bubbleWidth : contentX;
                List<net.minecraft.text.OrderedText> lines =
                        textRenderer.wrapLines(Text.literal(message.text()), bubbleWidth - 18);
                int bubbleHeight = Math.max(30, Math.min(58, lines.size() * 11 + 16));
                context.fill(bx, y, bx + bubbleWidth, y + bubbleHeight,
                        own ? 0xFF244C77 : 0xFF283241);
                int lineY = y + 7;
                for (int line = 0; line < Math.min(3, lines.size()); line++) {
                    context.drawTextWithShadow(textRenderer, lines.get(line), bx + 9, lineY, 0xFFF0F4FA);
                    lineY += 11;
                }
                String status = TIME.format(Instant.ofEpochMilli(message.timestamp()));
                if (own) status += message.readAt() > 0
                        ? " · Read " + TIME.format(Instant.ofEpochMilli(message.readAt())) : " · Sent";
                context.drawTextWithShadow(textRenderer, Text.literal(status),
                        bx + 9, y + bubbleHeight - 10, 0xFF9DADC2);
                y += bubbleHeight + 7;
            }
            if (TYPING_UNTIL.getOrDefault(selectedPlayer, 0L) > Util.getMeasuringTimeMs()) {
                context.drawTextWithShadow(textRenderer, Text.literal("Typing…"),
                        contentX, panelY + panelHeight - 76, 0xFF8DAFE0);
            }
        }
        super.render(context, mouseX, mouseY, deltaTicks);
    }
}