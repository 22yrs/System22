package com.system22.feature.dev.streamchat;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.system22.gui.misc.StreamChatConfigScreen;
import com.system22.util.ChatUtil;
import com.system22.util.DevMode;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;

import java.util.Locale;

public final class StreamChatCommand {

    private StreamChatCommand() {}

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(
            ClientCommands.literal("streamchat")
                .executes(ctx -> {
                    if (!DevMode.isActive()) return 1;
                    Minecraft mc = Minecraft.getInstance();
                    mc.execute(() -> mc.setScreen(new StreamChatConfigScreen(null)));
                    return 1;
                })
                .then(ClientCommands.literal("connect").executes(ctx -> {
                    if (!DevMode.isActive()) return 1;
                    StreamChat.start();
                    return 1;
                }))
                .then(ClientCommands.literal("disconnect").executes(ctx -> {
                    if (!DevMode.isActive()) return 1;
                    StreamChat.stop();
                    return 1;
                }))
                .then(ClientCommands.literal("status").executes(ctx -> {
                    if (!DevMode.isActive()) return 1;
                    ChatUtil.msg(StreamChat.statusLine());
                    return 1;
                }))
                .then(ClientCommands.literal("twitch")
                    .then(ClientCommands.argument("channel", StringArgumentType.word())
                        .executes(ctx -> {
                            if (!DevMode.isActive()) return 1;
                            StreamChatConfig c = StreamChatConfig.get();
                            c.twitchChannel = StringArgumentType.getString(ctx, "channel")
                                    .toLowerCase(Locale.ROOT).replace("#", "");
                            c.twitchEnabled = true;
                            StreamChatConfig.save();
                            ChatUtil.msg("§aTwitch channel set to §f" + c.twitchChannel);
                            return 1;
                        })))
                .then(ClientCommands.literal("youtube")
                    .then(ClientCommands.argument("video", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            if (!DevMode.isActive()) return 1;
                            StreamChatConfig c = StreamChatConfig.get();
                            c.youtubeVideo = StringArgumentType.getString(ctx, "video").trim();
                            c.youtubeEnabled = true;
                            StreamChatConfig.save();
                            ChatUtil.msg("§aYouTube source set to §f" + c.youtubeVideo);
                            return 1;
                        })))
        );
    }
}
