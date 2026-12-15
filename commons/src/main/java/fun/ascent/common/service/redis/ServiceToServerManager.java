package fun.ascent.common.service.redis;

import fun.ascent.common.service.FromServiceChannels;
import fun.ascent.common.service.ServiceType;
import org.json.JSONObject;

import java.util.UUID;

public class ServiceToServerManager {
    private static ServiceType currentServiceType;

    public static void initialize(ServiceType serviceType) {
        currentServiceType = serviceType;
    }

    public static void sendToAllServers(FromServiceChannels channel, JSONObject message) {
        if (currentServiceType == null) {
            throw new IllegalStateException("ServiceToServerManager was not initialized");
        }
        sendToAllServers(currentServiceType, channel, message);
    }

    public static void sendToAllServers(ServiceType type, FromServiceChannels channel, JSONObject message) {
        String channelName = "service_broadcast_" + channel.getChannelName();
        String messageContent = type.name() + ";" + UUID.randomUUID() + ";" + message.toString();

        ServiceRedisManager.publish(channelName, messageContent);
    }

    public static void sendToServer(UUID serverUUID, FromServiceChannels channel, JSONObject message) {
        if (currentServiceType == null) {
            throw new IllegalStateException("ServiceToServerManager was not initialized");
        }
        sendToServer(currentServiceType, serverUUID, channel, message);
    }

    public static void sendToServer(ServiceType type, UUID serverUUID, FromServiceChannels channel, JSONObject message) {
        String channelName = "service_" + channel.getChannelName() + "_" + serverUUID.toString();
        String messageContent = type.name() + ";" + UUID.randomUUID() + ";" + message.toString();

        ServiceRedisManager.publish(channelName, messageContent);
    }
}
