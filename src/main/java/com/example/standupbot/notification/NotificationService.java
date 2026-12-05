
package com.example.standupbot.notification;
import com.example.standupbot.notification.NotificationService;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private final BotNotificationService botNotificationService;
    private final SlackApiNotificationService slackApiNotificationService;

    public NotificationService(
            BotNotificationService botNotificationService,
            SlackApiNotificationService slackApiNotificationService) {
        this.botNotificationService = botNotificationService;
        this.slackApiNotificationService = slackApiNotificationService;
    }

    public void sendChannelMessage(
            String botToken,
            String channelId,
            String message) {
        slackApiNotificationService.send(botToken, channelId, message);
    }

    public void sendPersonalMessage(
            String botToken,
            String slackUserId,
            String message) {
        botNotificationService.send(botToken, slackUserId, message);
    }
}
